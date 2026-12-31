<p align="center">
  <a href="https://kobol-lang.org/">
    <img src="https://raw.githubusercontent.com/kobol-lang/kobol/main/assets/logo.svg" alt="Kobol logo" width="96">
    <br>
    <img src="https://raw.githubusercontent.com/kobol-lang/kobol/main/assets/wordmark.svg" alt="Kobol" width="240">
  </a>
</p>

# kobol-api

**Official Kobol capability** — part of the [Kobol language](https://github.com/kobol-lang/kobol) and the [Kobol project](https://kobol-lang.org/).

Vendor-neutral API capability modules for Kobol.

| Module | JVM floor | Responsibility |
|---|---:|---|
| `kobol-api-security` | Java 8 | JWT, mTLS, scope, and CORS policies |
| `kobol-api-openapi` | Java 8 | Endpoint metadata validation and OpenAPI generation |

Both modules publish under `org.kobol-lang.api` and keep vendor types behind
their public contracts. CI runs each module on Java 8, Java 17, and Java 21.

## Kobol surface

Business code uses native terms instead of repeated Java `CALL`:

```kobol
AUTHENTICATE TOKEN access-token USING validator GIVING principal
REQUIRE SCOPE "orders:write" USING principal
CHECK CORS request USING cors-policy GIVING cors-decision
GENERATE OPENAPI FROM metadata WITH catalog USING generator GIVING document
```

The compiler lowers these forms to `TokenValidator`, `ScopeGuard`, `CorsPolicy`,
and `OpenApiGenerator`. JVM interop remains available for custom APIs and
adapter construction.

## Build

```powershell
.\gradlew.bat clean build verifyBytecode --console=plain
```

## Maven Central

Version `0.1.7` is published on Maven Central.
A published coordinate is
`org.kobol-lang.api:kobol-api-security:0.1.7`.
Release tags publish through `.github/workflows/publish-central.yml`.
Tag version must match `kobolVersion` in `gradle.properties`.
