package com.soa.orchestrateur.service;

import com.soa.orchestrateur.model.Reservation;
import com.soa.orchestrateur.model.Statut;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.LocalDateTime;
import java.util.List;

/** Termine les sagas interrompues (service en panne ou orchestrateur redémarré). */
@ApplicationScoped
public class Reprise {

    @Inject ReservationService service;

    @Scheduled(every = "{reprise.intervalle}", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void reprendre() {
        List<Reservation> aTerminer = QuarkusTransaction.requiringNew().call(() ->
                Reservation.<Reservation>list("statut", Statut.ANNULATION_EN_COURS));
        aTerminer.forEach(r -> service.synchroniser(r.id));

        List<Reservation> abandonnees = QuarkusTransaction.requiringNew().call(() ->
                Reservation.<Reservation>list("statut = ?1 and majLe < ?2", Statut.EN_COURS, LocalDateTime.now().minusMinutes(2)));
        abandonnees.forEach(r -> service.compenser(r.id, 503, "Réservation interrompue"));
    }
}
