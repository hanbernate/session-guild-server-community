# 线协议 v1

> **v1.1 增补（实现中）**：新增 `POST /node`（节点全量上报 profile 与工作区，
> `workspaces[].descriptionUpdatedAt` 使用 Unix epoch 毫秒）与
> `GET /commissions/{commissionId}/blobs/{digest}`（按 `FileDescriptor` 拉取附件）；
> `POST /commissions/{commissionId}/report` 可携带 `files` 描述符；`publish` 的 201 表示
> “已到达 guild 并入队”，不表示目标已建会话。文本走 SSE，附件字节走拉取。
> 已实现的查询切片见 [query-slice.md](query-slice.md)。

Guild Server 对插件暴露的协议与 `dsh-session-guild` 的远端控制路由一致。规范的可机读版本是
[`guild-api/src/main/resources/openapi/guild-control-v1.yaml`](../guild-api/src/main/resources/openapi/guild-control-v1.yaml)；
本文解释语义、安全规则和兼容约束。

## 1. 版本与路径

| 项 | 值 |
|---|---|
| 协议版本 | `1` |
| 默认前缀 | `/guild-remote/v1` |
| 内容类型 | `application/json; charset=utf-8`，SSE 为 `text/event-stream` |
| 响应信封 | `{ "code": "", "error": null, "traceId": null, "data": {...} }` |

版本号只由路径前缀携带（`/guild-remote/v1`）；请求体和响应体不再带 `protocol`
字段。版本不兼容通过新的路径前缀表达（如 `/guild-remote/v2`），不做“尽力解析”。

## 1.1 统一响应信封

所有控制面响应都是同一个信封，业务数据放 `data`，系统层字段放外层：

```json
{
  "code": "",
  "error": null,
  "traceId": null,
  "data": { }
}
```

| 字段 | 含义 |
|---|---|
| `code` | 成功为空串；失败是稳定错误码（`conflict`、`not-found` 等），见第 6 节 |
| `error` | 模型可读的失败说明，仅失败时有值；禁止堆栈、密钥、签名 |
| `traceId` | 关联 id，同时写进请求日志 |
| `data` | 业务载荷，按端点是对象或数组；失败时不返回 |

响应类都继承 `HttpResponse<T>`，`T` 是该端点的 `XxxResponse.Data`。jsonbom 的
选择树描述的是 `data` 的结构，不包含信封字段。

## 2. 认证：Ed25519 / RSA 请求签名

Guild Server 的社区版接受 Ed25519 和 RSA 两种节点密钥。插件侧配置 `control.auth: ed25519` 或
`rsa`，Guild Server 侧为每个节点登记 SPKI 公钥。签名算法由登记公钥决定，不出现在鉴权串里，
所以 v1 的 header 形状对两种密钥完全一致。没有共享 token，也没有把 secret 放进委托正文。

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
| `signature` | 对 canonical text 的签名（Ed25519 或 SHA256withRSA），base64url |

签名串是“签名 + 编码”，不是加密：body 的机密性仍由 TLS/VPN 提供。服务端按
`X-Guild-Node` 找到登记的公钥，比较 `fingerprint`、检查时间窗和 nonce，再验签。

算法映射固定为：`Ed25519` 公钥用 Ed25519 验签，`RSA` 公钥用 SHA256withRSA
（RSASSA-PKCS1-v1_5 + SHA-256）验签。Guild Server 只按登记公钥选算法，不接受调用方自报算法，
避免降级到弱算法。`fingerprint` 仍是公钥 SPKI DER 的 SHA-256，与算法无关。

### 2.2 Canonical text

严格按下面的行拼接，`\n` 分隔，末尾没有额外换行：

```text
v1
<METHOD，大写>
<path + query，例如 /guild-remote/v1/commissions?x=1>
<timestamp>
<nonce>
<base64url(sha256(raw body bytes))>
```

要点：

- body 是**原始字节**，不是重新序列化后的 JSON；GET 的 body 为空字符串，其哈希是
  空串的 SHA-256（`47DEQpj8HBSa-_TImW-5JCeuQeRkm5NMpJWZG3hSuFU`）。
- **`POST /blobs` 是例外**：插件在开始流式上传前就算好签名，签的是空 body 的哈希，
  不是文件字节。Guild Server 必须按空 body 验签，再独立校验大小和 SHA-256。
