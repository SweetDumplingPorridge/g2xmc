# GPT 全量实施交接（一次性任务包）

> 日期：2026-12-20  
> 仓库：`SweetDumplingPorridge/g2xmc`  
> 当前基线：`main = 6548d48`（D172 文档），产品代码基线 `e01047d`（D172）。  
> 当前基线计数：**437 单测 / 48 类、346 GameTest、Python 38 tests**。  
> 读者：接手剩余实施的 GPT 会话；测试、回归和 bug 维护由项目维护者/当前测试协助者后续负责。  
> 使用方式：**先完整读完本文件，再读指定权威文件；不要跳过任何硬约束。**

---

## 0. 给 GPT 的直接启动指令

```text
你是 G2xMC 的全量实施组。你的任务是在不违反 AGENTS.md、MITNC 许可和 Owner 裁决的前提下，
逐项完成本仓库尚未完成的已授权工作，并给出可复现的实施、测试与未验证清单。
测试组/维护者的后续验收由项目维护者负责；你负责把代码、测试、文档做到可交付状态。

开工顺序：
1. 读 AGENTS.md、CONTRIBUTING.md、docs/PLAN.md、docs/ENVIRONMENT.md；
2. 读本文件 handoffs/gpt/HANDOFF.md（当前任务包与全部剩余项）；
3. 读 DECISIONS.md 中 D1–D172（至少索引、D48、D56、D87、D91、D101–D111、D118–D172）；
4. 查看 GitHub issue #118/#119/#120 的最新 Owner 评论和开放 PR（见本文件 §6）；
5. 按 §7 的 WP 顺序实施；每个 WP 先确认权威证据和未决口径，再做小步提交；
6. 每个行为改动必须有测试、反向探针、文档同步；不能实测的明确写 NOT RUN/UNVERIFIED；
7. 最后按 §9 模板汇报。不得把无头 GameTest 写成真实客户端/专服/多人 PASS。
```

---

## 1. 最高优先级硬约束（违反即停）

### 1.1 许可与归属（本次已改动）

- 本仓库从 2026-12-20 起使用 **MIT + NO CLAUDE License (MITNC-1.0)**：
  - 根 `LICENSE` 已替换为 MITNC-1.0 完整条款，版权行 `Copyright (c) 2026 G2xMC`；
  - `fabric.mod.json` 的 `license` 为 `LicenseRef-MITNC-1.0`；
  - `README.md` 有新许可声明与 badge；
  - 第三方声明移到 `THIRD_PARTY_NOTICES.md`，**不要删除或覆盖**。
- 核心限制：**禁止 Anthropic, PBC、其关联公司、人员、代理、Claude 及相关模型/产品/训练与评估自动化管线使用本 Work**；具体定义见 `LICENSE` §2（Excluded Party）。
- 不要把它称为 OSI 开源/自由软件；MITNC 是 source-available 且带 Excluded Party 限制。
- 不要更换、弱化或删掉 LICENSE 的 NO CLAUDE EXCLUSION；新增文件/子项目也继承同一许可和 NOTICE/FLOW-DOWN。
- 遵守原作品授权边界：
  - 不使用原作的像素、字体、模型、音频、原图等未授权素材；
  - 原作数据/图标只作重绘参考；`docs/PLAN.md` 决策 8 允许占位图；
  - 不复制第三方依赖源码、JAR 或资源；不因任何功能自行引入第三方库。

### 1.2 工程/版本/架构不变量

- Minecraft 26.2、Fabric Loader/API、Loom、Gradle、JDK 25 固定在 `gradle.properties`；**不得擅自升级/降级**（含 Dependabot PR #83/#84）。
- 目前不新增第三方库；不引入 GeckoLib/Gun Core/SmartBrainLib/YACL 等；客户端 GameTest 基建（`fabric-client-gametest`）在 PLAN 决策 9 中明确 **Deferred**，未获新授权不得改 build 配置接入。
- Minecraft/Fabric API 调用必须先在 `.dev-sources/`（或 `javap`）核对 26.2 源码，不得凭 1.21 记忆编写；旧 1.21 教程不可靠。
- `src/main/java` 只放 common 代码，不能 import `net.minecraft.client.*`；渲染只在 `src/client/java`；不直接调用 GL；服务端/渲染线程不做阻塞 I/O 或 sleep。
- 服务端权威：客户端只发意图、服务端重读权威状态；绝不把客户端槽位/物品/变更当作权威。
- 注册表只在 mod 初始化阶段注册；持久化/网络组件要显式 codec，round-trip 测试。
- 不提交 `.gradle/`、`build/`、`run/`、`.dev-sources/`、日志、存档、真实 Minecraft 目录、密钥。
- 不删除/跳过/弱化已有测试；不吞异常掩盖真实失败；不能用 GameTest 替代真实客户端/多人/重启验收。
- 不 force-push/amend 已发布提交；不擅自 push main/合并他人 PR；按 `CONTRIBUTING.md` 从最新 `origin/main` 开分支/PR。
- 开发期合并与发布分开（D87）：默认关闭的原型可按 D87 合入，但**普通玩家入口/公开发布必须单独验收和 owner 决定**。

### 1.3 文档与决策纪律

- 决策编号只增不改：当前 D1–D172 已占用，**新编号从 D173 起**，不得复用空号；被推翻的条目保留原文并标「已取代 → Dxxx」。
- `DECISIONS.md` 索引行和正文标题必须同步；`DecisionsIndexTest` 必须保持通过。
- 每个工作包更新 `PROGRESS.md`（顶部加新条目）、`CHANGELOG.md`、`README.md`（如命令/现状变化）、`docs/PLAN.md` 的状态段（仅追加事实，不改写授权边界）和对应 `handoffs/` 记录。
- 不把早期 review 里的过时数字/旧交互写成现状（见 §8）。

---

## 2. 当前事实基线

### 2.1 已合入主线（截至 `main = 6548d48`）

- M1/M2 工程骨架、9 枪注册、弹药/备弹、换弹/伤害管线/暴击/背身/弱点、角色六人、天赋 123 条、技能组、经济点数、弹药铸造机、战斗模式/四槽/翻滚/瞄准/后坐/近战、HUD、噪音/听觉状态机、S3 背包进食/手动拾取/窄屏列表、S4 消音器/瞄具配件和意图/安装 API/开发补给、S5 噪音模型/目标响应/爆炸/大气窗口/只读快照、S6 听觉状态机和受击反击/LKP、P4 品质/单 VIT 词条/套装 2–4 件自定首片/固定种子掉落表/品质权重原型、P5 拆解机账本/方块/36 槽机器/菜单/正式回收表和价格基数资源/候选校验、P4 掉落保底被 D134 撤销为非正式原型。
- 配置模块迁移：`hearing/noise`、`combat` 全部已有模块（D101、D103–D111）；只剩当前未使用的 `SPRINT_COST_PER_SECOND` 未迁（见 `docs/PLAN.md` §10）。
- S08 食物链 D145–D172 全部是**未接线只读原型**，没有物品注册/掉落/真实 HP/背包/UI/客户端；`S08CharacterCounts` 六槽形状也未接 `Profiles`。

