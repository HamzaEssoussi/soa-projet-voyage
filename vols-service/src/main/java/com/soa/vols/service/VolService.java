package com.soa.vols.service;

import com.soa.vols.model.Reservation;
import com.soa.vols.model.Vol;
import com.soa.vols.model.VolId;
import io.quarkus.hibernate.orm.panache.PanacheQuery;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.WebApplicationException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;

@ApplicationScoped
public class VolService {

    static final ZoneId ZONE = ZoneId.of("Africa/Tunis");

    public PanacheQuery<Vol> lister(LocalDate date) {
        return date == null ? Vol.find("order by dateDepart, numero")
                : Vol.find("dateDepart = ?1 order by numero", date);
    }

    public Vol trouver(String numero, LocalDate date) {
        return exiger(Vol.findById(new VolId(numero, date)), numero, date);
    }

    @Transactional
    public Vol creer(Vol vol) {
        verifierDate(vol.dateDepart);
        if (Vol.findById(new VolId(vol.numero, vol.dateDepart)) != null) {
            throw erreur(409, "Le vol " + vol.numero + " du " + vol.dateDepart + " existe déjà");
        }
        vol.nombreSiegesDispo = vol.nombreSieges;
        vol.annule = false;
        vol.persist();
        return vol;
    }

    @Transactional
    public Vol modifier(String numero, LocalDate date, String origine, String destination,
                        int nombreSieges, BigDecimal prix, String ifMatch) {
        Vol vol = verrouiller(numero, date);
        verifierVersion(ifMatch, vol.etag());
        int reserves = vol.nombreSieges - vol.nombreSiegesDispo;
        if (reserves > 0 && (!vol.origine.equals(origine) || !vol.destination.equals(destination))) {
            throw erreur(409, "Trajet non modifiable : des réservations existent sur ce vol");
        }
        if (nombreSieges < reserves) {
            throw erreur(409, reserves + " siège(s) déjà réservé(s)");
        }
        vol.origine = origine;
        vol.destination = destination;
        vol.nombreSieges = nombreSieges;
        vol.nombreSiegesDispo = nombreSieges - reserves;
        vol.prix = prix;
        return vol;
    }

    @Transactional
    public void supprimer(String numero, LocalDate date) {
        Vol vol = verrouiller(numero, date);
        if (Reservation.count("numeroVol = ?1 and dateDepart = ?2", numero, date) > 0) {
            throw erreur(409, "Ce vol a un historique de réservations : annulez-le au lieu de le supprimer");
        }
        vol.delete();
    }

    /** Annulation du vol par la compagnie : plus aucune réservation n'est acceptée. */
    @Transactional
    public Vol annulerVol(String numero, LocalDate date) {
        Vol vol = verrouiller(numero, date);
        if (date.isBefore(LocalDate.now(ZONE))) {
            throw erreur(409, "Ce vol est déjà parti");
        }
        vol.annule = true;
        return vol;
    }

    /** Idempotent : répéter la même référence ne réserve pas deux fois. */
    @Transactional
    public Reservation reserver(String numero, LocalDate date, String reference, int places) {
        Vol vol = verrouiller(numero, date);
        Reservation r = Reservation.findById(reference);
        if (r != null) {
            if (!r.annulee && numero.equals(r.numeroVol) && date.equals(r.dateDepart) && places == r.places) {
                return r;
            }
            throw erreur(409, "Référence déjà utilisée ou annulée");
        }
        verifierDate(date);
        if (vol.annule) {
            throw erreur(409, "Le vol " + numero + " du " + date + " est annulé");
        }
        if (vol.nombreSiegesDispo < places) {
            throw erreur(409, "Plus assez de places (disponible : " + vol.nombreSiegesDispo + ")");
        }
        vol.nombreSiegesDispo -= places;
        r = new Reservation();
        r.reference = reference;
        r.numeroVol = numero;
        r.dateDepart = date;
        r.places = places;
        r.montant = vol.prix.multiply(BigDecimal.valueOf(places));
        r.persist();
        return r;
    }

    /** Idempotent. Une référence inconnue est bloquée pour refuser une réservation arrivée en retard. */
    @Transactional
    public Reservation annulerReservation(String reference) {
        Reservation r = Reservation.findById(reference, LockModeType.PESSIMISTIC_WRITE);
        if (r == null) {
            r = new Reservation();
            r.reference = reference;
            r.annulee = true;
            r.persist();
        } else if (!r.annulee) {
            verrouiller(r.numeroVol, r.dateDepart).nombreSiegesDispo += r.places;
            r.annulee = true;
        }
        return r;
    }

    private static void verifierDate(LocalDate date) {
        if (date.isBefore(LocalDate.now(ZONE))) {
            throw erreur(422, "La date de départ est dans le passé");
        }
    }

    private static Vol verrouiller(String numero, LocalDate date) {
        return exiger(Vol.findById(new VolId(numero, date), LockModeType.PESSIMISTIC_WRITE), numero, date);
    }

    private static Vol exiger(Vol vol, String numero, LocalDate date) {
        if (vol == null) {
            throw erreur(404, "Vol " + numero + " du " + date + " introuvable");
        }
        return vol;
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
