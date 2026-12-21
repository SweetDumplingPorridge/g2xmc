# 程序组短期任务（program TODO）

## 2026-12-20 · 全仓接手

- [x] WP0 按 D172 核查进度和验收文档。为导入器增加异常关系校验，为程序组决策索引增加只读回归。
- [x] 复核 #67 的 P3 项。D92/D93 编号说明、10 项测试数和 pickSlot 三槽计数断言已在基线中。
- [x] WP1 · D174 U 打开双语只读手册（11 章，可改键）。调试噪音只显示当前维度，拆解面板隐藏时禁止发送。 实机见验收清单。
- [x] WP2 · D175 注册 1516 件目录物品，515 件非零回收物品按配置写入废料数。 实机见验收清单。
- [x] WP3 · D176 11 种 S08 食物已接入击杀掉落、手持与战斗背包进食、恢复和提示。 实机见验收清单。
- [x] WP4a · D177 确认原作十二格映射、75 套与 230 件归属，补齐营地、感染巢穴和无 Boss 竞技场。 实机见验收清单。
- [x] WP4b · D178 管理员可用 /g2 gear open 操作 12 格，接入逐件词条、套装、击杀与野外箱掉落。 实机见验收清单。
- [x] WP5a · D179 管理员可登记营地、在终端试购设施，登录时核对世界账本和玩家付款记录。 实机见验收清单。
- [x] WP5b · D180 营地首次建账时读取 camp.standardFee，旧档和默认值均为 40 信用点，后续配置变化不改价。 实机见验收清单。
- [x] WP4c · D181 第 7 格发生器提供装备护盾，第 8 格单件护甲按磨损比例保存，修理只扣实际费用。 实机见验收清单。
- [x] WP5c · D182 弹药台新增 9 枪 × 8 弹种和四级升级，配件导入 107 行，100 行可用。 实机见验收清单。
- [x] WP5d · D183 六种工作站使用管理员试验入口，菜单按会话与报价核对交易，装备、仓库和委托在服务端结算。 实机见验收清单。
- [x] WP6a · D184 按活动角色分配技能键，接入战斗容器限制、天赋和穿戴效果，隔离无法读取的档案。 实机见验收清单。
- [x] WP5e · D185 接入 53 项科研点数值、累计消费返奖和装备收益，重掷保留已领奖的委托。 实机见验收清单。
- [x] WP4d · D186 扩容装备按实际穿戴提供储物空间，缩容后保留物品。测试护符与正式护符都只在第十二格生效。 实机见验收清单。
- [ ] 按 [交接包](../gpt/HANDOFF.md) 依次核验 WP4–WP7。编号以根 DECISIONS.md 最后一条为准。

下方旧队列用于追溯各组当时的验收缺口。

> 只放可执行、可勾选的短期任务；完成即勾选并在 `HANDOFF.md` 更新 tip/证据。
> 每次开始工作先读 `HANDOFF.md` 和本文件，按顺序取最高优先级未完成项。

## 当前待办（Owner 裁决同步：2026-12-19）

- **#119 拆解机 Owner 裁决（已记入 `docs/PLAN.md` §7.4 与 D129）**：
  - [x] **D129**：内置容器 + 漏斗送入 + `RecycleAmount` 组件 + `processFirst`（槽位跳过空/0，首件非零按配置给 scrap，余额溢出整笔拒绝）；允许漏斗送入、`canTakeItemThroughFace=false` 拒绝外部漏斗抽取；破坏方块由原版 `preRemoveSideEffects` 掉落容器内容；测试夹具值与正式解码表分开；D123 菜单仍固定 5 夹具，D130 再接。
  - [x] **D130**：机器容器扩为 36 格复用屏幕；`DisassemblyMenu` 绑定机器容器（服务端真实容器/客户端 dummy 槽位同步），`accept` 走 D122 账本的 machine 来源 pending/commit/recover（0..35 跳过空/0、首件正量、忽略选中槽位、溢出整笔拒绝）；D123/D128/D129 测试适配机器夹具，新增零槽顺序/重放/codec 重启恢复测试。
  - [x] **D131**：`DisassemblyScreen` 去掉选中槽语义/高亮，按钮与 Enter 固定发 `disassembleRequest(0)`；`DisassemblyMenuGameTest` 5 条覆盖槽位 35、`EMPTY/NO_RECYCLE` 无账本项、回收量变更清 pending、余额满保留 pending 重试一次；**437 单测 / 48 类、316 GameTest**；真实客户端/重启/515 物品定义/生产定价 NOT RUN。
  - [x] **D136**：`gen_recycle_table.py` + `recycle_table.json`（515 行非零原始字段：装备 304 `bullet_rate`、use 0、杂物 173 / 强化件 38 `price_bullet`；总 1516 行；原始值不取整；装备带 `eq_XXXX` 交叉引用；夹具分离）+ `FormalRecycleTable` 严格加载器 + GameTest；**437 单测 / 48 类、320 GameTest**；未取整/未接 Item.Properties/注册/组件/生产机器。
  - [x] **D137**：收紧加载器（section 白名单/字段/catalogue_id/缺失字段可读报错/counts/total_rows/无恒真 `recyclable()`）与生成脚本（严格数值/1516 行/catalogue 校验）；资源不变；解析拒绝 GameTest + 3 条 Python 回归；**437 单测 / 48 类、321 GameTest、Python 3 tests**。
  - [ ] 正式解码表到实际物品定义/注册（515 行非零原始字段已落表；实际物品定义/Item.Properties/注册与组件生成未接，未接前不要宣称已启用）。
  - [x] **D139**：真实漏斗送入后经生产菜单+机器账本拆解/重放不双计；机器被破坏时 pending 清理且不吞掉落栈；测试专用；**437 单测 / 48 类、324 GameTest**。
