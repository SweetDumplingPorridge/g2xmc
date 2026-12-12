# 审核组短期任务（更新：2026-12-13）

> 状态：`[ ]` 待做 / `[~]` 进行中 / `[x]` 完成。每轮结束把完成的搬到 `review.md` 的“状态/证据”。

## 下一轮开始时（先做）

- [ ] 查 heads/评论：`#47`、`#42`、`#46`（已合并）、`#34`、`#37`、`#35`。
  ```powershell
  # 需要代理时由操作者先设置 HTTPS_PROXY / HTTP_PROXY（文档不写死主机与端口）
  gh pr view 47 --repo SweetDumplingPorridge/g2xmc --json state,isDraft,headRefOid,updatedAt
  gh pr view 42 --repo SweetDumplingPorridge/g2xmc --json state,isDraft,headRefOid,updatedAt
  gh pr checks 47 --repo SweetDumplingPorridge/g2xmc
  ```
- [ ] 无新增量 → 写“本轮无新工作”，只更新本文件，不发评论。

## 未结事项（按优先级）

- [ ] **#47（T1–T8 未跑）**：等测试组实机；确认整栈构建下 C2S 默认门控仍关闭。
  合入前确认 D86 顺序：先 #42，合并后 #47 的 diff 应只剩 S3c。
- [ ] **#42（S3-1..12 未跑）**：CI 结果补齐后复核；确认 D80 仍记录为已知缺口。
- [ ] **#46 R1–R7（已合并，未实机）**：在 main `9f9a0a4`（或更新）补验；失败开 issue（可复用 #45）。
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
- `grep` 工具搜 `src` 可能返回 no matches；用 `Select-String -Path ... -Pattern ...` 回退。
- 决策编号已到 D88；新号从 D89 起，正文与索引行同时改。
- 26.2 事实：`Minecraft` 无 `screen`（用 `Gui.screen()`）；`TargetingConditions` 会调用 `canAttack`；
  `Mob.getTargetUnchecked()` 存在。
- 已合并 ≠ 已实机 ≠ 可对玩家开放（D87）。
