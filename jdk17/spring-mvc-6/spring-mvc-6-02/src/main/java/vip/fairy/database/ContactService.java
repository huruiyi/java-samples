package vip.fairy.database;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/**
 * Spring 代理管理事务；写入方法返回时提交，运行时异常导致回滚。
 * A Spring proxy manages transactions, committing successful writes and rolling back runtime failures.
 */
@Service
@Transactional(readOnly = true)
public class ContactService {

  private final ContactRepository repository;

  public ContactService(ContactRepository repository) {
    this.repository = repository;
  }

  public List<Contact> list() {
    return repository.findAll();
  }

  public Contact get(long id) {
    if (id < 1) {
      throw new InvalidContactException("联系人 ID 必须是正整数。");
    }
    return repository.find(id).orElseThrow(() -> new ContactNotFoundException("联系人不存在。"));
  }

  @Transactional
  public Contact create(ContactInput input) {
    return get(repository.insert(validate(input)));
  }

  @Transactional
  public Contact update(long id, ContactInput input) {
    get(id);
    if (repository.update(id, validate(input)) == 0) {
      throw new ContactNotFoundException("联系人不存在。");
    }
    return get(id);
  }

  @Transactional
  public void delete(long id) {
    get(id);
    if (repository.delete(id) == 0) {
      throw new ContactNotFoundException("联系人不存在。");
    }
  }

  @Transactional
  public void demonstrateRollback(ContactInput input) {
    repository.insert(validate(input));
    // 抛出运行时异常，验证前面的 INSERT 不会提交；不要在事务内吞掉异常。
    // Throw a runtime failure so the INSERT rolls back; do not swallow it inside the transaction.
    throw new RollbackDemoException("已触发演示异常，本次新增已回滚，数据库不会保留该联系人。");
  }

  private ContactInput validate(ContactInput input) {
    String name = input == null || input.name() == null ? "" : input.name().strip();
    String email = input == null || input.email() == null ? "" : input.email().strip().toLowerCase(Locale.ROOT);
    if (name.isEmpty() || name.length() > 80) {
      throw new InvalidContactException("姓名必填，且不能超过 80 个字符。");
    }
    if (email.length() > 254 || !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) {
      throw new InvalidContactException("请填写有效邮箱，且不能超过 254 个字符。");
    }
    return new ContactInput(name, email);
  }

  public static class InvalidContactException extends RuntimeException {
    public InvalidContactException(String message) {
      super(message);
    }
  }

  public static class ContactNotFoundException extends RuntimeException {
    public ContactNotFoundException(String message) {
      super(message);
    }
  }

  public static class RollbackDemoException extends RuntimeException {
    public RollbackDemoException(String message) {
      super(message);
    }
  }

}