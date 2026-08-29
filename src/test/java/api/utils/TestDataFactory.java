package api.utils;

import api.models.RegisterRequest;

public final class TestDataFactory {

    private TestDataFactory() {
    }

    public static String uniqueEmail(String prefix) {
        return prefix + "." + System.nanoTime() + "@api.framework.test";
    }

    public static RegisterRequest validRegisterRequest(String prefix) {
        return new RegisterRequest(
                "Framework User",
                uniqueEmail(prefix),
                "register12"
        );
    }
}
