# API Security Contracts and JWT Validator

Vendor-neutral API authentication, mTLS identity, and CORS policy for Kobol
services, plus a Nimbus JOSE JWT validator. No Spring, no servlet container, and
no vendor type on the public surface.

This repository owns the API security slice of the P2 operations capability. It
publishes one Java 17 module. Callers get bearer-token validation, mutual-TLS
identity, scope checks, and CORS decisions through narrow ports; only the
validator imports Nimbus.

## Strategy

One place decides what a valid caller is. The contracts define the principal,
the failure codes, and the request policy. The validator verifies a signed JWT
against a static or remote JWK set, then maps the claims to a principal. Nimbus
types stay internal; callers see only `SecurityPrincipal` and
`ApiSecurityException`.

| Module | JVM floor | Job |
| --- | ---: | --- |
| `kobol-api-security` | Java 8 | JWT validation, mTLS identity, scope and CORS policy |

## Module rules

1. The module ships Java 17 bytecode and exposes no Nimbus type in its public
   contracts.
2. `nimbus-jose-jwt` stays an implementation detail and resolves at `10.9.1`.
3. The module resolves no Spring, Kotlin, `ru.nsk`, OpenTelemetry, Resilience4j,
   BouncyCastle, or cross-capability dependency.
4. Only asymmetric signature algorithms are allowed. Symmetric algorithms are
   rejected when the policy is built.
5. A token must carry a subject and an expiry. The issuer must match exactly.
6. The default clock skew is 30 seconds. Keep it small; a high skew weakens
   expiry checking.
7. Revocation checking is disabled by default because no CRL or OCSP responder
   is assumed.

## Validator defaults

| Setting | Default |
| --- | --- |
| Allowed algorithms | `RS256`, `RS384`, `RS512`, `PS256`, `PS384`, `PS512`, `ES256`, `ES384`, `ES512`, `EdDSA` |
| Clock skew | 30 s |
| JWKS connect and read timeout | 5 s each |
| JWKS size limit | 512 KiB |
| JWKS cache time | 300 s |
| JWKS refresh timeout | 30 s |

A remote JWK set is cached. The first fetch happens on demand; a refresh runs in
the background before the cache expires. A static JWK set is parsed once at
build time.

## Failure codes

| Code | Category | Raised when |
| --- | --- | --- |
| `INVALID_ARGUMENT` | `REQUEST` | A caller supplied a bad name, policy, or request value |
| `TOKEN_MISSING` | `AUTHENTICATION` | No bearer token was supplied |
| `TOKEN_MALFORMED` | `AUTHENTICATION` | The token is not a well-formed signed JWT, or a required claim is absent |
| `TOKEN_EXPIRED` | `AUTHENTICATION` | The token is past its expiry, allowing for skew |
| `TOKEN_NOT_YET_VALID` | `AUTHENTICATION` | The token is before its not-before time, allowing for skew |
| `TOKEN_SIGNATURE_INVALID` | `AUTHENTICATION` | The signature did not verify against the key set |
| `TOKEN_KEY_UNAVAILABLE` | `CONFIGURATION` | The signing key could not be retrieved |
| `TOKEN_ISSUER_MISMATCH` | `AUTHENTICATION` | The issuer is not trusted |
| `TOKEN_AUDIENCE_MISMATCH` | `AUTHENTICATION` | The audience does not intersect the configured set |
| `TOKEN_ALGORITHM_NOT_ALLOWED` | `AUTHENTICATION` | The token uses a disallowed signing algorithm |
| `INSUFFICIENT_SCOPE` | `AUTHORIZATION` | The principal lacks a required scope |
| `MTLS_CHAIN_MISSING` | `AUTHENTICATION` | No client certificate chain was supplied |
| `MTLS_CHAIN_INVALID` | `AUTHENTICATION` | The chain did not validate against the trust anchors |
| `CORS_ORIGIN_REJECTED` | `REQUEST` | The origin is not allowed |
| `CORS_METHOD_REJECTED` | `REQUEST` | The preflight method is not allowed |
| `CORS_HEADER_REJECTED` | `REQUEST` | A preflight header is not allowed |

`ApiSecurityException` carries the code, category, message, remediation hint, and
cause. The message never includes the raw token or a certificate private value.

## Usage

Validate a bearer token:

