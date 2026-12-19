package org.kobol_lang.api.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jwt.JWTClaimsSet;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import org.junit.jupiter.api.Test;

class JwtTokenValidatorTest {
    @Test
    void acceptsValidTokenAndMapsScopes() {
        JWTClaimsSet claims = JwtTestSupport.claims()
            .claim("scope", "orders:read orders:write")
            .build();

        SecurityPrincipal principal = JwtTestSupport.validator()
            .validate(JwtTestSupport.sign(claims));

        assertEquals(AuthenticationMethod.BEARER_TOKEN, principal.method());
        assertEquals("alice", principal.subject());
        assertEquals(JwtTestSupport.ISSUER, principal.issuer());
        assertEquals(
            java.util.Arrays.asList(JwtTestSupport.AUDIENCE),
            principal.audience()
        );
        assertTrue(principal.hasScope("orders:read"));
        assertTrue(principal.hasAllScopes("orders:read", "orders:write"));
    }

    @Test
    void readsArrayScopesFromScpClaim() {
        JWTClaimsSet claims = JwtTestSupport.claims()
            .claim("scp", java.util.Arrays.asList("orders:read", "orders:admin"))
            .build();

        SecurityPrincipal principal = JwtTestSupport.validator()
            .validate(JwtTestSupport.sign(claims));

        assertTrue(principal.hasAnyScope("orders:admin", "orders:missing"));
    }

    @Test
    void rejectsMissingToken() {
        assertCode(ApiSecurityCodes.TOKEN_MISSING, () -> JwtTestSupport.validator().validate(" "));
    }

    @Test
    void rejectsMalformedToken() {
        assertCode(
            ApiSecurityCodes.TOKEN_MALFORMED,
            () -> JwtTestSupport.validator().validate("not-a-jwt")
        );
    }

    @Test
    void rejectsExpiredToken() {
        JWTClaimsSet claims = JwtTestSupport.claims()
            .expirationTime(Date.from(Instant.now().minusSeconds(3600)))
            .build();

        assertCode(
            ApiSecurityCodes.TOKEN_EXPIRED,
            () -> JwtTestSupport.validator().validate(JwtTestSupport.sign(claims))
        );
    }

    @Test
    void rejectsTokenThatIsNotYetValid() {
        JWTClaimsSet claims = JwtTestSupport.claims()
            .notBeforeTime(Date.from(Instant.now().plusSeconds(3600)))
            .build();

        assertCode(
            ApiSecurityCodes.TOKEN_NOT_YET_VALID,
            () -> JwtTestSupport.validator().validate(JwtTestSupport.sign(claims))
        );
    }

    @Test
    void rejectsWrongIssuer() {
        JWTClaimsSet claims = JwtTestSupport.claims()
            .issuer("https://evil.example.test")
            .build();

        assertCode(
            ApiSecurityCodes.TOKEN_ISSUER_MISMATCH,
            () -> JwtTestSupport.validator().validate(JwtTestSupport.sign(claims))
        );
    }

    @Test
    void rejectsWrongAudience() {
        JWTClaimsSet claims = JwtTestSupport.claims()
            .audience("payments")
            .build();

        assertCode(
            ApiSecurityCodes.TOKEN_AUDIENCE_MISMATCH,
            () -> JwtTestSupport.validator().validate(JwtTestSupport.sign(claims))
        );
    }

    @Test
    void rejectsBadSignature() {
        JWTClaimsSet claims = JwtTestSupport.claims().build();
        String token = JwtTestSupport.sign(
            JwtTestSupport.OTHER_KEY,
            claims,
            JWSAlgorithm.RS256
        );

        assertCode(
            ApiSecurityCodes.TOKEN_SIGNATURE_INVALID,
            () -> JwtTestSupport.validator().validate(token)
        );
    }

    @Test
    void rejectsDisallowedAlgorithm() {
        JwtTokenValidator validator = JwtTokenValidator.builder()
            .issuer(JwtTestSupport.ISSUER)
            .jwksJson(JwtTestSupport.jwksJson())
            .allowedAlgorithms(java.util.Arrays.asList("ES256"))
            .build();

        assertCode(
            ApiSecurityCodes.TOKEN_ALGORITHM_NOT_ALLOWED,
            () -> validator.validate(JwtTestSupport.sign(JwtTestSupport.claims().build()))
        );
    }

    @Test
    void rejectsTokenWithoutSubject() {
        JWTClaimsSet claims = JwtTestSupport.claims().subject(null).build();

        assertCode(
            ApiSecurityCodes.TOKEN_MALFORMED,
            () -> JwtTestSupport.validator().validate(JwtTestSupport.sign(claims))
        );
    }

    @Test
    void rejectsTokenWithoutExpiry() {
        JWTClaimsSet claims = JwtTestSupport.claims().expirationTime(null).build();

        assertCode(
            ApiSecurityCodes.TOKEN_MALFORMED,
            () -> JwtTestSupport.validator().validate(JwtTestSupport.sign(claims))
        );
    }

    @Test
    void requiresAnIssuer() {
        assertThrows(
            IllegalArgumentException.class,
            () -> JwtTokenValidator.builder().jwksJson(JwtTestSupport.jwksJson()).build()
        );
    }

    @Test
    void requiresAKeySource() {
        assertThrows(
            IllegalArgumentException.class,
            () -> JwtTokenValidator.builder().issuer(JwtTestSupport.ISSUER).build()
        );
    }

    @Test
    void rejectsSymmetricAlgorithmInPolicy() {
        assertThrows(
            IllegalArgumentException.class,
            () -> JwtTokenValidator.builder().allowedAlgorithms(
                java.util.Arrays.asList("HS256")
            )
        );
    }

    @Test
    void rejectsInvalidJwksJson() {
        assertThrows(
            IllegalArgumentException.class,
            () -> JwtTokenValidator.builder()
                .issuer(JwtTestSupport.ISSUER)
                .jwksJson("{not-json")
                .build()
        );
    }

    private static void assertCode(String expected, Runnable action) {
        ApiSecurityException failure = assertThrows(ApiSecurityException.class, action::run);
        assertEquals(expected, failure.getCode());
    }
}
