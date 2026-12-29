# 队员自主战斗与救援实施计划


**2026-12-29 进度**　A、B、C 已实现。各批将相互依赖的改动放在同一次提交，测试按包内可见性放在 `skill` 和 `gametest`。保留未勾项中更细的实机组合，完成范围见[联合记录](2026-12-28-next-field-loop.md#开发包验收记录)。
> [总计划 A 至 C](2026-12-28-next-field-loop.md) · 依次用 `executing-plans` 勾选执行。先看[说明与决策](2026-12-28-next-field-loop.md#这轮已经定下来的规则)和[现版角色规则](../../character-combat.md)。

**目标**　出战队员不动玩家的弹药、不破坏潜行，交战后主动救援、掩护和施放自己的 Q、G。

**结构**　`FieldCompanion` 仍代表本次派遣。行为选择和读条由它持有，长期冷却仍存入原主人的对应角色。抽取技能中可复用的计算与命中判定，沿用现有角色实现和服务端伤害路径。玩家输入、视角、背包和提示始终留在玩家一侧。

**技术与约束**　Java 25，Minecraft 26.2，Fabric。仍为一名派遣队员，不加玩家指令、按键、常驻世界扫描或第二份角色存档。以下路径相对 `src/main/java/dev/g2xmc/`，客户端相对 `src/client/java/dev/g2xmc/client/`。下文新增接口均为拟议签名。

**原作依据**　本机原作 `Player_BP_AI_friend` 有 `AI_attack_loop`、`AI_reload_selecter`、`AI_save_player_start/loop/reset`、`AI_ABS_TP_tp_player_nearst_NoCD`、`AI_AYA_U_skill_shot_loop`、`AI_YUK_U_skill_shot_loop` 等独立行为。它们能证明这些动作分开处理。决策周期、角色差别与生命加权来自下列蓝图，接战范围和多项同时可用时的取舍是 MC 适配。施法数值读[角色技能表](../../../src/main/resources/data/g2xmc/gameplay/skills.json)及各 Kit。救援、弹药、友伤和自动决策直接按负责人答复执行。

## 批次 A

### A1　枪继续占用，弹药完全免费

- [x] 先改 `gametest/CompanionGameTest.java` 中的拨弹、退弹和断开用例。增加零备弹、原枪被占、同型号不同枪、切弹、打空三匣再收队、自动保存和弹匣未满时重进。在 `gametest/MemberStationGameTest.java` 验证过期报价、异主和重复点击仍被拒绝。跑 `.\gradlew.bat runGameTest`，旧代码会拒绝零备弹派枪，或改变备弹。
- [x] 改 `combat/CompanionGun.java` 的 `preview/issue/candidate`，保留合法后备主武器和徒手两个选择。去掉库存、拨出匣数检查。`combat/WeaponLoadout.java` 的 `issue/release` 只锁定和释放同一把枪。移除归还数、存档回填和 `combat/WeaponReserve.java` 中为归还预扣的容量，保留军械库的装配、改件及兑换互斥。派遣失败回滚锁，过期回调不能解锁下一次派遣。
- [x] 只维护队员本次派遣的虚拟匣内发数、射速与换弹时间。换弹填满虚拟匣，打断后不能抢跑。不开库存账户，未命中消耗一次射击节奏，遮挡拒射不消耗。队员站 `world/camp/MemberStationMenu.java`、客户端 `screen/GrowthCharacterTab.java`、`screen/MemberStationScreen.java` 和实体名牌去掉一匣、三匣及余弹报价。服务端拒绝停用的动作编号。保留有效会话、枪 ID 复核、徒手和撤回。
- [x] 在 `CompanionGun` 每次实际射击时确定弹种。同型号比较型号 ID，枪械占用仍比较 UUID。读主人所有携带枪位，切换当前手持槽不影响，移去同型号或换回标准弹立即复原。已发射的单发效果绑定开火时的弹种。镜像只读，玩家最后一发打空后仍以实际选择状态为准。

```java
// 拟加入 CompanionGun。只读已装备枪，不查询仓库残留的弹种。
static AmmoKind ammoFor(WeaponLoadout owner, String model) {
    for (int i = 0; i < WeaponLoadout.GUN_SLOTS; i++) {
        GunState carried = owner.get(i);
        if (!carried.isEmpty() && model.equals(carried.model())) {
            return WeaponReserve.active(carried);
        }
    }
    return AmmoKind.DEF;
}
```

- [x] `combat/Hitscan.java` 的 `cover` 与 `combat/WeaponActions.java` 共用弹种基础倍率、穿甲和命中附效。覆盖 DEF、LIGHT、HP、DAM、FIRE、AP、NS、BAD。玩家的选择只决定弹种，射速、散布、配件、暴击和天赋按队员自己算。核对 #54 同型备弹仅增加符合条件的玩家容量，不凭空给子弹。
- [x] 用两把不同 UUID 的同型号枪测标准弹 → 穿甲 → 主人切到另一型号 → 燃烧 → 标准弹 → 放回枪库。逐次断言镜像、实际伤害与点燃。比较玩家未操作时各型号八种库存、弹匣、原料、配件和存档逐项不变。更新客户端 `FieldClientTest.java`。按总计划回归并提交 `fix: decouple companion fire from player ammunition`。

### A2　谁发现了谁，谁就能分担仇恨

- [x] 在 `hearing/HearingStateGameTest.java` 和 `gametest/CompanionGameTest.java` 先写下表中的组合。用两个互不结盟玩家、各自一名队员和两只独立敌人。跑 GameTest，复现旧版队员先被看见时引战、主人空枪唤醒掩护、队员开火替主人累计噪声。
- [x] 在 `hearing/HearingController.java` 的视野筛选、`afterDamage/retaliate` 与 `entity/Necromorphs.java` 的合法目标判定共用一条限制。基线 `Necromorphs.canAttack(LivingEntity target)` 只有目标，需让各尸变体调用点传入攻击者才能按敌我配对判断。沿用原有倒地与阵营判断，检查原版受击反击目标也经过此处。按敌人和主人身份记录本次交锋中已确认发现的关系。来源限敌方确认看见主人或确认被主人攻击并进入交战。单纯进入战斗模式、响声调查、子弹打空、别人的战斗都不算。已有敌人状态随交战结束、返回、脱仇、失效或换维清理，转火队员本身不会立刻忘掉该关系。不得从目标合法性检查递归调用索敌。
- [x] `entity/FieldCompanion.java` 的 `warn/cover/canCover` 只对已交战且合法的目标开放。首版保守采用未被发现时不开第一枪。敌人已确认主人时即使玩家未开枪也可帮忙。复用现有警戒和视线检查。每只敌人分别授权，不能借一次交火拉整片未发现玩家的怪。
- [x] 去掉 `CompanionGun.fire` 以主人身份发送的 FIRE。核对受击、范围伤害和后续燃烧事件，不转发为玩家 HURT、仇恨或尸潮声源。保留玩家自己开枪的正常噪声和队员可听音效。基线 HURT 通道尚未启用，本批不顺带开启。队员命中不能取消主人的隐身、消耗其首击或冒领玩家专属击杀触发。
- [x] 枪线在散布前后都查第一碰撞体。拟在 `FieldCompanion` 增加 `boolean mayHarm(LivingEntity target)` 供所有攻击共用，射程与持枪要求留在 `canCover`。生效前重查身份、敌对、阵营、仍有效的发现关系与遮挡。所有玩家、友方队员、宠物、中立与和平生物均不受 AI 的直接伤害、溅射、点燃、持续伤害、拉扯、眩晕或击退。火箭用可筛选的命中结算，禁用对环境的爆破和引火。友军增益另判。覆盖 #39 跳雷、#97 溅射、#112 特种弹头和在途效果。
- [x] 同一目标被队员击杀时，`event/G2Events.java` 沿用一次经验、一次通用委托和一次掉落归属。检查 #120 叠加上限。跑构建与 GameTest，核对噪声基线和目标切换，提交 `fix: gate companion attacks on confirmed encounters`。

| 布置 | 必须观察到 |
| --- | --- |
| 敌人只能看到队员，主人藏在墙后 | 不锁队员，不暴露主人，不抢先出手 |
| 敌人仅听见响动，正在调查 | 仍可按原规则查声源，队员不把调查升级为锁定 |
| 甲发现主人，乙没发现，丙发现另一位玩家 | 仅甲能被该队员接战并转火。队员的攻击不会让乙、丙改追主人 |
| 主人进入隐身或烟雾脱仇，敌人返回 | 停止新增攻击，清理旧关系。AI 不能续上主人的暴露 |
| 友方进入枪线、光束、火箭爆点、跳雷或旋斩范围 | 友方生命、护盾、护甲、速度、着火和负面状态均无变化 |
| 同样布置，一组禁用队员射击，一组正常射击 | 仅凭 AI 出手，玩家噪声读数与区块噪声增量均为零。击杀引起的尸群密度下降另核 |

### A3　每次倒地都传送救援

- [x] 在 `gametest/CompanionGameTest.java` 用隔墙、待命、超过原 8 格、换弹中和第二次紧接倒地复现。原来的不可抵达场景改验活队员能跨障碍，另用队员也倒地、撤队、失效重测无救援时的召回。沿用 `combat/Downed.java` 的真人和营地测试。
- [x] `Downed` 首次进入这次倒地时立即通知 `FieldCompanion.onOwnerDowned`。在原 48 格收队、待命、导航、射击和施法之前抢占。每次倒地只开一条读条，不等寻路，不消耗绷带。只限有效派遣，已撤回或已倒下的队员不会凭空重生。正常跨维、下线和死亡仍按原规则清理。
- [x] 中断动作并清理速度、无敌、瞄准、近战和持续效果。先选主人身旁已加载的可站立位置，单格空间优先复用主人可容纳队员的无碰撞位置。极窄空间若无合法落点，建议在主人脚下以无碰撞、缩小的救援姿态读条，救起后在最近安全点恢复正常体积。禁止在实体方块内生成、强载区块、复制实体或永久暂停倒计时。用窄廊、低顶、涉水、悬崖和岩浆边实测。
- [x] 用单次倒地起点统一 `readyToRevive/rescuing`、`RESCUE_START` 和客户端 `hud/G2Hud.java` 的 `rescueBanner`。T 当刻到位，T+19 仍倒地，T+20 成功一次。GameTest 固定世界时间时用服务器逻辑刻推进。普通受击不重启，队员倒下或失效立即取消。无有效救援时按原有活队友、10 秒倒计时、营地召回或死亡结算。队员自己的倒地时限和被玩家扶起方式不变。
- [x] 真人、#87 绷带自救和 AI 同刻完成时，只允许首次仍满足倒地状态的操作生效。其余不重复回血、收费或消耗自救冷却。保留 #39、#101 的单次倒地触发。成功后恢复原跟随或待命模式，待命默认留在救援处。立即再倒可以再救。
- [x] 覆盖装备、枪、掉落、召回和旧实体拦截。跑总计划构建、GameTest 与 `-PfieldTest`，更新工作站说明、`guide/GuideContents.java`、D216 与 D223 的新决策引用。提交 `fix: prioritize instant companion arrival and one-second rescues`。

## 批次 B

### 原作如何决定出招

对照本机原作 `Player_BP_AI_friend` 的 `AI_VIP_event_selecter`、`Get_Enemy_Danger_weiget`、`HP_check` 以及 `01_character_type_Enum`。两处 `AI_VIP_event` 循环定时均为 1.3 秒，在 MC 对应 26 刻。选择器分别计算队员与主人威胁池里存活敌人的危险分，再求和。缺少交战目标、技能未解锁或仍在冷却时不能放对应技能。原作使用加权随机，以下表格表示权重达到 1 的危险分，不能解读为必需的敌人数量。

| 原作角色序号 | 角色 | Q 满权重 | G 满权重 |
| --- | --- | --- | --- |
| 0 | 文 | 8 | 12 |
| 1 | 椛 | 8 | 12 |
| 2 | 鵺 | 10 | 12 |
| 3 | 幽香 | 10 | 12 |
| 4 | 天子 | 8 | 10 |
| 5 | 铃仙 | 8 | 8 |

- 原作四个 `monster_type` 枚举位的危险分分别为 1、3、99、1。MC 敌人分类并不一一对应，首版按普通 1、精英 3、真实首领 99 试调，不因这项映射开放首领。MC 的两人威胁池只计入 A2 允许接战的敌人，按敌人身份去重。相邻未发现玩家的怪不贡献危险分。
- 每项权重取危险分除以本角色对应满权重值，限制在 0 至 1。双方生命比例各自独立修正。低于 25% 时 Q 加 0.10，G 加 0.05。达到 25% 且低于 50% 时 Q 加 0.05，G 加 0.025。达到 50% 时都不加。最后再限到 1。没有有效交战对象时，低血本身不触发进攻。
- MC 选择办法为每轮对满足安全、射程、资源和动作约束的技能分别抽一次，并按 B1 顺序选一个。原作权重不等于最终施放概率，未照搬蓝图中多个事件竞争的随机调用顺序。特急救援跳过权重与定时器，无需等待下一轮。举盾收招、魔炮持续、摄影连拍等正在执行的动作也不重新抽。
- 固定输入算例为一名精英和三名普通敌人，共 6 分，主人 40% 血，队员 20% 血。文 Q 权重 0.90，G 为 0.575。幽香 Q 为 0.75，天子 G 为 0.675，铃仙 G 为 0.825。测试对照 25%、50% 边界、重复目标与 99 分封顶，再用固定随机输入确认“有机会但本次不出手”也能保留掩护。

### B1　队员自己判断施法时机

- [x] 先建 `src/test/java/dev/g2xmc/skill/CompanionDecisionTest.java`，传入已发现目标数、距离、受压、友军挡线、冷却、精力、当前动作与待命状态。再扩 `skill/SkillTimersGameTest.java`，让主人和队员有不同天赋及冷却。预期现版缺少独立施法入口，直接用 `SkillExecutor.cast(ServerPlayer, String)` 会按主控角色校验。
- [x] 新建 `skill/CompanionDecision.java` 只选动作，输入已过滤的战况，输出一个选择。`entity/FieldCompanion.customServerAiStep` 先处理 A3 和倒地，再推进当前动作，只在空闲且有合法威胁时计算下次选择。已有动作允许主动收招。用下列顺序写纯逻辑用例。

```java
// 拟议的优先顺序。攻击选项已经过解锁、资源、射线和目标检查。
enum Choice { RESCUE, CONTINUE, DEFEND, ULTIMATE, ACTIVE, COVER, WAIT }
static Choice choose(boolean rescue, boolean busy, boolean defend, boolean ultimate,
                     boolean active, boolean cover) {
    if (rescue) return Choice.RESCUE;
    if (busy) return Choice.CONTINUE;
    if (defend) return Choice.DEFEND;
    if (ultimate) return Choice.ULTIMATE;
    if (active) return Choice.ACTIVE;
    return cover ? Choice.COVER : Choice.WAIT;
}
```

- [x] 先测救援压过全部动作、紧急解围优先于长蓄力、单怪时用固定随机数分别覆盖掩护与合法施法、待命不主动位移、无枪仍能防守。战况首版每 10 刻复用一次附近目标查询。受压、瞄准线和战团人数在一次查询中得出，不给每个技能分别扫实体。救援立即处理，运行中动作按原节奏推进。普通索敌与技能选择分开。每 26 刻最多做一次技能选择，按下表计算机会，不能每次索敌都重抽。将周期、威胁映射和权重放在现有 `skills.json` 的 MC 适配参数旁，独立于威力和冷却。动态目标丢失时不朝空处反复发射。
- [x] 在 `skill/SkillTimers.java` 增加显式角色参数的 `begin(ServerPlayer, String character, String id, int ticks)`、`remaining(ServerPlayer, String character, String id)` 与 `reduce` 对应重载，原玩家入口转调。`skill/SkillProgression.java` 中核实 `campVisited` 和 `profile.of(unit.character()).skillLevel(id)`，沿用 `syncCampSkills`。分别测未访营、前 3／6／9 层 29／30、59／60、89／90 实投和后层凑数。撤回重派、切成主控、重登都不得重置角色冷却，其他角色不受影响。
- [x] 新建 `skill/CompanionSkills.java`，状态挂在当次派遣，保存动作、目标、阶段和队员自己的精力。通过 `equipment/WornGear.java` 和 `player/EffectiveStats.java` 的 `reserve` 方法 和 `talent/TalentModifiers.java` 取后备角色数据。`skill/SkillChannels.java`、`skill/KitTools.java` 只抽出需共用的计算。每次成功起手按技能规则扣一次精力并登记一次冷却，持续消耗单独扣。拒绝施法不扣费，已起手被打断不退冷却。#48 承伤缩减、#103 必杀后增益、#111 主动冷却按对应持有者与原表适用性验证。
- [x] 不伪装玩家、不暂改 `profile.active`。玩家镜头、准星、技能条、饥饿、应急物品和现有冷却包都不受队员施法影响。技能临时武器不占背包。动作阶段改变才同步给跟踪实体的客户端，复用 `FieldCompanionRenderer.java`、现有音效和粒子。终止、撤队、断线、失效、倒地清掉临时速度、减速、无敌和持续音效，过期回调不能影响下一次派遣。
- [x] 跑 `.\gradlew.bat test --tests "*CompanionDecisionTest"`，再按总计划跑构建与 GameTest。确认完全相同的玩家技能回归仍过，提交 `feat: isolate reserve skill decisions and cooldowns`。

### B2　椛与铃仙各跑通一条防守和一条进攻路线

- [x] 新建 `gametest/CompanionSkillGameTest.java`，在 `fabric.mod.json` 登记。从无枪、低血、远程压制、近身围攻和友军穿线起测。先验证现有队员不会举盾也不会救场。
- [x] 改 `skill/MmjKit.java` 和 `CompanionSkills`。椛被瞄准或近身受压时举盾，允许分担已发现主人的敌人的火力。举盾挡伤、受击积忍痛并刷新消痛延迟，举盾中无伤 20 刻可消退。威胁退出或敌人贴近时按现有持盾回旋判定一次收招，不能边举盾边普攻。前方有合法目标、未举盾且蓄力路线合适时蓄力斩，优先覆盖精英或成群目标，前方和近身交集不双算。对照 I／II 蓄力时间、II 命中减冷却、III 追加魔法伤害。
- [x] 改 `skill/ResKit.java` 和 `CompanionSkills`。铃仙被近敌压迫或主人遭围时，先判后滚位置和耐力，再闪光、脱仇和烟雾保护。队员处于待命或背靠深坑时不强行后滚。火箭按实际第一碰撞点计算爆区，避免贴脸空耗。II 的射程和自伤限制、III 双发均用现有角色规则。贴身友军无任何伤害。目标离开、救援插入两发之间时，不能补发失效的后续攻击。
- [ ] 三档分别对照同配点玩家的持续时间、命中次数和伤害，验证玩家视角不切换、两种攻击不会同刻叠发。加入 `FieldClientTest.java` 的可见出招与中断场景。跑总计划回归，提交 `feat: add autonomous guard and escape skills`。

六人的 Q 与三档必杀已按角色和档位分别验证起手、拒绝与施法时救援。参见[救援与结算复测](2026-12-28-next-field-loop.md#救援与结算复测)。下列未勾选的综合用例仍有逐帧伤害、联机声画等人工复核项。

## 批次 C

同一批分两次提交。下表中的触发条件属于可调整的 MC 选择策略，技能范围、消耗和等级效果以现有 Kit 为准。Q 和 G 都不需要玩家发令。

| 角色与文件 | Q 何时出手 | G 何时出手 | 必测反例与档位 |
| --- | --- | --- | --- |
| 文 `skill/AyaKit.java` | 已交战目标成线，有安全退步和突进落点时用风之开道。保留地面前摇、空中分支和落地硬直 | 有目标能稳定进入取景范围时蓄力，优先拍摄成群或高威胁敌人，展开后按原摄影节奏逐次确认视线 | 崖边、待命、背靠墙不乱冲。摄影范围外无伤，三档持续时间分别读取角色表。摄影中击杀不缩短本次必杀冷却 |
| 鵺 `skill/NueKit.java` | 自己被集火时隐身脱仇。只在合法开火窗口消耗自己的首击必暴 | 附近已交战的目标密集时施放深渊，按原间隔吸引、减速和结算 | 无枪无可用攻击时不浪费进攻型首击。每个击杀只延长一次且有上限。验证 II 恢复、III 正常结束爆发，撤回中断不触发收尾爆炸 |
| 天子 `skill/TenKit.java` | 群敌进入原技能半径或近身精英逼近时开天，按各段节奏交替开枪 | 有持续交火条件时开启强化双左轮，按配点决定时长 | 普通免费备弹不能抹掉必杀期间的免换弹、移速和精力效果。验证末段倍率、II 命中回血、III 要石与延时。没有主武器也能操作专属左轮 |
| 幽香 `skill/YukKit.java` | 射线能稳定覆盖目标且精力足够时站定蓄力。持续锁定期间模拟按住，断线、精力不足或被打断时收招 | 精英持续压制、生命危险或密集射线成立时开启不朽者，按原限制使用临时火力 | 墙后不追射，友军穿线停火，零基础冷却不能逐刻重启。分档验证穿透、III 时长与伤害，退出后还原武器状态 |

- [ ] C1 先为文和鵺增加可用、拒绝、打断、队友同时受影响四类测试。跑 GameTest 复现缺口，再接两套行为和必要的共用计算。首击、隐身、拍摄和吸附都按施法者独立记录。复测并提交 `feat: automate companion dash photography and abyss control`。
- [ ] C2 先为天子和幽香增加持续开火、目标丢失、精力见底与待命救援测试。复现后接两套行为。专属武器只在对应技能需要时接管，检查虚拟匣、玩家弹药和退出清理。复测并提交 `feat: automate revolver and beam companion skills`。
- [ ] C3 在 `CompanionSkillGameTest` 用可重复的输入覆盖六人各 Q 和三档 G，每种至少一次成功、一次拒绝和施法中主人倒下。两位玩家可同时派出同一角色，互不串冷却、仇恨、伤害或救援。回归 #16、#39、#54、#75、#84、#96、#101、#120 与食物掉落计数。特别对照玩家原有精力、技能、击杀触发、F5 镜头与声音。
- [ ] C4 对比空闲 200 刻和有敌 200 刻的 `scanCount/pathCount`，确认不会逐技能重复索敌，固定场景不额外加载区块。记录真实敌人会移动时的漏放、误放和空放。更新[角色说明](../../character-combat.md)与玩家手册，跑总计划回归，提交 `test: verify autonomous casts and rescue interruption across the roster`。
