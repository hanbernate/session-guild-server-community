---
maxLanes: 4
maxReviewRounds: 2
maxStageRepeats: 3
workBranch: 0.0.x
laneDir: branch
models:
  clarify: session
  design: commission
  write-tests: opencode-go/mimo-v2.6-flash
  implement-a: opencode-go/deepseek-v4.1-flash
  implement-b: opencode-go/hy4-flash
  cr: commission
  commit: kilo/kilo-auto/free
---

# 开发流程

```mermaid
flowchart TD
  %% entry: clarify
  clarify["需求澄清<br/>确认需求 + 涉及哪些工作空间"] --> design["契约设计<br/>发布委托：契约落源码（不写测试）"]
  design --> race{{"契约冻结后并行：写测试 + 各赛道实现"}}
  race --> write-tests["写测试<br/>独立 subagent"]
  race --> implement-a["实现 A"]
  race --> implement-b["实现 B"]
  write-tests --> cr["CR 评审<br/>发布委托：评审 + 用户意见"]
  implement-a --> cr
  implement-b --> cr
  cr -- "完善约束" --> clarify
  cr -- "否：按反馈修订" --> race
  cr -- "是：提交" --> commit["提交"]
```

## 项目上下文

- 流程工作分支：`0.0.x`；功能 worktree：`/home/liumenghan/guild-server-community/0.0.x`。
- 赛道 worktree 目录：`/home/liumenghan/guild-server-community/0.0.x-racing/<lane-id>`；分支：`0.0.x-racing/<lane-id>`。
- 模块：`guild-api`（插件交互面：OpenAPI、wire DTO、共享 model、错误码、签名工具）与 `guild-server-community`（社区版服务端实现）。
- 编码前按改动范围加载仓库内相关 skill（`.agents/skills/` 的 `guild-api-contract`、`guild-query-pipeline`、`guild-cqrs-eventsourcing`、`guild-schema-ops`、`reactor-guidelines`、`post-change-self-check`），并以仓库文档为事实源。
- 跑 Gradle 前确认当前处于 full-access 权限；沙箱受限时停下问用户，不绕过沙箱。
- 流程与模型的唯一来源是本文件；执行语义见 `racing-code` skill。

## 契约冻结与主会话边界（本次复盘）

在 node/registry 契约确定过程中暴露的偏差，已经固化为硬约束：

1. **契约不是 Markdown 设计稿。** 契约设计阶段通过发布委托（`design` 路由 `commission`）执行：委托会话
   直接把 API/OpenAPI、wire DTO、共享 model、错误码、schema、port/orchestrator/service 接口、
   命令/查询对象、模块边界、校验约束和错误映射落到源码并编译通过；主会话负责发布委托、收回报并
   组织用户按 git diff 审，不自行改契约。Markdown 只能做索引和说明，不能充当契约，不能把契约代码
   留给测试或实现赛道。
2. **契约冻结前不开赛。** 用户确认契约后才进入 write-tests / implement 并行；契约变更由主会话通过
   `guild_append` 追加给原 design 委托，在 base 上修订并由用户重新确认，测试赛道和实现赛道只按契约
   实现/测试。**lane 发现契约缺口、矛盾或需要新增接口时停下报告，不自行改 DTO、接口、schema、
   错误码或校验规则**；由主会话回 design 委托/用户更新基线，再让所有 lane 与测试赛道同步。
   契约变更不能只补在一个 lane。
3. **契约范围不只是 DTO。** 模块/角色边界、共享读模型与字段选择、分层边界、schema、port/command/query、
   错误映射和校验边界都在契约内。admin 是社区版 server 下的独立模块（web 在 `server/admin/web`，
   编排在 `server/admin/application`），不能进入 `guild-api` 或 `application/api`；插件 API 只保留
   插件交互面。
4. **不为调用方复制视图模型。** node/workspace 一类共享结构只保留一套（如 `NodeView`/`WorkspaceView`），
   plugin 与 admin 通过不同 BOM 选择字段；admin 独有字段挂在共享结构上并只在 admin 接口暴露。
   前端每个组件声明自己需要的字段并组装 BOM，服务端不提供默认 BOM；插件 wire 不得泄露 admin 字段。
