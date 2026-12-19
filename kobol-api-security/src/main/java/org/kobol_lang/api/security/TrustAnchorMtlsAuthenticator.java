package org.kobol_lang.api.security;

import java.security.GeneralSecurityException;
import java.security.cert.CertPath;
import java.security.cert.CertPathValidator;
import java.security.cert.CertificateFactory;
import java.security.cert.PKIXParameters;
import java.security.cert.TrustAnchor;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Validates a mutual-TLS client chain with the JDK PKIX path validator.
 *
 * <p>Every trusted certificate becomes a trust anchor. Revocation checking is
 * disabled by default because no CRL or OCSP responder is assumed; enable it and
 * configure the PKIX parameters yourself when revocation data is available.
 *
 * <p>PKIX validates the signature path, basic constraints, key usage, and
 * certificate validity at the supplied clock. It does not map a subject to an
 * application role; that policy belongs to the caller.
 */
public final class TrustAnchorMtlsAuthenticator implements MtlsAuthenticator {
    private final Set<TrustAnchor> trustAnchors;
    private final Set<X509Certificate> trustedCertificates;
    private final boolean revocationEnabled;
    private final Clock clock;

    /** Creates an authenticator with revocation checking disabled. */
    public TrustAnchorMtlsAuthenticator(Collection<X509Certificate> trustedCertificates) {
        this(trustedCertificates, false, Clock.systemUTC());
    }

    /**
     * Creates an authenticator.
     *
     * @param trustedCertificates one or more trust anchors
     * @param revocationEnabled whether PKIX should check revocation
     * @param clock the clock used for certificate validity
     */
    public TrustAnchorMtlsAuthenticator(
        Collection<X509Certificate> trustedCertificates,
        boolean revocationEnabled,
        Clock clock
    ) {
        Guards.notNull(trustedCertificates, "Trusted certificates");
        Guards.notNull(clock, "Clock");
        Set<TrustAnchor> anchors = new LinkedHashSet<TrustAnchor>();
        Set<X509Certificate> certificates = new LinkedHashSet<X509Certificate>();
        for (X509Certificate certificate : trustedCertificates) {
            Guards.notNull(certificate, "Trusted certificate");
            anchors.add(new TrustAnchor(certificate, null));
            certificates.add(certificate);
        }
        if (anchors.isEmpty()) {
            throw new IllegalArgumentException("At least one trusted certificate is required");
        }
        this.trustAnchors = Collections.unmodifiableSet(anchors);
        this.trustedCertificates = Collections.unmodifiableSet(certificates);
        this.revocationEnabled = revocationEnabled;
        this.clock = clock;
    }

    @Override
    public SecurityPrincipal authenticate(X509Certificate[] chain) {
        if (chain == null || chain.length == 0) {
            throw chainMissing();
        }
        List<X509Certificate> certificates = new ArrayList<X509Certificate>(chain.length);
        for (X509Certificate certificate : chain) {
            Guards.notNull(certificate, "Certificate chain entry");
            certificates.add(certificate);
        }
        while (certificates.size() > 1
            && trustedCertificates.contains(certificates.get(certificates.size() - 1))) {
            certificates.remove(certificates.size() - 1);
        }

        try {
            if (certificates.size() == 1 && trustedCertificates.contains(certificates.get(0))) {
                certificates.get(0).checkValidity(Date.from(clock.instant()));
            } else {
                CertPath path = CertificateFactory.getInstance("X.509")
                    .generateCertPath(certificates);
                PKIXParameters parameters = new PKIXParameters(trustAnchors);
                parameters.setRevocationEnabled(revocationEnabled);
                parameters.setDate(Date.from(clock.instant()));
                CertPathValidator.getInstance("PKIX").validate(path, parameters);
            }
        } catch (GeneralSecurityException failure) {
            throw chainInvalid(failure);
        }

        return MtlsIdentity.principal(chain[0]);
    }

    private static ApiSecurityException chainMissing() {
        return ApiSecurityException.of(
            ApiSecurityCodes.MTLS_CHAIN_MISSING,
            SecurityErrorCategory.AUTHENTICATION,
            "A client certificate chain is required",
            "Require a client certificate during the TLS handshake"
        );
    }

    private static ApiSecurityException chainInvalid(Throwable cause) {
        return ApiSecurityException.of(
            ApiSecurityCodes.MTLS_CHAIN_INVALID,
            SecurityErrorCategory.AUTHENTICATION,
            "The client certificate chain is not trusted",
            "Check the trust anchors, certificate validity, and client authentication usage",
            cause
        );
    }
}
