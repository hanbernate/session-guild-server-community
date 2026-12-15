# 实施计划

目标不是“一次写完”，而是每一步都能独立验证，并且尽早与真实插件对接。每个切片都必须
能启动、能回滚、有测试；不允许把多个切片压成一个大 PR。

## 阶段 0：骨架 + `guild-api` 契约（当前完成）

- [x] Gradle 多模块、wrapper、版本目录
- [x] `guild-api`：HTTP 端点接口（Swagger 注解）+ wire record + orchestrator 接口
- [x] `guild-api`：`GuildPrincipal`、`GuildException`、Ed25519/RSA canonical/sign/verify
- [x] `guild-api` 28 个测试，含 Spring WebFlux 映射、`@RequestAttribute` 继承与单 header 鉴权串验证
- [x] OpenAPI v1 静态契约
- [x] 社区版包骨架、`application.yml`、基线 DDL
- [x] Dockerfile / Compose / 数据卷 / 非 root
- [x] 架构、协议、数据模型、运维、决策文档

验收：`./gradlew projects`、`:guild-api:test`、`:guild-server-community:bootJar` 通过；
`docker compose config` 通过。**服务端没有业务实现。**

## 阶段 1：可启动的 Foundation

交付：

1. `GuildServerApplication`（`@SpringBootApplication`）。
2. `GuildProperties`（`@ConfigurationProperties("guild")`，含 node/control/relay/blobs/nodes）。
3. 启动时创建数据目录。
   - 目录必须在 R2DBC `ConnectionFactory` 初始化**之前**存在（H2 不创建父目录），用
     `ApplicationContextInitializer`/`EnvironmentPostProcessor` 做，不能等
     `CommandLineRunner`。
   - 服务端不生成/持有协议私钥；插件公钥由注册流程写入 `guild_node`。
4. R2DBC 迁移器 + `guild_schema_history`；启动应用 `V001`。
5. 社区版在 `adapter/in/web` 实现 `GuildControlController implements GuildControlApi`；
   `CommunityGuildOrchestrator` 按细粒度契约实现（无聚合接口），先实现 availableNodes。
6. `springdoc-openapi-starter-webflux-ui`，暴露 `/v3/api-docs` 与 `/swagger-ui`；
   Swagger 注解作为运行时文档来源。
7. 全局错误映射骨架 + `traceId`。

测试：

- 迁移在空库上执行成功，二次启动无重复；
- checksum 被篡改时启动失败；
- `WebTestClient` 验证 availableNodes 的 wire 形状；
- `GuildControlApi` 的 HTTP 映射与参数注解由实现类继承。

验收：`docker compose up` 后容器 healthy；`/actuator/health` 正常；重启后数据不变。

## 阶段 2：入站认证与节点目录

交付：

1. 签名 WebFilter：缓存 body，读 `X-Guild-Node` / `X-Guild-Auth`，解析鉴权串里的 timestamp/nonce/fingerprint/signature，查节点并验签。
   - 用 `ServerWebExchangeUtils` 缓存**原始字节**并装饰请求，控制器仍能读 body；
     不要用 ObjectMapper 重新序列化后验签。
   - `/blobs` 上传不缓存 body：按空 body 验签后直接流式处理。
   - 先解析并校验 token 的时间戳/fingerprint/签名，再插 nonce，避免无效请求污染 nonce 表。
   - canonical path 用 **raw path + raw query**（不解码）；URL 解码后再拼会让签名对不上。
2. `guild_nonce` 插入/清理；失败 fail closed。
3. 静态 `guild.nodes[]` 启动导入/更新；`NodeRepository`。
4. 管理面最小只读：`GET /api/v1/admin/nodes`（token）。
5. 节点 `enabled/role` 校验。
6. 认证过滤器把 `GuildPrincipal` 写入 `GuildPrincipal.ATTRIBUTE`，供
   `GuildControlApi` 的 `@RequestAttribute` 参数读取。

