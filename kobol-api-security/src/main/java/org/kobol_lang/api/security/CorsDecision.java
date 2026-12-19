package org.kobol_lang.api.security;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The outcome of evaluating a {@link CorsRequest}.
 *
 * <p>A non-CORS request is allowed with no response headers. A rejected CORS
 * request is not allowed and carries a stable rejection code. Call
 * {@link #requireAllowed()} to turn a rejection into an
 * {@link ApiSecurityException}.
 */
public final class CorsDecision {
    private final boolean corsRequest;
    private final boolean allowed;
    private final Map<String, String> headers;
    private final String rejectionCode;
    private final String rejectionMessage;

    private CorsDecision(
        boolean corsRequest,
        boolean allowed,
        Map<String, String> headers,
        String rejectionCode,
        String rejectionMessage
    ) {
        this.corsRequest = corsRequest;
        this.allowed = allowed;
        this.headers = Collections.unmodifiableMap(
            new LinkedHashMap<String, String>(headers)
        );
        this.rejectionCode = rejectionCode;
        this.rejectionMessage = rejectionMessage;
    }

    static CorsDecision notCors() {
        return new CorsDecision(false, true, Collections.<String, String>emptyMap(), null, null);
    }

    static CorsDecision allowed(Map<String, String> headers) {
        Guards.notNull(headers, "Headers");
        return new CorsDecision(true, true, headers, null, null);
    }

    static CorsDecision denied(String code, String message) {
        return new CorsDecision(
            true,
            false,
            Collections.<String, String>emptyMap(),
            Guards.text(code, "Rejection code"),
            Guards.text(message, "Rejection message")
        );
    }

    public boolean isCorsRequest() {
        return corsRequest;
    }

    public boolean allowed() {
        return allowed;
    }

    /** Response headers to add; empty for a rejected or non-CORS request. */
    public Map<String, String> headers() {
        return headers;
    }

    /** The rejection code, or {@code null} when the request is allowed. */
    public String rejectionCode() {
        return rejectionCode;
    }

    /** The rejection message, or {@code null} when the request is allowed. */
    public String rejectionMessage() {
        return rejectionMessage;
    }

    /**
     * Requires that the request was allowed.
     *
     * @throws ApiSecurityException with the rejection code when it was not
     */
    public void requireAllowed() {
        if (!allowed) {
            throw ApiSecurityException.of(
                rejectionCode,
                SecurityErrorCategory.REQUEST,
                rejectionMessage,
                "Send an allowed origin, method, and header set"
            );
        }
    }
}
