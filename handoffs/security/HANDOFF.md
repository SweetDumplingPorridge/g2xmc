# 交接文档 — G2xMC 安全整改线（更新：2026-12-08）

> 交接对象：接替**安全整改**工作的 agent 或子代理（`g2-security`）。
> 维护规则：只改本组文件（`handoffs/security*.md`、`.commandcode/agents/g2-security.md`）；
> `HANDOFF.md` 是共享索引，只在其索引表加/改本组那一行。
> 配套：`handoffs/security/PROMPT.md`（启动上下文）、`PLAN.md`（长期计划）、
> `TODO.md`（短期任务）、[`.commandcode/agents/g2-security.md`](../../.commandcode/agents/g2-security.md)（子代理定义）。

## 0. 角色与边界

- 接安全审计报告（issue #12、#25）与 PR 复审意见，**落地代码整改**并逐条回复。
- 与另外两条线的区别：程序组做功能开发；审核组只审不改；**本线是被审的一方，负责改**。
- 在**隔离 worktree + 独立分支**上工作；不碰别组 worktree。
- 每个修复必须带测试 + **反向验证**（把实现改回错误版本，测试必须精确失败）。
- 不合并别人的 PR、不 force-push、不改已发布提交信息。
- **不擅自启动 `runClient`**（会拉起图形界面），需要实机时先问 owner。
- 只有跑过的验证才写「已验证」；静态阅读写「代码核对」。

## 1. 当前状态（2026-12-08）

- `main = 9f9a0a4`（含 `#46`）；本线的 **PR #26 已合并**（squash `a056f8e`，
  2026-12-08T11:13Z），`a056f8e` 是 `origin/main` 的祖先，已在本地确认。
- **PR #13 已合并**（`45c67e1`）：issue #12 的 SEC-01..06 + SEC-08 部分。
- **PR #16 仍 Open**（`aac9ef4`，分支 `security/dependency-verification`，SEC-07）：
  **本线已认领**。复审要求「证明首批校验值来自可信上游」，未完成。
- issue **#12 仍 Open**：剩余项只有 SEC-07（→ #16）、分支保护/secret scanning/生产 RCON
  （属仓库与部署设置，由维护者核对）。
- 本线 worktree `.wt/sec25` 仍在（head `83baa34`，即 #26 的最后一个提交）；
  分支 `security/issue25-audit` 的内容已随 #26 进入 main，worktree 仅作历史参考，
  **新工作从最新 `origin/main` 重新开 worktree**。

## 2. PR / issue 地图与决策编号

| 对象 | 分支 / worktree | tip | 状态 |
| --- | --- | --- | --- |
| PR #26 | `security/issue25-audit` / `.wt/sec25` | `83baa34` | **已合并** `a056f8e`（issue #25 四轮复审） |
| PR #13 | `security/audit-2026-12-07` | — | **已合并** `45c67e1`（issue #12 SEC-01..06/08） |
| PR #16 | `security/dependency-verification` | `aac9ef4` | **Open**，SEC-07 可信基线未完成 |
| issue #12 | — | — | Open；剩余项见上 |
| issue #25 | — | — | 已由 #26 关闭 |

- 本线决策：**D64**（issue #12 首轮）、**D65**（第二轮：opt-in/分权/分桶/报文布局）、
  **D68**（issue #25，含四次修订小节）。
- 决策编号现状：**D88 已被本线占用**（公开披露边界与授权边界），新号从 **D89 起**；
  D69–D87 属其他组，不要复用。
- `DECISIONS.md` 正文与索引行（锚点 + 日期）必须同时改，不得削弱 `DecisionsIndexTest`。
- AGENTS §10：被取代的决策**保留并标注**为被第 N 条取代，不重写历史条目。

## 3. 已交付与证据

