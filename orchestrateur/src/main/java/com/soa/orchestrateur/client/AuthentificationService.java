package com.soa.orchestrateur.client;

import jakarta.ws.rs.client.ClientRequestContext;
import jakarta.ws.rs.client.ClientRequestFilter;
import org.eclipse.microprofile.config.ConfigProvider;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** Ajoute les identifiants du compte technique à chaque appel sortant. */
public class AuthentificationService implements ClientRequestFilter {
    @Override
    public void filter(ClientRequestContext requete) {
        var config = ConfigProvider.getConfig();
        String identifiants = config.getValue("services.utilisateur", String.class) + ":"
                + config.getValue("services.mot-de-passe", String.class);
        requete.getHeaders().putSingle("Authorization",
                "Basic " + Base64.getEncoder().encodeToString(identifiants.getBytes(StandardCharsets.UTF_8)));
    }
}
