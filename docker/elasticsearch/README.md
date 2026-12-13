# Elasticsearch 与 Logstash 索引初始化

本目录对应教程第 20～22 章，包含笔记/用户索引 mapping、Logstash JDBC 全量与增量同步配置。

## 1. 创建索引

确保 Elasticsearch 7.3.0 已安装 IK 分词插件，然后执行：

```powershell
curl.exe -X PUT "http://127.0.0.1:9200/note" -H "Content-Type: application/json" --data-binary "@index/note-index.json"
curl.exe -X PUT "http://127.0.0.1:9200/user" -H "Content-Type: application/json" --data-binary "@index/user-index.json"
```

教程第 21.6 节的同义词实验使用独立 `note2` 索引，避免改动正式 `note` 索引：

```powershell
curl.exe -X PUT "http://127.0.0.1:9200/note2" -H "Content-Type: application/json" --data-binary "@index/note2-synonym-index.json"
```

## 2. 配置 Logstash 环境变量

以下示例从项目根目录执行。密码只保存在当前终端，不写入仓库：

```powershell
$env:MYSQL_CONNECTOR_JAR = "C:/tools/mysql-connector-j.jar"
$env:MYSQL_PASSWORD = (Get-Credential -UserName root -Message "MySQL").GetNetworkCredential().Password
$env:MYSQL_JDBC_URL = "jdbc:mysql://127.0.0.1:3306/xiaohashu"
$env:ELASTICSEARCH_URL = "http://127.0.0.1:9200"

$base = (Resolve-Path ".\docker\logstash\config\mysql").Path
$env:LOGSTASH_NOTE_FULL_SQL = "$base\sync-es-note-index\jdbc-full.sql"
$env:LOGSTASH_NOTE_INCREMENTAL_SQL = "$base\sync-es-note-index\jdbc-incremental.sql"
$env:LOGSTASH_NOTE_LAST_RUN = "$base\sync-es-note-index\last_run_time"
$env:LOGSTASH_USER_FULL_SQL = "$base\sync-es-user-index\jdbc-full.sql"
$env:LOGSTASH_USER_INCREMENTAL_SQL = "$base\sync-es-user-index\jdbc-incremental.sql"
$env:LOGSTASH_USER_LAST_RUN = "$base\sync-es-user-index\last_run_time"
```

## 3. 执行同步

首次初始化分别运行两个全量任务；后续运行增量任务。不要让同一索引的全量与增量任务同时运行。

```powershell
# 笔记全量 / 增量（二选一）
logstash.bat -f .\docker\logstash\config\mysql\sync-es-note-index\jdbc-full.conf
logstash.bat -f .\docker\logstash\config\mysql\sync-es-note-index\jdbc-incremental.conf

# 用户全量 / 增量（二选一）
logstash.bat -f .\docker\logstash\config\mysql\sync-es-user-index\jdbc-full.conf
logstash.bat -f .\docker\logstash\config\mysql\sync-es-user-index\jdbc-incremental.conf
```

实时业务字段由 Canal 同步；点赞、收藏、粉丝、发布数等高频计数由数据对齐服务定期调用搜索服务重建文档。
