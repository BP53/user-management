package api.utils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchema;

public final class SchemaValidator {

    private SchemaValidator() {
    }

    public static Object matches(String schemaClasspath) {
        return matchesJsonSchema(loadSchema(schemaClasspath));
    }

    private static String loadSchema(String schemaClasspath) {
        try (InputStream stream = SchemaValidator.class.getClassLoader().getResourceAsStream(schemaClasspath)) {
            if (stream == null) {
                throw new IllegalArgumentException("Missing schema resource: " + schemaClasspath);
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to load schema: " + schemaClasspath, exception);
        }
    }
}
