# G2xMC 交接索引

> 2026-12-12：交接文档按组拆开维护。**每组只改自己的文件**；不要把整份 HANDOFF 改写成
> 自己组的视角，也不要覆盖别组文件。本文件只做索引和共享事实。

| 组 | 交接文件 | 启动提示 |
| --- | --- | --- |
| 程序组 | [`handoffs/program/HANDOFF.md`](handoffs/program/HANDOFF.md) | [`handoffs/program/PROMPT.md`](handoffs/program/PROMPT.md)；子代理 `.commandcode/agents/g2-program.md` |
| 审核组 | [`handoffs/review.md`](handoffs/review.md) | [`handoffs/review-prompt.md`](handoffs/review-prompt.md) |
| 测试组 | [`handoffs/test.md`](handoffs/test.md) | [`handoffs/test-prompt.md`](handoffs/test-prompt.md) |
| 美术组 | [`handoffs/art/HANDOFF.md`](handoffs/art/HANDOFF.md) | [`handoffs/art/PROMPT.md`](handoffs/art/PROMPT.md)（`handoffs/art.md` 已拆分，仅作指针） |
| 安全整改组 | [`handoffs/security/HANDOFF.md`](handoffs/security/HANDOFF.md) | [`handoffs/security/PROMPT.md`](handoffs/security/PROMPT.md)；子代理 `.commandcode/agents/g2-security.md` |

## 共享事实（2026-12-13）

- `main` = `cc19d72`：**S3 已全部合入**——#42（`0c24633`，squash，S3a/S3b/进度包，255 单测 /
  183 GameTest）与 #47（`cc19d72`，squash，S3c 战术背包，255 单测 / 185 GameTest）；
  #39 S1+S2、#41 文档、#44 D82、#46 D83、#49–#52 handoff/D89 基线均已合并。
- **#53** 云端文档 PR（`701357f`）：修正 g2-security 启动引用；本地审核 **APPROVE**
  （评论 7668400233，文档-only、CI 5/5）；等云端合并。
- **#48** 测试补强（`74b23e1`，Draft，CI 5/5）：真实 `SwellGoal` 缓存 + 逐 tick 回落 +
  主动点燃对照；test-only，不阻塞产品。
- **#46 的实机遗留**：C3c 阈值瞬间、C2 预锁定、E 的苦力怕/末影人完整回归、B1/B2/B3
  仍待测试组；R1/C2 在 main 有 PASS，不把 GameTest 当实机 PASS。
- **#34** 仍 Draft，等测试组按新 SHA 复跑；#35/#36/#37 是美术/工具链；#43 已关闭（被 #44 取代）。
- **D80 仍是放开普通玩家入口前的硬门槛**：两次 tick 之间“改完又改回”不可见；
  C2S 入口保持默认关闭（`-Dg2xmc.combatBackpack=true` + GAME MASTER）。
- **D86 已执行完毕**：#42 先 squash 合入，再把 #47 同步到新 main；#47 的 diff 已缩到 S3c。
  T1–T8 仍须在 main 上实机，未跑项不记 PASS。
- 决策：D74=#34，D75=#37，D76–D78=#39，D79=#41，D80/D81=#42，D82=#44（已合并），
  D83=#46，D84=#42（进度包），D85=#47（S3c 屏幕），D86=#47（整栈合并顺序），
  D87=开发期合并，D88=#49（披露边界与交接文档授权边界）；新决策从 **D89** 起。
- 规则：不 force-push、不改已发布提交信息；真实客户端/专服/画面验证归测试组，程序组不直接
  联系测试组，实机请求经审核组转交。
- **安全整改线**：PR #13（`45c67e1`）与 PR #26（`a056f8e`，issue #25 四轮复审）均已合入 main；
  **#16**（SEC-07 依赖校验，`aac9ef4`）仍 Open，由该线认领；issue #12 只剩 SEC-07
  与分支保护/secret scanning/生产 RCON（维护者核对）。新号从 D89 起。

## 为什么拆开

上一版共享 `HANDOFF.md` 被审核组整体改写成审核视角（角色、禁改代码、PR 状态也变旧），
程序组/测试组/美术组再读会串组。现在每组维护自己的文件，索引只保留跨组共享事实。
