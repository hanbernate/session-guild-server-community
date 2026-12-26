# 架构

> **实现状态提示（2026-12）**：`POST /guild-remote/v1/commissions` 的查询切片已落地，采用
> JDBC/JPA 注解 + 同步投影 + 无 nonce/Flyway；`GuildControlController` 已下沉到社区版
> `adapter/in/web`，orchestrator 只收命令/查询对象（ADR-021），
> `GuildOrchestrator`/`GuildCommissionOrchestrator` 聚合契约已删除。本文中仍提到 R2DBC、nonce 表、
> Flyway 迁移器、共享控制器、反向调用 worker 的章节尚未同步。当前代码结构与已落地口径以
> [query-slice.md](query-slice.md) 和 [guild-server-community/README.md](../guild-server-community/README.md) 为准。

本文描述社区版公会服务（Guild Server）的运行时结构、模块边界和一致性规则。协议细节见
[protocol.md](protocol.md)，表结构见 [data-model.md](data-model.md)。

## 1. 目标与非目标

**目标**

1. 让现有 `dsh-session-guild` 插件不改代码就能把 Guild Server 当成一个远端 peer：
   发现工作区、发布委托、追加、恢复、收报告、传附件。
2. 把“哪台机器能接哪个工作区”的发现从手工配置收敛到 Guild Server 的节点目录。
3. 保存可对账的委托台账：即使 questClient 断线、Guild Server 重启或 SSE 断开，也能从状态接口补齐。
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
        O["DSH 节点 A<br/>插件 peers[].url = Guild Server"]
    end
    subgraph Guild Server["Guild Server（本服务）"]
        C["控制面<br/>/guild-remote/v1"]
        R["中继器<br/>NodeLink / Relay"]
        L[("台账<br/>H2")]
        S[("Blob 存储<br/>数据目录")]
    end
    subgraph Worker["questAgent 侧"]
        W["DSH 节点 B<br/>control.enabled"]
    end
    O -->|"1. 签名 publish"| C
    C -->|"2. 校验 + 落台账"| L
    C -->|"3. 签名转发"| R
    R -->|"4. publish"| W
    W -.->|"5. SSE commission.reported"| R
    R -->|"6. 持久化事件"| L
    R -.->|"7. SSE commission.reported"| O
    O -->|"files"| S
    R -->|"files"| S
```

角色不是互斥的：同一台 DSH 既可以是 questClient 节点，也可以是 questAgent 节点（`role_origin` /
`role_worker` 两个布尔位）。Guild Server 自身只做中继，不注册为 worker。

### 2.1 工作区标识

node 和 workspace 是两个独立参数：`nodeId` 标识 worker 节点，`workspaceId` 只表示该节点内的
工作区。Guild Server 不把二者拼成路由键，也不从字符串中拆分它们：

```text
{ "nodeId": "winbox", "workspaceId": "6b0e6f0e-…" }
```

availableNodes 中 workspace 嵌套在父节点下，父节点提供 `nodeId`，workspace 的 `id` 只是
`workspaceId`。插件的工作区匹配顺序仍是 id → 标题 → 目录 basename → 路径，但不再需要解析 id。
Guild Server 永不返回目标节点的文件系统路径。

v1 要求 `workspaceId` 匹配 `[A-Za-z0-9][A-Za-z0-9._-]{0,127}`（DSH 的 workspace id 是
UUID，满足）；含 `/` 等字符的工作区不会被暴露。

每个节点注册时上报自己的 Ed25519 或 RSA 公钥，Guild Server 把它存进节点目录。`POST /availableNodes` 不是
“返回 Guild Server 这个单节点”，而是**按认证后的调用方过滤**：

- `nodes`：该调用方信任、且在线可用的 worker 节点，`workspaces` 嵌套在节点里；
  插件不直连 worker，不返回公钥。

不同调用方看到的节点树可以不同。插件信任的是自己主动连接的
guild-server SSE 端点，不需要 server 公钥；服务端只保存插件公钥来验插件入站请求。

### 2.2 guild-server 不持有协议私钥

服务端不主动调用插件端点，也不签发 `/identity`。它保存每个插件注册时上报的公钥，
用于验证插件发来的 SSE 连接、发布/回报请求；`X-Guild-Node` + `X-Guild-Auth` 是唯一
鉴权入口。

插件主动连接服务端 SSE，接收 `commission.*` 任务事件；它不需要服务端公钥，也不考虑被钓鱼
到伪造 server 的情况。TLS 不在本服务实现，由外层 nginx/反代终止；服务端只监听内网
HTTP。

### 2.3 任务 ACL

publish 指定接收 `group`，任务再带一份类似 chmod 的 ACL：

ACL 是三位八进制字符串，依次表示 owner、接收 group、other；每位使用 4/2/1
表示读、追加/steer、领取/执行/完成权限。默认 `750`。插件侧不使用 `rwx`
符号表示。

- `owner`：发布者，由认证 principal 决定；
- `group`：`guild_group_member` 里的节点；只决定 ACL 受众，不改变单目标路由。publish 可省略，
  省略时用 owner 的主 group；解析后的 `group_id` 落到台账；
- `other`：其他已认证节点；
- `r`：读正文、状态、报告、事件；
- `w`：追加/steer；不能改写已发布正文；
- `x`：领取/执行/提交完成或拒绝报告。

默认 `750`。`access` 与目标机器的 `sandboxPermission`（sandbox preset）是两套独立概念。
server 在每个端点按主体和动作校验；`other` 默认无权限，避免任务泄露。

## 3. 请求链路

### 3.1 启动与节点链路

```mermaid
sequenceDiagram
    participant H as Guild Server
    participant N as DSH 节点
    H->>H: R2DBC 迁移 + 载入静态节点目录
    loop 每个启用的 worker
        N->>H: GET /events（签名 SSE）
        H-->>N: event: ready
        H->>H: 登记链路，上报/更新工作区快照
    end
    loop SSE 心跳/重连
        N->>H: 保持链路
        H->>H: 更新 node.link_state
    end
