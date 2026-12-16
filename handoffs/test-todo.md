# 测试组短期任务（更新：2026-12-16 D102 聚焦实机）

> 状态：`[ ]` 待做 / `[~]` 进行中 / `[x]` 完成。每轮结束把完成项搬到 `test.md` 状态/证据，
> 并追加下一轮。最新清单优先；旧项被完全覆盖可写 `SKIP（理由）`。

## 下一轮（D103 C1..C10 补测 — 按 #102 云端补充意见）

- [ ] **C7 拆两例**：C7a `allyRadius=12` 只让 10 格队友重置倒地计时，不把右键扶起交互距离扩到 10 格（右键扶起走原版交互距离）；C7b 队友走近到扶起距离内，验证右键扶起成功且生命比例按 `reviveHealthFraction`。
- [ ] **专服冷启动真实非默认配置**：隔离专服 `config/g2xmc-server.json`（不是 GameTest 内存注入），记录文件/启动 `server config in force`/行为；C1..C10 全项。
- [ ] 上次测试组尝试（2026-12-16）在脚本/双客户端夹具处超时，未产出 PASS；已停客户端/专服并清端口，结果不得计入。

## 本轮已完成（D102 受击反击优先于搜索/LKP 聚焦实机 · 产品 `d7c4285` · 已发布）

- [x] **对象锁定**：`origin/main d7c4285`（非测试产品源码同 `d5ee5b2`；#99 仅测试夹具 +4 行）+
      工具链 `094f9c7` → 测试用合成 `0eb5d10`（`test/d102-d7c4285`，仅本地，未推送）；
      工作树 `.wt/test-d102`。`build` **398 单测 / 0 失败 / 0 跳过**（18 s）；`runGameTest` 未重跑
      （产品非测试源码同 `3a24879`，CI/审核 278 项只作回归背景）。
- [x] **Q1 受击优先搜索** PASS：SUSPICIOUS（消音 FIRE 0.35，mob 已向西走向旧声源）与 SEARCHING
      （爆炸 1.0，mob 向 +Z）被侧方玩家命中后均立刻转向攻击者并造成伤害，未追旧声源（`q1q2b`）。
- [x] **Q2 RETURN 受击** PASS：默认 dwell 5501 ms 后 RETURN 中被命中→转西追攻击者；墙挡 LOS
      20+ tick 血量不变→去 LKP=A 搜索→回原 anchor (0.5,0.5)，不回错点（`q1q2b/q2-return-lkp.json`）。
- [x] **Q3 LKP/丢视线/再战** PASS：COMBAT 墙后丢视线 >20 tick 不追不可见远玩家，去 LKP；玩家在
      前方重新可见后再次锁定并伤害玩家（`q1q2b/q3-lkp-relock.json`）。
- [x] **Q4 目标切换** PASS：Q4a 追村民 A 被真实玩家 B 打→转西、LKP=B 位置、回原 anchor；
      Q4b 追玩家 A 被村民 B 打→转向 +Z 追 B。真双人第二客户端 **BLOCKED**（用单客户端+村民替代并写明）。
- [x] **Q5 5 身体** PASS 5/5：僵尸/骷髅（实测 arrow + 掉血）/蜘蛛/苦力怕（膨胀爆炸消失）/末影人
      （掉血 + 传送级位移），均离开旧声源并攻击（`q5/`）。
- [x] **Q6 D101 声音规则** PASS：低响度单条 RELOAD 0.5（2.0 格在半径 2.4 内）不打断 COMBAT 追打；
      大声爆炸 1.0 改道去新声源；非受击 SEARCHING 末影人持续对视仍被拒、不锁玩家（`q6b`）。
- [x] **Q7 配置（冷启动缩短）** PASS：`config/g2xmc-server.json` walk40/dwell30/return60/targetLoss10
      生效；dwell 2310 ms、墙后丢目标约 3470 ms 折返、回 anchor（`q7`）。
- [x] **Q10 换维度/断线** PASS：下界 y120 重做 Q1（爆炸→受击→追打/不追旧源）；真实客户端
      `world.leave`→重连专服成功，mob/玩家留存（`misc2/m1-nether.json`、`misc/m2-disconnect.json`）。
