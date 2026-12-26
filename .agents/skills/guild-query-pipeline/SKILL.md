---
name: guild-query-pipeline
description: 社区版查询管线：guild-api 边界、Controller/Orchestrator/Service/Repository 分层、BOM 契约/日志、BOM 下推 SQL、jsonbom、默认/控制字段、守卫测试
---

# 社区版查询管线（改查询代码前必读）

## 1. 定位

这是**查询切片（`POST /guild-remote/v1/commissions`）的实现规范**，不是线协议全文，也不替代架构文档：

| 想知道 | 看 |
|---|---|
| 字段、签名、错误体的线上形状 | `docs/protocol.md` |
| 运行时拓扑与模块依赖 | `docs/architecture.md` |
| 这一版落地了哪些决定、哪些没实现 | `docs/query-slice.md` |
| 决策背景 | 先读 [决策导航](../docs/decisions.md)，按需打开 ADR-021 及后续的记录文件 |

- 本文件只约束“改查询代码”时的分层、BOM、jsonbom、Reactor 与测试规则。
- 路径简写：`server/` = `guild-server-community/src/main/java/io/github/hanbernate/guild/server/`；
  测试侧为 `guild-server-community/src/test/java/io/github/hanbernate/guild/server/`。
- 模块只有两个：`guild-api`、`guild-server-community`（见 `settings.gradle.kts`）。

### 1.1 JsonBom 契约原则（改 BOM/映射前先读）

- BOM 是客户端字段契约，不只是响应裁剪：BOM 键是客户端要的**响应字段名**，叶子值可以是字段规格
  （如 `v1`/`v2`，由 `ValueHandler` 读取）；`@BomMapping.value` 是**源模型路径**，不是 BOM 键。
- jsonbom **原生支持复杂嵌套**：BOM 可以有多层对象，目标 JavaBean 也可以嵌套；`JsonBomMapper.map`
  会按 schema 递归写入，`BomAdapter.transformBom` 也会按目标类型路径重组。不要为了方便映射而擅自压平
  wire/内部模型；形状由契约决定。
- BOM 日志是字段生命周期和模块共现分析的数据源：请求入口保留客户端**原始 BOM**（归一前）用于分析，
  不能只记归一后的默认全字段；日志脱敏，不记完整请求体/委托正文。
- **接口 BOM**（API 请求里、面向 wire 字段）和**上游 BOM**（面向内部模型/DAO 字段）是两套语义：
  Controller 用接口 BOM 调 `JsonBomMapper.map`；Orchestrator 先 `BomAdapter.transformBom` 生成上游 BOM
  再交给 repository。不要把接口 BOM 直接下推，也不要把上游 BOM 传给 controller 的 `map`。
- 映射行为用真实 `JsonBomMapper` 验证；Orchestrator 测试用真实 `BomAdapter`，不 mock `Service` 或 mapper。
- 依赖使用 jsonbom 的 **0.1.x 稳定版**（当前 `0.1.3`）；不要引入 `0.2.0.rc*` 等 RC 版本。
- 项目代码统一抛 `GuildException`；不要直接抛 `IllegalArgumentException`/`IllegalStateException`，
  由其他异常触发时把原异常放进 `cause`。

## 2. 分层与职责表

| 层 | 代表类 / 文件 | 只做 | 禁止 |
|---|---|---|---|
| `guild-api` | `GuildControlApi`、`web/request/*`、`web/response/*`、`GuildPrincipal`、`ValidationUtils`、错误码 | 端点注解、路径/参数、wire DTO、`Bom`/`@BomMapping` 声明、共享 model/auth/error | `@RestController`、控制器实现、orchestrator 契约、社区版类型、`JsonBomMapper`/响应裁剪逻辑 |
| Controller | `server/adapter/in/web/GuildControlController` | DTO→`CommissionQuery`；用 `JsonBomMapper` 把完整结果映射到 wire `Data`；信封/状态码；`subscribeOn(boundedElastic)` | 业务规则、repository、Service 调用、手写字段模板转换、`block` |
| Orchestrator | `server/application/orchestrator/CommissionQueryOrchestrator` | 排序依赖；把接口 BOM 转成上游 BOM 给 repository；返回完整 read model | `block`、`flatMap`、`JsonBomMapper.map` 响应映射、查询规则、DTO |
| Service | `server/application/service/CommissionQueryService` | 普通对象进出；完整结果 + missing | `Mono`/`Flux`、IO、JDBC、`JsonBomMapper`/响应裁剪、Spring Web 类型；当前不读取 BOM |
| Repository | `domain/port/out/CommissionQueryRepository` + `adapter/out/persistence/JdbcCommissionQueryRepository` | IO；`Mono` 入参/出参；BOM→SQL 列；行→领域对象 | `flatMap`、`Mono.fromCallable`、DTO、`JsonBomMapper`/响应映射；**可以** import `Bom`/`@BomMapping` 做 SQL 剪枝和上游契约 |

