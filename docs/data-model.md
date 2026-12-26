# 数据模型

> **实现状态提示（2026-12）**：基线 DDL 已改为
> [`schema.sql`](../guild-server-community/src/main/resources/schema.sql)，不是 R2DBC 迁移器：
> `guild_commission` 以 `commission_id` 为主键；新增 `guild_commission_event`（含 downlink 列）、
> `guild_commission_snapshot`、`guild_commission_message`、`guild_commission_attachment`；
> `guild_blob` 改为全局 digest；`guild_event`、`guild_delivery`、`guild_nonce` 已移除。
> 本文其余章节待同步。

基线 DDL 在
[`V001__baseline.sql`](../guild-server-community/src/main/resources/db/migration/V001__baseline.sql)。
本文解释表之间的关系、状态机、保留策略和迁移约定。

## 1. ER 图

```mermaid
erDiagram
    GUILD_NODE ||--o{ GUILD_WORKSPACE : exposes
    GUILD_NODE ||--o{ GUILD_COMMISSION : originates
    GUILD_NODE ||--o{ GUILD_COMMISSION : executes
    GUILD_COMMISSION ||--o{ GUILD_COMMISSION_ROUND : has
    GUILD_COMMISSION ||--o{ GUILD_EVENT : emits
    GUILD_NODE ||--o{ GUILD_BLOB : owns
    GUILD_NODE ||--o{ GUILD_NONCE : authenticates

    GUILD_NODE {
        bigint id PK
        varchar node_id UK
        varchar display_name
        varchar endpoint_url
        varchar public_key
        varchar key_fingerprint UK
        boolean role_origin
        boolean role_worker
        boolean enabled
        varchar link_state
        timestamp last_seen_at
    }
    GUILD_WORKSPACE {
        bigint id PK
        varchar node_id
        varchar remote_id
        varchar title
        timestamp last_seen_at
    }
    GUILD_COMMISSION {
        varchar origin_node_id PK
        varchar id PK
        varchar target_node_id
        varchar target_workspace_id
        varchar status
        int round_no
        varchar request_hash
    }
    GUILD_COMMISSION_ROUND {
        varchar origin_node_id PK
        varchar commission_id PK
        int round_no PK
        varchar state
        varchar outcome
        varchar summary
    }
    GUILD_EVENT {
        bigint id PK
        varchar origin_node_id
        varchar commission_id
        varchar event_key UK
        varchar payload_json
    }
    GUILD_BLOB {
        varchar owner_node_id PK
        varchar digest PK
        bigint byte_size
        varchar relative_path
    }
    GUILD_NONCE {
        varchar nonce PK
        varchar node_id
        timestamp expires_at
    }
```

## 2. 表职责

### `guild_node`

节点目录，既是信任库也是路由表。

| 列 | 说明 |
|---|---|
| `id` | 自增内部主键，不对外暴露 |
| `node_id` | 协议里的 `X-Guild-Node` / `control.nodeId`，唯一且不可变 |
| `display_name` | 人类可读名，可改 |
| `endpoint_url` | Guild Server 出站地址；为空表示只入站（例如纯 questClient 节点） |
| `public_key` | base64url SPKI DER；私钥永不入库 |
| `key_fingerprint` | SHA-256(base64url)，唯一；轮换时先更新这里 |
| `role_origin` | 允许调用 `/commissions/publish` 发布 |
| `role_worker` | 允许被转发、出现在 `/availableNodes` |
| `enabled` | 禁用后所有入站 401、出站链路停止；不删历史 |
| `link_state` | `UNKNOWN` / `ONLINE` / `OFFLINE` / `DISABLED`，运行态 |
| `protocol_version` | 最近一次注册 / `ready` 报告的版本 |
| `description` | 节点自由文本描述，仅用于展示 |
| `last_seen_at` | 最近一次成功入站请求或链路心跳 |
| `last_error` | 最近一次链路/转发失败原因，截断到 2 KiB |

`role_origin` 与 `role_worker` 可以同时为真。Guild Server 自身不插入这张表，避免把自己当 worker。

### `guild_workspace`

节点暴露的工作区快照。`id` 是自增内部主键，不对外暴露；`(node_id, remote_id)`
是唯一自然键，`remote_id` 是目标节点内部 workspace id，也是对外的 `Workspace.id`。
更新按自然键，删除只能按主键 `id`。

- 每次 `POST /availableNodes` 查询/注册同步成功后做差异 upsert，并删除本轮未出现的行（节点撤销暴露）。
- 节点离线时保留快照，但 `/availableNodes` 只返回在线节点；管理员可查全量。
- `title` 只用于展示，不参与路由。

### `guild_group` / `guild_group_member`

ACL 受众组。组本身不含执行节点池语义；`guild_commission.group_id` 指向它。

