package api.clients;

import api.base.BaseApiClient;
import api.config.ApiEndpoints;
import api.models.UserResponse;
import api.utils.JsonUtils;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

public class UserApiClient extends BaseApiClient {

    public UserApiClient(RequestSpecification requestSpec) {
        super(requestSpec);
    }

    public Response listUsersRaw() {
        return get(ApiEndpoints.DASHBOARD_USERS);
    }

    public List<UserResponse> listUsers() {
        return Arrays.asList(JsonUtils.read(listUsersRaw().asString(), UserResponse[].class));
    }

    public Optional<UserResponse> findUserByEmail(String email) {
        String normalized = email.toLowerCase();
        return listUsers().stream()
                .filter(user -> user.username().equalsIgnoreCase(normalized))
                .findFirst();
    }

    public Response deleteUserRaw(String email) {
        return deleteWithPathParam(ApiEndpoints.DELETE_USER, "email", email);
    }

    public Response promoteToAdminRaw(String email) {
        return postWithPathParam(ApiEndpoints.MAKE_ADMIN, "email", email);
    }

    public Response getHomeRaw() {
        return get(ApiEndpoints.HOME);
    }

    public Response getDashboardRaw() {
        return get(ApiEndpoints.DASHBOARD);
    }

    public List<UserResponse> filterUsersByEmailSubstring(String searchText) {
        String needle = searchText.toLowerCase();
        return listUsers().stream()
                .filter(user -> user.username().toLowerCase().contains(needle))
                .toList();
    }
}