依赖方向固定 `adapter → application → domain`；`guild-api` 不出现 `io.github.hanbernate.guild.server.*`。

## 3. 调用链

```mermaid
flowchart TD
  A["GuildControlApi.queryCommissions<br/>@PostMapping /commissions"] --> B["GuildControlController.queryCommissions<br/>DTO → new CommissionQuery(ids, bom)"]
  B --> C["CommissionQueryOrchestrator.query(Mono&lt;CommissionQuery&gt;, Mono&lt;GuildPrincipal&gt;)"]
  C --> D["JdbcCommissionQueryRepository.findByOriginAndCommissionIds<br/>Mono.zip(origin, ids, bom).map(read)"]
  C --> T["BomAdapter.transformBom(interfaceBom, CommissionQueryResult.class)<br/>上游 BOM"]
  T --> D
  D --> E["CommissionBomDao.commissionSelectList / CamelRowMapper<br/>select 裁剪后的列"]
  C --> F["CommissionQueryService.assemble<br/>纯逻辑：完整 CommissionView + missing"]
  F --> G["Controller: jsonBomMapper.map(interfaceBom, CommissionsQueryResponse.Data.class, ...)"]
  G --> H["CommissionsQueryResponse(Data)"]
```

关键点：orchestrator 先把接口 BOM 转成上游 BOM（只给 repository 做 SQL 列裁剪），返回完整
（按 SQL 列裁剪过的）read model；响应字段裁剪由 controller 用接口 BOM + jsonbom 映射到 wire `Data` 完成。

## 4. BOM 规则

1. **入口归一**：`CommissionQuery` 构造器执行 `bom = CommissionBomDefaults.withControlFields(bom)`。下游（orchestrator、
   repository）**不得**再判 `bom == null` 或 `bom.isEmpty()`；出现这种分支就是归一漏了。
2. **null / 空 BOM** → `CommissionBomDefaults.allFields()`（`commissions` 子树 14 个键的全集）。这是本仓库的
   协议约定，不是 JsonBom 语义：JsonBom 没有 all-fields 语法，`{}` 就是空选择；嵌套的
   `{"commissions":{}}` 不会回退（只会留下控制字段），`{"commissions":""}`/`null` 才会因 `.bom()==null` 回退。
3. **任意自定义 BOM**：用 `bom.clone()` 深拷贝，再把 `commissions` 子树的
   `commissionId/missing/code/error` **强制**写成叶子 `BomOrValue.EMPTY`（用 `put`，不是 `putIfAbsent`：
   客户端不能用嵌套 BOM 覆盖控制字段）。不要修改调用方传入的 `Bom` 实例。
4. **`commissions` 子树缺失或不是 BOM**（`bom.get("commissions") == null || .bom() == null`）→ 退化为 `allFields()`。
   这个回退判断只允许在 `CommissionBomDefaults.withControlFields` 里出现；`CommissionBomDao.commissionBom`
   只负责提取子树，不再做第二套回退。
5. **控制字段不产生 SQL 列**：`CommissionRow` 里没有 `checkedAt/missing/code/error` 的 `@BomMapping`/`@Column`，
   `AbstractBomDao.columnFor(key)` 返回 `null`，`selectList` 自然跳过。`q.commission_id`、`q.round_no`
   由 `CommissionBomDao.commissionSelectList` 无条件补上（join 与结果定位需要）。
