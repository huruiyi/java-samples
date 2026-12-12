package com.javacodegeeks.examples.exception;

import com.javacodegeeks.examples.config.UploadSettings;
import jakarta.servlet.ServletException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.ModelAndView;

import java.io.IOException;

/**
 * 处理进入 Spring MVC 异常处理流程的上传错误；不兜底容器在进入 Spring 前的拒绝。
 * Handles upload errors reaching Spring MVC, not container rejections before Spring is invoked.
 */
@ControllerAdvice
public class MultipartExceptionHandler {

  private static final Logger logger = LoggerFactory.getLogger(MultipartExceptionHandler.class);
  private final UploadSettings settings;

  public MultipartExceptionHandler(UploadSettings settings) {
    this.settings = settings;
  }

  @ModelAttribute("uploadLimits")
  public UploadSettings uploadLimits() {
    // 页面提示和前端校验读取同一份服务端配置。
    // Page hints and client-side validation share the server settings.
    return settings;
  }

  // 处理 Spring 识别到的上传超限，包括由 Tomcat multipart 解析失败转换而来的异常，返回 413。
  // Return 413 for upload size failures recognized by Spring, including translated Tomcat multipart failures.
  @ExceptionHandler(MaxUploadSizeExceededException.class)
  public ModelAndView handleUploadExceptions() {
    String maxFileSizeDisplay = settings.getMaxFileSizeDisplay();
    String maxRequestSizeDisplay = settings.getMaxRequestSizeDisplay();
    return failure(HttpStatus.PAYLOAD_TOO_LARGE, "上传大小超出限制：单个文件最大 " + maxFileSizeDisplay + "，整次请求最大 " + maxRequestSizeDisplay + "。请缩小文件后重试。");
  }

  @ExceptionHandler({MultipartException.class, MissingServletRequestPartException.class})
  public ModelAndView handleInvalidMultipart() {
    // 格式错误或缺少文件字段属于无效请求，返回 400。
    // Malformed multipart data or a missing file part is a bad request; return 400.
    return failure(HttpStatus.BAD_REQUEST, "无法读取上传文件，请选择一个文件并使用上传表单重新提交。");
  }

  @ExceptionHandler(IllegalArgumentException.class)
  public ModelAndView handleInvalidFile() {
    // 拒绝空文件或无效文件名，返回 400。
    // Reject empty files or invalid filenames with 400.
    return failure(HttpStatus.BAD_REQUEST, "文件为空或文件名无效，请重新选择文件。");
  }

  // 普通 Servlet/IO 故障不一定是上传超限，返回 500，并在服务端记录详细异常。
  // A generic Servlet/IO failure is not necessarily a size failure; return 500 and log server-side details.
  @ExceptionHandler({ServletException.class, IOException.class})
  public ModelAndView handleServerError(Exception ex) {
    logger.error("Failed to process file upload", ex);
    return failure(HttpStatus.INTERNAL_SERVER_ERROR, "服务器处理文件失败，请稍后重试。");
  }

  private ModelAndView failure(HttpStatus status, String message) {
    ModelAndView result = new ModelAndView("error");
    result.setStatus(status);
    result.addObject("errors", message);
    // 上传解析可能在 @ModelAttribute 方法执行前失败，需要补齐错误页面所需的限制信息。
    // Parsing may fail before @ModelAttribute runs; supply the limits required by the error page.
    result.addObject("uploadLimits", settings);
    return result;
  }

}
