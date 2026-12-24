---
name: reactor-guidelines
description: guild-server-community 的 Reactor 编码规范：Mono/Flux cache 判断、避免 flatMap、Mono 跨层传递、jsonbom 响应式映射、测试替身与守卫测试
---

# Reactor 响应式编程规范（社区版）

适用范围：`guild-server-community` 的查询/命令链路，当前以 `CommissionQuery*` 切片为准。分层与边界见 `docs/query-slice.md` 和 ADR-021；本文件只讲可执行的 Reactor 编码规则，不是架构全文。

## 0. 四层信号约定

| 层 | 入参 | 返回 | IO | jsonbom |
|---|---|---|---|---|
| Controller `GuildControlController` | wire DTO、`GuildPrincipal` | wire response / `ServerSentEvent` / `ResponseEntity` | 否；查询入口 offload | 否 |
| Orchestrator `CommissionQueryOrchestrator` | `Mono<CommissionQuery>`、`Mono<GuildPrincipal>` | `Mono<CommissionQueryResult>` | 否 | 是，`Mono.from(mapper.map(...))` |
| Service `CommissionQueryService` | 普通对象（`CommissionQuery`、`List<CommissionProjection>`） | 普通对象（`CommissionQueryResult`） | 否 | 否 |
| Repository `JdbcCommissionQueryRepository` | `Mono<String>`、`Mono<List<String>>`、`Mono<Bom>` | `Mono<List<CommissionProjection>>` | 是（JDBC） | 否 |

一句话：**越靠近 IO 越用 Mono，越靠近纯逻辑越用普通对象；编排层只做组合，不做同步取值。**

## 1. Mono/Flux 返回值要不要 cache

### 规则
`.cache()` 的判断标准是“同一实例被多次订阅时，重复执行是否需要”，不是按读写一刀切：

- **不需要重复执行**（写操作、结果稳定的查询）→ 同一实例被多处使用时加 `.cache()`；
- **需要重复执行**（每次订阅都要读最新状态的快照查询）→ 不加；
- 拿不准时按“不需要重复执行”处理并加 cache；
- `cache()` 按 **Mono/Flux 实例**生效：每次新建的实例不会跨调用复用缓存。

### 社区版落点
`JdbcCommissionQueryRepository.findByOriginAndCommissionIds` 返回的 Mono **没有** `.cache()`：每次调用都新建 `Mono.zip(...).map(...)`，订阅一次查一次库。因此：

- 编排层对会被多处订阅的信号显式 cache；
- 不要把 cache 当“全局查询缓存”——它只活在这条请求的实例里，不能替代数据库索引或事务可见性。

正例（`CommissionQueryOrchestrator`）：

```java
Mono<CommissionQuery> request = query.cache();                        // ids + bom + zipWith 共用
Mono<Bom> selection = request.map(CommissionQuery::bom).cache();       // repository + jsonbom 共用
Mono<CommissionQueryResult> full = repository.findByOriginAndCommissionIds(origin, ids, selection)
        .zipWith(request, (projections, value) -> service.assemble(value, projections))
        .cache();                                                 // jsonbom models 的共享源，固定结果
```

反例：

```java
// ❌ selection 同时给 repository 和 jsonbom，却不 cache
Mono<Bom> selection = request.map(CommissionQuery::bom);
Mono<CommissionQueryResult> full = repository.findByOriginAndCommissionIds(origin, ids, selection);
return Mono.from(jsonBomMapper.map(selection, CommissionQueryResult.class,
        Map.of("commissions", full.flatMapMany(result -> Flux.fromIterable(result.getCommissions())))));
```

注意：`selection` 同时喂给 repository 和 jsonbom，必须 cache；`request` 的 `commissionIds` 与 `bom` 是两条派生链，也依赖 `request.cache()`。

## 2. 避免 flatMap：map / zipWith / then

### 规则
不要在 `Mono` 上直接调用 `.flatMap(fn)`。

