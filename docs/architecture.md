# 架构

本文描述社区版公会服务（Guild Hub）的运行时结构、模块边界和一致性规则。协议细节见
[protocol.md](protocol.md)，表结构见 [data-model.md](data-model.md)。

## 1. 目标与非目标

**目标**

1. 让现有 `dsh-session-guild` 插件不改代码就能把 Hub 当成一个远端 peer：
   发现工作区、发布委托、追加、恢复、取消、收报告、传文件。
2. 把“哪台机器能接哪个工作区”的发现从手工配置收敛到 Hub 的节点目录。
3. 保存可对账的委托台账：即使发起端断线、Hub 重启或 SSE 断开，也能从状态接口补齐。
4. 单机可部署：一个 jar、一个 Docker 镜像、一个外挂数据目录。
5. 与企业版共享 `guild-api`：换数据库、换鉴权、换部署形态时线协议不变。

**非目标**

- 不执行委托，不创建 DSH Session；执行永远发生在目标 DSH 节点。
- 不做跨节点分布式事务。单实例 + 幂等键 + 对账是社区版的边界。
- 不提供端到端加密。签名只保证身份与完整性，正文机密性依赖 TLS/VPN。
- 社区版不做多租户、计费、评价、竞价撮合；这些属于企业版或后续版本。
- 不在 v1 做“目标离线时先接受、上线再投递”的异步队列。发布必须同步到达目标节点，
  否则明确失败；离线队列在后续切片中单独设计。

## 2. 角色与拓扑

```mermaid
flowchart TB
    subgraph Origin["发起侧"]
        O["DSH 节点 A<br/>插件 peers[].url = Hub"]
    end
    subgraph Hub["Guild Hub（本服务）"]
        C["控制面<br/>/guild-remote/v1"]
        R["中继器<br/>NodeLink / Relay"]
        L[("台账<br/>H2")]
        S[("Blob 存储<br/>数据目录")]
    end
    subgraph Worker["受托侧"]
        W["DSH 节点 B<br/>control.enabled"]
    end
    O -->|"1. 签名 publish"| C
    C -->|"2. 校验 + 落台账"| L
    C -->|"3. 签名转发"| R
    R -->|"4. publish"| W
    W -.->|"5. SSE quest.reported"| R
    R -->|"6. 持久化事件"| L
    R -.->|"7. SSE quest.reported"| O
    O -->|"files"| S
    R -->|"files"| S
```

角色不是互斥的：同一台 DSH 既可以是发起节点，也可以是受托节点（`role_origin` /
`role_worker` 两个布尔位）。Hub 自身只做中继，不注册为 worker。

### 2.1 工作区标识

Hub 对外的 workspace id 是路由键：

```text
nodeId/remoteWorkspaceId
```

例如 `winbox/6b0e6f0e-…`。插件的工作区匹配顺序是 id → 标题 → 目录 basename → 路径，
`nodeId/remoteId` 作为 id 可以原样回传。Hub 在 publish 时拆开这段 id，把
`remoteWorkspaceId` 发给目标节点。Hub 永不返回目标节点的文件系统路径。

v1 要求 `remoteId` 匹配 `[A-Za-z0-9][A-Za-z0-9._-]{0,127}`（DSH 的 workspace id 是
UUID，满足）；含 `/` 等字符的工作区不会被暴露，避免路由键歧义。

每个节点注册时上报自己的 Ed25519 公钥，Hub 把它存进节点目录。`GET /workspaces` 不是
“返回 Hub 这个单节点”，而是**按认证后的调用方过滤**：

- `nodes`：该调用方信任、且在线可用的 worker 节点，带 `publicKey` / `fingerprint`；
- `workspaces`：该调用方实际可操作的工作区（扁平数组，保留给现有插件），
  `workspace.nodeId` 关联 `nodes[].id`。

不同调用方看到的 `nodes` / `workspaces` 可以不同。Hub 自己的身份仍由公开的
`GET /identity` 返回，用于首次建立信任；目录是按调用方授权的，不能放在公开端点。

