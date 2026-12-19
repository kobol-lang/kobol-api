package org.kobol_lang.api.openapi;

/**
 * A request body with one media type.
 *
 * Stores required state, description, media type, and schema as one immutable
 * value.
 */
public final class ApiRequestBody {
    private final boolean required;
    private final String description;
    private final String mediaType;
    private final ApiSchema schema;

    public ApiRequestBody(boolean required, String description, String mediaType, ApiSchema schema) {
        this.required = required;
        this.description = Guards.optionalText(description, "Request body description");
        this.mediaType = Guards.text(mediaType, "Request body media type");
        this.schema = Guards.nonNull(schema, "Request body schema");
    }

    public static ApiRequestBody json(boolean required, ApiSchema schema) {
        return new ApiRequestBody(required, null, "application/json", schema);
    }

    public ApiRequestBody describedAs(String value) {
        return new ApiRequestBody(required, value, mediaType, schema);
    }

    public boolean required() { return required; }
    public String description() { return description; }
    public String mediaType() { return mediaType; }
    public ApiSchema schema() { return schema; }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof ApiRequestBody)) return false;
        ApiRequestBody that = (ApiRequestBody) other;
        return required == that.required
            && java.util.Objects.equals(description, that.description)
            && java.util.Objects.equals(mediaType, that.mediaType)
            && java.util.Objects.equals(schema, that.schema);
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(required, description, mediaType, schema);
    }

    @Override
    public String toString() {
        return "ApiRequestBody[" + required + ", " + description + ", "
            + mediaType + ", " + schema + "]";
    }
}
