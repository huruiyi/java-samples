package vip.fairy.demo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 同一 Web 应用共享的线程安全状态，供过滤器、监听器和两个 MVC 容器观察。
 * Thread-safe application state shared by filters, listeners and both MVC contexts.
 */
public final class DemoState {

  private static final Logger logger = LoggerFactory.getLogger(DemoState.class);
  private final String startedAt = Instant.now().toString();
  private final ConcurrentLinkedDeque<String> events = new ConcurrentLinkedDeque<>();
  private final AtomicInteger sessionsCreated = new AtomicInteger();
  private final AtomicInteger sessionsDestroyed = new AtomicInteger();
  private final AtomicLong requestsCompleted = new AtomicLong();

  public void event(String message) {
    logger.info("lifecycle {}", message);
    events.addLast(Instant.now() + " " + message);
    while (events.size() > 100) {
      events.pollFirst();
    }
  }

  public void sessionCreated() {
    sessionsCreated.incrementAndGet();
  }

  public void sessionDestroyed() {
    sessionsDestroyed.incrementAndGet();
  }

  public void requestCompleted() {
    requestsCompleted.incrementAndGet();
  }

  public String getStartedAt() {
    return startedAt;
  }

  public List<String> getEvents() {
    return List.copyOf(events);
  }

  public int getSessionsCreated() {
    return sessionsCreated.get();
  }

  public int getSessionsDestroyed() {
    return sessionsDestroyed.get();
  }

  public int getActiveSessions() {
    return sessionsCreated.get() - sessionsDestroyed.get();
  }

  public long getRequestsCompleted() {
    return requestsCompleted.get();
  }
}
