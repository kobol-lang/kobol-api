import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.tasks.SourceSetContainer
import org.gradle.api.tasks.javadoc.Javadoc
import org.gradle.api.tasks.testing.Test
import org.gradle.external.javadoc.StandardJavadocDocletOptions
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.jvm.toolchain.JavaToolchainService
import java.util.zip.ZipFile

plugins {
    `java-library`
    `maven-publish`
}

group = "org.kobol-lang.api"
// Version inherited from root kobolVersion.

description = "Vendor-neutral OpenAPI metadata generation from typed Kobol endpoints, with a Swagger Core Jakarta adapter."

val javaRelease = 8
val maxBytecodeMajor = 52
val expectedSwagger = "2.2.56"

dependencies {
    implementation(libs.swagger.core.jakarta)

    testImplementation(platform(libs.junit5.bom))
    testImplementation(libs.junit5.jupiter)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
    withSourcesJar()
    withJavadocJar()
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(javaRelease)
    options.encoding = "UTF-8"
    options.compilerArgs.addAll(listOf("-Xlint:all", "-Xlint:-options", "-Werror"))
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}

tasks.withType<Javadoc>().configureEach {
    options.encoding = "UTF-8"
    if (JavaVersion.current().isJava9Compatible) {
        (options as StandardJavadocDocletOptions).addBooleanOption("Xdoclint:none", true)
    }
}

val toolchains = extensions.getByType<JavaToolchainService>()

fun launcher(version: Int) = toolchains.launcherFor {
    languageVersion.set(JavaLanguageVersion.of(version))
}

tasks.named<Test>("test") {
    javaLauncher.set(launcher(javaRelease))
}

val extraTestTasks = listOf(17, 21).map { jvm ->
    tasks.register<Test>("testJava$jvm") {
        description = "Run the OpenAPI tests on Java $jvm."
        group = "verification"
        val sourceSets = project.extensions.getByType<SourceSetContainer>()
        testClassesDirs = sourceSets.getByName("test").output.classesDirs
        classpath = sourceSets.getByName("test").runtimeClasspath
        javaLauncher.set(launcher(jvm))
    }
}

fun mainClassFiles(): List<java.io.File> {
    val dirs = project.extensions.getByType<SourceSetContainer>()
        .getByName("main")
        .output
        .classesDirs
    return dirs.files.flatMap { dir ->
        if (!dir.exists()) {
            emptyList()
        } else {
            dir.walkTopDown().filter { it.isFile && it.extension == "class" }.toList()
        }
    }
}

tasks.register("verifyBytecode") {
    description = "Fail if any shipped class exceeds the Java 8 bytecode floor."
    group = "verification"
    dependsOn(tasks.named("classes"))

    doLast {
        val classFiles = mainClassFiles()
        check(classFiles.isNotEmpty()) { "No compiled classes found in ${project.name}." }

        classFiles.forEach { file ->
            check(file.name != "module-info.class") {
                "module-info.class is not allowed: $file"
            }

            val bytes = file.readBytes()
            check(bytes.size >= 8) { "Truncated class file: $file" }
            check(
                bytes[0] == 0xCA.toByte() &&
                    bytes[1] == 0xFE.toByte() &&
                    bytes[2] == 0xBA.toByte() &&
                    bytes[3] == 0xBE.toByte()
            ) { "Bad class magic: $file" }

            val major = (bytes[6].toInt() and 0xFF) * 256 + (bytes[7].toInt() and 0xFF)
            check(major <= maxBytecodeMajor) {
                "$file has major $major; ${project.name} requires $maxBytecodeMajor or lower."
            }
        }

        println("${project.name}: bytecode gate passed (${classFiles.size} classes, major <= $maxBytecodeMajor).")
    }
}

