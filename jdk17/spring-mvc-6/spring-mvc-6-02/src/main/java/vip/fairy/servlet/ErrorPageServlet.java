package vip.fairy.servlet;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.util.HtmlUtils;
import vip.fairy.demo.DemoSettings;
import vip.fairy.demo.DemoState;

import java.io.IOException;

/**
 * 渲染容器 ERROR 分派的统一错误页，保留状态码，不展示异常堆栈。
 * Render a shared page for container ERROR dispatches, preserving status without exposing stack traces.
 */
public final class ErrorPageServlet extends HttpServlet {

  @Override
  public void init() {
    ((DemoState) getServletContext().getAttribute(DemoSettings.STATE_ATTRIBUTE))
        .event("Servlet.init: " + getServletName());
  }

  @Override
  protected void service(HttpServletRequest request, HttpServletResponse response) throws IOException {
    // 仅作为容器错误处理目标；直接访问该地址仍返回 404。
    // Only handle container errors; direct requests to this endpoint still return 404.
    if (request.getDispatcherType() != DispatcherType.ERROR) {
      response.sendError(HttpServletResponse.SC_NOT_FOUND);
      return;
    }
    Object statusAttribute = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
    int status = statusAttribute instanceof Integer code ? code : HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
    String title = status == 404 ? "页面未找到" : "服务暂时出现异常";
    String message = status == 404 ? "当前地址没有对应的页面或接口，请检查路径，或返回首页继续体验。"
        : "服务器暂时无法完成请求，请稍后重试。排查问题时可使用下方请求 ID 查询日志。";
    response.setStatus(status);
    response.setContentType("text/html;charset=UTF-8");
    response.setHeader("Cache-Control", "no-store");
    if ("HEAD".equals(request.getMethod())) {
      return;
    }
    // 请求路径和请求 ID 均转义为文本；错误信息和异常详情保留在服务端日志中。
    // Escape paths and request IDs as text; keep exception details in server-side logs.
    String path = escaped(request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI));
    String requestId = escaped(request.getAttribute(DemoSettings.REQUEST_ID_ATTRIBUTE));
    String home = HtmlUtils.htmlEscape(request.getContextPath() + "/");
    response.getWriter().write("""
        <!DOCTYPE html>
        <html lang="zh-CN">
        <head>
          <meta charset="UTF-8">
          <meta name="viewport" content="width=device-width,initial-scale=1">
          <title>%d · %s</title>
          <style>
            * { box-sizing: border-box; }
            body { margin: 0; min-height: 100vh; min-height: 100dvh; display: grid; place-items: center;
              padding: 24px; background: #f5f7fb; color: #20304a; font: 15px/1.7 system-ui, "Microsoft YaHei", sans-serif; }
            main { width: min(90vw, 640px); padding: clamp(24px, 5vw, 48px); background: #fff;
              border: 1px solid #e2e7f0; border-radius: 18px; box-shadow: 0 16px 48px #20304a08; }
            .eyebrow { margin: 0; color: #315cd0; font-size: 12px; font-weight: 700; letter-spacing: .12em; }
            .code { margin: 14px 0 0; color: #315cd0; font-size: 72px; font-weight: 750; line-height: 1.2; }
            h1 { margin: 8px 0 12px; font-size: 28px; }
            .message { color: #63718a; margin: 0 0 24px; }
            dl { margin: 0 0 28px; padding: 16px 20px; background: #f7f9fc; border-radius: 10px; }
            dt { color: #63718a; font-size: 12px; }
            dd { margin: 3px 0 12px; overflow-wrap: anywhere; font-family: Consolas, monospace; font-size: 13px; }
            dd:last-child { margin-bottom: 0; }
            a { display: inline-block; padding: 10px 20px; border-radius: 7px; background: #315cd0; color: #fff; text-decoration: none; }
            a:hover { background: #254fbd; }
            a:focus-visible { outline: 3px solid #8aabff; outline-offset: 3px; }
          </style>
        </head>
        <body>
          <main aria-labelledby="error-title">
            <p class="eyebrow">SPRING MVC · ERROR PAGE</p>
            <p class="code">%d</p>
            <h1 id="error-title">%s</h1>
            <p class="message">%s</p>
            <dl><dt>请求路径</dt><dd>%s</dd><dt>请求 ID</dt><dd>%s</dd></dl>
            <a href="%s">返回演示首页</a>
          </main>
        </body>
        </html>
        """.formatted(status, title, status, title, message, path, requestId, home));
  }

  private String escaped(Object value) {
    return HtmlUtils.htmlEscape(value == null ? "未提供" : value.toString());
  }

}