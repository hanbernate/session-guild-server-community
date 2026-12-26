---
name: post-change-self-check
description: 社区版改动后自检：分层、API 边界、Reactor、BOM、CQRS、测试与文档规则
---

# 改动后自检（guild-server-community）

## 规则

每次改动（新增、编辑、删除，含测试与配置）都必须对**所有改动文件**逐一对照本目录的 skill 检查，不能只检查“核心文件”。

判定顺序：**当前代码与 `schema.sql` ＞ ADR-021 ＞ `docs/query-slice.md` ＞ skill 文本**。skill 与代码冲突时按代码执行，并在同一次提交里回写 skill/文档，不允许两边长期不一致。

## 自检流程

### 1. 列出改动文件

```bash
git status --short
git diff --name-only
git diff --stat
```

新增、修改、删除分开列；删除文件也要检查引用残留（用 `grep` 搜类名/路径/常量）。自检对象是“本次 diff 触及的全部文件”，不是“我改过的那几个”。

需要把改动清单交给用户 review 时，逐项使用**可点击的仓库文件引用（绝对路径链接）**，并在旁边标
`M/A/D`；**不得把文件清单放进 fenced code block 或缩进代码块**。删除文件单独展示 `git diff` 的删除内容；
自检命令输出可以在代码块里，但发给用户的 review 清单必须能直接点开。

### 2. 按改动范围加载 skill

| 改动范围 | 必加载 |
|---|---|
| 任何 Mono/Flux、编排、缓存、offload | `reactor-guidelines` |
| 查询端点、投影读取、BOM/jsonbom、Controller 查询分支 | `guild-query-pipeline` |
| `guild-api`、OpenAPI、wire DTO、插件调用面 | `guild-api-contract` |
| 命令侧、事件表、投影更新、downlink、快照、幂等 | `guild-cqrs-eventsourcing` |
| schema、数据目录、Docker/Compose、控制台暴露、备份 | `guild-schema-ops` |

一个改动可能命中多行，全部加载；未命中的不加载，避免用无关规则制造噪音。

### 3. 逐文件检查

#### 3.1 `guild-api` 边界

- [ ] 只含插件交互面：`GuildControlApi`（路径/方法/参数/Swagger）、`web/request`、`web/response`、共享 model、auth/error、OpenAPI。
- [ ] 无 `@RestController`；控制器在各 edition 的 `adapter/in/web`，社区版是 `GuildControlController`。
- [ ] 无 orchestrator/命令/查询/结果对象（这些在社区版 `application/orchestrator`），无仓储。
- [ ] 不 import 社区版类型（`io.github.hanbernate.guild.server.*`）、JDBC、`JsonBomMapper`、`CommissionQueryService`；
      可以声明 `Bom`/`@BomMapping` wire 类型（查询请求/响应的契约）。
- [ ] 不新增聚合 `GuildOrchestrator`；Node / CommissionCommand / CommissionQuery / Workspace / Blob / Event 六个细粒度契约足够。
- [ ] HTTP 请求体/路径/Query/Header 字段用 JSR303 注解和 `@Valid`/参数级约束；不在 setter、wire DTO
      构造器或控制器里写重复的手写字段校验。`ValidationUtils.require*` 只保留在内部领域对象和解析器
      的不变量中（Bean Validation 不自动作用于直接构造）。
- [ ] response/result DTO 不带 JSR 校验注解、不做结果校验；请求和响应共享形状时拆成 request/response
      两个类型，由 request 类型承载 JSR303。

反例：

```java
// ❌ guild-api 里出现控制器
@RestController
public class GuildControlController implements GuildControlApi { ... }

// ❌ guild-api 里出现应用层契约
public interface GuildCommissionQueryOrchestrator { ... }
```

#### 3.2 Controller（`GuildControlController`）

- [ ] 只做 wire DTO ↔ 查询/命令映射、信封包装、状态码（201/200/400/401/403/409/410）、SSE 帧、下载头、错误映射。
- [ ] 查询入口 `queryCommissions(...)` 有 `subscribeOn(Schedulers.boundedElastic())`；不要额外加 `publishOn` 装饰。
- [ ] 查询结果用 `JsonBomMapper` + 请求/归一后的 BOM 映射到 wire `Data`（`AvailableNodesResponse.Data` / `CommissionsQueryResponse.Data`）；不要手写字段模板转换。
- [ ] 不写业务判断（missing 判定、ACL、排序、默认值）；这些在 service/orchestrator；missing 结果到 HTTP 404 的转换属于适配器。
- [ ] 生产代码不直接抛 `IllegalArgumentException`/`IllegalStateException` 等 JDK 异常；统一抛 `GuildException`，底层异常作为 `cause`。
- [ ] 不直接用 `CommissionQueryRepository`、`JdbcTemplate`；不 `block()`。
- [ ] 不把 `web` DTO 传进 orchestrator，只传 `Mono<CommissionQuery>` / `Mono<Command>` 与 `Mono<GuildPrincipal>`。