```

- 节点链路是 **插件主动出站** 的 SSE。server 不保存 worker 回调地址，也不反向调用。
- server 不做远端探活；节点在线与否只看 SSE 链路的连接与断开，服务自身用 Actuator。
- 断线按指数退避重连（1s → 30s），超过 `node-offline-after` 未恢复则标 `OFFLINE`，
  但不清空工作区快照；`/availableNodes` 会把该节点摘除，已有委托仍保持 `in_progress`。
- `ready` 帧携带节点描述；文件转发不再依赖能力协商，Guild Server 用自己的配置限额，目标节点收到后再次校验。
- 工作区刷新失败不影响已有 SSE；只记录 `last_error`，下一轮重试。

### 3.2 发布委托

```mermaid
sequenceDiagram
    participant A as questClient 节点
    participant H as Guild Server
    participant B as questAgent 节点

    A->>H: POST /commissions/publish (nodeId, workspaceId, commission, files…)
    H->>H: 认证 + 校验 nodeId/workspaceId
    H->>H: 计算 requestHash，查幂等台账
    alt 同 origin 同 hash 且已投递
        H-->>A: 200 duplicate=true
    else 新委托
        H->>H: 生成 commissionId，INSERT commission(status=ACCEPTED, round=1)
        H->>B: POST /blobs（若有文件）
        H-->>B: commission.assigned（Guild Server 生成的 commissionId + client + guild）
        alt 目标接受
            B-->>H: accepted / sandboxPermission
            H->>H: UPDATE commission(status=IN_PROGRESS)
            H-->>A: 201（响应带 commissionId）
        else 目标不可达/拒绝
            H->>H: UPDATE commission(status=FAILED, last_error)
            H-->>A: 502/4xx（同 code 语义）
        end
    end
