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
| GPT 全量实施组 | [`handoffs/gpt/HANDOFF.md`](handoffs/gpt/HANDOFF.md) | 专用一次性交接：全仓库未完成项、许可边界、实施顺序与验收/维护协议 |

## Beta 1 · 2026-12-28

当前安装、玩法、测试与许可见 [README](README.md)。D194–D220 记录生存测试、六人战斗、营地与区域尸潮的裁定。发行版使用 MITNC-1.1，第三方材料见 [独立声明](THIRD_PARTY_NOTICES.md)。

## 2026-12-20 交接快照（历史）

- 当时 `main` = `8737d23`：**MITNC-1.0 许可（根 `LICENSE` / `fabric.mod.json` `LicenseRef-MITNC-1.0` / `THIRD_PARTY_NOTICES.md`）与 GPT 全量交接（PR #249）**已合入；产品代码基线 `e01047d`（D172 食物候选移除字段拆分，#247）。D86–D172 均已合入主线（逐项交付/未验证见 `DECISIONS.md` 与 `handoffs/gpt/HANDOFF.md`，简表见 `PROGRESS.md` 顶部 D86–D172 索引）。
- 当时计数：**437 单测 / 48 类、346 GameTest（required）、Python 38 tests**（`DecisionsIndexTest` 6/6）；后续新增测试总数由主控更新。
- 当前进度要点：战斗模式/四槽/翻滚/伤害分层、听觉状态机/受击反击、S4 配件、战斗背包/手动拾取、噪音调试 HUD、P4 品质/单 VIT 词条/field 套装 2–4 件/固定种子掉落与品质权重原型、P5 拆解机管理员门控测试切片/正式回收与价格基数表、S08 食物只读原型已落地；**S08 食物链与掉落保底/品质权重生产接线未接**，按 D134 不引入自创保底。
- 未验证：真实客户端/专服/多人/重登/重启/画面/配置热改仍 NOT RUN/UNVERIFIED，实机验收归测试组；战斗背包/配件 C2S/噪音 HUD 普通入口关闭，拆解机管理员门控，普通玩家入口尚未开放。
- 新决策编号从 **D173** 起（D1–D172 已占用，只增不改）；开发期合并按 D87（合并/开放/发布是三次独立决定）。
- 各组仍只改自己的交接文件；本文件只做索引与共享事实，各组细节以各自 handoff 为准（程序组 `handoffs/program/HANDOFF.md`、审核组 `handoffs/review.md`、测试组 `handoffs/test.md`、美术组 `handoffs/art/HANDOFF.md`、安全整改组 `handoffs/security/HANDOFF.md`、GPT 全量实施组 `handoffs/gpt/HANDOFF.md`）。下方 2026-12-13 共享事实为历史快照，保留不改写。

## 共享事实（2026-12-13，历史）


