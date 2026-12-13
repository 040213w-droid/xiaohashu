$ErrorActionPreference = "Stop"
$projectRoot = Split-Path -Parent $PSScriptRoot
$stateFile = Join-Path $projectRoot ".xiaohashu-runtime\processes.json"

if (-not (Test-Path -LiteralPath $stateFile)) {
    Write-Host "没有找到本地运行状态文件，未停止任何进程。"
    exit 0
}

$records = @(Get-Content -Raw -LiteralPath $stateFile | ConvertFrom-Json)
foreach ($record in $records) {
    $process = Get-Process -Id $record.Pid -ErrorAction SilentlyContinue
    if ($process) {
        Stop-Process -Id $record.Pid -Force
        Write-Host "[STOP] $($record.Name) (PID $($record.Pid))"
    }
}

Remove-Item -LiteralPath $stateFile -Force
Write-Host "前后端进程已停止。中间件和 MySQL 保持运行，避免频繁启停导致数据恢复缓慢。"
