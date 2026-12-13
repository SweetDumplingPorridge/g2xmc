# 审核组短期任务（更新：2026-12-13）

> 状态：`[ ]` 待做 / `[~]` 进行中 / `[x]` 完成。每轮结束把完成的搬到 `review.md` 的“状态/证据”。

## 下一轮开始时（先做）

- [x] 查 heads/评论：`#47`（`4af34d8`，07:34，无新评论）已查并审 → 见下“未结事项”。
  下一轮仍需查 `#53`、`#34`、`#37`、`#35` 与 #47 是否被 owner 合并（记录合并 SHA/是否 squash）。
  ```powershell
  # 需要代理时由操作者先设置 HTTPS_PROXY / HTTP_PROXY（文档不写死主机与端口）
  gh pr view 53 --repo SweetDumplingPorridge/g2xmc --json state,isDraft,headRefOid,updatedAt
  gh pr view 47 --repo SweetDumplingPorridge/g2xmc --json state,isDraft,headRefOid,updatedAt
  gh pr checks 47 --repo SweetDumplingPorridge/g2xmc
  ```
- [ ] 无新增量 → 写“本轮无新工作”，只更新本文件，不发评论。

## 未结事项（按优先级）

- [x] **#53（`701357f`）已复核 → APPROVE**，评论 7668400233（文档-only）。
  证据：diff 仅 `.commandcode/agents/g2-security.md`(+5/−6) 与 `handoffs/security/HANDOFF.md`(+1/−1)，
  三方 diff `0c24633...701357f` 同；必读编号 1–5 连续、“先读 1–3”一致、5 个目标文件在 head 存在；
  `../../.commandcode/agents/g2-security.md` 解析正确；全仓无 `handoffs/agents/g2-security.md` 残留；
  授权/硬性边界/工作方式/SECURITY.md 私报口径未改；CI 5/5 全部 `head_sha=701357f`
  （`Analyze Java` attempt 1 = gson 2.14.0/asm 9.10.1 依赖解析失败，attempt 2 重跑通过）。
  → 审核侧结案；合并由 owner 执行，**未验证 Command Code 本机加载**。
- [ ] **#47（`4af34d8`）已复核 → APPROVE（D87，开发期合入）**，评论 7668499850。
  证据：`0c24633...4af34d8` 与两点 diff 均为 20 文件 +839/−70；main 是祖先、父母 `2a50b79`+`0c24633`、
  无冲突标记；S3c 独有文件在 `2a50b79`↔`4af34d8` 无差异（重放无丢失）；`fabric.mod.json` 保留
  `SliceGameTest`+新增 `CombatBackpackGameTest`；`G2xmc.java` v1 三注册+三接收器收敛为
  `CombatBackpackMenu.init()`+`CombatBackpackNetwork.init()`，注册↔接收器一一对应、v1 仅 codec 测试引用；
  `CombatLifecycle` 单行改动（#46 规则保留）；`open` 守卫收紧（`canAct`=alive&&!downed）；CI 5/5 全在
  `4af34d8`（255 单测 / `All 185 required tests passed`）。
  未结：T1–T8 全 NOT RUN；D80 开放；解除 Draft/放开普通入口前需 T1、T4 实机。
  P3：`docs/COMBAT-BACKPACK-S3C.md` 与 D86 正文仍写 177 GameTest；PR 正文 “Analyze in_progress” 过时。
- [ ] **#47 合入后**：owner 合并决定 → 记录合并 SHA；T1–T8 由测试组按 `docs/COMBAT-BACKPACK-S3C.md`
  在 main 上补验；失败按严重度开 issue（可复用 #38/#45）；不把合并写成实机通过、不放开普通玩家入口。
- [ ] **#42 合入后**（`0c24633`）：S3-1..12 / S3-13 / 真实屏幕实机补验归测试组；D80 仍是放开普通入口前的硬门槛；
  `HANDOFF.md` 第 18 行（#42=`10c9b7a`/175）待文档 owner 带掉。
- [ ] **#46 R1–R7（已合并，未实机）**：在 `0c24633` 或更新 main 上补验；失败开 issue（可复用 #45）。
- [ ] **#35 剩余视觉**：非主世界时辰、624 GUI3/自动、F1 退出后重开、V-7 参考帧矩阵。
- [ ] **#34**：测试组新 SHA 复跑；#31 剩余闸门。
- [ ] **#37**：工具链只在 dev/loopback，不进 jar/POM。

## 维护动作（每轮）

- [ ] **成果默认发布到 GitHub 并把链接登记到 `review.md`**（不能只回复父级；发布失败写明原因）。
      例外：未披露漏洞/凭据/敏感证据走 `SECURITY.md` 的私报渠道，公开侧不贴细节、不要求链接。
- [ ] 有新证据 → 更新 `handoffs/review.md` 第 1/3/4 节。
- [ ] 有阶段变化 → 更新 `handoffs/review-plan.md`。
- [ ] 本文件勾掉已完成、追加下一轮项。

## 已知缺口 / 提醒

- `docs/TEST-GROUP.md` 不存在；测试组约定以 `handoffs/test.md` 为准。
- `.commandcode/agents/*.md` 是**进仓库**的（`.gitignore` 第 64–66 行 `.commandcode/*` +
  `!.commandcode/agents/`、`!.commandcode/agents/**`）；别再重复“子代理不进仓库”的旧说法。
- `grep` 工具搜 `src` 可能返回 no matches；用 `Select-String -Path ... -Pattern ...` 回退。
- 决策编号已到 D88；新号从 D89 起，正文与索引行同时改。
- 26.2 事实：`Minecraft` 无 `screen`（用 `Gui.screen()`）；`TargetingConditions` 会调用 `canAttack`；
  `Mob.getTargetUnchecked()` 存在。
- 已合并 ≠ 已实机 ≠ 可对玩家开放（D87）。
