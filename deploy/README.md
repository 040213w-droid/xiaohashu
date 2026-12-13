# 小哈书辅助部署配置

## FRP 内网穿透

1. 公网服务器复制 `frps.toml.example` 为 `frps.toml`，替换密码和随机 token。
2. 本地电脑复制 `frpc.toml.example` 为 `frpc.toml`，填写公网 IP，并使用相同 token。
3. 公网服务器开放 TCP 7000、7500、8000；7500 建议只允许管理员 IP。
4. 服务端、客户端分别使用对应 compose 文件启动。

## Sentinel

1. 在 `deploy/sentinel` 执行 `docker compose up -d`，访问 `http://127.0.0.1:8060`。
2. 将 `docs/sentinel-count-flow-rules.json` 发布到 Nacos，Data ID 为 `sentinel-count`、Group 为 `DEFAULT_GROUP`、类型为 JSON。
3. 启动计数服务并请求一次计数接口后，即可在控制台看到资源与实时指标。
