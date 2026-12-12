package vip.fairy.listener;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionListener;
import vip.fairy.demo.DemoState;

/**
 * 观察应用和 Session 生命周期；Session 数量不等于真实在线人数。
 * Observe application and session lifecycle; session counts are not actual online user counts.
 */
public final class DemoLifecycleListener implements ServletContextListener, HttpSessionListener {

  private final DemoState state;

  public DemoLifecycleListener(DemoState state) {
    this.state = state;
  }

  @Override
  public void contextInitialized(ServletContextEvent event) {
    state.event("ServletContextListener.contextInitialized / 应用上下文已初始化");
  }

  @Override
  public void contextDestroyed(ServletContextEvent event) {
    state.event("ServletContextListener.contextDestroyed / 应用上下文销毁");
  }

  @Override
  public void sessionCreated(HttpSessionEvent event) {
    state.sessionCreated();
    state.event("HttpSessionListener.sessionCreated / 会话创建");
  }

  @Override
  public void sessionDestroyed(HttpSessionEvent event) {
    state.sessionDestroyed();
    state.event("HttpSessionListener.sessionDestroyed / 会话销毁");
  }

}