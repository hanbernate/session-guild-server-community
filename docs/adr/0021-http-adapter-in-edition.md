# ADR-021：HTTP 适配器下沉到 edition；orchestrator 只收命令/查询

- **Status**: Accepted
- **Navigation**: [决策导航](../decisions.md)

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
