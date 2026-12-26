# ADR-015：`client` 是原始 questClient，`guild` 是 guild-server；去掉 mode/selection

- **Status**: Accepted
- **Navigation**: [决策导航](../decisions.md)

**Context**

`mode` 把“完成后要不要先给人看”写进了协议字段，实际是委托提示词的一部分，不是服务端
需要理解的状态。`selection` 是 questClient 选择模型的能力，对远端服务没有意义。`initiator`
同时承担了“目标节点的 peer 命名空间”和“原始来源展示”两件事，语义混杂。

**Decision**

- 删除 `CommissionMode` 与请求/响应中的 `mode`；回报纪律只写在 `commission` 正文里，由写委托的
  一方负责。服务端只保存和转发正文。
- 删除 `ModelSelection` 与请求中的 `selection`；远端不选择模型，目标节点用自身默认。
- 删除 `initiator`，拆成两个对象：
  - `client`：原始 questClient，包含 `nodeId` / `nodeName` / `description` / `sessionId` /
    `title`。节点身份由 Guild Server 从认证 principal 填入，请求体字段只作展示提示。
  - `guild`：guild-server（Guild Server）自身信息，包含 `nodeId` / `nodeName` / `description`。
    它只标识中继方，不再用作报告文件的 blob 命名空间（见 ADR-018）。

**Consequences**

- 插件必须同步：不再发送/解析 `mode`、`selection`、`initiator`；改为 `client` + `guild`。
- 目标节点可以直接看到原始 questClient（`client.nodeId`），per-origin 策略不必只看 Guild Server；
  报告产物按约定位置交付，Guild Server 不存储也不取回（见 ADR-018）。
- 服务端不再保存 mode/selection；台账的 `client_json` / `guild_json` 保存双方信息。
- 回报纪律是文字，模型/人按正文执行；服务端不做 review/unattended 分支。