- path 包含前缀和查询串，不包含 scheme/host。
- 时间戳来自 `X-Guild-Auth`，允许 ±300 秒；超出返回 401 并指出 timestamp。
- nonce 来自 `X-Guild-Auth`，在 TTL 内只能成功使用一次；Guild Server 用 `guild_nonce` 主键做原子防重放。
- 签名只覆盖身份与完整性，不加密 body。

### 2.3 没有公开端点

所有端点都必须签名。插件不需要服务端公钥：它主动连接配置好的服务端 SSE 端点，信任
这条连接；服务端只保存插件公钥，用来验证插件发来的请求。探活只用 Spring Actuator
（`/actuator/health`）；协议不再提供 `/health`，远端节点是否可用只由 SSE 链路状态决定。

TLS 不在本服务实现，由外层反向代理（如 nginx）终止；服务端只监听内网 HTTP。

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
| POST | `/availableNodes` | jsonbom 查询可用节点 + 嵌套工作区 | 200 |
| POST | `/node` | 节点全量上报 profile 与工作区快照 | 200 |
| POST | `/commissions` | jsonbom 查询委托 | 200 |
| GET | `/commissions/{commissionId}` | 读取单条委托（`?commissionSessionId=` 仅为直连方言的 wire 兼容参数，Guild Server 接受并忽略） | 200 |
| POST | `/commissions/publish` | 发布委托并下发 | 201 / 200（幂等） |
| POST | `/commissions/{commissionId}/append` | 追加/开新一轮 | 200 |
| POST | `/commissions/{commissionId}/resume` | 唤醒/恢复 commissionSession | 200 |
| POST | `/commissions/{commissionId}/report` | questAgent 回报一轮（上行） | 200 |
| GET | `/events` | SSE 下行流（双方共用） | 200 |
| POST | `/blobs` | 上传文件字节 | 201 |
| GET | `/commissions/{commissionId}/blobs/{digest}` | 下载已暂存文件 | 200 |

## 4. 端点语义

### 4.1 `POST /availableNodes`

请求由“筛选字段 + jsonbom 树”组成；`bom` 只放要返回的字段：

```json
{
  "nodeId": "winbox",
  "group": "render-team",
  "bom": {
    "nodes": {
      "id": "",
      "name": "",
      "groups": "",
      "workspaces": {
        "id": "",
        "title": "",
        "descriptionUpdatedAt": "yyyy-MM-dd'T'HH:mm:ss.SSSXXX"
      }
    }
  }
}
```

- BOM 定义只有对象和叶子，没有 `[]`：`groups` 这类标量列表用 `""` 选择整个列表，`workspaces` 这类对象列表用嵌套对象逐字段选择。返回结构可以是数组、集合或 Flux。
- 日期/时间字段的 BOM 叶子值是 Java `DateTimeFormatter` pattern（如
  `yyyy-MM-dd'T'HH:mm:ss.SSSXXX`），由 `DateTimeValueHandler` 按 UTC 和 `Locale.ROOT` 把源时间
  转成调用方要求的格式；空值用 `ISO_INSTANT`，`epochMillis`/`epochSeconds` 也可作为便捷值。
  入参时间字段使用 Unix epoch 毫秒；不经过 BOM 的出向时间统一返回 ISO 字符串。

响应只包含 `bom` 里出现的字段：

```json
{
  "code": "",
  "data": {
    "nodes": [
      {
        "id": "winbox",
        "name": "渲染机",
        "groups": ["render-team", "ops"],
        "workspaces": [
          {
            "id": "6b0e6f0e-…",
            "title": "渲染管线"
          }
        ]
      }
    ]
  }
}
```

- 节点按调用方 ACL 过滤；离线节点直接摘除，已有委托保持 `in_progress`。
- `nodeId` 和 `group` 都是普通筛选字段，不放进 `bom`；`group` 只返回属于该组的节点。
- `groups` 是节点所属的组列表，对应 `guild_group_member`；组只决定 ACL 与筛选，不是执行池。
- 响应不再带 `ok`：成功时 `code` 为空串、业务数据在 `data.nodes`，失败走统一信封。
- 不返回路径，也不返回 worker 公钥；调用方不直接连接 worker。
- `workspaces` 从属于父节点，所以不再重复 `nodeId` / `nodeName`；归属由父节点决定。
- workspace 的 `id` 只是该节点内的 workspace id；调用方从父节点取得 `nodeId` 时不需要解析或拼接字符串。

