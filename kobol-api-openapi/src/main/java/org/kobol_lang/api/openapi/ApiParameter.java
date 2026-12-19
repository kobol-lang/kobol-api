package org.kobol_lang.api.openapi;

/**
 * One operation parameter.
 *
 * Path parameters must match a {@code {name}} placeholder and are always
 * required.
 */
public final class ApiParameter {
    private final String name;
    private final ParameterLocation location;
    private final boolean required;
    private final String description;
    private final ApiSchema schema;

    public ApiParameter(
        String name,
        ParameterLocation location,
        boolean required,
        String description,
        ApiSchema schema
    ) {
        this.name = Guards.text(name, "Parameter name");
        this.location = Guards.nonNull(location, "Parameter location");
        this.required = required;
        this.description = Guards.optionalText(description, "Parameter description");
        this.schema = Guards.nonNull(schema, "Parameter schema");
        if (location == ParameterLocation.PATH && !required) {
            throw new IllegalArgumentException("A path parameter must be required: " + name);
        }
    }

    public static ApiParameter path(String name, ApiSchema schema) {
        return new ApiParameter(name, ParameterLocation.PATH, true, null, schema);
    }

    public static ApiParameter query(String name, boolean required, ApiSchema schema) {
        return new ApiParameter(name, ParameterLocation.QUERY, required, null, schema);
    }

    public static ApiParameter header(String name, boolean required, ApiSchema schema) {
        return new ApiParameter(name, ParameterLocation.HEADER, required, null, schema);
    }

    public static ApiParameter cookie(String name, String description, ApiSchema schema) {
        return new ApiParameter(name, ParameterLocation.COOKIE, false, description, schema);
    }

    public ApiParameter describedAs(String value) {
        return new ApiParameter(name, location, required, value, schema);
    }

    public String name() { return name; }
    public ParameterLocation location() { return location; }
    public boolean required() { return required; }
    public String description() { return description; }
    public ApiSchema schema() { return schema; }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof ApiParameter)) return false;
        ApiParameter that = (ApiParameter) other;
        return required == that.required
            && java.util.Objects.equals(name, that.name)
            && location == that.location
            && java.util.Objects.equals(description, that.description)
            && java.util.Objects.equals(schema, that.schema);
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(name, location, required, description, schema);
    }

    @Override
    public String toString() {
        return "ApiParameter[" + name + ", " + location + ", " + required
            + ", " + description + ", " + schema + "]";
    }
}
