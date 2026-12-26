package com.soa.paiement.model;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/**
 * Table "compte" : numero (clé fournie par le client) et solde.
 */
@Entity
public class Compte extends PanacheEntityBase {

    @Id
    @NotBlank(message = "Le numéro de compte est obligatoire")
    public String numero;

    @Min(value = 0, message = "Le solde doit être >= 0")
    public double solde;
}
