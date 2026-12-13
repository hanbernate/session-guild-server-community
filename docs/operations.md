# 运维

## 1. 数据目录

容器内唯一可写目录是 `/var/lib/guild`（可用 `GUILD_DATA_DIR` 改）：

```text
/var/lib/guild/
├── db/
│   ├── guild.mv.db          # H2 主文件
│   └── guild.trace.db       # 仅异常时出现
├── keys/
│   ├── node-key.pem         # Hub 私钥，0600，首次启动生成
│   └── node-key.pub         # Hub 公钥，base64url SPKI
├── blobs/
│   └── <ownerNodeId>/<aa>/<sha256>…
└── tmp/                     # 上传临时文件；不要依赖 /tmp
```

- 用命名卷时 Docker 会把镜像里的目录所有权复制给新卷（10001:10001）。
- 用 bind mount 时先执行 `sudo chown -R 10001:10001 /srv/guild`。
- 不要把数据目录放在 NFS 上跑 H2；H2 的文件锁和 `ATOMIC_MOVE` 依赖本地文件系统。

## 2. 配置

配置优先级：命令行 > 环境变量 > `application.yml` > 代码默认值。所有路径都基于
`GUILD_DATA_DIR`。

| 环境变量 | 默认 | 说明 |
|---|---|---|
| `GUILD_DATA_DIR` | `/var/lib/guild` | 数据根目录 |
| `GUILD_HTTP_PORT` | `8080` | 监听端口 |
| `GUILD_NODE_ID` | `guild-hub` | Hub 节点 id，写入签名头 |
| `GUILD_NODE_NAME` | `公会服务` | 展示名 |
| `GUILD_NODE_KEY_FILE` | `${GUILD_DATA_DIR}/keys/node-key.pem` | Hub 私钥路径 |
| `GUILD_BLOB_DIR` | `${GUILD_DATA_DIR}/blobs` | blob 根目录 |
| `GUILD_ADMIN_TOKEN` | 空 | 非空才启用管理面；空 = 关闭 |
| `SPRING_CONFIG_ADDITIONAL_LOCATION` | — | 额外配置目录，例如 `optional:file:/etc/guild/` |
| `TZ` | `Asia/Shanghai` | 仅影响日志显示；业务时间统一 UTC |

常用 `guild.*` 配置：

| 键 | 默认 | 说明 |
|---|---|---|
| `guild.control.path` | `/guild-remote/v1` | 控制面前缀 |
| `guild.control.max-body-bytes` | `2MB` | JSON 请求体上限 |
| `guild.control.max-file-bytes` | `64MB` | 单文件上限 |
| `guild.control.max-files-per-set` | `100` | 单次文件数上限 |
| `guild.control.max-file-set-bytes` | `256MB` | 单次文件总量上限 |
| `guild.control.timestamp-skew` | `5m` | 签名时间窗 |
| `guild.control.nonce-ttl` | `10m` | nonce 保留期 |
| `guild.control.event-retention` | `7d` | SSE 事件保留期 |
| `guild.relay.connect-timeout` | `5s` | 到节点建连超时 |
| `guild.relay.request-timeout` | `30s` | 到节点请求超时 |
| `guild.relay.node-reconcile-interval` | `30s` | 工作区/状态对账周期 |
| `guild.relay.node-offline-after` | `90s` | 超过则标 OFFLINE |
| `guild.blobs.retention` | `7d` | blob 保留期 |
| `guild.nodes[]` | 空 | 静态节点目录 |

生成随机管理员 token：

```bash
openssl rand -base64 32
```

### 2.1 节点目录

`guild.nodes[]` 的字段：

```yaml
guild:
  nodes:
    - id: winbox                 # 必须等于节点 control.nodeId
      name: 渲染机
      url: http://192.168.0.16:3080
      public-key: MCowBQYDK2VwAyEA…   # 节点 node-key.pub 的内容
      origin: true               # 允许发布到 Hub
      worker: true               # 允许被 Hub 转发
      enabled: true
```

