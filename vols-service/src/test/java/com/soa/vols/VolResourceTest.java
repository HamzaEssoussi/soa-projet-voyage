package com.soa.vols;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

@QuarkusTest
class VolResourceTest {

    @Test
    void liste_vols_demo() {
        given().when().get("/api/v1/vols")
                .then().statusCode(200).body("size()", greaterThanOrEqualTo(2));
    }

    @Test
    void crud_vol() {
        String json = "{\"numero\":\"TU789\",\"nombreSiegesDispo\":120}";
        String id = given().contentType(ContentType.JSON).body(json)
                .when().post("/api/v1/vols")
                .then().statusCode(201)
                .body("numero", is("TU789"))
                .extract().path("numero");

        given().when().get("/api/v1/vols/" + id)
                .then().statusCode(200).body("numero", is(id));

        given().contentType(ContentType.JSON)
                .body("{\"numero\":\"TU789\",\"nombreSiegesDispo\":150}")
                .when().put("/api/v1/vols/" + id)
                .then().statusCode(200).body("nombreSiegesDispo", is(150));

        given().when().delete("/api/v1/vols/" + id).then().statusCode(204);
        given().when().get("/api/v1/vols/" + id).then().statusCode(404);
    }

    @Test
    void validation_invalides() {
        given().contentType(ContentType.JSON)
                .body("{\"numero\":\"\",\"nombreSiegesDispo\":-1}")
                .when().post("/api/v1/vols")
                .then().statusCode(400);
    }

    @Test
    void reservation_409() {
        String json = "{\"numero\":\"TU750\",\"nombreSiegesDispo\":10}";
        given().contentType(ContentType.JSON).body(json)
                .when().post("/api/v1/vols")
                .then().statusCode(201);

        given().contentType(ContentType.JSON)
                .when().post("/api/v1/vols/TU750/reserver?nombre=5")
                .then().statusCode(200).body("nombreSiegesDispo", is(5));
        given().contentType(ContentType.JSON)
                .when().post("/api/v1/vols/TU750/reserver?nombre=10")
                .then().statusCode(409);
        given().contentType(ContentType.JSON)
                .when().post("/api/v1/vols/TU750/liberer?nombre=5")
                .then().statusCode(200).body("nombreSiegesDispo", is(10));
    }

    @Test
    void vol_inexistante() {
        given().when().get("/api/v1/vols/999999").then().statusCode(404);
        given().when().delete("/api/v1/vols/999999").then().statusCode(404);
    }
}