| 表 | 列 | 说明 |
|---|---|---|
| `guild_group` | `id` | 组 id |
| | `name` / `description` | 展示信息 |
| `guild_group_member` | `group_id` / `node_id` | 组成员；只决定 ACL，不决定路由 |

### `guild_commission`

委托主表。主键是 `(origin_node_id, id)`，因为 `commissionId` 只保证在 questClient 节点内唯一。

| 列 | 说明 |
|---|---|
| `origin_node_id` | 谁发布；决定谁能查询/追加，也是 SSE 过滤键 |
| `id` | Guild Server 生成的 `q-xxxxxxxx`；调用方不提供，发布响应里返回 |
| `target_node_id` | 路由到的 worker |
| `target_workspace_id` | worker 内部 workspace id；与 `target_node_id` 独立存储 |
| `group_id` | 解析后的有效 ACL 组；请求可省略，服务端填 owner 的主 group |
| `access_mode` | 任务 ACL，三位八进制字符串，默认 `750` |
| `title` | 展示标题 |
| `commission_text` | 需求正文，原样保存，用于重试与审计 |
| `requested_sandbox_permission` | questClient 请求的 preset，可为空 |
| `granted_sandbox_permission` | 目标节点实际授予的 preset，可为空 |
| `status` | 内部状态机，见下 |
| `round_no` | 当前轮次，从 1 开始 |
| `request_hash` | Guild Server 计算的幂等哈希（十六进制 SHA-256） |
| `client_json` | 原始 questClient（节点、会话、展示信息）；转发时由 Guild Server 按认证 principal 填入 |
| `guild_json` | guild-server（Guild Server）信息；转发时由 Guild Server 填写，用于标识中继方 |
| `last_error` | 最近一次失败原因，截断 |
| `lock_version` | 乐观锁 |

索引：

- `(target_node_id, status)`：按节点对账；
- `(origin_node_id, updated_at)`：questClient 列表；
- `(status, updated_at)`：清理/对账扫描；

### `guild_commission_round`

一轮一行。报告只属于轮次，不覆写历史：`guild_append` 开第 N+1 轮后，第 N 轮的摘要
仍然可查。

| 列 | 说明 |
|---|---|
| `state` | `OPEN` / `COMPLETED` / `DECLINED` |
| `outcome` | wire 的 `completed` / `declined`，未报告时为空 |
| `summary` | 报告摘要，原样保存 |
| `artifacts_json` | 产物引用数组 `{file, description?}`，保留原始顺序；`file` 指向同一报告 `files_json` 的下标 |
| `files_json` | 同一报告的文件描述符数组（`digest`/`name`/`bytes`），不落盘，Guild Server 不保存文件本体 |
| `opened_at` / `closed_at` / `reported_at` | 时间线 |

约束：同一 `(origin, commission, round)` 只有一行；`round_no > 0`；`outcome` 只在
`COMPLETED`/`DECLINED` 时非空（应用层保证，DDL 只允许两个值或 NULL）。

### `guild_event`

SSE 的持久事实。事件只增不改。

- `event_key` 唯一，例如 `commission.reported:winbox:q-1a2b3c4d:1`；重复推送被唯一键丢弃。
- `payload_json` 是完整的 wire 事件，避免读取时再拼装。
- `id` 自增，作为 SSE 的 `id:` 和 `Last-Event-ID` 游标。
- `expires_at` 默认 7 天，定时删除；删除不影响 `guild_commission_round` 里的报告事实。

### `guild_blob`

内容寻址文件元数据，服务 publish/append/report 引用的 `files`。

- 字节在 `guild.blobs.directory` 下，按 owner 隔离；主键 `(owner_node_id, digest)`。
- `relative_path` 例如 `winbox/ab/abcdef…`；读取时做规范化并拒绝 `..`。
- 生命周期：上传 → 校验 SHA-256 落盘 → 转发前推给目标节点 / 授权下载 → 到期清理。
- `expires_at` 到期由清理任务删除行和文件；被引用的 blob 在 TTL 内保留。
- 上传先写临时文件、校验 SHA-256、再 `ATOMIC_MOVE`；失败不留半文件。
- 有读权限的一方通过 `GET /commissions/{commissionId}/blobs/{digest}` 拉取；`artifacts` 只保存
  指向同一报告 `files` 的下标引用。

### `guild_nonce`

防重放。`nonce` 主键；插入冲突即拒绝请求。`expires_at` 默认 10 分钟，定时清理。
数据库写失败时认证失败（fail closed），不允许跳过。

## 3. 状态机

```text
                 forward ok
ACCEPTED ─────────────────────▶ DISPATCHED ───┐
    │                                │         │ target reports
    │ forward fails                  │         ▼
    ▼                                │    IN_PROGRESS ──report──▶ COMPLETED
 FAILED ◀────────────────────────────┘         │                └▶ DECLINED
    ▲                                          │
    │ reconcile: target has no commission
    └──────────────────────────────────────────┴──────▶ FAILED
```

