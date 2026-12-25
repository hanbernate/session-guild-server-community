# 决策记录

> **实现状态提示（2026-12）**：ADR-009（文件双向中继）与 ADR-018（不提供下载）已被
> “Guild Server 暂存附件、接收方按 FileDescriptor 拉取”的实现取代；ADR-008 的 nonce 表与
> Flyway 迁移器也已移除；ADR-014（控制器放 guild-api）由 ADR-021 取代。
> 历史决策保留作记录，当前口径见 [query-slice.md](query-slice.md)。

格式：Context / Decision / Consequences。编号稳定，后续决策只追加，不改写历史。

## ADR-001：Guild Server 是中继，不是执行器

**Context**  
`dsh-session-guild` 的核心语义是“在目标机器上创建一个普通 Session”。Java 服务没有
DSH 的 `sessionController`，也不应该复制一套会话系统。

**Decision**  
社区版 Guild Server 只做节点目录、工作区聚合、委托转发、报告回传和台账。执行永远发生在目标
DSH 节点；Guild Server 是目标节点的一个受信 peer。

**Consequences**

- 现有插件不用改：`peers[].url` 指向 Guild Server 即可。
- Guild Server 必须能出站访问目标节点；双向 NAT 仍需要隧道或未来的反向通道。
- Guild Server 不保存 Session 内容，只保存委托正文、报告摘要和产物路径。
- 企业版可以在同一模型上增加撮合、计费、评价，而不改变执行边界。

## ADR-002：wire v1 与现有插件逐字段兼容

> **更新（2026-12）**：插件实现尚未完成，v1 契约尚未冻结；当前阶段以
> `GuildControlApi`、wire DTO 和 OpenAPI 为准，不保留旧字段或旧路由兼容。
> 插件实现完成后冻结 v1；冻结后的兼容规则见 `docs/protocol.md`。

**Context**  
插件已经用 `/guild-remote/v1` 在真实机器间验证过。任何“重新设计一套更干净的 API”
都会让现有部署无法平滑接入。

**Decision**  
Guild Server 原样实现插件的端点、请求/响应字段、SSE 事件名和错误体。Guild Server 只增加可选字段
（`relay`、`truncated`、`traceId`），不删除、不改类型、不改枚举。

**Consequences**

- 插件零改动接入；E2E 可以直接复用 `guild-doctor` 和双实例脚本。
- 协议里的历史包袱（例如 `status` 只有三个值）必须由服务端映射，不能外溢。
- 新能力通过新增端点/可选字段演进；破坏性变更走 `/v2`。

## ADR-003：Ed25519 节点身份，nonce 落库

**Context**  
节点之间没有共享 secret 更安全；插件已经支持 Ed25519，并要求 ±5 分钟时间戳和
一次性 nonce。Guild Server 若只用内存 nonce，重启后 5 分钟内可能被重放。

**Decision**  
Guild Server 使用 Ed25519 请求签名；公钥来自 `guild_node`。nonce 落 `guild_nonce` 表，主键
冲突即拒绝；数据库写失败时 fail closed。

**Consequences**

- 每请求一次 DB 写入；社区版规模可接受，企业版可换 Redis/分布式 nonce。
- 节点密钥轮换需要同时更新 Guild Server 的 `guild_node.public_key` 和目标节点信任表。
- **已被 ADR-016 取代**：服务端不再持有协议私钥，只保存插件公钥。

## ADR-004：H2 文件 + R2DBC + 自研版本化迁移

**Context**  
社区版要求“内置 H2、可外挂数据”。WebFlux 下用 JDBC 会占线程；用 Flyway 则需要 JDBC
连接同一个 H2 文件，带来双 driver/双连接路径的锁与可见性风险。

**Decision**  
应用只通过 R2DBC 访问 H2。迁移由应用内的小型迁移器执行 `db/migration/V###__*.sql`，
`guild_schema_history` 记录版本与 SHA-256 校验和。企业版换 Postgres 时使用成熟迁移
工具。

**Consequences**

- 没有第二个 H2 连接路径；迁移与运行时使用同一个连接工厂。
- 需要自己维护迁移器（约百行代码）和校验逻辑；这是社区版可接受的成本。
- H2 单文件限制并发与多实例；HA/多写者属于企业版。
- 备份/恢复以数据目录为单位，见 [operations.md](operations.md)。

## ADR-005：`guild-api` 零运行时依赖

