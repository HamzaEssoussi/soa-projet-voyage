package com.soa.vols.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

@Entity
@IdClass(VolId.class)
public class Vol extends PanacheEntityBase {

    @Id
    @NotBlank(message = "Le numéro de vol est obligatoire")
    @Pattern(regexp = "[A-Za-z0-9]{1,10}", message = "Numéro de vol invalide")
    public String numero;

    @Id
    @NotNull(message = "La date de départ est obligatoire")
    public LocalDate dateDepart;

    @NotNull(message = "L'origine est obligatoire")
    @Pattern(regexp = "[A-Z]{3}", message = "origine : code aéroport à 3 lettres")
    public String origine;

    @NotNull(message = "La destination est obligatoire")
    @Pattern(regexp = "[A-Z]{3}", message = "destination : code aéroport à 3 lettres")
    public String destination;

    @Min(value = 1, message = "Le nombre de sièges doit être >= 1")
    public int nombreSieges;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    public int nombreSiegesDispo;

    @NotNull(message = "Le prix est obligatoire")
    @PositiveOrZero(message = "Le prix doit être >= 0")
    public BigDecimal prix;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    public boolean annule;

    /** Valeur de l'en-tête ETag : change dès que la représentation change. */
    public String etag() {
        return Integer.toHexString(Objects.hash(numero, dateDepart, origine, destination,
                nombreSieges, nombreSiegesDispo, prix.stripTrailingZeros(), annule));
    }
}
