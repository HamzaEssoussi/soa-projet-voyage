package com.soa.hotel.web;

import com.soa.hotel.model.Chambre;
import com.soa.hotel.model.Reservation;
import com.soa.hotel.service.ChambreService;
import io.quarkus.hibernate.orm.panache.PanacheQuery;
import jakarta.annotation.security.PermitAll;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.constraints.Max;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

@Path("/api/v1")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class ChambreResource {

    public record Demande(@NotNull(message = "dateArrivee est obligatoire") LocalDate dateArrivee,
                          @NotNull(message = "dateDepart est obligatoire") LocalDate dateDepart,
                          @Min(value = 1, message = "nombre doit être >= 1") int nombre,
                          @Min(value = 1, message = "personnes doit être >= 1") int personnes) {}

    public record Disponibilite(Long chambreId, LocalDate dateArrivee, LocalDate dateDepart, int disponibles) {}

    @Inject
    ChambreService service;

    @GET @Path("chambres") @PermitAll
    public Response lister(@QueryParam("page") @DefaultValue("0") @Min(0) int page,
                           @QueryParam("size") @DefaultValue("20") @Min(1) @Max(100) int size) {
        PanacheQuery<?> q = service.lister();
        long total = q.count();
        return Response.ok(q.page(page, size).list()).header("X-Total-Count", total)
                .header("X-Page", page).header("X-Size", size).build();
    }

    @GET @Path("chambres/{id}") @PermitAll
    public Response trouver(@PathParam("id") Long id, @HeaderParam("If-None-Match") String ifNoneMatch) {
        Chambre c = service.trouver(id);
        if (("\"" + c.etag() + "\"").equals(ifNoneMatch)) {
            return Response.notModified(c.etag()).build();
        }
        return Response.ok(c).tag(c.etag()).build();
    }

    @GET @Path("chambres/{id}/disponibilite") @PermitAll
    public Disponibilite disponibilite(@PathParam("id") Long id, @QueryParam("dateArrivee") LocalDate arrivee,
                                       @QueryParam("dateDepart") LocalDate depart) {
        return new Disponibilite(id, arrivee, depart, service.disponibles(id, arrivee, depart));
    }

    @POST @Path("chambres") @RolesAllowed("ADMIN")
    public Response creer(@NotNull @Valid Chambre chambre) {
        Chambre c = service.creer(chambre);
        return Response.created(URI.create("/api/v1/chambres/" + c.id)).entity(c).build();
    }

    @PUT @Path("chambres/{id}") @RolesAllowed("ADMIN")
    public Response modifier(@PathParam("id") Long id, @HeaderParam("If-Match") String ifMatch,
                             @NotNull @Valid Chambre chambre) {
        Chambre c = service.modifier(id, chambre, ifMatch);
        return Response.ok(c).tag(c.etag()).build();
    }

    @DELETE @Path("chambres/{id}") @RolesAllowed("ADMIN")
    public void supprimer(@PathParam("id") Long id) {
        service.supprimer(id);
    }

    @PUT @Path("chambres/{id}/retrait") @RolesAllowed("SERVICE")
    public Chambre retirer(@PathParam("id") Long id) {
        return service.retirer(id);
    }

    @PUT @Path("chambres/{id}/reservations/{reference}") @RolesAllowed("SERVICE")
    public Reservation reserver(@PathParam("id") Long id, @PathParam("reference") String reference,
                                @NotNull @Valid Demande d) {
        return service.reserver(id, reference, d.dateArrivee(), d.dateDepart(), d.nombre(), d.personnes());
    }

    @PUT @Path("reservations/{reference}/annulation") @RolesAllowed("SERVICE")
    public Reservation annuler(@PathParam("reference") String reference) {
        return service.annuler(reference);
    }
}