| 场景 | ❌ 不推荐 | ✅ 推荐 |
|---|---|---|
| 同步转换 | `.flatMap(v -> Mono.just(service.assemble(v, rows)))` | `.map(v -> service.assemble(v, rows))` |
| 组合两个信号 | `.flatMap(q -> repository.find(...).map(rows -> service.assemble(q, rows)))` | `.zipWith(request, (rows, q) -> service.assemble(q, rows))` |
| 后续操作不依赖前值 | `.flatMap(v -> otherMono)` | `.then(otherMono)` |
| 前值无用 | `.flatMap(v -> mono)` | `.then(mono)` |
| Mono → Flux（模型 list） | — | `.flatMapMany(...)`（本切片允许的写法，**不是 jsonbom 强制要求**） |

### 例外边界
- `flatMapMany` 在本切片用于把 `CommissionQueryResult.getCommissions()` 物化成 `Flux<CommissionView>` 交给 jsonbom；`Mono<List<T>>` 也可供集合字段。出现在别的场景先问“能不能用 `map`/`zipWith`”。
- 不要用 `Flux.flatMap` 处理结果列表；本切片的列表是同步 `List`，直接 `Flux.fromIterable`。
- 不要用 `switchIfEmpty(full)` 兜底；mapper 对非空 BOM 总会发出目标实例，返回全量会破坏按需语义。

## 3. Mono 参数跨层传递

### Repository：进出都是 Mono

```java
public interface CommissionQueryRepository {

    Mono<List<CommissionProjection>> findByOriginAndCommissionIds(
            Mono<String> originNodeId,
            Mono<List<String>> commissionIds,
            Mono<Bom> bom);
}
```

实现里直接 `Mono.zip(originNodeId, commissionIds, bom).map(values -> read(...))`，`read(...)` 内部是阻塞 JDBC；**不包 `fromCallable`，不 `flatMap`，不 `block`**。阻塞发生在订阅线程上，线程由入口的 `subscribeOn(boundedElastic)` 保证。

### Service：普通对象，不进 Mono

```java
public CommissionQueryResult assemble(CommissionQuery query, List<CommissionProjection> projections) { ... }
```

不要在 service 里接受/返回 `Mono`，也不要把同步循环包成 `Flux` 来“显得响应式”。

### Orchestrator：Mono 进、Mono 出

```java
public Mono<CommissionQueryResult> query(Mono<CommissionQuery> query, Mono<GuildPrincipal> caller) { ... }
```

不要拆包再包装：

```java
// ❌ 拆出 nodeId/ids/bom 再用 Mono.just 包回去
caller.flatMap(c -> query.flatMap(q ->
        repository.findByOriginAndCommissionIds(
                Mono.just(c.nodeId()),
                Mono.just(q.commissionIds()),
                Mono.just(q.bom()))));

// ✅ 信号直接下传
Mono<String> origin = caller.map(GuildPrincipal::nodeId);
Mono<List<String>> ids = request.map(CommissionQuery::commissionIds);
Mono<Bom> selection = request.map(CommissionQuery::bom).cache();
```

## 4. jsonbom 在编排层的响应式用法

### 规则
jsonbom 是映射工具，不是业务规则；放在 orchestrator，用 `Mono.from(...)` 适配，**禁止 `block()`**。

正例（当前实现）：

```java
Mono<CommissionQueryResult> selected = Mono.from(jsonBomMapper.map(
        selection,
        CommissionQueryResult.class,
        Map.of("commissions", full.flatMapMany(result -> Flux.fromIterable(result.getCommissions())))));
return selected;
```

- `jsonBomMapper.map(...)` 返回 `Publisher<CommissionQueryResult>`，用 `Mono.from(...)` 归一成 Mono；
- 模型列表走 `flatMapMany`，这是本切片当前写法；`Mono<List<T>>` 也可供集合字段；
- 不给 Controller 传 `Bom`，不在 Controller 调 `JsonBomMapper`；
- 不在映射后回填 `missing`：控制字段已由 `CommissionQuery`/`CommissionBomDefaults` 并入 BOM。