6. **列映射只加注解**：新增可查询字段时，在 `CommissionRow` 上加 `@BomMapping("<BOM 键>")` + `@Column(name=...)`，
   再到 `CommissionBomDefaults.allFields()` 登记；不要在 `CommissionBomDao` 里写 `if ("xxx".equals(key))`。
   注意：这里的 `@BomMapping` 值是 `AbstractBomDao` 的 BOM 键，是 DAO 的本地约定；响应映射里
   `@BomMapping.value` 是源模型路径，不要混用。
7. **嵌套键不产生列**：`artifacts/files` 的 JSON 列整体读出，只有 jsonbom 裁响应字段；
   所以 `file/digest` 等键在 `CommissionRow` 里没有映射是正常的，不要为它们加列。`access`
   现在是标量（三位八进制字符串），映射到 `access_mode` 列，BOM 只按叶子选择，不存在
   `owner/group/other` 子 BOM。其他响应裁剪发生在 BOM 节点是嵌套 BOM 时。
8. **不再需要 `restoreMissing`**：missing 的 `code/error` 由 `CommissionQueryService` 在完整结果里写死，
   控制器从内部 `CommissionView.missing` 判断 HTTP 404，wire 的 missing 状态由 service 写入；
   控制字段保证身份/错误码在映射后保留；任何“映射后回填 missing”的后处理都是重复实现。
9. **BOM 日志**：在归一前保留/记录客户端**原始 BOM**（字段树 + 规格值），用于字段使用和字段共现分析；
   不要把归一后的 `allFields()`/控制字段当客户端需求统计。日志脱敏，只记字段树/规格、traceId、
   接口/模块标识，不记完整请求体或委托正文；与 `guild-schema-ops` 的日志规则一起维护。
10. **BOM 值是可选的规格**：叶子值可以是 `v1`/`v2` 等规格（由 `ValueHandler` 读取），无规格字段才用
    `BomOrValue.EMPTY`；不要把非空叶子值一律改成空标记。控制字段强制为 EMPTY 是唯一例外。

## 5. jsonbom 规则

只由 HTTP adapter（`GuildControlController`）应用 `JsonBomMapper`；`Bom` 类型和 wire 响应上的
`@BomMapping` 是共享契约。Orchestrator 不调用 `JsonBomMapper.map`，但会用 `BomAdapter.transformBom`
把接口 BOM 转成上游 BOM 再交给 repository。接口 BOM 与上游 BOM 是两套语义，不能直接混用。
固定形状：

```java
// controller
Mono<CommissionsQueryResponse.Data> data = Mono.from(jsonBomMapper.map(
        Mono.just(query.bom()),
        CommissionsQueryResponse.Data.class,
        Map.of("commissions", Flux.fromIterable(result.getCommissions()))));

// orchestrator：上游 BOM 只用于 repository 列裁剪
Mono<Bom> upstreamBom = request.map(CommissionQuery::bom)
        .map(bom -> bomAdapter.transformBom(bom, CommissionQueryResult.class))
        .cache();
```

- **BOM 键 vs `@BomMapping`**：BOM 键是目标字段名（默认 `field.getName()`，或配置
  `nameParser`/`@JsonProperty`）；`@BomMapping.value` 是源模型路径；`models` 的 key 是该路径的根段。
  例：字段 `originalPrice` + `@BomMapping("goods/originalPrice")`，请求 BOM 仍写 `originalPrice`，模型
  Publisher 的 key 是 `goods`。当前查询字段名与路径同形，所以看起来是同一个键；新增嵌套路径时不要依赖这个巧合。
  `CommissionRow`/`AbstractBomDao` 把 `@BomMapping.value` 当 BOM 键是 DAO 本地约定，不是 jsonbom 语义。
- **BOM 传递**：接口 BOM 给 Controller 的 `map`；orchestrator 用 `BomAdapter.transformBom(interfaceBom, CommissionQueryResult.class)`
  得到上游 BOM，再给 repository。`upstreamBom` 只包含上游模型/DAO 能识别的字段，未知响应字段会被转换器丢弃。
  两个 `Mono<Bom>` 都 `.cache()`；不要把转换后的 BOM 传给 controller 的 `map`。
