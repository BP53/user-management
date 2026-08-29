package api.base;

import api.clients.AuthApiClient;
import api.clients.UserApiClient;
import api.config.ConfigManager;
import api.utils.TestDataLoader;
import com.example.management.Application;
import com.fasterxml.jackson.databind.JsonNode;
import io.restassured.RestAssured;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.testng.AbstractTestNGSpringContextTests;
import org.testng.annotations.BeforeMethod;

@SpringBootTest(
        classes = Application.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = "jwt.secret=ZGV2LXRlc3Qta2V5LWZvci1yZXN0LWFzc3VyZWQtaW50ZWdyYXRpb24tdGVzdHM=")
public abstract class BaseTest extends AbstractTestNGSpringContextTests {

    @LocalServerPort
    protected int port;

    protected String baseUri;
    protected JsonNode seededUsers;

    @BeforeMethod
    public void configureFramework() {
        baseUri = ConfigManager.resolveBaseUrl(port);
        RestAssured.baseURI = baseUri;
        RestAssured.enableLoggingOfRequestAndResponseIfValidationFails();
        seededUsers = TestDataLoader.loadJson("testdata/users.json");
    }

    protected AuthApiClient authClient() {
        return new AuthApiClient(RequestSpecFactory.jsonRequestSpec(baseUri));
    }

    protected AuthApiClient authClient(String bearerToken) {
        return new AuthApiClient(RequestSpecFactory.bearerRequestSpec(baseUri, bearerToken));
    }

    protected UserApiClient userClient() {
        return new UserApiClient(RequestSpecFactory.jsonRequestSpec(baseUri));
    }

    protected UserApiClient userClient(String bearerToken) {
        return new UserApiClient(RequestSpecFactory.bearerRequestSpec(baseUri, bearerToken));
    }

    protected String seededUsername(String roleKey) {
        return seededUsers.path(roleKey).path("username").asText();
    }

    protected String seededPassword(String roleKey) {
        return seededUsers.path(roleKey).path("password").asText();
    }

    protected String seededDisplayName(String roleKey) {
        return seededUsers.path(roleKey).path("name").asText();
    }
}
