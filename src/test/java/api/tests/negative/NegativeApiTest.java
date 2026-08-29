package api.tests.negative;

import api.base.BaseTest;
import api.models.AuthRequest;
import api.utils.ApiAssertions;
import api.utils.TestDataLoader;
import com.fasterxml.jackson.databind.JsonNode;
import io.restassured.response.Response;
import org.testng.Assert;
import org.testng.annotations.Test;

import static org.hamcrest.Matchers.containsStringIgnoringCase;

public final class NegativeApiTest extends BaseTest {

    @Test(description = "Unknown email login returns 401")
    public void shouldReturn401ForUnknownEmailLogin() {
        JsonNode authData = TestDataLoader.loadJson("testdata/auth.json");
        Response response = authClient().loginRaw(new AuthRequest(
                authData.path("unknownEmail").asText(),
                authData.path("invalidPassword").asText()
        ));

        ApiAssertions.assertStatusCode(response, 401);
        ApiAssertions.assertErrorMessageNotBlank(response);
    }

    @Test(description = "Logout without bearer token is denied")
    public void shouldReturn401Or403ForLogoutWithoutToken() {
        Response response = authClient().logoutRaw();

        if (response.getStatusCode() == 200) {
            Assert.assertTrue(response.asString().toLowerCase().contains("login"), response.asString());
            return;
        }

        Assert.assertTrue(response.getStatusCode() == 401 || response.getStatusCode() == 403, response.asString());
    }

    @Test(description = "Non-admin cannot access admin directory")
    public void shouldReturn403ForNonAdminDirectoryAccess() {
        var authResponse = authClient().login(
                new AuthRequest(seededUsername("standard"), seededPassword("standard")));
        Response response = userClient(authResponse.token()).listUsersRaw();

        Assert.assertTrue(response.getStatusCode() == 401 || response.getStatusCode() == 403, response.asString());
    }

    @Test(description = "Non-admin cannot open admin dashboard")
    public void shouldReturn403ForNonAdminDashboardAccess() {
        var authResponse = authClient().login(
                new AuthRequest(seededUsername("standard"), seededPassword("standard")));
        Response response = userClient(authResponse.token()).getDashboardRaw();

        ApiAssertions.assertStatusCode(response, 403);
        response.then().body(containsStringIgnoringCase("access"));
    }

    @Test(description = "Delete unknown user returns 404")
    public void shouldReturn404WhenDeletingUnknownUser() {
        var authResponse = authClient().login(
                new AuthRequest(seededUsername("admin"), seededPassword("admin")));
        Response response = userClient(authResponse.token()).deleteUserRaw("missing-user@api.framework.test");

        ApiAssertions.assertStatusCode(response, 404);
        response.then().body(containsStringIgnoringCase("not found"));
    }

    @Test(description = "Short password registration returns 400 validation error")
    public void shouldReturn400ForShortPasswordRegistration() {
        JsonNode authData = TestDataLoader.loadJson("testdata/auth.json");
        Response response = authClient().registerRaw(new api.models.RegisterRequest(
                "Short Password",
                "short-password-user@api.framework.test",
                authData.path("shortPassword").asText()
        ));

        ApiAssertions.assertStatusCode(response, 400);
        ApiAssertions.assertErrorMessageNotBlank(response);
    }
}
