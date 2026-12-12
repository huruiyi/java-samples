package vip.fairy.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import vip.fairy.database.ContactService;

import javax.sql.DataSource;

/**
 * 根容器持有连接池、JDBC 和事务；本机密码通过外部文件或环境变量提供。
 * The root context owns the pool, JDBC and transactions; external files or environment variables supply secrets.
 */
@Configuration
@EnableTransactionManagement
@ComponentScan(basePackageClasses = ContactService.class)
@PropertySource(value = {"classpath:database.properties", "file:${demo.config.dir:config}/database-local.properties"}, ignoreResourceNotFound = true, encoding = "UTF-8")
public class DatabaseConfig {

  @Bean(destroyMethod = "close")
  public HikariDataSource dataSource(Environment environment) {
    HikariConfig config = new HikariConfig();
    config.setJdbcUrl(environment.getRequiredProperty("demo.db.url"));
    config.setUsername(environment.getRequiredProperty("demo.db.username"));
    config.setPassword(environment.getProperty("demo.db.password", ""));
    config.setDriverClassName("com.mysql.cj.jdbc.Driver");
    config.setPoolName("demo-mysql");
    config.setMaximumPoolSize(5);
    config.setMinimumIdle(0);
    config.setConnectionTimeout(3000);
    config.setValidationTimeout(1000);
    // 未配置 MySQL 时其他教学功能仍可启动，数据库请求会得到明确的 503 提示。
    // Keep other demos available without MySQL; database requests receive a clear 503 response.
    config.setInitializationFailTimeout(-1);
    return new HikariDataSource(config);
  }

  @Bean
  public JdbcTemplate jdbcTemplate(DataSource dataSource) {
    JdbcTemplate jdbc = new JdbcTemplate(dataSource);
    jdbc.setQueryTimeout(5);
    return jdbc;
  }

  @Bean
  public JdbcTransactionManager transactionManager(DataSource dataSource) {
    return new JdbcTransactionManager(dataSource);
  }

}