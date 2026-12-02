package com.soa.vols.model;

import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Entity;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

@Entity
public class Vol extends PanacheEntity {

    @NotBlank(message = "Le numéro de vol est obligatoire")
    public String numero;

    @Min(value = 1, message = "Le nombre de sièges doit être >= 1")
    public int nombreSiegesDispo;
}