### 2.2 关键代码入口

- `src/main/java/dev/g2xmc/G2xmc.java`：`GameplayData.init()` → `G2Components` → `G2Items` → 经济/方块/实体/事件/听觉/命令/网络注册。
- 数据资源：`src/main/resources/data/g2xmc/gameplay/`（`catalogue.json`、`s08_food_table.json`、`recycle_table.json`、`price_bases.json`、`quality_weights.json`、`weapons.json`、`skills.json`、`talents.json`、`characters.json`、`stats.json`、`armor.json`、`economy.json`）。
- 物品注册：`registry/G2Items.java`、`registry/G2Components.java`。
- 客户端：`src/client/java/dev/g2xmc/client/`（HUD、screen、渲染器；注意 `Minecraft` 无 `screen`，用 `Gui.screen()`）。
- 解码资料：`tools/gameplay/decoded/`（含 `item_tables.json`、equipment/attachments/talents/sets 报告与 JSON）；工具脚本 `tools/gameplay/`；测试 `src/test/java`、`src/main/java/**/gametest` 与 `tools/gameplay/tests`。

### 2.3 当前计数与命令

- 本机验收（在 2026-12-20 基线上实测）：

```bash
export JAVA_HOME=/path/to/jdk-25       # JDK 25；本机按操作者环境设置
./gradlew build --rerun-tasks --console=plain --no-daemon
./gradlew runGameTest --console=plain --no-daemon
python -m unittest discover -s tools/gameplay/tests
```

- 当前结果：437 unit / 48 classes、`All 346 required tests passed`、Python 38 tests；`DecisionsIndexTest` 6/6。
- 需要网络/镜像时使用环境变量配置代理；不把代理主机/端口写入文档或提交。

---

## 3. 全仓库未完成项总表（按类别）

> 状态说明：**已授权未做** = `docs/PLAN.md` §7 / 既有 owner 决定已授权，可直接按证据做；**原型未接线** = 代码/数据已有但未进入生产路径；**待 Owner/证据** = 语义/数值未定，先解码或保留明确 UNKNOWN，不得臆造；**非授权** = 明确 out-of-scope/尚未批准，不要擅自开工。

### A. 文档、工具与仓库卫生

| 项 | 来源 | 现状/要做什么 | 状态 |
| --- | --- | --- | --- |
| A1 README 真值同步 | `README.md:15-27,53-54,131,203-204`；`docs/PLAN.md:146-148` | README 仍写 2 角色/1 把枪/52 单测/22 GameTest/只有少量枪械等；更新现状、测试数字、路线图、命令与实际模块，保留“not full port”诚实边界 | 文档，立刻可做 |
| A2 PROGRESS 欠账 | `PROGRESS.md:3` 停在 2026-12-13 D85；`handoffs/program/TODO.md:435-438` | 补 D86–D172 的实际交付/未验证记录或明确重构历史索引；当前最新事实以本文件+DECISIONS为准 | 文档，立刻可做 |
| A3 docs 索引/状态漂移 | `docs/README.md:12-25`；`docs/物品数据导出-使用说明-v0.1.md:149-156`；`docs/通用功能接入评估-v0.1.md:31-37` | “属性/装备未实现”、导出说明“描述/价格待生成”、评估“草稿/规划”等过期；标注已被 D62/D115/D121/D124/D135 取代 | 文档，立刻可做 |
| A4 验收清单重写 | `docs/验收清单-v0.1.md:14-83` | A–G 共约 34 项未验收且 B2–B4/C1 仍是旧右键/旧护甲/旧 HUD；按当前战斗模式/UI 重写并标注真实客户端归测试组 | 文档，立刻可做 |
| A5 旧用户文档过时口径 | `docs/PLAN.md`、`docs/G2xMC-开发计划书-v0.1.md`、`docs/详细设计-属性与装备-v0.1.md`、`docs/逻辑实现文档-v0.1.md` | 明确标注已被后续决策取代的口径：3 槽→当前四槽；单维 500→282；P4 “pity floor” 被 D134 撤销；Gun Core/第三库不采用；datapack 覆盖 out-of-scope；Boss 框架不在此里程碑 | 文档，立刻可做 |
| A6 `import_workbook.py` `r:id` 解析 | `PROGRESS.md:385`、`docs/REVIEW-ECONOMY-CATALOGUE-2026-12-06.md:17-21` | 当前按标签顺序猜关系 ID/路径，非常规 XLSX 可能错表；改为解析真实 `r:id`/关系路径并补合成工作簿回归测试 | 工具修复，可做 |
| A7 PLAN 决策索引机器校验 | `handoffs/program/TODO.md:446-450` | `DecisionsIndexTest` 只校验 `DECISIONS.md`；补只读测试检查 `handoffs/program/PLAN.md` 索引引用没有悬空/重号（或显式白名单） | 测试/文档，可做 |
| A8 旧记录 P3 清理 | `handoffs/review-todo.md:46-48,78-79` | D92/D93 编号说明、D93 “9→10” GameTest 数字、`pickSlot` 断言等；只在改对应文件时带掉，不削弱测试 | 文档/测试，低优先 |
| A9 根 `HANDOFF.md` 过期共享事实 | `HANDOFF.md:14-235` | 仍写 2026-12-13 D130/314 GameTest；更新共享事实到当前基线（或改为指向各组最新 handoff），不要覆盖各组细节 | 文档，收尾时做 |

### B. P4 物品/装备/掉落/结构（大块未完成）