- `url` 为空表示只入站（纯发起节点）。
- 公钥也可以从文件读（后续配置项 `public-key-file`）；当前示例只支持内联。
- id、URL、公钥变化需要重启或调用管理面（管理面未实现前只能重启）。
- 从配置里删掉一个节点只会把它标为 `DISABLED`，不会删除历史委托；需要清理时走管理面/
  数据归档。
- 校验规则：id 匹配 `^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$`（**不能含冒号或斜杠**，
  目标节点的 blob 命名空间只接受这个字符集）；URL 只允许 `http/https`；不允许把 URL
  指向 Hub 自己。
- workspace 的 remoteId 需匹配 `^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$`；DSH 的 UUID
  满足，含 `/` 的工作区会被过滤。

## 3. 启动与停止

### 3.1 Docker Compose

```bash
cp .env.example .env
# 编辑 .env

# 可选：静态节点目录
cp deploy/nodes.example.yml deploy/nodes.yml
# 编辑 deploy/nodes.yml，然后在 compose.yaml 里取消该挂载的注释：
#   - ./deploy/nodes.yml:/etc/guild/application.yml:ro

docker compose up -d --build
docker compose logs -f guild
curl -s http://127.0.0.1:8080/actuator/health | jq
curl -s http://127.0.0.1:8080/guild-remote/v1/identity | jq
```

Compose 默认只绑定 `127.0.0.1`。需要局域网访问时：

```bash
GUILD_HTTP_BIND=0.0.0.0 docker compose up -d
```

并确保前面有 TLS 反向代理和网络 ACL；不要直接把 8080 暴露到公网。

### 3.2 直接运行 jar

先创建数据目录；H2 不会自动创建父目录：

```bash
mkdir -p /srv/guild/{db,keys,blobs,tmp}
chmod 700 /srv/guild/keys

java -jar guild-server-community/build/libs/guild-server-community.jar \
  --server.port=8080 \
  --guild.data-dir=/srv/guild
```

### 3.3 停止

`docker compose stop` 发送 SIGTERM；Spring Boot 优雅停机（`server.shutdown=graceful`）
会给在途请求最多 30 秒。H2 随连接池关闭刷盘。不要用 `kill -9`，除非接受从备份恢复。

## 4. 备份与恢复

H2 的文件在运行中复制可能不一致。社区版采用**停机备份**：

```bash
# 1. 停服务（优雅）
docker compose stop

# 2. 打包数据卷
docker run --rm \
  -v guild-server-community-data:/data:ro \
  -v "$PWD/backups":/backup \
  alpine:3.20 \
  tar czf /backup/guild-$(date +%Y%m%d-%H%M%S).tgz -C /data .

# 3. 启动
docker compose start
```

恢复：

```bash
docker compose stop
docker run --rm \
  -v guild-server-community-data:/data \
  -v "$PWD/backups":/backup \
  alpine:3.20 \
  sh -c 'rm -rf /data/* && tar xzf /backup/guild-YYYYMMDD-HHMMSS.tgz -C /data && chown -R 10001:10001 /data'
docker compose start
```

更严格的环境用 LVM/ZFS 快照在停机后做块级备份；备份里包含 Hub 私钥和委托正文，
必须加密存放。

## 5. 密钥轮换

### 5.1 Hub 私钥

1. 停服务；
2. 备份并移走 `keys/node-key.pem` 与 `node-key.pub`；
3. 启动，Hub 生成新密钥；
4. 读取新 `node-key.pub`（或 `GET /identity`）；
5. 更新所有节点 `control.peers[]` 里 Hub 的 `publicKey`；
6. 更新所有节点配置后，再让节点重连/重启。

旧 Hub 公钥在节点侧删除前，旧请求仍可能被接受；先撤销再删密钥更安全。

### 5.2 节点密钥

1. 在节点上生成/轮换 `node-key.pem`；
2. 把新的 `node-key.pub` 写进 Hub 的 `guild.nodes[].public-key`；
3. 重启 Hub（或管理面更新）；
4. 节点重新建立 SSE 链路。

