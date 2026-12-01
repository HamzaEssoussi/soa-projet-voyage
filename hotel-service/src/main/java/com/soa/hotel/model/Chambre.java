package com.soa.hotel.model;

import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Entity;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/**
 * Table "chambre" : type, capacité, nombre de chambres disponibles.
 * (Pas de gestion de dates, conformément à l'énoncé.)
 * L'identifiant "id" est fourni par PanacheEntity.
 */
@Entity
public class Chambre extends PanacheEntity {

    @NotBlank(message = "Le type est obligatoire")
    public String type;

    @Min(value = 1, message = "La capacité doit être >= 1")
    public int capacite;

    @Min(value = 0, message = "Le nombre disponible doit être >= 0")
    public int nombreDispo;
}
