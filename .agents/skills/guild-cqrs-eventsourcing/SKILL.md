---
name: guild-cqrs-eventsourcing
description: 社区版 Commission 的 CQRS/事件溯源实现规范：命令与查询分层、事件表、downlink、快照、同步投影、幂等与重建
---

# 社区版 Commission 的 CQRS 与事件溯源

本 skill 是命令侧/事件侧开工前的必读检查表。查询侧已实现；这里规定 publish、append、
report、resume、事件追加、同步投影、downlink 投递、快照、幂等与重建怎么写。

## 1. 定位与阅读顺序

- 本 skill 约束**命令侧与事件侧**；查询管线（BOM、jsonbom、按需列、missing）的细节
  引用 `guild-query-pipeline`，不要在此重复，也不要因为写命令而改动查询语义。
- 改任何 Mono/Flux 前先读 `reactor-guidelines`；改 wire/DTO/OpenAPI 先读
  `guild-api-contract`；改表/数据目录/部署先读 `guild-schema-ops`。
- 口径优先级：**当前代码 + `schema.sql` > `docs/query-slice.md` 与 ADR-021 > 其它文档**。
  `docs/data-model.md` 的 ER 图、`ACCEPTED/DISPATCHED/FAILED` 状态机、7 天保留期、
  `guild_event`/`guild_delivery`/`guild_nonce`、`V001__baseline.sql` 迁移器，
  以及 `docs/architecture.md` 中 R2DBC、nonce、Flyway、控制器在 `guild-api`、
  `NodeControlClient` 反向调用的章节，都是**旧口径**，不得作为实现依据。
- 开工前先确认六个硬边界仍然成立：`guild-api` 无 orchestrator/无控制器；社区版只有六个
  细粒度契约；Service 纯逻辑；Repository 是 IO；事件行只追加；没有 delivery/nonce/Flyway。

## 2. CQRS 分层

调用链固定为：

```text
GuildControlController
  → Mono<Command|Query> + Mono<GuildPrincipal>
  → 对应窄 Orchestrator（事务边界、排序依赖）
  → Service / 领域对象（纯逻辑）
  → domain.port.out 接口 → adapter.out.persistence 的 Jdbc* 实现（IO）
```

| 契约 | 实现落点 | 状态 |
|---|---|---|
| `GuildNodeOrchestrator` | 节点/发现赛道提供（单类多接口或每接口一类由赛道决定） | 待做 |
| `GuildNodeRegistryOrchestrator` | 节点注册赛道提供 | 待做 |
| `GuildCommissionCommandOrchestrator`（publish/append/report/resume） | 本切片新增命令侧实现 | 待做 |
| `GuildCommissionQueryOrchestrator` | `application/orchestrator/CommissionQueryOrchestrator` | 已实现 |
| `GuildBlobOrchestrator`（upload/download） | 附件切片实现 | 待做 |
| `GuildEventOrchestrator`（SSE） | downlink 切片实现 | 待做 |

- **没有聚合契约**：不得新增 `GuildOrchestrator`/`GuildCommissionOrchestrator`；控制器按需注入
  窄接口（ADR-021）。`guild-api` 里不出现 orchestrator、命令/查询、结果对象。
- 命令/查询/结果对象放在社区版 `application.orchestrator`：`PublishCommissionCommand`、
  `AppendCommissionCommand`、`ReportCommissionCommand`、`ResumeCommissionCommand`、`CommissionQuery`、
  `PublishCommissionResult`、`ResumeCommissionResult`、`CommissionQueryResult`。新增命令照此命名与放置。
- Controller 只做 wire DTO ↔ 命令/查询、`201/200/400/401/403/409/410`、信封、SSE 帧；
  不写业务规则，不直接访问 repository。
- Orchestrator 只排序依赖 + 开启事务 + 调 service/port；方法入参全部是 `Mono`，
  返回结果对象或 `Mono<Void>`，不出现 `HttpResponse`、`ServerSentEvent`、web DTO。
