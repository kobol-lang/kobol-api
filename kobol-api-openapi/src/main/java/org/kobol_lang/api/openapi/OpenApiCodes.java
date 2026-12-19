package org.kobol_lang.api.openapi;

/**
 * Stable diagnostic codes emitted by the OpenAPI contracts and adapter.
 *
 * <p>A caller can branch on the code. The message is for humans and may change.
 */
public final class OpenApiCodes {
    /** The document metadata is invalid. */
    public static final String INVALID_METADATA = "INVALID_METADATA";
    /** An endpoint field is invalid. */
    public static final String INVALID_ENDPOINT = "INVALID_ENDPOINT";
    /** Two endpoints share a method and path. */
    public static final String DUPLICATE_ROUTE = "DUPLICATE_ROUTE";
    /** Two endpoints share an operation id. */
    public static final String DUPLICATE_OPERATION_ID = "DUPLICATE_OPERATION_ID";
    /** One endpoint declares the same parameter twice. */
    public static final String DUPLICATE_PARAMETER = "DUPLICATE_PARAMETER";
    /** The path template and the path parameters do not agree. */
    public static final String PATH_PARAMETER_MISMATCH = "PATH_PARAMETER_MISMATCH";
    /** A response status code is not a valid OpenAPI response key. */
    public static final String INVALID_RESPONSE_CODE = "INVALID_RESPONSE_CODE";
    /** One endpoint declares the same response code twice. */
    public static final String DUPLICATE_RESPONSE = "DUPLICATE_RESPONSE";
    /** The generated document could not be serialized. */
    public static final String SERIALIZATION_FAILED = "SERIALIZATION_FAILED";

    private OpenApiCodes() {
    }
}
