package com.soa.vols;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

@QuarkusTest
class VolResourceTest {

    @Test
    void reservation_idempotente_puis_annulation() {
        String date = LocalDate.now().plusDays(30).toString();
        for (int i = 0; i < 2; i++) {
            given().contentType(ContentType.JSON).body("{\"dateDepart\":\"" + date + "\",\"places\":2}")
                    .put("/api/v1/vols/TU714/reservations/test-1").then().statusCode(200);
        }
        given().get("/api/v1/vols/TU714").then().body("nombreSiegesDispo", is(118));
        given().contentType(ContentType.JSON).put("/api/v1/reservations/test-1/annulation").then().statusCode(200);
        given().get("/api/v1/vols/TU714").then().body("nombreSiegesDispo", is(120));
    }
}
