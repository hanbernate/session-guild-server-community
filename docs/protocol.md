# 线协议 v1

Hub 对插件暴露的协议与 `dsh-session-guild` 的远端控制路由一致。规范的可机读版本是
[`guild-api/src/main/resources/openapi/guild-control-v1.yaml`](../guild-api/src/main/resources/openapi/guild-control-v1.yaml)；
本文解释语义、安全规则和兼容约束。

## 1. 版本与路径

| 项 | 值 |
|---|---|
| 协议版本 | `1` |
| 默认前缀 | `/guild-remote/v1` |
| 内容类型 | `application/json; charset=utf-8`，SSE 为 `text/event-stream` |
| 错误体 | `{ "ok": false, "protocol": 1, "code": "...", "error": "...", "traceId": "..." }` |

请求体里的 `protocol` 可省略（默认 1）；出现且不等于 1 时返回 `400 protocol`。
响应始终带 `protocol: 1`。版本不兼容必须显式失败，不做“尽力解析”。

## 2. 认证：Ed25519 请求签名

Hub 的社区版只接受 Ed25519。插件侧配置 `control.auth: ed25519`，Hub 侧为每个节点
登记 SPKI 公钥。没有共享 token，也没有把 secret 放进委托正文。

### 2.1 请求头

鉴权只有两个头：

| 头 | 含义 |
|---|---|
| `X-Guild-Node` | 调用方节点 id（`[A-Za-z0-9][A-Za-z0-9._-]{0,63}`），对应 `guild_node.id` |
| `X-Guild-Auth` | 一个不透明的鉴权串：`v1.<timestamp>.<nonce>.<fingerprint>.<signature>` |

`X-Guild-Auth` 的五个部分：

| 部分 | 含义 |
|---|---|
| `v1` | 鉴权串版本 |
| `timestamp` | Unix 秒 |
| `nonce` | 16 字节随机数的 base64url，单次有效 |
| `fingerprint` | 调用方 SPKI DER 公钥的 base64url SHA-256 指纹 |
| `signature` | 对 canonical text 的 Ed25519 签名，base64url |

签名串是“签名 + 编码”，不是加密：body 的机密性仍由 TLS/VPN 提供。服务端按
`X-Guild-Node` 找到登记的公钥，比较 `fingerprint`、检查时间窗和 nonce，再验签。

### 2.2 Canonical text

严格按下面的行拼接，`\n` 分隔，末尾没有额外换行：

```text
v1
<METHOD，大写>
<path + query，例如 /guild-remote/v1/quests?x=1>
<timestamp>
<nonce>
<base64url(sha256(raw body bytes))>
```

要点：

- body 是**原始字节**，不是重新序列化后的 JSON；GET 的 body 为空字符串，其哈希是
  空串的 SHA-256（`47DEQpj8HBSa-_TImW-5JCeuQeRkm5NMpJWZG3hSuFU`）。
- **`POST /blobs` 是例外**：插件在开始流式上传前就算好签名，签的是空 body 的哈希，
  不是文件字节。Hub 必须按空 body 验签，再独立校验大小和 SHA-256。`GET /blobs/{digest}`
  同样签空 body。
- path 包含前缀和查询串，不包含 scheme/host。
- 时间戳来自 `X-Guild-Auth`，允许 ±300 秒；超出返回 401 并指出 timestamp。
- nonce 来自 `X-Guild-Auth`，在 TTL 内只能成功使用一次；Hub 用 `guild_nonce` 主键做原子防重放。
- 签名只覆盖身份与完整性，不加密 body。

### 2.3 公开端点

只有 `GET /identity` 不需要签名；它只返回 Hub 公钥，绝不返回私钥。`GET /health` 是
**签名的基础探活**，只返回 `ok/protocol/node`，用于证明对端接受本机签名；它不包含能力、
文件限额或节点统计，也不用于判定节点可用性。其余端点（含 `/workspaces`、`/blobs` 与
`/events`）都必须签名。服务进程自身的探针走 `/actuator/health`；远端节点是否可用只由
链路状态决定。

### 2.4 签名失败

统一返回 `401 { "code": "unauthorized", "error": "..." }`，不回显期望的 fingerprint、
nonce 或密钥内容。可能的 `error` 文案：

- `missing X-Guild-Node header`
- `missing X-Guild-Auth header`
- `malformed auth token`
- `node "<id>" is not registered or disabled`
- `key fingerprint does not match the registered public key`
- `timestamp outside the allowed skew`
- `nonce was already used`
- `signature verification failed`

