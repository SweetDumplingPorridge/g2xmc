# PROGRESS

## 2026-12-28 · 0.1.0-beta.1

- [单机新世界测试指南](README.md)涵盖首营、六人独立配装、日常委托、神印、倒地召回和区块尸潮。版本范围和历次变更见 [CHANGELOG](CHANGELOG.md)。
- 发行归属见 [D220](DECISIONS.md#d220--首次公开测试与许可升级)。自有内容采用 MITNC-1.1。下方保留各阶段当时的版本、检查计数和判断。

## 2026-12-22 · D188 本地图标与战斗规划

- 本机 1,516 个目录 ID 已逐一校验名称、模型和 PNG 原字节。客户端画面未验。[下一阶段](docs/superpowers/plans/2026-12-22-combat-and-emergency.md) 的键位、治疗格及角色改动均待实施。

## WP6 · 2026-12-22 · D187 动作天赋

- 翻滚、近战、射击、潜行、受击、穿戴、进食和回收按角色读取对应天赋。轻型护甲的利弊一起随穿戴切换。换枪或离开战斗清除瞄准移速。没有匹配动作的数值和 64 条空脚本不作效果承诺。

- 翻滚误用近战折扣、进食读错键、背包条件被绕过，各触发一项 GameTest。另复现并修复未倒地退出战斗误清外部无敌状态。灵巧、智力和装备降噪只结算一次。651 项单测（80 类）、598 项 GameTest、82 项工具测试通过。真人操作待验。

## WP7 · 2026-12-22 · 生存交互与仓库试验（#266）

- 测试夹具提供枪、铸造机和回收品。普通生存玩家走服务端右键回收、铸造、装填、潜行卸弹。修复余额装不下时吞物、潜行跳过方块、拆解机撤权后旧窗口仍可结算三处问题，均先复现再修复。
- 新仓库由管理员提供。普通玩家可放置，不能开仓。管理员存入带名物品、关窗重开、取回原件。没有普通生存获取途径。真人客户端、多人及原作 1.0.54 仍待验证。
- 清除 D134 已否决的装备保底及旧档独用的单计数迁移，保留六角色 S08 和同版本读写。相对 #265 退役 4 项专用测试，增加 1 项普通玩家铸造测试。营地隔离服用模拟玩家完成六次启动和重复登录，余额 100 → 60 → 20。完整结果见本次 PR。


## WP4d · 2026-12-22 · D186 背包扩容与第十二格护符

- 扩容装备按实际穿戴提供储物空间，缩容后保留物品。测试护符与正式护符都只在第十二格生效。
- 故意破坏战斗门禁、清空解码物品，各触发 1 项 GameTest。旧逻辑下手持护符计入套装和菜单拒绝第 12 格也各触发 1 项。
- 650 项单测（80 类）、594 项 GameTest 和 82 项 Python 回归通过。 客户端、专服、多人、重启及 1.0.54 未验证。

## WP5e · 2026-12-22 · D185 科研资料与委托结算

- 接入 53 项科研点数值、累计消费返奖和装备收益，重掷保留已领奖的委托。
- 先复现已领取委托被重掷覆盖。破坏满额判断、装备倍率、掉落概率、单件消耗、拆解收益和已领保留，触发 2 项单测、7 项 GameTest 失败。
- 650 项单测（80 类）、586 项 GameTest 和 82 项 Python 回归通过。 客户端、专服、多人、重启及 1.0.54 未验证。

## WP6a · 2026-12-21 · D184 角色技能与存档保护

- 按活动角色分配技能键，接入战斗容器限制、天赋和穿戴效果，隔离无法读取的档案。
- 两轮反向探针共捕获 5 项单测与 8 项 GameTest 失败。
- 642 项单测（77 类）、574 项 GameTest 和 82 项 Python 回归通过。 客户端、专服、多人、重启及 1.0.54 未验证。

## WP5d · 2026-12-21 · D183 六种工作站与每日委托

- 六种工作站使用管理员试验入口，菜单按会话与报价核对交易，装备、仓库和委托在服务端结算。
- 工作站反向探针捕获 21 项失败，恢复后通过。武器台只从市场交付一次，撤权后不能继续购买。
- 594 项单测（69 类）、537 项 GameTest 和 82 项 Python 回归通过。 客户端、专服、多人、重启及 1.0.54 未验证。

## WP5c · 2026-12-21 · D182 多弹种与八槽武器配件

- 弹药台新增 9 枪 × 8 弹种和四级升级，配件导入 107 行，100 行可用。
- 反向探针破坏铸造扣款、配件交易、实物组件和射速通道，共 8 项 GameTest 失败。恢复后复跑，带名字的弹匣拆还、普通玩家入门与正式掉落共存通过。
- 583 项单测（67 类）、474 项 GameTest 和 82 项 Python 回归通过。 客户端、专服、多人、重启及 1.0.54 未验证。

## WP4c · 2026-12-21 · D181 发生器与单件护甲结算

- 第 7 格发生器提供装备护盾，第 8 格单件护甲按磨损比例保存，修理只扣实际费用。
- 反向探针分别触发 5 项单测和 5 项 GameTest 失败。溺水减伤取消后血量损失由 1.98 回到 2.0，修甲少扣、损耗比例漂移也被检出。
- 564 项单测（64 类）、452 项 GameTest 和 82 项 Python 回归通过。 客户端、专服、多人、重启及 1.0.54 未验证。

## WP5b · 2026-12-21 · D180 营地标准价按世界保存

- 营地首次建账时读取 camp.standardFee，旧档和默认值均为 40 信用点，后续配置变化不改价。
- 负向测试把回执校验固定为 40 时，53 信用点的往返测试失败。低位掩码截断时，真实菜单把 98305 读成 65537，测试失败。两处恢复后复跑。
- 554 项单测（63 类）、434 项 GameTest 和 82 项 Python 回归通过。 本批为隔离 GameTest 内存档往返。真实客户端、多人、强杀或断电及原作 1.0.54 未验证。

## WP5a · 2026-12-21 · D179 营地设施结算与存档恢复

- 管理员可登记营地、在终端试购设施，登录时核对世界账本和玩家付款记录。
- tools/camp_acceptance.py 以模拟玩家连续启动六次隔离专服。首次扣费后重启补授权，再登录余额仍为 60。第二笔扣款后模拟世界回执丢失，重建后余额保持 20，末次登录清理待恢复项。跳过第一笔交易直接从恢复阶段启动时按预期失败。
- 本地通过 548 项单测（62 类）、433 项 GameTest、82 项 Python 回归。 隔离专服模拟玩家重启已验证。真实客户端、多人、强杀或断电及原作 1.0.54 未验证。

## WP4b · 2026-12-21 · D178 专用装备菜单与正式品质掉落

- 管理员可用 /g2 gear open 操作 12 格，接入逐件词条、套装、击杀与野外箱掉落。
- 同 ID 双件互换保留改名、附魔和嵌套 NBT。换成按 ID 重建会使刀的重开测试失败。另验证套装叠加、掉落等级和创造写入拦截，恢复后全绿。
- 本机通过 522 项单测（60 类）、413 项 GameTest、82 项 Python 回归。 客户端、专服、多人、重启及 1.0.54 未验证。

## WP4a · 2026-12-20 · D177 十二格装备与野外结构

- 确认原作十二格映射、75 套与 230 件归属，补齐营地、感染巢穴和无 Boss 竞技场。
- 改坏套装阈值、强化上限和换弹符号触发 7 项单测。将护盾错接到刀槽触发 3 项 GameTest。初版结构测试按行走面扫描得到 0 块，两项失败。按 26.2 GroundLevelDelta=1 改查下一层，两座结构各 40 块侧翼地板全部命中。实际生成覆盖结构注册、群系、箱子和刷怪器计时，不代表自然分布已验收。
- 本机通过 509 项单测（58 类）、382 项 GameTest 和 73 项 Python 测试。 客户端、专服、多人、重启及 1.0.54 未验证。

## WP3 · 2026-12-20 · D176 食物结算与六角色存档

- 11 种 S08 食物已接入击杀掉落、手持与战斗背包进食、恢复和提示。
- 原模拟玩家强制返回创造模式，改用明确指定旁观模式的测试玩家。去掉背包完成检查和必出掉落时两项 GameTest 失败；改错提示与冷却计算触发五项单测。恢复后补测新角色首次击杀骷髅变体、最后一刻提前结算拒绝、瞬时组件原槽消耗和风行冷却实扣 2 tick。
- 本机构建、477 项单测（55 类）、372 项 GameTest、53 项 Python 测试通过。 客户端、专服、多人、重启及 1.0.54 未验证。

## WP2 · 2026-12-20 · D175 物品注册与回收整数适配

- 注册 1516 件目录物品，515 件非零回收物品按配置写入废料数。
- 首轮同名模型检查失败，改为每项生成独立继承模型。生成器 --check 校验 1516 项。把取整改成截断触发两项价格断言，把物品 144 的组件增加 1 触发两项 GameTest，均已恢复。
- 全量构建通过，467 项单测（53 类）、352 项 GameTest、53 项 Python 测试通过。 客户端、专服、多人、重启及 1.0.54 未验证。

## WP1 · 2026-12-20 · D174 手册快捷键与交互边界

- U 打开双语只读手册（11 章，可改键）。调试噪音只显示当前维度，拆解面板隐藏时禁止发送。
- 基于 #134、#48、#135、#150、#18 重建。去掉转化类型检查、维度过滤、即时停止目标或改错窗口阈值和英文 X 说明，各自触发回归。引信初版只观察后续 tick，漏掉即时停止的错误，已补直接断言再验证。
- 合入 #251 后本机重跑构建，448 项单测（51 类）、349 项 GameTest、50 项 Python 测试通过。 客户端、专服、多人、重启及 1.0.54 未验证。

## WP0 · 2026-12-20 · D173

- 基线已按工作表的 `r:id` 找关系。本次补齐了错误关系拒绝、包内路径解析、重复名称与编号检查，保留解析预算和重复目标缓存。合法的包内父路径仍可读取。
- 程序组索引按范围或并列编号校验，#34/#37 的预留号移到说明中。移除关系类型、重复 ID 检查后，对应两项 Python 回归失败。把索引改成 D171 重复和 D999 悬空后，两项 JUnit 分别报出 171 和 999。
- 恢复后本机全量构建通过，442 项单测（49 类）、346 项 GameTest、50 项 Python 测试通过（含复审补充的关系文件缺失回归）。没有改动玩法。客户端、专服、多人、重启及 1.0.54 未验证。

## 2026-12-20 — WP0 文档真值同步与 D86–D172 交付索引（基线 `8737d23`）

| 项 | 内容 |
| --- | --- |
| 当时基线 | `main = 8737d23`（MITNC-1.0 许可 + 全仓库 GPT 交接，PR #249）；产品代码基线 `e01047d`（D172，PR #247）。历史条目（2026-12-13 及更早，D1–D85）保留在下方不改写。 |
| 测试基线（D172，2026-12-20 实测） | **437 单测 / 48 类、346 GameTest（required）、Python 38 tests**；`DecisionsIndexTest` 6/6。 |
| 当时许可 | 根 `LICENSE` 为 MITNC-1.0（source-available，含 Excluded Party）；`fabric.mod.json` 为 `LicenseRef-MITNC-1.0`；第三方声明在 `THIRD_PARTY_NOTICES.md`。 |
| 本轮文档修正（WP0 A1/A2/A9） | 只改 `README.md`、`PROGRESS.md`、根 `HANDOFF.md`；对照代码与 D86–D172 同步现状、计数、命令/键位、路线图与共享事实；不改产品代码/构建/依赖/美术/各组交接明细。 |
| 未验证总览 | 真实客户端/专服/多人/重登/重启/画面/配置热改全部 **NOT RUN / UNVERIFIED**；战斗背包、配件 C2S、噪音 HUD 与拆解机普通玩家入口保持关闭；S08 食物链 D145–D172 为未接线只读原型；D134 撤销自创击杀保底接线。 |

### D86–D172 实际交付 / 未验证索引

> 逐项对照：历史提交与详细未验证清单见 `DECISIONS.md` D86–D172；各 PR 已合入 `main`（D87 开发期合并口径）。测试计数为各条落地时记录。

| 决策 | PR | 实际交付 | 未验证 / 边界 |
| --- | --- | --- | --- |
| D86 | #47 | S3c 整栈合并顺序（#42 先、#47 后）；历史规则保留 | 文档/流程 |
| D87 | — | 开发期合并与实机验收分开：默认关闭原型可按 D87 合入 | 普通入口/发布需单独验收与 owner 决定 |
| D88 | #49 | 公开披露分档、交接文档不构成授权、不写机器专属值 | 文档/安全 |
| D89 | #56 | S4 消音器/瞄具数据组件与射击效果（消音器只缩放枪声噪音、瞄具只收瞄准散布） | 物品/获取/UI 属 D92+；实机 NOT RUN |
| D90 | #57 | 客户端数字键输入层 Mixin 守卫；服务端拒绝+纠正保留 | drain 本身无自动测试，真实客户端 NOT RUN |
| D91 | #67 | 战斗背包进食单调槽位写计数（InventoryMixin 10 注入点，pickSlot TAIL/受损分支修正） | 非全部注入点有行为级测试、int 溢出/窗口释放残余；实机/多人 NOT RUN |
| D92 | #61 | S4-4a 消音器/瞄具物品 + 服务端安装/卸下 API；修订一拒绝非默认组件配件 | 无 UI/网络/获取/普通入口；真实客户端 NOT RUN |
| D93 | #65 | S4-4b-1 配件 install/remove C2S 意图 + 服务端自解析 + ATTACHMENT 限流 + overlay 反馈 | 无 UI/获取/客户端发送；实机/多人 NOT RUN |
| D94 | #69 | S5-1 NoiseEvent/NoiseModel/WeightedNoiseModel（权重、128 上限、EXPLOSION 事件）；换弹不受消音器 | 引信当时未接（D96）、声音/画面/平衡 NOT RUN；正文 AI 目标描述由 D95 更正 |
| D95 | #73 | 噪音目标侧改 `NecromorphMob` + `Necromorphs.canAttack`；保留 2r×r×2r 盒 + 离怪最近 | 寻路/视线/多人/实机 NOT RUN；N-4 实机判据留测试组 |
| D96 | #76 | S5-2 CreeperMixin 引信爆炸噪音 + 32 条有界 FIFO 历史 + `/g2 noise history` | UI/视觉在 #75；实机/多人/单人生成加载 NOT RUN |
| D97 | #78 | S5-3 只读 `g2xmc:noise_hud_v1` S2C 快照（≤8 条、≤1 包/20tick、门控 fail-closed） | 无客户端接收器（D112 接只读 HUD）；真实客户端/多人 NOT RUN |
| D98 | #79 | S4-4b-2a 背包手配件屏幕 `J` + `attachment_access_v1` 访问协商（仅 INVENTORY） | 普通玩家仍拒；LOADOUT/获取 2b 另切；真实客户端/视觉/J 冲突 NOT RUN |
| D99 | #81 | S4-4b-2b 开发期配件补给：独立 C2S、服务端选物、共享 ATTACHMENT 预算、不顶替/满包不掉落 | 仅开发测试，不是商店/掉落；实机/专服/多人 NOT RUN |
| D100 | #87 | S6-1 HearingMemory 只读记忆 + `NoiseBus#lastHeard`（先记忆后 setTarget） | 零 AI 行为改动；S6-2 后续；实机/多人 NOT RUN |
| D101 | #90/#93/#94 | S6-2 警觉状态机 `CALM/SUSPICIOUS/SEARCHING/COMBAT/RETURN`、InvestigateNoiseGoal、服务端配置 hearing/noise、硬上限 128；修订三/四补升级声音清 target 与非视觉外部目标拒绝 | 实机/专服/多人/寻路/平衡 NOT RUN；`HURT` 噪音保持 OFF（D120） |
| D102 | #97 | S6-3 受击反击优先：有效受击立即 COMBAT、target=attacker、丢视线 20tick 去 LKP | 实机/专服/多人 NOT RUN |
| D103 | #102 | 服务端配置 `combat.downed`/`combat.session` 5 值迁移 | 其余 combat 参数后续；实机/热改 NOT RUN |
| D104 | #104 | 服务端配置 `combat.roll` 5 值迁移 | 实机/热改 NOT RUN |
| D105 | #106 | 服务端配置 `combat.aim`/`combat.swap` 迁移 | 实机/热改 NOT RUN |
| D106 | #108 | 服务端配置 `combat.eating`/`combat.backpack` 迁移 | 实机/热改 NOT RUN |
| D107 | #110 | 服务端配置 `combat.resources` 12 值迁移（未用 SPRINT_COST 未迁） | 实机/热改 NOT RUN |
| D108 | #112 | 服务端配置 `combat.damage` 5 值迁移 | 护甲规则仍在 armor.json；实机/热改 NOT RUN |
| D109 | #114 | 服务端配置 `combat.melee`/`combat.recoil` 4 值迁移 | 实机/热改 NOT RUN |
| D110 | #116 | 服务端配置 `combat.dangerZone` 3 值迁移 | 实机/热改 NOT RUN |
| D111 | #121 | `combat.downed.floorHealth/slowAmount` + `session.minHungerFraction/fullHunger` 迁移 | 配置迁移仅剩未使用 SPRINT_COST；实机/热改 NOT RUN |
| D112 | #124 | 噪音调试 HUD 客户端只读列表（NoiseHudView 200tick 过期/清空，NoiseHudOverlay） | 真实客户端/画面/双客户端/专服 NOT RUN |
| D113 | #126 | 拆解机服务端报价/原子扣物/给 scrap 测试链路（5 scrap/item 夹具） | 无方块/菜单/网络；真实方块/持久化/并发 NOT RUN |
| D114 | #128 | `g2xmc:quality` 组件 + EquipmentQuality 6 档；kit 给四锚点写 GOOD；客户端 tooltip | 不改基础属性/价格/词条/掉落；真实客户端/重登 NOT RUN |
| D115 | #130 | 单个 VIT 词条 `g2xmc:affix` 组件接入 EffectiveStats/StatRecompute；kit 外套 VIT+2 | 真实客户端/重登/多人 NOT RUN |
| D116 | #132 | 拆解机结算前余额容量检查；`BALANCE_FULL` 整笔拒绝 | 真实方块/菜单/持久化 NOT RUN |
| D117 | #136 | hearing GameTest 夹具稳定化（测试-only，清理残余生物/隔离蜘蛛随机） | 产品代码未改；转换偶发另由 #134 |
| D118 | #138 | field 套装 1 的 2/3 件累计效果首片（暴击/移速，不叠档） | 真实客户端/重登/4 件档（D125）/75 套/正式归属 NOT RUN |
| D119 | #140 | `SeededLootTable` 固定种子掉落表纯函数首片 | 无全局/持久计数/保底/掉落接线；真实掉落 NOT RUN |
| D120 | #142 | `AttachmentCompatibility` 逐枪白名单首片 + `INCOMPATIBLE_GUN` | 普通来源/客户端 NOT RUN |
| D121 | #144 | `CombatManualPickup` 服务端手动拾取/附近列表 + `ItemEntityMixin` 自动拾取门 | 无 C2S/UI/G 键；真实客户端/网络 NOT RUN |
| D122 | #146 | 玩家附件两阶段拆解账本（pending/completed、重放不双扣、登录 recover） | 无方块/菜单/网络；真实存档重启/菜单/UI NOT RUN |
| D123 | #148 | 拆解机方块/只读菜单/C2S/客户端屏幕接 D122 账本；管理员门控；5 scrap 夹具 | 真实客户端/方块交互/重启/多人 NOT RUN |
| D124 | #151 | 战斗背包附近掉落列表 + C2S `combat_backpack_pickup_v1` + PICKUP 预算 | 无新键位；真实客户端/网络/多人/UI NOT RUN |
| D125 | #153 | field 套装 4 件档 + 闪避通道（crit+6%/移速+7.5%/闪避+10%） | 其余 74 套/正式归属/比例/真实客户端 NOT RUN |
| D126 | #155 | 每玩家隔离持久化连续未中计数 `LootPity` 原型（阈值/判定留调用方） | 未接线、无默认阈值/生产掉落；真实存档重启/死亡/配置 NOT RUN；不宣称已启用保底 |
| D127 | #157 | 战斗背包窄屏折叠附近列表（<116 边距、18px 行、最多 5）+ 只关包恢复回归 | 真实客户端窄屏/缩放/点击/网络 NOT RUN |
| D128 | #159 | 拆解机方块门禁统一 `G2Permissions.admin` + 两玩家菜单/账本隔离回归 | 真实专服/客户端/权限/重启/生产定价 NOT RUN |
| D129 | #161 | 拆解机 9 格内置容器 + `RecycleAmount` + `processFirst`；漏斗可送入、拒绝外部抽取 | 正式 515 行物品映射/菜单接线（D130）/外部抽取/实机 NOT RUN |
| D130 | #163 | 拆解机容器 9→36 复用屏幕；DisassemblyMenu 接 D122 machine 账本 + EMPTY/NO_RECYCLE | 真实客户端/世界重启/515 物品定义/生产定价 NOT RUN |
| D131 | #165 | DisassemblyScreen 改为发送首个可回收请求（服务端按槽序处理）+ 分支 GameTest | 真实客户端渲染/物品定义 NOT RUN |
| D132 | #167 | `PityLoot` 串联 SeededLootTable + LootPity 原型（调用方给阈值/保底表） | 无生产阈值/掉落接线；真实存档/客户端 NOT RUN |
| D133 | #169 | NecromorphLoot 击杀写保底计数首片 | 生产写入已由 D134 撤销（历史保留） |
| D134 | #171 | 按 #118 撤销自创击杀保底接线；LootPity/PityLoot 保持未接线非正式原型 | 1.0.54/实机未核对；不得接生产；S08 是唯一确认原作必出机制 |
| D135 | #173 | 战斗背包窄屏复用 `pickup.*` 反馈文本/颜色 + INVENTORY_FULL 警告色 + 60tick 状态行 | 真实客户端画面/网络/多人 NOT RUN |
| D136 | #175 | 正式回收原始表 `recycle_table.json`（515 非零行：装备304/杂项173/强化38）+ FormalRecycleTable + 生成脚本 | 取整/整数产出/物品定义/组件写入/生产接线 NOT RUN |
| D137 | #177 | 回收表加载器/生成脚本校验补片（白名单/严格数值/计数/no NPE）+ 回归 | 资源未变；其余生产项 NOT RUN |
| D138 | #179 | 品质掉落权重表 `quality_weights.json`（table_loot_LV_random 六档）+ FormalQualityWeights 固定种子原型 | 生产品质掉落/cohort/等级门控/掉落接线/物品/client NOT RUN |
| D139 | #181 | 拆解机漏斗送入菜单链 + 机器移除恢复清理 pending 不吞掉落回归 | 测试-only 行为回归；真实客户端/重启/515 定义/定价 NOT RUN |
| D140 | #183 | EquipmentQuality 六档 RGB 颜色 + 客户端品质 tooltip；kit 四件写 GOOD | 真实客户端 tooltip / `/g2 kit` 运行 NOT RUN |
| D141 | #185 | QualityLootRoll 固定种子抽取并写入品质组件原型 | 未接生产掉落/保底/cohort/等级/物品/client NOT RUN |
| D142 | #187 | 品质相关审核 P3 收尾（严格整数类型解析、重复/空栈断言、无词条断言） | 无数据/玩法改动；生产掉落/client NOT RUN |
| D143 | #189 | kit 加入 `AMMO_RECYCLABLE`×3（RecycleAmount 5 测试值）+ `JUNK_VALUABLE`×2 零对照 | 5 仅测试值，非正式定价；真实命令/client/物品定义 NOT RUN |
| D144 | #191 | 正式回收映射保留原始 `quality_enum` + 666 装备中点回归（max dev 0.075） | 正式整数/舍入/随机范围/物品注册/生产接线 NOT RUN |
| D145 | #193 | `S08FoodTalent` 保底计数状态机 + `s08_food_talent` attachment CODEC（sentinel 1） | 状态/持久化原型：无击杀接线/食物物品/解锁来源/六角色槽/client/实存 NOT RUN |
| D146 | #195 | `s08_food_table.json`（11 个 global id，667 排除）+ FormalS08FoodTable + 生成脚本 | 随机顺序/概率/营养效果/物品定义/掉落接线 NOT RUN |
| D147 | #197 | `S08FoodDrop` 资格与固定种子选择原型（不改状态/不生成物品） | 真实击杀接线/引擎 RNG 对齐/食物物品/nutrition/client NOT RUN |
| D148 | #199 | 窄屏背包 `BackpackLayout.compactRows` 为进食进度条让 4px；BackpackLayout 移 common；几何回归 | 真实客户端两尺寸画面/像素检查 NOT RUN |
| D149 | #201 | `S08FoodService` 组合天赋等级与 D145 附件/D147 选择原型；不活动等级不推进不暴露 | 未接真实击杀/掉落；S8_on 独立语义/食物物品/营养/友方 AI/RNG/客户端 NOT RUN |
| D150 | #203 | `price_bases.json`（table_price_info 六档基数）+ FormalPriceBases + RecycleMidpoint 候选（144=340.2、2=37.8、misc771=450、395 缺） | 正式整数/舍入/随机范围/机器定价/物品定义/客户端 NOT RUN |
| D151 | #205 | S08 食物表补齐原始 `rarity_enum`/`price_money`/`price_bullet` + 严格校验 | 营养/效果/概率/物品定义/掉落 NOT RUN |
| D152 | #207 | S08 元数据审核 P3 收尾（拒 bool/非有限数值、Python 独立解码） | 无资源/玩法改动；其余 S08 生产项 NOT RUN |
| D153 | #209 | `S08FoodService.previewEnemyDeath` 死亡顺序（先判定掉落后计杀）+ 阈值击不掉落回归 | 未接线：无生成物品/真实死亡钩子/食物物品/客户端 NOT RUN |
| D154 | #211 | pitch23 宽度几何断言（345/352/353）+ S08 生成器 numeric 契约测试硬化 | 无生产/资源改动；真实客户端渲染 NOT RUN |
| D155 | #213 | `S08CharacterCounts` 六角色槽位形状原型 + 静态存档歧义记录 | 未接 Profiles；重登 cache-1 语义/切角色继承 UNVERIFIED；生产掉落未接 |
| D156 | #215 | 本地 2039 GG_save_D 夹具扫描证据（707 含 S8，仅 AYA 4/5/7/8）+ 普通计数读回回归 | 重登 sentinel/切角色继承 UNVERIFIED；无生产接线 |
| D157 | #217 | `tools/gameplay/scan_s8_saves.py` 只读 GVAS 扫描 + 合成帧 Python 回归 | 重登/切角色运行时证据 UNVERIFIED；无生产改动 |
| D158 | #219 | S08 六槽原型对齐 GG_save_D 默认值 1（`restored(1)`）+ 测试 | Profiles/S08FoodService 仍单玩家；重登/切角色/生产掉落 UNVERIFIED |
| D159 | #221 | `Profiles.S08_FOOD_TALENT` 默认/回退对齐原作默认 1（cache1/ready） | 六槽切换/重登/切角色/生产掉落 UNVERIFIED |
| D160 | #223 | 默认1/就绪服务后果回归（level3 首候选、7→9、第8杀 arm、下一杀候选）+ restored(-1)/0 断言 | 无生产掉落钩子；重登/切角色 UNVERIFIED |
| D161 | #225 | S08 食物表补齐原始 `type_text`/`flavour`/`icon` 与 `{X}` 占位符校验 | 占位符值/来源、营养/效果、icon 映射、物品定义/客户端 NOT RUN |
| D162 | #227 | `S08FoodHeal` 只读恢复公式原型（HP_max×clamp((1+skill+equip+suit)×(0.05+(S3_on?0.02:0)),0,10000)） | HP_max/增益单位/S3_on 来源/重置/UI/技能 CD/物品使用/真实治疗 NOT RUN |
| D163 | #229 | `S08FoodHeal.applyFoodHeal` 门禁与夹取只读预览（down_reset/check_gain/clamp [0,HP_max]） | 网络/OFL/flag/冷却/物品/运行时 NOT RUN |
| D164 | #231 | `S08FoodHeal.displayPercent`/`formatTypeText` 的 `{X}`→百分比只读预览（11 行均走百分比分支） | 其余 UI 分支、增益值、物品定义/注册/消耗/运行时 NOT RUN |
| D165 | #233 | `displayPercent` 去掉 FClamp 的保真修正（`amount` 保持 [0,10000] clamp） | 无玩法/widget/物品/资源/客户端改动 |
| D166 | #235 | S08 UI 百分比 null/NaN/±Inf 拒绝测试硬化 | 测试-only；无生产改动 |
| D167 | #237 | `FoodBackpackSelection` 候选选择静态原型（main/use class 1，排除 8 项特殊 state） | 背包变更/UI/消耗/物品/运行时 NOT RUN |
| D168 | #239 | `FoodUsePreview` 顺序组合只读预览（D167/D162/D163/D164） | 未接背包/物品/UI/HP/服务/资源/客户端 |
| D169 | #241 | `FoodUsePreview` 非本地受控门禁提前（不扫描，返回 consumed=false/index=-1/heal0/percent0）+ 校验 | 无玩法/背包/物品/UI/资源/客户端改动 |
| D170 | #243 | `FoodBackpackSelection.removeFirstByItemIndex`/`RemovalResult` 只读移除原型 | 实际数组变更/持久化/索引/UI/运行时 NOT RUN |
| D171 | #245 | 8 项排除特殊 item_index 与原装备目录证据关联回归；S08 id 无碰撞 | 测试-only；运行时排除/物品行为 NOT RUN |
| D172 | #247 | `FoodBackpackSelection.Candidate` 拆 `itemIndexState`/`itemIndex`（remove key）；state668 键101/202 区分用例 + `eq_0015` 负对照 | 运行时槽位/堆栈与真实消耗/丢失 NOT RUN/UNVERIFIED；接 MC 以服务端槽位/堆栈为准 |

### 未验证/边界总览（D86–D172 合并后）

- 真实客户端、专服、多人同步、重登/世界重启、画面/像素、配置热改全部 **NOT RUN / UNVERIFIED**；无头 GameTest 不代表实机 PASS，实机验收归测试组。
- 默认关闭/仅开发入口：战斗背包 C2S（`-Dg2xmc.combatBackpack=true` + GAMEMASTER）、配件意图（`-Dg2xmc.attachments=true` + GAMEMASTER）、噪音 HUD（`-Dg2xmc.noiseHud=true` + GAMEMASTER）、拆解机管理员门控；普通玩家入口均未开放。
- S08 食物链（D145–D172）与掉落保底/固定种子/品质权重均为未接线原型；D134 明确不引入原作没有的自创保底。
- 仍未完成：666 装备定义/注册、完整词条/强化/重铸、75 套正式归属、自建 6 槽、生产掉落接线、4 类结构、其余 P5 工作方块、M2 生产接线、多弹种/备弹、完整配件 8 槽与获取、剩余角色技能/被动；Boss 框架/3+2 技能重排/datapack 覆盖/客户端 GameTest/第三方库按 PLAN 未授权或暂缓。
- 已知偶发不稳定：`SliceGameTest` 转化类与部分 hearing 用例（见 `handoffs/gpt/HANDOFF.md` §8 与 #134），不要以放宽断言代替修复。

---

## 2026-12-13 — S3c 战术背包试行（D85，#38）

真实容器和 G2 战术界面已接通。仅在战斗试用会话复用原版背包键，36 格只读；使用 D84 的服务器进食进度包。仅隔离测试服 opt-in 与 GAME MASTER；玩家入口默认关闭。真实客户端验收、
同 tick 外部源槽变更约束仍待完成。见 [S3c 联调清单](docs/COMBAT-BACKPACK-S3C.md)。

## 2026-12-12 — Downed 状态一致性（D83，issue #45）

| 项 | 内容 |
| --- | --- |
| 触发 | 测试组实机：倒地仍被 necromorph 追击、倒地后饥饿/回血推进、倒地→退战 DeathScreen 与 alive 不符 |
| 修复 | necromorph 基础+四种转化变种用 `canAttack`/tick drop 过滤倒地（保留继承目标，不清 selector）；苦力怕膨胀熄灭；`FoodDataMixin` 倒地暂停食物/回血；倒地时 `setCombat(false)`/`exit(MANUAL)` 在状态修改前拒绝；超时 `Downed.kill` 先置 health 0 再 `die()` |
| 规则变更 | owner 定案 D83：倒地时禁止手动退战，状态/限制/计时保留；正常扶起、超时、断线、实际重生不受影响 |
| 验证 | 合并 #44 后 `runGameTest` **160 全过**（本 PR 新增 8，含四变种锁目标丢弃、苦力怕熄灭与完整 tick 阈值前回落）；反向 6 条精确失败后恢复 |
| 未验证 | 真实客户端复验倒地 AI/饥饿冻结/退战无死亡屏/alive 一致；程序组不声称实机 PASS |

## 2026-12-12 — S3b：背包会话与 C2S（D81，issue #38）

| 项 | 内容 |
| --- | --- |
| 触发 | issue #38 S3 规则：容器会话、C2S 限流、requestId 作用域；S3a/b 后端可独立 Draft |
| 范围 | `CombatBackpack` 显式会话（战斗态、30 s TTL、关闭即取消）；三包 `combat_backpack_open/close`、`combat_eat`；`RequestBudget.BACKPACK/EAT` 各 4/20；`requestId` 200 tick 去重；`/g2 backpack open|close` 调试 |
| 槽位 | 客户端只传 slot 0..35 与 expectedItem 提示；服务端重读权威槽并快照，移动/丢弃/同值替换/离开战斗/倒地/死亡/断线/切维度/关闭/过期取消 |
| 资格 | `canConsume` 之外对齐手持路径：冷却返回 `COOLDOWN`、正在使用其他物品返回 `HAND_BUSY`；`Downed.enter` 立即取消，不靠 tick |
| 验证 | `CombatEatCodecTest` + `CombatEatProgressCodecTest`；`build` **255 单测**、`runGameTest` **173 全过**（新增 15，含进度状态/5 tick/取消）；反向 11 条精确失败后恢复 |
| 进度包 | `combat_eat_progress_v1`（D84）：开始/每 5 已用 tick/完成/取消；可选 S2C，客户端 UI 属 S3c |
| 边界 | 客户端显式会话，不是原版 `containerMenu` 识别；真实屏幕打开/关闭未证明，S3c 绑定并实机验证；D80 的槽位版本/修改拦截缺口仍在 |
| C2S 门控 | 默认关闭：`-Dg2xmc.combatBackpack=true` + gamemaster 才能 open/eat；`/g2` 仍为 debug 联调入口；普通玩家入口待 S3c |
| 未做 | 真实菜单/屏幕、玩家入口、客户端 UI、实机；#39 已合并，S3 闸门已解除；玩家入口仍待 S3c；进度 S2C 已在 D84 |

## 2026-12-12 — S3a：战斗背包进食服务端骨架（D80，issue #38）

| 项 | 内容 |
| --- | --- |
| 触发 | #38 S3 规则；HANDOFF §9 先开 S3a Draft，S1+S2 合并后再接 S3c |
| 范围 | `CombatEating` 服务 + `/g2 eat <slot>` 调试入口 + 生命周期清理；**不含** C2S/限流/容器会话/客户端进度/S3c 玩家入口 |
| 规则 | 战斗态、非倒地、0..35 槽、`FOOD`+`CONSUMABLE`、`Consumable.canConsume`；`ItemStack.finishUsingItem` 完成并写回；开始保存引用+内容快照并每 tick 比对（含同值替换）；一次一笔；离开战斗/倒地/死亡/断线/切维度/关服取消；切维度只取消进食、不退出战斗；命令仅 debug |
| 验证 | `build` **237 单测**；`runGameTest` **136 全过**（新增 8，含切维度与同值替换）；7 条反向验证均精确失败后恢复 |
| 已知缺口 | 两次 tick 之间“改完又改回”不可见；引用+内容不能证明间隔内槽位绝对未动。S3c 前加服务端槽位版本/修改拦截并补回归 |
| 未做 | C2S + `RequestBudget` + `requestId`、容器会话/关背包识别、客户端进度/HUD、S3c 玩家入口；真传送门/实机归测试组；#39 已合并，本分支已并入新 main |

## 2026-12-12 — 死亡屏 HUD / S2 死亡门控 / HUD 布局（D82，issue #38 边缘）

| 项 | 内容 |
| --- | --- |
| 触发 | 测试组真实客户端报告：DeathScreen 仍画 G2 HUD；死亡屏期间 health 2→3、sat 5→4；时辰图被护盾轨遮住；624 右侧裁切；天赋 T 与聊天冲突 |
| 修复 | `G2Hud` 死亡/DeathScreen 早退并清武器条；`FoodDataMixin` 死亡门控并清 `FoodTimers`；护盾轨下移、时辰图 11/13→16/20 px；`wide` 阈值 900×300 + 武器条 4 px 右缘；天赋默认键 T→K |
| 实机（226d59f） | #44-1/2/3/5/7/8 PASS；#44-6 时辰图 FAIL（图标太小贴护盾轨，已放大）；#44-4/9 NOT RUN；倒地 AI/饥饿/退战是独立 downed 项 |
| 实机（7c94f5d） | #44-6 主世界 1920/1280/624 GUI2 PASS（001/002/007/008）；#44-7 三档 GUI2 PASS；#44-4 F1/第三人称隐藏 PASS；#44-9 存活回归 PASS；非主世界/GUI3/自动/退出后重开 NOT RUN |
| 验证 | `build` **248 单测**；`runGameTest` **152 全过**（新增 removed 与真实 `die()` 两条死亡门控测试）；反向去掉门控 → `a dead player must not heal from food, health was 1.5`、`death must drop the food timers` 精确失败后恢复 |
| 未验证 | 真实客户端复验死亡屏/时辰图/624/天赋键；窄屏只改布局阈值与边距，未出新截图；画面项归测试组 |

## 2026-12-12 — 路线更新：通用功能优先评估成熟 Fabric Mod（D79，issue #40，文档）

| 项 | 内容 |
| --- | --- |
| 触发 | owner issue #40：以后通用功能优先验证现成 Mod，能接就接；差异小用配置/数据包/API/薄适配；自研需接口不足且授权允许、收益明确 |
| 交付（本 PR） | 新增 `docs/通用功能接入评估-v0.1.md`（首批 5 项逐项记录）；`docs/PLAN.md` §9；`DECISIONS.md` D79；`docs/README.md` 索引；`基建Mod选型评估-v0.1.md` 增补说明 |
| 公开信息核对 | Modrinth v2 API + cfwidget（查询日期 2026-12-12）：Hardcore Revival `26.2.0.6+fabric-26.2`、Combat Roll `3.0.1+26.2-fabric`、Undead Nights `2.2.5-Fabric-mc26.2`、Contagion `2.3.0-Fabric-mc26.2`、OS Weather `1.1-mc26.2-fabric`、Explorer's Compass `26.2-2.5.1-fabric`；LootSelect 最高 1.21.11、Eat With Ease 最高 1.21.5；PickLoot `26.2-fabric-4.1.1` 已在测试组小样中核对为 **ARR**（2,109,580 B，SHA-256 `4DCC87BA…B2E38C52D`） |
| 首批结论 | 背包进食 **保留自研**；附近掉落物点选 **保留自研**（普通态原版，仅补战斗态手动拾取缺口；**PickLoot 不采用**）；倒地/扶起/翻滚 **暂缓**；夜巡/感染/雷暴 **暂缓**；指南针/手册 **暂缓**（保留内置回退） |
| PickLoot 小样 | 测试组经审核组转回：测试掉落物在普通态单人/专服均未自动拾取（`entity=1, inv=0`），`g2 combat` 开关行为相同，本版本公开资料与小样未发现可用的按战斗状态切换接口；**ARR** 不得擅自改版；用例 1 FAIL、用例 4 PASS、用例 3 按停止条件 NOT RUN；结论不采用，停止条件补“许可证/扩展点不允许” |
| 未执行 | Patchouli 非官方移植的发布包许可/装法/G2 兼容（已确认有 26.2 Fabric 发布文件）；除 PickLoot 外的候选与 G2XMC 联调；元数据为 2026-12-12 快照，接入前再锁版本/许可证 |
| 边界 | 不改 #38 已定玩法、不解除 #39 验收；文档规划与实机接入分 PR；没有复制/修改/再分发候选源码/JAR/素材 |

## 2026-12-12 — 战斗 HUD 接入美术组像素仪表（D77，PR #39）

| 项 | 内容 |
| --- | --- |
| 来源 | 美术组 PR #35 `feat/pixel-field-terminal-ui`（提交 `37cb557`..`5c21585`，CI 5/5 绿），原样 cherry-pick 到 #39 |
| 接入 | `FieldStatusInstrument` 用服务端快照填充护盾读数与体力轨；资源走独立可选包 `CombatResourcesPayload`（`combat_resources_v1`），`combat_sync` 布局不变；战斗态每 5 tick 只重发变化的值 |
| 缺省值 | 没收到资源包 → `ClientCombat` 返回 NaN → HUD 显示“—”；收到 `shield=0` → 显示真实 0；两类输入都有断言 |
| D78 单人 | `FoodDataMixin` 移入 `g2xmc.common.mixins.json`（双端加载，仍在逻辑服务端方法执行）；`MixinEnvironmentTest` 钉住双端/仅服务端的分工 |
| 兼容 | `combat_sync` 原字节布局不变；资源包同 `weapon_hud_v1` 是可选的，旧客户端忽略、新客户端在旧服务端显示“—” |
| P0-J | 回血分支也清 `G2_STARVE`（food 0 的 79 tick 不能穿过一个回血 tick）；新增 `eatingAbandonsTheStarvationPhase`，反向验证 → `health was 18.0` |
| P0-K/L | `CombatLifecycle.Reason` 新增 `REPLACED`；真实死亡清 `LEFT_AT` 与 `FoodTimers`，`alive=true` 的换实体/切维度保留窗口与计时；`G2Events.afterRespawn` 用 `alive` 区分。反向验证：删 `FoodTimers.forget` / `LEFT_AT.remove` / 忽略 `alive` 三条都精确失败 |
| 验证 | `build` **248 单测** + `runGameTest` **150 全过**；mock 连接断言资源随饱食度变化、真实 0 护盾、退战后不再发送 |
| 未验证 | 真实客户端单人/专服目视（测试组负责）；美术组离线渲染不在仓库；消耗度实机 |

## 2026-12-12 — #38 S1+S2：解冻饥饿、实时上限、回血限速（D76，PR #39）

| 项 | 内容 |
| --- | --- |
| 触发 | #38 裁定：S1+S2 同一 PR 验收；S1 单独合并会暂时放开战斗内饱和度快回 |
| S1 | 去掉食物快照与生命回滚；精力上限仅战斗内随饥饿；入战按 `饱和度÷饱食度` 初始化、护盾 0、只跳入战延迟；600 tick 重入保留精力与已获得延迟 |
| S2 | `FoodDataMixin`：战斗内跳过饱和度快回、食物回血 100 tick（20 HP）；退出后 200 tick 只禁饱和度快回；**饥饿相位独立计数（首次从原版 `tickTimer` seed，G2 内切换保留），回血独立计数并在状态切换/饥饿时清零**；窗口结束只恢复快回资格 |
| 复盘 | 首版用私有计时器重写整 tick，被 PR #39 复审 BLOCK（饥饿相位被改）；最终版在 G2 内把原版 `tickTimer` 停在 0、饥饿用独立计数并从原版值 seed，交接时只在 `food<=0` 还原饥饿相位。撤下的回归失败是夹具问题：`Reason.DISCONNECT` 退出不开窗口，且 mock 玩家前 60 tick 免伤、食物数据不会被服务器自动 tick |
| 测试 | `build` **240 单测**；`runGameTest` **145（含 `minecraft:always_pass`）全过**：战斗 100 tick、窗口 80 tick、199/200 边界（seed `LEFT_AT`，批次会重置静态表）、入战 50%/0、非战斗上限、短时重入延迟、窗口内饥饿进度不兑现为快回、入战/退战/手动退战/快速重入的连续饥饿相位、饥饿清回血进度、每次回血 6 消耗值、关闭自然回血、非战斗原版快回、`FoodTimers.clearAll` 生命周期 |
| 未完成 | 消耗度实机、S3/S4（同步包与 HUD 见上方 D77 条目） |

## 2026-12-09 — PR #32 复审第五轮：同营地占位分支（D73 修订五）

| 项 | 内容 |
| --- | --- |
| 裁定 | **BLOCK**，只有 1 条阻断；其余（单台账、贯通回归、恢复顺序、编号、#31 边界）全部认可 |
| **阻断（第三次提，真的没测）** | `firstUnfinishedFor` 的 `sameCamp` 分支**没有任何测试能让它为 true**。我先自己复现：把 `boolean sameCamp = record.campId().equals(quoted.campId())` 改成 `false`，**237 条里 0 条失败**——确实全绿。这条保护的是**付费购买的二次扣款**：付费不占世界键，同一营地第二笔只靠它挡 |
| 补的测试 | `anUnfinishedPaidIntentBlocksASecondPaidPurchaseAtTheSameCamp`：先 `seedClaim(WEAPON_VAULT)` 让两笔都是付费档，第一笔扣款后授权失败留下未完成记录，**同营地同设施不同 id** 的第二笔 → `Pending`、`key` 是 `camp:…`、未写入意图、未再扣款 |
| 反向验证 | 同上 probe（`sameCamp = false`）→ 新测试**精确失败**：`a second paid purchase must not plan while the first is unfinished ==> expected: <Pending> but was: <Settled>`。恢复后全绿 |
| NOTE-1 采纳 | `FacilityAuthorization.plan` 从 `public` 降为**包内可见**：`settle` 是唯一允许对 plan 行动的入口，公开它就能「配对错账户」绕开校验。测试同包，仍可调用 |
| NOTE-2 采纳 | `Ledger` 与 `Effects` 的 Javadoc 现在明说**必须指向同一份存储**，并说明分成两份会让 stale 检查失效 |
| NOTE-3 采纳 | `Recovery.permanent()` 的失败会**永久占键**，人工处置流程（补偿/退款/放行）已写进 #31 验收项，不只留一句「有人会看」 |
| 验收 | `build --rerun-tasks` ✅ **237/237（27 类）**；`runGameTest` ✅ **127 全过**；camp **12 + 22 = 34** |
| 教训 | **分支覆盖要靠探针证明，不能靠「看着像覆盖了」**。我前两轮都以为 free×两营地那条顺带测到了 `sameCamp`，实际它在 `facility` 比较处就走了 |

## 2026-12-09 — PR #32 复审第四轮：贯通回归 + 编号统一（D73 修订四）

| 项 | 内容 |
| --- | --- |
| 裁定 | 方向通过，**合并前补一个贯通回归** + 统一编号。两条都成立 |
| **测试的实质漏洞（真问题）** | 旧 `aStaleFreeQuoteIsRefusedOnceAnotherCampHasClaimed` 里，A 结算后**由测试手动 `ledger.claim(...)`**，而 `CountingEffects` 写的是**另一份集合**。后果：A 的授权即使没反映到受理读取的台账，测试照样过。本地报告把它说成「同一张报价贯穿」，不成立 |
| 修法 | `LedgerStore` 成为**唯一**内存台账：`Ledger` 读它，`Effects` 通过 `store::commit` 写它。测试不再手动补认领 |
| 新贯通测试 | `theSameFreeQuoteGoesPendingThenStaleThenBuysPaidOnce`：**同一张 B 报价** → A 挂起 → B `Pending` → 恢复 A（授权经同一 store 写入）→ B 同一张报价 `STALE_QUOTE`、无扣款、无第二份赠品 → B 新报价 → 付费一次、赠品仍只有 1 |
| 恢复测试顺序 | 让**失败的那笔排在前面**（`LinkedHashMap` 保序），并断言 `unfinished().get(0)` 是它——这样才真的证明「遇到失败后继续处理」 |
| **反向验证（关键）** | ① 让授权效果不写台账（模拟旧 bug）→ **4 条失败**，含 `the recovered authorization must be visible to admission`；② `recover` 遇失败 `break` → `and the pass continued past it to complete the second` 失败 |
| **编号统一** | `#34` / `#36` 既不是 issue 也不是 PR（都是我自己的复审轮次；`cf56421`、`bf6c896` 都是本 PR 的提交）。已把 D73、PROGRESS、源码与测试注释统一成 **PR #32 复审第 N 轮 / Issue #31**；未改写已发布提交标题 |
| 验收 | `build --rerun-tasks` ✅ **237/237（27 类）**；`runGameTest` ✅ **127 全过**；camp **12 + 22 = 34** |
| #31 不变 | 真实流程接入前仍要验证：领取赠品后重启去重、付款人同币种余额预留、**未知/未激活营地必须拒绝**（不能当成「空授权的合法营地」）。**另加**：`Recovery.permanent()` 报告的记录会**永久占键**，必须有明确的人工处置流程（补偿／退款／放行），不能只留「有人会看」。暂不接付费 UI |

## 2026-12-09 — PR #32 复审第三轮：受理边界读权威台账（D73 修订三）

| 项 | 内容 |
| --- | --- |
| 裁定 | **暂不合并**，1 条 P1 + 2 条测试/诊断整改。P1 成立，是我上一轮修法的漏洞 |
| **P1：占位结束后仍可能用旧台账放行** | `settle` 扫未完成记录，但 `plan` 用的是**调用方传的** `world/camp`。A 挂起时挡住 B；**A 完成后 B 的旧报价又能按旧快照被判免费** → 一份首免两份。修法：新增 `Ledger` 端口，`settle` 在受理边界**自己读权威台账**再 `plan`。旧免费报价现在会得到 `STALE_QUOTE`，必须重新报价，且只能按付费买 |
| 对应的测试 | `aStaleFreeQuoteIsRefusedOnceAnotherCampHasClaimed`：**同一张 B 的免费报价** → A 挂起时挡住 → A 完成后该报价过期、不扣款、不发第二份赠品 → 只有重新报价才能付费买一次 |
| 付款边界留给 #31 | 不同营地不代表不同账本：同一玩家的付费意图在扣款前挂起时，不能再用「已承诺的那笔余额」走另一营地的购买。这属权威付款适配器（预留余额或按 payer×currency 串行化），本 PR 不接真实存档 |
| **测试整改（真问题）** | 旧的「一阻塞一完成」测试在调 `recover` 前已把第二笔结完，还断言 `completed` 为空——**没证明两笔都未完成时会怎样**。新测试同时留两笔未完成，断言一笔进 `completed`、一笔进 `failed` |
| **诊断整改** | `Recovery` 改为 `Map<UUID, Failure(reason, permanent)>`；`Effects.Unavailable` 表示「暂时不可用」（可重试），其它异常为永久；**不再用裸 `blocked` 集合**。`recover` **从不释放**可能已扣款的意图 |
| **错配整改** | `Mismatched` 不再携带旧记录，只回 `settlementId`——注释说「不返回旧记录」，旧实现却带着，自相矛盾 |
| 反向验证 ×3 | 去掉过期判定 → `expected: <Refused> but was: <Settled>`；去掉永久/可重试分类 → `a bare exception is reported as needing a human` 失败； |
| 验收 | `build --rerun-tasks` ✅ **236/236（27 类）**；`runGameTest` ✅ **127 全过**；camp **12 + 21 = 33** |
| 仍未做 | 无方块/掉落/UI/网络/存档；`Ledger`/`Journal`/`Effects` 均无生产实现；真实重启与双人服按 #31 |

## 2026-12-09 — PR #32 复审第二轮：闸门真正参与受理（D73 修订二）

| 项 | 内容 |
| --- | --- |
| 裁定 | **暂不合并**，3 条 P1。全部成立，且第一条是我最该被批评的：**写了一个没人调用的闸门** |
| **P1-1：`recovered()` 形同虚设** | 它只 `return recoveryRan`，`settle` 从头到尾没调用过。结果「免费意图已记录、授权未落地」时，另一营地的不同请求仍会基于未认领的台账进入 → 可能两份首免。改为**真正的占位**：同 camp×facility（免费购买还包括 world×facility）有未完成意图 → 对该键返回 `Pending`；**不相干的键照常放行** |
| **P1-2：未完成态只回 `Duplicate`** | 旧查重分支既不核对原记录的付款人/意图，也不续跑。现在三分：已完成 → 原收据；未完成 → **续跑**（效果按 id 幂等）；付款人或设施不符 → `Mismatched`，绝不返回旧记录 |
| **P1-3：两个写入入口** | `apply` 已经调 `Effects.applyAuthorization` 并标完成，却又返回快照让调用方「提交」。调用方拿旧快照写回会覆盖后来的购买。`Settled` **只返回收据**，快照字段删除 |
| 另两条 | `recover` → `Recovery(completed, blocked)`，**一条失败不中断其余**；`Journal.unfinished()` 契约写明必须返回快照 |
| 反向验证 ×3 | 去掉占位 → `expected: <Pending> but was: <Settled>`；未完成 id 当重复 → resume 测试失败；去掉错配检查 → `a mismatched request must not be told its own purchase succeeded` |
| 验收 | `build --rerun-tasks` ✅ **233/233（27 类）**；`runGameTest` ✅ **127 全过**；camp **12 + 18 = 30** |
| 仍未做 | 无方块/掉落/UI/网络/存档；`Journal`/`Effects` 无生产实现；真实重启与双人服按 #31 验收 |
| 教训 | **不要写「调用方必须自己保证」的 API**——写出来的闸门没人调用，就等于没有。要么在入口强制，要么别声称 |

## 2026-12-09 — PR #32 复审整改：结算 API 形状（D73 修订）

| 项 | 内容 |
| --- | --- |
| 裁定 | `REVIEW: BLOCK`，**0 条代码质量阻断 + 3 条 API 形状必修 + 5 条 NOTE**。审查组逐行 diff 了 #27 版本，确认「规则无静默改动」；三处反向验证也逐条复现、失败信息逐字一致 |
| **必修 1：`settle` 自己生成 id** | 内部 `randomUUID()` 让「同一次操作的重试」变成两笔结算，**双击即二次扣款**。改为收调用方的 `settlementId`，重复 id 返回 `Duplicate` 且不扣款。`Settled` 同时返回 `resultingWorld`/`resultingCamp`，调用方不必再回存储重读 |
| **必修 2：余额无属主** | 裸 `long balance` 允许「报价给 Alice、余额查的是 Bob」通过，然后按 Alice 扣款——正好重开了 payer 想堵的洞。新增 `Balance(owner, amount)`，必须等于 `quoted.payer()` |
| **必修 3：`recover` 顺序未声明** | 它不重读台账；若在旧意图之后又发生新购买，重放会发**第二份世界首免 + 第二份赠品**。现在接口明确「必须在本世界接受任何新结算之前完成」，并有 `recovered(boolean)` 闸门 |
| 另修 NOTE-2（真问题） | 测试替身无条件把设施加进世界认领，与接口注释相反 → **「付费不消耗世界首免」在结算层根本没有断言**。替身改为按 `kind()` 分支，并显式断言付费后 `claimedInLedger` 为空 |
| NOTE-1（我的错） | D73 与 PROGRESS 写「13 + 8」，实际是 **12 + 9**。又是「数字和清单不同源」。现在写 12 + 13（本轮又加 4 条） |
| 反向验证 ×4 | ① 去幂等 → `expected: <1> but was: <2>`；② 去过期校验 → 3 条；③ 允许付费带赠品 → 1 条；④ **去掉重复 id 检查** → `a double click must not be two settlements`；**去掉余额属主检查** → `a quote priced for Alice must not be approved against Bob's money`；**替身改回无条件认领** → `the double starts empty...` |
| 验收 | `build --rerun-tasks` ✅ **228/228（27 类）**；`runGameTest` ✅ **127 全过**；camp 两个测试类 **12 + 13 = 25** |
| 仍不声称 | 无方块/掉落/UI/网络/存档；`Journal`/`Effects` 无生产实现；并发抢首免需集成测试；中断重载是内存模拟 |
| NOTE-5 接受 | 本分支已把 #27 的 Java 部分搬到 main 基线，合并后 #27 只剩 docs，需要 rebase 成纯文档 PR |

## 2026-12-09 — M2 授权内核落地 + 结算协议（D73）

| 项 | 内容 |
| --- | --- |
| 触发 | M0 文档已合入 main（`0c160e3`），owner 指定继续推进 M2 落地 |
| 基线 | 从 `origin/main` 新切 `auto/20261209-0445-m2-facility-kernel`，**不叠 dot 分支**（#19 当前 `CONFLICTING`） |
| 内核 | `FacilityAuthorization` 从 PR #27 搬过来，规则不变；**新增 payer**（`quote(...)` 与 `Quote`）。审查组当初的两个缺口之一「谁付钱没进模型」在此补上 |
| **结算协议（本轮的实质新增）** | `FacilitySettlement`：意图 → 两侧效果 → 完成标记，可重放。端口 `Journal` + `Effects`（三个效果各自幂等，按 `settlementId`）。`recover()` 启动时补齐未完成项。这是 D72 决策 6 的落地形式 |
| 为什么进内核而不是「以后补」 | 不把这层做出来，接线的人一定会写成「先扣再写」——玩家 attachment 与世界台账**独立落盘**，同一 tick 不等于同一次提交 |
| 两处我改掉的原设计 | ① `FeeKind` 不能由 `fee == 0` 推断（零元标准价是真实付费购买，不赠礼）；② `plan` 收到负数标准价应返回 `Refusal.INVALID_STANDARD_FEE` 而不是抛异常，与其它拒绝路径一致 |
| 测试 | #27 的 7 条 → **21 条**（`FacilityAuthorizationTest` 12 + `FacilitySettlementTest` 9）。补审查组点名的四个口子（null 入参、负数标准价、同营地连续购买、付款人）+ 结算的四种中断点 |
| **反向验证 ×3（均精确失败后恢复）** | ① 去掉 `Effects` 幂等判断 → `recovery must not debit the player again ==> expected: <1> but was: <2>`（**双重扣款**，正是协议要防的）；② 去掉过期报价校验 → 3 条失败，含 `expected: <STALE_QUOTE> but was: <Plan[fee=0, ...]>`；③ 允许付费带赠品 → `the record refuses an impossible combination` |
| 验收 | `build --rerun-tasks` ✅ **224/224（27 类）**；`runGameTest` ✅ **127 全过** |
| **没有做（不声称）** | 无方块/掉落/UI/网络/存档实现，`Journal`/`Effects` **没有任何生产实现**；并发（两人抢同一首免）纯类测不了；「中断后重载」用的是内存 Journal 模拟，不是真实重载 |
| 下一步 | 接 `SavedData` 版 `Journal` + 真实 `Effects`（扣款走 `Economy.spend`，授权进营地台账，赠品用去重标记），再接方块与 UI |

## 2026-12-09 — M0 第二轮复审整改（PR #30，2 条 P1）

| 项 | 内容 |
| --- | --- |
| 触发 | 子代理独立复审 `b3b15a0`：**暂不合并**，2 条 P1 + NoiseBus 三点 |
| **P1-1（成立，我的错）** | §3 把结算写成「先 `Economy.spend` → 再写营地 `SavedData`」，读起来像可接线方案。实际两份状态**独立落盘**（玩家 attachment vs 世界 `SavedData`），同一 tick 也不等于同一次提交：崩在扣款后、写台账前就是「扣了钱没授权」。已重写 §3c：必须先持久化**结算意图** → 改两侧 → 标记完成；两侧各自按结算 id 去重；重放幂等、不二次扣款；赠品有独立去重；验收**必须含中断后重载** |
| **P1-2（成立，我的错）** | 我把**已定规则**写成待定。`GAMEPLAY-DESIGN-v0.2.md` §2 早已写死：拆除**不恢复**首免、**任何玩家**用**自己的申购点**购买、**只有免费首购**才检查半径并赠 1 个、**付费不赠送**、首免**跨维度**共用。已改为 §3a「已定」表 + §3b「真正待定」只剩退款/易主、存储格式、`worldId` 取值 |
| 引用不落地（成立） | 我引用的 `GAMEPLAY-DESIGN-v0.2.md` / `ARCHITECTURE-MIGRATION-v0.2.md` / `FACILITY-AUTHORIZATION-SLICE.md` **都不在 main 上**（已核：`git ls-tree origin/main docs/` 无其一）。现在每处引用都带 PR #19 + commit `e3fccda` + 「尚未合并」 |
| `worldId` 说法错（成立） | 原来写「用 `SavedData` 根 key」——根键是所有存档共用的常量，拿它当 id 等于所有存档同名。已改为「必须每存档唯一且持久」 |
| 跨维度存法 | 核了 26.2 源码：`ServerLevel:271` 是 `server.overworld().getDataStorage()`，而 `ServerChunkCache:102` 每层 `new SavedDataStorage(...)` → **按维度各存一份**。所以台账取主世界那份，与「首免跨维度共用」一致 |
| 营地 id 时机 | 改为「随营地记录建立时生成」，不等玩家登记撤离点（登记是撤离资格，不是营地身份） |
| **NoiseBus 接线（成立）** | 我的测试只调 `clear()`，删掉 `ServerState.reset` 里的调用仍绿。改为 `theServerResetDropsTheNoiseRecord` **驱动 reset 本身**；反向验证：把调用改成 `int noise = 0;` → `ServerState.reset must drop the noise record, radius was 11.2` 精确失败 |
| NoiseBus 另两点 | ① 明确**只在关服清、不在断线清**（这是服务器级一条记录，不是按玩家状态）；② `clear()` 空记录返回 **0** 而不是 1，日志不虚报。新增 `clearingAnEmptyNoiseRecordReportsNothing` |
| 顺带修 | §2 里残留一行「14 张会话表」（上轮改漏），已改为 18 字段/15 类 |
| 验收 | `build --rerun-tasks` ✅ **203/203**；`runGameTest` ✅ **127 全过**（125 → 126 → 127） |
| 复核 | 29 处 file:line 重跑 0 failed；2 处 Minecraft 源码引用单独核过；D72 锚点仍匹配；全库 `14 张` 检索 0 命中 |
| 未覆盖 | 结算协议本身**未实现**（M0 只定性质）。中断后重载验收要等 M2 真正落地才能测 |

## 2026-12-09 — M0 文档审查整改（PR #30 第一轮，3 条 NOTE）

| 项 | 内容 |
| --- | --- |
| 触发 | PR #30 初审 `REVIEW: APPROVE`，0 阻断 + 3 NOTE（NOTE-1 审查组要求合并前必改） |
| 审查组独立复核 | 它自己写了脚本重算，11 处 `file.java:line` 与 18 处裸 `:N` **全部命中**；「钱不在 `Economy`」「`NoiseBus` 无清理路径」「无 camp/worldId/facility」「`reset` 清 17 项」四项结论**均判定正确** |
| **NOTE-1（我的错，必改）** | 文档/ D72 / 提交信息三处写「**14** 张会话静态表」，而文档 §1b **自己列的清单就是 17 项**。实测三种口径：**18 字段 / 15 类 / 17 次清理调用**，都不是 14。已改成 18 字段 + 15 类，并补「15 个类与各自字段名」完整清单 |
| 口径说明 | 同时写明 18 与 17 **统计的不是一回事、不能互相校验**：`MarkerRegistry` 与 `DangerZones` 按**维度**索引不在这 18 个里，`CombatResources` 的两张 UUID 表由一次 `clearAll()` 清掉 |
| 自查中又抓到自己一处 | 初稿解释里写「`CombatResources` 有三张表、含 `STUNNED`」——实际字段清点是 `POOLS` + `CARRIED` 两张，`STUNNED` **不是** `Map<UUID,…>`。提交前改掉 |
| NOTE-2a | 「`SkillExecutor` 冷却只在关服清」被列进「刻意不清」，但 `reset` 第二行就是 `clearCooldowns()`。改为：**断线保留**（否则重连刷冷却）与**关服全清**是两件事，不矛盾 |
| NOTE-2b | `PlayerProfile` 条目补边界：`Profiles.get` 走 `getAttachedOrCreate`，**attachment 未挂上时返回新实例**；结算服务必须取一次并在这份上改，不能在读余额与扣款之间重新取 |
| NOTE-3 | 按审查者建议**单独一个 `fix:` 提交**（`ea5b172`）：`NoiseBus.clear()` + `ServerState.reset` 调用 + 日志计数，修掉 D34 那条既有缺口 |
| 新增测试 | `theNoiseBusForgetsTheLastEmissionOnReset`（GameTest 125 → **126**） |
| 反向验证 | `clear()` 改空操作 → `the radius must be forgotten, was 11.2` **精确失败**；恢复后全绿。另：`D72` 锚点改错 → `D72 index anchor must target its own heading` |
| 复核 | 改完重跑引用校验：**29 处 file:line 全中（0 failed）**；D72 锚点仍匹配；计数复算仍 18/15/17 |
| 验收 | `build --rerun-tasks` ✅ **203/203**；`runGameTest` ✅ **126 全过** |
| 提交 | `ea5b172`（fix）+ `9fcb965`（docs），未 push |
| 教训 | **文档里的「数量」和「清单」必须由同一个脚本产出**。我先写标题再手打清单，两者就自相矛盾了 |

## 2026-12-08 — M0 状态归属成文（D72，仅文档）

| 项 | 内容 |
| --- | --- |
| 触发 | owner 指定「主任务」推进；云端开发组搭的 M2 设施授权框架（PR #27 `FacilityAuthorization`）需要先有 M0 状态归属才能接入 |
| 前置核实 | #27 仍是 owner **草稿**，`base` 挂在 **`CONFLICTING`** 的 PR #19 上；`main` 上**没有** `world/camp`、`GAMEPLAY-DESIGN-v0.2.md`、D70/D71。审查组 18:20 已评过：#27「可作规则内核，不能直接当实现基础」，4 个前置中「M0 未做」正是本项 |
| owner 裁定 | 本轮**只做 M0 架构文档**，不写运行时代码；将来若做 M2，内核**基于 main 重新切**，不叠在 dot 分支上 |
| 产出 | 新增 `docs/STATE-OWNERSHIP-M0.md`；`docs/README.md` 加一行索引；`DECISIONS.md` 追加 D72（编号占用已核：main 到 D68、C 支 D69、dot 支 D70/D71，故用 D72） |
| 文档内容 | 三个状态域的实测清单（持久化玩家 / 14 张会话静态表 / 世界）；**钱在哪**（`PlayerProfile.credits/tech/scrap` 三个 `long`，`Economy` 只是无状态门面）；`ServerState.reset` 清的 17 项与**刻意不清的 6 类**；M2 四个所有权问题（worldId/campId、台账存哪、拆除是否恢复首免、谁付钱） |
| 引用核对 | 文档里 **29 处 `file:line`** 全部用脚本逐条比对过（0 failed of 29），不是凭记忆写的 |
| 顺带发现 | `noise/NoiseBus` 的 `lastPosition`/`lastRadius` 两个裸静态字段**没有清理路径**，违反 D34「新增静态表两条路径都可清理」。唯一读者是 `/g2 noise` 调试命令，**不是玩家可见缺陷**，已记入文档与 D72，本轮不改 |
| 踩的坑 | `DecisionsIndexTest` 的锚点算法会把 `；` **删除**而不是替换成空格，于是 `SavedData；不复用` → `saveddata不复用`。我先按「空格」猜了两次都失败，最后写脚本复算 Java 的 `\p{L}\p{M}\p{N}` 才对齐 |
| 反向验证 | 把 D72 索引锚点改成 `#d72--wrong-anchor` → **精确失败** `D72 index anchor must target its own heading`（是锚点断言，不是计数断言）；恢复后全绿 |
| 验收 | `build --rerun-tasks` ✅ **203 单测 / 25 类 / 0 失败**；`runGameTest` ✅ **All 125 required tests passed**；与基线一致（本轮只改文档） |
| 未覆盖 | 文档里的建议（`SavedData` 选型、`worldId` 取哪个标识、退款/易主规则）都是**建议**，未经实现验证，也不构成 M2 开工承诺 |

## 2026-12-08 — PR #26 复审整改：传输验收（D68 修订五）

| 项 | 内容 |
| --- | --- |
| 触发 | 复审 `a822c81`：钩子在真实发送之前触发，删掉发推行断言仍绿；SELECT 拒绝用例对着已激活槽是 no-op |
| 钩子的错 | 上一轮的静态观察者在 `ServerPlayNetworking.send` 之前调用，只证明「构造了快照」，不证明「包发出去了」——正是审查者说的那种假绿 |
| 改法 | 删除观察者。新增 `gametest/MockConnection`，从 mock 玩家的 `EmbeddedChannel`（`makeMockServerPlayerInLevel` 本就建了真实 Connection）读 outbound 队列，取出 `ClientboundCustomPayloadPacket` 里的 `CombatSyncPayload` |
| SELECT 用例 | 改用另一个已装备的槽（slot 1），并加存活对照：活着时切过去必须成功 |
| 反向验证 | ① 把 `send()` 改成只用 `of(player)` 不发送 → **两条传输测试同时失败**；② 去掉 `canSelectSlot` 的 alive 检查 → SELECT 用例失败（修前抓不到） |
| 测试 | GameTest 116 → **117**；单测 196；Python 25 |
| 未做 | 真实 26.2 客户端烟测（选的是「捕获实际写出的包」那条路）；#24 收枪态未覆盖 |

## 2026-12-08 — PR #26 复审整改：切槽同步（D68 修订四）

| 项 | 内容 |
| --- | --- |
| 触发 | 复审 `9dbb844`：CYCLE 让服务端切槽但客户端收不到同步；CYCLE 与 SELECT 准入不一致 |
| P1 根因 | `cycle` 调底层 `WeaponSwap.select`，它只写 ACTIVE map，不发 `CombatSyncPayload`；只有 `WeaponSlots.select` 发。于是 C→F 序列断裂 |
| 准入不一致 | `cycle` 的倒地分支只判 `canFire`；死亡/旁观落进普通分支，调未经检查的底层 select，而显式 SELECT 会拒绝 |
| 改法 | `cycle` 委托 `WeaponSlots.select`：唯一「应用规则 + 发送同步」的入口。死亡/旁观直接返回 -1 |
| 同步可观察 | `CombatSyncPayload.setObserver(Consumer)`：生产为 null、行为不变；让「确实发过一次同步」可断言。mock 玩家没有连接，出站包无法从网上观察 |
| 新增测试 | CYCLE→观察到同步→逐 tick 等拔枪→FIRE→弹匣 −1；死亡 CYCLE 不变槽且不发同步；无法行动时 cycle 与 select 一致拒绝 |
| 夹具调整 | 旁观态无法在 mock 玩家上设置（`setGameMode` 走 `connection.send`），改用死亡态覆盖同一规则并在注释写明 |
| 反向验证 | `cycle` 改回底层 select → `cycle must send CombatSyncPayload; without it the client keeps the old slot` |
| 测试 | GameTest 113 → **116**；单测 196；Python 25 |
| 未宣称 | 没有实机烟测；观察者证明的是「服务器发出了同步」，不是「客户端渲染正确」。#24 收枪态按审查者要求等合并后再覆盖 |

## 2026-12-08 — PR #26 终审整改：倒地副武器「够得着」（D68 修订三）

| 项 | 内容 |
| --- | --- |
| 触发 | Astra 终审（`06f321e`）：持主武器倒地后普通输入切不到副武器；另指出指令路径绕过门 |
| 上一轮的漏 | 第五轮只恢复了「倒地可开火」，但 SELECT/CYCLE 仍被拦。玩家手里是主武器时，这两个动作是**唯一**能摸到副武器的路径——等于把还击留在够不着的槽里 |
| 改法 | 规则下沉到 `WeaponSlots.select` 与 `WeaponSwap.cycle`，两条入口调用同一方法，无从分叉。`ActionGate.canSelectSlot` 是唯一表述：倒地仅 `SIDEARM` 可达 |
| cycle | 倒地时直接跳到副武器槽（否则轮换走到主武器被拒，仍够不着）；空槽返回 -1，不赠枪 |
| 指令路径 | `/g2 combat select|cycle` 不再绕过：它们调的就是加了规则的那两个方法 |
| 新增测试 | 数据包入口切副武器并开火（弹匣 −1）、指令入口同样、倒地不能选主武器槽、无副武器时不赠枪 |
| 反向验证 | ① `canSelectSlot` 恒假 → **两条入口测试同时失败**，正好复现入口不一致；② cycle 空槽返回槽位号 → `cycling with no sidearm must not invent one, got 2` |
| 测试 | GameTest 109 → **113**；单测 196；Python 25 |
| 未做 | #24 合入后的「收枪状态」由审查者要求等合并后再覆盖，本轮不声称已覆盖 |

## 2026-12-08 — PR #26 复审整改（回归修复，D68 修订）

| 项 | 内容 |
| --- | --- |
| 触发 | PR #26 二审（`76bc24c`）：一条 P1 回归 + 一条 P2 + 一条我此前报告不实的项 |
| **P1 回归（我的错）** | 我在 `CombatNetwork.handle` 入口一刀切拒绝倒地玩家，删掉了 PLAN §8.1 明确保留的「倒地可开火副武器」还击能力，且把它当成「统一入口」的成果上报。`WeaponSlots#fire` 本来就实现了这条 |
| 改法 | `ActionGate` 拆成按动词判定：倒地可开火（副武器）/换弹，不可开镜/主武器/近战/技能/翻滚。主副区分不在此重复，仍由 `WeaponSlots#fire` 负责 |
| 新增测试 | 倒地副武器可开火（含 `canFire` 真、`canAct`/`canAim` 假）、倒地主武器不可开火（先证健康时可开火）、指令路径与数据包路径一致 |
| 反向验证 | `canFire` 改回 `canAct` → 第一条精确失败 `a downed player must be allowed to fire (the sidearm last stand)` |
| P2 工作簿输出侧 | 三处都成立：行宽按最大列索引分配（`XFD1` 一个 cell → 16384 元素列表）、行数数产出行而非遍历行、重复部件重复解析。加 `MAX_COLUMNS`/`MAX_ROW_WIDTH`/`MAX_TOTAL_CELLS`、遍历行计数、`parsed_parts` 缓存 |
| 反向验证 | 宽度检查恒假 → `a_far_right_cell_does_not_allocate_a_wide_row` 失败 |
| P2 天赋目录查询 | 我此前写「目录查询都在取令牌之后」**不实**：`TalentSpendPayload` 的 CODEC 解码时就查 `GameplayData.talent`。拆成 `hasValidFormat()`（不碰注册表，可在令牌前）与 `isKnownTalent()`（令牌后） |
| 文档 | SECURITY.md 不再说「所有改变状态的命令都要管理员」，改为区分管理与玩家功能 |
| 测试 | GameTest 106 → **109**；Python 20 → **25**；单测不变 196 |
| 未完成 | SEC-07（#16）、连接层限流需部署方记录、CodeQL 数据库实际抽取内容未核实、本 SHA 无 CI GameTest（仅本机） |

## 2026-12-08 — issue #25 主分支安全复审整改（D68）

| 项 | 内容 |
| --- | --- |
| 触发 | issue #25 复审 `main @ 83e751b`，两项 P1 + 三项 P2 + 一条建议 |
| 分支隔离 | 工作区当时在隔壁组的 `auto/...combat-inventory-takeover` 且有未提交改动；用 worktree `.wt/sec25` 从 `origin/main` 开 `security/issue25-audit`，未动他们的树 |
| P1-1 依赖完整性 | **未动**：实现在 PR #16，需来源可信的校验基线。本轮不声称完成 |
| P1-2 限流边界 | 行为未改，把「限的是业务处理、不是连接层流量」写进 `RequestBudget` 与 `G2xmc` 注释；复核四个入口的目录查询都在预算之后 |
| P2-1 CodeQL | 工作流改为 `compileJava compileClientJava`，并断言 `build/classes/java/client` 至少有 1 个类——否则静默空构建仍会绿。新增 `python-tools` CI job（此前 20 个 Python 测试无人执行） |
| P2-2 工作簿预算 | 六个上限（成员数/单部件/解压总量/表数/行数/单元格），经 `_budget()` 一处；另修中央目录谎报大小与共享字符串越界。真实工作簿重导输出不变（9 表 / 1517 行） |
| P2-3 安全说明 | SECURITY.md 两处过时已改（调试默认值、槽位数字段），并单列开发/生产差异 |
| 建议项 | 新增 `ActionGate`，技能/战斗/翻滚三个入口统一按「倒地/死亡/旁观不可行动」处理。原状是只有翻滚检查倒地标志，技能入口完全没检查 |
| 测试 | GameTest 103 → **106**；Python 10 → **20**；单测不变 196 |
| 反向验证 | ① `_budget` 改空操作 → 压缩炸弹用例失败；② 去掉技能门 → `a downed player must not be able to cast wind_dash` |
| 一次空转 | `castingWhileDownedIsRefused` 第一版去掉门后仍通过（测试技能未解锁）。补健康状态对照断言后才有效。规则记入 PROGRESS：凡「应被拒」的断言，须先证明同一动作在允许状态下能成功 |
| 未覆盖 | 旁观者分支无 GameTest——`setGameMode` 在 mock 玩家上不生效（需 `connection.send`），测试是假阳性，已删除而非留空壳 |
| 未完成 | SEC-07（PR #16）、连接层限流需部署方记录、CodeQL 抽取结果需真实运行核对、分支保护/secret scanning/生产 RCON 由维护者核对 |
## 2026-12-07 — issue #22 D：战斗态接管物品栏与交互（D67）
| 项 | 内容 |
| --- | --- |
| 触发 | 人工实机验收（issue #22 D）：战斗态未接管原版物品栏。owner 定口径：**持枪时完全覆盖，收枪后可交互部分方块** |
| 口径落地 | `docs/PLAN.md` §8.1 与 §7 决策 1 补了新条目；三态 `NORMAL` / `COMBAT_DRAWN` / `COMBAT_HOLSTERED` 由 `CombatHandPolicy`（纯函数）判定 |
| 收枪状态 | 新增 `WeaponSwap.toggleHolster`（激活槽置 -1）、`CombatActionPayload.HOLSTER`、`WeaponSlots.holster`、客户端键 **X**。`CombatSyncPayload` 的 `activeSlot` 本就能表达 -1，**报文布局未变** |
| 服务端 | `CombatInteractionLock` 改用三态判定；新增 `UseItemCallback`（禁吃喝/桶）与 `AttackEntityCallback`（禁徒手打生物）。**不用 `ALLOW_DAMAGE`**：`QuickMelee` 用同一个 playerAttack 源，会误伤 H 键 |
| 客户端 | `CombatClientInteraction`：`HudElementRegistry.replaceElement(HOTBAR, ...)` 按态隐藏（**不用 removeElement**，它是单向的）、`ClientHotbarScrollEvents.ALLOW` 拦滚轮、三个手部事件同步拒绝 |
| 必须写 Mixin 的三处 | 服务端 `handleSetCarriedItem`（拒绝并回 `ClientboundSetHeldSlotPacket`）、`handlePlayerAction` 的 DROP/SWAP 分支（拒绝并回 `ClientboundSetPlayerInventoryPacket`）、客户端 `LocalPlayer#drop`（它在发包前本地扣物品）。**不拦 `Inventory#setSelectedSlot`**——服务端的纠正包也要走它 |
| 未动 | `UseEntityCallback`（`CombatDamage` 已在用，抢先 FAIL 会掐死救人） |
| 测试 | 单测 `CombatHandPolicyTest` 5 项；GameTest `sheathingRestoresDeviceInteractionButNotBreaking`（真实 `setCombat`/`holster`：持枪拒门 → 收枪放行门 → 仍拒拆 → `canFire` 为 false） |
| 反向验证 | 把 `COMBAT_DRAWN` 改回按 device 判定 → 精确失败 `a drawn weapon must refuse the lever on tick 0`；恢复后全绿 |
| 验收 | `./gradlew build --rerun-tasks` ✅ **202/202**；`./gradlew runGameTest` ✅ **All 106 required tests passed** |
| **初审整改（PR #24 BLOCK）** | ① BLOCK-ARCH-1：owner 裁定「收枪仍不能打怪」，把口径写进 PLAN §8.1 与 D67 决策 1b，并加双向测试；**不接受**「放开实体攻击」那条路。② BLOCK-TEST-1：创造/旁观豁免收进 `CombatHandPolicy.isManagedPlayer(Player)`，客户端补上（原来只有服务端有），并补 GameTest 覆盖三种模式。③ BLOCK-TEST-2：D66 → **D67**（PR #20 已占 D66）。④ 客户端补 `AttackEntityCallback`（原来只服务端有，仍会预测后回滚）。⑤ NOTE-1：核实后**不成立**——`HOLSTER` 走 `CombatActionPayload`，已在 `G2xmc.java:93-99` 过 `RequestBudget` 的 CONTROL 通道。⑥ NOTE-2：核实后**不成立**——Fabric API 全部 60 个模块都用 `compatibilityLevel: JAVA_25`。⑦ NOTE-3：B、C 确实不在本分支，但三条分支互相独立、串行合并即可；在 PR 里说明顺序 |
| **测试踩的坑（重要）** | `makeMockServerPlayerInLevel()` 建出的玩家 `gameMode()` 恒为 **CREATIVE**，而创造模式本来就是豁免的——所以之前用它的三条交互测试**其实什么都没验证到**。现在用自建 `combatTestPlayer(helper, GameType)`（既有连接、又能指定模式）重写，另有一条创造/旁观/生存三模式的 GameTest |
| **未覆盖（必须人工复验）** | ① 拆不动 / 放不下 / 无 ghost；② **收枪后真的能开门**；③ **hotbar 真的消失且退出战斗后回来**；④ hotbar 隐藏在小窗口、大 GUI 比例下与技能列表是否重叠；⑤ 新键 X 是否与玩家习惯冲突 |
| 已知边界 | 数字键切槽被服务端拒绝后由服务端回包纠正，客户端最多错一帧；未做「打开物品栏 E」的拦截（服务端 `handleContainerClick` 留后续） |
## 2026-12-07 — 安全整改第三轮：PR #13 第二轮复审

| 项 | 内容 |
| --- | --- |
| 触发 | 第二轮复审要求补两处验收、建议补一处正例 |
| **更正** | 我上一轮报告「新增 `aDisconnectDoesNotCarrySpentPools`」**是错的**：该测试不在 `95edbd4` 里。原因是我连续三个脚本改同一文件，最后那个替换区间把断线测试一并删掉了，而脚本只报告自己插入成功，我没验证目标方法事后仍存在就写了报告。本轮改为写入后立即 grep 验证 + 提交前核对 `@GameTest` 计数 |
| SEC-04 | 新增 `CombatSyncCodecTest` 5 项：**手写**旧版字节序列喂给真实 `CODEC.decode`（不经过被测编码器）、往返、计数前缀仍在写、计数不符/负数拒收。反向验证：删掉编码器的前缀写入后精确失败 |
| SEC-02 | 补三条 GameTest：断线不携带、重生不携带、**主动退出仍武装冷却**（对照组）。三条都在文件末尾追加，避免再被区间替换吞掉。mock 玩家需显式给 `int`（护盾来源）与 `ARMOR`，否则断言空转 |
| SEC-01 | 分发测试正例补 `g2 skill list` |
| 测试 | 单测 191 → **196**；GameTest 100 → **103** |
| 反向验证 | ① 删编码器长度前缀 → `expected: <4> but was: <0>`；② `exit` 改回无条件武装冷却 → 两条重连测试精确失败 |
| 稳定性 | GameTest 连续 3 次 103/103 |
| 已知 flaky | 稳定性连跑中一次 `a dead cow without attack_damage did not convert` 崩溃（既有测试，非本次改动），随后三次复用相同提交均通过；未修复，仅记录 |
| 仍未完成 | SEC-07 依赖校验/锁定；SEC-08 分支保护与 secret scanning；RCON 生产部署核对 |

## 2026-12-07 — 安全整改第二轮：PR #13 审查意见

| 项 | 内容 |
| --- | --- |
| 触发 | 审查者对 PR #13（`cf1dbcd`）提出四条：调试默认值、按子命令分权、限流误伤连射、协议兼容 |
| SEC-01 | 调试开关改 **opt-in**（未设置即关）；`build.gradle` 三个 run 任务显式传 `-Dg2xmc.debugCommands=true` 保住开发便利。权限门从 `skill` 字面量下移到 `skill unlock`，`skill list` 与施放技能恢复开放 |
| SEC-02 | `clearAll()` 补清 `CARRIED`；类注释加显式生命周期表。**修掉一个真实缺陷**：`CombatLifecycle.exit` 原先对所有原因都武装冷却，导致断线重连 30 s 内也拿不到满状态；现按 `Reason.MANUAL` 区分 |
| SEC-03 | 拆 `FIRE`(24/s) 与 `CONTROL`(8/s)。原先 combat 12/s 低于自动武器 20/s 的发送速率，会吞连射并与控制动作抢额度 |
| SEC-04 | 长度前缀**保留**（不再在同一报文 id 下改布局），解码时要求等于协议常量，否则断连 |
| 测试 | 单测 177 → **191**（`DebugFlagTest` 5、`PacketBoundsTest` 7、`RequestBudgetTest` +2）；GameTest 99 → **100**（命令分发、断线不携带、调试开关） |
| 反向验证 | ① 删 `kit` 的门 → 命令分发测试精确失败；② FIRE 调回 12 → 两条连射测试精确失败（`only 24 of 40`） |
| 测试自身的错误 | 最初断言「管理命令解析失败」——实测能解析。Brigadier 的 `requires` 在 dispatch/补全生效，不在 parse 生效；已改为断言执行期拒绝 |
| 仍未完成 | SEC-07 依赖校验/锁定；SEC-08 分支保护与 secret scanning（仓库设置）；RCON 生产部署核对 |

## 2026-12-07 — 安全整改（issue #12 / D64）

| 项 | 内容 |
| --- | --- |
| 触发 | 网络安全审查者提交 issue #12，基准 `d1c8395`，列出 SEC-01..08 共 8 条。整改报告见 `docs/REVIEW-SECURITY.md` |
| **分支隔离** | 发现会话当时停在同事的 `feat/icon-pipeline` 上（本地 `main` 也被错置到该提交）。先把改动 stash、把 `main` 指回 `origin/main`（`d1c8395`），再新建 `security/audit-2026-12-07` 恢复工作；`tools/icons/` 属于同事的美工流水线，已从本分支剔除 |
| SEC-01 | `/g2` 的 12 个分支加两档门：`admin`（`Permissions.COMMANDS_GAMEMASTER`，同 `/gamemode`）覆盖 character/skill/kit/talent；`debug` 额外受 `-Dg2xmc.debugCommands` 控制，覆盖 level/state/spawn/marker/convert/locate/noise。`info`/`combat`/`skill list`/施放自己的技能保持开放。`level add` 参数夹到 1..100，`state add` 加六维白名单与 Tab 补全 |
| SEC-02 | 退出后 30 s 内重进战斗不再补满耐力/护盾/护甲容量：`CombatSession.withinReentryCooldown` + `CombatResources.CARRIED` + `G2Armor.REFILL_LOCKED`。30 s 长于这些池的自然回复量，故该操作比直接等回复更亏 |
| SEC-03 | 新增 `net/RequestBudget`：每玩家每通道 1 s 窗口（combat 12、其余 4），拒下的请求静默丢弃；断线与关服清理 |
| SEC-04 | 新增 `net/PacketBounds`：四个 S2C 报文在分配前校验集合长度与字符串上限，越界抛 `DecoderException`；`CombatSyncPayload` 槽位数改为协议常量 |
| SEC-05 | `dev_rcon.py` 改读 `G2_RCON_PASSWORD`，未设置即退出，并拒绝非回环主机；本机 `run/server/server.properties` 的开发密码已轮换（该目录从未入库） |
| SEC-06 | wrapper 固定 `distributionSha256Sum`（官方发布值 `21bd5da2…`，与本机缓存 zip 实测哈希一致），`validateDistributionUrl` 转 true，`retries` 0→3 |
| SEC-07 | **未完成**：dependency verification/locking 需完整解析依赖树（本机网络受限）且镜像哈希需 owner 裁定，已记入报告剩余清单 |
| SEC-08 | 两个工作流所有 `uses:` 固定到完整 commit SHA；`checkout` 加 `persist-credentials: false`；新增 `.github/dependabot.yml`（排除 Fabric/MC/Loom）与 `.github/workflows/codeql.yml`；`.gitignore` 补 secrets 规则。分支保护与 secret scanning 属仓库设置，代码改不了 |
| 测试 | 单测 **170 → 177**：新增 `RequestBudgetTest` 7 项。GameTest **96 → 99**：新增 `reenteringCombatInsideTheCooldownKeepsConsumedPools`、`...KeepsTheSpentPlate`、`theAdminGateRefusesANormalPlayer` |
| 反向验证 | 把重进冷却判定短路后，`...KeepsConsumedPools` 精确失败 `re-entering refilled stamina from 20.0 to 100.0`；恢复后 99/99 |
| 验收 | `./gradlew build` ✅ 177/177；`./gradlew runGameTest` ✅ 99/99；Python ✅ 10/10；`./gradlew --version` ✅ 9.8.2 |
| 未覆盖 | ① 未在真实客户端验证权限拒绝与限流的界面表现（GameTest 只覆盖服务端判定）；② 未做高频请求压测，`RequestBudget` 阈值按报文语义估算；③ SEC-07 见上；④ 分支保护/secret scanning 需仓库管理员操作 |

## 2026-12-06 — 处理 PR #10 的经济审查：修掉材料套利与两个 P2/P3

| 项 | 内容 |
| --- | --- |
| 触发 | 维护者推了 PR #10（`docs: review ammo economy…`），对我近几轮的工作做了独立审查。报告本身经我逐条核实为真，先合并（`0a94a13`），再按 P1→P3 修复 |
| **P1（真实，经济漏洞）** | 铸造 3 材料 → 6 发，退弹却按**每发 1 材料**计价：`6 - max(1, floor(6×1%)) = 5`，每轮**净赚 2** 且可无限重复。玩家绑定货币挡不住——它只改余额不改来源 |
| P1 修法 | 换算率只写在铸造表里：`EconomyRules.Press.materialPerRound()` = `scrapCost / rounds`，`materialFor(n)` 给 n 发的材料值。退弹先按比率折算成材料再扣损耗，同一份算术服务两个方向。6 发 = 3 材料，扣损耗后 2，严格低于成本 3 |
| **P2（真实，成败判定不一致）** | 退 1 发时：手持路径已清空备弹却因「返还 0」报失败；战斗槽路径改的是副本，因提前返回**没写回**，那发还在。两入口行为相反 |
| P2 修法 | `WeaponReserve.unload` 返回 `Unloaded(roundsRemoved, material)`，把「清掉几发」与「返还多少」分开。1 发只值 0.5 材料，所以「清空但返还 0」合法；交互成功看 `changed()`。战斗槽路径即使零返还也写回机架并同步 |
| **P3（真实，临时目录泄漏）** | `decode_item_icons.py` 的 `mkdtemp` + `unpack` 在 `try` 之外，解包抛错就遗留目录，多次失败会累积 |
| P3 修法 | 改用 `tempfile.TemporaryDirectory` 并把 `unpack()` 纳入上下文；用户输出目录仍不清理（保留 #8 的行为） |
| 测试 | 单测 **169 → 170**：`EconomyRulesTest` 三项改写为材料语义 + 新增 `pressAndUnloadCannotBeArbitraged`（纯算术断言 6 发退回 2 < 成本 3）。Python **9 → 10**：新增解包失败清理的回归 |
| 测试（GameTest） | **95 → 96**：新增 `pressAndUnloadNeverCreatesMaterial`（真实铸造+退弹循环，断言余额不增）；`unloadTurnsReserveIntoMaterialAtOnePercentLess` 与 `changingAWeaponUnloadsItsReserveAutomatically` 跟进新期望（100 发 → 49 材料） |
| 反向验证 | 三轮：① 退弹改回 1 发 = 1 材料 → 单测精确失败 `expected: <0> but was: <1>`；② 解包改回 `mkdtemp` → Python 测试精确报出泄漏的目录路径；③ 恢复后 170 单测 + 96 GameTest 全过 |
| 未覆盖 | ① 审查 P2 的第三项（`import_workbook.py` 按标签顺序猜 XLSX 的 `r:id`）未改——当前工作簿能用，且 #7 已解决输入可得性；用标签顺序在标准工作簿上等价于真实 `r:id`，但对非常规工作簿会错位。**建议后续单独处理**；② 审查报告未在真实客户端目视 |
## 2026-12-06 — 对接隔壁的物品导出表（D62，部分取代 D60）

| 项 | 内容 |
| --- | --- |
| 触发 | 隔壁完成物品提取并推了 `86acfab (D61)`，导出 `export/G2物品总表.xlsx` + 1516 张参考 PNG。本轮把这份导出接进 mod 的数据层 |
| **先核对再接线** | 用物品名做键做全表比对：**666 件一一对应，0 缺 0 多**。稀有度分布比对发现 **2 行分歧**，回查原始 pak dump 的 `item_LV_28` 后判定 **dump 正确、导出表有误**，逐行记入 `catalogue.json` 的 `disputes[]` |
| 数据接入 | catalog 改由 `tools/gameplay/import_workbook.py` 从 xlsx 生成：描述 **666/666**（原作 `item_text_13` 全 null，构建表里才有）、价格改为**每件各自的真实区间**、套装归属 **230 件**、图标路径 666 条 |
| 套装效果 | 导出表的「套装效果明细」给出 **155 个档位**，每个都带**通道名 + 原始增量值 + 官方显示文本**。`Suit.SuiteTier` 因此新增 `channel`/`value`，套装效果可直接接线，不必再解析中文文案 |
| 遵守 D61 | 图标**只存路径不复制 PNG**（D61 决策 5：只作重绘参考、不得并入 `assets/g2xmc`） |
| 类型调整 | `Price`/`Range` 改 `double`（区间含 226.8 这类小数）；`CatalogueItem` 增 `icon`；`Range` 增 `midpoint()`/`contains(double)` |
| **顺带修掉的测试竞态** | 三个转换 GameTest 用 `succeedWhen` 在**第一 tick** 就抛错，而转换要到下一 tick 才发生 → CI 上已随机失败两次（`attempt: 2`）。改为「目标未达**且**尸体已消失」才判失败。连跑 3 次均 95/95 |
| 测试 | 单测 **166 → 169**（`CatalogueTest` 重写为 16 项：666/75、描述齐全、价格必在自身区间且为中点、图标路径命名物品、**品质直方图 186/64/67/107/93/149**、套装档位全带通道与值、档位递增、230 件归属可解析、采样窗口/中点/零宽、品质 1-based、三档单调）。全部用 `getAsDouble`——之前 `getAsInt` 把 227.5 截成 227 |
| 验收 | `./gradlew build` ✅ 169/169；`./gradlew runGameTest` ✅ 95/95（连跑 3 次） |
| 未覆盖 | ① 666 件仍未注册成 MC 物品（等美术）；② 套装效果的 `channel` 未映射到 `StatChannel`（47 个通道里只有一部分有对应属性通道）；③ 价格结算的取样函数已就位但尚无售卖/拆解界面调用它 |
## 2026-12-06 — 原作物品数据与图标全量导出（D61）

| 项 | 内容 |
| --- | --- |
| 触发 | owner：提取原作所有物品的文本描述、稀有度、变卖值、拆解值区间；随后追加套装及效果、套装描述，以及装备可提供的增益范围与赋予规则；再追加全部物品图标供像素画重绘参考 |
| **关键更正** | D60 判定「描述/套装/价格只能生成」是基于 `table_EQ_info`（运行时行表）。真实值在**构建表** `table_equipment_info`：`item_text_30`（类型描述）/ `item_chat_31`（专属风味）/ `item_suit_type_104`（套装归属）/ `item_price_money_rate_19` 与 `item_price_bullet_rate_21`（价格倍率）。已写入 D61 |
| 产出 | `export/G2物品总表.xlsx`（9 sheet：物品总表 / 分类统计 / 套装 / 套装效果明细 / 稀有度与基础价 / 词条随机范围 / 装备增益赋予规则 / 计算说明 / 计算明细）；`export/icons/`（1516 张 PNG + `图标索引.csv` + `icon_map.json`）；`tools/gameplay/decoded/item_tables.json` |
| 覆盖面 | 1516 行逐行对齐主表、无缺口无重复：装备 666 / 消耗品 105 / 杂物 669 / 强化部件 76。套装 75 套全部有归属（230 件），其余 436 件 `item_suit_type = -1` |
| 价格公式 | 变卖 = 基础价[品质] × `money_rate` × U[0.8,1.2]；拆解 = 基础价[品质] × `bullet_rate` × U[0.8,1.2] × 1.05。反编译自 `MP_equipment_builder_main.get_EQ_price` 与 `PE_item_random_value_*`；自动变卖 1:1 累加无折扣 |
| 词条 | 55 条 × 4 档（small/normal/big/random）= 220 条范围，逐条给原始值与显示值；赋予规则 6 档品质一行（六维条数 / 六维总点数 / 类型词条条数 / 需求等级 / 强化上限）逐列照抄 `table_equipment_random_step` |
| 套装语义 | `suit_gain_map_LV_N` 是穿满 N 件的**累计**总加成，官方 `suit_gain_info_N` 是**逐档增量**，两者都导出；220 个档位中 219 个与官方文案逐字吻合 |
| 显示换算 | 百分比 ×100；**护盾角度 ×2 成度数**；护盾回复延迟/绷带冷却/耐力回复延迟 按 1S→10%、2S→10%、0.5S→10% 折算。`plus_is_gain=false` 的词条显示层一律呈减益 |
| 图标 | 两种纹理格式（PF_DXT1 190 张 / PF_B8G8R8A8 1268 张）逐张解码。文件名编号 ≠ `item_icon` 索引值，映射靠「槽位分组 + 组内顺序」，已用像素抽验（重型战斗手铠 / 魔法使的战斗手套 / 红梦的遗传 等）。强化部件 76 行共用 16 张（4 家族 × 4 适用） |
| 脚本 | 新增 `decode_item_tables.py`（pak→JSON）、`decode_item_icons.py`（pak→PNG）、`export_item_catalogue.py`（JSON→xlsx，改样式不必再碰 pak）。三者均可在仓库内独立重跑，路径走参数或 `G2_PAK`/`G2_REPAK`/`G2_UASSETGUI` |
| 文档 | `docs/物品数据导出-使用说明-v0.1.md`（流水线 + 五条坑 + 公式 + 映射规则 + 未完成项）；README 增「原作数据导出」一节；TOOLING / docs 索引 / 美术资源清单同步 |
| 未做 | ① `catalogue.json` **本次刻意未改**（owner 口径：先记录，重算另起），其 ±20% 正态取样仍是临时占位；② 666 件物品仍未注册成 MC 物品；③ 套装效果未接属性通道；④ 每件装备允许的词条池未逐件展开 |
| 版权口径 | 图标仅作重绘参考，**不得并入 `assets/g2xmc`**（PLAN §7 决策 #8：不复用原作像素） |
| 已知瑕疵 | 「套装效果明细」有 1 行标红：32 号套装「后坐力 -4%」官方文案与数值差 1 个百分点。词条字典中「后坐力」只有一条且原值 -0.05（即 -5%），属官方笔误，非提取错误 |

## 2026-12-06 — 物品目录框架 + 精英/Boss 战利品档启用（D60）

| 项 | 内容 |
| --- | --- |
| 触发 | owner：隔壁正在提取原版物品列表，这部分要完整做进 mod；每件物品有变卖价与拆解价（均为区间），生成时在区间内按**正态分布**取值；预留像素美术、物品描述、名称、变卖价、拆解价的通道；装备有**套装**（套装本身也要有名称与描述）；精英与 Boss 的战利品档启用 |
| **先核实了什么** | 全表扫描 1516 行：`item_price_money/bullet/tech` **全为 0**、`item_text_13` **全为 null**、`item_suit_type_162` **全为 -1**。真实价格不在物品行里，而在 `table_price_info`（按品质 6 档：100/60 → 600/360）。所以「名称/槽位/品质」是解码的，「描述/价格/套装归属」必须生成——这一点写进了 `catalogue.json` 的 `source` 段 |
| 数据层 | 新增 `data/Catalogue`（666 件 + 75 套）、`data/CatalogueItem`（含 `Price`/`Range`/`Provenance`/`Slot`/`Suit`）、`data/CataloguePricing`（纯函数：区间推导 + 正态取样 + 品质 enum 0-based → 显示 1-based）。`GameplayData.catalogue()` 接入 |
| 生成器 | 新增 `tools/gameplay/gen_catalogue.py`（seed 20261206、±20% 窗口）：从 `equipment_decoded.json` + `equipment_sets.json` 产出 `catalogue.json`。**校验过产出**：666 件、75 套、**LV_1 恰好 186 件**——与 `EQUIPMENT-REPORT.md` §5 的直方图逐格吻合 |
| 套装 | 合并 `table_EQ_suit_info`（名称/描述/分层数值）与 `table_EQ_suit_info_show`（可读分层文案）：75 套各有 `name`、`flavour`、`tiers[{pieces, text}]`（2/3/4 件）。例：`suit_001` = 幻想超限书屋 / 「哪个记者不喜欢专业级别的设备呢？」/ 暴击率+6% → 移速+7.5% → 回避率+10% |
| 预留通道 | **美术**：`CatalogueItem.id` 即物品注册键，贴图走 `assets/g2xmc/textures/item/<id>.png`；**描述**：`description` 字段已入结构、生成器留空待填；**名称**：已从原作解码；**变卖价/拆解价**：`price.sell` / `price.dismantle` + 各自的 `range` |
| 正态分布 | `CataloguePricing.draw`：以区间中点为 μ、`σ = 窗口半宽 × 0.25`，超出窗口夹紧。选择正态而非均匀的理由写在类注释里——均匀会让三分之二的物品集中在两个端点，"该档定价 355"就没有意义了 |
| 精英/Boss 战利品 | 解码 `table_enemy_loot_row`（104 行，新增 `tools/gameplay/decoded/decode_enemy_loot.py`）。名称里没有精英/Boss 标记、`monster_type_26` 全空，所以**按数值分档**：48 行普通（分数概率、1–4 件）、19 行精英（0.75、1–6 件）、25 行 Boss（1.0、1–18 件）、12 行不掉落。`EconomyRules.Loot` 由单档改为三档 + `Tier` 枚举；`NecromorphLoot.tierOf` 按 `g2_boss`/`g2_elite` 标签路由；`NecromorphEntity.isBoss()` 新增（此前只有 `TAG_BOSS` 常量没有读取方法） |
| 测试 | 单测 **147 → 166**：`CatalogueTest` 13 项（666/75 数量、名称/槽位/品质齐全、价格必在自身区间内、LV_1=186、套装名/描述/分层、独立件无套装、取样必在窗口内、均值贴近档位、零宽窗口、窗口不为负、品质 1-based、三档单调、三档同物）；`EconomyRulesTest` 跟进新 Loot 结构 |
| 测试（GameTest） | **94 → 95**：新增 `lootTierFollowsTheEliteAndBossTags`（普通→SMALL、精英→ELITE、Boss→BOSS） |
| 反向验证 | 两轮，均精确失败后恢复：① 关掉 `NecromorphLoot.tierOf` 的 boss/elite 分支 → GameTest 精确失败 `an elite-tagged necromorph must use the elite tier`；② 把取样改成恒返回窗口下界 → 单测 `theDrawIsCentredOnTheTierValue` 精确失败（`mean draw 284.0 is not near the tier value 355.0`） |
| 验收 | `./gradlew build` ✅ 166/166 单测；`./gradlew runGameTest` ✅ 95/95 |
| 未覆盖 | ① 666 件物品**尚未注册成 Minecraft 物品**（本批只做数据与通道，注册涉及 666 个 id 的贴图/模型，需要美术先行）；② `description` 全部为空串（原作该列全 null，需 owner 提供文案或从别处解码）；③ 价格区间是「品质档 ±20%」，窗口宽度本身是 authored；④ 套装的**实际效果接线**未做（只存了文案，未映射到属性通道）；⑤ 装备的 `stats` 暂为空（等 P4 的属性点分配规则） |

### 待你裁定（本轮）

1. **套装效果要不要接**：现在只存了 `tiers[{pieces, text}]` 的文案（如「暴击率+6%」），没有落到属性通道。接的话需要把文案映射到 `StatChannel`，而部分文案（暴击率/回避率/移速）有通道，部分（如特效类）没有。
2. **描述文案**：原作 `item_text_13` 全 null。要我按名称+品质生成模板文案，还是你提供？
3. **价格窗口宽度**：±20% 是 authored。若希望某档更集中/更分散，改 `gen_catalogue.py --spread` 后重跑即可。

## 2026-12-06 — B6 收尾：回收品两级经济 / 卸弹 1% / 换枪自动退弹 / 战利品解码（D59）

| 项 | 内容 |
| --- | --- |
| 触发 | owner 对 B6 经济的二次裁决：① 弹药走**两级**——尸变体掉「弹药回收品」，铸造台把回收品回收成「弹药原料」点数；② 备弹默认 **9 个弹匣**；③ 「1% 损失」的落点从「换弹退余弹」改为「**卸弹**回原料」（floor + 最少 1）；④ 更换枪械时**自动退弹**；⑤ 战利品概率与科研点来自解码数据 |
| 云端 | `gh` 经 `HTTPS_PROXY=http://127.0.0.1:12000` 可用（Go 不读 WinINET 系统代理，只认环境变量；`git` 因 `sslbackend=schannel` 一直正常）。PR #1–#5 全部 `MERGED`，无开放 PR、无待回评论；`docs/b5-architecture-review`、`fix/gradlew-executable`、`fix/persist-profile-schema`、`review/b4-damage-layer`、`review/pr4-profile-schema` 五个远端分支均为已合并残留，已逐个用 `git cherry` + 逐文件 diff 确认内容在 main 后删除 |
| **编译收尾** | 上一轮改动遗留三处未完成：`SliceGameTest` 缺 `Entity` import（且第 48 行的 `EntityTypes;import ...Attributes` 被压成一行）；`EconomyRulesTest` 仍按旧的 `refund`/4 字段 `EconomyRules` 构造。补齐后 `compileJava`/`compileTestJava` 均通过 |
| 两级弹药 | 新增物品 `ammo_recyclable`（16×16 像素图，走既有 `gen_items.py` 管线）：尸变体掉它，铸造台按 `economy.recycle.scrap_per_item` 回收成废料点数。`press` 仍负责「点数 → 备弹」，`recycle` 负责「回收品 → 点数」，两者不再混用同一入口 |
| 卸弹口径 | `economy.refund` 改名 `unload`：`loss_percent: 1` + `rounding: floor` + `minimum_loss: 1`。`WeaponReserve.unloadLoss/unloadReturn` 是纯函数（带 `lossPercent`/`minimumLoss` 形参），所以「改百分比真的会动」可被单测锁定。`unload(player, gun)` 清零备弹并把余量折成废料点，二次调用是 no-op 而非二次结算 |
| 换枪自动退弹 | `WeaponSlots` 的两条换装路径（换槽、把旧枪交回背包）都先 `WeaponReserve.unload` 再落位，对应 owner 的「更换枪械时自动退弹」。铸造台 `sneak` 右键提供同样口径的手动卸弹 |
| 备弹容量 | `reserve.magazines` 4 → **9**（owner 口径）；容量按**基础弹匣**计算，所以「加大弹匣」类配件不会连带抬高备弹上限 |
| 战利品 | 新增 `loot/NecromorphLoot`，数值来自解码的 `table_enemy_loot_row`（104 行）：小怪-切割者组（1–22 行）为 7.5%–37.5%、1–3 件，取组中位 9% 与 1–3 件；精英/Boss 档（0.75–1.0、6–18 件）**未启用**并已在 `economy.json` 注明。科研点只走天赋 `battle_006`（认清现状，1/2/3 点/杀），普通击杀不给货币点数 |
| 顺手修的两个 NPE | 26.2 `Registry#getValue` 是 `@Nullable`（缺失返回 `null`，**不**回退 air），源码已核对。`NecromorphLoot.lootItem` 原写成 `item == Items.AIR ? null : item` → null 漏判；`AmmoPressBlock.isRecyclable` 原把可能为 null 的值直接喂给 `stack.is(...)`（26.2 只有 `is(Predicate<Holder<Item>>)` 重载）→ 同样会炸。两处都改成显式 null 检查 |
| 测试 | 单测 **143 → 147**：`EconomyRulesTest` 的 refund 三项改写为 unload 语义（floor + 最少 1、返回值、百分比可调），新增 `recycleAndLootAreConfiguredAndConsistent`，`aBrokenCurrencyRowCannotBeBuilt` 跟进 6 字段构造 |
| 测试（GameTest） | **88 → 94**，新增 6 项：无天赋时击杀不给点、天赋按等级给科研点（2 级 2 点、两次击杀累加）、战利品概率与件数范围、副武器备弹无限、换枪自动退弹、卸弹折算 |
| 反向验证 | 三轮，均精确失败后恢复：① `WeaponReserve.unloadLoss` 去掉 `Math.max(minimumLoss, …)` → 单测 **3 项**失败（`a single round still loses one` expected 1 was 0 等）；② `NecromorphLoot.drop` 的随机门改为 `if (false)` → **最初 94 项全过**，说明原测试只覆盖 `chance=0`（被前置守卫提前返回）与 `chance=1`，**随机分支从未被执行**；据此补了「0.5 概率掷 40 次必须既掉又不掉」的用例，再跑即精确失败 `dropped 40 on tick 0`；③ 同上补测后恢复，95 项全过 |
| 验收 | `./gradlew build --rerun-tasks` ✅ 147/147 单测；`./gradlew runGameTest` ✅ 94/94（"All 94 required tests passed"） |
| 未覆盖 | ① 客户端未目视（无显示会话）：铸造台的回收/卸弹右键手感、新物品图标在物品栏的实际观感；② HUD 仍不显示备弹数字（随 B7）；③ 回收汇率 `1 回收品 = 1 废料` 与铸造比价是 authored（原作拆解表给的是装备 15/30/45%，属另一套换算）；④ 精英/Boss 战利品档未启用；⑤ 备弹不分弹种；⑥ 无玩家击杀的尸变体不掉回收品（玩家绑定货币的口径延续） |

### 待裁定（本轮新增）

1. **精英/Boss 战利品档**：解码表里 0.75–1.0 概率、6–18 件，本轮只启用小怪档。是否按「精英 = 中档、Boss = 高档」接线，还是等 104 行到本 mod 尸变体类型的映射确定后一起做。
2. **回收比价**：`1:1` 是 authored。若希望「一梭子打空收回的成本」与铸造成本形成明确比例，需要 owner 给一个目标汇率。

### 顺带修掉：CI 上的 flaky GameTest

推送后 CI 的 GameTest 第 1 次失败、第 2 次通过（`run_attempt: 2`），报
`skeleton did not convert into a skeleton-bodied necromorph`。根因是**测试隔离**，不是玩法缺陷：

- `NecromorphConversion.tryConvert` 在 **128×64×128** 的 AABB 里统计尸变体，达到 `NEARBY_CAP = 40` 就拒绝转换；
- GameTest 的所有用例跑在**同一个 level**，而三个转换测试只清理自己 **24×16×24** 的小盒子；
- 前面的用例留下的尸变体躺在大盒子里，累积到 40 时转换被拒 → 随机失败。

修法：新增 `conversionCapArea(center)`（与该 AABB 同尺寸），三个转换测试改用它清理。
反向验证：把 `NEARBY_CAP` 临时改成 0 模拟「cap 已满」，GameTest 精确失败
`cow without attack_damage did not convert`，机制成立；恢复后 94 项全过，且本地连跑 3 次均 94/94。

## 2026-12-06 — B6 经济：货币点数化 / 每枪备弹 / 铸造台 / 退款 1% / 副武器无限 / 双持独立（D57）

| 项 | 内容 |
| --- | --- |
| 触发 | 待办第 1 项（B6 经济）：货币点数化 + 按枪备弹 + 铸造台 + 回收 1% + 副武器无限备弹 + 双持备弹独立。上一轮遗留的两项验收条件（「满背包迁移不丢账」「改价前已支付金额口径」）随本轮一起关账 |
| 云端 | `git fetch origin --prune` 无新对象；仍只有三个远端分支（`review/b4-damage-layer`、`docs/b5-architecture-review`、`fix/gradlew-executable`），`git log origin/main..origin/<b>` 各只剩分支自身那条已被 squash 的提交，整体落后 main；`gh pr list --state all` 3 条全 `MERGED`。无新 review 分支、无待处理项、无评论待回。工作区干净，`HEAD == origin/main == 61ed76e`，无他人未提交改动 |
| **问题 1（真实，货币有两份真相）** | `PlayerProfile` 早已有 `credits/tech/scrap` 计数（`copyOnDeath`），但**只有 `credits/tech` 被命令读取，`scrap` 从未被写入**；真正的流通物是三个物品（`ammo_scrap`/`junk_valuable`/`tech_data`）加一个 `ammo_light` 弹药物品。因此"点数化"没有落地：货币能被物品形式复制、满背包时铸造台把产物 `drop` 到地上、死亡掉落物品形式的余额。修法：`player/Economy` 把三种货币收成唯一的点数读写口（饱和运算、`spend` 全有或全无），物品形式只保留为**可迁移的旧载体** |
| **问题 2（真实，潜伏的点数铸造）** | 解锁与退款用了两套口径：`SkillProgression.unlock` **恒扣 1 点**，`CharacterSwitch.spentSkillPoints` 却按 `max(1, skillPointCost)` 从**当前**表价退款。只要某技能定义价 > 1，就能"1 点解锁 → 切角色退 N 点"无限铸点（当前 `skills.json` 全为 1，故为潜伏缺陷，与架构审查第 6 条的描述一致）。修法：`CharacterState.paid` 账本记录**实付**，解锁按声明价扣、退款按账本退；旧存档无账本项时回退到表价（保持历史行为） |
| **问题 3（真实，玩法缺失）** | 备弹模型不存在：`WeaponActions.topUp` 直接从背包扣 `ammo_light`，于是"按枪备弹""副武器无限""双持备弹独立""铸造台"四项都没有落点，换弹还是跨枪共享同一堆弹药。修法：见下 |
| 货币点数化 | 新增 `economy.json` + `data/EconomyRules`（三货币的旧物品汇率、铸造台价格与产量、备弹容量、退款损失比例）。**所有数值均标注 authored**（原作经济表未解码），只有 1% 退款损失来自 PLAN §8.5。`player/Economy` 提供 `get/add/spend/migrate`；`add` 饱和、`spend` 不足则不动。`Economy.init()` 在物品注册之后解析旧物品 id 并在 typo 时**启动即失败**（否则旧存档的那堆物品永远换不成点数） |
| 一次性迁移 | `Economy.migrate(player)` 扫背包（含护甲/副手）把旧物品清零并计入点数：`ammo_scrap`/`ammo_light` → 废料 1:1、`junk_valuable` → 信用点 1:25、`tech_data` → 科研点 1:10。**天然幂等**（清空后再跑找不到东西），**不需要空格**（这正是「满背包不丢账」的验收点），登录时执行并提示 |
| 每枪备弹 | 新增组件 `g2xmc:reserve`（在枪的 `ItemStack` 上，因此双持两把同型枪各自独立）+ `combat/WeaponReserve`（容量 = 弹匣 × `economy.reserve.magazines`、写入一律夹上限、`refund` 取整、`unlimited` 判定）。换弹改为**从本枪备弹取一整匣**，任何失败路径（备弹不足）都不改状态 |
| 退款 1% | PLAN §8.5「swapping weapons refunds 1% (rounded up) less」落在**换弹把余弹退回备弹**这一步：`refund(n) = n - ceil(n × 1%)`，即任何非空退款至少损失 1 发，所以"每打一发就补满"不再是免费的。口径本身有第二种读法，见待裁定 |
| 副武器无限 / 重手枪兜底 | `WeaponReserve.unlimited(def, slot)`：副武器槽恒真（PLAN §8.5），`economy.reserve.infinite_weapons` 列出的枪（`pistol_heavy`，内容清单 §1 记其默认弹种 `ultra_ammo` 无限）恒真。同一把照相机放主槽仍然消耗备弹——判据是**槽位 + 数据**，不是枪本身 |
| 铸造台 | `AmmoPressBlock` 从"消耗废料物品产出弹药物品"改为"**扣废料点数 → 喂某一把枪的备弹**"：手持枪喂该枪；空手喂战斗态当前槽（战斗态下枪根本不在手上），写回机架并同步客户端。备弹已满或点数不足 → 一分不扣 |
| 战利品 | 尸变体掉落改为**直接给击杀者记点**（1–3 废料，25% 信用点、10% 科研点，金额取自 `economy.json` 的旧物品等值）。玩家绑定货币不该以物品形式躺在地上：物品形态是同一份余额的第二份真相，而且只有下次登录才会转换。非玩家击杀不掉落（记为口径） |
| 存档 | `CharacterState` 新增 `paid`（技能 → 实付点数），`PlayerProfile.SCHEMA` 2 → 3（新增字段本身是加法，但旧构建看不见账本会把退款算错，所以版本号必须前进让旧构建知道这是外来存档；`paid` 仍在 `FIELDS` 里，双向测试守护） |
| 顺带清理 | `WeaponActions` 的 `ammoItem/countAmmo/consumeAmmo` 随物品弹药一起删除（已无调用者）；`/g2 kit` 改为发放"满弹匣 + 满备弹"的枪与废料点数，不再发弹药物品；`/g2 character info` 补印废料 |
| 测试 | 单测 **132 → 143**：新增 `EconomyRulesTest` 8 项（货币行完整、旧弹药与废料同归废料、铸造/备弹参数与容量推导、重手枪无限、1% 取整与"改百分比真的会动"、坏表不可用、货币 id 与存档字段一致）、`CharacterDataTest` +1（账本优先于表价、0/负值不算已付）、`ProfileCodecTest` +2（账本往返、旧存档无账本） |
| 测试（GameTest） | **81 → 88**，新增 8 项：铸造台扣点喂备弹（含三次成功一次拒绝）、备弹已满拒绝不扣点、换弹读本枪备弹（空备弹拒绝且弹匣不变）、余弹退款 1%（拒绝时零副作用 + 12 发刚好够）、副武器无限（同枪进主槽则有限）、双持备弹互不影响、满背包迁移不丢账且二次迁移不重复入账、切角色按账本退款（含旧存档回退表价的对照用例） |
| 反向验证 | 三轮，均精确失败后恢复：① `WeaponReserve.refund` 去掉损失 → 单测 `refundLosesOnePercentRoundedUp`（`expected: <0> but was: <1>`）+ `refundRoundingFollowsTheConfiguredPercentage` 精确失败；② 同时破坏迁移（无空格直接放弃）、账本（恒读表价）、铸造台（不扣点）→ GameTest **3 项**精确失败，失败文案分别是 `the migration should have found the legacy stacks`、`the press must charge 3 points, balance is 9`、`the refund must use the recorded price 3, got 1 (table price is 1)`；③ 退款取整改 `floor` → GameTest `reloadRefundsThePartialMagazineAtOnePercentLess` 精确失败（`reserve is 1`），证明游戏内换弹确实走同一份纯函数 |
| 验收 | `./gradlew build --rerun-tasks` ✅ 143/143 单测；`./gradlew runGameTest` ✅ 88/88（"All 88 required tests passed"） |
| 未覆盖 | ① **客户端未目视**（无显示会话）：铸造台的服务端交互按 26.2 的 `useItemOn` → `TryWithEmptyHandInteraction` → `useWithoutItem` 顺序实现（已在 `.dev-sources` 核对服务端回退），但右键手感与提示未实机验证；② HUD 不显示备弹数字（只在换弹/铸造时用 overlay 文案报一次），随 B7 的 HUD 一起做；③ 备弹容量与迁移汇率是 authored 数值（原作 `ammo_pack` 与经济表未解码）；④ 弹药分弹种（`ammo_type` 仍只用于定义登记，备弹不分弹种）；⑤ 装备/配件对备弹的加成（`+备弹量` 类天赋通道）未接线 |

### 待裁定（本轮新增）

1. **「换枪回收 1%」的落点**：本轮把它实现为"换弹时把弹匣余弹退回备弹，损失向上取整的 1%"，因为在本模型里**弹匣随枪走**——换枪不移动任何子弹，唯一会让子弹"退回"的动作就是换弹。可选：
   - A（现状，默认）：换弹退回余弹并按 1% 损失，等价于"提前补满要付 1% 手续费"；
   - B：改成"从武器槽卸下/交换武器时才结算"，即 `assignHeld` 交换时不带走余弹而是折进备弹；
   - C：只保留"向上取整"的取整规则、不实际扣弹（等价于无损）。
   已按 A 推进，改 B/C 只需改 `WeaponActions.reload` 一处的调用点。
2. **备弹容量口径**：`ammo_pack` 未解码，暂定"4 个弹匣"（`economy.reserve.magazines`）。若 owner 能取到原作 `ammo_pack` 列，改 JSON 一行即可。
3. **非玩家击杀的战利品**：货币玩家绑定后，被环境/陷阱打死的尸变体不掉点（此前会掉物品）。若希望"地上仍有可拾取物"，需要给物品形态留一条拾取即转换的路径（当前没有拾取事件可挂钩，需 Mixin，未授权）。

### 待办（更新）

1. **B7** 专属背包/菜单/HUD（耐力/护盾/护甲/忍痛条、备弹数字；客户端快照统一）
2. 待 owner 裁定：未来 schema 口径 A/B/C（沿用上一轮，仍按 A）；`gunshot_ap` 是否进 `#bypasses_cooldown`；D48 的 R3/R4/R8；special 第 11 层与自动节点配色；本轮的三条（1% 落点、备弹容量、非玩家击杀战利品）
3. 护甲容量池持久化与修甲台（P4）；犬走椛"闪避转免伤"、天赋背身角度、六角色近战特例（缺数据）
4. 弹药分弹种与装备/天赋的备弹加成（`+备弹量` 通道已解码但无落点）
5. 显示会话目视：开镜视觉、滑铲身位、新键位手感、HUD 当前槽高亮、天赋界面新标记、铸造台交互

## 2026-12-06 — B6 存档边界：未来 schema 不再丢字段 / v1↔v2 往返 / 读档归一化副武器（D56）

| 项 | 内容 |
| --- | --- |
| 触发 | 待办第 1 项（B6 存档边界）：`PlayerProfile` v1/v2 往返样例、未知未来版本拒绝破坏性写回、读档归一化副武器。另两项（满背包迁移不丢账、改价前已支付金额口径）依赖尚未实现的 B6 经济，见下 |
| 云端 | `git fetch origin --prune` 后仍只有三个远端分支，**均已合入**（PR #1/#3/#2，squash）：`git log origin/main..origin/<b>` 各只剩分支自身那条已被压缩的提交，`git diff origin/main origin/<b>` 显示它们整体落后 main；`gh pr list --state all` 3 条全 `MERGED`，无新 review 分支、无待处理项。工作区干净，无他人未提交改动，`origin/main == HEAD == eaf2d86` |
| **缺陷 1（真实，静默数据丢失）** | **未来版本存档会被降级写回**：所有字段都是 `optionalFieldOf`，所以 schema 3 的存档能正常读入，但 `fromCodec` 把 `schemaVersion` 强行改回 `SCHEMA`，且未知键在编码时直接消失 → 下一次自动保存就把新版本的字段抹掉，文件看起来仍然"合法"。旧 javadoc 写着"never silently lose a save"，实际行为正相反。**先写测试证明**：把 `{"schema":3,"future_bank":{…},"characters":{"ten":{"future_node":9}}}` 读入再写回，旧实现上精确失败于 `the schema number of a newer save must be kept ==> expected: <3> but was: <2>` |
| **缺陷 2（真实，权限漏洞）** | **存档里的非法副武器仍能开火**：副武器白名单只在 `assign` 与切角色时校验，读档不校验，`fire`/`reload` 也不校验 → 旧存档（白名单出现之前写的）或角色表改动后的存档可以带着别的角色的副武器开枪。反向验证时把守卫短路，GameTest 直接报 `an illegal sidearm must not fire on tick 0`——**真的打出去了**，不是空转 |
| 修复 1（字段保留） | 新增 `player/SchemaCompat.preservingUnknown(known, fields, reader, writer)`：解码时把不在声明清单里的键存成 `Dynamic`（与 NbtOps/JsonOps 无关），编码时合并回地图，**已知键优先**（未知字段不能遮蔽同名已知字段）；`schemaVersion = max(载入值, SCHEMA)`（v1 升到 2，v3 保持 3，从不降低也从不虚构）；新增 `foreign()` 供登录告警。`PlayerProfile` 与 `CharacterState` 都套用（嵌套层级也算），字段名清单以 `FIELDS` 常量声明，并有测试双向守护 |
| 修复 2（读档归一化） | 新增 `CharacterSwitch.normalizeSidearm(player)`（`NOTHING_TO_DO / RETURNED / NO_SPACE`，**静默**，由调用方决定提示）：登录时执行，背包满则保持"留在架子上但不可用"；`WeaponSlots.fire`/`reload` 增加 `sidearmAllowed` 守卫，被拒时**惰性**再试一次归一化，使机架无需重登即可收敛，且重复请求不会刷屏 |
| 顺带确认的 DFU 行为 | `Codec.optionalFieldOf(name, default)` 在值**等于默认值时不写该字段**（实测 `new PlayerProfile()` 编码出 `{}`）。这不是缺陷（读回由默认值补齐），但会让"字段清单守卫"测试空转，因此测试里每个字段都给非默认值，并把结论写进测试注释 |
| 测试 | 单测 **127 → 132**（`ProfileCodecTest` 新增 5：未来 schema 保留字段与版本号、v1 存档无损读入并升级、已知字段不被当未知、声明清单与实际编码键一致、已知字段不被保留块遮蔽）；GameTest **77 → 81**（新增 4：三槽旧存档补齐为四槽且顺序不变、装备中的机架随存档往返、非法副武器读档后收回背包、非法副武器不能开火且机架收敛） |
| 反向验证 | 两轮，均精确失败后恢复：① 让 `preservingUnknown` 直接返回原 codec → 单测 `an unknown top-level field must survive a save` 失败；② 短路 `sidearmAllowed` → GameTest `an illegal sidearm must not fire on tick 0`。恢复后单测 132/132、GameTest 81/81 |
| 验收 | `./gradlew build --rerun-tasks` ✅ 132/132 单测；`./gradlew runGameTest` ✅ 81/81（"All 81 required tests passed"） |
| 未覆盖 | ① `WeaponLoadout` 内部的未知字段仍会被丢（record 无处存"保留块"，已在 `SchemaCompat` javadoc 明写；schema 号是主要信号）；② 登录告警目前只进日志，没有玩家可见提示（见待裁定）；③ 迁移与定价两项见下 |

### 待裁定（本轮新增）

1. **未来 schema 的处理口径**：当前是「保留未知字段 + 保持版本号 + 继续正常存档」，即玩家的新版存档字段不丢，但本会话对这些字段的**语义**（若有变化）仍按 v2 解释。可选：
   - A（现状，默认）：字段不丢、可以正常玩，风险是 v3 若改了某字段语义，本会话的写入按 v2 语义生效；
   - B：登录时给玩家一条可见提示（"存档由更新版本写入，部分内容本版本无法理解"），不改行为；
   - C：拒绝写回（保留原始字节、本会话进度不保存），最保守但会瞒着玩家丢进度。
   已按 A 推进，若要 B 只需加一条 `sendSystemMessage`（现成字段 `PlayerProfile.foreign()` 已在用）。

### 待办（更新）

1. **B6 经济**（下一步）：货币点数化 + 按枪备弹 + 铸造台 + 回收 1% + 副武器无限备弹 + 双持备弹独立。**其中「满背包迁移不丢账」「改价前的已支付金额口径」两项属于它的验收条件**——旧物品迁移与定价尚未存在，本轮不凭空实现
2. **B7** 专属背包/菜单/HUD（耐力/护盾/护甲/忍痛条；客户端快照统一）
3. 待 owner 裁定：未来 schema 口径 A/B/C（见上）；`gunshot_ap` 是否进 `#bypasses_cooldown`；D48 的 R3/R4/R8；special 第 11 层与自动节点配色
4. 护甲容量池持久化与修甲台（P4）；犬走椛"闪避转免伤"、天赋背身角度、六角色近战特例（缺数据）
5. 显示会话目视：开镜视觉、滑铲身位、新键位手感、HUD 当前槽高亮、天赋界面新标记

## 2026-12-06 — P2-5 统一角色状态快照 + 51 点自动节点（D55）

| 项 | 内容 |
| --- | --- |
| 触发 | 待办 1（B5 架构审查 `docs/REVIEW-ARCH-B5-2026-12-06.md` P2-5）。三项要求：升级/解锁/点天赋/切角色走同一发布入口、"能否购买/为何不能"提成共享纯函数、补 D43 的 51 点自动节点 |
| 云端 | `fetch --prune` 后三个远端分支 `review/b4-damage-layer`、`docs/b5-architecture-review`、`fix/gradlew-executable` **均已合入**（PR #1/#3/#2，squash）：`git log origin/main..origin/<b>` 各只剩分支自身那条已被压缩的提交，`git diff origin/main origin/<b>` 显示它们整体落后于 main。PR 列表 3 条全 `MERGED`，无新 review 分支、无待处理项。工作区干净，无他人未提交改动 |
| **缺陷 1（真实，玩法缺失）** | **第 11 层节点谁都拿不到**：`TalentRules.isAutoNode` 让 `canLevelUp` 对它恒假（不能买），而全仓库没有任何代码授予它 → 51 点投入后既不能买也没被给，`battle_121` 的「枪械伤害 +7.5%」等解码效果永远不生效。修法：`TalentProgression.grantAutoNodes(state)` 在发布入口统一补齐；`TalentRules.shouldGrantAuto` 以「当前等级 ≤ 0 且本类别已投入 ≥ 51」为准，写入即止，**不扣点** |
| **缺陷 2（真实，客户端快照过期）** | **升级后天赋界面点数不更新**：`AFTER_DEATH` 的升级分支只调 `Characters.applyStats`，既不发 `ProfileSync` 也不发 `TalentSyncPayload`；技能解锁只发 `ProfileSync`（天赋界面头部显示的正是 `skillPoints`）。表现：杀怪升级后天赋界面仍显示旧点数，新点数对应的节点被画成"点数不足"，必须切角色或重登才能用。修法：新增 `player/Progression.publish(player)` 作为唯一发布入口（归一化 → 重算属性 → 记指纹 → 发两包），登录/重生/升级/技能解锁/点天赋/切角色全部改走它 |
| **缺陷 3（真实，UI 与服务端不一致）** | **前置未满足的节点被画成可点**：`TalentScreen` 只调 `TalentRules.canLevelUp`（不看前置），服务端 `spend` 却会拒 → 绿节点点下去被拒。修法：新增 `TalentRules.refusal(...)` 返回唯一原因（`MAXED / AUTO_NODE / NO_POINTS / LAYER_LOCKED / PREREQUISITE`），服务端 `spend`、`canSpend`、命令列表、客户端渲染全部读它；顺序沿用服务端历史顺序（满级优先于点数、点数优先于锁层） |
| 顺带修掉的分歧 | **`categoryPoints` 有两份实现**：`TalentRules` 里一份纯函数、`TalentProgression` 里又手写了一遍循环，两份各自演化。反向验证时第一次只破坏了纯函数那份，GameTest 全绿——因为没人调它。现已合并为一份（带 `category` 过滤参数），`TalentProgression` 两个重载都委托过去 |
| 口径决定 | 自动节点**不计入**"已投入点数"：`categoryPoints` 跳过第 11 层。否则刚授予就变成 52，且以后每加一个阈值都会因为一个免费节点而偏移 1。授予是幂等的（等级已 >0 即不再写），所以登录/切角色/消费各跑一次不会双计，也不会重复扣点 |
| 界面 | 第 11 层节点显示「自」而非「锁」，tooltip 增加「本类别投入 51 点后自动获得，不消耗技能点」；`/g2 talent list` 每行附拒绝原因（`可提升/已满级/自动获得/点数不足/该层未解锁/前置未满`），便于无头排查 |
| 测试 | 单测 **123 → 127**（新增 4：`refusal` 的判定顺序、自动授予幂等、授予不计入投入、51 点授予一次且效果真的进通道）；GameTest **75 → 77**（新增 `fiftyOnePointsAutoGrantTheLayerElevenNode`：走真实 `spend` 路径投满 51 点 → 节点到手、点数只扣 51、再发布一次不重复；`sharedRefusalReportsAnUnmetPrerequisite`：共享规则与 `canSpend` 必须一致） |
| 反向验证 | 三轮，均精确失败后恢复：① `grantAutoNodes` 提前返回 → 单测 `fiftyOnePointsGrantTheLayerElevenNodeOnceAndItsEffectApplies` + GameTest `51 points in battle must grant battle_121, level was 0`；② `categoryPoints` 的跳层条件失效 → 单测 2 项 + GameTest `the granted node must not count as a spent point`；③ `refusal` 忽略前置 → 单测 `refusalNamesTheFirstBlockingReason` + GameTest **2 项**（含既有的 `prerequisiteTalentIsEnforced`，说明 `spend` 确实已委托给共享函数，而不是各留一份判断） |
| 验收 | `./gradlew build --rerun-tasks` ✅ 127/127 单测；`./gradlew runGameTest` ✅ 77/77（"All 77 required tests passed"） |
| 未覆盖 | ① 客户端渲染未目视（无显示会话）：颜色/「自」标记/tooltip 新行只有静态推理；② 「升级后点数即时可见」修的是服务端发布路径，真实客户端是否立刻重绘仍要显示会话确认；③ 读档归一化只覆盖自动节点，`PlayerProfile` v1/v2 往返与"不兼容副武器"仍归 B6 |

### 待裁定（本轮新增）

1. **special 类别没有第 11 层节点**：`talents.json` 里第 11 层只有 `battle_121 / survival_122 / support_123`，`special` 一条也没有（`TalentRulesTest` 已断言这个形状）。于是 special 投满 51 点拿不到任何自动节点。是按"数据即真相"保持现状，还是补一条（需原作数据支持，不能臆造）——留给 owner
2. **自动节点在界面上的语义**：当前按"已满级"显示（紫），与玩家花点满级的节点同色。若希望区分"自动获得"，需要额外的颜色/标记，属表现层取舍

### 待办（更新）

1. **B6 存档边界**：`PlayerProfile` v1/v2 往返样例、未知未来版本拒绝破坏性写回、满背包迁移不丢账、读档归一化副武器、改价前的已支付金额口径
2. **B6 经济**：货币点数化 + 按枪备弹 + 铸造台 + 回收 1% + 副武器无限备弹 + 双持备弹独立
3. **B7** 专属背包/菜单/HUD（耐力/护盾/护甲/忍痛条；客户端快照统一）
4. 待 owner 裁定：`gunshot_ap` 是否进 `#bypasses_cooldown`；D48 的 R3/R4/R8；本轮的 special 第 11 层与自动节点配色
5. 护甲容量池持久化与修甲台（P4）；犬走椛"闪避转免伤"、天赋背身角度、六角色近战特例（缺数据）
6. 显示会话目视：开镜视觉、滑铲身位、新键位手感、HUD 当前槽高亮、天赋界面新标记

## 2026-12-06 — B5 架构审查修复（P1-1 会话出口 / P1-2 枪伤类别 / P1-3 切角色副武器 / P1-4 危险区归属）

| 项 | 内容 |
| --- | --- |
| 触发 | `docs/REVIEW-ARCH-B5-2026-12-06.md`（PR #3，基线 `5081cc1`）。逐条独立核实：**四条 P1 全部成立**，其中 P1-1 能复现出玩家可见缺陷，P1-2/P1-3/P1-4 静态证据即可确认。P2（点数快照分散、B6 存档边界、天赋自动节点未授予）本轮**未动**，见待办 |
| P1-1 会话出口 | 复现：满忍痛硬直的减速是实体上的临时修饰符，移除它的唯一代码只对战斗态玩家运行 → "满条硬直后退出战斗"会永久留下 −60% 移速。修法：新增 `CombatLifecycle.exit(player, Reason{MANUAL,DISCONNECT,RESPAWN})` 作为唯一出口，清会话快照/四张操作表/护甲池，并新增 `CombatResources.exit(player)` 负责**移除实体修饰符**；手动退出、断线、重生全部改走它。顺带修掉重复入战：`setCombat` 原先比较返回值与新值（恒假）却仍执行 `enter + refill`，等于客户端可反复请求"进入战斗"白嫖满血满盾 |
| P1-2 枪伤类别 | 复现：`Hitscan` 普通段用 `player_attack`，`DamageKind.of` 认标签不认人 → 枪击被判成**近战**，护盾远程效率（1.25）与护甲近战效率全用错。修法：新增伤害类型 `g2xmc:g2_bullet`（不进 `#bypasses_armor`/`#bypasses_cooldown`），普通段改用它、AP 段仍用 `gunshot_ap`；`DamageKind.of` 显式映射 `g2_bullet → RANGED`，`isOwnDamage` **不含**它（传入类型必须照常分层）。类别与"是否穿甲"从此是两个独立属性 |
| P1-3 切角色副武器 | 复现：武器栏账户共享、副武器白名单随角色（aya=相机 / ten=转轮，互不相交），`assign` 校验而切换与使用都不校验 → 切角色可造出非法组合。修法：`CharacterSwitch` 切换前用同一规则复核；不兼容则收回背包（保留组件与弹匣），**背包放不下就拒绝切换**（`SIDEARM_NO_SPACE`），且校验放在退款之前 |
| P1-4 危险区归属 | 复现：`ACTIVE` 全局一份、每 tick 被每个维度各推进一次 → 三倍速倒计时、到点在"恰好传入"的维度结算。修法：改 `Map<dimension, List<Zone>>`，计时/结算/广播只读本维度那份；新增 `active(level)`、`clear(level)` |
| 顺带 | `death.attack.g2xmc.bullet` 中英文案；`/g2 character set` 增加 `SIDEARM_NO_SPACE` 提示 |
| 测试 | GameTest **68 → 75**（新增 7：退出清减速、重复入战不补池、断线清操作状态且快照一致、枪伤类别（映射 + 真实 hitscan 两段）、危险区维度归属、切角色收副武器、满背包拒绝切换）。单测仍 **123**（本轮改的是带世界/注册表的路径，没有新的纯函数可单测） |
| 反向验证 | 一次同时破坏五处（`exit` 提前返回、`Hitscan` 退回 `playerAttack`、危险区读全局列表、短路副武器检查、`CombatResources.exit` 不移除修饰符）→ **8 项**精确失败后恢复；随后单独复验枪伤接线（`the normal half must be applied as g2_bullet, got ... player_attack`）。首次反向验证还暴露了**我自己的测试太弱**：`gunshotKeepsItsRangedCategory` 起初只断言名字映射，改坏 `Hitscan` 仍然通过，因此补上"用 `Hitscan.fire` 打僵尸、断言 `getLastDamageSource()` 类型"的真实路径断言 |
| 验收 | `./gradlew build --rerun-tasks` ✅ 123/123 单测；`./gradlew runGameTest` ✅ 75/75（"All 75 required tests passed"） |
| 未覆盖 | ① `gunshot_ap` 不在 `#bypasses_cooldown`：10 tick 内第二发 AP 命中只结算增量（实测 pierce=1.0、伤害 4.5 时 `pierced=4.0/normal=0.5`），"每发子弹是否都算"属平衡口径，未擅自改；② 读档归一化（存档里已有不兼容副武器）随 B6 存档边界一起做；③ 跨维度时客户端危险圈不立即清除（视觉残留）；④ P2 三项（点数快照分散、天赋 51 点自动节点未授予、B6 存档写回策略）未动 |

### 待办（更新）

1. **P2-5 统一角色状态快照**：升级/解锁/点天赋/切角色在提交成功后走同一发布入口；把"能否购买/为何不能"提成共享纯函数；补 D43 的 51 点自动节点（跨过门槛自动授予、不重复扣点、存取不双计）
2. **B6 存档边界**：`PlayerProfile` v1/v2 往返样例、未知未来版本拒绝破坏性写回、满背包迁移不丢账、读档归一化副武器、改价前的已支付金额口径
3. **B6 经济**：货币点数化 + 按枪备弹 + 铸造台 + 回收 1% + 副武器无限备弹 + 双持备弹独立
4. **B7** 专属背包/菜单/HUD（耐力/护盾/护甲/忍痛条；客户端快照统一）
5. 待 owner 裁定：`gunshot_ap` 是否进 `#bypasses_cooldown`（每发都算 vs 原版无敌帧）；D48 的 R3/R4/R8
6. 护甲容量池持久化与修甲台（P4）；犬走椛"闪避转免伤"、天赋背身角度、六角色近战特例（缺数据）
7. 显示会话目视：开镜视觉、滑铲身位、新键位手感、HUD 当前槽高亮

## 2026-12-06 — B5：后坐 / 开镜 / 四槽位（主 + 副 + 近战）/ 切枪门禁 / 翻滚滑铲 / 快速近战

| 项 | 内容 |
| --- | --- |
| 授权 | `docs/PLAN.md` §8（里程碑 3）；计划 `combat-modality-plan-v6.md` §3（沿用 v5 §4.3/§4.4/§4.7/§4.9 与 §6）；审查 `docs/REVIEW-B4-2026-12-06.md` R7（近战暴击归 B5） |
| 数据层 | `weapons.json` 每把枪新增 `spread_ads_degrees`（= 腰射锥 × 0.35，`conversion.aim`）与 `recoil_vertical/horizontal/recovery_ticks`（锚点：轻手枪 0.9°/0.3°/3 tick，其余按 `damage/6.0` 缩放，`conversion.recoil_conversion`）；`characters.json` schema 1→2，新增 `sidearm`（aya=camera、ten=revolve、其余=轻/重手枪）；`WeaponDefinition.Mc` +4 字段、`CharacterDefinition` +`sidearm`，`GameplayData` 校验「开镜锥 ≤ 腰射锥」与「后坐 ≥ 0」 |
| 槽位语义 | `WeaponLoadout.SIZE` 3→4：0/1 主武器（可空、0–2 把）、2 副武器、3 近战；新增 `mainWeaponCount()`、`nextOccupied()`；准入规则集中在 `WeaponSlots.refusalReason(slot, isGun, weaponId, allowed)`；旧三槽存档由紧凑构造器补齐 |
| 切枪 | 新增 `combat/WeaponSwap`：`select` 起倒计时、`tick` 自减、`canFire` 要求「是当前槽且倒计时为 0」；枪↔枪 6 tick ÷ (1+AGI 切枪通道)，涉及近战槽时取原版攻击间隔一半；进入战斗态用 `equip` 免切枪；切枪会强制落镜 |
| 开镜 | 新增 `combat/AimState`：抬镜 4 tick 线性进度；`spread(hip, ads, raise, still)` 插值两套锥角，满镜 + 静止（水平速度 ≤ 0.05 格/tick）时归零；倒地即落镜且不能开；切枪落镜 |
| 后坐 | 新增 `combat/Recoil`：`kick()` 纯函数（纵向 85–115% 随机、横向左右随机、STR 通道缩放、下限 0.1 防反向）；`apply()` 用 `forceSetRotation` 相对施加上抬；`tick()` 每 tick 反向回弹 65%，剩余 < 0.01° 丢弃；枪枪叠加而非互相抵消 |
| 翻滚/滑铲 | `CombatRoll.act(player, slideWanted)` 成为唯一入口：战斗态限定、扣耐力（翻滚 15 / 滑铲 10）、DEX 缩短冷却、8/6 tick 无敌；`slideWanted && isSprinting()` 才滑铲（冲刺由服务端判定） |
| 快速近战 | 新增 `combat/QuickMelee`：3 格、正面 dot ≥ 0.5、有视线、最近目标；10 耐力；冷却 = 原版攻击间隔 ÷ (1+攻速通道)；伤害 = `max(1, ATTACK_DAMAGE) × (1+近战通道)` 再乘 `CriticalHit.multiplier`，暴击率走 `melee_crit_chance`（**R7 关账**）；挥空也扣耐力并进冷却 |
| 接线 | `CombatSyncPayload` 增 `activeSlot`/`aiming`；`CombatActionPayload` 增 `AIM`/`SELECT`（SELECT 此前是空实现，现在真正切换）/`MELEE`/`CYCLE`；客户端新增 Z 开镜、C 切枪、H 近战，开火打「服务端认定的当前槽」而非第一槽；HUD 标出当前槽、副/近标签与开镜状态；`ServerState` 与离开战斗态时清空四张新表；`/g2 combat` 增 `aim|select|cycle|melee`，槽位参数放宽到 0–3 |
| 顺带修正 | `/g2 combat roll` 原为固定普通翻滚，现按 `player.isSprinting()` 走滑铲分支；`assigningAWeaponSlotExchangesInsteadOfDuplicating` 原先拿弹药当交换样本，与新准入规则冲突，改用第二把枪做交换（断言「交换而非复制」不变）；`combatStateClearsWhenThePlayerLeaves` 末尾补一次进入战斗态，避免「翻滚被战斗态门禁拒绝」而误判为「冷却已清」 |
| 测试 | 单测 **123**（新增 `WeaponHandlingTest` 10 项）；GameTest **68**（新增 7：后坐上抬与 3 tick 回弹、开镜收锥与静止归零、倒地不能开镜、切枪门禁、槽位准入与副武器白名单、翻滚/滑铲耐力、快速近战命中扣耐力） |
| 反向验证 | 一次打三处后恢复：去掉 `WeaponActions` 里的 `Recoil.apply` → `the shot must raise the aim: xRot 0.0 -> 0.0`；把 `AimState.spread` 的静止条件短路 → `a fully aimed, still player must have no random spread`；让 `WeaponSwap.canFire` 恒真 → `the draw must block the first shot`。三条各自精确失败，证明非空转 |
| 验收 | `./gradlew build --rerun-tasks` ✅ 123/123 单测；`./gradlew runGameTest` ✅ 68/68（"All 68 required tests passed"） |
| 未覆盖 | ① 开镜的视野/枪模视觉、滑铲降身位：都要客户端渲染，无显示会话，未目视；② 「副武器必带」只做了准入白名单，没有强制发弹/发枪（经济决策，随 B6）；③ 副武器无限备弹、按枪备弹、换枪回收 1% 全部随 B6；④ 情有独钟双持（两把同枪、备弹独立）随 B6；⑤ 六角色近战特例（徒手/自带/切副武器/藤蔓、犬走椛翻滚免费近战）需角色数据；⑥ 后坐的手感（回弹幅度）只有数值与单测，未实机调；⑦ 合并期注意到一次 `./gradlew build`（非 `--rerun-tasks`）因增量编译陈旧类导致 1 项假失败，`--rerun-tasks` 复跑即绿——验收一律用强制重跑 |

### 待办（更新）

1. **B6** 货币点数化 + 按枪备弹 + 铸造台 + 回收 + 旧物品迁移（含副武器无限备弹、换枪回收 1%、双持备弹独立）
2. **B7** 专属背包 + 菜单/界面 + HUD（含护盾/护甲/忍痛条、耐力条；本轮的开镜/切枪提示已进 HUD 文本行）
3. 护甲容量池持久化与修甲台渠道（P4 装备容器一起做）
4. owner 裁定 D48 遗留三项（R3 覆盖/容量是否分离、R4 忍痛是否延迟护甲份额、R8 爆炸归类）
5. 犬走椛「闪避转等值免伤」、天赋背身角度 ×2、六角色近战特例 —— 需角色/天赋数据，不自造
6. 显示会话下的目视验收：开镜视觉、滑铲身位、新键位（Z/C/H）手感、HUD 当前槽高亮
7. 存真实客户端连接时复验「接管后重施加」的伤害数值与死亡归属

## 2026-12-06 — B4 审查反馈修复（R1 / R2 / R5 / R6 / R9 / R10）

| 项 | 内容 |
| --- | --- |
| 触发 | 审查分支 `review/b4-damage-layer`（提交 `d965fbc`，仅新增文档）。审查报告已落到 `docs/REVIEW-B4-2026-12-06.md`，与后续代码同仓，分支删除也不丢 |
| 复核结论 | 逐条核实：**R1 成立且为阻断级**（已复现），R2/R5/R6/R9/R10 成立，R3/R4/R8 属口径/设计选择，R7 已知（归 B5）。审查者的复现探针与我的独立分析一致 |
| **R1 救起被打回 1 血** | 根因确认：服务端每 tick 先跑 `CombatSession.enforce`，它把任何血量上升当自然回血回退；倒地期间基线一直是 1，于是救起到 4 后下一 tick 被强制回 1。修法：`CombatSession.acceptHealth(player)` 把一次「有意回血」写回基线，`Downed.revive` 调用它；这也是将来治疗道具的收窄点。审查者的探针已固化为 `reviveSurvivesTheNextCombatTick` |
| **R2 护盾无正面锥** | 确认 `BASE_SHIELD_ANGLE` 全仓零引用。改为 `CombatResources.SHIELD_ARC_DEGREES = 120`（按「正面 60°」读作半角 ⇒ 总夹角 120°，与 `dodge.arc_degrees` 的"总夹角"约定一致），`DamagePipeline.Input` 新增 `inShieldArc`，`withinArc()` 同时服务闪避与护盾；无攻击者位置的结算一律视为"锥外"。**护盾发生器物品仍未做**（装备容器在 P4），已登记 |
| **R5 满条硬直** | 确认 `painOverflowing()` 零调用者。实现为：满条即进入 `STUNNED`，移速 −60%、禁止开火（在 `WeaponActions.shoot` 这个唯一开火入口拦），**降到半条解除**（单阈值会让硬直只持续 1 tick，因为满条的同一 tick 就开始消痛）。数值是 `armor.json` 之外的通用兜底，已在注释与 D48 说明 |
| **R6 弱点单测空转** | 确认原测试是"常量自比"。改为真正跑判定：`heightFraction` 的 0 / 0.5 / 0.74 与 `isWeakPoint` 的 0.74 否 / 0.75 是 / 1.0 是，另加零高包围盒不除零；为此把 `isWeakPoint` 拆出 `AABB` 重载，使其可无世界单测 |
| **R9 虚空转倒地** | 确认 `onAllowDeath` 未排除 `#bypasses_invulnerability`。补上放行，掉虚空/`/kill` 保持原版死亡语义 |
| **R10 换甲容量不涨** | 确认为有意行为（避免换甲白嫖修理），仅补注释说明"只夹上限、修甲台才回满" |
| 需 owner 裁定（未擅自改） | **R3**：审查建议把 coverage 的输入改成"扣掉 VIT 之后的护甲值"。但本 mod 的装备只给属性点、不给原版护甲，于是**覆盖比例会恒为 0、护甲层永远不生效**——这不是修 bug 而是换设计。三个选项见 D48（A 保持一币两用并明文记录；B 增加"护甲覆盖率"独立词条通道，随 P4 词条落地；C 装备直接给原版护甲值）。**R4**：忍痛是否也延迟护甲份额。审查给的示例代码会把同一份伤害在容量池与血量各扣一次；要先定"忍痛是延迟扣血还是纯硬直计量"才能改。**R8**：爆炸归远程。三类型没覆盖爆炸，建议明确"爆炸按远程"或单列第四类 |
| 测试 | 单测 **113**（`CombatLayerTest` 16 → 18，弱点两条改为真判定）；GameTest **61**（新增 `reviveSurvivesTheNextCombatTick`、`shieldOnlyCoversTheFront`、`fullPainBarStaggersAndBlocksFiring`） |
| 反向验证 | 三次，均精确失败后恢复：注释 `acceptHealth` → `revive restored 4.0 but the next tick forced 1.0`；去掉 `inShieldArc` 判断 → `a shot from behind must not be absorbed, absorbed 4.25532`；`isStunned` 恒 false → `a full bar must stagger...` |
| 验收 | `./gradlew build --rerun-tasks` ✅ 113/113；`./gradlew runGameTest` ✅ 61/61 |
| 未覆盖 | R9 无自动化（mock player 无法死亡，`hasClientLoaded()` 永假）；护盾发生器物品（P4）；近战暴击（B5）；护甲容量持久化与修甲台（P4）；护盾/护甲/忍痛 HUD（B7） |

## 2026-12-06 — B4：伤害分层 + 暴击/背身/弱点 + 倒地

| 项 | 内容 |
| --- | --- |
| 授权 | `docs/PLAN.md` §8.4（伤害分层顺序）/§8.6（暴击与背身）；计划 `combat-modality-plan-v6.md` §3、`v5.md` §3/§6 |
| 数据层 | 新增 `data/g2xmc/gameplay/armor.json` + `data/ArmorRules` + `GameplayData.armorRules()`：`coverage = clamp(护甲值/20, 0, 1) × max`、`eff = 1 + 韧性 × 每类型系数`（远程 0.05 / 近战 0.06 / 法术 0.04）、擅长层再乘 1.25、`capacity = 护甲值 × 4`、闪避正面弧 180°。锚点仍是 owner 接受的值：皮革 0.35 / 1.0、下界合金 1.0 / 1.6 |
| 纯算术 | `combat/ArmorMath`（覆盖比例 + 逐层逐类型效率）、`DamageKind`（远程/近战/法术，按 `#is_projectile`、`#is_explosion`、`magic`/`wither`/`dragon_breath` 分类，法术优先于投射物）、`DamageLayer`（护盾/护甲/血肉） |
| 分层管线 | `combat/DamagePipeline`：`apply(Input, amount)` 是纯函数，`resolve(...)` 读实时池并结算副作用。顺序固定为「护盾（按效率吸满可溢出，且吃满后不再判定闪避）→ 闪避（仅正面弧内、仅护盾之后的剩余量）→ 覆盖拆分 → 护甲容量（不足部分溢出回血肉）→ 血肉按效率折减 → 忍痛延迟 → 血量」 |
| 护甲池 | `combat/G2Armor`：容量池 + 覆盖比例 + 逐类型效率；`consume` 返回实际花掉的单位，`tick` 在属性变化后夹上限；进入战斗态 `refill`，断线/重生/关服清空 |
| 接管 | `combat/CombatDamage`：`ServerLivingEntityEvents.ALLOW_DAMAGE` 只对战斗态玩家接管，取消原版伤害后用 `g2xmc:g2_ballistic`/`g2_impact`/`g2_arcane` 重施加，三个类型都进 `#bypasses_armor` 与 `#bypasses_cooldown`（不再双计原版护甲、每发子弹都算）；`ALLOW_DEATH` 取消死亡转倒地；`UseEntityCallback` 右键救起 |
| 暴击/背身/弱点 | `combat/CriticalHit`：暴击率取 DEX 的枪/近战暴击通道并按 `stats.json` 上限夹取，倍率 `1.5 + crit_damage`；弱点 = 命中点落在包围盒上部 25%；背身以**目标朝向**为基准、背后 60° → ×1.5，与暴击乘算。`Hitscan` 已接：命中点用 `AABB#clip` 求交，暴击/弱点/背身全部参与最终伤害，粒子按是否暴击切换 |
| 倒地 | `combat/Downed`：血量固定 1（原版无法表达 0 HP 存活，见 D47 决策 4）、无敌、移速 −85%，200 tick 计时，附近有战斗态队友则暂停计时；救起恢复 20% 生命；离开战斗态即视为死亡；`tick` 返回「该不该死」便于无头判定 |
| 顺带修正 | `WeaponActions` 的枪伤原为切片期的 `str × 4%/点`，与 `stats.json`（INT 是枪械伤害通道）矛盾，改为读 `gun_damage_percent`；天赋增益仍在其后叠加 |
| 取舍（D47） | ① 忍痛只延迟**血肉**承担部分：护甲份额已由容量池支付，再延迟等于同一份伤害收两遍；② 摔落/火焰/溺水等无攻击者的伤害按原版规则，不灌进护甲池；③ 穿甲弹（`bypasses_armor`）在管线里跳过覆盖拆分，否则接管会把 AP 属性吃掉；④ 护甲容量 `×4` 是标定参数（G2 原值未解码），已在 `armor.json` 注明 |
| 测试 | 单测 **111**（新增 `CombatLayerTest` 16 项：覆盖/效率锚点、三类型擅长层、护盾先于闪避、闪避需正面、护盾效率、覆盖拆分、护甲效率抵费、容量溢出、血肉效率、忍痛上限、零伤害、背身边界 150°、暴击×背身乘算）；GameTest **58**（新增 9：覆盖拆分与扣池、容量溢出、法术走血肉层、闪避需正面、致命伤转倒地、倒地计时到期、队友暂停计时、救起恢复、背身按目标朝向） |
| 反向验证 | ① `PAIN_FRACTION` 0.30 → 0.0：`CombatLayerTest` **7 项**精确失败；② 注释 `CombatDamage.init()`：`lethalDamageDownsInsteadOfKilling` 精确失败于「must be taken over」。两次均已恢复 |
| 验收 | `./gradlew build --rerun-tasks` ✅ 111/111 单测；`./gradlew runGameTest` ✅ 58/58（"All 58 required tests passed"） |
| 未覆盖 | ① **重施加真的落地**只有客户端连接路径能验证：GameTest 的 mock player `connection.hasClientLoaded()` 永假，`ServerPlayer#isInvulnerableTo` 直接拒绝伤害，所以测试改为直接调用两个事件回调（仍然失败得精确，见反向验证）；② 近战暴击未接（等 B5 的近战武器，目前只有枪械路径）；③ 护甲容量池未持久化、无修甲台（B7/P4）；④ 犬走椛「无闪避转免伤」、天赋把背身扩到 120°/180° 需角色/天赋数据；⑤ 护盾/护甲/忍痛三条 HUD 未做（B7） |

### 待办（更新）

1. **B5** 后坐 + ADS + 武器槽语义 + 切枪 + 翻滚/滑铲 + 快速近战（近战暴击/背身一并接入）
2. **B6** 货币点数化 + 按枪备弹 + 铸造台 + 回收 + 旧物品迁移
3. **B7** 专属背包 + 菜单/界面 + HUD（含护盾/护甲/忍痛条）
4. 护甲容量池持久化与修甲台渠道（P4 装备容器一起做）
5. 犬走椛「闪避转等值免伤」、天赋背身角度 ×2 —— 需角色/天赋数据，不自造
6. 存真实客户端连接时复验「接管后重施加」的伤害数值与死亡归属

## 2026-12-06 — B3：战斗会话 + 三池（饥饿换算、冻结、耐力/护盾/忍痛）

| 项 | 内容 |
| --- | --- |
| 授权 | `docs/PLAN.md` §8；计划 `combat-modality-plan-v6.md` §1/§3/§4.1/§4.2/§4.6 |
| 战斗会话 | `combat/CombatSession`：进入时快照饥饿与饱食度；耐力上限 = 属性上限 × `(0.10 + 0.90 × hunger/20)`（空条保底 10%）；每 tick 把饥饿/饱食写回快照以冻结，并把该 tick 治疗回退（自然回血关闭） |
| 三池 | `combat/CombatResources`：耐力（基础 100 + VIT，疾跑 6/s、翻滚 15，延迟 1.2s×(1+AGI) 后 12/s，STR 重置量）、护盾（INT 点数，正面 60° 基准，延迟 5s×(1+POW) 后 2/s）、忍痛（上限 = 生命×50% + 词条，单次伤害 30% 进缓冲，2/s 转为真实伤害） |
| 管线雏形 | `absorb()` 已实现「护盾先吃、护盾承受部分不进忍痛」；`painOverflowing()` 供后续硬直判定 |
| 接线 | 进入/退出战斗态时快照与填充池；死亡重生与断线清空会话与池；`ServerState` 关服清两张表；每 tick 仅对战斗态玩家推进 |
| 冻结的取舍（如实记录） | `FoodData` 无 exhaustion setter，采用「每 tick 写回 foodLevel/saturation」冻结；治疗回退目前**会拦掉战斗态内所有治疗**——当前没有治疗道具所以等价，有道具后需收窄为「只拦自然回血」 |
| 测试 | 单测 **95**（新增 `CombatSessionTest` 6：空饱食 10%、满饱食 100%、中点 55%、20 档线性、越界钳制、倍率恒 ≤1）；GameTest **49**（新增 6：饥饿换算、冻结饥饿并回退回血、护盾先吃且不进忍痛、溢出进忍痛、耐力扣费与不足拒绝、退出清会话） |
| 反向验证 | 把 `hungerMultiplier` 改成常量 1.0 → 单测精确失败 `hunger 0 should map to 0.1 ==> expected: <0.1> but was: <1.0>`；已恢复 |
| 验收 | `./gradlew build` ✅ 95/95；`./gradlew runGameTest` ✅ 49/49 |
| 下一步 | B4 伤害分层（护盾→闪避→覆盖拆分→护甲/血肉→忍痛→倒地）+ 暴击/背身/弱点 |

### 待办（更新）

1. **B4** 伤害分层 + 暴击/背身/弱点（含 G2 护甲的容量/覆盖/效率）
2. **B5** 后坐 + ADS + 武器槽语义 + 切枪 + 翻滚/滑铲
3. **B6** 货币点数化 + 按枪备弹 + 铸造台 + 回收
4. **B7** 专属背包 + 菜单/界面 + HUD
5. 护甲换算两端百分比待 owner 给数或授权实测反推
6. 战斗态治疗限制需在引入治疗道具时收窄

## 2026-12-06 — B2：装备给属性点（替代护甲），属性应用改为数据驱动

| 项 | 内容 |
| --- | --- |
| 授权 | `docs/PLAN.md` §8（里程碑 3）；计划 `combat-modality-plan-v6.md` |
| 交付 | `G2Components.STAT_POINTS`（`Map<String,Integer>`，持久化 + 网络同步）；`StatPointsCodec` 手写编解码；`player/EffectiveStats`（等级点 + 已装备槽位点，含指纹用于节流）；`player/StatRecompute`（每 10 tick 轮询指纹，变了才重算）；`Characters.applyStats` 改为完全由 `stats.json` 驱动（生命/护甲/近战/攻速/移速） |
| 装备改造 | 三件套改为挂 `STAT_POINTS`（外套 `vit3+str1`、长裤 `agi3+vit1`、靴 `dex3+agi1`）；`FIELD_MATERIAL.defense` **全 0**（防御只来自 VIT）；护符删掉 `ItemAttributeModifiers`，改为 `vit:4` |
| 初始点 | `PlayerProfile.INITIAL_STAT_POINTS = 2`，新角色初始 2 点属性点（补齐 282 预算里的 42 = 40 + 2） |
| 反向验证 | 把 `FIELD_MATERIAL.defense` 改回铁质 → GameTest 精确失败 `field material must grant 0 defence for HELMET, was 2`；已恢复 |
| 测试 | 单测 **89**（新增 `freshCharactersStartWithTwoStatAndTwoSkillPoints`）；GameTest **43**（新增 3 项：三件套给点不给防御、穿脱净值回到 0、护符不再带属性修饰符） |
| 验收 | `./gradlew build` ✅ 89/89；`./gradlew runGameTest` ✅ 43/43 |
| 未覆盖 | 节流重算的「每 10 tick 真的触发」没有独立 GameTest（依赖服务器 tick 循环），逻辑由指纹单测覆盖 |

### 待办（更新）

1. **B3** 战斗会话 + 三池（饥饿换算 10% 下限、冻结、耐力/护盾/忍痛）
2. **B4** 伤害分层（护盾→闪避→覆盖拆分→护甲/血肉→忍痛→倒地）+ 暴击/背身/弱点
3. **B5** 后坐 + ADS + 武器槽语义 + 切枪 + 翻滚/滑铲
4. **B6** 货币点数化 + 按枪备弹 + 铸造台 + 回收
5. **B7** 专属背包 + 菜单/界面 + HUD
6. 护甲换算两端百分比待 owner 给数或授权实测反推

## 2026-12-06 — 战斗形态里程碑：登记授权 + 交付 B1（属性数据层，单维上限 282）

| 项 | 内容 |
| --- | --- |
| 授权 | owner 三份回执（战斗形态、护甲分层、武器槽/弹药/暴击背身、单维 282）；计划正文 `~/.commandcode/plans/combat-modality-plan-v6.md`，v2–v5 作废 |
| 关键口径修正 | **单维上限 282** = 12 槽 × 16（红装最高单属性 192）+ 可分配 42（等级 40 + 初始 2）+ 强化 12×2×2（48）。原计划误按 58 点标定，全部每点增益重算为 `目标@282 / 282` |
| 数据缺口（如实记录） | G2 装备主表 1516 行的 6 个词条 Map **全空**，护甲容量只是随机词条；灰/红整套的绝对护甲效率只在蓝图字节码 → 护甲换算按 owner 给的 MC 锚点反推（皮革↔灰、合金↔红），两端百分比参数留 `armor.json` 待定 |
| B1 交付 | `data/g2xmc/gameplay/stats.json`（六维 × 25 个通道，含 282 上限与预算恒等式）；`stats/StatChannel`（封闭枚举，大小写不敏感解析）；`data/StatDefinition`、`data/StatRules`（budget/caps/baseline/graduation）；`stats/StatMath`（通道求和、夹取、缩放、概率钳制）；`GameplayData` 加载 `stats.json` 并校验预算恒等式 |
| B1 测试 | 新增 `StatsDesignTest` 7 项：六维齐全与通道合法、上限 282 与预算恒等式、**毕业算式逐通道**（VIT→生命 40/护甲 20、STR→近战 ×2、INT→枪伤 ×2、POW→技能 ×2、DEX→换弹 ×0.7/闪避 35%/暴击 35%、AGI→移速 +20%）、超限不叠加、负值归零、合并夹取、缩放与概率钳制 |
| 验收 | `./gradlew build` ✅ 88 单测（原 81 + 7）；GameTest 仍 40/40 |
| 下一步 | B2 属性与装备（EffectiveStats / STAT_POINTS / 三件套改造 / 节流重算）；B3 战斗会话与三池；B4 伤害分层；B5 后坐/ADS/切枪/翻滚滑铲；B6 货币与弹药；B7 背包与 HUD |

### 待办（更新）

1. **B2–B7** 按计划推进，逐批 `build` + `runGameTest`
2. `LevelCurve` 补发**初始 2 点**属性点（现只发 40）
3. 护甲换算两端百分比：等 owner 给数，或授权按原版皮革/合金实测反推
4. 只带 1 把 / 不带主武器的移速与耐力消耗加成具体数值待定
5. 情有独钟双持时切枪/ADS 是否共享状态待定
6. 快速近战六角色特例：本轮先通用 + 犬走椛，其余按角色数据开关

## 2026-12-05 23:35 — 解码原作数据（天赋/配件/装备）并把天赋数值接入运行时

| 项 | 内容 |
| --- | --- |
| 授权 | owner：「如果需要调查原版游戏的信息，请自行接入 codex 那边装的 UE MCP（以及配套的）然后自己发子代理去调查（包括物品、装备、技能等的文本描述和逻辑）」 |
| 接入判断 | `ue427 doctor` 报的 editor pid 13188 已不存在，`\\.\pipe\UE427PuerTSMCP_G2ModSDK_*` 也不存在——`Saved/MCPPuerTSBridge/session.json`（19:09）是陈旧清单。**没有在线会话**，且启动 UE4.27 GUI 是重副作用；盘上已有同一批资产的 UAssetAPI dump，直接用它 |
| 子代理 | 派 3 个并行子代理：① 天赋/技能（`table_spell_data` + 枚举）② 配件（`Table_attach_data` 等）③ 装备（`table_EQ_info` 51 MB）。产物在 `tools/gameplay/decoded/`（23 个文件，不参与运行时） |
| 独立复核 | 另写 `tools/gameplay/verify_spot_check.py`，用**不同实现**回到原 dump 复核 10 项标量（max_level / gain / layer × 3 行）→ 0 失败。子代理结论不盲信 |
| 天赋接入 | `talents.json` 由解码结果重新生成（schema 1→2）：123 条（排除 row 124/125 两条 SDK 探针）、33 条单级、59 条带数值效果、64 条纯脚本效果（`effects: []`，不编数字）、6 条前置（如 65 需 5 满 3 级）。效果规则 `value_per_level × 等级`，负值为削减 |
| 效果落地 | `TalentModifiers` 只把 5 个有真实通道的键接到玩法：移速 / 近战伤害 / 枪伤 / 散布 / 换弹。其余 58 个键描述的是 MC 没有的 G2 系统（护盾、耐力、后坐、掉落率、隐蔽），映射过去等于发明机制，一律不接；`S19_ammo_max_gain` 需先改客户端同步 |
| 顺带修正 | 天赋名称 3 处（#21、#107、#122；#122 原作是「河童」而非「河城」）；`TalentScreen` tooltip 现在显示每级/当前数值、前置与「另有脚本效果」 |
| 测试 | 单测 **81** 项（`TalentRulesTest` 扩到 15 项）；GameTest **40** 项（新增「解码效果真的到达属性」「未满足前置被拒」） |
| 反向验证 | ① 禁用移速通道 → `the movement-speed talent did not reach the attribute (0.11 -> 0.11)` 精确失败；② 禁用前置检查 → `an unmet prerequisite must refuse with PREREQUISITE, got SPENT` 精确失败。均已恢复 |
| 验收 | `./gradlew build` ✅ 81/81；`./gradlew runGameTest` ✅ 40/40；均 `--rerun-tasks` 重跑 |
| 已解码但未接入 | 配件 109 行（8 槽真实为 laser/grip/**knife**/butt/mag/scope/muzzle/tripod——设计文档写的「charm」不存在，mag/grip 顺序也与文档相反）；装备 1516 行（666 件装备；**词条与套装在出货数据里全为空**，必须由 `table_gain_type_data` × `table_gain_type_random` 生成） |

### 待办（更新）

1. **P4 装备与搜刮**：装备表已解码，但词条/套装需要生成器；自建 6 槽、掉落表、4 类结构
2. **P5 经济与工作方块**：三货币读写、7 个工作方块
3. **配件**：109 行已解码，需设计 8 槽的装配与属性接入
4. **目视验收**：天赋界面、v0.2 美术（无显示会话）
5. 客户端 GameTest 基建（PLAN §7 决策 9 暂缓项）

## 2026-12-05 23:05 — 接入 owner 交付的美术 v0.2（8 张）+ 修复护甲穿戴一直显示原版铁甲

| 项 | 内容 |
| --- | --- |
| 输入 | `tools/assets/source/G2XMC-Pixel-Assets-v0.2.zip`（8 张 RGBA PNG + README），要求接入 |
| 送达校验 | 逐张校验 PNG 签名/尺寸/位深（8 张全部 8-bit RGBA，尺寸符合）；合并后与原包 **SHA-256 逐字节一致 8/8** |
| UV 校验 | 合并前把 6 张实体/护甲贴图与原版 26.2 客户端贴图做 8×8 占用网格比对：骷髅/蜘蛛/末影人 0 处不符、爬行者 1 处（原版一个孤立的 1 像素像点）、护甲腿部层 0 处不符；上身层仅头部分区为空，符合「无头盔」设计。用临时探针脚本做完即删 |
| 修掉的真缺陷 | 野战三件套的 `ArmorMaterial` 是 `ArmorMaterials.IRON`，其 `asset_id` = `minecraft:iron`，而 26.2 穿戴外观由 `Equippable.assetId → assets/<ns>/equipment/<id>.json → textures/entity/equipment/<layer>/<id>.png` 决定。**所以无论物品贴图怎么画，身上永远是原版铁甲**。现改为自建 `G2Items.FIELD_MATERIAL`（数值全部复用铁质，只换 asset id 为 `g2xmc:field`），并新增 `assets/g2xmc/equipment/field.json`（D44） |
| 新增测试 | 单测 `ArtAssetTest` 2 项（8 张贴图存在 + 尺寸；`equipment/field.json` 两层声明）。GameTest `fieldArmourResolvesToOurEquipmentAsset`（材质 + 三件物品的 `EQUIPPABLE.assetId` 都指向 `g2xmc:field`） |
| 反向验证 | ① 材质改回 `ArmorMaterials.IRON.assetId()` → GameTest 精确失败 `was minecraft:iron`；② 删掉 `ammo_press.png` → 单测精确失败 `missing merged texture`。两次均已恢复 |
| 踩到的坑（值得记） | 先想把「贴图文件存在」写进 GameTest，两次都失败：GameTest 的工作目录是 `run/gametest`，不是仓库根，相对路径 `src/main/resources/...` 解析不到；`ResourceManager` 也不按我传的 id 形式索引。结论：静态资源文件检查放单测（与 `ItemResourcesTest` 同模式），GameTest 只查注册表层面 |
| 发现但未处理 | `necromorph_arm.png`(16×32) 与 `necromorph_growth.png`(16×16) **没有被任何代码或模型引用**——它们是 v0.1 就交付的，为未来自定义肢体模型预留（D18 已决定暂不做程序化肢体）。已在美术清单里如实标注，不删除 |
| 验收 | `./gradlew build` ✅ 76 单测（新增 `ArtAssetTest` 2）；`./gradlew runGameTest` ✅ 38/38（"All 38 required tests passed"）；`--rerun-tasks` 强制重跑 |
| 未覆盖 | 无显示会话，**未在客户端目视**穿戴外观与 4 张新皮肤；README 提到的「潜行体眼睛是否叠了原版眼睛图层」需进游戏确认 |

### 待办（更新）

1. **目视验收**：客户端看野战三件套是否显示新贴图、4 张新皮肤正反面、潜行体眼睛
2. **P4 装备与搜刮**：物品注册管线、词条/套装/自建 6 槽、掉落表 + 品质、4 类结构
3. **P5 经济与工作方块**：三货币读写、7 个工作方块
4. **美术下一批**：`docs/美术资源清单-v0.1.md` §3 的 8 个弹种（16×16）、§4 的装备/工作方块
5. **天赋数值**：需解码 `spell_gain_type_value_per_LV` 与单级天赋名单
6. 客户端 GameTest 基建（PLAN §7 决策 9 暂缓项）

## 2026-12-05 22:50 — P3：六角色数据化 + 切换事务 + 天赋树（结构/裁决/界面）

| 项 | 内容 |
| --- | --- |
| 授权 | `docs/PLAN.md` §7（P0–P5，owner 选择全量）；P3 = 角色与技能树 |
| 交付 1：角色数据化 | 新增 `data/g2xmc/gameplay/characters.json`，六个原作角色齐全；`Characters` 改为从数据层构建，`applyPassive` 改为按 `passive` id 分派。技能伤害公式只写已解码的四条（aya/mmj/nue/res），ten/yuk 走文档通用兜底并标记 UNKNOWN |
| 交付 2：切换事务 | `CharacterSwitch.switchTo()`：校验 → 退还目标角色已投入技能点并清空其技能等级 → 写 active → 重刷被动/六维 → 下发 profile/combat/talent 三个包。战斗中禁止（`allowInCombat=false`），`/g2 character set` 走管理员路径 |
| 交付 3：天赋树 | `talents.json` 123 条（4 类 × 11 层；层 11 只有战斗/生存/辅助各 1 条，特殊类无层 11）；`TalentRules` 层解锁与 51 点自动节点；`TalentProgression` 服务端裁决；`TalentScreen` 像素网格界面 + `talent_sync` / `talent_spend` 双包；`/g2 talent list` 与 `spend` |
| 刻意不做 | 天赋的 `effect` 全为 `null`（`spell_gain_type_value_per_LV` 未解码）；「33 条只有 1 级」未标注是哪 33 条，全部保持 `max_level: 3`；nue/res/ten/yuk 的技能组与被动保持显式未定 |
| 顺带修正 | `applyStats` 的 AGI 由 +0.5%/点 改为文档的 +0.2%/点；STR 由固定 +0.5 改为「基础攻击 × 1.5%/点」（对齐 `详细设计` §2 与 §7.1） |
| 修掉的真缺陷 | 危险区域的倒计时原用 `gameTime` 绝对值，GameTest 关卡不推进 gameTime 导致**永不结算**；改为显式 tick 计数（D40）。这是本轮被测出来的，不是推测 |
| 测试 | 单测 **74** 项（新增 `CharacterDataTest` 8、`TalentRulesTest` 9）；GameTest **37** 项（新增切换被动、战斗中拒绝、退点、扣点、锁层/满级、危险区域 2 项） |
| 验收 | `./gradlew build` ✅ 74/74；`./gradlew runGameTest` ✅ 37/37（"All 37 required tests passed"） |
| 未覆盖 | 天赋界面只在代码层验证（无显示会话，未截图）；没有客户端 GameTest（PLAN §7 决策 9：接入 `fabric-client-gametest` 需改构建，暂缓） |

### 待办（更新）

1. **P4 装备与搜刮**：物品注册管线、词条/套装/自建 6 槽、掉落表 + 品质、4 类结构
2. **P5 经济与工作方块**：三货币读写、拆解/超市/仓库/洗点/护甲台/武器台/委托板
3. **美术**：`docs/美术资源清单-v0.1.md` 的 6 张待绘制（2 方块 + 4 尸变体皮肤），另 2 张护甲 asset 缺失
4. **天赋数值**：需解码 `spell_gain_type_value_per_LV` 与「33 条单级天赋」名单，才能把 `effect` 填上
5. 客户端 GameTest 基建（PLAN §7 决策 9 暂缓项）

## 2026-12-05 22:40 — 合并重绘像素资产（owner 交付）

| 项 | 内容 |
| --- | --- |
| 输入 | owner 提供 `G2XMC-Pixel-Assets.zip`（23 张 RGBA PNG + README），要求合并进模组 |
| 校验 | 逐张检查 PNG 签名/尺寸/位深：17 张物品 16×16、2 张方块 16×16、`necromorph` 64×64、`necromorph_growth` 16×16、`necromorph_arm` 16×32、`icon` 128×128，全部 8-bit RGBA |
| 合并 | `assets/g2xmc/` 覆盖到 `src/main/resources/assets/g2xmc/`；**23/23 与压缩包 SHA-256 逐字节一致**（合并后复查）。路径全部已存在，`items/`、`models/`、注册 id、贴图引用**无需改动** |
| 未覆盖 | `ammo_press` / `necro_spawner` 方块贴图与 4 张分族尸变体皮肤（`necromorph_skeleton` 等）不在包内，仍是旧占位图；野战三件套的穿戴贴图缺失，身上显示原版铁甲 |
| 打包卫生 | 原压缩包位于 `src/main/resources/`，会被打进 jar（`jar` 内证实存在）。已移至 `tools/assets/source/G2XMC-Pixel-Assets.zip` 保留溯源；重建后主 jar 不再包含它 |
| 防覆盖 | `tools/assets/gen_items.py` 增加 `HAND_DRAWN` 名单，默认**跳过**这 17 张物品与 2 张方块，只有 `--force` 才重绘；实跑验证两次哈希不变（输出 `generated 0 icons, skipped 17 hand-drawn`） |
| 美术清单 | 新增 `docs/美术资源清单-v0.1.md` 与 `tools/assets/make_art_handoff.py`（生成 `tools/assets/source/G2XMC-Art-Handoff-v0.2.zip`，含 8 张空白画布 + 需求说明） |
| 验收 | `./gradlew build` ✅（资源校验 `ItemResourcesTest` 通过） |

## 2026-12-05 21:15 — HUD 收尾：技能冷却镜像改按游戏刻计数

| 项 | 内容 |
| --- | --- |
| 选题 | 本轮优先级为「HUD 收尾 → 技能点消费 → Jigsaw 神印结构」。技能点消费（D26）与 Jigsaw 神印（D21/D33）均已交付，Jigsaw 剩余项要么卡 owner 观感决策（地基裙边）、要么是可选增强（四向侧翼）。HUD 一侧复查后仍有一处真实缺陷：冷却镜像用墙钟 |
| 根因 | 服务端 `SkillExecutor` 以 `Level#getGameTime()` 计量冷却，客户端 `SkillCooldownState` 却记录「到期毫秒」（`System.currentTimeMillis() + ticks × 50`）并按墙钟倒计时。两者在暂停时必然分叉 |
| 源码证据（26.2） | ① `Minecraft#tick` 只在 `!this.pause` 时调用 `level.tick()`（`Minecraft.java:1893-1904`）；② `IntegratedServer#tickServer` 在 `paused` 时走 `tickPaused()`，不 tick 任何 level（`IntegratedServer.java:146-159`）；③ `ClientLevel#tick`（`ClientLevel.java:302-307`）与 `ServerLevel#tick`（`ServerLevel.java:384`）都只在 `tickRateManager().runsNormally()` 时推进 gameTime |
| 实际表现 | 单人游戏按 Esc 暂停期间，服务端冷却冻结、HUD 倒计时继续走 → 恢复后 HUD 显示绿色「就绪」，施法被服务端以「冷却中」拒绝；系统时钟被校正（NTP / 手动改时间）会造成同样的偏差 |
| 修复 | ① 新增纯 record `skill/CooldownClock`（剩余 tick、秒数向上取整、过期保持 0）；② `SkillExecutor` 的「冷却中」消息与 `remainingCooldowns` 改用它换算（服务端与 HUD 口径统一）；③ `SkillCooldownState` 改为持 `CooldownClock`，由 `ClientTickEvents.END_LEVEL_TICK` 在 `runsNormally()` 时驱动递减，`ClientPlayConnectionEvents.DISCONNECT` 清空；④ `G2Hud` 无改动（`remainingSeconds(id)` 签名不变） |
| 有意取舍 | 不用「客户端 gameTime 差值」：`ClientLevel#setTimeFromServer` 会把时间同步到当前维度，跨维度时 gameTime 可能倒退或前跳，差值失真；自减计数只依赖「level tick 是否发生」。也不用 `END_CLIENT_TICK`：它注入 `Minecraft#tick` 的 RETURN，暂停菜单打开时照样触发 |
| 测试 | 新增 `CooldownClockTest` 6 项：1 tick 仍显示 1 秒（未过期绝不显示 0s）、向上取整边界（20/21/40 tick 与 4 个实际技能冷却 160/120/400/200）、过期为 0、递减到 0 后不再变负、暂停（不 tick）不消耗剩余时间、负数与 `Long.MAX_VALUE` 钳制 |
| 反向验证 | 把 `CooldownClock#remainingSeconds()` 改成向下取整 → `oneRemainingTickStillShowsOneSecond`（`expected: <1> but was: <0>`）与 `secondsRoundUp`（`expected: <2> but was: <1>`）精确失败；恢复后全绿 |
| 验收 | `./gradlew build` ✅ 52/52 单测（原 46）；`./gradlew runGameTest` ✅ 22/22；均为 `--rerun-tasks` 强制重跑，非缓存命中 |
| 未覆盖 | 客户端接线（`END_LEVEL_TICK` 驱动、`DISCONNECT` 清空）与 HUD 实际显示**未经显示会话目视**；GameTest 运行在逻辑服务端，无法驱动客户端 level tick，这一侧只有纯逻辑被单测覆盖。已记入 D37 |

### 待办（更新）

1. **技能还原 + 武器独立**：数据化里程碑已完成；剩余「按原作 3+2 布局重排技能组」「把其余枪械注册为物品」「技能 CD 真映射 / 效果逻辑还原」均需新授权与设计决策，不自行动手
2. 地基裙边：维持现状（owner 决定；残余边缘悬空见 D24 / D31）
3. 四向侧翼（可选增强，非缺陷）：核心另外两条边各加一个连接件，池不用改
4. 其余新玩法缺口（转化动画、魔界之石、DEX/INT 生效、装备词条）仍需 PLAN 授权，不自行动手
5. HUD 目视验收：本轮的冷却镜像改动需在有显示会话时确认「暂停后 HUD 仍显示剩余秒数」

## 2026-12-05 17:45 — 技能与武器数据化（PLAN 首个已授权里程碑）

| 项 | 内容 |
| --- | --- |
| 授权 | owner 提出「技能还原原作角色 + 武器从物品独立」，本轮明确「按默认口径做」并追加「数值要用比例转换」；`docs/PLAN.md` 已按 AGENTS §0 完成授权登记（Status: one milestone is authorized），§2–§6 记录需求 / 技术约束 / 验收标准，登记完成后才写玩法代码 |
| 事实基础 | 从 UAssetAPI dump 的 `Exports[0].Table.Data` 解出真实数值行（16:20 误把 `Exports[0].Data` 当行数据，才误判「数值未解码」）：`Table_gun_data` 10 行 × 40 字段、`table_spell_data` 123 行、`table_skill_CD` 6 行。UE 的 MCP 既不需要借，也不是运行时依赖 |
| 交付 | 见下（数据层 + 两张 JSON 定义表 + 运行时改造 + 10 项单测） |
| 验收 | `./gradlew build` ✅ 46/46 单测（新增 `GameplayDataTest` 10 项）；`./gradlew runGameTest` ✅ 22/22；均为新报告，非缓存命中 |
| 反向验证 | ① 临时把 `conversion.coefficients.damage` 0.016→0.017、`light_pistol.mc.damage` 6.0→6.5 → `GameplayDataTest` 精确失败 2 项（`expected 6.0 but was 6.5`、`expected 6.375 but was 6.5`）；② 把 `G2Items` 默认弹匣硬编码为 11 → `itemsAreRegistered` 精确失败于 `default magazine component must match the weapon definition`；两次恢复后 `build` / `runGameTest` 全绿 |

### 交付内容

1. **数据层（纯 JDK/Gson，无 Minecraft 类、无新第三方库、无 Mixin）**：`src/main/java/dev/g2xmc/data/` 新增 `GameplayData`（惰性加载 + `init()` fail-fast、schema 校验、不可变注册表）、`WeaponDefinition`、`SkillDefinition`。定义表放 `src/main/resources/data/g2xmc/gameplay/`，从 classpath 读取，jar 自包含；`G2xmc.onInitialize` 首行调 `GameplayData.init()`，表损坏时启动即报错。
2. **武器独立**：`weapons.json` 收录 9 把原作枪（第 10 行 PTRD/PTRS SDK 测试武器按计划书 §2 排除），每行同时保存解码原值（`gun_damage` / `shooting_delay` / `shooting_spread` / `shooting_range` / `reload_time` / `ammo_max`）与派生 MC 值。`GunItem` 只持有 `weaponId`，damage / range / magazine / reload / 射速 / 空弹匣冷却全部从定义读；`G2Items` 用定义的弹匣容量初始化 data component。物品退化为载体，调数值不再需要改物品代码。
3. **技能数据化**：`skills.json` 字段对齐 `table_spell_data`（id / name / owner / cooldown / cost / power / `spell_max_Lv` / 每级增益 / 解锁等级 / 技能点成本 / `source_asset`）；`reference` 段保存 `table_skill_CD` 6 档秒数 ×20 的 tick 换算与 aya（风 / 锤 / 护甲 3 个）、mmj（盾 / 剑 2 个）原作资产清单。`Skills` / `Characters` 从数据层构建，`Def` record 与 `of()` / `all()` / `magazine()` 签名不变 → HUD、命令、网络包零改动；仅增强既有 `SliceGameTest.itemsAreRegistered` 一条断言（物品容量与默认 stack 组件均取自定义），GameTest 总数仍为 22。
4. **比例转换口径（owner 明确要求）**：锚点 `light_pistol`（6.0 / 32 / 12 / 30t / 6t）对应原作 row 1（375 / 1600 / 12 / 2.5s / 0.2s），`mc = 锚点_mc × (原作 / 锚点原作)`；系数 damage ×0.016、range ×0.02、reload ×12、fire ×30，计数 1:1，1 s = 20 tick，tick 值 half-up（`Math.round`）。锚点回算精确得回 6.0 / 32 / 12 / 30 / 6，可玩物品数值不变。
5. **不臆造**：`table_skill_CD` 无可读 `character_type`，不把任何一行映射到具体技能，运行时 4 个冷却保持 160 / 120 / 400 / 200；原作效果逻辑在蓝图字节码、未解码；`spread` / `noise` 无运行时通道，沿用锚点值。9 把枪只交定义表、不注册为物品（M1 计划书「先 3 种」）；技能组不改 3+2 布局（会动存档 / 键位 / 测试）；模型与动画暂缓；不做 datapack 热重载。

### 本轮修掉的一处不一致

初版 JSON 的 `ar` / `rf` / `lmg` / `revolve` 射速按向偶取整写为 4 / 22 / 4 / 4，而守护公式的单测按 `Math.round` 重算 0.15s×30 = 4.5→5、0.75s×30 = 22.5→23，首次 `build` 精确失败于 `ar fire rate ticks ==> expected: <5> but was: <4>`。统一到 half-up（5 / 23 / 5 / 5），并在 `weapons.json#conversion.rounding` 显式登记取整规则；`conversion.note` 同时澄清 `shooting_spread` 有原作列但运行时无通道、仅作溯源。

### 已知限制

- 定义表在 `ModInitializer` 一次性加载，不支持 datapack 覆盖 / 热重载。
- 原作技能效果逻辑仍在蓝图字节码中；本轮只还原「表结构 + 数值溯源」，不改任何效果。
- 运行时数值仍是切片口径，只有 `light_pistol` 作为物品存在；其余 8 把枪的定义尚未接入运行时。

### 待办（更新）

1. **技能还原 + 武器独立**：数据化里程碑已完成；剩余「按原作 3+2 布局重排技能组」「把其余枪械注册为物品」「技能 CD 真映射 / 效果逻辑还原」均需新授权与设计决策，不自行动手
2. 地基裙边：维持现状（owner 决定；残余边缘悬空见 D24 / D31）
3. 四向侧翼（可选增强，非缺陷）：核心另外两条边各加一个连接件，池不用改
4. 其余新玩法缺口（转化动画、魔界之石、DEX/INT 生效、装备词条）仍需 PLAN 授权，不自行动手

## 2026-12-05 16:20 — 收尾验证 / 提交 + 登记「技能与武器还原」需求

| 项 | 内容 |
| --- | --- |
| 本轮动作 | 16:05 的 `SummonClock` 一轮当时只写了代码与文档、**未提交也未实测**。本轮强制重跑验收后收尾：`ce9acc1` |
| 实测 | `./gradlew test --rerun-tasks` ✅ 36/36（报告 16:18:41）；`./gradlew runGameTest` ✅ 22/22（报告 16:19:06）。均为新报告，非缓存命中 |
| 一致性 | DECISIONS 35 条 = 35 行索引，编号 1–35 连续，锚点全匹配 |

### 已授权但本轮未动的需求（owner 于 15:xx 提出）

> 「技能需要更加还原原版 G2 的角色。以及武器需要从物品中独立出来，同样是为了追求还原 G2」

**已核实的原作证据**（`/d/G2Depart_ModVersion`，只读调研，未改本仓库）：

| 项 | 证据 | 结论 |
| --- | --- | --- |
| aya 技能资产 | `research/PTRD/core-reference/.../00_char_bp/0_skill_aya/` 仅 3 个蓝图：`BP_S_96_armor`、`BP_S_96_hammer`、`BP_skill_aya_wind_attach` | 原作是**风 / 锤 / 护甲**三系，现有「疾风突进 + 风刃」不对 |
| mmj 技能资产 | `1_skill_mmj/` 仅 2 个：`BP_MMJ_shield`、`BP_MMJ_sword` | 原作是**盾 / 剑**，现有「铁壁 + 盾击」只对一半 |
| 技能数值表 | `table_spell_data`（含 `spell_max_Lv`、`spell_gain_type_value_per_LV`）、`table_skill_CD` | 表存在，但**效果逻辑在蓝图字节码、数值行在 UE dump 里未解码** |
| 枪械表 | `Table_gun_data`（40 字段）+ 9 个枪械蓝图（AR / camera / LMG / pistal_heavy / light / Revolve / RF / SMG / shougun） | 结构可作 schema，**数值行同样未解码** |
| 现有实现 | `GunItem` 把 damage/range/magazine/reload 写在 Java 构造参数里；`Skills` 4 个技能效果硬编码 | 确实没有「武器」这一层，也没有数据驱动 |

**本轮未写玩法代码的三个硬约束**（不是遗漏，是契约要求）：

1. `docs/PLAN.md` 仍是 placeholder，明文规定「未获下一阶段授权前只允许工具 / 构建 / 文档 / 基建」；AGENTS §0 同样要求 placeholder 时停止写 gameplay code。PLAN.md 还要求授权后先把具体需求登记进 §2/§6 再开工。
2. 上一轮就「技能口径」「武器形态」各提了 3 个选项待选，因 429 频率限制中断、未获答复；无人值守自动化不宜代替 owner 定大方向。
3. 原作数值未解码，**真数值还原没有事实基础**，只能做结构/口径还原。

**采用的默认口径（如 owner 无异议，下一轮即按此执行）**：

- **技能**：抽成 JSON 数据驱动，字段对齐原作表（`id` / 所属角色 / 冷却 / 消耗 / 伤害系数 / `spell_max_Lv` / 每级增益 / 解锁等级 / 技能点成本）；技能组按原作资产清单对齐（aya 风·锤·护甲、mmj 盾·剑），**现有 4 个技能的数值沿用、不臆造新效果**。
- **武器**：新增独立 JSON 武器定义表（damage / range / magazine / reload / fireRate / spread / noise / ammoType，字段参考 `Table_gun_data`），`GunItem` 只持有 `weaponId` 并从注册表读数值，**物品退化为载体**；数值沿用现有构造参数。
- 两者共用同一套「数据定义 + 注册表 + 引用」模式，配单测锁 JSON 完整性与引用一致性；不改版本号、不加第三方库、不碰渲染。

**触发条件**：owner 一句确认（或直接说「按默认口径做」）→ 先把需求写进 `docs/PLAN.md` §2/§6 完成授权登记 → 再写代码。

### 待办（更新）

1. **技能还原 + 武器独立**：已授权、口径待确认（见上）；确认后先更新 `PLAN.md` 再动手
2. 地基裙边：维持现状（owner 决定；残余边缘悬空见 D24/D31）
3. 四向侧翼（可选增强，非缺陷）：核心另外两条边各加一个连接件，池不用改
4. 其余新玩法缺口（转化动画、魔界之石、DEX/INT 生效、装备词条）仍需 PLAN 授权，不自行动手

## 2026-12-05 16:05 — 神印召唤计时单位错位（快 20 倍）

| 项 | 内容 |
| --- | --- |
| 选题 | 待办 1（地基裙边）卡 owner 观感决策、待办 2（四向侧翼）属可选增强、待办 3 需 PLAN 授权；本轮取无头可验证的真实缺陷：神印召唤节奏与设计差 20 倍 |
| 根因 | `MarkerBlockEntity.tick()` 里是 `if (--secondsUntilSummon > 0) return;`，而 `MarkerBlock#getTicker` 让该方法**每游戏刻**调用一次。字段与 `MarkerCooldowns.nextDelaySeconds` 的单位都是**秒**（设计文档 `docs/详细设计-神印与转化-v0.1.md` 与 D16 都写明 `summon_timer` 存秒） |
| 实际表现 | 成功召唤的「20–60 分钟」变成 **60–180 秒**，失败重试的「1 分钟」变成 **3 秒**；上限 8 只的队伍在 1 分钟内即可堆满，站点压力远超设计 |
| 为什么单测没抓到 | `MarkerCooldowns` 是纯函数且断言正确（1200–3600 秒），单测全绿；错的是**消费方**把 tick 当秒——规则对、单位错，只有驱动真实 `tick()` 才暴露 |
| 修复 | 新增纯类 `world/SummonClock`（秒计数 + 亚秒 tick 计数，过期只报一次，直到 `reset`）；`MarkerBlockEntity` 改持 `SummonClock`，每 tick 调 `tick()` 但每 20 tick 才减 1 秒；`summon_timer` 存档键与单位（秒）不变，无需迁移 |
| 有意取舍 | 亚秒余量不入存档，区块重载最多提前/推迟 1 秒；不改成「以 tick 存盘」，否则旧存档的 1200 会反向变成 60 秒 |
| 新增测试 | 单测 `SummonClockTest` 5 项（19/20/40 tick 边界、1 分钟 = 1200 tick、20 分钟 = 24000 tick 且只触发一次、过期不重复触发、reset 丢弃亚秒余量）；GameTest `markerSummonTimerAdvancesInSecondsNotTicks` 驱动真实 `MarkerBlockEntity#tick()`（19 tick 不减、20 tick 减 1、40 tick 减 2） |
| 反向验证 | 把 `SummonClock#tick()` 的 20-tick 门槛去掉（改回每 tick 减秒）→ 该 GameTest 精确失败于 `SliceGameTest.java:471`（"the timer lost a second after only 19 ticks"）；恢复后全绿 |
| 未覆盖 | 真实世界中「20 分钟后是否真的召唤」需挂机 20 分钟，未实机计时；本次只断言计时速率与纯规则 |
| 验收 | `./gradlew build` ✅ 36/36 单测（原 31）；`./gradlew runGameTest` ✅ 22/22（原 21） |

### 待办（更新）

1. 地基裙边：维持现状（owner 决定；残余边缘悬空见 D24/D31）
2. 四向侧翼（可选增强，非缺陷）：核心另外两条边各加一个连接件，池不用改
3. 新玩法缺口（转化动画、魔界之石、DEX/INT 生效）仍需 PLAN 授权，不自行动手

> 本轮之后，「无头可做且免授权」的缺陷类工作再次收敛到零；剩余项都需要 owner 或 PLAN 决策。

## 2026-12-05 15:08 — 技能冷却的生命周期：重连补发 + 关服清空

| 项 | 内容 |
| --- | --- |
| 选题 | 待办 1 卡在 owner 观感决策，待办 2/3 已完成，待办 4（四向侧翼）属可选增强。本轮取「HUD 收尾」里可无头验证的一处不一致：服务端冷却表在重连后仍生效，客户端镜像是空的 → HUD 显示绿色「就绪」，施法却被拒「冷却中」 |
| 根因 | `SkillExecutor.COOLDOWNS` 以玩家 UUID 为键，只在施法成功时写入，**没有任何移除路径**：断线不清、存档结束不清、关服也不清。客户端 `SkillCooldownState` 每次连接都是空表，且从不查询服务端 |
| 修复 1 | 新增 `SkillExecutor.remainingCooldowns(player)`（只返回当前角色技能中仍在冷却的项，单位 tick）与 `syncCooldowns(player)`；`G2Events` 的 JOIN 在 `ProfileSync.send` 之后补发，HUD 重连后即与服务端一致 |
| 修复 2 | 新增 `ServerState.init()` 监听 Fabric `SERVER_STOPPED`（`MinecraftServer#stopServer` 的 TAIL），统一清空三张服务器级静态表（`MarkerRegistry` / `BossBars` / `SkillExecutor`），并打一行带计数的 INFO |
| 顺带否证 | 本轮原本假设「关服不调用 `BlockEntity#setRemoved`，印记表会跨存档泄漏」。实测**否证**：dev server 下 1 个 `/setblock` 印记 + 世界自带自然印记，关服日志为 10 次 register 对 10 次 unregister、`dropped 0 markers`；带 `g2_boss` 的尸变体同样在实体卸载路径被清（`dropped 0 boss bars`）。真正残留的只有技能冷却表（最终关服 `dropped 2 skill cooldown holders`）。所以 `ServerState` 是「三张表的显式生命周期声明」，不是修一个已存在的印记泄漏——这条结论写进 D34，避免下一轮重复调查 |
| 测试 | 新增 4 项 GameTest：`markerStateDoesNotOutliveTheServer`、`bossBarStateDoesNotOutliveTheServer`、`skillCooldownsDoNotOutliveTheServer`、`joinResyncsLiveCooldowns`（空集合、冷却项带正 tick、就绪项不入列，三条互相约束，避免空转） |
| 反向验证 | 把 `reset` 的三行清空改成 `= 0` → 前三条精确失败（`marker survived the server stop…` / `bar survived…` / `cooldown survived…`），恢复后全绿 |
| 实机验证 | `runServer` + RCON：`setblock` 放印记、`summon g2xmc:necromorph {Tags:["g2_boss"]}`、`/stop`；日志出现 `server stopped: dropped …`，计数与临时探针的 register/unregister 一致 |
| 未覆盖 | JOIN 钩子的**调用点**（`syncCooldowns` 那行）没有 GameTest，只断言了「该发什么」；不过发送时机与既有的 `ProfileSync.send`（D29）完全相同 |
| 验收 | `./gradlew build` ✅ 31/31 单测；`./gradlew runGameTest` ✅ 21/21（原 17） |

### 待办（更新）

1. 地基裙边：维持现状（owner 决定；残余边缘悬空见 D24/D31）
2. 四向侧翼（可选增强，非缺陷）：核心另外两条边各加一个连接件，池不用改
3. 新玩法缺口（转化动画、魔界之石、DEX/INT 生效）仍需 PLAN 授权，不自行动手

## 2026-12-05 14:55 — 神印多片段化（侧翼变体）+ 离线等距渲染

| 项 | 内容 |
| --- | --- |
| 结构 | 核心 7×4×7 + 两种侧翼 4×3×5；三个维度结构 JSON 的 `size: 1 → 2`（核心 depth 0，侧翼 depth 1） |
| 连接件 | 核心在 `(0,1,3)` / `(6,1,3)` 各挂一个 `g2xmc:marker/side`（`west_up` / `east_up`，`final_state: air`）；侧翼在自身 `(3,1,2)` 挂一个同名连接件，但 `target/pool = minecraft:empty` |
| 为什么侧翼必须指向 empty | `JigsawBlock.canAttach` **只比较** `source.target == target.name`，不反向校验。侧翼若沿用 `g2xmc:marker/side` 作为 target，depth-2 时会在侧翼上再长一层侧翼 |
| 侧翼变体 | `side_spawner`（1 个 `necro_spawner`，权重 3）/ `side_cache`（1 个战利品箱 `chests/stronghold_corridor`，权重 2）；池 `g2xmc:marker/side`，fallback `minecraft:empty` |
| 为什么不用 `minecraft:vault` | 本 mod 没有试炼钥匙类物品，vault 无法开启，奖励等于死的；改用战利品箱保留「宝库变体」的意图（D33） |
| 调试路径 | `MarkerStructures.build` 改调 `JigsawPlacement.generateJigsaw(startPool, g2xmc:marker/root, MAX_DEPTH=2, center, keepJigsaws=false)`——与 `/place jigsaw` 同一装配入口。旧的手工 `placeInWorld` 不应用 `JigsawReplacementProcessor`，会把 jigsaw 方块留在世界里 |
| 坑 1 | `StructurePoolElement.getGroundLevelDelta()` 在 26.2 返回 **1**（不是 0），`JigsawPlacement` 据此把整段下移一格 → 锚点必须放在**柱底**（`center`）而不是基座层，基座才仍落在 `center.below()` |
| 坑 2 | 生成器 `put()` 原先允许同坐标多条记录（锚点覆盖基座），模板里出现重复坐标 → 改为「一坐标一条目、后写覆盖」，单测锁唯一性 |
| 实测（种子 `g2xmc-wings`，3 处） | 每处 **111 基座**（49 + 31 + 31 = 核心 + 两侧翼）、3 柱、3–4 刷怪笼、1–3 箱、**残留 jigsaw = 0**；侧翼随机落在 ±X 或 ±Z（核心整体随机旋转） |
| 视觉抽查 | 新增 `tools/render_site.py`：从 `run/server` 存档离线渲染等距 PNG（painter 算法 + 只画暴露面 + 默认隐藏植被）。三处站点肉眼确认：侧翼与基座同层、贴地、开口朝基座，无悬空 |
| 渲染器踩坑 | `UNKNOWN` 原为单个三元组，被 `top, left, right = ...` 当三次元组解包成整数，`bytes(204)` 每次往缓冲区尾部追加 204 个零字节 → PNG 下半截全黑。改为三元组的三元组 |
| 验收 | `./gradlew build` ✅ 31/31 单测；`./gradlew runGameTest` ✅ 17/17（含并行会话新增的 2 项血条测试） |

### 待办（更新）

1. 地基裙边：维持现状（owner 决定；残余边缘悬空见 D24/D31）
2. ~~jigsaw 连接件扩增~~ ✅ 本轮完成（D33）
3. ~~视觉抽查~~ ✅ 本轮以离线渲染替代（`tools/render_site.py`）
4. 若要「四向侧翼」，在核心另外两条边各加一个连接件即可，池无需改动

## 2026-12-05 14:25 — 首领血条生命周期：区块重载丢失 + 卸载残留

| 项 | 内容 |
| --- | --- |
| 选题依据 | 待办 1–3 分别卡在 owner 决策与显示会话；本轮取无头可验证的真实缺陷——12-04 已知缺口 3「首领在区块重载后丢 BossBar」 |
| 根因 1 | `BossBars.TRACKED` 是**实例级**信息。区块重载或服务器重启后实体由 NBT 重建，`g2_boss` 标签还在、跟踪表不在，血条永久消失（重载后不会再调用 `makeBoss`） |
| 根因 2 | 区块卸载走 `Entity#setRemoved(UNLOADED_TO_CHUNK)`（`.dev-sources/.../PersistentEntitySectionManager.java:224`），**不调用 `Entity#remove`**，`NecromorphEntity.remove` 里的血条清理不执行 → `BARS` 残留、玩家屏幕上的血条冻结且无人更新 |
| 根因 3 | `update` 只遍历 `level.players()` 剔除越界玩家，跨维度传送的玩家不在该列表里，永远不会被移出血条 |
| 修复 | `BossBars.init()` 注册 Fabric 官方 `ServerEntityEvents.ENTITY_LOAD` / `ENTITY_UNLOAD`（非 Mixin）：载入时按 `g2_boss` 标签重建跟踪并立即 `update`，卸载时清 `TRACKED` 与 `BARS`；`tick` 清扫改为调用 `remove(uuid)`，覆盖不重写 `Entity#remove` 的骷髅/蜘蛛/苦力怕/末影人体；`update` 改为遍历 `bar.getPlayers()` 副本，剔除「跨维度或超 48 格」的观众 |
| 测试 | 新增 2 项 GameTest：`bossBarComesBackAfterChunkReload`（首领生成 → 近距离玩家在条上 → UNLOAD 清条 → LOAD 重建并重新显示）、`bossBarIsDroppedWhenTheBossDies`（骷髅体首领 `discard` 后由 tick 清扫清条，守卫「只靠 `NecromorphEntity.remove` 会漏」） |
| 反向验证 | 注释掉 `BossBars.init()` → `bossBarComesBackAfterChunkReload` 精确失败于「bar survived the unload」断言（`SliceGameTest.java:380`）；恢复后全绿，确认测试非空转 |
| 验收 | `./gradlew build` ✅ 26/26 单测；`./gradlew runGameTest` ✅ 17/17（原 15） |
| 未验证 | 客户端目视（无显示会话）；本条只改服务端血条归属，不涉及渲染路径 |

### 待办（承接 13:52）

1. 边缘悬空：模板地基裙边 —— **需 owner 决策**（会改变所有落点观感）
2. jigsaw 连接件扩增 —— **需 owner 确认**
3. 视觉截图 —— 缺显示会话

> 本轮之后，无头可做且不需要授权的质量项（血条生命周期）已收敛。其余缺口要么是新玩法
> （转化动画、魔界之石道具、DEX/INT 生效）需 PLAN 授权，要么卡在观感决策，不再自行展开。

## 2026-12-05 13:52 — DECISIONS.md 按编号补全 + 路径约定对齐

| 项 | 内容 |
| --- | --- |
| 现状 | `DECISIONS.md` 在**仓库根目录**（不是 `docs/`），D1–D24 齐全且编号连续——上一轮报告的「文件不存在」是只查了 `docs/` 导致的误判，已更正 |
| 缺口 1 | D20 之后有一批**仍在生效**的决策从未编号：HUD 方案、技能点解锁、物品 `items/*.json` 定义、铸造机交互、档案下发、核心块计时 |
| 缺口 2 | D10 / D11 / D13 已被实现推翻，但原文没有「已取代」标记，读起来像仍有效的指引；D2 亦然 |
| 缺口 3 | D24 末尾的「未决：是否改 `beard_box`」在 13:32 已有结论，未回填 |
| 补齐 | 新增 **D25–D31**（HUD 走 Fabric API、技能点解锁、物品 `items/` 定义、铸造机右键、`profile_sync`、最底层核心计时、保持 `beard_thin`）；D2/D10/D11/D13 加 `状态：已取代 → Dxx` 状态行（**保留原文不重写**，符合「编号只增不改」）；D24 未决项关闭并指向 D31 |
| 索引 | 文件顶部新增 31 行索引表（编号 / 日期 / 主题 / 状态），可定位与统计 |
| 约定修正 | `AGENTS.md` §10 原写 `docs/DECISIONS.md`，但 `README.md`、`CONTRIBUTING.md`、`docs/README.md` 三处都指向根目录 → 统一为根目录，并补两条规则：编号只增不改、被推翻的条目保留原文只标注取代关系 |
| 顺带修正 | `CHANGELOG` 写「顶部核心方块才驱动召唤计时」，与实现不符（`MarkerBlockEntity.isCore` 判定的是柱体**最底层**，上方两块为装饰）→ 改为「只有最底层核心方块」 |
| 一致性校验 | 脚本核对：正文 31 条 = 索引 31 行，编号 1–31 连续，每条都有「日期 / 决策」字段，取代引用（D12/D21/D25/D26/D31）均存在 |
| 验收 | `./gradlew build` ✅ 26/26 单测（本轮仅文档，仍跑一次确认未破坏资源） |

### 待办（承接 13:32）

1. 边缘悬空：模板地基裙边 —— 需 owner 决策（会改变所有落点观感）
2. jigsaw 连接件扩增 —— 需 owner 确认
3. 视觉截图 —— 缺显示会话

## 2026-12-05 13:32 — terrain_adaptation A/B：`beard_box` 否决（源码判据 + 实测）

| 项 | 内容 |
| --- | --- |
| 检验目标 | 待办 1：换 `beard_box` 能否消除坡地边缘悬空 |
| 源码判据 | `Beardifier.compute`（`.dev-sources/minecraft/common/net/minecraft/world/level/levelgen/Beardifier.java:133`）：`BEARD_THIN` 取 `dy = blockY - groundY`，`BEARD_BOX` 取 `dy = \|blockY - groundY\|`；核为对称的 `exp(-d²/16)`，`value` 项两者都用 `dyToGround` → **地面及以下的贡献逐位相同** |
| 数值复核 | 按同公式复算 4 个水平偏移（脚下/边/角/12 格外）× 深度 1–10：`delta = 0.000000` 恒成立；平台上方（y > box.maxY）box 的挖空量是 thin 的 3–4 倍（`-0.188` vs `-0.051`） |
| 结论 | 悬空发生在基座**以下**，box 对同一深度给出完全相同的填充 → 结构上不可能修好悬空；它只会把 12 格半径内的地表与植被削得更狠。原版所有地表结构（村庄/前哨/沼泽小屋/搁浅沉船/废墟）都用 `beard_thin`，`beard_box` 只有远古城市一例 |
| 实测（种子 `g2xmc-marker-ab`） | 8 个落点全部 `spread=0`（49 根基座柱各自贴地）；环剖面 1/2/4 格落差 `0.0`（1 处 `1.0`）→ thin 已经把 7×7 平台周边压平，box 无可改进空间 |
| 代码改动 | **不改 JSON**。新增 `MarkerStructureJsonTest.markerKeepsBeardThinTerrainAdaptation`（3 个维度参数化）锁定选择，把上面的判据与实测写进 javadoc，避免下一轮重复此实验 |
| 工具 | `check_marker_sites.py` 增加 `ring_drop`（平台外 1/2/4 格环剖面）；`dev_rcon.py` 读超时改为环境变量 `G2_RCON_TIMEOUT`（默认 180s；原 20s 会让 `/locate` 报 `connection closed`） |
| 验收 | `./gradlew build` ✅ 26/26 单测；`./gradlew runGameTest` ✅ 15/15 |

### 待办（更新）

1. 边缘悬空仍存在：本种子 0/8，上一世界 2/8（落差 2 与 5，后者仅一个角）。唯一可靠解法是模板向下加 1–3 层地基裙边，但会改变**所有**落点（平地也会多出一圈可见基座）→ **需 owner 决策**
2. jigsaw 连接件扩增（侧翼刷怪笼/宝库变体）—— 设计文档未明确要求，**需 owner 确认**
3. 视觉截图 —— 仍缺显示会话；离线抽样（`ring_drop` + `spread` + `volume_hard`）已能覆盖几何问题

## 2026-12-05 13:20 — 模板清空体积 + 8 处落点抽样

### 实测发现：平台上方未清空

| 项 | 内容 |
| --- | --- |
| 现象 | 白桦林落点（`[-11760,11696]`）平台内残留 4 个 `birch_leaves`；另一处残留 `wildflowers` |
| 根因 | 模板只写了 55 个结构方块，**没有写空气**；`StructureTemplate.placeInWorld` 只清除列表里出现的方块，原版模板靠空气条目清场，我们的模板没有 |
| 修复 | `gen_marker_template.py` 增加「7×3×7 体积内除结构方块外全部写 `minecraft:air`」→ 141 个空气条目，模板 55 → **196** 个方块；重新生成 `marker.nbt`（722 B） |
| 连带 | `MarkerStructures.build` 也因此恢复「就地建神印会清空平台」的行为（D23 曾提到该行为丢失） |
| 单测 | `MarkerTemplateTest`：块数 55→196，新增 `footprintAboveThePlatformIsClearedToAir`（角落必须是空气、空气恰好 141、柱心仍是 `g2xmc:marker`） |
| 验证 | 新模板下 3 个新样本 `volume_hard=0`（含 `dark_forest`），旧模板的白桦林样本仍是 4 |

### 8 处落点抽样（离线，`tools/check_marker_sites.py`）

| 落点 | 群系 | 基座 y | 基座下地形 | 落差 | 体积内硬残留 |
| --- | --- | --- | --- | --- | --- |
| `[240,96]` | snowy_plains | 103 | 102（泥土 ×49） | 0 | 0 |
| `[11584,11616]` | birch_forest | 65 | 64（泥土） | 0 | 0 |
| `[-11760,11696]`（旧模板） | birch_forest | 65 | 64（泥土） | 0 | **4（树叶）** |
| `[11824,-12096]` | snowy_plains | 66 | 60–65（石头） | **5** | 0 |
| `[-12368,-12752]` | savanna | 63 | 62（泥土） | 0 | 0 |
| `[39744,39808]` | mushroom_fields | 69 | 68（泥土） | 0 | 0 |
| `[-30576,29744]` | plains | 70 | 67–69（草/石/土） | 2 | 0 |
| `[19376,-20176]` | dark_forest | 63 | 62（泥土） | 0 | 0 |

- 全部 8 处：`structure start` 存在、49 基座 + 3 核心 + 2 刷怪笼 + 1 箱，群系**均为陆地**（无海洋/河流）
- 6/8 完美贴合（落差 0）；2 处边缘悬空（落差 2 与 5，最大那处只是**一个角**越过 5 格落差，其余 48 列贴地）
- 结论：基座不埋山体（无地形高于基座）；边缘悬空是 `beard_thin` 在坡地的固有限制（原版村庄同样如此），暂不改 terrain_adaptation

### 验收

- `./gradlew build` ✅ 23/23 单测
- `./gradlew runGameTest` ✅ 15/15

### 待办

1. 边缘悬空：可试 `terrain_adaptation: beard_box`（仅主世界）做 A/B；改动会影响地形填充量，需先确认下界/末地不受影响
2. jigsaw 连接件扩增（侧翼刷怪笼/宝库变体）——设计文档未明确要求，**需 owner 确认后再做**
3. 视觉截图仍缺显示会话；现有离线抽样可作为替代手段

## 2026-12-05 13:10 — 清理程序化结构 + 落点实测复核

### 清理（D21 遗留）

| 项 | 内容 |
| --- | --- |
| 删除 | `world/structure/MarkerStructure.java`（程序化 `Structure` + `MarkerPiece`）、`G2Structures.java`（`g2xmc:marker` 的 `StructureType` 与 `StructurePieceType` 注册） |
| 入口 | `G2xmc.onInitialize` 移除 `G2Structures.init()`；`world/structure` 包已空，整目录删除 |
| 影响 | 无数据引用该类型（三个维度都已是 `minecraft:jigsaw`），删除后启动无解析错误，GameTest 全绿 |

### 调试路径与 worldgen 合并

| 项 | 内容 |
| --- | --- |
| 问题 | `MarkerStructures.build` 是**第二套手写布局**：几何与模板一致，但刷怪笼用原版 `minecraft:spawner`（且 `setEntityId` 会把尸变体退化成基础僵尸体），箱子是手填物品而非战利品表 |
| 改动 | `MarkerStructures.build` 改为取 `g2xmc:marker/marker` 模板并 `placeInWorld`（`origin = center.below().offset(-3, 0, -3)`，因为柱心在模板局部 `(3, 1..3, 3)`），保留「立即生成 2 个守卫」的调试行为 |
| 收益 | `/g2 marker`、dev demo、3 个转化 GameTest 现在跑的就是 worldgen 的真实布局；布局改动只改模板一处 |
| 新增测试 | `SliceGameTest.markerBuilderPlacesTheWorldgenTemplate`：断言 49 基座 / 3 核心 / 2 `necro_spawner` / 1 箱，且箱子仍带战利品表（手填物品会退化成没有 loot table） |

### 真实世界落点实测（待办 4）

| 项 | 结果 |
| --- | --- |
| 环境 | 无头 `./gradlew runServer` + RCON（新增 `tools/dev_rcon.py`） |
| `/locate` | `g2xmc:marker_overworld` → `[240, ~, 96]`，258 格；同点最近海洋 1493 格外 |
| 海洋处反查 | 站在 `[-992, 70, 800]`（`locate biome minecraft:ocean` 结果）→ 最近神印 1936 格，说明海洋候选确实被跳过（旧标签下应在数百格内） |
| 区块生成 | `forceload` 目标区块后离线解析 `r.0.0.mca`（`tools/inspect_chunk.py`）：chunk 15,6 含 `structures.starts.g2xmc:marker_overworld`；跨 chunk 14,6 + 15,6 共 **54 个 g2xmc 方块**（49 基座 + 3 核心 + 2 刷怪笼）+ 1 箱，随旋转落到 `CCW90` 变体 |
| 地形贴合（离线） | 基座层 y=103，49 根柱子下方 y=102 **全部是泥土**，高度差 0 → 该样本无悬空、无埋山 |
| 群系 | 落点 section 群系 `minecraft:snowy_plains`（陆地）；附近洞穴群系出现在 y=48–63，不影响地表判断 |
| 未验证 | 视觉确认（截图）仍缺显示会话；样本仅 1 个群系，山地/沙漠/海滩未采样 |

### 新工具

- `tools/dev_rcon.py`：标准库 RCON 客户端，`python tools/dev_rcon.py "<cmd>" ...` 逐条执行并打印响应
- `tools/inspect_chunk.py`：离线解析 `.mca`，输出 structure starts、`g2xmc:*` 方块坐标与 section 群系
- `docs/TOOLING.md` 记录：把命令直接 pipe 进 `./gradlew runServer` 无效（命令在命令源可用前被消费，全部报 "unexpected error"），必须走 RCON

### 验收

- `./gradlew build` ✅ 22/22 单测
- `./gradlew runGameTest` ✅ 15/15

### 待办

1. 地形贴合：补采样山地/沙漠/海滩各 1 处（用 `forceload` + `inspect_chunk.py`，无头可做）；视觉截图仍需显示会话
2. jigsaw 连接件扩增（侧翼刷怪笼/宝库变体）——设计文档未明确要求，**需 owner 确认后再做**

## 2026-12-05 12:47 — 神印限定陆地群系

| 项 | 内容 |
| --- | --- |
| 问题 | `marker_overworld` 的 `biomes` 是 `#minecraft:is_overworld`，该标签含 **9 个海洋 + 2 个河流**，神印会生成在海底/河床 |
| 方案 | 新增 `data/g2xmc/tags/worldgen/biome/marker_land.json`：6 个原版陆地类标签（forest/taiga/jungle/badlands/hill/mountain）+ 14 个点名群系，共覆盖 **40** 个群系；结构 JSON 改指 `#g2xmc:marker_land` |
| 刻意排除 | 9 个海洋、2 个河流、3 个洞穴（dripstone/lush/sulfur_caves）、deep_dark。洞穴群系非地表群系，投影到 `WORLD_SURFACE_WG` 后观感错乱 |
| 组合标签优先 | 用 `#minecraft:is_forest` 等组合标签而非逐条枚举，原版给这些类别新增群系时不会漏掉 |
| 单测 | `MarkerStructureJsonTest.overworldMarkerIsRestrictedToLandBiomes`：锁定标签引用、禁止水体/洞穴条目、要求含 plains 与 forest |
| GameTest | `overworldMarkerOnlyAcceptsLandBiomes`：用真实注册表解析 `structure.biomes()`，11 个水体群系必须拒绝，plains/forest/beach/savanna 必须接受 |
| 反向验证 | 临时把 `biomes` 改回 `#minecraft:is_overworld` → 该 GameTest 精确失败（`should be #g2xmc:marker_land, was ... minecraft:is_overworld`），证明断言非空转；已恢复 |
| 断言可读性 | 改用 `helper.assertTrue/assertFalse`（`GameTestAssertException`），失败原因进测试报告，不再是 `null` |
| 验收 | `./gradlew build` ✅ 22/22 单测；`./gradlew runGameTest` ✅ 14/14 |
| 未验证 | 陆地落点的**视觉**贴合（悬空/埋山体）仍待实机截图；海洋排除只在注册表级验证，未在新的真实世界跑 `/locate` 复核 |

## 2026-12-05 01:30 — 仓库规范化 + 收尾完善

### 代码完善

| 项 | 内容 |
| --- | --- |
| 弹药反馈 | 开枪/换弹走动作栏（`sendOverlayMessage`），不再只刷聊天栏 |
| 神印计时规则抽纯函数 | `MarkerCooldowns.nextDelaySeconds`，脱离 BlockEntity 可单测 |
| 单测 | 9 → **12 项**（新增 3 条计时规则：失败 60s、成功 1200–3600s、边界钳制） |
| 版本一致性 | 修正 `fabric_api_version` 被误改为 0.155.2，恢复 `docs/ENVIRONMENT.md` 的 0.161.0 |
| 资源脚本归档 | 贴图/图标生成脚本移入 `tools/assets/`，`.deps/` 整目录忽略 |

### 仓库规范化

| 项 | 内容 |
| --- | --- |
| 分支 | `master` → `main` |
| CI | `.github/workflows/build.yml`（JDK 25 + build + jar artifact）、`gametest.yml`（无头 GameTest + 报告） |
| 协作 | issue 表单（bug/feature）、PR 模板、`CONTRIBUTING.md` |
| 元数据 | `LICENSE`（All Rights Reserved）、`CHANGELOG.md`、`.editorconfig`、mod 图标、`fabric.mod.json` 补 icon/suggests |
| 文档 | 重写 `README.md`（功能/构建/命令/结构/路线图）、新增 `docs/README.md` 索引 |
| 提交 | 2 个语义化提交，工作区干净 |

### 验收

- `./gradlew build` ✅
- `./gradlew test` ✅ 12/12
- `./gradlew runGameTest` ✅ 8/8

### 已发布

- **https://github.com/SweetDumplingPorridge/g2xmc**（public，main）
- CI 徽章已指向真实仓库

### 本阶段新增

| 项 | 内容 |
| --- | --- |
| 弹药铸造机 | `g2xmc:ammo_press`，右键 3 份原料 → 6 发子弹；`/g2 kit` 直接发放 |
| GameTest | 8 → **9 项**（新增铸造机产出链路） |
| 反馈 | 开枪/换弹走动栏 |

### HUD（2026-12-05 02:10）

| 项 | 内容 |
| --- | --- |
| 弹药 | 手持枪械时右下角显示 `当前 / 弹匣`，空弹匣变红 |
| 技能冷却 | 左下角显示 `R 技能名`，冷却中转为灰色并倒计时，服务端通过 `skill_cooldown` 包下发 |
| 注册 | `HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, ...)`（Fabric HUD API，非 Mixin） |
| 实机验证 | 截图确认技能行显示与倒计时；弹药行需手持枪械才出现 |

### 物品紫黑方块（已修）

| 项 | 内容 |
| --- | --- |
| 真正原因 | **26.2 物品必须有 `assets/<ns>/items/<id>.json` 模型定义**；只放 `models/item` 会渲染成缺模型方块 |
| 修复 | 为 12 个物品生成定义；CI 增加该项校验（缺一个就构建失败） |
| 误判记录 | 最初归因于 `.gitignore` 导致资源缺失（那是另一个真问题，但不是这个症状的主因） |

### 技能点消费（2026-12-05 02:16）

| 项 | 内容 |
| --- | --- |
| 门槛 | 施法前检查 `skillLevel > 0`，未解锁给出提示 |
| 解锁 | `/g2 skill unlock <id>`，扣 1 点，永久生效 |
| 初始点 | 新角色 2 点，刚好解锁两个技能 |
| 测试 | 10 项 GameTest（新增「解锁扣点、重复解锁不扣」） |

### 神印结构 worldgen 化（2026-12-05 02:42）

| 项 | 内容 |
| --- | --- |
| 结构类型 | `g2xmc:marker`（`StructureType` + `StructurePieceType` 注册） |
| 结构 JSON | `marker_overworld` / `marker_nether` / `marker_end`，各自 biome tag 与 step |
| 结构集 | `random_spread`，间距 40/48/56，分离 12/16/20 |
| 片段 | 代码生成平台 7×7 + 神印柱 + 战利品箱（不依赖 NBT 模板） |
| 旧方案 | 区块加载放置已删除，`MarkerStructures.build()` 仅保留给 `/g2 marker` 和演示 |
| 验证 | 服务器启动无解析错误；11/11 GameTest（新增结构注册检查） |
| 未验证 | **实际地形中的生成位置**（GameTest 用超平坦，需进真实世界抽查） |

### 自然神印的刷怪笼与守卫（2026-12-05 03:01）

| 项 | 内容 |
| --- | --- |
| 刷怪笼 | 新增 `g2xmc:necro_spawner`（BlockEntity tick）：玩家 16 格内每 10–20 秒产 1 只，本地上限 6 |
| 结构内容 | worldgen 片段在神印两侧各放 1 个刷怪笼 |
| 守卫 | `MarkerBlockEntity` 首次检测到 24 格内有玩家时，生成 1 近战精英 + 1 远程精英（`guards_spawned` 存档，只触发一次） |
| 为什么不用原版刷怪笼 | worldgen 阶段拿不到可配置的 `SpawnerBlockEntity`，会退化成刷猪 |
| 测试 | 12/12 GameTest（新增「玩家在旁时刷怪笼确实产出」） |

### 抽查工具（2026-12-05 03:03）

- `/g2 locate`：按结构标签 `g2xmc:markers` 查找最近神印，输出坐标与距离（200 区块半径）
- 数据：`data/g2xmc/tags/worldgen/structure/markers.json`

### Jigsaw NBT 模板化（2026-12-05 12:10，定时任务完成）

| 项 | 内容 |
| --- | --- |
| 结构定义 | 三个维度改为 `minecraft:jigsaw`，起始池 `g2xmc:marker/start` |
| 模板 | `data/g2xmc/structure/marker/marker.nbt`（7×4×7：49 基座 + 3 核心 + 2 刷怪笼 + 1 箱） |
| 生成器 | `tools/structures/gen_marker_template.py`，可重生成模板 |
| 测试 | `MarkerTemplateTest` 校验 NBT 版本/尺寸/调色板；GameTest 走完 structure→pool→template 全链路 |
| 代码片段 | `MarkerStructure`（程序化版本）保留但不再被数据引用 |

### Jigsaw 实机生成验收（2026-12-05 12:40）

| 项 | 内容 |
| --- | --- |
| 关键 bug | `size: 0` → `JigsawPlacement` 只在 `if (maxDepth > 0)` 里把片段加进 builder，**起始片段永远为空**，`StructureStart` 无效但 `findGenerationPoint` 仍返回 present；表现为 `/locate` 搜满 100 区块「Could not find」而启动无任何报错 |
| 修复 | 三个结构 JSON 的 `size` 全改为 `1`；新增 `MarkerStructureJsonTest` 锁定「size ≥ 1」与下界不投影到基岩顶 |
| 下界落点 | 去掉 `project_start_to_heightmap`（下界的 WORLD_SURFACE_WG 是基岩顶），改用 `start_height.absolute = 33`，与堡垒同层；末地仍投影到地表 |
| 实机抽查 | 全新世界 `/locate structure g2xmc:marker_overworld` → `[-496, ~, -480]`，距离 497 格，约 1 分钟返回（修复前 9 分钟仍找不到） |
| 存档校验 | 离线解析 `r.-1.-1.mca`：structure start 含 `g2xmc:marker/marker`（rigid，CCW90，PosY 65）；区块内共 **54 个 g2xmc 方块 + 1 箱子** = 49 基座 + 3 核心 + 2 刷怪笼 + 1 箱，核心在 y66–68 |
| 未验证 | 视觉层面的地形贴合（悬空/埋入山体）、冰雪/海洋生物群系下的观感 |

### 待办（本阶段，已由 13:10 一节接手）

1. 视觉抽查地形贴合 —— 部分由离线几何抽查替代（见 13:10），截图仍需显示会话
2. ~~移除已无数据引用的 `MarkerStructure` / `g2xmc:marker` 结构类型注册~~ ✅ 13:10
3. 连接件（jigsaw socket）扩增：侧翼刷怪笼/宝库变体 —— 待 owner 确认
4. ~~陆地落点复核~~ ✅ 13:10（`/locate` + forceload + 存档解析）


> 每完成一个阶段性任务就更新本文件。会话重启或上下文压缩后，先读本文件恢复状态。

## 2026-12-04 03:05 — 撤回程序化肢体 + 导出 Blender 资产

### 结论：肢体不自己做，交给美术

| 项 | 状态 |
| --- | --- |
| 程序化触须层 | ❌ 已删除（朝向反复出错，且会让人误以为原版模型被改） |
| 原版渲染器 | ✅ 未改动：注册表按 `EntityType` 键控，我们只注册了自己的类型 |
| 观感问题根因 | 转化体沿用原版身体模型，只换皮肤 → 看起来像"原版生物长触须" |
| Blender 资产 | ✅ `export/blender/`：6 套 JSON（权威）+ OBJ + 导入脚本 + 说明 |

### 导出内容

`export/blender/`：`zombie / skeleton / spider / creeper / enderman / player`

- `<mob>.json`：部件层级、枢轴、旋转、立方体尺寸（1/16 格）
- `<mob>.obj`：网格预览
- `blender_import.py`：生成骨架 + 蒙皮网格（顶点组 = 骨骼名，权重 1.0）
- `README.md`：用法、坐标系、骨骼命名约束、复现导出命令

> 原版模型不是资源文件，是代码里 `LayerDefinition` 现搭的；JSON 是运行时烘焙结果 dump。

### 本机工具链（2026-12-04 03:15）

| 工具 | 状态 |
| --- | --- |
| Blender 5.3.0（Steam） | 运行中，MCP 端口 9876 已监听 |
| MCP for Blender 插件 | 2.1（原 1.5 已禁用，已替换并持久启用） |
| mcp-for-blender 服务端 | 1.30.0，已注册到 `~/.workbuddy/mcp.json`（需在连接器页点 Trust） |
| MCprep | 3.6.3 已装入 Blender 5.3（启用时有 scene handler 警告，需 GUI 复核） |
| Blockbench | 5.2.4（winget 安装） |
| GeckoLib 插件 | 已放入 `%APPDATA%\Blockbench\plugins`；若未自动加载，在插件商店搜 GeckoLib 一键装 |

> 注意：Blockbench 和 GeckoLib **不是 Blender 插件**。Blockbench 是独立软件，
> GeckoLib 是它的导出插件 + 游戏内运行时库；Blender 侧的 MC 工具是 MCprep。

### 工具调研

- 新增 `docs/建模工具与流程-v0.1.md`：Blockbench / GeckoLib 插件 / MCprep / Animated Java 对比。
- 结论：推荐 Blockbench（Modded Entity）建模，或继续 Blender（已有 `blender_import.py` 打底）；
  两者最终都落成 `LayerDefinition`，不需要额外插件也能回灌。

### 下一步

1. 等美术在 Blender 里做出「双臂→触须」模型并回传骨骼命名。
2. 我们按同名骨骼写回 `LayerDefinition`，替换 `necromorph` 的模型。
3. HUD 与弹药铸造机。

---

## 2026-12-04 02:35 — 尸变体分族 + 神印召唤规则 + 实机渲染验证

### 本阶段完成

| 项 | 状态 | 说明 |
| --- | --- | --- |
| 尸变体按来源分族 | ✅ | 5 个实体类型：zombie / skeleton / spider / creeper / enderman |
| 保留来源 AI | ✅ | 骷髅仍射箭、蜘蛛仍跳跃攀爬、苦力怕仍自爆、末影人仍瞬移 |
| 共享逻辑抽到 `Necromorphs` | ✅ | 标签、变种、精英/首领强化、仇恨目标 |
| 5 套异化皮肤 | ✅ | 基于原版 UV 重新上色，非直接复用像素 |
| 精英体型 + BossBar | ✅ | `Attributes.SCALE` + 紫色 BossBar，按 UUID 跟踪 |
| 神印召唤新规则 | ✅ | 成功 20–60 分钟；无人/达上限 1 分钟；上限 8 |
| 实体计数改用接口 | ✅ | 转化上限、召唤上限都按 `NecromorphMob` 统计 |

### 实机验证（runClient，非 GameTest）

| 检查 | 结果 |
| --- | --- |
| 客户端启动 / 渲染器注册 | ✅ 无崩溃 |
| 神印结构与 BossBar | ✅ 截图确认紫色 BossBar + 放大体型的尸变体 |
| 异化皮肤可见 | ✅ 截图确认紫眼、灰绿皮肤、深色衣物（第一版 UV 错位已修） |
| 转化链路 | ✅ 僵尸死亡后在神印内转化为尸变体 |
| 修复的运行时崩溃 | **牛/羊无 `attack_damage` 属性**导致 `getAttributeValue` 抛异常（已加空值分支 + 回归测试） |
| 修复的卡死 | 区块加载时直接放置结构导致递归加载（改为入队 + 每 tick 一个） |

### 测试

`./gradlew runGameTest` → **8/8 通过**（新增：骷髅转化后仍是骷髅身、被动生物无攻击属性也能转化）。

### 已知缺口

| # | 缺口 | 说明 |
| --- | --- | --- |
| 1 | 畸变肢体未实现 | 目前是异化皮肤 + 体型缩放，新增肢体需自定义模型/动画 |
| 2 | 苦力怕变体爆炸破坏方块 | 沿用原版行为，待定是否改为不破坏 |
| 3 | 首领在区块重载后丢 BossBar | 跟踪表是内存态，重载后需重新 `makeBoss` |
| 4 | 结构非 Jigsaw | 不参与 `/locate structure`（D13） |

### 下一步

1. **畸变肢体**：目前只做了「异化皮肤 + 体型缩放」，没有新增肢体。
   下一步用 GeckoLib/自定义 ModelPart 给每族加 1–2 条畸形附肢（骨刺/多臂/背部囊）。
2. HUD（弹药 + 冷却）。
3. 弹药铸造机。

---

## 2026-12-04 00:30 — 尸变体实体化 + 神印结构（v0.2 阶段一）

### 本阶段完成

| 项 | 状态 | 位置 |
| --- | --- | --- |
| 独立实体 `g2xmc:necromorph`（继承 Zombie 复用渲染） | ✅ | `entity/NecromorphEntity`、`G2Entities` |
| 变种映射（骷髅→远程、苦力怕→自爆、末影人→潜行、劫掠兽→蛮力） | ✅ | `entity/NecromorphVariants` |
| 死亡转化（神印半径内 / 被尸变体杀死） | ✅ | `combat/NecromorphConversion` |
| 神印方块（硬度 50 / 爆抗 1200 / 无掉落 / 亮度 7） | ✅ | `block/MarkerBlock`、`registry/G2Blocks` |
| 神印 BlockEntity（激活状态、1200s 计时、存档） | ✅ | `block/MarkerBlockEntity` |
| 神印结构自动生成（主世界/下界/末地，区块加载时放置） | ✅ | `world/MarkerStructures` |
| 结构内容：神印柱 + 2 刷怪笼（只刷尸变体） + 2 精英守卫 + 战利品箱 | ✅ | `MarkerStructures.build` |
| 1200s 周期召唤（雷暴→Boss，否则 2–4 精英，同神印上限 8） | ✅ | `world/NecromorphSpawner` |
| 夜间/雷暴巡逻队（按区域等级 0–3，2–12 只） | ✅ | `world/PatrolSpawner` |
| 神印注册表（内存集合，避免世界扫描） | ✅ | `world/MarkerRegistry` |
| 命令：`/g2 spawn`（尸变体）、`/g2 marker`（就地建结构）、`/g2 convert`（测试转化） | ✅ | `command/G2Commands` |

### 验收

| 验证 | 结果 |
| --- | --- |
| `./gradlew build` | ✅ 9/9 单测通过 |
| `./gradlew runGameTest` | ✅ **6/6 通过**（含「僵尸在神印内死亡 → 生成尸变体」） |

### 本阶段新增的 26.2 API 差异

| 旧 | 新 |
| --- | --- |
| `WorldChunk` | `LevelChunk`（事件多一个 `boolean sync` 参数） |
| `ChunkPos` 在 `world.level.chunk` | 在 `world.level` |
| `ResourceKey.location()` | `identifier()` |
| `BlockPos.getCenter()` | `Vec3.atCenterOf(pos)` |
| `Entity.moveTo(...)` | `setPos(...)` + `setYRot(...)` |
| `Level.getDayTime()` | `getGameTime()` |
| 方块必须 `Properties.setId(...)` | 否则启动 NPE「Block id not set」 |

### 已知缺口

| # | 缺口 | 说明 |
| --- | --- | --- |
| 1 | 结构不用 Jigsaw | 不参与 `/locate structure`，不贴合地形（D13） |
| 2 | 转化无动画 | 立即替换 + 黑烟，未做 1.5s 转化过程 |
| 3 | 自爆变种未实现爆炸 | 苦力怕转化后是近战 |
| 4 | 精英/Boss 共用僵尸外观 | 只放大了属性，没有体型缩放与 BossBar |
| 5 | 神印开关无道具 | 只能靠代码/命令，缺「魔界之石」 |
| 6 | 无 HUD / 技能点消费 / 工作方块 | 与上一阶段相同 |

### 下一步

1. 精英体型缩放 + BossBar + 自爆/瞬移变种行为。
2. HUD（弹药 + 冷却）。
3. 弹药铸造机（经济闭环第一块）。

---

## 2026-12-04 00:05 — 最小玩法切片完成（编译 / 单测 / GameTest 全绿）

### 阶段目标

「最小玩法切片 + 可扩展框架」：2 个可用角色（被动 + 技能组）、一套普通等级装备、
1 个基础尸变体敌人、搜刮物、弹药回收物、轻型手枪。

### 验收结果

| 验证 | 命令 | 结果 |
| --- | --- | --- |
| 编译 | `./gradlew compileJava compileClientJava` | ✅ BUILD SUCCESSFUL |
| 单测 | `./gradlew test` | ✅ 9/9 PASSED |
| 完整构建 | `./gradlew build` | ✅ 产出 `build/libs/g2xmc-0.1.0-slice.jar`（57 KB） |
| 游戏内测试 | `./gradlew runGameTest` | ✅ 5/5 PASSED，真实服务端加载 mod |

GameTest 覆盖：物品注册、双角色档案默认值、aya 移速被动、mmj +4 HP 被动、
尸变体标签与 40 HP、技能冷却拦截。**不是只测"注册成功"。**

### 已完成

| 模块 | 内容 | 位置 |
| --- | --- | --- |
| 标识 | mod id `g2xmc` / 包 `dev.g2xmc` / 产物 `g2xmc-0.1.0-slice.jar` | `gradle.properties`、`fabric.mod.json` |
| 存档 | 每角色独立 `CharacterState`（等级/经验/点数/技能/六维），`copyOnDeath` | `player/` |
| 角色 | aya（移速 +10%）、mmj（+4 HP / +2 护甲） | `character/Characters` |
| 技能 | 疾风突进、风刃、铁壁、盾击；服务端校验归属 + 冷却 | `skill/` |
| 枪械 | 轻型手枪：12 发弹匣、30t 换弹、6t 射速、hitscan 32 格、噪音 | `combat/GunItem`、`Hitscan` |
| 敌人 | 尸变体：原版僵尸 + 标签 + 40 HP + 伤害强化 | `combat/InfectedMobs` |
| 掉落 | 弹药原料 1–3、值钱杂物 25%、技术资料 10% | `event/G2Events` |
| 成长 | 400×1.1^(lv-1) 曲线、每级 1 技能点、每 5 级 2 属性点、满级归返 + 扬升 | `progression/LevelCurve` |
| 噪音 | 开枪/换弹/技能发声，半径内尸变体锁定玩家 | `noise/NoiseBus` |
| 命令 | character / info / level / state / skill / kit / spawn / noise | `command/G2Commands` |
| 客户端 | R / V 技能键，只发槽位 | `client/G2xmcClient` |
| 美术 | 9 张 16×16 占位图标（脚本生成） | `assets/g2xmc/textures/item` |
| 文档 | README 增加「切片试玩」章节 | `README.md` |

### 当前代码状态

**绿灯，可运行**。`runClient` 后按 README 5.1 的步骤即可试玩。
未做图形环境实机验证（本机无显示会话），客户端逻辑仅通过编译与代码审查。

### 已知缺口（按优先级）

| # | 缺口 | 影响 | 计划 |
| --- | --- | --- | --- |
| 1 | 无 HUD（弹药/冷却） | 只能靠聊天栏提示，手感差 | 下一步 |
| 2 | 技能默认全部解锁，技能点未消费 | 成长与技能未打通 | M2 接天赋树 |
| 3 | DEX / INT 只存不用 | 六维有两个是空转 | M2 补攻速/技能伤害 |
| 4 | 无搜刮容器（箱子/结构） | 只有击杀掉落，没有"搜刮"场景 | M4 |
| 5 | 装备无词条随机 | 只有固定护符属性 | M2 接 55 条词条 |
| 6 | 经验曲线是公式近似 | 与原作 100 行表有偏差 | M2 换精确数据 |
| 7 | 无工作方块 / 经济闭环 | 弹药原料只能捡，不能造弹 | M3 |

### 下一步计划

1. HUD：弹药数 + 技能冷却环（`src/client`）。
2. 技能解锁接技能点消耗（`/g2 skill learn`）。
3. 弹药铸造机（第一个工作方块，打通「捡废料 → 造弹 → 开枪」闭环）。
4. 补 DEX/INT 效果与装备词条随机。

### 关键文件索引

```
src/main/java/dev/g2xmc/
├─ G2xmc.java                 入口：组件/物品/档案/事件/命令/网络
├─ registry/G2Components.java  magazine、quality 数据组件
├─ registry/G2Items.java       9 件物品
├─ player/                     CharacterState、PlayerProfile、Profiles
├─ character/Characters.java   角色定义 + 被动/属性应用
├─ skill/                      Skills、SkillExecutor
├─ combat/                     GunItem、Hitscan、InfectedMobs
├─ noise/                      NoiseBus、NoiseKind
├─ progression/LevelCurve.java 等级与归返
├─ event/G2Events.java         登录/重生/击杀
├─ command/G2Commands.java     /g2 全部子命令
├─ net/SkillCastPayload.java   C2S 技能包
└─ gametest/SliceGameTest.java 5 个行为测试
```
