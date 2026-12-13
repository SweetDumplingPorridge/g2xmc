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

- `main` = `1c1e00b`：**S3 全部合入**（#42 `0c24633`、#47 `cc19d72`）；**S4 配件**已合入
  （#56 `b3c53dc`，273 单测 / 189 GameTest）；**数字键热键栏修复**已合入
  （#57 `563f3f8`，275 单测 / 190 GameTest）；#58 记录 D90。
- **#53** 云端文档 PR（`701357f`）：修正 g2-security 启动引用；本地审核 **APPROVE**
  （评论 7668400233，文档-only、CI 5/5）；等云端合并。
- **S3 T1–T8**（main `cc19d72`）：T1 的 E/改键/鼠标中键 PASS，真正侧键 BLOCKED，
  **数字键 1–9 FAIL（#55，已由 #57 修；真实客户端复测 NOT RUN）**；T2/T3/T4/T5/T7/T8 PASS；
  T5 真实传送门 NOT RUN；T6 BLOCKED。报告 permalink 7669268454，证据
  `run/mctest-evidence/20261213-t47/`（6.35 MB，端口已清）。
- **#57 数字键修复**（`f437683` → `563f3f8`，D90）：客户端 `Minecraft.handleKeybinds` drain
  `keyHotbarSlots`，服务端拒绝与纠正保留；真实客户端 C1–C10 全部 NOT RUN。
- **S4 #56**（`968e589` → `2cadac0` → `b3c53dc`，D89）：配件数据/效果/测试；真实客户端听感、
  画面、多人同步 NOT RUN；S4-4 物品/获取/安装 UI **DEFERRED**；普通入口未开。
- **#48** 测试补强（`74b23e1`，Draft，CI 5/5，test-only）；**#34** 仍 Draft；
  #35/#36/#37 是美术/工具链；#43 已关闭（被 #44 取代）。
- **#46 的实机遗留**：C3c 阈值瞬间、C2 预锁定、E 的苦力怕/末影人完整回归、B1/B2/B3
  （#46 R1–R7）仍待测试组；R1/C2 在 main 有 PASS，不把 GameTest 当实机 PASS。
- **D80 仍是放开普通玩家入口前的硬门槛**：两次 tick 之间“改完又改回”不可见；
  C2S 入口保持默认关闭（`-Dg2xmc.combatBackpack=true` + GAME MASTER）。
- 决策：D74=#34，D75=#37，D76–D78=#39，D79=#41，D80/D81=#42，D82=#44（已合并），
  D83=#46，D84=#42（进度包），D85=#47（S3c 屏幕），D86=#47（整栈合并顺序），
  D87=开发期合并，D88=#49（披露边界与交接文档授权边界），D89=#56（S4 配件），
  D90=#57（数字键客户端输入守卫）；**D91 预留给 D80 槽位方案**，新决策从 **D91** 起。
- 规则：不 force-push、不改已发布提交信息；真实客户端/专服/画面验证归测试组，程序组不直接
  联系测试组，实机请求经审核组转交。
- **安全整改线**：PR #13（`45c67e1`）与 PR #26（`a056f8e`，issue #25 四轮复审）均已合入 main；
  **#16**（SEC-07 依赖校验，`aac9ef4`）仍 Open，由该线认领；issue #12 只剩 SEC-07
  与分支保护/secret scanning/生产 RCON（维护者核对）。新号从 D91 起。

## 为什么拆开

上一版共享 `HANDOFF.md` 被审核组整体改写成审核视角（角色、禁改代码、PR 状态也变旧），
程序组/测试组/美术组再读会串组。现在每组维护自己的文件，索引只保留跨组共享事实。
