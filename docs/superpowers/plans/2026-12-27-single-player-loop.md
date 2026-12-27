# 单机生存下一阶段实施计划

> 执行时可用 executing-plans 逐批勾选。此页是待实施清单，方框仅在结果可复核时勾选。

**目标**　新建生存档，不开作弊，前 30 分钟能从首营出发，接委托、搜物资、打一处神印、带回收获、补弹和成长。关服重进后仍能继续玩。

**实现边界**　Minecraft Java 26.2、Fabric、JDK 25。沿用服务端判定、现有附件和营地存档、原版战利品与客户端 HUD。先补现有入口，不新增通用任务引擎、第二本账或外部依赖。本文不涵盖美术。没有测试过的玩法不计为验收通过。

**依据**　[开发计划书 §4、§8](../../G2xMC-开发计划书-v0.1.md)、[逻辑实现 §8、§9](../../逻辑实现文档-v0.1.md)、[角色战斗](../../character-combat.md)、[工作站](../../工作站使用说明.md) 和 [D203、D207、D212～D216](../../../DECISIONS.md#d203--忍痛与技能树)。按 2026-12-27 的 `codex/survival-01` 开发分支核对。下文 Java 路径相对 `src/main/java/dev/g2xmc/`，数据相对 `src/main/resources/data/g2xmc/gameplay/`。

## 还差什么

| 领域 | 当前有证据的部分 | 下一处缺口 |
| --- | --- | --- |
| 新档与营地 | 首营、引导、12 种站台、6 类日常委托、跨日保留与每日 3～6 条上限 | 连续游玩时的补给、收益、离线重进和物品可达性。剩余 3 类原作日常留在首版 6 类之外 |
| 角色与成长 | 6 人共用等级，各自保存加点、装备和背包。首营开 Q，前 3/6/9 层实投 30/60/90 点升 G | 123 个节点中 120 个手动、3 个自动。64 个没有数值 effects 的条目能找到代码引用，仍需逐个证明触发与结果 |
| 装备与枪库 | 666 件装备、55 个属性通道、75 套、9 把枪、8 种弹药、12 个穿戴槽 | 把套装、天赋、弹药和配件的结果放到相同战斗场景复查。玩家切换前后核对数量与组件 |
| 正式物品 | 1,516 项，包括 666 件装备、105 件使用品、669 件杂物和 76 件强化材料 | 目录登记和商店定价不能保证能吃、能用或在生存中找到。首要问题是 92 种食物的使用入口 |
| 世界 | 四类场地、三维度神印、六种尸变体、夜巡和原版雷雨加压 | 独立雷暴、遮蔽和天气修正尚缺。夜巡应与神印共享安全选点与密度检查 |
| 生还 | D216 倒地动作、队友重置、自动召回、通讯台重生 | 断线、跨维度、队友进出范围、放弃战斗与真实重生的连续回归，特别是物品守恒 |

## 第一批　先让商店卖出的食物都能吃

原表 `tools/gameplay/decoded/item_tables.json` 把 668～770 共 103 项写成恢复生命。`registry/G2Items.java` 只给其中 11 项绑定 `S08FoodItem`，另外 92 项注册成普通物品。`block/TanukiShop.java` 的常规候选按分类与正价格筛选，能卖出未实现的消耗品。667 是绷带，1516 是撤离协议。

- [ ] 先在 `block/TanukiShopGameTest.java` 和 `loot/S08FoodHealGameTest.java` 复现烤土司可吃、抹茶起泡酒买到却无法用。遍历全部 105 项校验分类。
- [ ] 在 `registry/G2Items.java`、`loot/S08FoodItem.java`、`loot/FoodUsePreview.java` 与 `loot/S08FoodTooltip.java` 分开判断“能吃”和“属于 11 项特殊掉落”。优先核对原表恢复量，缺失项沿用可配置的食物恢复规则并标明适配。保留 `data/FormalS08FoodTable.java`、`loot/S08FoodService.java` 的 11 项和店里 3 个专卖位。
- [ ] 核对 `combat/CombatEating.java` 和 `mixin/server/FoodDataMixin.java`。战斗内外都测完成、切槽、倒地和取消。一次只消耗一份，预览与实际恢复一致，战斗饥饿规则不变。应急格仍只收绷带、可饮用治疗和再生药水。
- [ ] 常规货架排除没有可执行服务的 1516。撤离协议涉及移动和损失规则，单独确认后再开放。交付购买、使用、余额和剩余数量的前后记录。

## 第二批　给外出搜刮和科研补上来源

D214 已让 173 种杂物供拆解。其余有 443 件原表只用于变卖的贵重物（944～1386）和 53 件科研资料（1387～1439）。资料表中只有 1402 有正售价，另外 52 件在默认常规货架和已查野外掉落中未找到稳定入口。任务和重复枪兑换仍能给科研点。

- [ ] 在 `loot/FieldSiteChestSearchGameTest.java`、`loot/ArmoryFindsGameTest.java` 固定箱种和随机源，先验证哪些类别现在抽不到。用 `tech_data_points.json` 覆盖 53 项，区分直接获科研点与拾取资料。
- [ ] 复用 `loot/ArmoryFinds.java` 的首次生成时机与 `loot/GearLoot.java` 的场地识别，为补给点和侵染区分别配置贵重物、普通资料和机密资料的权重。不覆盖原箱，不因重开补刷，不重发枪或配件。先查原作，未证实的权重列为 MC 参数。
- [ ] `block/TanukiShop.java` 保留收购纯变卖品，取消将其作为日用品反卖。核对 `player/TechDataUse.java` 在激活通讯台 8 格内、战斗外每份仅兑换一次，按表给 250～3,000 点。机密资料中没有实现的情报功能要明确标记。
- [ ] 记录两个地点各一轮的信用、科研和弹药原料净变化。买卖往返不能套利，173 种拆解品仍可用，旧测试回收品不回池。对照 [#119](https://github.com/SweetDumplingPorridge/g2xmc/issues/119) 核对经济口径。

## 第三批　逐个验证技能和装备的实际作用

- [ ] 从 `talents.json` 按 ID 列出 123 个节点的前置、角色、输入、预期变化和现有测试名。59 项带数值的先追到 `talent/TalentModifiers.java`；64 项空 effects 追到 `talent/TalentActions.java`、`talent/TalentInventory.java` 和各玩法调用方。只有引用或只有提示的项保持未验。
- [ ] 优先为召回损失、回光返照、应急品消耗、每日限额和装备套装写有无加点的对照。复用 `world/camp/CampRecallGameTest.java`、`player/EmergencySlotGameTest.java`、`block/CommissionTalentGameTest.java`。验证保留槽与损失率叠加、最后一刻自救只结算一次、重登不重复奖励。
- [ ] 复核 `combat/GunTalents.java`、`equipment/GearChannels.java`、`skill/SkillProgression.java`。用相同装备和目标比较伤害、冷却、散布、空仓换弹和持续消耗。切角、降级洗点、满级扬升后重复验证。不要把毕业装录像的数值写成基础值。
- [ ] 在 `gametest/GrowthGameTest.java` 与 `gametest/ArmoryServiceGameTest.java` 复测等级共享、背包独立、退弹归库和取回配件。只修复能复现的差异，输出逐节点已验、失败、缺前置系统清单。对照 [#118](https://github.com/SweetDumplingPorridge/g2xmc/issues/118) 与 [#120](https://github.com/SweetDumplingPorridge/g2xmc/issues/120)。

## 第四批　夜巡安全与 S14 雷暴

- [x] 夜巡与噪声尸潮共用合法目标、活动营地保护、落点与区域数量检查。实际测试放在 `world/NoiseRaidGameTest.java`，覆盖旁观、创造、和平、禁刷、无落点、已激活营地、两名玩家累计、分组到场、目标搜索和冷却。另有 `HordePressureTest` 覆盖昼夜、危险度与冷却累计。数值见 [D217](../../../DECISIONS.md#d217--区域噪声与尸潮)。
- [ ] 在自然地形继续验收洞穴、山坡、水岸的绕路情况，检查神印增援与雷雨夜巡相遇时的局部密度。
- [ ] 新增 `world/StormEvent.java` 并从 `G2xmc.java` 推进主世界事件。先测换日、睡觉跳时、重进和冷却，再实现每日一次判定、预警、持续和结束。状态按世界保存，不劫持所有原版雷雨。
- [ ] 核对原作证据。逻辑文档 §8 的 240 秒、前后各 20 秒、冷却 2～4 天、每 4～8 秒在 8～20 格外选点、每 30 秒 3～6 敌为拟议可调起点。先验屋顶、洞穴、营地安全与总上限，再实现落雷。未确认的日概率与破坏规则不作为原作事实。
- [ ] 在 `hearing/HearingController.java` 和现有移动、换弹、散布结算点各应用一次天气修正，客户端 `src/client/java/dev/g2xmc/client/hud/G2Hud.java` 仅显示服务端剩余时间。测进出室内、维度切换、死亡和结束时无残余加成。

## 第五批　无作弊生存验收

- [ ] 用隔离客户端新建生存世界。0～5 分钟领引导、绑定通讯台、取首枪。5～15 分钟拿一次野外箱、清神印、捡回收品。15～25 分钟回营变卖、拆解、补弹、研发并换人。25～30 分钟完成一次成长或委托结算，退回标题再读档。记录种子、用时、断点、余额与截图。未达成的步骤写明阻塞原因。
- [ ] 另建可控测试档覆盖 0%、50%、100% 损失、死亡不掉落、倒地离线、无营地死亡、床与通讯台互换、主世界回退和跨维度原地拾回。真实双人再测队友离开、重新站起、E 救援和双方同时倒下。自动化模拟玩家与真人验收分别记录。
- [ ] 对照 [#31](https://github.com/SweetDumplingPorridge/g2xmc/issues/31)、[#45](https://github.com/SweetDumplingPorridge/g2xmc/issues/45)、[#38](https://github.com/SweetDumplingPorridge/g2xmc/issues/38)、[#22](https://github.com/SweetDumplingPorridge/g2xmc/issues/22) 回归。用实际差异核对 [#275](https://github.com/SweetDumplingPorridge/g2xmc/pull/275) 的应急请求和 [#276](https://github.com/SweetDumplingPorridge/g2xmc/pull/276) 的拾取回复。对照 [#17](https://github.com/SweetDumplingPorridge/g2xmc/issues/17) 更新手册。另核 [#12](https://github.com/SweetDumplingPorridge/g2xmc/issues/12) 的服务端权限边界。
- [ ] 交付开发测试包、可复现问题和复测结论。未做真人联机或长期存档测试时明确保留，不以构建通过代替玩家验收。

## 每批执行与范围

1. 先运行相关用例复现，再作最小改动。新增 GameTest 入口登记在 `src/main/resources/fabric.mod.json`。每批独立提交，写明玩法变化、测试结果和未测项。Windows 在 JDK 25 已配置且缓存齐全时执行以下命令。

```powershell
.\gradlew.bat --offline --max-workers=3 build runGameTest --no-parallel
.\gradlew.bat --offline runClient
```

2. 对可见改动保存隔离客户端前后证据。检查 `git diff --check`、本地测试 XML 和 GitHub Build、GameTest、CodeQL。参考 [#266](https://github.com/SweetDumplingPorridge/g2xmc/issues/266) 优先解决玩家可复现的问题。偏离既有数值的裁定追加到 `DECISIONS.md`。
3. **另排范围**　Boss 框架、具名 Boss 和后续角色、战斗坐骑、角色皮肤、专服管理与扩展委托不进这五批。神印重装或竞技场结构不能算作 Boss。仍按新建世界开发，不引入旧档迁移和中途加模组流程。
