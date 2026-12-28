# Beta 2 开发与复验 · 精确射击、绕后与野外补给

> 本页保留原排期与 Beta 1 缺口。勾选表示对应功能已在开发分支实现并有自动化覆盖，文末单列尚需实机验证的内容。发行版保持原状。

**目标**　在一处神印遭遇中，玩家能瞄准具体部位、绕到敌后，从命中反馈分辨这两种操作的收益。回营买到的补给能用。随后让一名后备角色参与同一场遭遇。

**基线与技术**　[Beta 1 · b490feff](https://github.com/SweetDumplingPorridge/g2xmc/commit/b490feff28747eac2885afa0d4af347c12e3244c)，Minecraft Java 26.2、Fabric、Java 25、JUnit 5、GameTest。只规划非美术工作。用现有服务端射线、角色存档和原版寻路，不引入第三方库。下文 Java 文件相对 `src/main/java/dev/g2xmc/`，客户端相对 `src/client/java/dev/g2xmc/client/`，运行表相对 `src/main/resources/data/g2xmc/gameplay/`。

**依据**　[设计索引 §7、§8.6](../../PLAN.md)、[D203～D220](../../../DECISIONS.md#d203--忍痛与技能树)、[上轮单机清单](2026-12-27-single-player-loop.md)、[原作技能表](../../../tools/gameplay/decoded/talents_decoded.json) 与 [运行表](../../../src/main/resources/data/g2xmc/gameplay/talents.json)。冲突先看原作描述，再看可复现的游戏行为。下文新判定形状、倍率保留方案与交互细节均为 MC 适配建议，落地时记录最终决定。

## 排期和取舍

| 顺序 | 玩家能做什么 | 为什么放在一起 | 进入下一步的条件 |
| --- | --- | --- | --- |
| A · Beta 2 优先 | 同一把枪打正面、背面、头部，得到可解释的不同伤害 | 弱点、背击、暴击和首击共用一发子弹的判定 | 六种尸变体、掩体和背击边界可复测 |
| B · 随 A 交付 | 分辨弱点、随机暴击与背击，验证配装与技能 | 反馈必须读取 A 的实际结算，避免客户端另算一次 | 双人、连射、穿甲、视角切换均通过 |
| C · 独立修补 | 购物、进食、拆解和搜刮均有实际收益 | 与射击互不依赖，可单独发修复。先做 C1，再按实测做 C2 | 不出售无效果服务，不重复产出或扣款 |
| D · 同阶段独立试验 | 从队员站带一名队友出发，跟随、待命、救人和撤回 | 无须等 A，可先验证角色身份、存档和导航 | 无复制、无遗留实体、无永久倒地 |
| E · D 与 A/B 通过后 | 队友使用自己的配枪支援，能引来尸潮并触发有限协同 | 共用弹道、枪库、听觉与击杀归属 | [单队友验收](2026-12-28-field-companion.md)通过后才建议默认开放 |

建议 Beta 2 的公开范围先锁定 A、B、C1。D、E 可以同期开工，单独验收。任何实测复现的丢档、吞物、复制、卡死、重复结算都优先于新增玩法。遵循 [#266](https://github.com/SweetDumplingPorridge/g2xmc/issues/266)，每批交付可玩的操作，不先造通用伤害总线、AI 框架或全表迁移系统。

## 核查结论

| 范围 | Beta 1 已有 | 具体缺口与证据 |
| --- | --- | --- |
| 精确射击 | `combat/Hitscan.java` 先算散布、墙和最近实体，再取碰撞箱入点。`combat/CriticalHit.java` 对顶部 25% 保证暴击 | 高度相同的额头、肩角和跃蛛后背没有区别。客户端未找到区分弱点和背击的射手回执。`combat/QuickMelee.java` 在攻击者眼高向目标中心取点，可能把普通横扫当成爆头 |
| 背击 | 默认身后总角 60°，基础倍率 1.5。`talent/TalentActions.java` 已有一人 180°、多人 210° | 原表第 75 项「迂回突破」写明怪物基础 120°，再加 60°，叠加封顶 210°。旧计划的 60° 和天赋 ×2 缺少这条原表支持。玩家受背击另经 `combat/DamagePipeline.java`、`combat/G2Armor.java` 和装备通道 30 |
| 队友 | 队员站换角、角色独立背包与配枪、真人救援、部分协同天赋 | `world/camp/MemberStationMenu.java` 未提供派遣，`combat/Downed.java` 扫描真人。无从出战到撤回的友军实体流程。无队真人可救援，天赋却另查同盟，不能混用两个条件 |
| 补给和经济 | 正式目录 1,516 项，173 种回收杂物可供拆解，任务及枪库兑换可得科研点 | 103 种恢复食品只有 11 种接到食用逻辑。另有 443 件变卖品、53 件资料需要核实来源和售价。编号 1516 的撤离协议登记了价格，未找到执行撤离的处理 |
| 成长、任务 | 6 人、123 个天赋节点、实际分配点数解锁三档必杀，已接日常跨日保留 | 64 个节点没有数值 `effects`，需按行为验证，不能据此报成 64 个未实现。当前 6 类委托尚缺原作另外 3 类所需的地点、阵营或首领条件。先测战斗和协同相关节点 |
| 世界和生还 | D215～D218 已有神印、六类敌人、倒地召回、区块尸潮和主世界雷暴 | 旧清单中「新建雷暴」已过期。继续测自然洞穴、高差、夜巡与神印增援相遇、倒地重进和跨维召回。Boss 框架在设计索引中明确后置 |

## A　把同一发子弹算清楚

**先确定验收口径。** 一发子弹仅在服务端判定一次。继续沿用基础暴击与背击相乘的规则。原表确认的是角度，没有证明背身躯干必定再获得一次普通暴击。下表以基础伤害 10、无护甲、无衰减、无额外加成、随机暴击关闭为例。

| 命中 | 计一次普通暴击 | 计一次背击 | 进入护甲处理前的伤害 | 反馈 |
| --- | --- | --- | ---: | --- |
| 正面躯干 | 否 | 否 | 10 | 命中 |
| 正面头部或暴露弱点 | 是 | 否 | 15 | 弱点 |
| 正面躯干且另有必暴 | 是 | 否 | 15 | 暴击 |
| 背面躯干 | 否 | 是 | 15 | 背击 |
| 后脑或同时满足弱点与背击的部位 | 是 | 是 | 22.5 | 弱点和背击 |
| 后脑同时满足首击必暴 | 是 | 是 | 22.5 | 弱点和背击 |

玩家从目标正前方起算夹角。怪物基础、一人学习、双方学习分别采用 **120°、180°、210° 总角**，对应夹角下界 **120°、90°、75°**。正上方或与目标水平重合时不算背击。怪物以身体朝向为准，转头不应让后背瞬间翻面。玩家防御侧维持现有配置和实际受击减免。配置改动必须能单独回退怪物基础角。

- [x] **A1　先锁定旧行为和冲突。** 在 `src/test/java/dev/g2xmc/CombatLayerTest.java` 保留旧通用角度与顶部判定测试，增加怪物规则边界。`combat/HitscanGameTest.java` 加入零散布、固定站位和已知血量的前后对射。先证明默认 120° 边界在旧版失败。用 `gametest/SliceGameTest.java` 回归玩家背防、首击和高度兜底。以下为可直接追加的数学断言，另需通过生产路径检验传入的角度。

```java
assertFalse(CriticalHit.isBehind(119.99, 120));
assertTrue(CriticalHit.isBehind(120, 120));
assertFalse(CriticalHit.isBehind(89.99, 180));
assertTrue(CriticalHit.isBehind(90, 180));
assertFalse(CriticalHit.isBehind(74.99, 210));
assertTrue(CriticalHit.isBehind(75, 210));
assertEquals(22.5, 10 * CriticalHit.multiplier(true, true, 0), 1e-9);
```

- [x] **A2　先交付绕后。** 在 `combat/CriticalHit.java`、`talent/TalentActions.java` 和 `config/ServerConfig.java` 分开怪物进攻角与玩家受击角。以目标类型、本人和有效队友的第 75 项决定角度，用几何结果决定是否背击，避免从倍率是否大于 1 反推。特别测背击角配置为 0° 时正后方仍满足现有 `180 ≥ 180` 比较的边界，建议明确将 0° 定义为关闭。验证同阵营、离线、异维度、旁观、倒地、两人同学和配置关闭，保留现有普通暴击倍率与背击倍率。提交 `fix: separate mob rear arcs from player defense`。

- [x] **A3　六类目标分别校准。** 在 `combat/Hitscan.java` 选定最近目标后，只对该目标把已受墙体截断的实际弹线转换到身体局部坐标。新建小型纯计算类 `combat/WeakPoints.java` 处理下表。按实时宽高归一化，不从服务端读取客户端模型。取弹线在有效躯体和弱点中最先接触的部位，避免用整箱入点代替头部，也不能穿过躯干打到背面的弱点。缺失部位数据的第三方实体保留可配置高度兜底，原版常见人形先校准僵尸和骷髅。

| 目标 | 宽 × 高，格 | 先校准的可见部位 | 必须拒绝的误判 |
| --- | --- | --- | --- |
| 刃臂 | 0.60 × 1.95 | 头颅 | 抬起的骨钩 |
| 骨弓 | 0.60 × 1.99 | 头颅 | 弓和肩胛 |
| 跃蛛 | 1.40 × 0.90 | 正前方口器 | 从背后穿腹命中口器 |
| 囊爆 | 0.60 × 1.70 | 暴露腹囊 | 顶部空隙、腿 |
| 闪袭 | 0.60 × 2.90 | 偏斜头部 | 头侧空隙、闪现前的旧位置 |
| 重装 | 1.12 × 2.20 | 两肩之间暴露的头 | 宽肩和甲壳 |

尺寸来自 `entity/G2Entities.java`。部位是依据现有模型提出的玩法假设，先用 `InfectedModel.java` 和四个变种渲染器校准。首版只分普通和弱点，不做断肢或逐骨骼碰撞，保持原有实体命中范围。实测画面与碰撞箱无法吻合的部位先不标为精确命中。

- [x] **A4　穿掩体和近战回归。** 用 `combat/HitscanGameTest.java`、`entity/InfectedGameTest.java` 复测完整墙、露头、眼睛被挡但身体可见、目标前后重叠、贴脸、斜上方和高倍镜。特别检验 `hasLineOfSight` 与实际弹线是否冲突，复现后再修。`combat/QuickMelee.java` 的手动近战与翻滚自动横扫保留近战暴击率、技能必暴和背击，取消仅因眼高产生的弱点判定。测试同一近战分别面向高矮目标以及椛翻滚不伤中立生物。提交 `feat: resolve exposed weak points on the server shot ray`。

**范围限制**　8 种实弹武器共用上述射击判定。相机保持锥形、遮挡和射程外零伤害。`skill/KitTools.java` 的范围技能、流血、灼烧和附加攻击不继承子弹命中部位。霰弹枪目前每次开火走一次命中结算，分弹丸数量、独立暴击和粒伤分配缺证据，留给单独的武器平衡批。

## B　让命中结果可读、可测

- [x] **B1　先测真实扣血。** 在 `combat/NecroDamageGameTest.java`、`combat/ShootingPassivesGameTest.java` 跑上表，增加随机暴击率 0 和 100%、鵺首击、开阔地加成、暴伤、装配前后、有效射程内外。逐项核对 `combat/GunTalents.java`、`combat/ShootingPassives.java`、`equipment/GearChannels.java`。按第 17、64 项核近战，第 18 项核露天条件，第 71、83、100 项核射击暴击率，第 78 项核射击暴伤。以第 78 项满级举例，无其他加成时正面弱点应为 15.9，背面弱点为 23.85。区分计算伤害、护甲吸收和实际掉血。两个穿甲分量合为一次命中回执、一次首击消耗。连射同一目标复核 20 发的命中次数和总扣血，防止原版无敌帧吞伤或同一伤害重复结算。
- [x] **B2　给射手发结果。** 在 `combat/Hitscan.java` 确认实际命中后，按需新增 `net/ShotHitPayload.java`，仅向开火者发送普通、暴击、弱点、背击标记。弱点与背击可并显，随机暴击与技能必暴共用一般暴击提示。`G2xmc.java`、客户端 `G2xmcClient.java` 注册，`hud/G2Hud.java` 复用现有准星短暂提示，形状也要能区分。连续同类命中在同一刻合并显示，保留该刻的弱点和背击。空枪、墙、被拒伤害不亮，切世界或退战清掉，不广播目标坐标。按 D211 保留方块原版碎屑，不添加弹道、世界命中粒子或穿墙标记。
- [x] **B3　实机对照。** 在 `gametest/TwoPlayerCombatRegressionGameTest.java` 验证只有射手收到反馈、另一人只改变适用天赋。以无配件冲锋枪和轻型手枪分别走第一人称、左右肩、狭窄空间回退、腰射与开镜，复测六种目标。首次平衡看同装备同距离的击杀弹数、重装出招次数和绕后收益，先保留精英抗击退。补 [角色战斗说明](../../character-combat.md) 后提交 `feat: show confirmed critical and rear hits to the shooter`。

## C　单机补给，独立于战斗合并

- [x] **C1　优先修可买不可用。** 用 `block/TanukiShopGameTest.java` 和 `loot/S08FoodHealGameTest.java` 分别强制选中 668 烤土司、669 抹茶起泡酒、1516 硕鼠撤离服务协议。先复现有售价却没有使用路径，再改 `registry/G2Items.java`、`loot/S08FoodItem.java` 和 `block/TanukiShop.java`。按 [物品原表](../../../tools/gameplay/decoded/item_tables.json) 区分 667 绷带、668～770 共 103 种恢复食品、1516 撤离服务。保持 `s08_food_table.json` 里的 11 种作为特殊来源，普通食物走同一使用流程，原表没有单品差异时沿用可调的恢复规则。服务未接通前从常规货架排除。`combat/CombatEating.java` 与 `loot/S08FoodTalentGameTest.java` 验证吃完才扣一件、半途取消、战斗内外、食物天赋和应急格白名单。提交 `fix: make stocked healing foods usable and guard unavailable services`。
- [x] **C2　再查贵重物和科研。** 先用 `loot/FieldSiteChestSearchGameTest.java`、`loot/ArmoryFindsGameTest.java` 记录 944～1386 变卖品、1387～1439 资料的正常产出与兑换。资料仅 1402「资料征用令」有正售价，其余 52 件须查野外来源，单凭价格不能认定拿不到。只补确认缺失的来源，沿用 `loot/ArmoryFinds.java` 的首次生成、`loot/GearLoot.java` 的场地分类、`player/TechDataUse.java` 的通讯台兑换。不反卖纯变卖品。验满背包、重开箱、重登、重复兑换、原箱内容和枪械奖励不被覆盖。确认差异后提交 `fix: connect missing field finds to camp trade and research`。

## 验收和后续

每批先留失败用例，再修复到通过。JDK 25 在对应工作树跑下面的命令。已有测试不能删减。行为有变化时更新 `DECISIONS.md`、旧条目的取代关系和玩家说明。记录提交、种子、枪与配装、命中部位、敌人朝向、预期和实测，未跑的场景保留为空框。

```powershell
.\gradlew.bat test --tests dev.g2xmc.CombatLayerTest
.\gradlew.bat build
.\gradlew.bat runGameTest
.\gradlew.bat runSurvivalClient
```

- [ ] 新档无作弊从首营到神印，正面与侧后方用同一把枪击杀，开箱，卖出、兑换、购买、进食、补弹，重进后复查余额、任务、装备和枪库。用带权限的隔离测试档补边界，不改玩家实际测试档。
- [ ] 下一轮按行为补齐余下 3 类日常、未验证天赋、撤离协议与机密资料功能。对照 [#118](https://github.com/SweetDumplingPorridge/g2xmc/issues/118)、[#119](https://github.com/SweetDumplingPorridge/g2xmc/issues/119)、[#120](https://github.com/SweetDumplingPorridge/g2xmc/issues/120) 的验收点，逐条区分已做、缺验证和缺玩法，不按开放 Issue 数量估算缺口。
- [ ] 独立安排多人长测、跨维度与断线回归。更多 AI 队友、完整六人自动施法、Boss 框架、其他维度灾害、战斗坐骑、专服管理与第三方依赖评估后置。当前仍按新世界开局，不做旧档迁移。

## 开发分支复验

- 本地 `build runGameTest` 通过 755 项 JUnit 和 948 项必测 GameTest，另有 89 项数据工具测试通过。队员场景的复测方式与负载采样见[单人随行记录](2026-12-28-field-companion.md#单人集成服采样)。
- A、B 合并在 `f1355220`，食品 `84da576e`，搜查 `63dff51d`。决定见 [D221～D223](../../../DECISIONS.md#d221--弱点与背击)。第 75 项原表的怪物基础总角为 120°，取代旧文档的 60°。玩家防御的配置保留。没有发现这五批中还需要覆盖负责人裁定的原作条目。
- `CombatLayerTest` 覆盖 0° 关闭及三档角度临界值。`WeakPointsTest`、`HitscanGameTest` 覆盖六种体型、转身、遮挡、贴脸、上下高差。`CharacterMeleeRollGameTest` 对照成年与幼年目标。双玩家回归核对连发 20 次的穿甲伤害与回执，观察者不收射手反馈。相机、范围伤害和近战都没有走这条弱点射线。
- `HitscanGameTest.compareFrontAndRearShotCountsAtFourBlocks` 生成 48 只真实目标。椛朝 +Z，目标身体朝向依次为 180° 和 0°。使用枪表基础伤害、标准弹、原穿甲率，零散布、无随机暴击、无配件，去掉随机护甲，重装为精英。下表每格依次为**正面普通部位、正面弱点高度、背面普通部位、背面同高度**的击杀弹数。后方有躯体遮挡时不会穿透拿到正面弱点。

| 目标 | 冲锋枪 | 轻型手枪 |
| --- | --- | --- |
| 刃臂 | 8 / 6 / 6 / 4 | 7 / 5 / 5 / 4 |
| 骨弓 | 7 / 5 / 5 / 4 | 6 / 4 / 4 / 3 |
| 跃蛛 | 7 / 5 / 5 / 5 | 6 / 4 / 4 / 4 |
| 囊爆 | 7 / 5 / 5 / 5 | 6 / 4 / 4 / 4 |
| 闪袭 | 12 / 8 / 8 / 6 | 10 / 7 / 7 / 5 |
| 重装 | 12 / 8 / 8 / 8 | 11 / 7 / 7 / 7 |

- `.\gradlew.bat runSurvivalClient -PfieldTest` 在种子 `24122026` 的隔离生存档禁用指令。两把枪各用第一人称开镜、右肩腰射、左肩开镜、贴墙回退腰射命中刃臂。每组核对实际减血并截图。特殊回执只在命中有效时亮起。六种体型的对照采用服务端测试。
- 同一客户端记录到卖出 1272、兑换 1418、买入并吃完 675。重进仍为 100130 信用点和 800 科研点。`ArmoryFindsGameTest` 与 `FieldSiteChestSearchGameTest` 补测满包、原箱、去重和枪械奖励。103 种食品与 11 种特殊掉落的用途见 [工作站](../../工作站使用说明.md#野外搜查与食品)。
- 验收分为普通新档流程、神印遭遇和可重复的队员与补给场景。后者在测试服端布置设施、武器、资金与敌人。定距测试禁用了敌人 AI，不能用来推算重装自然出招次数。上面的完整徒步连贯流程、不同精英动作下弱点与画面的贴合感仍需实机反馈。
