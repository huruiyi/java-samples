package vip.fairy.filter;

import jakarta.servlet.AsyncEvent;
import jakarta.servlet.AsyncListener;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.filter.OncePerRequestFilter;
import vip.fairy.demo.DemoSettings;
import vip.fairy.demo.DemoState;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 记录访问日志；异步请求在完成回调中计算总耗时。
 * Log request access; measure total duration in the completion callback for asynchronous requests.
 */
public final class AccessLogFilter extends OncePerRequestFilter {

  private static final Logger logger = LoggerFactory.getLogger(AccessLogFilter.class);
  private final DemoState state;

  public AccessLogFilter(DemoState state) {
    this.state = state;
  }

  @Override
  protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
    long started = System.nanoTime();
    String method = request.getMethod();
    String path = request.getRequestURI();
    String requestId = (String) request.getAttribute(DemoSettings.REQUEST_ID_ATTRIBUTE);
    AtomicBoolean recorded = new AtomicBoolean();
    boolean failed = false;
    try {
      chain.doFilter(request, response);
    } catch (IOException | ServletException | RuntimeException ex) {
      failed = true;
      throw ex;
    } finally {
      Runnable record = () -> record(recorded, started, requestId, method, path, response.getStatus());
      if (request.isAsyncStarted()) {
        try {
          request.getAsyncContext().addListener(new AsyncListener() {
            @Override
            public void onComplete(AsyncEvent event) {
              record.run();
            }

            @Override
            public void onTimeout(AsyncEvent event) {
              state.event("AsyncListener.onTimeout");
            }

            @Override
            public void onError(AsyncEvent event) {
              state.event("AsyncListener.onError");
            }

            @Override
            public void onStartAsync(AsyncEvent event) {
              event.getAsyncContext().addListener(this);
            }
          });
        } catch (IllegalStateException alreadyCompleted) {
          record.run();
        }
      } else {
        record(recorded, started, requestId, method, path, failed ? 500 : response.getStatus());
      }
    }
  }

  private void record(AtomicBoolean recorded, long started, String requestId,
                      String method, String path, int status) {
    if (recorded.compareAndSet(false, true)) {
      state.requestCompleted();
      logger.info("requestId={} {} {} status={} durationMs={}", requestId, method, path,
          status, (System.nanoTime() - started) / 1_000_000);
    }
  }

}