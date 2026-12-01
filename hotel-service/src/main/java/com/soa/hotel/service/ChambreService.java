package com.soa.hotel.service;

import com.soa.hotel.model.Chambre;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.WebApplicationException;

import java.util.List;

/** Logique métier du service hôtel (la ressource REST ne fait que de l'HTTP). */
@ApplicationScoped
public class ChambreService {

    public List<Chambre> lister(String type) {
        if (type == null || type.isBlank()) {
            return Chambre.listAll();
        }
        return Chambre.list("upper(type) = ?1", type.toUpperCase());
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
        data.id = null; // l'id est toujours généré par la base
        data.persist();
        return data;
    }

    @Transactional
    public Chambre modifier(Long id, Chambre data) {
        Chambre c = trouver(id);
        c.type = data.type;
        c.capacite = data.capacite;
        c.nombreDispo = data.nombreDispo;
        return c;
    }

    @Transactional
    public void supprimer(Long id) {
        if (!Chambre.deleteById(id)) {
            throw new NotFoundException("Chambre " + id + " introuvable");
        }
    }

    /** Réserve "nombre" chambres : décrémente nombreDispo, 409 si stock insuffisant. */
    @Transactional
    public Chambre reserver(Long id, int nombre) {
        // Verrou pessimiste : deux réservations simultanées ne peuvent pas dépasser le stock
        Chambre c = Chambre.findById(id, LockModeType.PESSIMISTIC_WRITE);
        if (c == null) {
            throw new NotFoundException("Chambre " + id + " introuvable");
        }
        if (c.nombreDispo < nombre) {
            throw new WebApplicationException(
                    "Pas assez de chambres disponibles (demandé : " + nombre
                            + ", disponible : " + c.nombreDispo + ")", 409);
        }
        c.nombreDispo -= nombre;
        return c;
    }

    /** Opération inverse de reserver : utile pour annuler (compensation) si le paiement échoue. */
    @Transactional
    public Chambre liberer(Long id, int nombre) {
        Chambre c = Chambre.findById(id, LockModeType.PESSIMISTIC_WRITE);
        if (c == null) {
            throw new NotFoundException("Chambre " + id + " introuvable");
        }
        c.nombreDispo += nombre;
        return c;
    }
}