> **Superseded by ADR-014.** 本文保留为历史记录；0.0.x 起 `guild-api` 持有 HTTP
> 接口、Swagger 注解和 orchestrator 契约，已不再零依赖。

**Context**  
社区版与企业版共享协议。如果 `guild-api` 依赖 Spring/Jackson，企业版就被绑定到同一
框架和版本，升级互相牵制。

**Decision**  
`guild-api` 只包含 OpenAPI、常量、枚举和（后续的）Java record；不引入任何运行时
依赖。服务端负责 wire DTO ↔ 领域对象的映射；JSON 序列化由各版自己选。

**Consequences**

- 两个版本可以独立选择 Web 栈、JSON 库和鉴权实现。
- 需要写映射代码和契约测试；不能靠框架注解“自动绑定”。
- OpenAPI 是规范来源；Java 类型是它的手写投影，CI 用契约测试防止漂移。

## ADR-006：第一阶段用静态节点目录

**Context**  
动态注册需要新的注册/心跳端点、引导信任（enrollment token/TOFU）和撤销流程；这些
会扩大第一版的攻击面。现有插件的节点本来就是手工配置的。

**Decision**  
v1 的节点目录来自 `guild.nodes[]` 配置：id、URL、公钥、角色。启动时 upsert 到
`guild_node`；管理面可改状态但不做匿名注册。动态注册/心跳作为后续可选端点。

**Consequences**

- 新增节点需要改配置并重启（或调用管理面），但信任模型简单、可审计。
- 不需要处理“谁都能注册”的滥用问题；公网部署更安全。
- 企业版可以替换为 OIDC/mTLS + 动态注册，wire 控制面不变。

## ADR-007：单实例、同步发布、不做离线队列

**Context**  
离线队列要回答“目标离线时委托算不算已接受”“超时后是否重发”“重复发布如何收敛”
等问题，并把插件的同步 publish 语义改成异步，风险高。

**Decision**  
社区版单实例运行；publish 必须同步到达目标节点，失败明确返回。台账保留失败证据，
同 commissionId 可重试。离线队列、多实例 HA、跨区域中继放到后续/企业版。

**Consequences**

- 插件的行为不变：失败就是失败，不会出现“202 已接受但永远不执行”。
- 目标短暂离线时发布失败，调用方需要重试；这是明确的取舍。
- H2 单写者、无分布式锁，部署简单；扩容靠垂直升级或企业版。

## ADR-008：SSE + 持久事件 + status 对账

**Context**  
报告是异步事实。只靠 SSE 会丢（断线、重启）；只靠轮询会延迟且浪费。插件已经实现
“SSE 推送 + 重连后 status 对账”。

**Decision**  
Guild Server 订阅每个 worker 的 SSE，把报告落 `guild_event`，再推给在线 origin。事件有唯一键
和自增 id，可 `Last-Event-ID` 重放。questClient 断线/重连后，Guild Server 的 status 与事件同源，
保证对账能补齐。

**Consequences**

- 需要维护每条节点链路的状态机、重连退避和慢订阅者策略。
- 事件表有保留期；过期后只能靠 `guild_commission_round` 的长期事实，不能重放旧 SSE。
- 插件不发送 `Last-Event-ID`，所以 status 对账是主路径，重放是给未来客户端的增强。

## ADR-009：文件走内容寻址中继

**Context**  
插件的文件传输是“先 `POST /blobs`，再在 publish/report 里引用 digest”。Guild Server 作为
中间人必须让两端都能按 digest 找到字节。

**Decision**  
Guild Server 保存 `sha256` 内容寻址的 blob，按 owner 命名空间隔离；publish 前把字节推到目标
节点，报告后把字节从目标节点拉回并发给 origin。文件不进入内存聚合，流式处理。

**Consequences**

- Guild Server 需要磁盘配额、TTL 清理和上传限速；大文件会占用中转磁盘。
- 报告摘要不被文件传输阻塞；文件失败时事件省略 `files` 并标记，避免必然 404。
- 不做端到端加密；文件与正文一样依赖 TLS 和磁盘加密。

## ADR-010：容器非 root、只读根、单数据卷

**Context**  
Guild Server 保存节点私钥、委托正文和文件，容器逃逸/误写的代价高。

