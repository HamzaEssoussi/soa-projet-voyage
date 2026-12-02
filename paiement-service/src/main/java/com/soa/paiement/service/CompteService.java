package com.soa.paiement.service;

import com.mongodb.ErrorCategory;
import com.mongodb.MongoWriteException;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import com.soa.paiement.model.Compte;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import org.bson.Document;
import org.bson.types.Decimal128;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Updates.set;

@ApplicationScoped
public class CompteService {

    private final MongoCollection<Document> comptes;

    @Inject
    public CompteService(MongoClient mongoClient, @ConfigProperty(name = "quarkus.mongodb.database") String database) {
        comptes = mongoClient.getDatabase(database).getCollection("comptes");
    }

    public List<Compte> lister() {
        return comptes.find().map(CompteService::depuisDocument).into(new ArrayList<>());
    }

    public Compte trouver(String numero) {
        Document document = comptes.find(eq("_id", numero)).first();
        if (document == null) {
            throw compteIntrouvable(numero);
        }
        return depuisDocument(document);
    }

    public Compte creer(Compte compte) {
        if (compte == null || compte.numero() == null || compte.numero().isBlank()
                || compte.numero().equals(".") || compte.numero().equals("..")) {
            throw new BadRequestException("Le numéro de compte doit être un segment d'URL valide");
        }

        Decimal128 solde = convertirSolde(compte.solde());
        try {
            comptes.insertOne(new Document("_id", compte.numero()).append("solde", solde));
        } catch (MongoWriteException e) {
            if (e.getError().getCategory() == ErrorCategory.DUPLICATE_KEY) {
                throw new WebApplicationException("Ce numéro de compte est déjà utilisé", Response.Status.CONFLICT);
            }
            throw e;
        }
        return new Compte(compte.numero(), solde.bigDecimalValue());
    }

    public Compte modifier(String numero, Compte compte) {
        if (compte == null) {
            throw new BadRequestException("Le solde est obligatoire");
        }
        if (compte.numero() != null && !numero.equals(compte.numero())) {
            throw new BadRequestException("Le numéro du compte ne peut pas être modifié");
        }

        Decimal128 solde = convertirSolde(compte.solde());
        if (comptes.updateOne(eq("_id", numero), set("solde", solde)).getMatchedCount() == 0) {
            throw compteIntrouvable(numero);
        }
        return new Compte(numero, solde.bigDecimalValue());
    }

    public void supprimer(String numero) {
        if (comptes.deleteOne(eq("_id", numero)).getDeletedCount() == 0) {
            throw compteIntrouvable(numero);
        }
    }

    private static Compte depuisDocument(Document document) {
        return new Compte(document.getString("_id"), document.get("solde", Decimal128.class).bigDecimalValue());
    }

    private static Decimal128 convertirSolde(BigDecimal solde) {
        if (solde == null || solde.signum() < 0) {
            throw new BadRequestException("Le solde est obligatoire et doit être positif ou nul");
        }
        try {
            return new Decimal128(solde);
        } catch (NumberFormatException e) {
            throw new BadRequestException("Le solde dépasse la précision ou la plage de Decimal128");
        }
    }

    private static NotFoundException compteIntrouvable(String numero) {
        return new NotFoundException("Compte " + numero + " introuvable");
    }
}
