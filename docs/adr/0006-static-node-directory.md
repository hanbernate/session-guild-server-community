# ADR-006：第一阶段用静态节点目录

- **Status**: Accepted
- **Navigation**: [决策导航](../decisions.md)

**Context**  
动态注册需要新的注册/心跳端点、引导信任（enrollment token/TOFU）和撤销流程；这些
会扩大第一版的攻击面。现有插件的节点本来就是手工配置的。

**Decision**  
v1 的节点目录来自 `guild.nodes[]` 配置：id、URL、公钥、角色。启动时 upsert 到
`guild_node`；管理面可改状态但不做匿名注册。动态注册/心跳作为后续可选端点。

**Consequences**

- 新增节点需要改配置并重启（或调用管理面），但信任模型简单、可审计。
- 不需要处理“谁都能注册”的滥用问题；公网部署更安全。
- 企业版可以替换为 OIDC/mTLS + 动态注册，wire 控制面不变。
