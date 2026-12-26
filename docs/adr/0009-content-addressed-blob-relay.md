# ADR-009：文件走内容寻址中继

- **Status**: Superseded
- **Superseded by**: ADR-018
- **Navigation**: [决策导航](../decisions.md)

**Context**  
插件的文件传输是“先 `POST /blobs`，再在 publish/report 里引用 digest”。Guild Server 作为
中间人必须让两端都能按 digest 找到字节。

**Decision**  
Guild Server 保存 `sha256` 内容寻址的 blob，按 owner 命名空间隔离；publish 前把字节推到目标
节点，报告后把字节从目标节点拉回并发给 origin。文件不进入内存聚合，流式处理。

**Consequences**

- Guild Server 需要磁盘配额、TTL 清理和上传限速；大文件会占用中转磁盘。
- 报告摘要不被文件传输阻塞；文件失败时事件省略 `files` 并标记，避免必然 404。
- 不做端到端加密；文件与正文一样依赖 TLS 和磁盘加密。
