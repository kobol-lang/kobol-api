package org.kobol_lang.api.openapi;

/** Validation helpers shared by the OpenAPI contracts. */
final class Guards {
    private Guards() {
    }

    static String text(String value, String label) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(label + " is required");
        }
        return value;
    }

    static String optionalText(String value, String label) {
        if (value != null) {
            text(value, label);
        }
        return value;
    }

    static <T> T nonNull(T value, String label) {
        if (value == null) {
            throw new NullPointerException(label + " is required");
        }
        return value;
    }

    static void notNull(Object value, String label) {
        nonNull(value, label);
    }
}
