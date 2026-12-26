# ADR-008：SSE + 持久事件 + status 对账

- **Status**: Partially superseded
- **Superseded by**: implementation (no guild_event table)
- **Navigation**: [决策导航](../decisions.md)

**Context**  
报告是异步事实。只靠 SSE 会丢（断线、重启）；只靠轮询会延迟且浪费。插件已经实现
“SSE 推送 + 重连后 status 对账”。

**Decision**  
Guild Server 订阅每个 worker 的 SSE，把报告落 `guild_event`，再推给在线 origin。事件有唯一键
和自增 id，可 `Last-Event-ID` 重放。questClient 断线/重连后，Guild Server 的 status 与事件同源，
保证对账能补齐。

**Consequences**

- 需要维护每条节点链路的状态机、重连退避和慢订阅者策略。
- 事件表有保留期；过期后只能靠 `guild_commission_round` 的长期事实，不能重放旧 SSE。
- 插件不发送 `Last-Event-ID`，所以 status 对账是主路径，重放是给未来客户端的增强。
