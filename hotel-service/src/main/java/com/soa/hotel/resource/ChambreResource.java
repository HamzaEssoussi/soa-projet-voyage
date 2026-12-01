package com.soa.hotel.resource;

import com.soa.hotel.model.Chambre;
import com.soa.hotel.service.ChambreService;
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

@Path("/chambres")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@Tag(name = "Chambres")
public class ChambreResource {

    @Inject
    ChambreService service;

    @GET
    @Operation(summary = "Lister les chambres (filtre optionnel ?type=DOUBLE)")
    public List<Chambre> list(@QueryParam("type") String type) {
        return service.lister(type);
    }

    @GET
    @Path("{id}")
    @Operation(summary = "Récupérer une chambre")
    public Chambre get(@PathParam("id") Long id) {
        return service.trouver(id);
    }

    @POST
    @Operation(summary = "Créer une chambre")
    public Response create(@Valid Chambre chambre) {
        Chambre c = service.creer(chambre);
        return Response.created(UriBuilder.fromPath("/chambres/{id}").build(c.id))
                .entity(c).build();
    }

    @PUT
    @Path("{id}")
    @Operation(summary = "Modifier une chambre")
    public Chambre update(@PathParam("id") Long id, @Valid Chambre chambre) {
        return service.modifier(id, chambre);
    }

    @DELETE
    @Path("{id}")
    @Operation(summary = "Supprimer une chambre")
    public Response delete(@PathParam("id") Long id) {
        service.supprimer(id);
        return Response.noContent().build();
    }

    @POST
    @Path("{id}/reserver")
    @Operation(summary = "Réserver (décrémente nombreDispo). 409 si stock insuffisant")
    public Chambre reserver(@PathParam("id") Long id,
                            @QueryParam("nombre") @DefaultValue("1") @Min(1) int nombre) {
        return service.reserver(id, nombre);
    }

    @POST
    @Path("{id}/liberer")
    @Operation(summary = "Annuler une réservation (incrémente nombreDispo)")
    public Chambre liberer(@PathParam("id") Long id,
                           @QueryParam("nombre") @DefaultValue("1") @Min(1) int nombre) {
        return service.liberer(id, nombre);
    }
}