- Service 是纯逻辑：普通对象入参/出参，**禁用 `Mono`、禁用 `JdbcTemplate`、
  禁用 `@Transactional`**；rehydrate/decide/轮次判定也可放 `domain`（不 import Spring）。
- Repository 接口放 `domain/port/out`（命令侧新增如 `CommissionEventRepository`、
  `CommissionSnapshotRepository`、`CommissionProjectionRepository`），实现放
  `adapter/out/persistence/Jdbc*Repository`；**入参和返回都是 `Mono`**，一个方法一次 IO。
- HTTP 请求/路径/Header 字段在 `guild-api` 侧用 JSR303；命令对象不要重复字段级非空/范围校验，
  只保留跨字段/业务规则（例如 artifacts 只能用于 completed、至少更新一个 flag）和无法由入站 DTO
  表达的内部不变量。`ValidationUtils.require*` 仅用于领域值对象和解析器的提前失败校验。不要把 Guild Server
  生成字段（`commissionId`、`version`、`commandId`）放进命令，它们由命令侧生成。

## 3. 聚合与事件

- **聚合 = Commission，聚合 id = `commissionId`**。`commissionId` 由 Guild Server 生成，直接作为
  `guild_commission.commission_id` 主键和 `guild_commission_event.aggregate_id`，不要再建映射表。
- 事件类型只有四个，字符串稳定、不要加后缀：
  - `CommissionPublished`：publish 成功落库；
  - `CommissionAppended`：append 投递（steering 或开新一轮）；
  - `CommissionResumed`：resume 投递；
  - `CommissionReported`：目标节点报告本轮结果。
  **禁止**新增 `CommissionDispatched`、`CommissionFailed`、`CommissionAcknowledged` 一类事件：
  下发是 downlink 列的状态，失败是 `last_error` + 人工处理。
- `rehydrate(events, snapshot)`：先取快照再折叠其后事件，得到聚合状态
  （status、roundNo、各轮 state/outcome/summary/artifacts/files、消息序列、附件引用）。
  它是**纯函数**：不读库、不读时钟、不生成 id。
- `decide(command, state, now, newId)`：纯函数，返回 0 或 1 条待追加事件；不合法输入抛
  领域异常（not-found/forbidden/conflict），**不要用事件表达失败**。
- 项目代码统一抛 `GuildException`；不要直接抛 `IllegalArgumentException`/`IllegalStateException`，
  由其他异常触发时把原异常放进 `cause`。
- 事件 payload（`payload_json`）字段（规范化 JSON，不含 wire DTO、不含 BOM）：
  - `CommissionPublished`：commissionId、originNodeId、targetNodeId、targetWorkspaceId、
    targetWorkspaceTitle、title、commissionText、commissionValue、groupId、accessMode、
    requestedPermission、client、guild、requestHash、files[]；
  - `CommissionAppended`：commissionId、roundNo、message、files[]、steering；
  - `CommissionResumed`：commissionId、roundNo、requestedAt；
  - `CommissionReported`：commissionId、roundNo、outcome、summary、artifacts[]（`{file, description?}`，`file` 指向同一报告 `files` 下标）、files[]、truncated。
  `metadata_json` 只放 traceId/actor 等辅助信息，不承载业务判定输入。
- `version`：每个聚合从 1 开始、连续递增；追加时用当前聚合 version + 1。
  `(aggregate_id, version)` 唯一——**它就是乐观并发锁**，不要再用 `lock_version` 列。
- `command_id`：一命令一 id，唯一键即幂等键（详见 §8）。重复命令返回首次结果，
  不追加第二条事件。

## 4. 事件表与 downlink

表 `guild_commission_event`（`schema.sql` 是唯一事实）：

