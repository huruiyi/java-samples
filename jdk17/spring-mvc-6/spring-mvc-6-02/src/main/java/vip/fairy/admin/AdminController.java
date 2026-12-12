package vip.fairy.admin;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.ApplicationContext;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import vip.fairy.demo.SharedGreetingService;

import java.util.Map;

@RestController
public class AdminController {

  private final SharedGreetingService service;
  private final ApplicationContext context;

  public AdminController(SharedGreetingService service, ApplicationContext context) {
    this.service = service;
    this.context = context;
  }

  @GetMapping("/demo/info")
  public Map<String, Object> info() {
    return Map.of("servlet", "admin", "contextId", context.getId(),
        "parentContextId", context.getParent().getId(),
        "sharedServiceId", service.getInstanceId(), "message", service.greet("管理端"));
  }

  @GetMapping("/demo/protected")
  public Map<String, Object> protectedResource(HttpServletRequest request) {
    return Map.of("servlet", "admin", "principal", request.getAttribute("demo.principal"));
  }

}