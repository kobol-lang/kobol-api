package org.kobol_lang.api.openapi;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A validated, immutable set of endpoints.
 *
 * <p>Validation rejects an empty set, duplicate routes, duplicate operation
 * ids, duplicate parameters, duplicate response codes, invalid response codes,
 * and a path template that does not match its path parameters.
 */
public final class EndpointCatalog {
    private static final Pattern PATH_VARIABLE = Pattern.compile("\\{([^/{}]+)}");
    private static final Pattern RESPONSE_CODE = Pattern.compile("default|[1-5][0-9][0-9]");

    private final List<ApiEndpoint> endpoints;

    private EndpointCatalog(List<ApiEndpoint> endpoints) {
        this.endpoints = Collections.unmodifiableList(new ArrayList<ApiEndpoint>(endpoints));
    }

    public static EndpointCatalog of(Collection<ApiEndpoint> endpoints) {
        Guards.notNull(endpoints, "Endpoints");
        if (endpoints.isEmpty()) {
            throw endpointError(
                OpenApiCodes.INVALID_ENDPOINT,
                "At least one endpoint is required",
                "Add the operations that the document should describe"
            );
        }

        List<ApiEndpoint> ordered = new ArrayList<ApiEndpoint>(endpoints.size());
        Map<String, ApiEndpoint> routes = new LinkedHashMap<String, ApiEndpoint>();
        Map<String, ApiEndpoint> operationIds = new LinkedHashMap<String, ApiEndpoint>();

        for (ApiEndpoint endpoint : endpoints) {
            Guards.nonNull(endpoint, "Endpoint");
            ordered.add(endpoint);
            validateResponses(endpoint);
            validateParameters(endpoint);
            validatePathTemplate(endpoint);

            String route = endpoint.method().name() + " " + endpoint.path();
            ApiEndpoint previous = routes.putIfAbsent(route, endpoint);
            if (previous != null) {
                throw endpointError(
                    OpenApiCodes.DUPLICATE_ROUTE,
                    "Two endpoints describe " + route,
                    "Give each method and path pair one operation"
                );
            }

            ApiEndpoint previousId = operationIds.putIfAbsent(endpoint.operationId(), endpoint);
            if (previousId != null) {
                throw endpointError(
                    OpenApiCodes.DUPLICATE_OPERATION_ID,
                    "Two endpoints use operation id '" + endpoint.operationId() + "'",
                    "Give each operation a unique operation id"
                );
            }
        }

        return new EndpointCatalog(ordered);
    }

    public List<ApiEndpoint> endpoints() {
        return endpoints;
    }

    private static void validateResponses(ApiEndpoint endpoint) {
        if (endpoint.responses().isEmpty()) {
            throw endpointError(
                OpenApiCodes.INVALID_ENDPOINT,
                "Endpoint " + endpoint.operationId() + " has no responses",
                "Declare at least one response code"
            );
        }
        Set<String> seen = new LinkedHashSet<String>();
        for (ApiResponse response : endpoint.responses()) {
            Guards.nonNull(response, "Response");
            if (!RESPONSE_CODE.matcher(response.code()).matches()) {
                throw endpointError(
                    OpenApiCodes.INVALID_RESPONSE_CODE,
                    "Endpoint " + endpoint.operationId() + " has response code '"
                        + response.code() + "'",
                    "Use a status code from 100 to 599, or 'default'"
                );
            }
            if (!seen.add(response.code())) {
                throw endpointError(
                    OpenApiCodes.DUPLICATE_RESPONSE,
                    "Endpoint " + endpoint.operationId() + " repeats response code '"
                        + response.code() + "'",
                    "Declare each response code once"
                );
            }
        }
    }

    private static void validateParameters(ApiEndpoint endpoint) {
        Set<String> seen = new LinkedHashSet<String>();
        for (ApiParameter parameter : endpoint.parameters()) {
            Guards.nonNull(parameter, "Parameter");
            String key = parameter.location().name() + ":" + parameter.name();
            if (!seen.add(key)) {
                throw endpointError(
                    OpenApiCodes.DUPLICATE_PARAMETER,
                    "Endpoint " + endpoint.operationId() + " repeats "
                        + parameter.location().name().toLowerCase() + " parameter '"
                        + parameter.name() + "'",
                    "Declare each parameter once per location"
                );
            }
        }
    }

    private static void validatePathTemplate(ApiEndpoint endpoint) {
        Matcher matcher = PATH_VARIABLE.matcher(endpoint.path());
        Set<String> variables = new LinkedHashSet<String>();
        while (matcher.find()) {
            variables.add(matcher.group(1));
        }
        String remainder = matcher.replaceAll("");
        if (remainder.indexOf('{') >= 0 || remainder.indexOf('}') >= 0) {
            throw endpointError(
                OpenApiCodes.INVALID_ENDPOINT,
                "Endpoint " + endpoint.operationId() + " has a malformed path template '"
                    + endpoint.path() + "'",
                "Close every path placeholder, as in /orders/{id}"
            );
        }

        Set<String> declared = new LinkedHashSet<String>();
        for (ApiParameter parameter : endpoint.parameters()) {
            if (parameter.location() == ParameterLocation.PATH) {
                declared.add(parameter.name());
            }
        }

        if (!variables.equals(declared)) {
            Set<String> missing = new LinkedHashSet<String>(variables);
            missing.removeAll(declared);
            Set<String> extra = new LinkedHashSet<String>(declared);
            extra.removeAll(variables);

            StringBuilder detail = new StringBuilder();
            if (!missing.isEmpty()) {
                detail.append("missing path parameter(s) ").append(missing);
            }
            if (!extra.isEmpty()) {
                if (detail.length() > 0) {
                    detail.append("; ");
                }
                detail.append("undeclared placeholder(s) ").append(extra);
            }
            throw endpointError(
                OpenApiCodes.PATH_PARAMETER_MISMATCH,
                "Endpoint " + endpoint.operationId() + " path parameters do not match '"
                    + endpoint.path() + "': " + detail,
                "Declare one required PATH parameter per {name} placeholder"
            );
        }
    }

    private static OpenApiException endpointError(String code, String message, String remediation) {
        return OpenApiException.of(code, OpenApiErrorCategory.ENDPOINT, message, remediation);
    }
}
