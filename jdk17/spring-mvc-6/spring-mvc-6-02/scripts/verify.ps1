param([string]$BaseUrl = 'http://127.0.0.1:8081')
$ErrorActionPreference = 'Stop'
$moduleDir = Split-Path -Parent $PSScriptRoot
$fixtureDirectory = Join-Path $moduleDir 'target\verification'
New-Item -ItemType Directory -Force -Path $fixtureDirectory | Out-Null
$verificationResults = [System.Collections.Generic.List[object]]::new()
$script:checkNumber = 0
$cookieFile = Join-Path $fixtureDirectory 'cookies.txt'

function Assert-Demo($condition, [string]$message) {
  if (!$condition) { throw "Verification failed: $message" }
}

function Invoke-DemoCheck {
  param([string]$Name, [string]$Path, [int]$Expected = 200,
    [string]$Method = 'GET', [string[]]$ExtraArguments = @(), [string]$Accept = 'application/json')
  $script:checkNumber++
  $bodyFile = Join-Path $fixtureDirectory "$script:checkNumber-body.txt"
  $headersFile = Join-Path $fixtureDirectory "$script:checkNumber-headers.txt"
  $curlArguments = @('--silent','--show-error','--max-time','20','--request',$Method,
    '--output',$bodyFile,'--dump-header',$headersFile,'--write-out','%{http_code}',
    '--header',"Accept: $Accept",'--cookie',$cookieFile,'--cookie-jar',$cookieFile)
  $status = & curl.exe @curlArguments @ExtraArguments ($BaseUrl.TrimEnd('/') + $Path)
  Assert-Demo ($LASTEXITCODE -eq 0 -and $status -eq [string]$Expected) "$Name expected $Expected, received $status"
  $body = [System.IO.File]::ReadAllText($bodyFile, [System.Text.Encoding]::UTF8)
  $headers = [System.IO.File]::ReadAllText($headersFile)
  Assert-Demo ($headers -match 'X-Request-Id:') "$Name missing request ID filter header"
  $data = $null
  try { $data = $body | ConvertFrom-Json } catch { }
  $verificationResults.Add([pscustomobject]@{Check=$Name;Status=[int]$status})
  return [pscustomobject]@{Data=$data;Body=$body;Headers=$headers}
}

# 验证容器 ERROR 分派后的 HTML、原始路径和请求 ID，不应泄露堆栈或默认容器页面。
# Verify HTML, original paths and request IDs after ERROR dispatch without exposing stack traces or the default page.
function Assert-ErrorPage($result, [string]$Path) {
  Assert-Demo ($result.Headers -match 'Content-Type: text/html') 'Error page MIME type'
  Assert-Demo ($result.Body.Contains('返回演示首页') -and $result.Body.Contains($Path)) 'Custom error page and original URI'
  Assert-Demo ($result.Headers -match '(?im)^X-Request-Id:\s*(\S+)') 'Error response request ID'
  Assert-Demo ($result.Body.Contains($Matches[1])) 'Error page preserves the original request ID'
  Assert-Demo ($result.Body -notmatch 'Apache Tomcat|演示未处理的|java\.lang\.IllegalStateException') 'Error page hides internal details'
}

