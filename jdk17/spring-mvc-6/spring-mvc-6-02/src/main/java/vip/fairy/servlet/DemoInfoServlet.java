package vip.fairy.servlet;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import vip.fairy.demo.DemoSettings;
import vip.fairy.demo.DemoState;

import java.io.IOException;
import java.util.Map;

/**
 * 原生 Servlet 示例，不经过 Spring MVC Controller。
 * Native Servlet example that does not go through a Spring MVC controller.
 */
public final class DemoInfoServlet extends HttpServlet {

  private final ObjectMapper mapper = new ObjectMapper();

  @Override
  public void init() {
    ((DemoState) getServletContext().getAttribute(DemoSettings.STATE_ATTRIBUTE))
        .event("Servlet.init: " + getServletName());
  }

  @Override
  protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
    response.setContentType("application/json;charset=UTF-8");
    mapper.writeValue(response.getWriter(), Map.of(
        "servlet", getServletName(),
        "message", getInitParameter("message"),
        "mapping", request.getHttpServletMapping().getPattern(),
        "requestId", request.getAttribute(DemoSettings.REQUEST_ID_ATTRIBUTE),
        "asyncSupported", request.isAsyncSupported()));
  }

}
