package api.clients;

import api.base.BaseApiClient;
import api.config.ApiEndpoints;
import api.models.AuthRequest;
import api.models.AuthResponse;
import api.models.RegisterRequest;
import api.utils.JsonUtils;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

public class AuthApiClient extends BaseApiClient {

    public AuthApiClient(RequestSpecification requestSpec) {
        super(requestSpec);
    }

    public Response loginRaw(AuthRequest request) {
        return post(ApiEndpoints.LOGIN, request);
    }

    public AuthResponse login(AuthRequest request) {
        return JsonUtils.read(loginRaw(request).asString(), AuthResponse.class);
    }

    public Response authenticateRaw(AuthRequest request) {
        return post(ApiEndpoints.AUTHENTICATE, request);
    }

    public AuthResponse authenticate(AuthRequest request) {
        return JsonUtils.read(authenticateRaw(request).asString(), AuthResponse.class);
    }

    public Response registerRaw(RegisterRequest request) {
        return post(ApiEndpoints.REGISTER, request);
    }

    public AuthResponse register(RegisterRequest request) {
        return JsonUtils.read(registerRaw(request).asString(), AuthResponse.class);
    }

    public Response logoutRaw() {
        return get(ApiEndpoints.LOGOUT);
    }
}
