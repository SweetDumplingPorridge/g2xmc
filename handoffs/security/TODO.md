# 安全整改线短期任务（更新：2026-12-13）

> 状态：`[ ]` 待做 / `[~]` 进行中 / `[x]` 完成。每轮结束把完成的搬到 `HANDOFF.md` 的「已交付」。

## 下一轮开始时（先做）

- [ ] 查 `#16` 有无新 head / 新评论；查 issue `#12` 有无新回复。
  ```powershell
  # 需要代理时由操作者先设置 HTTPS_PROXY / HTTP_PROXY（文档不写死主机与端口）
  gh pr view 16 --repo SweetDumplingPorridge/g2xmc --json state,headRefOid,updatedAt
  gh pr view 16 --repo SweetDumplingPorridge/g2xmc --json comments
  gh issue view 12 --repo SweetDumplingPorridge/g2xmc --json state,comments
  ```
- [ ] 无变化 → 写「本轮无新工作」，只更新本文件后停。

## 未结事项（按优先级）

- [ ] **P1 / #16 SEC-07**：可信上游基线。干净缓存 + 可信仓库生成
      `verification-metadata.xml`，逐项比对差异，在待合并 SHA 上跑严格校验 build + gametest，
      证据写回 #16。网络受限就记 NOT RUN。
- [ ] **P3 旁观者覆盖**：把 `ActionGate` 的判定做成表驱动单测（存活/倒地/死亡/旁观 ×
      技能/开火/换弹/开镜/切槽），补上当前无自动化覆盖的那一支。
- [ ] **P3 CodeQL 抽取核实**：从真实运行日志确认客户端类进入数据库。
- [ ] **P3 CodeQL 依赖解析韧性**：`Analyze Java` 直接走 Maven Central，遇 429 限流即失败
      （2026-12-12 在纯文档 PR 上出现过一次，重跑通过）；`build` 走镜像不受影响。
      可考虑让该作业复用 `setup-gradle` 的依赖缓存，或对依赖解析加一次重试。
- [ ] **P3 连接层限流**：确认生产服实际限制并写进 `SECURITY.md`，
      避免把 `RequestBudget` 说成传输上限。
- [ ] **收尾 issue #12**：SEC-07 有证据后再勾；分支保护 / secret scanning / 生产 RCON
      标为维护者核对，不代填。

## 维护动作（每轮）

- [ ] 有新证据 → 更新 `handoffs/security/HANDOFF.md` 第 1/3/4 节。
- [ ] 阶段变化 → 更新 `handoffs/security/PLAN.md`。
- [ ] 本文件勾掉已完成、追加下一轮项。
- [ ] 若开了新 PR，补进 `handoffs/security/HANDOFF.md` 的 PR 地图。

## 已知缺口 / 提醒

- **只 add 自己改过的路径**：即使 `handoffs/` 已入库，也不要 `git add -A`
  （会带上别人的 WIP 与未跟踪的临时文件）。
- **`handoffs/` 已由 PR #49 纳入版本控制**（`docs/handoffs-tracking`）。
  合入前，各组在主工作区的副本仍是**未跟踪**状态；合入后各组需自行 `pull`，
  本地未跟踪副本与入库内容可能不一致，先比对再决定保留或丢弃。
  本线不替别组处理他们的本地副本。
- 主工作区 `<repo>` 当前检出在别组分支上；
  **不要在这里提交**，否则文档会落到别人的分支。要提交必须先开隔离 worktree。
- `grep` 工具在本仓库可能返回 no matches（`src`、`DECISIONS.md` 都遇到过），
  改用 `Select-String` 或 `read_file`。
- `security/issue25-audit`（`.wt/sec25`）与 `security/audit-2026-12-07` 均已合并，
  仅作历史参考，**不要在上面继续提交**；新工作从 `origin/main` 重开 worktree。
- 决策编号：D88 已由披露边界占用，**新号从 D89 起**；D64/D65/D68 是本线的，不要复用。
- 不擅自 `runClient`；实机验证需 owner 同意。
- 合并 ≠ 实机通过 ≠ 可对玩家开放；三者分开写。
- 已知 flaky：`a dead cow without attack_damage did not convert`（既有测试，偶发，
  重跑可过）；不要把它当成自己改动引入的问题，也不要顺手改它。
