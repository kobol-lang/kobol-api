package org.kobol_lang.api.openapi;

/** Typed OpenAPI failure with a stable code and one remediation hint. */
public final class OpenApiException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final String code;
    private final OpenApiErrorCategory category;
    private final String remediation;

    public OpenApiException(
        String code,
        OpenApiErrorCategory category,
        String message,
        String remediation,
        Throwable cause
    ) {
        super(Guards.text(message, "Message"), cause);
        this.code = Guards.text(code, "Code");
        this.category = Guards.nonNull(category, "Category");
        this.remediation = Guards.text(remediation, "Remediation");
    }

    public static OpenApiException of(
        String code,
        OpenApiErrorCategory category,
        String message,
        String remediation
    ) {
        return new OpenApiException(code, category, message, remediation, null);
    }

    public static OpenApiException of(
        String code,
        OpenApiErrorCategory category,
        String message,
        String remediation,
        Throwable cause
    ) {
        return new OpenApiException(code, category, message, remediation, cause);
    }

    public String getCode() {
        return code;
    }

    public OpenApiErrorCategory getCategory() {
        return category;
    }

    public String getRemediation() {
        return remediation;
    }
}
