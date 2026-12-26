# 查询切片实现说明

> 可执行约定见 [`.agents/skills/guild-query-pipeline/SKILL.md`](../.agents/skills/guild-query-pipeline/SKILL.md)；
> 改动后自检见 [`.agents/skills/post-change-self-check/SKILL.md`](../.agents/skills/post-change-self-check/SKILL.md)。
>
> 状态：已实现 `POST /guild-remote/v1/commissions`（queryCommissions），其余插件端点显式返回
> “not implemented in the query slice”。本文说明代码结构、已落地的设计决定和下一步，
> 供架构评审使用。运行时拓扑见 [architecture.md](architecture.md)，线协议见
> [protocol.md](protocol.md)。

## 1. 这一版落地了什么

```text
POST /guild-remote/v1/commissions
  TraceIdWebFilter
  → SignatureWebFilter（原始字节验签；无 nonce 表）
  → GuildControlController（社区版 adapter/in/web：DTO ↔ 查询 + BOM 映射 + 信封/状态码）
  → CommissionQueryOrchestrator（接口 BOM → 上游 BOM；无 JsonBomMapper.map、无 block）
      ├─ BomAdapter.transformBom（上游 BOM 供 repository 裁剪列）
      ├─ JdbcCommissionQueryRepository（IO；Mono 入参/出参；上游 BOM → SELECT 列）
      └─ CommissionQueryService.assemble（纯逻辑；完整 CommissionView + missing）
  → H2 投影表 guild_commission / guild_commission_round
```

- 只返回调用方作为 `origin_node_id` 的委托；别人的 id 返回 `status=missing` + `code=not-found`。
- `bom` 为空返回全部字段；有 `bom` 时只填充选中的字段。
- 签名失败/时间戳过期 → 401，统一 `{code,error,traceId,data}`。

## 2. 已落地的设计决定

| 决定 | 代码落点 |
|---|---|
| Orchestrator 入参全部 `Mono`，且不用 DTO | 社区版 `application/orchestrator/*` 的命令/查询/结果；控制器负责 DTO 映射 |
| HTTP 适配器只在 edition | `guild-api` 无 `@RestController`；社区版 `adapter/in/web/GuildControlController` |
| 编排只排序依赖 | `CommissionQueryOrchestrator`：repository Mono → service；不写查询规则、不做响应裁剪 |
| 纯逻辑在 service | `application/service/CommissionQueryService`：普通对象入参/出参，非 Mono；完整结果、missing；无 IO、无 `JsonBomMapper` 响应裁剪 |
| IO 在 repository | `JdbcCommissionQueryRepository` + `CommissionBomDao`/`CamelRowMapper`；**入参和返回都是 `Mono`** |
| Commission 拆命令/查询 | `GuildCommissionCommandOrchestrator` + `GuildCommissionQueryOrchestrator`；没有聚合契约 |
| 只留细粒度契约 | 六个窄接口都在社区版 `application/orchestrator`；`guild-api` 不再有 orchestrator 契约 |
| 社区版实现 | `CommissionQueryOrchestrator` 实现查询契约；其他窄接口实现类由赛道决定 |
| 编排层不碰 DTO | 社区版 `application/orchestrator` 的命令/查询/结果 |
| jsonbom 在 Controller | 控制器用 `JsonBomMapper` + 接口 BOM 把完整查询结果映射到 `CommissionsQueryResponse.Data` / `AvailableNodesResponse.Data`；不 `block` |
| 上游 BOM 在 Orchestrator | `BomAdapter.transformBom(interfaceBom, CommissionQueryResult.class)`；repository 只收上游 BOM，不重复响应映射 |
| BOM 下推到 SQL | `JdbcCommissionQueryRepository` 把 `Bom` 键映射成列清单，未请求的列不读库 |
| 空 BOM 归一 | `CommissionQuery` 把 null/空 `Bom` 换成 `CommissionBomDefaults.allFields()`；下游不判空 |
| 控制字段强制 | 任意 BOM 都并入 `commissionId/missing/code/error`，jsonbom 后无需 restoreMissing |
| commissionId 即聚合 id | `guild_commission.commission_id` 主键；`guild_commission_event.aggregate_id = commission_id` |
| 命令/查询分离 | 查询只依赖 `CommissionQueryRepository`，不碰事件表 |
| 同步投影 | 命令侧将在同一事务更新投影；查询读投影 |
| 无 `DISPATCHED` | `guild_commission.status` 只允许 `IN_PROGRESS/COMPLETED/DECLINED` |
| 事件表不设保留期 | `guild_commission_event` 无过期列；下行状态在同一行 |
| 下行状态替代 outbox 表 | `downlink_target_node_id/downlink_state/downlink_attempts/downlink_sent_at` |
| 聚合快照 | `guild_commission_snapshot(commission_id, version, state_json)` |
| 无 nonce 表 | 认证纯读；写命令靠 `command_id` 幂等，resume 用 token nonce |
| 无 Flyway | 幂等 `schema.sql` + `spring.sql.init`；没有迁移历史表 |
| JPA 注解 + JDBC | 实体只有 `@Entity/@Table/@Column`；`JpaRowMapper` 反射映射；无 Hibernate/R2DBC |
| 附件走拉取 | `guild-api` 已加 `GET /commissions/{commissionId}/blobs/{digest}`；本切片未实现 |
| 文本走 SSE | 事件契约保留；本切片未实现 `/events` |

