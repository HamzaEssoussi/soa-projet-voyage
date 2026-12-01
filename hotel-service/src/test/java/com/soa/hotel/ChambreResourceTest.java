package com.soa.hotel;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

/** Nécessite Docker (Quarkus démarre un PostgreSQL jetable pour les tests). */
@QuarkusTest
class ChambreResourceTest {

    private static final String CHAMBRE =
            "{\"type\":\"TEST\",\"capacite\":2,\"nombreDispo\":2}";

    private int creerChambre() {
        return given().contentType(ContentType.JSON).body(CHAMBRE)
                .when().post("/chambres")
                .then().statusCode(201)
                .body("type", is("TEST"))
                .extract().path("id");
    }

    @Test
    void liste_contient_les_donnees_de_demo() {
        given().when().get("/chambres")
                .then().statusCode(200).body("size()", greaterThanOrEqualTo(4));
    }

    @Test
    void crud_complet() {
        int id = creerChambre();

        given().when().get("/chambres/" + id)
                .then().statusCode(200).body("capacite", is(2));

        given().contentType(ContentType.JSON)
                .body("{\"type\":\"TEST\",\"capacite\":3,\"nombreDispo\":5}")
                .when().put("/chambres/" + id)
                .then().statusCode(200).body("capacite", is(3)).body("nombreDispo", is(5));

        given().when().delete("/chambres/" + id).then().statusCode(204);
        given().when().get("/chambres/" + id).then().statusCode(404);
    }

    @Test
    void validation_refuse_donnees_invalides() {
        given().contentType(ContentType.JSON)
                .body("{\"type\":\"\",\"capacite\":0,\"nombreDispo\":-1}")
                .when().post("/chambres")
                .then().statusCode(400);
    }

    @Test
    void reservation_decremente_puis_409_quand_vide() {
        int id = creerChambre(); // nombreDispo = 2

        given().when().post("/chambres/" + id + "/reserver")
                .then().statusCode(200).body("nombreDispo", is(1));
        given().when().post("/chambres/" + id + "/reserver?nombre=1")
                .then().statusCode(200).body("nombreDispo", is(0));
        given().when().post("/chambres/" + id + "/reserver")
                .then().statusCode(409).body("status", is(409));

        given().when().post("/chambres/" + id + "/liberer")
                .then().statusCode(200).body("nombreDispo", is(1));
    }

    @Test
    void chambre_inexistante_donne_404() {
        given().when().post("/chambres/999999/reserver").then().statusCode(404);
    }
}
