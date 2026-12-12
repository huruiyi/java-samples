# spring-mvc-6-02：WebApplicationInitializer 完整演示

**SPRING MVC 6 · WEB APPLICATION INITIALIZER**

**启动时装配，运行时验证。**

七类 Servlet 初始化能力，每个入口都对应真实注册的组件。查看响应中的请求 ID、容器信息和生命周期事件。

基于 Java 17、Spring MVC 6.2.10、Jakarta Servlet 6.0 和外置 Tomcat 10.1。
默认演示页：<http://localhost:8081/>。本模块使用独立实例，HTTP 端口为 `8081`，本地关闭端口为 `18006`。

## 1. 启动、验证和停止

在当前模块目录运行（Windows PowerShell，需安装 Maven 和 curl）：

```powershell
# 构建、运行测试、复制 Tomcat 配置并在后台启动。
# Build, test, copy Tomcat configuration, and start in the background.
.\scripts\start.ps1

# 对运行中的真实 Tomcat 执行 HTTP 验证。
# Run real HTTP checks against the running Tomcat.
.\scripts\verify.ps1

# 优雅停止，使 Listener 和 Spring Bean 收到销毁回调。
# Stop gracefully so listeners and Spring beans receive destruction callbacks.
.\scripts\stop.ps1
```

脚本默认使用本机安装路径；其他环境可指定：

```powershell
.\scripts\start.ps1 -JavaHome 'D:\Soft\Jdk\jdk-17' -TomcatHome 'D:\Soft\Apache\tomcat\apache-tomcat-10.1.54'
```

`stop.ps1` 支持相同的两个路径参数。已构建时可以给 `start.ps1` 加 `-SkipBuild`。
已有本模块实例时启动脚本返回现有地址；修改代码后应先停止，再启动。
脚本使用 HTTP 响应检查应用是否就绪，不仅检查 Java 进程是否存在。

## 2. 七类启动能力与错误页扩展

| 能力 | 运行入口 | 观察内容 | 主要实现 |
| --- | --- | --- | --- |
| 注册原生 Servlet | `GET /native/info` | Servlet 名称、映射、初始化参数、异步声明、请求 ID | `DemoInfoServlet` |
| 注册两个独立 MVC 入口 | `GET /app/demo/info`、`GET /admin/demo/info` | 子容器 ID 不同，根服务 `sharedServiceId` 相同 | `AppConfig`、`AdminConfig`、`RootConfig` |
| 启动顺序和异步支持 | `GET /app/demo/application`、`GET /native/async`、`GET /app/demo/async` | 实际 Servlet 初始化顺序、原生 AsyncContext 和 MVC Callable | `LifecycleDispatcherServlet`、`AsyncDemoServlet` |
| 注册 Filter | `POST /app/demo/echo`、`GET /app/demo/protected` | 中文编码、`X-Request-Id`、访问日志、代理鉴权 | `RequestIdFilter`、`AccessLogFilter`、`DemoSecurityFilter` |
| 注册 Listener | `GET /app/demo/application`，配合创建/销毁 Session | 根容器刷新、ServletContext 初始化、Session 创建和销毁事件 | `ContextLoaderListener`、`DemoLifecycleListener` |
| 配置文件上传 | `POST /app/demo/upload` | 5 MB 单文件、8 MB 请求、256 KB 落盘阈值；超限返回 413 | `MultipartConfigElement`、`DemoUploadExceptionHandler` |
| 配置 Session | `GET /app/demo/session`、`POST /app/demo/session/invalidate` | Cookie 名称、HttpOnly、会话超时、访问次数 | `setSessionTimeout`、`getSessionCookieConfig` |
| 设置应用级数据 | `GET /app/demo/application` | 初始化参数、共享启动时间、注册表和线程安全计数 | `setInitParameter`、`setAttribute`、`DemoState` |
| 统一错误页扩展 | `/demo/info`、`/native/error`、`/app/demo/error` | 自定义 404 / 500 页面、原始请求路径、请求 ID，保留 HTTP 状态码 | `ErrorPageServlet`、`DemoErrorServlet`、`WEB-INF/web.xml` |
| MySQL 数据库操作 | `/app/demo/contacts` | 联系人增删改查、唯一约束、事务提交与回滚 | `DatabaseConfig`、`ContactService`、`ContactRepository` |

页面整体固定为屏幕高度，不产生整页滚动。左侧用三列卡片提供按钮和表单，右侧常驻显示接口响应；卡片区和响应内容分别在内部滚动，隐藏滚动条，仍支持滚轮、触控板和触摸操作。响应内容可聚焦后使用方向键或 PageUp / PageDown 滚动。窄屏会减少卡片列数，手机上改为上下两个独立滚动区域。
首页结构、样式和脚本分别位于 [index.html](src/main/webapp/index.html)、[index.css](src/main/webapp/static/css/index.css)、[index.js](src/main/webapp/static/js/index.js)。HTML 使用相对路径引用静态资源，适配应用 context path；脚本通过 `defer` 在页面结构解析完成后执行。
401、404、413、500 分别是部分验证操作的预期结果。

## 3. onStartup 的实际执行过程

启动入口：[WebApplicationInitializerSample.java](src/main/java/vip/fairy/WebApplicationInitializerSample.java)。

### 3.1 先区分四种顺序

| 阶段 | 主要动作 | 顺序由什么决定 |
| --- | --- | --- |
| 注册 | `addListener`、`addFilter`、`addServlet` 和设置映射 | `onStartup()` 中的代码调用顺序 |
| 初始化 | Listener 回调、`Filter.init()`、`Servlet.init()` | 容器生命周期规则、Listener 注册顺序、Servlet 的 `load-on-startup` |
| 处理请求 | 匹配过滤器链、调用目标 Servlet、执行 Controller | 请求 URL、DispatcherType、Filter 映射顺序，以及过滤器是否继续调用链 |
| 销毁 | `Servlet.destroy()`、`Filter.destroy()`、Listener 销毁回调 | 容器停机流程；不能直接把所有注册顺序倒过来推断 |

本代码在注册时已经通过 `new` 创建了部分对象，但构造方法执行不代表 `init()` 已执行。
`root.register(RootConfig.class)`、`child.register(config)` 也不等于 Spring 容器已经刷新完成。

### 3.2 从构建到启动

首次启动时，`start.ps1` 执行 `mvn package`，生成 `target/ROOT` 和 `ROOT.war`，并复制 Tomcat 配置。
随后 Java 启动 Tomcat Bootstrap，Tomcat 读取 `target/tomcat/conf/server.xml`，根据 `ROOT.xml` 部署本应用。
容器通过 Servlet SPI 发现 `SpringServletContainerInitializer`，由它实例化并调用本项目的 `WebApplicationInitializer`。

