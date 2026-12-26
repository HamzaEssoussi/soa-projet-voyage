package com.soa.orchestrateur.client;

/** Refus explicite d'un service (4xx) : inutile de réessayer. */
public class ErreurMetier extends RuntimeException {
    public final int statut;

    public ErreurMetier(int statut, String message) {
        super(message);
        this.statut = statut;
    }
}