## 3. 包与类

```text
config/
├── GuildProperties             guild.*（data-dir/node/control/nodes）
├── DataDirectoryInitializer    先于 DataSource 建 db/blobs/tmp
├── NodeDirectory               节点公钥/指纹内存快照
├── JacksonConfig               Bom 反序列化 + ReactorJsonBomMapper
└── TimeConfig                  Clock

adapter/in/web/
├── GuildControlController      wire DTO ↔ 命令/查询；信封/状态码/SSE/下载头
└── EventWireMapper             应用事件 → wire SSE payload

adapter/in/security/
├── TraceIdWebFilter            32 hex traceId，响应头 + exchange attribute
├── SignatureWebFilter          原始 body 缓存；/blobs 空 body 例外
├── CachedBodyRequestDecorator  重放已读 body
├── ErrorEnvelopeWriter         过滤器阶段错误信封
└── TraceIds

application/
├── security/SignedRequest      验签输入（应用层类型，不依赖 adapter）
├── security/GuildAuthenticator 时间窗/指纹/验签；返回带 authNonce 的 principal
├── orchestrator/CommissionQueryOrchestrator  排序依赖 + 接口 BOM → 上游 BOM
├── orchestrator/CommissionBomDefaults         默认全字段 BOM + 控制字段合并
├── service/CommissionQueryService            纯逻辑：完整结果、missing；无 IO

domain/
├── model/CommissionProjection       查询读模型（不依赖 Jackson）
└── port/out/CommissionQueryRepository

adapter/out/persistence/
├── AbstractBomDao              BOM 键 → 列（jsonbom 参考实现）
├── CamelRowMapper              只映射实际返回的列
├── CommissionBomDao                 commissions 子树 → q.* / r.* 列
├── entity/CommissionRow             @BomMapping + @Column
└── JdbcCommissionQueryRepository    Mono 入参/出参；NamedParameterJdbcTemplate
```

依赖方向：`adapter → application → domain`；`guild-api` 不出现社区版类型，
也不包含控制器。`web DTO` 只在 `guild-api.web` 与社区版 `adapter/in/web` 之间流动。

## 4. 按需查询数据库（jsonbom 参考实现）

参考 jsonbom 的 `example/queryDbOnDemand`：

- `AbstractBomDao<T>`：`@BomMapping` + `@Column` 把 BOM 键映射到列，`selectList(bom)` 只拼被请求的列；
  这里的 `@BomMapping.value` 是 DAO 的本地 BOM 键约定；JsonBom 响应映射里它是源模型路径，BOM 键是响应字段名；
- `CamelRowMapper<T>`：遍历 `ResultSet` 元数据，只写实际返回的列，未请求字段保持 null；
- `CommissionBomDao`：把 `commissions` 子树的键映射成 `q.*` / `r.*` 限定列，并强制带上
  `q.commission_id`、`q.round_no` 供 join 与结果定位；入参 BOM 由 `CommissionQuery` 保证非空；
