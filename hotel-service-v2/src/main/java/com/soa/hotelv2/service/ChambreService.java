package com.soa.hotelv2.service;

import com.soa.hotelv2.model.Chambre;
import com.soa.hotelv2.model.Reservation;
import io.quarkus.panache.common.Parameters;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.WebApplicationException;

import java.util.List;

/** Logique métier des chambres (la ressource REST ne fait que de l'HTTP). */
@ApplicationScoped
public class ChambreService {

    /** Liste avec filtres optionnels : ?type=DOUBLE et/ou ?disponible=true */
    public List<Chambre> lister(String type, Boolean disponible) {
        boolean filtreType = type != null && !type.isBlank();
        boolean filtreDispo = Boolean.TRUE.equals(disponible);
        String q = "(:tous = true or upper(type) = :type)"
                + (filtreDispo ? " and nombreDispo > 0" : "")
                + " order by id";
        return Chambre.list(q, Parameters
                .with("tous", !filtreType)
                .and("type", filtreType ? type.toUpperCase() : ""));
    }

    public Chambre trouver(Long id) {
        Chambre c = Chambre.findById(id);
        if (c == null) {
            throw new NotFoundException("Chambre " + id + " introuvable");
        }
        return c;
    }

    @Transactional
    public Chambre creer(Chambre data) {
        data.id = null;                     // id toujours généré par la base
        data.nombreDispo = data.nombreTotal; // aucune chambre réservée à la création
        data.persist();
        return data;
    }

    /** PUT : remplace type, capacité, prix et stock total ; nombreDispo est recalculé. */
    @Transactional
    public Chambre modifier(Long id, Chambre data) {
        Chambre c = Chambre.findById(id, LockModeType.PESSIMISTIC_WRITE);
        if (c == null) {
            throw new NotFoundException("Chambre " + id + " introuvable");
        }
        int reservees = c.nombreTotal - c.nombreDispo;
        if (data.nombreTotal < reservees) {
            throw new WebApplicationException("Impossible de réduire le stock à " + data.nombreTotal
                    + " : " + reservees + " chambre(s) déjà réservée(s)", 409);
        }
        c.type = data.type;
        c.capacite = data.capacite;
        c.prix = data.prix;
        c.nombreTotal = data.nombreTotal;
        c.nombreDispo = data.nombreTotal - reservees;
        return c;
    }

    /** Suppression refusée (409) si des réservations existent encore sur cette chambre. */
    @Transactional
    public void supprimer(Long id) {
        Chambre c = trouver(id);
        long nb = Reservation.count("chambre.id", id);
        if (nb > 0) {
            throw new WebApplicationException("Chambre " + id + " possède " + nb
                    + " réservation(s) : annulez-les avant de la supprimer", 409);
        }
        c.delete();
    }
}