当前查询切片是扁平结构，`selection` 可以同时给 repository 和 `map`。若新增嵌套 `@BomMapping` 路径/派生字段，
按 `guild-query-pipeline` §5 拆成 `requestBom`（给 `map`）和 `upstreamBom`（`transformBom` 后给 repository/上游子
BOM），两者都 cache；`map` 不能拿转换后的 BOM。BOM 日志记录归一前的原始 BOM，不能用归一后的结果做字段统计。

反例：

```java
// ❌ 编排层同步等结果
CommissionQueryResult mapped = jsonBomMapper
        .map(selection, CommissionQueryResult.class, models).block();

// ❌ 映射后补 missing：说明控制字段没并入 BOM
mapped.getCommissions().forEach(q -> q.setMissing(q.getCode() != null));
```

## 5. BOM 归一、控制字段与 SQL 裁剪

改 BOM 相关代码必须同时满足：

1. **空归一**：`CommissionQuery` 构造器把 `null`/`{}` 换成 `CommissionBomDefaults.allFields()`，下游（repository/orchestrator）不再判空。这是本仓库协议；JsonBom 没有 all-fields 语法，嵌套 `{"commissions":{}}` 不会回退。
2. **控制字段**：任意自定义 BOM 在 clone 后**强制**写入 `commissionId/missing/code/error`（不是 `putIfAbsent`，客户端不能覆盖）；`commissions` 子树缺失或非 BOM 时回退全字段（`CommissionBomDefaults.withControlFields`）。
3. **SQL 裁剪**：`CommissionBomDao.commissionSelectList` 按 BOM 键拼列，未请求列不读；`commission_id`/`round_no` 始终带上供 join 与结果定位。
4. **行映射**：`CamelRowMapper` 按 `ResultSet` 元数据只写实际返回列，未请求字段保持 null，不能报“column not found”。
5. **无 `restoreMissing`**：不存在映射后回填步骤；新增“回填”就是违反本规则。
6. 不在 Controller/Service 做字段裁剪；Repository 可用 `Bom`/`@BomMapping` 做 SQL 剪枝，但不做 `JsonBomMapper` 响应映射。
7. **原始 BOM 日志**：记录归一前的客户端 BOM（字段树 + 规格），用于字段使用/共现分析；不能拿归一后的 `allFields()` 统计，日志按 `guild-schema-ops` 脱敏。
8. **BOM 键**：BOM 键是响应字段名；`@BomMapping.value` 是源模型路径（`CommissionRow` 里把它当 BOM 键只是 DAO 本地约定）。

反例：

```java
// ❌ 下游再判空 BOM，等于把归一逻辑复制一遍
if (bom == null || bom.isEmpty()) {
    bom = CommissionBomDefaults.allFields();
}
```

## 6. 调度器与入口 offload

- 查询入口（`GuildControlController.queryCommissions`）必须 `subscribeOn(Schedulers.boundedElastic())`；`subscribeOn` 只对真正被订阅的 Mono 生效。
- 统一 `Schedulers.boundedElastic()`，不使用 `Schedulers.parallel()`。
- 纯 CPU 操作直接内联，不包 `Mono.fromCallable().subscribeOn(...)`。
- 本切片没有服务端出站 `WebClient` 调用（Guild Server 通过插件 SSE 下发），不要为不存在的网络边界加 `publishOn`；将来新增出站调用时再按网络边界规则补。

## 7. 测试替身与 reactor 默认值

### 规则
Mockito 对返回 `Mono`/`Flux` 的方法，未 stub 时必须返回 `Mono.empty()`/`Flux.empty()`（统一 Answer 或测试基类），**不得返回 `null`**；生产代码**不得**为测试替身的 `null` 写 `Mono.defer`/判空绕路。

### 原因
未 stub 的 Mono 返回值默认是 `null`，订阅即 NPE。若生产代码为此加防御，会把“测试替身缺陷”固化进生产逻辑（例如为绕开 null 把单查询拆成多查询 union），并掩盖真实的可选数据语义。

### 推荐

