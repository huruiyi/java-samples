package vip.fairy;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.RequestDispatcher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import vip.fairy.demo.DemoSettings;
import vip.fairy.servlet.ErrorPageServlet;

import static org.junit.jupiter.api.Assertions.*;

class ErrorPageServletTest {
  @ParameterizedTest
  @ValueSource(ints = {404, 500})
  void errorDispatchPreservesStatusAndEscapesRequestData(int status) throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/sample/errors/page");
    request.setContextPath("/sample");
    request.setDispatcherType(DispatcherType.ERROR);
    request.setAttribute(RequestDispatcher.ERROR_STATUS_CODE, status);
    request.setAttribute(RequestDispatcher.ERROR_REQUEST_URI, "/missing/<script>alert(1)</script>");
    request.setAttribute(RequestDispatcher.ERROR_EXCEPTION, new IllegalStateException("private-exception-detail"));
    request.setAttribute(DemoSettings.REQUEST_ID_ATTRIBUTE, "request-<123>");
    MockHttpServletResponse response = new MockHttpServletResponse();

    new ErrorPageServlet().service(request, response);

    String html = response.getContentAsString();
    assertEquals(status, response.getStatus());
    assertEquals("UTF-8", response.getCharacterEncoding());
    assertTrue(html.contains(status == 404 ? "页面未找到" : "服务暂时出现异常"));
    assertTrue(html.contains("/missing/&lt;script&gt;alert(1)&lt;/script&gt;"));
    assertTrue(html.contains("request-&lt;123&gt;"));
    assertTrue(html.contains("href=\"/sample/\""));
    assertFalse(html.contains("<script>"));
    assertFalse(html.contains("private-exception-detail"));
  }

  @Test
  void directRequestSignalsNotFoundForContainerDispatch() throws Exception {
    MockHttpServletResponse response = new MockHttpServletResponse();
    new ErrorPageServlet().service(new MockHttpServletRequest("GET", "/errors/page"), response);
    assertEquals(404, response.getStatus());
    assertTrue(response.isCommitted());
    assertEquals("", response.getContentAsString());
  }
}