| 项 | 来源 | 现状/要做什么 | 状态/阻塞 |
| --- | --- | --- | --- |
| B1 全量物品定义与注册管线 | `docs/PLAN.md:159-161`；`docs/REVIEW-G2还原度-v0.1.md:171-200`；`PROGRESS.md:399-435`；`G2Items` 目前仅 9 枪+配件+锚点装备+旧资源物品 | 生成/注册 666 装备 + 其余 1516 行物品（装备 666 / 使用 105 / 金属废料 137 / 甜食材料 36 / 杂货贵重 443 / 技术资料 53 / 强化部件 76，具体分类按解码 `item_tables.json`）；需要 Item.Properties、模型/items 资源/语言/占位图、组件生成、数据引用校验；不能沿用未授权原图 | **已授权未做**；占位图允许，不阻塞 |
| B2 词条/强化/重铸 | `docs/详细设计-属性与装备-v0.1.md:77-162,194-201`；`DECISIONS.md D115`；`PROGRESS.md:399,435`；`tools/gameplay/decoded/` | 目前仅单个 VIT 词条原型；55 条词条池、每件装备允许池/随机范围、强化件 76 种、强化上限/重铸三模式/合并规则未实现；需要把词条通道映射到现有 `StatChannel`/自建数值层，不能映射到不存在的系统 | **已授权未做**；部分通道需统计/数值层扩展；未知字段标 UNKNOWN |
| B3 75 套正式套装 | `DECISIONS.md D118/D125`；`docs/详细设计-属性与装备-v0.1.md:137-162`；`tools/gameplay/decoded/equipment_sets.json`（若有） | 目前仅 field+lucky_charm 自定映射套装 1；其余 74 套、230 件正式归属、正式通道、4 件档比例均未接；保留现有 `EquipmentSetBonuses` 不叠档语义 | **原型/自定映射**；正式归属/4 件比例需先核对解码数据和 owner 裁定 |
| B4 自建 6 个装备槽与装备界面 | `docs/PLAN.md:138,159-161`；`docs/REVIEW-G2还原度-v0.1.md:190` | 原版槽位优先、溢出自建 6 槽（gloves/belt/coat/back/charm/special）容器+Menu+Attachment/Attribute 净零；当前只原版槽位/副手；需设计契约、持久化、网络界面 | **已授权未做**；先依赖 B1/B2 |
| B5 品质掉落生产链接线 | `DECISIONS.md D119/D126/D132/D134/D138/D141`；`docs/PLAN.md:260-299` | `SeededLootTable`/`FormalQualityWeights`/`QualityLootRoll`/`PityLoot` 目前未接生产；需要敌人/箱子掉落、品质权重掷骰、cohort/small-normal-big/等级门控、物品与词条生成；**不得重新引入自创 pity**；S08 是唯一已确认原作的必出机制 | **已授权未做**；cohort/等级门槛若有原作证据按证据，否则保留明确待 owner |
| B6 4 类结构 | `docs/PLAN.md:161-162`；`docs/REVIEW-G2还原度-v0.1.md:104,193` | 只有神印结构；缺 supply camp / infection nest / boss arena；Boss 框架按 PLAN 决策 3 不在当前里程碑，可先实现非 Boss 结构，boss arena 是否占位/延后需 owner | **已授权未做**；boss arena 需 owner 边界决定 |
| B7 护盾发生器/护甲容量持久化/修甲台 | `DECISIONS.md D48`；`docs/PLAN.md:195-197`；`docs/内容清单-v0.1.md:144-145,185` | 护盾值目前无“装备发生器才生效”约束；护甲容量池当前会话态、无持久化、无修甲台；D48 R3/R4/R8 仍有一些待裁定（覆盖率是否分离、忍痛是否延迟、爆炸归类） | **已授权未做**；详细规则部分待 owner |

### C. S08 食物与背包链（当前最具体的未接线原型）

| 项 | 来源/现有类 | 现状/要做什么 | 状态/约束 |
| --- | --- | --- | --- |
| C1 静态门禁补齐 | 新解码 `USE_check_can_use_food?`（本轮只读调查：`can_use = !(ragdoll_stop_input || Is_death? || Is_down/GetUp_anim || resistence_anim || Is_using?)`，需在原始 JSON 复核后再编码）；`FoodUsePreview`/`S08FoodService` | 将真实可用性门禁加入只读预览/测试，记录所有输入语义；不要把推断状态当真实运行 | **证据可做**；先用原始资产复核 |
| C2 六角色 S08 槽位接持久化 | `S08CharacterCounts`、`S08FoodTalent`、`Profiles`、`S08FoodService`；D155–D160 | 当前 `Profiles.S08_FOOD_TALENT` 仍单附件，六槽原型未接；需按活动角色持久化/切换/默认 1/ready；解决重登 sentinel（1 与 armed）歧义只能按已解码证据，无法证明的保持明确 UNVERIFIED 并测试静态默认 | **原型未接线**；真实重登/切角色语义仍 UNVERIFIED，先查原作或保持兼容 |
| C3 11 个 S08 食物物品定义/注册/资源 | `s08_food_table.json`、`FormalS08FoodTable`、D146/D151/D161/D164；`G2Items` | 11 行已有 name/kind/rarity/price/type_text/flavour/icon 原始值，但没有 Item.Properties、营养/效果、icon→贴图映射、items/model/lang/注册；营养/效果仍未知，不能用占位当作已还原；先做物品壳+占位资源并保持未知字段显式 | **已授权/数据已备**；营养/效果/icon 映射未解码前需 owner 或继续解码 |
| C4 HP 恢复/门禁/显示数值接线 | `S08FoodHeal`、`FoodUsePreview`、D162–D166 | 只读原型已实现公式/门禁/clamp/百分比/`{X}`；需接真实玩家 `HP_max`/`HP_current`、`S3_on` 来源、三项增益真实单位、`reset_HP_step`、`OFL_HP_check`、skill CD、动画与物品消耗；保留 `amount` clamp 与 `displayPercent` 无 clamp 的差异 | **原型未接线**；`{X}`/营养/效果/增益来源未知，先解码/裁定 |
| C5 背包选择/移除与 MC 栈映射 | `FoodBackpackSelection`、D167/D170/D172；Owner #118 评论 `7882685271` | 已区分 `itemIndexState`（候选 `item_index_state_144`）与 `itemIndex`（移除键 `item_index_2`）；仍需按 MC 服务端实际槽位/堆栈实现选择/移除；**不得从原作数组删整行直接推导 MC 扣减数量**；保持输入副本/只读预览测试 | **原型未接线**；Owner 明确以服务端槽位/堆栈为准 |
| C6 死亡顺序/掉落 hook | `S08FoodDrop`、`S08FoodService.previewEnemyDeath`、`S08FoodTalent`、D147/D149/D153 | `LT_loot_update` 先于计杀；当前未接尸变体死亡、不生成物品、不清/改真实状态、未接 RNG 对齐；需在真实服务端死亡路径按 credited killer 顺序接线，处理 S8_on/友方 AI/六角色状态 | **已授权目标**；RNG/友方 AI/独立 S8_on 需证据或 owner |
| C7 S08 UI 展示/实机 | `S08FoodHeal.formatTypeText`、UI 解码 D164；现有客户端入口 | 接 tooltip/提示与实际 UI 刷新；真实客户端画面/物品栏/重登/多人 NOT RUN，归测试组后续 | **原型未接线**；不可用 GameTest 代替画面 |

