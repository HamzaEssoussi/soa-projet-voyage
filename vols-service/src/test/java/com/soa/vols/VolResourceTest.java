package com.soa.vols;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

@QuarkusTest
class VolResourceTest {

    private final String vol = "/api/v1/vols/TU714/" + LocalDate.now().plusDays(30);

    private static RequestSpecification en(String utilisateur, String motDePasse) {
        return given().auth().preemptive().basic(utilisateur, motDePasse).contentType(ContentType.JSON);
    }

    @Test
    void reservation_idempotente_puis_annulation() {
        for (int i = 0; i < 2; i++) {
            en("orchestrateur", "service-secret").body("{\"places\":2}")
                    .put(vol + "/reservations/test-1").then().statusCode(200);
        }
        given().get(vol).then().body("nombreSiegesDispo", is(118));
        en("orchestrateur", "service-secret")
                .put("/api/v1/reservations/test-1/annulation").then().statusCode(200);
        given().get(vol).then().body("nombreSiegesDispo", is(120));
    }

    @Test
    void modification_protegee() {
        String corps = "{\"origine\":\"TUN\",\"destination\":\"CDG\",\"nombreSieges\":120,\"prix\":450}";
        given().contentType(ContentType.JSON).body(corps).put(vol).then().statusCode(401);
        en("orchestrateur", "service-secret").body(corps).put(vol).then().statusCode(403);
        en("admin", "admin-pass").body(corps).put(vol).then().statusCode(428);
        en("admin", "admin-pass").header("If-Match", "\"ancien\"").body(corps).put(vol).then().statusCode(412);
        String etag = given().get(vol).then().statusCode(200).extract().header("ETag");
        given().header("If-None-Match", etag).get(vol).then().statusCode(304);
        en("admin", "admin-pass").header("If-Match", etag).body(corps).put(vol).then().statusCode(200);
    }

    @Test
    void pagination() {
        given().get("/api/v1/vols?size=2").then().statusCode(200).body("size()", is(2))
                .header("X-Total-Count", notNullValue());
        given().get("/api/v1/vols?size=1000").then().statusCode(400);
    }
}
