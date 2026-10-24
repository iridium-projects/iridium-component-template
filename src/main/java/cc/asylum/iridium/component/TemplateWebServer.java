package cc.asylum.iridium.component;

import cc.asylum.iridium.core.annotation.Internal;
import cc.asylum.iridium.core.result.Result;
import cc.asylum.iridium.core.result.Unit;
import cc.asylum.iridium.web.router.Router;
import cc.asylum.iridium.web.webserver.WebServer;

@Internal
public final class TemplateWebServer implements WebServer {

  private Router router;

  @Override
  public Result<Unit, Exception> start(final int port, final String host) {
    return Result.of(() -> {
      if (router == null) {
        router = Router.load();
      }
      return Unit.INSTANCE;
    });
  }

  @Override
  public Result<Unit, Exception> registerRoutes() {
    return Result.of(() -> {
      router = Router.load();
      return Unit.INSTANCE;
    });
  }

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
