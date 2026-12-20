# 程序组长期计划（program PLAN）

> 长期方向与不变量；短期任务在 `TODO.md`，当前状态在 `HANDOFF.md`。
> 只写会影响多个迭代的决策，不把每日 PR 状态抄进来。

## 使命

在 Minecraft Java 26.2 / Fabric 上，把 G2 的战斗与生存循环实现为服务端权威、
可测试、多人安全的 mod；保持原版战斗可用，不接管原版规则。

## 已完成基线

- M1/M2 工程与战斗骨架；9 种枪、弹匣/备弹、换弹、伤害管线、HUD、角色/天赋/经济。
- S1+S2（#39）：战斗食物回血限速、饥饿实时推进。
- #44（D82）：死亡屏隐藏 G2 HUD、死亡停止食物回血、HUD 布局/键位修复。
- #46（D83）：倒地状态一致性——AI 不吃倒地目标、饥饿/回血冻结、倒地拒绝手动退战。
- #42（`0c24633`，D80/D81/D84）：S3a 背包进食服务端骨架、S3b 显式会话/C2S/限流、
  S3c 服务端进食进度包；255 单测 / 183 GameTest。C2S 与普通玩家入口默认关闭。
- #47（`cc19d72`，D85/D86）：S3c 真实战术背包屏幕；255 单测 / 185 GameTest。
- #55（D90）：战斗模式数字键不再预测换槽，客户端在 `handleKeybinds` 入口 drain；
  服务端拒绝 + 纠正保留。真实客户端仍待测试组。
- #56（`b3c53dc`，D89）：S4 数据模型与射击效果切片——`g2xmc:attachments` 组件、
  消音器只缩放 `NoiseBus` 响度、瞄具只缩放瞄准散布；main 基线 273 单测 / 189 GameTest。
  物品/获取/安装 UI 属 S4-4，未做。
- #61（`edd6cac`，D92）：S4-4a——`g2xmc:suppressor` / `g2xmc:scope` 物品（占位美术）
  与服务端 `AttachmentInstall`（`install`/`remove`，独立 `Outcome`，只消耗 1 个，背包满拒绝不丢件）；
  278 单测 / 200 GameTest。**没有** UI、C2S、配方、掉落或普通玩家入口（S4-4b）。
- #64（`087e4a0`，D92 修订一）：安装入口拒绝**非默认组件**的配件栈（`MODIFIED_ATTACHMENT`，
  不消耗、不动枪、原栈逐位保持），卸下仍返回默认栈；main 基线 278 单测 / 204 GameTest。
  完整组件保留仍 DEFERRED。
- #65（`3108e57`，D93；分支 head 曾为 `1901ba7`）：S4-4b-1——两个只带位置的 C2S 意图包 +
  服务端自解析 + `-Dg2xmc.attachments` 与 GAMEMASTER 双门控 + `RequestBudget.Channel.ATTACHMENT`
  + overlay 反馈；292 单测 / 214 GameTest，已合入 main `3108e57`。
  **没有**屏幕/键位、获取途径或客户端发送代码。
- **D80 缺口关闭（#67 = `f4e9636`，D91）**：战斗背包进食改用
  服务端**单调槽位写计数**——`Inventory` 钩子在写入发生时给该槽加一（`InventoryMixin` 10 注入点），
  会话每 tick 比对基线，**写回原内容也取消**。main 基线 304 单测 / 221 GameTest。
  普通玩家入口**仍未开放**。
- **S5-1 噪音事件模型（D94，#69 = `1ca95b1`，feature head `9a8da8a`）**：`NoiseEvent`
  （kind / 位置 / 维度 / 来源 / 基础响度 / 乘数）+ 可插拔 `NoiseModel`（`loudness` + `radius`）+
  `NoiseSnapshot`；默认 `WeightedNoiseModel` 保留占位数逐位不变，新增 `EXPLOSION` 与 128 格上限；
  枪声**走**消音器（因子进事件）、换弹**不受**消音器（DEFERRED）、两个爆炸发射点是本期唯一故意的
  AI 可观察增量。319 单测 / 227 GameTest。**已合入 main**；Creeper 引信/实机/多人/画面/平衡 NOT RUN。
- **S5 目标侧修正（D95，#73 head `3f4bd4d` → 已合入 main `5ab0d74`；实测基线 `fcf42e3`）**：S5-1 声称的「AI 目标响应」在 `1ca95b1`
  上其实没发生——重定向循环按 `g2_infected` 标签过滤，而**没有任何实体带这个标签**（项目打的是
  `Necromorphs.TAG = "g2_necromorph"`）。D95 把判定换成类型级 `NecromorphMob`（五个身体类型一次性
  覆盖正常生成/转化/精英/Boss/变种）、最近玩家补 `Necromorphs::canAttack`（倒地不再被选），
  **方盒 40×20×40 与「离怪最近」逐位不变**；319 单测 / 229 GameTest。**已在 main，爆炸噪音会改目标。**