### 2.2 Hub 作为节点

Hub 有自己的 Ed25519 身份（`guild.node.id`，默认 `guild-hub`）。它对目标节点发起
`/workspaces`、`/events`、`/quests` 等请求时，和插件一样带：

```http
X-Guild-Node: guild-hub
X-Guild-Auth: v1.<timestamp>.<nonce>.<fingerprint>.<signature>
```

因此每个受托节点的 `control.peers[]` 里要登记 Hub 的公钥。Hub 的公钥从
`GET /guild-remote/v1/identity` 获取，或读数据目录下的 `keys/node-key.pub`。

## 3. 请求链路

### 3.1 启动与节点链路

```mermaid
sequenceDiagram
    participant H as Hub
    participant N as DSH 节点
    H->>H: 读取/生成 node-key.pem
    H->>H: R2DBC 迁移 + 载入静态节点目录
    loop 每个启用的节点
        H->>N: GET /identity（签名）
        H->>N: GET /workspaces（签名）
        H->>N: GET /events（签名，长连接）
        N-->>H: event: ready
        H->>H: 更新 node.link_state=ONLINE，写入工作区快照
    end
    loop 每 30s / ready 时
        H->>N: GET /workspaces
        H->>H: 差异更新 guild_workspace
    end
```

- 节点链路是 **Hub 主动出站** 的 SSE。节点不需要知道 Hub 的回调地址。
- Hub 不轮询远端 `/health`；节点在线与否只看 SSE 链路的 `ready` 与断开。
- 断线按指数退避重连（1s → 30s），超过 `node-offline-after` 未恢复则标 `OFFLINE`，
  但不清空工作区快照；`/workspaces` 会把该节点摘除，已有委托仍保持 `in_progress`。
- `ready` 帧携带节点描述；文件转发不再依赖能力协商，Hub 用自己的配置限额，目标节点收到后再次校验。
- 工作区刷新失败不影响已有 SSE；只记录 `last_error`，下一轮重试。

### 3.2 发布委托

```mermaid
sequenceDiagram
    participant A as 发起节点
    participant H as Hub
    participant B as 受托节点

    A->>H: POST /quests (questId, workspace, quest, files…)
    H->>H: 认证 + 校验 + 解析 nodeId/remoteId
    H->>H: 计算 requestHash，查幂等台账
    alt 同 questId 同 hash 且已投递
        H-->>A: 200 duplicate=true
    else 同 questId 不同 hash
        H-->>A: 409 conflict
    else 新委托
        H->>H: INSERT quest(status=ACCEPTED, round=1)
        H->>B: POST /blobs（若有文件）
        H->>B: POST /quests（原 questId + Hub initiator + origin）
        alt 目标接受
            B-->>H: sessionId / permission / mode
            H->>H: UPDATE quest(status=IN_PROGRESS, sessionId…)
            H-->>A: 201
        else 目标不可达/拒绝
            H->>H: UPDATE quest(status=FAILED, last_error)
            H-->>A: 502/4xx（同 code 语义）
        end
    end
```

关键点：

- **先落台账再转发**。这样“目标已建会话但响应丢失”时，重试或对账能凭 `questId`
  找到已有委托，而不是静默遗弃。
- 转发时保留原始 `questId`，但把 `initiator.nodeId` 设为 **Hub 自己**，`nodeName`
  带上原始发起节点名（例如“开发机（经 社区公会）”）。这不是展示偏好，而是文件回传的
  硬约束：目标节点把报告文件存在 `record.remote.peer` 的命名空间下，而
  `record.remote.peer` 取自 `initiator.nodeId`；只有 Hub 能用自己的凭据取回。
  原始发起节点、client session 和 Hub 的转发关系一起存入 `initiator_json`，由 Hub 的
  ACL 负责 origin 维度的策略。**origin 身份来自认证 principal，不信任请求体里的
  `initiator.nodeId`**；请求体的该字段只作为展示名提示。
