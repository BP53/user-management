package api.base;

import api.config.ConfigManager;
import io.restassured.builder.ResponseSpecBuilder;
import io.restassured.specification.ResponseSpecification;
import org.hamcrest.Matchers;

import java.util.concurrent.TimeUnit;

public final class ResponseSpecFactory {

    private ResponseSpecFactory() {
    }

    public static ResponseSpecification okJson() {
        return new ResponseSpecBuilder()
                .expectStatusCode(200)
                .expectContentType(io.restassured.http.ContentType.JSON)
                .build();
    }

    public static ResponseSpecification withinMaxResponseTime() {
        long maxMillis = ConfigManager.getInt("api.max.response.time.ms", 5000);
        return new ResponseSpecBuilder()
                .expectResponseTime(Matchers.lessThan(maxMillis), TimeUnit.MILLISECONDS)
                .build();
    }
}
