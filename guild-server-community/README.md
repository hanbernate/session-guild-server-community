# guild-server-community

社区版 Guild Hub 的实现模块。

## 运行模型

Hub 是现有 `dsh-session-guild` 插件的一个受信 peer：它聚合多个 worker 节点的工作区，
把 publish/append/resume/cancel 转发到目标节点，并订阅目标节点的 SSE 把报告回传给
发起节点。执行永远发生在 DSH 节点上。

```text
adapter/in/web        ← GuildControlController implements GuildControlApi
adapter/in/security   ← Ed25519 验签、nonce、principal
application/orchestrator ← CommunityGuildOrchestrator implements GuildOrchestrator
domain                ← 模型、端口、状态机（不依赖 Spring）
adapter/out/persistence ← R2DBC H2
adapter/out/node      ← WebClient + SSE 链路
adapter/out/blob      ← 内容寻址文件存储
```

`GuildControlApi` 和 `GuildOrchestrator` 都在 `guild-api`；本模块只负责实现，
不重复定义 HTTP 路径、Swagger 文档或 wire record。

## 构建

```bash
../gradlew :guild-server-community:bootJar
java -jar build/libs/guild-server-community.jar
```

当前没有业务类，`bootJar` 只验证构建契约；启动会因缺少
`GuildServerApplication` 而失败。第一个切片会补上入口、控制器和社区版
orchestrator。

## 配置

`src/main/resources/application.yml` 是默认值；生产用环境变量或挂载
`/etc/guild/application-*.yml` 覆盖。完整清单见
[`docs/operations.md`](../docs/operations.md)。

数据目录：

```text
$GUILD_DATA_DIR/
├── db/guild.mv.db
├── keys/node-key.pem
└── blobs/
```

## 数据库

- H2 2.4 文件模式，R2DBC 唯一访问路径；
- 迁移脚本 `src/main/resources/db/migration/V###__*.sql`；
- 基线表见 [`V001__baseline.sql`](src/main/resources/db/migration/V001__baseline.sql)。

## 测试

```bash
../gradlew :guild-server-community:test
```

测试分层与验收标准见 [实施计划](../docs/implementation-plan.md)。
