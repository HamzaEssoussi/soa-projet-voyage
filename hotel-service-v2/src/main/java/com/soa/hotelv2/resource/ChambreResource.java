package com.soa.hotelv2.resource;

import com.soa.hotelv2.model.Chambre;
import com.soa.hotelv2.model.Reservation;
import com.soa.hotelv2.service.ChambreService;
import com.soa.hotelv2.service.ReservationService;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import java.net.URI;
import java.util.List;

/** Ressource /api/v2/chambres : uniquement des noms dans l'URI, les verbes sont les méthodes HTTP. */
@Path("/chambres")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@Tag(name = "Chambres")
public class ChambreResource {

    @Inject
    ChambreService service;

    @Inject
    ReservationService reservationService;

    @GET
    @Operation(summary = "Lister les chambres (filtres optionnels ?type=DOUBLE&disponible=true)")
    public List<Chambre> lister(@QueryParam("type") String type,
                                @QueryParam("disponible") Boolean disponible) {
        return service.lister(type, disponible);
    }

    @GET
    @Path("{id}")
    @Operation(summary = "Récupérer une chambre")
    public Chambre trouver(@PathParam("id") Long id) {
        return service.trouver(id);
    }

    @POST
    @Operation(summary = "Créer une chambre (nombreDispo = nombreTotal)")
    public Response creer(@NotNull @Valid Chambre chambre, @Context UriInfo uriInfo) {
        Chambre c = service.creer(chambre);
        URI location = uriInfo.getAbsolutePathBuilder().path(String.valueOf(c.id)).build();
        return Response.created(location).entity(c).build();
    }

    @PUT
    @Path("{id}")
    @Operation(summary = "Modifier une chambre (409 si le stock total devient < chambres réservées)")
    public Chambre modifier(@PathParam("id") Long id, @NotNull @Valid Chambre chambre) {
        return service.modifier(id, chambre);
    }

    @DELETE
    @Path("{id}")
    @Operation(summary = "Supprimer une chambre (409 si elle a des réservations)")
    public Response supprimer(@PathParam("id") Long id) {
        service.supprimer(id);
        return Response.noContent().build();
    }

    @GET
    @Path("{id}/reservations")
    @Operation(summary = "Sous-ressource : réservations d'une chambre")
    public List<Reservation> reservations(@PathParam("id") Long id) {
        service.trouver(id); // 404 si la chambre n'existe pas
        return reservationService.listerParChambre(id);
    }
}
