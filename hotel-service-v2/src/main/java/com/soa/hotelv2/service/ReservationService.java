package com.soa.hotelv2.service;

import com.soa.hotelv2.dto.ReservationRequest;
import com.soa.hotelv2.model.Chambre;
import com.soa.hotelv2.model.Reservation;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.WebApplicationException;

import java.time.LocalDateTime;
import java.util.List;

/** Logique métier des réservations. */
@ApplicationScoped
public class ReservationService {

    public List<Reservation> lister(String client) {
        if (client == null || client.isBlank()) {
            return Reservation.list("order by id");
        }
        return Reservation.list("upper(client) = ?1 order by id", client.toUpperCase());
    }

    public List<Reservation> listerParChambre(Long chambreId) {
        return Reservation.list("chambre.id = ?1 order by id", chambreId);
    }

    public Reservation trouver(Long id) {
        Reservation r = Reservation.findById(id);
        if (r == null) {
            throw new NotFoundException("Réservation " + id + " introuvable");
        }
        return r;
    }

    /** Crée une réservation : 404 si la chambre n'existe pas, 409 si stock insuffisant. */
    @Transactional
    public Reservation creer(ReservationRequest req) {
        // Verrou pessimiste : deux réservations simultanées ne peuvent pas dépasser le stock
        Chambre c = Chambre.findById(req.chambreId(), LockModeType.PESSIMISTIC_WRITE);
        if (c == null) {
            throw new NotFoundException("Chambre " + req.chambreId() + " introuvable");
        }
        if (c.nombreDispo < req.nombre()) {
            throw new WebApplicationException("Pas assez de chambres disponibles (demandé : "
                    + req.nombre() + ", disponible : " + c.nombreDispo + ")", 409);
        }
        c.nombreDispo -= req.nombre();

        Reservation r = new Reservation();
        r.chambre = c;
        r.nombre = req.nombre();
        r.client = req.client();
        r.montant = c.prix * req.nombre();
        r.dateReservation = LocalDateTime.now();
        r.persist();
        return r;
    }

    /** Annule (supprime) une réservation et rend les chambres au stock (compensation). */
    @Transactional
    public void annuler(Long id) {
        Reservation r = trouver(id);
        Chambre c = Chambre.findById(r.chambre.id, LockModeType.PESSIMISTIC_WRITE);
        c.nombreDispo = Math.min(c.nombreTotal, c.nombreDispo + r.nombre);
        r.delete();
    }
}