- **P4 品质显示补片（D140/D141）**：
  - [x] **D140**：`EquipmentQuality` 解码六档 RGB + 客户端品质提示着色；`/g2 kit` 四锚点写 GOOD 品质（外套保留 VIT+2）；颜色断言 + `G2KitGameTest`；**437 单测 / 48 类、325 GameTest**；真实客户端/命令链路/其余 662 件/普通入口 NOT RUN。
  - [x] **D141**：`QualityLootRoll` 固定种子掉落表 + 正式品质权重给每个掉落栈写 `EquipmentQuality` 组件（派生确定性品质流）；不接生产掉落/保底/cohort/物品生成；`QualityLootRollGameTest` 1 条；**437 单测 / 48 类、326 GameTest**。
  - [x] **D142**：`FormalQualityWeights` 精确整数/数组/类型校验与 4 个畸形拒绝；`QualityLootRollGameTest` 重复栈组件/空栈拒绝；`G2KitGameTest` 三件无 affix 显式断言；无资源/玩法变化；**437 单测 / 48 类、326 GameTest**。
  - [x] **D143**：固定 `/g2 kit` 增加 `AMMO_RECYCLABLE x3` 测试栈（`RecycleAmount(5)`，仅测试）与未标记 `JUNK_VALUABLE x2` 零对照；`G2KitGameTest` 断言；**437 单测 / 48 类、326 GameTest**；真实命令/客户端/正式物品/定价 NOT RUN。
  - [x] **D144**：装备正式回收行增原始 `quality_enum`（含 144=NewEnumerator6）；`FormalRecycleTable` 校验；Python 源值对齐测试核对 666 装备中点最大偏差 0.075（含 144/2/395、杂物 771）；**437 单测 / 48 类、326 GameTest、recycle 4 tests**；正式产出/取整/注册/客户端 NOT RUN。
  - [x] **D145**：按 v1.0.52 静态证据实现 S08 食物保底计数状态机（30/20/10、就绪哨兵 1、下一次击杀从 2 起算）与玩家持久化附件；不接击杀/食物掉落/物品/客户端；`S08FoodTalentGameTest` 1 条；**437 单测 / 48 类、327 GameTest**；击杀/掉落/食物/实机 NOT RUN。
  - [x] **D146**：S08 原始 11 食物候选清单落成正式只读资源（从解码 use 校验，无667），`FormalS08FoodTable` 严格加载/畸形拒绝；不定义营养/效果/物品注册/随机算法/掉落；`FormalS08FoodTableGameTest` 1 条 + Python 2 条；**437 单测 / 48 类、328 GameTest**；物品/掉落/客户端 NOT RUN。
  - [x] **D147**：按原作静态 `check_S_8_EX_food_drop` 规则实现 S08 掉落资格（S8_on && S8_is_enable）与含端点 0..10 固定种子选择原型（正式11食物表，返回候选 global id）；不清就绪/不改状态/不生成物品/不接生产；`S08FoodDropGameTest` 1 条；**437 单测 / 48 类、329 GameTest**；真实掉落/RNG对齐/物品/客户端 NOT RUN。
  - [x] **D148**：按 #120 381×180 目标修紧凑侧栏列表遮进食进度条（rows 5→4、bottom109≤bar123），336×168 对照保持3/95≤107；`BackpackLayout` 移 common + `BackpackCompactLayoutGameTest` 1 条；**437 单测 / 48 类、330 GameTest**；真实客户端渲染 NOT RUN。
  - [x] **D149**：`S08FoodService` 按活动角色 `survival_008` 等级组合 S08 计数/阈值/就绪/选择（等级>0 代理 S8_on）；不接真实击杀/掉落/物品；`S08FoodServiceGameTest` 1 条；**437 单测 / 48 类、331 GameTest**；击杀/掉落/物品/独立S8_on/客户端 NOT RUN。
  - [x] **D150**：六档 `table_price_info` 原始基数落成正式资源 + 只读 `RecycleMidpoint` 候选中点校验（144=340.2/2=37.8/771=450/395缺席）；`FormalPriceBases` 严格加载 + GameTest 1 条 + Python 2 条；**437 单测 / 48 类、332 GameTest、Python 35 tests**；正式整数产出/舍入/机器/物品 NOT RUN。
  - [x] **D151**：S08 正式食物表补齐解码 `rarity_enum/price_money/price_bullet` 并严格源/加载校验（668 rarity4/30/0、672 rarity3/30）；不定义营养/效果/物品/掉落；**437 单测 / 48 类、332 GameTest、Python 35 tests**；营养/效果/物品/掉落/客户端 NOT RUN。
  - [x] **D152**：S08 元数据审核 P3 收尾：生成器拒 bool 当数值、Python 源值回归独立解码换算、javadoc补齐、移除恒真667自检；无资源/玩法变化；**437 单测 / 48 类、332 GameTest、Python 35 tests**；营养/效果/物品/掉落/客户端 NOT RUN。
  - [x] **D153**：S08 死亡顺序预览（`LT_loot_update`先于计杀）：阈值击只武装下一杀、下一杀返回候选后清就绪回2；不生成物品/不接生产；`S08FoodDeathOrderGameTest` 1 条；**437 单测 / 48 类、333 GameTest**；真实掉落/物品/客户端 NOT RUN。
  - [x] **D154**：测试硬化：pitch23 宽度345/352/353行数/bar避让 + S08 numeric()契约（数字/+0接受，bool/非有限拒绝）；无生产/资源变化；**437 单测 / 48 类、334 GameTest、Python 36 tests**；真实渲染/S08物品 NOT RUN。
  - [x] **D155**：按 #118 新要求加未接线六角色 S08 槽位形状原型 `S08CharacterCounts`；显式测试 cache1首次杀/武装哨兵编码相同读回皆ready；不接 Profiles/生产/掉落；**437 单测 / 48 类、335 GameTest**；原作真实存档重登/切角色/掉落 NOT RUN（未验证保留）。
  - [x] **D156**：本地2039份GG_save_D夹具扫描：707含S8全为 `S8_kill_count_AYA` 值4/5/7/8、无1/其他角色字段；补4/5/7/8 codec读回仍未就绪回归；重登/切角色 UNVERIFIED；**437 单测 / 48 类、336 GameTest**；生产掉落 NOT RUN。
  - [x] **D157**：新增只读GVAS S08存档扫描器 `scan_s8_saves.py` + 合成帧Python 2 tests；本地复现5148总.sav/2039 GG/707 GG含S8/唯一AYA值696,6,5,1（含1份其他路径），无1/其他角色字段；不提交存档/不接生产；**437 单测 / 48 类、336 GameTest、Python 38 tests**；运行对照 UNVERIFIED。
  - [x] **D158**：原作pak `GG_save_D` CDO 六槽S8默认均1；未接线 `S08CharacterCounts` 默认0→原作1/就绪并更新隔离/部分解码/观察值回归；不接 Profiles/生产/掉落；**437 单测 / 48 类、336 GameTest**；重登/切角色/掉落 NOT RUN。
  - [x] **D159**：`Profiles.S08_FOOD_TALENT` 初始/回退改为 `S08FoodTalent.originalDefault()`（cache1/就绪，对齐原作CDO默认1），核心零态构造保留夹具；不接生产/掉落；**437 单测 / 48 类、337 GameTest**；重登/切角色/掉落 NOT RUN。
  - [x] **D160**：fresh未set附件 default1/ready 经 Service 在level3首次预览即返回正式候选并清回2→7杀到9→第8杀arm→下一杀候选；补 restored(-1)/0 断言与附件javadoc；不接生产/掉落；**437 单测 / 48 类、338 GameTest**；重登/切角色/掉落 NOT RUN。
  - [x] **D161**：`s08_food_table.json` 11行补原作 `type_text`/`flavour`/`icon`，保留字面 `{X}` 占位符；生成器/严格加载器/GameTest/Python源值回归同步；**437 单测 / 48 类、338 GameTest、Python 38 tests**；`{X}`来源、营养/效果、icon映射/物品注册/掉落 NOT RUN。
  - [x] **D162**：解码 `Player_BP_Child` `use_food_self` 块（入口718758/27019–27033）确认食物恢复HP，公式 `HP_max*clamp((1+skill+equip+suit)*(0.05+(S3_on?0.02:0)),0,10000)`；新增未接线只读 `S08FoodHeal` + GameTest；**437 单测 / 48 类、339 GameTest**；真实HP_max/变量单位/`{X}`/运行时/掉落 NOT RUN。
  - [x] **D163**：解码 `reset_HP_step`（入口533120/块20434–20454）食物调用门禁与 `clamp(HP_current+amount,0,HP_max)`；扩展只读 `S08FoodHeal.applyFoodHeal` + GameTest 第2条；**437 单测 / 48 类、340 GameTest**；真实网络/OFL/冷却/物品/运行时 NOT RUN。
  - [x] **D164**：解码 `UI_item_hovered.update_block_4` 与主/使用枚举定义，确认11个S08食物走主ordinal1/使用ordinal1的 `{X}`→`Round(100×比例)+"%"` 分支；扩展只读 `S08FoodHeal.displayPercent`/`formatTypeText` + GameTest 第3条；更新资源 note；**437 单测 / 48 类、341 GameTest、Python 38 tests**；真实渲染/其他分支/物品/运行时 NOT RUN。
  - [x] **D165**：D164 P3修正：`displayPercent` 改用无 FClamp 的 `rawFraction`，`amount` 保持 `[0,10000]`；补负/大加成分歧回归；不接玩法/控件/物品/资源；**437 单测 / 48 类、341 GameTest、Python 38 tests**；运行 NOT RUN。
  - [x] **D166**：测试硬化：`displayPercent` NaN/±Inf 与 `formatTypeText(null)` 拒绝断言；无生产/资源/客户端变化；**437 单测 / 48 类、341 GameTest**；运行 NOT RUN。
  - [x] **D167**：解码 `item_use_and_destroy_food` 食物候选过滤（main1/use1且不在特殊排除表[40,168,197,216,225,256,266,625]）；新增只读 `FoodBackpackSelection` + GameTest；**437 单测 / 48 类、342 GameTest**；背包/物品/UI/消耗/掉落 NOT RUN。
  - [x] **D168**：只读 `FoodUsePreview` 组合D167选择→D162恢复量→D163 `reset_HP_step`门禁/夹取→D164百分比显示，并新增 GameTest；无新原证据/不接背包/物品/UI/HP/资源；**437 单测 / 48 类、343 GameTest**；真实顺序/消耗/物品/掉落 NOT RUN。
  - [x] **D169**：D168 P3修正：`FoodUsePreview` 非本地受控在选择前直接不消费/heal0/percent0；前置输入校验与 `Preview` 构造约束；补断言；不接玩法/资源/物品/UI；**437 单测 / 48 类、343 GameTest**；运行 NOT RUN。
  - [x] **D170**：解码 `LOCO_remove_EQ_from_backpack`（Export2535）首个 item_index 匹配 `Array_Remove` 整行与保存/索引/绷带计数更新；扩展只读 `removeFirstByItemIndex`/`RemovalResult` + GameTest；**437 单测 / 48 类、344 GameTest**；真实移除/堆叠/保存/UI/物品/掉落 NOT RUN。
  - [x] **D171**：8个特殊排除 item_index 均对应正式catalogue `eq_XXXX` 装备 source_row/quality6（原equipment rarity NewEnumerator7）；11个S08食物id无装备目录碰撞；仅新增GameTest断言；**437 单测 / 48 类、345 GameTest**；运行 NOT RUN。
  - [x] **D172**：按#118 Owner要求追到 `item_index_2=EQ_index` 与 `item_index_state_144=STR_EQ.item_index_state_144` 写入源；`Candidate` 拆 state/index 两字段，移除按 itemIndex；新增 state668/key101/202 移除第二行保第一行测试；D171加 eq_0015 同品质负对照；不接背包/UI/网络；**437 单测 / 48 类、346 GameTest**；真实槽位/堆叠/消耗/丢物 NOT RUN。
  - [ ] 外部漏斗从拆解机抽取规则（Owner 明确未定义；当前 `canTakeItemThroughFace=false`），以及真实专服/客户端/世界重启/双客户端验收。
  - 不改现有弹药台 `3 scrap → 6 发`（`GameplayData.economyRules()`）。
