# MCTest 实机测试工具（开发环境专用）

MCTest 26.2 是 g2xmc 的**开发期**实机控制层：它作为 `localRuntime` 只出现在
`runClient` 的 classpath，**不会进入 jar / POM**，控制端口只绑定 `127.0.0.1:25599`。
它走 Minecraft 自己的输入与 `MultiPlayerGameMode`，服务端会把操作当成真实玩家校验。

## 已接入

- `build.gradle`：`maven.coolerpromc.com` + `mctest-fabric-26.2:26.2.0.2`（`localRuntime`）。
- `.mcp.json`：MCP stdio server `npx -y mctest-mcp`，端口 `25599`。
- 环境：Minecraft `26.2`、Fabric API `0.161.0+26.2`、Fabric Loader `0.20.1`、JDK 25。

## 使用

```bash
# 1. 启动开发客户端（隔离目录 run/client）
./gradlew runClient

# 2. 另开终端，让支持 MCP 的 Agent 通过 .mcp.json 连接；首条命令：
#    mc_wait_ready
#    之后用 mc_world_create / mc_world_join / mc_command / mc_use_on /
#    mc_player / mc_block / mc_screenshot / mc_close_all
```

MCP 不便接入时，先评估本地桥接（直接对 `127.0.0.1:25599` 讲 JSON-RPC）；
仍跑不通再评估 **MC Pilot**（`npm i -g @kzheart_/mc-pilot`，CLI + JSON，支持 26.2，
但它管理自己的 vanilla 客户端，不是本仓库的 `runClient`）。

## 第一条真客户端用例

`tools/mctest/cases/terminal-smoke.md`：启动 → 等待就绪 → 平坦测试世界 →
`/give` 终端 → 放置 → 右键 → 断言聊天出现「通讯台」→ 截图 → `mc_close_all`。
这是交接验收用例，测试组先把它在干净夹具上连续跑两次。

## 约束

- 只用 `run/client` 与独立测试存档；不动个人存档或其他组工作树。
- 测试依赖只在开发环境；`localRuntime` 不打包。
- 控制接口只允许本机；不要转发/暴露 `25599`。
- 每轮结束只回收本轮启动的客户端/服务端进程；按 PID/任务回收，不杀其他 Java/Minecraft。
- 日志、截图、结构化结果放 `run/mctest-evidence/<timestamp>/`；原始日志、令牌、存档不上传 GitHub。
- GameTest 用于把发现的 BUG 固化成回归；假人/无头机器人只补服务端覆盖，不替代真实客户端。
