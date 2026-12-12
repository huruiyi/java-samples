package com.javacodegeeks.examples.config;

import org.junit.jupiter.api.Test;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class UploadSettingsTest {

  @Test
  void readsSizesAndAllowsDiskSpoolingFromTheFirstByte() {
    UploadSettings settings = new UploadSettings(properties("2MB", "3MB", "0B"));
    assertEquals(2 * 1024 * 1024, settings.getMaxFileSizeBytes());
    assertEquals(3 * 1024 * 1024, settings.getMaxRequestSizeBytes());
    assertEquals(0, settings.getFileSizeThresholdBytes());
    assertEquals("2 MB", settings.getMaxFileSizeDisplay());
  }

  @Test
  void rejectsRequestLimitSmallerThanFileLimit() {
    assertThrows(IllegalArgumentException.class,
        () -> new UploadSettings(properties("2MB", "1MB", "1KB")));
  }

  @Test
  void rejectsUnlimitedOrInvalidLimits() {
    assertThrows(IllegalArgumentException.class,
        () -> new UploadSettings(properties("-1B", "3MB", "1KB")));
    assertThrows(IllegalArgumentException.class,
        () -> new UploadSettings(properties("1MB", "3MB", "-1B")));
    assertThrows(ArithmeticException.class,
        () -> new UploadSettings(properties("1MB", "3MB", "3GB")));
    assertThrows(IllegalArgumentException.class, () -> new UploadSettings(new Properties()));
  }

  private Properties properties(String file, String request, String threshold) {
    Properties result = new Properties();
    result.setProperty("upload.max-file-size", file);
    result.setProperty("upload.max-request-size", request);
    result.setProperty("upload.file-size-threshold", threshold);
    return result;
  }
}
