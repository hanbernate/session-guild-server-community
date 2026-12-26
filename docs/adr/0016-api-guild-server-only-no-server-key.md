# ADR-016：`guild-api` 只描述 guild-server；服务端不持有协议私钥

- **Status**: Accepted
- **Navigation**: [决策导航](../decisions.md)

**Context**

直连模式（插件 ↔ 插件）仍然需要双向验签和 `/identity` 来交换公钥，但 guild-server 模式
是单向信任：插件主动连接 server SSE，server 只保存插件公钥来验证插件入站请求；server
不反向调用插件，因此不需要自己的协议密钥，也不需要 `/identity`。TLS 由外层 nginx/反代
终止，不在服务进程内实现。

**Decision**

- `guild-api` 只保留 guild-server 的 HTTP/SSE 契约；direct peer API 留在插件仓库。
- 删除 `GET /identity`、`IdentityResponse`、服务端公钥字段（`GuildInfo.publicKey`、
  `TrustedNode.publicKey`/`fingerprint`）。
- 服务端不生成协议私钥，只保存插件注册时上报的公钥；所有协议端点都要签名。
- server → 插件的任务通过插件主动建立的 SSE 下发，不走 server 出站 HTTP，也不对任务帧
  做 server 签名；TLS 由外层反代终止。
- 直连模式仍保留双向 `/identity` + 双向验签，属于插件协议，不由 `guild-api` 定义。

**Consequences**

- 服务端配置不再有 `private-key-file`、`keys/` 目录或身份轮换。
- 插件公钥注册必须受控（静态目录/enrollment/审批），否则任何人都能自报公钥发布任务。
- 没有 server 任务签名时，安全性依赖 TLS/反代；纯 HTTP 只适合本地开发。
- 插件的直连能力不收敛到 guild-api，两个协议可以独立演进。
