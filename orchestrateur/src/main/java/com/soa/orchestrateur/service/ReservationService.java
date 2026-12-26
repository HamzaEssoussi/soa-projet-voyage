package com.soa.orchestrateur.service;

import com.soa.orchestrateur.client.*;
import com.soa.orchestrateur.model.Reservation;
import com.soa.orchestrateur.model.Statut;
import io.quarkus.hibernate.orm.panache.PanacheQuery;
import io.quarkus.narayana.jta.QuarkusTransaction;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockModeType;
import jakarta.ws.rs.WebApplicationException;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Saga orchestrée : vol, puis hôtel, puis paiement. Aucune transaction locale
 * n'est ouverte pendant un appel distant. En cas d'échec, on compense.
 */
@ApplicationScoped
public class ReservationService {

    private static final Logger LOG = Logger.getLogger(ReservationService.class);

    public record Demande(String compte, String numeroVol, LocalDate dateVol, int places,
                          Long chambreId, LocalDate dateArrivee, LocalDate dateDepart, int chambres,
                          String numeroVolRetour, LocalDate dateVolRetour) {}

    /** Référence du siège retour chez la compagnie. */
    private static final String RETOUR = "-R";

    public enum Element { VOL, HOTEL, TOUT }

    @Inject Partenaires partenaires;

    @ConfigProperty(name = "annulation.jours-remboursement-total") int joursTotal;
    @ConfigProperty(name = "annulation.jours-remboursement-partiel") int joursPartiel;
    @ConfigProperty(name = "annulation.taux-partiel") BigDecimal tauxPartiel;

    public Reservation trouver(String id) {
        Reservation r = QuarkusTransaction.requiringNew().call(() -> Reservation.findById(id));
        if (r == null) {
            throw new WebApplicationException("Réservation introuvable", 404);
        }
        return r;
    }

    public PanacheQuery<Reservation> lister(String compte) {
        return compte == null ? Reservation.find("order by creeLe")
                : Reservation.find("compte = ?1 order by creeLe", compte);
    }

    public Reservation reserver(String cle, Demande d) {
        Reservation existante = parCle(cle);
        if (existante != null) {
            return memeDemande(existante, d);
        }
        Regles.verifierDates(LocalDate.now(Regles.ZONE), d.dateVol(), d.dateArrivee(), d.dateDepart())
                .ifPresent(message -> {
                    throw new WebApplicationException(message, 422);
                });
        if ((d.numeroVolRetour() == null) != (d.dateVolRetour() == null)) {
            throw new WebApplicationException("numeroVolRetour et dateVolRetour vont ensemble", 422);
        }
        if (d.dateVolRetour() != null) {
            Regles.verifierRetour(d.dateDepart(), d.dateVolRetour()).ifPresent(message -> {
                throw new WebApplicationException(message, 422);
            });
        }
        String id = UUID.randomUUID().toString();
        try {
            QuarkusTransaction.requiringNew().run(() -> nouvelle(id, cle, d).persist());
        } catch (RuntimeException e) {
            Reservation concurrente = parCle(cle);
            if (concurrente != null) {
                return memeDemande(concurrente, d);
            }
            throw e;
        }
        try {
            executer(id, d);
        } catch (ErreurMetier e) {
            compenser(id, e.statut, e.getMessage());
        } catch (RuntimeException e) {
            LOG.warnf(e, "Réservation %s : échec technique", id);
            compenser(id, 503, "Un service est indisponible, la réservation a été abandonnée");
        }
        synchroniser(id); // utile si un vol a été annulé pendant la réservation
        return trouver(id);
    }

