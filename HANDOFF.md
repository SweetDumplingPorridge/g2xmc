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

- `main` = `e8ba4a0`（#49/#50 交接文档入库、#51 注册 g2-security；产品代码基线仍是
  `9f9a0a4`，#39 S1+S2、#41 #40 文档、#44 DeathScreen/HUD、#46 倒地状态已合并，不含 #34）。
- **#42** S3a+S3b+S3c 进度包：`10c9b7a`，Draft，255 单测 / 175 GameTest，CI 5/5；C2S 默认关闭。
- **#44** 已合并（`8baf923`，D82）：DeathScreen/HUD、S2 死亡门控、时辰图/布局/键位；
  主世界三档时辰/布局/F1/存活回归实机 PASS；非主世界、GUI3/自动、退出后重开 NOT RUN。
- **#46** 已按 D87 合并（`9f9a0a4`，D83）：四变种/苦力怕目标过滤，苦力怕引信推进前熄灭；
  C3a/C3b 实机 PASS；C3c、E 部分与 B 组仍由测试组跟进，不记 PASS。
- **#48** 测试补强（`74b23e1`，Draft，CI 5/5）：真实 `SwellGoal` 缓存 + 逐 tick 回落 +
  主动点燃对照；test-only，不阻塞产品。
- **#47** S3c 战术背包（D85/D86）：`2a50b79`，Draft，255 单测 / 177 GameTest，CI 5/5；
  含 #42 栈，**D86 顺序：先 #42 再 #47**；不先于 #42 合入；T8 需另带 #46 测试构建。
- **#43** 已关闭（superseded），由 #44 覆盖；不再安排实机。
- **#34** 仍 Draft，等测试组按新 SHA 复跑；#35/#36/#37 是美术/工具链。
- 决策：D74=#34，D75=#37，D76–D78=#39，D79=#41，D80/D81=#42，D82=#44（已合并），D83=#46，D84=#42（进度包），D85=#47（S3c 屏幕），D86=#47（整栈合并顺序），D87=开发期合并，
  D88=#49（披露边界与交接文档授权边界）；新决策从 **D89** 起。
- 规则：不 force-push、不改已发布提交信息；真实客户端/专服/画面验证归测试组，程序组不直接
  联系测试组，实机请求经审核组转交。
- **安全整改线**：PR #13（`45c67e1`）与 PR #26（`a056f8e`，issue #25 四轮复审）均已合入 main；
  **#16**（SEC-07 依赖校验，`aac9ef4`）仍 Open，由该线认领；issue #12 只剩 SEC-07
  与分支保护/secret scanning/生产 RCON（维护者核对）。新号从 D89 起。

## 为什么拆开

上一版共享 `HANDOFF.md` 被审核组整体改写成审核视角（角色、禁改代码、PR 状态也变旧），
程序组/测试组/美术组再读会串组。现在每组维护自己的文件，索引只保留跨组共享事实。
