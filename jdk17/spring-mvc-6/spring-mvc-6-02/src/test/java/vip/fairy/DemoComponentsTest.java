package vip.fairy;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.http.HttpSessionEvent;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockServletContext;
import org.slf4j.MDC;
import vip.fairy.demo.DemoSettings;
import vip.fairy.demo.DemoState;
import vip.fairy.filter.DemoSecurityFilter;
import vip.fairy.filter.RequestIdFilter;
import vip.fairy.listener.DemoLifecycleListener;

import static org.junit.jupiter.api.Assertions.*;

class DemoComponentsTest {
  @Test
  void requestIdIsExposedAndMdcIsCleared() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();
    new RequestIdFilter().doFilter(request, response, (input, output) -> {
      assertEquals(request.getAttribute(DemoSettings.REQUEST_ID_ATTRIBUTE), MDC.get("requestId"));
    });
    assertNotNull(response.getHeader("X-Request-Id"));
    assertNull(MDC.get("requestId"));
  }

  @Test
  void securityFilterRejectsMissingTokenAndAcceptsDemoToken() throws Exception {
    DemoSecurityFilter filter = new DemoSecurityFilter();
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse rejected = new MockHttpServletResponse();
    MockFilterChain rejectedChain = new MockFilterChain();
    filter.doFilter(request, rejected, rejectedChain);
    assertEquals(401, rejected.getStatus());
    assertNull(rejectedChain.getRequest());

    request.addHeader("X-Demo-Token", DemoSettings.ACCESS_TOKEN);
    MockFilterChain acceptedChain = new MockFilterChain();
    filter.doFilter(request, new MockHttpServletResponse(), acceptedChain);
    assertSame(request, acceptedChain.getRequest());
    assertEquals("demo-user", request.getAttribute("demo.principal"));
  }

  @Test
  void listenerTracksSessionCreationAndDestruction() {
    DemoState state = new DemoState();
    DemoLifecycleListener listener = new DemoLifecycleListener(state);
    MockServletContext context = new MockServletContext();
    listener.contextInitialized(new ServletContextEvent(context));
    HttpSessionEvent event = new HttpSessionEvent(new MockHttpSession(context));
    listener.sessionCreated(event);
    assertEquals(1, state.getActiveSessions());
    listener.sessionDestroyed(event);
    assertEquals(0, state.getActiveSessions());
    assertEquals(1, state.getSessionsDestroyed());
  }
}