- **BOM 文本**：字段树较大时用 JSON 文本块 + 通用 `BomJson` 反序列化，不手写大量 `new Bom()`/`put`；
  请求 BOM、默认 BOM 和回放夹具都走同一适配器（`server/support/BomJson.java`，底层是 jsonbom 自带的
  `Jackson3Deserializer`）。例如 `CommissionBomDefaults` 的 14 字段全选树是 JSON 文本块，只在
  `withControlFields` 里用代码强制小范围控制字段。
- **BOM 语法没有 `[]`**：jsonbom 的 BOM 定义只有对象和叶子，没有 JSON 数组形式。标量列表（如 `groups`）
  用叶子 `""` 选择整个列表；对象列表（如 `workspaces`、`artifacts`、`files`）用嵌套 BOM 对象逐字段选择。
  返回结构可以是数组/`List`/`Set`/`Flux` 目标，但 BOM 本身不写 `[]`；`"groups": []` 是旧插件约定，已移除。
- **日期/时间 BOM 值**：叶子值是日期格式 pattern（如 `yyyy-MM-dd'T'HH:mm:ss.SSSXXX`），由
  `DateTimeValueHandler` 按 Java `DateTimeFormatter` 语义、UTC 和 `Locale.ROOT` 把源时间转成调用方
  要求的格式；空值用 `ISO_INSTANT`，另支持 `epochMillis`/`epochSeconds`。入参时间字段使用 Unix epoch
  毫秒，不接收 ISO 字符串；非 BOM 出向时间统一返回 ISO 字符串。
- **模型 Publisher**：`models` 值是 `Mono`/`Flux`，不是任意 `Publisher`。目标字段支持数组、`List`、`Set`；
  `Flux` 可收集为 `List`/`Set`，数组目标用 `Mono<T[]>` 或数组源模型。Controller 用
  `Flux.fromIterable` 提供模型 publisher。
- **目标类型**：响应映射目标是 wire 响应 Data / 元素 DTO（JavaBean，无参构造 + setter + `@BomMapping`）；
  `BeanUtils.instantiateClass` 实例化、按 setter 写入；没有 setter 的字段会被 schema 静默忽略。
  上游转换目标（如 `CommissionQueryResult`/`CommissionView`）必须有自己的 `@BomMapping`，`BomAdapter.transformBom`
  才能按上游 schema 重组 BOM；这些内部类型同时是响应 mapper 的源模型，源模型注解不参与 map。
  其他 wire DTO/命令/值对象按各自约定。
- **嵌套模型**：目标/上游类型都可以嵌套（如 wire `AvailableNode.workspaces`、内部 `CommissionView.artifacts/files`）；
  嵌套 BOM 子对象、集合与单值都按相同规则选择。接口 BOM 的嵌套层级应与 wire 契约一致，不能因为内部模型
  扁平就把它压平。
- **BOM 值**：叶子值可以承载字段规格（如 `v1`/`v2`），由 `ValueHandler` 读取；项目当前查询大多是无规格选择
  （`BomOrValue.EMPTY`），新增规格字段时保留值，不要一律归一成 EMPTY。`genericType`、`valueNode`、
  `valueHandler` 和 `JacksonNameParser` 按官方用法使用。
- **空结果与按需**：`map` 对非空 BOM 总会发出一个目标实例；字段没有对应 model 或值为空时保持默认/null，
  不会让整个结果变空。`switchIfEmpty(full)` 不是兜底——当前实现下它是死代码，真触发会把全量结果返回，
  违反按需语义；不要加。mapper 结果直接作为映射输出。
- **Wire 默认值**：wire `Commission.artifacts/files` 用空列表初始化，jsonbom 未选中时仍可能出现
  `[]`；这是 wire 默认值，不是 BOM 选中结果。若协议要求“未请求不出现”，需要同时改 wire DTO。
- **未匹配**：BOM 中 schema 不认识的键、或没有对应 `models` 的键会被静默忽略，不会抛错；这是字段名/映射
  错误不容易被发现的原因，测试必须用真实 mapper 断言字段。
- **日志**：按 §4.9 记录客户端原始 BOM；不要把归一后的 `allFields()` 用于字段使用统计。
- Service、Repository、Orchestrator 都不 `import JsonBomMapper`；Controller 负责响应映射，可以 import。
  Repository 可 import `Bom`/`@BomMapping` 做 SQL 剪枝和上游契约；Service 当前是纯逻辑、不读取 BOM；
  若将来派生 Service 需要按 BOM 跳过计算，按上游模块规则接收子 BOM，但不要做响应映射。

