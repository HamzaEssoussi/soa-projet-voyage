package com.soa.orchestrateur.web;

import org.jboss.logging.MDC;
import org.jboss.resteasy.reactive.server.ServerRequestFilter;
import org.jboss.resteasy.reactive.server.ServerResponseFilter;

import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerResponseContext;
import java.util.UUID;

/** X-Correlation-ID : permet de suivre une même demande dans les logs de tous les services. */
public class CorrelationFilter {

    private static final String EN_TETE = "X-Correlation-ID";

    @ServerRequestFilter
    public void entree(ContainerRequestContext requete) {
        String id = requete.getHeaderString(EN_TETE);
        if (id == null || !id.matches("[A-Za-z0-9-]{1,64}")) {
            id = UUID.randomUUID().toString();
        }
        requete.setProperty(EN_TETE, id);
        MDC.put("correlationId", id);
    }

    @ServerResponseFilter
    public void sortie(ContainerRequestContext requete, ContainerResponseContext reponse) {
        Object id = requete.getProperty(EN_TETE);
        if (id != null) {
            reponse.getHeaders().putSingle(EN_TETE, id);
        }
        MDC.remove("correlationId");
    }
}
