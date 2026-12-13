# 测试组交接（test）

> 只由测试组维护；报告格式以本文件与既有 PR 评论为准，`docs/TEST-GROUP.md` 当前不存在。
> 测试组只记 PASS / FAIL / BLOCKED / NOT RUN，不改产品代码；结果经审核组回传，但必须发布到
> 对应 PR/issue 评论区。合并 ≠ 实机通过 ≠ 对玩家开放（D87）。

## 0. 角色与边界

- 在真实 Minecraft 26.2 / Fabric 客户端或专服上执行验收；GameTest/无头只作回归，不替代
  画面、握手、输入、双人、断线、重启。
- 不审代码、不 merge/push、不代发 APPROVE/BLOCK、不改产品 `src/`、不动其它组 worktree。
- 只写 `handoffs/test*.md`、自己的测试脚本和 `run/mctest-evidence/`；不提交 run/build/存档/密钥。
- 每轮只回收本轮 PID/端口；结束停客户端/专服并清理不必要磁盘。

## 1. 当前状态（2026-12-13）

- **main = `9f9a0a4`**（`fix: keep downed combat state consistent (#46)`）：含 #44（D82）+
  #46（D83/D87）。#39、#41、#44、#46 均已合并。
- **#42 Draft**（`10c9b7a`，S3a/S3b + D84；D86：先 #42 再 #47）。
- **#47 Draft**（`2a50b79`，S3c 屏幕整栈；T1–T8 清单已发布，全部未实机）。
- **#34 Draft**（`154732b`，M2/#31）；**#37 Draft**（`094f9c7`，MCTest 工具链）；
  **#35/#36** 美术，视觉验收按 V-1..V-7 分项。
- 开放 issue：#45（downed，已由 #46 实现）、#38（S3）、#40（Mod 路线）、#31（M2）、
  #22（战斗态反馈）、#17（手册）、#12（安全）、#9（图标）。

## 2. main 上 R1–R7（#46 合并后清单）

最新清单：#46 评论 [7658702126](https://github.com/SweetDumplingPorridge/g2xmc/pull/46#issuecomment-7658702126)。

| 项 | 状态 | 证据/边界 |
| --- | --- | --- |
| **R1 死亡屏/门控** | **PASS**（main `9f9a0a4`） | 倒地超时 DeathScreen 无 G2 HUD；health=0、food=20、sat=5；`20261212-main-9f9a0a4/` |
| **R2 双人扶起（B1）** | **BLOCKED** | 无第二真客户端 harness；GameTest 覆盖，不是实机 PASS |
| **R3 断线/重生（B2/B3）** | **NOT RUN（main）** | 需专服断线/重连；`3fc` 合成有旧重生证据，不平移 |
| **R4-C1 四变种** | **NOT RERUN（main）** | `3fc4877` 有四变种无目标证据；main 未全量 |
| **R4-C2 先锁定→倒地** | **PASS**（main） | 骷髅先打到 17.9 HP，再 `/damage 400` 倒地；health=1，退战被拒，无追加攻击 |
| **R5-C3a/b** | **PASS（`62da367`）** | 自然膨胀停、打火石点燃仍爆；main 未重拍 |
| **R5-C3c 阈值瞬间** | **BLOCKED（夹具）** | `Fuse:2` 在 `/damage` 到达前已爆（实体消失、health=1）；GameTest swell=29 覆盖；不判 FAIL |
| **R6 命令/按键** | **PASS（命令）/记录（按键）** | `/g2 combat off` 返回“倒地中无法退出战斗”；TOGGLE 静默无状态变化 |
| **R7 非倒地 AI** | **PARTIAL** | 普通苦力怕对照爆炸、骷髅/蜘蛛正常伤害；末影人瞪视未确认 |

## 3. 已发布反馈（最近）

