package vip.fairy.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.jdbc.datasource.init.ScriptException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import vip.fairy.database.ContactService.ContactNotFoundException;
import vip.fairy.database.ContactService.InvalidContactException;
import vip.fairy.database.ContactService.RollbackDemoException;

import java.sql.SQLException;
import java.util.Map;

/**
 * 仅处理数据库 Controller 的错误，避免被上传异常处理器误当成上传错误。
 * Handle only database controller errors, keeping them separate from upload error handling.
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = ContactController.class)
public class ContactExceptionHandler {

  private static final Logger logger = LoggerFactory.getLogger(ContactExceptionHandler.class);

  @ExceptionHandler(InvalidContactException.class)
  public ResponseEntity<Map<String, Object>> invalid(InvalidContactException ex) {
    return error(400, ex.getMessage());
  }

  @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
  public ResponseEntity<Map<String, Object>> malformed() {
    return error(400, "请求格式无效，请使用有效 ID 和 JSON 请求体。");
  }

  @ExceptionHandler(ContactNotFoundException.class)
  public ResponseEntity<Map<String, Object>> missing(ContactNotFoundException ex) {
    return error(404, ex.getMessage());
  }

  @ExceptionHandler(DuplicateKeyException.class)
  public ResponseEntity<Map<String, Object>> duplicate() {
    return error(409, "该邮箱已存在，请更换邮箱。");
  }

  @ExceptionHandler(RollbackDemoException.class)
  public ResponseEntity<Map<String, Object>> rollback(RollbackDemoException ex) {
    return error(409, ex.getMessage());
  }

  @ExceptionHandler({DataAccessException.class, SQLException.class, ScriptException.class, CannotCreateTransactionException.class})
  public ResponseEntity<Map<String, Object>> unavailable(Exception ex) {
    logger.error("MySQL database operation failed", ex);
    return error(503, "数据库不可用或示例表尚未初始化，请检查连接配置并初始化示例表。");
  }

  private ResponseEntity<Map<String, Object>> error(int status, String message) {
    return ResponseEntity.status(status).body(Map.of("status", status, "error", message));
  }
}
