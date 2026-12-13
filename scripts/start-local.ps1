param(
    [switch]$SkipBuild,
    [switch]$SkipFrontend
)

$ErrorActionPreference = "Stop"
$projectRoot = Split-Path -Parent $PSScriptRoot
$composeFile = Join-Path $projectRoot "deploy\local-middleware\docker-compose.yml"
$runtimeDir = Join-Path $projectRoot ".xiaohashu-runtime"
$logDir = Join-Path $runtimeDir "logs"
$stateFile = Join-Path $runtimeDir "processes.json"

New-Item -ItemType Directory -Force -Path $logDir | Out-Null

function Test-Port([int]$Port) {
    # Get-NetTCPConnection 在部分 Windows 环境一次可能耗时数秒，直接读取监听端点更适合批量检查。
    $listeners = [System.Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners()
    return $Port -in $listeners.Port
}

function Wait-Port([string]$Name, [int]$Port, [int]$TimeoutSeconds = 120) {
    for ($i = 0; $i -lt $TimeoutSeconds; $i++) {
        if (Test-Port $Port) {
            Write-Host "[OK] $Name 已监听端口 $Port" -ForegroundColor Green
            return
        }
        Start-Sleep -Seconds 1
    }
    throw "$Name 未在 $TimeoutSeconds 秒内监听端口 $Port"
}

function Resolve-CommandPath([string]$Name, [string[]]$Candidates) {
    $command = Get-Command $Name -ErrorAction SilentlyContinue
    if ($command) { return $command.Source }
    foreach ($candidate in $Candidates) {
        if (Test-Path -LiteralPath $candidate) { return $candidate }
    }
    throw "找不到 $Name，请先安装并配置环境变量"
}

if (-not (Test-Port 3306)) {
    throw "MySQL 3306 未启动。请先启动 MySQL，并确认已经导入 xiaohashu 数据库。"
}
Write-Host "[OK] MySQL 已启动" -ForegroundColor Green

$docker = Resolve-CommandPath "docker" @("C:\Program Files\Docker\Docker\resources\bin\docker.exe")
& $docker info *> $null
if ($LASTEXITCODE -ne 0) {
    throw "Docker Engine 未就绪，请先启动 Docker Desktop。"
}

# Docker Desktop 重启后，早期手工创建的 ES/MinIO 容器可能不会自动恢复。
# 优先复用这些带有现有数据卷的容器，可避免重复下载镜像或意外切换数据目录。
foreach ($legacyContainer in @(
    @{ Name = "es7"; Port = 9200 },
    @{ Name = "minio"; Port = 9000 }
)) {
    if (-not (Test-Port $legacyContainer.Port)) {
        $containerExists = & $docker ps -a --filter "name=^/$($legacyContainer.Name)$" --format "{{.Names}}"
        if ($containerExists -eq $legacyContainer.Name) {
            & $docker start $legacyContainer.Name | Out-Null
            Write-Host "[INFO] 已复用现有容器 $($legacyContainer.Name)" -ForegroundColor Cyan
        }
    }
}

# 给旧容器几秒钟恢复监听，再决定是否需要由 Compose 创建新容器。
for ($i = 0; $i -lt 10 -and ((-not (Test-Port 9200)) -or (-not (Test-Port 9000))); $i++) {
    Start-Sleep -Seconds 1
}

# 优先复用已经监听的旧中间件，仅启动缺失项，避免覆盖用户已有的 Cassandra/ES 数据。
$composeServices = New-Object System.Collections.Generic.List[string]
if (-not (Test-Port 6379)) { $composeServices.Add("redis") }
if (-not (Test-Port 2181)) { $composeServices.Add("zookeeper") }
if (-not (Test-Port 8848)) { $composeServices.Add("nacos") }
if (-not (Test-Port 9876) -or -not (Test-Port 10911)) {
    $composeServices.Add("rocketmq-namesrv")
    $composeServices.Add("rocketmq-broker")
}
if (-not (Test-Port 9042)) {
    $composeServices.Add("cassandra")
    $composeServices.Add("cassandra-init")
}
if (-not (Test-Port 9200)) { $composeServices.Add("elasticsearch") }
if (-not (Test-Port 9000)) {
    $composeServices.Add("minio")
    $composeServices.Add("minio-init")
}
if (-not (Test-Port 11111)) { $composeServices.Add("canal") }

if ($composeServices.Count -gt 0) {
    Write-Host "正在启动缺失的中间件：$($composeServices -join ', ')"
    # Docker Hub 偶发 EOF 时自动重试，避免一次临时网络抖动中断整个启动流程。
    for ($attempt = 1; $attempt -le 3; $attempt++) {
        & $docker compose -f $composeFile up -d --build @composeServices
        if ($LASTEXITCODE -eq 0) { break }
        if ($attempt -eq 3) { throw "Docker Compose 连续 3 次启动失败" }
        Write-Host "[WARN] Docker Compose 启动失败，正在进行第 $($attempt + 1) 次尝试..." -ForegroundColor Yellow
        Start-Sleep -Seconds 3
    }
}

$middlewarePorts = [ordered]@{
    "Redis" = 6379; "ZooKeeper" = 2181; "Nacos HTTP" = 8848; "Nacos gRPC" = 9848
    "RocketMQ Nameserver" = 9876; "RocketMQ Broker" = 10911; "Cassandra" = 9042
    "Elasticsearch" = 9200; "MinIO" = 9000; "Canal" = 11111
}
foreach ($entry in $middlewarePorts.GetEnumerator()) {
    Wait-Port $entry.Key $entry.Value 240
}

# 所有微服务固定注册到该命名空间；首次运行时自动创建，重复执行不会生成副本。
$namespaceId = "f23f595c-598b-4874-b141-f8bb19e281fb"
$namespaceResponse = Invoke-RestMethod -Uri "http://127.0.0.1:8848/nacos/v1/console/namespaces" -Method Get
$namespaceExists = $namespaceResponse.data | Where-Object { $_.namespace -eq $namespaceId }
if (-not $namespaceExists) {
    $namespaceUri = "http://127.0.0.1:8848/nacos/v1/console/namespaces?customNamespaceId=$namespaceId&namespaceName=xiaohashu&namespaceDesc=local-development"
    Invoke-RestMethod -Uri $namespaceUri -Method Post | Out-Null
    Write-Host "[OK] 已创建 Nacos xiaohashu 命名空间" -ForegroundColor Green
}

# 创建搜索索引。已存在时不覆盖，避免误删现有搜索数据。
$indices = @(
    @{ Name = "note"; Mapping = "docker\elasticsearch\index\note-index.json" },
    @{ Name = "user"; Mapping = "docker\elasticsearch\index\user-index.json" }
)
foreach ($index in $indices) {
    try {
        Invoke-RestMethod -Uri "http://127.0.0.1:9200/$($index.Name)" -Method Get | Out-Null
    } catch {
        $mapping = Get-Content -Raw -LiteralPath (Join-Path $projectRoot $index.Mapping)
        Invoke-RestMethod -Uri "http://127.0.0.1:9200/$($index.Name)" -Method Put -ContentType "application/json" -Body $mapping | Out-Null
        Write-Host "[OK] 已创建 Elasticsearch 索引 $($index.Name)" -ForegroundColor Green
    }
}

# 旧环境中 Canal 可能早于初始化脚本写入数据，使 create_time 被动态映射成 text，
# 从而导致日期范围查询和排序报 all shards failed。这里先复制并核对数据，再切换写别名。
$noteMapping = Invoke-RestMethod -Uri "http://127.0.0.1:9200/note/_mapping" -Method Get
$noteMappingValue = $noteMapping.PSObject.Properties.Value | Select-Object -First 1
if ($noteMappingValue.mappings.properties.create_time.type -ne "date") {
    $migratedIndex = "note_migrated_$([DateTimeOffset]::UtcNow.ToUnixTimeSeconds())"
    $mapping = Get-Content -Raw -LiteralPath (Join-Path $projectRoot "docker\elasticsearch\index\note-index.json")
    Invoke-RestMethod -Uri "http://127.0.0.1:9200/$migratedIndex" -Method Put -ContentType "application/json" -Body $mapping | Out-Null

    $reindexBody = @{ source = @{ index = "note" }; dest = @{ index = $migratedIndex } } | ConvertTo-Json -Depth 4
    $reindexResult = Invoke-RestMethod -Uri "http://127.0.0.1:9200/_reindex?wait_for_completion=true" `
        -Method Post -ContentType "application/json" -Body $reindexBody
    if ($reindexResult.failures.Count -gt 0) {
        throw "Elasticsearch note 索引迁移失败，旧索引已保留"
    }

    # _reindex 返回时新文档可能尚未 refresh，先刷新再做数量校验，避免把可见性延迟误判为丢数据。
    Invoke-RestMethod -Uri "http://127.0.0.1:9200/note/_refresh" -Method Post | Out-Null
    Invoke-RestMethod -Uri "http://127.0.0.1:9200/$migratedIndex/_refresh" -Method Post | Out-Null
    $sourceCount = (Invoke-RestMethod -Uri "http://127.0.0.1:9200/note/_count").count
    $targetCount = (Invoke-RestMethod -Uri "http://127.0.0.1:9200/$migratedIndex/_count").count
    if ([long]$sourceCount -ne [long]$targetCount) {
        throw "Elasticsearch note 索引迁移数量不一致，旧索引已保留"
    }

    Invoke-RestMethod -Uri "http://127.0.0.1:9200/note" -Method Delete | Out-Null
    $aliasBody = @{ actions = @(@{ add = @{ index = $migratedIndex; alias = "note"; is_write_index = $true } }) } | ConvertTo-Json -Depth 5
    Invoke-RestMethod -Uri "http://127.0.0.1:9200/_aliases" -Method Post -ContentType "application/json" -Body $aliasBody | Out-Null

    # 只有在新索引已成为写入目标后，才清理之前因安全校验中止而留下的迁移副本。
    $staleIndices = Invoke-RestMethod -Uri "http://127.0.0.1:9200/_cat/indices/note_migrated_*?format=json"
    foreach ($stale in $staleIndices) {
        if ($stale.index -ne $migratedIndex) {
            Invoke-RestMethod -Uri "http://127.0.0.1:9200/$($stale.index)" -Method Delete | Out-Null
        }
    }
    Write-Host "[OK] 已修复 Elasticsearch note 日期字段映射，并保留 $targetCount 条文档" -ForegroundColor Green
}

# mapping 已存在时 Elasticsearch 不会重新读取 JSON 文件，显式补充可向后兼容的新字段。
$noteMappingPatch = @{ properties = @{ creator_id = @{ type = "long" } } } | ConvertTo-Json -Depth 4
Invoke-RestMethod -Uri "http://127.0.0.1:9200/note/_mapping" -Method Put `
    -ContentType "application/json" -Body $noteMappingPatch | Out-Null

$java = Resolve-CommandPath "java" @("C:\Program Files\Eclipse Adoptium\jdk-17.0.18.8-hotspot\bin\java.exe")
$maven = Resolve-CommandPath "mvn" @()
$node = Resolve-CommandPath "node" @()
$env:JAVA_HOME = Split-Path -Parent (Split-Path -Parent $java)
$env:Path = "$(Split-Path -Parent $java);$env:Path"

if (-not $SkipBuild) {
    Push-Location $projectRoot
    try {
        & $maven -DskipTests package
        if ($LASTEXITCODE -ne 0) { throw "后端 Maven 构建失败" }
    } finally {
        Pop-Location
    }
}

$services = @(
    @{ Name = "distributed-id"; Port = 8085; Jar = "xiaohashu-distributed-id-generator\xiaohashu-distributed-id-generator-biz\target\xiaohashu-distributed-id-generator-biz-0.0.1-SNAPSHOT.jar" },
    @{ Name = "kv"; Port = 8084; Jar = "xiaohashu-kv\xiaohashu-kv-biz\target\xiaohashu-kv-biz-0.0.1-SNAPSHOT.jar" },
    @{ Name = "user"; Port = 8082; Jar = "xiaohashu-user\xiaohashu-user-biz\target\xiaohashu-user-biz-0.0.1-SNAPSHOT.jar" },
    @{ Name = "count"; Port = 8090; Jar = "xiaohashu-count\xiaohashu-count-biz\target\xiaohashu-count-biz-0.0.1-SNAPSHOT.jar" },
    @{ Name = "auth"; Port = 8080; Jar = "xiaohashu-auth\target\xiaohashu-auth-0.0.1-SNAPSHOT.jar" },
    @{ Name = "oss"; Port = 8081; Jar = "xiaohashu-oss\xiaohashu-oss-biz\target\xiaohashu-oss-biz-0.0.1-SNAPSHOT.jar" },
    @{ Name = "relation"; Port = 8087; Jar = "xiaohashu-user-relation\xiaohashu-user-relation-biz\target\xiaohashu-user-relation-biz-0.0.1-SNAPSHOT.jar" },
    @{ Name = "note"; Port = 8086; Jar = "xiaohashu-note\xiaohashu-note-biz\target\xiaohashu-note-biz-0.0.1-SNAPSHOT.jar" },
    @{ Name = "comment"; Port = 8093; Jar = "xiaohashu-comment\xiaohashu-comment-biz\target\xiaohashu-comment-biz-0.0.1-SNAPSHOT.jar" },
    @{ Name = "data-align"; Port = 8091; Jar = "xiaohashu-data-align\target\xiaohashu-data-align-0.0.1-SNAPSHOT.jar" },
    @{ Name = "search"; Port = 8092; Jar = "xiaohashu-search\xiaohashu-search-biz\target\xiaohashu-search-biz-0.0.1-SNAPSHOT.jar" },
    @{ Name = "gateway"; Port = 8000; Jar = "xiaohashu-gateway\target\xiaohashu-gateway-0.0.1-SNAPSHOT.jar" }
)

$previousRecords = @()
if (Test-Path -LiteralPath $stateFile) {
    # Windows PowerShell 5.1 的 ConvertFrom-Json 会把 JSON 数组作为一个整体输出；
    # 先赋值再展开，避免每次重复启动都把整组记录追加多遍。
    $parsedRecords = Get-Content -Raw -LiteralPath $stateFile | ConvertFrom-Json
    $previousRecords = @($parsedRecords | Group-Object Name | ForEach-Object {
        # 若历史文件里已有重复记录，优先保留仍存活的 PID，再由本次启动覆盖为干净状态。
        $alive = $_.Group | Where-Object { Get-Process -Id $_.Pid -ErrorAction SilentlyContinue } | Select-Object -First 1
        if ($alive) { $alive } else { $_.Group | Select-Object -First 1 }
    })
}
$processRecords = @()
foreach ($service in $services) {
    if (Test-Port $service.Port) {
        $previous = $previousRecords | Where-Object { $_.Name -eq $service.Name } | Select-Object -First 1
        if ($previous -and (Get-Process -Id $previous.Pid -ErrorAction SilentlyContinue)) {
            # 允许重复执行启动脚本：由本项目上次启动且仍存活的进程直接复用。
            Write-Host "[OK] $($service.Name) 已在运行，复用端口 $($service.Port)" -ForegroundColor Green
            $processRecords += $previous
            continue
        }
        throw "端口 $($service.Port) 已被其他进程占用，请关闭冲突进程后重试。"
    }
    $jarPath = Join-Path $projectRoot $service.Jar
    if (-not (Test-Path -LiteralPath $jarPath)) { throw "缺少 JAR：$jarPath" }
    $stdout = Join-Path $logDir "$($service.Name).out.log"
    $stderr = Join-Path $logDir "$($service.Name).err.log"
    # Windows PowerShell 会把 ArgumentList 数组重新拼成命令行；JAR 路径含空格时必须显式加引号。
    $quotedJarPath = '"' + $jarPath + '"'
    $process = Start-Process -FilePath $java -ArgumentList @(
        "-Dfile.encoding=UTF-8", "-Xms64m", "-Xmx384m", "-jar", $quotedJarPath
    ) -WorkingDirectory $projectRoot -WindowStyle Hidden -PassThru `
      -RedirectStandardOutput $stdout -RedirectStandardError $stderr
    $processRecords += [pscustomobject]@{ Name = $service.Name; Pid = $process.Id; Port = $service.Port }
    $processRecords | ConvertTo-Json | Set-Content -Encoding UTF8 -LiteralPath $stateFile
    Wait-Port $service.Name $service.Port 120
}
$processRecords | ConvertTo-Json | Set-Content -Encoding UTF8 -LiteralPath $stateFile

# 首次启动或历史 Canal 异常后，按 MySQL 当前有效数据清理并重建搜索索引。
$rebuildResponse = Invoke-RestMethod -Uri "http://127.0.0.1:8092/search/note/document/rebuild/all" `
    -Method Post -ContentType "application/json" -Body "{}"
if (-not $rebuildResponse.success) { throw "Elasticsearch 笔记索引全量重建失败" }
Write-Host "[OK] 已从 MySQL 重建 Elasticsearch 笔记索引，共 $($rebuildResponse.data) 条" -ForegroundColor Green

if (-not $SkipFrontend) {
    $frontendDir = Join-Path $projectRoot "xiaohashu-frontend"
    $viteEntry = Join-Path $frontendDir "node_modules\vite\bin\vite.js"
    if (-not (Test-Path -LiteralPath $viteEntry)) {
        Push-Location $frontendDir
        try {
            & (Resolve-CommandPath "npm" @()) install
            if ($LASTEXITCODE -ne 0) { throw "前端依赖安装失败" }
        } finally {
            Pop-Location
        }
    }
    # Vite 入口同样位于含空格的项目路径中，显式引用可避免 Node 只收到半截路径。
    $quotedViteEntry = '"' + $viteEntry + '"'
    if (Test-Port 5173) {
        $previousFrontend = $previousRecords | Where-Object { $_.Name -eq "frontend" } | Select-Object -First 1
        if (-not $previousFrontend -or -not (Get-Process -Id $previousFrontend.Pid -ErrorAction SilentlyContinue)) {
            throw "端口 5173 已被其他进程占用，请关闭冲突进程后重试。"
        }
        Write-Host "[OK] frontend 已在运行，复用端口 5173" -ForegroundColor Green
        $processRecords += $previousFrontend
    } else {
        $frontendProcess = Start-Process -FilePath $node -ArgumentList @(
            $quotedViteEntry, "--host", "127.0.0.1", "--port", "5173"
        ) -WorkingDirectory $frontendDir -WindowStyle Hidden -PassThru `
          -RedirectStandardOutput (Join-Path $logDir "frontend.out.log") `
          -RedirectStandardError (Join-Path $logDir "frontend.err.log")
        $processRecords += [pscustomobject]@{ Name = "frontend"; Pid = $frontendProcess.Id; Port = 5173 }
        $processRecords | ConvertTo-Json | Set-Content -Encoding UTF8 -LiteralPath $stateFile
        Wait-Port "frontend" 5173 60
    }
}
$processRecords | ConvertTo-Json | Set-Content -Encoding UTF8 -LiteralPath $stateFile

Write-Host ""
Write-Host "小哈书已启动：http://127.0.0.1:5173" -ForegroundColor Cyan
Write-Host "网关地址：http://127.0.0.1:8000"
Write-Host "日志目录：$logDir"
Write-Host "停止命令：powershell -ExecutionPolicy Bypass -File scripts\stop-local.ps1"
