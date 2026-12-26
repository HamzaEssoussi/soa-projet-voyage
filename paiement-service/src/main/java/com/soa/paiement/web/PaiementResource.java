package com.soa.paiement.web;

import com.soa.paiement.model.Compte;
import com.soa.paiement.model.Paiement;
import com.soa.paiement.service.PaiementService;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.math.BigDecimal;
import java.net.URI;
import java.util.List;

@Path("/api/v1")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class PaiementResource {

    public record Debit(@NotBlank(message = "Le compte est obligatoire") String compte,
                        @NotNull @Positive(message = "Le montant doit être > 0") @Digits(integer = 10, fraction = 2) BigDecimal montant) {}

    public record Remboursement(@NotNull @PositiveOrZero(message = "Le montant doit être >= 0") BigDecimal montant) {}

    @Inject
    PaiementService service;

    @GET @Path("comptes")
    public List<Compte> lister() {
        return service.lister();
    }

    @GET @Path("comptes/{numero}")
    public Compte trouver(@PathParam("numero") String numero) {
        return service.trouver(numero);
    }

    @POST @Path("comptes")
    public Response creer(@NotNull @Valid Compte compte) {
        Compte c = service.creer(compte);
        return Response.created(URI.create("/api/v1/comptes/" + c.numero)).entity(c).build();
    }

    @PUT @Path("comptes/{numero}")
    public Compte modifier(@PathParam("numero") String numero, @NotNull @Valid Compte compte) {
        return service.modifier(numero, compte);
    }

    @DELETE @Path("comptes/{numero}")
    public void supprimer(@PathParam("numero") String numero) {
        service.supprimer(numero);
    }

    @GET @Path("paiements/{reference}")
    public Paiement paiement(@PathParam("reference") String reference) {
        return service.paiement(reference);
    }

    @PUT @Path("paiements/{reference}")
    public Paiement debiter(@PathParam("reference") String reference, @NotNull @Valid Debit d) {
        return service.debiter(reference, d.compte(), d.montant());
    }

    @PUT @Path("paiements/{reference}/remboursement")
    public Paiement rembourser(@PathParam("reference") String reference, @NotNull @Valid Remboursement r) {
        return service.rembourser(reference, r.montant());
    }
}
