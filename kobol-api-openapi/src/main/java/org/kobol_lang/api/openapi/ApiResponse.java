package org.kobol_lang.api.openapi;

/**
 * One response for a status code.
 *
 * A schema and media type must be supplied together.
 */
public final class ApiResponse {
    private final String code;
    private final String description;
    private final String mediaType;
    private final ApiSchema schema;

    public ApiResponse(String code, String description, String mediaType, ApiSchema schema) {
        this.code = Guards.text(code, "Response code");
        this.description = Guards.text(description, "Response description");
        this.mediaType = Guards.optionalText(mediaType, "Response media type");
        this.schema = schema;
        if ((schema == null) != (mediaType == null)) {
            throw new IllegalArgumentException(
                "A response media type and schema must be set together: " + code
            );
        }
    }

    /** A response with no body. */
    public static ApiResponse of(String code, String description) {
        return new ApiResponse(code, description, null, null);
    }

    /** A JSON response with a schema. */
    public static ApiResponse json(String code, String description, ApiSchema schema) {
        return new ApiResponse(code, description, "application/json", schema);
    }

    public ApiResponse describedAs(String value) {
        return new ApiResponse(code, value, mediaType, schema);
    }

    public String code() { return code; }
    public String description() { return description; }
    public String mediaType() { return mediaType; }
    public ApiSchema schema() { return schema; }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof ApiResponse)) return false;
        ApiResponse that = (ApiResponse) other;
        return java.util.Objects.equals(code, that.code)
            && java.util.Objects.equals(description, that.description)
            && java.util.Objects.equals(mediaType, that.mediaType)
            && java.util.Objects.equals(schema, that.schema);
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(code, description, mediaType, schema);
    }

    @Override
    public String toString() {
        return "ApiResponse[" + code + ", " + description + ", "
            + mediaType + ", " + schema + "]";
    }
}
