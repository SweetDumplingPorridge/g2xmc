# 交接文档 — G2xMC 审核组（更新：2026-12-13）

> 交接对象：接替**审核/复核**工作的 agent 或子代理（`g2-reviewer`）。
> 维护规则：只改本组文件（`handoffs/review*.md`）；`HANDOFF.md` 是共享索引，不改写。
> 配套文件：`handoffs/review-prompt.md`（启动上下文）、`handoffs/review-plan.md`（长期计划）、
> `handoffs/review-todo.md`（短期任务）。

## 0. 角色与边界

- 复核程序组/美术组 PR、在 PR 下发评论、给测试组写实机需求清单。
- **不改产品代码、不合并、不 push main、不 force-push、不改已发布提交信息。**
- **不动其它组 worktree**：`.wt/m2-pr`、`.wt/hunger`、`.wt/route40`、`.wt/s3a`、
  `.wt/test-toolchain`、`.wt/icon`、`.wt/pr34-*`、`.wt/pr39-*`、`.wt/visual-*` 等。
- 只给 APPROVE/BLOCK 建议；测试组只记 PASS/FAIL/BLOCKED/NOT RUN。
- **没有实机/命令证据不写 PASS**；静态审阅只能写“代码核对”。
- 每轮最多 2–3 个针对性工具调用；先查新提交/评论/PR；没有就写“本轮无新工作”。
- 每轮只产出一个 artifact（一条 PR 评论或一份清单），发完即停。
- **成功产出默认发布到 GitHub**（PR 评论/issue），并登记到本文件“已发布成果”表；
  不能只回复父级代理。发布失败要注明“未发布 + 原因”。
  **例外（`SECURITY.md` Publishing findings）**：未披露漏洞、凭据、敏感证据走私报渠道，
  公开侧只写“已在私报渠道处理”，不贴细节、不要求公开链接。
- 已合并/已审过的代码不重审，引用本文件与已有评论。

## 1. 当前状态（2026-12-13）

- `main = 9f9a0a4`（`fix: keep downed combat state consistent (#46)`）。
  已合并：#39（S1+S2）、#41（文档）、**#44**（`8baf923`，D82：死亡屏 HUD/S2 死亡门控/时辰图/624/天赋键）、
  **#46**（head `0ad7132`，D83：downed 一致性 + D87 合并政策）。
- **D87 已生效**：开发期 PR 在无已知阻塞、CI 通过时可合并；**合并 ≠ 实机通过 ≠ 开放玩家入口**。
  未跑项必须记录，后续测试组复验；严重回归/安全/存档/多人一致性仍须先处理。
- **#42 开放 Draft**（`10c9b7a`，base main）：S3a/S3b 服务端骨架 + D84 进度包 + D86 合并顺序。
  代码核对通过；D80 槽位同 tick 缺口仍在；S3 清单 S3-1..12 已发布，S3-13（进度包）在 S3c 前 NOT RUN。
- **#47 开放 Draft**（`2a50b79`，base main，D85/D86）：S3c 战术背包屏幕，整栈（含 #42）整合；
  CI 5/5；T1–T8 清单已发布，**全部未实机**。D86：先合 #42，再让 #47 同步 main 后合。
- **#46 已合并**：`1077655` 上 #46-1..4 有 PASS 证据；变种/苦力怕/扶起/断线/重生
  **R1–R7 仍 NOT RUN**（清单见 #46 评论 7658702126），需在 main 上补验。
- **#43 已关闭**（superseded by #44）。
- **#34 Draft**（`154732b`，issue #31 M2）：测试组按新 SHA 复跑前不 ready。
- **#37 Draft**（`094f9c7`，MCTest 工具链）：测试组/工具链，不要抢改。
- **#35 Draft**（`5c21585`）/ #36：美术组，不动；视觉验收按 V-2..V-7 分项。
- 开放 issue：#45（downed，已由 #46 实现）、#38（S3）、#40（Mod 路线）、#31（M2）、
  #22（战斗态反馈）、#17（手册）、#12（安全）、#9（图标）。

