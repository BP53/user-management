package api.utils;

import com.fasterxml.jackson.databind.JsonNode;

import java.io.IOException;
import java.io.InputStream;

public final class TestDataLoader {

    private TestDataLoader() {
    }

    public static JsonNode loadJson(String resourcePath) {
        try (InputStream stream = TestDataLoader.class.getClassLoader().getResourceAsStream(resourcePath)) {
            if (stream == null) {
                throw new IllegalArgumentException("Missing test data resource: " + resourcePath);
            }
            return JsonUtils.mapper().readTree(stream);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to load test data: " + resourcePath, exception);
        }
    }

    public static String text(String resourcePath) {
        return loadJson(resourcePath).toString();
    }
}
