package com.soa.paiement.resource;

import com.soa.paiement.model.Compte;
import com.soa.paiement.service.CompteService;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriBuilder;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import java.util.List;

@Path("/comptes")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@Tag(name = "Comptes")
public class CompteResource {

    @Inject
    CompteService service;

    @GET
    @Operation(summary = "Lister les comptes")
    public List<Compte> list() {
        return service.lister();
    }

    @GET
    @Path("{numero}")
    @Operation(summary = "Récupérer un compte")
    public Compte get(@PathParam("numero") String numero) {
        return service.trouver(numero);
    }

    @POST
    @Operation(summary = "Créer un compte")
    public Response create(@Valid Compte compte) {
        Compte c = service.creer(compte);
        return Response.created(UriBuilder.fromPath("/comptes/{numero}").build(c.numero))
                .entity(c).build();
    }

    @PUT
    @Path("{numero}")
    @Operation(summary = "Modifier un compte")
    public Compte update(@PathParam("numero") String numero, @Valid Compte compte) {
        return service.modifier(numero, compte);
    }

    @DELETE
    @Path("{numero}")
    @Operation(summary = "Supprimer un compte")
    public Response delete(@PathParam("numero") String numero) {
        service.supprimer(numero);
        return Response.noContent().build();
    }

    @POST
    @Path("{numero}/debit")
    @Operation(summary = "Débit du solde. 409 si solde insuffisant")
    public Compte debit(@PathParam("numero") String numero,
                        @QueryParam("montant") @DefaultValue("0") @Min(0) double montant) {
        return service.debit(numero, montant);
    }

    @POST
    @Path("{numero}/credit")
    @Operation(summary = "Crédit du solde (remboursement compris)")
    public Compte credit(@PathParam("numero") String numero,
                         @QueryParam("montant") @DefaultValue("0") @Min(0) double montant) {
        return service.credit(numero, montant);
    }
}