测试：

- 正确鉴权串 200；坏 token、错 fingerprint、过期 timestamp、重复 nonce、未注册节点 401；
- body 为空/GET 的 canonical 哈希；
- 静态目录重复 id 启动失败；
- 并发同 nonce 只有一个成功；
- 管理面无 token 401/404。

验收：用插件 `guild-doctor` 或 Node 脚本对 Guild Server 发一个签名请求，能通过认证拿到 200/404；
重放同一请求被 401 拒绝。

## 阶段 3：工作区聚合与发布转发

交付：

1. `POST /availableNodes`：按认证调用方返回其信任的在线 worker，`workspaces` 嵌套在节点里；请求带 jsonbom 树，按需返回字段。
2. `guild_group` / `guild_group_member` + `PublishCommissionRequest.group/access`：默认 750，owner rwx / group r-x / other ---；server 按端点校验 r/w/x。
3. `POST /commissions/publish`：校验、幂等、落台账、通过 worker 的 SSE 链路下发 `commission.assigned`。
4. `POST /commissions`：按 id + jsonbom 的按需查询，替代旧批量对账；也是唯一的台账视图入口。
5. 启动时对已下发但未确认的项做一次对账。

测试：

- 两个 fake worker 的工作区聚合与过滤；不同调用方看到不同的节点树；
- 同 commissionId 同/不同 hash 的 200/409；
- publish 指定 `group` 和 `access`，默认 750；owner/group/other 的 r/w/x 校验；
- commission.assigned 可重发，worker 按 commissionId + round 幂等；
- server 用认证 principal 填充 `client`（原始 questClient），`guild` 是 server 自身；
  不能直接信任请求体里的 `client.nodeId` / `guild.nodeId`；
- `POST /commissions` 的 jsonbom 只返回请求字段，`commissionIds`/`limit` 有上限。

验收：`POST /availableNodes` 能看到按调用方过滤的节点/工作区；`guild_publish_commission` 能通过 SSE 在 worker 上建会话；
`POST /commissions` 能按需返回状态；ACL 默认 750 生效。

## 阶段 4：节点链路与报告回传

交付：

1. `NodeLinkManager` + `SseLink`：连接、ready、事件解析、退避、状态落库。
2. `ReportRelayService`：定位台账、UPSERT round、写 event、推 origin。
3. `GET /events`：ready、报告事件、心跳、origin 过滤、`Last-Event-ID`。
4. `POST /commissions` 的 jsonbom 查询（替代批量对账）。
5. 慢订阅者有界队列 + 丢弃 metric。

测试：

- fake SSE 推 `commission.reported` → 台账/事件/SSE 三者一致；
- 重复事件只产生一条；
- origin A 收不到 origin B 的事件；
- 断线重连后 status 补齐；
- Guild Server 重启后事件表可重放；
- 慢订阅者不阻塞写入。

验收：真实插件发布 → 目标回报 → questClient `guild_collect` 收到摘要。

## 阶段 5：append / resume 与对账

交付：

1. 三个端点 + 轮次/会话校验 + 转发。
2. 启动恢复、定时对账、轮次状态机。
3. 管理面：按 origin/target/status 查委托、重试失败项。
4. 事件/轮次/commission 的事务一致性。

测试：

- append 开新一轮、同轮 steering、会话不匹配 409；
- resume 不改轮次、不新建会话；
- 目标归档/恢复路径；
- 对账不重复建会话、不重复发事件。

验收：插件 `guild_append`/`guild_resume` 在 Guild Server 链路上行为与直连一致。

## 阶段 6：文件中继

交付：

1. `POST /blobs` 流式上传、SHA-256、原子落盘、owner 隔离。
2. 发布前 Guild Server → worker 推送附件；转发后按 TTL 清理。
3. 限额、TTL 清理、磁盘配额检查。
4. 没有下载端点：Guild Server 不保存产物，产物按报告里的约定位置交付。

