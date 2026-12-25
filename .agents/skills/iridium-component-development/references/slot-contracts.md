# Component Slot Contracts Reference

Exact SPI contracts and service-file paths for Iridium component slots
(framework version `27.0.0`).

## `web-server` — `io.iridium4j.web.webserver.WebServer`

Service file: `META-INF/services/io.iridium4j.web.webserver.WebServer`

```java
public interface WebServer {
  void start(int port, String host);

  default void stop() {
  }

  void registerRoutes();

  byte[] exchange(String baseUrl, String method, String path, String contentType, byte[] body);

  static Optional<WebServer> find() { ... }
  static WebServer load() { ... }
}
```

### Framework-Provided DI Beans (`iridium-web`)

- `io.iridium4j.web.config.WebServerConfig` — `@ConfigurationProperties("iridium.server")`
  record with `@Default("0.0.0.0") host`, `@Default("8080") port`, and
  `@Default("false") offloadAll`.
- `io.iridium4j.web.webserver.WebServerLifecycle` — `@Component`
  `ApplicationLifecycle` injected with `WebServerConfig`.

`WebServer.find()` checks `BeanPool` first (falling back to `ServiceLoader` only
when no bean is registered), so implementations should use `@Component` with
constructor-injected `WebServerConfig` (no `META-INF/services` file required; do
**not** add a `@Component` class without a no-arg constructor to
`META-INF/services/*`).

`stop()` only stops the server and releases its resources. `StartupEvent`,
`ShutdownEvent`, and `EventBus` draining are managed by `EventBusLifecycle`
via `io.iridium4j.core.lifecycle.ApplicationLifecycle`; hot reload is
coordinated by `io.iridium4j.Iridium#reload()`.

## `json` / `xml` — `JsonMapper` & `XMLMapper`

Service files:
- `META-INF/services/io.iridium4j.serialization.json.JsonMapper`
- `META-INF/services/io.iridium4j.serialization.xml.XMLMapper`

Both interfaces are annotated `@Component` and extend
`io.iridium4j.serialization.ObjectMapper` (with default `format()`
returning `Serializable.Format.JSON` or `Serializable.Format.XML`):

```java
public interface ObjectMapper {
  Serializable.Format format();

  <T> Result<String, Exception> serialize(SerializationTarget<T> target);
  <T> Result<byte[], Exception> serializeBytes(SerializationTarget<T> target);

  <T> Result<SerializationTarget<T>, Exception> deserialize(String content, SerializationType<T> type);
  <T> Result<SerializationTarget<T>, Exception> deserializeBytes(byte[] content, SerializationType<T> type);

  // Default convenience overloads:
  default Result<String, Exception> serialize(Object value) { ... }
  default Result<byte[], Exception> serializeBytes(Object value) { ... }
  default <T> Result<T, Exception> deserialize(String content, Class<T> type) { ... }
  default <T> Result<T, Exception> deserializeBytes(byte[] content, Class<T> type) { ... }
  default <T> Result<T, Exception> deserialize(byte[] content, Class<T> type) { ... }
}
```

### Optional Compile-Time Contributor (`SerializationContributor`)

Service file: `META-INF/services/io.iridium4j.serialization.codegen.SerializationContributor`
(requires `mirrorProcessor.set(true)` in `iridiumComponent { }`).

```java
public interface SerializationContributor {
  Set<Serializable.Format> formats();
  void contribute(Processing processing, SerializationTargetModel target);
  default void finish(Processing processing) {}
}
```

## `websocket` — `WebSocketServer` & `WebSocket`

Server contract: `io.iridium4j.ws.server.WebSocketServer`
Client contract: `io.iridium4j.WebSocket`

```java
public interface WebSocketServer {
  void start(int port, String host, WebSocketHandler handler);

  default void start(int port, String host) {
    start(port, host, WebSocketRouter.load());
  }

  void stop();

  static Optional<WebSocketServer> find() { ... }
  static WebSocketServer load() { ... }
}

public interface WebSocket {
  WebSocketSession connect(String url) throws Exception;

  default WebSocketSession connect() throws Exception {
    return connect(null);
  }

  static Optional<WebSocket> find() { ... }
  static WebSocket load() { ... }
}
```

### Framework-Provided DI Beans (`iridium-ws`)

- `io.iridium4j.config.WebSocketConfig` — `@ConfigurationProperties("iridium.ws")`
  record with `@Default("0.0.0.0") host`, `@Default("8081") port`,
  `@Default("65536") maxFrameSize` (clamped `>= 1024` in compact constructor),
  and `@Nullable @Value("${iridium.ws.client.url}") clientUrl`.
- `io.iridium4j.ws.client.WebSocketTargetEndpoint` — transport-agnostic
  record `(URI uri, String host, int port, String path, boolean secure)`.
- `io.iridium4j.ws.client.WebSocketEndpointResolver` — `@Component`
  injected with `WebSocketConfig`, exposing `resolve(String url)`.
- `io.iridium4j.ws.server.WebSocketServerLifecycle` — `@Component`
  `ApplicationLifecycle` injected with `WebSocketConfig`.

Annotate server and client implementations directly with `@Component` and
constructor-inject `WebSocketConfig` (and `WebSocketEndpointResolver` on the
client). Both `WebSocketServer.find()` and `WebSocket.find()` check `BeanPool`
first, so no `META-INF/services/*` files are needed — and do **not** add a
`@Component` class without a no-arg constructor to `META-INF/services/*`.

## `@ServiceProvider` (`io.iridium4j.codegen.ServiceProvider`)

Use `@ServiceProvider` (NOT `@Service`) to auto-generate `META-INF/services/*`
and incremental processor metadata (`ServiceProcessor` skips classes under
`io.iridium4j.codegen.*`):

- `value()` (default `{}`): explicit contract classes; empty infers from hierarchy.
- `before()` / `after()` (default `{}`): ordering hints for `BeanContributor`s.
- `isolating()` (default `false`): `true` -> `ISOLATING`, `false` -> `AGGREGATING`.
