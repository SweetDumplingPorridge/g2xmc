# 单机 AI 队友实施提案 · 一人随行

> 供实施者使用。用 executing-plans 逐项验收。本页接续 [Beta 2 主计划](2026-12-28-beta2-field-combat.md) 的 D、E 两批。所有方框均为待开发或待验收。

**目标**　玩家在已激活的队员站选一位后备角色，走出营地后能让她跟随、待命、协助救援，随后使用已拥有的主武器掩护。撤回、切角和重进世界以后，物品、子弹、角色加点和掉落都能对得上。

**边界**　[Beta 1 · b490feff](https://github.com/SweetDumplingPorridge/g2xmc/tree/b490feff28747eac2885afa0d4af347c12e3244c)，Fabric、MC 26.2、JDK 25、JUnit 5 和 GameTest。服务端负责状态和决策。复用原版生物导航、现有角色资料与私人枪库。路径相对 `src/main/java/dev/g2xmc/`，客户端相对 `src/client/java/dev/g2xmc/client/`。不新增假玩家、独立队友背包、全局寻路器或强加载区块。

**依据**　用户提供的武器台截图有「你的配置」和「队友配置」，[原作天赋](../../../tools/gameplay/decoded/talents_decoded.json) 有倒下、同型号武器、距离和双人叠加条件。[角色规则](../../character-combat.md)、[工作站](../../工作站使用说明.md) 和 [D216](../../../DECISIONS.md#d216--倒地召回与营地重生点) 约束 MC 的换角、财产与救援。下文的一人上限、救援读条、弹药配给和开火策略是首轮 MC 适配提案，未将原作毕业装演示数值当作基础参数。

## D　先在队员站带人出门

| 操作 | 服务端应做什么 | 失败时玩家看到什么 |
| --- | --- | --- |
| 选人出战 | 仅在战斗外有效队员站，检查身份、距离、角色和可用落点。候选为其余五人 | 当前角色、已有队员、无安全位置分别提示，保持原状态 |
| 跟随、原地待命 | 由主人在近距离与队员交互，战斗中沿用现有交互键，切换不改角色 | 隔墙、远距或其他玩家请求不生效 |
| 救援 | 活着、同维度且可抵达的队员优先救主人。队员倒下后可由主人接近救起 | 被墙阻断、倒地或失联的队友无法永久暂停倒计时 |
| 撤回、换角 | 队员站可撤回。换角前明确收队并退弹，再执行已有切换 | 退弹或归还失败就保留当前配置，禁止半切换 |
| 营地召回、死亡、跨维度、离线 | 收队一次。队员留在营地待命，再出发须重新派遣 | 重进不会刷第二人、掉第二套装备或补发首枪 |

- [ ] **D1　复现身份冲突。** 扩展 `gametest/MemberStationGameTest.java`、`gametest/ArmoryServiceGameTest.java` 和 `src/test/java/dev/g2xmc/ProfileCodecTest.java`。对同一个请求连点两次，重开界面后重放旧操作，尝试派出当前角色、他人队员、另一维度队员、越界角色和已失效站台。对照存档里六人的等级、加点、装备、背包、应急格、手持物组件、枪 ID 与附件。第二次请求必须不产生额外实体和奖励。
- [ ] **D2　实现出战和撤回。** 从 `world/camp/MemberStationMenu.java` 的 `validSession`、`player/GrowthActions.java` 和客户端 `screen/MemberStationScreen.java` 接入口。现有换角调试权限不能隐式授予远程派遣。新增 `entity/FieldCompanion.java` 和 `player/CompanionDeployment.java`，在 `entity/G2Entities.java` 注册，在客户端 `G2xmcClient.java` 复用原版人形表现。只记录主人、角色、当前派遣标识、必要的战斗状态和所占枪 ID。角色只读自己的 `player/CharacterState.java`，未出战角色仍由 `player/CharacterInventory.java` 管理。首次派出不替玩家触发首次切角领装备、手枪补发、营地奖励或任务进度。
- [ ] **D3　防止重进复制。** `player/PlayerProfile.java` 和 `player/Profiles.java` 保存唯一派遣记录，实体仅表现这次派遣，重进按记录收队。`event/G2Events.java`、`character/CharacterSwitch.java` 接退出、切角、死亡和传送。用派遣标识拒绝旧实体的攻击、救援与退弹。落点失败不占枪，区块卸载后不主动加载找人。重启时只凭玩家同一次保存的记录回收，重复登出、过期实体回到已加载区块不再结算。提交 `feat: deploy and recall one reserve character at a member station`。
- [ ] **D4　测试跟随与威胁。** 新增 `gametest/CompanionGameTest.java`，并在 `src/main/resources/fabric.mod.json` 的 GameTest 入口登记。先摆门、窄廊、楼梯、断崖、水岸、熔岩和封闭墙，验证不堵门、不推主人下崖、不进岩浆、不穿墙。优先用原版导航，目标静止不重复求路，失败退避。超距掉队时战斗外才可在已加载、安全、可站立位置重新集合，战斗中不得跳过墙或传到敌后。`entity/Necromorphs.java` 与 `hearing/HearingController.java` 只把活着的队员作为合法目标，倒下立即清仇恨。禁止敌人隔墙锁定。
- [ ] **D5　救援双方。** 在 `combat/Downed.java` 保留真人救援判定，半径 8 格内的真人存活队友和默认 200 刻窗口不变，无队真人可互救。提取共同的起身收尾，沿用恢复比例和血量同步。AI 进入 8 格且能实际接近时主动救援，建议 2 格内无遮挡连续 40 刻完成。只有进入有效救援动作才按可救援队友重置窗口。卡路、救援中断或自身倒下立即失去资格，同次倒地的失败重试不反复重置。完成与超时同刻只取一次结果，真人救起后取消 AI 读条。AI 自己倒下超时则收队，无物品掉落，不替玩家召回。记录救援耗时和连续救起次数，评估是否需要冷却。提交 `feat: follow and rescue without blocking camp recall`。

### D 批关键断言

使用 `gametest/TwoPlayerCombatRegressionGameTest.java` 和 `world/camp/CampRecallGameTest.java` 现有倒地场景。下列伪代码的刻数使用默认配置，测试同时覆盖服主自定义窗口。

```text
玩家倒地，身边只有隔墙的随行者，无可达路径
推进至超时前一刻    仍倒地，无掉落，无退弹
推进至到期并结算    最近可用营地，生命 1，收队一次
再推进一刻          物品损失次数、退弹次数、召回次数均不增加

玩家倒地，真人在范围内时持续等待，真人离开后重新计时
随行者成功接近并完成救援    清倒地、恢复血量，不触发召回
真人和随行者同刻完成        只起身一次，不重复加血
```

未找到营地时保留实际死亡。优先本维度，再主世界。损失物留在原维度。验证死亡不掉落规则、唯一物品和已穿装备保护。无有效 AI 时与 Beta 1 完全对照。

## E　让一名队友真正参战

依赖 A 与 B 的服务器命中测试。首版先验证一个有限备弹主武器槽、标准弹、可中断换弹和护主射击。没枪、枪冲突、没子弹时仍可随行救人。文和天子的专属副武器锁保持原样。双主武器切换、专属副武器自动操作、主动技能和必杀技决策分角色后补。

- [ ] **E1　先证明枪和子弹守恒。** `player/CharacterInventory.java` 只记后备配枪的 UUID，玩家可能已经装备或兑换同一把。用 `gametest/ArmoryServiceGameTest.java`、`combat/WeaponAmmoGameTest.java` 覆盖同型号不同枪、同一枪双方同时选择、旧配置缺枪、空仓、战术换弹、半途撤回、重进。只允许从后备角色记录里选择仍在库且未占用的合法主武器。`combat/ArmoryService.java`、`combat/WeaponLoadout.java`、`combat/WeaponReserve.java` 和 `world/camp/ArmoryMenu.java` 在配枪、装卸配件、兑换和弹药操作前检查占用。枪和配件仍只有一份，拒绝时给出具体原因。
- [ ] **E2　同一份弹药。** 玩家在派出时确认可拨给队员的标准弹数量，默认一匣，上限受现有备弹约束。拨出时从对应的有限备弹扣除，随行弹匣与余弹跟派遣记录同存，收队退回未消耗部分。后续补给预留可归还容量，不能把多余弹药截断。不存在新枪、新弹或无限副武器转有限弹的途径。以 30 发为例，拨 10 发、射出 3 发、中断换弹、重登收队后应有 27 发。重复收队仍是 27 发。提交 `feat: reserve a companion weapon and account for issued ammunition`。
- [ ] **E3　先护主再追敌。** 默认随行保持安静，主人开火或遭攻击才还击。待命守点，救援优先。复用 `combat/QuickMelee.java` 的 `hostile` 作为敌对筛选，再检查双方同盟、存活、攻击距离、视线和实际第一命中物。猪灵、末影人、宠物、和平生物、其他玩家和友军不得被主动扫射。若有人穿过枪线，停火，不能跳过挡枪实体。按角色自己的属性与枪上配件计算射速和散布。AI 只瞄躯干，散布后命中弱点才获得收益，不自动锁头。`combat/Hitscan.java` 只抽出 A 已测试过的实体射线与部位计算，按队员实际位置判定方向和距离。不借主人视角、技能必暴、弹匣或开火回执。
- [ ] **E4　声音与归属。** `noise/NoiseBus.java`、`world/NoiseHordes.java` 当前按真人来源过滤。队友枪声用实际枪口位置、实际消音和唯一所属玩家记一次，保持营地保护、冷却与原版敌人声响过滤。`loot/NecromorphLoot.java`、`block/CommissionBoard.java`、`event/G2Events.java` 只在真实死亡时归属一次。建议主人领取一次基础击杀进度和经验，要求亲手完成的目标只认本人。验证同刻补枪、流血收尾、离线、敌人自然消失。不得双倍刷委托、掉落、经验或清减尸潮值。提交 `feat: add companion covering fire with local noise and single kill credit`。

### 第一轮协同天赋

[运行表](../../../src/main/resources/data/g2xmc/gameplay/talents.json) 共 123 项。29 项标有 AI 无效或无意义，15 项标有效果浪费，余下 79 项仍须逐项取证。应区分「玩家学了，有随行者时生效」和「AI 自己学了」。玩家的第 54 项属于前者。先测下列 8 项，不给 AI 直接套用玩家的全部被动。

| 触发 | 节点 | 验收 |
| --- | --- | --- |
| 存活与距离 | 16 火力掩护、84 火力支点、96 随军匠人 | 倒地、撤回、跨过 10 格边界时适用效果正确消失，修甲按护甲缺损和冷却结算 |
| 配枪和绕后 | 54 共享弹药、75 迂回突破 | 同型号两把真枪才算协同，容量变化不造弹。只本人或只队友学习为 180°，双方学习为 210°，均无为 120° |
| 队友倒下 | 39 活体诱饵、101 血债血偿 | 一次倒下触发一次，恢复与撤回不触发，跳雷不伤主人，冷却不被重新派遣绕过 |
| 击杀归属 | 120 夺宝奇兵 | 普通尸变体排除，主人和随行者的加成总上限 3，不重复掷掉落 |

- [ ] **E5　有无队友各跑一次。** `talent/TalentActions.java`、`combat/GunTalents.java`、`loot/S08FoodService.java` 核对每个调用点的阵营和倒地条件。补 `block/CommissionTalentGameTest.java`、`world/NoiseRaidGameTest.java` 和 `gametest/CompanionGameTest.java`。真人同盟与无队可救援规则保持独立。食物的友方 AI 特殊分支另验，不因多了实体让刷取或食用次数翻倍。提交 `feat: apply verified team talents to one deployed companion`。

## 合并前实测

- [ ] 每批先让对应的 GameTest 暴露当前缺口，再改生产代码，跑 `.\gradlew.bat build` 和 `.\gradlew.bat runGameTest`。用 `.\gradlew.bat runSurvivalClient` 从新档完成出击、侧击、救援、搜刮、回营、撤回、换角、重登。对照独行和随行两组的子弹、枪 UUID、配件、装备组件和任务进度。
- [ ] 同一世界同一位置分别在无队友、待命、跟随、封路、尸潮中持续记录服务端每刻耗时的中位数和第 95 百分位、寻路次数、目标扫描次数、已加载区块数。首轮建议每 10 刻最多重选目标一次，开火前立即重验枪线。按单个队友附近有界查询，禁止每刻扫全图。记录实测后定预算。
- [ ] 通过前保持独立测试入口。重复出战、卡倒地、越权派遣、误伤中立、子弹不守恒、跨维复制和强加载任一复现都阻止默认开放。未完成的 Q/G、双持和多人长测单列，不以一个角色的成功代替六人验收。
