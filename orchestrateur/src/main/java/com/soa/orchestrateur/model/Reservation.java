package com.soa.orchestrateur.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Journal de la saga : chaque étape est enregistrée pour pouvoir reprendre après une panne. */
@Entity
public class Reservation extends PanacheEntityBase {
    @Id
    public String id;
    @JsonIgnore public String cleIdempotence;
    @JsonIgnore public String empreinte;
    public String compte;
    public String numeroVol;
    public LocalDate dateVol;
    public int places;
    public String numeroVolRetour;   // null : aller simple
    public LocalDate dateVolRetour;
    public Long chambreId;
    public LocalDate dateArrivee;
    public LocalDate dateDepart;
    public int chambres;
    public BigDecimal prixVol = BigDecimal.ZERO;
    public BigDecimal prixHotel = BigDecimal.ZERO;
    @Enumerated(EnumType.STRING) public Statut statut = Statut.EN_COURS;
    public boolean annulerVol;
    public boolean annulerHotel;
    @JsonIgnore public boolean volLibere;
    @JsonIgnore public boolean hotelLibere;
    public BigDecimal remboursementDemande = BigDecimal.ZERO;
    @JsonIgnore public BigDecimal remboursementTraite = BigDecimal.ZERO;
    public BigDecimal montantRembourse = BigDecimal.ZERO;
    @JsonIgnore public Integer codeEchec;
    public String motifEchec;
    public LocalDateTime creeLe = LocalDateTime.now();
    public LocalDateTime majLe = LocalDateTime.now();

    public boolean resteAFaire() {
        return (annulerVol && !volLibere) || (annulerHotel && !hotelLibere)
                || remboursementDemande.compareTo(remboursementTraite) > 0;
    }

    public void recalculerStatut() {
        if (resteAFaire()) {
            statut = Statut.ANNULATION_EN_COURS;
        } else if (motifEchec != null) {
            statut = Statut.ECHOUEE;
        } else if (annulerVol && annulerHotel) {
            statut = Statut.ANNULEE;
        } else if (annulerVol || annulerHotel) {
            statut = Statut.PARTIELLEMENT_ANNULEE;
        } else {
            statut = Statut.CONFIRMEE;
        }
        majLe = LocalDateTime.now();
    }
}
