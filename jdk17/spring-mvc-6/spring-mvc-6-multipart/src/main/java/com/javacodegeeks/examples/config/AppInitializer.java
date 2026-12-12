package com.javacodegeeks.examples.config;

import jakarta.servlet.MultipartConfigElement;
import jakarta.servlet.ServletRegistration;
import org.springframework.lang.Nullable;
import org.springframework.web.servlet.support.AbstractAnnotationConfigDispatcherServletInitializer;

import java.io.File;

public class AppInitializer extends AbstractAnnotationConfigDispatcherServletInitializer {

  @Nullable
  @Override
  protected Class<?>[] getRootConfigClasses() {
    // 不创建独立根容器；MVC 配置由 DispatcherServlet 的容器加载。
    // No separate root context; the DispatcherServlet context loads the MVC configuration.
    return null;
  }

  @Override
  protected Class<?>[] getServletConfigClasses() {
    return new Class<?>[]{AppConfig.class};
  }

  @Override
  protected String[] getServletMappings() {
    return new String[]{"/"};
  }

  private MultipartConfigElement getMultipartConfigElement() {
    UploadSettings settings = UploadSettings.load();
    String tempDirectory = new File(System.getProperty("java.io.tmpdir")).getAbsolutePath();
    // 调用 request.getParts() 时，由 Servlet 容器（当前为 Tomcat）执行这些大小限制。
    // The Servlet container (Tomcat here) enforces these limits when request.getParts() is called.
    long maxFileSizeBytes = settings.getMaxFileSizeBytes();
    long maxRequestSizeBytes = settings.getMaxRequestSizeBytes();
    int fileSizeThresholdBytes = settings.getFileSizeThresholdBytes();
    return new MultipartConfigElement(tempDirectory, maxFileSizeBytes, maxRequestSizeBytes, fileSizeThresholdBytes);
  }

  @Override
  protected void customizeRegistration(ServletRegistration.Dynamic registration) {
    MultipartConfigElement multipartConfigElement = getMultipartConfigElement();
    registration.setMultipartConfig(multipartConfigElement);
  }

}
