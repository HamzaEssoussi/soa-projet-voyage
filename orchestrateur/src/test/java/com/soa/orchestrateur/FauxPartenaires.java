package com.soa.orchestrateur;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.quarkus.test.junit.QuarkusTestProfile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

/**
 * Simule vols, hôtel et paiement par de vrais échanges HTTP : les délais, le retry et la
 * traduction des erreurs sont donc réellement exécutés, sans démarrer les autres services.
 */
class FauxPartenaires {

    static final int PORT = 18099;

    /** Dirige les clients REST vers le faux serveur et accélère la reprise. */
    public static class Profil implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            String base = "http://localhost:" + PORT;
            return Map.of(
                    "quarkus.rest-client.vols.url", base + "/vols",
                    "quarkus.rest-client.hotel.url", base + "/hotel",
                    "quarkus.rest-client.paiement.url", base + "/paiement",
                    "reprise.intervalle", "1s");
        }
    }

    /** Appels reçus, sous la forme "service action". */
    final List<String> appels = new CopyOnWriteArrayList<>();
    private final Set<String> annulations = ConcurrentHashMap.newKeySet();
    private final Map<String, Integer> refus = new ConcurrentHashMap<>();
    private final HttpServer serveur;

    FauxPartenaires() {
        try {
            serveur = HttpServer.create(new InetSocketAddress("localhost", PORT), 0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        serveur.setExecutor(Executors.newCachedThreadPool());
        serveur.createContext("/", this::repondre);
        serveur.start();
    }

    void arreter() {
        serveur.stop(0);
    }

    void reinitialiser() {
        appels.clear();
        annulations.clear();
        refus.clear();
    }

    void refuser(String action, int statut) {
        refus.put(action, statut);
    }

    void retablir(String action) {
        refus.remove(action);
    }

    long nombre(String action) {
        return appels.stream().filter(action::equals).count();
    }

    /**
     * Réservations distinctes annulées. La reprise peut répéter un appel déjà en cours :
     * la garantie porte sur l'effet, pas sur le nombre d'appels.
     */
    long annulees(String service) {
        return annulations.stream().filter(chemin -> chemin.startsWith("/" + service + "/")).count();
    }

    private void repondre(HttpExchange echange) throws IOException {
        String chemin = echange.getRequestURI().getPath();
        String corps = new String(echange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String action = action(chemin);
        appels.add(action);
        Integer statut = refus.get(action);
        if (statut == null && action.endsWith(" annuler")) {
            annulations.add(chemin);
        }
        String json = statut != null ? "{\"detail\":\"Refus simulé : " + action + "\"}" : succes(action, chemin, corps);
        byte[] octets = json.getBytes(StandardCharsets.UTF_8);
        echange.getResponseHeaders().add("Content-Type", "application/json");
        echange.sendResponseHeaders(statut != null ? statut : 200, octets.length);
        echange.getResponseBody().write(octets);
        echange.close();
    }

    private static String action(String chemin) {
        String service = chemin.split("/")[1];
        if (service.equals("paiement")) {
            return chemin.endsWith("/remboursement") ? "paiement rembourser" : "paiement debiter";
        }
        return service + (chemin.endsWith("/annulation") ? " annuler" : " reserver");
    }

    private static String succes(String action, String chemin, String corps) {
        return switch (action) {
            case "vols reserver" -> chemin.contains("/TU715/")
                    ? "{\"reference\":\"x\",\"montant\":800.00,\"origine\":\"CDG\",\"destination\":\"TUN\"}"
                    : "{\"reference\":\"x\",\"montant\":900.00,\"origine\":\"TUN\",\"destination\":\"CDG\"}";
            case "hotel reserver" -> "{\"reference\":\"x\",\"montant\":600.00}";
            case "paiement rembourser" -> "{\"reference\":\"x\",\"montantRembourse\":"
                    + corps.replaceAll(".*\"montant\":([0-9.]+).*", "$1") + "}";
            default -> "{\"reference\":\"x\",\"montantRembourse\":0}";
        };
    }
}