- `main` = `eb48b8f`：**S3 全部合入**（#42 `0c24633`、#47 `cc19d72`）；**S4 配件**
  #56 数据/效果、#61 S4-4a 物品/安装 API（D92）、#64 组件往返约束、#65 S4-4b-1 C2S
  意图/服务端自解析（D93）均已合入；#57 数字键修复（D90）也在 main；**D91 槽位写计数
  （#67 `f4e9636`）**与测试补强（#70 `661c160` / #71 `8fae734`）已合入；**S5-1 噪音模型
  （#69 `1ca95b1`，D94）**、**D95 目标侧（#73 `5ab0d74`）**、**S5-2（#76 `05df83c`，D96）**、
  **S5-3 只读快照（#78 `a746c40`，D97）**、**云端 UI 2a（#79 `49ef4b7`，D98）**、
  **开发期补给 2b（#81 `efe8bee`，D99）**均已合入；**开火键修复 #85 `be0b4f0`**
  （默认 F→B，避开 vanilla 副手交换）也在 main；**S6-1 听觉记忆（#87 `e4088a4`，D100）**、
  **S6-2 听觉优先状态机 + 服务端配置（#90 `b9e87a3`，D101）**、
  **反击目标优先级（#93 `cb53346`，D101 修订三）**、**听觉导航期间拒绝非视觉目标（#94 `9b5c9df`，D101 修订四）**、
  **受击反击优先于搜索（#97 `d5ee5b2`，D102）**、**combat.downed/session 配置迁移（#102 `b774fb1`，D103）**、
  **combat.roll 配置迁移（#104 `d49d7ef`，D104）**、**combat.aim/swap 配置迁移（#106 `cbad77f`，D105）**、
  **combat.eating/backpack 配置迁移（#108 `e0b1e23`，D106）**、**combat.resources 配置迁移（#110 `fe0cda1`，D107）**、
  **combat.damage 配置迁移（#112 `ffd570c`，D108）**、**combat.melee/recoil 配置迁移（#114 `267ea77`，D109）**、
  **combat.dangerZone 配置迁移（#116 `99f6c7a`，D110）**、**downed/session 剩余配置迁移（#121 `b080edb`，D111）**、
  **噪音调试 HUD 客户端只读列表（#124 `76db180`，D112）**、**拆解机首片服务端测试链路（#126 `ca0bfc0`，D113）**、
  **野战外套+品质首片（#128 `bcf5268`，D114）**、**单个 VIT 词条首片（#130 `c9bd80d`，D115）**、
  **拆解机余额溢出整笔拒绝（#132 `6a21c9f`，D116）**、**hearing GameTest 夹具稳定化（#136 `e7336c6`，D117）**、
  **套装 2/3 件累计效果首片（#138 `e3947bd`，D118）**、**固定种子掉落表首片（#140 `e60eebd`，D119）**、
  **配件逐枪白名单首片（#142 `a2cd281`，D120）**、**战斗手动拾取首片（#144 `a6e6f27`，D121）**、
  **拆解持久化两阶段首片（#146 `bc58b50`，D122）**、**拆解机方块菜单首片（#148 `77e3141`，D123）**、
  **战斗背包附近物列表与拾取界面（#151 `ecf119e`，D124）**、**套装 4 件档与闪避通道（#153 `9be40f3`，D125）**、
  **保底计数持久化首片（#155 `aeade21`，D126）**、**战斗背包窄屏折叠附近列表与只关包验证（#157 `6957e7f`，D127）**、
  **拆解机方块门禁与多玩家隔离回归（#159 `0eac04c`，D128）**、**拆解机内置容器与正式回收量首片（#161 `a3b9a35`，D129）**、
  **拆解机菜单接内置容器与机器账本首片（#163 `eb48b8f`，D130）**、**拆解机界面语义与机器账本边界回归（#165 `5714307`，D131）**、**保底计数与固定种子掉落表串联首片（#167 `25e7915`，D132）**、**尸变体击杀掉落接入保底计数首片（#169 `4012897`，D133，由 D134 撤销生产接线）**、**按原作裁决撤销自创击杀掉落保底计数接线（#171 `61f409c`，D134）**、**战斗背包窄屏复用拾取结果提示（#173 `bc96428`，D135）**、**正式回收原始数据表首片（#175 `4da8ab8`，D136）**、**正式回收表加载器与生成脚本校验补片（#177 `a8d2f5b`，D137）**、**正式品质掉落权重表与固定种子抽取原型（#179 `c7c5ae1`，D138）**、**拆解机漏斗送入菜单链与机器移除恢复回归（#181 `0b68ef5`，D139）**、**品质颜色显示与四件测试补给品质（#183 `2df01b7`，D140）**、**固定种子掉落表写入品质组件原型（#185 `02250f9`，D141）**、**品质相关审核 P3 收尾（#187 `5287d14`，D142）**、**测试补给加入拆解机回收夹具（#189 `0704227`，D143）**、**正式回收映射源值回归与原始品质枚举保留（#191 `c1f0bb1`，D144）**、**S08 食物保底计数状态机与持久化原型（#193 `7f3274a`，D145）**、**S08 原始食物候选清单正式资源与严格加载（#195 `ed718cc`，D146）**、**S08 掉落资格与固定种子选择原型（#197 `e47fe98`，D147）**、**窄屏背包进食进度条避让与布局几何回归（#199 `0eb136a`，D148）**、**S08 天赋等级服务与资格组合（#201 `8f0937f`，D149）**、**正式装备价格基数与回收候选中点（#203 `819579a`，D150）**、**S08 食物候选表补齐原始稀有度与价格字段（#205 `cb99669`，D151）**、**S08 元数据审核 P3 收尾（#207 `f0eb770`，D152）**、**S08 死亡顺序预览与阈值击不掉落回归（#209 `324cb51`，D153）**、**布局 pitch23 与数值契约测试硬化（#211 `64a064d`，D154）**、**S08 六角色槽位形状原型与静态存档歧义记录（#213 `834e473`，D155）**、**S08 原作存档夹具扫描证据与普通计数读回回归（#215 `17a4f58`，D156）**、**S08 原作存档扫描工具与字段解析回归（#217 `d164d74`，D157）**、**S08 六槽原型对齐原作 GG_save_D 默认值1（#219 `5d96d2e`，D158）**、**S08 玩家附件默认状态对齐原作默认1（#221 `8b6d54b`，D159）**、**S08 默认1/就绪的服务后果回归（#223 `51ed9d7`，D160）**、**S08 食物元数据 type_text/flavour/icon 与 {X} 占位符（#225 `235943e`，D161）**、**S08 食物生命值恢复公式只读原型（#227 `a44a489`，D162）**、**S08 食物恢复应用门禁与夹取只读预览（#229 `061d864`，D163）**、**S08 食物 {X} 占位符 UI 百分比替换只读预览（#231 `1f1e50d`，D164）**、**S08 食物 UI 百分比无 FClamp 保真修正（#233 `80f9991`，D165）**、**S08 食物 UI 百分比 finite 与 null 测试硬化（#235 `2430e1c`，D166）**、**食物背包候选选择 item_use_and_destroy_food 静态原型（#237 `3a0b4f9`，D167）**、**食物使用静态顺序组合预览 FoodUsePreview（#239 `4a15093`，D168）**、**食物使用预览非本地受控门禁提前 P3 修正（#241 `40bb725`，D169）**、**食物背包移除 LOCO_remove_EQ_from_backpack 静态原型（#243 `8521165`，D170）**、**排除特殊 item_index 与原装备目录证据关联回归（#245 `a3c9896`，D171）**、**食物背包状态字段与移除键分离（#247 `e01047d`，D172）**已合入，**437 单测 / 48 类 / 346 GameTest / Python 38 tests**。