失败表现：Hub 入站返回 401 `key fingerprint does not match`；节点出站被 Hub 拒绝时
不会自动重试到成功，需要修配置后重启链路。

## 6. 升级

```bash
# 1. 备份（见上）
# 2. 拉新镜像 / 构建
docker compose build --pull
# 3. 启动；迁移在启动时自动执行
docker compose up -d
# 4. 看启动日志和健康
docker compose logs --tail=100 guild
curl -s http://127.0.0.1:8080/actuator/health | jq
```

- 迁移失败会拒绝启动；看日志里的 `V###` 和 SQL 错误，修复后重启。
- 回滚 = 停服务、恢复备份、回退镜像 tag；不写 down migration。
- 升级前确认 `guild-api` 版本与插件兼容；wire v1 不做破坏性变更。

## 7. 健康与指标

| 端点 | 用途 |
|---|---|
| `GET /actuator/health` | 容器/负载均衡健康检查（含 DB、磁盘） |
| `GET /actuator/health/liveness` | 进程存活 |
| `GET /actuator/health/readiness` | 可接流量 |
| `GET /actuator/metrics` | Micrometer 指标 |
| `GET /actuator/prometheus` | Prometheus 抓取 |
| `GET /guild-remote/v1/health` | 基础探活（需要节点签名；不用于判定远端节点可用性） |
| `GET /guild-remote/v1/identity` | Hub 公钥/协议/能力（公开） |

建议告警：

- `guild_node` 在线数低于预期；
- 5xx 比例、`guild_relay_requests_total{result="error"}`；
- SSE 重连次数持续上升；
- 数据目录使用率 > 80%；
- H2 文件所在磁盘 IO 等待异常；
- `guild_nonce` / `guild_event` 清理任务失败。

## 8. 故障排查

| 现象 | 优先检查 |
|---|---|
| 节点调用 Hub 返回 401 | `X-Guild-Node` 是否在 `guild.nodes`；公钥是否与节点 `node-key.pub` 一致；时钟是否 ±5 分钟；nonce 是否重复 |
| Hub 调用节点返回 401 | 节点 `control.peers[]` 是否登记 Hub 公钥；节点 `control.auth` 是否为 `ed25519`；Hub 时钟 |
| publish 返回 502 | 目标 `url` 是否可达；目标 `control.enabled`；防火墙；Hub 到目标的签名是否被接受 |
| publish 返回 409 conflict | 同 questId 内容变了；换 questId 或清理旧台账 |
| 工作区列表为空 | 目标节点是否在线；`role_worker` 是否为 true；目标 `allowedWorkspaces` 是否暴露 |
| SSE 频繁断 | 反向代理读超时/缓冲；`X-Accel-Buffering: no`；心跳是否被代理吞掉 |
| H2 `Database may be already in use` | 是否有第二个进程/容器挂同一数据目录；不要双实例 |
| 启动报 migration checksum | 有人改了已应用的 `V###` 脚本；恢复原脚本或从备份重建 |
| 磁盘满 | 清理过期 blob/event；调大卷；检查报告文件是否异常大 |
| 容器启动即退出 | 看 `docker compose logs`；数据目录权限是否为 10001；密钥文件是否可读 |

## 9. 安全清单

- [ ] 公网入口有 TLS；Hub 只监听内网/回环。
- [ ] 防火墙只放行反向代理到 Hub，以及 Hub 到节点控制端口。
- [ ] `GUILD_ADMIN_TOKEN` 强随机；管理面不暴露公网。
- [ ] 数据卷加密（LUKS/云盘加密），备份加密。
- [ ] 节点私钥 0600；Hub 私钥 0600；不要把密钥打进镜像。
- [ ] 日志不包含 quest 正文、summary、token、签名。
- [ ] 限制 `guild.nodes[]` 的修改权限；节点 URL 是受信配置，不是用户输入。
- [ ] 定期轮换节点密钥；撤销离开的节点（`enabled=false`，再删）。
- [ ] 监控 401/403 突增、SSE 重连、磁盘和 H2 文件大小。
