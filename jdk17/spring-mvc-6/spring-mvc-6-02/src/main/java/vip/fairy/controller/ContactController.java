package vip.fairy.controller;

import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.web.bind.annotation.*;
import vip.fairy.database.Contact;
import vip.fairy.database.ContactInput;
import vip.fairy.database.ContactService;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/**
 * 主站数据库接口；业务和持久化组件来自父级根容器。
 * Main-site database endpoints using business and persistence components from the root context.
 */
@RestController
@RequestMapping("/demo/contacts")
public class ContactController {

  private final ContactService service;
  private final DataSource dataSource;

  public ContactController(ContactService service, DataSource dataSource) {
    this.service = service;
    this.dataSource = dataSource;
  }

  @GetMapping("/database")
  public Map<String, Object> database() throws SQLException {
    try (Connection connection = dataSource.getConnection()) {
      return Map.of("database", connection.getCatalog(), "product", connection.getMetaData().getDatabaseProductName(),
          "version", connection.getMetaData().getDatabaseProductVersion(), "message", "MySQL 连接成功");
    }
  }

  @PostMapping("/initialize")
  public Map<String, String> initialize() {
    // 教学用显式初始化：只建表、不删数据；MySQL DDL 不参与后面的业务回滚演示。
    // Explicit tutorial setup: create tables without deleting data; MySQL DDL is separate from business rollback demos.
    ResourceDatabasePopulator populator = new ResourceDatabasePopulator(new ClassPathResource("db/schema-mysql.sql"));
    populator.setSqlScriptEncoding("UTF-8");
    populator.execute(dataSource);
    return Map.of("message", "示例表已就绪，已有联系人保留。");
  }

  @GetMapping
  public List<Contact> list() {
    return service.list();
  }

  @GetMapping("/{id}")
  public Contact get(@PathVariable("id") long id) {
    return service.get(id);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public Contact create(@RequestBody ContactInput input) {
    return service.create(input);
  }

  @PutMapping("/{id}")
  public Contact update(@PathVariable("id") long id, @RequestBody ContactInput input) {
    return service.update(id, input);
  }

  @DeleteMapping("/{id}")
  public Map<String, Object> delete(@PathVariable("id") long id) {
    service.delete(id);
    return Map.of("deleted", true, "id", id);
  }

  @PostMapping("/rollback")
  public void rollback(@RequestBody ContactInput input) {
    service.demonstrateRollback(input);
  }
}