- **#118 Owner 新裁决（2026-12-19T06:41:09Z）：保底完全按原作、不自创**（已回复调查证据：评论 `7863635760`）：
  - 原作 v1.0.52 只读调查：敌人击杀/宝箱/商店/任务均**确认无**次数保底；唯一确认有的“必出”是天赋 S08「基础求生训练」额外掉食物（30/20/10 杀、击杀者、6 角色跨存档），不是装备掉落保底；单件必得词条/S120 上限/S72 当次掉率不是保底；1.0.54 与实机未核对。
  - [x] **D134**：移除 D133 `NecromorphLoot.onDeath` 的自创 `LootPity` miss/hit 写入；掉落/科技点不变；`LootPity`/`PityLoot` 保留未接线原型并标注非正式；`LootPityGameTest` 3 条断言击杀不写自创计数；**437 单测 / 48 类、318 GameTest**。
  - [ ] 等待 owner 对调查结论/S08 是否复刻的处置；S08 食物天赋按原作细节实现（含 1 击杀偏移/每角色存档/多人边界），未核对 1.0.54 与实机；不再接入任何自创装备掉落保底。
- **#118 P4 保底原型（D132/D133，非正式，D134 后无生产接线）**：
  - [x] **D132**：`PityLoot` 调用方规则串联 `SeededLootTable` + `LootPity`；`LootPityGameTest` 2 条；**437 单测 / 48 类、317 GameTest**；非正式原型。
  - [x] **D133**：`NecromorphLoot.onDeath` 记录 `necromorph_loot` miss/清零；**437 单测 / 48 类、318 GameTest**；由 D134 撤销生产接线，未再启用。
- **#120 Owner 裁决（2026-12-19）**：`HURT` 噪音维持关闭，保留 D102 受击反击；不新增受伤发声点/可配置试验，`2r × r × 2r` 范围不变。以下历史 TODO 中关于 HURT 的待确认条目均已按此关闭，不再待裁决。
  - [x] **D135**（#120 独立复核评论 `7860379103`）：`CombatBackpackScreen` 窄屏/紧凑布局复用 `pickup.*` 结果提示（展开列表底部状态条/反馈时行数减 1/折叠空列表动作状态行 60 tick/满包警告色），无服务端/协议/键位改动；满包 `INVENTORY_FULL` 不掉物 GameTest；**437 单测 / 48 类、319 GameTest**；真实客户端/窄屏渲染/文字遮挡/网络/多人 NOT RUN。

## 本轮已完成（PR #102：服务端配置按模块迁移——combat 模块 downed/session · D103）

- [x] **PR #102 / D103（base `554887b`，产品/决策提交 `c93be55`，Draft）**：按 `docs/PLAN.md` §10
      迁移 `combat.downed` + `combat.session` 共 5 个值到 `config/g2xmc-server.json`
      （`ServerConfig.Combat` 含 `Downed`/`Session` 子记录）：
      `timeoutTicks=200/1–1200`、`reviveHealthFraction=0.20/0–1`、`allyRadius=8.0/0–64`、
      `reentryCooldownTicks=600/0–2400`、`exitRegenWindowTicks=200/0–1200`。默认值直接引用
      `Downed.TIMEOUT_TICKS/REVIVE_HEALTH_FRACTION/ALLY_RADIUS` 与
      `CombatSession.REENTRY_COOLDOWN_TICKS/EXIT_REGEN_WINDOW_TICKS`（常量保留，逻辑每次读
      `ServerConfig.current().combat()` 不缓存）。缺省/缺模块/缺键→默认；错类型 WARN+默认；
      越界 WARN+夹取；`DEFAULTS` 含 combat、`apply` 日志含 5 个当前值、`ServerState.reset` 的
      `ServerConfig.reset()` 自动恢复。`Downed.tick/revive/hasNearbyAlly` 与
      `CombatSession.withinReentryCooldown/withinExitRegenWindow` 按配置生效；默认行为/玩法不变。
      `cleanTest build` **402 单测 / 47 类**（+4 条 `ServerConfigTest`）、`runGameTest`
      **`All 282 required tests passed`**（+4 条 `SliceGameTest`：timeout/revive fraction/ally radius/
      session windows）；3 条反向验证精确失败（`Downed.tick` 读回常量、`withinReentryCooldown`
      读回常量、去掉 `allyRadius` 夹取）后恢复全绿。不改客户端/网络/渲染/依赖/版本/Mixin；
      未合入、未 push main；实机/专服/多人/配置热改/外部路径 NOT RUN。**待审核/owner 处置。**
- [ ] **后续配置模块（未迁移，另开 D104+）**：`CombatRoll`、`AimState`、`WeaponSwap`、
      `CombatEating`、`CombatBackpack`、`CombatResources`、伤害/护甲常量等；按模块逐个迁移，
      不批量塞进无关 PR（见 `docs/PLAN.md` §10 与 D103）。

## 本轮已完成（PR #97：S6-3 受击反击优先于搜索 · D102）

