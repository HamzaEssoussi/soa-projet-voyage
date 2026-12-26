package com.soa.paiement.model;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
public class Paiement extends PanacheEntityBase {
    @Id
    public String reference;
    public String compteNumero;
    public BigDecimal montant = BigDecimal.ZERO;
    public BigDecimal montantRembourse = BigDecimal.ZERO;
    public LocalDateTime creeLe = LocalDateTime.now();
    public LocalDateTime majLe = LocalDateTime.now();
}
