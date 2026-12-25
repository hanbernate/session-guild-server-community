# 项目规范

本规范适用于 `guild-server-community` 的 `0.0.x` 社区版，与 `dsh-session-guild` 插件 `docs/conventions.md` 使用同一套术语。新代码、测试、文档和对外说明都按本页执行。

## 术语

| 概念 | 英文标识 | 中文 | 说明 |
|---|---|---|---|
| 委托任务 | **commission** / `commissionId` | 委托 | 不再使用 `quest` 作为任务名词 |
| 委托方 | **questClient**，简称 **client** | 委托方 | 发起委托的会话；wire 的 `client.sessionId` 是它的会话 id |
| 处理方 agent | **questAgent**，简称 **agent** | 处理方 | 承接委托的 agent；`remote.role` 的值是 `"agent"` |
| 承接会话 | **commissionSession** / `commissionSessionId` | 承接会话 | agent 工作的普通会话 |
| Guild Server | **Guild Server** | Guild Server | 文档与对外说明一律写 Guild Server，不写 Guild Hub / Hub |

命名边界：

- `guild-hub`、`hub-dev` 等是示例/默认节点 id，不是服务名；文档说明仍写 Guild Server。
- Java 内部类型 `HubInfo` 保留为内部领域类型；对外 API 描述、注释和文档使用 Guild Server。
- 禁止的旧名：`quest*` 类名/字段/路由、`Quest*` Java 类型、`/quests`、`quest.*` 事件、`contractor*`、`guild_quest*` 表、`quest_id` 列。

## 协议与接口

- 当前协议路径为 **`/guild-remote/v1`**；插件实现完成后冻结 v1，此后兼容规则见
  [protocol.md](protocol.md)；破坏性演进取新路径前缀。
- 端点：`POST /commissions/publish`、`POST /commissions`（批量查询）、`GET /commissions/{commissionId}?commissionSessionId=`、`POST /commissions/{commissionId}/append|resume|report`、`GET /commissions/{commissionId}/blobs/{digest}`、`POST /availableNodes`、`POST /node`。
- 事件：`commission.assigned`、`commission.appended`、`commission.reported`、`commission.resumed`、`blob.uploaded`、`ready`。
- `commissionId` 由 Guild Server 生成并在响应中返回；请求方不生成。
- `commissionSessionId` 是 agent 会话 id；`client.sessionId` 是 questClient 的会话 id，两者不要混用。
- 统一响应信封 `{code, error, traceId, data}`；Guild Server 不反向调用节点。
- 运行配置的节点 id / description 可以任意取名；协议语义不依赖示例 id。

## 模块与命名

- `guild-api/`：HTTP 契约、wire DTO、共享模型、签名工具；不含控制器和 orchestrator。
- `guild-server-community/`：控制器、应用服务、orchestrator、持久化适配器。
- Java 类型用 `Commission*`（`Commission`、`PublishCommissionRequest`、`CommissionAssignedEvent`、`CommissionQueryService` 等）。
- 数据库表用 `guild_commission*`、`guild_workspace`、`guild_node` 等；`quest*`/`guild_quest*` 不再出现。
- 代码中不要重新引入 `Quest*`、`contractor` 或 `/quests` 旧名。

## 兼容与发布

- 插件尚未完成实现，当前契约未冻结；不保留旧名兼容：不提供 `/quests`、`quest.*` event、
  `quest*` 字段或旧 DTO 别名。
- 插件与 Guild Server 必须同版本升级；版本不一致在协议校验或路由处明确失败。
- 数据库迁移/重建按新表名执行；不保留旧表兼容层。
- 破坏性改名在 commit message 和发布说明里用 `!`，并列出新旧对应关系。

## 文档

- `docs/` 保持中文；README 同步更新术语与配置示例。
- 术语表与插件一致：commission（委托）、questClient/client（委托方）、questAgent/agent（处理方）、commissionSession（承接会话）。
- 对外说明统一写 Guild Server；不要写 Guild Hub / Hub。
- 文档中的路径、表名、字段名、事件名必须与源码一致；改名后全项目搜索并清理链接。

## 验证

```bash
cd <repo>/0.0.x
./gradlew test
./gradlew build
```

- 改动 API、DTO、SQL schema 或事件名时，至少运行 `./gradlew test`；涉及打包或文档生成时运行 `./gradlew build`。
- 与插件联调时，使用隔离 `DSH_HOME` 和独立端口，不改生产 DSH 服务；一次性验证产物放到测试 checkout 的 `tmp/` 并清理。
