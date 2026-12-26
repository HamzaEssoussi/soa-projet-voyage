package com.soa.hotel.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

@Entity
public class Chambre extends PanacheEntityBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @NotBlank(message = "Le type est obligatoire")
    @Size(max = 30, message = "Type trop long")
    public String type;

    @Min(value = 1, message = "La capacité doit être >= 1")
    public int capacite;

    @Min(value = 0, message = "Le nombre total doit être >= 0")
    public int nombreTotal;

    @NotNull(message = "Le prix par nuit est obligatoire")
    @PositiveOrZero(message = "Le prix doit être >= 0")
    public BigDecimal prixNuit;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    public boolean retiree;

    /** Valeur de l'en-tête ETag : change dès que la représentation change. */
    public String etag() {
        return Integer.toHexString(java.util.Objects.hash(id, type, capacite, nombreTotal, prixNuit.stripTrailingZeros(), retiree));
    }
}
