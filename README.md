# DSH Session Guild Server · Community

`dsh-session-guild` 的独立服务端社区版。它把多台 DSH 节点组织成一个公会：
节点登记、工作区聚合、委托中继、报告回传与离线对账都在这里完成。

> 术语（与 `dsh-session-guild` 插件 README 一致）：**commission** = 委托；
> **questClient**（简称 client）= 委托方，即发起委托的会话；
> **questAgent**（简称 agent）= 处理委托的那个 agent；
> **commissionSession** = 承接会话，即 questAgent 工作的子会话。


> **当前状态：0.0.x 已落地 `guild-api` 与社区版查询切片。**
> `guild-api` 只提供插件需要的 HTTP 接口（Swagger 注解）、wire POJO、共享模型与
> Ed25519/RSA 签名工具，**不包含控制器，也不包含 orchestrator 契约**；`guild-server-community` 自己实现
> HTTP 适配器，并已实现 `POST /guild-remote/v1/commissions`（签名认证 → 查询投影 → jsonbom 裁剪），
> 其余端点显式返回未实现。实现与分层见
> [guild-server-community/README.md](guild-server-community/README.md)。

## 它在协议里的位置

社区版是一个**中继型公会服务（Guild Server）**，不是执行器：

- 委托仍然在目标 DSH 节点上创建一个普通 Session，出现在那台机器的侧栏里；
- Guild Server 只负责把需求送过去、把报告带回来，并保存可对账的委托台账；
- 现有 `dsh-session-guild` 插件把 `peers[].url` 指向 Guild Server 即可，不需要改插件；
- Guild Server 不持有协议私钥；插件用自己的私钥签名，Guild Server 保存插件公钥来验签；
- 目标节点只需信任 Guild Server 一个节点；按 origin 区分的接收策略由 Guild Server 的 ACL 承担
  （报告文件必须落在 Guild Server 的 blob 命名空间，Guild Server 才能取回，见
  [ADR-015](docs/adr/0015-client-and-guild-split.md)）。

```mermaid
flowchart LR
    A["questClient 节点<br/>dsh-session-guild"] -->|"签名 /guild-remote/v1<br/>publish · append · status"| H["Guild Server<br/>community"]
    H -->|"签名转发<br/>publish · append · resume · cancel"| B["questAgent 节点<br/>dsh-session-guild"]
    B -.->|"SSE commission.reported"| H
    H -.->|"SSE commission.reported"| A
    H --- DB[("H2 文件<br/>节点 · 委托 · 轮次 · 事件")]
    H --- FS[("数据目录<br/>节点密钥 · 文件 blob")]
```

为什么不是让 Guild Server 自己跑会话：Java 服务没有 DSH 的 Session 能力。中继是唯一能同时
保留“普通 commissionSession”语义和“跨 NAT/集中发现”价值的切法。详细权衡见
[docs/decisions.md](docs/decisions.md)。

## 两个模块

| 模块 | 职责 | 依赖 |
|---|---|---|
| `guild-api` | 社区版与企业版共享的插件 HTTP 接口（Swagger）、wire DTO、共享模型、错误码、Ed25519/RSA 签名工具 | Spring WebFlux 注解、Swagger 注解；不依赖 Boot server/DB |
| `guild-server-community` | 社区版实现：HTTP 适配器 + orchestrator、WebFlux 控制面、JDBC/H2、节点链路、SSE、blob、Docker | Spring Boot 4、Reactor、JDBC、H2 |

依赖方向是单向的：`guild-server-community → guild-api`。`guild-api` 定义 HTTP
端点与 wire DTO；每个 edition 自己定义 orchestrator 契约并实现 HTTP 适配器，
DTO ↔ 命令/查询的映射只在适配器里。

## 技术栈

- Java 21（Gradle toolchain，源码 `--release 21`）
- Gradle 9.8.1（wrapper 已提交）
- Spring Boot 4.1.3 / Spring WebFlux / Reactor
- Spring JDBC（`JdbcTemplate`）+ H2 文件模式；JPA 注解只作映射元数据，不引入 Hibernate
- 幂等 `schema.sql`（无迁移历史表）
- JUnit 6 / Reactor Test
- Docker 多阶段构建，非 root、只读根文件系统、数据卷 `/var/lib/guild`

## 前置条件

- JDK 21（Gradle toolchain 会查找本机 21；不自动下载）
- 构建不需要本机安装 Gradle，仓库带 wrapper
- 运行/镜像需要 Docker 24+（BuildKit）或一个 JDK 21 环境

## 快速开始

```bash
# 1. 结构自检
./gradlew projects

# 2. 共享 API 模块（HTTP 接口 + Swagger + orchestrator 契约）
./gradlew :guild-api:build

# 3. 服务端可执行 jar（当前只有启动入口契约，没有业务类）
./gradlew :guild-server-community:bootJar

# 4. Compose 配置自检（不启动）
docker compose config
```

真正的启动要等第一个垂直切片。届时：

```bash
cp .env.example .env
# 编辑 .env：节点名、管理员 token、监听地址
docker compose up --build
# 所有协议端点都要签名；服务进程探针用 /actuator/health
curl -s http://127.0.0.1:8080/actuator/health | jq
```

数据默认落在命名卷 `guild-server-community-data`。用 bind mount 时先把宿主机目录
`chown -R 10001:10001`，容器以 UID 10001 运行。

## 目录

```text
.
├── guild-api/                       # 插件 HTTP 接口 + wire DTO + OpenAPI
│   └── src/main/resources/openapi/  # guild-control-v1.yaml，规范来源
├── guild-server-community/          # 社区版服务
│   ├── src/main/java/.../server/    # config · domain · application · adapter
│   ├── src/main/resources/
│   │   ├── application.yml
│   │   └── schema.sql                # 幂等 DDL（无迁移历史表）
│   └── src/test/
├── docs/                            # 架构、协议、数据模型、运维、计划
├── .agents/skills/                  # 仓库内 Agent 可执行约定
├── deploy/                          # 节点目录示例
├── Dockerfile
├── compose.yaml
└── gradle/libs.versions.toml
```

## 文档

- [项目规范](docs/conventions.md)：术语、模块命名、协议与接口、兼容策略、验证流程
- [架构](docs/architecture.md)：拓扑、分层、请求链路、一致性、失败模型
- [线协议](docs/protocol.md)：Ed25519/RSA 签名、端点、SSE、错误码、兼容规则
- [数据模型](docs/data-model.md)：表、约束、状态机、保留策略
- [运维](docs/operations.md)：配置、数据目录、备份恢复、密钥轮换、升级
- [查询切片实现](docs/query-slice.md)：现状、分层、BOM 下推 SQL、测试与未实现项
- [决策导航](docs/decisions.md)：ADR 索引与现行状态；具体权衡按需打开 `docs/adr/` 下的单条记录
- [实施计划](docs/implementation-plan.md)：从骨架到可对接插件的垂直切片
- [Agent skills](.agents/skills/README.md)：改代码前必读的分层/契约/Reactor/自检规范

## 非目标（社区版）

- 不执行委托，不创建 DSH Session；
- 不做多租户、计费、评价、撮合竞价（企业版或后续版本）；
- 不做跨节点分布式事务；单实例 + 幂等 + 对账是这一版的边界；
- 不宣称端到端加密：签名只保证身份与完整性，正文依赖 TLS/VPN。
