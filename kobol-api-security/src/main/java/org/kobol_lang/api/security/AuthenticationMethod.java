package org.kobol_lang.api.security;

/** How a caller proved its identity. */
public enum AuthenticationMethod {
    /** A validated OAuth2 or OIDC bearer access token. */
    BEARER_TOKEN,
    /** A validated mutual-TLS client certificate chain. */
    MTLS
}