- **S5-3 只读噪音快照（D97，#78 `fb88c27` → `a746c40`）**：补上读数**离开服务端**的唯一缺口——
  `g2xmc:noise_hud_v1` 把 `NoiseBus` 窗口的**最新 8 条**（kind / 位置 / 半径 / 来源 / 维度 /
  `sequence` / `gameTime`，oldest first，从旧端截断）发给**有权限的**客户端。
  `clientboundPlay` 注册且**全仓库没有接收器**（只读是结构事实），**不新增 C2S 入口、不新增
  `RequestBudget` 通道**；门控 = `-Dg2xmc.noiseHud=true` **且** `commands/gamemaster`（fail-closed，
  普通玩家永远不收）+ `canSend` 第三层；频率 = 每连接 **≤1 包/20 tick 且仅当窗口变化**；
  断线/换维度/门控关闭 `forget`，`ServerState.reset` → `clearAll()`。349 单测 / 240 GameTest。
  **不做客户端 UI/渲染**（云端组 PR #75 消费该契约）；真实客户端/HUD 画面/多人 NOT RUN。
- **S5-2 服务端收口（D96，#76 head `80f0675` → 已合入 main `05df83c`）**：补齐 S5 服务端剩下的
  两处缺口，并把一条
  DEFERRED 变成决定 —— ① **Creeper 引信爆炸接噪音**：`CreeperMixin` 注入原版
  `Creeper#explodeCreeper`（26.2 里是 private，无 Fabric 爆炸回调），选实体自己的引爆点而**不选**
  `Level#explode`（后者是全游戏爆炸的漏斗，需要过滤，过滤错就会误归属）；注册在**common** mixin 配置
  （单人世界逻辑服务端在物理客户端里），只对 `ServerLevel` + `NecromorphCreeper` 生效，
  **原版苦力怕静默**；来源 = 实体 UUID、位置 = 实体位置、一次爆炸一条。② **`NoiseBus` 有界 32 条
  FIFO 历史** + `history()` 只读副本 + `clear()` 一并清空 + `/g2 noise history`（debug 门控）。
  ③ **换弹不受消音器**由 DEFERRED 升级为**已决定的行为**（因子恒 `1.0`）。326 单测 / 233 GameTest。
  **不做 UI/可视化**（云端工作组 PR #75）；实机/多人/画面 NOT RUN。
- **S6-1 听觉记忆（D100，#87 → main `e4088a4`）**：`HearingMemory` 只读值 +
  `NoiseBus#lastHeard`，既有 40×20×40 盒内为每只尸变体记录，先记录后反应，不改 AI；359 单测 /
  247 GameTest；实机/多人/AI 行为变化 NOT RUN。
- **S6-2 听觉优先状态机 + 服务端配置（D101，已随 #90 合入 main `b9e87a3`，含修订一 `4271eee`、修订二 `d30058b`）**：
  `CALM/SUSPICIOUS/SEARCHING/COMBAT/RETURN` 纯状态机（可注入配置）+ `HearingController`
  弱键表/tick 控制器 + `InvestigateNoiseGoal`；`NoiseBus.emit` 不再 `setTarget(nearestPlayer)`
  （D95 的最近玩家规则被取代，盒子几何保留），只调查声源位置；修订一：只移除广域
  `NearestAttackableTargetGoal`（保留 `HurtByTargetGoal` / `EndermanLookForPlayerGoal` 等反应
  目标；`NecromorphEntity` 补注册 `HurtByTargetGoal`），弱视觉 6 格 / 70° / 8 tick 确认
  `COMBAT` 的候选扩到任意可攻击 `LivingEntity`（村民/铁傀儡/海龟/末影螨；排除创造/旁观/
  倒地玩家与 `NecromorphMob`），COMBAT 目标按 UUID 在 `ServerLevel` 解析；`config/g2xmc-server.json`
  （`hearing` / `noise` 模块，`-Dg2xmc.config` 可覆盖）驱动状态机与 `WeightedNoiseModel`；
  修订二：`DWELL` 期间 `InvestigateNoiseGoal` 继续占用 `MOVE`/`LOOK`（停寻路、不冻结物理；
  26.2 `canBeReplacedBy` 严格优先级实核），不被同/低优先级游荡抢占且 `RETURN` 正常离开；
  `lastAcceptedHearingTick` + `HearingController.currentTick()` 逻辑仲裁 tick 显式保证
  `HEARING_FIRST` 下 `vision.confirmTicks=1` 同 tick 视觉不能抢回听觉，`VISION_FIRST` 仍按
  配置优先（两种优先级均有 live target/调查点对照测试）；
  `docs/PLAN.md` §10 同步「服务端配置按模块迁移、新功能参数随功能提供」；
  395 单测 / 47 类、266 GameTest（`HearingStateGameTest` 19 条，含真实 `MeleeAttackGoal`
  打掉村民血量与真实 GoalSelector DWELL 保持）；实机/专服/多人/寻路/平衡/5 种身体各自攻击
  表现 NOT RUN；`HURT` 噪音发射点仍未处理（待 owner）。
