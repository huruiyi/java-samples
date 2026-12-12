package vip.fairy.admin;

import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

/**
 * 第二个 MVC 子容器，只扫描管理端 Controller。
 * The second MVC child context scans only admin controllers.
 */
@Configuration
@EnableWebMvc
@ComponentScan(basePackageClasses = AdminController.class)
public class AdminConfig {

}
