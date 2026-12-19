package org.kobol_lang.api.openapi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.core.util.Json;
import java.util.List;
import org.junit.jupiter.api.Test;

class SwaggerOpenApiGeneratorTest {
    private final OpenApiGenerator generator = new SwaggerOpenApiGenerator();

    @Test
    void generatesDocumentWithInfoServerAndSecurity() throws Exception {
        JsonNode document = parse(generator.generate(metadata(), catalog()));

        assertEquals("3.0.3", document.get("openapi").asText());
        assertEquals("Orders API", document.get("info").get("title").asText());
        assertEquals("1.2.3", document.get("info").get("version").asText());
        assertEquals("Order operations", document.get("info").get("description").asText());
        assertEquals("https://api.example.test", document.get("servers").get(0).get("url").asText());

        JsonNode scheme = document.get("components").get("securitySchemes").get("bearer");
        assertEquals("http", scheme.get("type").asText());
        assertEquals("bearer", scheme.get("scheme").asText());
        assertEquals("JWT", scheme.get("bearerFormat").asText());
    }

    @Test
    void mapsOperationParametersAndResponses() throws Exception {
        JsonNode document = parse(generator.generate(metadata(), catalog()));
        JsonNode get = document.get("paths").get("/orders/{id}").get("get");

        assertEquals("getOrder", get.get("operationId").asText());
        assertEquals("Get one order", get.get("summary").asText());
        assertEquals("orders", get.get("tags").get(0).asText());
        assertFalse(get.get("deprecated").asBoolean());

        JsonNode pathParameter = get.get("parameters").get(0);
        assertEquals("id", pathParameter.get("name").asText());
        assertEquals("path", pathParameter.get("in").asText());
        assertTrue(pathParameter.get("required").asBoolean());
        assertEquals("string", pathParameter.get("schema").get("type").asText());
        assertEquals("uuid", pathParameter.get("schema").get("format").asText());

        JsonNode queryParameter = get.get("parameters").get(1);
        assertEquals("expand", queryParameter.get("name").asText());
        assertEquals("query", queryParameter.get("in").asText());
        assertFalse(queryParameter.get("required").asBoolean());

        JsonNode ok = get.get("responses").get("200");
        assertEquals("The order", ok.get("description").asText());
        assertEquals(
            "object",
            ok.get("content").get("application/json").get("schema").get("type").asText()
        );
        assertFalse(get.get("responses").get("404").has("content"));
    }

    @Test
    void mapsRequestBodyAndSecurityScopes() throws Exception {
        JsonNode document = parse(generator.generate(metadata(), catalog()));
        JsonNode post = document.get("paths").get("/orders").get("post");

        assertTrue(post.get("requestBody").get("required").asBoolean());
        assertEquals("New order", post.get("requestBody").get("description").asText());
        assertEquals(
            "object",
            post.get("requestBody")
                .get("content")
                .get("application/json")
                .get("schema")
                .get("type")
                .asText()
        );
        assertEquals(
            "orders:write",
            post.get("security").get(0).get("bearer").get(0).asText()
        );
    }

    @Test
    void mapsArraySchema() throws Exception {
        EndpointCatalog catalog = EndpointCatalog.of(
            java.util.Arrays.asList(
                ApiEndpoint.builder(HttpMethod.GET, "/orders", "listOrders")
                    .parameter(
                        ApiParameter.query(
                            "tags",
                            false,
                            ApiSchema.arrayOf(ApiSchema.string())
                        )
                    )
                    .response(ApiResponse.of("200", "ok"))
                    .build()
            )
        );

        JsonNode document = parse(generator.generate(OpenApiMetadata.of("API", "1"), catalog));
        JsonNode schema = document.get("paths")
            .get("/orders")
            .get("get")
            .get("parameters")
            .get(0)
            .get("schema");

        assertEquals("array", schema.get("type").asText());
        assertEquals("string", schema.get("items").get("type").asText());
    }

    @Test
    void securedEndpointRequiresSecurityScheme() {
        EndpointCatalog catalog = EndpointCatalog.of(
            java.util.Arrays.asList(
                ApiEndpoint.builder(HttpMethod.GET, "/orders", "listOrders")
                    .secured(true)
                    .response(ApiResponse.of("200", "ok"))
                    .build()
            )
        );

        OpenApiException failure = assertThrows(
            OpenApiException.class,
            () -> generator.generate(OpenApiMetadata.of("API", "1"), catalog)
        );
        assertEquals(OpenApiCodes.INVALID_METADATA, failure.getCode());
    }

    @Test
    void rejectsNullArguments() {
        assertThrows(
            NullPointerException.class,
            () -> generator.generate(null, catalog())
        );
        assertThrows(
            NullPointerException.class,
            () -> generator.generate(metadata(), null)
        );
    }

    private static OpenApiMetadata metadata() {
        return OpenApiMetadata.builder("Orders API", "1.2.3")
            .description("Order operations")
            .serverUrl("https://api.example.test")
            .bearerSecurity("bearer", "JWT")
            .build();
    }

    private static EndpointCatalog catalog() {
        ApiEndpoint read = ApiEndpoint.builder(HttpMethod.GET, "/orders/{id}", "getOrder")
            .summary("Get one order")
            .tag("orders")
            .parameter(ApiParameter.path("id", ApiSchema.string("uuid")))
            .parameter(ApiParameter.query("expand", false, ApiSchema.bool()))
            .response(ApiResponse.json("200", "The order", ApiSchema.object()))
            .response(ApiResponse.of("404", "Not found"))
            .build();

        ApiEndpoint create = ApiEndpoint.builder(HttpMethod.POST, "/orders", "createOrder")
            .requestBody(
                ApiRequestBody.json(true, ApiSchema.object()).describedAs("New order")
            )
            .response(ApiResponse.json("201", "Created", ApiSchema.object()))
            .secured(true)
            .securityScope("orders:write")
            .build();

        return EndpointCatalog.of(java.util.Arrays.asList(read, create));
    }

    private static JsonNode parse(String document) throws Exception {
        return Json.mapper().readTree(document);
    }
}
