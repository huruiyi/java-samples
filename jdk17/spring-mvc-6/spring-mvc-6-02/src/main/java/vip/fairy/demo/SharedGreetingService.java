package vip.fairy.demo;

import java.util.UUID;

/**
 * 只在根容器创建，两个 DispatcherServlet 共享同一个实例。
 * Created only in the root context and shared by both DispatcherServlet contexts.
 */
public final class SharedGreetingService {

  private final String instanceId = UUID.randomUUID().toString();

  public String getInstanceId() {
    return instanceId;
  }

  public String greet(String name) {
    return "你好，" + name;
  }

}
