package com.soa.paiement.service;

import com.soa.paiement.model.Compte;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.WebApplicationException;

import java.util.List;

/** Logique métier du service paiement (la ressource REST ne fait que de l'HTTP). */
@ApplicationScoped
public class CompteService {

    public List<Compte> lister() {
        return Compte.listAll();
    }

    public Compte trouver(String numero) {
        Compte c = Compte.findById(numero);
        if (c == null) {
            throw new NotFoundException("Compte " + numero + " introuvable");
        }
        return c;
    }

    @Transactional
    public Compte creer(Compte data) {
        if (Compte.findById(data.numero) != null) {
            throw new WebApplicationException(
                    "Compte déjà existant : " + data.numero, 409);
        }
        data.persist();
        return data;
    }

    @Transactional
    public Compte modifier(String numero, Compte data) {
        Compte c = trouver(numero);
        c.solde = data.solde;
        return c;
    }

    @Transactional
    public void supprimer(String numero) {
        if (!Compte.deleteById(numero)) {
            throw new NotFoundException("Compte " + numero + " introuvable");
        }
    }

    /** Débit : retire du solde, 409 si solde insuffisant. */
    @Transactional
    public Compte debit(String numero, double montant) {
        Compte c = Compte.findById(numero, LockModeType.PESSIMISTIC_WRITE);
        if (c == null) {
            throw new NotFoundException("Compte " + numero + " introuvable");
        }
        if (c.solde < montant) {
            throw new WebApplicationException(
                    "Solde insuffisant (solde : " + c.solde
                            + ", demandé : " + montant + ")", 409);
        }
        c.solde -= montant;
        return c;
    }

    /** Crédit : ajoute au solde (remboursement compris). */
    @Transactional
    public Compte credit(String numero, double montant) {
        Compte c = trouver(numero);
        c.solde += montant;
        return c;
    }
}
