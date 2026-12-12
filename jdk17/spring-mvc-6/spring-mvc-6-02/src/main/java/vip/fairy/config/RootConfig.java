package vip.fairy.config;

import jakarta.servlet.ServletContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import vip.fairy.demo.DemoSettings;
import vip.fairy.demo.DemoState;
import vip.fairy.demo.SharedGreetingService;
import vip.fairy.filter.DemoSecurityFilter;

/**
 * 根容器提供共享服务、数据库组件和过滤器 Bean，不扫描 MVC Controller。
 * The root context provides shared services, database components and a filter without scanning MVC controllers.
 */
@Configuration
@Import(DatabaseConfig.class)
public class RootConfig {

  @Bean
  public SharedGreetingService sharedGreetingService() {
    return new SharedGreetingService();
  }

  @Bean
  public DemoState demoState(ServletContext context) {
    if (context.getAttribute(DemoSettings.STATE_ATTRIBUTE) instanceof DemoState state) {
      return state;
    }
    // MockMvc 测试没有执行容器启动回调，在此建立同等的共享状态。
    // MockMvc does not run container startup callbacks, so initialize equivalent shared state here.
    DemoState state = new DemoState();
    context.setAttribute(DemoSettings.STATE_ATTRIBUTE, state);
    return state;
  }

  @Bean
  public DemoSecurityFilter demoSecurityFilter() {
    return new DemoSecurityFilter();
  }

}
