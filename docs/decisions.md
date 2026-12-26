# 决策导航（ADR Index）

> **AI 阅读规则**：默认只读本页。只有在需要某条决策的 Context / Consequences、要修改或质疑它，
> 或排查与它相关的行为时，才按链接打开对应的 [`docs/adr/`](adr/) 记录文件。
> **不要遍历 `docs/adr/` 目录，也不要一次性读入多条记录。** 本页与记录冲突，或记录与代码冲突时，
> 以当前代码 + `schema.sql` + [`query-slice.md`](query-slice.md) 为准。
>
> 记录层约定：编号稳定、只追加、不改写历史；新决策用 `Supersedes` 链接旧决策。
> 新增 ADR 时须在同一提交里更新本页表。

## 生效中的决策

| ADR | 一句话结论 | 何时打开记录 |
|---|---|---|
| [001](adr/0001-hub-relay-not-executor.md) | Guild Server 是中继，不是执行器 | 讨论职责边界、企业版扩展 |
| [002](adr/0002-wire-v1-compatibility.md) | wire v1 契约；插件未完成前不冻结兼容规则 | 改协议字段、冻结 v1 |
| [006](adr/0006-static-node-directory.md) | 第一阶段用静态节点目录 | 改节点注册/信任模型 |
| [007](adr/0007-single-instance-sync-publish.md) | 单实例、同步发布、不做离线队列 | 讨论 HA、离线队列、重试语义 |
| [010](adr/0010-container-nonroot-readonly-root.md) | 容器非 root、只读根、单数据卷 | 改 Dockerfile/Compose/部署 |
| [011](adr/0011-java21-springboot-gradle.md) | Java 21 + Spring Boot 4.1 + Gradle 9.8 | 升级工具链或依赖 |
| [015](adr/0015-client-and-guild-split.md) | `client` 是原始 questClient，`guild` 是中继方；去掉 mode/selection | 改 request/response 身份字段 |
| [016](adr/0016-api-guild-server-only-no-server-key.md) | `guild-api` 只描述 guild-server；服务端不持有协议私钥 | 改验签、公钥注册、TLS 假设 |
| [017](adr/0017-ed25519-and-rsa-signatures.md) | 签名支持 Ed25519 与 RSA，算法由登记公钥决定 | 改 `X-Guild-Auth`、密钥类型 |
| [018](adr/0018-upload-only-no-artifact-download.md) | 只保留上传，不保存产物、不提供下载 | 改附件/产物语义、`/blobs` |
| [021](adr/0021-http-adapter-in-edition.md) | HTTP 适配器下沉到 edition；orchestrator 只收命令/查询 | 改分层、加端点、改控制器 |
| [022](adr/0022-nodeid-workspaceid-independent.md) | `nodeId` 与 `workspaceId` 是独立参数 | 改路由字段或事件字段 |

## 部分被取代 / 已取代（仅追溯历史时打开）

| ADR | 一句话结论 | 状态 | 打开记录的条件 |
|---|---|---|---|
| [003](adr/0003-ed25519-nonce-persisted.md) | Ed25519 节点身份，nonce 落库 | 部分被 [016](adr/0016-api-guild-server-only-no-server-key.md) 取代；nonce 表已移除 | 追溯验签历史 |
| [004](adr/0004-h2-r2dbc-custom-migrations.md) | H2 文件 + R2DBC + 自研版本化迁移 | 已被实现取代（JDBC + 幂等 `schema.sql`，无 nonce/Flyway） | 追溯存储选型 |
| [005](adr/0005-guild-api-zero-runtime-deps.md) | `guild-api` 零运行时依赖 | Superseded by [014](adr/0014-controller-and-orchestrator-in-guild-api.md) | 追溯 api 模块边界 |
| [008](adr/0008-sse-persisted-events-status-reconcile.md) | SSE + 持久事件 + status 对账 | 部分过时（`guild_event` 表已移除） | 追溯事件与对账设计 |
| [009](adr/0009-content-addressed-blob-relay.md) | 文件走内容寻址中继 | Superseded by [018](adr/0018-upload-only-no-artifact-download.md) | 追溯文件中转历史 |
| [012](adr/0012-workspace-id-composite.md) | workspace id 用 `nodeId/remoteId` | Superseded by [022](adr/0022-nodeid-workspaceid-independent.md) | 追溯组合 id 的由来 |
| [013](adr/0013-initiator-nodeid-hub.md) | 转发时 `initiator.nodeId` 用 Guild Server | Superseded by [015](adr/0015-client-and-guild-split.md)、[018](adr/0018-upload-only-no-artifact-download.md) | 追溯 blob 命名空间 |
| [014](adr/0014-controller-and-orchestrator-in-guild-api.md) | 控制器与 orchestrator 接口都放 `guild-api` | Superseded by [021](adr/0021-http-adapter-in-edition.md) | 追溯控制器下沉 |

## 当前实现口径

代码与 `schema.sql` 优先于历史 ADR；当前已落地的结构见 [query-slice.md](query-slice.md)、
[architecture.md](architecture.md) 与 [`.agents/skills/README.md`](../.agents/skills/README.md)。
