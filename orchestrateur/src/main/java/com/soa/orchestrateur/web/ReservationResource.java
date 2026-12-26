package com.soa.orchestrateur.web;

import com.soa.orchestrateur.client.ErreurMetier;
import com.soa.orchestrateur.model.Reservation;
import com.soa.orchestrateur.model.Statut;
import com.soa.orchestrateur.service.ReservationService;
import com.soa.orchestrateur.service.ReservationService.Element;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Path("/api/v1")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class ReservationResource {

    public record DemandeReservation(
            @NotBlank(message = "compte est obligatoire") @Size(max = 30) String compte,
            @NotBlank(message = "numeroVol est obligatoire") @Pattern(regexp = "[A-Za-z0-9]{1,10}") String numeroVol,
            @NotNull(message = "dateVol est obligatoire") LocalDate dateVol,
            @Min(1) @Max(9) int places,
            @NotNull(message = "chambreId est obligatoire") Long chambreId,
            @NotNull(message = "dateArrivee est obligatoire") LocalDate dateArrivee,
            @NotNull(message = "dateDepart est obligatoire") LocalDate dateDepart,
            @Min(1) @Max(5) int chambres) {}

    public record DemandeAnnulation(@NotNull(message = "element : VOL, HOTEL ou TOUT") Element element) {}

    @Inject ReservationService service;

    @POST @Path("reservations")
    public Response reserver(@HeaderParam("Idempotency-Key") @NotBlank(message = "En-tête Idempotency-Key obligatoire")
                             @Size(max = 100) String cle,
                             @NotNull @Valid DemandeReservation d) {
        Reservation r = service.reserver(cle, new ReservationService.Demande(d.compte(), d.numeroVol(),
                d.dateVol(), d.places(), d.chambreId(), d.dateArrivee(), d.dateDepart(), d.chambres()));
        URI location = URI.create("/api/v1/reservations/" + r.id);
        if (r.statut == Statut.ECHOUEE) {
            return ApiErreurs.probleme(r.codeEchec, r.motifEchec, location.toString());
        }
        // Résultat pas encore définitif : on ne l'annonce pas comme un succès
        if (r.statut == Statut.EN_COURS || r.statut == Statut.ANNULATION_EN_COURS) {
            return Response.accepted(r).location(location).build();
        }
        return Response.created(location).entity(r).build();
    }

    @GET @Path("reservations")
    public List<Reservation> lister(@QueryParam("compte") String compte) {
        return service.lister(compte);
    }

    @GET @Path("reservations/{id}")
    public Reservation trouver(@PathParam("id") String id) {
        return service.trouver(id);
    }

    @POST @Path("reservations/{id}/annulations")
    public Response annuler(@PathParam("id") String id, @NotNull @Valid DemandeAnnulation d) {
        Reservation r = service.annuler(id, d.element());
        return r.statut == Statut.ANNULATION_EN_COURS ? Response.accepted(r).build() : Response.ok(r).build();
    }

    @POST @Path("vols/{numero}/annulation")
    public Map<String, Integer> volAnnule(@PathParam("numero") String numero) {
        return Map.of("reservationsConcernees", service.annulationPartenaire(numero, null));
    }

    @POST @Path("chambres/{id}/retrait")
    public Map<String, Integer> chambreRetiree(@PathParam("id") Long id) {
        return Map.of("reservationsConcernees", service.annulationPartenaire(null, id));
    }

    @ServerExceptionMapper
    public Response refus(ErreurMetier e) {
        return ApiErreurs.probleme(e.statut, e.getMessage(), null);
    }
}
