package com.javacodegeeks.examples.config;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;
import org.springframework.util.unit.DataSize;

import java.io.IOException;
import java.util.Properties;

/**
 * Servlet 注册、Spring 异常处理和上传页面共用的上传配置。
 * Shared by Servlet registration, Spring exception handling and the upload page.
 */
public final class UploadSettings {

  private final long maxFileSizeBytes;
  private final long maxRequestSizeBytes;
  private final int fileSizeThresholdBytes;

  UploadSettings(Properties properties) {
    maxFileSizeBytes = size(properties, "upload.max-file-size");
    maxRequestSizeBytes = size(properties, "upload.max-request-size");
    // Servlet API 的落盘阈值使用 int；超出范围时拒绝配置，避免截断。
    // The Servlet API uses an int threshold; reject overflow instead of truncating it.
    fileSizeThresholdBytes = Math.toIntExact(size(properties, "upload.file-size-threshold"));
    if (maxFileSizeBytes <= 0 || maxRequestSizeBytes < maxFileSizeBytes || fileSizeThresholdBytes < 0) {
      throw new IllegalArgumentException("Upload limits must be positive, request >= file, threshold >= 0");
    }
  }

  public static UploadSettings load() {
    // 普通 Spring MVC 显式读取配置，不依赖 Spring Boot 自动绑定。
    // Plain Spring MVC loads these settings explicitly, without Spring Boot binding.
    try {
      return new UploadSettings(PropertiesLoaderUtils.loadProperties(new ClassPathResource("application.properties")));
    } catch (IOException ex) {
      throw new IllegalStateException("Cannot load upload settings", ex);
    }
  }

  private static long size(Properties properties, String name) {
    String value = properties.getProperty(name);
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException("Missing upload setting: " + name);
    }
    return DataSize.parse(value.trim()).toBytes();
  }

  public long getMaxFileSizeBytes() {
    return maxFileSizeBytes;
  }

  public long getMaxRequestSizeBytes() {
    return maxRequestSizeBytes;
  }

  public int getFileSizeThresholdBytes() {
    return fileSizeThresholdBytes;
  }

  public String getMaxFileSizeDisplay() {
    return display(maxFileSizeBytes);
  }

  public String getMaxRequestSizeDisplay() {
    return display(maxRequestSizeBytes);
  }

  private static String display(long bytes) {
    // 与 DataSize 保持一致，KB 和 MB 均按 1024 进制换算。
    // Match DataSize by using 1024-based KB and MB units.
    if (bytes % (1024 * 1024) == 0) {
      return bytes / (1024 * 1024) + " MB";
    }
    if (bytes % 1024 == 0) {
      return bytes / 1024 + " KB";
    }
    return bytes + " B";
  }
}