## 3. 端点总览

| 方法 | 路径 | 作用 | 成功状态 |
|---|---|---|---|
| GET | `/identity` | Hub 节点 id、协议、公钥、描述 | 200 |
| GET | `/health` | 基础探活（签名） | 200 |
| GET | `/workspaces` | 当前节点信任的节点 + 可操作工作区 | 200 |
| POST | `/quests` | 发布委托并转发 | 201 / 200（幂等） |
| POST | `/quests/status` | 批量对账 | 200 |
| GET | `/quests/{questId}` | 单条查询 | 200 |
| POST | `/quests/{questId}/append` | 追加/开新一轮 | 200 |
| POST | `/quests/{questId}/resume` | 唤醒/恢复受托会话 | 200 |
| POST | `/quests/{questId}/cancel` | 取消当前 turn | 200 |
| GET | `/events` | SSE 报告流 | 200 |
| POST | `/blobs` | 上传文件字节 | 201 |
| GET | `/blobs/{digest}` | 下载文件字节 | 200 |

## 4. 端点语义

### 4.1 `GET /identity`

```json
{
  "ok": true,
  "protocol": 1,
  "node": { "id": "guild-hub", "name": "社区公会" },
  "auth": "ed25519",
  "description": "Community guild hub",
  "publicKey": "MCowBQYDK2VwAyEA…",
  "fingerprint": "…"
}
```

`publicKey` 是 base64url SPKI DER，和插件 `node-key.pub` 的格式一致；可以直接写进
节点的 `control.peers[].publicKey`。这里返回的是**应答节点自己的身份**，不是节点目录；
按调用方过滤的目录（信任节点 + 可操作工作区）在 `GET /workspaces`。

`GET /health` 是签名的基础探活，只返回 `ok`、`protocol`、`node`；不含能力、文件限额
或在线统计，也不作为节点可用性的依据。

### 4.2 `GET /workspaces`

```json
{
  "ok": true,
  "protocol": 1,
  "nodes": [
    {
      "id": "winbox",
      "name": "渲染机",
      "description": "渲染节点",
      "publicKey": "MCowBQYDK2VwAyEA…",
      "fingerprint": "…"
    }
  ],
  "workspaces": [
    {
      "id": "winbox/6b0e6f0e-3a62-4a54-b8aa-1c0d4c0f0a11",
      "title": "渲染管线",
      "nodeId": "winbox",
      "nodeName": "渲染机",
      "remoteId": "6b0e6f0e-3a62-4a54-b8aa-1c0d4c0f0a11"
    }
  ]
}
```

- **响应按调用方过滤**：Hub 先认证 `X-Guild-Node`，再返回该节点信任、且在线可用的
  worker 节点，以及它实际可操作的工作区。不同调用方看到的 `nodes` / `workspaces` 不同。
- `nodes` 里的 `publicKey` / `fingerprint` 来自节点注册时上报的公钥；调用方可以直接用它
  验证该节点的签名，也可以只作展示。
- `workspaces` 是扁平投影，保留给现有插件：插件只读这个数组，`nodeId` 用来关联
  `nodes[].id`；新客户端可以只用 `nodes` + `workspaces.nodeId` 分组。
- 只列 `role_worker=true` 且 `link_state=ONLINE`、且在调用方 ACL 内的节点。
- `?nodeId=winbox` 只返回该节点的工作区，供管理面使用。
- 节点离线/链路断开时只是从 `nodes` / `workspaces` 中摘除；已经发布的委托保持
  `in_progress`，不会因为离线上报失败或取消。重新上线后按 status 对账补报告。
- `id` 是路由键。插件可以原样回传；Hub 不要求调用方解析它。
- 不返回路径。标题重复时由插件按 id/标题/basename 的既有顺序匹配；Hub 保证 id 唯一。

### 4.3 `POST /quests`

请求（与插件 `peers.publish` 相同）：

```json
{
  "protocol": 1,
  "questId": "q-1a2b3c4d",
  "workspace": "winbox/6b0e6f0e-…",
  "title": "补一版渲染脚本",
  "quest": "……需求正文……",
  "mode": "review",
  "permission": "workspace-write",
  "selection": { "provider": "opencode-go", "model": "deepseek-v4.1-flash" },
  "client": { "sessionId": "session-…", "title": "发起会话" },
  "initiator": {
    "nodeId": "hub-dev",
    "nodeName": "开发机",
    "description": "dev workstation"
  },
  "files": [
    { "digest": "sha256:…", "name": "frame.exr", "bytes": 1048576 }
  ]
}
```