- `requestHash` 由 Hub 计算，覆盖 workspace、quest 正文、title、mode、permission、
  selection、origin node id 和 files 描述符。目标节点也做自己的幂等校验。
- 目标节点返回的 `permission` 是目标策略裁定后的结果，Hub 原样回传；Hub 不放大权限。
- 文件必须先上传到 Hub（`POST /blobs`），Hub 在转发 publish 前把字节推到目标节点。
  目标节点校验 blob 存在后才创建会话，避免“会话建了但文件缺失”。

### 3.3 报告回传

```mermaid
sequenceDiagram
    participant B as 受托节点
    participant H as Hub
    participant A as 发起节点

    B-->>H: SSE event: quest.reported
    H->>H: 解析 sessionId + questId + round
    H->>H: 定位台账行（target_node_id + contractor_session_id）
    H->>H: UPSERT round 报告（同轮唯一）
    H->>H: 下载报告文件到 Hub（best effort）
    H->>H: INSERT event（event_key 去重）
    H-->>A: SSE event: quest.reported
    Note over A,H: A 不在线时事件留在表里，A 重连后按 Last-Event-ID 或 status 对账
```

- 报告只认目标节点推送的事实；Hub 不根据文本猜状态。
- `event_key = quest.reported:<targetNode>:<questId>:<round>` 唯一，重复推送不会
  产生第二条 SSE 事件。
- 报告文件下载失败不阻塞摘要回传：事件里省略 `files` 并带 `filesUnavailable: true`，
  客户端不会拿到必然 404 的链接；后台按 TTL 重试。
- 发起端断线期间，事件落库；插件重连后会按 `status` 对账（现有插件的 inbox 逻辑），
  Hub 的 `GET /quests/{id}` 和 `POST /quests/status` 返回同一份事实。

### 3.4 追加、恢复、取消

三者都是“鉴权 → 查台账 → 校验归属与目标会话 → 签名转发 → 更新本地轮次/状态”：

| 操作 | 目标节点调用 | Hub 本地变更 |
|---|---|---|
| append | `POST /quests/{id}/append` | `round_no = max(round_no, body.round)`；对应 round 置 `OPEN` |
| resume | `POST /quests/{id}/resume` | 只更新 `updated_at`，不改轮次 |
| cancel | `POST /quests/{id}/cancel` | `status=CANCELLED`，当前 round 置 `CANCELLED` |

- append 的 `sessionId` 必须与台账里的 `contractor_session_id` 一致；不一致返回 409，
  防止把消息投到别的会话。
- resume 不打开新一轮；下一轮只由 append 打开，和插件语义一致。
- cancel 是“尽力取消当前 turn”，不是删除会话；目标节点返回 `cancelled` 即视为成功。

### 3.5 对账

三个触发点：

1. **SSE 重连成功**：Hub 不必重放全部历史；对 `IN_PROGRESS` 且目标节点在线的委托，
   批量调用 `POST /quests/status`，把遗漏的 completed/declined 补成事件。
2. **定时任务**：每 `node-reconcile-interval` 对超过一个心跳周期未更新的
   `IN_PROGRESS` 委托做一次状态抽查。
3. **启动恢复**：`ACCEPTED`/`DISPATCHED` 且超过 `relay.request-timeout` 的委托，
   用 `questId` 调目标 status；目标已有台账则补 sessionId，否则标 `FAILED` 并留
   `last_error` 供管理员处理。

对账是**幂等**的：事件有唯一键，轮次报告有主键，状态更新带 `lock_version`。
对账不会创建新会话，也不会重复投递需求。

## 4. 模块与依赖规则