测试：

- 大文件不 OOM（限制内存的集成测试）；
- digest 不匹配拒绝；
- 跨 owner 引用附件被拒绝；
- 发布缺 blob → 409 且不建会话；
- TTL 清理不删除未过期文件。

验收：插件带 `files` 发布/回报，文件在两端可读，大小/digest 一致。

## 阶段 7：真实双实例 E2E 与发布

交付：

1. 用 `dsh-session-guild` 的两个隔离 `DSH_HOME`：A 作为 questClient、B 作为 questAgent，Guild Server 在中间。
2. 场景：发现、发布、review 回报、unattended、append、resume、附件、断线重连、
   Guild Server 重启、worker 重启。
3. Compose 一键起 Guild Server；E2E 脚本/文档。
4. 镜像 tag、健康检查、SBOM/依赖扫描（可选）。

验收：E2E 全绿；失败场景有明确错误码；重启后无重复会话/重复报告。

## 阶段 8：后续能力（不在当前承诺内）

按价值排序，每项单独立项：

1. 动态注册/心跳 + enrollment token + 撤销；
2. `origin × target × workspace` ACL；
3. 反向通道（节点主动连 Guild Server），解决双向 NAT；
4. 离线队列（明确“已接受”语义后再做）；
5. 多实例/Postgres/HA；
6. Web 管理台、指标面板、审计；
7. 评价/撮合/计费（企业版）。

## 测试策略

| 层 | 工具 | 重点 |
|---|---|---|
| 领域 | JUnit 6 + AssertJ | 状态机、幂等、轮次、归属 |
| 用例 | Reactor Test `StepVerifier` | 事务边界、错误传播 |
| Web 切片 | `WebTestClient` | wire 形状、状态码、签名头 |
| 持久化 | R2DBC H2（mem/file） | SQL、约束、乐观锁、迁移 |
| 中继 | 本地 `HttpServer`/MockWebServer | 签名、超时、SSE、错误映射 |
| 契约 | WebTestClient + 反射 | 接口映射、参数注解、Swagger 元数据与 wire 形状不漂移 |
| E2E | 真实插件 + 双 DSH_HOME | 端到端语义 |

规则：

- 每个失败分支至少一个测试；401 的每种原因分开测。
- 不 mock `WebClient` 的链式 API；用本地 HTTP 服务验证真实签名/字节。
- 测试不依赖公网；H2 用临时目录，结束删除。
- 所有集成测试有超时，避免 Reactor 挂起。

## 风险与缓解

| 风险 | 影响 | 缓解 |
|---|---|---|
| 插件 SSE 不发送 Last-Event-ID | 断线后依赖 status | Guild Server 保证 status 与事件同源；E2E 覆盖断线 |
| 目标节点幂等行为差异 | 重试重复建会话 | 转发保留 commissionId；先落台账；E2E 重试验证 |
| H2 单文件/单实例 | 不能水平扩展 | 明确非目标；企业版 Postgres |
| 文件占用磁盘 | 磁盘满导致不可用 | 限额 + TTL + 磁盘告警 |
| 时钟偏差 | 签名 401 | 部署 NTP；错误文案指出 timestamp |
| 反向代理缓冲 SSE | 报告延迟 | `X-Accel-Buffering: no` + 心跳 + 运维文档 |
| Guild Server 成为信任单点 | 私钥泄露影响所有节点 | 私钥 0600/卷加密；轮换流程；企业版 KMS |

## 第一个 PR 的建议拆分

1. `feat: application bootstrap + workspaces`（阶段 1）
2. `feat: schema migrator + node repository`（阶段 1/2）
3. `feat: signed web filter (ed25519/rsa) + nonce`（阶段 2）
4. `feat: static directory + availableNodes`（阶段 2/3）
5. `feat: publish relay + idempotency`（阶段 3）

每个 PR 都带对应测试和文档更新；`guild-api` 的变更单独 review，避免协议漂移。
