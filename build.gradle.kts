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
            Spatial code explorer for Java & Spring projects directly inside IntelliJ IDEA.
            Explore method call chains, Spring events, stacktraces, Path Finder (A -> B), and PR Git Diffs in an embedded JCEF canvas.
        """.trimIndent()
        ideaVersion {
            sinceBuild = providers.gradleProperty("pluginSinceBuild")
            untilBuild = provider { null }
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