```java
TokenValidator validator = JwtTokenValidator.builder()
    .issuer("https://issuer.example.test")
    .audience(List.of("orders"))
    .jwksUrl(URI.create("https://issuer.example.test/.well-known/jwks.json").toURL())
    .build();

String token = BearerTokens.extract(request.getHeader("Authorization"));
SecurityPrincipal principal = validator.validate(token);
ScopeGuard.requireAll(principal, "orders:read");
```

A static JWK set is used in tests or for a pinned key:

```java
TokenValidator validator = JwtTokenValidator.builder()
    .issuer("https://issuer.example.test")
    .jwksJson(jwksDocument)
    .build();
```

Authenticate a mutual-TLS client:

```java
MtlsAuthenticator mtls = new TrustAnchorMtlsAuthenticator(trustedCertificates);
SecurityPrincipal principal = mtls.authenticate(tlsSession.getPeerCertificates());
```

Decide a CORS request:

```java
CorsPolicy cors = CorsPolicy.builder()
    .allowOrigin("https://app.example.test")
    .allowMethods(List.of("GET", "POST"))
    .allowHeaders(List.of("authorization", "content-type"))
    .allowCredentials(true)
    .maxAgeSeconds(600)
    .build();

CorsDecision decision = cors.evaluate(
    CorsRequest.preflight(origin, requestedMethod, requestedHeaders)
);
decision.requireAllowed();
decision.headers().forEach(response::setHeader);
```

`CorsRequest.withoutOrigin` models a same-origin or non-browser request; it is
always allowed and adds no headers. A wildcard origin cannot be combined with
credentials. `allowAllHeaders` echoes the requested header names.

## Compatibility rule

Use the latest artifact that still supports the target JVM.

| Artifact | Version | Why |
| --- | ---: | --- |
| Nimbus JOSE JWT | `10.9.1` | Current stable line; Java 17 module |
| JUnit | `6.1.3` | Current line for the Java 17 module |
| Gradle | `9.5.1` | Build tooling on JDK 21 |

Pins live in `gradle/libs.versions.toml`. The module compiles with
`options.release.set(17)`. The `oauth2-oidc-sdk` version is pinned in the catalog
for OIDC-aware deployments but is not a dependency: the current JWT path needs
only JOSE.

## Build

```powershell
.\gradlew.bat :kobol-api-security:check --console=plain
```

`check` runs the module tests, the Java 21 cross-JVM test task, and four gates:

1. class major version at or below 61;
2. jar entries free of Spring, Kotlin, `ru.nsk`, and `module-info.class`;
3. the public contract classes reference no Nimbus type;
4. the module resolves exactly Nimbus JOSE `10.9.1` and no forbidden capability
   dependency.

Publish the module to the local Maven cache:

```powershell
.\gradlew.bat :kobol-api-security:publishToMavenLocal
```

## Verification

- Tests: 47 pass on Java 17 and 21.
- Jar: 19 classes, major 61.
- POM: `nimbus-jose-jwt 10.9.1` at runtime scope and nothing else.
- Vendor boundary: zero `com/nimbusds` references in the public contract classes.

The mTLS tests use pinned PEM fixtures under `src/test/resources/certs`:
a root CA, a valid client, an expired client, and a client from a foreign root.
The fixtures are long-lived; regenerate them with `keytool` before they expire.

## Not done

- Opaque-token introspection against an RFC 7662 endpoint.
- OIDC ID-token validation and nonce checks.
- Role mapping from token claims or certificate attributes to application roles.
- Revocation data plumbing; the PKIX parameters are configurable but no CRL or
  OCSP client is bundled.
- HTTP framework integration. The module provides decisions; a caller applies the
  headers and challenges.
- Rate limiting and request-body limits.

## Risks

- A wildcard origin with credentials is rejected at build time because browsers
  forbid it. Do not weaken this rule.
- A high clock skew hides clock drift and extends the life of an expired token.
  Keep it small and fix the clocks.
- Revocation is off by default. Turn it on, and supply CRL or OCSP data, when the
  deployment needs it.
- A remote JWK set adds a network dependency. A non-cached or unreachable
  endpoint surfaces as `TOKEN_KEY_UNAVAILABLE`; monitor the JWKS endpoint.
- PKIX validates the path, not the application role. A valid certificate does not
  grant access; map the subject or names to roles yourself.
- The validator checks the audience only when a set is configured. Always
  configure one for a resource server.