# 使用真实 HTTP 验证容器行为；MockMvc 不负责执行 Servlet multipart 限制。
# Verify container behavior through real HTTP; MockMvc does not enforce Servlet multipart limits.
$smallFile = Join-Path $fixtureDirectory 'small.txt'
$emptyFile = Join-Path $fixtureDirectory 'empty.bin'
$boundaryFile = Join-Path $fixtureDirectory 'boundary.bin'
$largeFile = Join-Path $fixtureDirectory 'large.bin'
$totalFile = Join-Path $fixtureDirectory 'total.bin'
$utf8 = [System.Text.UTF8Encoding]::new($false)
[System.IO.File]::WriteAllText($smallFile, '你好，Spring MVC！', $utf8)
foreach ($spec in @(@($emptyFile,0),@($boundaryFile,5MB),@($largeFile,6MB),@($totalFile,4MB))) {
  $stream = [System.IO.File]::Create($spec[0])
  try { $stream.SetLength($spec[1]) } finally { $stream.Dispose() }
}
try {
  $page = Invoke-DemoCheck -Name 'HTML dashboard' -Path '/'
  Assert-Demo ($page.Headers -match 'Content-Type: text/html') 'Dashboard MIME type'
  $native = Invoke-DemoCheck -Name 'Native Servlet and init parameter' -Path '/native/info'
  Assert-Demo ($native.Data.message -eq '来自原生 Servlet 的初始化参数') 'Native servlet parameter'
  Assert-Demo $native.Data.asyncSupported 'Native servlet async support'
  $app = Invoke-DemoCheck -Name 'Main MVC context' -Path '/app/demo/info'
  $admin = Invoke-DemoCheck -Name 'Admin MVC context' -Path '/admin/demo/info'
  Assert-Demo ($app.Data.sharedServiceId -eq $admin.Data.sharedServiceId) 'Root service is shared'
  Assert-Demo ($app.Data.contextId -ne $admin.Data.contextId) 'MVC child contexts are separate'
  $isolation = Invoke-DemoCheck -Name 'MVC controller isolation' -Path '/admin/hello' -Expected 404
  Assert-ErrorPage $isolation '/admin/hello'
  $missing = Invoke-DemoCheck -Name 'Container 404 uses the custom error page' -Path '/demo/info' -Expected 404 -Accept 'text/html'
  Assert-ErrorPage $missing '/demo/info'
  $missingPost = Invoke-DemoCheck -Name 'POST errors render the same error page' -Path '/demo/info' -Method POST -Expected 404 -Accept 'text/html'
  Assert-ErrorPage $missingPost '/demo/info'
  $statusError = Invoke-DemoCheck -Name 'sendError(500) reaches the error page' -Path '/native/error?mode=status' -Expected 500 -Accept 'text/html'
  Assert-ErrorPage $statusError '/native/error'
  $servletError = Invoke-DemoCheck -Name 'Unhandled Servlet exception reaches the error page' -Path '/native/error' -Expected 500 -Accept 'text/html'
  Assert-ErrorPage $servletError '/native/error'
  $mvcError = Invoke-DemoCheck -Name 'Unhandled MVC exception reaches the error page' -Path '/app/demo/error' -Expected 500 -Accept 'text/html'
  Assert-ErrorPage $mvcError '/app/demo/error'
  $directErrorPage = Invoke-DemoCheck -Name 'Direct error endpoint remains 404 without recursion' -Path '/errors/page' -Expected 404 -Accept 'text/html'
  Assert-ErrorPage $directErrorPage '/errors/page'
  $nativeAsync = Invoke-DemoCheck -Name 'Servlet AsyncContext' -Path '/native/async'
  Assert-Demo $nativeAsync.Data.async 'Native asynchronous response'
  $mvcAsync = Invoke-DemoCheck -Name 'MVC Callable executor' -Path '/app/demo/async'
  Assert-Demo ($mvcAsync.Data.async -and $mvcAsync.Data.workerThread -like 'demo-mvc-async-*') 'MVC async executor'
  $echo = Invoke-DemoCheck -Name 'UTF-8 encoding filter' -Path '/app/demo/echo' -Method POST -ExtraArguments @('--data-urlencode',"text@$smallFile")
  Assert-Demo ($echo.Data.text -eq '你好，Spring MVC！' -and $echo.Data.requestEncoding -eq 'UTF-8') 'Chinese form value'
  $null = Invoke-DemoCheck -Name 'Proxy filter rejects missing token' -Path '/app/demo/protected' -Expected 401
  $protected = Invoke-DemoCheck -Name 'Proxy filter delegates to root bean' -Path '/app/demo/protected' -ExtraArguments @('--header','X-Demo-Token: demo-token')
  Assert-Demo ($protected.Data.principal -eq 'demo-user') 'Authenticated demo principal'
  $null = Invoke-DemoCheck -Name 'Admin uses the same proxy filter' -Path '/admin/demo/protected' -ExtraArguments @('--header','X-Demo-Token: demo-token')
  $first = Invoke-DemoCheck -Name 'Create session and cookie' -Path '/app/demo/session'
  Assert-Demo ($first.Headers -match 'DEMOSESSION=' -and $first.Headers -match 'HttpOnly') 'Session cookie configuration'
  Assert-Demo ($first.Data.maxInactiveIntervalSeconds -eq 1800) 'Session timeout is 30 minutes'
  $second = Invoke-DemoCheck -Name 'Reuse cookie and session counter' -Path '/app/demo/session'
  Assert-Demo ($first.Data.sessionId -eq $second.Data.sessionId -and $second.Data.visits -eq $first.Data.visits + 1) 'Same session reused'
  $invalidated = Invoke-DemoCheck -Name 'Invalidate session and trigger listener' -Path '/app/demo/session/invalidate' -Method POST
  Assert-Demo ($invalidated.Data.invalidated -and $invalidated.Data.sessionsDestroyed -ge 1) 'Session listener destruction callback'
  $upload = Invoke-DemoCheck -Name 'Upload a Chinese filename' -Path '/app/demo/upload' -Method POST -ExtraArguments @('--form',"file=@$smallFile;filename=中文示例.txt")
  Assert-Demo ($upload.Data.files[0].originalFilename -eq '中文示例.txt') 'Chinese multipart filename'
  $null = Invoke-DemoCheck -Name 'Exact 5 MiB file boundary' -Path '/app/demo/upload' -Method POST -ExtraArguments @('--form',"file=@$boundaryFile")
  $null = Invoke-DemoCheck -Name 'Single file above limit' -Path '/app/demo/upload' -Method POST -Expected 413 -ExtraArguments @('--form',"file=@$largeFile")
  $null = Invoke-DemoCheck -Name 'Total multipart request above limit' -Path '/app/demo/upload' -Method POST -Expected 413 -ExtraArguments @('--form',"file=@$totalFile",'--form',"extra=@$totalFile")
  $null = Invoke-DemoCheck -Name 'Empty file validation' -Path '/app/demo/upload' -Method POST -Expected 400 -ExtraArguments @('--form',"file=@$emptyFile")
  $null = Invoke-DemoCheck -Name 'Existing JSON endpoint' -Path '/app/person_json'
  $null = Invoke-DemoCheck -Name 'Existing XML endpoint' -Path '/app/person_xml' -Accept 'application/xml'
  $application = Invoke-DemoCheck -Name 'Application parameters and lifecycle events' -Path '/app/demo/application'
  Assert-Demo ($application.Data.contextParameters.'demo.environment' -eq 'learning') 'Application init parameter'
  Assert-Demo ($application.Data.sharedStartedAt -eq $application.Data.state.startedAt) 'Shared context attribute'
  $servletOrder = @($application.Data.state.events | Where-Object { $_ -match 'Servlet.init: ' } | ForEach-Object { ($_ -split 'Servlet.init: ')[1] }) -join ','
  Assert-Demo ($servletOrder -eq 'app,admin,nativeInfo,nativeAsync,errorPage') "Eager servlet initialization order: $servletOrder"
  Assert-Demo ($application.Data.state.requestsCompleted -gt 0) 'Access logging filter completion count'
  $verificationResults | Format-Table -AutoSize
  Write-Output "Passed $($verificationResults.Count) real HTTP checks."
} finally {
  # 只删除本脚本生成的请求夹具；保留响应报告供查看。
  # Delete only request fixtures created by this script; keep response reports for inspection.
  Remove-Item -LiteralPath $smallFile,$emptyFile,$boundaryFile,$largeFile,$totalFile -ErrorAction SilentlyContinue
}
