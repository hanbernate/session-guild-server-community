# ADR-005：`guild-api` 零运行时依赖

- **Status**: Superseded
- **Superseded by**: ADR-014
- **Navigation**: [决策导航](../decisions.md)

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