**Decision**  
Docker 运行用户 UID 10001；根文件系统只读；只用 `/var/lib/guild` 数据卷和 `/tmp`
tmpfs；Compose 默认只绑定 `127.0.0.1`；健康检查走 actuator。镜像多阶段构建，
构建阶段与运行阶段分离。

**Consequences**

- bind mount 需要宿主机 `chown 10001:10001`；命名卷首次会自动继承镜像权限。
- 应用不能写工作目录；临时文件必须走 `/tmp` 或数据目录。
- 公网部署必须显式改绑定地址并加 TLS 反向代理；默认配置不会意外暴露。

## ADR-011：Java 21 + Spring Boot 4.1 + Gradle 9.8

**Context**  
项目从零开始，没有历史兼容包袱；Java 21 是当前 LTS，Spring Boot 4 是 WebFlux 的
当前主线，Gradle 9 支持 Java 21 工具链和配置缓存。

**Decision**  
源码级别 21，Gradle wrapper 9.8.1，Spring Boot 4.1.3，JUnit 6。依赖版本集中在
`gradle/libs.versions.toml`；Boot BOM 管理服务端依赖。

**Consequences**

- 需要 JDK 21 工具链；CI/开发机必须安装（或后续加 foojay resolver）。
- Boot 4 使用 Jackson 3；`guild-api` 不绑定 Jackson，序列化在服务端适配。
- 升级 Boot 时只改版本目录；协议模块不受影响。

## ADR-012：workspace id 用 `nodeId/remoteId`

> **Superseded by ADR-022.** workspace id 不再拼接 nodeId；nodeId 和 workspaceId 是独立参数。

**Context**  
Guild Server 聚合多个节点的工作区，但插件只把 workspace 当作一个字符串选择器，并要求 id 唯一。
插件文档本身也用 `peerId/workspaceId` 表示远端目标。

**Decision**  
对外 workspace id 固定为 `nodeId/remoteId`；Guild Server 在 publish 时拆分并路由。数据库存
`(node_id, remote_id)`，不存拼接值。

**Consequences**

- 插件无需理解路由；模型看到的 id 自解释。
- 节点 id 或 workspace id 含 `/` 时需要转义/禁止；在配置校验里限制字符集。
- 标题重复不影响路由；id 始终优先。


## ADR-013：转发时 `initiator.nodeId` 用 Guild Server，而不是原始 origin

> **Superseded by ADR-015.** `initiator` 已被拆成 `client` 与 `guild`。
> 其中「Guild Server 取回报告文件」的部分已被 **ADR-018** 取代：Guild Server 不再保存产物、也不提供下载。

**Context**

目标节点收到 publish 后，用 `body.initiator.nodeId` 写 `record.remote.peer`；远程
`guild_report` 又把报告文件存在这个 peer 的 blob 命名空间里，只有该 peer 能下载。
如果 Guild Server 转发时保留原始 origin id，目标会把文件存在 origin 名下，Guild Server 用自己的凭据
下载不到；让 origin 绕过 Guild Server 去目标下载又破坏了中继和 NAT 假设。目标节点的
`/blobs` 只允许调用方下载自己命名空间，没有“代取”接口。

**Decision**

转发时把 `initiator.nodeId` 设为 Guild Server 的 node id，`nodeName` 写“origin 名（经 Guild Server）”，
并可选带 `origin` 字段。目标节点因此把报告文件存在 Guild Server 命名空间，Guild Server 可以取回。
原始 origin、client session、Guild Server 转发关系存 Guild Server 台账；origin 维度的授权由 Guild Server ACL
负责。目标节点的 `guild-receive` 信任锚点变成 Guild Server。

**Consequences**

- 现有插件不改代码即可完成文件回传；目标只需信任 Guild Server 一个节点。
- 目标侧无法仅凭 `X-Guild-Node` 区分不同 origin；需要 per-origin 策略时，要么在
  Guild Server 做 ACL，要么以后给插件加“relay-aware blob namespace / origin 字段”的显式支持。
- Guild Server 成为更强的信任单点：它的私钥泄露等于所有 origin 的身份被冒用。密钥保护、轮换
  和撤销流程必须按最高级别对待。
- 会话展示仍能看到来源名称；审计以 Guild Server 台账的 `(origin_node_id, commission_id)` 为准。

## ADR-014：HTTP 端点与 orchestrator 接口都放在 `guild-api`

> **Superseded by ADR-021.** HTTP 接口与 wire DTO 仍在 `guild-api`，但
> `GuildControlController` 已下沉到各 edition；orchestrator 只收命令/查询对象。

