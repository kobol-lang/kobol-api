package org.kobol_lang.api.openapi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.junit.jupiter.api.Test;

class EndpointCatalogTest {
    @Test
    void acceptsValidEndpoints() {
        EndpointCatalog catalog = EndpointCatalog.of(
            java.util.Arrays.asList(
                endpoint("/orders/{id}", "getOrder")
                    .parameter(ApiParameter.path("id", ApiSchema.string()))
                    .response(ApiResponse.of("200", "ok"))
                    .build()
            )
        );

        assertEquals(1, catalog.endpoints().size());
        assertThrows(
            UnsupportedOperationException.class,
            () -> catalog.endpoints().add(endpoint("/x", "x").response(ApiResponse.of("200", "ok")).build())
        );
    }

    @Test
    void rejectsEmptyCatalog() {
        assertCode(
            OpenApiCodes.INVALID_ENDPOINT,
            () -> EndpointCatalog.of(java.util.Collections.emptyList())
        );
    }

    @Test
    void rejectsDuplicateRoute() {
        ApiEndpoint first = endpoint("/orders", "a").response(ApiResponse.of("200", "ok")).build();
        ApiEndpoint second = endpoint("/orders", "b").response(ApiResponse.of("200", "ok")).build();

        assertCode(
            OpenApiCodes.DUPLICATE_ROUTE,
            () -> EndpointCatalog.of(java.util.Arrays.asList(first, second))
        );
    }

    @Test
    void rejectsDuplicateOperationId() {
        ApiEndpoint first = endpoint("/orders", "same")
            .response(ApiResponse.of("200", "ok"))
            .build();
        ApiEndpoint second = endpoint("/payments", "same")
            .response(ApiResponse.of("200", "ok"))
            .build();

        assertCode(
            OpenApiCodes.DUPLICATE_OPERATION_ID,
            () -> EndpointCatalog.of(java.util.Arrays.asList(first, second))
        );
    }

    @Test
    void rejectsDuplicateParameter() {
        ApiEndpoint endpoint = endpoint("/orders", "list")
            .parameter(ApiParameter.query("limit", false, ApiSchema.integer("int32")))
            .parameter(ApiParameter.query("limit", false, ApiSchema.integer("int32")))
            .response(ApiResponse.of("200", "ok"))
            .build();

        assertCode(
            OpenApiCodes.DUPLICATE_PARAMETER,
            () -> EndpointCatalog.of(java.util.Arrays.asList(endpoint))
        );
    }

    @Test
    void rejectsDuplicateResponseCode() {
        ApiEndpoint endpoint = endpoint("/orders", "list")
            .response(ApiResponse.of("200", "first"))
            .response(ApiResponse.of("200", "second"))
            .build();

        assertCode(
            OpenApiCodes.DUPLICATE_RESPONSE,
            () -> EndpointCatalog.of(java.util.Arrays.asList(endpoint))
        );
    }

    @Test
    void rejectsInvalidResponseCode() {
        ApiEndpoint endpoint = endpoint("/orders", "list")
            .response(ApiResponse.of("2xx", "bad"))
            .build();

        assertCode(
            OpenApiCodes.INVALID_RESPONSE_CODE,
            () -> EndpointCatalog.of(java.util.Arrays.asList(endpoint))
        );
    }

    @Test
    void rejectsMissingPathParameter() {
        ApiEndpoint endpoint = endpoint("/orders/{id}", "getOrder")
            .response(ApiResponse.of("200", "ok"))
            .build();

        assertCode(
            OpenApiCodes.PATH_PARAMETER_MISMATCH,
            () -> EndpointCatalog.of(java.util.Arrays.asList(endpoint))
        );
    }

    @Test
    void rejectsExtraPathParameter() {
        ApiEndpoint endpoint = endpoint("/orders", "list")
            .parameter(ApiParameter.path("id", ApiSchema.string()))
            .response(ApiResponse.of("200", "ok"))
            .build();

        assertCode(
            OpenApiCodes.PATH_PARAMETER_MISMATCH,
            () -> EndpointCatalog.of(java.util.Arrays.asList(endpoint))
        );
    }

    @Test
    void rejectsMalformedPathTemplate() {
        ApiEndpoint endpoint = endpoint("/orders/{id", "getOrder")
            .parameter(ApiParameter.path("id", ApiSchema.string()))
            .response(ApiResponse.of("200", "ok"))
            .build();

        assertCode(
            OpenApiCodes.INVALID_ENDPOINT,
            () -> EndpointCatalog.of(java.util.Arrays.asList(endpoint))
        );
    }

    @Test
    void rejectsEndpointWithoutResponses() {
        assertCode(
            OpenApiCodes.INVALID_ENDPOINT,
            () -> EndpointCatalog.of(
                java.util.Arrays.asList(endpoint("/orders", "list").build())
            )
        );
    }

    private static ApiEndpoint.Builder endpoint(String path, String operationId) {
        return ApiEndpoint.builder(HttpMethod.GET, path, operationId);
    }

    private static void assertCode(String expected, Runnable action) {
        OpenApiException failure = assertThrows(OpenApiException.class, action::run);
        assertEquals(expected, failure.getCode());
    }
}
