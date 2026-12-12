package vip.fairy.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import java.util.Map;

/**
 * 将进入 Spring MVC 的上传错误转换为 JSON；容器在更早阶段拒绝的请求不一定经过这里。
 * Translate upload errors reaching Spring MVC to JSON; earlier container rejections may bypass this advice.
 */
@RestControllerAdvice
public class DemoUploadExceptionHandler {

  @ExceptionHandler(MaxUploadSizeExceededException.class)
  public ResponseEntity<Map<String, Object>> tooLarge() {
    return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(Map.of("status", 413, "error", "单文件最大 5 MB，整次请求最大 8 MB（包含 multipart 包装）。"));
  }

  @ExceptionHandler({MultipartException.class, MissingServletRequestPartException.class, IllegalArgumentException.class})
  public ResponseEntity<Map<String, Object>> invalidUpload() {
    return ResponseEntity.badRequest().body(Map.of("status", 400, "error", "上传内容无效，请选择非空文件并使用 multipart 表单提交。"));
  }

}
