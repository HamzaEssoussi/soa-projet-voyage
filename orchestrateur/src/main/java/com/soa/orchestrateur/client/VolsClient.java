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
@RegisterProvider(AuthentificationService.class)
public interface VolsClient {

    record Demande(int places) {}
    record Confirmation(String reference, BigDecimal montant, String origine, String destination) {}

    @PUT @Path("vols/{numero}/{date}/reservations/{reference}")
    Confirmation reserver(@PathParam("numero") String numero, @PathParam("date") String date,
                          @PathParam("reference") String reference, Demande d);

    @PUT @Path("reservations/{reference}/annulation")
    void annuler(@PathParam("reference") String reference);

    @PUT @Path("vols/{numero}/{date}/annulation")
    void annulerVol(@PathParam("numero") String numero, @PathParam("date") String date);
}
