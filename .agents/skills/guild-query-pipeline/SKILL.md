---
name: guild-query-pipeline
description: 社区版查询管线：guild-api 边界、Controller/Orchestrator/Service/Repository 分层、BOM 下推 SQL、jsonbom、默认/控制字段、守卫测试
---

# 社区版查询管线（改查询代码前必读）

## 1. 定位

这是**查询切片（`POST /guild-remote/v1/commissions`）的实现规范**，不是线协议全文，也不替代架构文档：

| 想知道 | 看 |
|---|---|
| 字段、签名、错误体的线上形状 | `docs/protocol.md` |
| 运行时拓扑与模块依赖 | `docs/architecture.md` |
| 这一版落地了哪些决定、哪些没实现 | `docs/query-slice.md` |
| 决策背景 | `docs/decisions.md`（ADR-021 及后续） |

- 本文件只约束“改查询代码”时的分层、BOM、jsonbom、Reactor 与测试规则。
- 路径简写：`server/` = `guild-server-community/src/main/java/io/github/hanbernate/guild/server/`；
  测试侧为 `guild-server-community/src/test/java/io/github/hanbernate/guild/server/`。
- 模块只有两个：`guild-api`、`guild-server-community`（见 `settings.gradle.kts`）。

## 2. 分层与职责表

| 层 | 代表类 / 文件 | 只做 | 禁止 |
|---|---|---|---|
| `guild-api` | `GuildControlApi`、`web/request/*`、`web/response/*`、`GuildPrincipal`、`GuildIds`、错误码 | 端点注解、路径/参数、wire DTO、共享 model/auth/error | `@RestController`、控制器实现、orchestrator 契约、社区版类型 |
| Controller | `server/adapter/in/web/GuildControlController` | DTO→`CommissionQuery`；`CommissionQueryResult`→wire；信封/状态码；`subscribeOn(boundedElastic)` | 业务规则、repository、Service 调用、jsonbom、`block` |
| Orchestrator | `server/application/orchestrator/CommissionQueryOrchestrator` | 排序依赖：repository `Mono` → service → jsonbom 映射 | `block`、`flatMap`（`flatMapMany` 仅物化 commissions 例外）、查询规则、DTO |
| Service | `server/application/service/CommissionQueryService` | 普通对象进出；完整结果 + missing | `Mono`/`Flux`、IO、JDBC、jsonbom、Spring Web 类型 |
| Repository | `domain/port/out/CommissionQueryRepository` + `adapter/out/persistence/JdbcCommissionQueryRepository` | IO；`Mono` 入参/出参；BOM→SQL 列；行→领域对象 | `flatMap`、`Mono.fromCallable`、DTO、jsonbom |

依赖方向固定 `adapter → application → domain`；`guild-api` 不出现 `io.github.hanbernate.guild.server.*`。

## 3. 调用链

```mermaid
flowchart TD
  A["GuildControlApi.queryCommissions<br/>@PostMapping /commissions"] --> B["GuildControlController.queryCommissions<br/>DTO → new CommissionQuery(ids, bom)"]
  B --> C["CommissionQueryOrchestrator.query(Mono&lt;CommissionQuery&gt;, Mono&lt;GuildPrincipal&gt;)"]
  C --> D["JdbcCommissionQueryRepository.findByOriginAndCommissionIds<br/>Mono.zip(origin, ids, bom).map(read)"]
  D --> E["CommissionBomDao.commissionSelectList / CamelRowMapper<br/>select 裁剪后的列"]
  C --> F["CommissionQueryService.assemble<br/>纯逻辑：完整 CommissionView + missing"]
  C --> G["jsonBomMapper.map(selection, CommissionQueryResult.class, ...)"]
  F --> G
  G --> H["Controller.toData → CommissionsQueryResponse"]
```

关键点：`full`（repository + service 的完整结果）只被 service 和 jsonbom 消费；响应裁剪发生在 orchestrator，
controller 拿到的是**已按 BOM 裁剪过**的结果。

## 4. BOM 规则

1. **入口归一**：`CommissionQuery` 构造器执行 `bom = CommissionBomDefaults.withControlFields(bom)`。下游（orchestrator、
   repository）**不得**再判 `bom == null` 或 `bom.isEmpty()`；出现这种分支就是归一漏了。
2. **null / 空 BOM** → `CommissionBomDefaults.allFields()`（`commissions` 子树 14 个键的全集）。
3. **任意自定义 BOM**：先深拷贝（逐项 `entry.getValue().clone()`），再对 `commissions` 子树
   `putIfAbsent("commissionId" | "missing" | "code" | "error", BomOrValue.EMPTY)`。不要修改调用方传入的 `Bom`
   实例，避免同一请求内重复订阅时互相污染。
4. **`commissions` 子树缺失或不是 BOM**（`bom.get("commissions") == null || .bom() == null`）→ 退化为 `allFields()`。
   这个判断只允许在 `CommissionBomDefaults.withControlFields` 里出现。
