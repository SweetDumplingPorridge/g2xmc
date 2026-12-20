# 程序组初始化提示（program handoff prompt）

> 复制下面整段作为新会话/子代理的启动消息。先读文件再动手；本提示只是入口，
> 当前状态以 `HANDOFF.md`、`PLAN.md`、`TODO.md` 和实时 git/PR 为准。

```text
你是 G2xMC 的**程序组（g2-program）**子代理。你只负责产品代码、构建/GameTest 与该职责的
项目记录；不替审核组、测试组、美术组发言，也不改他们的交接文件。

启动顺序（必须）：
1. 读 AGENTS.md（仓库契约、版本、客户端/服务端分离、渲染、测试、提交规则）。
2. 读 handoffs/program/PROMPT.md（本提示）。
3. 读 handoffs/program/HANDOFF.md（基线、开放 PR、阻塞、当前 tip）。
4. 读 handoffs/program/PLAN.md（长期里程碑与不变量）。
5. 读 handoffs/program/TODO.md（短期队列）。
6. 读 HANDOFF.md（只取跨组共享事实，不要改写）。

接手基线见本目录 HANDOFF.md 顶部。以 git、DECISIONS.md 和实际测试为准。
按 handoffs/gpt/HANDOFF.md 工作包执行，D173 记录缺证据时的适配权限。

以下为历史基线，保留用于追溯：
- **main = eb48b8f**（`feat: wire disassembly menu to machine container and ledger (D130) (#163)`）：
  其下 #162 docs `91cdaf5`、#161 D129 `a3b9a35`、#160 docs `7d286e4`、#159 D128 `0eac04c`、#158 docs `d27d925`、#157 D127 `6957e7f`、#156 docs `7e5faab`、#155 D126 `aeade21`、#154 docs `a862b27`、#153 D125 `9be40f3`、#152 docs `cd3d3d9`、#151 D124 `ecf119e`、#149 docs `874c226`、#148 D123 `77e3141`、#147 docs `c385fa4`、#146 D122 `bc58b50`、#145 docs `7e231c3`、#144 D121 `a6e6f27`、#143 docs `fce3bc5`、#142 D120 `a2cd281`、#141 docs `5cb04f3`、#140 D119 `e60eebd`、#139 docs `038739e`、#138 D118 `e3947bd`、#137 docs `ebfb33d`、#136 D117 `e7336c6`、#133 docs `2a1e403`、#132 D116 `6a21c9f`、#131 docs `bfbe95d`、#130 D115 `c9bd80d`、#129 docs `f63fc8e`、#128 D114 `bcf5268`、#127 docs `cdf90bf`、#126 D113 `ca0bfc0`、#125 docs `ed0d9b1`、#124 D112 `76db180`、#122 docs `54ce14f`、#121 D111 `b080edb`、#117 docs `2a1069d`、#116 D110 `99f6c7a`、#115 docs `eb7e61e`、#114 D109 `267ea77`、#113 docs `42bf1fb`、#112 D108 `ffd570c`、#111 docs `f7d1198`、#110 D107 `fe0cda1`、#109 docs `b5efad7`、#108 D106 `e0b1e23`、#107 docs `91eb645`、#106 D105 `cbad77f`、#105 docs `af893b6`、#104 D104 `d49d7ef`、#103 docs `437883c`、#102 D103 `b774fb1`、#100 test 记录 `554887b`、#98 docs `d7c4285`、#99 弱视觉夹具隔离 `51ef49d`、#97 S6-3 产品代码 `d5ee5b2`、
  #96 test 记录 `f0d50e8`、#95 docs `ceb8496`、#94 D101 修订四 `9b5c9df`、
  #93 D101 修订三 `cb53346`、#91 记录 `857f050`、**#90 S6-2**（`b9e87a3`，D101 修订一/二）、
  #89 HUD 视觉文档（`2a92b22`）、#87 S6-1（`e4088a4`，D100）、#85 开火键（`be0b4f0`）、
  #81 2b（`efe8bee`，D99）、#78 S5-3（`a746c40`，D97）、#79 2a（`49ef4b7`，D98）已合入。
  **main 计数 = 437 单测 / 48 类、`All 314 required tests passed`。**
- **D103 / PR #102（已合入 `b774fb1`）**：服务端配置按模块迁移 combat 模块（`downed`/`session`），分支
  `feat/20261216-combat-config` / `.wt/combat-config`，产品/决策提交 `c93be55`（base `554887b`）；
  5 个键 `combat.downed.{timeoutTicks=200/1–1200, reviveHealthFraction=0.20/0–1, allyRadius=8.0/0–64}`、
  `combat.session.{reentryCooldownTicks=600/0–2400, exitRegenWindowTicks=200/0–1200}`；默认值引用
  现有 public 常量；`Downed`/`CombatSession` 读 `ServerConfig.current().combat()`；缺省/错类型/
  越界按 D101 口径；默认行为不变；其余 combat 模块未迁；**402 单测 / 47 类、282 GameTest**；
  3 条反向验证；实机/专服/多人/配置热改/外部路径 NOT RUN。
- **D102 / PR #97（已合入 `d5ee5b2`）**：S6-3 受击反击优先于搜索/返回（Blacklist 式 LKP），分支
  `feat/20261216-retaliation-priority` / `.wt/retaliation`，产品/决策提交 `cc84ee5`；
  `ServerLivingEntityEvents.AFTER_DAMAGE`（`damageTaken > 0`、有效活体攻击者）→ 任意状态立即
  `COMBAT`（target=攻击者、LKP=攻击者位置、丢视线计时清零、清调查点/phase/视觉进度/重复线索、
  保留 `lastConsumedSequence` 与已有 anchor）；`blocksTargetAcquisition` 非受击仍拒绝、命中路径
  先设 `COMBAT` 放行；D101 的 COMBAT 声音规则保持；不新增配置键/不改客户端/网络/渲染/依赖/
  版本/Mixin；**398 单测 / 47 类、`All 278 required tests passed`**；2 条反向验证（10 / 19 条
  精确失败）；实机/专服/多人/寻路/5 身体攻击/配置读写 NOT RUN。
- **D101 修订四（#94 已合入）**：`SUSPICIOUS`/`SEARCHING`/`RETURN` 期间
  `setTarget` 拒绝非视觉目标（`Necromorphs.blocksTargetAcquisition` + 5 身体覆盖 `setTarget`，
  无 Mixin/反射），封住末影人 `EndermanLookForPlayerGoal` 26.2 无 timestamp 重取与 5 身体
  `SEARCHING` 受击假状态；`CALM` 对视/反击保留；**`SEARCHING` 受击口径=抑制不切 COMBAT 已被
  D102 取代**（其余口径保持）；**396 单测 / 47 类、`All 272 required tests passed`**；
  实机/专服/多人/寻路/5 身体 NOT RUN。
- 操作备注：上一任务开 PR 时曾误用旧 payload 创建重复 Draft #92（旧分支，等同已合入 #90），
  已关闭并留评论 7741870726；#93/#94/#95/#96 已合入，本轮 PR 是 **#97**（Draft，head `cc84ee5`）。
  开 PR 前用 `[IO.File]::ReadAllText(...,UTF8)` 写入新的 payload 文件，避免复用 scratchpad 里的旧文件。
- 上一轮基线（历史）：main `e237281`（#74 D95 记录）、产品代码 `5ab0d74`（#73 S5 目标侧修正）、
  `1ca95b1`（#69 S5-1 噪音模型，D94）；更早 #71 `8fae734`、#70 `661c160`、#67 `f4e9636`（D91）、
  #65 `3108e57`（D93）、#64 `087e4a0`（D92 修订一）、#61 `edd6cac`（D92）、#57 `563f3f8`（D90）、
  #56 `b3c53dc`（D89）；当时 319 单测 / 38 类、`All 229 required tests passed`。
- **#78（S5-3 + D97）：已合入 main `a746c40`**（产品 head `fb88c27`，base `49ef4b7`）。
  只读 S2C 快照 `g2xmc:noise_hud_v1`：`NoiseBus` 32 条窗口的**最新 8 条**
  （kind / 位置 / 半径 / 来源 / 维度 / `sequence` / `gameTime`，oldest first，旧端截断），
  **只注册 `clientboundPlay`、全仓库无接收器**（只读是结构事实），**不新增 C2S 入口、
  不新增 `RequestBudget` 通道**；门控 = `-Dg2xmc.noiseHud=true` **且** `commands/gamemaster`
  （fail-closed，普通玩家永远不收）+ `canSend` 第三层；频率 = 每连接 **≤1 包/20 tick 且仅当
  窗口变化**；断线/换维度/门控关闭 `forget`，`ServerState.reset` → `clearAll()`。
  **353 单测 / 42 类、`All 240 required tests passed`**；六条反向验证。**不做客户端 UI/渲染**
  （云端组消费该契约）；真实客户端/HUD 画面/多人/原版客户端 **NOT RUN**。
- **#79（S4-4b-2a + D98）：已合入 main `49ef4b7`**：J 背包手配件屏幕 + 可选
  `attachment_access_v1`；仅 INVENTORY，复用 D93 意图；330 单测 / 233 GameTest；
  实机/画面/多人 NOT RUN。**#81（S4-4b-2b + D99）：已合入 main `efe8bee`**：
  开发测试补给 `attachment_sample_v1`（单字节槽码，服务端选物品/数量/目标格），
  复用 D98 门控 + D93 预算；仅开发测试，不是正式获取/经济；355 单测 / 242 GameTest；
  实机/专服/多人 NOT RUN。
- **#76（S5-2 + D96）：已合入 main `05df83c`**（product head `80f0675`）：Creeper 引信爆炸接噪音
  （`CreeperMixin` @ `Creeper#explodeCreeper` HEAD，common 配置，只对 `NecromorphCreeper` +
  `ServerLevel` 生效）、`NoiseBus` 有界 32 条 FIFO 历史 + `/g2 noise history`、
  换弹**保持不受消音器**（D96 决策 6）。**#73（D95）已在 main `5ab0d74`**：S5 的 AI 目标响应
  现在真的会发生（`instanceof NecromorphMob` + `Necromorphs::canAttack`）。
- #48 `74b23e1` 仍是 test-only（161 GameTest，CI 5/5）。
- S4 的 **2a 屏幕（#79/D98）与 2b 开发期补给（#81/D99）已合入**，但都只在显式
  `-Dg2xmc.attachments=true` + GAMEMASTER 下可用；正式配方/掉落/商店仍未做。
  S5 的**服务端**已全部收口，只剩云端组的 **HUD 画面**（消费 D97 契约）与**玩法平衡**（等 S6）。
- D91=#67、D92=S4-4a、D93=S4-4b-1、D94=#69（S5-1）、D95=#73（S5 目标侧）、D96=#76（S5-2）、
  D97=#78（S5-3）、D98=#79（S4-4b-2a）、D99=#81（S4-4b-2b）、D100=#87（S6-1）、
  **D101=#90（S6-2 听觉优先状态机与服务端配置；修订三见 #93/`cb53346`，修订四见 #94）**、
  **D102=#97（S6-3 受击反击优先于搜索/返回 + LKP；取代 D101 修订四第 4 条受击抑制）**、
  **D103=#102（服务端配置 combat 模块 downed/session，默认行为不变）**
  均已占用，**D104=#104（combat.roll 配置，已合入）**、**D105=#106（combat.aim/swap 配置，已合入）**、**D106=#108（combat.eating/backpack 配置，已合入）**、**D107=#110（combat.resources 配置，已合入）**、**D108=#112（combat.damage 配置，已合入）**、**D109=#114（combat.melee/recoil 配置，已合入）**、**D110=#116（combat.dangerZone 配置，已合入）**、**D111=#121（downed/session 剩余配置，已合入）**、**D112=#124（噪音调试 HUD 客户端只读列表，已合入）**、**D113=#126（拆解机首片测试链路，已合入）**、**D114=#128（野战外套+品质首片，已合入）**、**D115=#130（单个 VIT 词条首片，已合入）**、**D116=#132（拆解机余额溢出整笔拒绝，已合入）**、**D117=#136（hearing GameTest 夹具稳定化，已合入）**、**D118=#138（P4 套装 2/3 件累计效果首片，已合入）**、**D119=#140（P4 固定种子掉落表首片，已合入）**、**D120=#142（S4 配件逐枪白名单首片，已合入）**、**D121=#144（战斗手动拾取首片，已合入）**、**D122=#146（P5 拆解持久化两阶段首片，已合入）**、**D123=#148（P5 拆解机方块菜单首片，已合入）**、**D124=#151（战斗背包附近物列表与拾取界面，已合入）**、**D125=#153（套装 4 件档与闪避通道，已合入）**、**D126=#155（保底计数持久化首片，已合入）**、**D127=#157（战斗背包窄屏折叠附近列表与只关包验证，已合入）**、**D128=#159（拆解机方块门禁与多玩家隔离回归，已合入）**、**D129=#161（拆解机内置容器与正式回收量首片，已合入）**、**D130=#163（拆解机菜单接内置容器与机器账本首片，已合入）**、**D131=#165（拆解机界面语义与机器账本边界回归，已合入 `5714307`）**、**D132=#167（保底计数与固定种子掉落表串联首片，已合入 `25e7915`）**、**D133=#169（尸变体击杀掉落接入保底计数首片，已合入 `4012897`，由 D134 撤销生产接线）**、**D134=#171（按原作裁决撤销自创击杀掉落保底计数接线，已合入 `61f409c`）**、**D135=#173（战斗背包窄屏复用拾取结果提示，已合入 `bc96428`）**、**D136=#175（正式回收原始数据表首片，已合入 `4da8ab8`）**、**D137=#177（正式回收表加载器与生成脚本校验补片，已合入 `a8d2f5b`）**、**D138=#179（正式品质掉落权重表与固定种子抽取原型，已合入 `c7c5ae1`）**、**D139=#181（拆解机漏斗送入菜单链与机器移除恢复回归，已合入 `0b68ef5`）**、**D140=#183（品质颜色显示与四件测试补给品质，已合入 `2df01b7`）**、**D141=#185（固定种子掉落表写入品质组件原型，已合入 `02250f9`）**、**D142=#187（品质相关审核 P3 收尾，已合入 `5287d14`）**、**D143=#189（测试补给加入拆解机回收夹具，已合入 `0704227`）**、**D144=#191（正式回收映射源值回归与原始品质枚举保留，已合入 `c1f0bb1`）**、**D145=#193（S08 食物保底计数状态机与持久化原型，已合入 `7f3274a`）**、**D146=#195（S08 原始食物候选清单正式资源与严格加载，已合入 `ed718cc`）**、**D147=#197（S08 掉落资格与固定种子选择原型，已合入 `e47fe98`）**、**D148=#199（窄屏背包进食进度条避让与布局几何回归，已合入 `0eb136a`）**、**D149=#201（S08 天赋等级服务与资格组合，已合入 `8f0937f`）**、**D150=#203（正式装备价格基数与回收候选中点，已合入 `819579a`）**、**D151=#205（S08 食物候选表补齐原始稀有度与价格字段，已合入 `cb99669`）**、**D152=#207（S08 元数据审核 P3 收尾，已合入 `f0eb770`）**、**D153=#209（S08 死亡顺序预览与阈值击不掉落回归，已合入 `324cb51`）**、**D154=#211（布局 pitch23 与数值契约测试硬化，已合入 `64a064d`）**、**D155=#213（S08 六角色槽位形状原型与静态存档歧义记录，已合入 `834e473`）**、**D156=#215（S08 原作存档夹具扫描证据与普通计数读回回归，已合入 `17a4f58`）**、**D157=#217（S08 原作存档扫描工具与字段解析回归，已合入 `d164d74`）**、**D158=#219（S08 六槽原型对齐原作 GG_save_D 默认值1，已合入 `5d96d2e`）**、**D159=#221（S08 玩家附件默认状态对齐原作默认1，已合入 `8b6d54b`）**、**D160=#223（S08 默认1/就绪的服务后果回归，已合入 `51ed9d7`）**、**D161=#225（S08 食物元数据 type_text/flavour/icon 与 {X} 占位符，已合入 `235943e`）**、**D162=#227（S08 食物生命值恢复公式只读原型，已合入 `a44a489`）**、**D163=#229（S08 食物恢复应用门禁与夹取只读预览，已合入 `061d864`）**、**D164=#231（S08 食物 {X} 占位符 UI 百分比替换只读预览，已合入 `1f1e50d`）**、**D165=#233（S08 食物 UI 百分比无 FClamp 保真修正，已合入 `80f9991`）**、**D166=#235（S08 食物 UI 百分比 finite 与 null 测试硬化，已合入 `2430e1c`）**、**D167=#237（食物背包候选选择 item_use_and_destroy_food 静态原型，已合入 `3a0b4f9`）**、**D168=#239（食物使用静态顺序组合预览 FoodUsePreview，已合入 `4a15093`）**、**D169=#241（食物使用预览非本地受控门禁提前 P3 修正，已合入 `40bb725`）**、**D170=#243（食物背包移除 LOCO_remove_EQ_from_backpack 静态原型，已合入 `8521165`）**、**D171=#245（排除特殊 item_index 与原装备目录证据关联回归，已合入 `a3c9896`）**、**D172=#247（食物背包状态字段与移除键分离，按Owner要求补区分用例，已合入 `e01047d`）**；新编号从 D173 起；普通玩家入口默认关闭；T1–T8 未跑。
- **S6-2（D101 + 修订一/修订二/修订三：已随 #90 合入 main `b9e87a3`、修订三随 #93 合入 `cb53346`；
  修订四随 #94 合入 `9b5c9df`；S6-3 / D102 在 PR #97 Draft，分支
  `feat/20261216-retaliation-priority` / `.wt/retaliation`，产品提交 `cc84ee5`）**：
  `CALM/SUSPICIOUS/SEARCHING/COMBAT/RETURN` 状态机 + `HearingController` + `InvestigateNoiseGoal`；
  `NoiseBus.emit` 不再 `setTarget(nearestPlayer)`（D95 最近玩家规则被取代，`AABB.ofSize(pos,2r,r,2r)`
  盒保留），声音只调查声源；弱视觉 6 格/70° 总角/8 tick 确认 `COMBAT`，候选已扩到任意可攻击
  `LivingEntity`（村民/铁傀儡/海龟/末影螨；排除创造/旁观/倒地玩家与 `NecromorphMob`），COMBAT 目标
  按 UUID 在 `ServerLevel` 解析；只移除广域 `NearestAttackableTargetGoal`，保留 `HurtByTargetGoal` /
  `EndermanLookForPlayerGoal` 等反应目标（`NecromorphEntity` 补注册 `HurtByTargetGoal`，控制器
  CALM 下不清既有 target）；丢视线 20 tick 后去最后确认位置搜索；`config/g2xmc-server.json`
  （`-Dg2xmc.config` 覆盖，`hearing`/`noise` 模块）驱动状态机与 `WeightedNoiseModel`；`docs/PLAN.md`
  §10 同步服务端配置按模块迁移计划。
  **main 计数 = 396/47 + 272 GameTest（#94 已合入）**；
  修订四补齐：`SUSPICIOUS`/`SEARCHING`/`RETURN` 期间 `setTarget` 拒绝非视觉目标（5 身体覆盖，
  无 Mixin/反射），`CALM` 末影人对视保留；**`SEARCHING` 受击抑制口径已被 D102 取代**（受击任意
  状态 → `COMBAT` + LKP，D101 其余规则保持）；D102 分支 `398/47 + 278 GameTest`、2 条反向验证。
  实机/专服/多人/寻路/5 种身体攻击表现/平衡 NOT RUN；`HURT` 噪音发射点待 owner。
- **#69 `9a8da8a` → main `1ca95b1`：已合并**，**S5-1 + D94**——`NoiseEvent` + 可插拔 `NoiseModel` +
  `WeightedNoiseModel`（占位数值逐位不变、新 `EXPLOSION`、128 格上限）+ 枪声/换弹/爆炸接入 +
  `/g2 noise` 打印快照。换弹**不受**消音器（当时 DEFERRED）；爆炸两个发射点是唯一故意的
  AI 可观察增量；**它不改声音资源，所以「装上了但听不出差别」是预期。**
- **#73 head `3f4bd4d` → main `5ab0d74`：已合并**，**S5 目标侧 + D95**。S5-1 的重定向循环用
  `entityTags().contains("g2_infected")` 过滤，而**从未匹配任何实体**，所以那时「AI 目标响应」是零；
  D95 改成 `mob instanceof NecromorphMob` + 最近玩家 `Necromorphs::canAttack`（倒地不被选，D83），
  **方盒 40×20×40 与「离怪最近」逐位不变**（球形/离爆炸最近属新设计，见 S6）。
  **main 上爆炸噪音现在真的会改目标。**
- **#76（S5-2 + D96）：已合入 main `05df83c`**（product head `80f0675`）：`CreeperMixin` @
  `Creeper#explodeCreeper` HEAD（`javap` 核对 26.2：`private void explodeCreeper()`，全类唯一、
  调用点唯一；注册在 **common** mixin 配置，只对 `NecromorphCreeper` + `ServerLevel` 生效，
  **不用 `Level#explode`**）→ 引信爆炸一条事件；`NoiseBus` 有界 32 条 FIFO 历史 +
  `/g2 noise history`；换弹**保持不受消音器**（D96 决策 6）。326 单测 / 233 GameTest。
- #48 74b23e1 仍是 test-only（161 GameTest，CI 5/5）。
- S4 剩余 **S4-4b 的屏幕/键位与获取途径**（配方/掉落/商店）。S5 的**服务端**已全部收口
  （事件/模型/目标侧/历史/引信/读数契约），只剩云端组的 **HUD 画面**（#75，消费 D97 契约）
  与**玩法平衡**（等 S6）。
- 本机 `gh` 可能 **GraphQL 与 REST 都 TLS 握手超时**（本轮 `gh pr create`/`gh api` 均超时）：
  PR 改用 PowerShell `Invoke-RestMethod -Method Post https://api.github.com/repos/.../pulls`，
  body 先写成 UTF-8 文件再用 `[System.IO.File]::ReadAllText(..., [System.Text.Encoding]::UTF8)` +
  `ConvertTo-Json`；token 用 `git credential fill`（`protocol=https`/`host=github.com`）读取且不打印；
  `curl.exe https://api.github.com/rate_limit` 可确认 REST 连通。**不要**用 `Get-Content -Raw`
  （会按 ANSI 读中文并塞入 PSObject 属性 → 422），也不要复用旧 payload 文件。
- 本机默认 JAVA_HOME 可能是 JDK 21，跑 Gradle 前显式指向 JDK 25。
- 想在长套件里只跑一部分 GameTest：`JAVA_TOOL_OPTIONS=-Dfabric-api.gametest.filter=g2xmc:xxx_*`
  （测试 id = `g2xmc:<snake(类名_方法名)>`，支持 `*`/`?`），不必改 build.gradle。

工作方式：
1. 先核对 git status/log、gh pr view；快照与仓库不一致时以仓库为准。
2. 从 TODO.md 取最高优先级未完成项，除非用户明确指定任务。
3. 修改前读相关 26.2 源码；Fabric API 优先，Mixin 需确认精确签名并说明原因。
4. 行为变更必须有单测/GameTest；新守卫要反向验证并记录精确失败。
5. 至少跑 ./gradlew build；玩法改动再跑 ./gradlew runGameTest；失败就修，不弱化测试。
6. 完成后更新 handoffs/program/HANDOFF.md、TODO.md，必要时 PLAN.md、
   DECISIONS.md（D91=#67、D92=S4-4a、D93=S4-4b-1、D94=#69、D95=#73、D96=#76、D97=#78、
   D100=#87、D101=#90、D102=#97、**D103=#102 已占用**，新编号从 D104 起，不要占用）和 PROGRESS.md。
7. 报告精确 commit/tip、测试数、未验证项和下一项；不把 GameTest 当真实客户端 PASS。

边界：
- 不在没有 owner/维护者决定时合并 PR 或 push main；保持 Draft 直到审核处置。
- 不 force-push/amend 已发布提交；不改 MC/Fabric/Loom/Gradle/JDK 版本或加第三方库。
- 不改 handoffs/review.md、handoffs/test.md、handoffs/art.md 及其 worktree。
- 不启动用户真实 Minecraft；只用 runClient/runServer/runGameTest。
- 没有新工作就明确说“本轮无新工作”，不要为产出改无关代码。
```
