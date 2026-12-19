# OpenAPI Metadata and Document Generation

Vendor-neutral OpenAPI metadata for Kobol services, plus a Swagger Core Jakarta
adapter that renders the metadata as an OpenAPI 3.0 JSON document. No Spring, no
servlet container, and no Swagger or Jackson type on the public surface.

This repository owns the OpenAPI slice of the P2 operations capability. It
publishes one Java 17 module. Callers describe endpoints as records, validate
the complete set once with `EndpointCatalog`, then hand the catalog and the
document metadata to an `OpenApiGenerator`.

## Strategy

One model describes an HTTP operation; one adapter turns it into a document.
The contracts carry the method, path, operation id, parameters, request body,
responses, tags, and security scopes. `EndpointCatalog` rejects a set that would
produce an ambiguous or invalid document before any serialization happens.
`SwaggerOpenApiGenerator` maps the validated model to Swagger Core models and
serializes with Swagger's own Jackson mapper.

| Module | JVM floor | Job |
| --- | ---: | --- |
| `kobol-api-openapi` | Java 8 | Endpoint metadata validation and OpenAPI 3.0 document generation |

## Module rules

1. The module ships Java 17 bytecode and exposes no Swagger or Jackson type in
   its public contracts.
2. `swagger-core-jakarta` stays an implementation detail and resolves at
   `2.2.56`, together with its models and annotations artifacts.
3. The module resolves no Spring, Kotlin, `ru.nsk`, OpenTelemetry, Resilience4j,
   Nimbus, persistence, rules, or cross-capability dependency.
4. An endpoint set is validated as a whole. A duplicate route, a duplicate
   operation id, a duplicate parameter, a duplicate response code, or a path
   template that disagrees with its path parameters is rejected.
5. A path parameter is always required. A response must declare a media type and
   a schema together, or neither.
6. The generated document targets OpenAPI 3.0.3. Schemas are limited to
   `string`, `integer`, `number`, `boolean`, `array`, and opaque `object`.

## Schema subset

`ApiSchema` is intentionally narrow. Properties and component references are out
of scope for this slice, so `object` is an opaque object with no declared fields.

| Type | Rule |
| --- | --- |
| `string` | Optional format such as `date-time`, `uuid`, `byte` |
| `integer` | Optional format such as `int32`, `int64` |
| `number` | Optional format such as `float`, `double` |
| `boolean` | No format |
| `array` | Must declare `items`; no other type may declare `items` |
| `object` | Opaque; no properties |

An enumeration is a `string` schema with a closed set of values.

## Failure codes

| Code | Category | Raised when |
| --- | --- | --- |
| `INVALID_METADATA` | `METADATA` | Document metadata is invalid, or a secured endpoint has no security scheme |
| `INVALID_ENDPOINT` | `ENDPOINT` | The catalog is empty, an endpoint has no response, or a path template is malformed |
| `DUPLICATE_ROUTE` | `ENDPOINT` | Two endpoints share a method and path |
| `DUPLICATE_OPERATION_ID` | `ENDPOINT` | Two endpoints share an operation id |
| `DUPLICATE_PARAMETER` | `ENDPOINT` | One endpoint declares the same parameter twice in one location |
| `PATH_PARAMETER_MISMATCH` | `ENDPOINT` | The path placeholders and the declared path parameters differ |
| `INVALID_RESPONSE_CODE` | `ENDPOINT` | A response code is not `default` or a 100-599 code |
| `DUPLICATE_RESPONSE` | `ENDPOINT` | One endpoint declares the same response code twice |
| `SERIALIZATION_FAILED` | `METADATA` | The Swagger mapper could not serialize the document |

`OpenApiException` carries the code, category, message, remediation hint, and
cause. The message never includes a raw schema value or a serialization payload.

## Usage

Describe two endpoints and generate a document:

