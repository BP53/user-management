package api.config;

public final class ApiEndpoints {

    public static final String LOGIN = "/login";
    public static final String AUTHENTICATE = "/api/v1/auth/authenticate";
    public static final String REGISTER = "/api/v1/auth/register";
    public static final String LOGOUT = "/api/v1/auth/logout";
    public static final String HOME = "/home";
    public static final String DASHBOARD = "/dashboard";
    public static final String DASHBOARD_USERS = "/dashboard/users";
    public static final String DELETE_USER = "/delete/{email}";
    public static final String MAKE_ADMIN = "/make-admin/{email}";

    private ApiEndpoints() {
    }
}
