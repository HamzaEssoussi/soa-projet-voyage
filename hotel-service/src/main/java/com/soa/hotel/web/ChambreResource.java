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
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.enums.SchemaType;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponseSchema;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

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

    @Tag(name = "Chambres")
    @Operation(summary = "Lister les chambres (paginé)")
    @APIResponse(responseCode = "200", description = "Page de chambres ; total dans X-Total-Count",
            content = @Content(schema = @Schema(type = SchemaType.ARRAY, implementation = Chambre.class)))
    @APIResponse(responseCode = "400", ref = "RequeteInvalide")
    @GET @Path("chambres") @PermitAll
    public Response lister(@QueryParam("page") @DefaultValue("0") @Min(0) int page,
                           @QueryParam("size") @DefaultValue("20") @Min(1) @Max(100) int size) {
        PanacheQuery<?> q = service.lister();
        long total = q.count();
        return Response.ok(q.page(page, size).list()).header("X-Total-Count", total)
                .header("X-Page", page).header("X-Size", size).build();
    }

    @Tag(name = "Chambres")
    @Operation(summary = "Lire une chambre (renvoie son ETag)")
    @APIResponseSchema(value = Chambre.class, responseCode = "200", responseDescription = "Chambre trouvée")
    @APIResponse(responseCode = "304", description = "If-None-Match à jour : représentation inchangée")
    @APIResponse(responseCode = "404", ref = "Introuvable")
    @GET @Path("chambres/{id}") @PermitAll
    public Response trouver(@PathParam("id") Long id, @HeaderParam("If-None-Match") String ifNoneMatch) {
        Chambre c = service.trouver(id);
        if (("\"" + c.etag() + "\"").equals(ifNoneMatch)) {
            return Response.notModified(c.etag()).build();
        }
        return Response.ok(c).tag(c.etag()).build();
    }

    @Tag(name = "Chambres")
    @Operation(summary = "Nombre de chambres libres sur une période")
    @APIResponse(responseCode = "200", description = "Disponibilité sur la période")
    @APIResponse(responseCode = "400", ref = "RequeteInvalide")
    @APIResponse(responseCode = "404", ref = "Introuvable")
    @APIResponse(responseCode = "422", ref = "RegleMetier")
    @GET @Path("chambres/{id}/disponibilite") @PermitAll
    public Disponibilite disponibilite(@PathParam("id") Long id, @QueryParam("dateArrivee") LocalDate arrivee,
                                       @QueryParam("dateDepart") LocalDate depart) {
        return new Disponibilite(id, arrivee, depart, service.disponibles(id, arrivee, depart));
    }

    @Tag(name = "Chambres")
    @Operation(summary = "Créer une chambre")
    @APIResponseSchema(value = Chambre.class, responseCode = "201", responseDescription = "Créée ; URI dans l'en-tête Location")
    @APIResponse(responseCode = "400", ref = "RequeteInvalide")
    @POST @Path("chambres") @RolesAllowed("ADMIN")
    public Response creer(@NotNull @Valid Chambre chambre) {
        Chambre c = service.creer(chambre);
        return Response.created(URI.create("/api/v1/chambres/" + c.id)).entity(c).build();
    }

    @Tag(name = "Chambres")
    @Operation(summary = "Remplacer une chambre (If-Match obligatoire)")
    @APIResponseSchema(value = Chambre.class, responseCode = "200", responseDescription = "Chambre modifiée ; nouvel ETag")
    @APIResponse(responseCode = "400", ref = "RequeteInvalide")
    @APIResponse(responseCode = "404", ref = "Introuvable")
    @APIResponse(responseCode = "409", ref = "Conflit")
    @APIResponse(responseCode = "412", ref = "VersionPerimee")
    @APIResponse(responseCode = "428", ref = "VersionManquante")
    @PUT @Path("chambres/{id}") @RolesAllowed("ADMIN")
    public Response modifier(@PathParam("id") Long id, @HeaderParam("If-Match") String ifMatch,
                             @NotNull @Valid Chambre chambre) {
        Chambre c = service.modifier(id, chambre, ifMatch);
        return Response.ok(c).tag(c.etag()).build();
    }

    @Tag(name = "Chambres")
    @Operation(summary = "Supprimer une chambre sans historique")
    @APIResponse(responseCode = "204", description = "Supprimée")
    @APIResponse(responseCode = "404", ref = "Introuvable")
    @APIResponse(responseCode = "409", ref = "Conflit")
    @DELETE @Path("chambres/{id}") @RolesAllowed("ADMIN")
    public void supprimer(@PathParam("id") Long id) {
        service.supprimer(id);
    }

    @Tag(name = "Interne (orchestrateur)")
    @Operation(summary = "Retirer une chambre de la vente (idempotent)")
    @APIResponse(responseCode = "200", description = "Chambre retirée")
    @APIResponse(responseCode = "404", ref = "Introuvable")
    @PUT @Path("chambres/{id}/retrait") @RolesAllowed("SERVICE")
    public Chambre retirer(@PathParam("id") Long id) {
        return service.retirer(id);
    }

    @Tag(name = "Interne (orchestrateur)")
    @Operation(summary = "Réserver sur une période (idempotent par référence)")
    @APIResponse(responseCode = "200", description = "Réservation enregistrée, ou déjà connue")
    @APIResponse(responseCode = "400", ref = "RequeteInvalide")
    @APIResponse(responseCode = "404", ref = "Introuvable")
    @APIResponse(responseCode = "409", ref = "Conflit")
    @APIResponse(responseCode = "422", ref = "RegleMetier")
    @PUT @Path("chambres/{id}/reservations/{reference}") @RolesAllowed("SERVICE")
    public Reservation reserver(@PathParam("id") Long id, @PathParam("reference") String reference,
                                @NotNull @Valid Demande d) {
        return service.reserver(id, reference, d.dateArrivee(), d.dateDepart(), d.nombre(), d.personnes());
    }

    @Tag(name = "Interne (orchestrateur)")
    @Operation(summary = "Compensation : annuler une réservation (idempotent)")
    @APIResponse(responseCode = "200", description = "Annulée, ou référence bloquée si inconnue")
    @PUT @Path("reservations/{reference}/annulation") @RolesAllowed("SERVICE")
    public Reservation annuler(@PathParam("reference") String reference) {
        return service.annuler(reference);
    }
}
