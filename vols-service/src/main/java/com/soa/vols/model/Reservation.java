package com.soa.vols.model;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
public class Reservation extends PanacheEntityBase {
    @Id
    public String reference;
    public String numeroVol;
    public LocalDate dateDepart;
    public int places;
    public BigDecimal montant = BigDecimal.ZERO;
    public boolean annulee;
}
