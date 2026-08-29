package api.config;

public enum Environment {
    LOCAL,
    CI,
    STAGING;

    public static Environment current() {
        String value = System.getenv("TEST_ENV");
        if (value == null || value.isBlank()) {
            value = ConfigManager.get("environment", "local");
        }
        return Environment.valueOf(value.trim().toUpperCase());
    }
}
