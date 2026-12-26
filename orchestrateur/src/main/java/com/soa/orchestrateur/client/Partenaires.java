package com.soa.orchestrateur.client;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.ProcessingException;
import org.eclipse.microprofile.faulttolerance.Bulkhead;
import org.eclipse.microprofile.faulttolerance.CircuitBreaker;
import org.eclipse.microprofile.faulttolerance.Retry;
import org.eclipse.microprofile.rest.client.inject.RestClient;

import java.time.LocalDate;

/**
 * Seul point d'accès aux services distants. Les délais sont dans application.properties.
 * Retenter est sans risque : tous les appels sont des PUT idempotents.
 */
@ApplicationScoped
public class Partenaires {

    @Inject @RestClient VolsClient vols;
    @Inject @RestClient HotelClient hotel;
    @Inject @RestClient PaiementClient paiement;

    @Retry(maxRetries = 2, delay = 200, jitter = 100,
            retryOn = {ProcessingException.class, ServiceIndisponible.class})
    @CircuitBreaker(requestVolumeThreshold = 8, failureRatio = 0.5, delay = 5000,
            failOn = {ProcessingException.class, ServiceIndisponible.class})
    @Bulkhead(10)
    public VolsClient.Confirmation reserverVol(String numero, LocalDate date, String ref, VolsClient.Demande d) {
        return vols.reserver(numero, date.toString(), ref, d);
    }

    @Retry(maxRetries = 2, delay = 200, jitter = 100,
            retryOn = {ProcessingException.class, ServiceIndisponible.class})
    @CircuitBreaker(requestVolumeThreshold = 8, failureRatio = 0.5, delay = 5000,
            failOn = {ProcessingException.class, ServiceIndisponible.class})
    @Bulkhead(10)
    public void annulerReservationVol(String ref) {
        vols.annuler(ref);
    }

    @Retry(maxRetries = 2, delay = 200, jitter = 100,
            retryOn = {ProcessingException.class, ServiceIndisponible.class})
    @CircuitBreaker(requestVolumeThreshold = 8, failureRatio = 0.5, delay = 5000,
            failOn = {ProcessingException.class, ServiceIndisponible.class})
    @Bulkhead(10)
    public void annulerVol(String numero, LocalDate date) {
        vols.annulerVol(numero, date.toString());
    }

    @Retry(maxRetries = 2, delay = 200, jitter = 100,
            retryOn = {ProcessingException.class, ServiceIndisponible.class})
    @CircuitBreaker(requestVolumeThreshold = 8, failureRatio = 0.5, delay = 5000,
            failOn = {ProcessingException.class, ServiceIndisponible.class})
    @Bulkhead(10)
    public HotelClient.Confirmation reserverHotel(Long chambre, String ref, HotelClient.Demande d) {
        return hotel.reserver(chambre, ref, d);
    }

    @Retry(maxRetries = 2, delay = 200, jitter = 100,
            retryOn = {ProcessingException.class, ServiceIndisponible.class})
    @CircuitBreaker(requestVolumeThreshold = 8, failureRatio = 0.5, delay = 5000,
            failOn = {ProcessingException.class, ServiceIndisponible.class})
    @Bulkhead(10)
    public void annulerReservationHotel(String ref) {
        hotel.annuler(ref);
    }

    @Retry(maxRetries = 2, delay = 200, jitter = 100,
            retryOn = {ProcessingException.class, ServiceIndisponible.class})
    @CircuitBreaker(requestVolumeThreshold = 8, failureRatio = 0.5, delay = 5000,
            failOn = {ProcessingException.class, ServiceIndisponible.class})
    @Bulkhead(10)
    public void retirerChambre(Long chambre) {
        hotel.retirer(chambre);
    }

    @Retry(maxRetries = 2, delay = 200, jitter = 100,
            retryOn = {ProcessingException.class, ServiceIndisponible.class})
    @CircuitBreaker(requestVolumeThreshold = 8, failureRatio = 0.5, delay = 5000,
            failOn = {ProcessingException.class, ServiceIndisponible.class})
    @Bulkhead(10)
    public PaiementClient.Etat debiter(String ref, PaiementClient.Debit d) {
        return paiement.debiter(ref, d);
    }

    @Retry(maxRetries = 2, delay = 200, jitter = 100,
            retryOn = {ProcessingException.class, ServiceIndisponible.class})
    @CircuitBreaker(requestVolumeThreshold = 8, failureRatio = 0.5, delay = 5000,
            failOn = {ProcessingException.class, ServiceIndisponible.class})
    @Bulkhead(10)
    public PaiementClient.Etat rembourser(String ref, PaiementClient.Remboursement r) {
        return paiement.rembourser(ref, r);
    }
}
