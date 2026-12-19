package org.kobol_lang.api.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.RemoteKeySourceException;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.jwk.source.JWKSourceBuilder;
import com.nimbusds.jose.proc.BadJOSEException;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jose.util.DefaultResourceRetriever;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import java.io.IOException;
import java.net.URL;
import java.text.ParseException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Nimbus-backed validator for signed JWT bearer access tokens.
 *
 * <p>The validator verifies the signature against a static JWK set or a remote
 * JWKS URL, then checks the issuer, audience, expiry, not-before time, subject,
 * and allowed algorithms. Nimbus types stay internal; callers see only
 * {@link SecurityPrincipal} and {@link ApiSecurityException}.
 *
 * <p>The default clock skew is 30 seconds. A higher skew weakens expiry
 * checking; keep it small.
 */
public final class JwtTokenValidator implements TokenValidator {
    private static final List<String> DEFAULT_ALGORITHMS = Arrays.asList(
        "RS256",
        "RS384",
        "RS512",
        "PS256",
        "PS384",
        "PS512",
        "ES256",
        "ES384",
        "ES512",
        "EdDSA"
    );

    private final String issuer;
    private final List<String> audience;
    private final Set<JWSAlgorithm> allowedAlgorithms;
    private final long clockSkewSeconds;
    private final Clock clock;
    private final DefaultJWTProcessor<SecurityContext> processor;

    private JwtTokenValidator(Builder builder) {
        this.issuer = builder.issuer;
        this.audience = Collections.unmodifiableList(new ArrayList<String>(builder.audience));
        this.allowedAlgorithms = Collections.unmodifiableSet(
            new LinkedHashSet<JWSAlgorithm>(builder.allowedAlgorithms)
        );
        this.clockSkewSeconds = builder.clockSkewSeconds;
        this.clock = builder.clock;

        JWKSource<SecurityContext> source = keySource(builder);
        JWSVerificationKeySelector<SecurityContext> selector =
            new JWSVerificationKeySelector<SecurityContext>(this.allowedAlgorithms, source);
        DefaultJWTProcessor<SecurityContext> configured =
            new DefaultJWTProcessor<SecurityContext>();
        configured.setJWSKeySelector(selector);
        configured.setJWTClaimsSetVerifier((claims, context) -> {
            // Expiry and not-before times are checked below so the failure code is stable.
        });
        this.processor = configured;
    }

    public static Builder builder() {
        return new Builder();
    }

    @Override
    public SecurityPrincipal validate(String accessToken) {
        if (accessToken == null || accessToken.trim().isEmpty()) {
            throw missing();
        }

        SignedJWT signed;
        try {
            signed = SignedJWT.parse(accessToken.trim());
        } catch (ParseException failure) {
            throw malformed("The access token is not a signed JWT", failure);
        }

        JWSAlgorithm algorithm = signed.getHeader().getAlgorithm();
        if (algorithm == null || !allowedAlgorithms.contains(algorithm)) {
            throw algorithmNotAllowed();
        }

        JWTClaimsSet claims;
        try {
            claims = processor.process(signed, null);
        } catch (BadJOSEException failure) {
            if (isKeySourceFailure(failure)) {
                throw keyUnavailable(failure);
            }
            throw signatureInvalid(failure);
        } catch (JOSEException failure) {
            throw signatureInvalid(failure);
        }

        if (!issuer.equals(claims.getIssuer())) {
            throw issuerMismatch();
        }
        checkAudience(claims.getAudience());
        Instant expiresAt = checkExpiry(claims.getExpirationTime());
        checkNotBefore(claims.getNotBeforeTime());

        String subject = claims.getSubject();
        if (subject == null || subject.trim().isEmpty()) {
            throw malformed("The access token has no subject claim", null);
        }

        Date issueTime = claims.getIssueTime();
        return SecurityPrincipal.builder(AuthenticationMethod.BEARER_TOKEN)
            .subject(subject)
            .issuer(claims.getIssuer())
            .audience(claims.getAudience())
            .scopes(extractScopes(claims))
            .issuedAt(issueTime == null ? null : issueTime.toInstant())
            .expiresAt(expiresAt)
            .claims(claims.getClaims())
            .build();
    }

    private void checkAudience(List<String> actual) {
        if (audience.isEmpty()) {
            return;
        }
        if (actual != null) {
            for (String candidate : actual) {
                if (audience.contains(candidate)) {
                    return;
                }
            }
        }
        throw audienceMismatch();
    }

    private Instant checkExpiry(Date expiration) {
        if (expiration == null) {
            throw malformed("The access token has no expiration claim", null);
        }
        Instant expiry = expiration.toInstant();
        if (clock.instant().isAfter(expiry.plusSeconds(clockSkewSeconds))) {
            throw expired();
        }
        return expiry;
    }

