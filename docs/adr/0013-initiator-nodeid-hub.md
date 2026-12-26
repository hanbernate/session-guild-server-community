# ADR-013：转发时 `initiator.nodeId` 用 Guild Server，而不是原始 origin

- **Status**: Superseded
- **Superseded by**: ADR-015, ADR-018
- **Navigation**: [决策导航](../decisions.md)

> **Superseded by ADR-015.** `initiator` 已被拆成 `client` 与 `guild`。
> 其中「Guild Server 取回报告文件」的部分已被 **ADR-018** 取代：Guild Server 不再保存产物、也不提供下载。

**Context**

目标节点收到 publish 后，用 `body.initiator.nodeId` 写 `record.remote.peer`；远程
`guild_report` 又把报告文件存在这个 peer 的 blob 命名空间里，只有该 peer 能下载。
如果 Guild Server 转发时保留原始 origin id，目标会把文件存在 origin 名下，Guild Server 用自己的凭据
下载不到；让 origin 绕过 Guild Server 去目标下载又破坏了中继和 NAT 假设。目标节点的
`/blobs` 只允许调用方下载自己命名空间，没有“代取”接口。

**Decision**

转发时把 `initiator.nodeId` 设为 Guild Server 的 node id，`nodeName` 写“origin 名（经 Guild Server）”，
并可选带 `origin` 字段。目标节点因此把报告文件存在 Guild Server 命名空间，Guild Server 可以取回。
原始 origin、client session、Guild Server 转发关系存 Guild Server 台账；origin 维度的授权由 Guild Server ACL
负责。目标节点的 `guild-receive` 信任锚点变成 Guild Server。

**Consequences**

- 现有插件不改代码即可完成文件回传；目标只需信任 Guild Server 一个节点。
- 目标侧无法仅凭 `X-Guild-Node` 区分不同 origin；需要 per-origin 策略时，要么在
  Guild Server 做 ACL，要么以后给插件加“relay-aware blob namespace / origin 字段”的显式支持。
- Guild Server 成为更强的信任单点：它的私钥泄露等于所有 origin 的身份被冒用。密钥保护、轮换
  和撤销流程必须按最高级别对待。
- 会话展示仍能看到来源名称；审计以 Guild Server 台账的 `(origin_node_id, commission_id)` 为准。