- [x] **PR #97 / D102（base `f0d50e8`，产品/决策提交 `cc84ee5`，Draft）**：S6-3 受击反击优先于
      搜索/返回（参考 Splinter Cell: Blacklist 分级感知与 LKP）。逻辑服务端
      `ServerLivingEntityEvents.AFTER_DAMAGE`（`HearingController.init()` 在 `G2xmc` 注册；无
      Mixin/反射）仅在 `damageTaken > 0`、受伤实体是 `ServerLevel` 上 alive 的 `NecromorphMob`、
      `DamageSource#getEntity()` 通过 `validTarget`（alive/同维度/非创造旁观/非尸变体/
      `Necromorphs.canAttack` 排除倒地玩家）时触发。`HearingStateMachine.onAttacked`：任意状态
      （CALM/SUSPICIOUS/SEARCHING/COMBAT/RETURN）→ `COMBAT`、target=attacker UUID、LKP=attacker
      位置、`targetLostTicks=0`、清 `investigatePoint`/`phase`/视觉进度/`recentClues`、保留
      `lastConsumedSequence`，anchor 仅空时记录；`HearingController.retaliate` 先设 `COMBAT`
      再 `mob.setTarget(attacker)`（`blocksTargetAcquisition` 非受击仍拒绝），追 A 被 B 打则
      切 B/更新 LKP/清零计时。D101 的 COMBAT 声音规则保持；丢视线 20 tick 后按 D101 去 LKP
      `SEARCHING` 再 `RETURN`。**取代 D101 修订四第 4 条（`SEARCHING` 受击抑制）**，D101 其余
      口径保持；不新增配置键/不改客户端/网络/渲染/依赖/版本/Mixin。`DECISIONS.md` 新增 D102，
      `docs/PLAN.md` §11。旧 `searchingBodySuppressesARetaliationTargetForEveryBodyType` 改写为
      `searchingBodyRetaliatesAgainstItsAttackerForEveryBodyType`（5 身体逐一验证）；新增 6 条
      GameTest（SUSPICIOUS / RETURN 受击、COMBAT 切攻击者、无效攻击者与零伤害、受击后丢视线
      LKP、受击 COMBAT 的 D101 声音对照）与 2 条单测。`cleanTest build` **398 单测 / 47 类**、
      `runGameTest` **`All 278 required tests passed`**；反向验证 2 条（去掉伤害入口 → 10 条精确
      失败；`blocksTargetAcquisition` 恒拒绝 → 19 条精确失败）恢复后全绿。实机/专服/多人/寻路/
      5 身体攻击/配置读写 NOT RUN；`HURT` 噪音发射点仍待 owner。**待审核/owner 处置。**
- [ ] **`HURT` 噪音发射点（待 owner 确认）**：受击现在按 D102 直接进入 `COMBAT`/反击（不依赖
      `HurtByTargetGoal` 是否取到 target），但仍然不产生噪音；是否在受伤处 `NoiseBus.emit(HURT)`
      需 owner 一句确认。

## 本轮已完成（PR #94：#93 审核 P2-A + P3 #3——听觉导航期间拒绝非视觉目标 · D101 修订四）

- [x] **PR #94 / D101 修订四（base `cb53346`，产品/决策提交 `3530e4f`，Draft）**：
      末影人保留的 `EndermanLookForPlayerGoal` 在 26.2 无 timestamp 守卫（`EnderMan.java:496-499`/
      `:545-548`），清 target 后约 6 tick 重取；`tick()` → `NearestAttackableTargetGoal#start`
      （`:79-82`）→ `Mob#setTarget`（`Mob.java:249-251`，public 非 final），所以无需 Mixin/反射。
      新增 `Necromorphs.blocksTargetAcquisition(mob, target)`：`target == null` 放行；
      `SUSPICIOUS`/`SEARCHING`/`RETURN` 拒绝非空 target（`RETURN` 也拒绝因为控制器仍拥有导航，
      否则出现「RETURN 但在追人」）；`CALM`/未追踪/`COMBAT` 放行；控制器弱视觉在 `observeVision`
      先设 `COMBAT` 再返回 `CONFIRMED`，所以确认后的 `setTarget` 放行。5 个身体
      （`NecromorphEntity`/`Enderman`/`Skeleton`/`Spider`/`Creeper`）各自覆盖 `setTarget` 先查
      helper 再 `super.setTarget`；`setTarget(null)` 仍生效。**`SEARCHING` 受击口径=抑制，不切
      `COMBAT`**：5 身体 target 保持 null、状态仍 SEARCHING（不出现假状态）。`CALM` 下无声音的
      末影人对视/受击反击保留（未删 goal）。顺手修正 `Necromorphs` 过时 javadoc（P3 #1）。
      新增 3 条 GameTest：`endermanRetaliationTargetYieldsToALoudSoundAndStaysCleared`（真实受击
      target → 升级声音 → SEARCHING/target null/导航声源；再跑 25 个真实 mob tick + controller
      tick 逐 tick 断言 target null、仍 SEARCHING、`InvestigateNoiseGoal` running）、
      `calmEndermanStareStillAcquiresATarget`（CALM 无声音注视仍取得 target）、
      `searchingBodySuppressesARetaliationTargetForEveryBodyType`（5 身体 SEARCHING 受击仍
      null/SEARCHING）。`cleanTest build` **396 单测 / 47 类**（0 失败 0 错误 0 跳过，
      `DecisionsIndexTest` 6/6）；`runGameTest` **`All 272 required tests passed`**（269 + 3）。
      反向验证 1 条（`blocksTargetAcquisition` 恒 false）→ 2 条精确失败（末影人调查 goal 被重取
      目标挡住；5 身体第 1 具在 tick 1 被设目标）→ 恢复后 272/272 全绿。不改默认值/客户端/网络/
      配置键；实机/专服/多人/寻路/5 种身体攻击表现 NOT RUN。**待审核/owner 处置。**
- [ ] **`HURT` 噪音发射点（待 owner 确认）**：当前受击只靠保留的原版 `HurtByTargetGoal`
      反击（或按 D102 直接进入 `COMBAT`），不产生噪音；是否在受伤处
      `NoiseBus.emit(HURT)` 需 owner 一句确认。

## 本轮已完成（PR #93：合并后复查 P2 跟进——已有追击目标时的声音优先级 · D101 修订三）

- [x] **PR #93 / D101 修订三（base `857f050`，产品/决策提交 `694db1f`，Draft）**：
      已有追击目标（含 `HurtByTargetGoal` 设在 CALM/未追踪状态的原版反击 target）视为已有追击；
      `HearingStateMachine.onHeard` 新增 `hasExistingTarget` 并显式返回
      `HeardResult = IGNORED/ACCEPTED/UPGRADED`，控制器只在 `upgraded()` 时清 target（不比较前后
      状态猜）。升级条件（loudness ≥ searching 或窗口内不同低门槛 sequence 达 `repeat.count`）成立 →
      清 `mob.setTarget(null)`、`Necromorphs.clearTargetForHearing` 同时停 running target goals
      （26.2 `TargetGoal#canContinueToUse` 会用缓存 `targetMob` 重设，故通过
      `NecromorphMob#releaseTargetGoals()` 在 5 个身体类型用继承的 protected `targetSelector` 停
      goal，无反射/Mixin）、进入 `SEARCHING`/调查点=声源并让 `InvestigateNoiseGoal` 真正
      running/导航到声源；单条低响度保留 target 与 `CALM`、不建调查点（不进入假搜索），仍记录
      sequence/clue 供重复窗口（同 sequence 只消费一次）；`before == COMBAT`/`VISION_FIRST`
      既有行为保持。新增 3 条 GameTest
      （`retaliationTargetYieldsToALoudSoundAndInvestigatesTheSource` /
      `retaliationTargetIgnoresASingleQuietClue` /
      `retaliationTargetUpgradesOnASecondQuietSequenceInTheWindow`）与 1 条单测
      `existingTargetCountsAsChaseAndOnlyAnUpgradeEntersSearching`；
      `build` **396 单测 / 47 类**、`runGameTest` **`All 269 required tests passed`**；
      2 条反向验证精确失败后恢复（旧“只在 tracked COMBAT 退出时清”条件、低响度也清 target）；
      不改默认值/客户端/网络/配置键；实机/专服/多人/寻路/5 种身体攻击表现 NOT RUN。
      **待审核/owner 处置。**

