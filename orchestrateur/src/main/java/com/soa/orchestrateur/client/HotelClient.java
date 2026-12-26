package com.soa.orchestrateur.client;

import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.rest.client.annotation.RegisterProvider;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

import java.math.BigDecimal;
import java.time.LocalDate;

@Path("/api/v1")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
@RegisterRestClient(configKey = "hotel")
@RegisterProvider(ErreursDistantes.class)
@RegisterProvider(PropagationCorrelation.class)
@RegisterProvider(AuthentificationService.class)
public interface HotelClient {

    record Demande(LocalDate dateArrivee, LocalDate dateDepart, int nombre, int personnes) {}
    record Confirmation(String reference, BigDecimal montant) {}

    @PUT @Path("chambres/{id}/reservations/{reference}")
    Confirmation reserver(@PathParam("id") Long id, @PathParam("reference") String reference, Demande d);

    @PUT @Path("reservations/{reference}/annulation")
    void annuler(@PathParam("reference") String reference);

    @PUT @Path("chambres/{id}/retrait")
    void retirer(@PathParam("id") Long id);
}
