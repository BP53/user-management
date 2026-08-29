package com.example.management.atdd;

import com.example.management.support.BaseRestAssuredIT;
import com.example.management.support.RestAssuredTestSupport;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static com.example.management.support.RestAssuredTestSupport.REGISTER_PASSWORD;
import static com.example.management.support.RestAssuredTestSupport.jsonSpec;
import static com.example.management.support.RestAssuredTestSupport.uniqueEmail;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsStringIgnoringCase;

/**
 * ATDD registration validation gaps not covered by existing Playwright API specs.
 */
class UserManagementAtddRegisterRestAssuredIT extends BaseRestAssuredIT {

    @Test
    void atdd_N_REG_04_registerWithBlankNameReturnsBadRequest() {
        given()
                .spec(jsonSpec())
                .body(Map.of(
                        "name", "",
                        "username", uniqueEmail("blank-name"),
                        "password", REGISTER_PASSWORD))
                .when()
                .post("/api/v1/auth/register")
                .then()
                .statusCode(400)
                .body(containsStringIgnoringCase("name"));
    }

    @Test
    void atdd_E11_registerPasswordOnlySpacesIsRejected() {
        given()
                .spec(jsonSpec())
                .body(Map.of(
                        "name", "Spaces User",
                        "username", uniqueEmail("spaces-pwd"),
                        "password", "        "))
                .when()
                .post("/api/v1/auth/register")
                .then()
                .statusCode(400)
                .body(containsStringIgnoringCase("password"));
    }

    @Test
    void atdd_E12_registerNameExceedsMaxLengthReturnsBadRequest() {
        given()
                .spec(jsonSpec())
                .body(Map.of(
                        "name", "n".repeat(51),
                        "username", uniqueEmail("long-name"),
                        "password", REGISTER_PASSWORD))
                .when()
                .post("/api/v1/auth/register")
                .then()
                .statusCode(400)
                .body(containsStringIgnoringCase("name"));
    }

    @Test
    void atdd_E12_registerEmailExceedsMaxLengthReturnsBadRequest() {
        String localPart = "a".repeat(90);
        given()
                .spec(jsonSpec())
                .body(Map.of(
                        "name", "Long Email",
                        "username", localPart + "@example.com",
                        "password", REGISTER_PASSWORD))
                .when()
                .post("/api/v1/auth/register")
                .then()
                .statusCode(400)
                .body(containsStringIgnoringCase("email"));
    }
}