```text
guild-api
  ├── web             GuildControlApi（HTTP 映射 + Swagger 注解）
  │   ├── request     请求 POJO（普通 JavaBean）
  │   └── response    返回 POJO / SSE payload（普通 JavaBean）
  ├── orchestrator    入站端口：Node / Quest / Blob / Event + GuildOrchestrator
  ├── model           GuildPrincipal / BlobContent + wire 枚举
  ├── error           GuildErrorCode / GuildException
  ├── auth            canonical request + Ed25519 签名/验签
  ├── service/v1      可选：节点注册/心跳（第二阶段）
  └── resources/openapi/guild-control-v1.yaml

guild-server-community
  ├── config          属性绑定、WebFlux、R2DBC、时钟、序列化
  ├── adapter/in/web  GuildControlController implements GuildControlApi
  ├── application/orchestrator  CommunityGuildOrchestrator implements GuildOrchestrator
  ├── domain          纯模型、出站端口、领域服务；不 import Spring
  ├── adapter/out     R2DBC 仓储、节点 HTTP/SSE 客户端、文件 blob、事件总线
  └── support         ID、JSON、时间、签名工具
```

依赖规则（用 ArchUnit 在第一个切片落地）：

- `domain` 不依赖 `application` / `adapter` / `config` / Spring。
- `application/orchestrator` 只依赖 `domain` 的端口和 `guild-api` 的契约，不依赖
  `adapter`。
- `adapter/in/web` 只依赖 `guild-api` 的 HTTP 接口和 orchestrator 接口，不直接访问
  repository / relay。
- `adapter` 可以依赖 `application` 和 `domain`，但 adapter 之间不互相调用。
- `guild-api` 依赖 Spring WebFlux 注解和 Swagger 注解，不依赖 Boot server、数据库或
  任一 edition 的实现；web request/response POJO 直接作为 JSON 形状。

### 4.1 包职责

| 包 | 放什么 | 不放什么 |
|---|---|---|
| `guild-api.web` | `GuildControlApi`、请求/返回 POJO、Swagger 元数据 | 业务规则、仓储、事务 |
| `guild-api.web.request` | 请求 POJO（JavaBean） | 返回体、业务逻辑 |
| `guild-api.web.response` | 返回 POJO、SSE payload | 请求体、业务逻辑 |
| `guild-api.orchestrator` | 各 edition 必须实现的入站用例接口 | 控制器、SQL、relay |
| `domain.model` | `Node`、`Workspace`、`Quest`、`QuestRound`、`GuildEvent`、`BlobRef` | Jackson/Spring 注解 |
| `domain.port.in` | 内部任务端口（例如 reconcile 定时任务）；外部 HTTP 入站契约在 `guild-api.orchestrator` | HTTP 细节 |
| `domain.port.out` | `NodeRepository`、`QuestRepository`、`EventRepository`、`BlobStore`、`NodeControlClient`、`EventPublisher`、`Clock` | SQL、WebClient |
| `domain.service` | 状态机、幂等判定、轮次规则、归属校验 | 事务、序列化 |
| `application.orchestrator` | `GuildOrchestrator` 实现、事务边界、编排多个端口 | 控制器注解 |
| `adapter.in.web` | 实现 `GuildControlApi`、错误映射、SSE 帧、blob 响应 | 业务规则 |
| `adapter.in.security` | 签名校验 WebFilter、nonce、principal | 权限策略 |
| `adapter.out.persistence` | R2DBC 行映射、SQL、乐观锁 | 领域判断 |
| `adapter.out.node` | WebClient 签名请求、SSE 链路、重连 | 台账 |
| `adapter.out.blob` | 内容寻址文件读写、TTL 清理 | 事件 |
| `config` | `@ConfigurationProperties`、bean 组装 | 业务逻辑 |

## 5. 运行时组件

### 5.1 控制面

- 一个 `WebFilter` 守护 `guild.control.path` 前缀，读取并缓存请求体后验签；只有
  `/identity` 公开放行。`/health` 仍要验签，但只做基础探活，不参与节点可用性判定。
- `GuildControlController` 实现 `GuildControlApi`：映射、参数绑定和 Swagger 元数据
  从接口继承，类上只加 `@RestController`。它把 wire DTO 交给 `GuildOrchestrator`，
  不直接访问 repository / relay。
- `CommunityGuildOrchestrator`（或企业版实现）实现 `GuildOrchestrator` 的四个窄接口，
  负责事务边界、幂等和中继编排；这是两个 edition 的替换点。
