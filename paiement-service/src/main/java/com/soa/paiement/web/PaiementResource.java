package com.soa.paiement.web;

import com.soa.paiement.model.Compte;
import com.soa.paiement.model.Paiement;
import com.soa.paiement.service.PaiementService;
import io.quarkus.hibernate.orm.panache.PanacheQuery;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.ConfigProvider;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.enums.SchemaType;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponseSchema;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import java.math.BigDecimal;
import java.net.URI;

@Path("/api/v1")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class PaiementResource {

    public record Debit(@NotBlank(message = "Le compte est obligatoire") String compte,
                        @NotNull @Positive(message = "Le montant doit être > 0") @Digits(integer = 10, fraction = 2) BigDecimal montant) {}

    public record Remboursement(@NotNull @PositiveOrZero(message = "Le montant doit être >= 0") BigDecimal montant) {}

    @Inject
    PaiementService service;

    @Inject
    SecurityIdentity identite;

    @Tag(name = "Comptes")
    @Operation(summary = "Lister les comptes (paginé)")
    @APIResponse(responseCode = "200", description = "Page de comptes ; total dans X-Total-Count",
            content = @Content(schema = @Schema(type = SchemaType.ARRAY, implementation = Compte.class)))
    @APIResponse(responseCode = "400", ref = "RequeteInvalide")
    @GET @Path("comptes") @RolesAllowed("ADMIN")
    public Response lister(@QueryParam("page") @DefaultValue("0") @Min(0) int page,
                           @QueryParam("size") @DefaultValue("20") @Min(1) @Max(100) int size) {
        PanacheQuery<?> q = service.lister();
        long total = q.count();
        return Response.ok(q.page(page, size).list()).header("X-Total-Count", total)
                .header("X-Page", page).header("X-Size", size).build();
    }

    /** Un client ne voit que son propre compte (contrôle au niveau de l'objet). */
    @Tag(name = "Comptes")
    @Operation(summary = "Lire un compte (renvoie son ETag)")
    @APIResponseSchema(value = Compte.class, responseCode = "200", responseDescription = "Compte trouvé")
    @APIResponse(responseCode = "304", description = "If-None-Match à jour : représentation inchangée")
    @APIResponse(responseCode = "404", ref = "Introuvable")
    @GET @Path("comptes/{numero}") @RolesAllowed({"ADMIN", "CLIENT"})
    public Response trouver(@PathParam("numero") String numero, @HeaderParam("If-None-Match") String ifNoneMatch) {
        if (!identite.hasRole("ADMIN") && !numero.equals(ConfigProvider.getConfig()
                .getOptionalValue("securite.compte-de." + identite.getPrincipal().getName(), String.class)
                .orElse(null))) {
            throw new WebApplicationException("Compte " + numero + " introuvable", 404);
        }
        Compte c = service.trouver(numero);
        if (("\"" + c.etag() + "\"").equals(ifNoneMatch)) {
            return Response.notModified(c.etag()).build();
        }
        return Response.ok(c).tag(c.etag()).build();
    }

    @Tag(name = "Comptes")
    @Operation(summary = "Créer un compte")
    @APIResponseSchema(value = Compte.class, responseCode = "201", responseDescription = "Créé ; URI dans l'en-tête Location")
    @APIResponse(responseCode = "400", ref = "RequeteInvalide")
    @APIResponse(responseCode = "409", ref = "Conflit")
    @POST @Path("comptes") @RolesAllowed("ADMIN")
    public Response creer(@NotNull @Valid Compte compte) {
        Compte c = service.creer(compte);
        return Response.created(URI.create("/api/v1/comptes/" + c.numero)).entity(c).build();
    }

    @Tag(name = "Comptes")
    @Operation(summary = "Remplacer un compte (If-Match obligatoire)")
    @APIResponseSchema(value = Compte.class, responseCode = "200", responseDescription = "Compte modifié ; nouvel ETag")
    @APIResponse(responseCode = "400", ref = "RequeteInvalide")
    @APIResponse(responseCode = "404", ref = "Introuvable")
    @APIResponse(responseCode = "412", ref = "VersionPerimee")
    @APIResponse(responseCode = "428", ref = "VersionManquante")
    @PUT @Path("comptes/{numero}") @RolesAllowed("ADMIN")
    public Response modifier(@PathParam("numero") String numero, @HeaderParam("If-Match") String ifMatch,
                             @NotNull @Valid Compte compte) {
        Compte c = service.modifier(numero, compte, ifMatch);
        return Response.ok(c).tag(c.etag()).build();
    }

    @Tag(name = "Comptes")
    @Operation(summary = "Supprimer un compte sans historique")
    @APIResponse(responseCode = "204", description = "Supprimé")
    @APIResponse(responseCode = "404", ref = "Introuvable")
    @APIResponse(responseCode = "409", ref = "Conflit")
    @DELETE @Path("comptes/{numero}") @RolesAllowed("ADMIN")
    public void supprimer(@PathParam("numero") String numero) {
        service.supprimer(numero);
    }

    @Tag(name = "Paiements")
    @Operation(summary = "Lire un paiement")
    @APIResponse(responseCode = "200", description = "Paiement trouvé")
    @APIResponse(responseCode = "404", ref = "Introuvable")
    @GET @Path("paiements/{reference}") @RolesAllowed({"ADMIN", "SERVICE"})
    public Paiement paiement(@PathParam("reference") String reference) {
        return service.paiement(reference);
    }

    @Tag(name = "Interne (orchestrateur)")
    @Operation(summary = "Débiter un compte (idempotent par référence)")
    @APIResponse(responseCode = "200", description = "Débit enregistré, ou déjà connu")
    @APIResponse(responseCode = "400", ref = "RequeteInvalide")
    @APIResponse(responseCode = "404", ref = "Introuvable")
    @APIResponse(responseCode = "409", ref = "Conflit")
    @PUT @Path("paiements/{reference}") @RolesAllowed("SERVICE")
    public Paiement debiter(@PathParam("reference") String reference, @NotNull @Valid Debit d) {
        return service.debiter(reference, d.compte(), d.montant());
    }

    @Tag(name = "Interne (orchestrateur)")
    @Operation(summary = "Compensation : fixer le total remboursé (idempotent)")
    @APIResponse(responseCode = "200", description = "Remboursé, ou référence bloquée si inconnue")
    @APIResponse(responseCode = "400", ref = "RequeteInvalide")
    @PUT @Path("paiements/{reference}/remboursement") @RolesAllowed("SERVICE")
    public Paiement rembourser(@PathParam("reference") String reference, @NotNull @Valid Remboursement r) {
        return service.rembourser(reference, r.montant());
    }
}
