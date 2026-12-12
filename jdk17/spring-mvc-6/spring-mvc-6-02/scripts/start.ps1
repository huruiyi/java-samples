param(
  [string]$TomcatHome = 'D:\Soft\Apache\tomcat\apache-tomcat-10.1.54',
  [string]$JavaHome = 'D:\Soft\Jdk\jdk-17',
  [switch]$SkipBuild
)
$ErrorActionPreference = 'Stop'
$moduleDir = Split-Path -Parent $PSScriptRoot
$runBase = Join-Path $moduleDir 'target\tomcat'
$javaExe = Join-Path $JavaHome 'bin\java.exe'
if (!(Test-Path -LiteralPath $javaExe) -or !(Test-Path -LiteralPath (Join-Path $TomcatHome 'bin\bootstrap.jar'))) {
  throw 'Provide valid -JavaHome and -TomcatHome directories.'
}
# 已运行时返回现有地址；修改代码后先调用 stop.ps1 再重新启动。
# Reuse an existing instance; after code changes, run stop.ps1 before starting again.
$listener = Get-NetTCPConnection -LocalPort 8081 -State Listen -ErrorAction SilentlyContinue
if ($listener) {
  $running = Get-CimInstance Win32_Process -Filter "ProcessId = $($listener[0].OwningProcess)"
  if ($running.CommandLine -and $running.CommandLine.Contains("-Dcatalina.base=$runBase")) {
    Write-Output 'Already running: http://localhost:8081/'
    return
  }
  throw 'Port 8081 is used by another process.'
}
if (Get-NetTCPConnection -LocalPort 18006 -State Listen -ErrorAction SilentlyContinue) {
  throw 'The local shutdown port 18006 is used by another process.'
}
if (!$SkipBuild) {
  Push-Location $moduleDir
  try {
    & mvn -B package
    if ($LASTEXITCODE -ne 0) { throw 'Maven build failed.' }
  } finally { Pop-Location }
}
if (!(Test-Path -LiteralPath (Join-Path $moduleDir 'target\ROOT\WEB-INF\classes'))) {
  throw 'Build the application before using -SkipBuild.'
}
foreach ($directory in @('logs','temp','work','webapps')) {
  New-Item -ItemType Directory -Force -Path (Join-Path $runBase $directory) | Out-Null
}
# 使用 UTF-8，并引用包含空格的 Java 参数路径。
# Use UTF-8 and quote Java argument paths that may contain spaces.
$serverArguments = @(
  '-Dfile.encoding=UTF-8',
  "`"-Ddemo.config.dir=$moduleDir\config`"",
  '-Djava.util.logging.manager=org.apache.juli.ClassLoaderLogManager',
  "`"-Djava.util.logging.config.file=$runBase\conf\logging.properties`"",
  "`"-Dcatalina.base=$runBase`"",
  "`"-Dcatalina.home=$TomcatHome`"",
  "`"-Djava.io.tmpdir=$runBase\temp`"",
  '-classpath', "`"$TomcatHome\bin\bootstrap.jar;$TomcatHome\bin\tomcat-juli.jar`"",
  'org.apache.catalina.startup.Bootstrap', 'start'
)
$serverProcess = Start-Process -FilePath $javaExe -ArgumentList $serverArguments -WorkingDirectory $runBase -WindowStyle Hidden -RedirectStandardOutput (Join-Path $runBase 'logs\stdout.log') -RedirectStandardError (Join-Path $runBase 'logs\stderr.log') -PassThru
$serverProcess.Id | Set-Content -LiteralPath (Join-Path $runBase 'tomcat.pid')
# 启动成功以 HTTP 响应为准，同时检测进程是否提前退出。
# Confirm startup through HTTP and detect early process termination.
for ($attempt = 0; $attempt -lt 30; $attempt++) {
  $serverProcess.Refresh()
  if ($serverProcess.HasExited) { throw "Tomcat exited. Check $runBase\logs\stderr.log" }
  try {
    $statusCode = & curl.exe --silent --output NUL --write-out '%{http_code}' --max-time 1 'http://127.0.0.1:8081/'
    if ($LASTEXITCODE -eq 0 -and $statusCode -eq '200') {
      Write-Output "Started PID $($serverProcess.Id): http://localhost:8081/"
      return
    }
  } catch { }
  Start-Sleep -Milliseconds 500
}
throw "Tomcat did not become ready. Check $runBase\logs\stderr.log"
