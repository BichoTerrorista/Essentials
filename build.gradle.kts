import org.gradle.api.attributes.java.TargetJvmVersion
import java.net.URI
import java.nio.file.FileSystems
import java.nio.file.Files
import proguard.gradle.ProGuardTask

buildscript {
    repositories { mavenCentral() }
    dependencies {
        // Only for the optional `obfuscatedJar` task below; the plugin itself never depends on it.
        classpath("com.guardsquare:proguard-gradle:7.10.0")
    }
}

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

// The proxy half lives in its own source set: the server and Velocity have different APIs.
val velocity: SourceSet by sourceSets.creating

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

    "velocityCompileOnly"(libs.velocity.api)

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

    named<JavaCompile>("compileVelocityJava") {
        // The Velocity 4 API needs a Java 25 compiler; the bytecode stays at 21 (see modern26).
        sourceCompatibility = "21"
        targetCompatibility = "21"
        // Shared constants are compiled for both halves.
        source(fileTree("src/main/java") { include("essentials/lobby/**") })
    }

    named<ProcessResources>("processVelocityResources") {
        val version = project.version.toString()
        inputs.property("version", version)
        filesMatching("velocity-plugin.json") { expand("version" to version) }
    }

    // One jar for both: Paper reads plugin.yml, Velocity reads velocity-plugin.json.
    jar {
        from(velocity.output) {
            exclude("essentials/lobby/**")
        }
        from(modern.output)
        from(modern26.output)
    }

    named<JavaCompile>("compileTestJava") {
        // The tests run on MockBukkit for 26.3, which needs Java 25.
        options.release = 25
    }

    configurations.named("velocityCompileClasspath") {
        attributes.attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 25)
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

    // The JDK classes (Object, Record, Throwable, ...) for ProGuard. Without them it cannot tell
    // that equals/hashCode/toString/run override the JDK's and renames them, and computes wrong
    // types for multi-catch blocks (VerifyError at startup). Copied out of the running JDK's own
    // image (jrt:/), which every JDK has; the jmods folder is optional and often missing.
    val jdkClasses = layout.buildDirectory.dir("proguard/jdk").get().asFile
    val extractJdkClasses = register("extractJdkClasses") {
        outputs.dir(jdkClasses)
        outputs.upToDateWhen { File(jdkClasses, ".done-" + System.getProperty("java.version")).exists() }
        doLast {
            jdkClasses.deleteRecursively()
            val jrt = FileSystems.getFileSystem(URI.create("jrt:/"))
            Files.list(jrt.getPath("/modules")).use { modules ->
                modules.filter { it.fileName.toString().startsWith("java.") }.forEach { module ->
                    Files.walk(module).use { files ->
                        files.filter { it.toString().endsWith(".class") && it.fileName.toString() != "module-info.class" }
                            .forEach { source ->
                                val target = File(jdkClasses, module.relativize(source).toString())
                                target.parentFile.mkdirs()
                                Files.copy(source, target.toPath())
                            }
                    }
                }
            }
            File(jdkClasses, ".done-" + System.getProperty("java.version")).writeText("")
        }
    }

    val mapping = layout.buildDirectory.file("proguard/mapping-${project.version}.txt").get().asFile

    // Obfuscates only the main source set (written against the 1.21 API, bytecode 21). The
    // modern/modern26/velocity classes are compiled against other APIs, would need those as
    // library jars too, and are thin version-compat shims (see essentials.compat.Compat) or
    // looked up by name anyway: they go into the jar as compiled.
    val obfuscateMain = register<ProGuardTask>("obfuscateMain") {
        dependsOn(classes, extractJdkClasses)
        injars(sourceSets.main.get().output)
        outjars(layout.buildDirectory.file("proguard/main-obf.jar").get().asFile)

        // Everything main compiles against but never ships (the 1.21 API, HikariCP, ...):
        // ProGuard needs their class signatures to resolve calls, without obfuscating them.
        configurations.compileClasspath.get().forEach { libraryjars(it.path) }
        libraryjars(jdkClasses)

        configuration(file("config/proguard-rules.pro"))
        printmapping(mapping)
    }

    // The test classes, renamed with the same mapping as the obfuscated jar, so that the whole
    // test suite can run against that jar (testObfuscated) instead of the plain classes.
    val ownOutputs = listOf(sourceSets.main.get(), modern, modern26, velocity)
        .flatMap { it.output.files }.map { it.absoluteFile }.toSet()
    val testsObfJar = layout.buildDirectory.file("proguard/tests-obf.jar").get().asFile
    val testsObfDir = layout.buildDirectory.dir("proguard/tests-obf").get().asFile
    val obfuscateTests = register<ProGuardTask>("obfuscateTests") {
        dependsOn(obfuscateMain, "testClasses")
        // Main goes through again only for the mapping to apply to it; that copy is thrown away.
        injars(sourceSets.main.get().output)
        outjars(layout.buildDirectory.file("proguard/tests-main-discard.jar").get().asFile)
        injars(sourceSets.test.get().output)
        outjars(testsObfJar)

        configurations.testCompileClasspath.get()
            .filter { it.absoluteFile !in ownOutputs }
            .forEach { libraryjars(it.path) }
        modern.output.files.plus(modern26.output.files).filter { it.exists() }.forEach { libraryjars(it.path) }
        libraryjars(jdkClasses)

        configuration(file("config/proguard-rules.pro"))
        applymapping(mapping)
        // The test-only API (paper-api of MockBukkit) differs a bit from the 1.21 one main is
        // compiled against; what main calls is checked by obfuscateMain already.
        ignorewarnings()
    }

    // Gradle finds test classes in a folder, not in a jar.
    val unpackObfuscatedTests = register<Sync>("unpackObfuscatedTests") {
        dependsOn(obfuscateTests)
        from(zipTree(testsObfJar))
        into(testsObfDir)
    }

    // ./gradlew testObfuscated -> the whole test suite against the obfuscated jar.
    register<Test>("testObfuscated") {
        dependsOn(unpackObfuscatedTests, "obfuscatedJar")
        useJUnitPlatform()
        testClassesDirs = files(testsObfDir)
        classpath = files(testsObfDir, layout.buildDirectory.file("libs/${project.name}-${project.version}-obf.jar"))
            .plus(configurations.testRuntimeClasspath.get().filter { it.absoluteFile !in ownOutputs })
    }

    // Fails the build when a class of the obfuscated jar points at a name that is not in it
    // (see config/LinkCheck.java): a broken jar never comes out of obfuscatedJar silently.
    val checkObfuscatedJar = register<Exec>("checkObfuscatedJar") {
        val obfJar = layout.buildDirectory.file("libs/${project.name}-${project.version}-obf.jar")
        inputs.file(obfJar)
        inputs.file("config/LinkCheck.java")
        executable(project.extensions.getByType<JavaToolchainService>()
            .launcherFor { languageVersion = JavaLanguageVersion.of(25) }
            .get().executablePath.asFile.absolutePath)
        args(file("config/LinkCheck.java").absolutePath, obfJar.get().asFile.absolutePath)
    }

    // ./gradlew obfuscatedJar -> build/libs/Essentials-<version>-obf.jar, the one to release.
    // Keep build/proguard/mapping-<version>.txt privately for every published version: it is
    // the only way to read a stack trace sent in afterwards.
    register<Jar>("obfuscatedJar") {
        dependsOn(obfuscateMain)
        finalizedBy(checkObfuscatedJar)
        archiveClassifier.set("obf")
        from(zipTree(layout.buildDirectory.file("proguard/main-obf.jar")))
        from(modern.output)
        from(modern26.output)
        // The Velocity half, as in the normal jar (essentials.lobby already comes from main).
        from(velocity.output) {
            exclude("essentials/lobby/**")
        }
    }
}