反例：

```java
// ❌ 控制器里查库并裁剪字段
public Mono<CommissionsQueryResponse> queryCommissions(...) {
    return repository.findByOriginAndCommissionIds(...)
            .map(rows -> jsonBomMapper.map(...));
}
```

#### 3.3 Orchestrator

- [ ] 只排序依赖：`repository (Mono)` → `service.assemble`；不写查询规则、ACL、排序语义。
- [ ] 入参是 `Mono<Query>` / `Mono<Command>` + `Mono<GuildPrincipal>`，返回 `Mono<Result>`；不出现 `web` DTO、`HttpResponse`、`ServerSentEvent`。
- [ ] **无 `block()`、无 `flatMap`、无 `jsonBomMapper.map`**；接口 BOM 经 `BomAdapter.transformBom` 转成上游 BOM，响应映射在 controller。
- [ ] 没有聚合 orchestrator；不要实现横跨六个能力的接口。

反例：

```java
// ❌ 编排层同步取值
CommissionQueryResult full = repository.findByOriginAndCommissionIds(...).block();

// ❌ 可避免的 flatMap（zipWith 即可）
return query.flatMap(q -> repository.findByOriginAndCommissionIds(...)
        .map(rows -> service.assemble(q, rows)));
```

正例（当前实现）：

```java
Mono<CommissionQuery> request = query.cache();
Mono<Bom> upstreamBom = request.map(CommissionQuery::bom)
        .map(bom -> bomAdapter.transformBom(bom, CommissionQueryResult.class))
        .cache();
Mono<CommissionQueryResult> full = repository.findByOriginAndCommissionIds(origin, ids, upstreamBom)
        .zipWith(request, (projections, value) -> service.assemble(value, projections))
        .cache();
return full;
```

#### 3.4 Service 与 Repository

- [ ] `CommissionQueryService` 只收普通对象、返回普通对象，**不出现 `Mono`/`Flux`**。
- [ ] Service 不 import `JdbcTemplate`、JPA、`JsonBomMapper`、`WebClient`、repository/orchestrator；IO 与响应裁剪不在这里。当前 Service 不读取 BOM；若将来需要按 BOM 跳过计算，按上游模块接收子 BOM。
- [ ] **所有 repository port 的入参与返回值都是 `Mono`**（含写方法）：`CommissionQueryRepository`、`NodeRepository`、`WorkspaceRepository` 一律 Mono 进 Mono 出（`Mono<String>`、`Mono<List<String>>`、`Mono<Bom>` → `Mono<List<CommissionProjection>>`；`insert`/`updateProfile`/`replacePublicKey`/`updateFlags`/`applySnapshot`/`findByNodeIds` 同规）。实现不得 hop 调度器。反例：`NodeRecord insert(NewNode node, Instant now)`、`Map<String, List<NodeWorkspace>> findByNodeIds(Collection<String>)`。
- [ ] **节点/工作区写幂等、无跨写事务**：失败由调用方以同一输入重试收敛；workspace 快照用 `applySnapshot` **diff 落库**（增/改/删差异集，未变行不动、`reported_at` 保留旧值，比较精度对齐存储），差异计算在 `WorkspaceSnapshotService` 纯方法并有单测；禁止全删全插、禁止为这两个表的写套事务。同步 `NodeRegistry` 加载须离线程（预热/boundedElastic）或包内直读，禁事件循环阻塞。
- [ ] `JdbcCommissionQueryRepository` 用 `Mono.zip(...).map(...)` 直接执行 JDBC；**无 `flatMap`、`fromCallable`、`block`**。
- [ ] 查询仓储只读投影，不依赖事件表/命令侧。
- [ ] **只有一个实现的抽象层不单独建类**：抽象 DAO/中间类若只有一个子类（如 `NodeBomDao` ← `JdbcNodeRepository`），把成员并入子类、直挂通用骨架（`AbstractBomDao<T>`）；抽象父类只在有多个实现时保留。反例：`abstract class NodeBomDao extends AbstractBomDao<NodeRow>` 只被 `JdbcNodeRepository` 继承。
- [ ] **删除按主键定位，禁止条件删除**：生产持久层的 `DELETE` 必须以完整主键/唯一 id 定位——`where id = :id`、`where id in (...)`，复合主键须给全键（如 `where node_id = :nodeId and remote_id = :workspaceId`）；**禁止按业务条件删除**（`where node_id = :nodeId` 级联清空、`where status = ...`、`where created_at < ...` 等），防止误删面随条件扩大。快照替换用逐 id 差异删除（见 3.5 的 `applySnapshot`），不用整段条件清空。反例：`delete from guild_workspace where node_id = ?`。（测试清库/夹具 SQL 不受限。）

