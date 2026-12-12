param([string]$BaseUrl = 'http://127.0.0.1:8081')
$ErrorActionPreference = 'Stop'
$runToken = [guid]::NewGuid().ToString('N')
$moduleDir = Split-Path -Parent $PSScriptRoot
$reportDir = Join-Path $moduleDir 'target\verification\database'
New-Item -ItemType Directory -Force -Path $reportDir | Out-Null
$script:databaseCheckCount = 0
$createdContactIds = [System.Collections.Generic.List[long]]::new()
$utf8 = [System.Text.UTF8Encoding]::new($false)

function Invoke-DatabaseCheck([string]$Name, [string]$Path, [string]$Method = 'GET',
    [int]$Expected = 200, $Payload = $null) {
  $script:databaseCheckCount++
  $bodyFile = Join-Path $reportDir "$script:databaseCheckCount-response.json"
  $headersFile = Join-Path $reportDir "$script:databaseCheckCount-headers.txt"
  $arguments = @('--silent','--show-error','--max-time','20','--request',$Method,
      '--output',$bodyFile,'--dump-header',$headersFile,'--write-out','%{http_code}',
      '--header','Accept: application/json')
  if ($null -ne $Payload) {
    $requestFile = Join-Path $reportDir "$script:databaseCheckCount-request.json"
    [System.IO.File]::WriteAllText($requestFile, ($Payload | ConvertTo-Json -Compress), $utf8)
    $arguments += @('--header','Content-Type: application/json','--data-binary',"@$requestFile")
  }
  $status = & curl.exe @arguments ($BaseUrl.TrimEnd('/') + '/app/demo/contacts' + $Path)
  if ($LASTEXITCODE -ne 0 -or $status -ne [string]$Expected) { throw "$Name expected $Expected, received $status. See $bodyFile" }
  $data = [System.IO.File]::ReadAllText($bodyFile, $utf8) | ConvertFrom-Json
  if ((Get-Content -LiteralPath $headersFile -Raw) -notmatch 'X-Request-Id:') { throw 'Missing request ID' }
  Write-Output "$Name : HTTP $status" | Out-Host
  return $data
}

# 只修改本次验证创建的联系人，不清空表或删除用户记录。
# Modify only contacts created by this run; never truncate the table or delete user records.
try {
  $null = Invoke-DatabaseCheck 'Connect to MySQL' '/database'
  $null = Invoke-DatabaseCheck 'Initialize dedicated demo table' '/initialize' 'POST'
  $email = "verify-$runToken@example.com"
  $created = Invoke-DatabaseCheck 'Create Chinese contact' '' 'POST' 201 @{name='数据库测试';email=$email}
  $createdContactIds.Add([long]$created.id)
  if ($created.name -ne '数据库测试') { throw 'Chinese text was not preserved' }
  $found = Invoke-DatabaseCheck 'Read contact' "/$($created.id)"
  if ($found.email -ne $email) { throw 'Contact was not persisted' }
  $updated = Invoke-DatabaseCheck 'Update contact' "/$($created.id)" 'PUT' 200 @{name='修改后的联系人';email=$email}
  if ($updated.name -ne '修改后的联系人') { throw 'Update was not persisted' }
  $null = Invoke-DatabaseCheck 'List contacts' ''
  $null = Invoke-DatabaseCheck 'Reject duplicate email' '' 'POST' 409 @{name='重复邮箱';email=$email}
  $null = Invoke-DatabaseCheck 'Validate name' '' 'POST' 400 @{name='';email=$email}
  $rollbackEmail = "rollback-$runToken@example.com"
  $null = Invoke-DatabaseCheck 'Trigger transactional rollback' '/rollback' 'POST' 409 @{name='回滚联系人';email=$rollbackEmail}
  $afterRollback = Invoke-DatabaseCheck 'Read after rollback' ''
  if (@($afterRollback | Where-Object { $_.email -eq $rollbackEmail }).Count -ne 0) { throw 'Rollback left a record' }
  $null = Invoke-DatabaseCheck 'Delete contact' "/$($created.id)" 'DELETE'
  $createdContactIds.Remove([long]$created.id) | Out-Null
  $null = Invoke-DatabaseCheck 'Read deleted contact' "/$($created.id)" 'GET' 404
  Write-Output "Passed $script:databaseCheckCount real MySQL HTTP checks."
} finally {
  foreach ($contactId in $createdContactIds) {
    $null = & curl.exe --silent --max-time 10 --request DELETE ($BaseUrl.TrimEnd('/') + "/app/demo/contacts/$contactId")
  }
}
