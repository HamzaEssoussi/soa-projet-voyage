package com.soa.vols.resource;

import com.soa.vols.model.Vol;
import com.soa.vols.service.VolService;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import java.util.List;

@Path("/api/v1/vols")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@Tag(name = "Vols")
public class VolResource {

    @Inject
    VolService service;

    @GET
    @Operation(summary = "Lister tous les vols")
    public List<Vol> list() {
        return service.lister();
    }

    @GET
    @Path("{numero}")
    @Operation(summary = "Détail d'un vol")
    public Vol get(@PathParam("numero") String numero) {
        return service.trouver(numero);
    }

    @POST
    @Operation(summary = "Créer un vol")
    public Response create(@Valid Vol v) {
        Vol created = service.creer(v);
        return Response.status(201).entity(created).build();
    }

    @PUT
    @Path("{numero}")
    @Operation(summary = "Modifier un vol")
    public Vol update(@PathParam("numero") String numero, @Valid Vol v) {
        return service.modifier(numero, v);
    }

    @DELETE
    @Path("{numero}")
    @Operation(summary = "Supprimer un vol")
    public Response delete(@PathParam("numero") String numero) {
        service.supprimer(numero);
        return Response.noContent().build();
    }

    @POST
    @Path("{numero}/reserver")
    @Operation(summary = "Réserver des places. 409 si plus de sièges")
    public Vol reserver(@PathParam("numero") String numero,
                        @QueryParam("nombre") @Min(1) int nombre) {
        return service.reserver(numero, nombre);
    }

    @POST
    @Path("{numero}/liberer")
    @Operation(summary = "Libérer des places (compensation)")
    public Vol liberer(@PathParam("numero") String numero,
                       @QueryParam("nombre") @Min(1) int nombre) {
        return service.liberer(numero, nombre);
    }
}