- [x] **报告登记 / 证据落地**：PR #97 评论（permalink 见 `test.md` §4）；证据
      `run/mctest-evidence/2026-12-16-d102/`（sha/summary/README、首败保留、关键截图、配置/裁剪日志、
      scripts，81 文件 4.47 MB；raw transcript/jpg 已清）。
- [x] **清理**：客户端/专服已停；25565/25566/25575/25598/25599 无监听；工作树 `build/ .gradle/ run/`
      与原始日志已删；只回收本轮 PID。

## 下一轮（D102 剩余 / 新清单先）

- [ ] **D102 Q7 无效攻击者/自爆**：倒地/创造/旁观/另一尸变体/原版苦力怕自爆是否不改状态/反击；
      需要专门双对象/自爆夹具。
- [ ] **D102 Q8 寻路手感 / Q11 近景**：掩体/绕墙/撞墙、末影人眼嘴/骷髅拉弓/蜘蛛姿态/苦力怕三态近景。
- [ ] **D102 Q9 剩余**：运行中热改配置（口径仍为不生效）、`-Dg2xmc.config` 覆盖路径。
- [ ] **真双人第二客户端 harness**：第二独立 gameDir/端口客户端；用于 Q4 真双人、R2 扶起、E9 多人同步。
- [ ] 拉取最新评论/head（`gh api`）：#97 后续清单、#55、#42/#47、#34、#35、#37；先建
      “清单→SHA→重叠/SKIP”表，再决定重跑；旧 SHA 的 PASS 不平移。

## 本轮已完成（S6-2 rev3/rev4 聚焦复测 · 产品 `ceb8496` · 已发布）

- [x] **对象锁定**：`origin/main ceb8496`（产品源码同 `9b5c9df`/`e9df70d`）+ 工具链 `094f9c7`
      → 测试用合成 `26a487a`（`test/s6-2-rev34`，仅本地，未推送）；工作树 `.wt/test-s6-2-rev34`。
      `build` 396 单测 / 0 失败；`runGameTest` 未重跑（CI/审核 `e9df70d` 272 项）。
- [x] **E1 末影人** PASS：真实受击得 target → 另一方向爆炸（1.0/20）→ 清目标走向声源（z -3.32→6.9，
      到源 1.6，50+ tick，4.1 格/s 无传送），持续对视施压无锁回，最后 dwell（`core2`）。
- [x] **E2 CALM 对视** PASS：无声音对视 1.9 s 定住，移开视线后接近并命中（1035 ms）；
      **E3 CALM 受击反击** PASS 5/5（僵尸/骷髅/蜘蛛/苦力怕/末影人）。
- [x] **E4 SEARCHING 连打 5 身体** PASS：仍在行走途中 3 次命中后继续走向声源（15.67–18.6），
      玩家 20→20，苦力怕无膨胀/无额外爆炸；**E5 RETURN 连打** PASS（僵尸/末影人继续回锚点、
      玩家不受伤害、CALM 后再击恢复反击）；**E5b 5 身体接管导航** PASS + 场景截图。
- [x] **低响度/重复** PASS：单条 0.35 不打断 COMBAT/反击追击；窗口内第二条（23 tick 不同源 /
      19 tick 同源不同 sequence）升级走最新源、目标村民停止被攻击；同 sequence 实机无路径 → BLOCKED。
- [x] **配置** PASS：缩短 walk60/dwell20/return80（dwell 1602 ms、RETURN 受击继续返回、walk 超时折返）、
      放大 walk120/dwell220/return200（dwell 11547 ms）、`-Dg2xmc.config` 覆盖（walk44/dwell33/return55
      生效；本轮无 Loom lock）。
- [x] **报告登记**：PR #94 评论 `7745985412` 已写入 `test.md` §1e/§4。
- [x] **证据落地**：`run/mctest-evidence/2026-12-15-s6-2-rev34/`（`sha.txt`、`summary.json`、`README.md`、
      core/core2/e5-enderman/low-repeat/config-short/config-long/config-override、config-files、server-logs，
      ≈1.1 MB）；raw transcript/jpg 已删；首败夹具报告保留。
