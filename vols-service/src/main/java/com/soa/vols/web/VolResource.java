package com.soa.vols.web;

import com.soa.vols.model.Reservation;
import com.soa.vols.model.Vol;
import com.soa.vols.service.VolService;
import io.quarkus.hibernate.orm.panache.PanacheQuery;
import jakarta.annotation.security.PermitAll;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.enums.SchemaType;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponseSchema;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDate;

@Path("/api/v1")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class VolResource {

    public record Demande(@Min(value = 1, message = "places doit être >= 1") int places) {}

    public record Modification(
            @NotNull @Pattern(regexp = "[A-Z]{3}", message = "origine : 3 lettres") String origine,
            @NotNull @Pattern(regexp = "[A-Z]{3}", message = "destination : 3 lettres") String destination,
            @Min(value = 1, message = "nombreSieges doit être >= 1") int nombreSieges,
            @NotNull @PositiveOrZero(message = "Le prix doit être >= 0") BigDecimal prix) {}

    @Inject
    VolService service;

    @Tag(name = "Vols")
    @Operation(summary = "Lister les vols (paginé, filtre par date)")
    @APIResponse(responseCode = "200", description = "Page de vols ; total dans X-Total-Count",
            content = @Content(schema = @Schema(type = SchemaType.ARRAY, implementation = Vol.class)))
    @APIResponse(responseCode = "400", ref = "RequeteInvalide")
    @GET @Path("vols") @PermitAll
    public Response lister(@QueryParam("date") LocalDate date,
                           @QueryParam("page") @DefaultValue("0") @Min(0) int page,
                           @QueryParam("size") @DefaultValue("20") @Min(1) @Max(100) int size) {
        PanacheQuery<?> q = service.lister(date);
        long total = q.count();
        return Response.ok(q.page(page, size).list()).header("X-Total-Count", total)
                .header("X-Page", page).header("X-Size", size).build();
    }

    @Tag(name = "Vols")
    @Operation(summary = "Lire un vol daté (renvoie son ETag)")
    @APIResponseSchema(value = Vol.class, responseCode = "200", responseDescription = "Vol trouvé")
    @APIResponse(responseCode = "304", description = "If-None-Match à jour : représentation inchangée")
    @APIResponse(responseCode = "404", ref = "Introuvable")
    @GET @Path("vols/{numero}/{date}") @PermitAll
    public Response trouver(@PathParam("numero") String numero, @PathParam("date") LocalDate date,
                            @HeaderParam("If-None-Match") String ifNoneMatch) {
        Vol vol = service.trouver(numero, date);
        if (("\"" + vol.etag() + "\"").equals(ifNoneMatch)) {
            return Response.notModified(vol.etag()).build();
        }
        return Response.ok(vol).tag(vol.etag()).build();
    }

    @Tag(name = "Vols")
    @Operation(summary = "Créer un vol")
    @APIResponseSchema(value = Vol.class, responseCode = "201", responseDescription = "Créé ; URI dans l'en-tête Location")
    @APIResponse(responseCode = "400", ref = "RequeteInvalide")
    @APIResponse(responseCode = "409", ref = "Conflit")
    @APIResponse(responseCode = "422", ref = "RegleMetier")
    @POST @Path("vols") @RolesAllowed("ADMIN")
    public Response creer(@NotNull @Valid Vol vol) {
        Vol cree = service.creer(vol);
        return Response.created(URI.create("/api/v1/vols/" + cree.numero + "/" + cree.dateDepart))
                .entity(cree).tag(cree.etag()).build();
    }

    @Tag(name = "Vols")
    @Operation(summary = "Remplacer un vol (If-Match obligatoire)")
    @APIResponseSchema(value = Vol.class, responseCode = "200", responseDescription = "Vol modifié ; nouvel ETag")
    @APIResponse(responseCode = "400", ref = "RequeteInvalide")
    @APIResponse(responseCode = "404", ref = "Introuvable")
    @APIResponse(responseCode = "409", ref = "Conflit")
    @APIResponse(responseCode = "412", ref = "VersionPerimee")
    @APIResponse(responseCode = "428", ref = "VersionManquante")
    @PUT @Path("vols/{numero}/{date}") @RolesAllowed("ADMIN")
    public Response modifier(@PathParam("numero") String numero, @PathParam("date") LocalDate date,
                             @HeaderParam("If-Match") String ifMatch, @NotNull @Valid Modification m) {
        Vol vol = service.modifier(numero, date, m.origine(), m.destination(), m.nombreSieges(), m.prix(), ifMatch);
        return Response.ok(vol).tag(vol.etag()).build();
    }

    @Tag(name = "Vols")
    @Operation(summary = "Supprimer un vol sans historique")
    @APIResponse(responseCode = "204", description = "Supprimé")
    @APIResponse(responseCode = "404", ref = "Introuvable")
    @APIResponse(responseCode = "409", ref = "Conflit")
    @DELETE @Path("vols/{numero}/{date}") @RolesAllowed("ADMIN")
    public void supprimer(@PathParam("numero") String numero, @PathParam("date") LocalDate date) {
        service.supprimer(numero, date);
    }

    // Réservé à l'orchestrateur : c'est lui qui rembourse les clients concernés
    @Tag(name = "Interne (orchestrateur)")
    @Operation(summary = "Annuler un vol pour tous (idempotent)")
    @APIResponse(responseCode = "200", description = "Vol annulé")
    @APIResponse(responseCode = "404", ref = "Introuvable")
    @APIResponse(responseCode = "409", ref = "Conflit")
    @PUT @Path("vols/{numero}/{date}/annulation") @RolesAllowed("SERVICE")
    public Vol annulerVol(@PathParam("numero") String numero, @PathParam("date") LocalDate date) {
        return service.annulerVol(numero, date);
    }

    @Tag(name = "Interne (orchestrateur)")
    @Operation(summary = "Réserver des sièges (idempotent par référence)")
    @APIResponse(responseCode = "200", description = "Réservation enregistrée, ou déjà connue")
    @APIResponse(responseCode = "400", ref = "RequeteInvalide")
    @APIResponse(responseCode = "404", ref = "Introuvable")
    @APIResponse(responseCode = "409", ref = "Conflit")
    @APIResponse(responseCode = "422", ref = "RegleMetier")
    @PUT @Path("vols/{numero}/{date}/reservations/{reference}") @RolesAllowed("SERVICE")
    public Confirmation reserver(@PathParam("numero") String numero, @PathParam("date") LocalDate date,
                                 @PathParam("reference") String reference, @NotNull @Valid Demande d) {
        Reservation r = service.reserver(numero, date, reference, d.places());
        Vol vol = service.trouver(numero, date);
        return new Confirmation(r.reference, r.montant, vol.origine, vol.destination);
    }

    public record Confirmation(String reference, BigDecimal montant, String origine, String destination) {}

    @Tag(name = "Interne (orchestrateur)")
    @Operation(summary = "Compensation : libérer les sièges (idempotent)")
    @APIResponse(responseCode = "200", description = "Annulée, ou référence bloquée si inconnue")
    @PUT @Path("reservations/{reference}/annulation") @RolesAllowed("SERVICE")
    public Reservation annuler(@PathParam("reference") String reference) {
        return service.annulerReservation(reference);
    }
}
