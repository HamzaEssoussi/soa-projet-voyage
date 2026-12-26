package com.soa.orchestrateur.client;

import jakarta.ws.rs.client.ClientRequestContext;
import jakarta.ws.rs.client.ClientRequestFilter;
import org.jboss.logging.MDC;

public class PropagationCorrelation implements ClientRequestFilter {
    @Override
    public void filter(ClientRequestContext requete) {
        Object id = MDC.get("correlationId");
        if (id != null) {
            requete.getHeaders().putSingle("X-Correlation-ID", id.toString());
        }
    }
}
