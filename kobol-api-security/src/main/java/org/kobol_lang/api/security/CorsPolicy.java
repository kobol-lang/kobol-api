package org.kobol_lang.api.security;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Immutable CORS policy for browser-facing endpoints.
 *
 * <p>Origins are matched exactly after normalization, or with a wildcard. A
 * wildcard origin cannot be combined with credentials. A preflight request is
 * checked against the allowed method and header sets; an actual request only
 * checks the origin.
 */
public final class CorsPolicy {
    private static final Pattern METHOD_TOKEN = Pattern.compile("[A-Z][A-Z0-9-]*");
    private static final Pattern HEADER_TOKEN =
        Pattern.compile("[a-z0-9!#$%&'*+.^_`|~-]+");

    private final boolean anyOrigin;
    private final Set<String> allowedOrigins;
    private final Set<String> allowedMethods;
    private final Set<String> allowedHeaders;
    private final boolean allHeaders;
    private final Set<String> exposedHeaders;
    private final boolean allowCredentials;
    private final long maxAgeSeconds;

    private CorsPolicy(Builder builder) {
        this.anyOrigin = builder.anyOrigin;
        this.allowedOrigins = Collections.unmodifiableSet(
            new LinkedHashSet<String>(builder.allowedOrigins)
        );
        this.allowedMethods = Collections.unmodifiableSet(
            new LinkedHashSet<String>(builder.allowedMethods)
        );
        this.allowedHeaders = Collections.unmodifiableSet(
            new LinkedHashSet<String>(builder.allowedHeaders)
        );
        this.allHeaders = builder.allHeaders;
        this.exposedHeaders = Collections.unmodifiableSet(
            new LinkedHashSet<String>(builder.exposedHeaders)
        );
        this.allowCredentials = builder.allowCredentials;
        this.maxAgeSeconds = builder.maxAgeSeconds;
    }

    public static Builder builder() {
        return new Builder();
    }

    /**
     * Evaluates one request.
     *
     * @param request the request to evaluate
     * @return the decision and any response headers to add
     */
    public CorsDecision evaluate(CorsRequest request) {
        Guards.notNull(request, "CORS request");
        if (!request.isCorsRequest()) {
            return CorsDecision.notCors();
        }

        String origin = normalizeOrigin(request.origin());
        if (origin == null || (!anyOrigin && !allowedOrigins.contains(origin))) {
            return CorsDecision.denied(
                ApiSecurityCodes.CORS_ORIGIN_REJECTED,
                "The request origin is not allowed"
            );
        }
        if (request.isPreflight()) {
            String requested = request.requestedMethod()
                .trim()
                .toUpperCase(Locale.ROOT);
            if (!allowedMethods.contains(requested)) {
                return CorsDecision.denied(
                    ApiSecurityCodes.CORS_METHOD_REJECTED,
                    "The requested method is not allowed"
                );
            }
            for (String header : request.requestedHeaders()) {
                if (!isHeaderAllowed(header)) {
                    return CorsDecision.denied(
                        ApiSecurityCodes.CORS_HEADER_REJECTED,
                        "A requested header is not allowed"
                    );
                }
            }
        }

        Map<String, String> headers = new LinkedHashMap<String, String>();
        headers.put(
            "Access-Control-Allow-Origin",
            anyOrigin ? "*" : request.origin().trim()
        );
        if (allowCredentials) {
            headers.put("Access-Control-Allow-Credentials", "true");
        }
        if (!anyOrigin) {
            headers.put("Vary", "Origin");
        }
        if (request.isPreflight()) {
            headers.put(
                "Access-Control-Allow-Methods",
                String.join(", ", allowedMethods)
            );
            String allowHeaders = allowHeadersFor(request.requestedHeaders());
            if (!allowHeaders.isEmpty()) {
                headers.put("Access-Control-Allow-Headers", allowHeaders);
            }
            headers.put("Access-Control-Max-Age", Long.toString(maxAgeSeconds));
        } else if (!exposedHeaders.isEmpty()) {
            headers.put(
                "Access-Control-Expose-Headers",
                String.join(", ", exposedHeaders)
            );
        }
        return CorsDecision.allowed(headers);
    }

    private boolean isHeaderAllowed(String header) {
        return allHeaders
            || allowedHeaders.contains(header.trim().toLowerCase(Locale.ROOT));
    }

    private String allowHeadersFor(List<String> requested) {
        if (requested.isEmpty()) {
            return "";
        }
        if (allHeaders) {
            List<String> echoed = new ArrayList<String>(requested.size());
            for (String header : requested) {
                echoed.add(header.trim());
            }
            return String.join(", ", echoed);
        }
        return String.join(", ", allowedHeaders);
    }

