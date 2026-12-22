---
name: iridium-component-development
description: >-
  Guides implementing an Iridium component that fills a mutually exclusive
  framework slot (web-server, json, xml, or websocket) using the
  iridium.component Gradle plugin, ServiceLoader SPI contracts, and compile-time
  codegen contributors. Use whenever implementing, configuring, or testing code
  in this Iridium component repository.
---

# Iridium Component Development

An Iridium **component** fills **one** mutually exclusive framework slot. When
an application depends on this module, the `cc.asylum.iridium` app plugin reads
`META-INF/iridium/component.properties` at compile time and replaces the slot's
default provider. Two declared providers for the same slot fail the app build.

## Known Slots & Auto-Wired Dependencies

| Slot | Default Provider | Auto-Wired Framework Module | Contract SPI |
| --- | --- | --- | --- |
| `web-server` | `iridium-web-undertow` | `cc.asylum:iridium-web` | `cc.asylum.iridium.web.webserver.WebServer` |
| `json` | `iridium-json-avaje` | `cc.asylum:iridium-serialization` | `cc.asylum.iridium.serialization.json.JsonMapper` |
| `xml` | `iridium-xml-jackson` | `cc.asylum:iridium-serialization` | `cc.asylum.iridium.serialization.xml.XMLMapper` |
| `websocket` | *(none)* | `cc.asylum:iridium-ws` | `cc.asylum.iridium.ws.server.WebSocketServer` |

All components also automatically receive `iridium-platform`, `iridium-core`,
`iridium-event`, `iridium-config`, `iridium-log` (`api`), and `iridium-codegen`
(`compileOnly` + `annotationProcessor`).

## Gradle Configuration (`iridium.component`)

Configured in [build.gradle.kts](../../../build.gradle.kts):

```kotlin
iridiumComponent {
    provides.set("web-server")              // required slot id
    // mirrorProcessor.set(true)            // default: false (set true for compile-time contributors/APTs)
    // processors.add("group:artifact")     // extra APTs propagated to consuming apps (e.g. avaje-jsonb-generator)
    // runtime.set(true)                    // default: true
}
```

- **Never hand-edit** `META-INF/iridium/component.properties`;
  `generateIridiumDescriptor` writes it into `build/generated/iridium-descriptor`.
- Convention plugins:
  - `iridium.java` — Java 25 toolchain, UTF-8, `-parameters`, Lombok.
  - `iridium.publish` — group `cc.asylum`, `-PreleaseVersion`, `sourcesJar`,
    `pushLocal` alias for `publishToMavenLocal`.
  - `iridium.test` — JUnit Jupiter, Mockito, JaCoCo XML reports, root `covered`.
  - `iridium.settings` (in [settings.gradle.kts](../../../settings.gradle.kts)) —
    `iridiumLibs` catalog and `mavenLocal()` unless `-Piridium.local=false` or `CI=true`.

## Implementing Slot Contracts

See [slot-contracts.md](./references/slot-contracts.md) for exact method
signatures and `META-INF/services/` paths.

- **`web-server`:** Implement `WebServer` (see
  [TemplateWebServer.java](../../../src/main/java/cc/asylum/iridium/component/TemplateWebServer.java)).
  - `stop()` is a default no-op; implementations only need to stop their HTTP
    listener and release resources. `ShutdownEvent` publication and `EventBus`
    draining are handled separately by `EventBusLifecycle`.
  - Respect `@Blocking` and `iridium.server.offload-all` when deciding whether
    to offload handlers off the IO thread.
  - **Virtual-thread buffer pitfall:** Do not rely on unbounded thread-local
    direct-buffer caches (e.g., Undertow's default `DefaultByteBufferPool`
    thread-local cache leaks direct memory across ephemeral virtual threads).
- **`json` / `xml`:** Implement `JsonMapper` or `XMLMapper` (extending
  `ObjectMapper`, returning `Result<..., Exception>`). If your serializer
  generates adapters or targets at compile time, implement
  `SerializationContributor`, set `mirrorProcessor.set(true)`, and add any
  external generator APT via `processors.add(...)`.
- **`websocket`:** Implement `WebSocketServer`.

## Service Registration & Invariants

- Register SPI implementations using `@ServiceProvider`
  (`cc.asylum.iridium.codegen.ServiceProvider` — **NOT** `@Service`; do not
  place classes under `cc.asylum.iridium.codegen.*`) or via
  `src/main/resources/META-INF/services/<contract>`.
- Keep the `ServiceLoader` contract interface name unchanged.
- **`@Internal` visibility fence:** Any class referencing `@Internal` framework
  types (such as `Router` or `WebRegistrar`) **must** live under package
  `cc.asylum.iridium.*`.
- Any generated Java class must be `public final` and annotated with
  `@Generated(author = "Iridium")` (`SourceWriter.generatedClass`).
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
