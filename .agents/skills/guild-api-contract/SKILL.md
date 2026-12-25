---
name: guild-api-contract
description: guild-api 插件契约边界、wire 兼容、OpenAPI/测试同步、改 API 后向插件发委托的流程
---

# guild-api 插件契约规范

改 API 之前先读这一页。`guild-api` 是**插件**消费的 wire 契约，不是服务端内部框架；
社区版与企业版共用它，`dsh-session-guild` 插件在独立仓库按它发请求、解信封、收 SSE。

## 1. guild-api 放什么 / 不放什么

| 放 | 位置与例子 |
|---|---|
| HTTP 端点契约 | `guild-api/src/main/java/io/github/hanbernate/guild/api/web/GuildControlApi.java`：11 个端点的路径、方法、参数绑定、Swagger 注解、`GuildPrincipal.ATTRIBUTE` 读取 |
| wire 请求/响应 DTO | `web/request/*`、`web/response/*`、`web/response/event/*`、`web/FileDescriptor`；普通 JavaBean，不用 record |
| 共享 model | `model/GuildPrincipal`、`model/CommissionStatus`、`model/CommissionOutcome`、`model/GuildEventType` |
| 标识与常量 | `ValidationUtils`（commissionId/nodeId/group/digest/workspaceId 语法）、`GuildProtocol`（`CONTROL_PATH=/guild-remote/v1`）、`GuildHeaders` |
| 错误契约 | `error/GuildErrorCode`（wire code + HTTP 状态 + terminal）、`error/GuildException` |
| 认证原语 | `auth/GuildAuthToken`、`auth/GuildCanonicalRequest`、`auth/GuildSignatures`（Ed25519 与 SHA256withRSA） |
| 静态契约 | `guild-api/src/main/resources/openapi/guild-control-v1.yaml`（审阅用；运行时文档由 Swagger 注解生成） |

| 不放 | 应该在哪里 |
|---|---|
| `@RestController`、信封构造、201/200 选择、SSE 帧、下载头、错误映射 | 各 edition 的 `adapter/in/web`；社区版是 `guild-server-community/src/main/java/io/github/hanbernate/guild/server/adapter/in/web/GuildControlController.java` |
| orchestrator、命令/查询/结果对象 | 各 edition 的 `application/orchestrator`；社区版同名包 |
| 仓储、JDBC、schema、迁移、relay、配额计算 | `adapter/out/persistence`、`config`、`domain`；api 模块没有业务实现 |
| `JsonBomMapper`/响应裁剪逻辑、业务规则、ACL 判定 | 业务规则/ACL 在 service；响应 jsonbom 在 edition 的 HTTP adapter，orchestrator 只用 `BomAdapter` 转上游 BOM。`Bom`/`@BomMapping` 是 wire 契约类型/声明，可以放在 api |

判定口诀：**插件能看到的东西放 api，edition 怎么实现的东西不放 api。**

## 2. wire 契约纪律

协议版本只由路径前缀携带（`/guild-remote/v1`），请求/响应体里没有 `protocol` 字段。
所有 JSON 响应都是统一信封：

```json
{ "code": "", "error": null, "traceId": null, "data": {} }
```

- 成功 `code` 为空串；失败 `code` 是稳定错误码，`data` 不返回，`error` 必须是人/模型可读的句子（禁止堆栈、密钥、签名）。
- SSE 帧**不套**信封：`data:` 就是事件载荷；鉴权失败靠 401 断流。
- 认证只有两个头：`X-Guild-Node` 与 `X-Guild-Auth`（`v1.<timestamp>.<nonce>.<fingerprint>.<signature>`）。
  时间窗默认 ±300 秒；**没有 nonce 表**，重放防护靠时间窗；`GuildPrincipal.authNonce` 只用作
  resume 这类无内容命令的幂等键，不是授权输入。
- 签名覆盖**原始 body 字节**，不是重新序列化的 JSON；GET 与 `POST /blobs`、下载端点签**空 body**
  的 SHA-256。算法只由登记公钥决定，token 里不带算法。

HTTP 状态是插件的重试分类依据，不能只靠 body 里的 `code`：

