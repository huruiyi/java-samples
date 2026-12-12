package vip.fairy.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import vip.fairy.demo.DemoSettings;

import java.io.IOException;
import java.util.Map;

/**
 * 由根容器管理、由 DelegatingFilterProxy 调用的教学鉴权过滤器。
 * A teaching authentication filter managed by the root context and invoked through DelegatingFilterProxy.
 */
public final class DemoSecurityFilter implements Filter {

  private final ObjectMapper mapper = new ObjectMapper();

  @Override
  public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
      throws IOException, ServletException {
    HttpServletRequest input = (HttpServletRequest) request;
    HttpServletResponse output = (HttpServletResponse) response;
    // 固定令牌只用于观察过滤器代理的调用过程，不是生产认证方案。
    // The fixed token only demonstrates the filter proxy; it is not production authentication.
    if (!DemoSettings.ACCESS_TOKEN.equals(input.getHeader("X-Demo-Token"))) {
      output.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
      output.setContentType("application/json;charset=UTF-8");
      mapper.writeValue(output.getWriter(), Map.of(
          "error", "请提供演示请求头 X-Demo-Token: demo-token",
          "filter", "Spring root bean: demoSecurityFilter"));
      return;
    }
    input.setAttribute("demo.principal", "demo-user");
    chain.doFilter(request, response);
  }

}