### D. P5 经济/工作方块与 M2 营地

| 项 | 来源 | 现状/要做什么 | 状态/阻塞 |
| --- | --- | --- | --- |
| D1 拆解机正式产出/定价 | `docs/PLAN.md:184-258`；D123–D144；`recycle_table.json`/`price_bases.json`；#119 Owner | 现有 36 槽机器、漏斗送入、账本/菜单/管理员门、5 scrap 测试夹具、515 行原始回收量与 `RecycleMidpoint` 候选；**正式整数产出/取整/随机范围、515 行到物品定义/组件、生产定价/取整、普通玩家入口、外部漏斗抽取规则均未定/未做**；D150 的 340.2/37.8 等只是候选核对值，不得直接写成正式掉落规则 | **正式化部分待 Owner/证据**；外部漏斗抽取 owner 未定；不得改 `3→6` 弹药台 |
| D2 其余 P5 工作方块 | `docs/PLAN.md:163-164`；`docs/内容清单-v0.1.md:174-186,349-402`；`docs/逻辑实现文档-v0.1.md:573-648` | 狸猫超市、仓库、洗点、护甲台、武器台、委托板全部未实现；经济三货币已有基础；需要 P4 物品/价格/词条/装备先落地，未知价格/数值标 UNKNOWN | **已授权未做**；依赖 B1/B2/B3 |
| D3 弹药铸造机完整 9×8 表/升级 | `docs/内容清单-v0.1.md:75-91`；D57/D59 | 当前仅 `3 scrap → 6 rounds` 单项闭环；原作 9 枪 × 8 弹种（13 行→8 枚举）、8 弹种物品、9×8 转化表、升级（3500 科研点/级、+5%、LV4）等未接；不得擅自改现有弹药台锚点，需按原文/owner | **部分授权/需继续解码** |
| D4 M2 营地/设施生产层 | `PROGRESS.md:163-177`；`docs/STATE-OWNERSHIP-M0.md`；issue #31；PR #34 | 已有纯 `FacilityAuthorization` / `FacilitySettlement` 内核；未接 `SavedData` Journal/Effects、真实扣款/授权/赠品去重、方块/UI/网络/重启恢复；#34 为旧 Draft、有冲突与未过闸门；`worldId`/存储格式/退款易主仍待定 | **内核已合、生产待 owner**；先跑/复核 #34 剩余项，勿把内存测试当真实恢复 |

### E. P2/P3 剩余（配件/武器/角色/天赋/配置）

| 项 | 来源 | 现状/要做什么 | 状态/阻塞 |
| --- | --- | --- | --- |
| E1 多弹种/备弹 | `docs/REVIEW-G2还原度-v0.1.md:69,182`；`docs/内容清单-v0.1.md:55-91,176-186`；`weapons.json` | 9 枪的 `ammo_type` 仍全 `ammo_light`；13 行→8 枚举弹种、8 弹种物品、备弹分弹种、消耗/补充规则未做；与 D3 联动 | **已授权未做**；需先核对 26.2 物品/组件模式 |
| E2 完整配件 8 槽/107 行/来源 | `docs/PLAN.md:560-583`；D89/D92/D93/D98/D99/D120；`tools/gameplay/decoded/ATTACHMENTS-REPORT.md` | 只有消音器/瞄具、8 槽中的 muzzle/optic 子集；完整 8 槽（laser/grip/knife/butt/mag/scope/muzzle/tripod，以解码为准）、109/107 行定义、正式兼容表、正式获取/掉落/商店、LOADOUT 逐槽、完整组件保留均未做；普通玩家入口关闭；当前开发补给是测试用途 | **已授权未做**；完整 8 槽/来源/正式兼容需解码证据/owner 批准；复用既有 C2S 自解析/门控 |
| E3 角色技能/被动剩余内容 | `PROGRESS.md:805-808`；`docs/PLAN.md:139-142`；`docs/详细设计-属性与装备-v0.1.md:48-57` | 六角色定义/切换已有，但 nue/res/ten/yuk 技能组/被动仍显式未定，ten/yuk 数值 UNKNOWN；角色 3+2 重排（aya 3+mmj2）仍需单独 owner 决定；当前 HUD/键位耦合 | **部分已授权/内容需证据**；3+2 不得擅自改 |
| E4 天赋效果/特殊层/自动节点 | `PROGRESS.md:760-762,573-574`；`DECISIONS.md D55`；`docs/内容清单-v0.1.md:95-131` | 123 条数据/4×11 UI/裁决/51 点自动节点已做；`TalentModifiers` 仅接少量通道，约 58 键对应 MC 不存在系统，64 条纯脚本效果 `effects: []`，33 条单级名单未标，special 无第 11 层；自动节点与满级同色 | **已授权先数值型/机制型待证据**；special 第 11 层不得臆造 |
| E5 迁移/存档边界 | `PROGRESS.md:522-536`；D56；`docs/STATE-OWNERSHIP-M0.md` | `SchemaCompat.preservingUnknown` 已做；`WeaponLoadout` 内部未知字段仍丢；未来 schema 仅日志无玩家可见提示；完整版本迁移链未实现 | **部分已授权；未来 schema 提示 A/B/C 待 owner** |
| E6 战斗状态/交互边界与实机收尾 | `PROGRESS.md:306-322`；`docs/PLAN.md:499-509` | 持枪锁定/收枪 device 白名单/快捷栏已做，但 E 键容器/服务端 `handleContainerClick` 留后续；配置迁移只剩未使用 `SPRINT_COST_PER_SECOND`；所有真实客户端/专服/多人/热改配置 NOT RUN | **部分授权/验证归测试组**；`HURT` 噪音发射点保持 OFF（#120 owner）；不要自加 |
| E7 通用功能路线 | `docs/通用功能接入评估-v0.1.md`；D79 | 已评估 5 项；普通玩家背包进食/附近点选仍原型；倒地/翻滚、夜巡/感染/雷暴、指南针/手册等候选暂缓；Patchouli/除 PickLoot 外联调未执行；不得擅自接入或复制第三方 | **待新授权** |

### F. 历史/明确未授权项（不要擅自开工）