```

关键点：

- **先落台账再转发**。`commissionId` 由 Guild Server 生成，这样“目标已建会话但响应丢失”时，重试
  或对账能凭 `origin_node_id` + 请求哈希找到已有委托，而不是静默遗弃。
- 转发时用 Guild Server 生成的 `commissionId`，用两个对象区分双方：
  - `guild`：guild-server（Guild Server）自己的信息，`guild.nodeId` 是 Guild Server，带公钥/指纹；
  - `client`：原始 questClient，包含委托节点、会话和展示信息。
  Guild Server 只暂存 publish/append 的附件并推给目标节点，不保存任何产物。
  原始 questClient 存入 `client_json`，Guild Server 信息存入 `guild_json`，由 Guild Server 的 ACL 负责 origin
  维度的策略。**client 的节点身份来自认证 principal，不信任请求体里的
  `client.nodeId`**；请求体的该字段只作为展示名提示。
- `requestHash` 由 Guild Server 计算，覆盖 workspace、commission 正文、title、sandboxPermission、
  client node id 和 files 描述符。目标节点也做自己的幂等校验。
- 目标节点返回的 `sandboxPermission` 是目标策略裁定后的结果，Guild Server 原样回传；Guild Server 不放大权限。
- 文件必须先上传到 Guild Server（`POST /blobs`），Guild Server 在转发 publish 前把字节推到目标节点。
  目标节点校验 blob 存在后才创建会话，避免“会话建了但文件缺失”。

### 3.3 报告回传

```mermaid
sequenceDiagram
    participant B as questAgent 节点
    participant H as Guild Server
    participant A as questClient 节点

    B->>H: POST /commissions/{commissionId}/report（上行 HTTP）
    H->>H: 解析 commissionId + round（按 commissionId 定位台账）
    H->>H: 定位台账行（origin_node_id + commission_id）
    H->>H: UPSERT round 报告（同轮唯一）
    H->>H: INSERT event（event_key 去重）
    H-->>A: SSE event: commission.reported
    Note over A,H: A 不在线时事件留在表里，A 重连后按 Last-Event-ID 或 status 对账
```

- 报告只认目标节点推送的事实；Guild Server 不根据文本猜状态。
- `event_key = commission.reported:<targetNode>:<commissionId>:<round>` 唯一，重复推送不会
  产生第二条 SSE 事件。
- 产物不经过 Guild Server：委托有二进制产出时，questAgent 在报告里给出双方约定的位置（通常是绝对路径），
  Guild Server 原样透传；取不取、怎么取由 questClient 与 questAgent 按该位置自行约定。
- questClient 断线期间，事件落库；插件重连后会按 `status` 对账（现有插件的 inbox 逻辑），
  `POST /commissions` 是唯一的读入口，单条与批量返回同一份事实。

### 3.4 追加与恢复

两者都是“鉴权 → 查台账 → 校验归属与目标会话 → 签名转发 → 更新本地轮次/状态”：

| 操作 | 目标节点调用 | Guild Server 本地变更 |
|---|---|---|
| append | `POST /commissions/{id}/append` | `round_no = max(round_no, body.round)`；对应 round 置 `OPEN`；响应 `data` 为空对象 |
| resume | `POST /commissions/{id}/resume` | 只更新 `updated_at`，不改轮次；按 `commissionId` 定位会话 |

- append 不带 `sessionId`：Guild Server 用 `commissionId` 查台账得到目标节点，再转发；目标节点
  用自己的 `commissionId → 会话` 映射落消息，调用方无从指定别的会话。
- resume 不打开新一轮，也不接收 `sessionId`：Guild Server 用 `commissionId` 查到目标节点再转发。
  下一轮只由 append 打开，和插件语义一致。
- 没有 cancel：插件不提供取消委托的能力，委托只以 `completed` / `declined` 结束；
  要中止执行只能在 questAgent 机器上直接操作会话。

### 3.5 对账

三个触发点：

1. **SSE 重连成功**：Guild Server 不必重放全部历史；对 `IN_PROGRESS` 且目标节点在线的委托，
   调用 `POST /commissions` 查询，把遗漏的 completed/declined 补成事件。
2. **定时任务**：每 `node-reconcile-interval` 对超过一个心跳周期未更新的
   `IN_PROGRESS` 委托做一次状态抽查。
3. **启动恢复**：`ACCEPTED`/`DISPATCHED` 且超过 `relay.request-timeout` 的委托，
   用 `commissionId` 调目标 status；目标已有台账则更新状态，否则标 `FAILED` 并留
   `last_error` 供管理员处理。

对账是**幂等**的：事件有唯一键，轮次报告有主键，状态更新带 `lock_version`。
对账不会创建新会话，也不会重复投递需求。

## 4. 模块与依赖规则

```text
guild-api
  ├── web             GuildControlApi（HTTP 映射 + Swagger 注解）
  │   ├── request     请求 POJO（普通 JavaBean）
  │   └── response    返回 POJO / SSE payload（普通 JavaBean）
  ├── model           GuildPrincipal / CommissionStatus / CommissionOutcome / GuildEventType
  ├── error           GuildErrorCode / GuildException
  ├── auth            canonical request + Ed25519/RSA 签名/验签
  ├── service/v1      可选：节点注册/心跳（第二阶段）
  └── resources/openapi/guild-control-v1.yaml

