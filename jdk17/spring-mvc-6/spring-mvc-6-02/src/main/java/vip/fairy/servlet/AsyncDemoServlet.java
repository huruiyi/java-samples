package vip.fairy.servlet;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.AsyncContext;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import vip.fairy.demo.DemoSettings;
import vip.fairy.demo.DemoState;

import java.io.IOException;
import java.util.Map;

/**
 * 使用容器管理的线程执行异步任务，并显式完成请求。
 * Execute asynchronous work on a container-managed thread and explicitly complete the request.
 */
public final class AsyncDemoServlet extends HttpServlet {

  private final ObjectMapper mapper = new ObjectMapper();

  @Override
  public void init() {
    ((DemoState) getServletContext().getAttribute(DemoSettings.STATE_ATTRIBUTE)).event("Servlet.init: " + getServletName());
  }

  @Override
  protected void doGet(HttpServletRequest request, HttpServletResponse response) {
    String requestThread = Thread.currentThread().getName();
    AsyncContext async = request.startAsync();
    async.setTimeout(5000);
    async.start(() -> {
      try {
        HttpServletResponse output = (HttpServletResponse) async.getResponse();
        output.setContentType("application/json;charset=UTF-8");
        mapper.writeValue(output.getWriter(), Map.of(
            "async", true,
            "message", "原生 Servlet 异步响应",
            "requestThread", requestThread,
            "workerThread", Thread.currentThread().getName()));
      } catch (IOException ex) {
        getServletContext().log("Async servlet failed", ex);
      } finally {
        async.complete();
      }
    });
  }

}