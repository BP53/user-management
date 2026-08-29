package com.example.management.atdd;

import com.example.management.support.BaseRestAssuredIT;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.Map;

import static com.example.management.support.RestAssuredTestSupport.BOB_EMAIL;
import static com.example.management.support.RestAssuredTestSupport.SEEDED_PASSWORD;
import static com.example.management.support.RestAssuredTestSupport.jsonSpec;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.anyOf;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;

/**
 * ATDD auth gaps not covered by {@code tests/api/user-management-api.spec.ts} or {@code AuthenticationTest}.
 */
class UserManagementAtddAuthRestAssuredIT extends BaseRestAssuredIT {

    @Test
    void atdd_E3_loginWithoutJsonContentTypeDoesNotReturnAuthToken() {
        given()
                .contentType(MediaType.TEXT_PLAIN_VALUE)
                .body("username=" + BOB_EMAIL + "&password=" + SEEDED_PASSWORD)
                .when()
                .post("/login")
                .then()
                .statusCode(anyOf(is(401), is(415), is(400)));
    }

    @Test
    void atdd_N_AUTH_03_loginWithEmptyPasswordIsRejected() {
        given()
                .spec(jsonSpec())
                .body(Map.of("username", BOB_EMAIL, "password", ""))
                .when()
                .post("/login")
                .then()
                .statusCode(anyOf(is(400), is(401)));
    }

    @Test
    void atdd_N_AUTH_04_authenticateMalformedBodyReturnsBadRequest() {
        given()
                .spec(jsonSpec())
                .body(Map.of("username", BOB_EMAIL))
                .when()
                .post("/api/v1/auth/authenticate")
                .then()
                .statusCode(400);
    }

    @Test
    void atdd_E4_loginNormalizesMixedCaseEmail() {
        given()
                .spec(jsonSpec())
                .body(Map.of("username", "BOB@MAIL.CO", "password", SEEDED_PASSWORD))
                .when()
                .post("/login")
                .then()
                .statusCode(200)
                .body("token", notNullValue())
                .body("token", org.hamcrest.Matchers.not(org.hamcrest.Matchers.emptyOrNullString()))
                .body("user.username", equalTo("bob@mail.co"));
    }
}
