package com.soa.orchestrateur.client;

import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.rest.client.ext.ResponseExceptionMapper;

public class ErreursDistantes implements ResponseExceptionMapper<RuntimeException> {

    public record Probleme(String detail) {}

    @Override
    public RuntimeException toThrowable(Response reponse) {
        int statut = reponse.getStatus();
        if (statut >= 500) {
            return new ServiceIndisponible("Erreur " + statut + " du service distant");
        }
        String detail = null;
        try {
            detail = reponse.readEntity(Probleme.class).detail();
        } catch (RuntimeException e) {
            // réponse sans corps exploitable
        }
        return new ErreurMetier(statut, detail != null ? detail : "Demande refusée par le service distant");
    }
}
