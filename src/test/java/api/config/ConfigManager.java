package api.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public final class ConfigManager {

    private static final Properties PROPERTIES = new Properties();

    static {
        load("config/config.properties");
        load("config/config-" + Environment.current().name().toLowerCase() + ".properties");
    }

    private ConfigManager() {
    }

    private static void load(String resourcePath) {
        try (InputStream stream = ConfigManager.class.getClassLoader().getResourceAsStream(resourcePath)) {
            if (stream != null) {
                PROPERTIES.load(stream);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to load configuration: " + resourcePath, exception);
        }
    }

    public static String get(String key, String defaultValue) {
        String envKey = key.toUpperCase().replace('.', '_');
        String envValue = System.getenv(envKey);
        if (envValue != null && !envValue.isBlank()) {
            return envValue;
        }
        return PROPERTIES.getProperty(key, defaultValue);
    }

    public static int getInt(String key, int defaultValue) {
        return Integer.parseInt(get(key, String.valueOf(defaultValue)));
    }

    public static boolean getBoolean(String key, boolean defaultValue) {
        return Boolean.parseBoolean(get(key, String.valueOf(defaultValue)));
    }

    public static String resolveBaseUrl(int localPort) {
        String override = System.getenv("API_BASE_URL");
        if (override != null && !override.isBlank()) {
            return trimTrailingSlash(override);
        }
        String template = get("api.base.url", "http://localhost:{port}");
        return trimTrailingSlash(template.replace("{port}", String.valueOf(localPort)));
    }

    private static String trimTrailingSlash(String value) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
