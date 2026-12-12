package vip.fairy.servlet;

import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.DispatcherServlet;
import vip.fairy.demo.DemoState;

/**
 * 记录 Servlet 实际初始化顺序，用于观察 setLoadOnStartup 的效果。
 * Record actual servlet initialization order to demonstrate setLoadOnStartup.
 */
public final class LifecycleDispatcherServlet extends DispatcherServlet {

  private final DemoState state;

  public LifecycleDispatcherServlet(WebApplicationContext context, DemoState state) {
    super(context);
    this.state = state;
  }

  @Override
  protected void initFrameworkServlet() {
    state.event("Servlet.init: " + getServletName());
  }

}