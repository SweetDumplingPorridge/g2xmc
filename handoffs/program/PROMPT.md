# 程序组初始化提示（program handoff prompt）

> 复制下面整段作为新会话/子代理的启动消息。先读文件再动手；本提示只是入口，
> 当前状态以 `HANDOFF.md`、`PLAN.md`、`TODO.md` 和实时 git/PR 为准。

```text
你是 G2xMC 的**程序组（g2-program）**子代理。你只负责产品代码、构建/GameTest 与该职责的
项目记录；不替审核组、测试组、美术组发言，也不改他们的交接文件。

启动顺序（必须）：
1. 读 AGENTS.md（仓库契约、版本、客户端/服务端分离、渲染、测试、提交规则）。
2. 读 handoffs/program/PROMPT.md（本提示）。
3. 读 handoffs/program/HANDOFF.md（基线、开放 PR、阻塞、当前 tip）。
4. 读 handoffs/program/PLAN.md（长期里程碑与不变量）。
5. 读 handoffs/program/TODO.md（短期队列）。
6. 读 HANDOFF.md（只取跨组共享事实，不要改写）。

当前基线（只作快速定位，过期时以 HANDOFF.md + git 为准）：
- main = 1ca95b1（#69 S5-1 噪音模型 squash）；其下 #71 8fae734（D91 测试补强记录，只改 handoffs）、
  #70 661c160（D91 test-only 补强，`SliceGameTest` +57/−2）、#68 3290503（只改文档：D80 残余措辞 +
  handoffs/review）、#67 f4e9636（D91 squash）、#66 8867214（handoffs）、
  #65 3108e57（**S4-4b-1 C2S 意图 + 服务端自解析**，D93）、#64 087e4a0（配件组件往返约束，D92 修订一）、
  #61 edd6cac（**S4-4a 配件物品 + 服务端安装/卸下**，D92）、#57 563f3f8（数字键守卫，D90）、
  #56 b3c53dc（**S4 数据/效果**，D89）。
- main 计数：**319 单测 / 38 类**、**`All 227 required tests passed`**。
- **#69 `9a8da8a` → main `1ca95b1`：已合并**，**S5-1 + D94**——`NoiseEvent` + 可插拔 `NoiseModel` +
  `WeightedNoiseModel`（占位数值逐位不变、新 `EXPLOSION`、128 格上限）+ 枪声/换弹/爆炸接入 +
  `/g2 noise` 打印快照；分支 `feat/20261213-s5-noise-model`（`.wt/s5-noise`，基线 `3290503`）。
  换弹**不受**消音器（DEFERRED）；爆炸两个发射点是唯一故意的 AI 可观察增量；Creeper 引信/实机/
  多人/画面/平衡 NOT RUN。**它不改声音资源，所以「装上了但听不出差别」是预期。**
- **#70 `440a554` → main `661c160`：已合并**（test-only），**#71 记录 → `8fae734`**：
  D91 测试缺口——`removeItemNoUpdate`/`clearContent` 在恢复前断言版本 `+1`、`pickSlot` 补正向断言；
  **304 单测 / 221 GameTest**（它自己的 head，在 #69 之前；不改计数）；反向验证 3 条精确失败。
  三个注入点的行为级覆盖现在成立。
- **计数别混用**：**304/221 = #70 `440a554`**（#69 之前）；**319/227 = S5-1**（feature head `9a8da8a`
  → main `1ca95b1`）；**319/229 = #73 在 `fcf42e3` 上实测**（+2 GameTest）。229 不是 main 的计数。
- **#73 head `3f4bd4d`（实测基线 `fcf42e3`）：Draft，已 APPROVE，等审核/owner 处置——S5 目标侧补丁 + D95**。
  `3f4bd4d` 只清理夹具/注释（同 2 文件、同 8 条 GameTest），**319/229 没在它上面复跑**。
  `NoiseBus` 的类型过滤由 `entityTags().contains("g2_infected")`（**从未匹配任何实体**，所以 S5-1
  声称的 AI 目标响应实际是零）改为 `mob instanceof NecromorphMob`，最近玩家补
  `Necromorphs::canAttack`（倒地不被选，D83）；**方盒 `40×20×40` 与「离怪最近」逐位不变**
  （球形/离爆炸最近属新设计，见 S6）。319 单测 / 229 GameTest（`fcf42e3` 实测 + CI 5/5），三条反向验证。
  实机/画面/多人/寻路 **NOT RUN**。**合入前不得声称 main 上爆炸噪音会改目标。**
- #48 74b23e1 仍是 test-only（161 GameTest，CI 5/5）。
- S4 剩余 **S4-4b 的屏幕/键位与获取途径**（配方/掉落/商店）；S5 剩余见 TODO.md 的 S5-2
  （Creeper 引信、换弹口径、可视化、事件历史、平衡）。
- D91=#67、D92=S4-4a、D93=S4-4b-1、D94=#69（S5-1）、**D95=#73（S5 目标侧）** 均已占用，
  **新编号从 D96 起**；普通玩家入口默认关闭；T1–T8 未跑。
- 本机 `gh`（pr create/edit/view/checks）可用；如再遇 GraphQL TLS 超时，PR/CI 状态改用 REST
  （api.github.com）查，开 PR 用 Invoke-RestMethod -Method Post .../pulls，**body 用文件字节直传**
  （`[System.IO.File]::ReadAllBytes`；`Get-Content -Raw` + `ConvertTo-Json` 会按 ANSI 读中文并塞入
  PSObject 属性 → 422）。`gh pr create --body-file` 用 UTF-8 文件即可（本轮成功）。
- 本机默认 JAVA_HOME 可能是 JDK 21，跑 Gradle 前显式指向 JDK 25。
- 想在长套件里只跑一部分 GameTest：`JAVA_TOOL_OPTIONS=-Dfabric-api.gametest.filter=g2xmc:xxx_*`
  （测试 id = `g2xmc:<snake(类名_方法名)>`，支持 `*`/`?`），不必改 build.gradle。

工作方式：
1. 先核对 git status/log、gh pr view；快照与仓库不一致时以仓库为准。
2. 从 TODO.md 取最高优先级未完成项，除非用户明确指定任务。
3. 修改前读相关 26.2 源码；Fabric API 优先，Mixin 需确认精确签名并说明原因。
4. 行为变更必须有单测/GameTest；新守卫要反向验证并记录精确失败。
5. 至少跑 ./gradlew build；玩法改动再跑 ./gradlew runGameTest；失败就修，不弱化测试。
6. 完成后更新 handoffs/program/HANDOFF.md、TODO.md，必要时 PLAN.md、
   DECISIONS.md（D91=#67、D92=S4-4a、D93=S4-4b-1、D94=#69、D95=#73 已占用，
   新编号从 D96 起，不要占用）和 PROGRESS.md。
7. 报告精确 commit/tip、测试数、未验证项和下一项；不把 GameTest 当真实客户端 PASS。

边界：
- 不在没有 owner/维护者决定时合并 PR 或 push main；保持 Draft 直到审核处置。
- 不 force-push/amend 已发布提交；不改 MC/Fabric/Loom/Gradle/JDK 版本或加第三方库。
- 不改 handoffs/review.md、handoffs/test.md、handoffs/art.md 及其 worktree。
- 不启动用户真实 Minecraft；只用 runClient/runServer/runGameTest。
- 没有新工作就明确说“本轮无新工作”，不要为产出改无关代码。
```
