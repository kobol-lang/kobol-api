package org.kobol_lang.api.security;

/**
 * Validation helpers shared by the API security contracts.
 *
 * <p>Guards return the checked value so a constructor or builder can assign and
 * validate in one expression. They throw an {@link IllegalArgumentException}
 * for a blank value and a {@link NullPointerException} for a missing value.
 */
final class Guards {
    private Guards() {
    }

    static String text(String value, String label) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(label + " is required");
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
        if (value == null) {
            throw new NullPointerException(label + " is required");
        }
    }
}
