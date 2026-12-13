# DSH Session Guild Server · Community

`dsh-session-guild` 的独立服务端社区版。它把多台 DSH 节点组织成一个公会：
节点登记、工作区聚合、委托中继、报告回传与离线对账都在这里完成。

> **当前状态：0.0.x 已落地 `guild-api`。**
> `guild-api` 提供 HTTP 端点接口（Swagger 注解）、请求/返回 POJO、Ed25519 工具和
> orchestrator 接口；`guild-server-community` 的业务实现尚未开始。
> 多模块 Gradle、数据库基线、Docker/Compose、运维文档已就位；
> 第一个可运行切片见 [docs/implementation-plan.md](docs/implementation-plan.md)。

## 它在协议里的位置

社区版是一个**中继型公会服务（Guild Hub）**，不是执行器：

- 委托仍然在目标 DSH 节点上创建一个普通 Session，出现在那台机器的侧栏里；
- Hub 只负责把需求送过去、把报告带回来，并保存可对账的委托台账；
- 现有 `dsh-session-guild` 插件把 `peers[].url` 指向 Hub 即可，不需要改插件；
- Hub 自己也是一个 Ed25519 节点，向目标节点转发时用 Hub 私钥签名；
- 目标节点只需信任 Hub 一个节点；按 origin 区分的接收策略由 Hub 的 ACL 承担
  （报告文件必须落在 Hub 的 blob 命名空间，Hub 才能取回，见
  [ADR-013](docs/decisions.md#adr-013转发时-initiatornodeid-用-hub而不是原始-origin)）。

```mermaid
flowchart LR
    A["发起节点<br/>dsh-session-guild"] -->|"签名 /guild-remote/v1<br/>publish · append · status"| H["Guild Hub<br/>community"]
    H -->|"签名转发<br/>publish · append · resume · cancel"| B["受托节点<br/>dsh-session-guild"]
    B -.->|"SSE quest.reported"| H
    H -.->|"SSE quest.reported"| A
    H --- DB[("H2 文件<br/>节点 · 委托 · 轮次 · 事件")]
    H --- FS[("数据目录<br/>节点密钥 · 文件 blob")]
```

为什么不是让 Hub 自己跑会话：Java 服务没有 DSH 的 Session 能力。中继是唯一能同时
保留“普通受托会话”语义和“跨 NAT/集中发现”价值的切法。详细权衡见
[docs/decisions.md](docs/decisions.md)。

## 两个模块

| 模块 | 职责 | 依赖 |
|---|---|---|
| `guild-api` | 社区版与企业版共享的 HTTP 接口（Swagger）、DTO、orchestrator 接口、错误码、Ed25519 工具 | Spring WebFlux 注解、Swagger 注解；不依赖 Boot server/DB |
| `guild-server-community` | 社区版实现：控制器 + orchestrator、WebFlux 控制面、R2DBC/H2、节点链路、SSE、blob、Docker | Spring Boot 4、Reactor、H2 |

依赖方向是单向的：`guild-server-community → guild-api`。`guild-api` 定义 HTTP
端点与 orchestrator 接口；社区版和企业版分别实现 orchestrator，控制器只做适配。

## 技术栈

- Java 21（Gradle toolchain，源码 `--release 21`）
- Gradle 9.8.1（wrapper 已提交）
- Spring Boot 4.1.3 / Spring WebFlux / Reactor
- Spring Data R2DBC + H2 2.4（文件模式，外挂数据目录）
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
curl -s http://127.0.0.1:8080/guild-remote/v1/identity | jq
# /health 是签名的基础探活；服务进程探针用 /actuator/health
```

数据默认落在命名卷 `guild-server-community-data`。用 bind mount 时先把宿主机目录
`chown -R 10001:10001`，容器以 UID 10001 运行。

## 目录

```text
.
├── guild-api/                       # HTTP 接口 + orchestrator + OpenAPI
│   └── src/main/resources/openapi/  # guild-control-v1.yaml，规范来源
├── guild-server-community/          # 社区版服务
│   ├── src/main/java/.../server/    # config · domain · application · adapter
│   ├── src/main/resources/
│   │   ├── application.yml
│   │   └── db/migration/            # 版本化 R2DBC 迁移脚本
│   └── src/test/
├── docs/                            # 架构、协议、数据模型、运维、计划
├── deploy/                          # 节点目录示例
├── Dockerfile
├── compose.yaml
└── gradle/libs.versions.toml
```

## 文档

- [架构](docs/architecture.md)：拓扑、分层、请求链路、一致性、失败模型
- [线协议](docs/protocol.md)：Ed25519 签名、端点、SSE、错误码、兼容规则
- [数据模型](docs/data-model.md)：表、约束、状态机、保留策略
- [运维](docs/operations.md)：配置、数据目录、备份恢复、密钥轮换、升级
- [决策记录](docs/decisions.md)：为什么是中继、为什么 H2/R2DBC、为什么 HTTP 与 orchestrator 契约在 api 模块
- [实施计划](docs/implementation-plan.md)：从骨架到可对接插件的垂直切片

## 非目标（社区版）

- 不执行委托，不创建 DSH Session；
- 不做多租户、计费、评价、撮合竞价（企业版或后续版本）；
- 不做跨节点分布式事务；单实例 + 幂等 + 对账是这一版的边界；
- 不宣称端到端加密：签名只保证身份与完整性，正文依赖 TLS/VPN。