    private void executer(String id, Demande d) {
        var places = new VolsClient.Demande(d.places());
        var aller = partenaires.reserverVol(d.numeroVol(), d.dateVol(), id, places);
        modifier(id, r -> r.prixVol = aller.montant());
        BigDecimal prixVols = aller.montant();
        if (d.numeroVolRetour() != null) {
            var retour = partenaires.reserverVol(d.numeroVolRetour(), d.dateVolRetour(), id + RETOUR, places);
            if (!retour.origine().equals(aller.destination()) || !retour.destination().equals(aller.origine())) {
                throw new ErreurMetier(422, "Le vol retour doit relier " + aller.destination() + " à " + aller.origine());
            }
            prixVols = prixVols.add(retour.montant());
            BigDecimal total = prixVols;
            modifier(id, r -> r.prixVol = total);
        }

        var hotel = partenaires.reserverHotel(d.chambreId(), id,
                new HotelClient.Demande(d.dateArrivee(), d.dateDepart(), d.chambres(), d.places()));
        modifier(id, r -> r.prixHotel = hotel.montant());

        partenaires.debiter(id, new PaiementClient.Debit(d.compte(), prixVols.add(hotel.montant())));

        modifier(id, r -> {
            // Si la reprise a déjà compensé cette réservation, on ne la confirme pas
            if (r.statut == Statut.EN_COURS) {
                BigDecimal vols = r.annulerVol ? r.prixVol : BigDecimal.ZERO;
                BigDecimal hotels = r.annulerHotel ? r.prixHotel : BigDecimal.ZERO;
                r.remboursementDemande = vols.add(hotels);
                r.recalculerStatut();
            }
        });
    }

    /** Annule tout et rembourse intégralement. Sûr même si une étape n'a jamais eu lieu. */
    public void compenser(String id, int code, String motif) {
        modifier(id, r -> {
            if (r.statut != Statut.EN_COURS) {
                return; // confirmée ou déjà compensée entre-temps
            }
            r.codeEchec = code;
            r.motifEchec = motif.length() > 500 ? motif.substring(0, 500) : motif;
            r.annulerVol = true;
            r.annulerHotel = true;
            r.remboursementDemande = r.prixVol.add(r.prixHotel);
            r.recalculerStatut();
        });
        synchroniser(id);
    }

    /** Annulation demandée par le client. Répéter la demande ne rembourse pas deux fois. */
    public Reservation annuler(String id, Element element) {
        trouver(id);
        LocalDate aujourdhui = LocalDate.now(Regles.ZONE);
        modifier(id, r -> {
            if (r.motifEchec != null || r.statut == Statut.EN_COURS) {
                throw new WebApplicationException("Annulation impossible dans l'état " + r.statut, 409);
            }
            BigDecimal total = BigDecimal.ZERO;
            if (element != Element.HOTEL && !r.annulerVol) {
                total = total.add(montant(r.prixVol, aujourdhui, r.dateVol));
                r.annulerVol = true;
            }
            if (element != Element.VOL && !r.annulerHotel) {
                total = total.add(montant(r.prixHotel, aujourdhui, r.dateArrivee));
                r.annulerHotel = true;
            }
            r.remboursementDemande = r.remboursementDemande.add(total);
            r.recalculerStatut();
        });
        synchroniser(id);
        return trouver(id);
    }

    private BigDecimal montant(BigDecimal prix, LocalDate aujourdhui, LocalDate date) {
        if (date.isBefore(aujourdhui)) {
            throw new WebApplicationException("Annulation impossible : la date " + date + " est passée", 409);
        }
        return Regles.remboursement(prix, aujourdhui, date, joursTotal, joursPartiel, tauxPartiel);
    }

