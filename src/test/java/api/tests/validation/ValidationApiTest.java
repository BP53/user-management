package api.tests.validation;

import api.base.BaseTest;
import api.models.AuthRequest;
import api.models.RegisterRequest;
import api.utils.ApiAssertions;
import api.utils.TestDataFactory;
import api.utils.TestDataLoader;
import com.fasterxml.jackson.databind.JsonNode;
import io.restassured.response.Response;
import org.testng.Assert;
import org.testng.annotations.Test;

import static org.hamcrest.Matchers.containsStringIgnoringCase;

public final class ValidationApiTest extends BaseTest {

    @Test(description = "Missing required register fields return validation error")
    public void shouldRejectMissingRequiredRegisterFields() {
        Response response = authClient().registerRaw(new RegisterRequest("", "", ""));

        ApiAssertions.assertStatusCode(response, 400);
        ApiAssertions.assertErrorMessageNotBlank(response);
    }

    @Test(description = "Invalid email format is rejected")
    public void shouldRejectInvalidEmailFormat() {
        JsonNode authData = TestDataLoader.loadJson("testdata/auth.json");
        Response response = authClient().registerRaw(new RegisterRequest(
                "Bad Email",
                authData.path("invalidEmail").asText(),
                "register12"
        ));

        response.then()
                .statusCode(400)
                .body(containsStringIgnoringCase("email"));
    }

    @Test(description = "Duplicate username is rejected")
    public void shouldRejectDuplicateUserRegistration() {
        Response response = authClient().registerRaw(new RegisterRequest(
                "Duplicate",
                seededUsername("standard"),
                "register12"
        ));

        response.then()
                .statusCode(400)
                .body(containsStringIgnoringCase("username"));
    }

    @Test(description = "Invalid bearer token is rejected on protected route")
    public void shouldRejectInvalidTokenOnProtectedRoute() {
        Response response = userClient("forged.jwt.token").getHomeRaw();

        Assert.assertTrue(
                response.getStatusCode() == 403 || response.getStatusCode() == 500,
                response.asString()
        );
    }

    @Test(description = "Invalidated token is rejected after logout")
    public void shouldRejectExpiredOrInvalidatedTokenAfterLogout() {
        var authResponse = authClient().login(
                new AuthRequest(seededUsername("standard"), seededPassword("standard")));
        authClient(authResponse.token()).logoutRaw();

        Response response = userClient(authResponse.token()).getHomeRaw();
        if (response.getStatusCode() == 200) {
            Assert.assertTrue(response.asString().toLowerCase().contains("login"), response.asString());
            return;
        }

        Assert.assertTrue(
                response.getStatusCode() == 403 || response.getStatusCode() == 500,
                response.asString()
        );
    }

    @Test(description = "Malformed authenticate body is rejected")
    public void shouldRejectInvalidAuthenticateBody() {
        Response response = authClient().authenticateRaw(new AuthRequest(seededUsername("standard"), ""));

        ApiAssertions.assertStatusCode(response, 400);
    }
}
