package vip.fairy.config;

import com.fasterxml.jackson.module.paramnames.ParameterNamesModule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.http.converter.xml.MappingJackson2XmlHttpMessageConverter;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.multipart.support.StandardServletMultipartResolver;
import org.springframework.web.servlet.config.annotation.AsyncSupportConfigurer;
import org.springframework.web.servlet.config.annotation.ContentNegotiationConfigurer;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import vip.fairy.model.Person;

import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.List;

/**
 * 主站 MVC 子容器；与根服务、管理端 Controller 的扫描范围分离。
 * Main MVC child context with scanning kept separate from root services and admin controllers.
 */
@Configuration
@EnableWebMvc
@ComponentScan(basePackages = "vip.fairy.controller")
public class AppConfig implements WebMvcConfigurer {

  @Override
  public void configureContentNegotiation(ContentNegotiationConfigurer configurer) {
    configurer.mediaType("json", MediaType.APPLICATION_JSON);
    configurer.mediaType("xml", MediaType.APPLICATION_XML);
  }

  @Override
  public void configureMessageConverters(List<HttpMessageConverter<?>> converters) {
    // 保留原有字符串、JSON、XML 转换示例，并使用 UTF-8 字符串编码。
    // Preserve the existing String, JSON and XML examples with UTF-8 string encoding.
    converters.add(new StringHttpMessageConverter(StandardCharsets.UTF_8));
    SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd");
    Jackson2ObjectMapperBuilder builder = new Jackson2ObjectMapperBuilder()
        .indentOutput(true).dateFormat(dateFormat).modulesToInstall(new ParameterNamesModule());
    converters.add(new MappingJackson2HttpMessageConverter(builder.build()));
    converters.add(new MappingJackson2XmlHttpMessageConverter(builder.createXmlMapper(true).build()));
  }

  @Bean
  public StandardServletMultipartResolver multipartResolver() {
    StandardServletMultipartResolver resolver = new StandardServletMultipartResolver();
    resolver.setStrictServletCompliance(true);
    return resolver;
  }

  @Bean
  public ThreadPoolTaskExecutor mvcTaskExecutor() {
    ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
    executor.setCorePoolSize(2);
    executor.setMaxPoolSize(4);
    executor.setQueueCapacity(20);
    executor.setThreadNamePrefix("demo-mvc-async-");
    return executor;
  }

  @Override
  public void configureAsyncSupport(AsyncSupportConfigurer configurer) {
    // Servlet 的异步声明与 Spring MVC 的任务执行器分别配置。
    // Configure the Servlet async flag and the Spring MVC task executor separately.
    configurer.setTaskExecutor(mvcTaskExecutor()).setDefaultTimeout(5000);
  }

  @Bean
  public Person person() {
    return new Person(1L, "张三", 18, "北京");
  }

}