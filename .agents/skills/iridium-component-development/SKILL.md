---
name: iridium-component-development
description: >-
  Guides implementing an Iridium component that fills a mutually exclusive
  framework slot (web-server, json, xml, or websocket) using the
  io.iridium4j.component Gradle plugin, compile-time DI with @ConfigurationProperties,
  BeanPool resolution, ServiceLoader SPI contracts, and codegen contributors.
  Use whenever implementing, configuring, or testing code in this Iridium
  component repository.
---

# Iridium Component Development

An Iridium **component** fills **one** mutually exclusive framework slot. When
an application depends on this module, the `io.iridium4j` app plugin reads
`META-INF/iridium/component.properties` at compile time and replaces the slot's
default provider. Two declared providers for the same slot fail the app build.

## Known Slots & Auto-Wired Dependencies

| Slot | Default Provider | Auto-Wired Framework Module | Contract SPI |
| --- | --- | --- | --- |
| `web-server` | `iridium-web-undertow` | `io.iridium4j:iridium-web` | `io.iridium4j.web.webserver.WebServer` |
| `json` | `iridium-json-avaje` | `io.iridium4j:iridium-serialization` | `io.iridium4j.serialization.json.JsonMapper` |
| `xml` | `iridium-xml-jackson` | `io.iridium4j:iridium-serialization` | `io.iridium4j.serialization.xml.XMLMapper` |
| `websocket` | `iridium-websocket-netty` *(opt-in via `iridium-ws`)* | `io.iridium4j:iridium-ws` | `io.iridium4j.ws.server.WebSocketServer`, `io.iridium4j.WebSocket` |

Default providers are activated dynamically by `requires=<slot>` declared in
`META-INF/iridium/module.properties` (`iridium-web` -> `web-server`,
`iridium-serialization` -> `json,xml`, `iridium-ws` -> `websocket`) or in
extension/component descriptors.

All components also automatically receive `iridium-platform`, `iridium-core`, `iridium-event`, `iridium-config`, `iridium-log`, and slot-specific modules (`provides` + `requires`) on `api`, `iridium-codegen` on `compileOnly` & `testCompileOnly`, and `iridium-platform`, `iridium-codegen`, `iridium-core`, `iridium-event`, `iridium-config`, plus slot framework modules and `processors` on `annotationProcessor` and `testAnnotationProcessor` (with self-mirroring and `-Airidium.codegen.scope=test` when `mirrorProcessor = true`).

## Gradle Configuration (`io.iridium4j.component`)

Configured in [build.gradle.kts](../../../build.gradle.kts):

```kotlin
iridiumComponent {
    provides.set("web-server")              // required slot id
    // requires.add("<slot>")               // optional extra component slots this component needs
    // mirrorProcessor.set(true)            // default: false (set true for compile-time contributors/APTs)
    // processors.add("group:artifact")     // extra APTs propagated to consuming apps (e.g. avaje-jsonb-generator)
    // runtime.set(true)                    // default: true
}
```

- **Never hand-edit** `META-INF/iridium/component.properties`;
  `generateIridiumDescriptor` writes it into `build/generated/iridium-descriptor`.
- Convention plugins:
  - `iridium.java` — Java 25 toolchain, UTF-8, `-parameters`, Lombok, and
    `-Airidium.codegen.module=${project.group}:${project.path}:${project.name}`
    (also added by `io.iridium4j.component`).
  - `iridium.publish` — group `io.iridium4j`, `-PreleaseVersion`, `sourcesJar`,
    `pushLocal` alias for `publishToMavenLocal`.
  - `iridium.test` — JUnit Jupiter, Mockito, JaCoCo XML reports, root `covered`.
  - `iridium.settings` (in [settings.gradle.kts](../../../settings.gradle.kts)) —
    `iridiumLibs` catalog, `repositoriesMode` convention (`PREFER_SETTINGS`),
    deferred fallback repository registration in `settingsEvaluated`, and
    `mavenLocal()` scoped to `io.iridium4j` / `iridium` (plus optional
    `-Piridium.local.groups=...`) unless `-Piridium.local=false` or `CI=true`.
    (`pluginManagement` `mavenLocal()` in `settings.gradle.kts` is similarly
    scoped to `io.iridium4j` / `iridium`.)

## DI & Configuration Guidelines

- **Constructor DI + `@ConfigurationProperties`:** Annotate runtime
  implementations with `@Component` and inject typed
  `@ConfigurationProperties("iridium.<area>")` classes/records (using `@Default`,
  `@Nullable`, `@Inject` when multiple constructors exist, and constructor
  invariants such as clamping minimums) alongside any collaborator beans.
- **No manual config lookups:** Do **not** call `ConfigLookup` or `Config.*`
  directly in components. Do **not** write static helper methods that accept a
  config object on every call (e.g., `Helper.resolve(arg, config)`), and do
  **not** spam `config == null ? defaults() : config` null fallbacks — inject
  `@Component` collaborators instead.
