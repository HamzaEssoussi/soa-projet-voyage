package com.soa.hotelv2;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

/** Nécessite Docker (Quarkus démarre un PostgreSQL jetable pour les tests). */
@QuarkusTest
class HotelV2ResourceTest {

    private static final String CHAMBRE =
            "{\"type\":\"TEST\",\"capacite\":2,\"prix\":100.0,\"nombreTotal\":2}";

    private int creerChambre() {
        return given().contentType(ContentType.JSON).body(CHAMBRE)
                .when().post("/api/v2/chambres")
                .then().statusCode(201)
                .header("Location", containsString("/api/v2/chambres/"))
                .body("type", is("TEST"))
                .body("nombreDispo", is(2))
                .extract().path("id");
    }

    private int reserver(int chambreId, int nombre) {
        return given().contentType(ContentType.JSON)
                .body("{\"chambreId\":" + chambreId + ",\"nombre\":" + nombre + ",\"client\":\"Test\"}")
                .when().post("/api/v2/reservations")
                .then().statusCode(201)
                .header("Location", containsString("/api/v2/reservations/"))
                .extract().path("id");
    }

    @Test
    void liste_contient_les_donnees_de_demo() {
        given().when().get("/api/v2/chambres")
                .then().statusCode(200).body("size()", greaterThanOrEqualTo(4));
        given().when().get("/api/v2/chambres?type=double")
                .then().statusCode(200).body("type", everyItem(is("DOUBLE")));
        given().when().get("/api/v2/reservations")
                .then().statusCode(200).body("size()", greaterThanOrEqualTo(1));
    }

    @Test
    void crud_chambre() {
        int id = creerChambre();

        given().when().get("/api/v2/chambres/" + id)
                .then().statusCode(200).body("capacite", is(2));

        given().contentType(ContentType.JSON)
                .body("{\"type\":\"TEST\",\"capacite\":3,\"prix\":150.0,\"nombreTotal\":5}")
                .when().put("/api/v2/chambres/" + id)
                .then().statusCode(200).body("capacite", is(3))
                .body("nombreTotal", is(5)).body("nombreDispo", is(5));

        given().when().delete("/api/v2/chambres/" + id).then().statusCode(204);
        given().when().get("/api/v2/chambres/" + id).then().statusCode(404).body("status", is(404));
    }

    @Test
    void validation_400_au_format_commun() {
        given().contentType(ContentType.JSON)
                .body("{\"type\":\"\",\"capacite\":0,\"nombreTotal\":-1}")
                .when().post("/api/v2/chambres")
                .then().statusCode(400).body("status", is(400)).body("erreur", is("Bad Request"));

        given().contentType(ContentType.JSON)
                .body("{\"nombre\":0,\"client\":\"\"}")
                .when().post("/api/v2/reservations")
                .then().statusCode(400).body("status", is(400));
    }

    @Test
    void reservation_puis_409_puis_annulation() {
        int chambreId = creerChambre(); // nombreTotal = 2

        int r1 = reserver(chambreId, 2);
        given().when().get("/api/v2/reservations/" + r1)
                .then().statusCode(200)
                .body("chambreId", is(chambreId)).body("nombre", is(2)).body("montant", is(200.0f));
        given().when().get("/api/v2/chambres/" + chambreId)
                .then().body("nombreDispo", is(0));

        // plus de stock -> 409
        given().contentType(ContentType.JSON)
                .body("{\"chambreId\":" + chambreId + ",\"nombre\":1,\"client\":\"Test\"}")
                .when().post("/api/v2/reservations")
                .then().statusCode(409).body("status", is(409));

        // sous-ressource
        given().when().get("/api/v2/chambres/" + chambreId + "/reservations")
                .then().statusCode(200).body("size()", is(1));

        // chambre réservée : suppression et réduction du stock refusées
        given().when().delete("/api/v2/chambres/" + chambreId).then().statusCode(409);
        given().contentType(ContentType.JSON)
                .body("{\"type\":\"TEST\",\"capacite\":2,\"prix\":100.0,\"nombreTotal\":1}")
                .when().put("/api/v2/chambres/" + chambreId)
                .then().statusCode(409);

        // annulation : les chambres reviennent, sans dépasser le total
        given().when().delete("/api/v2/reservations/" + r1).then().statusCode(204);
        given().when().get("/api/v2/reservations/" + r1).then().statusCode(404);
        given().when().get("/api/v2/chambres/" + chambreId)
                .then().body("nombreDispo", is(2));

        given().when().delete("/api/v2/chambres/" + chambreId).then().statusCode(204);
    }

    @Test
    void chambre_inexistante_donne_404() {
        given().contentType(ContentType.JSON)
                .body("{\"chambreId\":999999,\"nombre\":1,\"client\":\"Test\"}")
                .when().post("/api/v2/reservations")
                .then().statusCode(404);
        given().when().get("/api/v2/chambres/999999/reservations").then().statusCode(404);
        given().when().delete("/api/v2/reservations/999999").then().statusCode(404);
    }
}