- **#53** 云端文档 PR 已由云端合入 `006ab67`；**#60** 审核/测试代理发布边界修正已合入
  `0a387cb`（本地审核 APPROVE，评论 7673012353）；**#66** S4-4b-1 记录同步已合入 `8867214`。
- **S3 T1–T8**（main `cc19d72`）：T1 的 E/改键/鼠标中键 PASS，真正侧键 BLOCKED，
  数字键 1–9 原 FAIL #55 → **#57 采样回归 PASS**；T2/T3/T4/T5/T7/T8 PASS；
  T5 真实传送门 NOT RUN；T6 BLOCKED。报告 7669268454，证据
  `run/mctest-evidence/20261213-t47/`（6.35 MB，端口已清）。
- **#57 数字键修复**（D90）：NORMAL 正对照 0→3；DRAWN/HOLSTERED 各 30 帧边界采样、
  `selectedSlot` 恒 0、无闪回（评论 7673655917）；C10 延迟/镜像失同步仍 NOT RUN。
- **T8 倒地计时**：进入倒地与实际死亡 gameTime 差 **194–210 tick（9.7–10.5 s）**，与 200 tick
  一致；旧 4.8 s 是起点未记录（评论 7673657038）。
- **S4-4a #61 / #64**（D92 + 修订一）：`g2xmc:suppressor` / `g2xmc:scope` 物品、
  `AttachmentInstall` 安装/卸下；#64 拒绝非默认组件（改名/额外数据）配件并保持原栈；
  278 单测 / 204 GameTest。完整组件保留仍 DEFERRED。
- **S4-4b-1 #65**（D93）：两个 C2S 包只带位置，服务端自解析枪/配件栈；双门控
  （`-Dg2xmc.attachments=true` + GAMEMASTER，fail-closed）、`RequestBudget.ATTACHMENT`
  4/窗口、overlay 反馈；292 单测 / 214 GameTest。**没有 UI/获取途径/客户端发送代码**；
  普通入口未开。
- **#48** 测试补强（`74b23e1`，Draft，CI 5/5，test-only）；**#34** 仍 Draft；
  #35/#36/#37 是美术/工具链；#43 已关闭（被 #44 取代）。
- **#46 的实机遗留**：C3c 阈值瞬间、C2 预锁定、E 的苦力怕/末影人完整回归、B1/B2/B3
  （#46 R1–R7）仍待测试组；R1/C2 在 main 有 PASS，不把 GameTest 当实机 PASS。
