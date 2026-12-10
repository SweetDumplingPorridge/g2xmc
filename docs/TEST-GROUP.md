# 测试组交接要求（MCTest 26.2 / g2xmc）

状态：有效 · 交接给：测试组 · 工具链：MCTest 26.2.0.2（已接入 `localRuntime`）
基线：`main`（`3d14d77`）+ 分支 `feat/mctest-toolchain` · 审核组：独立复核与裁定

## 0. 角色与边界

你是 G2XMC 测试组的常驻代理。先读 `AGENTS.md`、`CONTRIBUTING.md`、`PROGRESS.md`
和当前任务对应的 Issue/PR（#31、#34）。

职责：建设并运行**可重复的全自动实机测试流**，把实测证据交给本机审核组。
你可以写测试工具、用例、测试夹具和本机 Skill。

不做：

- 不代审、不写正式审核报告、不给 APPROVE/BLOCK；正式报告和裁定只由审核组写。
- 不合并、不推 `main`、不改其他组的分支或工作树。
- 发现游戏逻辑问题：保留现场，交程序组修；你负责复测同一用例。
- 安全与美术问题分别交对应组。
- GitHub 如需记录，由审核组贴正式报告；本机存档、令牌和原始日志不上传。

## 1. 已完成的工具交接（审核组）

- `build.gradle`：`maven.coolerpromc.com/releases` +
  `localRuntime("com.coolerpromc.mctest:mctest-fabric-26.2:26.2.0.2") { transitive = false }`。
  只在 `runClient` classpath，**不进 jar / POM**；控制端口 `127.0.0.1:25599`。
- `.mcp.json`：MCP stdio server `npx -y mctest-mcp`，端口 `25599`。
- `tools/mctest/README.md`：使用与边界。
- `tools/mctest/cases/terminal-smoke.md`：**第一条真客户端交接验收用例**。
- 已核实：MC-Test 仓库有 `26.2` 分支；`minecraft_version=26.2`、`fabric_version=0.161.0+26.2`；
  Maven 上 `mctest-fabric-26.2:26.2.0.2` 的 POM 返回 200。
- **未核实**：真实客户端是否成功加载 MCTest 并接受 MCP 驱动——这是测试组第一件事。
- 备选：本机 MCP 不好接时先评估本地桥接（直接对 `25599` 讲 JSON-RPC）；仍不通再评估
  **MC Pilot**（`npm i -g @kzheart_/mc-pilot`，CLI + JSON，支持 26.2；它管理自己的 vanilla
  客户端，不是本仓库的 `runClient`）。
- GameTest（`./gradlew runGameTest`）用于把 BUG 固化成回归；假人/无头机器人只补服务端覆盖，
  **不能**替代自定义 GUI、HUD、输入或双真客户端验收。

## 2. 独立环境与安全

- 使用独立测试工作树并锁定提交 SHA；使用单独的客户端实例、端口和测试存档。
- 控制接口只绑本机；不要转发或暴露 `25599`、`25565`。
- 不动个人存档、其他组工作树或生产配置；测试依赖只在开发环境加载，不进发布 JAR。
- 清理：设置总超时和独立清理机制；失败、取消或 agent 中断时**只回收本轮启动的进程**，
  按 PID/任务回收；不要 `taskkill /IM java.exe` 或杀其他 Minecraft/Java 进程。
- 日志、截图、结构化结果放 `run/mctest-evidence/<timestamp>/`。

## 3. 最小闭环（先跑通）

一条命令完成：

```
构建 → 启动客户端 → 等待就绪 → 进入测试世界 → 执行一个已实现的交互
→ 断言结果并截图 → 正常退出
```

使用 `tools/mctest/cases/terminal-smoke.md`。在**干净夹具**上连续跑 **2 次**；
不靠人工点击、不留进程、第一次失败保留，才算闭环跑通。暂不追求全量覆盖。

## 4. 第一批用例（#31 / #34，闭环通过后）

1. **真服务端重启**：真服务器进程结束后，用同一测试档启动；真客户端重新 JOIN；
   核对扣款与授权不重复、不丢失。
2. **赠品**：首次免费获得赠品、拾取后重启；查重与补发；未接通的路径标 `BLOCKED`。
3. **双真客户端**：两个客户端在不同维度争取同一类设施的首免；记录并发结果与拒绝原因。
4. 只用隔离测试环境和已有测试入口；**不为跑通测试开放玩家付费**（付费入口仍 admin-only）。

固定步骤和断言用于回归；让 agent 自由探索只用于发现新问题，发现后把操作收敛成能复跑的用例。

## 5. 已知声明项（别当新 BUG 报，按此判断）

- 通讯台模型/贴图缺失：`Missing model for variant: 'Block{g2xmc:camp_terminal}'`，黑紫格；
  美术组负责，D74/PR 已声明。
- 赠品目前只有废料回收台有物品（弹药压机）；武器库/出征台没有物品，`isGiftDue` 恒 false。
- 新档信用点为 0，本切片没有信用点来源；付费第二笔 40 信用点只能靠 GameTest 预置。
- 活塞推走终端：旧营地仍 active、新位置又建营地——**程序组待修**，测试组复测同一用例。
- 下界右键终端：按 owner 裁定应像原版床一样爆炸——**新需求**，程序组待实现。
- 玩家与终端距离校验、JOIN 钩子端到端、赠品 `giftDone` 原子性、付不起的完成回执、
  `settled` 无界：均在 #31，未完成。

## 6. 反馈格式（每轮给审核组，不写正式结论）

至少包括：

1. 测试对象与实际运行的 Git SHA。
2. 环境与组件版本（MC、Fabric API、Loader、JDK、MCTest、MCP server）。
3. 可复跑命令。
4. 用例列表与 PASS / FAIL / BLOCKED / NOT RUN。
5. 每条的预期与实测。
6. 截图、日志、结构化结果的位置。
7. 失败归属：产品 / 测试工具 / 环境；不确定标“待确认”。
8. 重试保留第一次失败；缺证据不能标通过。
9. 明确标注用例类型：GameTest / 无头测试 / 单真客户端 / 双真客户端。

## 7. 首份任务

1. 接收工具交接，在独立环境里验证 MCTest 26.2 真的加载（不是只看依赖解析）。
2. 跑通并**复跑两次** `terminal-smoke`。
3. 交首份测试反馈（按第 6 节格式）。
4. 闭环通过前不扩展全量用例；未接通路径标 `BLOCKED`，不自行修游戏逻辑。
