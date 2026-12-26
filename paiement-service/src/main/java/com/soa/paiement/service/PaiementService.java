package com.soa.paiement.service;

import com.soa.paiement.model.Compte;
import com.soa.paiement.model.Paiement;
import io.quarkus.hibernate.orm.panache.PanacheQuery;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.WebApplicationException;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@ApplicationScoped
public class PaiementService {

    public PanacheQuery<Compte> lister() {
        return Compte.find("order by numero");
    }

    public Compte trouver(String numero) {
        return exiger(Compte.findById(numero), numero);
    }

    @Transactional
    public Compte creer(Compte compte) {
        if (Compte.findById(compte.numero) != null) {
            throw erreur(409, "Ce numéro de compte est déjà utilisé");
        }
        compte.persist();
        return compte;
    }

    @Transactional
    public Compte modifier(String numero, Compte data, String ifMatch) {
        Compte compte = verrouiller(numero);
        verifierVersion(ifMatch, compte.etag());
        compte.solde = data.solde;
        return compte;
    }

    @Transactional
    public void supprimer(String numero) {
        Compte compte = verrouiller(numero);
        if (Paiement.count("compteNumero", numero) > 0) {
            throw erreur(409, "Ce compte a un historique de paiements");
        }
        compte.delete();
    }

    /** Débit idempotent : la même référence n'est débitée qu'une fois. */
    @Transactional
    public Paiement debiter(String reference, String numero, BigDecimal montant) {
        Compte compte = verrouiller(numero);
        Paiement p = Paiement.findById(reference);
        if (p != null) {
            if (numero.equals(p.compteNumero) && p.montant.compareTo(montant) == 0) {
                return p;
            }
            throw erreur(409, "Référence déjà utilisée ou annulée");
        }
        if (compte.solde.compareTo(montant) < 0) {
            throw erreur(409, "Solde insuffisant");
        }
        compte.solde = compte.solde.subtract(montant);
        p = new Paiement();
        p.reference = reference;
        p.compteNumero = numero;
        p.montant = montant;
        p.persist();
        return p;
    }

    /**
     * totalVoulu est le montant remboursé cumulé attendu (et non un ajout) :
     * répéter la demande ne crédite donc jamais deux fois.
     */
    @Transactional
    public Paiement rembourser(String reference, BigDecimal totalVoulu) {
        Paiement p = Paiement.findById(reference, LockModeType.PESSIMISTIC_WRITE);
        if (p == null) {
            p = new Paiement();
            p.reference = reference;
            p.persist();
            return p;
        }
        BigDecimal cible = totalVoulu.min(p.montant);
        BigDecimal aCrediter = cible.subtract(p.montantRembourse);
        if (aCrediter.signum() > 0) {
            Compte compte = verrouiller(p.compteNumero);
            compte.solde = compte.solde.add(aCrediter);
            p.montantRembourse = cible;
            p.majLe = LocalDateTime.now();
        }
        return p;
    }

    public Paiement paiement(String reference) {
        Paiement p = Paiement.findById(reference);
        if (p == null) {
            throw erreur(404, "Paiement introuvable");
        }
        return p;
    }

    private static Compte verrouiller(String numero) {
        return exiger(Compte.findById(numero, LockModeType.PESSIMISTIC_WRITE), numero);
    }

    private static Compte exiger(Compte compte, String numero) {
        if (compte == null) {
            throw erreur(404, "Compte " + numero + " introuvable");
        }
        return compte;
    }

    /** Appelé après le verrou : la comparaison et l'écriture sont donc atomiques. */
    private static void verifierVersion(String ifMatch, String etag) {
        if (ifMatch == null || ifMatch.isBlank()) {
            throw erreur(428, "En-tête If-Match obligatoire : lisez d'abord la ressource pour obtenir son ETag");
        }
        if (!ifMatch.equals("\"" + etag + "\"")) {
            throw erreur(412, "La ressource a changé depuis votre lecture : relisez-la puis recommencez");
        }
    }

    private static WebApplicationException erreur(int statut, String message) {
        return new WebApplicationException(message, statut);
    }
}
