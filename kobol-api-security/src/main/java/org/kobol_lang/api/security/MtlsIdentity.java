package org.kobol_lang.api.security;

import java.security.cert.CertificateParsingException;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Maps a validated leaf certificate to a {@link SecurityPrincipal}. */
final class MtlsIdentity {
    private static final int SAN_EMAIL = 1;
    private static final int SAN_DNS = 2;
    private static final int SAN_URI = 6;
    private static final int SAN_IP = 7;

    private MtlsIdentity() {
    }

    static SecurityPrincipal principal(X509Certificate leaf) {
        Map<String, Object> claims = new LinkedHashMap<String, Object>();
        claims.put("issuerDN", leaf.getIssuerX500Principal().getName());
        claims.put("serialNumber", leaf.getSerialNumber().toString());
        claims.put("notBefore", leaf.getNotBefore().toInstant().toString());
        claims.put("notAfter", leaf.getNotAfter().toInstant().toString());
        List<String> names = subjectAlternativeNames(leaf);
        if (!names.isEmpty()) {
            claims.put("subjectAlternativeNames", names);
        }

        return SecurityPrincipal.builder(AuthenticationMethod.MTLS)
            .subject(leaf.getSubjectX500Principal().getName())
            .issuer(leaf.getIssuerX500Principal().getName())
            .expiresAt(leaf.getNotAfter().toInstant())
            .claims(claims)
            .build();
    }

    private static List<String> subjectAlternativeNames(X509Certificate certificate) {
        Collection<List<?>> entries;
        try {
            entries = certificate.getSubjectAlternativeNames();
        } catch (CertificateParsingException failure) {
            throw ApiSecurityException.of(
                ApiSecurityCodes.MTLS_CHAIN_INVALID,
                SecurityErrorCategory.AUTHENTICATION,
                "The client certificate has unreadable subject alternative names",
                "Reissue the certificate with a valid subject alternative name extension",
                failure
            );
        }
        if (entries == null) {
            return Collections.emptyList();
        }

        List<String> names = new ArrayList<String>();
        for (List<?> entry : entries) {
            if (entry == null || entry.size() < 2) {
                continue;
            }
            Object type = entry.get(0);
            if (type instanceof Integer) {
                names.add(render((Integer) type, entry.get(1)));
            }
        }
        return Collections.unmodifiableList(new ArrayList<String>(names));
    }

    private static String render(int type, Object value) {
        String prefix;
        switch (type) {
            case SAN_EMAIL:
                prefix = "email:";
                break;
            case SAN_DNS:
                prefix = "dns:";
                break;
            case SAN_URI:
                prefix = "uri:";
                break;
            case SAN_IP:
                prefix = "ip:";
                break;
            default:
                prefix = "type" + type + ":";
                break;
        }
        if (value instanceof byte[]) {
            return prefix + renderIp((byte[]) value);
        }
        return prefix + String.valueOf(value);
    }

    private static String renderIp(byte[] bytes) {
        if (bytes.length == 4) {
            return (bytes[0] & 0xFF) + "." + (bytes[1] & 0xFF) + "."
                + (bytes[2] & 0xFF) + "." + (bytes[3] & 0xFF);
        }
        if (bytes.length == 16) {
            StringBuilder text = new StringBuilder(39);
            for (int index = 0; index < bytes.length; index += 2) {
                if (index > 0) {
                    text.append(':');
                }
                int group = ((bytes[index] & 0xFF) << 8) | (bytes[index + 1] & 0xFF);
                text.append(Integer.toHexString(group));
            }
            return text.toString();
        }
        return Base64.getEncoder().encodeToString(bytes);
    }
}
