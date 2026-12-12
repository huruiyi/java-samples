package vip.fairy;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterRegistration;
import jakarta.servlet.MultipartConfigElement;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRegistration;
import jakarta.servlet.SessionTrackingMode;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.web.WebApplicationInitializer;
import org.springframework.web.context.ContextLoaderListener;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.filter.CharacterEncodingFilter;
import org.springframework.web.filter.DelegatingFilterProxy;
import vip.fairy.admin.AdminConfig;
import vip.fairy.config.AppConfig;
import vip.fairy.config.RootConfig;
import vip.fairy.demo.DemoSettings;
import vip.fairy.demo.DemoState;
import vip.fairy.filter.AccessLogFilter;
import vip.fairy.filter.RequestIdFilter;
import vip.fairy.listener.DemoLifecycleListener;
import vip.fairy.servlet.AsyncDemoServlet;
import vip.fairy.servlet.DemoInfoServlet;
import vip.fairy.servlet.DemoErrorServlet;
import vip.fairy.servlet.ErrorPageServlet;
import vip.fairy.servlet.LifecycleDispatcherServlet;

/**
 * Web 应用启动装配入口；每次部署调用，不在每次 HTTP 请求中调用。
 * Web application startup wiring; invoked for each deployment, not for each HTTP request.
 */
public class WebApplicationInitializerSample implements WebApplicationInitializer {

