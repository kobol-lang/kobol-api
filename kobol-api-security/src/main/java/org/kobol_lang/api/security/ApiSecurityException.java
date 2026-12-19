package org.kobol_lang.api.security;

/** Typed API security failure with a stable code and one remediation hint. */
public final class ApiSecurityException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final String code;
    private final SecurityErrorCategory category;
    private final String remediation;

    public ApiSecurityException(
        String code,
        SecurityErrorCategory category,
        String message,
        String remediation,
        Throwable cause
    ) {
        super(Guards.text(message, "Message"), cause);
        this.code = Guards.text(code, "Code");
        this.category = Guards.nonNull(category, "Category");
        this.remediation = Guards.text(remediation, "Remediation");
    }

    public static ApiSecurityException of(
        String code,
        SecurityErrorCategory category,
        String message,
        String remediation
    ) {
        return new ApiSecurityException(code, category, message, remediation, null);
    }

    public static ApiSecurityException of(
        String code,
        SecurityErrorCategory category,
        String message,
        String remediation,
        Throwable cause
    ) {
        return new ApiSecurityException(code, category, message, remediation, cause);
    }

    public String getCode() {
        return code;
    }

    public SecurityErrorCategory getCategory() {
        return category;
    }

    public String getRemediation() {
        return remediation;
    }
}
