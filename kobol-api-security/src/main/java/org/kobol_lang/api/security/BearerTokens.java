package org.kobol_lang.api.security;

/**
 * Extracts and formats an RFC 6750 bearer token.
 *
 * <p>The scheme is matched case-insensitively. Exactly one scheme separator is
 * expected; a token that contains whitespace is rejected as malformed.
 */
public final class BearerTokens {
    private static final String SCHEME = "Bearer";

    private BearerTokens() {
    }

    /**
     * Extracts the token from an {@code Authorization} header value.
     *
     * @param authorizationHeader the raw header value; may be {@code null}
     * @return the token without the scheme
     * @throws ApiSecurityException with {@code TOKEN_MISSING} or {@code TOKEN_MALFORMED}
     */
    public static String extract(String authorizationHeader) {
        if (authorizationHeader == null || authorizationHeader.trim().isEmpty()) {
            throw missing();
        }

        String value = authorizationHeader.trim();
        int separator = value.indexOf(' ');
        if (separator <= 0 || separator == value.length() - 1) {
            throw malformed();
        }

        String scheme = value.substring(0, separator);
        String token = value.substring(separator + 1).trim();
        if (!SCHEME.equalsIgnoreCase(scheme) || token.isEmpty()) {
            throw malformed();
        }
        for (int index = 0; index < token.length(); index++) {
            if (Character.isWhitespace(token.charAt(index))) {
                throw malformed();
            }
        }
        return token;
    }

    /** Formats a token as an {@code Authorization} header value. */
    public static String header(String accessToken) {
        return SCHEME + " " + Guards.text(accessToken, "Access token");
    }

    private static ApiSecurityException missing() {
        return ApiSecurityException.of(
            ApiSecurityCodes.TOKEN_MISSING,
            SecurityErrorCategory.AUTHENTICATION,
            "A bearer access token is required",
            "Send an Authorization: Bearer <token> header"
        );
    }

    private static ApiSecurityException malformed() {
        return ApiSecurityException.of(
            ApiSecurityCodes.TOKEN_MALFORMED,
            SecurityErrorCategory.AUTHENTICATION,
            "The Authorization header is not a valid bearer token",
            "Use the form: Authorization: Bearer <token>"
        );
    }
}
