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
            intellijIdeaCommunity("2024.2.6")
        }
        bundledPlugin("com.intellij.java")
        testFramework(TestFrameworkType.Platform)
    }
}

intellijPlatform {
    pluginConfiguration {
        id = "com.methodmesh"
        name = "MethodMesh"
        version = providers.gradleProperty("pluginVersion")
        description = """
            Spatial code explorer for Java, Kotlin, Spring &amp; TypeScript/Node.js projects directly inside IntelliJ IDEA.
            Explore method call chains, polyglot Cross-Service Mesh (Feign/HTTP/fetch/axios/Kafka/Rabbit/SQS/SNS/GraphQL/gRPC),
            Macro Architecture Map, Flow Time Machine across Git refs, Entity Lens (JPA &amp; SQL table impact),
            Blast Radius impact analysis, Spring/JPA/Resilience &amp; custom ArchUnit-style diagnostics,
            cross-method Data Flow, stacktraces, Path Finder (A -&gt; B), PR Git Diffs, and OpenTelemetry overlays in an embedded JCEF canvas.
        """.trimIndent()
        changeNotes = """
            <h3>5.1.2</h3>
            <ul>
                <li>Fixed compatibility with IntelliJ IDEA 2024.2–2025.2 by marking <code>com.intellij.modules.jcef</code> as an optional dependency (introduced as an explicit alias in 2025.3+).</li>
                <li>Replaced 2024.3-only <code>FileChooserDescriptor</code>/<code>addBrowseFolderListener</code> calls in settings with 2024.2–2026.3+ compatible <code>FileChooser.chooseFile</code> API.</li>
            </ul>
            <h3>5.1.1</h3>
            <ul>
                <li>Updated JetBrains plugin descriptor ID to <code>com.methodmesh</code> for official JetBrains Marketplace compliance.</li>
            </ul>
            <h3>5.1.0</h3>
            <ul>
                <li><b>Live Observability Trace Lookup:</b> Query production traces directly by Trace ID from <b>Jaeger Query API</b>, <b>Grafana Tempo</b> (OTLP <code>batches</code> + <code>X-Scope-OrgID</code>), and <b>Datadog APM</b> (<code>POST /api/v2/spans/events/search</code>) with session-only credentials.</li>
                <li><b>Marketplace &amp; CLI Distribution Automation:</b> Added JetBrains Marketplace (<code>verifyPlugin</code> / optional <code>publishPlugin</code>), VS Code Marketplace &amp; Open VSX workflows, and Homebrew / Scoop package manifests.</li>
            </ul>
            <h3>5.0.0</h3>
            <ul>
                <li><b>Multi-Language (TypeScript / Node.js):</b> Pluggable <code>LanguageIndexer</code> SPI supporting TypeScript/TSX functions, NestJS (<code>@Controller</code>, <code>@Injectable</code>, HTTP decorators), Express/Fastify routes, <code>fetch</code>/<code>axios</code> outbound calls linked to Spring backends, and Shiki TS/TSX highlighting.</li>
                <li><b>Distributed Protocols Mesh:</b> Added AWS SQS/SNS (<code>@SqsListener</code>, <code>SqsTemplate</code>, <code>SnsTemplate</code>, AWS SDK v2 clients), Spring for GraphQL (<code>@QueryMapping</code>/<code>@MutationMapping</code>), and gRPC (<code>*Grpc.*ImplBase</code> &amp; stubs).</li>
                <li><b>Flow Time Machine:</b> Compare complete call subgraphs across Git branches/tags/commits and working tree with ghost removed nodes, added/removed edge highlights, and inline-diff toggle.</li>
                <li><b>Canvas Spotlight &amp; Layer Controls:</b> Ancestor/descendant isolation without re-layout, collapsible module/package summary cards, and non-destructive noise filters (external libs, DTOs/mappers, trivial getters).</li>
                <li><b>Declarative Governance &amp; CI/CD:</b> ArchUnit-style <code>architectureRules</code> in <code>.methodmesh/config.json</code> (<code>CUSTOM_ARCH_RULE</code>), offline interactive <code>--export-html</code> PR report, reusable GitHub Action (<code>action.yml</code>), and GitLab CI templates.</li>
                <li><b>Deep JVM &amp; Resilience Intelligence:</b> Lombok synthetic methods, MapStruct generated mappers, Spring AOP <code>@Aspect</code> weaving badges, Lambda/Stream type inference, async thread-boundary (<code>TX_CONTEXT_LOST_IN_ASYNC</code>), transitive N+1/resilience diagnostics, and Top 10 coupling/complexity hotspots.</li>
            </ul>
            <h3>4.5.1</h3>
            <ul>
                <li>Complete Light Mode coverage across method code blocks, Entry Points list, Notes, Architecture Map (nodes, handles, controls, MiniMap, and selected edge pills), all modals/backdrops, and PNG/SVG export.</li>
                <li>Replaced internal examples and placeholders in configuration UI, comments, and tests with generic service/client names.</li>
            </ul>
            <h3>4.5.0</h3>
            <ul>
                <li>Disk index cache with automatic last-session restore, faster parallel indexing, BOM/JSON5 <code>.methodmesh/config.json</code> loading, and external IDE deep-link launcher (<code>/api/project/ide/open</code>).</li>
                <li>Lazy binary JAR decompilation via Vineflower (<code>decompileBinaryJars</code>).</li>
                <li>Light, Dark &amp; Auto themes with dynamic Shiki highlighting and automatic IntelliJ Look &amp; Feel synchronization.</li>
                <li>Global Command Palette (<code>Ctrl+K</code>) for methods, routes, tables, flows, and quick actions, plus responsive <code>TopBar</code> overflow and mobile drawer.</li>
                <li>Visual <code>.methodmesh/config.json</code> Config Wizard (<code>GET/PUT /api/project/config</code>) and MCP Server v2 (13 tools).</li>
                <li>Security Lens diagnostics (<code>ENDPOINT_WITHOUT_AUTH</code>, <code>SENSITIVE_DATA_IN_LOG</code>, <code>SECURITY_CONTEXT_LOST_IN_ASYNC</code>), <code>@PostAuthorize</code>/<code>@PermitAll</code>/<code>@DenyAll</code> badges, and Security filter in Diagnostics.</li>
            </ul>
            <h3>4.4.1</h3>
            <ul>
                <li>Full Maven <code>&lt;parent&gt;</code> POM &amp; BOM (<code>scope=import</code>) inheritance resolution so transitive sub-libraries declared in parent POMs are discovered without saturating BFS limits.</li>
                <li>In-memory bytecode inspection via Spring ASM <code>ClassReader</code> for compiled binary <code>.jar</code> dependencies without <code>-sources.jar</code> (extracting inherited <code>@GetMapping</code>/<code>@RequestMapping</code> routes, superclasses, interfaces, fields, and outgoing calls).</li>
                <li>Resolved wildcard imports (<code>import pkg.*;</code>), inherited superclass fields, interface hierarchies, chained external calls, unqualified inherited method calls, and custom <code>&lt;localRepository&gt;</code> from <code>~/.m2/settings.xml</code>.</li>
            </ul>
            <h3>4.4.0</h3>
            <ul>
                <li>On-demand read-only external library inspection (direct &amp; transitive Maven/Gradle dependencies via <code>-sources.jar</code> or bytecode fallback) for <code>super.*</code> and library calls.</li>
                <li>Inherited HTTP endpoint synthesis for <code>@RestController</code> classes extending base controllers in internal/external libraries.</li>
                <li>Generic path-variable matching (<code>&lt;path&gt;/*</code>) and configurable connection factory methods in <code>CrossServiceLinker</code>.</li>
                <li>AST-based trivial getter/setter filter: skipped by default on Auto-Expand (with opt-in toggle), while preserving custom accessors (e.g. <code>unmodifiableList</code>, ternaries) and keeping Blast Radius / Data Flow intact.</li>
            </ul>
            <h3>4.3.0</h3>
            <ul>
                <li>Saved Mesh workspace profiles (1-click multi-service switching) and optional <code>.methodmesh/config.json</code> support (<code>additionalProjectPaths</code>, <code>excludeDirs</code>, <code>customHttpAnnotations</code>, <code>customApiClientPrefixes</code>).</li>
                <li>Global Architectural Health panel (<code>DiagnosticsModal</code>) with TopBar warning badge, severity/code filters, package cycles view, and canvas drill-down.</li>
                <li>Macro Architecture Map (services, modules, and packages) in React Flow with 1-click semantic bridge drill-down to the method canvas.</li>
                <li>Entity Lens (JPA &amp; SQL): READ/WRITE table badges on method nodes, flow tables summary banner, and new <code>JPA_EAGER_COLLECTION</code> / <code>TX_MISSING_READ_ONLY</code> diagnostics.</li>
                <li>Headless CLI PR Quality Gate (<code>--check</code>) for CI/CD, GitHub Pages static demo, and IntelliJ Custom Plugin Repository (<code>updatePlugins.xml</code>) auto-updates.</li>
            </ul>
        """.trimIndent()
        ideaVersion {
            sinceBuild = providers.gradleProperty("pluginSinceBuild")
            untilBuild = provider { null }
        }
    }
    signing {
        certificateChain = providers.environmentVariable("JETBRAINS_CERTIFICATE_CHAIN")
        privateKey = providers.environmentVariable("JETBRAINS_PRIVATE_KEY")
        password = providers.environmentVariable("JETBRAINS_PRIVATE_KEY_PASSWORD")
    }
    publishing {
        token = providers.environmentVariable("JETBRAINS_PUBLISH_TOKEN")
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
