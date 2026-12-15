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

## 1. 当前状态（更新：2026-12-16）

- **最新实机基线 = `d7c4285`**（`origin/main`，含 #97 S6-3/D102、#98 文档、#99 测试夹具 +4 行；
  非测试产品源码同 `d5ee5b2`；D102 聚焦实机见 §1f，报告 PR #97 评论）。工具链 `094f9c7`；
  测试用合成 `0eb5d10`（`test/d102-d7c4285`，仅本地，未推送）。
- **上一轮实机基线 = `ceb8496`**（`origin/main`，产品源码同 `9b5c9df` / #94 head `e9df70d`；
  S6-2 rev3/rev4 聚焦复测见 §1e，报告 PR #94 评论
  [7745985412](https://github.com/SweetDumplingPorridge/g2xmc/pull/94#issuecomment-7745985412)）。
  工具链 `094f9c7`；测试用合成 `26a487a`（仅本地，未推送）。
- **本轮实机基线（前一轮） = `cc19d72`**（`feat: add the S3c tactical combat backpack screen (#47)`，
  含 `0c24633` = #42 S3a/S3b）。#39、#41、#44、#46、#42、#47 均已合并；
  `origin/main` 现为 `3784a00` = `cc19d72` + #54（仅 HANDOFF/docs/handoffs 文档，产品源码无差异）。
- **#47 T1–T8 已实机**（`cc19d72` + 工具链 `094f9c7` 的测试用合成 `db04b44`，未推送）：
  报告已发布，见 §4；逐项状态见 §2。**数字键 1–9 新 FAIL → issue #55**。
- **#34 Draft**（`154732b`，M2/#31）；**#37 Draft**（`094f9c7`，MCTest 工具链）；
  **#35/#36** 美术，视觉验收按 V-1..V-7 分项。
- 开放 issue：#55（战斗内数字键 1–9，本轮新开）、#45（downed，已由 #46 实现）、#38（S3）、
  #40（Mod 路线）、#31（M2）、#22（战斗态反馈）、#17（手册）、#12（安全）、#9（图标）。
- **2a/2b 实机基线 = `cd7df8a`**（产品；含 #79/D98、#81/D99、#78/D97）；测试用合成
  `050a1b6`（未推送）。`build` 355/42、`runGameTest` 242/242，非实机 PASS。
  2a 大部 PASS、2b S-1..S-12 大部 PASS；S5-3 **NOT RUN**（造不出噪音事件）。
  证据 `run/mctest-evidence/2026-12-14-2ab/`（≈1.8 MB）；端口已清。

## 1b. 2a/2b 配件 UI 实机（`cd7df8a`，已实机 + 已发布）

对象：产品 `cd7df8a` + 工具链 `094f9c7` → 测试用合成 `050a1b6`（未推送，非发布候选）。
窗口 854×480→逻辑 427×240（guiScale 2），另做 270×151；`-Dg2xmc.attachments=true`
与 `-Dg2xmc.noiseHud=true` 由仓库外 init script 注入，未改产品文件。
证据：`run/mctest-evidence/2026-12-14-2ab/`（`sha.txt`、`summary.json`、`s5/`、`s3/`、
`gate/`、`control/`、`mp/`、`rebind/`、`small/`、`reconnect/`、`s53*`）。

| 项 | 状态 | 实测/边界 |
| --- | --- | --- |
| **2a J 开/关** | **PASS** | 默认 J 无冲突；Esc + 面板 Exit 热区关闭；改键 U 后 J 失效、U 生效 |
| **2a 安装/卸下** | **PASS** | 2→1、组件 `muzzle:"g2xmc:suppressor"` 同步；卸下 1→2、组件清空；光学槽同样 |
| **2a 占用/满包/改名** | **PASS** | 占用槽=卸载；满包不写不掉落；改名件被拒且不被改/耗 |
| **2a 取消/重复** | **PASS** | 换槽作废旧确认；连点只装 1 次；死亡/切维度/战斗关屏 |
| **2a 语言/尺寸** | **PASS** | zh_cn 无 raw key；小尺寸分支不崩 |
| **2a E-6 DENIED/THROTTLED** | **NOT RUN** | 面板开着撤权会先关屏，`waiting>0` 挡住重发，打不到额度 |
| **2a E-10 旧服务端** | **BLOCKED** | 无旧服务端夹具 |
| **2a E-11 抓包** | **NOT RUN** | 桥接无抓包 |
| **2b 补给/安装/卸下** | **PASS（S-1..S-7、S-9、S-11、S-12）** | 空手可补、重复锁定、安装→卸下、光学槽、满包、改名样本、换操作取消、撤权 200 ms 自关 |
| **2b S-8 旧服务端** | **NOT RUN** | 未建旧服务端 |
| **2b S-10 双人** | **BLOCKED** | 只有一个客户端；未搭第二 harness |
| **S5-3 包/门控** | **NOT RUN** | 服务端开关已起、`/g2 noise` 可用，但造不出噪音事件；发包路径未执行 |

附注（不判产品 FAIL）：自然双击确认需第三下（`mouseClicked` 丢 `doubleClick`）；
动作栏回执在任何屏幕开着时都不显示（vanilla 对照相同）；`key.g2xmc.combat_fire`
默认 F 与 vanilla `swapOffhand`=F 冲突，很可能是本轮打不出枪/噪音的原因；桥接
`window.resize`/`keybind` 语义与名字不符。**S5-3 的 HUD 画面尚未交付，不能算实机 PASS。**

## 1c. #85 开火键聚焦复测（`be0b4f0`，已实机 + 已发布）

对象：产品 `be0b4f0`（含 #85 默认 F→B）＋工具链 `094f9c7` → 测试用合成 `91093a0`
（未推送）。`build` 355/42；本轮只改客户端默认键，`runGameTest` 未跑。
证据：`run/mctest-evidence/2026-12-15-firekey/`（`sha.txt` + 6 个 run 的 report/json/jpg）。

| 项 | 状态 | 实测/边界 |
| --- | --- | --- |
| **K-1 默认键** | **PASS** | 首启 `options.txt`、keybinds RPC、日志均为 `B fire` |
| **K-2 B 开火** | **PASS** | 生存按 B 每次恰好 1 条 `FIRE` 噪音事件；副手不变 |
| **K-3a F 开火** | **PASS** | 生存按 F 不发火、不扣弹 |
| **K-3b F 副手** | **PASS** | 创造按 F 不发火，副手照常交换 |
| **K-4 B 创造** | **PASS** | 创造按 B 只开火、副手不变（修复基线） |
| **K-5 改键持久化** | **PASS** | 改 B→K 并重启后仍为 K；K 开火、B 无动作 |
| **K-6 旧配置冲突** | **PASS** | 旧 `options.txt` 仍为 F，复现“F 同时开火+换副手”的冲突 |
| **K-7 噪音字段** | **PASS** | `#seq/t/kind/位置/半径/响度/来源` 齐全 |
| **K-8 F3+B** | **PASS** | 仍切换 hitboxes |
| **S5-3 发包** | **NOT RUN** | 无 HUD 接收器，不猜 PASS |
| **专服/多人/按键截图** | **NOT RUN** | 未跑 |
| **G 换弹事件** | **BLOCKED（夹具）** | 新枪 reserve=0，服务端拒绝，未产生 RELOAD |

独立观察：本夹具生存模式按 F 仍交换副手，与审核预期不同；单独记录，不判 FAIL。

## 1d. S6-2 听觉优先状态机实机（`b9e87a3`，已实机 + 已发布）

对象：产品 `b9e87a3` + 工具链 `094f9c7` → 测试用合成 `931e58a`（未推送）。`build` 395/47；
隔离 `runServer`（127.0.0.1:25565，flat/seed 4711，RCON）+ `runClient`（MCTest 25599）；
证据：`run/mctest-evidence/2026-12-15-s6-2/`（`run0-core/bodies/combat/extra2/timing`、
`priority-hearing-first`、配置/日志、截图）。

| 项 | 状态 | 实测/边界 |
| --- | --- | --- |
| 听觉盒 | **PASS** | 水平 8 格内触发；14 格/竖直 13 格（> r/2）不触发（`B-hearing-box.json`） |
| HEARING_FIRST / VISION_FIRST | **PASS** | 听觉优先走向声源（maxZ 8.65、未锁玩家）；VISION_FIRST 走向玩家（maxX 7.58） |
| DWELL/返回 | **PASS** | 到达 8.64；停留 5107 ms≈102 tick，漂移 0.053；返回 2.7 s（`C-dwell-return.json`） |
| 不可达超时 | **PASS** | x 5.27 抵墙，约 8 s 回锚点后 CALM（`D-unreachable.json`） |
| DWELL 被打反击 | **PASS** | dx −2.52；`HurtByTargetGoal` 保留（`E-dwell-hurt.json`） |
| 5 身体调查/COMBAT | **PASS** | 僵尸/骷髅/蜘蛛/苦力怕爆炸/末影人均命中或爆炸 |
| 丢目标 20 tick | **PASS** | 去最后确认位置（1.85 格内、maxZ 2.33），不追 20 格外玩家（`C-target-loss.json`） |
| COMBAT 低噪音/高升级 | **PASS** | RELOAD 不打断；远爆炸改去新声源（z 0.5→7.12） |
| 受击反击（6 格不可见） | **PASS** | x 7.5→1.36 并命中（`H-hurt-retaliation.json`） |
| 创造/旁观/倒地 | **PASS** | 不锁定；血量 20/20、1/1、无 DeathScreen |
| 普通非 OP | **PASS** | deop 后仍被攻击（`ordinary2.json`） |
| 换维度 | **PASS** | 回主世界不追远处玩家（`dimension2.json`） |
| 配置冷启动/热改 | **PASS** | 默认/配置 A 冷启生效；运行中热改不生效（仅 SERVER_STARTING），冷重启 B 生效 |
| 非法配置 | **PASS** | 负数/越界/未知 priority/错误类型逐项 WARN + 回退/夹取 |
| `-Dg2xmc.config` | **NOT RUN / BLOCKED** | 新 daemon 触发 Loom cache lock 重建卡住，未拿运行日志 |
| 真双人/断线状态级/同 sequence | **BLOCKED** | 无状态读数/第二客户端；GameTest 覆盖不替代实机 |

**未验证**：真实客户端/专服/多人全部组合、5 身体逐项手感、遮挡/FOV 观感、平衡、专服重启重连。
S6-2 行为实机结果见 PR #90 评论 7739961677；GameTest 395/266 只作回归背景，不是实机 PASS。
**注意**：本表是在 `b9e87a3`（D101 修订二）上跑的；#93（修订三：原版反击 vs 升级声音）与
#94（修订四：`SUSPICIOUS/SEARCHING/RETURN` 拒绝非视觉目标、末影人重取/受击抑制）合入后
需复测 E1..E10（见 #94 复核评论 7743508887），不得把本表直接平移。

## 1e. S6-2 rev3/rev4 聚焦实机复测（`ceb8496`，已实机 + 已发布）

对象：`origin/main ceb8496`（产品源码与 `9b5c9df` / PR #94 head `e9df70d` 一致；
`git diff e9df70d ceb8496 -- src tools` 为空）＋工具链 `094f9c7` → 测试用合成 `26a487a`
（`test/s6-2-rev34`，仅本地，未推送）。`build` **396 单测 / 0 失败**（BUILD SUCCESSFUL 22 s）；
`runGameTest` 本轮未重跑（CI/审核在 `e9df70d`：`All 272 required tests passed`，源码同）。
环境：JDK 25；隔离 `runServer` 127.0.0.1:25565（RCON 25575，flat/4711，normal，online-mode=false）
＋真实 `runClient`（MCTest 26.2.0.2，25599）；窗口 **854×480 → GUI 427×240（scale 2）**；
`-Dg2xmc.debugCommands/attachments/noiseHud=true` 由仓库外 init script 注入。
证据：`run/mctest-evidence/2026-12-15-s6-2-rev34/`（`sha.txt`、`summary.json`、`README.md`、
`core/ core2/ e5-enderman/ low-repeat/ config-short/ config-long/ config-override/`、
`config-files/`、`server-logs/`，≈1.1 MB）。报告：PR #94 comment `7745985412`。

| 项 | 状态 | 实测/边界 |
| --- | --- | --- |
| **E1 末影人 放弃追击/调查声源** | **PASS** | 真实受击得 target 并命中（967 ms，20→18.2）；另一方向 (0.5,100,8.5) 引爆 g2 苦力怕（EXPLOSION 1.0/20）；末影人清目标沿声源列 z -3.32→6.9（到源 1.6，50+ tick，最大 4.1 格/s 无传送），x 恒 0.5，声后血量 16.4 不再掉；全程 `look` RPC 持续对视施压，~6 tick/25+ tick 均未锁回，最后 dwell。`core2` E1；`core/e1-enderman-searching.png`、`core2/e1-enderman-dwell.png` |
| **E2 CALM 对视** | **PASS** | 无声音对视 1.9 s（末影人定住、new noise=0），移开视线后接近并命中（1035 ms，18.2）。`core` E2；`core/e2-enderman-stare.png` |
| **E3 CALM 受击反击** | **PASS（5/5）** | 背后真实受击：僵尸 2235 ms、骷髅 2400 ms、蜘蛛 899 ms、苦力怕接近、末影人 898 ms。`core` E3 + `core2` E3-zombie |
| **E4 SEARCHING 中被连打（5 身体）** | **PASS（5/5）** | 走向声源途中（hitStart z 3.04–4.61）连打 3 次均 Applied 2.0，随后继续走向声源（z 15.67/15.87/18.6/15.87/17.84）；玩家血量 20→20；苦力怕无膨胀/无额外爆炸、存活。`core2/E4-searching-hits.json` |
| **E5 RETURN 中被连打 + CALM 恢复** | **PASS** | 默认 dwell 100/return 160：z≈16 处连打 2 次仍继续回锚点（末影人 15.99→2.16；僵尸 16.02→3.45），玩家 20 不受伤；回 CALM 再击恢复反击（末影人 2.4 s 命中 18.2；僵尸向玩家移动）。`core2/E5-return-hits.json`（僵尸）、`e5-enderman/rev34-e5-enderman-report.json`（末影人干净复跑） |
| **E5b 5 身体调查接管导航** | **PASS（5/5）** | 同场景 5 只听到爆炸后均走向声源（dz 4.49–5.91，末影人 3.29）；`core2/e5b-five-bodies-searching.png` |
| **低响度单条不打断追击** | **PASS** | 消音手枪 FIRE 0.35/半径 3.92：COMBAT（80 HP 村民）单条后仍持续攻击（村民 74→65）；CALM 反击中单条后继续命中（19.2→16.7→11.2）。`low-repeat/rev34-low-repeat-v2-report.json` A/C |
| **窗口内第二条不同低门槛声升级** | **PASS** | 23 tick 内两条不同源（北/南）：升级离开村民走向 P2（z 0.5→2.11，到 P2 1.83、距村民 1.89），村民停止被攻击（68→68）。`low-repeat` B |
| **同来源连续声 / 同 sequence** | **PASS / BLOCKED** | 同源两条不同 sequence 间隔 19 tick → 按 D101 升级向该源移动（z 0.5→-1.11）；同 sequence 重放真实客户端无路径（每次 emit 新 sequence）→ **BLOCKED**（单测/GameTest 覆盖）。`low-repeat` D |
| **配置缩短（walk60/dwell20/return80）** | **PASS** | 日志 `config in force` 生效；dwell 1602 ms；RETURN 受击继续返回（4.49→2.47）且玩家 20；CALM 后恢复追击（2.33→-3.23）；远源 walkTicks 超时 ~3.5 s 折返（maxZ 7.13）回锚点 2.51。首跑 8/9 为 CALM 后采样窗口太短（夹具，`report-first.json` 保留），延长后 9/9。`config-short/` |
| **配置放大（walk120/dwell220/return200）** | **PASS** | dwell 11547 ms（≈220 tick）后 RETURN 回锚点 CALM，玩家 20。`config-long/` |
| **`-Dg2xmc.config` 覆盖** | **PASS** | 仓库外 init script 注入；日志生效 walk=44/dwell=33/return=55（与 `run/server/config` 当时 120/220/200 不同，证明读覆盖路径）；行为 dwell 2000 ms 后 CALM。本轮无 Loom lock（单 runServer + 单 runClient）。`config-override/` |
| **E7 寻路（掩体/高台/水边）** | **NOT RUN** | 本轮聚焦项，未跑 |
| **E8 其它配置边界/非法值** | **NOT RUN** | 本轮只验证超时缩短/放大与覆盖路径 |
| **E9 多人/断线/换维度** | **NOT RUN** | 单客户端+单专服，无第二玩家/断线重连 |
| **E10 画面细项** | **NOT RUN / 部分** | 有 SEARCHING 场景截图（五身体行走、苦力怕不膨胀、无拉弓）；末影人嘴/眼近景、蜘蛛姿态未逐帧判 |

夹具边界（不判产品 FAIL）：当前无 `/g2` 读取 alert state 命令、`data get entity … Target`
不输出（“Found no elements matching Target”），SEARCHING/RETURN 与清目标由行为证据 + 修订语义
+ 既有 GameTest 判定；`damage` 连打间隔 <10 tick 撞原版无敌帧，已按 600 ms 间隔；
末影人对视在 <4 格会被原版 `EndermanFreezeWhenLookedAt` 冻住/传送，E1/E5 均已按距离与移开视线规避；
一次 DeathScreen Respawn 点击未退出（已知死亡屏脱节），改用 `clickWidget` 后恢复。

## 1f. D102 受击反击优先于搜索（Blacklist 式 LKP）实机（`d7c4285`，已实机 + 已发布）

对象：`origin/main d7c4285`（非测试产品源码同 `d5ee5b2`；#99 仅在
`HearingStateGameTest.java` 改 4 行夹具隔离）＋工具链 `094f9c7` → 测试用合成 `0eb5d10`
（`test/d102-d7c4285`，仅本地，未推送）。`build` **398 单测 / 0 失败 / 0 跳过**
（BUILD SUCCESSFUL 18 s）；`runGameTest` 本轮未重跑（产品非测试源码同 `3a24879`，CI/审核
`All 278 required tests passed`；只作回归背景，不是实机 PASS）。
环境：JDK 25；隔离 `runServer` 127.0.0.1:25565（RCON 25575，flat/4711，normal，online-mode=false）
＋真实 `runClient`（MCTest 26.2.0.2，25599）；窗口 **854×480 → 逻辑 GUI 427×240（scale 2）**；
`-Dg2xmc.debugCommands/attachments/noiseHud=true` 由仓库外 init script 注入。默认配置无
`config/g2xmc-server.json`（日志生效 walk=160/dwell=100/return=160/targetLoss=20）；短配置
`walk=40/dwell=30/return=60/targetLoss=10` 冷启动生效。
证据：`run/mctest-evidence/2026-12-16-d102/`（`sha.txt`、`summary.json`、`README.md`、
`q1q2b/ q4b/ q5/ q6b/ q7/ misc2/ misc/`、`config-files/`、`server-logs/`、`scripts/`，
81 文件 ≈ 4.47 MB）。报告：PR #97 comment（见 §4）。

| 项 | 状态 | 实测/边界 |
| --- | --- | --- |
| **Q1a SUSPICIOUS 受击** | **PASS** | 消音 FIRE 0.35/3.92 自背后触发；受击前 mob 向旧声源 S=-3.2 移动（x 0.5→-0.75、yaw~92）；玩家于侧方 A 命中 2.0 后立刻转向攻击者（yaw→-164/南）、z 到 -6.82 并打掉玩家 20→12.5；未追旧声源（minX -1.09）。`q1q2b/q1a-suspicious.json`、`q1q2b/q1-suspicious-combat.png` |
| **Q1b SEARCHING 受击** | **PASS** | 爆炸 1.0/20 在 +Z 触发 SEARCHING（z 2.46、yaw 0）；西侧命中后转西（minX -7.2）并攻击玩家 20→16；不再去旧声源 S=10.5（maxZ 4.17）。`q1q2b/q1b-searching.json`、`q1q2b/q1-searching-combat.png` |
| **Q2 RETURN 受击 → LKP → 回锚点** | **PASS** | 调查到 S=6.5、dwell 5501 ms≈100 tick、开始 RETURN（z 下降、yaw~179）；受击后转西追攻击者（x 1.84→0.29）；墙挡视线后玩家 20 不变 >20 tick；20 tick 丢目标去 LKP=A(-4.5,0.5)（到点 -3.92,2.21，≤2.1 格）；未追远处玩家（最近 30.5）；dwell 后 RETURN 回受击前 anchor (0.5,0.5)（-1.1,1.01，距锚 1.68）并停留。`q1q2b/q2-return-lkp.json`、`q1q2b/q2-lkp-search.png` |
| **Q3 LKP + 重新可见再战** | **PASS** | 受击→COMBAT→转西（x 2.34→0）；墙后 LOS 丢失期间血量 20 不变（>20 tick）；去 LKP=A（-3.76,-1.37，≤2.1）；不追远玩家（minFar 26.8）；玩家在正前方重新可见后血量 20→19（重新锁定 COMBAT）。`q1q2b/q3-lkp-relock.json`、`q1q2b/q3-lkp-relock.png` |
| **Q4a 追 A(村民) 被 B(玩家) 打** | **PASS** | 弱视觉 COMBAT 追 80 HP 村民（80→77，证明在追）；真实玩家 B 命中后转向西（x 5.22→3.98…）；为免村民再次触发视觉确认，证明追 A 后击杀 A；墙在东侧时挡 LOS，B 血量 20 不变；LKP=B 位置 (-4.5,0.5)（-3.9,2.18 ≤2.1）；未回村民 +4.5（maxX -0.75）；回原 anchor (0.5,0.5)（-0.75,0.71，距锚 1.36）。`q4b/q4a-switch.json`、`q4b/q4-switch-lkp.png` |
| **Q4b 追 A(玩家) 被 B(村民) 打** | **PASS** | A(玩家) 命中后 mob 向西追 A（x 2.48→-0.63、yaw~91）；村民 B 作为 causing entity 命中（`/damage ... by villager`）后 mob 转向 +Z 追 B（z -0.6→2.3、yaw~-40），玩家血量 20 不变。`q4b/q4b-switch-villager-attacker.json` |
| **Q5 5 身体** | **PASS（5/5）** | 各自 SEARCHING(+Z 爆炸) 中被侧方命中后离开旧声源并攻击：僵尸 20→17；骷髅 `arrow` 实测出现 + 20→18.4；蜘蛛 20→18.4；苦力怕膨胀并在 (-1.64,2.36) 爆炸消失（玩家抗性下 hp20）；末影人 20→11、1 次传送级位移。`q5/q5-summary.json`、`q5/q5-*.json`、`q5/q5-*-combat.png`、`q5/q5-creeper-swell.png` |
| **Q6a D101 声音规则未回退** | **PASS** | 村民命中进入 COMBAT 追打（80→77）；单条低响度 RELOAD 0.5/半径 2.4，距 mob 2.0 格（在范围内）**不打断**（村民 74→59、距村民 0.57）；随后大声爆炸 1.0 在另一方向 E=(0.5,9.5) **改道**（distE 8.11→1.38），村民血量升级后稳定 53。`q6b/q6a-low-upgrade.json`、`q6b/q6-upgrade-reroute.png` |
| **Q6b SEARCHING 末影人拒绝对视** | **PASS** | 爆炸触发 SEARCHING 后持续 `look` 对视 >3 s：末影人继续向声源走（z 3.63→10.8，前进 7.17 格），x 恒 0.5，不向玩家 (-4.5) 移动，玩家 20 不变，到源 dwell。`q6b/q6b-enderman-stare.json`、`q6b/q6-enderman-searching-stared.png` |
| **Q7 配置缩短（冷启动）** | **PASS** | `config/g2xmc-server.json` walk=40/dwell=30/return=60/targetLoss=10，日志 `server config in force`；dwell 2310 ms（默认约 5.5 s）、RETURN 335 ms 后到 anchor；墙后丢目标约 3470 ms 折返（targetLoss 0.5 s + walk 2 s + 采样）并到 anchor。`q7/q7a-dwell-return.json`、`q7/q7b-targetloss.json`、`q7/q7-config-*.png` |
| **Q10 换维度：下界重做 Q1** | **PASS** | 创造进入下界 y120（onGround、下界截图）；切生存后爆炸 1.0 触发 SEARCHING、受击转西（minX -5.54）并攻击玩家 20→17；不再去 S=8.5（maxZ 4.06）；回主世界。`misc2/m1-nether.json`、`misc2/misc-nether-combat.png` |
| **Q10 断线重连** | **PASS** | 受击 COMBAT 中真实客户端 `world.leave` → title/JoinMultiplayerScreen；`connect 127.0.0.1:25565`（loadMs 1309）回专服；玩家存活在主世界（血量 17，因重连后 mob 恢复交手）、mob 仍在（hp 38.08）。`misc/m2-disconnect.json` |
| **Q9 运行中热改配置** | **NOT RUN** | 本轮只做冷启动短配置；D101 上一轮口径为热改不生效（仅 SERVER_STARTING） |
| **Q9 `-Dg2xmc.config` 覆盖** | **NOT RUN** | 本轮未跑覆盖路径（上一轮有 PASS 证据，不平移） |
| **真双人（第二真客户端）** | **BLOCKED** | 无第二客户端 harness；Q4 用单客户端 + 村民作为另一攻击者/目标替代（已在表中标明），不冒充真双人 |
| **Q7 无效攻击者/自爆反击、Q8 寻路手感、Q11 近景画面** | **NOT RUN** | 倒地/创造/旁观/另一尸变体/原版苦力怕自爆未测；寻路手感未建矩阵；画面只有常距截图 |

夹具边界/首败（不判产品 FAIL）：无 `/g2` 状态读数与 `Target` NBT，状态由行为+噪音历史推断；
MCTest 单命令约 100–250 ms、`/damage` 带原版击退；首次尝试 `q1q2/`（21/26，慢采样/yaw 360
归一化/窗口短）、`q4/`（8/13，墙建晚于 mob 越过墙面）、`q6/`（12/13，爆炸延迟内多挨一下）、
`misc/`（首次下界命令/恢复流程失败）均保留，分别由 `q1q2b` 27/27、`q4b` 13/13、`q6b` 13/13、
`misc2` 7/7 覆盖。DeathScreen Respawn 在窗口未聚焦时点击无效，聚焦后恢复（非产品缺陷）。
默认服关服日志 `0 alert states, 21 noise records`（`server-logs/default-trimmed.log`）；运转中
仅一次宿主 `Can't keep up! Running 3767ms behind` 警告，无产品异常；客户端仅离线认证超时。

## 2. #47 S3c T1–T8（`cc19d72`，已实机 + 已发布）

对象：产品 `cc19d72`；工具链 `094f9c7`；测试用合成 `db04b44`（未推送，非发布候选）。
build 255 单测（33 类，0 失败）/ runGameTest `All 185 required tests passed`，均一次通过。
证据：`run/mctest-evidence/20261213-t47/`（`sha.txt`、`T1-T8-summary.json`、`s1/s2/s2c/s3/s4/s5/s6/s7`）。

| 项 | 状态 | 实测/边界 |
| --- | --- | --- |
| **T1 入口** | **PASS（E/改键/鼠标中键）** | 默认 E 首按其即 `CombatBackpackScreen`、无原版闪屏、menu=`CombatBackpackMenu`、36 槽、ESC 回世界；改键 G 生效、E 解绑不开屏、脱战同键开原版；鼠标中键开+同键关+脱战原版；非 pilot 客户端 E 开原版 `InventoryMenu`（`s1`/`s5`/`s6`/`s7`） |
| **T1 真正侧键** | **BLOCKED** | 桥接报 `Unknown key 'key.mouse.4'`，无法合成侧键按下；不判产品 FAIL（`s6`） |
| **T1 数字键 1–9** | **FAIL（issue #55）** | 战斗内按 1–9 未按预期切换；本轮无独立落盘采样（ad-hoc 观察），复测补采样 |
| **T2 只读** | **PASS** | 点击/按键/容器点击后 36 槽 identical、光标无物品、slot0 仍 bread×5、离开后背包 identical（`s1`） |
| **T3 进食/返回容器** | **PASS** | 面包进度中不消耗、FINISHED 恰好 1；金苹果满饱食例外且给吸收；蜂蜜瓶减 1 返瓶；蘑菇煲消耗返碗；非食物不消耗；满饱食普通食物被拒（`probe8` 600/1800 ms 两次采样）（`s2`/`s2c`） |
| **T4 关闭重开** | **PASS** | ESC 后立刻重开仍是背包；取消进食不消耗（bread 5→5）、food 20/sat 5 不变（`s1`） |
| **T5 生命周期** | **PASS（不含真实传送门）** | 退战关屏+取消；重生后不自开；`world.leave`→重进无会话残留；命令切维度关屏取消；均不消耗（`s3`） |
| **T5 真实传送门** | **NOT RUN** | 切维度用命令传送，未走真实传送门方块 |
| **T6 伪造请求/pilot 门控** | **BLOCKED** | 非 pilot `canSend()=false`，不发 Open/Eat；无第二 pilot 客户端/伪造包 harness（`s7`） |
| **T7 布局/语言** | **PASS** | 1280×720 GUI2 wide fits；624×321 实落 GUI scale 1 走 wide 且 fits（期望 compact 属夹具边界）；200×120 显示缩放提示且 ESC 可关；GUI3 1280×720 wide + 960×720 compact 可选中/进食（5→4）；zh_cn 文案矩阵（`s4`/`s5`/`s2c`） |
| **T8 与 #46 交互** | **PASS** | 倒地关屏、进食取消不消耗（8→8）、倒地中 food/sat 四次采样恒 15/0、`/g2 combat off` 被拒、超时进真实 DeathScreen（`s3`）；补充轮 gameTime 差 **194–210 tick（9.7–10.5 s）**，与 200 tick 一致；旧 4.8 s 是起点未记录，不判缺陷 |

窗口/GUI（记实际值）：1280×720→GUI 640×360（scale 2）；960×720→320×240（scale 3）；
854×480→427×240（scale 3）；624×321→624×321（scale 1）；200×120→200×120（scale 1）。
世界：单人 `t47`（seed 4711、flat、survival、normal、cheats），内置服务器；只用 MCTest 25599，
未开专服 25598 / 游戏口 25566。

## 3. main 上 R1–R7（#46 合并后清单）

最新清单：#46 评论 [7658702126](https://github.com/SweetDumplingPorridge/g2xmc/pull/46#issuecomment-7658702126)。
下表 PASS 均基于 `9f9a0a4`（及更早 head），**未在 `cc19d72` 重跑**，不向新 SHA 平移。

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

## 4. 已发布反馈（最近）

| 对象 | 内容 | 链接 |
| --- | --- | --- |
| **#97 `d7c4285`**（测试合成 `0eb5d10`） | **D102 受击反击优先于搜索/LKP 聚焦实机**：Q1a/Q1b 受击反击 PASS、Q2 RETURN 受击→LKP→回原 anchor PASS、Q3 LKP+重新可见再战 PASS、Q4a/Q4b 目标切换/PASS（村民替代，真双人 BLOCKED）、Q5 5 身体 PASS、Q6 D101 声音规则/末影人对视拒绝 PASS、Q7 短配置 PASS、Q10 下界重做/断线重连 PASS；热改配置/`-Dg2xmc.config`/无效攻击者/寻路手感/近景画面 NOT RUN；398 单测 | https://github.com/SweetDumplingPorridge/g2xmc/pull/97#issuecomment-7749921134 |
| **#94 `ceb8496`**（测试合成 `26a487a`） | **S6-2 rev3/rev4 聚焦实机**：E1 末影人清目标调查/不重取 PASS、E2 对视 PASS、E3 受击反击 5/5 PASS、E4 SEARCHING 连打 5/5 PASS、E5 RETURN 连打+CALM 恢复 PASS、E5b 5 身体接管 PASS、低响度单条不打断/第二条升级 PASS、同 sequence BLOCKED；配置缩短/放大/`-Dg2xmc.config` PASS；E7/E8/E9/E10 细项 NOT RUN | https://github.com/SweetDumplingPorridge/g2xmc/pull/94#issuecomment-7745985412 |
| **#79 `cd7df8a`** | 2a 实机：J 开关/改键/安装/卸下/占用/满包/改名/取消/语言/尺寸 PASS；E-6/E-10/E-11 未跑；双击确认/动作栏/键位附注 | https://github.com/SweetDumplingPorridge/g2xmc/pull/79#issuecomment-7712835993 |
| **#81 `cd7df8a`** | 2b 实机：S-1..S-7/S-9/S-11/S-12 PASS；S-8 旧服 NOT RUN、S-10 双人 BLOCKED | https://github.com/SweetDumplingPorridge/g2xmc/pull/81#issuecomment-7712836508 |
| **#78 `cd7df8a`** | S5-3 实机：NOT RUN（造不出噪音事件，发包路径未执行；HUD 画面未交付） | https://github.com/SweetDumplingPorridge/g2xmc/pull/78#issuecomment-7712836992 |
| **#57 `006ab67`** | **#55 数字键采样回归 PASS**：NORMAL 正对照 0→3；DRAWN/HOLSTERED 各 30 帧边界采样恒 0、无切换/闪回；C10 延迟/镜像失同步 NOT RUN | https://github.com/SweetDumplingPorridge/g2xmc/pull/57#issuecomment-7673655917 |
| **#47 `006ab67`** | **T8 倒地计时补充**：进入倒地/实际死亡 gameTime 差 194–210 tick（9.7–10.5 s），与 200 tick 一致；旧 4.8 s 是起点未记录 | https://github.com/SweetDumplingPorridge/g2xmc/pull/47#issuecomment-7673657038 |
| **#47 `cc19d72`**（测试合成 `db04b44`） | **T1–T8 逐项**：T2/T3/T4/T5/T7/T8 PASS；T1 E/改键/鼠标中键 PASS，真正侧键 BLOCKED，**数字键 1–9 FAIL（#55）**；T6 BLOCKED；真实传送门 NOT RUN；255 单测 / 185 GameTest | https://github.com/SweetDumplingPorridge/g2xmc/pull/47#issuecomment-7669268454 |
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

## 5. 测试方法（已验证）

- 工作树：`.wt/<topic>-<sha>`；产品 SHA + 可选工具链 `094f9c7`；跨分支只做测试合成，记录
  `sha.txt`，**不推送**。
- 构建：`JAVA_HOME` 指向本机 JDK 25；`./gradlew.bat build`（`cc19d72` 起 255 单测 /
  33 类；以当轮为准）；`./gradlew.bat runGameTest`（`cc19d72` 185 项）。
- #47 起的实机脚本：`tools/mctest/t47/*.mjs` + `tools/mctest/t47lib.mjs`（测试用，不入 jar），
  每段脚本自己写 `*-report.json`、采样 JSON 与截图；证据只搬 report/采样/关键截图。
- 客户端：`runClient`，隔离 `run/client`；MCTest 控制 25599；专服 25598；游戏 25566；只绑
  127.0.0.1。脚本按 `tools/mctest/*.mjs` 的 WS 调用（`status`/`command`/`screenshot`/
  `snapshot`/`click`/`world.*`）。
- 窗口：`options.txt` 用 ASCII；GUI scale 2；截图记录实际窗口与逻辑 GUI；`overrideWidth`
  不生效时用 `SetWindowPos` + MCTest `status.pid`。
- 世界：flat、normal、cheats；清场 `kill @e[type=!minecraft:player]`（peaceful 清不掉
  necromorph）；真死亡用 `/kill` 或 `/damage`；倒地用 `/damage @s 400`。
- 证据：`run/mctest-evidence/<date>-<topic>/`，含 `sha.txt`、JSON、关键截图、必要的
  `gametest*.log`；不带原始存档/令牌。

## 6. 已知缺口 / 夹具边界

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
- **鼠标侧键**：MCTest 桥接不接受 `key.mouse.4`（`Unknown key`），真正侧键只能 BLOCKED；
  中键可测。要测侧键需另做注入方案。
- **数字键 1–9（#55）**：本轮为 ad-hoc 观察，没落盘采样；复测必须补 json/截图，不能凭记忆
  写 PASS/FAIL 细节。
- **快捷键类复位**：`options.txt` 的 guiScale 只有 1/2/3，624×321 下会被系统定到 scale 1，
  “目标 GUI2 的 compact”只能靠更大窗口落地（960×720/GUI3）。
- **磁盘**：每轮清 build/.gradle/run 世界/中间截图；只留结构化证据（约 3–8 MB/轮）；
  原始 WS transcript 与 jpg 缩略图不进证据目录。

## 7. 反馈格式

1. 对象与构建（产品 SHA、工具链/合成 SHA、build/GameTest 计数、首败重试）。
2. 逐项表：清单项 / PASS/FAIL/BLOCKED/NOT RUN / 实测与证据。
3. 结论：已覆盖、未覆盖、独立缺陷归属；不写 APPROVE/BLOCK。
4. 证据路径与清理状态（端口/进程/磁盘）。
5. 不在报告里伪造 PASS；合并后问题走 issue/新 PR（可复用 #45）。

## 8. 下一步交接

- **先做**：D102 聚焦实机已完成并发布（§1f，PR #97 评论）。下一步按 `test-todo.md`：
  D102 剩余（Q7 无效攻击者/自爆、Q8 寻路手感、Q11 近景、热改配置/`-Dg2xmc.config`、真双人）
  或审核组新清单；并继续补 E7 寻路、E8 配置边界、E9 第二玩家/端到端状态、E10 近景画面；
  同 sequence 实机路径仍 BLOCKED（单测/GameTest 覆盖）。
- 等 #55（战斗内数字键 1–9）修复 head 出现后，用真实客户端复测 1–9 切槽/选中，
  并补落盘采样（json + 截图）；未修复前不重跑其余 T1–T8。
- 在 main/后续 head 补 R2（双人 harness）、R3（专服断线/重生）、R4-C1、R5-C3a/b、R7。
- C3c 用 GameTest 精确 tick/更细夹具；未命中记 BLOCKED。
- #47 剩余：T6 伪造请求需专用 harness（BLOCKED）；T5 真实传送门穿越（NOT RUN）；
  T1 真正侧键需注入方案（BLOCKED）。
- #35 剩余视觉、#34/#37 按 `test-todo.md`。
- 每轮先查最新评论/head，最新清单优先；旧项被完全覆盖可 SKIP 并写明理由。
