# 小哈书本地运行说明

[返回项目首页](README.md) · [前端开发](xiaohashu-frontend/README.md) · [中间件](deploy/local-middleware/README.md)

## 1. 准备开发环境

在 Windows 10/11 上安装 JDK 17、Maven 3.9+、Node.js 20+、Docker Desktop 和 MySQL 5.7。确认 PowerShell 能找到 `java`、`mvn`、`node`、`npm` 和 `docker`。下文命令均从仓库根目录执行。

- MySQL 在 `127.0.0.1:3306` 运行。先自行准备 `xiaohashu` 和 `leaf` 库、业务表及发号器需要的数据。业务账号需要能访问这两个库。
- [评论迁移](docs/chapter24-25-comment-migration.sql)和[笔记索引迁移](docs/chapter26-28-migration.sql)基于已有表结构。执行前先核对列和索引是否已存在。
- Canal 通过 Docker 访问宿主机 MySQL。为它准备名为 `canal` 的独立账号，允许开发容器连接，授予所需的查询和复制权限。在 MySQL 检查下列变量，预期为 `ON` 和 `ROW`。

```sql
SHOW VARIABLES LIKE 'log_bin';
SHOW VARIABLES LIKE 'binlog_format';
```

## 2. 配置新副本

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\init-local.ps1 -MysqlUser root
```

将 `root` 换成你的业务账号。依次输入该账号和 MySQL 中 `canal` 账号的密码。脚本也支持从当前进程的 `XHS_MYSQL_PASSWORD` 和 `XHS_CANAL_DB_PASSWORD` 读取。两者均不需要写入版本库。

脚本按 [config-templates](config-templates/) 内的相对路径去掉 `.example` 后缀，生成本机配置。Redis、MinIO、Druid 控制台和 Nacos 使用随机生成的本地值。若已生成全部配置，重复执行不会覆盖文件。若仅有部分配置，脚本会停止，避免混用两组密码。

- 生成文件中含本地明文凭据，已加入 Git 忽略规则。仅在开发环境使用，勿分享整个工作目录或构建出的 JAR。
- 若复用原有 Redis 或 MinIO，需将相关服务和测试脚本的本机配置调整为现有实例的凭据。新生成的 Compose 配置将宿主机端口绑定到本机。
- 使用阿里云短信或 OSS 时，在服务启动前设置 `ALIYUN_ACCESS_KEY_ID` 和 `ALIYUN_ACCESS_KEY_SECRET`。默认值仅用于占位。使用自定义 Canal 客户端密码时设置 `CANAL_CLIENT_PASSWORD`，它与 Canal 读取 MySQL 的密码用途不同。
- XXL-JOB 默认关闭。启用前需部署调度中心，调整 `xiaohashu-data-align` 的开发配置并设置 `XXL_JOB_ACCESS_TOKEN`。

## 3. 启动、检查与停止

先启动 MySQL 和 Docker Desktop。脚本会尝试复用已有容器及端口，初始化中间件、注册命名空间、构建 Maven 模块、启动服务和前端，并重建笔记搜索索引。只在专用开发环境执行，避免影响已有 Elasticsearch 数据。

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\start-local.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\check-local.ps1
```

访问 http://127.0.0.1:5173 。Vite 会将 `/api` 转发至 `http://127.0.0.1:8000`。接口异常时，查看 `.xiaohashu-runtime/logs` 下的网关和对应服务日志。在 Nacos 的 `xiaohashu` 命名空间检查 11 个后端服务及网关的注册状态。

手动启动时，先启动中间件，再启动 Distributed ID、KV、User、Count，然后启动 Auth、OSS、Relation、Note、Comment、Data Align、Search，最后启动 Gateway 和前端。

```powershell
# 停止前后端进程
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\stop-local.ps1

# 仅在需要时停止本项目 Compose 中间件
docker compose -f .\deploy\local-middleware\docker-compose.yml down
```

## 4. 可选的端到端测试

初始化后会生成 `scripts/e2e-smoke.ps1`。仅使用隔离的测试库和专用测试账号。脚本会写入测试数据、清理记录并调整计数，运行前确认测试账号 ID 和手机号匹配，且本机已安装 MySQL 命令行客户端。

```powershell
$id = Read-Host '测试用户 ID'
$phone = Read-Host '测试手机号'
.\scripts\e2e-smoke.ps1 -TestUserId $id -TestPhone $phone
```

检查输出中的 `E2E_RESULT=PASS` 和 `E2E_CLEANUP=PASS`，分别确认业务流程与清理步骤通过。
