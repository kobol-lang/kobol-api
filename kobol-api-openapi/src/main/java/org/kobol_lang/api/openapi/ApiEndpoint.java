package org.kobol_lang.api.openapi;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * One typed HTTP operation.
 *
 * <p>The path may contain {@code {name}} placeholders. Every placeholder must
 * have a matching {@link ParameterLocation#PATH} parameter; a path parameter
 * that does not appear in the template is also rejected. Use
 * {@link EndpointCatalog} to validate a complete set of endpoints.
 *
 * Stores method, path, operation id, metadata, parameters, request and response
 * schemas, deprecation state, and security scopes as one immutable value.
 */
public final class ApiEndpoint {
    private final HttpMethod method;
    private final String path;
    private final String operationId;
    private final String summary;
    private final String description;
    private final List<String> tags;
    private final List<ApiParameter> parameters;
    private final ApiRequestBody requestBody;
    private final List<ApiResponse> responses;
    private final boolean deprecated;
    private final boolean secured;
    private final List<String> securityScopes;

    public ApiEndpoint(
        HttpMethod method,
        String path,
        String operationId,
        String summary,
        String description,
        List<String> tags,
        List<ApiParameter> parameters,
        ApiRequestBody requestBody,
        List<ApiResponse> responses,
        boolean deprecated,
        boolean secured,
        List<String> securityScopes
    ) {
        this.method = Guards.nonNull(method, "HTTP method");
        this.path = Guards.text(path, "Path");
        if (!path.startsWith("/")) {
            throw new IllegalArgumentException("Path must start with '/': " + path);
        }
        this.operationId = Guards.text(operationId, "Operation id");
        this.summary = Guards.optionalText(summary, "Summary");
        this.description = Guards.optionalText(description, "Description");
        this.tags = copyText(tags, "Tag");
        this.parameters = immutableCopy(parameters);
        this.requestBody = requestBody;
        this.responses = immutableCopy(responses);
        this.deprecated = deprecated;
        this.secured = secured;
        this.securityScopes = copyText(securityScopes, "Security scope");
    }

    public static Builder builder(HttpMethod method, String path, String operationId) {
        return new Builder(method, path, operationId);
    }

    private static List<String> copyText(List<String> values, String label) {
        if (values == null) {
            return Collections.emptyList();
        }
        List<String> copy = new ArrayList<String>(values.size());
        for (String value : values) {
            copy.add(Guards.text(value, label));
        }
        return Collections.unmodifiableList(copy);
    }

    private static <T> List<T> immutableCopy(List<T> values) {
        return values == null
            ? Collections.<T>emptyList()
            : Collections.unmodifiableList(new ArrayList<T>(values));
    }

    /** Mutable builder; {@link #build()} validates the complete endpoint. */
    public static final class Builder {
        private final HttpMethod method;
        private final String path;
        private final String operationId;
        private final List<String> tags = new ArrayList<String>();
        private final List<ApiParameter> parameters = new ArrayList<ApiParameter>();
        private final List<ApiResponse> responses = new ArrayList<ApiResponse>();
        private final List<String> securityScopes = new ArrayList<String>();
        private String summary;
        private String description;
        private ApiRequestBody requestBody;
        private boolean deprecated;
        private boolean secured;

        private Builder(HttpMethod method, String path, String operationId) {
            this.method = method;
            this.path = path;
            this.operationId = operationId;
        }

        public Builder summary(String value) {
            this.summary = value;
            return this;
        }

        public Builder description(String value) {
            this.description = value;
            return this;
        }

        public Builder tag(String value) {
            this.tags.add(Guards.text(value, "Tag"));
            return this;
        }

        public Builder parameter(ApiParameter value) {
            this.parameters.add(Guards.nonNull(value, "Parameter"));
            return this;
        }

        public Builder requestBody(ApiRequestBody value) {
            this.requestBody = value;
            return this;
        }

        public Builder response(ApiResponse value) {
            this.responses.add(Guards.nonNull(value, "Response"));
            return this;
        }

        public Builder deprecated(boolean value) {
            this.deprecated = value;
            return this;
        }

        public Builder secured(boolean value) {
            this.secured = value;
            return this;
        }

        public Builder securityScope(String value) {
            this.securityScopes.add(Guards.text(value, "Security scope"));
            return this;
        }

        public ApiEndpoint build() {
            return new ApiEndpoint(
                method,
                path,
                operationId,
                summary,
                description,
                tags,
                parameters,
                requestBody,
                responses,
                deprecated,
                secured,
                securityScopes
            );
        }
    }

    public HttpMethod method() { return method; }
    public String path() { return path; }
    public String operationId() { return operationId; }
    public String summary() { return summary; }
    public String description() { return description; }
    public List<String> tags() { return tags; }
    public List<ApiParameter> parameters() { return parameters; }
    public ApiRequestBody requestBody() { return requestBody; }
    public List<ApiResponse> responses() { return responses; }
    public boolean deprecated() { return deprecated; }
    public boolean secured() { return secured; }
    public List<String> securityScopes() { return securityScopes; }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof ApiEndpoint)) return false;
        ApiEndpoint that = (ApiEndpoint) other;
        return deprecated == that.deprecated
            && secured == that.secured
            && Objects.equals(method, that.method)
            && Objects.equals(path, that.path)
            && Objects.equals(operationId, that.operationId)
            && Objects.equals(summary, that.summary)
            && Objects.equals(description, that.description)
            && Objects.equals(tags, that.tags)
            && Objects.equals(parameters, that.parameters)
            && Objects.equals(requestBody, that.requestBody)
            && Objects.equals(responses, that.responses)
            && Objects.equals(securityScopes, that.securityScopes);
    }

    @Override
    public int hashCode() {
        return Objects.hash(
            method, path, operationId, summary, description, tags, parameters,
            requestBody, responses, deprecated, secured, securityScopes
        );
    }

    @Override
    public String toString() {
        return "ApiEndpoint[" + method + ", " + path + ", " + operationId + "]";
    }
}