## 6. Mono / Reactor 规则

- **Mono 跨层传递**：`Mono<CommissionQuery>`、`Mono<String> origin`、`Mono<List<String>> ids`、`Mono<Bom> upstreamBom`
  直接传给下游，不要拆包再 `Mono.just` 包装。
- **cache 复用**：被多次订阅的 Mono 必须 `.cache()`（`request`、`upstreamBom`、`full` 都已缓存）。
  查询结果稳定，read-side 可以缓存；调用点若要求每次读最新投影，就不要跨请求复用同一 Mono 实例。
- **Service 非 Mono**：`assemble(CommissionQuery, List<CommissionProjection>)` 返回 `CommissionQueryResult`，同步纯函数。
- **Repository 是 IO**：入参和返回都是 `Mono`，内部 `Mono.zip(...).map(...)` 执行阻塞 JDBC；
  不要新增 `Mono.fromCallable` 包一层，也不要 `flatMap`。
- **避免 `flatMap`**：同步转换用 `map`，组合用 `zipWith`/`Mono.zip`，顺序用 `then`。
  控制器用 `Flux.fromIterable(result.getCommissions())` / `getNodes()` 把 read model list 交给 jsonbom；
  orchestrator 不再需要 `flatMapMany`。
- **入口 offload**：`GuildControlController.queryCommissions` 返回链末尾 `.subscribeOn(Schedulers.boundedElastic())`；
  新端点同样处理。不要在 handler 里 `.subscribe(...)`，不要用 `Schedulers.parallel()`。
- **application 层禁止 `block()`**：只有测试可以用 `.block()` 断言（`CommissionQueryOrchestratorTest` 即如此）。

## 7. 测试与守卫

| 测试 | 覆盖什么 | 约束 |
|---|---|---|
| `application/service/CommissionQueryServiceTest` | 完整投影、missing 的 `code=not-found`、空 id 返回空结果 | 不启动 Spring、不碰 DB、不用 Mono |
| `application/orchestrator/CommissionQueryOrchestratorTest` | 排序依赖、完整结果、接口 BOM → 上游 BOM 后交 repository | 手写 StubRepository + 真实 `CommissionQueryService`/`BomAdapter`；不 mock Service |
| `adapter/out/persistence/CommissionBomDaoTest` | 只请求 `commissionId,summary` 时 SELECT 不含 `artifacts_json/access_mode/title`；默认 BOM 覆盖全部映射列 | 直接 `new JdbcCommissionQueryRepository(null, null)`，用 `commissionSelectList` 断言列 |
| `adapter/in/web/GuildControlControllerTest` | DTO→`CommissionQuery`、真实 `JsonBomMapper` 映射 wire `Data`、missing 项保留、错误信封 | `WebTestClient.bindToController` + 内置 `FakeOrchestrator` + 真实 mapper，不起上下文 |
| `CommissionQueryIntegrationTest` | 签名+origin 隔离+missing、jsonbom 字段裁剪、嵌套 artifacts/files、篡改签名 401、过期时间戳 401 | `@SpringBootTest(RANDOM_PORT)` + H2 + 真实 Ed25519 签名 |
| `architecture/ReactorGuidelinesGuardTest` | 声明式守卫（见下） | 只读源码文件做结构断言 |

`ReactorGuidelinesGuardTest` 的断言口径（改类名/包名会同时打断它们）：

- service：不含 `.flatMap(`、`.block(`、`JdbcTemplate`、`JsonBomMapper`、`Mono<`；
- port：含 `Mono<String> originNodeId`、`Mono<List<String>> commissionIds`、`Mono<Bom> bom`、`Mono<List<CommissionProjection>>`；
- JDBC repository：不含 `.flatMap(`，含 `.map(`；
- controller：含 `jsonBomMapper.map`，返回链末尾 `subscribeOn(boundedElastic)`；
- orchestrator：不含 `.block(`、`jsonBomMapper`、`.flatMap(`；含 `bomAdapter.transformBom`。

