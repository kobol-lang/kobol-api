package org.kobol_lang.api.openapi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.junit.jupiter.api.Test;

class OpenApiContractsTest {
    @Test
    void arraySchemaRequiresItemsAndNonArrayRejectsThem() {
        assertThrows(
            NullPointerException.class,
            () -> new ApiSchema(
                "array", null, null, false, java.util.Collections.emptyList(), null
            )
        );
        assertThrows(
            IllegalArgumentException.class,
            () -> new ApiSchema(
                "string", null, null, false,
                java.util.Collections.emptyList(), ApiSchema.string()
            )
        );
        assertThrows(
            IllegalArgumentException.class,
            () -> new ApiSchema(
                "money", null, null, false, java.util.Collections.emptyList(), null
            )
        );
    }

    @Test
    void schemaCopiesEnumValues() {
        List<String> values = new java.util.ArrayList<String>(
            java.util.Arrays.asList("a", "b")
        );
        ApiSchema schema = ApiSchema.enumeration(values);
        values.add("c");

        assertEquals(java.util.Arrays.asList("a", "b"), schema.enumValues());
        assertThrows(UnsupportedOperationException.class, () -> schema.enumValues().add("d"));
    }

    @Test
    void pathParameterMustBeRequired() {
        assertThrows(
            IllegalArgumentException.class,
            () -> new ApiParameter(
                "id",
                ParameterLocation.PATH,
                false,
                null,
                ApiSchema.string()
            )
        );
        assertEquals(true, ApiParameter.path("id", ApiSchema.string()).required());
    }

    @Test
    void responseMediaTypeAndSchemaPair() {
        assertThrows(
            IllegalArgumentException.class,
            () -> new ApiResponse("200", "ok", "application/json", null)
        );
        assertThrows(
            IllegalArgumentException.class,
            () -> new ApiResponse("200", "ok", null, ApiSchema.string())
        );
        assertEquals("application/json", ApiResponse.json("200", "ok", ApiSchema.string()).mediaType());
    }

    @Test
    void endpointRequiresAbsolutePath() {
        assertThrows(
            IllegalArgumentException.class,
            () -> ApiEndpoint.builder(HttpMethod.GET, "orders", "list").build()
        );
    }

    @Test
    void endpointCopiesCollections() {
        ApiEndpoint endpoint = ApiEndpoint.builder(HttpMethod.GET, "/orders", "list")
            .tag("orders")
            .response(ApiResponse.of("200", "ok"))
            .build();

        assertEquals(java.util.Arrays.asList("orders"), endpoint.tags());
        assertThrows(UnsupportedOperationException.class, () -> endpoint.tags().add("x"));
    }

    @Test
    void metadataValidatesServerUrlAndBearerFormat() {
        assertThrows(
            IllegalArgumentException.class,
            () -> OpenApiMetadata.builder("API", "1").serverUrl("ftp://example.test").build()
        );
        assertThrows(
            IllegalArgumentException.class,
            () -> OpenApiMetadata.builder("API", "1").serverUrl("/relative").build()
        );
        assertThrows(
            IllegalArgumentException.class,
            () -> OpenApiMetadata.builder("API", "1").serverUrl("https:///nohost").build()
        );
        assertThrows(
            IllegalArgumentException.class,
            () -> new OpenApiMetadata("API", "1", null, null, null, "JWT")
        );
        assertEquals(
            "https://api.example.test",
            OpenApiMetadata.builder("API", "1")
                .serverUrl("https://api.example.test")
                .build()
                .serverUrl()
        );
    }

    @Test
    void exceptionCarriesCodeCategoryAndRemediation() {
        OpenApiException failure = OpenApiException.of(
            OpenApiCodes.DUPLICATE_ROUTE,
            OpenApiErrorCategory.ENDPOINT,
            "duplicate",
            "fix it"
        );

        assertEquals(OpenApiCodes.DUPLICATE_ROUTE, failure.getCode());
        assertEquals(OpenApiErrorCategory.ENDPOINT, failure.getCategory());
        assertEquals("fix it", failure.getRemediation());
        assertEquals("duplicate", failure.getMessage());
    }
}
