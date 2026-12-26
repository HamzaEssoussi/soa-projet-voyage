package com.soa.paiement;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

@QuarkusTest
class PaiementResourceTest {

    @Test
    void remboursement_sans_double_credit() {
        given().auth().preemptive().basic("orchestrateur", "service-secret").contentType(ContentType.JSON).body("{\"compte\":\"TN001\",\"montant\":100}")
                .put("/api/v1/paiements/p1").then().statusCode(200);
        for (int i = 0; i < 2; i++) {
            given().auth().preemptive().basic("orchestrateur", "service-secret").contentType(ContentType.JSON).body("{\"montant\":100}")
                    .put("/api/v1/paiements/p1/remboursement").then().statusCode(200);
        }
        given().auth().preemptive().basic("admin", "admin-pass").get("/api/v1/comptes/TN001").then().body("solde", is(5000.0f));
    }
}
