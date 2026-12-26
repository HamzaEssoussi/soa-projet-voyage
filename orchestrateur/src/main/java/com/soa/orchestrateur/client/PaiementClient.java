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
@RegisterRestClient(configKey = "paiement")
@RegisterProvider(ErreursDistantes.class)
@RegisterProvider(PropagationCorrelation.class)
@RegisterProvider(AuthentificationService.class)
public interface PaiementClient {

    record Debit(String compte, BigDecimal montant) {}
    record Remboursement(BigDecimal montant) {}
    record Etat(String reference, BigDecimal montantRembourse) {}

    @PUT @Path("paiements/{reference}")
    Etat debiter(@PathParam("reference") String reference, Debit d);

    @PUT @Path("paiements/{reference}/remboursement")
    Etat rembourser(@PathParam("reference") String reference, Remboursement r);
}
