# kobol-api

Vendor-neutral API capability modules for Kobol.

| Module | JVM floor | Responsibility |
|---|---:|---|
| `kobol-api-security` | Java 8 | JWT, mTLS, scope, and CORS policies |
| `kobol-api-openapi` | Java 8 | Endpoint metadata validation and OpenAPI generation |

Both modules publish under `org.kobol-lang.api` and keep vendor types behind
their public contracts. CI runs each module on Java 8, Java 17, and Java 21.

## Build

```powershell
.\gradlew.bat clean build verifyBytecode --console=plain
```

## Maven Central

Release tags publish through `.github/workflows/publish-central.yml`.
Tag version must match `kobolVersion` in `gradle.properties`.