| HTTP | 典型 `code` | 场景 | 插件行为 |
|---|---|---|---|
| 400 | `request` / `workspace-not-found` / `protocol` | 参数缺失、nodeId/workspaceId 语法错或 workspace 不存在 | 不重试 |
| 401 | `unauthorized` | 缺头、签名/指纹/时间窗失败、节点未注册 | 终态 |
| 403 | `forbidden` / `files-disabled` | ACL 拒绝、文件被禁用 | 终态 |
| 404 | `not-found` | commission/节点/附件不存在或未关联 | 终态 |
| 409 | `conflict` / `blob-missing` | 幂等冲突、publish 引用的上传缺失 | 终态 |
| 410 | `blob-expired` | 附件保留期已过 | 终态，不重试 |
| 413 | `quota-exceeded` / `request` | body、单文件或单组文件超限 | 不重试 |
| 502 | `unreachable` | 目标节点不可达、转发失败 | 可重试 |
| 503 | `node-offline` / `files-unsupported` / `server` | 目标离线、Guild Server 恢复中、能力不具备 | 可重试 |
| 504 | `timeout` | 目标超时 | 可重试 |

SSE 事件名与关键字段（名字只能加，不能替换）：

| 事件 | data 关键字段 |
|---|---|
| `ready` | `node{id,name}`、`description` |
| `commission.assigned` | `commissionId`、`nodeId`、`workspaceId`、`title`、`commission`、`commissionValue`、`group`、`access`、`sandboxPermission`、`client`、`routing`、`guild`、`files` |
| `commission.appended` | `commissionId`、`message`、`round`、`files` |
| `commission.resumed` | `commissionId` |
| `blob.uploaded` | `digest`、`name`、`bytes` |
| `commission.reported` | `commissionId`、`currentRound{round, acceptance, question, latestReport}` |

端点语义要点：

- `POST /commissions/publish` 的 **201 = 委托已到达 guild 并入队，不表示目标已建会话**；
  目标建会话、执行、回报都要靠后续 SSE 或 `POST /commissions` 对账确认。幂等重放是 200 +
  `data.duplicate:true`，不新建委托。
- `POST /node` 是节点**全量**上报 profile 与工作区：列表里没有的 workspace 会从发现结果消失，
  空数组表示当前不暴露；`workspaces[].descriptionUpdatedAt` 使用 Unix epoch 毫秒，
  响应 `data` 是 `{nodeId, workspaceCount, updatedAt}`。
- 附件先 `POST /blobs`（响应 `data` 为 `{digest,bytes}`，digest 由 Guild Server 计算），再在
  publish/append/report 的 `files:[{digest,name,bytes}]` 里引用；字节由有读权限的一方
  `GET /commissions/{commissionId}/blobs/{digest}` 拉取，响应带 `X-Guild-Digest`、`X-Guild-File-Name`、
  `Content-Disposition`、`Content-Length`。
- report 的 `files` 是文件传输层描述符；`artifacts` 只保存 `{ file, description? }`，`file` 是指向同一报告 `files` 的 0 起始下标。
  文本、摘要、产物引用走 SSE，文件字节永远不走 SSE。
- 上行 report 请求是 `{round, report:{seq, outcome, summary, ...}}`；`seq`、`round` 必填，
  `outcome` 取 `ask|accepted|declined|completed`。`CommissionReportedEvent` 用
  `currentRound{round, acceptance, question, latestReport}` 承载当前轮快照。
- `declined` 报告的改投反馈字段 `suggestedNodeId`、`suggestedWorkspaceId`、`workspaceDescriptionUpdatedAt` 定义在
  `CommissionReport` 上，SSE 的 `latestReport` 与上行 report 使用同名字段；查询结果的
  `Commission` 字段集以 OpenAPI/Java 为准。入参时间字段使用 Unix epoch 毫秒；BOM 日期字段的
  叶子值是 Java `DateTimeFormatter` pattern（UTC + `Locale.ROOT`，空值用 `ISO_INSTANT`，
  另支持 `epochMillis`/`epochSeconds`），由 `DateTimeValueHandler` 格式化。
- 没有 cancel 端点；委托只以 `completed` / `declined` 结束。

**异常纪律**：项目代码统一抛 `GuildException`（带 `GuildErrorCode`），不要直接抛
`IllegalArgumentException`/`IllegalStateException` 等 JDK 异常；由其他异常触发时，把原异常放进
`GuildException` 的 `cause`。`GuildException` 是 `guild-api` 的共享错误契约，控制器只按 code 映射 HTTP。
社区版控制器继承 `BaseGuildController`，通用 `@ExceptionHandler`（GuildException、参数校验）只写一份。

**当前阶段的契约纪律**：插件尚未完成实现，v1 契约尚未冻结；本阶段以 `GuildControlApi`、wire
DTO 和 OpenAPI 为准，不保留旧字段/旧路由兼容。插件实现完成后冻结 v1，此后才执行“只增不改”；
改字段类型、删字段、改语义或枚举含义必须新开 `/guild-remote/v2`。

