package com.soa.vols.service;

import com.soa.vols.model.Vol;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.NotFoundException;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.WebApplicationException;

import java.util.List;

@ApplicationScoped
public class VolService {

    public List<Vol> lister() {
        return Vol.listAll();
    }

    public Vol trouver(String numero) {
        List<Vol> list = Vol.list("numero = ?1", numero);
        if (list.isEmpty()) {
            throw new NotFoundException("Vol " + numero + " introuvable");
        }
        return list.get(0);
    }

    @Transactional
    public Vol creer(Vol v) {
        v.persist();
        return v;
    }

    @Transactional
    public Vol modifier(String numero, Vol v) {
        Vol existing = trouver(numero);
        existing.nombreSiegesDispo = v.nombreSiegesDispo;
        return existing;
    }

    @Transactional
    public void supprimer(String numero) {
        long count = Vol.delete("numero = ?1", numero);
        if (count == 0) {
            throw new NotFoundException("Vol " + numero + " introuvable");
        }
    }

    @Transactional
    public Vol reserver(String numero, int nombre) {
        List<Vol> list = Vol.list("numero = ?1", numero);
        if (list.isEmpty()) {
            throw new NotFoundException("Vol " + numero + " introuvable");
        }
        Vol v = list.get(0);
        if (v.nombreSiegesDispo < nombre) {
            throw new WebApplicationException(
                    "Plus de places disponibles (demandé : " + nombre
                            + ", disponible : " + v.nombreSiegesDispo + ")", 409);
        }
        v.nombreSiegesDispo -= nombre;
        return v;
    }

    @Transactional
    public Vol liberer(String numero, int nombre) {
        List<Vol> list = Vol.list("numero = ?1", numero);
        if (list.isEmpty()) {
            throw new NotFoundException("Vol " + numero + " introuvable");
        }
        Vol v = list.get(0);
        v.nombreSiegesDispo += nombre;
        return v;
    }
}