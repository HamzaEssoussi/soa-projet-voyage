package com.soa.paiement;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

/** Nécessite Docker (Quarkus démarre un PostgreSQL jetable pour les tests). */
@QuarkusTest
class CompteResourceTest {

    private static final String COMPTE =
            "{\"numero\":\"TN-TEST\",\"solde\":500.0}";

    private String creerCompte() {
        return given().contentType(ContentType.JSON).body(COMPTE)
                .when().post("/comptes")
                .then().statusCode(201)
                .body("numero", is("TN-TEST"))
                .extract().path("numero");
    }

    @Test
    void liste_contient_les_donnees_de_demo() {
        given().when().get("/comptes")
                .then().statusCode(200).body("size()", greaterThanOrEqualTo(3));
    }

    @Test
    void crud_complet() {
        String numero = creerCompte();

        given().when().get("/comptes/" + numero)
                .then().statusCode(200).body("solde", is(500.0f));

        given().contentType(ContentType.JSON)
                .body("{\"numero\":\"TN-TEST\",\"solde\":750.0}")
                .when().put("/comptes/" + numero)
                .then().statusCode(200).body("solde", is(750.0f));

        given().when().delete("/comptes/" + numero).then().statusCode(204);
        given().when().get("/comptes/" + numero).then().statusCode(404);
    }

    @Test
    void validation_refuse_donnees_invalides() {
        given().contentType(ContentType.JSON)
                .body("{\"numero\":\"\",\"solde\":-100.0}")
                .when().post("/comptes")
                .then().statusCode(400);
    }

    @Test
    void debit_decremente_puis_409_quand_insuffisant() {
        String numero = creerCompte(); // solde = 500

        given().when().post("/comptes/" + numero + "/debit?montant=200")
                .then().statusCode(200).body("solde", is(300.0f));
        given().when().post("/comptes/" + numero + "/debit?montant=300")
                .then().statusCode(200).body("solde", is(0.0f));
        given().when().post("/comptes/" + numero + "/debit?montant=1")
                .then().statusCode(409).body("status", is(409));

        given().when().post("/comptes/" + numero + "/credit?montant=100")
                .then().statusCode(200).body("solde", is(100.0f));
    }

    @Test
    void compte_inexistant_donne_404() {
        given().when().post("/comptes/INCONNU/debit?montant=10").then().statusCode(404);
    }

    @Test
    void compte_deja_existant_donne_409() {
        creerCompte();
        given().contentType(ContentType.JSON).body(COMPTE)
                .when().post("/comptes")
                .then().statusCode(409).body("status", is(409));
    }
}
