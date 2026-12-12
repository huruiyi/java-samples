package com.javacodegeeks.examples.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.PropertySource;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Controller
@PropertySource("classpath:application.properties")
public class AppController {

  @Value("${file.directory}")
  private String fileDirectory;

  @ResponseBody
  @GetMapping("/hello")
  public String hello() {
    return "Hello World";
  }

  @GetMapping("/upload")
  public String redirectToHome() {
    return "redirect:/";
  }

  @RequestMapping("/error")
  public String error() {
    return "error";
  }

  @GetMapping("/")
  public String index() {
    return "upload";
  }

  @PostMapping("/upload")
  public String uploadFile(@RequestParam("file") MultipartFile file, HttpServletRequest request, Model model) throws IOException {
    // 服务端仍需检查文件与文件名，前端校验可以被绕过。
    // Validate the file and filename on the server because client-side checks can be bypassed.
    String filename = file.getOriginalFilename();
    if (file.isEmpty() || filename == null || filename.isBlank()
        || filename.contains("/") || filename.contains("\\")
        || filename.equals(".") || filename.equals("..")) {
      throw new IllegalArgumentException("Empty file or invalid filename");
    }
    String rootDirectory = request.getServletContext().getRealPath("/");
    Path directory = Paths.get(rootDirectory).resolve(fileDirectory).normalize();
    Path destination = directory.resolve(filename).normalize();
    // 最终保存路径必须位于配置的上传目录中。
    // The final destination must stay inside the configured upload directory.
    if (!destination.startsWith(directory)) {
      throw new IllegalArgumentException("Filename must stay in the upload directory");
    }
    Files.createDirectories(directory);
    file.transferTo(destination.toFile());
    model.addAttribute("filename", filename);
    String uriString = UriComponentsBuilder
        .fromPath(request.getContextPath())
        .path("/resources/files/").pathSegment(filename)
        .build().encode().toUriString();
    model.addAttribute("fileUrl", uriString);
    return "success";
  }

}