反例：

```java
// ❌ 仓储同步出入参
List<CommissionProjection> findByOriginAndCommissionIds(String origin, List<String> ids);

// ❌ JDBC 仓储包 flatMap
return Mono.zip(a, b, c).flatMap(t -> Mono.fromCallable(() -> read(...)));
```

#### 3.5 BOM 与 SQL 列裁剪

- [ ] null/空 BOM 在 `CommissionQuery` 构造期归一为 `CommissionBomDefaults.allFields()`；下游不再判空。这是本仓库协议，JsonBom 没有 all-fields 语法。
- [ ] **空 BOM 短路**：BOM 驱动的 repository 读收到空/缺子树 BOM = 客户端无此需求，直接返回空结果、不发 SQL（如未选中 `nodes.workspaces` 就不读 workspace 表）。不要与上一条的构造期归一混淆：repo 层的“空 BOM”指子树未被选中。
- [ ] 任意 BOM 在 clone 后**强制**并入 `commissionId/missing/code/error`（`put`，不是 `putIfAbsent`）；`commissions` 子树缺失时回退全字段。
- [ ] BOM 下推 SQL：`CommissionBomDao.commissionSelectList` 只拼请求列；`CamelRowMapper` 只映射实际返回列，未请求字段保持 null。
- [ ] **BOM↔列映射单源**：以实体字段上的 `@BomMapping` + `@Column` 为准，由 `AbstractBomDao` 反射推导；**不手写** `EXPRESSIONS` 映射表、`RECORD_COLUMNS` 列串或复写 `selectList` 循环。derived/computed 字段（如 `available`、`reported`）**不进 SQL**，由 service 按读模型计算；`@Column` 写物理列名，不用 `as` 别名绕开注解。
- [ ] Service 层的业务决策完整而**不重复**请求 DTO 的字段约束（wire 层 `@UniqueWorkspaceIds` 等已承担的不要在 service 再查一遍）；决策分支（补登/冲突/状态推导）放在 service 纯方法，orchestrator 只排序（见 reactor-guidelines）。
- [ ] **没有 `restoreMissing`** 或等价的“映射后回填”步骤；控制字段已在 BOM 里。
- [ ] 响应字段裁剪在 Controller 用 `JsonBomMapper` 映射到 wire `Data`；Service/Repository 不做响应映射，Repository 可接收 `Bom` 做 SQL 剪枝。
- [ ] Orchestrator 不拿接口 BOM 直接下推；先用 `BomAdapter.transformBom(interfaceBom, 上游类型)` 得到上游 BOM。
- [ ] 大字段树 BOM 用 JSON 文本块 + `BomJson` 反序列化；不写大量 `new Bom()`/`put`；小范围控制字段才写代码。
- [ ] jsonbom 支持复杂嵌套；不要为了映射方便压平接口。上游类型（`CommissionQueryResult`/`CommissionView`）要有自己的 `@BomMapping` 供 `transformBom` 使用。
- [ ] BOM 语法没有 `[]`：标量列表用叶子 `""`，对象列表用嵌套 BOM 对象；返回结构可以是数组/集合/Flux。使用 jsonbom 0.1.x 稳定版和自带 `Jackson3Deserializer`，不要自定义数组适配器。
- [ ] 日期/时间 BOM 叶子值是 Java `DateTimeFormatter` pattern，由 `DateTimeValueHandler` 按 UTC/`Locale.ROOT` 格式化；空值用 `ISO_INSTANT`，支持 `epochMillis`/`epochSeconds`。入参时间字段使用 Unix epoch 毫秒；非 BOM 出向时间统一 ISO。
- [ ] 记录归一前的客户端原始 BOM（字段树 + 规格）用于字段使用/共现分析；日志脱敏，不记完整请求体/委托正文。
- [ ] BOM 键是响应字段名；`@BomMapping.value` 是源模型路径（`CommissionRow` 把 `@BomMapping` 当 BOM 键只是 DAO 本地约定）。

