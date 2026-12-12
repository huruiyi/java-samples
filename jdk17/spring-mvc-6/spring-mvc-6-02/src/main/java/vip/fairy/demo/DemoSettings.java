package vip.fairy.demo;

/**
 * 教学示例的集中配置；请求上限预留 multipart 包装开销。
 * Central settings for this tutorial; allow for multipart overhead in the request limit.
 */
public final class DemoSettings {
  public static final String STATE_ATTRIBUTE = "demo.state";
  public static final String UPLOAD_DIRECTORY_ATTRIBUTE = "demo.uploadDirectory";
  public static final String REQUEST_ID_ATTRIBUTE = "demo.requestId";
  public static final String ACCESS_TOKEN = "demo-token";
  public static final int SESSION_TIMEOUT_MINUTES = 30;
  public static final long MAX_FILE_BYTES = 5L * 1024 * 1024;
  public static final long MAX_REQUEST_BYTES = 8L * 1024 * 1024;
  public static final int FILE_THRESHOLD_BYTES = 256 * 1024;

  private DemoSettings() {
  }
}