## 3. 改 API 的检查清单

1. 改 `GuildControlApi`：路径、方法、`@RequestAttribute`、Swagger 注解。新增端点必须同时加
   `@Operation`、`@SecurityRequirement` 与错误响应说明。
2. 改 `web/request` / `web/response`：字段尽量可空；HTTP 字段校验用 JSR303 注解
   （`@NotBlank`、`@Pattern`、`@Size`、`@Valid` 等）和参数级约束。**不要在 setter、DTO 构造器或控制器里
   重复手写字段校验**；路径/Header/Query 参数也在 `GuildControlApi` 上标注约束。`ValidationUtils.require*`
   只用于内部领域对象和解析器的不变量（Bean Validation 不会自动作用于直接构造），
   不用于 HTTP DTO 的字段校验。新字段在旧插件眼里必须可忽略。
   request 和 response 形状相同时用独立的 request 类型（例如 `FileDescriptorRequest` /
   `CommissionReportRequest`）承载 JSR 约束；**response/result DTO 不加校验注解，也不做结果校验**。
3. 改 `openapi/guild-control-v1.yaml`：paths、schemas、responses 与 Java 注解保持同名同形；
   这是两个 edition 的审阅基准。
4. 更新 `guild-api/src/test/java/io/github/hanbernate/guild/api/web/GuildControlContractTest.java`：
   端点数量（当前 11）、DTO 默认值与校验、错误码映射、事件名、SSE 字段。
5. 更新社区版 `guild-server-community/src/test/java/io/github/hanbernate/guild/server/adapter/in/web/GuildControlControllerTest.java`：
   DTO ↔ 命令/查询映射、201/200、下载头、错误信封、SSE 帧。
6. 检查共享类型：`ValidationUtils` 的 id 语法、`GuildPrincipal` 的 attribute/构造器、`GuildErrorCode`
   的 wire code 与 HTTP 状态、`GuildProtocol` 的路径常量是否要同步。
7. 当前插件未完成、v1 未冻结时以 OpenAPI/Java 为准做契约收敛；冻结后再确认 wire 变更
   additive：不删字段、不改类型、不改已有 `status`/`outcome` 的取值，新事件/新错误码只追加。
8. 确认适配点没被放进 api：控制器、orchestrator、命令/查询、结果对象、`JsonBomMapper`/响应裁剪仍属于
   edition；`Bom`/`@BomMapping` 作为 wire 请求/响应契约保留在 api。企业版只需实现同一个
   `GuildControlApi` 和自己的 orchestrator。
9. 跑第 7 节验证命令；若插件行为需要跟着改，按第 4 节发委托。

## 4. 改完 API 后向插件发委托（重点）

**为什么发委托**：`dsh-session-guild` 是独立仓库，插件端读不到服务端工作区，服务端也不该
伸手改插件源码；插件是否兼容只能由插件仓库自己改、自己测、自己回报。跨工作区用 guild commission
（`guild_publish_commission`）把任务发到插件工作区，本机参考 checkout 是
`/home/liumenghan/dsh-workspace-guild/0.0.x`。

委托必须**自包含**，至少写清：

1. 目标与范围：这次新增/修改哪个端点、对应服务端 commit、要求插件达到什么行为。
2. 端点：方法 + 完整路径（含 `/guild-remote/v1` 前缀）+ 请求头。
3. 签名：canonical text 六行格式、时间窗、`X-Guild-Node`/`X-Guild-Auth`、空 body 签名的例外
   （`POST /blobs`、GET、下载）。
4. 请求/响应 JSON：完整示例，含 `{code,error,traceId,data}` 信封与字段类型；不要只说“参考服务端”。
5. 错误码：可能出现的 HTTP 状态 + `code`，以及哪些该重试、哪些终态。
6. SSE：事件名、`data` 字段、`id`/`Last-Event-ID` 语义；文本/摘要走 SSE、字节走拉取。
7. 兼容与降级：旧 Guild Server 缺路由时返回什么、插件应告警还是失败；未知字段/未知事件如何忽略。
8. 测试要求：按插件仓库现有 `node --test` 入口覆盖请求构造、信封解包、错误分类、事件处理；
   在报告里给出实际命令与结果。
9. 验收标准：可观察的行为，例如“收到 `commission.reported.files` 后能拉取并校验 SHA-256”。

委托里明确写：**不要改服务端仓库**；契约以服务端指定 commit 的 `GuildControlApi` + OpenAPI 为准；
插件只依赖 wire，不引用任何 Java 类。