- **D91 已合入（#67 `f4e9636`）**：D80 的同 tick 缺口用服务端单调槽位写计数覆盖已挂钩的
  `Inventory` 写入口；复审 P3 已修（`pickSlot`→TAIL、受损分支精确槽）。**D91 正文仍列明
  残余**（int 溢出、未行为级覆盖的注入点、窗口释放成本）；#70 补了 remove/clear/pickSlot
  在“恢复之前”的版本断言，三条注入点反证均精确失败。**普通玩家入口仍未开**，
  C2S 入口保持默认关闭（`-Dg2xmc.combatBackpack=true` + GAME MASTER）。
- **S5-1 #69（D94）**：`NoiseEvent` + `NoiseModel` + 默认 `WeightedNoiseModel`
  （FIRE 1.4 / RELOAD 0.6 / EXPLOSION 2.5，×8 格/响度，128 上限）；枪声/换弹/爆炸统一
  `NoiseBus.emit`；消音器只影响枪声，换弹不受影响（DEFERRED）；`/g2 noise` 打印快照。
  319 单测 / 227 GameTest。真实客户端/AI 走向/多人 NOT RUN；Creeper 引信爆炸未接。
- **D95 #73（`5ab0d74`）**：噪音目标侧改用 `NecromorphMob` + `Necromorphs.canAttack`；
  保留 40×20×40 方盒 + 离怪最近；旧 `g2_infected` 过滤实际从未匹配正常尸变体。
  319 单测 / 229 GameTest；真实客户端/寻路/多人 NOT RUN。
- **S5-2 #76（`05df83c`，D96）**：`CreeperMixin` 接 `NecromorphCreeper` 引信爆炸（一次一条，
  原版苦力怕对照）；`NoiseBus` 保留最近 32 条历史 + `/g2 noise history`；换弹保持不受消音器。
  326 单测 / 233 GameTest；UI 可视化由云端 #75 另切；实机/画面/多人 NOT RUN。
- **S5-3 #78（`a746c40`，D97）**：只读 S2C `g2xmc:noise_hud_v1`（最近 8 条、oldest first、
  四重有界），给云端 HUD 消费；门控 = `-Dg2xmc.noiseHud=true` + GAMEMASTER + `canSend`；
  ≤1 包/20 tick 且仅变化时发；无客户端接收器；353 单测 / 240 GameTest；HUD/画面/多人 NOT RUN。
- **云端 UI 2a #79（`49ef4b7`，D98）**：J（可重绑）在非战斗打开背包手配件屏幕；复用 D93
  位置意图 + 可选 `attachment_access_v1`（无握手=无入口）；仅 INVENTORY，不含 LOADOUT/2b 获取；
  330 单测 / 233 GameTest；真实客户端/视觉/J 冲突/多人 NOT RUN。
- **开发期补给 2b #81（`efe8bee`，D99）**：J 屏幕“开发测试补给”，独立 C2S
  `g2xmc:attachment_sample_v1`（单字节槽码，服务端选物品/数量/目标格）；复用 D98 门控 +
  D93 ATTACHMENT 4/20 tick；0–35 缺默认样本且有空格才补 1，不顶替/不改名栈/满包不掉落；
  仅开发测试，不是商店/经济/配方/掉落；355 单测 / 242 GameTest；实机/专服/多人 NOT RUN。
- **#85 开火键修复（`be0b4f0`）**：`key.g2xmc.combat_fire` 默认 F→B；F 是 vanilla
  `swapOffhand`，实机复测 B 开火/不换副手、F 只换副手；K-1..K-8 PASS；
  S5-3 `noise_hud_v1` 发包仍 **NOT RUN**（无接收器）。
- **S6-1 #87（`e4088a4`，D100）**：`HearingMemory` 只读记忆 + `NoiseBus#lastHeard`；
  在既有 40×20×40 盒内为每只尸变体记录 position/gameTime/sequence/kind/loudness/radius，
  **先记忆后 setTarget，零 AI 行为改动**；`WeakHashMap` 弱键，`clear()` 一并清；
  359 单测 / 247 GameTest；S6-2 状态迁移待 owner 条件，实机/多人 NOT RUN。