| 列 | 用途 |
|---|---|
| `id` | 自增主键，SSE `id:`/排序游标 |
| `aggregate_id` | 恒等于 `commission_id` |
| `commission_id` / `origin_node_id` | 查询与 SSE 过滤冗余列，写时必填 |
| `version` | 聚合内序号，从 1 开始 |
| `event_type` | 四个领域事件之一 |
| `command_id` | 幂等键 |
| `actor_node_id` | 触发者（报告为 questAgent 节点） |
| `payload_json` / `metadata_json` | 事件载荷/辅助信息 |
| `created_at` | 应用时钟 |
| `downlink_target_node_id` / `downlink_state` / `downlink_attempts` / `downlink_sent_at` | 下行状态，**唯一可变列** |

- 约束：`ux_guild_commission_event_version (aggregate_id, version)`、
  `ux_guild_commission_event_command (command_id)`、`downlink_state IN ('NONE','PENDING','SENT')`、
  `version > 0`；索引 `ix_guild_event_commission (origin_node_id, commission_id, version)`、
  `ix_guild_event_downlink (downlink_target_node_id, downlink_state, id)`。
- **只允许 `UPDATE` 那四个 downlink 列**（按 `id`）。`payload_json`、`version`、
  `command_id`、`created_at` 永不更新；**没有 DELETE、没有 `expires_at`、没有保留期**。
- 没有 `guild_delivery`、没有 outbox、没有 `guild_event` 表；一个事件最多一个下行目标：
  Published/Appended/Resumed → `target_node_id`，Reported → `origin_node_id`。
- 写事件时同时决定 downlink：需要唤醒对端则置 `PENDING`、`attempts=0`；
  纯本地事件（例如未来的人工标注）置 `NONE`。
- 投递泵（事件切片新增，建议 `adapter/out/event` + `application/service` 纯逻辑）：
  按 `downlink_state='PENDING'` 且 `downlink_target_node_id=?` 顺序取；通过该节点唯一的
  SSE 链路发送；成功后写 `SENT` + `downlink_sent_at`；失败只 `attempts+1` 并留待退避重试，
  **不改事件事实、不新增行、不改 `state` 为 FAILED**（没有这个值）。
- 单实例单写者：无需分布式锁；泵的并发靠“单线程调度 + 按 id 批量取”保证，
  多实例不在社区版范围。

## 5. 同步投影

- 投影在**命令的同一事务内**更新：追加事件 → upsert 投影 → 置 downlink。三者同提交、
  同回滚；投影写失败是硬错误，不能吞掉后“稍后补偿”。
- 投影表与职责：

| 表 | 内容 | 主键 |
|---|---|---|
| `guild_commission` | 主行：status、round_no、commission_text、request_hash、client_json、guild_json、last_error、last_event_version | `commission_id` |
| `guild_commission_round` | 每轮 state/outcome/summary/artifacts_json/files_json/时间线 | `(commission_id, round_no)` |
| `guild_commission_message` | publish 正文与每次 append/steer 的消息（kind = PUBLISHED/APPENDED/RESUMED） | `(commission_id, seq)` |
| `guild_commission_attachment` | 附件访问投影：direction = REQUEST/REPORT，digest/file_name/byte_size/uploader | `(commission_id, round_no, direction, digest)` |

- **`last_event_version` 守卫**：投影只接受 `event.version > row.last_event_version` 的
  事件；相等或更小直接跳过（重复投递/重放幂等）。`guild_commission_message.event_version`
  同样用于重建时定位。
- 查询只读投影（`CommissionQueryRepository` / `JdbcCommissionQueryRepository`）；**命令侧的
  `decide` 不许读投影**，必须 rehydrate 聚合，否则重建后行为会漂移。
- 重建：按 `aggregate_id` + `version` 顺序重放事件；先清空四张投影表
  （`guild_commission_attachment` **没有外键**，必须显式一起清），再逐事件 upsert。
  重建**不碰** downlink 四列、**不碰** `guild_blob` 与磁盘字节、**不重发 SSE**。