## 2. PR / 决策地图

| PR | 分支 | tip | 状态 |
| --- | --- | --- | --- |
| #42 | `feat/20261212-s3a-combat-eat` | `10c9b7a` | Draft；S3a/S3b + D84；等 S3c/合并顺序 |
| #47 | S3c 屏幕（基于 main 的整栈） | `2a50b79` | Draft；CI 5/5；T1–T8 未跑 |
| #46 | `fix/...downed` | `0ad7132` | **已合并** `9f9a0a4`；R1–R7 未跑 |
| #44 | `fix/20261212-death-hud` | `1cc928d` | **已合并** `8baf923` |
| #39 / #41 | — | — | 已合并；只读 |
| #34 / #37 / #35 / #36 | — | — | Draft，按测试组/美术组进度 |

- 决策编号占用：D74=#34，D75=#37，D76–D78=#39，D79=#41，D80/D81=#42，D82=#44，
  D83=#46，D84=#42 进度包，D85=#47 屏幕，D86=#47 合并顺序，D87=开发期合并政策。
  **新决策从 D89 起。**
- `DECISIONS.md` 正文与索引行（锚点+日期）必须同时改，`DecisionsIndexTest` 不能削弱。

## 3. 已发布清单与证据

- **#47 T1–T8**（整栈 S3a/b/S3c）：入口/改键/鼠标键、只读、进食与返回容器、关闭重开、
  生命周期、伪造请求、布局语言、与 #46 交互。评论 7657308253。
- **#46 清单 v4**（A/B/C/D/E，历史）与**合并后 R1–R7**：死亡屏/死亡门控、双人扶起、
  断线/重生、四变种、苦力怕三态、命令/按键口径、非倒地 AI 回归。评论 7658702126。
- **#42 S3-1..12**（v4）：会话、进食、取消、开始资格、防重、格式、死亡/断线/切维度；
  S3-13 进度包在 S3c 前 NOT RUN。评论 7652792383 / 7656003859。
- **#35 V-1..V-7**：V-1 PASS；V-2 时辰图、V-3 武器栏、V-4 624 裁切、V-5 T 键、V-6 DeathScreen/S2
  已由 #44 修复并有部分实机 PASS；剩余 NOT RUN：非主世界时辰、624 GUI3/自动、F1 退出后重开、V-7 参考帧矩阵。
- #34 按 `tools/camp-acceptance.ps1` / `camp_acceptance.py` 与测试组 P0 口径复跑。
- 测试组约束：隔离 worktree + SHA；独立客户端/端口/存档；只回环控制；只回收本轮进程；
  不打开玩家付费入口；没有证据不写 PASS。

### 已发布成果（供其它子代理引用）

| 对象 | 内容 | 链接 |
| --- | --- | --- |
| #47 | 整栈 T1–T8 清单 + 鼠标键/合并顺序 | https://github.com/SweetDumplingPorridge/g2xmc/pull/47#issuecomment-7657308253 |
| #47 | 首轮 S3c-1..8 代码核对 | https://github.com/SweetDumplingPorridge/g2xmc/pull/47#issuecomment-7656184853 |
| #46 | 合并后 R1–R7 补验清单 | https://github.com/SweetDumplingPorridge/g2xmc/pull/46#issuecomment-7658702126 |
| #46 | 苦力怕引信复核 + 清单 v4 | https://github.com/SweetDumplingPorridge/g2xmc/pull/46#issuecomment-7657726192 |
| #46 | `removeAllGoals` 阻塞与收窄建议 | https://github.com/SweetDumplingPorridge/g2xmc/pull/46#issuecomment-7656958986 |
| #42 | 服务端调试清单 v4（S3-1..12） | https://github.com/SweetDumplingPorridge/g2xmc/pull/42#issuecomment-7652792383 |
| #42 | D84 进度包复核（S3-13 NOT RUN） | https://github.com/SweetDumplingPorridge/g2xmc/pull/42#issuecomment-7656003859 |
| #45 | downed 状态三项缺陷 issue | https://github.com/SweetDumplingPorridge/g2xmc/issues/45 |