- **S6-2 / D101 修订三 + 修订四（#93 已合入 `cb53346`；修订四 = #94 已合入 `9b5c9df`）**：修订三让已有
  追击目标（含原版反击 target）在升级声音下清 target 并进 `SEARCHING`/导航声源；修订四在
  `Necromorphs.blocksTargetAcquisition` + 5 个身体覆盖 `setTarget`（无 Mixin/反射）里，对
  `SUSPICIOUS`/`SEARCHING`/`RETURN` 拒绝非视觉目标（封住末影人 `EndermanLookForPlayerGoal`
  26.2 无 timestamp 重取与 5 身体 `SEARCHING` 受击假状态），`CALM` 对视/反击与 `COMBAT` 目标
  保留；`SEARCHING` 受击口径=抑制不切 COMBAT（**该条已被 D102 取代**）；396 单测 / 47 类、
  `All 272 required tests passed`（#94）；实机/专服/多人/寻路 NOT RUN。
- **S6-3 受击反击优先于搜索（D102，#97 已合入 `d5ee5b2`，分支 `feat/20261216-retaliation-priority`）**：
  参考 Blacklist 式分级感知/LKP：逻辑服务端 `ServerLivingEntityEvents.AFTER_DAMAGE` 在
  `damageTaken > 0` 且攻击者有效（alive、同维度、非创造/旁观、非尸变体、`Necromorphs.canAttack`
  排除倒地玩家）时，让任意状态立即进入 `COMBAT`（target=攻击者、LKP=攻击者位置、丢视线计时
  清零、清调查阶段/视觉进度/重复线索、保留 `lastConsumedSequence` 与已有 anchor）；先设
  `COMBAT` 再 `setTarget`，`blocksTargetAcquisition` 对非受击外部目标仍拒绝；D101 的 COMBAT 声音
  规则不变；丢视线 20 tick 后按 D101 去 LKP 搜索再返回。不新增配置键/不改客户端/网络/渲染/
  依赖/版本/Mixin；398 单测 / 47 类、278 GameTest；实机/专服/多人/寻路/5 身体攻击/配置读写 NOT RUN。
- **服务端配置 combat 模块（D103，#102 已合入 `b774fb1`，分支 `feat/20261216-combat-config`）**：按 `docs/PLAN.md`
  §10 迁移 `combat.downed` + `combat.session` 共 5 个值（`timeoutTicks` 200/1–1200、
  `reviveHealthFraction` 0.20/0–1、`allyRadius` 8.0/0–64、`reentryCooldownTicks` 600/0–2400、
  `exitRegenWindowTicks` 200/0–1200），默认值直接取 `Downed`/`CombatSession` 现有 public 常量，
  `Downed`/`CombatSession` 每次调用读 `ServerConfig.current().combat()`；缺省/错类型/越界按 D101
  口径处理；默认行为与玩法不变；`CombatRoll`/`AimState`/`WeaponSwap`/`CombatEating`/
  `CombatBackpack`/`CombatResources`/伤害常量等留待后续模块；402 单测 / 47 类、282 GameTest；
  实机/专服/多人/配置热改/外部路径 NOT RUN。

## 里程碑

