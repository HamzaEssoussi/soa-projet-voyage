package com.soa.hotel;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

@QuarkusTest
class ChambreResourceTest {

    private int reserver(String reference, LocalDate arrivee) {
        return given().auth().preemptive().basic("orchestrateur", "service-secret").contentType(ContentType.JSON)
                .body("{\"dateArrivee\":\"" + arrivee + "\",\"dateDepart\":\"" + arrivee.plusDays(2)
                        + "\",\"nombre\":1,\"personnes\":2}")
                .put("/api/v1/chambres/3/reservations/" + reference).statusCode();
    }

    @Test
    void derniere_suite_sur_des_dates_qui_se_chevauchent() {
        LocalDate j = LocalDate.now().plusDays(20);
        org.junit.jupiter.api.Assertions.assertEquals(200, reserver("a", j));
        org.junit.jupiter.api.Assertions.assertEquals(409, reserver("b", j.plusDays(1)));
        org.junit.jupiter.api.Assertions.assertEquals(200, reserver("c", j.plusDays(2)));
        org.junit.jupiter.api.Assertions.assertEquals(422, reserver("d", j.minusDays(60)));
    }
}