```text
Tomcat 部署 Web 应用
  → SpringServletContainerInitializer 发现本接口实现类
  → 调用 onStartup(ServletContext)
      → 设置全局参数和共享属性
      → 设置 Session / Cookie
      → 注册根容器和监听器
      → 注册过滤器链
      → 注册 app、admin 两个 DispatcherServlet
      → 配置 app 的 multipart 限制
      → 注册原生、异步 Servlet
      → 注册统一错误页 Servlet 和异常演示 Servlet
  → onStartup 返回
  → 按注册顺序执行 ServletContextListener.contextInitialized
      → ContextLoaderListener 初始化根容器 demo-root
          → 创建共享服务和过滤器 Bean
          → 发布根容器 ContextRefreshedEvent
      → DemoLifecycleListener.contextInitialized
  → 初始化各容器 Filter，调用 Filter.init()
  → 按 load-on-startup 值初始化各 Servlet
      → app.init()：刷新 demo-app 子容器
      → admin.init()：刷新 demo-admin 子容器
      → nativeInfo.init()
      → nativeAsync.init()
      → errorPage.init()
  → Tomcat 开始接收请求
```

每次部署/重新部署执行一次，不是每次请求都执行。
初始化器由启动机制创建，通常不是 Spring 管理的 Bean；这里负责组件装配。
依赖 Service 的业务初始化应在相应 Spring 生命周期内执行。

### 3.3 本项目的注册先后

`onStartup()` 中依次完成：

1. 设置应用级初始化参数和共享状态。
2. 配置 Session 超时、Cookie 和会话跟踪方式。
3. 创建根容器对象，依次注册 `ContextLoaderListener`、`DemoLifecycleListener`。
4. 依次注册编码、请求 ID、访问日志、代理鉴权 Filter，并添加 URL 映射。
5. 依次注册 `app`、`admin` 两个 MVC Servlet，同时建立父子容器关系。
6. 给 `app` 注册 multipart 限制和上传目录。
7. 依次注册 `nativeInfo`、`nativeAsync` 两个原生 Servlet。
8. 注册 `errorPage` 和 `errorDemo`；错误状态码和异常到错误页的映射由 `web.xml` 声明。

Listener 在代码中先注册，不意味着后面的 Servlet 还未注册就立即执行 Listener 回调。
当前容器会先完成这一轮启动注册，再进入 Listener、Filter、Servlet 的初始化阶段。

### 3.4 Servlet 的初始化顺序

| 注册名 | URL 映射 | `load-on-startup` | 本项目中的初始化动作 |
| --- | --- | --- | --- |
| `app` | `/app/*` | 1 | 初始化 DispatcherServlet，刷新 `demo-app`，创建主站 Controller 和 MVC 执行器 |
| `admin` | `/admin/*` | 2 | 初始化 DispatcherServlet，刷新 `demo-admin`，创建管理端 Controller |
| `nativeInfo` | `/native/info` | 3 | 执行原生 Servlet 的 `init()`，记录事件 |
| `nativeAsync` | `/native/async` | 4 | 执行异步 Servlet 的 `init()`，记录事件 |
| `errorPage` | `/errors/page` | 5 | 初始化统一错误页 Servlet，记录事件 |

非负值表示应用启动时初始化，数值越小越早；未设置或负数通常在首次需要时初始化。
同值 Servlet 之间不保证固定顺序。全局 `web.xml` 还注册了 `default`、`jsp` Servlet，它们也参与容器调度；上表只列本项目手动注册且启动时初始化的五个 Servlet。另一个 `errorDemo` 未设置 `load-on-startup`，在首次访问 `/native/error` 时初始化。
`setLoadOnStartup` 不控制请求匹配优先级。Servlet 注册名 `app` 与 URL 映射 `/app/*` 是两个不同概念。

### 3.5 如何观察顺序

访问 `/app/demo/application` 的 `state.events`，可以看到当前实例记录的阶段：

```text
WebApplicationInitializer.onStartup
WebApplicationInitializer.onStartup returned
ContextLoaderListener: root refreshed
ServletContextListener.contextInitialized
Servlet.init: app
Servlet.init: admin
Servlet.init: nativeInfo
Servlet.init: nativeAsync
```

`onStartup returned` 是方法末尾的注册完成标记。`LifecycleDispatcherServlet` 在 MVC 初始化过程中记录自己的 `Servlet.init` 阶段。
目前没有单独记录每个 Filter 的 `init()` 日志，因此不能根据 `state.events` 中缺少 Filter 事件推断 Filter 未初始化。

## 4. 根容器与两个 MVC 子容器

```text
根容器 demo-root（ContextLoaderListener 管理）
  ├─ SharedGreetingService：两个子容器共享的同一个实例
  ├─ DemoState：应用状态
  ├─ demoSecurityFilter：由 DelegatingFilterProxy 调用的 Bean
  ├─ 子容器 demo-app → /app/* → HelloController、DemoController
  └─ 子容器 demo-admin → /admin/* → AdminController
```

两个子容器都可以访问父容器服务，但不会自动共享彼此的 Controller。
主站只扫描 `vip.fairy.controller`，管理端只扫描 `vip.fairy.admin`，根容器不做全包 Controller 扫描。

```powershell
curl.exe http://localhost:8081/app/demo/info
curl.exe http://localhost:8081/admin/demo/info
curl.exe -i http://localhost:8081/admin/hello
```

前两项的 `sharedServiceId` 应一致，`contextId` 应不同。第三项应为 404，证明 HelloController 没有泄漏到管理端。

## 5. Servlet、初始化参数与异步

### 5.1 每次请求只按映射选择目标 Servlet

初始化过多个 Servlet，不代表每个请求都依次经过它们。
本应用部署在根上下文，Tomcat 根据路径选择对应的 Servlet：

| 请求 | 目标 Servlet | 后续处理 |
| --- | --- | --- |
| `/`、`/index.html` | `default` | 返回演示静态页面 |
| `/app/demo/info`、`/app/person_json` | `app` | 主站 DispatcherServlet 查找 Controller |
| `/admin/demo/info` | `admin` | 管理端 DispatcherServlet 查找 Controller |
| `/native/info` | `nativeInfo` | 直接进入原生 Servlet 的 `doGet()` |
| `/native/async` | `nativeAsync` | 直接进入异步 Servlet 的 `doGet()` |

Servlet 映射通常按精确匹配、最长路径前缀匹配、扩展名匹配、默认映射的优先级选择。
例如 `/native/info` 是精确匹配，`/app/*` 是路径前缀匹配，默认 `/` 不会抢走已匹配到其他 Servlet 的请求。
请求 `/admin/hello` 会进入 `admin`，但该 MVC 容器没有 HelloController，因此返回 404，不会继续尝试 `app`。

MVC 请求在对应 DispatcherServlet 内部继续执行 multipart 解析（适用时）、HandlerMapping 查找、HandlerAdapter 调用 Controller，以及消息转换或视图渲染。

### 5.2 初始化参数

`/native/info` 由手动 `addServlet` 注册的原生 Servlet 直接处理。
它的 `message` 来自 `registration.setInitParameter`，不是 Spring Bean 的属性注入。
`/app/demo/application` 中的 `contextParameters` 来自 `servletContext.setInitParameter`，是应用级参数。

