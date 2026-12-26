# ADR-012：workspace id 用 `nodeId/remoteId`

- **Status**: Superseded
- **Superseded by**: ADR-022
- **Navigation**: [决策导航](../decisions.md)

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