反例：

```java
// ❌ jsonbom 之后再补 missing
result.getCommissions().forEach(q -> {
    if (q.getMissing() == null) q.setMissing(false);
});
```

#### 3.6 命令侧（改动涉及命令/事件时才查）

- [ ] 事件追加 + 投影更新 + downlink 状态在**同一事务**；不允许先提交投影再异步补事件。
- [ ] `command_id` 唯一约束 + 重复命令幂等；重放不产生第二条事件/第二次投影。
- [ ] `guild_commission.status` 只用 `IN_PROGRESS/COMPLETED/DECLINED`；**没有 `DISPATCHED`**。
- [ ] 不使用 outbox 表；下行状态用 `guild_commission_event.downlink_*`。
- [ ] 若本切片未实现命令侧，不要为“补全”新增半成品链路。

#### 3.7 测试

- [ ] Service 类有同包 `*ServiceTest`，纯 JUnit（无 Spring/DB/Mono/HTTP）。
- [ ] **测试数据同源**：测试 helper 生成的随机数据（密钥对、token 等）与断言基准必须是同一实例；禁止 helper 内部另生成一份随机值、断言却比对另一份（会产生必失败且失败值随机的断言）。反例：`record()` 里 `ed25519().getPublic()` 存库，断言却比对另一个 `KeyPair pair` 的编码。
- [ ] Orchestrator 用 stub repository + 真实 service/`BomAdapter` 测排序与接口 BOM → 上游 BOM；Controller 用真实 `JsonBomMapper` 测响应映射；**禁止 mock Service/JsonBomMapper**。
- [ ] 请求 BOM 用与生产相同的 Jackson 反序列化器从 JSON 读取（手写 `Bom` 只用于直接测 BOM 变换）；默认 BOM 要断言新 `@BomMapping` 字段实际返回。
- [ ] 仓储/BOM 裁剪用 `CommissionBomDaoTest`；wire 映射/信封用 `GuildControlControllerTest` / `GuildControlContractTest`。
- [ ] 改了类名/包名/拆分文件后，同步更新 `ReactorGuidelinesGuardTest` 的路径字符串；守卫读不到文件会失败，但**不要**改成 `Files.exists` 软跳过。
- [ ] 新增守卫必须能在违规代码上失败（先写反例验证），不能只看“当前绿”。
- [ ] 不新增 `*DocTest` 或以文档内容为断言主体的测试（见第 4 节）。

#### 3.8 schema / 部署（涉及 schema/数据目录/Docker/控制台时才查）

- [ ] DDL 只写 `schema.sql`，建表/索引带 `IF NOT EXISTS`；已有库新增列必须用
  `ALTER TABLE ... ADD COLUMN IF NOT EXISTS`，不能只改 `CREATE TABLE`。
- [ ] 未引入 Flyway/迁移历史、`guild_nonce`、`guild_delivery`；事件表无 TTL，
  downlink 列是唯一可更新列组。
- [ ] 数据目录由 `guild.data-dir`/`DataDirectoryInitializer` 创建，H2 文件单实例。
- [ ] 控制台无应用层鉴权时，默认 loopback/local-only，公网必须反代认证；不要把
  `X-Guild-Console`/同源检查说成认证。

#### 3.9 文档与构建

- [ ] 改了行为就同步 `docs/query-slice.md`、[决策导航](../docs/decisions.md)（现行结论见 ADR-021）与对应 skill；新增或改变 ADR 状态时，只改导航表和对应 `docs/adr/*.md` 的状态头，不改写历史 ADR 正文。
- [ ] 文档改动**不挂到 `test`/`build`**：不把 `docs/**/*.md` 声明成 Gradle `test` 的 `inputs.files`，也不让 `check/build/package*` 依赖文档校验。
- [ ] 需要文档校验时写独立脚本（见下）；脚本本身可有行为测试，但不接入构建。

### 4. 文档一致性不靠单元测试保证

**规则**：文档一致性**不通过单元测试保证**；确实需要验证时**单独写脚本**按需运行，**不接入 Gradle 打包/构建流程**。