- [x] **清理**：客户端/专服已停；25565/25566/25575/25598/25599 无 LISTENING；工作树
      `build/ .gradle/ run/` 已删；只回收本轮 PID。

## 下一轮（S6-2 剩余 + 其它）

- [ ] **E7 寻路**：掩体后 / 高台 / 水边是否卡 160 tick 超时 → RETURN；近距弱视觉确认后
      `MeleeAttackGoal` 是否抢回控制。
- [ ] **E8 其它配置边界**：视觉 range/FOV/confirmTicks、响度阈值、非法/越界值冷启动 WARN/夹取。
- [ ] **E9 多人/断线/换维度**：第二真客户端、断线重连、维度切换后无 alert 残留（关服 `0 alert states`）。
- [ ] **E10 近景画面**：SEARCHING/RETURN 期间末影人嘴/眼、苦力怕膨胀、骷髅拉弓、蜘蛛姿态逐帧/近景。
- [ ] 上一轮 BLOCKED 保留：真双人/断线状态级、同 sequence 实机重放（单测/GameTest 覆盖）。
- [ ] `-Dg2xmc.config` 上一轮（#90）的 Loom lock BLOCKED 在本轮已 PASS（单 runServer + 单 client）。

## 上一轮（S6-2 修订三/四 清单）

- [x] **#93/#94 rev3/rev4 实机**：见上（本轮完成并发布）。
- [x] 上一轮 `-Dg2xmc.config`（Loom lock BLOCKED）已在本轮 PASS；真双人/断线状态级/同 sequence 仍待补。

## 本轮已完成（S6-2 实机 · 产品 `b9e87a3` · 已发布）

- [x] **对象**：产品 `b9e87a3` + 工具链 `094f9c7` → 合成 `931e58a`（未推送）；`build` 395/47。
- [x] **实机**：听觉盒、听觉优先、DWELL/返回、不可达超时、受击反击、5 身体、丢目标、COMBAT 低/高噪音、创造/旁观/倒地、普通非 OP、换维度、配置冷启/热改/非法 — **PASS**。
- [x] **发布**：#90 评论 https://github.com/SweetDumplingPorridge/g2xmc/pull/90#issuecomment-7739961677
- [x] **证据**：`run/mctest-evidence/2026-12-15-s6-2/`。
- [ ] **未跑**：`-Dg2xmc.config`（Loom lock BLOCKED）、真双人/断线状态级/同 sequence（BLOCKED）。

## 本轮已完成（#85 开火键 · 产品 `be0b4f0` · 已发布）

- [x] **K-1..K-8**：默认 B、B 开火/副手不变、F 不发火/只换副手、改键持久化、旧配置冲突、噪音字段、F3+B 全 PASS。
- [x] **S5-3 发包**：NOT RUN（无 HUD 接收器）；G 换弹 BLOCKED（reserve=0）。
- [x] **发布**：https://github.com/SweetDumplingPorridge/g2xmc/pull/85#issuecomment-7713799228
- [x] **证据/清理**：`run/mctest-evidence/2026-12-15-firekey/`（6.8 MB）；端口已清。

## 下一轮开始（2a/2b 补测）

- [ ] **S5-3 发包/HUD**：等云端接收器/画面交付后再跑；当前只记 NOT RUN。
- [ ] **S-8 旧服务端**：用 `91f8940` 专服 + 新客户端，确认补给按钮不出现/静默。
- [ ] **S-10 双人**：第二客户端 harness，普通玩家零入口、GAMEMASTER 正常。
- [ ] **E-6/E-10/E-11**：撤权/限流、旧服务端、抓包（发包数 0/1）。
- [ ] **S5-3 HUD**：等云端接收器/画面交付后再跑；当前只记 NOT RUN。

## 已完成（#47 S3c T1–T8 · 产品 `cc19d72` · 已发布，不重跑）