## 本轮已完成（PR #90 第二轮独立复审 P2-A / P2-B 修订 · D101 修订二）

- [x] **#90 第二轮独立复审两条 P2（head `d30058b`，D101 修订二）**：
      **P2-A**：`InvestigateNoiseGoal` 在 `DWELL` 继续保持 running 占用 `MOVE`/`LOOK`（26.2
      `WrappedGoal#canBeReplacedBy` 严格 `priority <` + `isInterruptable` 实核），`holdAt` 停寻路
      并看向调查点（不 `setDeltaMovement(0)`，`isInterruptable` 保持 true，战斗/目标仍让出），
      新增 GameTest `dwellHoldsMoveAgainstLowerPriorityWanderAndReturnMovesAgain`（真实
      `GoalSelector`/`mob.tick()`；确定性优先级 7 `MOVE` 目标不抢占、真实随机游荡不 running、
      水平漂移 ≤0.5、RETURN 回锚点移动 ≥0.5）；
      **P2-B**：`HearingState.lastAcceptedHearingTick` + `HearingController.currentTick()` 逻辑
      仲裁时钟（`tick(server)` 末尾 +1，`NoiseBus.emit` 用同值，`clear()` 归零），
      `HEARING_FIRST` 同 tick 显式拒绝视觉确认（`confirmTicks=1` 不再靠清零间接仲裁）；新增
      单测 `hearingFirstBlocksSameTickVisionConfirmationWithConfirmTicksOne` /
      `visionFirstConfirmsSameTickWithConfirmTicksOne` 与 GameTest
      `confirmTicksOneHearingFirstKeepsTheSoundThisTick` /
      `confirmTicksOneVisionFirstConfirmsTheSameTick`；
      `build` **395 单测 / 47 类**（393 + 2）、`runGameTest`
      **`All 266 required tests passed`**（263 + 3）；3 条反向验证精确失败后恢复
      （DWELL 旧行为、同 tick 门禁、去掉 `setLastAcceptedHearingTick` 标记）；默认值/客户端/
      网络未改；实机/专服/多人/寻路/5 种身体攻击表现 NOT RUN。**D101 修订二已写入。**
- [ ] **`HURT` 噪音发射点（待 owner 确认）**：当前受击只靠保留的原版 `HurtByTargetGoal`
      反击，不产生噪音；是否在受伤处 `NoiseBus.emit(HURT)` 需 owner 一句确认。

## 本轮已完成（PR #90 审核 P2-1 / P2-2 + P3 修订 · D101 修订一）

- [x] **#90 P2-1/P2-2 + P3 修订**（head `4271eee`）：只移除广域 `NearestAttackableTargetGoal`
      （保留 `HurtByTargetGoal` / `EndermanLookForPlayerGoal` / `ResetUniversalAngerTargetGoal`；
      `NecromorphEntity` 补注册 `HurtByTargetGoal`），`HearingController` 不清受击目标；
      弱视觉候选扩到 `LivingEntity`（6 格 / 70° / LOS / 8 tick，排除创造/旁观/倒地玩家与
      `NecromorphMob`），COMBAT 按 UUID 在 `ServerLevel` 解析非玩家目标；新增 5 条 GameTest
      （含真实 `MeleeAttackGoal` 把确认村民血量打下；夹具 `ServerPlayer` 因
      `!connection.hasClientLoaded()` 不可受伤，改用可受伤 `LivingEntity` 并写明）；
      `HearingController` 去掉每 tick 拷贝/记录集与 CALM 永久留表；`VISION_FIRST`+COMBAT
      声音不累积 `recentClues`；`docs/PLAN.md` §10 加服务端配置按模块迁移计划项；
      `build` **393 单测 / 47 类**、`runGameTest` **`All 263 required tests passed`**；
      3 条反向验证精确失败后恢复；实机/专服/多人/寻路/5 种身体攻击表现 NOT RUN。
- [x] **#90 第二轮独立复审两条 P2（已完成，`d30058b`，D101 修订二）**：`DWELL` 期间
      `InvestigateNoiseGoal` 继续占用 `MOVE`/停寻路（确定性低优先级 Goal + 真实 `mob.tick()` 验证，
      RETURN 后正常离开）；`hearing.vision.confirmTicks=1` 同 tick 视觉不再抢回 `HEARING_FIRST`
      （显式 `lastAcceptedHearingTick` + 控制器逻辑 tick；`HEARING_FIRST`/`VISION_FIRST` 两种
      优先级对照测试，含 live target/调查点断言）。测试计数 395 单测 / 47 类、266 GameTest。
- [ ] **`HURT` 噪音发射点（待 owner 确认）**：当前受击只靠保留的原版 `HurtByTargetGoal`
      反击，不产生噪音；是否在受伤处 `NoiseBus.emit(HURT)` 需 owner 一句确认。

## 本轮已完成（S6-2 听觉优先状态机 + 服务端配置 · D101）

- [x] **S6-2 + D101**：`AlertState` / `HearingState` / `HearingStateMachine`（可注入配置）/
      `HearingController`（弱键表 + tick 控制器）/ `InvestigateNoiseGoal`；`NoiseBus.emit` 删除
      `setTarget(nearest)`、只喂听觉状态机；`ServerConfig` 读取 `config/g2xmc-server.json`
      （`-Dg2xmc.config` 覆盖，仅 `hearing`/`noise` 模块）；`WeightedNoiseModel` 可配权重/
      `blocksPerLoudness`/`maxRadius`；`393 单测 / 47 类`、`All 258 required tests passed`；
      反向验证 4 条（拆门槛/同 sequence 去重/听觉优先/盒外）精确失败后恢复全绿。
- [x] **S6-1 + D100**：`HearingMemory` 只读值 + `NoiseBus#lastHeard`；359/43、247 GameTest（已合入
      main `e4088a4`；S6-2 在其上扩展）。
- [ ] **S6-2 实机**：真实客户端/专服/多人/真实寻路/遮挡与 FOV 观感/数值手感 NOT RUN。
- [ ] **S6-1 实机**：真实客户端/专服/多人/AI 行为回归 NOT RUN。
- [ ] **服务端配置按模块迁移**：本次只接 `hearing`/`noise`；今后新功能参数随功能提供，旧参数
      另开任务按模块迁移（不塞进本次 PR；见 `PLAN.md` 不变量）。

## 进行中

- [x] **#90 S6-2（D101，含修订一 `4271eee`、修订二 `d30058b`）（Draft）**：分支 `feat/20261215-s6-2-hearing-state` /
      `.wt/s6-2-hearing`，基线 `origin/main` = `2a92b22`（产品基线 `e4088a4`）。听觉优先状态机 +
      `InvestigateNoiseGoal` + 服务端配置 `hearing`/`noise`；修订一（审核 P2-1/P2-2+P3）：保留反应
      目标、非玩家弱视觉、COMBAT 真实攻击 GameTest、控制器分配/留表与 VISION_FIRST 线索清理；
      修订二（第二轮复审 P2-A/P2-B）：DWELL 继续占用 `MOVE`（停寻路不冻结物理，真
      `GoalSelector`/`mob.tick()` 验证不被游荡抢占、RETURN 可离开）；
      `lastAcceptedHearingTick` + 逻辑仲裁 tick 显式处理 `vision.confirmTicks=1` 同 tick
      听觉/视觉优先级，两种优先级对照断言 live target/调查点；
      `395 单测 / 47 类`、`All 266 required tests passed`；修订二 3 条反向验证；实机/专服/多人/
      寻路/平衡/5 种身体攻击表现 NOT RUN。**等审核/owner 处置；`HURT` 噪音发射点待 owner。**
