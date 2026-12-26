# ADR-004：H2 文件 + R2DBC + 自研版本化迁移

- **Status**: Superseded
- **Superseded by**: implementation (JDBC + schema.sql; no nonce, no Flyway)
- **Navigation**: [决策导航](../decisions.md)

**Context**  
社区版要求“内置 H2、可外挂数据”。WebFlux 下用 JDBC 会占线程；用 Flyway 则需要 JDBC
连接同一个 H2 文件，带来双 driver/双连接路径的锁与可见性风险。

**Decision**  
应用只通过 R2DBC 访问 H2。迁移由应用内的小型迁移器执行 `db/migration/V###__*.sql`，
`guild_schema_history` 记录版本与 SHA-256 校验和。企业版换 Postgres 时使用成熟迁移
工具。

**Consequences**

- 没有第二个 H2 连接路径；迁移与运行时使用同一个连接工厂。
- 需要自己维护迁移器（约百行代码）和校验逻辑；这是社区版可接受的成本。
- H2 单文件限制并发与多实例；HA/多写者属于企业版。
- 备份/恢复以数据目录为单位，见 [operations.md](operations.md)。
