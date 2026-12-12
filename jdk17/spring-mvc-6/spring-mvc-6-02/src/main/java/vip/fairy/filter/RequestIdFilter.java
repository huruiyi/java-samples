package vip.fairy.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;
import vip.fairy.demo.DemoSettings;

import java.io.IOException;
import java.util.UUID;

/**
 * 为每次请求生成 ID，写入请求属性、响应头和当前线程的 MDC。
 * Generate a request ID and expose it through an attribute, a response header and the thread MDC.
 */
public final class RequestIdFilter extends OncePerRequestFilter {

  @Override
  protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                  FilterChain chain) throws ServletException, IOException {
    String requestId = UUID.randomUUID().toString();
    request.setAttribute(DemoSettings.REQUEST_ID_ATTRIBUTE, requestId);
    response.setHeader("X-Request-Id", requestId);
    MDC.put("requestId", requestId);
    try {
      chain.doFilter(request, response);
    } finally {
      // 容器线程会复用，请求结束时必须清理线程级数据。
      // Container threads are reused, so clear thread-local data after the request.
      MDC.remove("requestId");
    }
  }

}