### 4.2 `POST /commissions`

按 id 批量读取委托；请求体只有 id 列表和 `bom`：

```json
{
  "commissionIds": ["q-1a2b3c4d"],
  "bom": {
    "commissions": {
      "commissionId": "",
      "status": "",
      "summary": "",
      "artifacts": {
        "file": "",
        "description": ""
      }
    }
  }
}
```

响应：

```json
{
  "code": "",
  "data": {
    "commissions": [
      {
        "commissionId": "q-1a2b3c4d",
        "status": "in_progress",
        "summary": "……"
      }
    ]
  }
}
```

- 只返回当前认证节点作为 origin 的委托。
- 只按 id 查询：没有 `status`、`workspace`、`round`、`limit` 这些筛选或分页字段。
- `commissionIds` 必填，最多 200；空列表返回空结果，不返回全量。
- 只有 `bom` 里出现的字段会被填充；不需要的字段返回 `null`/缺省。
- `data.commissions[]` 的元素是独立的 `Commission` 对象；单条读取用
  `GET /commissions/{commissionId}`，批量读取用 `POST /commissions`，按需返回靠 jsonbom。

### 4.3 `POST /commissions/publish`

发布请求：

```json
{
  "nodeId": "winbox",
  "workspaceId": "6b0e6f0e-…",
  "title": "补一版渲染脚本",
  "commission": "……需求正文（含回报纪律）……",
  "commissionValue": 1000,
  "group": "render-team",
  "access": "750",
  "sandboxPermission": "workspace-write",
  "routing": {
    "reason": "用户选择了渲染工作区",
    "source": "user_selected"
  },
  "client": {
    "nodeId": "hub-dev",
    "nodeName": "开发机",
    "description": "dev workstation",
    "sessionId": "session-…",
    "title": "发起会话"
  },
  "files": [
    { "digest": "sha256:…", "name": "frame.exr", "bytes": 1048576 }
  ]
}
```

响应：

```json
{
  "code": "",
  "data": {
    "commissionId": "q-1a2b3c4d",
    "duplicate": false,
    "notes": ["commissionSession 位于远端节点「渲染机」……"]
  }
}
```

规则：

- `commissionId` 由 Guild Server 生成并在响应里返回，调用方不要自己生成；后续 `append` / `resume` /
  查询都用它。它在 `origin_node_id` 范围内唯一。
- 幂等键是 `origin_node_id` + 请求内容哈希：同 origin 同哈希返回第一次的结果并置
  `duplicate: true`，内容不同则是另一条新委托。因为 `commissionId` 由服务端生成，调用方
  无法用它做重试去重，重试要保证请求内容一致。
- 响应不复述请求里已有的内容：`title`、`workspaceId`、`files`、`group`、`access`、
  `sandboxPermission` 都是入参，不在 `data` 里重复。`data` 只给服务端生成的 `commissionId` 和
  调用方无法得知的事实（`duplicate`、`notes`）。
  解析后的有效 group / ACL 用 `POST /commissions` 的 `Commission.group`、`Commission.access` 读。
- `client` 是原始 questClient：节点、会话和展示信息。server 用认证后的 principal 填
  `client.nodeId`，请求体里的该字段只作为展示提示，不能用来冒用别的节点。
- `routing` 必填：`{reason, source}`，`source` 取 `user_selected` / `model_inferred`，
  用于让接收端理解为什么选择了这个节点和工作区。
- `guild` 不再出现在请求参数里：`guild` 是 guild-server（Guild Server）本身，由 Guild Server 在转发时
  用自己的节点身份填入，客户端无法指定。
- 原始 questClient 由 `client_json`、guild 信息由 `guild_json` 负责，后者只由 Guild Server 写入。
- Guild Server 暂存 `files` 描述符对应的字节，有读权限的一方可通过
  `GET /commissions/{commissionId}/blobs/{digest}` 拉取；`artifacts` 只保存对同一报告
  `files` 的引用。字节不进入 SSE。
- `commission` 正文自己包含回报纪律（review/unattended 之类的文字）；协议不再有 `mode`
  字段，也没有 `selection`。调用方要把“完成后先给谁确认/是否立即回报”写进需求正文。
