package vip.fairy.servlet;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * 仅供教学：分别触发 sendError(500) 和未处理异常，观察容器错误页。
 * Tutorial only: trigger sendError(500) or an unhandled exception to observe container error pages.
 */
public final class DemoErrorServlet extends HttpServlet {

  @Override
  protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException, ServletException {
    if ("status".equals(request.getParameter("mode"))) {
      response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "演示 sendError(500)");
      return;
    }
    throw new ServletException("演示未处理的 Servlet 异常 / Demonstration of an unhandled Servlet exception");
  }

}