- 附件：文本/摘要走 SSE；附件字节暂存 Guild Server（`guild_blob`，`digest` 主键、TTL/GC），
  接收方按 wire `FileDescriptor` 拉取；报告可带 files；有读权限即可拉。
- **`guild_commission_attachment` 是投影**（可重建、可清空）；**`guild_blob` 是操作态**
  （上传/转发/TTL 的事实，重建投影时不得删除）。两者只靠 `digest` 关联，不建外键。

## 6. 快照

- 表 `guild_commission_snapshot(commission_id PK, version, schema_version, state_json, created_at)`，
  一个聚合最多一行（覆盖写）。
- 触发：命令事务**提交之后**、按固定间隔（例如每 20 个 version 或每 N 次命令）尽力写。
  写在事务外，失败只记日志与 metric，**不得回滚或重试到影响命令结果**。
- `rehydrate`：读快照 → 若 `schema_version` 不匹配则忽略 → 读 `version > snapshot.version`
  的事件 → 从快照状态继续折叠。
- 快照可随时删除并全量重放重建；它不是事实来源，不能被查询侧直接读取。

## 7. 事务与顺序

1. 事务内：rehydrate → decide → `INSERT` 事件（含 downlink 初始状态）→ 投影 upsert。
2. 提交。
3. 提交后：唤醒投递泵（进程内信号）→ 尽力写快照。
4. 投递/推送失败**不回滚任何事实**：事件、投影已提交；只累加 attempts 等下一轮。

- 事务边界在 Orchestrator（或专门的命令服务），Service/Repository 不声明事务。
- 事务内禁止 HTTP、SSE 写、文件 IO、blob 拉取；附件字节操作全部在事务外。
- 读己之写：命令的响应直接从 decide 得到的新状态构造，不要回读投影
  （投影虽已提交，但回读会引入“重建/延迟”假象）。
- append/report/resume 的下行同样走 downlink 列，**不要新增 delivery 行或 outbox 表**。

## 8. 幂等与并发

- `command_id` 承担全部幂等：publish/append/report 用**内容 hash**
  （origin、commissionId、round、正文/摘要/outcome、files digest 排序后拼接），
  resume 用**token nonce**。没有 `guild_nonce` 表，nonce 只参与构造 command id。
- 同一 command_id 再次到达：读回首次事件，返回首次结果（publish 返回同 commissionId），
  不追加、不改投影。
- `version` 冲突（唯一键）处理：重读聚合并重放 → 重新 decide → **重试一次**；
  仍冲突返回 `409 conflict` 并记日志。
- report 同轮幂等：同轮同内容命中 command_id；同轮不同内容 → `conflict`
  （轮次已收尾，不允许覆写历史报告）。
- append 轮次规则：`round` 等于当前轮 = steering（不增轮、不开新 round 行）；
  `round` = 当前轮 + 1 仅在当前轮已 COMPLETED/DECLINED 时允许（开新一轮）；
  其它值 → `conflict`。服务端算出的 `round_no` 就是 `guild_commission.round_no`。
- resume 不改轮次、不新增 message、不新建会话；下一轮只由 append 打开。
- 单实例 H2 单写者：不做分布式锁、不做多实例协调。

## 9. 状态与 wire 映射

- 聚合与投影状态只有三个：`IN_PROGRESS` / `COMPLETED` / `DECLINED`
  （`ck_guild_commission_status` 已锁定）。
- **没有 `DISPATCHED`、没有 `ACCEPTED`**；**本版不引入 `FAILED`**，转发/投递失败只写
  `guild_commission.last_error` 并留待人工处理。
- wire `status` 映射 `in_progress/completed/declined`；批量查询的不可读项另有
  `status=missing` 作为查询项存在性标记（`CommissionView.missing` + `code/error`），
  **不落库、不进事件、不进 SSE**。
- 轮次 state：`OPEN/COMPLETED/DECLINED`（`ck_guild_commission_round_state`）；
  `outcome` 只写 wire 的 `completed/declined`，未报告时为 NULL。