| 内部状态 | wire `status` | 含义 |
|---|---|---|
| `ACCEPTED` | `in_progress` | 已落台账，尚未确认目标已接单 |
| `DISPATCHED` | `in_progress` | 目标已接受，等待报告 |
| `IN_PROGRESS` | `in_progress` | 目标会话已确认，等待报告 |
| `COMPLETED` | `completed` | 当前轮已报告完成 |
| `DECLINED` | `declined` | 当前轮被目标拒绝 |
| `FAILED` | 错误响应 | 转发失败；可按同请求内容重试（重新发布会得到新的 commissionId） |

`ACCEPTED` 和 `DISPATCHED` 在 wire 上都是 `in_progress`，因为插件只理解三种状态。
`FAILED` 不出现在查询的成功响应里：`POST /commissions` 对不属于调用方的 id 返回项级
`not-found`，其余失败由 Guild Server 的 `last_error` 和管理面提供细节。

轮次状态机：

```text
OPEN ──report completed──▶ COMPLETED
  │
  └──report declined────▶ DECLINED
```

没有 `CANCELLED`：插件不提供取消委托的能力，轮次只会以完成或拒绝收尾。

`append` 只允许在 `COMPLETED`/`DECLINED` 之后开新一轮，或在 `OPEN` 时
作为 steering 投递（不增加轮次）。这与插件的 `guild_append` 语义一致。

## 4. 不变量

1. 一条 commission 只对应目标节点上的一个 commissionSession；这个映射由目标节点自己维护，Guild Server 不存 session id。
2. 一个 `(target_node_id, commission_id)` 只能对应一条 commission：目标节点的台账只按 commissionId
   索引，不区分 origin。`commissionId` 由 Guild Server 生成并带 origin 前缀/随机段，跨 origin 不会碰撞。
3. 一个 commission 的 `round_no` 等于 `guild_commission_round` 中最大的 `round_no`。
4. 每轮最多一条报告；重复报告幂等。
5. 事件必须能通过 `(origin_node_id, commission_id)` 找到 commission；事件不孤立存在。
6. 附件的 `digest` 与文件内容的 SHA-256 必须一致；不一致视为损坏并删除。
   Guild Server 不保存产物，因此不存在「产物必须可取回」这类不变量。
7. 节点被删除时级联删除其工作区、nonce、blob 元数据；commission 的 origin 级联，target
   外键不带级联，防止误删历史（需先迁移/归档）。

## 5. 保留与清理

| 数据 | 默认保留 | 清理方式 |
|---|---|---|
| `guild_event` | 7 天 | 每小时后台上限批量删除 |
| `guild_blob` | 7 天 | 删除行 + 文件；启动时跑一次 |
| `guild_nonce` | 10 分钟 | 每 5 分钟删除过期 |
| `guild_commission` / `round` | 不自动删除 | 管理面导出/归档；企业版按租户策略 |
| `guild_node` / `workspace` | 不自动删除 | 管理员禁用/删除 |

保留期可配（`guild.control.event-retention`、`guild.blobs.retention`）。清理任务必须
可重入、可并发安全（按主键批量删，失败下一轮重试）。

## 6. 迁移

- 命名：`V<三位数字>__<snake_case>.sql`，例如 `V002__add_acl.sql`。
- 启动时：
  1. 确保 `guild_schema_history(version, description, script, checksum, installed_at, execution_ms, success)` 存在；
  2. 按版本号排序，跳过已成功版本；
  3. 已应用脚本的 checksum 不一致 → 启动失败（防止有人改历史脚本）；
  4. 未应用脚本在事务中执行（H2 的 DDL 事务能力有限，失败时记录 `success=false` 并停止启动）；
  5. 写历史行。
- 不使用 Flyway/Liquibase：社区版只有 H2 + R2DBC，引入 JDBC 迁移器会打开第二个
  H2 连接路径；企业版在外部数据库上使用成熟迁移工具。
- 回滚：不写 down migration。升级前备份数据目录；回滚 = 恢复备份 + 回退镜像。
- 兼容窗口：新代码必须能读旧 schema（至少一个版本），迁移失败时不启动，绝不“半迁移
  先跑”。

## 7. 隐私与安全

- `commission_text`、`summary`、`artifacts_json` 可能包含业务敏感信息；数据卷必须加密/限权。
- 不存 token、私钥、签名；`public_key` 可以公开。
- 日志只引用 `(origin_node_id, commission_id, round)`，不打印正文。
- 删除节点不会立即删除历史 commission（target 外键限制）；需要管理员显式清理或归档，
  避免误删审计证据。