要求插件回报：commit hash、测试命令与结果、改动文件清单、未决问题/需要服务端确认的点。
服务端契约变化（例如 `CommissionReportedEvent.files` 从无到有）必须同步通知插件：字段形状、
下载端点、鉴权与 410 语义都要写进委托，不能假设插件会自己发现。

## 5. 插件兼容性检查

- guildServer 模式是**单向**的：插件主动发 HTTP/SSE，服务端不反向调用插件；服务端要传达的
  信息只能走 SSE，不能设计“服务端回调插件”的端点。
- `publish` 返回 201 后不要假设目标已建会话；插件用 `POST /commissions` 对账、用 SSE 收事件。
- 附件字节只走 `GET /commissions/{commissionId}/blobs/{digest}`；`blob.uploaded` 只是通知，不是下载指令。
  401/403/404/410 不重试，5xx/超时按退避重试。
- 工作区上报是 `ready` 后的全量快照（上限 500）；旧 Guild Server 返回 404 时插件告警并继续对账。
- `files` 与 `artifacts` 不能混：`files` 是可拉取的文件描述符，`artifacts` 只保存指向同一报告 `files` 的 `{file, description?}`。
- 插件按 HTTP 状态分类，未知 `code` 按 `request`；未知事件/字段必须能忽略。
- wire 上没有 commissionSession `sessionId`：`commissionId` 是唯一标识，`client.sessionId` 只是 questClient 展示信息。
- 没有 cancel：不要新增取消端点，也不要让插件依赖取消语义。

## 6. 反模式

| 反模式 | 后果 | 正确做法 |
|---|---|---|
| 在 `guild-api` 加 `@RestController` | 两个 edition 的适配器被绑死，企业版无法换实现 | 控制器留在各 edition 的 `adapter/in/web` |
| 把 orchestrator/命令/查询放 api | api 出现应用层语义，两个 edition 无法各自编排 | orchestrator 放 edition 的 `application/orchestrator` |
| 用 wire DTO 做 orchestrator 参数/返回 | 传输层污染应用层，jsonbom/信封渗进用例 | orchestrator 只收 `Mono<Command>`/`Mono<Query>`，只返结果对象 |
| 改已有字段类型、删字段、改语义 | 旧插件解析失败或行为改变 | 只加可选字段；破坏性变更走 `/v2` |
| 给枚举/错误码改含义或复用旧 code | 插件按旧语义重试/终态，事故放大 | 新增 code，保留旧映射 |
| 把 `artifacts` 当字节传输 | SSE 膨胀、Guild Server 存产物、超时 | 字节走 blob 上传 + 按 commission 拉取 |
| 让插件读服务端源码/引用 Java 类 | 插件与 edition 耦合，无法独立发布 | 只依赖 wire + OpenAPI，委托里写全形状 |
| 服务端反向调用插件 | 破坏 NAT/单向信任模型，插件无入站路由 | 所有下行信息走插件主动建立的 SSE |
| 用 200 + 错误 `code` 掩盖失败 | 插件按状态判重试，错误被当成成功 | 语义映射到 4xx/5xx，body 里再给 `code` |
| 在控制器里写业务规则/查询 | 用例散落，测试要起 HTTP | 控制器只做 DTO ↔ 命令/查询与 wire 映射 |

## 7. 验证命令

```bash
cd /home/liumenghan/guild-server-community/0.0.x

# 契约 DTO、事件名、错误码、端点注解
./gradlew :guild-api:test

# 社区版控制器映射、信封、201/200、下载头、SSE
./gradlew :guild-server-community:test

# OpenAPI 能解析，且路由集合与 GuildControlApi 一致（当前 11 个）
python3 - <<'PY'
import yaml
doc = yaml.safe_load(open('guild-api/src/main/resources/openapi/guild-control-v1.yaml', encoding='utf-8'))
expected = {
    '/availableNodes', '/node', '/commissions/publish', '/commissions',
    '/commissions/{commissionId}',
    '/commissions/{commissionId}/append', '/commissions/{commissionId}/resume',
    '/commissions/{commissionId}/report', '/events', '/blobs',
    '/commissions/{commissionId}/blobs/{digest}',
}
assert doc['openapi'].startswith('3.'), doc['openapi']
assert set(doc['paths']) == expected, set(doc['paths']) ^ expected
print('openapi ok:', len(expected), 'paths')
PY
```

当前契约以 `GuildControlApi` 和 OpenAPI 的 `paths`/`schemas` 为准；历史 ADR 只作记录，
不要把其中的旧路由、旧字段或“没有下载端点”的历史描述抄进新契约。
