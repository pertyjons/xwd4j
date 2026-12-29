import net.ltgt.gradle.errorprone.errorprone

plugins {
    `java-library`
    alias(libs.plugins.maven.publish)
    alias(libs.plugins.errorprone)
}

description = "Read, write, transform and convert XWD (X11 window dump) and PNG images in pure Java 25."

repositories {
    mavenCentral()
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

// The library itself has no dependencies. Keep it that way: see AGENTS.md.
dependencies {
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
    errorprone(libs.errorprone.core)
    errorprone(libs.nullaway)
}

// Compile the external Javadoc snippets as part of the test suite.
val snippets = layout.projectDirectory.dir("src/snippets")
sourceSets.test {
    java.srcDir(snippets)
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.compilerArgs.addAll(listOf("-Xlint:all", "-Werror", "-parameters"))
    options.errorprone {
        disableAllChecks = true
        // Tests deliberately pass null to verify runtime validation.
        if (name == "compileJava") {
            error("NullAway")
            option("NullAway:AnnotatedPackages", "io.github.pertyjons.xwd4j")
        }
    }
}

tasks.withType<Javadoc>().configureEach {
    inputs.files(fileTree(snippets))
    (options as StandardJavadocDocletOptions).apply {
        encoding = "UTF-8"
        addStringOption("-snippet-path", snippets.asFile.absolutePath)
        addBooleanOption("Xdoclint:all", true)
        addBooleanOption("Werror", true)
    }
}

tasks.withType<Jar>().configureEach {
    from(rootProject.layout.projectDirectory.file("LICENSE")) {
        into("META-INF")
    }
}

// Let IDEs resolve @snippet references from the published sources as well.
tasks.withType<Jar>().matching { it.name == "sourcesJar" }.configureEach {
    from(snippets) {
        into("io/github/pertyjons/xwd4j/snippet-files")
    }
}

// Build the javadoc jar on every `build`, so broken Javadoc fails CI instead of the release.
tasks.assemble {
    dependsOn("plainJavadocJar")
}

tasks.test {
    useJUnitPlatform()
    // Small enough to reveal readers that reserve memory for images that are not there.
    maxHeapSize = "256m"
}

// CI passes the version validated against the release tag. Nothing reaches Central on a mismatch.
val verifyReleaseVersion = tasks.register("verifyReleaseVersion") {
    inputs.property("expected", providers.environmentVariable("XWD4J_RELEASE_VERSION").orElse(""))
    inputs.property("actual", provider { project.version.toString() })
    doLast {
        val expected = inputs.properties.getValue("expected") as String
        val actual = inputs.properties.getValue("actual") as String
        check(expected.isNotEmpty() && !expected.contains("SNAPSHOT", ignoreCase = true)) {
            "Missing or invalid XWD4J_RELEASE_VERSION"
        }
        check(actual == expected) { "Expected version $expected, found $actual" }
    }
}

tasks.configureEach {
    if (name == "prepareMavenCentralPublishing" ||
        name == "enableAutomaticMavenCentralPublishing" ||
        name.endsWith("ToMavenCentralRepository")
    ) {
        dependsOn(verifyReleaseVersion)
    }
}

mavenPublishing {
    // Credentials and the signing key come from Gradle properties, e.g. ORG_GRADLE_PROJECT_* in CI.
    publishToMavenCentral()

    // Signing is skipped without a key, so publishToMavenLocal works on a developer machine.
    if (providers.gradleProperty("signingInMemoryKey").isPresent ||
        providers.gradleProperty("signing.keyId").isPresent
    ) {
        signAllPublications()
    }

    pom {
        name = project.name
        description = provider { project.description }
        url = "https://github.com/pertyjons/xwd4j"
        inceptionYear = "2026"
        licenses {
            license {
                name = "The Apache License, Version 2.0"
                url = "https://www.apache.org/licenses/LICENSE-2.0.txt"
                distribution = "repo"
            }
        }
        developers {
            developer {
                id = "pertyjons"
                name = "Per Jonsson"
                url = "https://github.com/pertyjons"
            }
        }
        scm {
            url = "https://github.com/pertyjons/xwd4j"
            connection = "scm:git:https://github.com/pertyjons/xwd4j.git"
            developerConnection = "scm:git:ssh://git@github.com/pertyjons/xwd4j.git"
        }
        issueManagement {
            system = "GitHub"
            url = "https://github.com/pertyjons/xwd4j/issues"
        }
    }
}