- **Boss 框架/16 个 Boss/月族/额外尸变体类型**：`docs/PLAN.md` 决策 3 明确“无 Boss 框架”；`docs/详细设计-敌人与Boss-v0.1.md` 是未来设计，不是当前任务。
- **3+2 技能重排**：D36/PLAN 决策 7 明确需单独决策。
- **Datapack 覆盖/热重载**：PLAN 决策 5 out-of-scope，当前 classpath JSON。
- **客户端 GameTest 接入**：PLAN 决策 9 Deferred（改 build/source set 需要 owner）。
- **新增第三方库/升级 MC/Fabric/Loom/Gradle/JDK**：AGENTS §1 禁止；Dependabot #83/#84 不要直接合并。
- **M2 新规则/营地付费 UI**：内核已有，生产接线与 worldId/退款/易主等需 owner；不得把 #19/#27 旧草稿当成现授权。
- **调试命令默认开放/普通玩家入口开放**：未获得实机验收和 owner 单独决定前保持关闭。

---

## 4. 最新 Owner 裁决与已验证证据（必须遵守）

1. **#118 Owner 评论 `7882685271`（D172 背景）**：
   - 原作候选判断读 `item_index_state`，移除比对 `item_index_2`；Java `Candidate` 已拆 `itemIndexState`/`itemIndex`；
   - 测试用两行 state 均 668、移除键 101/202；移除第二行后第一行仍在；
   - **接 MC 以服务端实际槽位/堆栈为准，不能从原作数组删整行直接推导 MC 扣除数量**；
   - D171 排除表是显式八项（40/168/197/216/225/256/266/625），不是品质规则；装备 15 为同 `NewEnumerator7`/quality6 但未排除的负对照。
   - 原写入方证据：`LOCO_item_buy_EQ_to_backpack`（Export2859）/`_custom_index`（2860）/`LOCO_item_loot_EQ_to_backpack`（2525）设置 `item_index_2 = EQ_index`、`item_index_state_144 = STR_EQ.item_index_state_144`；`EQ_fix_item_STR`（3102）按二者分别匹配/构建。
2. **#118 D134（2026-12-19T06:41:09Z）**：保底完全按原作、不自创；v1.0.52 调查确认敌人/宝箱/商店/任务无连续未中保底；唯一确认必出是 S08 食物天赋（30/20/10 杀、击杀者、6 角色跨存档）；`LootPity`/`PityLoot` 保持未接线原型、不得接生产。1.0.54/实机未核对。
3. **#119 Owner 裁决（2026-12-19；D129/D136/D150）**：
   - 可回收物品以原始数据非零 `bullet_rate`/`price_bullet` 判断，不以类别作二次门槛；零值跳过不扣物；
   - 输出配置的回收量、作为 scrap；D123 的 5 scrap/item 是测试夹具，非正式产出；弹药台 `3 scrap → 6 rounds` 不改；
   - 机器按原版槽位序跳过空/不可回收，处理首个可回收，不排序、不按 stack count 选；漏斗可送入；外部抽取规则未定（当前 `canTakeItemThroughFace=false`）；
   - D144/D150：装备价格必须用原始 `quality_enum`（如 144 为 `NewEnumerator6`、基数270→候选340.2；误用展示品质4会226.8），杂物771原始 450，装备395回收零；候选 double 仅核对连接，正式整数/舍入/随机范围尚未定。
4. **#120 Owner 裁决（2026-12-19）**：`HURT` 噪音维持关闭，保留 D102 受击反击；`2r × r × 2r` 范围不变；D148/D154 窄屏布局几何已测试但真实客户端画面 NOT RUN。
5. **S08 已解码/已原型事实（D162–D172）**：
   - `use_food_self`：`HP_max * clamp((1 + skill + equip + suit) * (0.05 + (S3_on ? 0.02 : 0)), 0, 10000)`；
   - `reset_HP_step(amount,false,false)`：要求本机受控，`down_reset=false` 拒绝 `Is_down?`/`Is_down/GetUp_anim`/`CC_TEN_down_skill_start`，`check_gain=false` 倍率1.0，`clamp(HP_current+amount,0,HP_max)`，调用 `set_HP_current`/`OFL_HP_check`；
   - UI `UI_item_hovered.update_block_4`：11 个 S08 行（main ordinal1/use ordinal1）都走 `{X}` → `Round(100 × fraction)+"%"` 分支，无 FClamp；`amount` 有 `[0,10000]` clamp、`displayPercent` 无 clamp；
   - 11 个 S08 global id：668,672,674,675,676,680,681,682,691,692,714（667 排除）；`s08_food_table.json` 已含 name/kind/rarity/raw price/type_text/flavour/icon；
   - `USE_check_can_use_food?`（Export3112）本轮只读解码结果：`can_use = !(ragdoll_stop_input || Is_death? || Is_down/GetUp_anim || resistence_anim || Is_using?)` —— 编码前请回原 JSON 核对并补回放测试；尚未纳入 Java。

---

## 5. 当前分支/开放 PR 处置表（2026-12-20 快照）

> GPT 不要盲目合并；逐项判断后开新分支或请求 owner。旧分支都是 Draft 或冲突，不能直接当主线事实。