    /** Vol annulé par la compagnie ou chambre retirée par l'hôtel : remboursement intégral. */
    public int annulationPartenaire(String numeroVol, LocalDate date, Long chambreId) {
        boolean vol = numeroVol != null;
        if (vol) {
            partenaires.annulerVol(numeroVol, date);
        } else {
            partenaires.retirerChambre(chambreId);
        }
        LocalDate aujourdhui = LocalDate.now(Regles.ZONE);
        // Aller-retour indivisible : l'annulation d'un des deux trajets annule et rembourse les deux
        List<Reservation> touchees = QuarkusTransaction.requiringNew().call(() -> vol
                ? Reservation.<Reservation>list("((numeroVol = ?1 and dateVol = ?2) or (numeroVolRetour = ?1 and dateVolRetour = ?2))"
                        + " and motifEchec is null and annulerVol = false", numeroVol, date)
                : Reservation.<Reservation>list("chambreId = ?1 and dateArrivee >= ?2 and motifEchec is null and annulerHotel = false",
                        chambreId, aujourdhui));
        for (Reservation t : touchees) {
            modifier(t.id, r -> {
                if (r.motifEchec != null || (vol ? r.annulerVol : r.annulerHotel)) {
                    return;
                }
                if (vol) {
                    r.annulerVol = true;
                } else {
                    r.annulerHotel = true;
                }
                // Pour une réservation en cours, le montant est calculé à la confirmation
                if (r.statut != Statut.EN_COURS) {
                    r.remboursementDemande = r.remboursementDemande.add(vol ? r.prixVol : r.prixHotel);
                    r.recalculerStatut();
                }
            });
            synchroniser(t.id);
        }
        return touchees.size();
    }

    /** Exécute les annulations et remboursements restants. Ce qui échoue sera repris plus tard. */
    public void synchroniser(String id) {
        Reservation r = trouver(id);
        if (r.statut == Statut.EN_COURS) {
            return;
        }
        if (r.annulerHotel && !r.hotelLibere) {
            essayer(id, () -> {
                partenaires.annulerReservationHotel(id);
                modifier(id, x -> { x.hotelLibere = true; x.recalculerStatut(); });
            });
        }
        if (r.annulerVol && !r.volLibere) {
            essayer(id, () -> {
                partenaires.annulerReservationVol(id);
                if (r.numeroVolRetour != null) {
                    partenaires.annulerReservationVol(id + RETOUR);
                }
                modifier(id, x -> { x.volLibere = true; x.recalculerStatut(); });
            });
        }
        BigDecimal cible = r.remboursementDemande;
        if (cible.compareTo(r.remboursementTraite) > 0) {
            essayer(id, () -> {
                var etat = partenaires.rembourser(id, new PaiementClient.Remboursement(cible));
                modifier(id, x -> {
                    x.remboursementTraite = x.remboursementTraite.max(cible);
                    x.montantRembourse = x.montantRembourse.max(etat.montantRembourse());
                    x.recalculerStatut();
                });
            });
        }
    }

    private void essayer(String id, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            LOG.warnf("Réservation %s : compensation à reprendre (%s)", id, e.getMessage());
        }
    }

    private void modifier(String id, Consumer<Reservation> changement) {
        QuarkusTransaction.requiringNew().run(() -> {
            Reservation r = Reservation.findById(id, LockModeType.PESSIMISTIC_WRITE);
            changement.accept(r);
            r.majLe = LocalDateTime.now();
        });
    }

    private Reservation parCle(String cle) {
        return QuarkusTransaction.requiringNew().call(() -> Reservation.<Reservation>find("cleIdempotence", cle).firstResult());
    }

    private static Reservation memeDemande(Reservation r, Demande d) {
        if (!r.empreinte.equals(d.toString())) {
            throw new WebApplicationException("Cette Idempotency-Key a servi pour une autre demande", 422);
        }
        return r;
    }

    private static Reservation nouvelle(String id, String cle, Demande d) {
        Reservation r = new Reservation();
        r.id = id;
        r.cleIdempotence = cle;
        r.empreinte = d.toString();
        r.compte = d.compte();
        r.numeroVol = d.numeroVol();
        r.dateVol = d.dateVol();
        r.places = d.places();
        r.numeroVolRetour = d.numeroVolRetour();
        r.dateVolRetour = d.dateVolRetour();
        r.chambreId = d.chambreId();
        r.dateArrivee = d.dateArrivee();
        r.dateDepart = d.dateDepart();
        r.chambres = d.chambres();
        return r;
    }
}