## 4. 未验证 / 不能声称

- #47 的 T1–T8 全部未实机（含鼠标绑定键、首按不闪原版、关闭重开、整栈交互）。
- #46 的 R1–R7 未跑：变种目标、苦力怕自然膨胀/打火石/阈值瞬间、双人扶起、断线/重生、非倒地 AI 回归。
- #42 的 S3c 玩家入口、真实屏幕、D80 槽位同 tick 缺口；S3-13 网络发送未验。
- #35 的剩余画面项（非主世界、GUI3/自动、F1 重开、V-7）。
- #34 的 #31 剩余闸门；#37 的工具链仍是 Draft。
- 合并后的功能不等于对玩家开放（D87）。

## 5. 下一步

见 `handoffs/review-todo.md`；长期路线见 `handoffs/review-plan.md`。

## 6. 硬性规则

- 不 merge、不 push main、不 force-push、不改已发布提交信息、不改产品代码/其它组 worktree。
- 不把 MCTest 放进 jar/POM；不暴露 25599/25565；不打开玩家付费入口来通过测试；
  不削弱/跳过 `DecisionsIndexTest` 或任何既有测试。
- 不启动用户真实 Minecraft；只用 `runClient`/`runServer`/`runGameTest`。
- 不提交 `run/`、`build/`、`.gradle/`、`.dev-sources/`、`logs/`、崩溃报告、存档、密钥。
- 不擅自升级 MC/Fabric/Loader/Loom/Gradle/JDK，不加第三方库。

## 7. 环境与命令

- JDK 25：由操作者设置 `JAVA_HOME` 指向本机 JDK 25；文档不写死安装路径。
- 网络：需要代理时由操作者自行设置 `HTTPS_PROXY`/`HTTP_PROXY`；Gradle 需要时加
  `-Dhttps.proxyHost=127.0.0.1 -Dhttps.proxyPort=12000 -Dhttp.proxyHost=127.0.0.1 -Dhttp.proxyPort=12000`。
- `shell_command` 在 Windows 下是 cmd；PowerShell 命令用 `powershell` 工具。
- 只读检查：
  ```powershell
  # 需要代理时由操作者先设置 HTTPS_PROXY / HTTP_PROXY（文档不写死主机与端口）
  gh pr view 47 --repo SweetDumplingPorridge/g2xmc --json state,isDraft,headRefOid,updatedAt
  gh pr checks 47 --repo SweetDumplingPorridge/g2xmc
  gh api repos/SweetDumplingPorridge/g2xmc/compare/<a>...<b>
  ```
- 26.2 API 以 `.dev-sources/minecraft/common|client` 或 `javap` 为准。已确认：
  `Minecraft` 无 `screen`，屏幕用 `Gui.screen()`；`TargetingConditions` 会调用 `targeter.canAttack`；
  `Mob.getTargetUnchecked()` 存在。
- 已知工具问题：本仓库用 `grep` 工具搜 `src` 可能返回 no matches，改用
  `Select-String -Path ... -Pattern ...`。
- 子代理定义在 `.commandcode/agents/g2-reviewer.md`；但 `.gitignore` 第 63 行忽略
  `.commandcode/`，所以它**只在当前机器生效、不进仓库**。`handoffs/` 目前也未被 git 跟踪。
  若要让团队共享，需要 owner 决定是否取消忽略或把 agent 放到 `~/.commandcode/agents/`；
  审核组不自行改 `.gitignore`。

## 8. 工作纪律（避免打转）

- 先查新提交/评论；无变动写“本轮无新工作”并停。
- 每轮 2–3 个针对性调用；不要全仓扫描、不反复读同一文件。
- 只审增量；引用历史评论与本文件。
- 每轮只发一个 artifact；发完停。
- 开始重复同一论证时立即停下写“本轮结论”。
- 最终回复简短；细节放 PR 评论。
