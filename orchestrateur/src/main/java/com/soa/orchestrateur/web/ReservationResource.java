package com.soa.orchestrateur.web;

import com.soa.orchestrateur.client.ErreurMetier;
import com.soa.orchestrateur.model.Reservation;
import com.soa.orchestrateur.model.Statut;
import com.soa.orchestrateur.service.ReservationService;
import com.soa.orchestrateur.service.ReservationService.Element;
import io.quarkus.hibernate.orm.panache.PanacheQuery;
import io.quarkus.security.ForbiddenException;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.ConfigProvider;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.enums.SchemaType;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponseSchema;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import java.net.URI;
import java.time.LocalDate;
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
            @Min(1) @Max(5) int chambres,
            // facultatifs : aller-retour
            @Pattern(regexp = "[A-Za-z0-9]{1,10}") String numeroVolRetour,
            LocalDate dateVolRetour) {}

    public record DemandeAnnulation(@NotNull(message = "element : VOL, HOTEL ou TOUT") Element element) {}

    @Inject ReservationService service;
    @Inject SecurityIdentity identite;

    @Tag(name = "Réservations")
    @Operation(summary = "Réserver vol(s) + hôtel + paiement (saga)")
    @APIResponseSchema(value = Reservation.class, responseCode = "201", responseDescription = "Confirmée ; URI dans l'en-tête Location")
    @APIResponse(responseCode = "202", description = "Résultat pas encore définitif : consulter Location")
    @APIResponse(responseCode = "400", ref = "RequeteInvalide")
    @APIResponse(responseCode = "404", ref = "Introuvable")
    @APIResponse(responseCode = "409", ref = "Conflit")
    @APIResponse(responseCode = "422", ref = "RegleMetier")
    @APIResponse(responseCode = "503", ref = "Indisponible")
    @POST @Path("reservations") @RolesAllowed({"CLIENT", "ADMIN"})
    public Response reserver(@HeaderParam("Idempotency-Key") @NotBlank(message = "En-tête Idempotency-Key obligatoire")
                             @Size(max = 64) String cle,
                             @NotNull @Valid DemandeReservation d) {
        if (!identite.hasRole("ADMIN") && !d.compte().equals(compteDuClient())) {
            throw new ForbiddenException("Ce compte ne vous appartient pas");
        }
        // La clé est propre à chaque utilisateur : deux clients peuvent choisir la même
        Reservation r = service.reserver(identite.getPrincipal().getName() + ":" + cle,
                new ReservationService.Demande(d.compte(), d.numeroVol(), d.dateVol(), d.places(), d.chambreId(),
                        d.dateArrivee(), d.dateDepart(), d.chambres(), d.numeroVolRetour(), d.dateVolRetour()));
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

    @Tag(name = "Réservations")
    @Operation(summary = "Lister ses réservations (paginé)")
    @APIResponse(responseCode = "200", description = "Page de réservations ; total dans X-Total-Count",
            content = @Content(schema = @Schema(type = SchemaType.ARRAY, implementation = Reservation.class)))
    @APIResponse(responseCode = "400", ref = "RequeteInvalide")
    @GET @Path("reservations") @RolesAllowed({"CLIENT", "ADMIN"})
    public Response lister(@QueryParam("compte") String compte,
                           @QueryParam("page") @DefaultValue("0") @Min(0) int page,
                           @QueryParam("size") @DefaultValue("20") @Min(1) @Max(100) int size) {
        // Un client ne voit que ses réservations, quel que soit le filtre demandé
        PanacheQuery<?> q = service.lister(identite.hasRole("ADMIN") ? compte : compteDuClient());
        long total = q.count();
        return Response.ok(q.page(page, size).list()).header("X-Total-Count", total)
                .header("X-Page", page).header("X-Size", size).build();
    }

    @Tag(name = "Réservations")
    @Operation(summary = "Lire une réservation et son état")
    @APIResponse(responseCode = "200", description = "Réservation trouvée")
    @APIResponse(responseCode = "404", ref = "Introuvable")
    @GET @Path("reservations/{id}") @RolesAllowed({"CLIENT", "ADMIN"})
    public Reservation trouver(@PathParam("id") String id) {
        return autorisee(id);
    }

    @Tag(name = "Réservations")
    @Operation(summary = "Annuler le vol, l'hôtel ou tout")
    @APIResponseSchema(value = Reservation.class, responseCode = "200", responseDescription = "Annulation effectuée et remboursée")
    @APIResponse(responseCode = "202", description = "Remboursement ou libération repris automatiquement")
    @APIResponse(responseCode = "400", ref = "RequeteInvalide")
    @APIResponse(responseCode = "404", ref = "Introuvable")
    @APIResponse(responseCode = "409", ref = "Conflit")
    @POST @Path("reservations/{id}/annulations") @RolesAllowed({"CLIENT", "ADMIN"})
    public Response annuler(@PathParam("id") String id, @NotNull @Valid DemandeAnnulation d) {
        autorisee(id);
        Reservation r = service.annuler(id, d.element());
        return r.statut == Statut.ANNULATION_EN_COURS ? Response.accepted(r).build() : Response.ok(r).build();
    }

    @Tag(name = "Partenaires")
    @Operation(summary = "Vol annulé par la compagnie : rembourse les clients")
    @APIResponse(responseCode = "200", description = "Nombre de réservations concernées")
    @APIResponse(responseCode = "404", ref = "Introuvable")
    @APIResponse(responseCode = "409", ref = "Conflit")
    @APIResponse(responseCode = "503", ref = "Indisponible")
    @POST @Path("vols/{numero}/{date}/annulation") @RolesAllowed({"PARTENAIRE_VOL", "ADMIN"})
    public Map<String, Integer> volAnnule(@PathParam("numero") String numero, @PathParam("date") LocalDate date) {
        return Map.of("reservationsConcernees", service.annulationPartenaire(numero, date, null));
    }

    @Tag(name = "Partenaires")
    @Operation(summary = "Chambre retirée par l'hôtelier : rembourse les clients")
    @APIResponse(responseCode = "200", description = "Nombre de réservations concernées")
    @APIResponse(responseCode = "404", ref = "Introuvable")
    @APIResponse(responseCode = "503", ref = "Indisponible")
    @POST @Path("chambres/{id}/retrait") @RolesAllowed({"PARTENAIRE_HOTEL", "ADMIN"})
    public Map<String, Integer> chambreRetiree(@PathParam("id") Long id) {
        return Map.of("reservationsConcernees", service.annulationPartenaire(null, null, id));
    }

    /** 404 (et non 403) pour ne pas révéler l'existence de la réservation d'un autre client. */
    private Reservation autorisee(String id) {
        Reservation r = service.trouver(id);
        if (!identite.hasRole("ADMIN") && !r.compte.equals(compteDuClient())) {
            throw new WebApplicationException("Réservation introuvable", 404);
        }
        return r;
    }

    private String compteDuClient() {
        return ConfigProvider.getConfig()
                .getOptionalValue("securite.compte-de." + identite.getPrincipal().getName(), String.class)
                .orElseThrow(() -> new ForbiddenException("Aucun compte associé à cet utilisateur"));
    }

    @ServerExceptionMapper
    public Response refus(ErreurMetier e) {
        return ApiErreurs.probleme(e.statut, e.getMessage(), null);
    }
}
