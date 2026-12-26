package com.soa.paiement.model;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

@Entity
public class Compte extends PanacheEntityBase {

    @Id
    @NotBlank(message = "Le numéro de compte est obligatoire")
    @Pattern(regexp = "[A-Za-z0-9-]{1,30}", message = "Numéro de compte invalide")
    public String numero;

    @NotNull(message = "Le solde est obligatoire")
    @PositiveOrZero(message = "Le solde doit être positif ou nul")
    @Digits(integer = 10, fraction = 2, message = "Solde : 2 décimales au maximum")
    public BigDecimal solde;

    /** Valeur de l'en-tête ETag : change dès que la représentation change. */
    public String etag() {
        return Integer.toHexString(java.util.Objects.hash(numero, solde.stripTrailingZeros()));
    }
}
