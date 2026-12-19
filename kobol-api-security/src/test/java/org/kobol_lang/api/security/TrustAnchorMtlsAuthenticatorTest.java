package org.kobol_lang.api.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.List;
import org.junit.jupiter.api.Test;

class TrustAnchorMtlsAuthenticatorTest {
    @Test
    void acceptsChainAnchoredByTrustedRoot() {
        TrustAnchorMtlsAuthenticator authenticator = authenticator();

        SecurityPrincipal principal = authenticator.authenticate(
            new X509Certificate[] {cert("leaf.pem"), cert("root.pem")}
        );

        assertEquals(AuthenticationMethod.MTLS, principal.method());
        assertTrue(principal.subject().contains("CN=orders-client"));
        assertTrue(
            ((List<?>) principal.claim("subjectAlternativeNames")).contains("dns:orders.internal")
        );
    }

    @Test
    void acceptsLeafWhoseIssuerIsTheTrustAnchor() {
        SecurityPrincipal principal = authenticator().authenticate(
            new X509Certificate[] {cert("leaf.pem")}
        );

        assertTrue(principal.subject().contains("CN=orders-client"));
    }

    @Test
    void acceptsDirectlyTrustedLeaf() {
        X509Certificate root = cert("root.pem");

        SecurityPrincipal principal = new TrustAnchorMtlsAuthenticator(
            java.util.Arrays.asList(root)
        )
            .authenticate(new X509Certificate[] {root});

        assertEquals(AuthenticationMethod.MTLS, principal.method());
    }

    @Test
    void rejectsMissingChain() {
        assertCode(ApiSecurityCodes.MTLS_CHAIN_MISSING, () -> authenticator().authenticate(null));
        assertCode(
            ApiSecurityCodes.MTLS_CHAIN_MISSING,
            () -> authenticator().authenticate(new X509Certificate[0])
        );
    }

    @Test
    void rejectsExpiredCertificate() {
        assertCode(
            ApiSecurityCodes.MTLS_CHAIN_INVALID,
            () -> authenticator().authenticate(
                new X509Certificate[] {cert("expired.pem"), cert("root.pem")}
            )
        );
    }

    @Test
    void rejectsUntrustedChain() {
        assertCode(
            ApiSecurityCodes.MTLS_CHAIN_INVALID,
            () -> authenticator().authenticate(
                new X509Certificate[] {cert("foreign.pem"), cert("other.pem")}
            )
        );
    }

    @Test
    void requiresTrustAnchor() {
        assertThrows(
            IllegalArgumentException.class,
            () -> new TrustAnchorMtlsAuthenticator(java.util.Collections.emptyList())
        );
    }

    private static TrustAnchorMtlsAuthenticator authenticator() {
        return new TrustAnchorMtlsAuthenticator(
            java.util.Arrays.asList(cert("root.pem"))
        );
    }

    private static X509Certificate cert(String name) {
        try (InputStream input = TrustAnchorMtlsAuthenticatorTest.class.getResourceAsStream(
            "/certs/" + name
        )) {
            if (input == null) {
                throw new IllegalStateException("Missing test certificate: " + name);
            }
            return (X509Certificate) CertificateFactory.getInstance("X.509")
                .generateCertificate(input);
        } catch (Exception failure) {
            throw new IllegalStateException("Could not load test certificate: " + name, failure);
        }
    }

    private static void assertCode(String expected, Runnable action) {
        ApiSecurityException failure = assertThrows(ApiSecurityException.class, action::run);
        assertEquals(expected, failure.getCode());
    }
}