| 对象 | 内容 | 链接 |
| --- | --- | --- |
| main `9f9a0a4` | R1/C2 PASS；C3c 夹具 BLOCKED；R2/R3 等未跑 | https://github.com/SweetDumplingPorridge/g2xmc/pull/46#issuecomment-7659474777 |
| #46 `62da367` | C3a/C3b PASS；A1–A3 PASS；160 GameTest | https://github.com/SweetDumplingPorridge/g2xmc/pull/46#issuecomment-7658215687 |
| #46 `3fc4877` | 保留继承目标；四变种无目标证据 | https://github.com/SweetDumplingPorridge/g2xmc/pull/46#issuecomment-7657466427 |
| #46 合成 `6bba579` | main+#46 合成；A/B/C/D 部分 | https://github.com/SweetDumplingPorridge/g2xmc/pull/46#issuecomment-7652410165 |
| #46 `1077655` | A1–A3、C3a/b PASS；C1/C2/C3c 未跑 | https://github.com/SweetDumplingPorridge/g2xmc/pull/46#issuecomment-7651641205 |
| #44 `7c94f5d` | 时辰图/护盾轨；624 GUI2；V-7 部分 | https://github.com/SweetDumplingPorridge/g2xmc/pull/44#issuecomment-7655187600 |
| #44 `226d59f` | DeathScreen HUD/S2 门控复验 | https://github.com/SweetDumplingPorridge/g2xmc/pull/44#issuecomment-7653692962 |
| #39 `c2cbfcd` | 重生生命周期；门切维度 PASS | https://github.com/SweetDumplingPorridge/g2xmc/pull/39#issuecomment-7649621610 |
| #35 `8d68c53` | 战斗界面 V-1..V-6 矩阵 | https://github.com/SweetDumplingPorridge/g2xmc/pull/35#issuecomment-7648024745 |
| #39 `dd06fb1` 死亡 | 死亡/重连生命周期 | https://github.com/SweetDumplingPorridge/g2xmc/pull/39#issuecomment-7645069365 |

## 4. 测试方法（已验证）

- 工作树：`.wt/<topic>-<sha>`；产品 SHA + 可选工具链 `094f9c7`；跨分支只做测试合成，记录
  `sha.txt`，**不推送**。
- 构建：`JAVA_HOME` 指向本机 JDK 25；`./gradlew.bat build`（单元 248，
  以当轮为准）；`./gradlew.bat runGameTest`（#46 160 项）。
- 客户端：`runClient`，隔离 `run/client`；MCTest 控制 25599；专服 25598；游戏 25566；只绑
  127.0.0.1。脚本按 `tools/mctest/*.mjs` 的 WS 调用（`status`/`command`/`screenshot`/
  `snapshot`/`click`/`world.*`）。
- 窗口：`options.txt` 用 ASCII；GUI scale 2；截图记录实际窗口与逻辑 GUI；`overrideWidth`
  不生效时用 `SetWindowPos` + MCTest `status.pid`。
- 世界：flat、normal、cheats；清场 `kill @e[type=!minecraft:player]`（peaceful 清不掉
  necromorph）；真死亡用 `/kill` 或 `/damage`；倒地用 `/damage @s 400`。
- 证据：`run/mctest-evidence/<date>-<topic>/`，含 `sha.txt`、JSON、关键截图、必要的
  `gametest*.log`；不带原始存档/令牌。

## 5. 已知缺口 / 夹具边界

- **GameTest flaky**：main 首次本地跑出现 `a dead cow without attack_damage did not convert`，
  重跑 160/160 PASS；首次日志保留，不把单次 flaky 当稳定绿。
- **C3c 阈值**：`Fuse:2` + 下一条 `/damage` 有时序竞态，常在倒地前爆炸；优先用 GameTest
  精确 tick，实机未命中的写 BLOCKED，不判产品 FAIL。
- **C2 预锁定**：部分变种正常追击时 `Target` NBT 不输出；用“先掉血”证明已锁定，再倒地。
- **双人/断线**：没有第二客户端/专服断线 harness；R2/R3 只能 BLOCKED/NOT RUN，不能拿
  GameTest 冒充。
- **末影人**：瞪视/传送夹具未稳定；R7 只到 PARTIAL。
- **死亡屏脱节**：曾见 DeathScreen Respawn `active:false` 而服务端仍 alive；独立状态项，
  不要混入 #44 门控结论。
- **624**：目标 640 实际截图 624×321；必须记实际尺寸，不能只写目标值。
- **磁盘**：每轮清 build/.gradle/run 世界/中间截图；只留结构化证据（约 3–8 MB/轮）。

## 6. 反馈格式

1. 对象与构建（产品 SHA、工具链/合成 SHA、build/GameTest 计数、首败重试）。
2. 逐项表：清单项 / PASS/FAIL/BLOCKED/NOT RUN / 实测与证据。
3. 结论：已覆盖、未覆盖、独立缺陷归属；不写 APPROVE/BLOCK。
4. 证据路径与清理状态（端口/进程/磁盘）。
5. 不在报告里伪造 PASS；合并后问题走 issue/新 PR（可复用 #45）。

## 7. 下一步交接

- 在 main/后续 head 补 R2（双人 harness）、R3（专服断线/重生）、R4-C1、R5-C3a/b、R7。
- C3c 用 GameTest 精确 tick/更细夹具；未命中记 BLOCKED。
- 等 #42/#47 的审核清单推进 S3；#35 剩余视觉、#34/#37 按 `test-todo.md`。
- 每轮先查最新评论/head，最新清单优先；旧项被完全覆盖可 SKIP 并写明理由。
