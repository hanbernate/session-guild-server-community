# ADR-003：Ed25519 节点身份，nonce 落库

- **Status**: Partially superseded
- **Superseded by**: ADR-016
- **Navigation**: [决策导航](../decisions.md)

**Context**  
节点之间没有共享 secret 更安全；插件已经支持 Ed25519，并要求 ±5 分钟时间戳和
一次性 nonce。Guild Server 若只用内存 nonce，重启后 5 分钟内可能被重放。

**Decision**  
Guild Server 使用 Ed25519 请求签名；公钥来自 `guild_node`。nonce 落 `guild_nonce` 表，主键
冲突即拒绝；数据库写失败时 fail closed。

**Consequences**

- 每请求一次 DB 写入；社区版规模可接受，企业版可换 Redis/分布式 nonce。
- 节点密钥轮换需要同时更新 Guild Server 的 `guild_node.public_key` 和目标节点信任表。
- **已被 ADR-016 取代**：服务端不再持有协议私钥，只保存插件公钥。
