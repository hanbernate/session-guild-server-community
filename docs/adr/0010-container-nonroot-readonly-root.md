# ADR-010：容器非 root、只读根、单数据卷

- **Status**: Accepted
- **Navigation**: [决策导航](../decisions.md)

**Context**  
Guild Server 保存节点私钥、委托正文和文件，容器逃逸/误写的代价高。

**Decision**  
Docker 运行用户 UID 10001；根文件系统只读；只用 `/var/lib/guild` 数据卷和 `/tmp`
tmpfs；Compose 默认只绑定 `127.0.0.1`；健康检查走 actuator。镜像多阶段构建，
构建阶段与运行阶段分离。

**Consequences**

- bind mount 需要宿主机 `chown 10001:10001`；命名卷首次会自动继承镜像权限。
- 应用不能写工作目录；临时文件必须走 `/tmp` 或数据目录。
- 公网部署必须显式改绑定地址并加 TLS 反向代理；默认配置不会意外暴露。