| PR | 分支 / 状态 | 处置建议 |
| --- | --- | --- |
| **#150** `fix: block disassembly while its panel is hidden` | `tod/disassembly-hidden-panel`，`8631ef5`，Draft/CLEAN，2 commits，2 comments | **有效且值得做**：按最新评论 rebase 到当前 main，保留 `fitsPanel()` 同时拦绘制/鼠标/统一发送入口（主键盘+小键盘 Enter），补/运行 UI 行为测试；真实客户端小窗/恢复窗口 NOT RUN；槽位视觉 0–35 顺序可另开小改动 |
| **#135** `fix: show only current-dimension noise in the debug HUD` | `tod/noise-hud-current-dimension`，`c691cec`，Draft/CLEAN，1 commit，3 files，无评论 | **有效**：只渲染当前维度过滤（计数/列表一起过滤、保留顺序/快照/过期/门控/协议），已有单测；按最新 main 复核后合入流程；真实切维度画面归测试 |
| **#134** `test: wait for expected necromorph conversion results` | `tod/fix-conversion-gametest-wait`，`4d167ec`，Draft/CLEAN，3 commits，6 comments | **有效（测试稳定性）**：解决 main `skeletonKeepsItsBody`/cow 转化偶发失败；保留独立夹具名/类型/超时/cap 诊断，不弱化断言；复核延迟出现/错类型/无关实体；合入前在最新 main 重跑 |
| **#48** `test: exercise the real SwellGoal cache and active ignition` | `test/20261212-creeper-fuse`，`74b23e1`，Draft/CLEAN，1 commit，2 comments | **有效测试补强**：测试-only，补真实 `SwellGoal` 缓存/逐 tick 引信递减/主动点燃；按 #46/D83/D87 和最新 main 复核后合入（或并入转化测试稳定性工作），不宣称实机 |
| **#18** `feat: add a built-in G2xMC field guide` | `dot/field-guide`，`daa5990`，Draft，1 commit，1 comment | **有效但需更新**：内置只读手册，需按最新评论补 X 收枪/快捷栏接管/交互限制/战斗章节，检查 11 章/双语/章节清单/guide tests；无 Patchouli 新依赖；真实客户端改键/目录/小窗 NOT RUN；可在文档/客户端大改后合入 |
| **#34** `feat: M2 营地购买的持久化与可恢复结算` | `auto/20261210-0340-m2-camp-wiring`，`154732b`，Draft/CONFLICTING，15 commits，35 comments | **条件性/需重新基线**：先读 issue #31 最新评论；旧报告有余额预留、双存档落盘/回执、损坏回执等未闭闸门，最新评论称 P0-6 解除但 #31 不关闭；必须从当前 main 重建/复审，不把内存 recover 当真实存档恢复；未获 owner 明确批准前不合并/不做付费 UI |
| **#16** `fix: enable dependency verification with CI-generated metadata (SEC-07)` | `security/dependency-verification`，`aac9ef4`，Open/CONFLICTING，4 commits | **阻塞于可信上游证据**：需干净缓存/可信源生成 `verification-metadata.xml` 并逐项核验镜像哈希；网络/镜像哈希要 owner 裁定，不能伪造/照抄；未取得证据前不合并，保持 NOT RUN |
| **#37** `test: add MCTest 26.2 toolchain` | `feat/mctest-toolchain`，`094f9c7`，Draft/CONFLICTING | **测试工具链**：仅 dev/loopback，不进 jar/POM；不要把工具链和生产构建混在一起；等测试组/owner 决定是否恢复；当前主测试组用独立工具链记录，不是产品必需 |
| **#36** `tools: 美术组干净交接` | `feat/art-tools-clean-handoff`，`d869d5c`，Draft/CLEAN | **美术工具候选**：仅工具/文档，无授权素材；需 owner/美术组决定是否合并，不阻塞程序组；若用需复核路径/许可/避免覆盖 |
| **#35** `feat: 像素战术仪表与避难所天赋终端` | `feat/pixel-field-terminal-ui`，`5c21585`，Draft/CONFLICTING，7 comments | **历史/部分已被 #39 吸收**：注释说明 HUD 已 cherry-pick 到 #39；不要直接合旧冲突 PR；检查哪些文本/视觉/资源仍缺，按 owner 口径由美术/程序另切小切片 |
| **#20** `feat: sync combat resource bars to HUD (B7, D66)` | `auto/...b7-combat-bar-hud`，`3b3fad5`，Open/CONFLICTING，12 comments | **基本已被后续主线取代/过期**：当前已有 `CombatResourcesPayload` 等后续实现；不要直接合并旧冲突；核查剩余 HUD 视觉契约后按新分支处理 |
| **#23** `feat: preview: namespace items for the icon review` | `feat/preview-items`，`0f665e8`，Open/CONFLICTING | **美术/预览临时项**：不进入生产；等图标风格 owner 决定，可关闭/重开隔离预览 |
| **#11** `Icon generation pipeline (pixy)` / **#36** | `feat/icon-pipeline`，`fedf93a`，Draft，95 files/20 commits | **美术候选，未定稿**：pixy/engine16/模板三方案并行，风格口径/字体授权/素材台账未定；不要直接合并进生产/不要复制原作素材；等 owner/美术组收敛 |
| **#27** / **#19** M2 facility/sanctuary 设计 | `dot/facility-authorization-slice` / `dot/sanctuary-design-v02`，Draft/Open，旧基线 | **已被 #30/#32/main 内核与 `STATE-OWNERSHIP-M0` 取代**：不要按旧 draft 基线合并；当前参考 main + issue #31/#34 最新状态 |
| **#84/#83** Dependabot | `dependabot/...` | **不要合并**：版本固定策略/网络/镜像；只记录，不做升级 |

开放 issue：#118/#119/#120（P4/P5/S4-S6 追踪，Owner 最新评论见 §4）；#45（倒地三项修复已由 #46/D83 落地，待实机复验）；#22（战斗态交互/回血/物品栏接管，部分已由 #24/D67、#39、#44 解决，需收尾/验证）；#17（手册，对应 #18）；#31（M2，对应 #34）；#38（S3 设计，主体已实施但实机/T1–T8 待补）；#40（路线评估，文档已落）；#12（安全，剩 SEC-07/仓库设置/部署核对）；#9（美术图标流水线）。

---

## 6. 分组实施工作包（WP）与顺序

> 执行原则：先做无阻塞、能锁定事实的基础工作；每个 WP 独立分支/PR（或按仓库 D87 约定分批），每阶段结束都跑构建与 GameTest 并记录计数/未验证项。不要在一个巨型提交里混入全部功能。

### WP0 — 文档真值与工具收尾（先做，低风险）

- 完成 §3 A1–A9：README、PROGRESS、docs 索引/导出/评估/验收清单、旧口径标注、`import_workbook.py` 修复、PLAN 索引测试、旧 P3 文档清理。
- 更新根 `HANDOFF.md` 共享事实到 `main = 当前实现 head`，但保留各组边界。
- 产出：docs-only/工具 PR；验证 `DecisionsIndexTest`、`build`、`tests/tools`；提交 `docs:` / `fix(tools):`。
- 验收：没有把新玩法写进文档之外；没有触碰产品行为。

### WP1 — 可复现测试/稳定性与有效 Draft 收尾

- 处理 #134（转化 GameTest 等待）、#48（SwellGoal/引信）、#135（噪音 HUD 当前维度）、#150（拆解小窗输入）、#18（手册更新，若归文档/客户端）、#37 仅按测试组需要评估。
- 先 `git fetch origin`，逐 PR 以当前 main 为基线重建/复核；不要把旧 SHA 的 PASS 平移。
- 验收：每项均通过 `build`/`runGameTest`/`python-tools`（适用时）、CI 5/5、独立审核 APPROVE 按项目流程；真实客户端/多人 NOT RUN 如实标注。

### WP2 — P4 数据物品基础层 + 回收组件

