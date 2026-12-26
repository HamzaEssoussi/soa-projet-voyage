package com.soa.orchestrateur.client;

/** Panne côté service (5xx) : le résultat est incertain. */
public class ServiceIndisponible extends RuntimeException {
    public ServiceIndisponible(String message) {
        super(message);
    }
}
