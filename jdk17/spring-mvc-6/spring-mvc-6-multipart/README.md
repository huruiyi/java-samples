# Spring MVC 6 文件上传配置说明

本项目使用 Java 17、Spring MVC 6.2.10、外置 Tomcat 10.1 和 JSP，不依赖 Spring Boot 自动配置。
默认入口为 <http://localhost:8080/>，文件提交地址为 `POST /upload`，`GET /upload` 重定向到首页。

## 1. 配置入口

上传限制统一维护在 [application.properties](src/main/resources/application.properties)：

```properties
file.directory=WEB-INF/resources/files/
upload.max-file-size=100MB
upload.max-request-size=200MB
upload.file-size-threshold=1MB
```

| 配置 | 默认值 | 作用 |
| --- | --- | --- |
| `upload.max-file-size` | 100 MB | 一个文件允许的最大字节数 |
| `upload.max-request-size` | 200 MB | 整次 multipart 请求的最大字节数，包含所有文件、普通字段、分隔符和头信息 |
| `upload.file-size-threshold` | 1 MB | 超过该值转存 Servlet 临时目录；这是内存转磁盘阈值，不是上传上限 |
| `file.directory` | `WEB-INF/resources/files/` | 相对于展开后的 Web 应用根目录的文件保存位置 |

这里的 `1MB = 1024 × 1024` 字节；大小也可以使用 `B`、`KB`、`GB` 等整数单位。
限制必须满足：单文件大小大于 0、请求大小不小于单文件大小、临时文件阈值在 `0` 到 `Integer.MAX_VALUE` 字节之间。
实际使用时应给请求上限预留 multipart 包装开销，不能只计算文件字节数。

[UploadSettings](src/main/java/com/javacodegeeks/examples/config/UploadSettings.java) 显式读取这些属性：

- Servlet 初始化时用它注册容器限制。
- Spring 用它生成异常提示和页面模型 `uploadLimits`。
- JSP 输出文件大小和 `data-max-file-size`；JavaScript 从页面读取校验值，不再写死 100 MB。

修改属性后需要重新构建并重启部署；不支持运行中热更新。
旧的 `spring.servlet.multipart.*` 是 Spring Boot 自动配置属性，已从本项目移除。
仅使用 `@PropertySource` 加载它们，不会自动注册 Servlet 上传限制。

## 2. Spring 与 Tomcat 分别做什么

请求入口顺序是先 Tomcat，再 Spring。上传文件的解析和大小检查，则是在 Spring 调用 Tomcat 的 Servlet Part API 时触发。
浏览器会先做文件大小提示，但前端校验可以被绕过，服务端仍需执行限制。

### 正常上传流程

```text
Tomcat 接收 HTTP 请求
    ↓
进入 Spring 的 DispatcherServlet
    ↓
Spring 的 multipartResolver 识别 multipart 上传请求
    ↓
Spring 调用 request.getParts()
    ↓
Tomcat 按 MultipartConfigElement 解析文件，检查单文件和整次请求大小
    ↓
Spring 将文件绑定为 MultipartFile
    ↓
执行 Controller，保存文件并返回成功页面
```

### 上传大小超限流程

```text
Tomcat 解析时检测到文件或请求大小超限，抛出解析异常
    ↓
Spring 将识别到的超限错误转换为 MaxUploadSizeExceededException
    ↓
MultipartExceptionHandler 中的 @ExceptionHandler 处理异常
    ↓
返回 HTTP 413 和 JSP 错误页面
```

当前配置在调用 Controller 前解析上传内容，因此解析超限时，Controller 中保存文件的方法不会执行。

### 在进入 Spring 前被拒绝

如果请求在进入 Spring 之前就被 Tomcat Connector、Servlet Filter 或反向代理拒绝，
`@ControllerAdvice` 不能保证接到异常，也不能保证返回本项目的 JSP。
这类错误需要在对应的容器、Filter 或代理层配置错误响应。

### Servlet / Tomcat：执行上传大小限制

[AppInitializer](src/main/java/com/javacodegeeks/examples/config/AppInitializer.java) 调用：

```java
registration.setMultipartConfig(new MultipartConfigElement(
    tempDirectory,
    settings.getMaxFileSizeBytes(),
    settings.getMaxRequestSizeBytes(),
    settings.getFileSizeThresholdBytes()));
```

这些配置附着在 `DispatcherServlet` 上，真正检查文件和请求大小的是 Tomcat 的 multipart 解析器。
临时文件目录来自 JVM 的 `java.io.tmpdir`，应存在、可写，并有足够磁盘空间。

### Spring MVC：接入解析、转换异常、返回提示

