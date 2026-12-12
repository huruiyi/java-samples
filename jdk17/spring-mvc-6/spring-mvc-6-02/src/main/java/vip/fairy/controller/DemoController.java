package vip.fairy.controller;

import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.context.ApplicationContext;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import vip.fairy.demo.DemoSettings;
import vip.fairy.demo.DemoState;
import vip.fairy.demo.SharedGreetingService;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.Callable;

@RestController
public class DemoController {
  private final SharedGreetingService service;
  private final DemoState state;
  private final ApplicationContext context;

  public DemoController(SharedGreetingService service, DemoState state, ApplicationContext context) {
    this.service = service;
    this.state = state;
    this.context = context;
  }

  @GetMapping("/demo/info")
  public Map<String, Object> info() {
    return Map.of("servlet", "app", "contextId", context.getId(),
        "parentContextId", context.getParent().getId(),
        "sharedServiceId", service.getInstanceId(), "message", service.greet("主站"));
  }

  // 演示 Spring 未处理的异常向外传播，最终由容器 ERROR 分派到统一错误页。
  // Demonstrate an unhandled Spring exception propagating to the container's ERROR page dispatch.
  @GetMapping("/demo/error")
  public void error() {
    throw new IllegalStateException("演示未处理的 MVC 异常 / Demonstration of an unhandled MVC exception");
  }

  @GetMapping("/demo/application")
  public Map<String, Object> application(HttpServletRequest request) {
    ServletContext servletContext = request.getServletContext();
    Map<String, Object> parameters = new LinkedHashMap<>();
    Collections.list(servletContext.getInitParameterNames()).forEach(
        name -> parameters.put(name, servletContext.getInitParameter(name)));
    Map<String, Object> servlets = new LinkedHashMap<>();
    servletContext.getServletRegistrations().forEach((name, registration) -> servlets.put(name,
        Map.of("class", registration.getClassName(), "mappings", registration.getMappings(),
            "initParameters", registration.getInitParameters())));
    Map<String, Object> filters = new LinkedHashMap<>();
    servletContext.getFilterRegistrations().forEach((name, registration) -> filters.put(name,
        Map.of("class", registration.getClassName(), "mappings", registration.getUrlPatternMappings())));
    return Map.of("contextParameters", parameters, "sharedStartedAt", servletContext.getAttribute("demo.startedAt"),
        "servlets", servlets, "filters", filters, "state", state,
        "uploadLimits", Map.of("maxFileBytes", DemoSettings.MAX_FILE_BYTES,
            "maxRequestBytes", DemoSettings.MAX_REQUEST_BYTES,
            "fileThresholdBytes", DemoSettings.FILE_THRESHOLD_BYTES));
  }

  @PostMapping("/demo/echo")
  public Map<String, Object> echo(@RequestParam("text") String text, HttpServletRequest request) {
    return Map.of("text", text, "requestEncoding", request.getCharacterEncoding(),
        "requestId", request.getAttribute(DemoSettings.REQUEST_ID_ATTRIBUTE));
  }

  @GetMapping("/demo/async")
  public Callable<Map<String, Object>> async(HttpServletRequest request) {
    String requestThread = Thread.currentThread().getName();
    String requestId = (String) request.getAttribute(DemoSettings.REQUEST_ID_ATTRIBUTE);
    // 返回 Callable 后由 MVC 执行器处理结果；Servlet 和过滤器必须声明支持异步。
    // The MVC executor handles the Callable result; the Servlet and filters must support async.
    return () -> Map.of("async", true, "requestThread", requestThread,
        "workerThread", Thread.currentThread().getName(), "requestId", requestId,
        "message", "Spring MVC 异步响应");
  }

  @GetMapping("/demo/protected")
  public Map<String, Object> protectedResource(HttpServletRequest request) {
    return Map.of("servlet", "app", "principal", request.getAttribute("demo.principal"));
  }

  @GetMapping("/demo/session")
  public Map<String, Object> session(HttpServletRequest request) {
    HttpSession session = request.getSession();
    Integer previous = (Integer) session.getAttribute("demo.visits");
    int visits = previous == null ? 1 : previous + 1;
    session.setAttribute("demo.visits", visits);
    return Map.of("sessionId", session.getId(), "visits", visits,
        "maxInactiveIntervalSeconds", session.getMaxInactiveInterval(),
        "cookieName", request.getServletContext().getSessionCookieConfig().getName(),
        "cookieHttpOnly", request.getServletContext().getSessionCookieConfig().isHttpOnly(),
        "activeSessions", state.getActiveSessions());
  }

  @PostMapping("/demo/session/invalidate")
  public Map<String, Object> invalidate(HttpServletRequest request) {
    HttpSession session = request.getSession(false);
    boolean invalidated = session != null;
    if (session != null) {
      session.invalidate();
    }
    return Map.of("invalidated", invalidated, "sessionsCreated", state.getSessionsCreated(),
        "sessionsDestroyed", state.getSessionsDestroyed(), "activeSessions", state.getActiveSessions());
  }

  @PostMapping("/demo/upload")
  public Map<String, Object> upload(@RequestParam("file") MultipartFile file,
                                    @RequestParam(value = "extra", required = false) MultipartFile extra,
                                    HttpServletRequest request) throws IOException {
    if (file.isEmpty()) {
      throw new IllegalArgumentException("Empty file");
    }
    Path directory = (Path) request.getServletContext().getAttribute(DemoSettings.UPLOAD_DIRECTORY_ATTRIBUTE);
    List<Map<String, Object>> saved = new ArrayList<>();
    saved.add(save(file, directory));
    if (extra != null && !extra.isEmpty()) {
      saved.add(save(extra, directory));
    }
    return Map.of("files", saved, "storageDirectory", directory.toString());
  }

  private Map<String, Object> save(MultipartFile file, Path directory) throws IOException {
    // 保存时使用随机文件名；用户提供的原文件名仅用于响应展示。
    // Store with a random name; use the client-supplied filename only for response display.
    String storedName = UUID.randomUUID() + ".upload";
    file.transferTo(directory.resolve(storedName));
    return Map.of("originalFilename", file.getOriginalFilename() == null ? "" : file.getOriginalFilename(),
        "storedName", storedName, "size", file.getSize());
  }
}