**Context**

两个 edition 必须暴露同一套 HTTP 端点，Swagger 文档也不能各写一份；同时它们又要用
不同的方式实现用例（社区版单机 H2 + 中继，企业版多租户/外部存储/不同鉴权）。
QuantTrade 的分层是 Controller → 具体 Orchestrator；如果照搬具体类，两个 edition
无法共享端点契约，也容易漂移。

**Decision**

`guild-api` 持有：

1. `GuildControlApi`：Spring WebFlux 端点接口，方法上带 `@GetMapping`/`@PostMapping`、
   参数绑定和 Swagger 注解；
2. `web/request` 与 `web/response` 的 POJO 及枚举；
3. `GuildNodeOrchestrator`、`GuildCommissionOrchestrator`、`GuildBlobOrchestrator`、
   `GuildEventOrchestrator` 及聚合 `GuildOrchestrator` 接口；
4. `GuildPrincipal`、`GuildException` 和 Ed25519 协议工具。

`guild-api` 同时提供唯一的 HTTP 适配器 `GuildControlController`：它实现
`GuildControlApi`，把 orchestrator 返回的业务载荷包进 `HttpResponse`、决定
201/200、把事件封装成 `ServerSentEvent`、把 `GuildException` 映射成 wire code 与
HTTP 状态。**edition 只提供一个 `GuildOrchestrator` 实现**，注册控制器用
`@Import(GuildControlController.class)` 即可。

把适配器放在 `guild-api` 而不是各 edition，是这条决策的关键：接口注解能共享映射和
Swagger，但共享不了信封构造、状态码选择和错误映射——这些只能写进代码。放在 api 里，
两个 edition 才真正只剩用例差异。

**Consequences**

- 两个 edition 的 HTTP 表面、Swagger 文档、信封形状和错误映射天然一致；差异只留在
  orchestrator 实现里。
- orchestrator 只返回业务载荷（如 `PublishCommissionResponse.Data`），不构造信封；返回
  `Mono<Void>` 的写操作由适配器统一回空 `data`。
- API 模块不再是“零依赖纯协议”；代价是绑定 Spring WebFlux 注解。这与“server 只用
  WebFlux”的技术选型一致，企业版换 Web 栈才需要重新评估。
- 控制器实现不再是 edition 的责任；映射与参数注解从接口继承，`GuildControlApiBindingTest`
  用真实控制器 + 假 orchestrator 验证了 `@RequestMapping`/`@RequestAttribute` 继承、
  信封包装、201/200 与错误映射。
- 请求/返回 POJO 仍是 JSON 的直接投影；Swagger 注解不改变序列化形状。
- 静态 OpenAPI YAML 与注解需要保持同步；下一步用 Springdoc 生成结果做契约 diff。

## ADR-015：`client` 是原始 questClient，`guild` 是 guild-server；去掉 mode/selection

**Context**

`mode` 把“完成后要不要先给人看”写进了协议字段，实际是委托提示词的一部分，不是服务端
需要理解的状态。`selection` 是 questClient 选择模型的能力，对远端服务没有意义。`initiator`
同时承担了“目标节点的 peer 命名空间”和“原始来源展示”两件事，语义混杂。

**Decision**

- 删除 `CommissionMode` 与请求/响应中的 `mode`；回报纪律只写在 `commission` 正文里，由写委托的
  一方负责。服务端只保存和转发正文。
- 删除 `ModelSelection` 与请求中的 `selection`；远端不选择模型，目标节点用自身默认。
- 删除 `initiator`，拆成两个对象：
  - `client`：原始 questClient，包含 `nodeId` / `nodeName` / `description` / `sessionId` /
    `title`。节点身份由 Guild Server 从认证 principal 填入，请求体字段只作展示提示。
  - `guild`：guild-server（Guild Server）自身信息，包含 `nodeId` / `nodeName` / `description`。
    它只标识中继方，不再用作报告文件的 blob 命名空间（见 ADR-018）。

**Consequences**

- 插件必须同步：不再发送/解析 `mode`、`selection`、`initiator`；改为 `client` + `guild`。
- 目标节点可以直接看到原始 questClient（`client.nodeId`），per-origin 策略不必只看 Guild Server；
  报告产物按约定位置交付，Guild Server 不存储也不取回（见 ADR-018）。