5. **控制字段不产生 SQL 列**：`CommissionRow` 里没有 `checkedAt/missing/code/error` 的 `@BomMapping`/`@Column`，
   `AbstractBomDao.columnFor(key)` 返回 `null`，`selectList` 自然跳过。`q.commission_id`、`q.round_no`
   由 `CommissionBomDao.commissionSelectList` 无条件补上（join 与结果定位需要）。
6. **列映射只加注解**：新增可查询字段时，在 `CommissionRow` 上加 `@BomMapping("<BOM 键>")` + `@Column(name=...)`，
   再到 `CommissionBomDefaults.allFields()` 登记；不要在 `CommissionBomDao` 里写 `if ("xxx".equals(key))`。
7. **嵌套键不产生列**：`artifacts/files/access` 的 JSON 列整体读出，只有 jsonbom 裁响应字段；
   所以 `path/digest/owner` 等键在 `CommissionRow` 里没有映射是正常的，不要为它们加列。
8. **不再需要 `restoreMissing`**：missing 的 `code/error` 由 `CommissionQueryService` 在完整结果里写死，
   控制字段保证 jsonbom 不会裁掉它们；任何“映射后回填 missing”的后处理都是重复实现。

## 5. jsonbom 规则

只在 `CommissionQueryOrchestrator` 应用，固定形状：

```java
Mono<CommissionQueryResult> full = repository.findByOriginAndCommissionIds(origin, ids, selection)
        .zipWith(request, (projections, value) -> service.assemble(value, projections))
        .cache();

Mono<CommissionQueryResult> selected = Mono.from(jsonBomMapper.map(
        selection,
        CommissionQueryResult.class,
        Map.of("commissions", full.flatMapMany(result -> Flux.fromIterable(result.getCommissions())))));

return selected.switchIfEmpty(full);
```

- `selection` 必须是**传给 repository 的同一个 `Mono<Bom>`**（`.cache()`），否则 SQL 列与响应裁剪不一致。
- 映射目标是 JavaBean（`CommissionQueryResult`、`CommissionView` 有无参构造 + getter/setter），不要改成 record；
  jsonbom 靠反射实例化并只写被选中的字段。
- 空 mapper / 空输出用 `switchIfEmpty(full)` 兜底，不要写 `Mono.defer(...)` 判空，也不要 `block`。
- Service、Repository、Controller 都不 `import JsonBomMapper`。ADR-021 原文把 jsonbom 归给适配器，
  查询切片的实际落点是 orchestrator（`docs/query-slice.md` §4）；**以本文件的代码位置为准**。

## 6. Mono / Reactor 规则

- **Mono 跨层传递**：`Mono<CommissionQuery>`、`Mono<String> origin`、`Mono<List<String>> ids`、`Mono<Bom> selection`
  直接传给下游，不要拆包再 `Mono.just` 包装。
- **cache 复用**：被多次订阅的 Mono 必须 `.cache()`（`request`、`selection`、`full` 都已缓存）。
  查询结果稳定，read-side 可以缓存；调用点若要求每次读最新投影，就不要跨请求复用同一 Mono 实例。
- **Service 非 Mono**：`assemble(CommissionQuery, List<CommissionProjection>)` 返回 `CommissionQueryResult`，同步纯函数。
- **Repository 是 IO**：入参和返回都是 `Mono`，内部 `Mono.zip(...).map(...)` 执行阻塞 JDBC；
  不要新增 `Mono.fromCallable` 包一层，也不要 `flatMap`。
- **避免 `flatMap`**：同步转换用 `map`，组合用 `zipWith`/`Mono.zip`，顺序用 `then`。
  `flatMapMany` 只有一处合法：把 `CommissionQueryResult.getCommissions()` 物化成 `Flux` 交给 jsonbom。
- **入口 offload**：`GuildControlController.queryCommissions` 返回链末尾 `.subscribeOn(Schedulers.boundedElastic())`；
  新端点同样处理。不要在 handler 里 `.subscribe(...)`，不要用 `Schedulers.parallel()`。
- **application 层禁止 `block()`**：只有测试可以用 `.block()` 断言（`CommissionQueryOrchestratorTest` 即如此）。

## 7. 测试与守卫

| 测试 | 覆盖什么 | 约束 |
|---|---|---|
| `application/service/CommissionQueryServiceTest` | 完整投影、missing 的 `code=not-found`、空 id 返回空结果 | 不启动 Spring、不碰 DB、不用 Mono |
| `application/orchestrator/CommissionQueryOrchestratorTest` | 空/默认 BOM 等价全集、自定义 BOM 裁剪、missing 标记随裁剪存活 | `ReactorJsonBomMapper` + 手写 StubRepository |
| `adapter/out/persistence/CommissionBomDaoTest` | 只请求 `commissionId,summary` 时 SELECT 不含 `artifacts_json/access_mode/title`；默认 BOM 覆盖全部映射列 | 直接 `new JdbcCommissionQueryRepository(null, null)`，用 `commissionSelectList` 断言列 |
| `adapter/in/web/GuildControlControllerTest` | DTO→`CommissionQuery`、missing 项保留、错误信封 | `WebTestClient.bindToController` + 内置 `FakeOrchestrator`，不起上下文 |
| `CommissionQueryIntegrationTest` | 签名+origin 隔离+missing、jsonbom 字段裁剪、嵌套 access/attachments、篡改签名 401、过期时间戳 401 | `@SpringBootTest(RANDOM_PORT)` + H2 + 真实 Ed25519 签名 |
| `architecture/ReactorGuidelinesGuardTest` | 声明式守卫（见下） | 只读源码文件做结构断言 |