5. **分层边界属于契约。** Service 接口保持纯逻辑；IO/事务在 orchestrator 实现；repo/port 按表划分。
   实现赛道不能把 Service 改成做 IO/事务，也不能把业务校验塞回 DTO setter。
6. **校验与 wire 行为属于契约。** 入站请求字段校验使用 JSR303 声明式约束（`@Valid`、自定义 validator），
   Lombok 负责访问器；错误映射（例如 validation → 400 `request`）、OpenAPI 和校验元数据与契约代码
  一起落地，不能靠 setter 中的手写校验。HTTP 路径/Query/Header 参数也使用参数级 JSR303 约束。
   **结果/响应 DTO 不做校验、不带 JSR 约束**；请求和响应形状相同时使用独立类型承载入站约束。
   领域值对象、认证解析器以及命令中的跨字段业务规则仍做提前失败检查；它们不是接口参数校验，
   也不重复请求 DTO 的字段约束（如内部值对象的 `ValidationUtils.require*`）。契约代码和实现代码的接口变更
   以当前源码为准。
   项目代码统一抛 `GuildException`，不直接抛 `IllegalArgumentException`/`IllegalStateException`；
   由其他异常触发时把原异常放进 `cause`。
7. **“有没有人用”不能只看显式引用。** Spring 构造器注入、接口绑定和 `@Component` 扫描也算使用；
   删除接口实现、view 或 service 前要确认 DI 绑定完整；实现类可能没有显式 `new`，而是由 Spring
   按接口注入（一个类实现多个接口或每个接口一个类都可以）。
8. **给用户 review 的改动清单必须可点击。** 文件清单逐项使用仓库文件引用，旁边标 `M/A/D`；
   **不要放进 fenced code block 或缩进代码块**。删除文件单独用 `git diff` 展示删除内容。
9. **测试从契约独立产生。** write-tests 赛道只按契约写测试，不修改生产代码/接口；测试不是契约本身，
   不能用测试反推或改写契约；接口/测试冲突时停下问用户。

## 阶段说明

### clarify
逐条确认需求，并明确本次改动涉及**哪些工作空间/模块**（`guild-api` / `guild-server-community`）；产出需求清单 + 可判定的验收标准 + 工作空间清单。
需求有歧义先过 `grilling`（设计树 + 轮次前沿、每题带推荐答案；事实自查，只把决策交给用户）；需要用户拍板的问题由主会话发起 `ask_user_question`。不得把未确认的假设写成验收标准。

### design
契约设计通过**发布委托**执行（路由 `commission`）：主会话用 `guild_publish_commission` 在当前工作区
发布设计委托（需要落契约源码时传 `sandboxPermission: workspace-write`），brief 写清需求、验收、
涉及工作区/模块、契约范围与相关 skill/文档；**不写测试**。
委托会话（commissionSession）对每个涉及的工作空间做详细技术设计，并定下（含跨工作空间）的**接口契约**：
OpenAPI、wire DTO、共享 model、错误码、orchestrator/port 契约与数据边界；直接把契约代码落到源码并
编译通过，须符合仓库既有文档与 skill 约定（分层方向、BOM/JsonBom 契约、schema 约定等）。
主会话只发布委托、收回报（优先 `job_output` 读 `commission.jobId`，拿不到再 `guild_collect`），
不自行改契约；委托进行期间主会话不对同一 checkout 写入。回报需含改动清单、编译证据、候选冻结基线
与未决问题。
用户按可点击 diff 确认冻结后才开赛；契约一旦确定，下游的测试与实现就**并行开跑**，两者都只以契约为准。
需要用户确认的设计/契约问题由主会话问，不替用户拍板。契约冻结后的具体边界见上一节。

### write-tests
**独立 subagent**，与各实现赛道**并行**（不在任何实现赛道内）：只按 `design` 的契约写测试（JUnit 6 / Reactor Test），不参考任何赛道的实现；测试本身的问题也由它（同一个 subagent）修。
赛道 worktree：`/home/liumenghan/guild-server-community/0.0.x-racing/write-tests`，分支 `0.0.x-racing/write-tests`。提示词写死该绝对路径，bash 一律 `cd <worktree> && …`。
只写测试，不改生产代码与接口；接口/测试矛盾就停下问用户。它是 CR 的**独立验证基准**——测试与实现各自从契约出发，互不污染。