- **S6-2 #90（`b9e87a3`，D101）**：听觉优先状态机 `CALM/SUSPICIOUS/SEARCHING/COMBAT/RETURN`；
  `NoiseBus` 只调查声源位置、删除最近玩家 `setTarget`（D95 目标赋值被取代，盒几何保留）；
  弱视觉 6 格/70°/8 tick，`HEARING_FIRST`；`InvestigateNoiseGoal`；服务端配置
  `config/g2xmc-server.json`（`hearing`/`noise` 模块，`-Dg2xmc.config` 覆盖，硬上限 128）；
  保留 `HurtByTargetGoal`/`EndermanLookForPlayerGoal`，只删广域自动索敌；
  395 单测 / 266 GameTest；实机/专服/多人/寻路/平衡 NOT RUN；`HURT` 噪音未加。
- **S6-2 修订三/四（#93 `cb53346` / #94 `9b5c9df`）**：已有追击（含 `HurtByTargetGoal`
  原版反击）遇到升级声音（≥searching 或窗口内重复）清 target、进 SEARCHING 调查声源；
  单条低响度不打断但计入重复窗口；`SUSPICIOUS/SEARCHING/RETURN` 期间 `setTarget` 拒绝
  非视觉目标，封住末影人对视 Goal 重取与 SEARCHING 受击假状态；CALM 对视/反击保留；
  396 单测 / 272 GameTest；实机/专服/多人/寻路/5 身体 NOT RUN。
- **S6-3 #97（`d5ee5b2`，D102）**：参考《Splinter Cell: Blacklist》分级感知/声音优先级/LKP；
  `ServerLivingEntityEvents.AFTER_DAMAGE` 有效受击（`damageTaken>0`）→ 任意状态立即 COMBAT、
  target=attacker、LKP=attacker 位置、丢视线计时清零、清调查/视觉/重复线索、保留 anchor；
  `SUSPICIOUS/SEARCHING/RETURN` 受击不再抑制；非受击外部目标仍拒；D101 COMBAT 声音规则保持；
  丢视线 20 tick → SEARCHING 去 LKP；398 单测 / 278 GameTest；实机/专服/多人 NOT RUN。
- **D103 #102（`b774fb1`）**：服务端配置按模块迁移 `combat`（`downed`/`session` 5 值）；
  默认 200/0.20/8.0/600/200、范围与非法处理、默认行为不变；其余 combat 参数未迁；
  402 单测 / 282 GameTest；实机/专服/多人/配置热改 NOT RUN。
- **D104 #104（`d49d7ef`）**：服务端配置按模块迁移 `combat.roll` 5 值（无敌 8/6 tick、
  速度 1.2/1.55、冷却 20；范围 0–100/0–100/0–4/0–4/1–240）；默认取 `CombatRoll` 常量；
  `AimState`/`WeaponSwap`/`CombatEating`/`CombatBackpack`/`CombatResources` 未迁；
  406 单测 / 283 GameTest；实机/专服/多人/配置热改 NOT RUN。
- **D105 #106（`cbad77f`）**：服务端配置按模块迁移 `combat.aim`（raiseTicks 4/1–100、
  stillSpeedSqr 0.0025/0–1）+ `combat.swap`（baseTicks 6/1–20）；默认取 `AimState`/`WeaponSwap`
  常量；`CombatEating`/`CombatBackpack`/`CombatResources` 未迁；410 单测 / 284 GameTest；
  实机/专服/多人/配置热改 NOT RUN。
- **D106 #108（`e0b1e23`）**：服务端配置按模块迁移 `combat.eating.requestTtlTicks` 200/1–1200 +
  `combat.backpack.sessionTicks` 600/1–2400；默认取 `CombatEating`/`CombatBackpack` 常量；
  `CombatResources`/伤害常量未迁；414 单测 / 285 GameTest；实机/专服/多人/配置热改 NOT RUN。
- **D107 #110（`fe0cda1`）**：服务端配置按模块迁移 `combat.resources` 12 个已消费参数
  （耐力/护盾/疼痛）；默认取 `CombatResources` 常量；未使用的 `SPRINT_COST_PER_SECOND` 与
  伤害/护甲常量未迁；418 单测 / 286 GameTest；实机/专服/多人/配置热改 NOT RUN。
- **D108 #112（`ffd570c`）**：服务端配置按模块迁移 `combat.damage` 5 个值（疼痛延迟 0.30、
  暴击 1.5、弱点高度 0.75、背刺弧 60、背刺倍率 1.5）；默认取 `DamagePipeline`/`CriticalHit`
  常量；422 单测 / 287 GameTest；实机/专服/多人/配置热改 NOT RUN。
