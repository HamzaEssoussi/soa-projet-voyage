package com.soa.vols.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
public class Vol extends PanacheEntityBase {

    @Id
    @NotBlank(message = "Le numéro de vol est obligatoire")
    @Size(max = 10, message = "Numéro de vol trop long")
    public String numero;

    @NotNull(message = "La date de départ est obligatoire")
    public LocalDate dateDepart;

    @Min(value = 1, message = "Le nombre de sièges doit être >= 1")
    public int nombreSieges;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    public int nombreSiegesDispo;

    @NotNull(message = "Le prix est obligatoire")
    @PositiveOrZero(message = "Le prix doit être >= 0")
    public BigDecimal prix;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    public boolean annule;
}
