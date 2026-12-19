package org.kobol_lang.api.openapi;

import io.swagger.v3.core.util.Json;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.parameters.RequestBody;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Swagger Core Jakarta adapter that renders validated endpoints as an OpenAPI
 * 3.0 JSON document.
 *
 * <p>Swagger and Jackson types stay internal. The public surface is
 * {@link OpenApiGenerator}.
 */
public final class SwaggerOpenApiGenerator implements OpenApiGenerator {
    private static final String OPENAPI_VERSION = "3.0.3";

    public SwaggerOpenApiGenerator() {
    }

    @Override
    public String generate(OpenApiMetadata metadata, EndpointCatalog catalog) {
        Guards.notNull(metadata, "Metadata");
        Guards.notNull(catalog, "Endpoint catalog");

        boolean anySecured = catalog.endpoints().stream().anyMatch(ApiEndpoint::secured);
        if (anySecured && metadata.securitySchemeName() == null) {
            throw OpenApiException.of(
                OpenApiCodes.INVALID_METADATA,
                OpenApiErrorCategory.METADATA,
                "A secured endpoint requires a security scheme",
                "Add bearerSecurity(name, format) to the metadata or clear endpoint.secured"
            );
        }

        OpenAPI document = new OpenAPI()
            .openapi(OPENAPI_VERSION)
            .info(info(metadata));

        if (metadata.serverUrl() != null) {
            document.addServersItem(new Server().url(metadata.serverUrl()));
        }
        if (metadata.securitySchemeName() != null) {
            document.components(
                new Components().addSecuritySchemes(
                    metadata.securitySchemeName(),
                    securityScheme(metadata)
                )
            );
        }

        Map<String, PathItem> byPath = new LinkedHashMap<String, PathItem>();
        for (ApiEndpoint endpoint : catalog.endpoints()) {
            PathItem item = byPath.computeIfAbsent(endpoint.path(), key -> new PathItem());
            item.operation(
                PathItem.HttpMethod.valueOf(endpoint.method().name()),
                operation(endpoint, metadata)
            );
        }

        Paths paths = new Paths();
        byPath.forEach(paths::addPathItem);
        document.setPaths(paths);

        try {
            return Json.pretty(document);
        } catch (RuntimeException failure) {
            throw OpenApiException.of(
                OpenApiCodes.SERIALIZATION_FAILED,
                OpenApiErrorCategory.METADATA,
                "The OpenAPI document could not be serialized",
                "Check the schema values for unsupported content",
                failure
            );
        }
    }

    private static Info info(OpenApiMetadata metadata) {
        Info info = new Info()
            .title(metadata.title())
            .version(metadata.version());
        if (metadata.description() != null) {
            info.description(metadata.description());
        }
        return info;
    }

    private static SecurityScheme securityScheme(OpenApiMetadata metadata) {
        SecurityScheme scheme = new SecurityScheme()
            .type(SecurityScheme.Type.HTTP)
            .scheme("bearer");
        if (metadata.bearerFormat() != null) {
            scheme.bearerFormat(metadata.bearerFormat());
        }
        return scheme;
    }

    private static Operation operation(ApiEndpoint endpoint, OpenApiMetadata metadata) {
        Operation operation = new Operation()
            .operationId(endpoint.operationId())
            .deprecated(endpoint.deprecated());

        if (endpoint.summary() != null) {
            operation.summary(endpoint.summary());
        }
        if (endpoint.description() != null) {
            operation.description(endpoint.description());
        }
        if (!endpoint.tags().isEmpty()) {
            operation.tags(new ArrayList<String>(endpoint.tags()));
        }
        for (ApiParameter parameter : endpoint.parameters()) {
            operation.addParametersItem(parameter(parameter));
        }
        if (endpoint.requestBody() != null) {
            operation.requestBody(requestBody(endpoint.requestBody()));
        }

        ApiResponses responses = new ApiResponses();
        for (ApiResponse response : endpoint.responses()) {
            responses.addApiResponse(response.code(), response(response));
        }
        operation.responses(responses);

        if (endpoint.secured()) {
            operation.security(
                java.util.Collections.singletonList(
                    new SecurityRequirement().addList(
                        metadata.securitySchemeName(),
                        new ArrayList<String>(endpoint.securityScopes())
                    )
                )
            );
        }
        return operation;
    }

    private static Parameter parameter(ApiParameter parameter) {
        Parameter mapped = new Parameter()
            .name(parameter.name())
            .in(parameter.location().name().toLowerCase(Locale.ROOT))
            .required(parameter.required())
            .schema(schema(parameter.schema()));
        if (parameter.description() != null) {
            mapped.description(parameter.description());
        }
        return mapped;
    }

    private static RequestBody requestBody(ApiRequestBody body) {
        RequestBody mapped = new RequestBody()
            .required(body.required())
            .content(content(body.mediaType(), body.schema()));
        if (body.description() != null) {
            mapped.description(body.description());
        }
        return mapped;
    }

    private static io.swagger.v3.oas.models.responses.ApiResponse response(ApiResponse response) {
        io.swagger.v3.oas.models.responses.ApiResponse mapped =
            new io.swagger.v3.oas.models.responses.ApiResponse()
                .description(response.description());
        if (response.schema() != null) {
            mapped.content(content(response.mediaType(), response.schema()));
        }
        return mapped;
    }

    private static Content content(String mediaType, ApiSchema schema) {
        return new Content().addMediaType(mediaType, new MediaType().schema(schema(schema)));
    }

    private static Schema<Object> schema(ApiSchema value) {
        Schema<Object> schema = new Schema<Object>();
        schema.setType(value.type());
        if (value.format() != null) {
            schema.setFormat(value.format());
        }
        if (value.description() != null) {
            schema.setDescription(value.description());
        }
        if (value.nullable()) {
            schema.setNullable(Boolean.TRUE);
        }
        if (!value.enumValues().isEmpty()) {
            List<Object> values = new ArrayList<Object>(value.enumValues());
            schema.setEnum(values);
        }
        if (value.items() != null) {
            schema.setItems(schema(value.items()));
        }
        return schema;
    }
}