| 优先级 | 里程碑 | 内容 | 验收要点 |
| --- | --- | --- | --- |
| P0 | S3 战斗背包进食 | S3a 服务端骨架、S3b 显式会话/C2S/限流、S3c 真实屏幕与进度包 | #42 已合入 `0c24633`；#47 已合入 `cc19d72`；**D91 已随 #67 合入 `f4e9636`（覆盖已挂钩入口，残余见 D91）**；普通玩家入口保持关闭直到实机 T1–T8 |
| P1 | S4 配件 | 首版仅枪口消音器（降噪）+ 瞄具（视野/散布）；服务端数据与效果先于 UI，物品与安装 API 先于屏幕，屏幕与获取途径最后 | 配件槽位数据可持久化；消音器只改噪音、不改成命中；瞄具只改瞄准散布；无配件时数值与当前一致；GameTest 覆盖；物品 id 与配件定义 id 一致；安装/卸下不静默丢件；**意图包只带位置、服务端自解析**；**S4-4b-2a 屏幕（D98）/2b 开发期补给（D99）已合入，仅显式开关 + GAMEMASTER，普通玩家入口仍关；正式获取途径未做** |
| P2 | S5 噪音框架 | 噪音事件总线 + 可插拔 `NoiseModel` + 只读快照契约 + 调试可视化 | 枪声/换弹/爆炸都走同一总线；消音器接入同一模型；测试可断言事件。**S5-1（D94）、目标侧（D95）与 S5-2（D96，main `05df83c`）已合入；S5-3（D97，#78 `a746c40`）提供只读 S2C 快照作为 HUD 契约（门控/频率/上限/只读）；UI 2a（D98，#79 `49ef4b7`）只做背包手屏幕，渲染/HUD 仍由云端 #75 后续**；换弹保持不受消音器（D96） |
| P2 | S6 敌人改造 | 原版怪物属性/掉落/外观 + 听觉与警觉状态机 | 服务端权威；AI 目标与噪音一致；专服/多人安全。**S6-1 听觉记忆（D100，#87）已合入：只记录、不迁移、不改 AI；S6-2 听觉优先状态机 + 服务端配置（D101，含修订二）已随 #90 合入 main `b9e87a3`（HEARING_FIRST 默认、VISION_FIRST 可配；声音只给声源、不设 target；弱视觉 6 格/70°/8 tick；搜索/停留/返回/丢目标超时可配；DWELL 保持 MOVE、同 tick 听觉优先仲裁已修）；S6-3 受击反击优先于搜索/返回 + LKP（D102，#97 已合入 `d5ee5b2`；受击任何状态→COMBAT/target=攻击者/LKP，D101 修订四第 4 条受击抑制已取代）；实机/专服/多人/寻路 NOT RUN** |
| P3 | S7/S12 成长 | 等级、技能点、属性点、双轨曲线与界面 | 存档 attachment 兼容；旧档可读；不破坏现有天赋 |
| P3 | S8 存档 | 玩家附件承载角色/等级/点数/技能 | 持久化 round-trip；`copyOnDeath` 语义有测试 |
| P3 | S9 HUD | 弹药、冷却、护甲/生命扩展、噪音指示 | 只读服务端快照；死亡/倒地/屏幕状态不叠画 |
| P3 | S10/S18 资源 | 枪械像素素材、音频转码、图标管线 | 不新增未授权原作素材；素材规范先于批量 |
| P4 | S11 装备栏 | 原版槽位优先，塞不下才进自建护符位 | 不改原版背包界面；独立菜单 + Attachment |
| P4 | S13–S17 | 经济/工作方块/雷暴/结构/战利品/委托 | 按 docs 计划逐项授权；不一次性铺开 |

## 当前技术主线

1. **S3 收口**：#42（`0c24633`）、#47（`cc19d72`）已合入；**D91 已随 #67 合入 `f4e9636`**
   （覆盖已挂钩的 `Inventory` 写入口，残余见 D91）。剩下的是测试组在 main 上的 T1–T8，
   以及放开普通玩家入口这个**独立决定**。D91 合入不等于实机通过，也不等于对玩家开放。
2. **S4 服务端骨架 → 物品与安装 → 意图层**：数据/效果已合入（#56）；物品与服务端安装/卸下
   API 已合入（#61，含 #64 的修订一）；意图层已合入（#65 = `3108e57`，S4-4b-1），**包只带位置**、
   服务端自己解析背包/档案里的栈，并且默认关闭。剩下的是 S4-4b 的屏幕/键位与获取途径
   （配方/掉落/商店），以及放开普通玩家入口这个**独立决定**（D91 已随 #67 合入，
   覆盖已挂钩入口；残余见 D91）。
3. **S5 噪音框架**：事件/模型（D94，#69 `1ca95b1`）、目标侧（D95，#73 `5ab0d74`）与
   S5-2（D96，#76 `05df83c`）已合入；枪声/换弹/爆炸走同一 `NoiseEvent`，默认模型保留占位数值并
   新增 `EXPLOSION`+上限，消音器作为事件字段接入。S5-3（D97，#78）把读数**送出服务端**：
   只读 S2C 快照 + 双门控 + 频率上限，且**不新增 C2S 入口**（见不变量）。
   剩余：HUD 画面（云端消费 D97 契约）、S6-2 实机验收、玩法平衡。原则不变：**消音器不能只改声音音量**，它必须通过同一噪音模型可断言。
