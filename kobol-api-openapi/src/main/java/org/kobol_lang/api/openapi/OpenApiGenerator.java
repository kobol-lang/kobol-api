package org.kobol_lang.api.openapi;

/**
 * Generates an OpenAPI document from validated endpoint metadata.
 *
 * <p>Implementations return a serialized document. They reject a missing or
 * invalid metadata value with an {@link OpenApiException}; they never return
 * {@code null}.
 */
@FunctionalInterface
public interface OpenApiGenerator {
    /**
     * Generates one OpenAPI document.
     *
     * @param metadata the document metadata
     * @param catalog the validated endpoints
     * @return the serialized OpenAPI document
     * @throws OpenApiException when the document cannot be generated
     */
    String generate(OpenApiMetadata metadata, EndpointCatalog catalog);
}