- 服务端不再保存 mode/selection；台账的 `client_json` / `guild_json` 保存双方信息。
- 回报纪律是文字，模型/人按正文执行；服务端不做 review/unattended 分支。

## ADR-016：`guild-api` 只描述 guild-server；服务端不持有协议私钥

**Context**

直连模式（插件 ↔ 插件）仍然需要双向验签和 `/identity` 来交换公钥，但 guild-server 模式
是单向信任：插件主动连接 server SSE，server 只保存插件公钥来验证插件入站请求；server
不反向调用插件，因此不需要自己的协议密钥，也不需要 `/identity`。TLS 由外层 nginx/反代
终止，不在服务进程内实现。

**Decision**

- `guild-api` 只保留 guild-server 的 HTTP/SSE 契约；direct peer API 留在插件仓库。
- 删除 `GET /identity`、`IdentityResponse`、服务端公钥字段（`GuildInfo.publicKey`、
  `TrustedNode.publicKey`/`fingerprint`）。
- 服务端不生成协议私钥，只保存插件注册时上报的公钥；所有协议端点都要签名。
- server → 插件的任务通过插件主动建立的 SSE 下发，不走 server 出站 HTTP，也不对任务帧
  做 server 签名；TLS 由外层反代终止。
- 直连模式仍保留双向 `/identity` + 双向验签，属于插件协议，不由 `guild-api` 定义。

**Consequences**

- 服务端配置不再有 `private-key-file`、`keys/` 目录或身份轮换。
- 插件公钥注册必须受控（静态目录/enrollment/审批），否则任何人都能自报公钥发布任务。
- 没有 server 任务签名时，安全性依赖 TLS/反代；纯 HTTP 只适合本地开发。
- 插件的直连能力不收敛到 guild-api，两个协议可以独立演进。

## ADR-017：节点签名支持 Ed25519 与 RSA，算法由登记公钥决定

**Context**

部分 DSH 节点的身份密钥是 RSA，而 v1 的 `X-Guild-Auth` 是不透明的五段字符串。
在 token 里新增算法字段会让所有现有插件失效；让调用方自报算法则允许把 RSA 节点
降级到更弱的验签路径。

**Decision**

- `guild-api` 的签名工具按密钥类型选择 JCA 算法：Ed25519 密钥用 `Ed25519`，
  RSA 密钥用 `SHA256withRSA`（PKCS#1 v1.5 + SHA-256）。
- 公钥/私钥解析同时接受 Ed25519 与 RSA 的 SPKI/PKCS#8 DER。
- `X-Guild-Auth` 的 `v1.<timestamp>.<nonce>.<fingerprint>.<signature>` 形状不变；
  canonical text、时间戳窗口、nonce 防重放和指纹规则都不变。
- 算法只来自 `guild_node` 登记的公钥，token 不携带算法标识；
  `GuildProtocol.AUTH_ED25519` 与 `AUTH_RSA` 标记两种 authSource。

**Consequences**

- 现有 Ed25519 插件零改动；RSA 节点只需登记 RSA 公钥并用 SHA256withRSA 签名。
- 同一节点轮换密钥类型时必须同时更新 Guild Server 的登记公钥和节点侧私钥，否则验签失败。
- 若以后需要 RSASSA-PSS，走新的 auth token 版本或新协议路径，不在 v1 里塞算法字段。

## ADR-018：只保留上传，Guild Server 不保存产物、不提供下载

**Context**

原设计让 Guild Server 承担文件中转的双向职责：publish/append 前把附件推给目标节点，报告后
再把产物从目标节点取回、存进 origin 命名空间，供 questClient 下载（ADR-013/015 的
`guild.nodeId` blob 命名空间就是为此存在）。这带来一串代价：Guild Server 要管产物存储与配额、
要处理下载鉴权与 TTL、要在取回失败时降级（`filesUnavailable`），而且产物的生命周期
被绑在 Guild Server 的磁盘上。

**Decision**

- 删除 `GET /blobs/{digest}` 与 `GuildBlobOrchestrator.download`；Guild Server 没有任何下载端点。
- `POST /blobs` 保留：它只服务 publish/append 的**入站附件**，转发前推给目标节点，
  之后按 TTL 清理。
- Guild Server 不保存任何委托产物。委托有二进制产出时，由 questAgent 在报告里给出双方约定的位置
  （通常是绝对路径），Guild Server 只原样透传该字符串。