- `JdbcCommissionQueryRepository`：`select <requested columns> from guild_commission q left join
  guild_commission_round r ...`，BOM 为 null 时才选全部列。

因此“按需”有两层：SQL 不读未请求的列；随后 `CommissionQueryOrchestrator` 再用同一个
`Bom` 做嵌套字段裁剪（access/artifacts/files 的 JSON 列已整体读出，只裁响应字段）。

列裁剪有单元测试：`CommissionBomDaoTest` 断言只请求 `commissionId,summary` 时 SELECT 不包含
`artifacts_json/access_mode/title`；默认 BOM 覆盖全部映射列。
空 BOM 归一无分支：`CommissionQuery` 的构造器把 `null`/`{}` 换成默认全字段 BOM，
并把控制字段合并进任意自定义 BOM。

## 5. 查询语义

- `commissionIds` 最多 200；空列表返回空结果。
- 输出顺序按请求顺序；缺失/不可读的 id 仍占一个位置，`status=missing`。
- `summary/outcome/artifacts` 取当前轮；`round` 取 `guild_commission.round_no`。
- `artifacts` 元素为 `{file, description?}`，`file` 必须是非负整数并指向同一报告 `files` 的下标；查询投影不因未选 `files` 而丢弃引用。
- `artifacts_json`/`files_json` 解析失败按空数组处理，不让一条脏 JSON 拖垮整批查询；缺少有效非负 `file` 的产物条目会被跳过。
- `bom` 为 null/空时，`CommissionQuery` 在构造期归一为默认全字段 BOM；下游统一按“有 BOM”处理。
- 全字段默认 BOM 用 JSON 文本块定义，经通用 `BomJson` 反序列化；不要为大字段树手写 `new Bom()` 模板代码。
- BOM 定义没有 `[]`：标量列表用叶子 `""`，对象列表用嵌套 BOM 对象；返回结构可以是数组/集合/Flux。
  依赖使用 jsonbom 0.1.x 稳定版和自带 `Jackson3Deserializer`。
- 日期/时间 BOM 叶子值是 Java `DateTimeFormatter` pattern，由 `DateTimeValueHandler` 按 UTC/`Locale.ROOT` 格式化；空值用 `ISO_INSTANT`，支持 `epochMillis`/`epochSeconds`。入参时间字段使用 Unix epoch 毫秒；非 BOM 出向时间统一 ISO。
- 自定义 BOM 会强制并入 `commissionId/missing/code/error`：控制器先从内部
  `CommissionView.missing` 判断 HTTP 404；wire 的 `status=missing` 由 `CommissionQueryService` 写入，
  控制字段保证身份和错误码在 BOM 映射后仍保留。控制字段在 clone 后强制写为叶子，不允许客户端用嵌套 BOM 覆盖。
- 控制器用接口 BOM 把完整 `CommissionQueryResult` 映射成 wire `Commission`；
  orchestrator 先调用 `BomAdapter.transformBom` 把接口 BOM 转成上游 BOM，再交给 repository 做 SQL 列裁剪。
- 当前 wire `Commission`/内部 `CommissionView` 的 `artifacts`/`files` 以空列表初始化，未请求时响应仍可能出现
  `[]`；这是 wire 默认值，不是 BOM 选中结果。若未来承诺未请求不出现，需要同时改 wire DTO 与控制器。
- `CommissionView` / `CommissionProjection` 带报告附件的 `FileRef`，查询结果里保留描述符。

## 6. 认证

- `X-Guild-Node` + `X-Guild-Auth`；签名覆盖 method、raw path+query、timestamp、nonce、body hash。
- 时间窗默认 300s；不存 nonce。写命令按 `command_id` 幂等；`resume` 用 token nonce 构造命令 id。
- 节点目录来自 `guild.nodes[]`（内存快照）。生产热加载文件、DB 镜像在下一阶段。
- `/blobs` 上传按空 body 验签，过滤器不消费流。

## 7. 数据库

`schema.sql` 是幂等 DDL，每次启动执行；没有迁移历史表。