`ReactorGuidelinesGuardTest` 的断言口径（改类名/包名会同时打断它们）：

- service：不含 `.flatMap(`、`.block(`、`JdbcTemplate`、`JsonBomMapper`、`Mono<`；
- port：含 `Mono<String> originNodeId`、`Mono<List<String>> commissionIds`、`Mono<Bom> bom`、`Mono<List<CommissionProjection>>`；
- JDBC repository：不含 `.flatMap(`，含 `.map(`；
- orchestrator：不含 `.block(`，含 `jsonBomMapper.map`，不含 `.flatMap(`（`flatMapMany` 不匹配该字面量）。

新增字段必须同时补：`CommissionRow` 映射、`CommissionBomDefaults.allFields()`、`CommissionBomDaoTest` 的列断言；
只改映射不改测试，列裁剪就失去保护。

**不要写文档断言测试**：守卫只断源码结构，不断 `docs/`、`README`、本 SKILL 的文本；改文档不需要新测试。

## 8. 反模式表

| ❌ 反模式 | ✅ 正确做法 |
|---|---|
| Controller 把 wire DTO 传进 orchestrator | 先构造 `CommissionQuery`/Command，只传 `Mono<Query>` + `Mono<GuildPrincipal>` |
| Service 方法收/返 `Mono` | Service 收普通对象，返回 `CommissionQueryResult`；Mono 只到 orchestrator 边界 |
| Repository 入参是裸值（`String origin`、`List<String>`） | 入参保持 `Mono<String>`、`Mono<List<String>>`、`Mono<Bom>`，内部 `Mono.zip(...).map(...)` |
| Controller 里调 `jsonBomMapper.map` | 裁剪只在 `CommissionQueryOrchestrator`，controller 只做 wire 映射 |
| SQL `select *` 或读全列再裁字段 | `CommissionBomDao.commissionSelectList` 只拼 BOM 命中的列，`CamelRowMapper` 只映射实际返回列 |
| 用 `restoreMissing` 回填控制字段 | 在 `CommissionBomDefaults.withControlFields` 里 `putIfAbsent`，一次归一 |
| orchestrator 用 `block()` 或 `flatMap` 做同步转换 | `map`/`zipWith`/`Mono.from(mapper.map(...))`，空结果 `switchIfEmpty(full)` |
| Controller 在 handler 内 `.subscribe(...)` | 返回 `Mono`，入口 `.subscribeOn(Schedulers.boundedElastic())` |
| 为测试替身返回 `null` 而在生产代码加 `Mono.defer` 判空 | 测试基座统一返回 `Mono.empty()`，生产代码不迁就坏替身 |

## 9. 新增查询端点的步骤

1. **API 契约**：在 `guild-api` 的 `GuildControlApi` 加注解方法，新建 `web/request|response` DTO；
   入参校验放 DTO setter（参考 `CommissionsQueryRequest.setCommissionIds`：用 `GuildProtocol.MAX_BATCH_STATUS`
   限 200 条并逐项 `GuildIds::requireCommissionId`）。
2. **Controller 映射**：社区版 `GuildControlController` 实现方法，DTO→`CommissionQuery`（或新 Query 对象）、
   结果→wire、信封/状态码；返回链末尾 `subscribeOn(boundedElastic)`；不写业务。
3. **Orchestrator 排序**：先画调用链，再新建/扩展 orchestrator；顺序固定
   `repository(Mono) → service(纯对象) → jsonbom`；复用 `Mono<Query>` 并 `.cache()`；不引入 `.flatMap(`。
4. **Service 纯逻辑**：普通对象进出，产出完整结果（含 missing）；无 IO、无 Mono、无 jsonbom。
5. **Repository + BOM/SQL**：端口放 `domain/port/out`，实现放 `adapter/out/persistence`；
   BOM 键 → 列，`Mono.zip(...).map(...)`，SQL 显式列清单。
6. **实体映射**：`@BomMapping` + `@Column`（见 `CommissionRow`）；嵌套键不要加列；同步更新
   `CommissionBomDefaults.allFields()`。
7. **测试**：Service 纯测、Orchestrator 裁剪测、BOM 列裁剪测、Controller 映射测、端到端集成测；
   最后跑守卫。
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
