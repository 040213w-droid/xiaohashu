$projectRoot = Split-Path -Parent $PSScriptRoot

function Test-Port([int]$Port) {
    return $null -ne (Get-NetTCPConnection -State Listen -LocalPort $Port -ErrorAction SilentlyContinue)
}

$targets = [ordered]@{
    "Frontend" = 5173; "Gateway" = 8000; "Auth" = 8080; "OSS" = 8081
    "User" = 8082; "KV" = 8084; "Distributed ID" = 8085; "Note" = 8086
    "Relation" = 8087; "Count" = 8090; "Data Align" = 8091; "Search" = 8092
    "Comment" = 8093; "MySQL" = 3306; "Redis" = 6379; "Nacos" = 8848
    "ZooKeeper" = 2181; "RocketMQ" = 9876; "Cassandra" = 9042
    "Elasticsearch" = 9200; "MinIO" = 9000; "Canal" = 11111
}

$result = foreach ($entry in $targets.GetEnumerator()) {
    [pscustomobject]@{
        Name = $entry.Key
        Port = $entry.Value
        Status = if (Test-Port $entry.Value) { "RUNNING" } else { "DOWN" }
    }
}
$result | Format-Table -AutoSize

$failed = @($result | Where-Object Status -eq "DOWN")
if ($failed.Count -gt 0) {
    Write-Host "$($failed.Count) 个组件未运行。详细日志位于 $projectRoot\.xiaohashu-runtime\logs" -ForegroundColor Yellow
    exit 1
}
Write-Host "全部组件端口均已就绪。" -ForegroundColor Green
