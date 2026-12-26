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

    @GET @Path("comptes") @RolesAllowed("ADMIN")
    public Response lister(@QueryParam("page") @DefaultValue("0") @Min(0) int page,
                           @QueryParam("size") @DefaultValue("20") @Min(1) @Max(100) int size) {
        PanacheQuery<?> q = service.lister();
        long total = q.count();
        return Response.ok(q.page(page, size).list()).header("X-Total-Count", total)
                .header("X-Page", page).header("X-Size", size).build();
    }

    /** Un client ne voit que son propre compte (contrôle au niveau de l'objet). */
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

    @POST @Path("comptes") @RolesAllowed("ADMIN")
    public Response creer(@NotNull @Valid Compte compte) {
        Compte c = service.creer(compte);
        return Response.created(URI.create("/api/v1/comptes/" + c.numero)).entity(c).build();
    }

    @PUT @Path("comptes/{numero}") @RolesAllowed("ADMIN")
    public Response modifier(@PathParam("numero") String numero, @HeaderParam("If-Match") String ifMatch,
                             @NotNull @Valid Compte compte) {
        Compte c = service.modifier(numero, compte, ifMatch);
        return Response.ok(c).tag(c.etag()).build();
    }

    @DELETE @Path("comptes/{numero}") @RolesAllowed("ADMIN")
    public void supprimer(@PathParam("numero") String numero) {
        service.supprimer(numero);
    }

    @GET @Path("paiements/{reference}") @RolesAllowed({"ADMIN", "SERVICE"})
    public Paiement paiement(@PathParam("reference") String reference) {
        return service.paiement(reference);
    }

    @PUT @Path("paiements/{reference}") @RolesAllowed("SERVICE")
    public Paiement debiter(@PathParam("reference") String reference, @NotNull @Valid Debit d) {
        return service.debiter(reference, d.compte(), d.montant());
    }

    @PUT @Path("paiements/{reference}/remboursement") @RolesAllowed("SERVICE")
    public Paiement rembourser(@PathParam("reference") String reference, @NotNull @Valid Remboursement r) {
        return service.rembourser(reference, r.montant());
    }
}
