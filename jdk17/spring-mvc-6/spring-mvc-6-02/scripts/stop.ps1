param(
  [string]$TomcatHome = 'D:\Soft\Apache\tomcat\apache-tomcat-10.1.54',
  [string]$JavaHome = 'D:\Soft\Jdk\jdk-17'
)
$ErrorActionPreference = 'Stop'
$moduleDir = Split-Path -Parent $PSScriptRoot
$runBase = Join-Path $moduleDir 'target\tomcat'
$pidFile = Join-Path $runBase 'tomcat.pid'
if (!(Test-Path -LiteralPath $pidFile)) { Write-Output 'No saved instance.'; return }
$serverProcessId = [int](Get-Content -LiteralPath $pidFile)
$running = Get-CimInstance Win32_Process -Filter "ProcessId = $serverProcessId"
if (!$running) { Write-Output 'The instance has already stopped.'; return }
# 核对所属实例，再通过 Tomcat 本地关闭端口优雅停止，让监听器和 Bean 收到销毁回调。
# Verify ownership and stop through Tomcat's local shutdown port so listeners and beans receive destruction callbacks.
if (!$running.CommandLine -or !$running.CommandLine.Contains("-Dcatalina.base=$runBase")) {
  throw 'The saved PID belongs to another process.'
}
$javaExe = Join-Path $JavaHome 'bin\java.exe'
& $javaExe '-Dfile.encoding=UTF-8' "-Dcatalina.base=$runBase" "-Dcatalina.home=$TomcatHome" -classpath "$TomcatHome\bin\bootstrap.jar;$TomcatHome\bin\tomcat-juli.jar" org.apache.catalina.startup.Bootstrap stop
if ($LASTEXITCODE -ne 0) { throw 'Tomcat shutdown command failed.' }
for ($attempt = 0; $attempt -lt 30; $attempt++) {
  if (!(Get-Process -Id $serverProcessId -ErrorAction SilentlyContinue)) {
    Write-Output "Stopped PID $serverProcessId gracefully."
    return
  }
  Start-Sleep -Milliseconds 500
}
throw 'The instance has not stopped yet. Check its logs.'