### 5.3 异步请求的执行顺序

异步示例：

```powershell
curl.exe http://localhost:8081/native/async
curl.exe http://localhost:8081/app/demo/async
```

- 原生 Servlet：`request.startAsync()` → `AsyncContext.start(...)` → `complete()`。
- Spring MVC：Controller 返回 `Callable`，由 Spring 管理的 `demo-mvc-async-*` 线程池执行。
- Servlet 和经过的所有 Filter 都必须声明 `setAsyncSupported(true)`。
- 声明支持异步只是允许使用异步 API，不会自动把所有业务处理变为异步。
- 容器线程会复用，不能仅凭两次线程名是否不同判断异步是否生效。

原生异步 Servlet 调用 `AsyncContext.start(...)` 执行任务，再调用 `complete()`；这个示例没有调用 `dispatch()`，所以启动异步任务本身不会重新匹配整条 Filter 链。
MVC 的 Callable 结果会触发 Spring 的异步再派发（`DispatcherType.ASYNC`），完成消息转换和响应。
本项目的 Filter 映射包含 `REQUEST` 和 `ASYNC`，但 `RequestIdFilter`、`AccessLogFilter` 继承的 `OncePerRequestFilter` 默认跳过异步再派发的 `doFilterInternal()`。
因此请求 ID 不会在第二次派发中重建，访问日志通过 `AsyncListener.onComplete()` 记录最终完成耗时。

原有 `enableLoggingRequestDetails=true` 与 `dispatchTraceRequest=true` 仍保留在主站 Servlet 初始化参数中。
`dispatchTraceRequest` 处理 HTTP TRACE 分发，与日志 TRACE 等级无关；Tomcat Connector 是否允许 TRACE 是另一项配置。

## 6. Filter：编码、请求 ID、访问日志、安全代理

### 6.1 注册、初始化与匹配顺序

本项目连续调用 `addFilter(...)`，在每次调用中通过下列 API 添加 URL 映射：

```java
registration.addMappingForUrlPatterns(
    EnumSet.of(DispatcherType.REQUEST, DispatcherType.ASYNC), true, patterns);
```

请求执行顺序由 Filter 的映射及匹配条件决定，不是仅由过滤器对象的创建顺序决定。
这里 `isMatchAfter=true` 表示放在已有声明式 Filter 映射之后；`false` 表示放在已有声明式映射之前。
本项目使用同一种 URL 映射方式并按调用顺序添加，因此四个业务 Filter 的相对链顺序如下。
Tomcat 可能另有容器注册的 Filter，例如 WebSocket Filter；以下只列本项目手动注册的部分。

`Filter.init()` 在监听器初始化完成之后、启动加载的 Servlet 初始化之前执行。
不同 Filter 的 `init()` 先后不要当成业务依赖顺序，也不能用它推断请求链的先后；`@Order` 并不自动重排这里手工注册的映射。

### 6.2 同步请求：进入顺序与返回顺序

以带有效演示令牌的 `/app/demo/protected` 为例：

```text
CharacterEncodingFilter：设置 UTF-8
  → RequestIdFilter：生成 ID，设置响应头和 MDC
    → AccessLogFilter：记录开始时间
      → DelegatingFilterProxy → 根容器中的 DemoSecurityFilter：检查令牌
        → app DispatcherServlet → DemoController
      ← DemoSecurityFilter / DelegatingFilterProxy 返回
    ← AccessLogFilter：记录同步请求状态和耗时
  ← RequestIdFilter：清理 MDC
← CharacterEncodingFilter 返回
```

这是 `chain.doFilter(...)` 形成的嵌套调用：进入时按链顺序，后置代码在下游返回后逐层执行。
不是响应回来后重新调用一遍 Filter；`finally` 中的清理逻辑也可能在异常向外传播时执行。

### 6.3 不同请求并不经过相同的业务链

| 请求情况 | 本项目业务 Filter 链及结果 |
| --- | --- |
| 普通页面、主站 API、原生 Servlet | 编码 → 请求 ID → 访问日志 → 目标 Servlet |
| 两个受保护接口 | 编码 → 请求 ID → 访问日志 → 代理鉴权 → 目标 Servlet |
| 受保护接口缺少有效令牌 | 鉴权 Filter 写入 401 后返回，不调用后续 `chain.doFilter()`；Controller 不执行，上游日志和 MDC 清理仍执行 |
| 异步请求 | 初始请求按匹配链进入；最终访问日志在完成回调中记录，不能把初始过滤器栈返回当成整个响应已经完成 |

### 6.4 各 Filter 的职责

- 编码过滤器：强制请求和响应使用 UTF-8。
- 请求 ID：放入请求属性、响应头 `X-Request-Id` 和当前线程 MDC；过滤器结束时清理 MDC。
- 访问日志：记录请求 ID、方法、路径、HTTP 状态、耗时；异步请求在完成回调中计时。
- 代理过滤器：`DelegatingFilterProxy("demoSecurityFilter")` 查找根容器中的同名 Bean 并委托调用。

```powershell
# 没有演示令牌时返回 401。
# Return 401 without the demo token.
curl.exe -i http://localhost:8081/app/demo/protected

# 携带演示令牌后返回 200。
# Return 200 with the demo token.
curl.exe -i -H 'X-Demo-Token: demo-token' http://localhost:8081/app/demo/protected
```

管理端 `/admin/demo/protected` 使用同一个代理过滤器。
这是自定义固定令牌的教学示例，不是完整 Spring Security 或生产认证方案。
MDC 属于线程级数据，不能假定会自动传入所有异步线程；示例同时通过请求属性携带请求 ID。
`DelegatingFilterProxy` 自身由 Servlet 容器调用，目标 `demoSecurityFilter` Bean 由根容器管理。
默认 `targetFilterLifecycle=false`，代理不会把目标 Bean 的 `Filter.init()` / `destroy()` 生命周期再托管给 Servlet 容器；请求的 `doFilter()` 仍会被代理调用。

## 7. Listener、Session 和 Cookie

### 7.1 不同 Listener 监听不同事件

| 监听机制 | 本项目注册位置 | 回调时机 |
| --- | --- | --- |
| `ContextLoaderListener` | `servletContext.addListener(...)`，先注册 | 应用初始化时刷新根容器，应用销毁时关闭根容器 |
| `DemoLifecycleListener` 的 `ServletContextListener` 能力 | `servletContext.addListener(...)`，后注册 | 应用上下文初始化、销毁时各回调一次 |
| 根容器的 Spring ApplicationListener | `root.addApplicationListener(...)` | 根容器刷新/关闭时处理 `ContextRefreshedEvent`、`ContextClosedEvent` |
| `DemoLifecycleListener` 的 `HttpSessionListener` 能力 | 同一个 Listener 对象 | 某个 Session 创建、销毁时回调，不是每次 HTTP 请求都回调 |
| 请求级 `AsyncListener` | `AccessLogFilter` 在异步请求中注册 | 异步请求完成、超时、出错等事件 |

