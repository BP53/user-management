package api.models;

import java.util.List;

public record UserResponse(String name, String username, List<AuthorityResponse> authorities) {
}
