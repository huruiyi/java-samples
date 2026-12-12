package vip.fairy.database;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Optional;

/**
 * 使用参数绑定执行 SQL，用户输入不拼接到 SQL 语句中。
 * Execute SQL with bound parameters; never concatenate user input into statements.
 */
@Repository
public class ContactRepository {

  private static final RowMapper<Contact> ROW = (rs, number) ->
      new Contact(rs.getLong("id"), rs.getString("name"), rs.getString("email"), rs.getTimestamp("created_at").toLocalDateTime().toString());
  private final JdbcTemplate jdbc;

  public ContactRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public List<Contact> findAll() {
    return jdbc.query("SELECT id, name, email, created_at FROM demo_contacts ORDER BY id DESC LIMIT 100", ROW);
  }

  public Optional<Contact> find(long id) {
    return jdbc.query("SELECT id, name, email, created_at FROM demo_contacts WHERE id = ?", ROW, id)
        .stream().findFirst();
  }

  public long insert(ContactInput input) {
    GeneratedKeyHolder keys = new GeneratedKeyHolder();
    jdbc.update(connection -> {
      PreparedStatement statement = connection.prepareStatement(
          "INSERT INTO demo_contacts (name, email) VALUES (?, ?)", Statement.RETURN_GENERATED_KEYS);
      statement.setString(1, input.name());
      statement.setString(2, input.email());
      return statement;
    }, keys);
    Number key = keys.getKey();
    if (key == null) {
      throw new IllegalStateException("Missing generated contact ID");
    }
    return key.longValue();
  }

  public int update(long id, ContactInput input) {
    return jdbc.update("UPDATE demo_contacts SET name = ?, email = ? WHERE id = ?", input.name(), input.email(), id);
  }

  public int delete(long id) {
    return jdbc.update("DELETE FROM demo_contacts WHERE id = ?", id);
  }

}