package api.base;

import api.config.ConfigManager;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.filter.log.RequestLoggingFilter;
import io.restassured.filter.log.ResponseLoggingFilter;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import org.springframework.http.HttpHeaders;

public final class RequestSpecFactory {

    private RequestSpecFactory() {
    }

    public static RequestSpecification baseRequestSpec(String baseUri) {
        RequestSpecBuilder builder = new RequestSpecBuilder()
                .setBaseUri(baseUri)
                .setContentType(ContentType.JSON)
                .setAccept(ContentType.JSON)
                .setRelaxedHTTPSValidation()
                .addHeader(HttpHeaders.ACCEPT, ContentType.JSON.getAcceptHeader());

        if (ConfigManager.getBoolean("logging.enabled", true)) {
            builder.addFilter(new RequestLoggingFilter());
            builder.addFilter(new ResponseLoggingFilter());
        }

        return builder.build();
    }

    public static RequestSpecification jsonRequestSpec(String baseUri) {
        return new RequestSpecBuilder()
                .addRequestSpecification(baseRequestSpec(baseUri))
                .build();
    }

    public static RequestSpecification bearerRequestSpec(String baseUri, String token) {
        return new RequestSpecBuilder()
                .addRequestSpecification(jsonRequestSpec(baseUri))
                .addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .build();
    }
}
