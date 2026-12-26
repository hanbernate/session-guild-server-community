# ADR-018：只保留上传，Guild Server 不保存产物、不提供下载

- **Status**: Accepted
- **Navigation**: [决策导航](../decisions.md)

**Context**

原设计让 Guild Server 承担文件中转的双向职责：publish/append 前把附件推给目标节点，报告后
再把产物从目标节点取回、存进 origin 命名空间，供 questClient 下载（ADR-013/015 的
`guild.nodeId` blob 命名空间就是为此存在）。这带来一串代价：Guild Server 要管产物存储与配额、
要处理下载鉴权与 TTL、要在取回失败时降级（`filesUnavailable`），而且产物的生命周期
被绑在 Guild Server 的磁盘上。

**Decision**

- 删除 `GET /blobs/{digest}` 与 `GuildBlobOrchestrator.download`；Guild Server 没有任何下载端点。
- `POST /blobs` 保留：它只服务 publish/append 的**入站附件**，转发前推给目标节点，
  之后按 TTL 清理。
- Guild Server 不保存任何委托产物。委托有二进制产出时，由 questAgent 在报告里给出双方约定的位置
  （通常是绝对路径），Guild Server 只原样透传该字符串。
- 报告与查询里的产物形状统一为 `artifacts`（`{file, description?}`），`file` 指向同一报告 `files` 的下标；不再携带 `path`/`exists`/`bytes`/`isDirectory`。

**Consequences**

- Guild Server 的磁盘只装台账、事件和附件暂存，容量与清理逻辑大幅简化。
- 产物可取性由 questClient 与 questAgent 按约定位置自行保证；Guild Server 不再背「必须能取回」的可用性责任。
- 插件不能再从 Guild Server 下载文件，`files` 描述符只用于上传与发布入场。
- 若将来需要 Guild Server 代存产物，必须作为新能力走新路径，不在 v1 里加回下载端点。
