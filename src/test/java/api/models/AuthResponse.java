package api.models;

public record AuthResponse(UserResponse user, String token) {
}