- [x] **#78 S5-3（D97）`fb88c27`**：**已合入 main `a746c40`**（CI 5/5；353/42、240 GameTest；实机/HUD 画面 NOT RUN）。分支
      `feat/20261214-s5-3-noise-snapshot` / `.wt/s5-3`，基线 `origin/main` = `122e4bb`。
      只读 S2C 快照 `g2xmc:noise_hud_v1`：最近 **8** 条（`NoiseBus` 32 条窗口的最新 8 条，旧的那端
      截断）+ 每条 kind/位置/半径/来源/维度/`sequence`/`gameTime`；`clientboundPlay` 注册，
      **没有任何接收器**（只读是结构事实，不是校验）；门控 = `-Dg2xmc.noiseHud=true` **且**
      `commands/gamemaster`（fail-closed，普通玩家永远不收）+ `canSend` 第三层；
      频率 = 每连接 **≤1 包/20 tick 且仅当窗口变化**；断线/换维度/门控关闭 `forget`，
      `ServerState.reset` → `clearAll()`。`build` **349 单测 / 41 类**、
      `runGameTest` **`All 240 required tests passed`**（main 326/39 + 23，233 + 7）；
      **六条反向验证**精确失败后恢复（拆权限半 / 拆属性半 / 拆节流 / 拆变化判定 /
      拆截断 / 拆解码上限）。**不做客户端 UI/渲染**（云端组 PR #75 消费）。
      实机/真实客户端/HUD 画面/多人/原版客户端 **NOT RUN**。若要求修改：只动
      `net/NoiseHudPayload`、`noise/NoiseHud`、`NoiseKind` 的线码、`G2xmc` 的注册与 tick 循环、
      `ServerState` 的清表，以及三个测试类；**不要**顺手改 `NoiseBus` 的窗口/权重/半径。
- [x] **#76 S5-2（D96）`80f0675`**：**已以 squash 合入 main `05df83c`**，记录 #77 → main
      `122e4bb`（当前基线）。三件事：① **Creeper 引信爆炸接噪音**（`CreeperMixin` @
      `Creeper#explodeCreeper` HEAD，common 配置，只对 `NecromorphCreeper` + `ServerLevel` 生效）；
      ② **`NoiseBus` 有界 32 条 FIFO 历史** + `/g2 noise history`；③ **换弹保持不受消音器**
      （D96 决策 6）。326 单测 / 233 GameTest；三条反向验证精确失败后恢复。
      **UI/可视化当时 DEFERRED 给云端组——其服务端契约已由 #78（D97）补上**；
      实机/多人/画面/单人世界 mixin 加载 **NOT RUN**（见 N-5 判据）。
- [x] **#73 S5 目标侧补丁（D95）`3f4bd4d`**：**已以 squash 合入 main `5ab0d74`**；记录随 #74
      进 main `e237281`。`NoiseBus` 的类型过滤由 `entityTags().contains("g2_infected")`
      （**从未匹配任何实体**）改为 `mob instanceof NecromorphMob`，最近玩家筛选补
      `Necromorphs::canAttack`（收口 D83 的倒地）；方盒 `40×20×40` 与「每只 Mob 挑离自己最近的玩家」
      **逐位不变**。`build` **319 单测 / 38 类**、`runGameTest` **`All 229 required tests passed`**
      （main 当时 227 + 2）；三条反向验证精确失败后恢复。实机/画面/多人/寻路 **NOT RUN**；
      球形听觉另立设计（属 S6）。**main 上爆炸噪音现在真的会改目标。**
- [x] **S5-1 噪音事件模型与可插拔 `NoiseModel`（D94）**：**已合入 main `1ca95b1`**（#69；
      feature head `9a8da8a`，分支 `feat/20261213-s5-noise-model` / `.wt/s5-noise`，基线 `3290503`）。
      `NoiseEvent`（kind/位置/维度/来源/基础响度/乘数）+ `NoiseModel`（纯/有界/完备）+
      `WeightedNoiseModel`（占位数值逐位不变、新 `EXPLOSION` 2.5、上限 128）+ `NoiseSnapshot`；
      枪声**走**消音器（因子进事件）、换弹**不受**消音器（DEFERRED）、爆炸新增事件（唯一故意的
      AI 可观察增量）；`/g2 noise` 打印整个快照。`build` **319 单测 / 38 类**、
      `runGameTest` **All 227 required tests passed**；反向验证 3 条精确失败后恢复。
      实机/多人/画面/数值平衡 **NOT RUN**（合入 ≠ 实机通过）。
- [x] **#70 D91 测试缺口补强**（test-only）：**已合入 main `661c160`**（head `440a554`），
      记录 #71 → `8fae734`。`removeItemNoUpdate`/`clearContent` 在**恢复之前**断言版本已 `+1`
      （恢复本身也是挂钩写入，晚断言证明不了什么），`pickSlot` 补「被交换两槽各 `+1`、被吃槽不变」
      的正向断言；`SliceGameTest` +57/−2，不新增用例；`build` **304 单测**、
      `runGameTest` **221 全绿**（与当时 main 相同）；反向验证 3 条精确失败。
      **D91 的三个注入点现在有行为级覆盖**。
      （以上两条已合入，留在本节只作近期索引；当前唯一未关闭项见下面的 `#48` 与偶发条目。）
- [x] **#67 D91 战斗背包槽位写计数（关闭 D80）**：已合入 main `f4e9636`（head `a4e9bd3`），
      **304 单测 / 221 GameTest**；`CombatSlotVersions` 每玩家 `int[36]` 单调写计数 +
      `InventoryMixin` 10 注入点 + 7 GameTest；复审 P3 已修（`pickSlot`→TAIL、受损分支精确槽）；
      `DECISIONS.md` **D91**；仅覆盖已挂钩入口，残余见 D91；真实客户端/专服/多人/集成服加载
      **NOT RUN**。**普通玩家入口仍关闭**。
- [x] **#65 S4-4b-1 C2S 意图层**：**已合入 main `3108e57`**（squash；当时 292 单测 / 214 GameTest，
      当前 main 319/227）；两个只带位置的意图包 + 服务端自解析 + `-Dg2xmc.attachments` 与
      GAMEMASTER 双门控 + `RequestBudget.Channel.ATTACHMENT` + overlay 反馈；D93 已写；
      反向验证 3 条精确失败。UI/键位、获取途径、实机全 DEFERRED / NOT RUN。
- [x] **#64 S4-4a 修订一**（#61 云端复审）：**已合入 main `087e4a0`**（squash）；`MODIFIED_ATTACHMENT`
      + D92 修订一；当时 278 单测 / 204 GameTest。合入后本条从“等处置”转为基线事实。
- [x] **#63 / #61 已合入 main `39bcc65`**：S4-4a（#61，`edd6cac`）与其记录（#62）已在 main；
      S4-4a 的复审结论由 #64 跟进并已合入。UI/获取途径仍是 S4-4b 的剩余部分（意图层见 #65）。
- [x] **#56 S4-1/S4-2/S4-3 复审**：已随 #56 合入 main `b3c53dc`；S4-4 的取舍已拆成
      S4-4a（#61，已合）、S4-4b-1（#65，本轮）与 S4-4b 的其余部分（未做）。
- [~] **#57（issue #55）真实客户端验证**：等测试组在合并后的 head 上跑——拔枪/收枪两姿态按 1–9
      槽位不动、退出战斗后恢复、创造/旁观照常、滚轮仍被拦、客户端启动日志无 mixin apply 失败、
      多人互不影响。drain 逻辑本身无法用 GameTest 覆盖，不得用 190 项 GameTest 代替。
- [~] **#47 T1–T8**：测试组在 main `cc19d72` 上实机（#42+#47+#46 已同栈），单独记录 SHA；
      不得用 185 项 GameTest 代替 T1–T8，也不得用 #42 的 183 计数。
