package org.kobol_lang.api.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SecurityContractsTest {
    @Test
    void buildsImmutablePrincipal() {
        SecurityPrincipal principal = SecurityPrincipal.builder(AuthenticationMethod.BEARER_TOKEN)
            .subject("alice")
            .issuer("https://issuer.test")
            .audience(java.util.Arrays.asList("orders"))
            .scopes(java.util.Arrays.asList("orders:read"))
            .issuedAt(Instant.parse("2026-01-01T00:00:00Z"))
            .expiresAt(Instant.parse("2026-01-01T01:00:00Z"))
            .claims(java.util.Collections.singletonMap("tenant", "acme"))
            .build();

        assertEquals("alice", principal.subject());
        assertEquals("acme", principal.claimAsString("tenant"));
        assertTrue(principal.hasScope("orders:read"));
        assertFalse(principal.hasAnyScope("orders:write"));
        assertThrows(
            UnsupportedOperationException.class,
            () -> principal.claims().put("x", "y")
        );
        assertThrows(UnsupportedOperationException.class, () -> principal.scopes().add("x"));
    }

    @Test
    void requiresSubjectAndOrderedTimes() {
        assertThrows(
            IllegalArgumentException.class,
            () -> SecurityPrincipal.builder(AuthenticationMethod.MTLS).build()
        );
        assertThrows(
            IllegalArgumentException.class,
            () -> SecurityPrincipal.builder(AuthenticationMethod.MTLS)
                .subject("alice")
                .issuedAt(Instant.parse("2026-01-01T01:00:00Z"))
                .expiresAt(Instant.parse("2026-01-01T00:00:00Z"))
                .build()
        );
    }

    @Test
    void requiringScopesRejectsMissingOnes() {
        SecurityPrincipal principal = SecurityPrincipal.builder(AuthenticationMethod.BEARER_TOKEN)
            .subject("alice")
            .scopes(java.util.Arrays.asList("orders:read"))
            .build();

        ScopeGuard.requireAll(principal, "orders:read");
        ScopeGuard.requireAny(principal, "orders:write", "orders:read");

        ApiSecurityException missing = assertThrows(
            ApiSecurityException.class,
            () -> ScopeGuard.requireAll(principal, "orders:read", "orders:write")
        );
        assertEquals(ApiSecurityCodes.INSUFFICIENT_SCOPE, missing.getCode());
        assertEquals(SecurityErrorCategory.AUTHORIZATION, missing.getCategory());

        assertThrows(
            ApiSecurityException.class,
            () -> ScopeGuard.requireAny(principal, "orders:write", "orders:admin")
        );
    }

    @Test
    void scopeGuardRequiresAtLeastOneScope() {
        SecurityPrincipal principal = SecurityPrincipal.builder(AuthenticationMethod.BEARER_TOKEN)
            .subject("alice")
            .build();

        assertThrows(
            IllegalArgumentException.class,
            () -> ScopeGuard.requireAll(principal)
        );
    }

    @Test
    void exceptionCarriesCodeCategoryAndRemediation() {
        ApiSecurityException failure = ApiSecurityException.of(
            ApiSecurityCodes.TOKEN_EXPIRED,
            SecurityErrorCategory.AUTHENTICATION,
            "expired",
            "refresh"
        );

        assertEquals(ApiSecurityCodes.TOKEN_EXPIRED, failure.getCode());
        assertEquals(SecurityErrorCategory.AUTHENTICATION, failure.getCategory());
        assertEquals("refresh", failure.getRemediation());
        assertEquals("expired", failure.getMessage());
    }

    @Test
    void acceptingValidatorReturnsConfiguredSubject() {
        SecurityPrincipal principal = TokenValidator.accepting("service")
            .validate("any-token");

        assertEquals("service", principal.subject());
        assertEquals(AuthenticationMethod.BEARER_TOKEN, principal.method());
    }
}