Spring 的容器事件与 ServletContext 事件不是同一件事。
本例 `ContextLoaderListener` 先执行并在内部刷新根容器，因此 `root refreshed` 日志出现在 `DemoLifecycleListener.contextInitialized` 之前。
`ServletContextListener.contextInitialized` 按注册顺序执行，`contextDestroyed` 按相反顺序执行。
所有 ServletContext 初始化回调发生在 Filter 和 Servlet 初始化之前；销毁回调发生在 Servlet、Filter 销毁之后。

### 7.2 Session 创建、复用和销毁

```powershell
curl.exe -i -c target/demo-cookies.txt -b target/demo-cookies.txt http://localhost:8081/app/demo/session
curl.exe -i -c target/demo-cookies.txt -b target/demo-cookies.txt http://localhost:8081/app/demo/session
curl.exe -i -X POST -b target/demo-cookies.txt http://localhost:8081/app/demo/session/invalidate
curl.exe http://localhost:8081/app/demo/application
```

- Cookie 名称为 `DEMOSESSION`，设置 `HttpOnly=true`，仅使用 Cookie 跟踪会话。
- 超时为 30 分钟；响应的 `maxInactiveIntervalSeconds` 单位是秒，值为 1800。
- 同一 Cookie 连续请求会复用 Session，`visits` 增加。
- `invalidate()` 触发 `HttpSessionListener.sessionDestroyed`；创建时触发 `sessionCreated`。
- `state` 中的会话计数统计监听器回调，不等于真实在线人数。
- 最近 100 条事件保存在内存中，并输出到日志；优雅停机时还能在日志看到上下文销毁和根容器关闭事件。

### 7.3 本项目的优雅停机顺序

`stop.ps1` 通过本地关闭端口通知 Tomcat，容器停止本应用时的大致阶段为：

```text
Tomcat 停止本应用的请求处理
  → 销毁各 Servlet
      → app / admin 关闭自己的 MVC 子容器
      → Spring 销毁子容器 Bean，包括 MVC 异步执行器
  → 销毁容器 Filter
  → 处理容器会话管理等收尾工作
  → 反向通知 ServletContextListener.contextDestroyed
      → DemoLifecycleListener.contextDestroyed
      → ContextLoaderListener.contextDestroyed
          → 关闭根容器，发布 ContextClosedEvent
```

`load-on-startup` 不规定不同 Servlet 的销毁顺序，Filter 销毁也不应按请求链的反向顺序来假定。
可以依赖的是此处的生命周期阶段和 ServletContextListener 的反向销毁规则。
强制结束 Java 进程不能保证这些回调会执行，所以演示停机时使用 `stop.ps1`。

本次真实运行已观察到下面两条日志，验证了两个 ServletContextListener 的反向销毁顺序：

```text
ServletContextListener.contextDestroyed / 应用上下文销毁
ContextLoaderListener: root closed / 根容器关闭
```

可在 `target/verification/graceful-shutdown.log` 查看已保存的验证记录。

## 8. 文件上传的三个配置值

集中定义在 [DemoSettings.java](src/main/java/vip/fairy/demo/DemoSettings.java)：

| 配置 | 值 | 说明 |
| --- | --- | --- |
| 单文件上限 | 5 MB | 每个文件分别检查 |
| 整次请求上限 | 8 MB | 包含全部文件、字段、头信息和分隔符 |
| 落盘阈值 | 256 KB | 超过后写入 Servlet 临时目录，不是允许上传的上限 |

此处大小按 1024 进制计算。Controller 接收必选的 `file` 和可选的 `extra`，可在页面选择额外文件观察总请求限制。
保存目录来自 `ServletContext.TEMPDIR` 下的专用目录，保存时使用随机名称；原始文件名仅作为响应信息。
文件仅供本地演示，清理运行目录可能丢失，实际位置在响应的 `storageDirectory` 中。

```powershell
curl.exe -i -F 'file=@C:/temp/example.txt' http://localhost:8081/app/demo/upload
```

Tomcat 按 `MultipartConfigElement` 限制解析，Spring `StandardServletMultipartResolver` 转换结果并绑定 `MultipartFile`。
识别到的超限错误返回 413，空文件或无效 multipart 返回 400。
在进入 Spring 前被代理或容器拒绝的请求，不能保证由 Spring 的异常处理器接管。
MockMvc 不执行真实 Tomcat 的 multipart 限制，因此验证脚本还测试了 5 MiB 成功、6 MiB 返回 413、两个 4 MiB 文件加包装后超过请求上限返回 413。

## 9. 全局数据与应用状态

`/app/demo/application` 返回：

- `contextParameters`：应用级初始化参数。
- `sharedStartedAt`：通过 ServletContext 共享的启动时间。
- `servlets` / `filters`：容器实际注册的名称、类型和映射。
- `state.events`：生命周期事件。
- `state.requestsCompleted`：访问日志过滤器记录的完成请求数。
- `state.sessionsCreated` / `sessionsDestroyed` / `activeSessions`：会话回调计数。

共享数据使用并发队列和原子计数器；`ServletContext` 中共享可变对象时，仍需自行保证对象的线程安全。

## 10. 统一错误页：onStartup 注册与容器错误映射

截图中的 `/demo/info` 没有 Servlet 或 Controller 匹配，正确的主站接口路径是 `/app/demo/info`。
现在访问不存在的地址会返回自定义 404 页面；`sendError(500)` 和未处理异常会显示统一 500 页面。

这里分成两处配置，二者共同生效：

- [WebApplicationInitializerSample.java](src/main/java/vip/fairy/WebApplicationInitializerSample.java) 的 `onStartup()` 注册 `ErrorPageServlet`，将 `/errors/page` 映射给它，并设置 `load-on-startup=5`。
- [WEB-INF/web.xml](src/main/webapp/WEB-INF/web.xml) 将 `404`、`500`、`java.lang.Throwable` 映射到 `/errors/page`。标准 `ServletContext` 没有 `addErrorPage()`，仅调用 `addServlet()` / `addMapping()` 不会建立错误码映射。

