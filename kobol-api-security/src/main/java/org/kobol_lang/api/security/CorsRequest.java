package org.kobol_lang.api.security;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * One request evaluated against a {@link CorsPolicy}.
 *
 * <p>An origin is optional: a non-CORS request has no origin. A preflight
 * request carries the requested method and requested header names from the
 * {@code Access-Control-Request-*} headers.
 */
public final class CorsRequest {
    private final String origin;
    private final String method;
    private final String requestedMethod;
    private final List<String> requestedHeaders;

    private CorsRequest(
        String origin,
        String method,
        String requestedMethod,
        List<String> requestedHeaders
    ) {
        this.origin = origin;
        this.method = Guards.text(method, "Method");
        this.requestedMethod = requestedMethod;
        this.requestedHeaders = requestedHeaders;
    }

    /** A same-origin or non-browser request without an origin. */
    public static CorsRequest withoutOrigin(String method) {
        return new CorsRequest(null, method, null, Collections.<String>emptyList());
    }

    /** A simple or actual cross-origin request. */
    public static CorsRequest crossOrigin(String origin, String method) {
        return new CorsRequest(
            Guards.text(origin, "Origin"),
            method,
            null,
            Collections.<String>emptyList()
        );
    }

    /** A CORS preflight request. */
    public static CorsRequest preflight(
        String origin,
        String requestedMethod,
        Collection<String> requestedHeaders
    ) {
        List<String> headers = new ArrayList<String>();
        if (requestedHeaders != null) {
            for (String header : requestedHeaders) {
                headers.add(Guards.text(header, "Requested header"));
            }
        }
        return new CorsRequest(
            Guards.text(origin, "Origin"),
            "OPTIONS",
            Guards.text(requestedMethod, "Requested method"),
            Collections.unmodifiableList(new ArrayList<String>(headers))
        );
    }

    /** The request origin, or {@code null} when the request has none. */
    public String origin() {
        return origin;
    }

    public String method() {
        return method;
    }

    /** The requested method, or {@code null} when the request is not preflight. */
    public String requestedMethod() {
        return requestedMethod;
    }

    public List<String> requestedHeaders() {
        return requestedHeaders;
    }

    public boolean isCorsRequest() {
        return origin != null;
    }

    public boolean isPreflight() {
        return origin != null
            && "OPTIONS".equalsIgnoreCase(method)
            && requestedMethod != null;
    }
}
