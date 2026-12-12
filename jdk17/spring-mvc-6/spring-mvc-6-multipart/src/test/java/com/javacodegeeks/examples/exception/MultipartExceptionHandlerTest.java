package com.javacodegeeks.examples.exception;

import com.javacodegeeks.examples.config.UploadSettings;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.Test;
import org.springframework.stereotype.Controller;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.view.InternalResourceViewResolver;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

class MultipartExceptionHandlerTest {

  private final UploadSettings settings = UploadSettings.load();

  @Test
  void sizeFailureReturns413AndAnErrorViewWithLimits() throws Exception {
    MvcResult result = request(new MaxUploadSizeExceededException(settings.getMaxFileSizeBytes()));
    assertEquals(413, result.getResponse().getStatus());
    assertEquals("error", result.getModelAndView().getViewName());
    assertSame(settings, result.getModelAndView().getModel().get("uploadLimits"));
  }

  @Test
  void malformedMultipartAndMissingFileReturn400() throws Exception {
    assertEquals(400, request(new MultipartException("invalid multipart")).getResponse().getStatus());
    assertEquals(400, request(new MissingServletRequestPartException("file")).getResponse().getStatus());
  }

  @Test
  void unrelatedServletAndStorageFailuresAreNotReportedAs413() throws Exception {
    assertEquals(500, request(new ServletException("unrelated failure")).getResponse().getStatus());
    assertEquals(500, request(new IOException("disk full")).getResponse().getStatus());
  }

  private MvcResult request(Exception failure) throws Exception {
    return MockMvcBuilders.standaloneSetup(new FailingController(failure))
        .setControllerAdvice(new MultipartExceptionHandler(settings))
        .setViewResolvers(new InternalResourceViewResolver("/WEB-INF/views/", ".jsp"))
        .build().perform(get("/failure")).andReturn();
  }

  @Controller
  static class FailingController {
    private final Exception failure;

    FailingController(Exception failure) {
      this.failure = failure;
    }

    @GetMapping("/failure")
    public String fail() throws Exception {
      throw failure;
    }
  }
}