| 表 | 用途 |
|---|---|
| `guild_commission_event` | 事件源；downlink 列可变，其余只追加 |
| `guild_commission_snapshot` | 聚合重放快照 |
| `guild_commission` / `guild_commission_round` / `guild_commission_message` | 投影 |
| `guild_commission_attachment` | 附件访问投影（可重建） |
| `guild_blob` | 附件字节元数据（文件在数据目录） |
| `guild_node` / `guild_workspace` / `guild_group` / `guild_group_member` | 配置镜像 |

## 8. 测试

`CommissionQueryIntegrationTest`（`@SpringBootTest` + H2 + 真实签名）：

1. 查询只返回 origin 自己的委托，缺失/他人委托为 `missing`；
2. jsonbom 只填充选中的字段；
3. 篡改签名 → 401；
4. 过期时间戳 → 401。

`CommissionQueryServiceTest` 覆盖纯逻辑：完整结果、missing、空 id。
`CommissionQueryOrchestratorTest` 覆盖排序依赖、完整结果、接口 BOM → 上游 BOM 转换后交给 repository。
`GuildControlControllerTest` 覆盖用真实 `JsonBomMapper` 把查询结果映射到 wire `data`、
默认/空 BOM、控制字段和字段名（含 `group`）。
`ReactorGuidelinesGuardTest` 守住 service 无 Mono/无 IO、repository Mono 入参、orchestrator 无 block/无 flatMap。
`GuildControlControllerTest` 覆盖：DTO → 命令/查询映射、认证 principal 覆盖 client、
201/200、missing 项、workspace 上报、下载头、SSE ready、错误信封。
`GuildControlContractTest` 覆盖：接口注解、命令/结果校验、Mono 契约。

## 9. 本切片刻意未实现

- publish/append/report/resume 的事件追加、投影更新、downlink 投递；
- `/events` SSE、workspace 上报、blob 上传/下载；
- 目录文件热加载、投影重建、控制台 API；
- 接入真实插件 E2E。
- BOM 原始请求日志、字段使用统计与字段共现分析（skill 已约定归一前原始 BOM 的日志口径，运行侧采集/聚合尚未接入）。

这些端点在共享 HTTP 接口里已注册，但实现返回 `server` + “not implemented in the query slice”，
避免占位行为被误认为可用。

## 10. 节点发现与上报的行为口径（已落地）

- `POST /availableNodes` 的两个独立读（`JdbcNodeRepository`、`JdbcWorkspaceRepository`）共用
  `enabled = true && role_worker = true && link_state in ('UNKNOWN', 'ONLINE')` 可见谓词；
  `OFFLINE`/`DISABLED` 节点被摘除。`group` 过滤与工作区嵌套在 `DefaultNodeDiscoveryService` 纯逻辑里完成。
- 上游 BOM 空子树短路：`nodes` 为空对象时不发节点 SQL；未选中 `nodes.workspaces` 时不发工作区 SQL。
  列裁剪直接以 `NodeRow`/`WorkspaceRow` 的物理 `@Column` 为准，派生字段 `available` / `reported`
  不生成 SQL 表达式，由 `NodeAvailability` 统一口径：`available = enabled && worker`，
  `reported = profile_updated_at != null`。
- `POST /node` 只更新已入库节点，未注册节点返回 404 `not-found`；签名 principal 决定目标节点。
  profile 覆盖写与工作区差异集（`DefaultWorkspaceSnapshotService.plan`）按 H2 微秒精度比较，
  仅 insert/update/delete 差异行，未变行与 `reported_at` 保持不动；写幂等、无跨写事务，
  部分失败由同输入重试收敛，成功后 `NodeRegistry.reload()`。
  `guild_node` / `guild_workspace` 的自增内部主键不对外暴露：节点按自然唯一键 `node_id`
  读写，工作区按 `(node_id, remote_id)` 更新、按 `WorkspaceSyncPlan.deleteIds`（内部 Long 主键）删除。
- 认证注册表 `DbNodeRegistry` 仅由 `guild_node` 驱动，不合并 `guild.nodes[]` 静态配置；
  查找未命中时重载一次，以便直接入库的节点行也能参与验签。
- 社区 admin 控制台：`/admin/` 页面懒加载（`-PskipWeb` 的 jar 可正常启动）；空 admin-token 时
  `/api/web/*` 返回 404；logout 在带 `X-Guild-Web-Request: 1` 时幂等；注册节点成功返回 201。