guild-server-community
  ├── config          属性绑定、WebFlux、JDBC、时钟、序列化
  ├── adapter/in/web  GuildControlController implements GuildControlApi
  ├── adapter/in/security  签名过滤器、错误信封
  ├── application/orchestrator  六个细粒度契约 + 命令/查询/结果 + 实现
  ├── application/query        投影 → 应用读模型
  ├── domain          纯模型、出站端口、领域服务；不 import Spring
  ├── adapter/out     JDBC 仓储、文件 blob、SSE 链路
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
| `domain.model` | `Node`、`Workspace`、`Commission`、`CommissionRound`、`GuildEvent`、`BlobRef` | Jackson/Spring 注解 |
| `domain.port.in` | 内部任务端口（例如 reconcile 定时任务）；外部 HTTP 入站契约在 `guild-api.orchestrator` | HTTP 细节 |
| `domain.port.out` | `NodeRepository`、`CommissionRepository`、`EventRepository`、`BlobStore`、`NodeControlClient`、`EventPublisher`、`Clock` | SQL、WebClient |
| `domain.service` | 状态机、幂等判定、轮次规则、归属校验 | 事务、序列化 |
| `application.orchestrator` | 各窄接口实现、事务边界、编排多个端口 | 控制器注解 |
| `adapter.in.web` | 实现 `GuildControlApi`、错误映射、SSE 帧、blob 响应 | 业务规则 |
| `adapter.in.security` | 签名校验 WebFilter、nonce、principal | 权限策略 |
| `adapter.out.persistence` | R2DBC 行映射、SQL、乐观锁 | 领域判断 |
| `adapter.out.node` | WebClient 签名请求、SSE 链路、重连 | 台账 |
| `adapter.out.blob` | 内容寻址文件读写、TTL 清理 | 事件 |
| `config` | `@ConfigurationProperties`、bean 组装 | 业务逻辑 |

## 5. 运行时组件

### 5.1 控制面

- 一个 `WebFilter` 守护 `guild.control.path` 前缀，读取并缓存请求体后验签；没有公开
  端点。服务自身探活走 Actuator，不占用协议路由。
- `GuildControlController`（在 `guild-api`，两个 edition 共用）实现 `GuildControlApi`：
  映射、参数绑定和 Swagger 元数据从接口继承；它负责包信封、选 201/200、把事件封装成
  `ServerSentEvent`、把 `GuildException` 映射成 code + HTTP 状态。edition 只需注册它
  （`@Import`）并按需注入窄接口。
- 社区版控制器继承 `BaseGuildController`，通用的 `GuildException`/参数校验异常映射只维护一份。
- 窄接口实现（一个类可实现多个接口，也可以每个接口一个实现类）由对应赛道提供，
  负责事务边界、幂等和中继编排；这是两个 edition 的替换点。
