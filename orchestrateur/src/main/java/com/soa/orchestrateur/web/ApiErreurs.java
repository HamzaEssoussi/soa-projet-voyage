package com.soa.orchestrateur.web;

import com.soa.orchestrateur.client.ServiceIndisponible;
import jakarta.ws.rs.ProcessingException;
import org.eclipse.microprofile.faulttolerance.exceptions.CircuitBreakerOpenException;
import io.quarkus.security.AuthenticationFailedException;
import io.quarkus.security.ForbiddenException;
import io.quarkus.security.UnauthorizedException;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import org.jboss.logging.Logger;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

import java.util.stream.Collectors;

/** Erreurs au format Problem Details (RFC 9457). Aucun détail interne n'est exposé. */
public class ApiErreurs {

    private static final Logger LOG = Logger.getLogger(ApiErreurs.class);

    public record Probleme(String type, String title, int status, String detail, String instance) {}

    public static Response probleme(int status, String detail, String instance) {
        var statut = Response.Status.fromStatusCode(status);
        String titre = statut != null ? statut.getReasonPhrase()
                : status == 428 ? "Precondition Required" : "Unprocessable Content";
        return Response.status(status).type("application/problem+json")
                .entity(new Probleme("about:blank", titre, status, detail, instance)).build();
    }

    @ServerExceptionMapper
    public Response http(WebApplicationException e, UriInfo uri) {
        return probleme(e.getResponse().getStatus(), e.getMessage(), uri.getPath());
    }

    @ServerExceptionMapper
    public Response validation(ConstraintViolationException e, UriInfo uri) {
        String detail = e.getConstraintViolations().stream().map(ConstraintViolation::getMessage)
                .sorted().collect(Collectors.joining("; "));
        return probleme(400, detail, uri.getPath());
    }

    @ServerExceptionMapper
    public Response format(MismatchedInputException e, UriInfo uri) {
        return probleme(400, "Corps de requête invalide (dates au format AAAA-MM-JJ)", uri.getPath());
    }

    @ServerExceptionMapper({ProcessingException.class, ServiceIndisponible.class, CircuitBreakerOpenException.class})
    public Response indisponible(RuntimeException e, UriInfo uri) {
        return probleme(503, "Service partenaire indisponible, réessayez plus tard", uri.getPath());
    }

    // Sans ces deux règles, le "catch-all" ci-dessous transformerait un refus d'accès en 500
    @ServerExceptionMapper({UnauthorizedException.class, AuthenticationFailedException.class})
    public Response nonAuthentifie(RuntimeException e, UriInfo uri) {
        Response r = probleme(401, "Authentification requise", uri.getPath());
        return Response.fromResponse(r).header("WWW-Authenticate", "Basic realm=\"soa\"").build();
    }

    @ServerExceptionMapper
    public Response interdit(ForbiddenException e, UriInfo uri) {
        return probleme(403, "Accès refusé pour ce rôle", uri.getPath());
    }

    @ServerExceptionMapper
    public Response inattendue(Exception e, UriInfo uri) {
        LOG.error("Erreur inattendue", e);
        return probleme(500, "Erreur interne", uri.getPath());
    }
}
