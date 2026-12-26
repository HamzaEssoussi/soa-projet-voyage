package com.soa.hotel.web;

import com.soa.hotel.model.Chambre;
import com.soa.hotel.model.Reservation;
import com.soa.hotel.service.ChambreService;
import jakarta.inject.Inject;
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

    @GET @Path("chambres")
    public List<Chambre> lister() {
        return service.lister();
    }

    @GET @Path("chambres/{id}")
    public Chambre trouver(@PathParam("id") Long id) {
        return service.trouver(id);
    }

    @GET @Path("chambres/{id}/disponibilite")
    public Disponibilite disponibilite(@PathParam("id") Long id, @QueryParam("dateArrivee") LocalDate arrivee,
                                       @QueryParam("dateDepart") LocalDate depart) {
        return new Disponibilite(id, arrivee, depart, service.disponibles(id, arrivee, depart));
    }

    @POST @Path("chambres")
    public Response creer(@NotNull @Valid Chambre chambre) {
        Chambre c = service.creer(chambre);
        return Response.created(URI.create("/api/v1/chambres/" + c.id)).entity(c).build();
    }

    @PUT @Path("chambres/{id}")
    public Chambre modifier(@PathParam("id") Long id, @NotNull @Valid Chambre chambre) {
        return service.modifier(id, chambre);
    }

    @DELETE @Path("chambres/{id}")
    public void supprimer(@PathParam("id") Long id) {
        service.supprimer(id);
    }

    @PUT @Path("chambres/{id}/retrait")
    public Chambre retirer(@PathParam("id") Long id) {
        return service.retirer(id);
    }

    @PUT @Path("chambres/{id}/reservations/{reference}")
    public Reservation reserver(@PathParam("id") Long id, @PathParam("reference") String reference,
                                @NotNull @Valid Demande d) {
        return service.reserver(id, reference, d.dateArrivee(), d.dateDepart(), d.nombre(), d.personnes());
    }

    @PUT @Path("reservations/{reference}/annulation")
    public Reservation annuler(@PathParam("reference") String reference) {
        return service.annuler(reference);
    }
}