### implement-a
按 `design` 的契约实现；**第一轮不写测试、也不依赖测试**（测试正在并行产出）。产出：diff + 自测说明（编译 / 按仓库 `post-change-self-check` 自检）。
赛道 worktree：`/home/liumenghan/guild-server-community/0.0.x-racing/implement-a`，分支 `0.0.x-racing/implement-a`；提示词写死绝对路径，bash 一律 `cd <worktree> && …`。
不看其他赛道的 worktree/分支/实现；反馈只按本赛道切分，不含对比。**CR 未通过被回边重跑时**，会连同反馈收到**上一轮的测试**，此时直接在原 worktree 里把它跑绿，不修改测试（测试缺陷交回 `write-tests` 的同一个 subagent）。
发现契约缺口或矛盾时停下报告，不在本赛道修改契约；等主会话回 design/用户更新基线并同步后继续。

### implement-b
按 `design` 的契约实现；**第一轮不写测试、也不依赖测试**（测试正在并行产出）。产出：diff + 自测说明（编译 / 按仓库 `post-change-self-check` 自检）。
赛道 worktree：`/home/liumenghan/guild-server-community/0.0.x-racing/implement-b`，分支 `0.0.x-racing/implement-b`；提示词写死绝对路径，bash 一律 `cd <worktree> && …`。
不看其他赛道的 worktree/分支/实现；反馈只按本赛道切分，不含对比。**CR 未通过被回边重跑时**，会连同反馈收到**上一轮的测试**，此时直接在原 worktree 里把它跑绿，不修改测试（测试缺陷交回 `write-tests` 的同一个 subagent）。
发现契约缺口或矛盾时停下报告，不在本赛道修改契约；等主会话回 design/用户更新基线并同步后继续。

### cr
CR 通过**发布委托**执行（路由 `commission`）：主会话用 `guild_publish_commission` 发布 CR 委托
（模型 **`opencode-go/mimo-v2.6-pro`**，通过发布参数传 provider/model；`sandboxPermission: read-only`
起步；需要写盘/跑构建时在委托会话内请求放权，不自行提权）。CR 委托会话内评审全部赛道，并在
**同一个委托会话里**把评审结论与用户意见一起问用户；用户的裁决直接决定出边（完善约束 / 按反馈修订 /
提交），主会话只按结论路由（优先 `job_output` 读 `commission.jobId`，拿不到再 `guild_collect`），
不重复提问、不替用户拍板。
评审按 skill §5 顺序执行：冻结验收清单与基线断言（需求+验收来自 `clarify`）→ 逐 lane 评审并把 `write-tests` 的测试带进该 lane 的 worktree 跑一遍（只带测试，不改实现）→ 共有模式清单 → 自述核对 → 分诊 → 按赛道切分反馈 → 回边复用原委托（同一 commission 用 `guild_append` 追加）→ 复评只看本轮新增 diff → 通过判定与用户裁决在同一委托会话完成。
委托回报必须包含：验收清单与「验收项×赛道」矩阵、基线审计表、共有模式清单、自述核对表、每 lane 评分与问题清单（逐条全文、阻塞/非阻塞）、共同/基线问题追责与建议、本轮是否通过、胜者建议、已接受清单、未验证清单、用户人工意见。

### commit
只有用户在 CR 委托会话里裁决「**是：提交**」才进入本阶段；胜者与提交由用户确认，AI 不自定胜负。
路由 `kilo/kilo-auto/free`，委派 subagent 执行；主会话只发任务、收回报、核对结果，不自己动 git 提交。
将胜者分支、`design` 的契约改动与 `write-tests` 的测试合入工作分支 `0.0.x`；提交前确认工作区干净（存在未提交改动先停下问用户），提交信息带轮次/来源。
收尾保留分支，清理已收口 lane 的 worktree 用 `git worktree remove`；**不许 `git branch -D`**，落败 lane 去留由用户决定。