- [x] **对象锁定**：产品 `cc19d72` + 工具链 `094f9c7` → 测试用合成 `db04b44`（未推送，非发布候选）。
- [x] **构建/回归**：`build` 255 单测（33 类，0 失败）、`runGameTest` `All 185 required tests passed`，各一次通过。
- [x] **T1 入口**：默认 E / 改键 G / 鼠标中键 PASS；非 pilot 客户端走原版 PASS。
- [x] **T2 只读**：点击/按键/容器点击后 36 槽 identical PASS。
- [x] **T3 进食与返回容器**：面包/熟牛肉/金苹果/蜂蜜瓶/蘑菇煲/非食物/满饱食拒绝 PASS（probe8 600/1800 ms）。
- [x] **T4 关闭重开**：ESC 后立刻重开、取消进食不消耗 PASS。
- [x] **T5 生命周期**：退战/重生/断线重进/切维度 PASS（不含真实传送门）。
- [x] **T7 布局与语言**：1280×720、624×321、200×120、GUI3 1280/960、zh_cn 文案 PASS。
- [x] **T8 与 #46 交互**：倒地关屏/进食取消/food-sat 冻结/退战被拒/超时 DeathScreen PASS。
- [x] **报告登记**：PR #47 评论 `7669268454` 已写入 `test.md` §4。
- [x] **证据落地**：`run/mctest-evidence/20261213-t47/`（`sha.txt`、`T1-T8-summary.json`、
      `s1/s2/s2c/s3/s4/s5/s6/s7`，79 文件 ≈ 6.3 MB；transcript/jpg 已清）。
- [x] **清理**：客户端/专服已停；25566/25598/25599 无监听；工作树 build/、`run/client/saves/t47`、
      中间截图已删；只剩一个空闲 Gradle daemon。

## 下一轮开始（先做）

- [x] **#55 数字键修复后复测（`006ab67`）**：NORMAL 正对照 0→3；COMBAT_DRAWN /
      COMBAT_HOLSTERED 各 30 帧边界采样，`selectedSlot` 恒 0、无切换/闪回；mixin 已应用。
      局限：只能帧边界采样，C10 延迟/镜像失同步仍 NOT RUN。评论 7673655917。
- [x] **T8 计时补充（`006ab67`）**：进入倒地/实际死亡 gameTime 差 194–210 tick
      （9.7–10.5 s），与 200 tick 一致；单人、无扶起、未重置。评论 7673657038。
- [ ] 拉取最新评论/head（`gh api`）：`#57`、`#47`、`#61`、`#34`、`#35`、`#37`；先建
      “清单→SHA→重叠/SKIP”表，再决定是否重跑。
- [ ] 有新 head 才构建 + GameTest；旧 SHA 的 PASS 只作对照，不平移。

## 保留未完成（本轮未解决，不得写 PASS）

- [ ] **T6 伪造请求 / pilot 门控（BLOCKED）**：非 pilot `canSend()=false` 直接被门控拦住，
      没有第二 pilot 客户端，也没有可注入伪造包的 harness；搭好前保持 BLOCKED。
- [ ] **T5 真实传送门穿越（NOT RUN）**：本轮切维度用命令传送，需真实下界/末地传送门方块。
- [ ] **T1 真正鼠标侧键（BLOCKED）**：桥接不接受 `key.mouse.4`；需要新的注入方案才能测。

## P1 — main R1–R7（基于 `9f9a0a4`，未在 `cc19d72` 重跑）

- [x] **R1 死亡屏/门控**：main 上 DeathScreen 无 G2 HUD，health0/food/sat 冻结；证据
  `20261212-main-9f9a0a4/`。
- [x] **R4-C2**：骷髅先打到 17.9 HP 再倒地，health1、退战被拒、无追加攻击；
  `20261212-main-9f9a0a4/`。
- [ ] **R2 双人扶起（BLOCKED）**：搭第二真客户端（独立 gameDir + `-Dmctest.port=25600` +
  独立存档/端口）作为战斗态队友；验证扶起后 HUD/食物/计时恢复、10 s 不超时。搭不起来就保留
  BLOCKED 理由，不写 PASS。
