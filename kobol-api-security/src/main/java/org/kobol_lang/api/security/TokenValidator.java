package org.kobol_lang.api.security;

/**
 * Validates a bearer access token and returns the caller identity.
 *
 * <p>Implementations reject an invalid token with an
 * {@link ApiSecurityException}; they never return {@code null}.
 */
@FunctionalInterface
public interface TokenValidator {
    /**
     * Validates one access token.
     *
     * @param accessToken the raw token, without the {@code Bearer } scheme
     * @return the authenticated principal
     * @throws ApiSecurityException when the token is missing, malformed, or invalid
     */
    SecurityPrincipal validate(String accessToken);

    /** A validator that accepts every non-blank token as the given subject. */
    static TokenValidator accepting(String subject) {
        String checkedSubject = Guards.text(subject, "Subject");
        return token -> SecurityPrincipal.builder(AuthenticationMethod.BEARER_TOKEN)
            .subject(checkedSubject)
            .build();
    }
}
