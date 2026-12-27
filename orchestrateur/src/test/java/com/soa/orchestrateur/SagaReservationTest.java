package com.soa.orchestrateur;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Scénarios complets de la saga : succès, refus, panne, compensation et reprise. */
@QuarkusTest
@TestProfile(FauxPartenaires.Profil.class)
class SagaReservationTest {

    private static final String URI = "/api/v1/reservations";
    private static final LocalDate DEPART = LocalDate.now().plusDays(30);

    private static FauxPartenaires partenaires;

    @BeforeAll
    static void demarrer() {
        partenaires = new FauxPartenaires();
    }

    @AfterAll
    static void arreter() {
        partenaires.arreter();
    }

    @BeforeEach
    void reinitialiser() {
        partenaires.reinitialiser();
    }

    private static RequestSpecification client(String nom) {
        return given().auth().preemptive().basic(nom, nom + "-pass").contentType(ContentType.JSON);
    }

    private static ValidatableResponse reserver(String cle, int places) {
        return client("client1").header("Idempotency-Key", cle).body("""
                {"compte":"TN001","numeroVol":"TU714","dateVol":"%s","places":%d,"chambreId":2,
                 "dateArrivee":"%s","dateDepart":"%s","chambres":1,
                 "numeroVolRetour":"TU715","dateVolRetour":"%s"}
                """.formatted(DEPART, places, DEPART, DEPART.plusDays(5), DEPART.plusDays(5)))
                .post(URI).then();
    }

    private static String cle() {
        return UUID.randomUUID().toString();
    }

    @Test
    void succes_les_etapes_sont_executees_dans_l_ordre() {
        reserver(cle(), 2).statusCode(201)
                .header("Location", containsString(URI + "/"))
                .body("statut", is("CONFIRMEE"))
                .body("prixVol", is(1700.0f)).body("prixHotel", is(600.0f));
        assertEquals(List.of("vols reserver", "vols reserver", "hotel reserver", "paiement debiter"),
                partenaires.appels);
    }

    @Test
    void meme_cle_une_seule_reservation() {
        String cle = cle();
        String id = reserver(cle, 2).statusCode(201).extract().path("id");
        reserver(cle, 2).statusCode(201).body("id", is(id));
        assertEquals(1, partenaires.nombre("paiement debiter"));
        reserver(cle, 1).statusCode(422);
    }

    @Test
    void solde_insuffisant_vol_et_hotel_sont_compenses() {
        partenaires.refuser("paiement debiter", 409);
        reserver(cle(), 2).statusCode(409).contentType("application/problem+json")
                .body("detail", containsString("paiement debiter"));
        assertEquals(1, partenaires.nombre("paiement debiter"), "un refus métier n'est pas retenté");
        assertEquals(1, partenaires.annulees("hotel"));
        assertEquals(2, partenaires.annulees("vols"), "aller et retour");
    }

    @Test
    void panne_de_l_hotel_retry_puis_compensation() {
        partenaires.refuser("hotel reserver", 503);
        reserver(cle(), 2).statusCode(503);
        assertEquals(3, partenaires.nombre("hotel reserver"), "1 essai + 2 retries");
        assertEquals(2, partenaires.annulees("vols"));
        assertEquals(0, partenaires.nombre("paiement debiter"));
    }

    @Test
    void compensation_en_echec_reprise_jusqu_a_convergence() throws InterruptedException {
        partenaires.refuser("paiement debiter", 409);
        partenaires.refuser("hotel annuler", 503);
        String id = reserver(cle(), 2).statusCode(202)
                .body("statut", is("ANNULATION_EN_COURS")).extract().path("id");

        partenaires.retablir("hotel annuler");
        String statut = "";
        for (int i = 0; i < 40 && !statut.equals("ECHOUEE"); i++) {
            Thread.sleep(500);
            statut = client("client1").get(URI + "/" + id).then().statusCode(200).extract().path("statut");
        }
        assertEquals("ECHOUEE", statut);
    }

    @Test
    void annulation_partielle_sans_double_remboursement() {
        String id = reserver(cle(), 2).statusCode(201).extract().path("id");
        annulerHotel(id);
        long remboursements = partenaires.nombre("paiement rembourser");
        annulerHotel(id);
        assertEquals(remboursements, partenaires.nombre("paiement rembourser"), "rien de plus à rembourser");
        client("client1").body("{\"element\":\"TOUT\"}").post(URI + "/" + id + "/annulations")
                .then().statusCode(200)
                .body("statut", is("ANNULEE")).body("montantRembourse", is(2300.0f));
    }

    private static void annulerHotel(String id) {
        client("client1").body("{\"element\":\"HOTEL\"}").post(URI + "/" + id + "/annulations")
                .then().statusCode(200)
                .body("statut", is("PARTIELLEMENT_ANNULEE")).body("montantRembourse", is(600.0f));
    }

    @Test
    void acces_controle() {
        given().get(URI).then().statusCode(401);
        client("compagnie").get(URI).then().statusCode(403);
        String id = reserver(cle(), 1).statusCode(201).extract().path("id");
        client("client2").get(URI + "/" + id).then().statusCode(404);
    }

    @Test
    void demande_invalide() {
        client("client1").body("{}").post(URI).then().statusCode(400);
        client("client1").header("Idempotency-Key", cle()).body("{pas du json").post(URI).then().statusCode(400)
                .contentType("application/problem+json");
        assertEquals(0, partenaires.appels.size());
    }
}
