package org.kobol_lang.api.openapi;

import java.util.List;
import java.util.Set;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Objects;

/**
 * A narrow, vendor-neutral schema description.
 *
 * <p>Supported types are {@code string}, {@code integer}, {@code number},
 * {@code boolean}, {@code array}, and {@code object}. An {@code object} is
 * opaque: properties and component references are out of scope for this slice.
 * An {@code array} must declare an item schema.
 *
 * An array schema requires an item schema. Other schema types may not declare
 * one.
 */
public final class ApiSchema {
    private final String type;
    private final String format;
    private final String description;
    private final boolean nullable;
    private final List<String> enumValues;
    private final ApiSchema items;

    private static final Set<String> TYPES = Collections.unmodifiableSet(new HashSet<String>(Arrays.asList(
        "string",
        "integer",
        "number",
        "boolean",
        "array",
        "object"
    )));

    public ApiSchema(
        String type,
        String format,
        String description,
        boolean nullable,
        List<String> enumValues,
        ApiSchema items
    ) {
        this.type = Guards.text(type, "Schema type");
        if (!TYPES.contains(type)) {
            throw new IllegalArgumentException("Unsupported schema type: " + type);
        }
        this.format = Guards.optionalText(format, "Schema format");
        this.description = Guards.optionalText(description, "Schema description");
        this.nullable = nullable;
        List<String> copiedValues = enumValues == null
            ? Collections.<String>emptyList()
            : Collections.unmodifiableList(new ArrayList<String>(enumValues));
        for (String value : copiedValues) {
            Guards.text(value, "Enum value");
        }
        this.enumValues = copiedValues;
        if ("array".equals(type)) {
            Guards.nonNull(items, "Array item schema");
        } else if (items != null) {
            throw new IllegalArgumentException("Only an array schema may declare an item schema");
        }
        this.items = items;
    }

    public static ApiSchema string() {
        return new ApiSchema("string", null, null, false, Collections.<String>emptyList(), null);
    }

    public static ApiSchema string(String format) {
        return new ApiSchema("string", format, null, false, Collections.<String>emptyList(), null);
    }

    public static ApiSchema integer(String format) {
        return new ApiSchema("integer", format, null, false, Collections.<String>emptyList(), null);
    }

    public static ApiSchema number(String format) {
        return new ApiSchema("number", format, null, false, Collections.<String>emptyList(), null);
    }

    public static ApiSchema bool() {
        return new ApiSchema("boolean", null, null, false, Collections.<String>emptyList(), null);
    }

    public static ApiSchema object() {
        return new ApiSchema("object", null, null, false, Collections.<String>emptyList(), null);
    }

    public static ApiSchema arrayOf(ApiSchema items) {
        return new ApiSchema("array", null, null, false, Collections.<String>emptyList(), items);
    }

    public static ApiSchema enumeration(List<String> values) {
        return new ApiSchema("string", null, null, false, values, null);
    }

    /** Returns this schema with a description. */
    public ApiSchema describedAs(String value) {
        return new ApiSchema(type, format, value, nullable, enumValues, items);
    }

    /** Returns this schema marked nullable. */
    public ApiSchema asNullable() {
        return new ApiSchema(type, format, description, true, enumValues, items);
    }

    public String type() { return type; }
    public String format() { return format; }
    public String description() { return description; }
    public boolean nullable() { return nullable; }
    public List<String> enumValues() { return enumValues; }
    public ApiSchema items() { return items; }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof ApiSchema)) return false;
        ApiSchema that = (ApiSchema) other;
        return nullable == that.nullable
            && Objects.equals(type, that.type)
            && Objects.equals(format, that.format)
            && Objects.equals(description, that.description)
            && Objects.equals(enumValues, that.enumValues)
            && Objects.equals(items, that.items);
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, format, description, nullable, enumValues, items);
    }

    @Override
    public String toString() {
        return "ApiSchema[" + type + ", " + format + ", " + description + "]";
    }
}