tasks.register("verifyVendorBoundary") {
    description = "Fail if a public contract class references a Swagger or Jackson type."
    group = "verification"
    dependsOn(tasks.named("classes"))

    doLast {
        val contractClasses = setOf(
            "ApiEndpoint",
            "ApiParameter",
            "ApiRequestBody",
            "ApiResponse",
            "ApiSchema",
            "EndpointCatalog",
            "HttpMethod",
            "OpenApiCodes",
            "OpenApiErrorCategory",
            "OpenApiException",
            "OpenApiGenerator",
            "OpenApiMetadata",
            "ParameterLocation"
        )

        val classes = mainClassFiles().associateBy { it.nameWithoutExtension }
        val missing = contractClasses - classes.keys
        check(missing.isEmpty()) {
            "${project.name} is missing public contract classes: $missing"
        }

        val forbiddenPackages = listOf("io/swagger", "com/fasterxml")
        val leaking = contractClasses.filter { name ->
            val text = classes.getValue(name)
                .readBytes()
                .toString(Charsets.ISO_8859_1)
            forbiddenPackages.any { text.contains(it) }
        }
        check(leaking.isEmpty()) {
            "${project.name} public contracts must not reference vendor types: $leaking"
        }
        println("${project.name}: vendor boundary gate passed (public contracts are vendor-free).")
    }
}

tasks.register("verifyDependencies") {
    description = "Fail if the module resolves an unexpected stack or a wrong Swagger version."
    group = "verification"

    doLast {
        val ids = configurations.getByName("runtimeClasspath")
            .resolvedConfiguration
            .resolvedArtifacts
            .map { it.moduleVersion.id }

        val forbidden = ids.filter { id ->
            id.group.startsWith("org.springframework") ||
                id.group.startsWith("org.jetbrains.kotlin") ||
                id.group.startsWith("ru.nsk") ||
                id.group.startsWith("io.github.resilience4j") ||
                id.group.startsWith("io.opentelemetry") ||
                id.group.startsWith("org.bouncycastle") ||
                id.group.startsWith("com.google") ||
                id.group.startsWith("org.drools") ||
                id.group.startsWith("org.apache.kafka") ||
                id.group == "jakarta.persistence" ||
                id.group.startsWith("org.hibernate") ||
                id.group.startsWith("com.nimbusds") ||
                id.group.startsWith("org.kobol-lang.data") ||
                id.group.startsWith("org.kobol-lang.rules") ||
                id.group.startsWith("org.kobol-lang.observe") ||
                id.group.startsWith("org.kobol-lang.resilience") ||
                id.group.startsWith("org.kobol-lang.api")
        }
        check(forbidden.isEmpty()) {
            "${project.name} has forbidden runtime dependencies: $forbidden"
        }

        val required = setOf(
            "swagger-core-jakarta",
            "swagger-models-jakarta",
            "swagger-annotations-jakarta"
        )
        required.forEach { name ->
            val found = ids.filter { it.group == "io.swagger.core.v3" && it.name == name }
            check(found.size == 1) {
                "${project.name} must resolve exactly one $name: $found"
            }
            check(found.single().version == expectedSwagger) {
                "$name must resolve $expectedSwagger; found ${found.single().version}."
            }
        }

        println("${project.name}: dependency gate passed (Swagger Core Jakarta $expectedSwagger).")
    }
}

tasks.register("verifyJarContents") {
    description = "Fail if the module jar contains forbidden entries."
    group = "verification"
    dependsOn(tasks.named("jar"))

    doLast {
        val archive = tasks.named<Jar>("jar").get().archiveFile.get().asFile
        check(archive.isFile) { "Jar not found: $archive" }

        val forbidden = ZipFile(archive).use { zip ->
            zip.entries().asSequence()
                .map { it.name }
                .filter { name ->
                    name.startsWith("org/springframework/") ||
                        name.startsWith("kotlin/") ||
                        name.startsWith("ru/nsk/") ||
                        name == "module-info.class"
                }
                .toList()
        }

        check(forbidden.isEmpty()) {
            "${project.name} jar has forbidden entries: $forbidden"
        }
        println("${project.name}: jar content gate passed.")
    }
}

tasks.named("check") {
    dependsOn(extraTestTasks)
    dependsOn("verifyBytecode", "verifyVendorBoundary", "verifyDependencies", "verifyJarContents")
}

tasks.named<Jar>("jar") {
    manifest {
        attributes("Automatic-Module-Name" to "org.kobol_lang.api.openapi")
    }
}

extensions.configure<PublishingExtension> {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
        }
    }
}
