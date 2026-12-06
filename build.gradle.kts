import org.jetbrains.intellij.platform.gradle.TestFrameworkType

plugins {
    id("java")
    id("org.jetbrains.intellij.platform") version "2.20.1"
}

group = providers.gradleProperty("pluginGroup").get()
version = providers.gradleProperty("pluginVersion").get()

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

val localIdePath = providers.gradleProperty("localIdePath").orNull
val standaloneJar = layout.projectDirectory.file(
    providers.gradleProperty("standaloneJarPath").orElse("../methodmesh-api/target/methodmesh-standalone.jar").get()
)

dependencies {
    intellijPlatform {
        val useLocalIde = !localIdePath.isNullOrBlank() && file(localIdePath).exists()
        if (useLocalIde) {
            local(localIdePath!!)
            if (file("$localIdePath/plugins/jcef-plugin").exists()) {
                bundledPlugin("com.intellij.modules.jcef")
            }
        } else {
            intellijIdeaCommunity("2025.1")
        }
        bundledPlugin("com.intellij.java")
        testFramework(TestFrameworkType.Platform)
    }
}

intellijPlatform {
    pluginConfiguration {
        id = "com.methodmesh.intellij"
        name = "MethodMesh"
        version = providers.gradleProperty("pluginVersion")
        description = """
            Spatial code explorer for Java, Kotlin &amp; Spring projects directly inside IntelliJ IDEA.
            Explore method call chains, Cross-Service Mesh (Feign/HTTP/Kafka/Rabbit), Blast Radius impact analysis,
            Spring architectural diagnostics, cross-method Data Flow, stacktraces, Path Finder (A -&gt; B),
            PR Git Diffs with inline removals, and OpenTelemetry/Jaeger/Zipkin performance overlays in an embedded JCEF canvas.
        """.trimIndent()
        changeNotes = """
            <h3>3.4.0</h3>
            <ul>
                <li>Cross-Service Mesh across multiple repositories (Feign, RestClient/WebClient, Kafka, RabbitMQ).</li>
                <li>OpenTelemetry / Jaeger / Zipkin latency heat map overlay and MCP STDIO server support.</li>
                <li>Blast Radius reverse impact analysis and Spring architectural diagnostics (self-invocation, HTTP in @Transactional, N+1, package cycles).</li>
                <li>Undo/Redo, Spotlight Focus Mode, inline removed lines in Git Diff, and code-split frontend bundle.</li>
            </ul>
        """.trimIndent()
        ideaVersion {
            sinceBuild = providers.gradleProperty("pluginSinceBuild")
            untilBuild = provider { null }
        }
    }
    pluginVerification {
        ides {
            recommended()
        }
    }
    buildSearchableOptions = false
}

tasks {
    prepareSandbox {
        if (standaloneJar.asFile.exists()) {
            from(standaloneJar) {
                into("${intellijPlatform.projectName.get()}/backend")
                rename { "methodmesh-standalone.jar" }
            }
        }
    }
}
