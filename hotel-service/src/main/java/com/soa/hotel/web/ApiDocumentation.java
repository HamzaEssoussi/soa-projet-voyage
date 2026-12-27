package com.soa.hotel.web;

import jakarta.ws.rs.core.Application;
import org.eclipse.microprofile.openapi.annotations.Components;
import org.eclipse.microprofile.openapi.annotations.OpenAPIDefinition;
import org.eclipse.microprofile.openapi.annotations.info.Info;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;

/** Informations OpenAPI et réponses d'erreur réutilisées par toutes les opérations. */
@OpenAPIDefinition(
        info = @Info(title = "Service Hôtel", version = "1.0.0", description = "Chambres, disponibilités et réservations par dates."),
        components = @Components(responses = {
                @APIResponse(name = "RequeteInvalide", description = "Format invalide ou champ manquant", content = @Content(
                        mediaType = "application/problem+json", schema = @Schema(implementation = ApiErreurs.Probleme.class))),
                @APIResponse(name = "Introuvable", description = "Ressource introuvable", content = @Content(
                        mediaType = "application/problem+json", schema = @Schema(implementation = ApiErreurs.Probleme.class))),
                @APIResponse(name = "Conflit", description = "Conflit avec l'état actuel (stock, solde, historique)", content = @Content(
                        mediaType = "application/problem+json", schema = @Schema(implementation = ApiErreurs.Probleme.class))),
                @APIResponse(name = "VersionPerimee", description = "ETag périmé : relire la ressource", content = @Content(
                        mediaType = "application/problem+json", schema = @Schema(implementation = ApiErreurs.Probleme.class))),
                @APIResponse(name = "RegleMetier", description = "Règle métier non respectée (dates, capacité, trajet)", content = @Content(
                        mediaType = "application/problem+json", schema = @Schema(implementation = ApiErreurs.Probleme.class))),
                @APIResponse(name = "VersionManquante", description = "En-tête If-Match absent", content = @Content(
                        mediaType = "application/problem+json", schema = @Schema(implementation = ApiErreurs.Probleme.class)))
        }))
public class ApiDocumentation extends Application {
}
