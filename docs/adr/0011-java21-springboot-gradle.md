# ADR-011：Java 21 + Spring Boot 4.1 + Gradle 9.8

- **Status**: Accepted
- **Navigation**: [决策导航](../decisions.md)

**Context**  
项目从零开始，没有历史兼容包袱；Java 21 是当前 LTS，Spring Boot 4 是 WebFlux 的
当前主线，Gradle 9 支持 Java 21 工具链和配置缓存。

**Decision**  
源码级别 21，Gradle wrapper 9.8.1，Spring Boot 4.1.3，JUnit 6。依赖版本集中在
`gradle/libs.versions.toml`；Boot BOM 管理服务端依赖。

**Consequences**

- 需要 JDK 21 工具链；CI/开发机必须安装（或后续加 foojay resolver）。
- Boot 4 使用 Jackson 3；`guild-api` 不绑定 Jackson，序列化在服务端适配。
- 升级 Boot 时只改版本目录；协议模块不受影响。