- `commissionValue` 是委托价值：可省略的非负整数，缺省为 `0`，负数返回 `400`。
- `group` 是 ACL 受众，可省略；省略时用 owner（发布者）所属的主 group。`workspaceId` 仍是执行目标；
  group 不是 worker 池，不会改变“一个任务一个目标节点”。响应里的 `group` 是解析后的有效 group。
  如果 owner 没有主 group 或归属有歧义，发布返回 400/403，要求显式指定 group。
- `access` 是任务级 ACL，使用三位八进制字符串，依次是 `owner` / 有效 group / `other`：
  - 4：读正文、状态、报告、事件；
  - 2：追加/steer；不允许改写已发布正文；
  - 1：领取/执行/提交完成或拒绝报告。
  默认 `750`。插件侧只发送和接收这个三位字符串，不使用 `rwx` 符号或 `{owner,group,other}` 对象；
  owner 由认证 principal 决定，不能自报。
- `sandboxPermission` 是目标机器的 sandbox preset，不是任务 ACL；两者独立。
- 带 `files` 时，调用方先把字节 `POST /blobs` 到 server；任务事件只带 digest/name/bytes，
  Guild Server 在转发前把字节推给目标节点。任一 digest 缺失返回 `409 blob-missing`。

### 4.4 append / resume

```json
// append
{ "message": "继续，把第 3 版也渲出来", "round": 2, "files": [] }
// resume（body 可以为空，commissionId 由路径给出）
{}
```

- `append` 的响应就是统一信封，`data` 是空对象 `{}`：请求里已经带上了调用方知道的
  全部信息（`round` 等），接收方不再复述。成功与否看 `code`。
- 协议里没有 commissionSession 的 `sessionId`：`commissionId` 是唯一标识，接收方用它在自己的台账里
  定位会话。调用方既不能指定、也不需要知道目标会话 id。
- `append` 的 `round` 缺省为 1，Guild Server 取 `max(当前轮, 请求轮)`。
- `resume` 的响应 `data` 只给调用方无法得知的两件事：`restored`（是否把归档会话恢复）
  和 `delivered`（唤醒消息是否投递），不回显 `commissionId`。

没有 cancel 端点：插件不提供取消委托的能力，委托只以 `completed` / `declined` 结束。
要停止一个委托，由 commissionSession 里的人直接操作那台机器。

### 4.5 `POST /commissions/{commissionId}/report`

questAgent 节点回报一轮，是接收方的**上行**半边：

```json
{
  "round": 1,
  "report": {
    "seq": 5,
    "outcome": "completed",
    "summary": "……",
    "artifacts": [{ "file": 0, "description": "主画面输出" }],
    "files": [{ "digest": "sha256:…", "name": "frame.exr", "bytes": 1048576 }],
    "truncated": false
  }
}
```

- `report.outcome` 取值为 `ask` / `accepted` / `declined` / `completed`；`ask`、`accepted`
  是轮内事件，只有 `completed`、`declined` 结束本轮。
- `report.seq` 是同一轮内的上报序号，`round` 是轮次；两者都必填。
- 不带 `sessionId`：questAgent 就是会话持有者，Guild Server 用 `commissionId` 定位。
- 产物用 `artifacts` 引用同一报告的 `files`：每条只保存 `{ file, description? }`，`file` 是指向 `files` 数组的 0 起始下标；Guild Server 不存产物本体。
- `declined` 报告可带 `suggestedNodeId`、`suggestedWorkspaceId`（与 publish 的独立参数一致）与
  `workspaceDescriptionUpdatedAt`（入参为 Unix epoch 毫秒）；SSE 的 `latestReport` 使用同名字段，
  出向按 BOM 日期 pattern 格式化（默认 ISO）；查询结果中的 `Commission` 字段集以 OpenAPI/Java
  定义为准。
- 响应是统一信封，`data` 为空对象。
- Guild Server 收到后落轮次、结算委托，并向 questClient 发 `commission.reported`。

### 4.6 `GET /events`

SSE 帧：

```text
event: ready
data: {"node":{"id":"guild-hub","name":"社区公会"},"description":"Community Guild Server"}

id: 42
event: commission.reported
data: {"type":"commission.reported","commissionId":"q-1a2b3c4d","currentRound":{"round":1,"acceptance":"pending","question":null,"latestReport":{"seq":5,"outcome":"completed","summary":"……","artifacts":[{"file":0,"description":"……"}],"files":[...]}}}

: ping
```

