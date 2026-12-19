package org.kobol_lang.api.openapi;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Objects;

/**
 * Document-level OpenAPI metadata.
 *
 * Server URLs must be absolute HTTP or HTTPS URLs. A bearer format requires a
 * security scheme name.
 */
public final class OpenApiMetadata {
    private final String title;
    private final String version;
    private final String description;
    private final String serverUrl;
    private final String securitySchemeName;
    private final String bearerFormat;

    public OpenApiMetadata(
        String title,
        String version,
        String description,
        String serverUrl,
        String securitySchemeName,
        String bearerFormat
    ) {
        this.title = Guards.text(title, "Title");
        this.version = Guards.text(version, "Version");
        this.description = Guards.optionalText(description, "Description");
        this.securitySchemeName = Guards.optionalText(securitySchemeName, "Security scheme name");
        this.bearerFormat = Guards.optionalText(bearerFormat, "Bearer format");
        if (securitySchemeName == null && bearerFormat != null) {
            throw new IllegalArgumentException("A bearer format requires a security scheme name");
        }
        this.serverUrl = serverUrl == null ? null : checkedServerUrl(serverUrl);
    }

    /** Metadata with only a title and a version. */
    public static OpenApiMetadata of(String title, String version) {
        return new OpenApiMetadata(title, version, null, null, null, null);
    }

    public static Builder builder(String title, String version) {
        return new Builder(title, version);
    }

    private static String checkedServerUrl(String value) {
        try {
            URI uri = new URI(value.trim());
            String scheme = uri.getScheme();
            if (scheme == null) {
                throw new IllegalArgumentException("Server URL must be absolute: " + value);
            }
            scheme = scheme.toLowerCase(Locale.ROOT);
            if (!"http".equals(scheme) && !"https".equals(scheme)) {
                throw new IllegalArgumentException(
                    "Server URL must use HTTP or HTTPS: " + value
                );
            }
            if (uri.getHost() == null) {
                throw new IllegalArgumentException("Server URL must include a host: " + value);
            }
            return value.trim();
        } catch (URISyntaxException failure) {
            throw new IllegalArgumentException("Server URL is invalid: " + value, failure);
        }
    }

    /** Mutable builder for document metadata. */
    public static final class Builder {
        private final String title;
        private final String version;
        private String description;
        private String serverUrl;
        private String securitySchemeName;
        private String bearerFormat;

        private Builder(String title, String version) {
            this.title = title;
            this.version = version;
        }

        public Builder description(String value) {
            this.description = value;
            return this;
        }

        public Builder serverUrl(String value) {
            this.serverUrl = value;
            return this;
        }

        /** Adds an HTTP bearer security scheme. */
        public Builder bearerSecurity(String name, String format) {
            this.securitySchemeName = Guards.text(name, "Security scheme name");
            this.bearerFormat = format;
            return this;
        }

        public OpenApiMetadata build() {
            return new OpenApiMetadata(
                title,
                version,
                description,
                serverUrl,
                securitySchemeName,
                bearerFormat
            );
        }
    }

    public String title() { return title; }
    public String version() { return version; }
    public String description() { return description; }
    public String serverUrl() { return serverUrl; }
    public String securitySchemeName() { return securitySchemeName; }
    public String bearerFormat() { return bearerFormat; }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof OpenApiMetadata)) return false;
        OpenApiMetadata that = (OpenApiMetadata) other;
        return Objects.equals(title, that.title)
            && Objects.equals(version, that.version)
            && Objects.equals(description, that.description)
            && Objects.equals(serverUrl, that.serverUrl)
            && Objects.equals(securitySchemeName, that.securitySchemeName)
            && Objects.equals(bearerFormat, that.bearerFormat);
    }

    @Override
    public int hashCode() {
        return Objects.hash(title, version, description, serverUrl, securitySchemeName, bearerFormat);
    }

    @Override
    public String toString() {
        return "OpenApiMetadata[" + title + ", " + version + ", " + serverUrl + "]";
    }
}