- 响应统一走 `HttpResponse<T>`：`{code, error, traceId, data}`，只有失败才填
  `code`/`error`；HTTP 状态按
  [protocol.md](protocol.md#6-错误码与-http-状态) 的表。
- SSE 端点是一个 `Flux<ServerSentEvent>`，订阅进程内 `EventPublisher`；每个订阅者
  只收到 `origin_node_id` 等于自己的事件。

### 5.2 插件链路

- worker 插件主动向 server 发起签名 `GET /events` SSE；server 回 `ready` 并登记链路。
- **上行 HTTP、下行 SSE**，两侧一致：questClient 用 publish/append/resume/uploadBlob/查询
  上行，收 `commission.reported`；questAgent 收 `commission.assigned` / `commission.appended` /
  `commission.resumed` / `blob.uploaded`，用 `POST /commissions/{commissionId}/report` 回报。
- 事件载荷在 `guild-api` 的 `web.response.event` 包里，与 HTTP 响应对象分开。
- server 不反向调用插件，也不做远端探活。链路断开即从 `/availableNodes` 摘除该节点；
  已有委托保持 `IN_PROGRESS`，重连后按 status 对账。
- 启动时先把所有节点重置为 `UNKNOWN`，再按链路结果推进，避免上次崩溃留下的
  `ONLINE` 被误读。
- 单实例内链路状态在内存；重启后从数据库的节点目录重建。

### 5.3 任务下发

`GuildCommissionCommandOrchestrator` 按 workspace 找到目标节点，把委托写成 SSE 事件：

- 事件带 `commissionId` / `round` / `workspace` / `client` / `guild` / 文件描述符；
- 同一事件可重发，worker 以 `commissionId` + `round` 幂等；
- worker 不在线时直接失败，不进入离线队列；已有委托状态不变；
- 没有 `NodeControlClient`，server 不保存 worker 回调地址。

### 5.4 Blob

- 存储布局：`<data-dir>/blobs/<ownerNodeId>/<sha256 前两位>/<sha256>`；
- 内容寻址，写入 `<data-dir>/tmp` 后 `ATOMIC_MOVE`（不要用容器 `/tmp`，它是容量有限的
  tmpfs）；
- 表 `guild_blob` 记录 owner、文件名、大小、相对路径和过期时间；
- 上传按流写盘，不把整个文件读进内存；转发给目标节点时复用同一份流；
- 转发前用 Guild Server 自己的 `maxFileBytes` 等限额预检；目标节点收到后仍会按它的限额再校验。
- blob 上传的签名按**空 body** 校验（插件在流开始前签名），文件内容靠 digest 和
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
| 节点 | `guild_node.node_id` | 唯一；内部主键 `id` 不对外 |
| 工作区 | `(node_id, remote_id)` | 唯一自然键；内部主键 `id` 不对外，删除按主键 |
| 委托 | `(origin_node_id, commission_id)` | `commission_id` 由 Guild Server 生成；同 origin 同请求哈希返回原结果 |
| 轮次 | `(origin_node_id, commission_id, round_no)` | 同轮重复报告幂等 |
| 事件 | `(origin_node_id, event_key)` | 重复推送丢弃 |
| Blob | `(owner_node_id, digest)` | 内容相同即同一文件 |
| Nonce | `guild_nonce.nonce` | 重复 nonce 拒绝（重放） |

事务边界：

1. `publish`：插入 commission + round 1（一个事务）→ 转发（事务外）→ 更新 commission（另一个事务）。
   转发失败不回滚台账，保留可重试证据。
2. `report`：更新 round + commission + 插入 event（一个事务）；产物位置只是透传字段，不落盘。
3. `append`：更新 commission.round + upsert round（一个事务）→ 转发 → 失败时保留 `OPEN`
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
- **出站**：server 不主动调用插件；任务通过插件已建立的 SSE 下发，插件信任这条连接。
- **权限**：Guild Server 不裁定执行权限。它只做两件事：把 `sandboxPermission` 原样转发；把目标节点
  返回的 `granted_sandbox_permission` 记录并回传。目标节点的 preset 目录、sandbox、approval
  仍然生效。
- **ACL**（后续切片）：`origin × target × workspace` 允许表；默认“注册节点之间允许”，
  企业版替换为租户/角色策略。ACL 只收窄，不放大目标节点权限。
- **管理面**：`GUILD_ADMIN_TOKEN` 非空才挂载；常量时间比较；只读默认关闭。社区版的
  管理面不是插件兼容契约的一部分。
- **网络**：Compose 默认只绑 `127.0.0.1`；公网部署必须在 TLS 反向代理之后，并限制
  管理端口。Guild Server 不主动访问用户提供的 URL，节点 URL 来自受信配置，降低 SSRF 面。
- **数据**：commission 正文和报告摘要落盘明文。数据卷必须做磁盘加密/访问控制；日志不打印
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

- 健康：`/actuator/health` 包含 DB、磁盘、节点在线数；协议不提供健康端点。
- 指标（Micrometer）：
  - `guild.relay.requests{operation,result}`；
  - `guild.node.link.state{node}`（gauge 0/1/2）；
  - `guild.commissions{status}`（gauge）；
  - `guild.events.published` / `guild.events.dropped`；
  - `guild.blob.bytes`；
  - HTTP server timers（Boot 默认）。
- 日志：每个请求生成 `traceId`，写入响应错误体和日志 MDC；变更操作 INFO，读操作
  DEBUG；绝不记录 commission 正文、报告摘要、签名、token。
- 审计：社区版先靠结构化日志；企业版落审计表。

## 10. 失败模型

| 失败 | 对外表现 | 台账 | 恢复 |
|---|---|---|---|
| Guild Server 启动时 DB 不可用 | 启动失败，容器重启 | — | 修数据目录/权限 |
| 目标节点不可达（publish） | 502 `unreachable` | `FAILED` + last_error | 同请求内容重试；或人工清理 |
| 目标节点超时 | 504 `timeout` | `FAILED` + last_error | 同左；目标可能已建会话，重试幂等 |
| 目标拒绝权限 | 目标原状态码 + code | `FAILED` | questClient 改请求或目标放行 |
| 节点离线 / SSE 断开 | 该节点从 `/availableNodes` 摘除；已有委托不报错 | 委托仍 `IN_PROGRESS`，不标 failed | 重连 + status 对账 |
| Guild Server 重启 | 短暂 5xx | 台账保留 | 链路重建 + 对账 |
| questClient 断线 | 事件入库不丢 | — | 重连后 status / Last-Event-ID |
| 重复 publish | 200 duplicate | 不重复建会话 | — |
| 内容不同 | 新委托 | 新台账行 | —（`commissionId` 由 Guild Server 生成，不会冲突） |
| 文件缺失 | 409 `blob-missing` | 未转发，无会话 | 重新上传后重试 |
| 事件总线慢订阅者 | 丢弃并记 metric | 事件仍在表 | Last-Event-ID / status |

## 11. 容量与部署边界

社区版按**单实例、单写者**设计：

- 目标规模：几十到低数百个节点，日委托量万级；H2 单文件可支撑。
- 垂直扩容优先；不要在同一数据目录上跑两个 Guild Server 实例。
- 需要 HA、多实例、Postgres、跨区域中继时切企业版；`guild-api` 不变。
- 大文件流式处理，单文件默认 64 MiB、单组 256 MiB；按需调大并评估磁盘。

## 12. 与现有插件的兼容

1. 端点、请求/响应字段、SSE 事件名以本仓库 [protocol.md](protocol.md) 为准。
   0.0.x 移除了 `mode`、`selection` 和 `initiator`，插件需要按对应委托同步。
2. Guild Server 返回的 `nodeId`、`workspaceId` 是独立字段；插件不需要解析或拼接 workspace id。
3. publish 的 `commissionId` 由 Guild Server 生成并在响应里返回；`guild` 是 guild-server，`client` 是原始 questClient。
   原始 questClient 存在 `client_json`，Guild Server 信息存在 `guild_json`。
4. 当前插件尚未完成实现，v1 契约尚未冻结；本阶段以 `GuildControlApi`、wire DTO 和 OpenAPI
   为准，不保留旧字段或旧路由兼容。Guild Server 暂存 `files` 字节，有读权限的一方通过
   `GET /commissions/{commissionId}/blobs/{digest}` 拉取；字节不进入 SSE。
5. 响应信封沿用 `{code, error, traceId, data}`；插件对 Guild Server 的 SSE 连接断开后走
   status 对账；Guild Server 保证 status 与事件同源。

## 13. 演进路线

| 阶段 | 内容 | 是否改线协议 |
|---|---|---|
| 1 | 骨架 + 契约 + 基线 DDL（本仓库当前状态） | 否 |
| 2 | R2DBC 迁移、Guild Server 身份、签名过滤器、非对称 nonce | 否 |
| 3 | 静态节点目录、工作区聚合、发布转发 | 否 |
| 4 | 节点 SSE 链路、报告回传、事件重放 | 否 |
| 5 | append/resume、对账、管理面 | 否 |
| 6 | Blob 中继、限额、清理 | 否 |
| 7 | 与插件双实例 E2E、Docker 发布 | 否 |
| 8 | 动态注册/心跳、ACL、反向隧道、离线队列 | 否（新增可选端点/字段） |

反向隧道（节点主动连 Guild Server）是解决双向 NAT 的长期方案：数据面新增一条节点到 Guild Server 的
WebSocket/SSE 控制通道，Guild Server 的 `NodeControlClient` 增加 `ChannelTransport` 实现。
它不改变 `/guild-remote/v1` 的语义，只改变 Guild Server 到节点的传输方式。
