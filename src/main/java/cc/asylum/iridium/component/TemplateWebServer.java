package cc.asylum.iridium.component;

import cc.asylum.iridium.core.annotation.Internal;
import cc.asylum.iridium.core.component.Component;
import cc.asylum.iridium.web.config.WebServerConfig;
import cc.asylum.iridium.web.router.Router;
import cc.asylum.iridium.web.webserver.WebServer;
import lombok.NonNull;

/**
 * Template {@link WebServer} implementation used as a starting point for new
 * web component modules.
 */
@Internal
@Component
public final class TemplateWebServer implements WebServer {

  private final WebServerConfig config;
  private Router router;

  /**
   * Creates the server with injected configuration.
   *
   * @param config the bound web server configuration
   */
  public TemplateWebServer(final @NonNull WebServerConfig config) {
    this.config = config;
  }

  /**
   * Starts the server, loading the router on first use.
   *
   * @param port the port to listen on
   * @param host the host to bind to
   */
  @Override
  public void start(final int port, final String host) {
    if (router == null) {
      router = Router.load();
    }
  }

  /**
   * Reloads the router from the classpath.
   */
  @Override
  public void registerRoutes() {
    router = Router.load();
  }

  /**
   * Sends a request to a remote Iridium server.
   *
   * @param baseUrl the base URL of the target server
   * @param method the HTTP method
   * @param path the request path
   * @param contentType the request content type, or {@code null}
   * @param body the request body, or {@code null}
   * @return the response body
   * @throws UnsupportedOperationException always, in this template
   */
  @Override
  public byte[] exchange(
      final String baseUrl,
      final String method,
      final String path,
      final String contentType,
      final byte[] body) {
    throw new UnsupportedOperationException();
  }
}