- **D109 #114（`267ea77`）**：服务端配置按模块迁移 `combat.melee`（reach 3.0、minFacing 0.5、
  staminaCost 10.0）+ `combat.recoil`（recoveryPerTick 0.65）；默认取 `QuickMelee`/`Recoil`
  常量；426 单测 / 288 GameTest；实机/专服/多人/配置热改 NOT RUN。
- **D110 #116（`99f6c7a`）**：服务端配置按模块迁移 `combat.dangerZone`（telegraphTicks 30、
  defaultRadius 4.0、damage 4.0）；默认取 `DangerZones` 常量；430 单测 / 289 GameTest；
  实机/专服/多人/配置热改 NOT RUN。
- **D111 #121（`b080edb`）**：服务端配置迁移 `combat.downed.floorHealth`/`slowAmount` 与
  `combat.session.minHungerFraction`/`fullHunger`；默认取 `Downed`/`CombatSession` 常量；
  434 单测 / 290 GameTest；实机/专服/多人/配置热改 NOT RUN。
- **D112 #124（`76db180`）**：按云端 #120 首片，接 D97 `noise_hud_v1` 的客户端只读调试 HUD；
  `NoiseHudView` 本地 200 tick 过期/空窗口覆盖/切维度断线清空，`NoiseHudOverlay` 左上角列表；
  无 C2S/协议/世界标记/键位；437 单测 / 48 类、290 GameTest；真实客户端/画面/双客户端/专服 NOT RUN。
- **D113 #126（`ca0bfc0`）**：按云端 #119 首片，拆解机默认不开放的服务端报价/原子扣物/给 `scrap`
  测试链路；无方块/菜单/命令/网络；夹具 `junk_valuable` + 5 scrap/item；非法/零产出不扣物；
  437 单测 / 48 类、291 GameTest；真实方块/菜单/持久化/并发 NOT RUN。
- **D114 #128（`bcf5268`）**：按云端 #118 首片，`g2xmc:quality` 组件 + `EquipmentQuality` 6 档；
  仅 `/g2 kit` 固定来源给 `field_jacket` 写入 `GOOD`；不改基础属性/价格/词条/掉落，旧堆栈无组件
  保持原行为；客户端 tooltip 追加品质行；437 单测 / 48 类、292 GameTest；真实客户端/重登 NOT RUN。
- **D115 #130（`c9bd80d`）**：按云端 #118 第二片，单个 VIT 词条经 `g2xmc:affix` 组件进入
  `EffectiveStats`/`StatRecompute` 现有属性通路；`/g2 kit` 固定给 `field_jacket` 加 `VIT +2`；
  换装只重算一次、脱下撤回；客户端 tooltip 追加词条行；437 单测 / 48 类、293 GameTest；
  真实客户端/重登/多人 NOT RUN。
- **D116 #132（`6a21c9f`）**：拆解机结算前检查权威余额容量；`Status.BALANCE_FULL` 在
  shrink/add 前整笔拒绝；`MAX-5` 成功、`MAX-1`/`MAX` 拒绝且不扣物；437 单测 / 48 类、
  294 GameTest；真实方块/菜单/持久化 NOT RUN。
- **D117 #136（`e7336c6`）**：仅 GameTest 夹具稳定化：hearing 夹具清理附近残余非玩家/非尸变体
  生物；蜘蛛夹具隔离原版 `SpiderAttackGoal` 的明亮环境 1% 随机清目标并加前置断言；产品代码/
  断言强度未改；437 单测 / 48 类、294 GameTest；反向验证移除隔离精确失败；转换偶发另由 #134。
- **D118 #138（`e3947bd`）**：field 三件自定映射套装 1「幻想超限书屋」，2 件暴击 +6%（枪/近战），
  3 件仍 +6% 另加移速 +7.5%，只取最高档累计 Map 不叠档；`g2xmc:equipment_set` 组件 + `EquipmentSetBonuses`
  + `CriticalHit`/`Characters`/`StatRecompute`；旧堆栈不变；437 单测 / 48 类、295 GameTest；
  真实客户端/重登/4 件档/75 套/原版归属 NOT RUN。
- **D119 #140（`e60eebd`）**：`SeededLootTable` 纯函数首片：调用方表（权重/数量范围）+ 固定 seed roll，
  返回新堆栈归调用者；无全局/持久计数、无保底、不改 `NecromorphLoot`；测试夹具固定 seed
  `123456789` 钉死向量；437 单测 / 48 类、296 GameTest；真实掉落接线/保底/重启持久计数 NOT RUN。