- **Keep transport-agnostic logic in the framework module:** Shared config
  records, value types, endpoint resolvers, and `ApplicationLifecycle`
  implementations belong in the framework module (for example,
  `WebSocketConfig`, `WebSocketTargetEndpoint`, `WebSocketEndpointResolver`, and
  `WebSocketServerLifecycle` in `iridium-ws`). Keep this component focused
  strictly on transport-specific code.
- **Pure `@Component` DI vs `ServiceLoader`:** Prefer annotating component
  implementations directly with `@Component` and a single DI constructor.
  `WebServer.find()`, `WebSocketServer.find()`, and `WebSocket.find()` all check
  `BeanPool` first.
  - **Pitfall:** Never register a `@Component` class without a public no-arg
    constructor in `META-INF/services/*` — `ServiceLoader` throws
    `ServiceConfigurationError`. Only use a `@Component` `@Bean` factory +
    `META-INF/services/*` when standalone `ServiceLoader` usage outside
    `BeanPool` is explicitly required.

## Implementing Slot Contracts

See [slot-contracts.md](./references/slot-contracts.md) for exact method
signatures and service-file paths.

- **`web-server`:** Implement `WebServer` (see
  [TemplateWebServer.java](../../../src/main/java/io/iridium4j/component/TemplateWebServer.java)).
  - `stop()` is a default no-op; implementations only need to stop their HTTP
    listener and release resources. `ShutdownEvent` publication and `EventBus`
    draining are handled separately by `EventBusLifecycle`.
  - Respect `@Blocking`, `iridium.server.offload-all`, and `WebServerConfig`
    request limits/timeouts (header/body/connection limits and
    parse/read/write/idle/shutdown timeouts) injected via `@ConfigurationProperties`.
  - Preserve multi-value response headers (`Response#headerMap()`) and override
    the 6-arg `exchange(baseUrl, method, path, headers, contentType, body)`
    overload when sending custom request headers.
  - **Virtual-thread buffer pitfall:** Do not rely on unbounded thread-local
    direct-buffer caches (e.g., Undertow's default `DefaultByteBufferPool`
    thread-local cache leaks direct memory across ephemeral virtual threads).
- **`json` / `xml`:** Implement `JsonMapper` or `XMLMapper` (extending
  `ObjectMapper`, returning `Result<..., Exception>`, honoring generic
  `java.lang.reflect.Type` targets on `SerializationType`). If your serializer
  generates adapters or targets at compile time, implement
  `SerializationContributor`, set `mirrorProcessor.set(true)`, and add any
  external generator APT via `processors.add(...)`.
- **`websocket`:** Implement `WebSocketServer` and `WebSocket` as `@Component`
  beans injecting `WebSocketConfig` (and `WebSocketEndpointResolver` on the
  client). Enforce `WebSocketConfig#isOriginAllowed(String)` and
  `WebSocketHandler#beforeHandshake(WebSocketHandshake)` before completing the
  HTTP upgrade, and expose read-only `WebSocketHandshake` metadata via
  `WebSocketConnection#handshake()`.

## Service Registration & Invariants

- Prefer `@Component` + `BeanPool` resolution for runtime slot implementations.
  Use `@ServiceProvider` (`io.iridium4j.codegen.ServiceProvider` — **NOT**
  `@Service`; do not place classes under `io.iridium4j.codegen.*`) or
  `src/main/resources/META-INF/services/<contract>` for true `ServiceLoader`
  SPIs (contributors, processors, or explicit standalone fallbacks with a public
  no-arg constructor).
- Keep contract interface names unchanged.
- **`@Internal` vs `@Spi`:** Any class referencing `@Internal` framework types (such as `Router` or `WebRegistrar`) **must** live under package `io.iridium4j.*`. Public extension contracts use `@Spi` (`io.iridium4j.core.annotation.Spi`). Use `@DefaultBean` for fallback beans that applications may override.
- Any generated Java class must be `public final` and annotated with deterministic `@Generated(author = ...)` (`SourceWriter.writeJava(processing, ...)`, which omits `date` unless `-Airidium.codegen.timestamps=true`). When authoring contributors or processors, prefer `AggregatingProcessor`, `IsolatingTypeProcessor`, `MergedAnnotations`, and `CompilationTester`.
- **Formatting (`.editorconfig`):** UTF-8, LF, 2-space indent for Java, max
  line length 160.
- **ArchUnit:** Add an `ArchitectureTest` in `src/test/java/...` forbidding
  `org.junit..` and `org.mockito..` dependencies in production code.

## Commands & Verification

```bash
./gradlew test       # Run unit tests
./gradlew build      # Compile, test, and assemble JAR + descriptor
./gradlew pushLocal  # Publish to Maven Local for testing in an app
```

Verify outputs after building:
- `build/generated/iridium-descriptor/META-INF/iridium/component.properties`
- `build/classes/java/main/META-INF/services/<contract>`