    private void checkNotBefore(Date notBefore) {
        if (notBefore == null) {
            return;
        }
        if (clock.instant().plusSeconds(clockSkewSeconds).isBefore(notBefore.toInstant())) {
            throw notYetValid();
        }
    }

    private static Set<String> extractScopes(JWTClaimsSet claims) {
        Set<String> scopes = new LinkedHashSet<String>();
        addScopes(scopes, claims.getClaim("scope"));
        addScopes(scopes, claims.getClaim("scp"));
        return scopes;
    }

    private static void addScopes(Set<String> target, Object claim) {
        if (claim instanceof String) {
            String text = (String) claim;
            for (String part : text.trim().split("\\s+")) {
                if (!part.isEmpty()) {
                    target.add(part);
                }
            }
        } else if (claim instanceof Collection<?>) {
            Collection<?> values = (Collection<?>) claim;
            for (Object value : values) {
                if (value != null) {
                    String text = value.toString().trim();
                    if (!text.isEmpty()) {
                        target.add(text);
                    }
                }
            }
        }
    }

    private static boolean isKeySourceFailure(Throwable failure) {
        Throwable current = failure;
        while (current != null) {
            if (current instanceof IOException || current instanceof RemoteKeySourceException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private static JWKSource<SecurityContext> keySource(Builder builder) {
        if (builder.jwksJson != null) {
            try {
                return new ImmutableJWKSet<SecurityContext>(JWKSet.parse(builder.jwksJson));
            } catch (ParseException failure) {
                throw new IllegalArgumentException("The JWKS JSON is invalid", failure);
            }
        }
        DefaultResourceRetriever retriever = new DefaultResourceRetriever(
            builder.connectTimeoutMillis,
            builder.readTimeoutMillis,
            builder.sizeLimitBytes
        );
        return JWKSourceBuilder.<SecurityContext>create(builder.jwksUrl, retriever)
            .cache(builder.jwksCacheSeconds, builder.jwksCacheRefreshSeconds)
            .build();
    }

    private static ApiSecurityException missing() {
        return ApiSecurityException.of(
            ApiSecurityCodes.TOKEN_MISSING,
            SecurityErrorCategory.AUTHENTICATION,
            "A bearer access token is required",
            "Send an Authorization: Bearer <token> header"
        );
    }

    private static ApiSecurityException malformed(String message, Throwable cause) {
        return ApiSecurityException.of(
            ApiSecurityCodes.TOKEN_MALFORMED,
            SecurityErrorCategory.AUTHENTICATION,
            message,
            "Send a signed JWT access token",
            cause
        );
    }

    private static ApiSecurityException signatureInvalid(Throwable cause) {
        return ApiSecurityException.of(
            ApiSecurityCodes.TOKEN_SIGNATURE_INVALID,
            SecurityErrorCategory.AUTHENTICATION,
            "The access token signature did not verify",
            "Check that the token came from the configured provider and that its key set is current",
            cause
        );
    }

    private static ApiSecurityException keyUnavailable(Throwable cause) {
        return ApiSecurityException.of(
            ApiSecurityCodes.TOKEN_KEY_UNAVAILABLE,
            SecurityErrorCategory.CONFIGURATION,
            "The token signing key could not be retrieved",
            "Check the JWKS URL, network reachability, and key cache freshness",
            cause
        );
    }

    private static ApiSecurityException algorithmNotAllowed() {
        return ApiSecurityException.of(
            ApiSecurityCodes.TOKEN_ALGORITHM_NOT_ALLOWED,
            SecurityErrorCategory.AUTHENTICATION,
            "The access token uses a signing algorithm that is not allowed",
            "Use an allowed asymmetric signing algorithm"
        );
    }

    private static ApiSecurityException issuerMismatch() {
        return ApiSecurityException.of(
            ApiSecurityCodes.TOKEN_ISSUER_MISMATCH,
            SecurityErrorCategory.AUTHENTICATION,
            "The access token issuer is not trusted",
            "Use a token from the configured issuer"
        );
    }

    private static ApiSecurityException audienceMismatch() {
        return ApiSecurityException.of(
            ApiSecurityCodes.TOKEN_AUDIENCE_MISMATCH,
            SecurityErrorCategory.AUTHENTICATION,
            "The access token audience is not accepted",
            "Request a token for this service audience"
        );
    }

    private static ApiSecurityException expired() {
        return ApiSecurityException.of(
            ApiSecurityCodes.TOKEN_EXPIRED,
            SecurityErrorCategory.AUTHENTICATION,
            "The access token has expired",
            "Obtain a fresh access token"
        );
    }

    private static ApiSecurityException notYetValid() {
        return ApiSecurityException.of(
            ApiSecurityCodes.TOKEN_NOT_YET_VALID,
            SecurityErrorCategory.AUTHENTICATION,
            "The access token is not valid yet",
            "Check the issuer clock and the configured clock skew"
        );
    }

    /** Mutable builder; {@link #build()} validates the complete validator. */
    public static final class Builder {
        private final List<String> audience = new ArrayList<String>();
        private final Set<JWSAlgorithm> allowedAlgorithms = new LinkedHashSet<JWSAlgorithm>();
        private String issuer;
        private URL jwksUrl;
        private String jwksJson;
        private int connectTimeoutMillis = 5000;
        private int readTimeoutMillis = 5000;
        private int sizeLimitBytes = 512 * 1024;
        private long jwksCacheSeconds = 300L;
        private long jwksCacheRefreshSeconds = 30L;
        private long clockSkewSeconds = 30L;
        private Clock clock = Clock.systemUTC();

        private Builder() {
            for (String name : DEFAULT_ALGORITHMS) {
                allowedAlgorithms.add(JWSAlgorithm.parse(name));
            }
        }

        public Builder issuer(String value) {
            this.issuer = value;
            return this;
        }

        public Builder audience(Collection<String> values) {
            this.audience.clear();
            if (values != null) {
                for (String value : values) {
                    this.audience.add(Guards.text(value, "Audience value"));
                }
            }
            return this;
        }

        /** Loads the signing keys from a remote JWKS endpoint. */
        public Builder jwksUrl(URL value) {
            this.jwksUrl = Guards.nonNull(value, "JWKS URL");
            this.jwksJson = null;
            return this;
        }

        /** Loads the signing keys from a static JWK set document. */
        public Builder jwksJson(String value) {
            this.jwksJson = Guards.text(value, "JWKS JSON");
            this.jwksUrl = null;
            return this;
        }

        public Builder jwksConnectTimeoutMillis(int value) {
            this.connectTimeoutMillis = value;
            return this;
        }

        public Builder jwksReadTimeoutMillis(int value) {
            this.readTimeoutMillis = value;
            return this;
        }

        public Builder jwksSizeLimitBytes(int value) {
            this.sizeLimitBytes = value;
            return this;
        }

        /** Sets how long a fetched JWK set stays cached, in seconds. */
        public Builder jwksCacheSeconds(long value) {
            this.jwksCacheSeconds = value;
            return this;
        }

        /** Sets the timeout for a background JWK set refresh, in seconds. */
        public Builder jwksCacheRefreshSeconds(long value) {
            this.jwksCacheRefreshSeconds = value;
            return this;
        }

        /** Replaces the allowed asymmetric signing algorithms. */
        public Builder allowedAlgorithms(Collection<String> names) {
            Guards.notNull(names, "Allowed algorithms");
            this.allowedAlgorithms.clear();
            for (String name : names) {
                this.allowedAlgorithms.add(parseAlgorithm(name));
            }
            return this;
        }

        public Builder clockSkewSeconds(long value) {
            this.clockSkewSeconds = value;
            return this;
        }

        /** Overrides the clock, primarily for tests. */
        public Builder clock(Clock value) {
            this.clock = Guards.nonNull(value, "Clock");
            return this;
        }

        public JwtTokenValidator build() {
            String checkedIssuer = Guards.text(issuer, "Issuer");
            if (jwksUrl == null && jwksJson == null) {
                throw new IllegalArgumentException("A JWKS URL or static JWKS JSON is required");
            }
            checkPositive(connectTimeoutMillis, "JWKS connect timeout");
            checkPositive(readTimeoutMillis, "JWKS read timeout");
            checkPositive(sizeLimitBytes, "JWKS size limit");
            checkPositive(jwksCacheSeconds, "JWKS cache time");
            checkPositive(jwksCacheRefreshSeconds, "JWKS cache refresh timeout");
            if (clockSkewSeconds < 0L) {
                throw new IllegalArgumentException("Clock skew must be zero or greater");
            }
            if (allowedAlgorithms.isEmpty()) {
                throw new IllegalArgumentException("At least one allowed algorithm is required");
            }
            this.issuer = checkedIssuer;
            return new JwtTokenValidator(this);
        }

        private static JWSAlgorithm parseAlgorithm(String name) {
            String checked = Guards.text(name, "Algorithm name").trim();
            JWSAlgorithm algorithm;
            try {
                algorithm = JWSAlgorithm.parse(checked);
            } catch (IllegalArgumentException failure) {
                throw new IllegalArgumentException("Unknown JWS algorithm: " + checked, failure);
            }
            if (algorithm == null || !JWSAlgorithm.Family.SIGNATURE.contains(algorithm)) {
                throw new IllegalArgumentException(
                    "Algorithm must be an asymmetric signature algorithm: " + checked
                );
            }
            return algorithm;
        }

        private static void checkPositive(int value, String label) {
            if (value <= 0) {
                throw new IllegalArgumentException(label + " must be greater than zero");
            }
        }

        private static void checkPositive(long value, String label) {
            if (value <= 0L) {
                throw new IllegalArgumentException(label + " must be greater than zero");
            }
        }
    }
}