- [ ] **#48 测试补强 `74b23e1`**：等待审核/owner 处置；已 CI 5/5、161 GameTest。
      若要求修改，只改 `SliceGameTest`，保持产品代码不变。
- [ ] **偶发：`SliceGameTest.skeletonKeepsItsBody`**（2026-12-13 复现一次）：共享关卡里
      skeleton 死亡后没转成 `NecromorphSkeleton`，报“conversion cap box”内 0 只，立即复跑通过。
      与 S4 无关；下次有人碰到时先确认是否转化被 cap/时序挡住，再决定是否加固，不要先弱化断言。
- [ ] **偶发：`SliceGameTest.transformedNecromorphVariantsDoNotTargetDownedPlayers`**
      （2026-12-13 在 `.wt/attach-components` 复现一次）：`variant 3 must drop a target that went
      down on tick 0`，同一次会话内立即复跑 204/204 通过。该测试不读配件代码，与上一条同性质；
      下次碰到先看 downed 状态与变体目标选择的时序，不要先放宽断言。
- [ ] **偶发：`SliceGameTest` 的转化用例「a dead cow without attack_damage did not convert」**
      （2026-12-14 在 `.wt/s5-3` 复现一次）：整轮 `runGameTest` 在服务器 tick 里抛
      `AssertionError: a dead cow without attack_damage did not convert` 并写出 crash report，
      同一次会话内立即复跑 **240/240 全绿**。与 S5-3 无关（该切片只加一个只读 S2C 包与一个
      tick 循环，不碰转化/cap/marker）；与上面两条同属"共享关卡里转化被 cap/时序挡住"这一类。
      下次碰到先看转化上限与死亡处理的时序，**不要先放宽断言**。

## 已完成（本轮）

- [x] **D91 / PR #67 `a4e9bd3` → main `f4e9636`**：用服务端**单调槽位写计数**覆盖 D80 的同 tick
      缺口——`CombatSlotVersions`（每玩家 `int[36]`，写入发生时递增、只增不减、写回原内容不撤销）+
      `InventoryMixin` 10 注入点（精确槽位 6 / 整体覆盖 4，`defaultRequire: 1`）+ `CombatEating`
      先比版本再比内容 + `g2xmc.common.mixins.json`（common，不是 server）；
      `build` **304 单测 / 37 类**、`runGameTest` **All 221 required tests passed**；
      复审 P3 已修（`pickSlot`→TAIL、受损分支记精确槽）+ 3 条反向验证；**D91**。
      仅覆盖已挂钩入口，残余见 D91；**普通玩家入口未开**；实机/多人 NOT RUN。

- [x] **S4-4b-1 / PR #65** `1901ba7`（`c7e1ed5` 功能 + `b4a0d1a` 合并 main + `e1c6e48` 映射 + `1901ba7` D93）：
      `AttachmentNetwork`（install/remove 意图包、`WeaponSource`、`Reply`、门控、自解析、写回）+
      `AttachmentNetworkGameTest` 10 条 + `AttachmentIntentCodecTest` 13 条 + `RequestBudget` 新通道；
      `build` **292 单测 / 36 类**、`runGameTest` **All 214 required tests passed**；
      反向验证 3 条精确失败后恢复；**D93**。
      同时修掉上一轮留下的半反证状态：恢复 LOADOUT 写回，并把战斗武器槽改成**副本解析**
      （否则写回无法被任何测试区分）。

- [x] **S4-4a 修订一 / PR #64** `9abfd02`：安装入口拒绝**非默认组件**配件
      （新 `Outcome.MODIFIED_ATTACHMENT`，不消耗、不快照、原栈不动），卸下仍返回默认栈；
      `AttachmentInstallGameTest` +4（改名被拒 / `custom_data` 被拒 / 卸下给默认栈 / 同款未满堆合并）；
      `build` **278 单测**、`runGameTest` **All 204 required tests passed**；反向验证 2 条精确失败；
      新增 **D92 修订一**（索引行同步，未占用 D93）；完整组件保留 DEFERRED。

- [x] **S4-4a / PR #61** `fd1c1d5`：配件物品（`g2xmc:suppressor` / `g2xmc:scope`，16×16 占位美术）
      + 服务端 `AttachmentInstall`（独立 `Outcome`、只消耗 1 个、背包满拒绝不丢件）+ debug 门控的
      `/g2 attachment …`；`AttachmentInstallGameTest` 10 条 + `AttachmentItemResourceTest` 3 条；
      `build` **278 单测** / `runGameTest` **All 200 required tests passed**；8 项反向验证已记录；
      新增 **D92**；UI/C2S/配方/掉落/正式美术 DEFERRED（S4-4b）。
- [x] **#56 P3 修复**：`WeaponAttachments.STREAM_CODEC` 加与 `CODEC` 等价的校验
      （共用 `rejection`；解码 `DecoderException`、编码 `IllegalStateException`）；
      `AttachmentCodecTest` +4 条（14 → 18），反向验证三条精确失败后恢复；
      `build` 273 单测 / `runGameTest` 189 全过；D89 与 PLAN §8.8 措辞改为准确表述。
- [x] **issue #55 / PR #57** `2fce154`：战斗模式数字键守卫（D90）；并入 `b3c53dc` 后
      275 单测 / 190 GameTest；三项反向验证已记录；真实客户端 NOT RUN。Draft 等审核。
- [x] **#42** 已 squash 合入 `0c24633`；255 单测 / 183 GameTest。
- [x] **#47** 已 squash 合入 `cc19d72`；255 单测 / 185 GameTest；审核 APPROVE（评论 7668499850）。
- [x] **#53** 云端文档 PR `701357f`：本地审核 APPROVE（评论 7668400233），等云端合并。

## 等待外部决定（程序组不擅自推进）

- [ ] **#102 `c93be55`（Draft）**：服务端配置 combat 模块 downed/session（D103）；402 单测 / 47 类、
      282 GameTest；等审核/owner 处置。若要求修改，只改这 5 个配置值与接线/测试，不要顺手迁移其它
      combat 模块，也不改默认行为。
- [x] **#97 `cc84ee5`（已合入 main `d5ee5b2`，D102）**：S6-3 受击反击优先于搜索；398 单测 / 47 类、
      278 GameTest；#100 记录在 `554887b`。
- [x] **D80 槽位同 tick**：已设计并实现为 **D91**（#67 `f4e9636`），见「已完成（本轮）」。
      仅覆盖已挂钩的 `Inventory` 写入口，残余见 D91；**普通玩家入口仍关闭**；合 PR ≠ 实机通过。
- [ ] **#34 `154732b`**：等测试组按新 SHA 复跑；处理赠品/坏回执/双人闸门后再谈 Ready。
- [ ] **N-4 实机判据（D95 决策 5，交测试组；程序组不代跑，状态 `NOT RUN`）**：证明「离怪最近」
      而不是「离爆炸最近」——把一只**正常生成**的尸变体放在与爆炸点**同层**、且在 `40×20×40` 盒内；
      两名玩家，一名**离爆炸更近**、一名**离怪更近**；触发爆炸（`DangerZones` slam 或 BOMBER 自爆）
      后**断言实际目标 = 离怪更近者**。
      **不要**用「怪物有没有走到那条玩家身边」当证据（寻路/视线/地形/AI 冷却都会影响，两种规则
      也可能走到同一个人身边）；**不要**用事件/快照/半径对不对代替（那正是 D95 修掉的假证据）。
      需要等 **#73 合入**后在 main 上跑，否则测的是缺陷版本（目标响应为零）。
      **#73 已合入 main `5ab0d74`，所以这条现在可以在 main 上跑了**（不再是 BLOCKED）。
