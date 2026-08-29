package com.example.management.atdd;

import com.example.management.support.BaseRestAssuredIT;
import com.example.management.support.RestAssuredTestSupport;
import org.junit.jupiter.api.Test;

import static com.example.management.support.RestAssuredTestSupport.ALICE_EMAIL;
import static com.example.management.support.RestAssuredTestSupport.SEEDED_PASSWORD;
import static com.example.management.support.RestAssuredTestSupport.loginToken;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsStringIgnoringCase;

/**
 * ATDD admin API edge cases not covered by Playwright {@code user-management-api.spec.ts}.
 */
class UserManagementAtddAdminRestAssuredIT extends BaseRestAssuredIT {

    @Test
    void atdd_E17_makeAdminOnExistingAdminStillConfirmsPromotion() {
        String adminToken = loginToken(ALICE_EMAIL, SEEDED_PASSWORD);

        given()
                .header("Authorization", "Bearer " + adminToken)
                .when()
                .post("/make-admin/" + ALICE_EMAIL)
                .then()
                .statusCode(200)
                .body(containsStringIgnoringCase("admin"));
    }
}