| 轮次 | 内容 | 证据 |
| --- | --- | --- |
| issue #12 首轮（D64） | SEC-01 命令分权（admin/debug 两档）、SEC-02 重进战斗不补资源、SEC-03 `RequestBudget`、SEC-04 `PacketBounds`、SEC-05 RCON 环境变量、SEC-06 wrapper SHA-256、SEC-08 部分 | PR #13；`docs/REVIEW-SECURITY.md` |
| 第二轮（D65） | 调试改 opt-in、门下移到子命令、`FIRE`/`CONTROL` 分桶、`combat_sync` 保留长度字段并校验 | 复审四轮全部通过 |
| issue #25（D68） | `ActionGate` 按动作裁决、倒地可开火/可切副武器、工作簿解压与输出侧预算、CodeQL 编译客户端、SECURITY.md 对齐、天赋目录查询移到令牌后 | PR #26；`docs/REVIEW-SECURITY.md` 第四~八轮 |
| handoffs 入库复审（D88） | `SECURITY.md` 增信息披露分档；审核组四份文档加公开例外；安全 agent/启动提示加授权边界；全仓库交接文档去绝对路径、去写死代理 | PR #49；`DecisionsIndexTest` 77/77 |
| 测试基建 | `gametest/MockConnection`（从真实 `EmbeddedChannel` 读 `ClientboundCustomPayloadPacket`）、`tools/requirements.txt`、`python-tools` CI job、`gametest` 加 `pull_request` 触发 | 117 GameTest / 196 单测 / 25 Python 在 CI 上绿 |

## 4. 未验证 / 不能声称

- **没有实机客户端烟测**：#26 选的是「捕获连接实际写出的包」这条路，证明包进了管线，
  不等于客户端渲染正确。
- **旁观者准入无自动化覆盖**：`setGameMode` 在 mock 玩家上不生效（走 `connection.send`），
  写出来的夹具是假阳性，已删除而非留空壳。
- **连接层限流**：`RequestBudget` 只限业务处理，不是传输层流量上限；生产服实际限制需部署方记录。
- **CodeQL 抽取内容**：只确认 `compileClientJava` 执行并产出 17 个类，
  未核实这些类确实进入分析数据库。
- **SEC-07 / #16**：可信上游基线未取得；`verification-metadata.xml` 仍是「CI 生成」而非「来源已验证」。
- 分支保护的实际必选检查、secret scanning、生产 RCON：维护者核对。

## 5. 下一步

见 `handoffs/security/TODO.md`；长期路线见 `handoffs/security/PLAN.md`。

## 6. 硬性规则

- 不 merge 别人的 PR、不 force-push、不改已发布提交信息、不改产品代码之外的别组资产。
- 不动别组 worktree（`.wt/icon`、`.wt/preview`、`.wt/m2-pr`、`.wt/s3a`、`.wt/s3c`、
  `.wt/test-toolchain`、`.wt/visual-*` 等）。
- 不把 `.wt`/`run/`/`build/`/`.gradle/`/`.dev-sources/`/`logs/`/存档/密钥 提交。
- 不加第三方库、不升级 MC/Fabric/Loader/Loom/Gradle/JDK。
- 不削弱或跳过 `DecisionsIndexTest` 或任何既有测试。
- 只 add 自己改过的路径，禁止 `git add -A`（`handoffs/` 下别组文件未跟踪）。

## 7. 环境与命令

- JDK 25：由操作者设置 `JAVA_HOME` 指向本机 JDK 25；文档不写死安装路径。
- 网络：需要代理时由操作者自行设置 `HTTPS_PROXY`/`HTTP_PROXY`；文档不写死主机与端口。
- `shell_command` 在 Windows 是 cmd；PowerShell 命令用 `powershell` 工具。
- `grep` 工具在本仓库可能返回 no matches（`src` 与 `DECISIONS.md` 都遇到过），
  改用 `Select-String -Path ... -Pattern ...` 或 `read_file`。
- 26.2 事实：`CommandSourceStack` 无 `hasPermission(int)`，用
  `source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)`；
  `GameTestHelper.makeMockServerPlayerInLevel()` 会用 `EmbeddedChannel` 建真实 `Connection`。
- 常用命令：
  ```powershell
  # 需要代理时由操作者先设置 HTTPS_PROXY / HTTP_PROXY（文档不写死主机与端口）
  gh pr view 16 --repo SweetDumplingPorridge/g2xmc --json state,headRefOid,comments
  gh pr checks 16 --repo SweetDumplingPorridge/g2xmc
  ./gradlew build --console=plain --no-daemon
  ./gradlew runGameTest --console=plain --no-daemon
  python -m unittest discover -s tools/gameplay/tests
  ```

## 8. 工作纪律（避免打转）

- 先查增量；无变化就写「本轮无新工作」并停。
- 只改被指出的问题；不扩大战果。
- 一次只回一条 PR 评论，逐条对应审查意见。
- 同一论证重复出现时立即停下写「本轮结论」。
- 收尾必更新本文件与 `TODO.md`。