响应：

```json
{
  "ok": true,
  "protocol": 1,
  "questId": "q-1a2b3c4d",
  "sessionId": "session-…",
  "title": "补一版渲染脚本",
  "workspace": { "id": "winbox/6b0e6f0e-…", "title": "渲染管线" },
  "permission": "workspace-write",
  "mode": "review",
  "duplicate": false,
  "notes": ["受托会话位于远端节点「渲染机」……"],
  "relay": {
    "originNodeId": "hub-dev",
    "targetNodeId": "winbox",
    "targetSessionId": "session-…"
  }
}
```

规则：

- `questId` 在 `origin_node_id` 范围内幂等。同 id 同 hash 返回第一次的结果并置
  `duplicate: true`；同 id 不同 hash 返回 `409 conflict`。
- 上面是**调用方发给 Hub** 的形状。Hub 转发给目标节点时会把 `initiator` 改写为：

  ```json
  {
    "nodeId": "guild-hub",
    "nodeName": "开发机（经 社区公会）",
    "description": "dev workstation",
    "origin": { "nodeId": "hub-dev", "nodeName": "开发机" }
  }
  ```

  `origin` 是 Hub 扩展，旧插件忽略。目标节点把报告文件存在 `initiator.nodeId` 的 blob
  命名空间下，所以必须是 Hub 才能取回；原始 origin 由 Hub 台账和 ACL 负责。Hub 的
  origin 身份来自认证 principal，不信任请求体里的 `initiator.nodeId`。
- 因此使用 Hub 时，目标节点的 `guild-receive` 节点×工作区表应把 Hub 当作受信节点；
  按 origin 区分的策略放在 Hub 的 ACL（后续切片）。
- Hub 的 origin 身份来自签名认证的 `X-Guild-Node`，不取自请求体的 `initiator.nodeId`；
  后者只用于展示，不能拿来冒用别的节点。
- `permission` 是请求提示，不是授权。目标节点返回的 `permission` 才是实际授予值。
- 带 `files` 时，调用方必须先把字节 `POST /blobs` 到 Hub；Hub 在转发前把字节推到目标
  节点。任一 digest 在 Hub 缺失返回 `409 blob-missing`；目标节点缺失返回同样错误。
- Hub 扩展字段 `relay` 可忽略；插件不会因为它改变行为。

### 4.4 `GET /quests/{questId}` 与 `POST /quests/status`

单条响应是插件的 `statusOfQuest` 形状：

```json
{
  "ok": true,
  "protocol": 1,
  "questId": "q-1a2b3c4d",
  "sessionId": "session-…",
  "status": "in_progress",
  "round": 1,
  "summary": "……",
  "outcome": "completed",
  "artifacts": [{ "path": "/work/out/frame.exr", "exists": true, "bytes": 1048576 }],
  "files": [{ "digest": "sha256:…", "name": "preview.png", "bytes": 204800 }],
  "title": "补一版渲染脚本",
  "archived": false,
  "running": false,
  "active": false,
  "checkedAt": 1797060000000
}
```

- `status` 只允许 `in_progress` / `completed` / `declined`，与插件一致。Hub 内部的
  `ACCEPTED`、`DISPATCHED`、`FAILED` 映射为 `in_progress` 或错误，见第 6 节。
- `summary` / `outcome` / `artifacts` / `files` 只在有报告时出现。
- 批量请求最多 200 条；单条失败返回 `{ok:false, questId, status:"missing", code, error}`，
  不影响其他条目。
- 别的发起节点的 quest 返回 `404`，不是 `403`，避免泄露 id 存在性。

### 4.5 append / resume / cancel

```json
// append
{ "sessionId": "session-…", "message": "继续，把第 3 版也渲出来", "round": 2, "mode": "review", "files": [] }
// resume
{ "sessionId": "session-…" }
// cancel
{ "sessionId": "session-…" }
```

响应分别带 `round`、`restored/delivered`、`cancelled`。`sessionId` 必须与 Hub 台账一致，
否则 `409 conflict`。`append` 的 `round` 缺省为 1；Hub 取 `max(当前轮, 请求轮)`。

### 4.6 `GET /events`

SSE 帧：

