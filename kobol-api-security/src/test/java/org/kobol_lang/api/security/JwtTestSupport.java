package org.kobol_lang.api.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.time.Instant;
import java.util.Date;

/** Shares one RSA signing key across the JWT tests to keep them fast. */
final class JwtTestSupport {
    static final String ISSUER = "https://issuer.example.test";
    static final String AUDIENCE = "orders";
    static final RSAKey KEY = generate("test-key");
    static final RSAKey OTHER_KEY = generate("other-key");

    private JwtTestSupport() {
    }

    static String jwksJson() {
        return new JWKSet(KEY.toPublicJWK()).toString();
    }

    static JWTClaimsSet.Builder claims() {
        return new JWTClaimsSet.Builder()
            .subject("alice")
            .issuer(ISSUER)
            .audience(AUDIENCE)
            .issueTime(Date.from(Instant.now()))
            .expirationTime(Date.from(Instant.now().plusSeconds(300)));
    }

    static String sign(JWTClaimsSet claims) {
        return sign(KEY, claims, JWSAlgorithm.RS256);
    }

    static String sign(RSAKey key, JWTClaimsSet claims, JWSAlgorithm algorithm) {
        try {
            SignedJWT jwt = new SignedJWT(
                new JWSHeader.Builder(algorithm).keyID(key.getKeyID()).build(),
                claims
            );
            jwt.sign(new RSASSASigner(key));
            return jwt.serialize();
        } catch (JOSEException failure) {
            throw new AssertionError("Could not sign the test token", failure);
        }
    }

    static JwtTokenValidator validator() {
        return JwtTokenValidator.builder()
            .issuer(ISSUER)
            .audience(java.util.Arrays.asList(AUDIENCE))
            .jwksJson(jwksJson())
            .build();
    }

    private static RSAKey generate(String keyId) {
        try {
            return new RSAKeyGenerator(2048).keyID(keyId).generate();
        } catch (JOSEException failure) {
            throw new ExceptionInInitializerError(failure);
        }
    }
}
