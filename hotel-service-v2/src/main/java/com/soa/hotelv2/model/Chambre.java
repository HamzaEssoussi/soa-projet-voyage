package com.soa.hotelv2.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * Catégorie de chambre : type, capacité, prix, stock total et stock disponible.
 * <p>
 * Différences avec la V1 :
 * - id en IDENTITY (ids 1, 2, 3... au lieu de 1, 51, 101... avec la séquence par défaut) ;
 * - {@code prix} : permet de calculer le montant d'une réservation ;
 * - {@code nombreTotal} : borne supérieure de {@code nombreDispo} (une annulation ne peut plus
 *   faire dépasser le stock) ;
 * - {@code nombreDispo} est en LECTURE SEULE pour le client : il n'est modifié que par les
 *   réservations (création / annulation).
 */
@Entity
public class Chambre extends PanacheEntityBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @NotBlank(message = "Le type est obligatoire")
    public String type;

    @Min(value = 1, message = "La capacité doit être >= 1")
    public int capacite;

    @NotNull(message = "Le prix est obligatoire")
    @PositiveOrZero(message = "Le prix doit être >= 0")
    public Double prix;

    @Min(value = 0, message = "Le nombre total doit être >= 0")
    public int nombreTotal;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    public int nombreDispo;
}