```text
event: ready
data: {"protocol":1,"node":{"id":"guild-hub","name":"社区公会"},"description":"Community guild hub"}

id: 42
event: quest.reported
data: {"type":"quest.reported","questId":"q-1a2b3c4d","sessionId":"session-…","round":1,"status":"completed","outcome":"completed","summary":"……","artifacts":[...],"reportedAt":1797060000000}

: ping
```

- 只推当前认证节点作为 origin 的事件；Hub 在订阅时按 `origin_node_id` 过滤。
- `id` 是持久事件序号；客户端可带 `Last-Event-ID` 重放。现有插件不发送该头，它靠
  status 对账；Hub 仍实现重放给未来的 Web 客户端。
- 心跳每 15 秒一行注释；代理必须关闭缓冲（`X-Accel-Buffering: no`）。
- 慢订阅者不阻塞报告落库；被丢弃的事件由 status/Last-Event-ID 补回。

### 4.7 Blob

上传：

```http
POST /guild-remote/v1/blobs
Content-Type: application/octet-stream
X-Guild-File-Name: frame.exr

<bytes>
```

响应：

```json
{ "ok": true, "protocol": 1, "digest": "sha256:…", "bytes": 1048576 }
```

- digest 由 Hub 计算，客户端不能自报；签名按空 body 校验（见 2.2 的例外）。
- 上传流大小超过 `max-file-bytes` 时在读取过程中终止连接并返回 413，不落半文件。
- 存储按 `owner_node_id` 隔离；调用方只能下载自己命名空间里的 digest。
- 单文件、单组限额由 `guild.control.max-file-bytes` / `max-files-per-set` /
  `max-file-set-bytes` 控制；超出返回 `413`。
- 报告文件由 Hub 从目标节点下载后存到发起节点命名空间；下载失败时事件省略 `files`
  并带 `filesUnavailable: true`。

## 5. SSE 事件类型

| 事件名 | 何时 | data |
|---|---|---|
| `ready` | 连接建立后立即 | `ReadyEvent`：`protocol`、`node`、`description` |
| `quest.reported` | 目标节点报告一轮完成/拒绝 | `QuestReportedEvent`：questId、sessionId、round、status、outcome、summary、artifacts、files、reportedAt |

Hub 不转发目标节点的其他事件（`ready` 除外），也不发明新的持久事件类型。`id` 只用于
重放，不进入 data。

## 6. 错误码与 HTTP 状态

现有插件按 **HTTP 状态** 归类（`401/403 → unauthorized`，`404 → not-found`，
`409 → conflict`，`5xx → server`，其余 4xx → request），body 里的 `code` 用于日志和
新客户端分支。因此 Hub 必须把语义映射到正确的状态：

| HTTP | `code` 示例 | 场景 | 插件看到 |
|---|---|---|---|
| 400 | `request` / `protocol` / `workspace-not-found` | 参数缺失、版本不符、workspace 无法解析 | `request` |
| 401 | `unauthorized` | 签名、时间戳、nonce、节点未注册 | `unauthorized`（终态） |
| 403 | `forbidden` / `files-disabled` / `over-ceiling` | ACL 拒绝、文件被禁用、请求权限超上限 | `unauthorized`（终态） |
| 404 | `not-found` | quest/节点/blob 不存在 | `not-found`（终态） |
| 409 | `conflict` / `blob-missing` | 幂等冲突、会话归档、文件未上传 | `conflict`（终态） |
| 413 | `request` | body 或文件超限 | `request` |
| 502 | `unreachable` / `files` / `server` | 目标节点不可达、文件转发失败 | `server`（可重试） |
| 503 | `node-offline` / `server` | 目标节点离线、Hub 正在恢复 | `server` |
| 504 | `timeout` | 目标节点超时 | `server` |

`error` 必须是人/模型可读的句子，指出节点、操作和下一步；禁止堆栈、密钥、签名。

## 7. 幂等与冲突

| 场景 | 结果 |
|---|---|
| 同 origin + 同 questId + 同 hash，已投递 | `200 duplicate:true`，不新建会话 |
| 同 origin + 同 questId + 不同 hash | `409 conflict` |
| 同 questId 但不同 origin，转到同一目标 | Hub 拒绝第二个（409）；目标台账只按 questId 索引 |
| 同 questId 但不同 origin，转到不同目标 | 各自独立 |
| 同轮重复 report | 事件唯一键丢弃；round 报告 upsert 不产生第二条 |
| append 重试同 round | 目标节点按 requestId 幂等；Hub 轮次不重复递增 |
| 文件重复 digest | 内容寻址，天然幂等 |

