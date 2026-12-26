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
@RegisterRestClient(configKey = "vols")
@RegisterProvider(ErreursDistantes.class)
@RegisterProvider(PropagationCorrelation.class)
public interface VolsClient {

    record Demande(LocalDate dateDepart, int places) {}
    record Confirmation(String reference, BigDecimal montant) {}

    @PUT @Path("vols/{numero}/reservations/{reference}")
    Confirmation reserver(@PathParam("numero") String numero, @PathParam("reference") String reference, Demande d);

    @PUT @Path("reservations/{reference}/annulation")
    void annuler(@PathParam("reference") String reference);

    @PUT @Path("vols/{numero}/annulation")
    void annulerVol(@PathParam("numero") String numero);
}
