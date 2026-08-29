package api.tests.auth;

import api.base.BaseTest;
import api.base.ResponseSpecFactory;
import api.models.AuthRequest;
import api.models.AuthResponse;
import api.models.RegisterRequest;
import api.utils.ApiAssertions;
import api.utils.RetryExecutor;
import api.utils.TestDataFactory;
import io.restassured.response.Response;
import org.testng.Assert;
import org.testng.annotations.Test;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.containsStringIgnoringCase;

public final class AuthenticationApiTest extends BaseTest {

    @Test(description = "Login returns JWT and user contract")
    public void shouldLoginWithValidCredentials() {
        Response response = RetryExecutor.runWithRetry(() ->
                authClient().loginRaw(new AuthRequest(seededUsername("standard"), seededPassword("standard"))));

        response.then()
                .spec(ResponseSpecFactory.okJson())
                .spec(ResponseSpecFactory.withinMaxResponseTime())
                .body(matchesJsonSchemaInClasspath("schemas/auth-response.schema.json"));

        AuthResponse authResponse = response.as(AuthResponse.class);
        Assert.assertEquals(authResponse.user().name(), seededDisplayName("standard"));
        Assert.assertTrue(authResponse.token().length() > 20);
        ApiAssertions.assertHeaderPresent(response, "Content-Type");
    }

    @Test(description = "Authenticate endpoint matches login contract")
    public void shouldAuthenticateWithValidCredentials() {
        AuthResponse loginResponse = authClient().login(
                new AuthRequest(seededUsername("standard"), seededPassword("standard")));
        AuthResponse authenticateResponse = authClient().authenticate(
                new AuthRequest(seededUsername("standard"), seededPassword("standard")));

        Assert.assertEquals(authenticateResponse.user().username(), loginResponse.user().username());
        Assert.assertTrue(authenticateResponse.token().length() > 20);
    }

    @Test(description = "Register creates a user and returns token")
    public void shouldRegisterNewUser() {
        RegisterRequest request = TestDataFactory.validRegisterRequest("register");
        Response response = authClient().registerRaw(request);

        response.then()
                .statusCode(200)
                .body(matchesJsonSchemaInClasspath("schemas/auth-response.schema.json"));

        AuthResponse authResponse = response.as(AuthResponse.class);
        Assert.assertEquals(authResponse.user().username(), request.username().toLowerCase());
    }

    @Test(description = "Logout acknowledges authenticated session")
    public void shouldLogoutAuthenticatedUser() {
        AuthResponse authResponse = authClient().login(
                new AuthRequest(seededUsername("standard"), seededPassword("standard")));
        Response response = authClient(authResponse.token()).logoutRaw();

        response.then()
                .statusCode(200)
                .body(containsStringIgnoringCase("bye"));
        ApiAssertions.assertResponseTimeWithinBudget(response);
    }

    @Test(description = "Invalid login returns unauthorized response")
    public void shouldRejectInvalidLogin() {
        Response response = authClient().loginRaw(
                new AuthRequest(seededUsername("standard"), "not-the-real-password"));

        ApiAssertions.assertStatusCode(response, 401);
        ApiAssertions.assertErrorMessageNotBlank(response);
    }

    @Test(description = "Protected home route rejects missing bearer token")
    public void shouldRejectUnauthorizedHomeAccess() {
        Response response = userClient().getHomeRaw();

        if (response.getStatusCode() == 200) {
            Assert.assertTrue(response.asString().toLowerCase().contains("login"), response.asString());
            return;
        }

        Assert.assertTrue(
                response.getStatusCode() == 302 || response.getStatusCode() == 401 || response.getStatusCode() == 403,
                response.asString()
        );
    }
}
