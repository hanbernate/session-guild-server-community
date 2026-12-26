# ADR-022：nodeId 与 workspaceId 是独立参数

- **Status**: Accepted
- **Navigation**: [决策导航](../decisions.md)

**Context**

ADR-012 把 workspace id 编码为 `nodeId/remoteId`，服务端在 publish 时拆分，插件也需要从
字符串中拆出 node 和 workspace。这让本可独立传递的两个标识共享一个字符串语法，既产生解析
逻辑，也让事件和响应必须维护组合/拆分的约定。

**Decision**

- 目标节点与目标工作区分别传 `nodeId` 和 `workspaceId`；publish 请求、assigned 事件都使用这两个独立字段。
- availableNodes 的 workspace 仍嵌套在父节点下：父节点的 `id` 是 nodeId，workspace 的 `id` 只是 workspaceId。
- report 的改投建议使用 `suggestedNodeId`、`suggestedWorkspaceId`，不使用组合 ref。
- Guild Server 不再拼接或解析 `nodeId/workspaceId`；删除 `WorkspaceKey` 及 `workspaceId`/`parseWorkspaceId` 辅助。
- 数据库仍保存 `(node_id, target_workspace_id)`，只是不再把它们合成为一个外部标识。

**Consequences**

- 插件不需要解析/拆分 workspace id；必须改为分别发送和读取 nodeId、workspaceId。
- 事件、请求的旧组合字符串字段客户端的兼容处理由插件侧完成；Guild Server 不提供组合/拆分转换。
- 字段更明确：路由失败可以清楚区分 node 与 workspace 两级。