这是标准 Servlet 的配置方式，不依赖 Tomcat 私有 API，也不需要额外引入 Spring Boot。
`web.xml` 仅补充错误映射，原有 Servlet、Filter、Listener 继续由 `onStartup()` 注册。
依据：[Servlet 6.0 规范 §10.9](https://jakarta.ee/specifications/servlet/6.0/jakarta-servlet-spec-6.0#_error_handling_2)。

```text
浏览器请求不存在的地址，或 Servlet / Controller 抛出未处理异常
  → 正常 REQUEST 过滤器链
  → sendError(404/500)，或异常向外传播给 Tomcat
  → Tomcat 匹配 web.xml 的 error-page
  → DispatcherType.ERROR 分派到 /errors/page（不是 302 重定向）
  → onStartup 注册的 ErrorPageServlet 渲染页面
  → 浏览器 URL 保持原地址，HTTP 状态仍为 404 / 500
```

页面读取 `RequestDispatcher.ERROR_STATUS_CODE` 和 `ERROR_REQUEST_URI`，并复用初次请求的请求 ID。
路径和请求 ID 在输出 HTML 前进行转义；页面不显示异常消息、类名、堆栈和 Tomcat 版本。
点击“返回演示首页”即可回到演示面板；部署在非根 context path 时链接也能正确工作。
错误 Servlet 处理原始 HTTP 方法，因此 POST 请求出错时也能显示同一页面。

| 演示入口 | 触发方式 | 预期结果 |
| --- | --- | --- |
| `/demo/info` | 访问不存在的资源 | 404 自定义页面 |
| `/admin/hello` | 管理端 MVC 中没有对应 Controller | 404 自定义页面 |
| `/native/error?mode=status` | 原生 Servlet 调用 `sendError(500)` | 500 自定义页面 |
| `/native/error` | 原生 Servlet 抛出未处理 `ServletException` | 500 自定义页面 |
| `/app/demo/error` | MVC Controller 抛出未处理 `IllegalStateException` | 500 自定义页面 |
| `/errors/page` | 直接访问错误处理地址 | 返回 404，再由 ERROR 分派渲染页面，无循环 |

`/native/error` 和 `/app/demo/error` 是专门触发错误的教学入口。
首页第 08 张卡片既能打开完整错误页，也能通过 fetch 在右侧观察原始 HTML 和 HTTP 状态。

**与 Spring 异常处理的关系：** 当前上传异常由 `DemoUploadExceptionHandler` 返回 `ResponseEntity` JSON，代理鉴权也直接返回 JSON；这些响应已经处理完成，不会被此 HTML 错误页替换。
单纯 `setStatus(500)` / 返回 500 的 `ResponseEntity` 不会自动触发 Servlet 错误分派；`sendError()` 或传播到容器的未处理异常才会进入这里的错误机制。
若希望 ERROR 分派再次执行 Filter，需要单独映射 `DispatcherType.ERROR`；当前过滤器只映射 REQUEST / ASYNC，因此不会重复生成请求 ID 或重复记录访问次数。
尚未进入应用上下文的连接器级错误、已经提交的响应，以及应用部署失败，不能保证由应用错误页处理。

## 11. MySQL 数据库操作

使用 Spring JDBC 6.2.10、HikariCP 6.3.3、MySQL Connector/J 9.6.0，连接本机 MySQL 8.0 及以上版本。
首页第 09 张卡片提供联系人增删改查和事务回滚演示；结果显示在右侧接口响应区。

### 11.1 准备数据库与连接配置

1. 用有建库权限的账号执行 [create-database.sql](config/mysql/create-database.sql)，创建独立的 `spring_mvc_6_02` 数据库。已有专用库时可以直接使用，并调整连接 URL。
2. 将 [database-local.properties.example](config/database-local.properties.example) 复制为 `config/database-local.properties`，填写 URL、用户名和密码。当前工作区已建立此本机文件；实际文件已被 Git 忽略，不会打包进 WAR。
3. 重启应用，点击“检查连接”，再点击“初始化示例表”，创建 `demo_contacts`。该操作使用 `CREATE TABLE IF NOT EXISTS`，保留已有数据。
4. 填写姓名、邮箱后“新增”；响应会给出 ID，并自动填回表单。之后可按 ID 查询、修改、删除。

```properties
# 外部本机配置，不提交真实密码。
# External local configuration; do not commit real passwords.
demo.db.url=jdbc:mysql://localhost:3306/spring_mvc_6_02?connectionTimeZone=Asia/Shanghai&characterEncoding=UTF-8&connectTimeout=3000&socketTimeout=5000
demo.db.username=root
demo.db.password=填写本机密码
```

该文件按 UTF-8 Java Properties 规则读取；值中的反斜杠需写成 `\\`。
也可以用 `DEMO_DB_URL`、`DEMO_DB_USERNAME`、`DEMO_DB_PASSWORD` 环境变量覆盖配置。
优先级为 JVM 系统属性、环境变量、外部本机文件、classpath 默认值。

`start.ps1` 通过 `-Ddemo.config.dir=<模块目录>/config` 指定外部配置目录。
在 IDEA 或其他 Tomcat 中启动时，应设置同一 JVM 参数；在模块根目录执行 Maven 测试时，默认查找 `config/database-local.properties`。
本项目是普通 Spring MVC，配置由 `@PropertySource` 显式加载，不依赖 Spring Boot 自动配置。
连接池最多 5 个连接，获取连接超时 3 秒，SQL 查询超时 5 秒；根容器关闭时执行 `HikariDataSource.close()`。
未配置好 MySQL 时其他教学功能仍能启动，数据库请求返回 503 JSON 提示。

表结构见 [schema-mysql.sql](src/main/resources/db/schema-mysql.sql)：自增 ID、姓名、唯一邮箱、创建时间，使用 InnoDB 和 utf8mb4。
本演示不会自动创建数据库、导入默认联系人或清空表。建库权限仅在准备阶段使用；运行账号需要本示例库的查询和增删改权限，使用页面建表功能时还需要 CREATE 权限。

### 11.2 Controller、Service、Repository 与事务

数据库部分分为两个阶段：**应用启动时装配组件，收到数据库请求时借连接、开启事务并执行 SQL。**
当前项目没有让 `onStartup()` 直接执行数据库 SQL；它通过注册根容器，把数据库组件的创建交给 Spring。

#### 11.2.1 数据库组件是怎样启动的

```text
scripts/start.ps1 启动 Tomcat
  → JVM 参数 demo.config.dir 指向模块的 config 目录
  → Tomcat 调用 WebApplicationInitializerSample.onStartup()
      → 创建根容器对象 demo-root，注册 RootConfig
      → 注册 ContextLoaderListener 和主站 / 管理端 DispatcherServlet
  → onStartup 返回后，ContextLoaderListener 初始化并刷新根容器
      → RootConfig 通过 @Import 导入 DatabaseConfig
      → @PropertySource 加载默认配置和外部本机配置
      → @ComponentScan 发现 ContactRepository、ContactService
      → 按依赖关系创建连接池、JdbcTemplate、事务管理器及业务 Bean
      → @EnableTransactionManagement 使 ContactService 获得事务代理
  → app DispatcherServlet 初始化并刷新 demo-app 子容器
      → AppConfig 扫描 vip.fairy.controller
      → 创建 ContactController，从父级根容器注入 Service 代理和 DataSource
  → 接收 /app/demo/contacts 等数据库请求
```

入口对应 [WebApplicationInitializerSample](src/main/java/vip/fairy/WebApplicationInitializerSample.java)、[RootConfig](src/main/java/vip/fairy/config/RootConfig.java)、[DatabaseConfig](src/main/java/vip/fairy/config/DatabaseConfig.java) 和 [AppConfig](src/main/java/vip/fairy/config/AppConfig.java)。
`root.register(RootConfig.class)` 只是登记配置类；数据库 Bean 在后续根容器刷新时创建。
上图中 Bean 创建部分表示依赖关系，不表示所有 Bean 严格按照源码方法排列顺序创建。

根容器拥有连接池、事务管理器、Service 和 Repository；主站子容器拥有 Controller。
它们通过构造器注入串联，不需要 Controller 每次请求重新创建连接池。
管理端子容器也能访问根容器的共享组件，但当前没有注册联系人 Controller，因此 `/admin/demo/contacts` 不是有效的联系人接口。

**启动成功与连接成功是两件事。** 当前使用 `new HikariDataSource(config)`，连接池管理对象在启动时就创建；
但 `initializationFailTimeout=-1` 跳过启动时的初始连接检查，`minimumIdle=0` 不要求预先保留空闲连接。
因此当前装配流程不依赖启动时连通 MySQL，实际数据库请求才会检验账号、库和连接是否可用。
这也解释了为什么数据库未配置好时，首页及其他示例仍能打开，数据库接口则返回 503。
参数语义见 [HikariCP 配置说明](https://github.com/brettwooldridge/HikariCP#configuration-knobs-baby)。

#### 11.2.2 每个组件负责什么

| 组件 | 本项目中的职责 | 由谁创建 / 管理 |
| --- | --- | --- |
| `ContactController` | 绑定路径、ID 和 JSON 请求体，调用 Service，返回 HTTP 结果 | 主站 MVC 子容器 |
| `ContactService` 的 Spring 代理 | 在业务方法前后执行事务拦截，决定提交或回滚 | 根容器及事务基础设施 |
| `ContactService` 目标对象 | 校验姓名、邮箱、ID，组织一组 Repository 操作 | 根容器 |
| `ContactRepository` | 定义 SELECT / INSERT / UPDATE / DELETE，绑定参数并映射查询结果 | 根容器 |
| `JdbcTemplate` | 执行 JDBC 操作，管理 Statement / ResultSet，转换 SQL 异常 | 根容器 |
| `JdbcTransactionManager` | 管理当前事务所用连接，执行 JDBC 提交 / 回滚并清理事务资源 | 根容器 |
| `HikariDataSource` | 实现 `DataSource` 接口，管理可复用的数据库连接 | 根容器创建，关闭时调用 `close()` |
| MySQL Connector/J | JDBC 驱动，负责与 MySQL 服务通信 | 通过应用依赖加载，由连接池使用 |
| MySQL / InnoDB | 真正执行 SQL，保存数据，落实唯一约束和数据库事务 | 独立的 MySQL 服务 |

Service 上有 `@Transactional` 才会通过代理声明事务；`@Service`、`@Repository` 本身不等于开启事务。
此处 SQL 异常到 `DataAccessException` 的转换由 Spring JDBC 完成，不需要在 Repository 中手写所有 `SQLException` 分支。

#### 11.2.3 连接池怎样借出和收回连接

```text
应用内的同一个 HikariDataSource
  → 事务开始时借出连接代理 C1
      → 背后对应 MySQL 物理连接 P1
      → 本事务的 INSERT、SELECT 等语句复用 C1 / P1
  → 提交或回滚，恢复连接状态，归还连接
  → 后续事务可再次借到 P1，也可能借到池中的其他连接
```

正常归还时，Hikari 连接代理的 `close()` 将连接交回池中供后续请求复用，并非每次都断开 MySQL 的物理连接。
连接失效、超过生命周期或连接池关闭时，物理连接才可能被关闭、淘汰和替换。
不要把借出的 `Connection` 放进 Service 的实例字段供不同请求共用；共享的是线程安全的池和模板，事务连接按执行线程管理。

| 当前配置 | 值 | 控制的阶段 |
| --- | --- | --- |
| `maximumPoolSize` | 5 | 池中物理连接的数量上限，包含正在使用和空闲的连接 |
| `minimumIdle` | 0 | 不要求维持固定数量的空闲连接，不表示永远只有 0 个连接 |
| `initializationFailTimeout` | -1 | 跳过连接池启动时的初始连接检查 |
| `connectionTimeout` | 3000 毫秒 | 调用方等待从连接池借到连接的时间 |
| `validationTimeout` | 1000 毫秒 | 检测连接有效性时的超时配置 |
| `JdbcTemplate.queryTimeout` | 5 秒 | 通过 JDBC Statement 设置 SQL 执行超时 |
| URL 中的 `connectTimeout` / `socketTimeout` | 默认各为 3000 / 5000 毫秒 | 驱动建立物理连接 / 网络读取阶段的超时，外部 URL 可以覆盖 |

例如已有 5 个事务占用连接，第 6 个请求需要等待连接归还；超出借用等待时间仍无可用连接时会失败。
连接数不是 HTTP 请求线程数，也不是系统只能同时接收 5 个 HTTP 请求；不访问数据库的请求不借连接。
这些超时分别作用于不同阶段，不等于整个 HTTP 请求必定在 3 秒或 5 秒内结束；当前也没有通过 `@Transactional(timeout=...)` 设置单独的事务超时。

#### 11.2.4 一次新增请求怎样串起来

以 `POST /app/demo/contacts`，请求体 `{"name":"张三","email":"zhangsan@example.com"}` 为例：

```mermaid
sequenceDiagram
    participant U as 页面 / HTTP 客户端
    participant M as 主站 DispatcherServlet
    participant C as ContactController
    participant T as Service 事务代理
    participant S as ContactService 目标对象
    participant R as ContactRepository / JdbcTemplate
    participant P as Hikari 连接池
    participant D as MySQL
    U->>M: POST /app/demo/contacts + JSON
    M->>C: 绑定 ContactInput
    C->>T: create(input)
    T->>P: 事务管理器借连接
    P-->>T: JDBC 连接代理
    Note over T,R: 关闭自动提交，将连接绑定到当前线程
    T->>S: 执行 create(input)
    S->>S: validate(input)
    S->>R: insert(input)
    R->>D: 同一连接执行参数化 INSERT
    D-->>R: 自增 ID
    R-->>S: ID
    S->>R: get(id) → find(id)
    R->>D: 同一连接执行 SELECT
    D-->>R: 联系人记录
    R-->>S: Contact
    S-->>T: 返回 Contact
    T->>D: JDBC commit()
    T->>P: 解除线程绑定并归还连接
    T-->>C: 提交成功后返回 Contact
    C-->>M: 返回对象
    M-->>U: JSON，HTTP 201
```

请求先经过正常的 Servlet 过滤器链；`/app/*` 选中主站 DispatcherServlet，它再按 `/demo/contacts` 找到 Controller。
Jackson 将请求 JSON 转成 `ContactInput`，Controller 调用的是根容器注入的 Service **代理**。

事务代理通过 `JdbcTransactionManager` 开启事务，通常先借连接、切换为手动提交，再进入 Service 方法体。
所以这里的 `validate()` 虽然是业务代码的第一步，但执行它时事务已经开始；不要把它理解成“校验通过才一定借连接”。
`create()` 校验并规范化输入，Repository 使用 `PreparedStatement` 的 `?` 绑定姓名和邮箱，随后通过 `GeneratedKeyHolder` 取回自增 ID，再查出完整联系人。

**为什么两次 SQL 使用同一连接？** 事务管理器把连接绑定到当前线程；`JdbcTemplate` 内部通过 `DataSourceUtils` 获取连接时会识别并复用这个事务连接。
单次模板调用会释放自己的 Statement / ResultSet，但事务连接保留到事务结束；第二条 SQL 不会因此自动换成另一笔独立事务。
相关机制见 [Spring JDBC 连接管理](https://docs.spring.io/spring-framework/reference/6.2/data-access/jdbc/connections.html)。

成功路径中，目标方法返回后，代理提交事务、清理连接资源，再把对象返回 Controller。
之后 MVC 的 JSON 转换器才将 `Contact` 写入响应。数据库提交由事务代理负责，`HTTP 201` 是 Controller / MVC 的响应配置。

#### 11.2.5 增删改查分别执行哪些 SQL

以下过程对应 [ContactService](src/main/java/vip/fairy/database/ContactService.java) 和 [ContactRepository](src/main/java/vip/fairy/database/ContactRepository.java)：

| 操作 | Service 中的调用过程 | 当前事务属性 |
| --- | --- | --- |
| 列表 `list()` | `findAll()` → SELECT，按 ID 倒序，最多 100 条 | 类上的 `readOnly=true` |
| 单条查询 `get(id)` | 校验正整数 ID → `find(id)` → SELECT；无记录抛出异常 | 类上的 `readOnly=true` |
| 新增 `create(input)` | 校验 → INSERT → 取自增 ID → SELECT 返回完整记录 | 方法上的 `@Transactional`，允许写入 |
| 修改 `update(id,input)` | SELECT 确认存在 → 校验 → UPDATE → SELECT 返回修改结果 | 方法上的 `@Transactional`，上述 SQL 在同一事务 |
| 删除 `delete(id)` | SELECT 确认存在 → DELETE，检查影响行数 | 方法上的 `@Transactional`，上述 SQL 在同一事务 |
| 回滚演示 `demonstrateRollback(input)` | 校验 → INSERT → 抛出运行时异常 | 方法上的 `@Transactional`，最终执行 rollback |

类级别 `@Transactional(readOnly=true)` 为查询提供默认属性，写方法上的注解覆盖它。
当前使用默认传播方式 `REQUIRED`：已有事务则加入，没有则新建；隔离级别未在代码中显式指定，沿用连接所用的数据库配置。
`readOnly` 会传递给 JDBC 连接，具体效果依赖驱动和数据库，不能把它当作业务权限检查。
纯查询也经过事务代理：查询成功后结束事务并归还连接，不是只有 INSERT / UPDATE / DELETE 才需要清理事务资源。

`create()` / `update()` 内部的 `get(id)` 是同类调用，不会再经过代理建立另一个只读事务；它继续使用外层已经开启的写事务。
这与“无事务方法通过 `this.xxx()` 期待新事务”不同：后者绕过代理，不会自动让被调用方法的事务注解生效。

姓名、邮箱、ID 作为绑定参数传入 SQL，表名和列名由代码固定。邮箱去除首尾空白并转小写，唯一索引负责最终的并发约束；日期映射为 ISO 格式文本交给现有 JSON 转换器。

#### 11.2.6 回滚和异常响应的先后顺序

以 `POST /app/demo/contacts/rollback` 为例，使用一个尚不存在的邮箱：

```text
Controller 调用 Service 代理
  → 开启事务，借连接并关闭自动提交
  → demonstrateRollback() 执行真实 INSERT
  → 抛出 RollbackDemoException，异常离开 Service 方法
  → 事务代理识别运行时异常，执行 JDBC rollback()
  → 清理事务资源，归还连接，继续向外抛出异常
  → MVC 找到 ContactExceptionHandler.rollback()
  → 返回 HTTP 409 JSON，提示“本次新增已回滚”
```

**先回滚，后把异常转换为 HTTP 响应。** 409 状态码不是回滚的触发原因；触发原因是符合回滚规则的异常穿过 Service 事务代理。
同样，重复邮箱由 MySQL 唯一索引拒绝，Spring JDBC 转换为 `DuplicateKeyException`，代理先回滚，随后异常处理器返回 409。
如果回滚演示使用已有邮箱，会先触发唯一约束，尚未执行主动抛出的 `RollbackDemoException`。

本项目没有改写 Spring 默认规则：`RuntimeException` 和 `Error` 触发回滚，受检异常默认不触发；需要受检异常也回滚时应显式配置 `rollbackFor`。
若在事务方法中捕获并吞掉异常，代理看到正常返回，不能再依靠该异常触发默认回滚。
这些规则见 [Spring 事务回滚说明](https://docs.spring.io/spring-framework/reference/6.2/data-access/transaction/declarative/rolling-back.html)。

[ContactExceptionHandler](src/main/java/vip/fairy/controller/ContactExceptionHandler.java) 把校验、记录不存在、重复邮箱和连接失败分别转换为 400 / 404 / 409 / 503 JSON。
SQL 和连接异常详情写入日志，不发送到页面；这些异常已经处理完成，不再交给统一 HTML 错误页。
MySQL 的自增 ID 在事务回滚后可能留空号，因此回滚验证应检查记录不存在，不能要求 ID 连续。

#### 11.2.7 连接检查、建表和停机与 CRUD 有什么不同

- **“检查连接”**：直接调用 `dataSource.getConnection()`，读取元数据后通过 try-with-resources 关闭连接代理、归还连接。该 Controller 方法没有业务事务，也不验证联系人表是否存在，所以连接成功不等于已完成建表。
- **“初始化示例表”**：`ResourceDatabasePopulator` 读取 `db/schema-mysql.sql`，通过同一个 DataSource 执行建表脚本。该操作不经过 `ContactService` 的事务代理，MySQL 建表 DDL 会隐式提交，不属于业务回滚演示。`CREATE TABLE IF NOT EXISTS` 保留已有记录，但不会自动迁移旧表结构。
- **“增删改查”**：经 Service 代理，在其事务范围内使用连接，完成后由 Spring 清理并归还。Repository 不手动调用 `commit()` / `rollback()`。
- **“停止应用”**：优雅停止时 `ContextLoaderListener` 关闭根容器，Spring 根据 `@Bean(destroyMethod="close")` 调用 `HikariDataSource.close()`，关闭池中物理连接并停止池的后台任务。关闭应用连接池不会停止独立运行的 MySQL 服务，也不会删除数据库或记录。

#### 11.2.8 从运行日志对照调用过程

应用日志为 `target/tomcat/logs/spring6-debug.log`。当前 DEBUG 日志可以看到下列形态，时间、对象 ID 和部分内容已省略：

```text
Creating new transaction with name [vip.fairy.database.ContactService.create]
Acquired Connection [HikariProxyConnection... wrapping ...ConnectionImpl...] for JDBC transaction
Switching JDBC Connection ... to manual commit
Executing prepared SQL ... INSERT INTO demo_contacts ...
Executing prepared SQL ... SELECT ... WHERE id = ?
Initiating transaction commit
Releasing JDBC Connection ... after transaction
```

回滚演示会出现 `Initiating transaction rollback` 和 `Rolling back JDBC transaction`。
不同请求可能得到不同的 `HikariProxyConnection` 对象，但日志中 `wrapping ...ConnectionImpl...` 的物理连接可能相同，这正是连接复用。

```powershell
# 按事务方法、提交回滚及连接借还定位日志。
# Locate transaction methods, commit/rollback and connection acquisition/release in the logs.
rg 'ContactService\.|Acquired Connection|transaction commit|transaction rollback|Releasing JDBC Connection' target/tomcat/logs/spring6-debug.log
```

读日志时区分三个层次：HTTP 请求由 Controller 接收，业务事务由 Service 代理划定，MySQL 的实际连接由连接池提供。

### 11.3 接口与状态码

所有路径都位于主站 MVC 的 `/app` 映射下，管理端不注册数据库 Controller。

| 方法 | 地址 | 功能 / 成功状态 |
| --- | --- | --- |
| GET | `/app/demo/contacts/database` | 连接检查，返回库名和 MySQL 版本，200 |
| POST | `/app/demo/contacts/initialize` | 初始化示例表，200 |
| GET | `/app/demo/contacts` | 最近 100 条联系人，200 |
| GET | `/app/demo/contacts/{id}` | 按 ID 查询，200 |
| POST | `/app/demo/contacts` | 新增，201 |
| PUT | `/app/demo/contacts/{id}` | 修改，200 |
| DELETE | `/app/demo/contacts/{id}` | 删除，200 |
| POST | `/app/demo/contacts/rollback` | 插入后主动抛异常并回滚，预期 409 |

新增、修改、回滚的 JSON 请求体：

```json
{"name":"张三","email":"zhangsan@example.com"}
```

校验失败返回 400，不存在的 ID 返回 404，重复邮箱或回滚演示返回 409，数据库不可用 / 表未初始化返回 503。
[ContactExceptionHandler](src/main/java/vip/fairy/controller/ContactExceptionHandler.java) 仅处理数据库 Controller，优先于通用上传异常处理器，避免错误提示串用。
这些已处理的 JSON 响应不会触发 HTML 错误页，SQL 和连接异常详情只写入服务端日志。
初始化、回滚和联系人接口用于本机教学，当前随其他示例一起只监听本机。

### 11.4 数据库验证

```powershell
# 对运行中的真实 MySQL 执行完整 HTTP 增删改查，验证完成后清理本次创建的联系人。
# Exercise real MySQL CRUD over HTTP and clean up only contacts created by this run.
.\scripts\verify-database.ps1

# 可选：在 JDBC / Service 层直接验证中文、参数绑定、唯一索引与事务回滚。
# Optionally test Unicode, parameter binding, uniqueness and rollback at the JDBC/service layer.
mvn test '-Ddemo.db.integration=true'
```

数据库 HTTP 脚本包含 12 项检查，响应保存在 `target/verification/database`。
默认 `mvn test` 不要求 MySQL 可用：执行 11 项普通测试，3 项真实 MySQL 集成测试默认跳过。
显式启用后集成测试连接外部配置指定的数据库，使用 UUID 标记测试邮箱并清理自己的数据，不清空联系人表。

本机已使用 MySQL 9.7.2 验证：14 项测试全部通过，28 项原有 HTTP 检查和 12 项数据库 HTTP 检查全部通过；页面新增、修改、查询、删除、回滚也已验证，测试数据已清理。

参考：[Spring JDBC 连接与事务](https://docs.spring.io/spring-framework/reference/6.2/data-access/jdbc/connections.html)、[HikariCP](https://github.com/brettwooldridge/HikariCP)、[MySQL Connector/J](https://dev.mysql.com/doc/connector-j/en/)。

## 12. 原有接口和验证范围

原有 `/app/hello`、`/app/person_json`、`/app/person_xml`、`POST /app/person` 继续可用。

```powershell
mvn test
.\scripts\verify.ps1
```

普通自动化测试包含 11 项：原有消息转换、MVC 异步处理、父子容器共享与隔离、请求 ID / MDC 清理、代理鉴权、Session 监听器、错误页的状态码 / 中文编码 / HTML 转义，以及数据库接口 JSON 格式错误处理。真实 MySQL 验证见上节。
真实 HTTP 验证包含 28 项，覆盖七类启动能力、原有 JSON / XML 接口，以及容器 / MVC 的 404、POST 错误、sendError(500)、Servlet / MVC 未处理异常和直接访问错误处理地址。
验证脚本将响应和响应头保存在 `target/verification`，删除自己创建的请求夹具；成功上传的数据保存在应用临时目录。

## 13. 本地 Tomcat 与日志

Maven 在 `process-resources` 阶段自动将 `config/tomcat` 复制到 `target/tomcat/conf`。
只有 `ROOT.xml` 开启路径替换，其他模板原样保留 Tomcat 自身的占位符。
`start.ps1` 建立 logs、temp、work、webapps 目录，以 `target/tomcat` 为独立 `CATALINA_BASE`。
HTTP 端口 8081 和关闭端口 18006 都只监听本机。已有其他服务占用端口时，脚本会拒绝重复启动。

应用日志：`target/tomcat/logs/spring6-debug.log`、`spring6-error.log`。
容器和控制台输出：`target/tomcat/logs/stdout.log`、`stderr.log`。
日志 Appender 与启动 JVM 使用 UTF-8；日志查看工具也应选择 UTF-8。
`mvn clean` 会清理运行实例和临时上传文件，应先停止实例再执行。

## 14. 顺序规则参考

- [Spring WebApplicationInitializer](https://docs.spring.io/spring-framework/docs/6.2.10/javadoc-api/org/springframework/web/WebApplicationInitializer.html)
- [Spring OncePerRequestFilter](https://docs.spring.io/spring-framework/docs/6.2.10/javadoc-api/org/springframework/web/filter/OncePerRequestFilter.html)
- [Spring DelegatingFilterProxy](https://docs.spring.io/spring-framework/docs/6.2.10/javadoc-api/org/springframework/web/filter/DelegatingFilterProxy.html)
- [Jakarta Servlet 6.0 规范](https://jakarta.ee/specifications/servlet/6.0/jakarta-servlet-spec-6.0)

上面的项目顺序依据当前初始化代码、真实运行日志、Servlet 6.0 API 注释以及本机 Tomcat 10.1.54 的生命周期实现整理。
