package com.example.management.support;

import io.restassured.builder.RequestSpecBuilder;
import io.restassured.specification.RequestSpecification;
import org.springframework.http.MediaType;

import java.util.Map;

import static io.restassured.RestAssured.given;

public final class RestAssuredTestSupport {

    public static final String ALICE_EMAIL = "alice@mail.co";
    public static final String BOB_EMAIL = "bob@mail.co";
    public static final String SEEDED_PASSWORD = "pass";
    public static final String REGISTER_PASSWORD = "register12";

    private RestAssuredTestSupport() {
    }

    public static RequestSpecification jsonSpec() {
        return new RequestSpecBuilder()
                .setContentType(MediaType.APPLICATION_JSON_VALUE)
                .setAccept(MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    public static String uniqueEmail(String prefix) {
        return prefix + "." + System.nanoTime() + "@restassured.atdd.test";
    }

    public static String loginToken(String email, String password) {
        return given()
                .spec(jsonSpec())
                .body(Map.of("username", email, "password", password))
                .when()
                .post("/login")
                .then()
                .statusCode(200)
                .extract()
                .path("token");
    }
}
