# guild-server-community

社区版 Guild Server 的实现模块。

> 仓库内可执行规范见 [`.agents/skills/README.md`](../.agents/skills/README.md)。

## 当前状态：查询切片

已落地 **`POST /guild-remote/v1/commissions`（queryCommissions）** 的完整读写链路：

```text
TraceIdWebFilter
  → SignatureWebFilter（原始字节验签、无 nonce 表、principal 注入）
  → GuildControlController（本模块 adapter/in/web：DTO ↔ 命令/查询、信封、jsonbom）
  → CommissionQueryOrchestrator（排序依赖 + jsonbom 映射）
      ├─ JdbcCommissionQueryRepository（IO；Mono 入参/出参；BOM → SELECT 列）
      ├─ CommissionQueryService（纯逻辑；普通对象参数；完整结果/missing；无 IO）
      └─ jsonBomMapper（映射工具；响应式；控制字段已并入 BOM，无 block）
  → H2（guild_commission / guild_commission_round 投影）
```

其余端点（publish/append/report/resume/events/workspaces/blobs）已在共享 HTTP 接口里注册，
但本切片显式返回 `code=server, "… is not implemented in the query slice"`，避免把占位实现
误当成可用行为。

## 分层

```text
guild-api                    共享 HTTP 接口 + wire DTO + 共享模型（无 @RestController）
                             不含 orchestrator 契约

guild-server-community
├── config/                  GuildProperties、DataDirectoryInitializer、NodeDirectory、
│                            JacksonConfig（Bom 反序列化 + JsonBomMapper）、TimeConfig
├── application/
│   ├── orchestrator/        六个细粒度契约 + 命令/查询/结果
│   │                        CommissionQueryOrchestrator（排序 + jsonbom）
│   │                        CommunityGuildOrchestrator（其余五个契约，显式未实现）
│   ├── service/             CommissionQueryService（纯逻辑，非 Mono：完整结果/missing）
│   └── security/            GuildAuthenticator
├── domain/
│   ├── model/               CommissionProjection
│   └── port/out/            CommissionQueryRepository
└── adapter/
    ├── in/web/              GuildControlController、EventWireMapper（唯一 wire 映射点）
    ├── in/security/         SignatureWebFilter、CachedBodyRequestDecorator、错误信封
    └── out/persistence/     JPA 注解实体、JpaRowMapper、JdbcCommissionQueryRepository
```

依赖方向是单向的：`adapter → application → domain`；`guild-api` 不知道社区版类型，
也不包含控制器。所有 wire DTO ↔ 命令/查询的转换都只发生在 `adapter/in/web`。

## 数据库：JPA 注解 + JdbcTemplate，不用 R2DBC/Hibernate

- 依赖 `spring-boot-starter-jdbc` + `jakarta.persistence-api`；**没有** `spring-data-jpa`、
  Hibernate、R2DBC。
- 实体上的 `@Entity/@Table/@Column` 只作映射元数据，由 `JpaRowMapper` 读取；
  SQL 全部由 `JdbcTemplate`/`NamedParameterJdbcTemplate` 执行。
- schema 是幂等的 `src/main/resources/schema.sql`，由 `spring.sql.init` 每次启动执行；
  社区版**没有**迁移历史表（Flyway 已移除）。加列用 `ALTER TABLE … ADD COLUMN IF NOT EXISTS`。
- 查询侧按 jsonbom 的 `queryDbOnDemand` 参考实现做列裁剪：`AbstractBomDao` 把 BOM 键
  映射成列，`CamelRowMapper` 只映射实际返回的列，未请求的列不进入 SELECT。
- 空 `bom` 在 `CommissionQuery` 构造期归一为 `CommissionBomDefaults.allFields()`；repository /
  orchestrator / SQL builder 都不再判空。
- 任意自定义 BOM 会并入 `commissionId/missing/code/error` 控制字段；jsonbom 后无需 restoreMissing。
- 查询侧只读投影；事件表 `guild_commission_event` 是事实，`guild_commission/round` 可由事件重建。

## 认证

- `X-Guild-Node` + `X-Guild-Auth`（Ed25519/RSA），签名覆盖原始请求字节；
- 时间窗默认 300s；**不存 nonce**，写命令靠 command id 幂等；
- `GuildPrincipal` 带 `authNonce`，供 `resume` 这类无正文命令构造命令 id；
- 节点目录目前来自 `guild.nodes[]` 配置（内存快照，启动加载），热加载文件是后续切片。

## 运行

```bash
../gradlew :guild-server-community:bootJar
GUILD_DATA_DIR=./build/guild-data \
  java -jar build/libs/guild-server-community.jar
```

`application.yml` 里 `guild.nodes` 默认为空；要在本机联调，先配置一个节点公钥：

```yaml
guild:
  nodes:
    - id: hub-dev
      name: 开发机
      public-key: <base64url Ed25519/RSA SPKI>
      origin: true
      worker: false
      enabled: true
```

启动后：

```bash
curl -s http://127.0.0.1:8080/actuator/health
# POST /guild-remote/v1/commissions 需要签名头；测试里用 GuildSignatures 生成
```

数据目录：

```text
$GUILD_DATA_DIR/
├── db/guild.mv.db
└── blobs/
```

## 测试

```bash
../gradlew :guild-api:test
../gradlew :guild-server-community:test
```

`CommissionQueryIntegrationTest` 覆盖：签名查询、只返回 origin 自己的委托、缺失项
`status=missing`、jsonbom 裁剪、篡改签名 401、过期时间戳 401。

## 后续切片

1. 事件存储 + 聚合 + 命令侧（publish/append/report/resume）；
2. `guild_commission_event.downlink_*` 投递泵 + `/events`；
3. 附件上传/下载、工作区上报；
4. 目录文件热加载、投影重建、控制台 API。