- 报告与查询里的产物形状统一为 `artifacts`（`{file, description?}`），`file` 指向同一报告 `files` 的下标；不再携带 `path`/`exists`/`bytes`/`isDirectory`。

**Consequences**

- Guild Server 的磁盘只装台账、事件和附件暂存，容量与清理逻辑大幅简化。
- 产物可取性由 questClient 与 questAgent 按约定位置自行保证；Guild Server 不再背「必须能取回」的可用性责任。
- 插件不能再从 Guild Server 下载文件，`files` 描述符只用于上传与发布入场。
- 若将来需要 Guild Server 代存产物，必须作为新能力走新路径，不在 v1 里加回下载端点。


## ADR-021：HTTP 适配器下沉到 edition；orchestrator 只收命令/查询

**Context**

ADR-014 把唯一的 `GuildControlController` 放在 `guild-api`，本意是两个 edition 的信封、
状态码和错误映射不漂移。代价是 orchestrator 接口只能直接收发 `web` DTO，查询/命令用例
要么被挤进适配器，要么在 API 模块里出现传输层语义（jsonbom、信封、HTTP 状态）。这违反
“orchestrator 是应用层，DTO 是传输层”的边界，也让两个 edition 无法拥有不同的用例编排。

**Decision**

- `guild-api` 只保留插件需要的东西：`GuildControlApi`（路径/方法/参数/Swagger）、wire DTO、
  共享 model、签名与错误码；**不包含 `@RestController`，也不包含 orchestrator 契约**。
- 每个 edition 自己实现 `GuildControlApi`；社区版控制器在
  `adapter/in/web/GuildControlController`。
- orchestrator 接口、命令/查询/结果对象属于 edition，放在社区版
  `application/orchestrator`；企业版自行定义。
- orchestrator 方法只接受 `Mono<Command>` / `Mono<Query>`，只返回结果对象；
  不出现 `web` DTO、`HttpResponse`、`ServerSentEvent`。查询的 `Bom` 属于查询对象，
  orchestrator 用 `BomAdapter.transformBom` 把它转成上游 BOM 供 repository 裁剪列；
  响应 jsonbom 映射由 HTTP adapter 完成。
- **不提供聚合 orchestrator 契约**：只保留 Node / CommissionCommand / CommissionQuery /
  Workspace / Blob / Event 六个细粒度接口；控制器按需注入。
- 控制器负责：wire DTO ↔ 命令/查询、`400/401/403/409/410/201/200`、信封、接口 BOM → wire 的 jsonbom 映射、
  SSE 帧、下载头、错误映射。

**Consequences**

- 用例真正落在 orchestrator；查询切片不再靠一个 adapter 薄包装。
- orchester 的测试可以直接构造命令/查询和断言结果，不需要 HTTP。
- 两个 edition 的适配器代码各自维护；wire 形状仍由共享接口与 OpenAPI 锁定，契约测试兜底。
- `guild-api` 不再承担“把信封和错误映射写一次”的职责；这是有意的取舍。

## ADR-022：nodeId 与 workspaceId 是独立参数

**Context**

ADR-012 把 workspace id 编码为 `nodeId/remoteId`，服务端在 publish 时拆分，插件也需要从
字符串中拆出 node 和 workspace。这让本可独立传递的两个标识共享一个字符串语法，既产生解析
逻辑，也让事件和响应必须维护组合/拆分的约定。

**Decision**

- 目标节点与目标工作区分别传 `nodeId` 和 `workspaceId`；publish 请求、assigned 事件都使用这两个独立字段。
- availableNodes 的 workspace 仍嵌套在父节点下：父节点的 `id` 是 nodeId，workspace 的 `id` 只是 workspaceId。
- report 的改投建议使用 `suggestedNodeId`、`suggestedWorkspaceId`，不使用组合 ref。
- Guild Server 不再拼接或解析 `nodeId/workspaceId`；删除 `WorkspaceKey` 及 `workspaceId`/`parseWorkspaceId` 辅助。
- 数据库仍保存 `(node_id, target_workspace_id)`，只是不再把它们合成为一个外部标识。

**Consequences**

- 插件不需要解析/拆分 workspace id；必须改为分别发送和读取 nodeId、workspaceId。
- 事件、请求的旧组合字符串字段客户端的兼容处理由插件侧完成；Guild Server 不提供组合/拆分转换。
- 字段更明确：路由失败可以清楚区分 node 与 workspace 两级。