4. **S6 敌人改造**：S6-1 听觉记忆已合入（D100）；S6-2（D101，已合入 `b9e87a3`）把听觉记忆接到
   `CALM/SUSPICIOUS/SEARCHING/COMBAT/RETURN` 状态机与 `InvestigateNoiseGoal`，声音只给声源位置，
   `COMBAT` 仅由弱视觉确认/既有目标产生；同时落地服务端统一配置 `hearing`/`noise` 模块。
   S6-3（D102，#97 Draft）让受击反击优先于搜索/返回（任意状态受击 → `COMBAT` + LKP），丢视线
   20 tick 后按 D101 去 LKP 搜索再返回，并取代 D101 修订四的 SEARCHING 受击抑制口径。
   剩余：审核/实机验收（真实寻路、专服/多人、手感与数值平衡）；`VISION_FIRST` 仅作可配置分支。
5. **测试与实机分离**：GameTest 只证明无头逻辑；真实客户端、专服、多人、画面归测试组，
   程序组只记录未验证项。

## 不变量

- 客户端不拥有权威状态；不 import `net.minecraft.client.*` 到 common。
- 不直接调用 OpenGL；渲染走 `GuiGraphics`/Blaze3D/`RenderType`。
- 不在渲染/服务端线程做 I/O 或阻塞。
- 不擅自升级 MC/Fabric/Loom/Gradle/JDK，不加第三方库。
- 默认关闭的试用功能可以先合入（D87），但普通玩家入口/发布是独立决定。
- 任何 key 的持久化必须 round-trip；空槽位用 `ItemStack.OPTIONAL_CODEC`。
- 不删除/弱化已有测试来让 CI 变绿；不吞异常掩盖失败。
- **客户端预测缺口一律在输入/事件层拦（D90）**：原版先预测、服务端后纠正的路径，客户端要么用
  FAPI 事件（`ClientHotbarScrollEvents`、interaction callbacks），要么在最靠近按键的 mixin
  drain 掉；**不拦 `Inventory#setSelectedSlot` 这类"纠正包也要走"的方法**——拦它会把服务端
  纠正一起挡掉。服务端判定永远保留，客户端守卫只是减少无谓的预测与回滚。

- **物品只承载"能不能装"，不承载效果（D92）**：配件物品的 id 就是配件定义 id，栈→定义走物品
  注册表，不维护第二张映射表；一切数值仍由枪栈的 `g2xmc:attachments` 组件（D89）决定。
  安装/卸下只在逻辑服务端发生，且**任何拒绝都不得丢件**：背包满就拒绝，不做"掉地上"。

- **意图包只描述"我想做什么"，不带栈（D93）**：C2S 包只带位置（来源 + 槽位 + 线码），
  服务端用自己的背包与档案解析 `ItemStack` 再调用 API；线码是显式常量不是 `ordinal()`；
  拒绝顺序固定为门控 → 形状 → 限流 → API；反馈走既有 overlay，**静默三类只给"没有副作用"的拒绝**
  （`DENIED`/`THROTTLED`/`MALFORMED`），且 API 新增 `Outcome` 必须在 `Reply` 里有映射（穷尽 switch）。
  不可变容器的元素也可能是活栈：**要持久化就显式写回**，不要依赖就地修改"碰巧"生效。

- **"有没有被改过"用写计数，不用内容比较（D91）**：内容/身份只在采样点成立，所以**在两次采样
  之间改完又改回是不可见的**。需要"是否被动过"的地方（目前是背包进食会话）一律读单调写计数：
  计数在写入发生时递增、只增不减，**写回原内容不会撤销它**。钩子只**观察**写入、从不拒绝写入——
  "拦截写入"要额外背客户端纠正包、内部写入重入豁免与一堆会话外的原版行为变更，代价更大。
  计数只挂在**逻辑服务端**（`player instanceof ServerPlayer`），客户端预测不参与计数。

- **发射点只说事实，模型决定数值（D94）**：噪音的调用方只描述 kind/位置/维度/来源/基础响度/
  配件因子，**不计算半径**，也不认识半径；换成「响度 × 每类权重 × 8」之外的口径只替换
  `NoiseModel`，不改任何调用点。基础响度与因子必须**分开**：预乘会让「本来安静」与「被消音」
  不可区分，因子为 0 还会把事件静默删掉。模型的输出必须有限且非负（违反即抛异常，不折成 0），
  荒谬输入的边界（128 格上限）由**模型**兜，不是由调用方兜。

