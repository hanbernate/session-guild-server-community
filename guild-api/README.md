# guild-api

社区版与企业版共享的、**面向插件的 HTTP 协议**、wire DTO、共享模型与签名工具。

## 内容

| 路径 | 作用 |
|---|---|
| `web/GuildControlApi` | Spring WebFlux HTTP 端点接口：`@RequestMapping`、`@GetMapping`、`@PostMapping`、`@RequestAttribute`，全部带 Swagger 注解 |
| `web/request/*` | 请求 POJO（普通 JavaBean，不用 record）；查询请求带 jsonbom 的 `Bom` 树 |
| `web/response/*` | 返回 POJO 与 SSE payload（普通 JavaBean，不用 record）；查询响应字段带 `@BomMapping` |
| `web/FileDescriptor`、`web/RoutingInfo` | 请求和返回共用的 web DTO |
| `ValidationUtils` | `commissionId`/`nodeId`/`workspaceId`/`group`/`digest`/`access` 的 wire 语法和内部不变量 helper；不含 node/workspace 拼接或拆分 |
| `jsonbom/DateTimeValueHandler` | BOM 日期/时间叶子值按 Java `DateTimeFormatter` pattern 格式化（UTC、`Locale.ROOT`；空值 `ISO_INSTANT`，支持 `epochMillis`/`epochSeconds`）；入参时间字段使用 Unix epoch 毫秒；非 BOM 出向时间统一 ISO |
| `model` | `GuildPrincipal`、`CommissionStatus`、`ReportOutcome`、`Acceptance`、`RoutingSource`、`GuildEventType`（`CommissionOutcome` 为 legacy）；node 与 workspace 不再有组合 key 类型 |
| `error` | `GuildErrorCode`、`GuildException` |
| `auth` | `GuildAuthToken`、`GuildCanonicalRequest`、`GuildSignatures`（JDK Ed25519；两个鉴权头） |
| `resources/openapi/guild-control-v1.yaml` | 审阅用静态契约；运行时文档由 Swagger 注解生成 |

## 分层

```text
GuildControlApi（HTTP 接口 + wire DTO，api 模块）
        ▲ implements
GuildControlController（@RestController，各 edition 的 adapter/in/web）
        │ calls
该 edition 自己的 orchestrator 契约（社区版在 application/orchestrator）
```

- **HTTP 接口**负责路径、方法、参数绑定、Swagger 文档和请求属性契约；
  实现类只需要 `@RestController`，不需要重复写 `@GetMapping`/`@PostMapping`。
- **orchestrator 契约不在本模块**：每个 edition 自己定义命令/查询/结果与细粒度接口，
  入参/返回值不出现 `web` DTO；控制器负责 DTO ↔ 命令/查询映射。
- **HTTP 适配器不在本模块**：社区版和企业版各自实现 `GuildControlApi`（信封、状态码、
  SSE 帧、错误映射），本模块只提供接口与 wire 类型；响应 jsonbom 映射在 HTTP 适配器，
  orchestrator 只用 `BomAdapter` 把接口 BOM 转成上游 BOM。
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
   Swagger 元数据从接口继承（社区版 `GuildControlControllerTest` 守住映射）。
2. 控制器按需注入六个窄接口，不直接访问 repository/relay，也不依赖聚合契约。
3. orchestrator 抛 `GuildException`，控制器 advice 映射成 `ErrorResponse` 和 HTTP 状态。
   项目代码不直接抛 `IllegalArgumentException`/`IllegalStateException`；底层异常作为 `GuildException` 的 cause。
   社区版控制器继承 `BaseGuildController`，通用异常处理不重复实现。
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

- 10 个 HTTP 端点接口（含 SSE、workspace 上报与 blob 下载）；
- `web/request` / `web/response` 全部请求/返回 POJO、枚举、错误码；
- Ed25519/RSA canonical request / sign / verify / key 解析；
- HTTP 接口与 wire DTO 契约测试。

**本模块没有 `@RestController`**。社区版的
[`GuildControlController`](../guild-server-community/src/main/java/io/github/hanbernate/guild/server/adapter/in/web/GuildControlController.java)
负责 wire 映射；企业版实现自己的适配器。
