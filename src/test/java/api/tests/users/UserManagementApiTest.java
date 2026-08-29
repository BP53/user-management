package api.tests.users;

import api.base.BaseTest;
import api.models.AuthRequest;
import api.models.AuthResponse;
import api.models.RegisterRequest;
import api.models.UserResponse;
import api.utils.ApiAssertions;
import api.utils.TestDataFactory;
import io.restassured.response.Response;
import org.testng.Assert;
import org.testng.annotations.Test;

import java.util.List;
import java.util.Optional;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.containsStringIgnoringCase;

public final class UserManagementApiTest extends BaseTest {

    @Test(description = "Register acts as create-user API for this service")
    public void shouldCreateUserThroughRegisterEndpoint() {
        RegisterRequest request = TestDataFactory.validRegisterRequest("create");
        AuthResponse authResponse = authClient().register(request);

        Assert.assertEquals(authResponse.user().name(), request.name());
        Assert.assertEquals(authResponse.user().username(), request.username().toLowerCase());
    }

    @Test(description = "Admin can load all users from dashboard directory")
    public void shouldGetAllUsersForAdmin() {
        AuthResponse admin = authClient().login(
                new AuthRequest(seededUsername("admin"), seededPassword("admin")));
        Response response = userClient(admin.token()).listUsersRaw();

        response.then()
                .statusCode(200)
                .body(matchesJsonSchemaInClasspath("schemas/user-list.schema.json"));

        List<UserResponse> users = userClient(admin.token()).listUsers();
        Assert.assertTrue(users.stream().anyMatch(user -> user.username().equalsIgnoreCase(seededUsername("admin"))));
        Assert.assertTrue(users.stream().anyMatch(user -> user.username().equalsIgnoreCase(seededUsername("standard"))));
    }

    @Test(description = "Directory lookup by email maps to get-user-by-id for this API")
    public void shouldFindUserByEmailInDirectory() {
        AuthResponse admin = authClient().login(
                new AuthRequest(seededUsername("admin"), seededPassword("admin")));
        Optional<UserResponse> user = userClient(admin.token()).findUserByEmail(seededUsername("standard"));

        Assert.assertTrue(user.isPresent());
        Assert.assertEquals(user.orElseThrow().name(), seededDisplayName("standard"));
    }

    @Test(description = "Promote user to admin acts as role update for this service")
    public void shouldPromoteUserToAdmin() {
        RegisterRequest request = TestDataFactory.validRegisterRequest("promote");
        authClient().register(request);

        AuthResponse admin = authClient().login(
                new AuthRequest(seededUsername("admin"), seededPassword("admin")));
        Response response = userClient(admin.token()).promoteToAdminRaw(request.username());

        response.then()
                .statusCode(200)
                .body(containsStringIgnoringCase("admin"));
    }

    @Test(description = "Admin can delete an existing user")
    public void shouldDeleteExistingUser() {
        RegisterRequest request = TestDataFactory.validRegisterRequest("delete");
        authClient().register(request);

        AuthResponse admin = authClient().login(
                new AuthRequest(seededUsername("admin"), seededPassword("admin")));
        Response response = userClient(admin.token()).deleteUserRaw(request.username());

        response.then()
                .statusCode(200)
                .body(containsStringIgnoringCase("deleted"));
    }

    @Test(description = "Client-side filter helper covers search/filter scenarios for directory data")
    public void shouldFilterUsersByEmailSubstring() {
        AuthResponse admin = authClient().login(
                new AuthRequest(seededUsername("admin"), seededPassword("admin")));
        List<UserResponse> filtered = userClient(admin.token()).filterUsersByEmailSubstring("bob@mail");

        Assert.assertFalse(filtered.isEmpty());
        Assert.assertTrue(filtered.stream().allMatch(user -> user.username().toLowerCase().contains("bob@mail")));
    }
}