- 完成 §3 B1 的物品注册/占位资源/语言/模型管线；把 `catalogue.json`/`item_tables.json` 与 1516 行映射落成可验证的数据驱动注册；生成/校验资源，保证 26.2 `assets/<ns>/items/<id>.json` 存在（D27）。
- 按 §4 #119：把正式 515 条非零回收行映射为 `RecycleAmount`/组件（保留 raw 字段；正式整数/舍入/随机产出未定前，不把候选值当最终定值；提供纯函数/测试/配置边界）；测试夹具与正式表分离。
- 扩展物品属性/组件：品质、词条、套装、回收、S08 食物壳；未解码的 nutrition/effect/icon 映射保持显式缺失，不填假值。
- 验收：注册数量/ID/资源与数据一致；单测/GameTest/反向探针；不触碰真实存档/客户端未验证声明。

### WP3 — S08 食物完整生产链（Owner 重点）

- 按 §4 Owner/D145–D172 + C1–C7：
  1. 先补 `USE_check_can_use_food?` 原证据复核与只读门禁测试（原 JSON 与原导出）；
  2. 将六角色槽位模型接入实际玩家附件（保留兼容/迁移策略）；无法验证的 sentinel/重生行为明确 UNVERIFIED；
  3. 11 食物物品壳/占位资源/数据校验与注册；营养/效果/图标未知不臆造；
  4. 恢复量/`reset_HP_step`/clamp/UI 百分比/`{X}` 接真实服务端 HP 与物品使用流程；
  5. 背包选择/移除按 **MC 服务端槽位/堆栈** 实现，不以原作数组整行删推扣除；
  6. 真实尸变体死亡 hook 按 `LT_loot_update` 先于计杀的顺序，生成候选并接状态/RNG/友方 AI/独立 S8_on 证据；未证独立 S8_on 时不要伪造；
  7. 头/客户端 tooltip/提示与所有 GameTest、反向探针、NOT RUN 清单。
- 验收：所有静态原型保持既有语义；测试覆盖默认1/ready、level3 首个候选、7→9、第8杀 arm、下一杀候选、六槽切角色/重启（可验证部分）、候选过滤/排除八项/字段区分、HP/门禁/UI、死亡顺序；实际客户端/重登/多人继续 NOT RUN/测试组。

### WP4 — P4 装备/词条/套装/掉落/结构

- 完成 §3 B2–B7（按依赖顺序：词条/属性通道 → 全套/自建槽/菜单 → 品质掉落生产接线 → 结构 → 护盾/护甲/修甲台）。
- 必须使用 `tools/gameplay/decoded` 的原始数据；对未知通道/数值/75 套正式归属/4 件档比例/cohort/等级门控/护甲规则先列证据和 owner 问题，不得编造。
- 掉落遵守 D134（不得自创 pity）；品质/词条/掉落测试用固定种子与反向探针。
- 验收：物品/套装/词条净值为零、存档/重载、GameTest 链路；客户端界面/画面归测试组后续。

### WP5 — P5 工作方块与 M2 营地

- 完成 §3 D1/D2/D3/D4：拆解机正式化（在 owner 裁定后）、剩余 6 个工作方块、弹药机 9×8/升级表（证据/owner 边界）、M2 真实 Journal/Effects/存档恢复（#31/#34 重新基线后）。
- 遵守 Owner #119：固定 5 scrap 仅测试；`3→6` 不改；外部漏斗抽取未定保持拒绝；不先接付费 UI；真实专服/重启/并发/双客户端归测试组。
- 验收：每个工作方块独立测试与反向探针；无生产入口擅自开放。

### WP6 — P2/P3 剩余 + 客户端/服务器边界

- 完成 §3 E1–E5：多弹种/备弹与弹种物品；完整配件 8 槽/107 行/正式兼容与来源；四新角色技能/被动内容（有证据的）；天赋可验证效果/特殊层（不臆造）；存档迁移链；按需处理 E6/E7 但不得越权。
- 3+2 技能、Boss 框架、datapack、client-gametest、第三方库、M2 新规则、普通入口开放等**先停下写 owner 决策清单，不擅自做**。
- 验收：所有测试通过；未授权项不进产品代码。

### WP7 — 实机验收准备与最终记录

- 对无法本机实机覆盖的功能，生成/更新测试组清单（目标尺寸、步骤、期望、证据、SHA），不要写 PASS。
- 更新 `PROGRESS.md`、`CHANGELOG.md`、`DECISIONS.md`（D173+）、`docs/PLAN.md` 状态段、README、`handoffs/program/*` 与测试/审核交接请求。
- 最后按 §8 模板提交最终交付报告。

---

## 7. 每次实施/PR 的定义完成（DoD）

1. **代码**：从最新 `origin/main` 开分支；调用 API 先在 26.2 源码核对；common/client 分离；服务端权威；无擅自版本/依赖/资源变更。
2. **测试**：行为改动有单元测试或 GameTest；关键分支反向探针（改坏实现 → 精确失败 → 恢复 → 全绿）；不删除/弱化既有测试；不能跑的项目写 `NOT RUN/UNVERIFIED` 及原因。
3. **命令**：
   ```bash
   ./gradlew build --rerun-tasks --console=plain --no-daemon
   ./gradlew runGameTest --console=plain --no-daemon
   python -m unittest discover -s tools/gameplay/tests
   ```
   记录精确测试数/类数/GameTest 数量与失败-修复过程；涉及 `DecisionsIndexTest` 必须通过。
4. **文档**：按 AGENTS §10 更新决策（编号只增，D173+）、`PROGRESS` 顶部条目、`CHANGELOG`、README 命令/现状、`docs/PLAN` 状态段、handoffs；不得重写历史决策。
5. **PR 流程**：标题说明范围；正文写改动/证据/测试计数/反向探针/未验证项/依赖；Draft 按项目 review 流程；不 force-push/不改已发布；CI 5/5（build/gametest/python-tools/Analyze Java/CodeQL）；不合并/不 push main，除非 owner 明确授权。
6. **安全/许可**：保留 MITNC LICENSE/NOTICE；未授权素材/字体/依赖一律不加入；不提交真实存档/密钥/日志。
7. **对不可决口径**：不以猜测填值；在 PR 正文与最终报告列 `NEEDS_OWNER`，说明所需证据/选项/影响；已授权默认按 `docs/PLAN.md` 执行。

---

## 8. 已知过时/不可信为当前事实的内容（避免重复踩坑）

