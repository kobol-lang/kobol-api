package org.kobol_lang.api.openapi;

/** The stage that produced an {@link OpenApiException}. */
public enum OpenApiErrorCategory {
    /** The document metadata is invalid. */
    METADATA,
    /** One or more endpoints are invalid. */
    ENDPOINT
}