- `granted_sandbox_permission` v1 **不产生**：schema 只有 `requested_sandbox_permission`，
  查询也不返回 granted；不要为“以后”加占位列或空字段。
- 领域事件名与 wire SSE 事件名是两套：事件表存 `CommissionPublished/Appended/Resumed/Reported`，
  SSE 帧由 `EventWireMapper` 映射成 `commission.assigned/appended/resumed/reported`；
  不要把 `payload_json` 直接当 SSE body，也不要让 wire 名字进事件表。

## 10. 测试与守卫

- 聚合：given 事件列表 + when 命令 + then 产生的事件/异常；不启 Spring、不连 H2。
- 事件表：`(aggregate_id, version)` 冲突、`command_id` 重复、version 从 1 连续。
- 投影：重复投递旧事件被 `last_event_version` 跳过；重放后投影逐字段一致。
- 重建：全量重放结果 = 增量结果；重建前后 downlink 列与 `guild_blob` 不变。
- downlink 泵：只取 PENDING；成功后 SENT；失败 attempts+1 且事实不变；重启后续投。
- 命令幂等：同 command_id 两次 → 一条事件、同一结果。
- Reactor 守卫：扩展 `ReactorGuidelinesGuardTest`——命令 Service 禁 Mono/IO，
  命令 Repository 入参/返回为 Mono，Orchestrator 无 `block`。
- 架构守卫：`domain` 不 import Spring；`guild-api` 无 orchestrator/控制器；
  源码中不得出现 `guild_delivery`、`guild_nonce`、Flyway、`guild_event` 表引用。
- 不用单元测试或 Gradle `test` 断言文档内容；文档一致性靠评审与 `post-change-self-check`。

## 11. 反模式

- 新增聚合 `GuildOrchestrator`/`GuildCommissionOrchestrator`，或把命令契约放回 `guild-api`。
- 在 Orchestrator 里写轮次/幂等/状态判定；Service 里注入 `JdbcTemplate` 或返回 Mono。
- 每个事件拆一张 `guild_delivery`/outbox 表；把 SSE 推送成功当作事实落库。
- `UPDATE` 事件的 payload/version/command_id；`DELETE` 旧事件；加 `expires_at` 保留期。
- 提交后再异步更新投影，导致本请求读不到自己刚写的委托。
- 把 `DISPATCHED`/`FAILED` 写进 `guild_commission.status` 的 CHECK 或 wire。
- 引入 Flyway/迁移历史表/`guild_nonce`，或为 resume 新建 nonce 表。
- 事件 payload 里塞 wire DTO 或 BOM；查询侧绕过投影直接扫事件表。
- 同轮报告覆盖写 `guild_commission_round`（应 conflict）；快照失败回滚事件。
- 重建时连 downlink 列或 `guild_blob` 一起清空。

## 12. 切片顺序

| 顺序 | 切片 | 交付 | 验收 |
|---|---|---|---|
| 1 | 命令侧骨架 | 聚合 + `decide`/`rehydrate` + publish 最小链路 + 事件表/投影写入 | publish 落一条事件与投影，查询可见 |
| 2 | 事件表/投影 | `last_event_version` 守卫、四张投影 upsert、重建命令 | 重放与增量一致 |
| 3 | downlink/SSE | 投递泵 + `GuildEventOrchestrator` + `EventWireMapper` 接入 | PENDING→SENT，断线重连续投 |
| 4 | append/report/resume | 轮次规则、报告幂等、resume nonce | 插件 `guild_append`/`guild_report` 语义一致 |
| 5 | 附件/工作区 | blob 上传拉取 + `guild_commission_attachment` 投影 + 工作区同步 | 带 files 的发布/报告可拉 |
| 6 | 控制台 | 只读重建/重投/查询接口 | 运维可重建投影与重投 |

每片都必须能启动、能回滚：重建入口在同一片交付，不允许“先上线再补重建”。
