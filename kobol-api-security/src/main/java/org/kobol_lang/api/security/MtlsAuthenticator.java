package org.kobol_lang.api.security;

import java.security.cert.X509Certificate;

/**
 * Authenticates a mutual-TLS client from its certificate chain.
 *
 * <p>The first certificate is the leaf. Implementations must validate the whole
 * chain and reject a missing, expired, or untrusted chain with an
 * {@link ApiSecurityException}; they never return {@code null}.
 */
@FunctionalInterface
public interface MtlsAuthenticator {
    /**
     * Authenticates one client certificate chain.
     *
     * @param chain the TLS peer chain, leaf first; may be {@code null}
     * @return the authenticated principal
     * @throws ApiSecurityException when the chain is missing or invalid
     */
    SecurityPrincipal authenticate(X509Certificate[] chain);
}
