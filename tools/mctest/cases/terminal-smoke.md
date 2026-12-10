# 真客户端 Smoke：放置通讯台并右键

类型：**单真客户端**（MCTest 26.2）· 夹具：干净平坦测试世界 · 交接验收用例

## 前置

- 工作树：独立测试工作树，提交 SHA 记录在反馈里。
- `./gradlew build` 通过；`./gradlew runClient` 能启动到主菜单。
- MCP server 已通过 `.mcp.json` 连上；`mc_wait_ready` 返回就绪。
- 测试存档只放在 `run/client/saves/mctest-26.2`；不碰个人存档。

## 步骤

1. `mc_world_create`：名字 `mctest-26.2`，平坦世界，创造模式。
2. `mc_world_join`：进入世界后 `mc_player` 确认 `level=g2xmc 测试世界`、`gameMode=creative`。
3. `mc_command`：`/give @s g2xmc:camp_terminal 1`；`mc_snapshot` 断言背包有该物品。
4. `mc_select_item`：选中 `g2xmc:camp_terminal`。
5. `mc_place`：在玩家脚下前方 2 格放置；`mc_block` 该坐标断言 `g2xmc:camp_terminal`。
6. `mc_use_on`：右键该方块（真实 `useItemOn` 路径）。
7. `mc_wait_for`：`chat: 通讯台`，超时 10s。
8. `mc_snapshot` + `mc_player` + `mc_screenshot`：保存聊天截图与结构化状态。
9. `mc_logs`：抓取本次 `[g2xmc]`、`Missing model` 与 `通讯台` 行。
10. `mc_close_all`：关闭本轮启动的所有客户端；确认无残留进程。

## 断言

- PASS：聊天出现 `通讯台 <8位>（临时交互，GUI 由美工组接入）`，并跟三行设施
  （`出征队员更换台/武器库/废料回收台 — 免费首次`），overlay 出现
  `用 /g2 camp buy <设施> 购买`。
- 允许并记录：`Missing model for variant: 'Block{g2xmc:camp_terminal}'`（已知美术缺口，
  不判 FAIL；见 D74/PR 说明）。
- FAIL：聊天无「通讯台」；方块未放置；右键无反应；客户端崩溃；进程残留。

## 证据

`run/mctest-evidence/<timestamp>/`：

- `terminal-smoke.png`（截图）
- `terminal-smoke.json`（mc_snapshot/mc_player/mc_block 的原始返回）
- `latest.log`（裁剪到本次会话，含 `Missing model`/`通讯台`）
- `sha.txt`（`git rev-parse HEAD` 与 `git status --short`）

## 复跑

同一条命令/同一组 MCP 调用在**干净夹具**上连续跑 **2 次**；第一次失败必须保留，
不得删掉失败截图或日志后重跑充数。两次都 PASS 且无残留进程，才算交接验收通过。

## 已知边界

- 这是单真客户端；双客户端/真服务端重启/不同维度争抢首免是后续用例，不在本 smoke 内。
- 通讯台模型缺失不会阻止服务端交互；截图里黑紫格是已知美术项。
- 不在此用例开放玩家付费入口；付费路径仍 admin-only。