[AppConfig](src/main/java/com/javacodegeeks/examples/config/AppConfig.java) 显式注册名为 `multipartResolver` 的
`StandardServletMultipartResolver`，使用严格的 `multipart/form-data` 模式，并在调用 Controller 之前解析。
这个解析器使用 Servlet 容器提供的解析能力，没有独立的 `maxUploadSize` 限制。
因此，当前实现不是两套独立的文件大小检查，而是容器执行限制、Spring 处理结果。

[MultipartExceptionHandler](src/main/java/com/javacodegeeks/examples/exception/MultipartExceptionHandler.java)
统一返回 `ModelAndView("error")`，由 `error.jsp` 使用 `c:out` 显示提示：

| 情况 | HTTP 状态 | 处理方式 |
| --- | --- | --- |
| `MaxUploadSizeExceededException` | 413 | 提示单文件和整次请求上限 |
| 其他 `MultipartException`、缺少文件字段 | 400 | 提示重新选择文件并用上传表单提交 |
| 空文件或无效文件名 | 400 | 提示重新选择文件 |
| 其他 `ServletException` 或文件保存 `IOException` | 500 | 显示通用失败提示，在服务端记录详细异常 |

原异常处理代码中，捕获 `MaxUploadSizeExceededException` 的思路是有效的。
普通 `@ControllerAdvice` 返回 `String` 时，默认会把字符串当成视图名，不会自动当成响应正文。
因此错误处理应返回明确的视图和模型，或使用 `@ResponseBody` 返回正文。
也不能把所有 `ServletException` 都标记为 413，或只依赖英文异常消息片段判断超限。

## 3. Tomcat Connector 配置

仓库提供本地开发配置 [config/tomcat/server.xml](config/tomcat/server.xml)：

`pom.xml` 的 `maven-resources-plugin` 已绑定 `process-resources` 阶段，自动复制：

```text
config/tomcat/server.xml → target/tomcat/conf/server.xml
config/tomcat/web.xml → target/tomcat/conf/web.xml
config/tomcat/catalina.properties → target/tomcat/conf/catalina.properties
config/tomcat/logging.properties → target/tomcat/conf/logging.properties
config/tomcat/Catalina/localhost/ROOT.xml → target/tomcat/conf/Catalina/localhost/ROOT.xml
```

执行 `mvn process-resources`、`mvn compile`、`mvn test` 或 `mvn package` 都会触发同步。
构建时覆盖目标同名文件，后续修改应写在 `config/tomcat` 下的模板中。
除 `ROOT.xml` 之外的模板原样复制，关闭 Maven 资源过滤，保留 Tomcat 自身的属性占位符；
`ROOT.xml` 单独开启过滤，将 `${project.build.directory}/${project.build.finalName}` 替换为当前构建的展开目录。
配置复制完成后，需重启 Tomcat 才会生效。

`web.xml` 提供本地实例所需的默认 Servlet 和 JSP Servlet 映射；只复制 `server.xml` 无法恢复 JSP 解析配置。
`catalina.properties` 配置 Tomcat 公共类加载路径，`logging.properties` 配置容器控制台日志。
这些是本示例使用的最小本地配置，已有生产实例应保留并维护自己的完整配置。

```xml
<Connector port="8080" address="127.0.0.1" protocol="HTTP/1.1"
           connectionTimeout="20000" maxSwallowSize="-1"
           maxPostSize="2097152" maxParameterCount="1000" />
```

| 参数 | 含义 |
| --- | --- |
| `maxSwallowSize=-1` | 上传被中止后，允许读取并丢弃剩余请求体，帮助客户端收到错误响应；不限制这部分丢弃数据的大小，但不改变允许上传的文件大小 |
| `maxPostSize=2097152` | Tomcat 转换表单参数时的 2 MiB 限制；对于 multipart，针对生成普通参数的数据，不代表文件只能上传 2 MiB |
| `maxParameterCount=1000` | 请求参数数量限制，与文件字节大小是不同维度 |

`maxSwallowSize` 设置在实际处理请求的 HTTP Connector 上。
不再通过反射访问 `ServletContext` 内部字段来修改它。
本项目为了让超限提示可见，开发配置使用 `-1`；公网部署应结合流量和资源预算评估允许丢弃的上限。

在已有 Tomcat 上部署时，把上述 Connector 参数合并到实际的 `$CATALINA_BASE/conf/server.xml`，重启 Tomcat。
不要用示例整体覆盖已有生产配置；示例只监听 `127.0.0.1:8080`，适用于本地开发。
若从 IDE 启动，以 IDE 实际使用的 `CATALINA_BASE` 为准，而不是只修改 Tomcat 安装目录。

## 4. 构建与部署

在模块目录执行：

```powershell
mvn package
```

