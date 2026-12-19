package org.kobol_lang.api.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CorsPolicyTest {
    private static final String ORIGIN = "https://app.example.test";

    @Test
    void allowsSimpleCrossOriginRequest() {
        CorsDecision decision = policy().evaluate(CorsRequest.crossOrigin(ORIGIN, "GET"));

        assertTrue(decision.allowed());
        assertTrue(decision.isCorsRequest());
        assertEquals(ORIGIN, decision.headers().get("Access-Control-Allow-Origin"));
        assertEquals("true", decision.headers().get("Access-Control-Allow-Credentials"));
        assertEquals("Origin", decision.headers().get("Vary"));
        assertEquals("x-request-id", decision.headers().get("Access-Control-Expose-Headers"));
    }

    @Test
    void allowsPreflightForConfiguredMethodAndHeaders() {
        CorsDecision decision = policy().evaluate(
            CorsRequest.preflight(
                ORIGIN, "POST", java.util.Arrays.asList("Content-Type", "Authorization")
            )
        );

        assertTrue(decision.allowed());
        Map<String, String> headers = decision.headers();
        assertTrue(headers.get("Access-Control-Allow-Methods").contains("POST"));
        assertTrue(headers.get("Access-Control-Allow-Headers").contains("authorization"));
        assertEquals("120", headers.get("Access-Control-Max-Age"));
    }

    @Test
    void rejectsUnknownOrigin() {
        assertDenied(
            ApiSecurityCodes.CORS_ORIGIN_REJECTED,
            policy().evaluate(CorsRequest.crossOrigin("https://evil.example.test", "GET"))
        );
    }

    @Test
    void rejectsOriginWithPath() {
        assertDenied(
            ApiSecurityCodes.CORS_ORIGIN_REJECTED,
            policy().evaluate(CorsRequest.crossOrigin(ORIGIN + "/path", "GET"))
        );
    }

    @Test
    void rejectsDisallowedPreflightMethod() {
        assertDenied(
            ApiSecurityCodes.CORS_METHOD_REJECTED,
            policy().evaluate(
                CorsRequest.preflight(ORIGIN, "DELETE", java.util.Collections.emptyList())
            )
        );
    }

    @Test
    void rejectsDisallowedPreflightHeader() {
        assertDenied(
            ApiSecurityCodes.CORS_HEADER_REJECTED,
            policy().evaluate(
                CorsRequest.preflight(
                    ORIGIN, "GET", java.util.Arrays.asList("x-secret-header")
                )
            )
        );
    }

    @Test
    void normalizesDefaultPortAndHostCase() {
        CorsPolicy policy = CorsPolicy.builder()
            .allowOrigin("https://APP.example.test:443")
            .allowMethod("GET")
            .build();

        assertTrue(policy.evaluate(CorsRequest.crossOrigin(ORIGIN, "GET")).allowed());
    }

    @Test
    void wildcardOriginHasNoVaryAndNoCredentials() {
        CorsPolicy policy = CorsPolicy.builder()
            .allowAnyOrigin()
            .allowMethod("GET")
            .build();

        CorsDecision decision = policy.evaluate(CorsRequest.crossOrigin(ORIGIN, "GET"));

        assertTrue(decision.allowed());
        assertEquals("*", decision.headers().get("Access-Control-Allow-Origin"));
        assertFalse(decision.headers().containsKey("Access-Control-Allow-Credentials"));
        assertFalse(decision.headers().containsKey("Vary"));
    }

    @Test
    void nonCorsRequestIsAllowedWithoutHeaders() {
        CorsDecision decision = policy().evaluate(CorsRequest.withoutOrigin("GET"));

        assertTrue(decision.allowed());
        assertFalse(decision.isCorsRequest());
        assertTrue(decision.headers().isEmpty());
    }

    @Test
    void requireAllowedThrowsWithRejectionCode() {
        CorsDecision decision = policy().evaluate(
            CorsRequest.crossOrigin("https://evil.example.test", "GET")
        );

        ApiSecurityException failure = assertThrows(
            ApiSecurityException.class,
            decision::requireAllowed
        );
        assertEquals(ApiSecurityCodes.CORS_ORIGIN_REJECTED, failure.getCode());
    }

    @Test
    void wildcardCannotCombineWithCredentials() {
        assertThrows(
            IllegalArgumentException.class,
            () -> CorsPolicy.builder().allowAnyOrigin().allowMethod("GET")
                .allowCredentials(true).build()
        );
    }

    @Test
    void cannotMixWildcardAndSpecificOrigins() {
        assertThrows(
            IllegalArgumentException.class,
            () -> CorsPolicy.builder().allowOrigin(ORIGIN).allowAnyOrigin()
        );
        assertThrows(
            IllegalArgumentException.class,
            () -> CorsPolicy.builder().allowAnyOrigin().allowOrigin(ORIGIN)
        );
    }

    @Test
    void requiresAnOriginAndAMethod() {
        assertThrows(
            IllegalArgumentException.class,
            () -> CorsPolicy.builder().allowMethod("GET").build()
        );
        assertThrows(
            IllegalArgumentException.class,
            () -> CorsPolicy.builder().allowOrigin(ORIGIN).build()
        );
    }

    @Test
    void rejectsNegativeMaxAge() {
        assertThrows(
            IllegalArgumentException.class,
            () -> CorsPolicy.builder().allowOrigin(ORIGIN).allowMethod("GET").maxAgeSeconds(-1).build()
        );
    }

    private static CorsPolicy policy() {
        return CorsPolicy.builder()
            .allowOrigin(ORIGIN)
            .allowMethod("GET")
            .allowMethod("POST")
            .allowHeader("content-type")
            .allowHeader("authorization")
            .exposeHeader("x-request-id")
            .allowCredentials(true)
            .maxAgeSeconds(120)
            .build();
    }

    private static void assertDenied(String code, CorsDecision decision) {
        assertFalse(decision.allowed());
        assertEquals(code, decision.rejectionCode());
    }
}
