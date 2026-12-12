package vip.fairy;

import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import vip.fairy.config.DatabaseConfig;
import vip.fairy.database.Contact;
import vip.fairy.database.ContactInput;
import vip.fairy.database.ContactService;
import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 显式启用的真实 MySQL 测试；只创建并清理本次 UUID 标记的记录。
 * Opt-in real MySQL tests that create and clean up only records tagged with this run's UUID.
 */
@EnabledIfSystemProperty(named = "demo.db.integration", matches = "true")
class MySqlIntegrationTest {
  private static AnnotationConfigApplicationContext context;
  private static ContactService service;
  private static JdbcTemplate jdbc;

  @BeforeAll
  static void connect() {
    context = new AnnotationConfigApplicationContext(DatabaseConfig.class);
    service = context.getBean(ContactService.class);
    jdbc = context.getBean(JdbcTemplate.class);
    new ResourceDatabasePopulator(new ClassPathResource("db/schema-mysql.sql"))
        .execute(context.getBean(DataSource.class));
  }

  @AfterAll
  static void close() { if (context != null) context.close(); }

  @Test
  void crudPreservesChineseAndTreatsSqlLikeInputAsData() {
    String email = UUID.randomUUID() + "@example.com";
    Contact contact = service.create(new ContactInput("中文'; DROP TABLE demo_contacts; --", email));
    try {
      assertEquals(contact.name(), service.get(contact.id()).name());
      assertEquals("李四", service.update(contact.id(), new ContactInput("李四", email)).name());
      service.delete(contact.id());
      assertThrows(ContactService.ContactNotFoundException.class, () -> service.get(contact.id()));
    } finally { jdbc.update("DELETE FROM demo_contacts WHERE email = ?", email); }
  }

  @Test
  void duplicateEmailsAreRejectedByMySql() {
    String email = UUID.randomUUID() + "@example.com";
    service.create(new ContactInput("唯一邮箱", email));
    try {
      assertThrows(DuplicateKeyException.class, () -> service.create(new ContactInput("重复邮箱", email)));
      assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM demo_contacts WHERE email = ?", Integer.class, email));
    } finally { jdbc.update("DELETE FROM demo_contacts WHERE email = ?", email); }
  }

  @Test
  void runtimeFailureRollsBackTheInsert() {
    String email = UUID.randomUUID() + "@example.com";
    try {
      assertThrows(ContactService.RollbackDemoException.class,
          () -> service.demonstrateRollback(new ContactInput("事务回滚", email)));
      assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM demo_contacts WHERE email = ?", Integer.class, email));
    } finally { jdbc.update("DELETE FROM demo_contacts WHERE email = ?", email); }
  }
}
