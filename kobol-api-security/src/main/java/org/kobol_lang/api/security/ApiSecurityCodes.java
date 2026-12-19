package org.kobol_lang.api.security;

/**
 * Stable diagnostic codes emitted by API security contracts and adapters.
 *
 * <p>A caller can branch on the code. The message and remediation are for
 * humans and may change; the code is part of the contract.
 */
public final class ApiSecurityCodes {
    /** A caller supplied an invalid name, policy, or request value. */
    public static final String INVALID_ARGUMENT = "INVALID_ARGUMENT";
    /** No bearer token was supplied. */
    public static final String TOKEN_MISSING = "TOKEN_MISSING";
    /** The bearer token is present but not a well-formed signed JWT. */
    public static final String TOKEN_MALFORMED = "TOKEN_MALFORMED";
    /** The token has expired. */
    public static final String TOKEN_EXPIRED = "TOKEN_EXPIRED";
    /** The token is not valid yet. */
    public static final String TOKEN_NOT_YET_VALID = "TOKEN_NOT_YET_VALID";
    /** The token signature did not verify against the configured key set. */
    public static final String TOKEN_SIGNATURE_INVALID = "TOKEN_SIGNATURE_INVALID";
    /** The signing key could not be retrieved from the configured key source. */
    public static final String TOKEN_KEY_UNAVAILABLE = "TOKEN_KEY_UNAVAILABLE";
    /** The token issuer does not match the configured issuer. */
    public static final String TOKEN_ISSUER_MISMATCH = "TOKEN_ISSUER_MISMATCH";
    /** The token audience does not intersect the configured audience. */
    public static final String TOKEN_AUDIENCE_MISMATCH = "TOKEN_AUDIENCE_MISMATCH";
    /** The token uses a signing algorithm that the policy does not allow. */
    public static final String TOKEN_ALGORITHM_NOT_ALLOWED = "TOKEN_ALGORITHM_NOT_ALLOWED";
    /** The principal lacks a required scope. */
    public static final String INSUFFICIENT_SCOPE = "INSUFFICIENT_SCOPE";
    /** No client certificate chain was supplied. */
    public static final String MTLS_CHAIN_MISSING = "MTLS_CHAIN_MISSING";
    /** The client certificate chain did not validate against the trust anchors. */
    public static final String MTLS_CHAIN_INVALID = "MTLS_CHAIN_INVALID";
    /** The request origin is not allowed by the CORS policy. */
    public static final String CORS_ORIGIN_REJECTED = "CORS_ORIGIN_REJECTED";
    /** The requested method is not allowed by the CORS policy. */
    public static final String CORS_METHOD_REJECTED = "CORS_METHOD_REJECTED";
    /** A requested header is not allowed by the CORS policy. */
    public static final String CORS_HEADER_REJECTED = "CORS_HEADER_REJECTED";

    private ApiSecurityCodes() {
    }
}
