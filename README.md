# 小哈书 · Xiaohashu

基于 Vue 3 和 Spring Cloud 的前后端分离社区项目。用户可以浏览和发布笔记、搜索内容、评论、点赞、收藏、关注用户，并在个人主页查看笔记与互动数据。

前端通过 `/api` 请求网关。后端按业务拆分服务，使用 MySQL 保存业务数据，Redis 缓存热点数据，Cassandra 存储内容，MinIO 提供对象存储。RocketMQ 处理异步消息，Canal 将 MySQL 的变更同步到 Elasticsearch。

## 本地运行

需要 JDK 17、Maven 3.9+、Node.js 20+、Docker Desktop 和 MySQL 5.7。使用 IDEA 打开根目录的 [pom.xml](pom.xml)，前端项目位于 [xiaohashu-frontend](xiaohashu-frontend/)。

**首次运行前请准备数据库。** 需要已有的 `xiaohashu` 业务库和 `leaf` 发号器库及相应表结构。[docs](docs/) 仅提供部分增量迁移，无法从空库直接初始化。详见[本地运行说明](README-local.md)。

在 Windows PowerShell 中从项目根目录执行：

```powershell
# 首次克隆时根据提示生成本地配置
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\init-local.ps1

# 确认已准备好开发数据库并启动 Docker Desktop 后执行
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\start-local.ps1
```

前端地址为 http://127.0.0.1:5173 ，网关地址为 http://127.0.0.1:8000 。启动脚本会重建本地笔记索引，请使用独立的开发环境。

## 项目结构

| 目录或模块 | 职责 |
| --- | --- |
| [xiaohashu-frontend](xiaohashu-frontend/) | Vue 3、Vite、Pinia、Tailwind CSS |
| [xiaohashu-gateway](xiaohashu-gateway/) · [xiaohashu-auth](xiaohashu-auth/) | 请求路由、鉴权、登录和验证码 |
| [xiaohashu-user](xiaohashu-user/) · [xiaohashu-user-relation](xiaohashu-user-relation/) | 用户资料、关注和粉丝关系 |
| [xiaohashu-note](xiaohashu-note/) · [xiaohashu-comment](xiaohashu-comment/) | 笔记及评论 |
| [xiaohashu-count](xiaohashu-count/) · [xiaohashu-data-align](xiaohashu-data-align/) | 互动计数、数据对齐 |
| [xiaohashu-search](xiaohashu-search/) | 搜索、索引更新和同步 |
| [xiaohashu-oss](xiaohashu-oss/) · [xiaohashu-kv](xiaohashu-kv/) | 文件存储、笔记与评论内容存储 |
| [xiaohashu-distributed-id-generator](xiaohashu-distributed-id-generator/) · [xiaohashu-framework](xiaohashu-framework/) | 分布式 ID 和公共组件 |
| [deploy](deploy/) · [docker](docker/) | 中间件编排、搜索索引及同步任务 |
| [config-templates](config-templates/) · [scripts](scripts/) | 配置模板、本地初始化和运维脚本 |

## 配置管理

服务共享的配置结构保存在 `config-templates/` 中。初始化脚本会在对应目录生成开发配置。修改配置结构时，请同步更新模板，避免提交真实密码、云服务密钥或个人测试数据。构建产物、依赖目录、IDE 设置和运行日志均由 [.gitignore](.gitignore) 排除。