- 错误统一映射为 `{ok:false, code, error, protocol, traceId}`，HTTP 状态按
  [protocol.md](protocol.md#6-错误码与-http-状态) 的表。
- SSE 端点是一个 `Flux<ServerSentEvent>`，订阅进程内 `EventPublisher`；每个订阅者
  只收到 `origin_node_id` 等于自己的事件。

### 5.2 节点链路

`NodeLinkManager` 为每个启用节点维护一个状态机：

```text
DISABLED ── enable ──▶ CONNECTING ──ready──▶ ONLINE
                         │  ▲                 │
                         │  └── backoff ──────┘
                         └── error ──▶ OFFLINE
```

- 每个链路一个 `SseLink`：签名 GET `/events`，解析 `ready` / `quest.reported` /
  注释心跳，断线后按配置退避。
- 链路只负责传输；事件处理交给 `ReportRelayService`。
- 节点状态写回 `guild_node.link_state`，供 `GET /workspaces` 过滤；不对远端做健康检查。
- 启动时先把所有节点重置为 `UNKNOWN`，再按链路结果推进，避免上次崩溃留下的
  `ONLINE` 被误读。
- 单实例内链路状态在内存；重启后从数据库的节点目录重建。多实例部署需要分布式
  选主或每节点一条独立链路，属于企业版。

### 5.3 中继客户端

`NodeControlClient` 用 `WebClient` 实现插件协议的另一半：

- 对每个请求构造 canonical text 并用 Hub 私钥签名；
- 连接超时/响应超时分开配置；
- 把目标节点的 HTTP 错误映射成 `RelayException`，保留 `code` / `status` / 节点 id；
- 对 `publish` 的幂等重试只允许同 `questId` 同 `requestHash`。

### 5.4 Blob

- 存储布局：`<data-dir>/blobs/<ownerNodeId>/<sha256 前两位>/<sha256>`；
- 内容寻址，写入 `<data-dir>/tmp` 后 `ATOMIC_MOVE`（不要用容器 `/tmp`，它是容量有限的
  tmpfs）；
- 表 `guild_blob` 记录 owner、文件名、大小、相对路径和过期时间；
- 上传按流写盘，不把整个文件读进内存；下载用 `Flux<DataBuffer>`；
- 转发前用 Hub 自己的 `maxFileBytes` 等限额预检；目标节点收到后仍会按它的限额再校验。
- blob 上传/下载的签名按**空 body** 校验（插件在流开始前签名），文件内容靠 digest 和
  长度独立校验；
- 清理任务按 `expires_at` 删除行与文件；启动时跑一次。

### 5.5 事件总线

- 进程内 `Sinks.Many<GuildEvent>`（multicast, best-effort）用于在线 SSE；
- 持久化事件表是事实来源；总线只负责“现在推一下”；
- 订阅者按 origin 过滤，慢订阅者不阻塞写入（有界队列 + 丢弃并记 metric，靠
  `Last-Event-ID`/status 对账补回）。

## 6. 一致性与幂等

| 事实 | 唯一键 | 冲突处理 |
|---|---|---|
| 节点 | `guild_node.id` | 静态目录重复 id 启动失败 |
| 工作区 | `(node_id, remote_id)` | upsert |
| 委托 | `(origin_node_id, quest_id)` | 同 hash 返回原结果；不同 hash 409 |
| 目标会话 | `(target_node_id, contractor_session_id)` 唯一（非空） | 防止一个会话挂两条委托 |
| 轮次 | `(origin_node_id, quest_id, round_no)` | 同轮重复报告幂等 |
| 事件 | `(origin_node_id, event_key)` | 重复推送丢弃 |
| Blob | `(owner_node_id, digest)` | 内容相同即同一文件 |
| Nonce | `guild_nonce.nonce` | 重复 nonce 拒绝（重放） |

事务边界：

1. `publish`：插入 quest + round 1（一个事务）→ 转发（事务外）→ 更新 quest（另一个事务）。
   转发失败不回滚台账，保留可重试证据。
2. `report`：更新 round + quest + 插入 event（一个事务）；文件下载在事务外，失败只影响
   `files` 字段。
3. `append`：更新 quest.round + upsert round（一个事务）→ 转发 → 失败时保留 `OPEN`
   轮次并记录 `last_error`，由对账/人工处理。重试同轮 append 由目标节点幂等。

乐观锁：所有更新 `WHERE lock_version = ?`，失败重读一次；仍冲突则 409/500 并记日志。
单实例下冲突只可能来自并发请求，重读足够。

## 7. 认证、权限与安全边界

- **入站**：只有 `X-Guild-Node` 和 `X-Guild-Auth` 两个头。解析鉴权串里的
  timestamp/nonce/fingerprint/signature，按 node id 查 `guild_node`，校验启用、
  fingerprint、时间戳 ±5 分钟、nonce 未用过、签名。任一失败返回 401，原因只写
  “签名/时间戳/节点”级别，不回显密钥。
- **Nonce**：落 `guild_nonce` 表，主键冲突即重放；按 `expires_at` 清理。数据库写失败
  时 fail closed（500），不允许“为了可用性跳过防重放”。
- **出站**：Hub 私钥签名；目标节点只信任 Hub 公钥。
- **权限**：Hub 不裁定执行权限。它只做两件事：把 `permission` 原样转发；把目标节点
  返回的 `granted_permission` 记录并回传。目标节点的 preset 目录、sandbox、approval
  仍然生效。
- **ACL**（后续切片）：`origin × target × workspace` 允许表；默认“注册节点之间允许”，
  企业版替换为租户/角色策略。ACL 只收窄，不放大目标节点权限。
- **管理面**：`GUILD_ADMIN_TOKEN` 非空才挂载；常量时间比较；只读默认关闭。社区版的
  管理面不是插件兼容契约的一部分。
- **网络**：Compose 默认只绑 `127.0.0.1`；公网部署必须在 TLS 反向代理之后，并限制
  管理端口。Hub 不主动访问用户提供的 URL，节点 URL 来自受信配置，降低 SSRF 面。
- **数据**：quest 正文和报告摘要落盘明文。数据卷必须做磁盘加密/访问控制；日志不打印
  正文、token、私钥。H2 可选 `CIPHER=AES`，但密钥管理不在社区版范围内。

## 8. 持久化与迁移

- H2 文件模式，R2DBC 唯一访问路径；**不使用 JDBC**，避免同一进程内 H2 文件被两个
  driver/engine 打开造成的锁与可见性问题。
- 迁移器：`db/migration/V###__*.sql`，启动时按版本号排序，计算 SHA-256 校验和，写入
  `guild_schema_history`；已应用脚本校验和不一致直接启动失败。
- 单实例启动，迁移用 H2 的 `SELECT ... FOR UPDATE` 锁住历史表；多实例企业版改用
  Flyway/Liquibase + 外部数据库。
- 迁移脚本只前进；回滚靠数据卷备份恢复，不写 down migration。
- H2 文件定时 `BACKUP TO` 或停机复制；见 [operations.md](operations.md)。

## 9. 可观测性

- 健康：`/actuator/health` 包含 DB、磁盘、节点在线数；协议 `/health` 只做基础探活，
  不泄露内部细节，也不检查远端节点。
- 指标（Micrometer）：
  - `guild.relay.requests{operation,result}`；
  - `guild.node.link.state{node}`（gauge 0/1/2）；
  - `guild.quests{status}`（gauge）；
  - `guild.events.published` / `guild.events.dropped`；
  - `guild.blob.bytes`；
  - HTTP server timers（Boot 默认）。
- 日志：每个请求生成 `traceId`，写入响应错误体和日志 MDC；变更操作 INFO，读操作
  DEBUG；绝不记录 quest 正文、报告摘要、签名、token。
- 审计：社区版先靠结构化日志；企业版落审计表。

## 10. 失败模型

| 失败 | 对外表现 | 台账 | 恢复 |
|---|---|---|---|
| Hub 启动时 DB 不可用 | 启动失败，容器重启 | — | 修数据目录/权限 |
| 目标节点不可达（publish） | 502 `unreachable` | `FAILED` + last_error | 同 questId 重试；或人工清理 |
| 目标节点超时 | 504 `timeout` | `FAILED` + last_error | 同左；目标可能已建会话，重试幂等 |
| 目标拒绝权限 | 目标原状态码 + code | `FAILED` | 发起端改请求或目标放行 |
| Hub 转发 401（Hub 密钥不被信） | 502 `server` | `FAILED` | 把 Hub 公钥加入目标 `control.peers` |
| 节点离线 / SSE 断开 | 该节点从 `/workspaces` 摘除；已有委托不报错 | 委托仍 `IN_PROGRESS`，不标 failed | 重连 + status 对账 |
| Hub 重启 | 短暂 5xx | 台账保留 | 链路重建 + 对账 |
| 发起端断线 | 事件入库不丢 | — | 重连后 status / Last-Event-ID |
| 重复 publish | 200 duplicate | 不重复建会话 | — |
| 同 id 不同内容 | 409 conflict | 原记录不变 | 换 questId |
| 文件缺失 | 409 `blob-missing` | 未转发，无会话 | 重新上传后重试 |
| 事件总线慢订阅者 | 丢弃并记 metric | 事件仍在表 | Last-Event-ID / status |

## 11. 容量与部署边界

社区版按**单实例、单写者**设计：

- 目标规模：几十到低数百个节点，日委托量万级；H2 单文件可支撑。
- 垂直扩容优先；不要在同一数据目录上跑两个 Hub 实例。
- 需要 HA、多实例、Postgres、跨区域中继时切企业版；`guild-api` 不变。
- 大文件流式处理，单文件默认 64 MiB、单组 256 MiB；按需调大并评估磁盘。

## 12. 与现有插件的兼容

1. 端点、请求/响应字段、SSE 事件名与现有 `docs/remote.md` 一致；见
   [protocol.md](protocol.md)。
2. Hub 返回的 workspace id 是 `nodeId/remoteId`，插件无需理解它的结构。
3. publish 保留原始 `questId`；`initiator.nodeId` 是 Hub，`nodeName` 显示原始来源。
   目标节点的文件命名空间因此归 Hub，报告文件才能被 Hub 取回。原始 origin 存在
   Hub 台账和 `initiator_json` 里。
4. Hub 只增加字段（`relay`、`filesUnavailable`、`traceId`），不删除、不改类型；
   插件忽略未知字段。
5. 错误体沿用 `{ok, code, error, protocol}`，不改成 Problem Details，避免旧客户端
   解析失败。
6. 插件对 Hub 的 SSE 连接断开后走 status 对账；Hub 保证 status 与事件同源。

## 13. 演进路线

| 阶段 | 内容 | 是否改线协议 |
|---|---|---|
| 1 | 骨架 + 契约 + 基线 DDL（本仓库当前状态） | 否 |
| 2 | R2DBC 迁移、Hub 身份、签名过滤器、非对称 nonce | 否 |
| 3 | 静态节点目录、工作区聚合、发布转发 | 否 |
| 4 | 节点 SSE 链路、报告回传、事件重放 | 否 |
| 5 | append/resume/cancel、对账、管理面 | 否 |
| 6 | Blob 中继、限额、清理 | 否 |
| 7 | 与插件双实例 E2E、Docker 发布 | 否 |
| 8 | 动态注册/心跳、ACL、反向隧道、离线队列 | 否（新增可选端点/字段） |

反向隧道（节点主动连 Hub）是解决双向 NAT 的长期方案：数据面新增一条节点到 Hub 的
WebSocket/SSE 控制通道，Hub 的 `NodeControlClient` 增加 `ChannelTransport` 实现。
它不改变 `/guild-remote/v1` 的语义，只改变 Hub 到节点的传输方式。
