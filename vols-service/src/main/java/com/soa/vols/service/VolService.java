package com.soa.vols.service;

import com.soa.vols.model.Reservation;
import com.soa.vols.model.Vol;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.WebApplicationException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@ApplicationScoped
public class VolService {

    static final ZoneId ZONE = ZoneId.of("Africa/Tunis");

    public List<Vol> lister(LocalDate date) {
        return date == null ? Vol.list("order by dateDepart, numero") : Vol.list("dateDepart", date);
    }

    public Vol trouver(String numero) {
        return exiger(Vol.findById(numero), numero);
    }

    @Transactional
    public Vol creer(Vol vol) {
        verifierDate(vol.dateDepart);
        if (Vol.findById(vol.numero) != null) {
            throw erreur(409, "Le vol " + vol.numero + " existe déjà");
        }
        vol.nombreSiegesDispo = vol.nombreSieges;
        vol.annule = false;
        vol.persist();
        return vol;
    }

    @Transactional
    public Vol modifier(String numero, Vol data) {
        Vol vol = verrouiller(numero);
        int reserves = vol.nombreSieges - vol.nombreSiegesDispo;
        if (!data.dateDepart.equals(vol.dateDepart)) {
            verifierDate(data.dateDepart);
            if (reserves > 0) {
                throw erreur(409, "Date non modifiable : des réservations existent sur ce vol");
            }
        }
        if (data.nombreSieges < reserves) {
            throw erreur(409, reserves + " siège(s) déjà réservé(s)");
        }
        vol.dateDepart = data.dateDepart;
        vol.nombreSieges = data.nombreSieges;
        vol.nombreSiegesDispo = data.nombreSieges - reserves;
        vol.prix = data.prix;
        return vol;
    }

    @Transactional
    public void supprimer(String numero) {
        Vol vol = verrouiller(numero);
        if (Reservation.count("numeroVol", numero) > 0) {
            throw erreur(409, "Ce vol a un historique de réservations : annulez-le au lieu de le supprimer");
        }
        vol.delete();
    }

    /** Annulation du vol par la compagnie : plus aucune réservation n'est acceptée. */
    @Transactional
    public Vol annulerVol(String numero) {
        Vol vol = verrouiller(numero);
        if (vol.dateDepart.isBefore(LocalDate.now(ZONE))) {
            throw erreur(409, "Ce vol est déjà parti");
        }
        vol.annule = true;
        return vol;
    }

    /** Idempotent : répéter la même référence ne réserve pas deux fois. */
    @Transactional
    public Reservation reserver(String numero, String reference, LocalDate date, int places) {
        Vol vol = verrouiller(numero);
        Reservation r = Reservation.findById(reference);
        if (r != null) {
            if (!r.annulee && numero.equals(r.numeroVol) && date.equals(r.dateDepart) && places == r.places) {
                return r;
            }
            throw erreur(409, "Référence déjà utilisée ou annulée");
        }
        verifierDate(date);
        if (vol.annule) {
            throw erreur(409, "Le vol " + numero + " est annulé");
        }
        if (!date.equals(vol.dateDepart)) {
            throw erreur(409, "Le vol " + numero + " part le " + vol.dateDepart + " et non le " + date);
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
            verrouiller(r.numeroVol).nombreSiegesDispo += r.places;
            r.annulee = true;
        }
        return r;
    }

    private static void verifierDate(LocalDate date) {
        if (date.isBefore(LocalDate.now(ZONE))) {
            throw erreur(422, "La date de départ est dans le passé");
        }
    }

    private static Vol verrouiller(String numero) {
        return exiger(Vol.findById(numero, LockModeType.PESSIMISTIC_WRITE), numero);
    }

    private static Vol exiger(Vol vol, String numero) {
        if (vol == null) {
            throw erreur(404, "Vol " + numero + " introuvable");
        }
        return vol;
    }

    private static WebApplicationException erreur(int statut, String message) {
        return new WebApplicationException(message, statut);
    }
}
