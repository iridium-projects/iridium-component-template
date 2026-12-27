# Component Slot Contracts Reference

Exact SPI contracts and service-file paths for Iridium component slots
(framework version `27.0.0`).

## `web-server` — `io.iridium4j.web.webserver.WebServer`

Service file: `META-INF/services/io.iridium4j.web.webserver.WebServer`

```java
public interface WebServer {
  void start(final int port, final String host);

  default int port() {
    return -1;
  }

  default void stop() {
  }

  void registerRoutes();

  default void registerRoutes(final BeanPool pool) {
    this.registerRoutes();
  }

  byte[] exchange(
    final String baseUrl,
    final String method,
    final String path,
    final String contentType,
    final byte[] body
  );

  default byte[] exchange(
    final String baseUrl,
    final String method,
    final String path,
    final Map<String, List<String>> headers,
    final String contentType,
    final byte[] body
  ) {
    return this.exchange(baseUrl, method, path, contentType, body);
  }

  static Optional<WebServer> find() { ... }
  static Optional<WebServer> find(final BeanPool pool) { ... }
  static boolean isPresent(final BeanPool pool) { ... }
  static WebServer load() { ... }
}
```

### Framework-Provided DI Beans (`iridium-web`)

- `io.iridium4j.web.config.WebServerConfig` — `@ConfigurationProperties("iridium.server")`
  class with `@Default("0.0.0.0") host`, `@Default("8080") port` (tracks active
  bound port via `port()`, `configuredPort()`, and `baseUrl()`),
  `@Default("false") offloadAll`, and security limits/timeouts
  (`maxHeaderSize` `16384`, `maxHeaders` `100`, `maxBodySize` `1048576`,
  `maxBufferedBodyBytes` `33554432`, `requestParseTimeoutMs` `10000`,
  `readTimeoutMs` `30000`, `writeTimeoutMs` `30000`, `idleTimeoutMs` `60000`,
  `maxConnections` `1024`, `shutdownTimeoutMs` `30000`, `exitOnFatalError` `true`).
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
  default Result<String, Exception> serialize(final Object value) { ... }
  default Result<byte[], Exception> serializeBytes(final Object value) { ... }
  default <T> Result<T, Exception> deserialize(final String content, final Class<T> type) { ... }
  default <T> Result<T, Exception> deserializeBytes(final byte[] content, final Class<T> type) { ... }
  default <T> Result<T, Exception> deserialize(final byte[] content, final Class<T> type) { ... }
  default <T> Result<T, Exception> deserialize(final String content, final Type type) { ... }
  default <T> Result<T, Exception> deserializeBytes(final byte[] content, final Type type) { ... }
  default <T> Result<T, Exception> deserialize(final byte[] content, final Type type) { ... }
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

  default void start(final int port, final String host) {
    this.start(port, host, WebSocketRouter.load());
  }

  default void start(final int port, final String host, final BeanPool pool) {
    this.start(port, host, WebSocketRouter.load(pool));
  }

  default int port() {
    return -1;
  }

  void stop();

  static Optional<WebSocketServer> find() { ... }
  static Optional<WebSocketServer> find(final BeanPool pool) { ... }
  static boolean isPresent(final BeanPool pool) { ... }
  static WebSocketServer load() { ... }
}

public interface WebSocket {
  WebSocketSession connect(String url) throws Exception;

  default WebSocketSession connect() throws Exception {
    return connect(null);
  }

  static Optional<WebSocket> find() { ... }
  static Optional<WebSocket> find(final BeanPool pool) { ... }
  static WebSocket load() { ... }
  static WebSocket load(final BeanPool pool) { ... }
}

public interface WebSocketHandler {
  default WebSocketHandshakeDecision beforeHandshake(final WebSocketHandshake handshake) {
    return WebSocketHandshakeDecision.accept();
  }

  void onOpen(final WebSocketSession session);
  void onMessage(final WebSocketSession session, final String text);
  void onClose(final WebSocketSession session, final int status, final String reason);
  void onError(final WebSocketSession session, final Throwable error);
}
```

### Pre-Upgrade Handshake & Origin Contracts (`iridium-ws`)

- `io.iridium4j.session.WebSocketHandshake` — immutable read-only metadata
  captured from the HTTP upgrade request (`path()`, `uri()`, `origin()`,
  case-insensitive `headers()` / `header(name)` / `headers(name)`, URL-decoded
  UTF-8 `queryParameters()` / `query(name)` / `queries(name)`, parsed
  `cookies()` / `cookie(name)`, `remoteAddress()`, plus `WebSocketHandshake.of(uri, headers, remoteAddress)`
  and `WebSocketHandshake.empty(path)`). Exposed via
  `WebSocketConnection#handshake()` and `WebSocketSession#handshake()`.
- `io.iridium4j.ws.handler.WebSocketHandshakeDecision` — sealed outcome
  (`Accept(Map<String, Object> attributes)` seeding `session.attributes()` before
  `@OnOpen`, or `Reject(int statusCode, String message)` rejecting pre-upgrade
  with HTTP `400..599` and fixed safe text).
- `io.iridium4j.ws.handler.WebSocketHandshakeInterceptor` — `@FunctionalInterface`
  (`@Component` beans are auto-discovered by `WebSocketRouter`) evaluated by
  `WebSocketHandler#beforeHandshake(WebSocketHandshake)` before HTTP upgrade.

### Framework-Provided DI Beans (`iridium-ws`)

- `io.iridium4j.config.WebSocketConfig` — `@ConfigurationProperties("iridium.ws")`
  class with `@Default("0.0.0.0") host`, `@Default("8081") port` (tracks active
  bound port via `port()`, `configuredPort()`, and `baseUrl()`),
  `@Default("65536") maxFrameSize` (clamped `>= 1024`),
  `@Nullable @Value("${iridium.ws.client.url}") clientUrl`, and
  `@Nullable List<String> allowedOrigins` (`allowedOrigins()` and
  `isOriginAllowed(String)` — empty or `"*"` allows all origins; otherwise
  enforces normalized origin matching pre-upgrade).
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
