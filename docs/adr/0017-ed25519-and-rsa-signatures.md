# ADR-017：节点签名支持 Ed25519 与 RSA，算法由登记公钥决定

- **Status**: Accepted
- **Navigation**: [决策导航](../decisions.md)

**Context**

部分 DSH 节点的身份密钥是 RSA，而 v1 的 `X-Guild-Auth` 是不透明的五段字符串。
在 token 里新增算法字段会让所有现有插件失效；让调用方自报算法则允许把 RSA 节点
降级到更弱的验签路径。

**Decision**

- `guild-api` 的签名工具按密钥类型选择 JCA 算法：Ed25519 密钥用 `Ed25519`，
  RSA 密钥用 `SHA256withRSA`（PKCS#1 v1.5 + SHA-256）。
- 公钥/私钥解析同时接受 Ed25519 与 RSA 的 SPKI/PKCS#8 DER。
- `X-Guild-Auth` 的 `v1.<timestamp>.<nonce>.<fingerprint>.<signature>` 形状不变；
  canonical text、时间戳窗口、nonce 防重放和指纹规则都不变。
- 算法只来自 `guild_node` 登记的公钥，token 不携带算法标识；
  `GuildProtocol.AUTH_ED25519` 与 `AUTH_RSA` 标记两种 authSource。

**Consequences**

- 现有 Ed25519 插件零改动；RSA 节点只需登记 RSA 公钥并用 SHA256withRSA 签名。
- 同一节点轮换密钥类型时必须同时更新 Guild Server 的登记公钥和节点侧私钥，否则验签失败。
- 若以后需要 RSASSA-PSS，走新的 auth token 版本或新协议路径，不在 v1 里塞算法字段。