- **D120 #142（`a2cd281`）**：S4 配件首片：`AttachmentCompatibility` 自定逐枪白名单（camera/revolve 全拒绝，
  pistol_heavy 仅瞄具，其余 6 把双槽）；`AttachmentInstall` 先验后扣物并新增 `INCOMPATIBLE_GUN`；
  旧件仍可卸；`AttachmentSample` 仍是唯一来源且普通入口关闭；不改效果/不接 109 行；437 单测 /
  48 类、297 GameTest；真实来源/兼容表/客户端 NOT RUN。
- **D121 #144（`a6e6f27`）**：`CombatManualPickup` 服务端手动拾取/附近列表（4 格自定半径）+
  `ItemEntityMixin` 自动拾取门（仅战斗背包手动路径打开时取消 `playerTouch`）；部分接收/满包/两人
  守恒；关包/退战恢复；无 C2S/UI/G 键；437 单测 / 48 类、298 GameTest；真实客户端/网络/UI NOT RUN。
- **D122 #146（`bc58b50`）**：P5 持久化首片：玩家 attachment 两阶段拆解账本（`pending`/`completed`，
  CODEC、上限 256）；`prepare` 只写意图、`commit` 重验余额容量后一次性扣物给 scrap 并记回执；
  重复请求 `REPLAYED` 不双扣；登录 `recover`；按玩家隔离；无方块/菜单/网络；437 单测 / 48 类、
  299 GameTest；真实存档重启/菜单/UI NOT RUN。
- **D123 #148（`77e3141`）**：P5 真实拆解机方块/只读菜单/C2S 意图/客户端屏幕接 D122 账本；
  管理员门控、5 scrap/item 夹具、占位模型、`/g2 kit` 来源；随机正 token 避免重启旧回执重键；
  重复请求 `REPLAYED`、溢出 `MAX-1` 拒绝/`MAX-5` 成功；437 单测 / 48 类、301 GameTest；
  真实客户端/方块交互/真实存档重启/多人 NOT RUN。
- **D124 #151（`ecf119e`）**：战斗背包菜单视为有效手动路径；客户端左侧附近掉落列表（4 格自定半径/
  最多 5）+ C2S `combat_backpack_pickup_v1` + `RequestBudget.PICKUP` + `pickupResponse`；无新键位/G 键；
  菜单打开关闭自动拾取、单击拾取、重放拒绝、关包退战恢复；437 单测 / 48 类、302 GameTest；
  真实客户端/网络/多人/UI NOT RUN。
- **D125 #153（`9be40f3`）**：四件锚点装备（field 3 + lucky_charm）自定映射套装 1 的 4 件档；
  `EquipmentSetBonuses.TIER_4` 累计快照 crit +6%/移速 +7.5%/闪避 +10%（不叠加各档）；
  `DamagePipeline` 并入 `DODGE_CHANCE_PERCENT` 后按 caps clamp；437 单测 / 48 类、303 GameTest；
  其余 74 套/正式归属/比例确认/真实客户端 NOT RUN。
- **D126 #155（`aeade21`）**：按玩家隔离的持久化连续未中计数 `LootPity`（attachment persistent+copyOnDeath，
  表上限 64，阈值/命中判定留调用方）；无默认阈值/全局/生产掉落接线；437 单测 / 48 类、304 GameTest；
  真实存档重启/死亡/生产掉落/配置/客户端 NOT RUN；不宣称已启用保底。
- **D127 #157（`6957e7f`）**：战斗背包左边距 <116 时标题栏折叠按钮 + 背包内紧凑附近列表
  （侧栏/全宽覆盖，18px 行、最多 5，复用 `pickup(UUID)` 请求）；宽屏左栏不变，无新键位/普通态变化；
  新增“只关包、不退战”自动拾取恢复独立 GameTest；437 单测 / 48 类、305 GameTest；
  真实客户端窄屏/缩放/点击/网络 NOT RUN。
- **D128 #159（`0eac04c`）**：拆解机方块门禁统一到共享 `G2Permissions.admin`；新增 2 条 GameTest
  （真实放置方块非管理员拒绝/显式 GAMEMASTER op 后打开真实菜单；两玩家菜单与账本隔离、重放不串账）；
  437 单测 / 48 类、307 GameTest；真实专服/客户端/权限连接/重启/生产定价 NOT RUN。