- [ ] **N-5 S5-2 实机判据（D96，交测试组；程序组不代跑，状态 `NOT RUN`）**：#76 合入后：
      ① 在**单人世界**里把一只普通苦力怕引到玩家附近并让它引信爆炸，确认 `NecromorphCreeper` 的
      引信爆炸在 `/g2 noise history` 里**恰好一条** EXPLOSION、来源是该实体、半径 20，
      而**原版苦力怕**爆炸**不出现在历史里**（这是 common 配置在集成服里真的生效的证据，
      `MixinEnvironmentTest` 只证明配置归属，证明不了加载）；
      ② 连续触发多次噪音（开枪/换弹/爆炸）后 `/g2 noise history` 的排版在真实聊天栏里可读，
      且超过 32 条后**只剩最近 32 条**、顺序与发生顺序一致；
      ③ 引信爆炸后 20 格内的尸变体**目标**是否真的改到离它最近的玩家（不要用「它有没有走过去」当证据）。


## 下一步开发（优先级顺序）

1. [x] **S4-1 配件数据模型**：`AttachmentSlot`（muzzle/optic）、`WeaponAttachments` record、
       `G2Components.ATTACHMENTS` 持久化/网络 codec；空/缺省值必须与当前数值一致。
       已随 #56 合入 main `b3c53dc`（D89）。
2. [x] **S4-2 射击效果接入**：`WeaponActions.shoot` 读取配件——
       消音器只降 `NoiseBus` 噪音（不改伤害/命中），瞄具只收瞄准散布（不改腰射）；
       无配件时保持现有行为。已随 #56 合入 main `b3c53dc`。
3. [x] **S4-3 测试**：codec round-trip、无配件基线不变、消音器降噪、瞄具散布、
       非法组合拒绝；至少一条 GameTest，反向验证关键生效分支。
       已随 #56 合入（+18 单测 / +4 GameTest）。
4. [x] **S4-4a 物品 + 服务端安装/卸下**：`g2xmc:suppressor` / `g2xmc:scope` 物品（16×16 占位
       美术 + 定义/模型/语言）、`AttachmentInstall`（`install`/`remove`，独立 `Outcome`，
       背包满拒绝且不丢件）、debug 门控的 `/g2 attachment …`；10 GameTest / 3 单测，
       `build` 278 / `runGameTest` 200 全绿；D89 未改动，新增 **D92**。已随 #61 合入 main
       `edd6cac`；复审修订一（拒绝非默认组件配件）随 #64 合入 `087e4a0`（D92 rev1）。
5. [x] **S4-4b-1 C2S 意图层**：两个只带位置的 `Serverbound*` 意图包 + **服务端自己解析**玩家背包/
   `PlayerProfile` 里的枪与配件栈（不信客户端给的栈引用）+ `RequestBudget.Channel.ATTACHMENT`
   （4/窗口，独立桶）+ `-Dg2xmc.attachments` 与 GAMEMASTER 双门控 + overlay 反馈；
   `build` 292 / `runGameTest` 214 全绿；新增 **D93**。PR **#65** 已以 squash 合入 main
   `3108e57`。**不含**屏幕/键位与获取途径。
6. [ ] **S4-4b 安装界面 + 获取途径**：屏幕与交互（含 HUD 图标/tooltip 镜像）、配方/掉落/商店、
   普通玩家入口开关；实机验收归测试组。开工前先看清：D91 已随 #67 合入，覆盖已挂钩的
   `Inventory` 写入口，残余见 D91；入口开关直接沿用「写计数 + 服务端复核」结论，不要再另起一套；
   新界面要不要复用 #65 的意图包也要在这里定（目前没有客户端发送代码）。
7. [x] **S5-1 噪音模型**：把 S4 消音器接到统一 `NoiseModel`，补事件级测试。已落地为 **D94**
   并**以 squash 合入 main `1ca95b1`**（PR #69，`feat/20261213-s5-noise-model`，feature head
   `9a8da8a`）：事件 + 模型 + 快照三层分离，枪声/换弹/爆炸统一入口，`build` 319 / `runGameTest` 227。
   剩余部分见下一条 S5-2。
8. [~] **S5-2 噪音的其余部分**（服务端部分**已由 #76（D96）做完**，等审核处置；剩余两项外包/后置）：
   1. [x] **Creeper 引信爆炸接进 `NoiseBus`**：`CreeperMixin` @ `Creeper#explodeCreeper` HEAD，
       common 配置，只对 `NecromorphCreeper` + `ServerLevel` 生效；真实引信 GameTest + 原版苦力怕
       对照；原版苦力怕静默。**#76 `80f0675`**。与 #48（`test/20261212-creeper-fuse`）的口径不冲突：
       #48 只观测原版 `swell`/`SwellGoal`，本条只发事件，两者没有共享断言。
   2. [x] **换弹是否受消音器影响**：**已决定为「不受」**（D96 决策 6，因子恒 `1.0`，
       关闭 D94 决策 7 的 DEFERRED）。要反转必须新开决策写明玩法理由，不是改一个常量。
   3. [~] **噪音可视化**：**云端工作组做 HUD（PR #75）**，程序组不做渲染；**#78（D97）已把它的
      服务端契约补上**（`g2xmc:noise_hud_v1` 只读快照、门控、频率、字段上限都在 D97 正文里）。
      调试粒子（每 4 game tick 的 `NOTE`）仍在。**剩下的是云端组的画面 + 测试组的实机观感**，
      本组不代做、也不把它的结果算进本切片的测试数。
   4. [x] **事件历史**：`NoiseBus` 有界 **32 条 FIFO** 历史 + `history()` 只读副本 + `clear()`
       一并清空 + `/g2 noise history`（debug 门控）。生命周期仍是 D34 的服务器级静态量。
       **按 kind 分桶/统计、下发客户端、持久化**仍未做（D96 DEFERRED 5/6）。
   5. [ ] **玩法平衡**：`EXPLOSION_BASE_LOUDNESS = 1.0`、权重 2.5、上限 128、历史窗口 32
       都是作者锚点（原作表没有 noise 列），要等 S6 敌人听觉状态机落地后再调。
9. [x] **S5-3 只读噪音快照（D97，#78 `9fd166e`，Draft）**：`g2xmc:noise_hud_v1` 把
   `NoiseBus` 窗口的最新 8 条下发给**有权限的**客户端，字段是 kind / 位置 / 半径 / 来源 /
   维度 / `sequence` / `gameTime`；`clientboundPlay` 注册且**没有任何接收器**（只读是结构事实），
   **不新增 C2S 入口、也不新增 `RequestBudget` 通道**。门控 = `-Dg2xmc.noiseHud=true` 且
   `commands/gamemaster`（+ `canSend`）；频率 = ≤1 包/20 tick 且仅当窗口变化。
   `build` 349/41、`runGameTest` 240；六条反向验证。**不做客户端 UI/渲染**（云端组消费）。
   剩余：真实客户端解码/HUD 画面/多人/**原版客户端** NOT RUN（见 `HANDOFF.md` 本节末）。

## 收尾 / 记录

- [ ] 每完成一项：更新 `HANDOFF.md` 的 PR 表与基线、`PROGRESS.md`（产品进度）、
      必要时 `DECISIONS.md`；PR 描述与实际 commit/test 数一致。
- [ ] 不把未跑的实机项写成 PASS。注明 NOT RUN 或 BLOCKED 及原因。

## 已完成（保留索引）

- [x] **D86 两步**：#42 合入 `0c24633`，#47 合入 `cc19d72`；255 单测 / 185 GameTest。
- [x] **issue #55 / #57**：数字键守卫（**D90**，初稿误记 D89——S4 先占用 D89）；`2fce154`
      并入 main `b3c53dc` 后 275 单测 / 190 GameTest。
- [x] **#56 / S4-1+S4-2+S4-3**：合入 main `b3c53dc`（D89）；main 基线 273 单测 / 189 GameTest。
      唯一剩余 S4 项是 S4-4（物品/获取/安装 UI）。