新增字段必须同时补：`CommissionRow` 映射、`CommissionBomDefaults.allFields()`、`CommissionBomDaoTest` 的列断言；
只改映射不改测试，列裁剪就失去保护。

- **Controller 映射测试禁止 mock `JsonBomMapper`**：映射目标用真实 mapper；`@BomMapping` 写在 wire 响应 DTO 上，
  必须通过真实映射断言字段名和嵌套选择。上游 `CommissionView`/`CommissionQueryResult` 另有自己的
  `@BomMapping`，用于 `BomAdapter.transformBom`，不代表它是响应 mapper 的目标。
- **请求 BOM 用与生产相同的 Jackson 反序列化器从 JSON 读**（`BomJson`）；手写 `new Bom()` 只用于极小的
  BOM 变换断言，不要为多字段树重复模板代码。
- **新增/修改 `@BomMapping` 字段时**，默认 BOM 测试必须断言该字段实际返回；wire 映射目标和
  `CommissionBomDefaults.allFields()` 必须一起更新。
- **BOM 回归组合**：至少覆盖 null、`{}`、`{"commissions":{}}`、`{"commissions":""}`、未知 key、控制字段被
  客户端写成嵌套对象；有 BOM 变换/派生字段时按请求字段组合覆盖（参考 `upstreamBom` 测试）。
- 可用线上 BOM 日志里的真实请求做测试输入，避免自己编造请求形态。

**不要写文档断言测试**：守卫只断源码结构，不断 `docs/`、`README`、本 SKILL 的文本；改文档不需要新测试。

## 8. 反模式表

| ❌ 反模式 | ✅ 正确做法 |
|---|---|
| Controller 把 wire DTO 传进 orchestrator | 先构造 `CommissionQuery`/Command，只传 `Mono<Query>` + `Mono<GuildPrincipal>` |
| Service 方法收/返 `Mono` | Service 收普通对象，返回 `CommissionQueryResult`；Mono 只到 orchestrator 边界 |
| Repository 入参是裸值（`String origin`、`List<String>`） | 入参保持 `Mono<String>`、`Mono<List<String>>`、`Mono<Bom>`，内部 `Mono.zip(...).map(...)` |
| Controller 里手写字段模板转换 | 用 `jsonBomMapper.map` 把 read model 映射到 wire `Data`；orchestrator 做 repository → service 和接口 BOM → 上游 BOM |
| Orchestrator 里再调 `jsonBomMapper.map` | 响应映射只在 controller 做；orchestrator 用 `BomAdapter.transformBom` 生成上游 BOM 给 repository |
| Orchestrator 把接口 BOM 直接交给 repository | 先转成上游 BOM；接口 BOM 面向 wire 字段，可能与上游字段/路径不同 |
| 大 BOM 手写 `new Bom()`/大量 `put` | 用 JSON 文本块 + `BomJson` 反序列化；代码只处理小范围控制字段 |
| SQL `select *` 或读全列再裁字段 | `CommissionBomDao.commissionSelectList` 只拼 BOM 命中的列，`CamelRowMapper` 只映射实际返回列 |
| 用 `restoreMissing` 回填控制字段 | 在 `CommissionBomDefaults.withControlFields` 里 `bom.clone()` 后强制 `put` 控制字段为空叶子，一次归一 |
| Repository 禁止 `Bom`/`@BomMapping` | 只禁止 `JsonBomMapper`/响应映射；Repository 接收 `Bom` 做 SQL 剪枝和上游契约 |
| 把 `@BomMapping.value` 当 BOM 键 | BOM 键是响应字段名/`nameParser`；`@BomMapping.value` 是源模型路径 |
| orchestrator 用 `block()` 或 `flatMap` 做同步转换 | `map`/`zipWith` 组合 repository 和 service，直接返回完整结果 |
| 用 `switchIfEmpty(full)` 兜底 | 不兜底；mapper 对非空 BOM 总会发出结果，返回全量会破坏 BOM 按需语义 |
| 把归一后的 `allFields()` 当 BOM 日志统计 | 记录归一前客户端原始 BOM/规格，日志脱敏 |
| Controller 映射测试 mock JsonBomMapper | 用真实 mapper 验证 wire Data 的字段和嵌套结构 |
| 把 JsonBom 映射目标改成 record | 目标必须 JavaBean；非映射的 wire DTO/命令/值对象可用 record（按各自约定） |
| Controller 在 handler 内 `.subscribe(...)` | 返回 `Mono`，入口 `.subscribeOn(Schedulers.boundedElastic())` |
| 为测试替身返回 `null` 而在生产代码加 `Mono.defer` 判空 | 测试基座统一返回 `Mono.empty()`，生产代码不迁就坏替身 |

