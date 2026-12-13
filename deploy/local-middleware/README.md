# 小哈书本地核心中间件

首次克隆请先按[本地运行说明](../../README-local.md)生成本目录的 Docker Compose 配置。下列命令在本目录执行。

该编排启动小哈书本地运行需要的 Redis、ZooKeeper、Nacos、RocketMQ、Cassandra、Elasticsearch（含 IK 中文分词）、MinIO 和 Canal。

```powershell
docker compose up -d
```

首次执行会下载镜像并构建 Elasticsearch，耗时通常比后续启动长。MySQL 仍使用 Windows
本机的 3306 端口，启动前请确认已准备好 `xiaohashu` 和 `leaf` 两个库，并创建具备
复制权限的 `canal` 用户。

根目录启动脚本会检查并创建命名空间。单独启动 Nacos 时，请确认存在以下命名空间：

```text
命名空间名称：xiaohashu
命名空间 ID：f23f595c-598b-4874-b141-f8bb19e281fb
```

端口包括：Redis 6379、ZooKeeper 2181、Nacos 8848/9848、RocketMQ 9876/10911、
Cassandra 9042、Elasticsearch 9200、MinIO 9000/9001、Canal 11111。

不要同时启动旧的 `redis2`、`cassandra5`、`es7` 或 `minio` 容器，否则会发生端口冲突。
