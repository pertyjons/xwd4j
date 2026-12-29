plugins {
    // Allow automatic download of the Java 25 toolchain.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "xwd4j-root"

include("xwd4j")
