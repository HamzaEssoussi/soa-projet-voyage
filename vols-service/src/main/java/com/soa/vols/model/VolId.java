package com.soa.vols.model;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;

/** Un vol est identifié par son numéro ET sa date. */
public class VolId implements Serializable {
    public String numero;
    public LocalDate dateDepart;

    public VolId() {}

    public VolId(String numero, LocalDate dateDepart) {
        this.numero = numero;
        this.dateDepart = dateDepart;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof VolId v && Objects.equals(numero, v.numero) && Objects.equals(dateDepart, v.dateDepart);
    }

    @Override
    public int hashCode() {
        return Objects.hash(numero, dateDepart);
    }
}