构建会运行测试并生成 `target/ROOT.war`。
将 WAR 部署到外置 Tomcat 的 `webapps`，以根上下文访问 <http://localhost:8080/>。
如果已有其他根应用，需要选择其他空闲端口或独立的 `CATALINA_BASE`。

当前本地实例使用 `target/tomcat` 作为 `CATALINA_BASE`，
其 `conf/Catalina/localhost/ROOT.xml` 由 Maven 自动生成，指向本模块的 `target/ROOT` 展开目录；
Connector 配置也由 Maven 自动从仓库模板同步到该实例的 `conf/server.xml`。
`target` 下的运行配置和构建产物不纳入版本控制。
执行 `mvn clean` 后重新构建会自动恢复上述配置和部署描述。
首次启动或清理后启动前，需确保本地实例的运行目录存在：

```powershell
New-Item -ItemType Directory -Force -Path target/tomcat/logs,target/tomcat/temp,target/tomcat/work,target/tomcat/webapps
```

示例将上传文件保存到展开目录，同名文件会覆盖；清理构建目录或重新部署可能丢失文件。
需要持久保存时，应另行配置应用目录以外的存储和下载入口。

## 5. 如何验证

自动化测试：

```powershell
mvn test
```

测试覆盖配置解析和非法配置拒绝，以及 413、400、500 的异常处理路由。
MockMvc 不执行真实 Tomcat 的 multipart 大小限制，因此容器限制还需通过真实 HTTP 验证。

正常上传：

```powershell
curl.exe -i -F "file=@C:/temp/example.txt" http://localhost:8080/upload
```

绕过前端校验，验证单文件超限：

```powershell
# 创建 101 MiB 测试文件，不必先在内存中分配整块数据。
$testFile = 'C:/temp/too-large.bin'
$stream = [System.IO.File]::Create($testFile)
try { $stream.SetLength(101 * 1024 * 1024) } finally { $stream.Dispose() }
curl.exe -i -F "file=@$testFile" http://localhost:8080/upload
```

预期 HTTP 413，响应页面提示单文件最大 100 MB、整次请求最大 200 MB，而非下载成功或连接被重置。

验证整次请求上限时，可提交两个各 100 MiB 的文件到同一请求（如 `file` 和 `extra` 字段）。
文件之和已经达到 200 MiB，再加 multipart 包装后超过请求上限，应在 Controller 执行前返回 413。
这是用于验证容器的测试方式，页面本身仍只支持一次上传一个文件。

缺失文件、空文件和破损的 multipart 请求应返回 400；其他服务端故障应返回 500，而非统一返回 413。

本次在 Tomcat 10.1.54 上的实测结果：

| 请求 | 实测结果 |
| --- | --- |
| 普通小文件 | 200，上传成功 |
| 恰好 100 MiB 的单文件 | 200，上传成功 |
| 101 MiB 的单文件 | 413，显示大小限制 |
| 两个各 100 MiB 的文件，含包装后总请求超过 200 MiB | 413，显示大小限制 |
| 空文件、缺少文件字段、损坏的 multipart | 均为 400，显示错误页面 |

6 个自动化测试全部通过，其中普通 Servlet/IO 故障的 500 状态由 MockMvc 验证。
容器超限测试的 curl 均正常收到响应，没有连接重置；被拒绝的文件没有进入最终保存目录，测试用大文件已清理。

## 6. 日志中文编码

[log4j.properties](src/main/resources/log4j.properties) 为控制台和两个文件 Appender 显式指定 UTF-8：

```properties
log4j.appender.console.Encoding=UTF-8
log4j.appender.file.Encoding=UTF-8
log4j.appender.E.Encoding=UTF-8
```

这样日志输出不再依赖 Windows / JVM 的默认字符集。
Tomcat 自身的 JUL 控制台日志也通过 `config/tomcat/logging.properties` 指定 UTF-8。
日志查看工具、IDE 控制台和终端应使用 UTF-8 解码；手动启动时也可添加 JVM 参数 `-Dfile.encoding=UTF-8`。

修改配置后重新打包并重启 Tomcat，才会应用到运行中的日志 Appender。
旧日志的字节不会随配置修改而改变；切换编码前应保留旧文件备份，让新文件从 UTF-8 开始写入，避免混合编码。
旧文件需按原编码（例如 GBK）读取，已被替换成问号的字符无法仅靠切换编码恢复。

## 7. 参考资料

- [Spring StandardServletMultipartResolver](https://docs.spring.io/spring-framework/docs/6.2.10/javadoc-api/org/springframework/web/multipart/support/StandardServletMultipartResolver.html)
- [Tomcat 10.1 HTTP Connector](https://tomcat.apache.org/tomcat-10.1-doc/config/http.html)

实现与说明同时参照当前依赖的 Spring 6.2.10 源码，以及本机 Tomcat 10.1.54 随附的 Connector 文档。
