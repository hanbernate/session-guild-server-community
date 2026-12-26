# 社区版 Agent Skills

本目录是 `guild-server-community` 仓库内的可执行约定。**文档描述架构，skill 描述改动时必须遵守的检查表**：
两者冲突时，以当前代码、`schema.sql`、ADR-021 和 `docs/query-slice.md` 为准，并应回写文档。

## 技能清单与阅读顺序

| Skill | 何时加载 | 约束范围 |
|---|---|---|
| `racing-code` | 启动多模型并行竞速 + CR 评审流程时 | 项目流程见 `docs/racing-code.md`：阶段路由、worktree 赛道隔离、CR 评审闭环；改代码时与对应领域 skill 一起加载 |
| `reactor-guidelines` | 改任何 Mono/Flux 代码 | cache、flatMap、Mono 参数跨层、测试替身、映射工具 |
| `guild-query-pipeline` | 改查询端点/投影读取/BOM | Controller/Orchestrator/Service/Repository 分层、BOM 契约/日志、BOM 下推 SQL、jsonbom、默认/控制字段 |
| `guild-api-contract` | 改 `guild-api`、OpenAPI、wire DTO 或发插件委托 | 插件契约边界、OpenAPI/Java 对齐、测试同步、委托流程 |
| `guild-cqrs-eventsourcing` | 做命令侧、事件表、投影、downlink、快照 | aggregate、事件、downlink、同步投影、幂等、重建 |
| `guild-schema-ops` | 改 schema/数据目录/部署/控制台 | `schema.sql`、H2/JDBC、保留策略、无鉴权控制台、Docker |
| `post-change-self-check` | 每次代码改动后 | 逐文件自检、违例报告、复检；文档一致性不靠单测 |

推荐顺序：

```text
启动 racing 流程：docs/racing-code.md + racing-code skill
改代码前：reactor-guidelines + 对应领域 skill
改 API：guild-api-contract
改查询：guild-query-pipeline
改命令/事件：guild-cqrs-eventsourcing
改部署/schema：guild-schema-ops
提交前：post-change-self-check
```

## 仓库边界（所有 skill 的共同前提）

- `guild-api` 只放插件交互面：`GuildControlApi`、wire DTO、共享 model、错误码、auth、OpenAPI。
  **没有 `@RestController`、没有 orchestrator/commands/queries、没有仓储。**
- 控制器在各 edition 的 `adapter/in/web`；社区版是 `GuildControlController`。
- 六个细粒度 orchestrator 契约在社区版 `application/orchestrator`；没有 `GuildOrchestrator`/`GuildCommissionOrchestrator` 聚合接口。
- Orchestrator 只排序依赖；Service 纯逻辑（普通对象，非 Mono）；Repository 是 IO（Mono 入参/出参）。
- JsonBom 是客户端字段契约：BOM 键是响应字段名，`@BomMapping.value` 是源模型路径；请求入口记录**归一前**的
  客户端原始 BOM（字段树 + 规格，脱敏）用于字段使用/共现分析。jsonbom 支持嵌套 BOM 和嵌套目标；
  不要为了方便映射压平接口。接口 BOM 交给 Controller 的 `map`，Orchestrator 用 `BomAdapter.transformBom`
  生成上游 BOM 给 repository。
- 查询使用 jsonbom：空/ null BOM 归一为默认全字段（本仓库协议，不是库语义），任意 BOM **强制**并入
  `commissionId/missing/code/error` 控制字段；默认 BOM 等大字段树用 JSON 文本块 + 通用 `BomJson` 反序列化；
  SQL 只读请求列；响应 `JsonBomMapper` 映射在 Controller，Orchestrator 只用 `BomAdapter` 转换 BOM；
  无 `restoreMissing`；Repository 可以接收 `Bom`，禁止 `JsonBomMapper`。
- 无 nonce 表、无 Flyway、无 `guild_delivery`；schema 用幂等 `schema.sql`。

## 文档一致性规则

- JsonBom 的权威规则在 `guild-query-pipeline` §5；`reactor-guidelines`/`post-change-self-check` 里的示例摘要是同步副本，
  改动时三处一起改，避免各自漂移。
- 决策文档分两层：[`docs/decisions.md`](../docs/decisions.md) 是导航层（AI 默认只读这一页，
  含现行结论与按需打开的链接）；`docs/adr/*.md` 是记录层（一条决策一个文件，正文 Context /
  Decision / Consequences 不改写历史，文件头带 Status / Supersedes / Superseded by）。
  不要遍历 `docs/adr/`；新增或变更 ADR 状态时先更新导航表和记录文件头。
- 不用单元测试或 Gradle `build`/`test` 断言文档内容；需要校验时写独立脚本，按需运行。
- 行为/代码不变量仍必须有测试；判断标准是“断言失败时该改代码还是改文档”。
- 新增 skill 必须：frontmatter 的 `name`/`description` 完整、规则可执行、引用真实类名/路径、给出反模式。