## 8. 与插件的配置示例

### 8.1 发起节点（DSH 侧）

```yaml
- id: session-guild
  config:
    control:
      enabled: true
      auth: ed25519
      nodeId: hub-dev
      nodeName: 开发机
      privateKeyFile: /home/me/.dsh/session-guild/node-key.pem
      peers:
        - id: guild-hub
          name: 社区公会
          publicKey: <GET /identity 返回的 publicKey>
    peers:
      - id: guild-hub
        name: 社区公会
        url: https://guild.example.com
        publicKey: <同上>
        timeoutMs: 30000
```

### 8.2 Hub 侧静态节点目录

```yaml
guild:
  nodes:
    - id: hub-dev
      name: 开发机
      url: http://192.168.0.10:3080
      public-key: <该节点 node-key.pub>
      origin: true
      worker: false
    - id: winbox
      name: 渲染机
      url: http://192.168.0.16:3080
      public-key: <该节点 node-key.pub>
      origin: true
      worker: true
```

信任方向要分清：

- **发起节点 → Hub**：Hub 用发起节点的公钥验签入站；发起节点不需要 Hub 公钥才能发出
  请求，但把 Hub 配成 `peers[]` 时通常一并写入，便于以后反向调用。
- **Hub → worker**：worker 用 `control.peers[]` 里 Hub 的公钥验签，必须登记；Hub 调用
  worker 时用的是自己的私钥。
- **worker 作为 origin → Hub**：如果 worker 也会发布委托，它的公钥同样要进 Hub 的节点
  目录。
- 受托节点不需要认识发起节点；它只认识 Hub。

### 8.3 受托节点（worker，DSH 侧）

worker 不需要知道发起节点，只需要信任 Hub：

```yaml
- id: session-guild
  config:
    control:
      enabled: true
      auth: ed25519
      nodeId: winbox
      nodeName: 渲染机
      privateKeyFile: C:/Users/me/.dsh/session-guild/node-key.pem
      listen: true
      allowedWorkspaces: [w-video]
      peers:
        - id: guild-hub
          name: 社区公会
          publicKey: <GET /identity 返回的 publicKey>
```

`allowedWorkspaces` 只决定暴露哪些工作区；接不接仍由本机 `guild-receive` 的本机策略
判断。使用 Hub 时，该策略的节点维度看到的是 `guild-hub`。

## 9. 兼容规则

1. 端点和字段只增不改；新增字段必须可选，旧客户端可忽略。
2. 不改变既有字段的类型、枚举值或语义。`status` 永远只有三个值。
3. 错误体保持 `{ok, code, error, protocol}`；`traceId` 是新增可选字段。
4. SSE 事件名和 data 形状保持；新增事件类型只能加不能替换。
5. 协议版本升级走 `/guild-remote/v2`，v1 至少保留一个发布周期。
6. 企业版实现同一份 `guild-api`；差异只在鉴权、存储、部署，不在 wire 形状。

## 10. 限额

| 项 | 默认 | 超限 |
|---|---|---|
| JSON 请求体 | 2 MiB | 413 `request` |
| quest 正文 | 1 MiB | 413 `request` |
| 报告 summary | 1 MiB | 截断并追加 `…[truncated]`，事件带 `truncated: true`（旧插件忽略该字段） |
| 单文件 | 64 MiB | 413 |
| 单次文件数 | 100 | 400 |
| 单次文件总量 | 256 MiB | 413 |
| 单次 status 批量 | 200 | 只处理前 200 条 |

限额是可配的；Hub 在转发前用自己的限额预检，目标节点收到请求后仍会再次校验。

## 11. 已知限制

- 现有插件的 SSE 客户端不发送 `Last-Event-ID`；断线重连依靠 status 对账，Hub 必须
  保证 status 与事件同源。
- 插件用 Node 的 `http/https` 发签名请求，浏览器 `EventSource` 不能带自定义头；
  Hub 的 SSE 需要 Node 客户端或反向代理注入凭据，未来可加短期查询凭据。
- 签名不加密正文；公网必须 TLS。
- 静态 token 认证不在社区版实现；需要兼容旧部署时，在反向代理层做额外鉴权不能替代
  节点签名（Hub 仍要求 Ed25519）。
