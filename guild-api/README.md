# guild-api

社区版与企业版共享的 HTTP 协议、Swagger 契约和 orchestrator 接口。

## 内容

| 路径 | 作用 |
|---|---|
| `web/GuildControlApi` | Spring WebFlux HTTP 端点接口：`@RequestMapping`、`@GetMapping`、`@PostMapping`、`@RequestAttribute`，全部带 Swagger 注解 |
| `web/request/*` | 请求 POJO（普通 JavaBean，不用 record）；查询请求带 jsonbom 的 `Bom` 树 |
| `web/response/*` | 返回 POJO 与 SSE payload（普通 JavaBean，不用 record）；查询响应字段带 `@BomMapping` |
| `web/FileDescriptor` | 请求和返回共用的 web DTO |
| `orchestrator/*` | `GuildNodeOrchestrator`、`GuildQuestOrchestrator`、`GuildBlobOrchestrator`、`GuildEventOrchestrator` 及聚合 `GuildOrchestrator` |
| `model` | `GuildPrincipal`、`BlobContent`、`QuestStatus`、`QuestOutcome`、`GuildEventType`、`WorkspaceKey` |
| `error` | `GuildErrorCode`、`GuildException` |
| `auth` | `GuildAuthToken`、`GuildCanonicalRequest`、`GuildSignatures`（JDK Ed25519；两个鉴权头） |
| `resources/openapi/guild-control-v1.yaml` | 审阅用静态契约；运行时文档由 Swagger 注解生成 |

## 分层

```text
GuildControlApi（HTTP 接口，api 模块）
        ▲ implements
GuildControlController（@RestController，各 edition 的 adapter/in/web）
        │ calls
GuildOrchestrator（接口，api 模块）
        ▲ implements
CommunityGuildOrchestrator / EnterpriseGuildOrchestrator
```

- **HTTP 接口**负责路径、方法、参数绑定、Swagger 文档和请求属性契约；
  实现类只需要 `@RestController`，不需要重复写 `@GetMapping`/`@PostMapping`。
- **orchestrator 接口**是 edition 的替换点：社区版与企业版各自实现用例编排、
  事务边界和存储/中继策略；控制器只做 DTO 与 HTTP 适配。
- **api 模块没有业务实现**：没有仓储、没有 relay、没有 DDL。

## 依赖

`guild-api` 不再追求“零依赖”。它显式依赖：

- `spring-webflux`：HTTP 注解、`Mono`/`Flux`、`ServerSentEvent`、`DataBuffer`；
- `swagger-annotations-jakarta`：`@Tag`、`@Operation`、`@Schema` 等；
- `io.github.hanbernate:jsonbom`：`Bom` 请求树与 `@BomMapping` 按需映射；
- 不依赖 Spring Boot server、R2DBC、数据库或任何 edition 的实现。

Swagger 注解由 server 的 `springdoc-openapi-starter-webflux-ui` 在运行时读取；
`guild-api` 只提供注解，不带 UI 或 server。

## 实现约定

1. 控制器实现 `GuildControlApi`，类上只加 `@RestController`；映射、参数注解和
   Swagger 元数据从接口继承（有 `GuildControlApiBindingTest` 守住）。
2. 控制器注入 `GuildOrchestrator`（或四个窄接口），不直接访问 repository/relay。
3. orchestrator 抛 `GuildException`，控制器 advice 映射成 `ErrorResponse` 和 HTTP 状态。
4. 认证过滤器在 exchange 属性中放入 `GuildPrincipal`，键为
   `GuildPrincipal.ATTRIBUTE`；接口用 `@RequestAttribute` 读取。
5. 在 v1 内只增字段；改类型、删字段、改语义必须走 `/v2`。

## 使用

```kotlin
dependencies {
    implementation(project(":guild-api"))
}
```

企业版可以发布到内部 Maven：

```bash
./gradlew :guild-api:publishToMavenLocal
```

## 当前状态

`0.0.x` 已落地：

- 10 个 HTTP 端点接口（含 SSE 与 blob 流）；
- `web/request` / `web/response` 全部请求/返回 POJO、枚举、错误码；
- orchestrator 接口与一个可编译的假实现；
- Ed25519 canonical request / sign / verify / key 解析；
- 20 个测试，包含 Spring WebFlux 映射、`@RequestAttribute` 继承与单 header 鉴权串验证。

`guild-server-community` 的 `GuildControlController` 与
`CommunityGuildOrchestrator` 是下一步实现，不在本模块。