  @Override
  public void onStartup(ServletContext servletContext) throws ServletException {
    // 1. 设置应用级初始化参数和共享属性。
    // 1. Set application-wide initialization parameters and shared attributes.
    DemoState state = new DemoState();
    servletContext.setInitParameter("demo.applicationName", "Spring MVC 启动能力演示");
    servletContext.setInitParameter("demo.environment", "learning");
    servletContext.setAttribute(DemoSettings.STATE_ATTRIBUTE, state);
    servletContext.setAttribute("demo.startedAt", state.getStartedAt());
    state.event("WebApplicationInitializer.onStartup / 开始注册组件");

    // 2. 配置会话超时和 Cookie；只用 Cookie 跟踪会话，避免 URL 追加会话 ID。
    // 2. Configure sessions and cookies; use cookie tracking to avoid session IDs in URLs.
    servletContext.setSessionTimeout(DemoSettings.SESSION_TIMEOUT_MINUTES);
    servletContext.getSessionCookieConfig().setName("DEMOSESSION");
    servletContext.getSessionCookieConfig().setHttpOnly(true);
    servletContext.getSessionCookieConfig().setPath(servletContext.getContextPath().isEmpty() ? "/" : servletContext.getContextPath());
    servletContext.setSessionTrackingModes(EnumSet.of(SessionTrackingMode.COOKIE));

    // 3. 监听器管理根容器生命周期；两个 MVC 子容器共享根容器服务。
    // 3. A listener manages the root context; both MVC child contexts share root services.
    AnnotationConfigWebApplicationContext root = new AnnotationConfigWebApplicationContext();
    root.setId("demo-root");
    root.register(RootConfig.class);
    root.addApplicationListener(event -> {
      if (event instanceof ContextRefreshedEvent refreshed && refreshed.getApplicationContext() == root) {
        state.event("ContextLoaderListener: root refreshed / 根容器已就绪");
      } else if (event instanceof ContextClosedEvent closed && closed.getApplicationContext() == root) {
        state.event("ContextLoaderListener: root closed / 根容器关闭");
      }
    });
    servletContext.addListener(new ContextLoaderListener(root));
    servletContext.addListener(new DemoLifecycleListener(state));

    // 4. 按顺序注册编码、请求 ID、访问日志和 Spring Bean 代理过滤器。
    // 4. Register encoding, request ID, access logging and a Spring bean proxy in order.
    addFilter(servletContext, "encodingFilter", new CharacterEncodingFilter("UTF-8", true), "/*");
    addFilter(servletContext, "requestIdFilter", new RequestIdFilter(), "/*");
    addFilter(servletContext, "accessLogFilter", new AccessLogFilter(state), "/*");
    addFilter(servletContext, "demoSecurityProxy", new DelegatingFilterProxy("demoSecurityFilter"), "/app/demo/protected", "/admin/demo/protected");

    // 5. 注册两个独立的 MVC 入口；较小的 load-on-startup 值优先初始化。
    // 5. Register two independent MVC entry points; lower load-on-startup values initialize first.
    ServletRegistration.Dynamic app = addMvc(servletContext, root, state, "app", AppConfig.class, "/app/*", 1);
    app.setInitParameter("enableLoggingRequestDetails", "true");
    app.setInitParameter("dispatchTraceRequest", "true");
    addMvc(servletContext, root, state, "admin", AdminConfig.class, "/admin/*", 2);

    // 6. 将上传限制注册到 Servlet；实际限制由容器执行，Spring 负责适配和处理异常。
    // 6. Register multipart limits on the Servlet; the container enforces them and Spring adapts errors.
    try {
      Object servletTemp = servletContext.getAttribute(ServletContext.TEMPDIR);
      Path tempRoot = servletTemp instanceof File file ? file.toPath() : Path.of(System.getProperty("java.io.tmpdir"));
      Path parts = Files.createDirectories(tempRoot.resolve("initializer-demo-parts"));
      Path uploads = Files.createDirectories(tempRoot.resolve("initializer-demo-uploads"));
      servletContext.setAttribute(DemoSettings.UPLOAD_DIRECTORY_ATTRIBUTE, uploads);
      app.setMultipartConfig(new MultipartConfigElement(parts.toString(), DemoSettings.MAX_FILE_BYTES, DemoSettings.MAX_REQUEST_BYTES, DemoSettings.FILE_THRESHOLD_BYTES));
    } catch (IOException ex) {
      throw new ServletException("Cannot create demo upload directories", ex);
    }

    // 7. 注册原生和异步 Servlet，演示初始化参数与 Servlet AsyncContext。
    // 7. Register native and async servlets to demonstrate init parameters and Servlet AsyncContext.
    ServletRegistration.Dynamic nativeInfo = servletContext.addServlet("nativeInfo", new DemoInfoServlet());
    nativeInfo.setInitParameter("message", "来自原生 Servlet 的初始化参数");
    nativeInfo.setLoadOnStartup(3);
    nativeInfo.setAsyncSupported(true);
    nativeInfo.addMapping("/native/info");
    ServletRegistration.Dynamic nativeAsync = servletContext.addServlet("nativeAsync", new AsyncDemoServlet());
    nativeAsync.setLoadOnStartup(4);
    nativeAsync.setAsyncSupported(true);
    nativeAsync.addMapping("/native/async");

    // 8. 注册统一错误页和异常演示入口；404/500/异常映射由 WEB-INF/web.xml 声明。
    // 8. Register the error page and error demo; WEB-INF/web.xml declares status and exception mappings.
    // 标准 ServletContext 没有 addErrorPage API，不能用普通 URL 映射代替容器错误映射。
    // Standard ServletContext has no addErrorPage API; a URL mapping alone is not a container error mapping.
    ServletRegistration.Dynamic errorPage = servletContext.addServlet("errorPage", new ErrorPageServlet());
    errorPage.setLoadOnStartup(5);
    errorPage.addMapping("/errors/page");
    servletContext.addServlet("errorDemo", new DemoErrorServlet()).addMapping("/native/error");
    state.event("WebApplicationInitializer.onStartup returned / 注册完成，等待容器初始化组件");
  }

  private ServletRegistration.Dynamic addMvc(ServletContext servletContext,
      AnnotationConfigWebApplicationContext root, DemoState state,
      String name, Class<?> config, String mapping, int startupOrder) {
    AnnotationConfigWebApplicationContext child = new AnnotationConfigWebApplicationContext();
    child.setId("demo-" + name);
    child.setParent(root);
    child.register(config);
    ServletRegistration.Dynamic registration = servletContext.addServlet(name, new LifecycleDispatcherServlet(child, state));
    registration.setLoadOnStartup(startupOrder);
    registration.setAsyncSupported(true);
    registration.addMapping(mapping);
    return registration;
  }

  private void addFilter(ServletContext context, String name, Filter filter, String... patterns) {
    FilterRegistration.Dynamic registration = context.addFilter(name, filter);
    // 过滤器链中的每个组件都需支持异步，否则 request.startAsync() 会失败。
    // Every component in the filter chain must support async or request.startAsync() will fail.
    registration.setAsyncSupported(true);
    registration.addMappingForUrlPatterns(EnumSet.of(DispatcherType.REQUEST, DispatcherType.ASYNC), true, patterns);
  }
}
