import org.gradle.api.attributes.java.TargetJvmVersion

plugins {
    java
    alias(libs.plugins.run.paper)
}

group = "essentials"
version = "1.0"
description = "Essential server commands, each one with its own configuration file."

java {
    toolchain.languageVersion = JavaLanguageVersion.of(25)
}

// What only newer servers have is compiled apart, against newer APIs (see essentials.compat.Compat):
// 1.21.4+ (the last API made for Java 21), and 26.1+ (Java 25, which those servers run).
val modern: SourceSet by sourceSets.creating
val modern26: SourceSet by sourceSets.creating

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/") { name = "papermc" }
    maven("https://repo.extendedclip.com/releases/") { name = "placeholderapi" }
}

dependencies {
    // Provided by the server at runtime: never shade it.
    compileOnly(libs.paper.api)
    // Optional at runtime (softdepend); only the API is needed to compile.
    compileOnly(libs.placeholderapi) { isTransitive = false }
    // Optional too: only /tag uses it, and only when LuckPerms is installed.
    compileOnly(libs.luckperms.api)
    // Downloaded by the server on startup (plugin.yml, libraries): never shade it.
    compileOnly(libs.hikari)

    "modernCompileOnly"(libs.paper.api.modern)
    "modernCompileOnly"(sourceSets.main.get().output)
    "modern26CompileOnly"(libs.paper.api.newest)
    "modern26CompileOnly"(sourceSets.main.get().output)

    // Tests run on the exact Paper build MockBukkit was made for (see libs.versions.toml).
    testImplementation(libs.paper.api.test)
    testImplementation(libs.mockbukkit)
    testImplementation(modern.output)
    testImplementation(modern26.output)
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
    testRuntimeOnly(libs.sqlite.jdbc)
    // The tests have no server to download it for them.
    testImplementation(libs.hikari)
}

tasks {
    withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        // Java 21 is what Paper 1.21 runs on; newer servers run it too.
        options.release = 21
        options.compilerArgs.addAll(listOf("-Xlint:deprecation", "-Xlint:unchecked"))
    }

    processResources {
        val props = mapOf(
            "version" to project.version,
            // plugin.yml wraps it in single quotes, so escape them YAML-style.
            "description" to project.description.orEmpty().replace("'", "''"),
            "apiVersion" to libs.versions.minecraft.get(),
        )
        inputs.properties(props)
        filteringCharset = "UTF-8"
        filesMatching("plugin.yml") { expand(props) }
    }

    jar {
        from(modern.output)
        from(modern26.output)
    }

    named<JavaCompile>("compileTestJava") {
        // The tests run on MockBukkit for 26.3, which needs Java 25.
        options.release = 25
    }

    configurations.named("modern26CompileClasspath") {
        attributes.attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 25)
    }

    named<JavaCompile>("compileModern26Java") {
        // The 26.x API needs a Java 25 compiler, but the bytecode stays at 21 so the
        // plugin remapper of Paper 1.21.x can still read the class.
        sourceCompatibility = "21"
        targetCompatibility = "21"
    }

    test {
        useJUnitPlatform()
    }

    runServer {
        // ./gradlew runServer -> downloads Paper and starts a dev server with this plugin.
        minecraftVersion(libs.versions.run.minecraft.get())
        jvmArgs("-Xms2G", "-Xmx2G")
    }
}
