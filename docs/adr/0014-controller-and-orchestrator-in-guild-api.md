# ADR-014：HTTP 端点与 orchestrator 接口都放在 `guild-api`

- **Status**: Superseded
- **Superseded by**: ADR-021
- **Navigation**: [决策导航](../decisions.md)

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
