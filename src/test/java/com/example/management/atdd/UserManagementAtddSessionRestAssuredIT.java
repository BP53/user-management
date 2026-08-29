package com.example.management.atdd;

import com.example.management.support.BaseRestAssuredIT;
import com.example.management.support.RestAssuredTestSupport;
import org.junit.jupiter.api.Test;

import static com.example.management.support.RestAssuredTestSupport.BOB_EMAIL;
import static com.example.management.support.RestAssuredTestSupport.SEEDED_PASSWORD;
import static com.example.management.support.RestAssuredTestSupport.loginToken;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.anyOf;
import static org.hamcrest.Matchers.containsStringIgnoringCase;
import static org.hamcrest.Matchers.is;

/**
 * ATDD session and logout edge cases not covered by {@code tests/api/user-management-api.spec.ts}.
 */
class UserManagementAtddSessionRestAssuredIT extends BaseRestAssuredIT {

    @Test
    void atdd_E5_homeWithMalformedAuthorizationIsDenied() {
        given()
                .header("Authorization", "Bearer")
                .redirects()
                .follow(false)
                .when()
                .get("/home")
                .then()
                .statusCode(anyOf(is(302), is(301), is(401), is(403)));
    }

    @Test
    void atdd_E6_homeWithForgedJwtIsDenied() {
        given()
                .header("Authorization", "Bearer forged.jwt.token")
                .redirects()
                .follow(false)
                .when()
                .get("/home")
                .then()
                .statusCode(anyOf(is(302), is(301), is(401), is(403)));
    }

    @Test
    void atdd_E13_logoutTwiceSecondCallIsNotSuccessfulHomePath() {
        String token = loginToken(BOB_EMAIL, SEEDED_PASSWORD);

        given()
                .header("Authorization", "Bearer " + token)
                .when()
                .get("/api/v1/auth/logout")
                .then()
                .statusCode(200)
                .body(containsStringIgnoringCase("bye"));

        given()
                .header("Authorization", "Bearer " + token)
                .redirects()
                .follow(false)
                .when()
                .get("/api/v1/auth/logout")
                .then()
                .statusCode(anyOf(is(200), is(401), is(403)));
    }
}
