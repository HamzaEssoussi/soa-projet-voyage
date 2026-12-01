package com.soa.hotelv2.resource;

import com.soa.hotelv2.dto.ReservationRequest;
import com.soa.hotelv2.model.Reservation;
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

/**
 * Ressource /api/v2/reservations.
 * Remplace les actions V1 "POST /chambres/{id}/reserver" et "POST /chambres/{id}/liberer" :
 * réserver = POST (création d'une réservation), annuler = DELETE (suppression de la réservation).
 */
@Path("/reservations")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@Tag(name = "Réservations")
public class ReservationResource {

    @Inject
    ReservationService service;

    @GET
    @Operation(summary = "Lister les réservations (filtre optionnel ?client=...)")
    public List<Reservation> lister(@QueryParam("client") String client) {
        return service.lister(client);
    }

    @GET
    @Path("{id}")
    @Operation(summary = "Récupérer une réservation")
    public Reservation trouver(@PathParam("id") Long id) {
        return service.trouver(id);
    }

    @POST
    @Operation(summary = "Réserver des chambres (404 chambre inconnue, 409 stock insuffisant)")
    public Response creer(@NotNull @Valid ReservationRequest req, @Context UriInfo uriInfo) {
        Reservation r = service.creer(req);
        URI location = uriInfo.getAbsolutePathBuilder().path(String.valueOf(r.id)).build();
        return Response.created(location).entity(r).build();
    }

    @DELETE
    @Path("{id}")
    @Operation(summary = "Annuler une réservation (les chambres redeviennent disponibles)")
    public Response annuler(@PathParam("id") Long id) {
        service.annuler(id);
        return Response.noContent().build();
    }
}
