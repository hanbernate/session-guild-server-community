# ADR-002：wire v1 与现有插件逐字段兼容

- **Status**: Accepted (not frozen)
- **Navigation**: [决策导航](../decisions.md)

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
