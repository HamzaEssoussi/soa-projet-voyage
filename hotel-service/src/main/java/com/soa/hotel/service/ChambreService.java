package com.soa.hotel.service;

import com.soa.hotel.model.Chambre;
import com.soa.hotel.model.Reservation;
import io.quarkus.hibernate.orm.panache.PanacheQuery;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.WebApplicationException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;

@ApplicationScoped
public class ChambreService {

    static final ZoneId ZONE = ZoneId.of("Africa/Tunis");
    static final int NUITS_MAX = 30;

    public PanacheQuery<Chambre> lister() {
        return Chambre.find("order by id");
    }

    public Chambre trouver(Long id) {
        return exiger(Chambre.findById(id), id);
    }

    public int disponibles(Long id, LocalDate arrivee, LocalDate depart) {
        verifierPeriode(arrivee, depart);
        Chambre c = trouver(id);
        return c.retiree ? 0 : c.nombreTotal - occupees(id, arrivee, depart);
    }

    @Transactional
    public Chambre creer(Chambre c) {
        c.id = null;
        c.retiree = false;
        c.persist();
        return c;
    }

    @Transactional
    public Chambre modifier(Long id, Chambre data, String ifMatch) {
        Chambre c = verrouiller(id);
        verifierVersion(ifMatch, c.etag());
        LocalDate aujourdhui = LocalDate.now(ZONE);
        int pic = occupees(id, aujourdhui, aujourdhui.plusDays(400));
        if (data.nombreTotal < pic) {
            throw erreur(409, "Stock inférieur aux réservations à venir (" + pic + ")");
        }
        c.type = data.type;
        c.capacite = data.capacite;
        c.nombreTotal = data.nombreTotal;
        c.prixNuit = data.prixNuit;
        return c;
    }

    @Transactional
    public void supprimer(Long id) {
        Chambre c = verrouiller(id);
        if (Reservation.count("chambreId", id) > 0) {
            throw erreur(409, "Cette chambre a un historique de réservations : retirez-la au lieu de la supprimer");
        }
        c.delete();
    }

    /** Retrait par l'hôtel (travaux, incident) : plus aucune réservation n'est acceptée. */
    @Transactional
    public Chambre retirer(Long id) {
        Chambre c = verrouiller(id);
        c.retiree = true;
        return c;
    }

    /** Idempotent : répéter la même référence ne réserve pas deux fois. */
    @Transactional
    public Reservation reserver(Long id, String reference, LocalDate arrivee, LocalDate depart,
                                int nombre, int personnes) {
        // Le verrou sur la chambre empêche deux demandes simultanées de prendre la dernière place
        Chambre c = verrouiller(id);
        Reservation r = Reservation.findById(reference);
        if (r != null) {
            if (!r.annulee && id.equals(r.chambreId) && arrivee.equals(r.dateArrivee)
                    && depart.equals(r.dateDepart) && nombre == r.nombre) {
                return r;
            }
            throw erreur(409, "Référence déjà utilisée ou annulée");
        }
        verifierPeriode(arrivee, depart);
        if (c.retiree) {
            throw erreur(409, "Cette chambre n'est plus proposée");
        }
        if (personnes > c.capacite * nombre) {
            throw erreur(422, "Capacité insuffisante : " + personnes + " personne(s) pour " + nombre + " chambre(s)");
        }
        int libres = c.nombreTotal - occupees(id, arrivee, depart);
        if (libres < nombre) {
            throw erreur(409, "Pas assez de chambres sur cette période (disponible : " + libres + ")");
        }
        r = new Reservation();
        r.reference = reference;
        r.chambreId = id;
        r.dateArrivee = arrivee;
        r.dateDepart = depart;
        r.nombre = nombre;
        r.montant = c.prixNuit.multiply(BigDecimal.valueOf(nombre * ChronoUnit.DAYS.between(arrivee, depart)));
        r.persist();
        return r;
    }

    /** Idempotent. Une référence inconnue est bloquée pour refuser une réservation arrivée en retard. */
    @Transactional
    public Reservation annuler(String reference) {
        Reservation r = Reservation.findById(reference, LockModeType.PESSIMISTIC_WRITE);
        if (r == null) {
            r = new Reservation();
            r.reference = reference;
            r.persist();
        }
        r.annulee = true;
        return r;
    }

    private static int occupees(Long id, LocalDate arrivee, LocalDate depart) {
        List<Reservation> actives = Reservation.list(
                "chambreId = ?1 and annulee = false and dateArrivee < ?2 and dateDepart > ?3", id, depart, arrivee);
        return Occupation.maximum(actives.stream()
                .map(r -> new Occupation.Sejour(r.dateArrivee, r.dateDepart, r.nombre)).toList(), arrivee, depart);
    }

    private static void verifierPeriode(LocalDate arrivee, LocalDate depart) {
        if (arrivee == null || depart == null) {
            throw erreur(400, "dateArrivee et dateDepart sont obligatoires");
        }
        if (arrivee.isBefore(LocalDate.now(ZONE))) {
            throw erreur(422, "La date d'arrivée est dans le passé");
        }
        if (!depart.isAfter(arrivee)) {
            throw erreur(422, "La date de départ doit suivre la date d'arrivée");
        }
        if (ChronoUnit.DAYS.between(arrivee, depart) > NUITS_MAX) {
            throw erreur(422, "Séjour limité à " + NUITS_MAX + " nuits");
        }
    }

    private static Chambre verrouiller(Long id) {
        return exiger(Chambre.findById(id, LockModeType.PESSIMISTIC_WRITE), id);
    }

    private static Chambre exiger(Chambre c, Long id) {
        if (c == null) {
            throw erreur(404, "Chambre " + id + " introuvable");
        }
        return c;
    }

    /** Appelé après le verrou : la comparaison et l'écriture sont donc atomiques. */
    private static void verifierVersion(String ifMatch, String etag) {
        if (ifMatch == null || ifMatch.isBlank()) {
            throw erreur(428, "En-tête If-Match obligatoire : lisez d'abord la ressource pour obtenir son ETag");
        }
        if (!ifMatch.equals("\"" + etag + "\"")) {
            throw erreur(412, "La ressource a changé depuis votre lecture : relisez-la puis recommencez");
        }
    }

    private static WebApplicationException erreur(int statut, String message) {
        return new WebApplicationException(message, statut);
    }
}