1. **禁止新增「文档断言」单元测试**：不得写以文档内容为断言主体的测试（读 `.md` 后断言章节号递增、`§N` 引用可解析、措辞/容量数字与代码一致、文档承诺了某路径）。典型形态：`*DocTest`、`QuerySliceDocTest`、`AdrReferenceTest`。原因：断言绑死在散文上，改一句话就红、容易为了过测试去改文档；文档文件不进 `test` 输入时还会变成**假绿**。
2. **禁止把文档接进构建**：不得把 `docs/**/*.md` 声明为 `tasks.named("test") { inputs.files(...) }` 的输入，也不得让 `check`、`build`、`package*` 任务依赖任何文档一致性校验。
3. **要验就单独写脚本**：放仓库内可追踪位置（如 `tools/check-doc-refs.py`），**不要放 `.script/`**——本仓库 `.gitignore` 已忽略 `.script/`，干净检出里不存在（QuantTrade 的 `.script/check-plan-refs.py` 就是这么消失的）。脚本按需运行，把结果附在提交说明或评审里，不阻塞构建。
4. **例外：断言主体是代码/产物行为的守卫照旧写单测**，哪怕文案里提到文档。判断口径一句话：**断言失败时该改的是代码还是文档**——要改文档的，不归单元测试管；要改代码/脚本/SQL 的，仍必须有测试。
   - 属于例外（应保留/可按需补）：`schema.sql` 幂等、`guild_commission.status` 的 CHECK 只允许三值、签名时间窗、`command_id` 唯一、BOM 裁剪列。
   - 属于禁止（不要写）：上线计划章节号/引用自洽、文档措辞与常量口径一致、文档里承诺的路径/变量必须出现。
5. **本仓库现状**：目前没有 `*DocTest`（`git grep -n "DocTest"` 应为空），规则仍然生效；不要照抄 QuantTrade 的 `PlanDocReferencesTest` 一类先例。

### 5. 报告违例

发现违例逐条列出，格式固定：**文件:行 → 违反规则 → 修复建议**。下面是格式示例（假设的违规，不是当前代码）：

| 文件:行 | 违反规则 | 修复建议 |
|---|---|---|
| `guild-server-community/src/main/java/io/github/hanbernate/guild/server/adapter/in/web/GuildControlController.java:158` | Controller 构造查询时补默认 BOM；业务默认值应在 `CommissionQuery`/`CommissionBomDefaults` | 删除该判断，交由 `CommissionQuery` 构造器归一 |
| `guild-server-community/src/main/java/io/github/hanbernate/guild/server/application/orchestrator/CommissionQueryOrchestrator.java:55` | 编排层调用 `block()` 同步取值 | 改为 `Mono.zip`/`zipWith` 组合，禁止同步取值 |

不写“大致符合”“建议关注”这类无法执行的结论；没有违例就明确写“未发现违例”，并列出检查过的文件。

### 6. 修复后复检

1. 重新执行第 1 步，确认改动文件集合没有意外扩大；
2. 对**所有**改动文件重跑第 3 节，不只重跑报错点；
3. 跑相关测试（如 `./gradlew :guild-server-community:test`），守卫测试必须绿；
4. 在最终回复里给“复检结果”：修复项 + 仍存在的风险（没有就写无）。

## 快速清单（提交前）

- [ ] `guild-api` 无控制器/无 orchestrator 契约/无实现依赖；允许 `Bom`/`@BomMapping` wire 类型
- [ ] Controller 做 DTO↔Query/Command、BOM→wire `Data` 映射、信封和查询入口 offload
- [ ] Orchestrator 排序 repository → service，并用 `BomAdapter.transformBom` 把接口 BOM 转成上游 BOM；无 `block`/`flatMap`/`jsonBomMapper.map`；Controller 用 `JsonBomMapper` 映射 wire `Data`
- [ ] Service 普通对象、无 `JsonBomMapper`、业务决策在此且不重复 DTO 约束；Repository Mono 入参/出参、无 `flatMap`、可接收 `Bom`、空子树 BOM 短路；DELETE 仅按完整主键/唯一 id，禁条件删除
- [ ] BOM 归一/强制控制字段/接口→上游转换/SQL 裁剪/注解单源映射/无 `restoreMissing`；大 BOM 用 JSON 文本块；记录归一前原始 BOM；BOM 键≠`@BomMapping` 路径
- [ ] 命令侧（如涉及）同事务、幂等、无 `DISPATCHED`
- [ ] Service 有纯测试（helper 与断言同源随机数据）；Orchestrator 测试不 mock Service/JsonBomMapper；守卫测试覆盖新类
- [ ] 文档改动不进 `test`/`build`；没写 `*DocTest`
