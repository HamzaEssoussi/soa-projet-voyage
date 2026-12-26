package com.soa.vols.web;

import com.soa.vols.model.Reservation;
import com.soa.vols.model.Vol;
import com.soa.vols.service.VolService;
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
public class VolResource {

    public record Demande(@NotNull(message = "dateDepart est obligatoire") LocalDate dateDepart,
                          @Min(value = 1, message = "places doit être >= 1") int places) {}

    @Inject
    VolService service;

    @GET @Path("vols")
    public List<Vol> lister(@QueryParam("date") LocalDate date) {
        return service.lister(date);
    }

    @GET @Path("vols/{numero}")
    public Vol trouver(@PathParam("numero") String numero) {
        return service.trouver(numero);
    }

    @POST @Path("vols")
    public Response creer(@NotNull @Valid Vol vol) {
        Vol cree = service.creer(vol);
        return Response.created(URI.create("/api/v1/vols/" + cree.numero)).entity(cree).build();
    }

    @PUT @Path("vols/{numero}")
    public Vol modifier(@PathParam("numero") String numero, @NotNull @Valid Vol vol) {
        return service.modifier(numero, vol);
    }

    @DELETE @Path("vols/{numero}")
    public void supprimer(@PathParam("numero") String numero) {
        service.supprimer(numero);
    }

    @PUT @Path("vols/{numero}/annulation")
    public Vol annulerVol(@PathParam("numero") String numero) {
        return service.annulerVol(numero);
    }

    @PUT @Path("vols/{numero}/reservations/{reference}")
    public Reservation reserver(@PathParam("numero") String numero, @PathParam("reference") String reference,
                                @NotNull @Valid Demande d) {
        return service.reserver(numero, reference, d.dateDepart(), d.places());
    }

    @PUT @Path("reservations/{reference}/annulation")
    public Reservation annuler(@PathParam("reference") String reference) {
        return service.annulerReservation(reference);
    }
}