    /**
     * Normalizes one origin to {@code scheme://host[:port]}.
     *
     * @return the normalized origin, or {@code null} when it is not an absolute
     *     HTTP or HTTPS origin
     */
    static String normalizeOrigin(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.isEmpty() || "null".equalsIgnoreCase(value)) {
            return null;
        }
        try {
            URI uri = new URI(value);
            if (uri.getUserInfo() != null) {
                return null;
            }
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (scheme == null || host == null) {
                return null;
            }
            scheme = scheme.toLowerCase(Locale.ROOT);
            if (!"http".equals(scheme) && !"https".equals(scheme)) {
                return null;
            }
            if (uri.getRawQuery() != null || uri.getRawFragment() != null) {
                return null;
            }
            String path = uri.getRawPath();
            if (path != null && !path.isEmpty() && !"/".equals(path)) {
                return null;
            }
            int port = uri.getPort();
            if (("http".equals(scheme) && port == 80)
                || ("https".equals(scheme) && port == 443)) {
                port = -1;
            }
            host = host.toLowerCase(Locale.ROOT);
            return scheme + "://" + host + (port == -1 ? "" : ":" + port);
        } catch (URISyntaxException failure) {
            return null;
        }
    }

    /** Mutable builder; {@link #build()} validates the complete policy. */
    public static final class Builder {
        private final Set<String> allowedOrigins = new LinkedHashSet<String>();
        private final Set<String> allowedMethods = new LinkedHashSet<String>();
        private final Set<String> allowedHeaders = new LinkedHashSet<String>();
        private final Set<String> exposedHeaders = new LinkedHashSet<String>();
        private boolean anyOrigin;
        private boolean allHeaders;
        private boolean allowCredentials;
        private long maxAgeSeconds = 600L;

        private Builder() {
        }

        public Builder allowOrigin(String value) {
            if (anyOrigin) {
                throw new IllegalArgumentException(
                    "Cannot mix a wildcard origin with specific origins"
                );
            }
            String normalized = normalizeOrigin(value);
            if (normalized == null) {
                throw new IllegalArgumentException(
                    "Origin must be an absolute HTTP or HTTPS origin without a path or query: "
                        + value
                );
            }
            allowedOrigins.add(normalized);
            return this;
        }

        public Builder allowOrigins(Collection<String> values) {
            Guards.notNull(values, "Origins");
            for (String value : values) {
                allowOrigin(value);
            }
            return this;
        }

        public Builder allowAnyOrigin() {
            if (!allowedOrigins.isEmpty()) {
                throw new IllegalArgumentException(
                    "Cannot mix a wildcard origin with specific origins"
                );
            }
            this.anyOrigin = true;
            return this;
        }

        public Builder allowMethod(String value) {
            String method = Guards.text(value, "Method").trim().toUpperCase(Locale.ROOT);
            if (!METHOD_TOKEN.matcher(method).matches()) {
                throw new IllegalArgumentException(
                    "Method is not a valid HTTP method token: " + value
                );
            }
            allowedMethods.add(method);
            return this;
        }

        public Builder allowMethods(Collection<String> values) {
            Guards.notNull(values, "Methods");
            for (String value : values) {
                allowMethod(value);
            }
            return this;
        }

        public Builder allowHeader(String value) {
            allowedHeaders.add(checkedHeader(value, "Header name"));
            return this;
        }

        public Builder allowHeaders(Collection<String> values) {
            Guards.notNull(values, "Headers");
            for (String value : values) {
                allowHeader(value);
            }
            return this;
        }

        public Builder allowAllHeaders() {
            this.allHeaders = true;
            return this;
        }

        public Builder exposeHeader(String value) {
            exposedHeaders.add(checkedHeader(value, "Exposed header name"));
            return this;
        }

        public Builder exposeHeaders(Collection<String> values) {
            Guards.notNull(values, "Exposed headers");
            for (String value : values) {
                exposeHeader(value);
            }
            return this;
        }

        public Builder allowCredentials(boolean value) {
            this.allowCredentials = value;
            return this;
        }

        public Builder maxAgeSeconds(long value) {
            this.maxAgeSeconds = value;
            return this;
        }

        public CorsPolicy build() {
            if (!anyOrigin && allowedOrigins.isEmpty()) {
                throw new IllegalArgumentException(
                    "At least one allowed origin is required"
                );
            }
            if (allowCredentials && anyOrigin) {
                throw new IllegalArgumentException(
                    "A wildcard origin cannot be combined with credentials"
                );
            }
            if (allowedMethods.isEmpty()) {
                throw new IllegalArgumentException(
                    "At least one allowed method is required"
                );
            }
            if (maxAgeSeconds < 0L) {
                throw new IllegalArgumentException(
                    "Max age must be zero or greater"
                );
            }
            return new CorsPolicy(this);
        }

        private static String checkedHeader(String value, String label) {
            String header = Guards.text(value, label).trim().toLowerCase(Locale.ROOT);
            if (!HEADER_TOKEN.matcher(header).matches()) {
                throw new IllegalArgumentException(
                    label + " is not a valid HTTP header token: " + value
                );
            }
            return header;
        }
    }
}