- **事件记录 ≠ 目标响应（D95）**：`NoiseBus.last()` / `/g2 noise` / 快照只能证明「事件发了、
  模型算了」，**不能证明有身体响应**。因此：
  1. 任何关于「AI 会听」的声明都必须断言 Mob 的**实际目标**（测试 `getTargetUnchecked()`，
     实机看行为），不能拿事件、快照、半径当证据——`g2_infected` 那个缺陷正是这样骗过了所有测试。
  2. "谁属于这个集合"用**类型级谓词**（`NecromorphMob`），不用运行期字符串标签：标签写错不会
     编译失败，也看不见。标签仍可用于表现/变体解析，但**不能**作为行为门控。
  3. 夹具里的玩家必须**真的可被选为目标**：`Mob.setTarget` 会经 `asValidTarget` 静默丢掉
     创造/旁观/不可攻击者，用它们做夹具会得到**假绿**。
  4. 「同一规则」要照原样保留才叫修正：D95 只换判定集合与目标谓词，**方盒 40×20×40 与
     「每只 Mob 挑离自己最近的玩家」逐位不变**；改成球形或「离爆炸最近」属于**新设计**（S6），
     必须另立决策，不许顺手改。**（S6-2 / D101 已取代「最近玩家 setTarget」，盒子几何保留：
     声音只让尸变体调查声源位置，不再凭空获得玩家身份/实时位置。）**

- **听觉优先、声音只给位置、只有弱视觉能给目标（D101）**：`NoiseBus.emit` 保留
  `AABB.ofSize(position, 2r, r, 2r)` 与 `NecromorphMob` 判据，但不再写 `setTarget`；声音进入
  `CALM/SUSPICIOUS/SEARCHING/RETURN` 的搜索/返回状态机。`COMBAT` 目标只能由弱视觉确认（默认
  6 格 / 70° 总角 / 连续 8 tick 无遮挡；候选为任意可攻击 `LivingEntity`，排除创造/旁观玩家与
  `NecromorphMob`）或既有目标（受击反击 / 对视激怒 / 宽限期内的 COMBAT 目标）产生；丢视线容忍
  20 tick，之后去最后确认位置搜索，不持续追踪不可见目标。默认 `HEARING_FIRST`（新有效声音重置
  视觉确认并优先），`VISION_FIRST` 仅作可配置分支；同一 sequence 只消费一次。参数全部走服务端
  配置（见下条）；**只移除广域自动索敌 `NearestAttackableTargetGoal`，保留 `HurtByTargetGoal` /
  `EndermanLookForPlayerGoal` 等原版反应目标**（修订一）。**修订四**：控制器拥有导航
  （`SUSPICIOUS`/`SEARCHING`/`RETURN`）时，身体 `setTarget` 拒绝非视觉确认的目标；`CALM` 对视/
  反击保留，`COMBAT` 仍由弱视觉先设状态再 `setTarget`；不删原版反应 goal，不靠 Mixin/反射。
  **修订四第 4 条（`SEARCHING` 受击抑制）已被 D102 取代**：受击是最高优先级，先进入 `COMBAT`
  再 `setTarget`，`blocksTargetAcquisition` 仍拒绝非受击外部目标。

- **受击反击优先于搜索/返回，丢视线搜 LKP（D102）**：逻辑服务端 `ServerLivingEntityEvents.AFTER_DAMAGE`
  （无 Mixin/反射）只在 `damageTaken > 0`、受伤实体是存活 `NecromorphMob`、攻击者通过
  `validTarget`（alive/同维度/非创造旁观/非尸变体/`Necromorphs.canAttack` 排除倒地）时触发；
  任意状态受击 → `COMBAT`（target=攻击者、LKP=攻击者位置、丢视线计时清零、清调查阶段/视觉进度/
  重复线索，保留 `lastConsumedSequence` 与已有 anchor）；被另一攻击者打则切换目标并重置计时。
  受击后丢视线沿用 `hearing.targetLoss.ticks`（20）→ `SEARCHING` LKP → `RETURN`；D101 的
  COMBAT 声音规则（低响度不打断、升级声音改道）不变；不新增配置键。

- **调试读数只下发、不接受订制（D97）**：给客户端看的服务端读数一律是
  **单向 S2C 快照**——注册在 `clientboundPlay`、**不注册任何接收器**，客户端拿不到任何能改服务端
  状态的入口；因此也**不新增 C2S 订阅通道与该通道的 `RequestBudget` 桶**（`RequestBudget` 限的是
  **请求**，而读数路径没有请求）。
  1. 门控必须**两条件 fail-closed**：显式开启的系统属性 **且** 服务端权限集里的
     `commands/gamemaster`；门控**先于建包**，默认配置下的成本是每玩家每 tick 一次属性读取。
  2. 包必须**有界且定宽**：固定条数上限（当前 8）、条目内无变长集合、字符串显式限长、
     解码端用 `PacketBounds` 在分配之前拒绝超限计数；未知枚举码**拒绝**而不是降级（降级会让读数
     静默说谎）。加字段要开新 payload id，不许加长包体。
  3. 频率由**发送端**保证（当前 ≤1 包/20 tick 且仅当内容变化），不依赖调用方的 modulo；
     状态按连接存、断线/换维度/关服都要清（D34）。
  4. **读数不是玩法**：加了读数不等于加了能力——不能因为"客户端能看到"就放开任何写路径。