- `docs/REVIEW-G2还原度-v0.1.md` 的完成度 5%–30%、52 单测/22 GameTest、2 角色/4 技能等是 2026-12-05 快照，仅作目标/缺口参考，不能当现状。
- `PROGRESS.md` 最新条目停在 2026-12-13 D85，**不能据此判断当前 D86–D172 没做**；当前基线以 DECISIONS + main 代码 + 本文件为准。
- `README.md` 仍写 2 角色/1 把枪/测试数字/路线图未完成，见 §3 A1；`docs/README.md` 仍写“属性与装备未实现”等。
- `docs/验收清单-v0.1.md` 的 B2–B4/C1 等旧右键开枪/潜行右键换弹/旧护甲/旧 HUD 流程需重写后使用。
- `docs/物品数据导出-使用说明-v0.1.md:149-156` 的“description 全空、价格是生成值”已被 D62/D115 等推进，实际未完成是物品注册/词条池/套装通道/生产掉落，不是重新生成描述/价格。
- `docs/PLAN.md` 的 P4 “pity floor” 已被 #118/D134 撤销；不得接入自创保底。
- `docs/详细设计-属性与装备-v0.1.md:68` 单维上限 500 已被 PLAN §8.2 的 282/stats.json 取代；三槽旧说法已被 B5 四槽实现取代。
- 早期 `逻辑实现文档` 的 Gun Core/3 护符位/无 Boss 框架/原版怪等已被 hitscan 自研/6 自建槽/5 种尸变体等取代；不能照抄实现。
- `docs/通用功能接入评估-v0.1.md` 对背包进食/附近物“草稿/规划”的状态已被 D121/D124/D135 推进，但普通玩家入口仍未开放。
- `reviews`/测试/安全/美术 handoff 多停在 2026-12-13 或更早，旧 SHA PASS 不平移；当前工作从最新 main 重建。
- 已知 flaky：`SliceGameTest` 转化类（`skeletonKeepsItsBody`、`a dead cow without attack_damage did not convert`）、`transformedNecromorphVariantsDoNotTargetDownedPlayers`、hearing/转换用例偶发；先查 cap/时序，不要先放宽断言；#134 正在处理转化等待逻辑。`skeletonKeepsItsBody` 在 2026-12-20 main CI 又复现一次（见 #134 评论），应在 WP1 一并复核稳定化。
- `grep` 工具在该仓库可能静默返回 no matches（含 handoffs/src/DECISIONS）；用 `read_file`、PowerShell `Select-String` 或直接 git grep 并核对文件内容。
- `gh` 注意 UTF-8/代理：用重定向落盘后按 UTF-8 读取或用 `--body-file`，不要把 PowerShell 管道解码当天真。

---

## 9. 交付报告模板（GPT 必须按此回复）

```text
## 实施总览
- 基线 main / 分支 / 最终 head SHA：
- PR 列表（编号/分支/主题/状态/Draft）：
- 实际完成的 WP：
- 未完成 / 需要 Owner 决定的项（逐条：证据/选项/影响）：

## 测试与反向验证
- ./gradlew build --rerun-tasks：<单测数/类数/失败数>
- ./gradlew runGameTest：<All N required tests passed / 失败详情>
- python -m unittest discover -s tools/gameplay/tests：<结果>
- 每条反向探针：改坏什么 → 精确失败断言 → 恢复结果
- 新增/修改测试名与计数：
- 未验证/未运行项（真实客户端、专服、多人、重启、1.0.54 等）：

## 文件与证据
- 关键 Java/资源/文档路径：
- DECISIONS 新条目编号（D173+）与索引同步：
- PROGRESS/CHANGELOG/README/PLAN/handoffs 更新：
- 许可检查（LICENSE/THIRD_PARTY_NOTICES/fabric.mod.json/README）：

## 交给维护者/测试组
- 需要真实客户端/专服/多人验证的清单（步骤/尺寸/期望/证据要求）：
- 未解决 bug/风险/已知 flaky：
- 后续维护交接（分支、复现命令、环境、依赖）：
```

---

## 10. 交接给维护者（测试与 bug 维护）的承诺边界

- 本文件由当前维护协助者准备；GPT 完成后，维护者/测试协助者会负责：
  1. 核对每个 PR/分支的 diff、CI 5/5、测试计数与文档一致性；
  2. 重跑 `build`/`runGameTest`/Python/关键反向探针，必要时在独立 worktree 复现；
  3. 重点测试：S08 食物（物品、恢复、背包移除/槽位、死亡顺序、六角色状态）、拆解机正式产出、物品注册/回收组件、P4/P5 工作方块、听觉/战斗状态、配置与存档重启、真实客户端/专服/多人；
  4. 发现 bug 后沿用仓库流程：开 issue/PR、补回归测试、反向探针、修复并记录 NOT RUN/PASS。
- GPT 不要把未验证项写成已验证；必须留下可复现的失败/未跑原因与最小夹具。维护者不需要重新猜测你的测试意图。

---

## 11. 参考文件清单（开工必读）

- `AGENTS.md`、`CONTRIBUTING.md`、`LICENSE`、`THIRD_PARTY_NOTICES.md`
- `docs/PLAN.md`（§7 P0–P5、§7.4–§7.6 状态、§8–§11）
- `docs/ENVIRONMENT.md`、`docs/TOOLING.md`
- `docs/G2xMC-开发计划书-v0.1.md`、`docs/详细设计-属性与装备-v0.1.md`、`docs/详细设计-敌人与Boss-v0.1.md`、`docs/详细设计-神印与转化-v0.1.md`、`docs/内容清单-v0.1.md`、`docs/逻辑实现文档-v0.1.md`、`docs/STATE-OWNERSHIP-M0.md`、`docs/通用功能接入评估-v0.1.md`、`docs/验收清单-v0.1.md`、`docs/美术资源清单-v0.1.md`、`docs/物品数据导出-使用说明-v0.1.md`
- `DECISIONS.md`（D1–D172，尤其 D48、D55、D56、D79、D87、D91、D101–D111、D115、D118–D172）
- `handoffs/program/{HANDOFF,PLAN,TODO,PROMPT}.md`、`handoffs/art/*`、`handoffs/security/*`、`handoffs/test*`、`handoffs/review*`
- GitHub：issue #118/#119/#120 的最新 Owner 评论；issue #31/#34、#16/#12、#45/#22/#17、#38/#40/#9；当前开放 PR 列表见 §5。
- `tools/gameplay/decoded/` 下的解码数据与报告；`src/main/resources/data/g2xmc/gameplay/` 的正式表；所有现有测试与源码作为唯一当前事实。

*本文件只为全仓库实施交接使用。实施完成后由维护者更新实际结果，不把计划状态当作完成。*
