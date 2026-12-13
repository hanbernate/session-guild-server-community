# guild-api

社区版与企业版共享的线协议模块。

## 内容

| 路径 | 作用 |
|---|---|
| `src/main/resources/openapi/guild-control-v1.yaml` | 规范来源：端点、schema、错误、SSE、认证 |
| `io.github.hanbernate.guild.api.control.v1` | 控制面请求/响应 record（待第一阶段落地） |
| `io.github.hanbernate.guild.api.model` | `QuestMode`、`QuestStatus`、`QuestOutcome`、`GuildErrorCode` |
| `io.github.hanbernate.guild.api.error` | 稳定错误码与映射辅助 |
| `io.github.hanbernate.guild.api.service.v1` | 可选的节点注册/心跳契约（第二阶段） |

## 约束

1. **零运行时依赖。** 不引入 Spring、Jackson、Reactor 或任何日志门面。企业版可以换
   Web 栈和 JSON 库，协议不受牵制。
2. **只增不改。** 在 v1 内只增加可选字段/枚举值；删除、改类型、改语义都必须走 v2。
3. **OpenAPI 是规范。** Java 类型是它的手写投影；CI 用 JSON fixture 做契约测试，防止
   两边漂移。
4. **不包含领域逻辑。** 状态机、幂等、路由属于 `guild-server-community`；这里只放
   wire 形状和稳定常量。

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

模块可构建，但还没有 Java 类型；OpenAPI 与包骨架已就位。第一个切片会先落
`GuildProtocol` 常量、枚举和 `control.v1` 的 record，再用契约测试锁定 JSON 形状。