- 只推当前认证节点作为 origin 的事件；Guild Server 在订阅时按 `origin_node_id` 过滤。
- `id` 是持久事件序号；客户端可带 `Last-Event-ID` 重放。现有插件不发送该头，它靠
  status 对账；Guild Server 仍实现重放给未来的 Web 客户端。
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
{ "code": "", "data": { "digest": "sha256:…", "bytes": 1048576 } }
```

- digest 由 Guild Server 计算，客户端不能自报；签名按空 body 校验（见 2.2 的例外）。
- 上传流大小超过 `max-file-bytes` 时在读取过程中终止连接并返回 413，不落半文件。
- 存储按 `owner_node_id` 隔离，且只是**中继暂存**：Guild Server 在 publish/append 转发前把字节
  推给目标节点，之后可以清理。
- 单文件、单组限额由 `guild.control.max-file-bytes` / `max-files-per-set` /
  `max-file-set-bytes` 控制；超出返回 `413`。
- 下载端点：`GET /commissions/{commissionId}/blobs/{digest}` 由有读权限的一方拉取已暂存字节；
  响应带 `X-Guild-Digest`、`X-Guild-File-Name`、`Content-Disposition`、`Content-Length`。
- `artifacts` 只是同一报告 `files` 的下标引用；产物字节不进入 SSE，也不允许客户端自报 digest。

## 5. SSE 事件类型

一条委托的两侧都是**上行 HTTP、下行 SSE**：

- questClient：`publish` / `append` / `resume` / `uploadBlob` / 查询走 HTTP，收 `commission.reported`。
- questAgent：收 `commission.assigned` / `commission.appended` / `commission.resumed` / `blob.uploaded`，
  用 `POST /commissions/{commissionId}/report` 回报。

| 事件名 | 方向 | 何时 | data |
|---|---|---|---|
| `ready` | Guild Server → 订阅方 | 连接建立后立即 | `ReadyEvent`：`node`、`description` |
| `commission.assigned` | Guild Server → questAgent | 有人向本节点发布了委托 | `CommissionAssignedEvent`：commissionId、nodeId、workspaceId、title、commission、commissionValue、group、access、sandboxPermission、client、routing、guild、files |
| `commission.appended` | Guild Server → questAgent | 追加投递或开新一轮 | `CommissionAppendedEvent`：commissionId、message、round、files |
| `commission.resumed` | Guild Server → questAgent | 唤醒/恢复 commissionSession | `CommissionResumedEvent`：commissionId |
| `blob.uploaded` | Guild Server → questAgent | 有附件可用 | `BlobUploadedEvent`：digest、name、bytes |
| `commission.reported` | Guild Server → questClient | questAgent 回报一轮 | `CommissionReportedEvent`：commissionId、currentRound{round, acceptance, question, latestReport} |

- Guild Server 不发明新的持久事件类型；新增事件只能加，不能替换既有名字。
- `id` 只用于重放，不进入 data。
- 事件不套 `HttpResponse` 信封：`data:` 就是事件载荷本身，校验失败靠 401 断流。

## 6. 错误码与 HTTP 状态

现有插件按 **HTTP 状态** 归类（`401/403 → unauthorized`，`404 → not-found`，
`409 → conflict`，`5xx → server`，其余 4xx → request），body 里的 `code` 用于日志和
新客户端分支。因此 Guild Server 必须把语义映射到正确的状态：

| HTTP | `code` 示例 | 场景 | 插件看到 |
|---|---|---|---|
| 400 | `request` / `workspace-not-found` | 参数缺失、nodeId/workspaceId 语法错或 workspace 不存在 | `request` |
| 401 | `unauthorized` | 签名、时间戳、nonce、节点未注册 | `unauthorized`（终态） |
| 403 | `forbidden` / `files-disabled` / `over-ceiling` | ACL 拒绝、文件被禁用、请求权限超上限 | `unauthorized`（终态） |
| 404 | `not-found` | commission 或节点不存在 | `not-found`（终态） |
| 409 | `conflict` / `blob-missing` | 幂等冲突、会话归档、publish 引用的上传不存在 | `conflict`（终态） |
| 413 | `request` | body 或文件超限 | `request` |
| 502 | `unreachable` / `files` / `server` | 目标节点不可达、文件转发失败 | `server`（可重试） |
| 503 | `node-offline` / `server` | 目标节点离线、Guild Server 正在恢复 | `server` |
| 504 | `timeout` | 目标节点超时 | `server` |

失败时信封里 `code` 是上表的错误码，`data` 为 `null`。`error` 必须是人/模型可读的句子，
指出节点、操作和下一步；禁止堆栈、密钥、签名。

## 7. 幂等与冲突

| 场景 | 结果 |
|---|---|
| 同 origin + 同请求哈希，已投递 | `200`，`data.duplicate:true`，不新建会话 |
| 同 origin + 不同请求哈希 | 新委托，Guild Server 生成新的 `commissionId` |
| 不同 origin 的同名 `commissionId` | 不会发生：Guild Server 生成 id，台账主键是 `(origin_node_id, commissionId)` |
| 同轮重复 report | 事件唯一键丢弃；round 报告 upsert 不产生第二条 |
| append 重试同 round | 目标节点按 requestId 幂等；Guild Server 轮次不重复递增 |
| 文件重复 digest | 内容寻址，天然幂等 |

## 8. 配置归属

服务端只负责：

- 保存插件注册时上报的公钥（`guild_node.public_key`）；
- 保存插件的 nodeId、描述、工作区和链路状态；
- 用这些公钥验证插件发来的 SSE 连接、发布/回报请求。

插件侧：

- 配置 guild-server 的 SSE URL；
- 配置自己的 nodeId 和私钥（`X-Guild-Node` + `X-Guild-Auth`）；
- **不需要** guild-server 的公钥，也不需要调用 `/identity`；
- 具体配置项由插件仓库的 `docs/remote.md` 维护，本仓库不重复。

TLS 由外层 nginx/反代终止；服务端只监听内网 HTTP，不配置证书。

## 9. 兼容规则

当前插件尚未完成实现，v1 契约尚未冻结；本阶段以 `GuildControlApi`、wire DTO 和 OpenAPI 为准，
不保留旧字段或旧路由兼容。插件实现完成后冻结 v1，此后：

1. 端点和字段只增不改；新增字段必须可选，旧客户端可忽略。
2. 不改变既有字段的类型、枚举值或语义；具体取值以对应 Java 枚举和 OpenAPI 为准。
3. 所有响应保持 `{code, error, traceId, data}` 信封；业务字段只能加在 `data` 里。
4. SSE 事件名和 data 形状保持；新增事件类型只能加，不能替换。
5. 破坏性变更走 `/guild-remote/v2`，v1 至少保留一个发布周期。
6. 企业版实现同一份 `guild-api`；差异只在鉴权、存储、部署，不在 wire 形状。
7. 文件由 `POST /blobs` 暂存，有读权限的一方通过
   `GET /commissions/{commissionId}/blobs/{digest}` 拉取；字节不走 SSE。

## 10. 限额

| 项 | 默认 | 超限 |
|---|---|---|
| JSON 请求体 | 2 MiB | 413 `request` |
| commission 正文 | 1 MiB | 413 `request` |
| 报告 summary | 1 MiB | 截断并追加 `…[truncated]`，事件带 `truncated: true`（旧插件忽略该字段） |
| 单文件 | 64 MiB | 413 |
| 单次文件数 | 100 | 400 |
| 单次文件总量 | 256 MiB | 413 |
| 单次按 id 查询 | 200 | 只处理前 200 条 |

限额是可配的；Guild Server 在转发前用自己的限额预检，目标节点收到请求后仍会再次校验。

## 11. 已知限制

- 插件断开 SSE 只影响可用节点列表；已有委托保持 `in_progress`，重连后按 status 对账。
- 插件用 Node 的 `http/https` 发签名请求，浏览器 `EventSource` 不能带自定义头；
  Guild Server 的 SSE 需要 Node 客户端或反向代理注入凭据，未来可加短期查询凭据。
- 签名不加密正文；公网必须由外层反代终止 TLS。
- 静态 token 认证不在社区版实现；需要兼容旧部署时，在反向代理层做额外鉴权不能替代
  节点签名（Guild Server 要求 Ed25519 或 RSA 节点签名）。