- [ ] **R3 断线/重生**：专服隔离；倒地中断线→重连检查无会话/倒地残留、health/food/sat 一致；
  超时死亡→重生→再进战斗。
- [ ] **R4-C1 四变种 main**：骷髅/蜘蛛/苦力怕/末影人倒地 10 s 不选目标；主世界/专服按需；
  记录实体类型和实际窗口。
- [ ] **R5-C3a/b main**：自然膨胀停、打火石点燃不误熄；`62da` 有证据，main 快速重拍。
- [ ] **R5-C3c 阈值瞬间（BLOCKED 夹具）**：`Fuse:2` 命令到达前已爆，不能判 FAIL；优先补
  GameTest 证据/更细夹具，实机未达标写 BLOCKED。
- [ ] **R6 命令/按键**：`/g2 combat off` 拒绝提示；按键 TOGGLE 静默无状态变化，记录实际表现。
- [ ] **R7 非倒地 AI**：四种正常追击；远程受击反击；末影人瞪视、蜘蛛目标；末影人/蜘蛛用
  真实客户端夹具补，不凭旧 head。

## P2 — S3 背包链

- [x] **#47（`cc19d72`）T1–T8 实机**：见上；T6/侧键/真实传送门保留 BLOCKED/NOT RUN。
- [ ] **#42（`0c24633` 起合入 main）S3-1..12 服务端调试入口**：本轮只覆盖 T1–T8 面向玩家的
  屏幕路径，S3 服务端会话/进食/取消/资格/防重分项清单尚未逐条实机 → 仍 NOT RUN。
- [ ] **数字键回归面**：#55 修复后顺带确认 T1 入口/ T2 只读/ T7 快捷栏绘制无回退（同一次会话内）。

## P3 — #35 视觉剩余

- [ ] **V-2 非主世界时辰**：安全下界平台/防火，确认无原作时辰图、不伪造昼夜。
- [ ] **V-4 624 GUI3/自动**：实际窗口 640×360，逻辑 GUI 记录；右侧资源/体力/弹药不裁切。
- [ ] **V-5 天赋交互**：默认 K 打开、悬停/购买/ESC 再开；T 仍聊天。
- [ ] **V-3 弹药状态**：空/近战/1 发/空弹/换槽/瞄准；旧服务端 `—` 与 `∞` 边界。
- [ ] **V-6 F1/第三人称死亡退出重开**、**V-7 参考帧并排/像素化/亮度/资源包矩阵**（未跑标 NOT RUN）。

## P4 — 其它

- [ ] **#34**：按新 SHA 复跑 M2 P0；#31 坏回执/赠品/双人首免。
- [ ] **#37**：MCTest 只在 dev/loopback；不进 jar/POM；端口不暴露。

## 维护动作（每轮）

- [x] 反馈已发布到对应 PR/issue（#47 `7669268454`），permalink 已登记到 `test.md` §4。
- [x] 更新 `test.md` 基线/状态/证据/未跑项；本文件已勾/加；阶段未变，`test-plan.md` 未动。
- [x] 停止本轮客户端/专服；25566/25598/25599 无监听；只回收本轮 PID。
- [x] 删除 build/ 与 `run/client/saves/t47`、中间截图；证据目录 6.3 MB；D 盘无新增占用。

## 已知缺口 / 提醒

- GameTest 首次 cow 转换偶发失败；首次日志保留，重跑确认，不把单次 flaky 当稳定绿。
- C3c 阈值、D 相位、食物/饱和度精确值常受命令/轮询时序影响；先 BLOCKED，不判产品 FAIL。
- `Target` NBT 在部分变种正常追击时不输出；C2 用“先被打到掉血”证明预锁定，不用 NBT 单判。
- UI：`Minecraft` 无 `screen`（用 `Gui.screen()`）；`removeAllGoals` 已移除，继承目标保留。
- 数字键（#55）本轮只有 ad-hoc 观察，没有落盘采样；复测必须补证据。
- 已合并 ≠ 实机通过 ≠ 开放玩家入口（D87）。
