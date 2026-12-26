# ADR-001：Guild Server 是中继，不是执行器

- **Status**: Accepted
- **Navigation**: [决策导航](../decisions.md)

**Context**  
`dsh-session-guild` 的核心语义是“在目标机器上创建一个普通 Session”。Java 服务没有
DSH 的 `sessionController`，也不应该复制一套会话系统。

**Decision**  
社区版 Guild Server 只做节点目录、工作区聚合、委托转发、报告回传和台账。执行永远发生在目标
DSH 节点；Guild Server 是目标节点的一个受信 peer。

**Consequences**

- 现有插件不用改：`peers[].url` 指向 Guild Server 即可。
- Guild Server 必须能出站访问目标节点；双向 NAT 仍需要隧道或未来的反向通道。
- Guild Server 不保存 Session 内容，只保存委托正文、报告摘要和产物路径。
- 企业版可以在同一模型上增加撮合、计费、评价，而不改变执行边界。
