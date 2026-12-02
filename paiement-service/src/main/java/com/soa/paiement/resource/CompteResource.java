package com.soa.paiement.resource;

import com.soa.paiement.model.Compte;
import com.soa.paiement.service.CompteService;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Path("/comptes")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class CompteResource {

    @Inject
    CompteService service;

    @GET
    public List<Compte> lister() {
        return service.lister();
    }

    @GET
    @Path("{numero}")
    public Compte trouver(@PathParam("numero") String numero) {
        return service.trouver(numero);
    }

    @POST
    public Response creer(Compte compte, @Context UriInfo uriInfo) {
        Compte cree = service.creer(compte);
        String numeroEncode = URLEncoder.encode(cree.numero(), StandardCharsets.UTF_8).replace("+", "%20");
        return Response.created(uriInfo.getAbsolutePathBuilder().path("{numero}").buildFromEncoded(numeroEncode))
                .entity(cree)
                .build();
    }

    @PUT
    @Path("{numero}")
    public Compte modifier(@PathParam("numero") String numero, Compte compte) {
        return service.modifier(numero, compte);
    }

    @DELETE
    @Path("{numero}")
    public Response supprimer(@PathParam("numero") String numero) {
        service.supprimer(numero);
        return Response.noContent().build();
    }
}