```java
ApiEndpoint read = ApiEndpoint.builder(HttpMethod.GET, "/orders/{id}", "getOrder")
    .summary("Get one order")
    .tag("orders")
    .parameter(ApiParameter.path("id", ApiSchema.string("uuid")))
    .parameter(ApiParameter.query("expand", false, ApiSchema.bool()))
    .response(ApiResponse.json("200", "The order", ApiSchema.object()))
    .response(ApiResponse.of("404", "Not found"))
    .build();

ApiEndpoint create = ApiEndpoint.builder(HttpMethod.POST, "/orders", "createOrder")
    .requestBody(ApiRequestBody.json(true, ApiSchema.object()))
    .response(ApiResponse.json("201", "Created", ApiSchema.object()))
    .secured(true)
    .securityScope("orders:write")
    .build();

EndpointCatalog catalog = EndpointCatalog.of(List.of(read, create));

OpenApiMetadata metadata = OpenApiMetadata.builder("Orders API", "1.2.3")
    .description("Order operations")
    .serverUrl("https://api.example.test")
    .bearerSecurity("bearer", "JWT")
    .build();

OpenApiGenerator generator = new SwaggerOpenApiGenerator();
String document = generator.generate(metadata, catalog);
```

`OpenApiGenerator` is a functional interface, so a caller can substitute its own
renderer, such as a YAML writer, without touching the contracts.

A secured endpoint requires a configured security scheme. The generator raises
`INVALID_METADATA` instead of emitting an operation that references a missing
scheme. The scheme is HTTP bearer with an optional bearer format; the operation
security requirement carries the endpoint's scopes.

## Compatibility rule

Use the latest artifact that still supports the target JVM.

| Artifact | Version | Why |
| --- | ---: | --- |
| Swagger Core Jakarta | `2.2.56` | Current stable line; Java 17 module |
| JUnit | `6.1.3` | Current line for the Java 17 module |
| Gradle | `9.5.1` | Build tooling on JDK 21 |

Pins live in `gradle/libs.versions.toml` under the `swagger` version and the
`swagger-core-jakarta` alias. The module compiles with `options.release.set(17)`.

## Build

```powershell
.\gradlew.bat :kobol-api-openapi:check --console=plain
```

`check` runs the module tests, the Java 21 cross-JVM test task, and four gates:

1. class major version at or below 61;
2. jar entries free of Spring, Kotlin, `ru.nsk`, and `module-info.class`;
3. the public contract classes reference no Swagger or Jackson type;
4. the module resolves Swagger Core Jakarta `2.2.56` and no forbidden capability
   dependency.

Publish the module to the local Maven cache:

```powershell
.\gradlew.bat :kobol-api-openapi:publishToMavenLocal
```

## Verification

- Tests: 25 pass on Java 17 and 21.
- Jar: 17 classes, major 61.
- POM: `swagger-core-jakarta 2.2.56` at runtime scope and nothing else.
- Vendor boundary: zero `io/swagger` and zero `com/fasterxml` references in the
  public contract classes.
- Dependency gate: `swagger-core-jakarta`, `swagger-models-jakarta`, and
  `swagger-annotations-jakarta` resolve at `2.2.56`; no forbidden group appears.

## Not done

- Component schemas, `$ref`, and reusable object properties.
- `allOf`, `oneOf`, `anyOf`, discriminators, and polymorphism.
- Path-level parameters and path-level summaries.
- Response headers, links, and callbacks.
- Security schemes other than HTTP bearer, and global security requirements.
- YAML output and a standalone document writer.
- Reading endpoints from annotations or reflection. Callers build the catalog.
- Diffing a generated document against a committed contract.

## Risks

- The schema subset is deliberate. A real payload with nested properties needs a
  component model that this slice does not provide. Do not fake it with opaque
  objects that mislead a client generator.
- A path template is matched textually. A regex-constrained path parameter is not
  validated against its pattern; declare the pattern in the schema and keep the
  template simple.
- The document is generated from caller-supplied metadata. It cannot prove that
  the running service matches the document; pair it with a contract test.
- Operation ids are the client-generator anchor. Renaming one is a breaking
  change for generated clients; treat operation ids as API surface.
- Swagger Core pulls Jackson, SnakeYAML, and Jakarta validation at runtime. The
  dependency gate pins the Swagger version but a future transitive change still
  needs review.
