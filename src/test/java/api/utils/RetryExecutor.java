package api.utils;

import api.config.ConfigManager;

import java.util.function.Supplier;

public final class RetryExecutor {

    private RetryExecutor() {
    }

    public static <T> T runWithRetry(Supplier<T> action) {
        int attempts = ConfigManager.getInt("api.retry.attempts", 1);
        RuntimeException lastFailure = null;

        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                return action.get();
            } catch (RuntimeException exception) {
                lastFailure = exception;
                if (attempt == attempts) {
                    break;
                }
                sleep(ConfigManager.getInt("api.retry.delay.ms", 250));
            }
        }

        throw lastFailure;
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Retry interrupted", exception);
        }
    }
}
