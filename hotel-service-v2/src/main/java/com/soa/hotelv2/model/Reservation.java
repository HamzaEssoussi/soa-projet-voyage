package com.soa.hotelv2.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

import java.time.LocalDateTime;

/**
 * Nouveauté V2 : la réservation est une RESSOURCE à part entière (et non plus une action
 * "reserver" sur une chambre). Elle est conservée en base, consultable et annulable.
 * <p>
 * JSON : { "id": 1, "chambreId": 2, "nombre": 2, "client": "...", "montant": 240.0,
 *          "dateReservation": "..." }
 */
@Entity
public class Reservation extends PanacheEntityBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @JsonIgnore
    @ManyToOne(optional = false)
    @JoinColumn(name = "chambre_id")
    public Chambre chambre;

    public int nombre;

    public String client;

    /** prix de la chambre x nombre (calculé par le service, jamais fourni par le client). */
    public Double montant;

    public LocalDateTime dateReservation;

    @JsonProperty("chambreId")
    public Long chambreId() {
        return chambre == null ? null : chambre.id;
    }
}