```java
Answer<Object> reactorDefaults = invocation -> {
    Class<?> type = invocation.getMethod().getReturnType();
    if (Mono.class.isAssignableFrom(type)) return Mono.empty();
    if (Flux.class.isAssignableFrom(type)) return Flux.empty();
    return RETURNS_DEFAULTS.answer(invocation);
};
```

注意：`CommissionQueryOrchestratorTest` 里的 `.block()` 只用于**测试断言**；守卫测试扫的是 `src/main/java`，生产代码仍然禁止 `block`。

Orchestrator 测试可以 stub Repository/其他 Orchestrator，但**不要 mock `Service` 和 `JsonBomMapper`**；
`jsonBomMapper` 直接用真实实例，映射字段用真实映射断言。Service 测试保持纯 JUnit，不引入 Mono/Spring/DB。

## 8. 测试与文档规则

- 守卫测试 `ReactorGuidelinesGuardTest`（`guild-server-community/src/test/java/io/github/hanbernate/guild/server/architecture/`）守住：
  - `CommissionQueryService` 无 `.flatMap(`、`.block(`、`JdbcTemplate`、`JsonBomMapper`、`Mono<`；
  - `CommissionQueryRepository` 入参/出参为 `Mono`；
  - `JdbcCommissionQueryRepository` 无 `.flatMap(` 且有 `.map(`；
  - `CommissionQueryOrchestrator` 无 `.block(`、**无 `.flatMap(`**、使用 `jsonBomMapper.map`。
- 当前 orchestrator 的 `flatMap` 计数是 **0**；`flatMapMany` 是允许的例外。不要按“最多一个 flatMap”的旧口径写代码或改守卫。
- 新增/重命名类后同步守卫里的路径字符串；不要用 `Files.exists` 软跳过，否则守卫会静默失效。
- 文档（`docs/query-slice.md`、ADR-021、本 skill）与代码冲突时以代码为准并回写文档；**不要**用单元测试或 Gradle `build/test` 断言文档内容。需要校验时写独立脚本按需运行，规则见 `post-change-self-check`。

## 9. 社区版对应关系

| QuantTrade 概念 | 社区版 |
|---|---|
| `AbstractBomDao` 子类 | `domain/port/out/CommissionQueryRepository` + `adapter/out/persistence/JdbcCommissionQueryRepository` |
| 纯逻辑查询 service | `application/service/CommissionQueryService` |
| 查询编排 | `application/orchestrator/CommissionQueryOrchestrator`（实现 `GuildCommissionQueryOrchestrator`） |
| Controller | `adapter/in/web/GuildControlController`；只做 wire 映射与信封，不碰 `JsonBomMapper`；可接收 wire `Bom` |
| `JsonBomMapper` 在 Controller | 社区版在 Orchestrator，Controller 不碰响应裁剪 |

当前切片口径（与代码一致）：

- Repository 是 IO：**入参和返回都是 `Mono`**，内部 `Mono.zip(...).map(...)` 执行阻塞 JDBC；无 `flatMap`/`fromCallable`。
- Repository 可以接收 `Bom`/使用 `@BomMapping` 做 SQL 剪枝和上游契约；禁止的是 `JsonBomMapper`。
- Service 是纯逻辑：**普通对象参数/返回值，非 Mono**；无 IO、无 `JsonBomMapper` 响应裁剪；当前不读取 BOM。
- Orchestrator 只排序依赖 + jsonbom：`Mono.from(jsonBomMapper.map(...))`，**无 `block`、无 `flatMap`**；`flatMapMany` 仅用于物化 `commissions` 模型 publisher。
- BOM：本仓库协议是 null/空归一全字段（JsonBom 库没有 all-fields 语法）；任意 BOM **强制**并入 `commissionId/missing/code/error`；SQL 按 BOM 裁列；无 `restoreMissing`；记录归一前原始 BOM 用于字段使用分析。
- Controller：wire 映射、信封/状态码/SSE/下载头、查询入口 `subscribeOn(boundedElastic)`。
