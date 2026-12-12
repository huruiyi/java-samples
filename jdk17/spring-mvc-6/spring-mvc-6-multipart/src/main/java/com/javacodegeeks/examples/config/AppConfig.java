package com.javacodegeeks.examples.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;
import org.springframework.web.multipart.support.StandardServletMultipartResolver;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.view.InternalResourceViewResolver;

@Configuration
@EnableWebMvc
@ComponentScan(basePackages = "com.javacodegeeks.examples")
@PropertySource("classpath:application.properties")
public class AppConfig implements WebMvcConfigurer {

  @Bean
  public UploadSettings uploadSettings() {
    return UploadSettings.load();
  }

  @Bean
  public StandardServletMultipartResolver multipartResolver() {
    // Spring 适配 Servlet Part API；大小限制在 AppInitializer 注册 Servlet 时设置。
    // Spring adapts the Servlet Part API; AppInitializer sets size limits during Servlet registration.
    StandardServletMultipartResolver resolver = new StandardServletMultipartResolver();
    resolver.setStrictServletCompliance(true);
    // 在 Controller 执行前解析上传内容，使解析异常交给全局异常处理器。
    // Parse before the controller runs, so upload failures use the global advice.
    resolver.setResolveLazily(false);
    return resolver;
  }

  @Override
  public void addResourceHandlers(ResourceHandlerRegistry registry) {
    registry.addResourceHandler("/resources/**").addResourceLocations("/WEB-INF/resources/");
  }

  @Bean
  public InternalResourceViewResolver viewResolver() {
    InternalResourceViewResolver resolver = new InternalResourceViewResolver();
    resolver.setPrefix("/WEB-INF/views/");
    resolver.setSuffix(".jsp");
    return resolver;
  }

}