- **D129 #161（`a3b9a35`）**：按 #119 Owner 裁决落拆解机内置 9 格容器与 `RecycleAmount` 组件；
  `processFirst` 按槽位 0..8 跳过空/0、首件非零按配置给 scrap、余额溢出整笔拒绝；
  漏斗可送入、`canTakeItemThroughFace=false` 拒绝外部抽取；破坏方块由原版 `preRemoveSideEffects`
  掉落内容；D123 菜单/5 scrap 夹具不变；437 单测 / 48 类、313 GameTest；
  正式 515 行物品定义映射/菜单接线/外部抽取/实机 NOT RUN。
- **D130 #163（`eb48b8f`）**：拆解机容器 9→36 复用屏幕；`DisassemblyMenu` 绑定机器容器与 D122
  machine 来源 ledger pending/commit/recover，按 0..35 跳过空/0、首件配置产出、忽略选中槽、溢出整笔拒绝；
  `EMPTY/NO_RECYCLE` 状态+文案；437 单测 / 48 类、314 GameTest；
  真实客户端/世界重启/515 行物品定义/生产定价 NOT RUN。
- 决策：D74=#34，D75=#37，D76–D78=#39，D79=#41，D80/D81=#42，D82=#44（已合并），
  D83=#46，D84=#42（进度包），D85=#47（S3c 屏幕），D86=#47（整栈合并顺序），
  D87=开发期合并，D88=#49（披露边界与交接文档授权边界），D89=#56（S4 配件），
  D90=#57（数字键客户端输入守卫），D91=#67（D80 槽位写计数），
  D92=#61（S4-4a 物品/安装 API），D93=#65（S4-4b-1 C2S 意图/服务端自解析），
  D94=#69（S5-1 噪音模型），D95=#73（噪音目标侧尸变体判定），
  D96=#76（S5-2 Creeper 引信/历史/换弹口径），D97=#78（S5-3 只读快照），
  D98=#79（S4-4b-2a 背包手配件屏幕），D99=#81（S4-4b-2b 开发期补给），
  D100=#87（S6-1 听觉记忆），D101=#90（S6-2 听觉优先状态机与服务端配置），
  D102=#97（S6-3 受击反击优先于搜索），D103=#102（combat 配置模块），
  D104=#104（combat.roll 配置模块），D105=#106（combat.aim/swap 配置模块），
  D106=#108（combat.eating/backpack 配置模块），D107=#110（combat.resources 配置模块），
  D108=#112（combat.damage 配置模块），D109=#114（combat.melee/recoil 配置模块），
  D110=#116（combat.dangerZone 配置模块），D111=#121（downed/session 剩余配置模块），
  D112=#124（噪音调试 HUD 客户端只读列表），D113=#126（拆解机服务端测试链路），
  D114=#128（野战外套+品质首片），D115=#130（单个 VIT 词条首片），
  D116=#132（拆解机余额溢出整笔拒绝），D117=#136（hearing GameTest 夹具稳定化），
  D118=#138（套装 2/3 件累计效果首片），D119=#140（固定种子掉落表首片），
  D120=#142（配件逐枪白名单首片），D121=#144（战斗手动拾取首片），
  D122=#146（拆解持久化两阶段首片），D123=#148（拆解机方块菜单首片），
  D124=#151（战斗背包附近物列表与拾取界面），D125=#153（套装 4 件档与闪避通道），
  D126=#155（保底计数持久化首片），D127=#157（战斗背包窄屏折叠附近列表与只关包验证），
  D128=#159（拆解机方块门禁与多玩家隔离回归），D129=#161（拆解机内置容器与正式回收量首片），
  D130=#163（拆解机菜单接内置容器与机器账本首片）；新决策从 **D131** 起。
- 规则：不 force-push、不改已发布提交信息；真实客户端/专服/画面验证归测试组，程序组不直接
  联系测试组，实机请求经审核组转交。
- **安全整改线**：PR #13（`45c67e1`）与 PR #26（`a056f8e`，issue #25 四轮复审）均已合入 main；
  **#16**（SEC-07 依赖校验，`aac9ef4`）仍 Open，由该线认领；issue #12 只剩 SEC-07
  与分支保护/secret scanning/生产 RCON（维护者核对）。新号从 D131 起。

## 为什么拆开

上一版共享 `HANDOFF.md` 被审核组整体改写成审核视角（角色、禁改代码、PR 状态也变旧），
程序组/测试组/美术组再读会串组。现在每组维护自己的文件，索引只保留跨组共享事实。