## 9. 新增查询端点的步骤

1. **API 契约**：在 `guild-api` 的 `GuildControlApi` 加注解方法，新建 `web/request|response` DTO；
   入参校验用 JSR303 字段/类型注解（参考 `CommissionsQueryRequest.commissionIds`：用
   `@Size(max = GuildProtocol.MAX_BATCH_STATUS)` 和元素级 `@Pattern`，由 `@Valid` 触发），
   路径/Header/Query 参数用参数级约束；不要在控制器或 DTO 构造器里手写重复校验。
   `ValidationUtils.require*` 仅用于内部领域对象和解析器的不变量。
2. **Controller 映射**：社区版 `GuildControlController` 实现方法，DTO→`CommissionQuery`（或新 Query 对象）、
   用 `JsonBomMapper` 把完整结果映射到 wire `Data`、信封/状态码；返回链末尾 `subscribeOn(boundedElastic)`；
   不写业务。需要字段使用分析时，在归一前保留客户端原始 BOM（脱敏记录）。
3. **Orchestrator 排序**：先画调用链，再新建/扩展 orchestrator；顺序固定
   `repository(Mono) → service(纯对象)`；复用 `Mono<Query>` 并 `.cache()`；不引入 `.flatMap(` 或 `JsonBomMapper.map`。
   在调用 repository 前用 `BomAdapter.transformBom(interfaceBom, 上游类型)` 生成上游 BOM；响应映射仍用接口 BOM 在 controller 完成。
4. **Service 纯逻辑**：普通对象进出，产出完整结果（含 missing）；无 IO、无 Mono、无 `JsonBomMapper` 响应裁剪；
   当前不读取 BOM；若将来需要按 BOM 跳过计算，按上游模块规则接收子 BOM。
5. **Repository + BOM/SQL**：端口放 `domain/port/out`，实现放 `adapter/out/persistence`；
   BOM 键 → 列，`Mono.zip(...).map(...)`，SQL 显式列清单；允许 import `Bom`/`@BomMapping`，不要 `JsonBomMapper`。
6. **实体映射**：`@BomMapping` + `@Column`（见 `CommissionRow`）；嵌套键不要加列；同步更新
   `CommissionBomDefaults.allFields()`（大字段树用 JSON 文本块 + `BomJson`）。
7. **测试**：Service 纯测、Orchestrator 排序/完整结果/上游 BOM 转换测、BOM 列裁剪测、Controller 响应映射测（真实 JsonBomMapper）、
   端到端集成测；BOM 请求从 JSON 反序列化，覆盖 §7 的组合与字段断言；最后跑守卫。
8. **文档**：实现口径变化更新 `docs/query-slice.md`（必要时新增 ADR）；不要把协议全文抄进本文件或代码注释。

## 10. 验证命令

```bash
# 社区版全量测试（守卫 + 单元 + 集成）
./gradlew :guild-server-community:test

# 只跑查询链路相关
./gradlew :guild-server-community:test \
  --tests 'io.github.hanbernate.guild.server.*CommissionQuery*' \
  --tests 'io.github.hanbernate.guild.server.*CommissionBom*'
./gradlew :guild-server-community:test \
  --tests 'io.github.hanbernate.guild.server.architecture.ReactorGuidelinesGuardTest'
./gradlew :guild-server-community:test \
  --tests 'io.github.hanbernate.guild.server.CommissionQueryIntegrationTest'

# 编译 / 全仓构建
./gradlew :guild-server-community:compileJava
./gradlew build
```

失败处理顺序：先 `ReactorGuidelinesGuardTest`（结构问题最快定位）→ 单元测试 → 集成测试。
集成测试失败先看 401（签名/时间戳）与 `status=missing`（origin 隔离），再看字段裁剪。