- **服务端配置按模块迁移（D101；D103 迁移 combat downed/session）**：配置只在**逻辑服务端**读取/生效（当前
  `config/g2xmc-server.json`，`-Dg2xmc.config=<path>` 可覆盖；无网络/命令/客户端入口），
  缺文件/缺键用默认，非法类型日志回退、越界日志夹取，硬上界（如 `noise.maxRadius ≤ 128`）
  不可绕过。当前已接 `hearing` + `noise`（D101）与 `combat.downed` + `combat.session`（D103，
  默认值来自现有 public 常量）；**不把全项目存量参数塞进同一个 PR**，今后新功能参数随功能提供并
  登记到对应模块，旧参数按模块逐步迁移。**尚未迁移（后续模块，另开决策/PR）**：`CombatRoll`、
  `AimState`、`WeaponSwap`、`CombatEating`、`CombatBackpack`、`CombatResources`、伤害/护甲常量等。

## 决策索引

- D74=#34，D75=#37，D76–D78=#39，D79=#41，D80/D81=#42，D82=#44，D83=#46，
  D84=#42（进度包），D85=#47（S3c 屏幕），D86=#47（整栈顺序），D87=开发期合并，
  D88=交接文档披露边界，D89=#56（S4 配件组件与效果口径），D90=#55（客户端预测缺口在输入层拦），
  D91=#67（D80 槽位写计数），D92=#61（S4-4a 配件物品与服务端安装/卸下；修订一随 #64），
  D93=#65（S4-4b-1 C2S 意图与服务端自解析），**D94=#69（S5-1 噪音事件模型与可插拔 `NoiseModel`）**，
  **D95=#73（S5 目标侧：统一尸变体判定 + 最近玩家口径，D94 更正）**，
  **D96=#76（S5-2：Creeper 引信、有界历史、换弹口径）**，
  **D97=#78（S5-3：只读噪音快照 S2C 契约，门控/频率/上限/只读）**，
  **D98=#79（S4-4b-2a 背包手配件屏幕与访问协商）**，
  **D99=#81（S4-4b-2b 开发期配件补给）**，
  **D100=#87（S6-1 听觉记忆，只读基础设施）**，
  **D101=#90（S6-2 听觉优先警觉状态机与服务端配置；`hearing`/`noise`；修订三见 #93/`cb53346`，修订四见 #94）**，
  **D102=#97（S6-3 受击反击优先于搜索/返回 + LKP；取代 D101 修订四第 4 条受击抑制）**，
  **D103=#102（服务端配置：combat 模块 downed/session 5 个值迁移，默认行为不变）**。
  **D104=#104（服务端配置 combat.roll 模块，已合入 `d49d7ef`）**，
  **D105=#106（服务端配置 combat.aim/swap 模块，已合入 `cbad77f`）**，
  **D106=#108（服务端配置 combat.eating/backpack 模块，已合入 `e0b1e23`）**，
  **D107=#110（服务端配置 combat.resources 模块，已合入 `fe0cda1`）**，
  **D108=#112（服务端配置 combat.damage 模块，已合入 `ffd570c`）**，
  **D109=#114（服务端配置 combat.melee/recoil 模块，已合入 `267ea77`）**，
  **D110=#116（服务端配置 combat.dangerZone 模块，已合入 `99f6c7a`）**，
  **D111=#121（服务端配置 downed/session 剩余模块，已合入 `b080edb`）**，
  **D112=#124（噪音调试 HUD 客户端只读列表，已合入 `76db180`）**，
  **D113=#126（P5 拆解机服务端报价/扣物测试链路，已合入 `ca0bfc0`）**，
  **D114=#128（P4 野战外套+品质首片，已合入 `bcf5268`）**，
  **D115=#130（P4 单个 VIT 词条首片，已合入 `c9bd80d`）**，
  **D116=#132（拆解机余额溢出整笔拒绝，已合入 `6a21c9f`）**，
  **D117=#136（hearing GameTest 夹具稳定化，已合入 `e7336c6`）**，
  **D118=#138（P4 套装 2/3 件累计效果首片，已合入 `e3947bd`）**，
  **D119=#140（P4 固定种子掉落表首片，已合入 `e60eebd`）**，
  **D120=#142（S4 配件逐枪白名单首片，已合入 `a2cd281`）**，
  **D121=#144（战斗手动拾取首片，已合入 `a6e6f27`）**，
  **D122=#146（P5 拆解持久化两阶段首片，已合入 `bc58b50`）**，
  **D123=#148（P5 拆解机方块菜单首片，已合入 `77e3141`）**，
  **D124=#151（战斗背包附近物列表与拾取界面，已合入 `ecf119e`）**，
  **D125=#153（套装 4 件档与闪避通道，已合入 `9be40f3`）**，
  **D126=#155（保底计数持久化首片，已合入 `aeade21`）**，
  **D127=#157（战斗背包窄屏折叠附近列表与只关包验证，已合入 `6957e7f`）**，
  **D128=#159（拆解机方块门禁与多玩家隔离回归，已合入 `0eac04c`）**，
  **D129=#161（拆解机内置容器与正式回收量首片，已合入 `a3b9a35`）**，
  **D130=#163（拆解机菜单接内置容器与机器账本首片，已合入 `eb48b8f`）**，
  **D131=#165（拆解机界面语义与机器账本边界回归，已合入 `5714307`）**，
  **D132=#167（保底计数与固定种子掉落表串联首片，已合入 `25e7915`）**，
  **D133=#169（尸变体击杀掉落接入保底计数首片，已合入 `4012897`，由 D134 撤销生产接线）**、
  **D134=#171（按原作裁决撤销自创击杀掉落保底计数接线，已合入 `61f409c`）**，
  **D135=#173（战斗背包窄屏复用拾取结果提示，已合入 `bc96428`）**，
  **D136=#175（正式回收原始数据表首片，已合入 `4da8ab8`）**，
  **D137=#177（正式回收表加载器与生成脚本校验补片，已合入 `a8d2f5b`）**，
  **D138=#179（正式品质掉落权重表与固定种子抽取原型，已合入 `c7c5ae1`）**，
  **D139=#181（拆解机漏斗送入菜单链与机器移除恢复回归，已合入 `0b68ef5`）**，
  **D140=#183（品质颜色显示与四件测试补给品质，已合入 `2df01b7`）**，
  **D141=#185（固定种子掉落表写入品质组件原型，已合入 `02250f9`）**，
  **D142=#187（品质相关审核 P3 收尾，已合入 `5287d14`）**，
  **D143=#189（测试补给加入拆解机回收夹具，已合入 `0704227`）**，
  **D144=#191（正式回收映射源值回归与原始品质枚举保留，已合入 `c1f0bb1`）**，
  **D145=#193（S08 食物保底计数状态机与持久化原型，已合入 `7f3274a`）**，
  **D146=#195（S08 原始食物候选清单正式资源与严格加载，已合入 `ed718cc`）**，
  **D147=#197（S08 掉落资格与固定种子选择原型，已合入 `e47fe98`）**，
  **D148=#199（窄屏背包进食进度条避让与布局几何回归，已合入 `0eb136a`）**，
  **D149=#201（S08 天赋等级服务与资格组合，已合入 `8f0937f`）**，
  **D150=#203（正式装备价格基数与回收候选中点，已合入 `819579a`）**，
  **D151=#205（S08 食物候选表补齐原始稀有度与价格字段，已合入 `cb99669`）**，
  **D152=#207（S08 元数据审核 P3 收尾，已合入 `f0eb770`）**，
  **D153=#209（S08 死亡顺序预览与阈值击不掉落回归，已合入 `324cb51`）**，
  **D154=#211（布局 pitch23 与数值契约测试硬化，已合入 `64a064d`）**，
  **D155=#213（S08 六角色槽位形状原型与静态存档歧义记录，已合入 `834e473`）**，
  **D156=#215（S08 原作存档夹具扫描证据与普通计数读回回归，Draft）**。
- 新决策从 **D157** 起（D91–D156 都已占用，不要再抢）；
  `DECISIONS.md` 索引与正文必须同步。
- D91 已随 #67 合入 `f4e9636`，D94 已随 #69 合入 `1ca95b1`，D95 已随 #73 合入 `5ab0d74`，
  D96 已随 #76 合入 `05df83c`，D97 已随 #78 合入 `a746c40`，D98 已随 #80 合入
  `91f8940`，D99 已随 #81 合入 `efe8bee`，D100 已随 #87 合入 `e4088a4`；
  本 docs 分支由 merge 带入，**没有手工复制**。
- **已知盲区**：`DecisionsIndexTest` 只读 `DECISIONS.md`，不校验本文件的决策索引，
  所以上面 `D98=#79` / `D99=#81` / `D100=#87` 这类镜像引用没有机器检查（见 `TODO.md` 的同名条目）。
