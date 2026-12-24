# 下一阶段开发计划 · 从新档到军械库和第一场战斗

> 2026-12-24 补充裁定见 [D196](../../../DECISIONS.md#d196--队员站切角与调试开关)。下文 K 页选角、队员站暂不售卖的原计划已调整。正常切角请到已授权的队员站，K 页继续提供天赋、属性和技能。

> 执行时采用 `superpowers:subagent-driven-development` 或 `superpowers:executing-plans`，按小批次交付。勾选表示该项已按所列条件验过。本文为规划，以下功能尚未随本文发布。

**目标**　单机生存玩家关闭作弊，从出生点出发，在新世界找到废弃营地，激活通讯台，免费或付费购买设施绑定权，打开军械库领枪，自己分配点数，打一场能补弹的战斗。在战斗界面读懂原版生命、经验和饥饿值，带回搜索所得换科研点，保存退出后继续游玩。单机体验优先，服务器配置保留 WIP。

**架构**　沿用 `CampSavedData`、`CampPurchases` 的世界授权和扣款恢复，枪械与玩家成长放在玩家档案。K 管成长，军械库管枪和配装，弹药台管回收与补弹。所有物品、枪械、点数、扣款由服务端裁定。

**技术栈**　Minecraft Java 26.2、Fabric、JDK 25、仓库现有 Gradle Wrapper 和 Python 标准库。无新依赖。

**依据**　主线 [15283ff](https://github.com/SweetDumplingPorridge/g2xmc/commit/15283ff563e615e919b94676b2da6ef46bf07155)、[PLAN](../../PLAN.md)、[状态归属](../../STATE-OWNERSHIP-M0.md)、[D42](../../../DECISIONS.md#d42--角色切换是服务端事务并退还已投入的技能点)、[D188–190](../../../DECISIONS.md#d188--战斗输入与角色能力)、[#19 的玩法稿](https://github.com/SweetDumplingPorridge/g2xmc/blob/ee8fb2fca5f2d3f10575be25cc1dfe414e7574f5/docs/GAMEPLAY-DESIGN-v0.2.md) 和 [D191](../../../DECISIONS.md#d191--单机生存入口与私人枪库)。#19 仍是提案，仅采用下述范围。

## 先看当前玩家能走到哪一步

以下是开发基线，表中的管理员限制是本阶段要解除的障碍。调试命令例外。

| 环节 | 已在主线 | 玩家仍会卡在哪里 |
| --- | --- | --- |
| 角色与战斗 | 六人各有主动、三档必杀和被动。X 切模式，Q/G 施放，K 打开天赋，U 看手册 | 新角色有 2 技能点和 2 属性点。K 只能花天赋点。选角、学技能依赖管理员命令，调试加属性也不扣点。锁定提示把普通玩家指向无权限的命令 |
| 武器和弹药 | 9 种枪、8 弹种规则、备弹、八槽配件、专属副武器。已有枪和台子时，普通玩家可回收并按 3 原料换 6 发标准弹 | 枪仍是 `GunItem` 和 `ItemStack`，能经主手或命令转入槽。缺少无作弊获得普通枪和台子的完整路径。装填能通过测试不代表能自己拿到首枪 |
| 营地 | 有随机补给营地、感染巢穴、无 Boss 竞技场和神印。通讯台已能登记，三类设施有公用授权、世界首免、按世界保存的费用和恢复 | 随机补给营地不保证出现在出生点附近。登记和购买界面限管理员。`WEAPON_VAULT` 只有授权枚举，`FacilityGift.workstationFor` 对它返回空。缺实物、绑定和发枪 |
| 装备与经济 | 12 格、666 件装备、75 套、515 条回收记录、六类工作站、信用点、科研、委托均有实现 | 装备页和扩容、拆解机、六站、技术资料、配件试验仍有权限限制。当前没有六站通用生存来源。仓库测试用方块由后台提供。弹药台基础回收与高级铸造的权限不同 |
| 背包与治疗 | 普通背包应急格、绷带、五种可饮药水、T 治疗、Y 进食、整栈补货、治疗增益已实现 | I 页战斗背包和手动拾取仍属管理员试验。首次快照丢失有 #275 候选修复。扩容失败缺反馈。双人真实网络、断线和长期存档仍需验收 |

**不要按表行数重开任务。** 1,516 件注册物品不等于每件都有独立使用效果。123 条天赋中 64 条 `effects` 为空，部分由脚本处理。55 个装备通道中 31 个没有走 `GearChannels` 通用映射，其中 2、3、8、9 由 `AttachmentEffects` 消费，21 由 `ArmorPlates` 消费，46–48 由奖励路径消费。逐项核对真实行为后再列缺项。原始通道 51 的死亡惩罚应随撤离规则处理。

## 云端维护组复核

截至 2026-12-23 有 22 个开放 PR 和 12 个开放 issue。以下按当前主线归并，包含已合并 PR 的后续评论。这里的建议不会自动合并或关闭任何条目。

| 条目 | 复核结果与处置建议 |
| --- | --- |
| [#275](https://github.com/SweetDumplingPorridge/g2xmc/pull/275) 与 [#272 后续](https://github.com/SweetDumplingPorridge/g2xmc/pull/272#issuecomment-7948207047) | 优先采纳。候选 `a4fc913f` 已包含 #274 的布局和拖放。隔离客户端在首次查询前耗完共享预算，同一页自动恢复为 5 份绷带。另一次被拒后先关页，不再重试。再打开正常只查一次。全程应急格写版本为 1，未触发交换。只读重试由界面 tick 驱动，不能重放写请求 |
| [#270](https://github.com/SweetDumplingPorridge/g2xmc/pull/270) | 建议独立采纳。候选 `a27f49c6` 的 4 个图标包单测通过，另用 Windows 文件句柄真实锁住测试目标，出现 WinError 5 时旧包字节不变、无 .part 残留，解除占用可重建 |
| [#273 后续](https://github.com/SweetDumplingPorridge/g2xmc/pull/273#issuecomment-7939185829)、[#265 后续](https://github.com/SweetDumplingPorridge/g2xmc/pull/265#issuecomment-7920098429) | 均成立。K 页修正解锁路径。扩容菜单把 `BackpackStorage` 的结果压成 `.changed()`，应区分无容量、储物已满和背包已满，成功后清除失败提示 |
| [#271 后续](https://github.com/SweetDumplingPorridge/g2xmc/pull/271#issuecomment-7929661874)、#22、#38、#45、#120 | #274 已接 E 对准倒地队友，单机先验，双端复验排后。复测退战、死亡、方块和物品预测、缓慢回血、T/Y、I 拾取与改键。HURT 噪音按裁定关闭 |
| #250、#256、#48、#134、#135、#150、#18、#20、#27、#34 | 主线已覆盖相关工作或原补丁前提已移除。实查主线 JAR 声明与仓库文件逐字节一致，LICENSE 在包内。#256 所针对的单计数迁移已删除。对照残余测试与验收意见后再由维护组收尾，不整支回灌旧代码 |
| #19、#31、#118、#119、#266 | 提取营地设计和首局验收，复用现有结算。不要重复做装备保底、旧档迁移、第二钱包或单独的验收框架。#31 此前关闭的普通付费入口由本次新裁定调整 |
| #12、#16、#83、#84 | #16 两个 Loom 本地生成的中间 JAR 差异未核准，保留待审，在候选提交上不带生成参数验证。#84 仅按独立工作流升级复核，#83 涉及固定 Gradle 版本，不随玩法升级 |
| #17、#40、#37、#9、#11、#23、#35、#36、#123 | 内置手册更新新手路径。第三方联动、测试工具链单列。美术与图标提案不纳入本阶段，#123 已被退回 |

## 这次裁定改变了哪些行为

| 玩家动作 | 服务端结果 | 不应发生 |
| --- | --- | --- |
| 关闭作弊建世界 | 默认文，副武器固定相机。正常玩法不要求管理员或额外启动参数 | 出生赠送普通枪、开放调试命令、为了试用要求先开局域网作弊 |
| 战斗外按 K | 保留天赋，新增角色、属性、技能页签。切角确认页说明目标角色重置和退点 | 花点依赖命令，客户端自报价格，复用允许强制战中切换的管理员路径 |
| 在通讯台购买 | 每世界每种设施首次免费。后续由购买人付费，授权归该营地公用 | 把世界首免和个人首枪写在同一个开关里 |
| 首次成功打开任一激活且绑定有效的军械库 | 个人枪库增加一把 `smg`。按世界和玩家保存领取记录，携带主武器由玩家选择 | 触碰、购买、预览、绑定或开页失败就发枪。换营地、换角、死亡、重登、重启后重发 |
| 切到椛、鵺、铃仙或幽香 | 成功切角时查个人全部枪，缺 `light_pistol` 免费补一把，自动装备到副武器。未到过营地也生效 | 等首次开库，因枪已在身上重复发，已有重手枪时销毁它，切角失败仍发枪 |
| 切回文或天子 | 普通副武器自动归库，保留安装件，退弹。分别锁定相机 `camera`、双左轮 `revolve` | 往背包塞枪，用新枪覆盖装过配件的旧枪，把无限备弹变成有限弹药 |
| 搜索、存枪、兑换 | 营地之间共享个人收藏。配件随枪，弹匣和备弹随人。额外搜索所得可在营地主动换科研点 | 枪变为原版物品、自动出售新发现、用赠品刷点、跨玩家取用或复制配件 |
| 战斗模式 | 现有战斗仪表接管原版生命、经验条和等级、饥饿值。定位标记并入顶部方位指示器，退战交还原版 | 重复画条，以角色经验代替附魔经验，遮挡氧气或遗漏定位信息 |
| 骑乘与战斗互斥 | 战斗中禁止上坐骑，收枪也一样。骑乘中禁止主动进入或退出战斗，先下坐骑再切换 | 强制下马、自动退战、异常组合下锁死下坐骑操作，或拒绝操作后仍报告切换成功 |

### 需要验证的 MC 适配

下面是实施默认值，可按实测调整。数值优先核对原始数据，查不到才用现有玩法 JSON 中单列的适配参数。无需迁移旧档，也不支持游玩中途安装。

- 个人收藏允许同型号多把，按实例区分来源与安装件。仅搜索得到的多余普通枪和可交付配件允许兑换。首枪、补枪和专属枪不可兑换。先保留至少一把该型号，已装备或仍有安装件的枪不可兑换，给出卸下指引。轻手枪选择优先沿用当前或上次那把，首次有多把时按入库顺序。枪已在其他槽时移动引用。
- 初领冲锋枪暂给本人 35 发标准弹，取自 `weapons.json` 的 `smg.mc.magazine`，属于一次性起始补给。枪库中的枪一律空膛。领取时有余量上限冲突就保留未领取的差额，不能因补弹失败重复发枪。后续取枪沿用正常装填时间。
- 存枪时把有限弹匣逐弹种退回个人备弹，保持总量。兼容口径先沿用已有枪型和弹种限制，同型多把共享备弹，携带槽分开计算弹匣。按备弹加在膛数量预留退弹容量，容量增益失效时超额只可消耗。无限来源装入的弹不能进入有限池。弹药台主动回收备弹换原料继续用原有损耗规则。自动归库不调用当前会折损并变卖备弹的 `WeaponReserve.unload`。
- 搜索枪概率和科研兑换价先核对原作搜索、回收表。无证据时提议每个首次生成的野外补给箱有 5% 机会出一把普通枪，重复枪 100 科研点，额外配件按现有科研标价的 10% 向下取整。全部可调，首轮记录十次真实搜索和实际所得，固定种子回归另测。无价或无来源的条目先不收。禁止购买再兑产生正收益。
- 仅开放正常玩法权限。保留 `G2Permissions` 的管理员及以上检查和已有调试开关。服务器配置在当前阶段只保留 WIP 版本，不加一套角色权限或服务器设置界面。单机仍由集成服务器结算。

## 实施顺序

公共类路径相对 `src/main/java/dev/g2xmc/`，客户端相对 `src/client/java/dev/g2xmc/client/`，单测相对 `src/test/java/dev/g2xmc/`，资源相对 `src/main/resources/data/g2xmc/`。每批先跑出所列失败用例，再改实现并复验。下文标明新增文件，其余路径指已有代码。

### 1 · 让关闭作弊的存档能正常操作，先更新战斗 HUD

- [ ] 同批验证[护盾和战术动作](#第一批补充调研--护盾和战术动作)，先修实际伤害与 HUD 联动。动作手感方案先实测再定。

- [ ] 新增 `gametest/SurvivalAccessGameTest.java`。普通生存身份、默认启动参数进服，能打开装备、扩容、进入战斗按 I 拾取。分别检查普通玩家不能调试、管理员未开调试选项仍受限、有权限且启用后能调试。更新过时的权限预期，同时保留死亡、伪造会话、过距、过期、无物资拒绝用例。
- [ ] 在 `equipment/{GearMenu,GearBackpackMenu,GearWorkbenchActions,VanillaArmorEntryGate}` 和客户端普通背包接入装备按钮。同步启用十二格与原版防重复穿戴。无空位拒绝时原物品、名称、附魔、组件、数量不变。将 `BackpackStorage.MoveResult.outcome` 传给 `screen/GearBackpackScreen`，下一次成功清除旧提示。
- [ ] 逐项解除 `combat/CombatBackpack`、`attachment/{AttachmentNetwork,AttachmentMarket,AttachmentChestLoot}`、`workstation/{WorkstationMenu,WorkstationActions,ArmorStationActions}`、`block/{PersonalStorage,DisassemblyMachineBlock,AmmoPressBlock}`、`player/{DisassemblyMenu,RewardBonuses,TechDataUse}` 的玩法限制。同步复查 `event/G2Events`、`loot/CreditDrops` 的每日、击杀、委托和奖励，检查客户端接入条件。通讯台随第 4 批开放。调试 HUD、后台发试验物品和管理命令不随之解锁。
- [ ] 在 `G2xmcClient`、`CombatClientInteraction`、`hud/{G2Hud,FieldStatusInstrument}` 共用同一个战斗显示条件。现有仪表已读生命和最大生命，在原位置补吸收量与中毒、凋零提示，和模组护盾分开。饥饿条靠近耐力，标明数值与饥饿效果。经验细条及原版等级放在技能盘下缘，窄屏移到仪表下方。沿用原版同步，不加每刻网络包。
- [ ] 在 `combat/WeaponSlots.setCombat` 处理实际状态变化前检查 `player.isPassenger()`。骑乘时双向拒绝，回同步当前状态并提示「请先下坐骑」。保留同状态同步与倒地限制。X、`CombatNetwork`、`command/G2Commands` 的切换、开、关共用检查。命令按实际结果反馈，拒绝时不重置精力、护盾、武器和会话。死亡、断线、重生仍按 `CombatLifecycle` 清理。
- [ ] 复用 `combat/{CombatInteractionLock,CombatHandPolicy}` 与 `CombatClientInteraction` 已有的实体交互阻断。拔枪、收枪均不得上坐骑，保留 E 救援。核实 26.2 的 `ServerPlayer.startRiding(Entity, boolean, boolean)` 非交互路径，若可绕过且 Fabric 无相应事件，再对玩家上坐骑入口补最小服务端限制。保留下坐骑操作，避免异常组合锁死。
- [ ] 新增 `combat/CombatRidingGameTest.java`。覆盖先骑后按 X、先战斗后骑、骑乘与切换同刻先后到达、异常骑乘战斗态拒绝手动退战、下坐骑后切换成功、断线重生清理。马作基本用例。舟和矿车也走乘客状态，作为暂拟的统一范围一起复验。非战斗时原版骑乘、跳跃和下坐骑不变。
- [ ] 已核对 26.2 的 `Hud.java` 与 Fabric `VanillaHudElements`。战斗仪表可绘制时用 `HudElementRegistry.replaceElement` 条件代理 `HEALTH_BAR`、`FOOD_BAR`、`EXPERIENCE_LEVEL` 和 `INFO_BAR`。经验与定位各自显示，取消原版底部的重复条。复查 `HudStatusBarHeightRegistry` 对护甲和氧气的影响。仪表无法绘制、退战、旁观或重连时委托原版，尊重 F1。
- [ ] 当前 `hud/G2Hud` 尚无方位刻度。新增 `hud/FieldCompass.java`，在战斗 HUD 顶部居中绘制随镜头转动的方位刻度和原版定位标记。沿用 `LocatorBar` 所读的客户端航点、可见范围、图标颜色、远近样式和高低箭头，排除镜头所属实体，不扫描世界或额外发送坐标。无目标时只留刻度。测正前、左右边缘、跨北向、上下层、定位关闭和切维度，避开 Boss 条及其他顶部提示。定位与寻找营地的信号指南针分别验收。
- [ ] 用隔离客户端对照受伤、吸收、进食、拾取经验、跨级、切换模式和死亡重生。覆盖第一与第三人称、GUI 宽 309/310、624、899/900 及极小窗口，确认原版条和替代条恰有一套可见，弹量、技能、文字不重叠。记录前后截图。

### 2 · 先把枪从物品系统分离，再接入发枪

- [ ] 扩充 `ProfileCodecTest`、`combat/ExclusiveSidearmsGameTest` 和 `attachment/AttachmentInstallGameTest`。同型号 A/B 装不同配件，存取 A 后重登，B 不变。验证同一把枪不能占两个槽，未知引用拒绝写入，异常数据沿用现有保护。退弹示例写成以下等价断言。

```java
// 同一玩家同一有限弹种，测试记录归库前 18 发备弹、7 发在膛。
assertEquals(25, reserveAfterStow);
assertEquals(0, magazineAfterRedraw);
assertEquals(techBefore, techAfterStow);
assertEquals(scrapBefore, scrapAfterStow);
```

- [ ] 新增 `combat/Armory.java`、`combat/GunState.java`，由 `player/PlayerProfile` 持久化。每把枪仅存实例标识、型号、来源和八槽安装件。玩家保存领枪记录、按弹种分类的备弹和各携带槽弹匣。`combat/WeaponLoadout` 的 0、1、2 只引用实例，3 仍处理近战。枪库界面按引用判定在库或已装备。禁止另存一份枪或把弹量写回枪对象。
- [ ] 同批切换 `combat/{WeaponSlots,WeaponActions,WeaponSwap,WeaponReserve,AmmoReserve,ActionGate,CombatNetwork,QuickMelee,ExclusiveSidearms}`、`skill/{AyaKit,TenKit}` 和 `block/AmmoPressBlock`。射击、装填完成时重新核对拥有者、槽、枪和动作序号。归库、打断、死亡、切角时清理旧动作。换弹种和弹容变化不得增弹。无限规则只在原有允许的枪型、槽和弹种生效。
- [ ] 迁移 `attachment/{AttachmentInstall,AttachmentNetwork,AttachmentCompatibility,WeaponAttachments}`、`screen/AttachmentScreen`。以枪实例定位安装槽，拆下的实体配件整件归还。满包时先验证能否接收，失败不改动任何一端。保留名称、附魔、自定义组件和数量。散装配件仍按既有物品交互，枪身不使用隐藏的物品栈。
- [ ] 清除 `combat/GunItem`、`registry/{G2Items,G2Components}` 中的枪物品注册和枪用组件、主手配装和 `ASSIGN_HELD`。同步更改命令、演示套件、`G2SelfCheck`、`net/{WeaponHudPayload,CombatSyncPayload}`、`hud/FieldWeaponStrip` 及相关测试。用枪型 ID 查展示信息。确认创造栏、掉落、容器、漏斗、原版物品命令都不能产生枪。枪支用途全部迁完再合入，避免两套存档同时写。

### 3 · K 页选角与点数真正可用

- [ ] 扩展 `skill/CharacterIntegrationGameTest`，用新玩家的 2 技能点、2 属性点测试实际扣费、重复请求、升级上限、非当前角色、战中和倒地拒绝。用椛作为常规枪械测试角色，文和天子覆盖锁槽边界。
- [ ] 扩充 `net/{ProfileSync,ProfileSyncPayload}` 和 `ClientProfile` 的只读快照，包含当前角色、六项属性、技能等级和余额。新增 `net/GrowthActionPayload.java` 传选择目标、操作类型和所见版本。在 `G2xmc` 处理，核实发起者存活、非旁观、非倒地、战斗外、版本有效。服务端按白名单处理 `str/vit/dex/agi/int/pow` 每次一点。技能走 `SkillProgression.unlock` 和现有计费，主动一级、必杀三档。天赋仍走原入口并复核战斗状态。成功用 `Progression.publish`，已发布的路径不再发一次。
- [ ] `character/CharacterSwitch.switchTo(player, targetId, false)` 在提交前预检归库、退弹、补枪和装枪。沿用 D42，重置目标角色技能，按实际花费退还并清账，不重置属性。切角失败整个状态保持原样。首次登录的专属枪修复与成功切角的轻手枪补发分离，射击失败和重连不触发赠品。
- [ ] `screen/TalentScreen` 保留天赋，显示角色、属性、技能页签与切角确认。显示技能效果、费用、余点、不可用原因和三档区别。修改 `skill/SkillExecutor` 锁定提示、`guide/GuideContents`、中英文语言表及 `docs/character-combat.md`。无命令跑通文 → 椛 → 天子 → 铃仙 → 文，重复一次后普通手枪仍一把且配件不变。

### 4 · 新档找到营地并完成免费与付费购买

- [ ] 扩充 `gametest/{FieldSiteStructuresGameTest,CampStandardFeeGameTest,CampRecoveryGameTest}`。固定平地、海洋、陡坡种子分别验证出生点可达、存读不重复建营地。另测两个购买请求争首免、付费余额不足、离开菜单、重启恢复。
- [ ] 新增 `world/camp/StarterCamp.java`，在出生点附近保证一处未激活通讯台和安全落脚点。复用现有营地结构素材，避开出生落点和既有建筑。候选范围暂取 128 格，海洋用带入口的小平台兜底。计划位置随世界保存，查询不强制生成远处区块。新增 `world/camp/SignalCompassItem.java`，新玩家获一个，默认指向最近已激活台，潜行右键探索未激活台，首次提示如何切换。
- [ ] 在 `block/CampTerminalBlock`、`world/camp/{CampSavedData,CampMenu,CampPurchases,FacilityGift}` 和 `screen/CampScreen` 开放激活与购买。公开营地，个人撤离登记分开保存。复用世界账本、报价、菜单会话和扣款恢复。默认每类首免，其后按世界锁定价格扣 `CREDITS`，现默认 40。付费先显金额再确认。免费报价失效时刷新，不能静默转扣。没有服务的设施不收费。
- [ ] 新增 `block/WeaponVaultBlock.java`，登记到 `registry/G2Blocks`。先卖军械库与弹药回收台两类有效授权。按 #19 免费首购时半径 16 格内无对应实物才掉一件，有则不补，付费不赠。实物首次交互才尝试绑定同维度、已激活、已授权、同类信道空闲的最近通讯台。绑定半径暂取 16 格，同距按营地 ID。拆工作站释放信道，拆台停用，卸载区块保留绑定，均不重置首免。
- [ ] 补 `recipe/` 与掉落表。设施框架四角铁、四边木棍、中央工作台。框架加铁和火药做军械库，加砂轮和高炉做弹药台。砂轮是对草案石磨的暂拟替代。下界之星、避雷针、潜影贝壳、红石做核心。核心配框架做未激活通讯台，配指南针做信号指南针。另给现有六站、拆解机逐项接入生存配方或结构来源，按 #19 映射核对，避免两个方块售卖同一授权。角色页不要求先买队员站。

### 5 · 开军械库、搜索、兑换和补弹

- [ ] 新增 `gametest/ArmoryGameTest.java`。首次有效开页得到一把冲锋枪，同页刷新、跨营地、重登、死亡均不再发。先找到同型号也不消耗首枪资格。另一个玩家共用已付费设施，领取记录与库存独立。未激活、无绑定、距离过远、开页失败均不发。
- [ ] 新增 `world/camp/ArmoryMenu.java` 和 `screen/ArmoryScreen.java`。用现有工作站会话约束。在服务端确认有效菜单已打开后，将枪和首次领取标记写入同一玩家存档，再发送库存快照。显示在库、已携带、专属、来源、配件、个人弹量。可携带、归库、装卸配件、预览并确认兑换。命令不能成为领枪前置。
- [ ] 在 `attachment/AttachmentChestLoot` 所用的野外箱入口核对 26.2 的真实开箱时机。新增 `loot/ArmoryFinds.java`。仅以首次有效搜索结果结算，方块容器只记录来源和是否已领，枪直接进私人枪库。漏斗、无玩家生成、关开、重载不能重抽。用同一个发现标识在玩家侧去重，存档先后顺序不同也不重复给。普通配件保留整件来源，拆装或转移不得凭空获得兑换资格。
- [ ] 兑换复用 `player/Economy` 的 `TECH`，先校验营地、归属、来源、实例、数量、报价和余额空间。现有 `Economy.add` 会饱和，超过上限必须先拒绝。确认后一次消耗一次入账。预览不扣除，双击、旧版本、断线重试均不多给。测同型号 A/B 保留 A 只兑 B、安装件未卸、赠品、已携带、余额临界和配件堆叠。
- [ ] 弹药台从玩家携带槽选择目标。击杀拿回收品，回收品按现有规则变原料，基础 3 原料换 6 发标准弹，再实际装填射击。验证特殊弹种、台子升级、原料不足、满备弹、无限备弹、归库后重取。回收不产生科研点，科研兑换不产生弹药。

## 第一批补充调研 · 护盾和战术动作

**交付建议**　和战斗 HUD 一起校验护盾、翻滚与滑铲的实际伤害，再调动作手感。静音翻越和滑铲低姿态各做一个小场景验证。下列外部代码仅用于对照设计，未引入依赖。分支和 issue 覆盖不同版本，未在本机安装这些模组。

### 护盾的开关和回充

依据 [D193](../../../DECISIONS.md#d193--按发生器配置破盾保护与回充延迟) 和 [PLAN §8.3–8.4](../../PLAN.md#83-eight-systems)。建议将两个独立字段放在 `gameplay/gear_adaptation.json` 的发生器条目，按现有 `items.json` 的型号 ID 读取。两项暂用下列拟定名称，配置归逻辑服务端，不扩展服务器管理界面。

| 发生器 | `breakProtection` | `rechargeDelaySeconds` | 剩 2 点盾、正面受到 10 点伤害、效率为 1 |
| --- | --- | --- | --- |
| 普通盾 | 开 | 默认 5 秒，受既有属性修正 | 消耗 2 点盾，其余 8 点免除，破盾事件一次 |
| 持续回复盾候选 | 关 | 0 秒 | 消耗 2 点盾，其余 8 点继续走闪避、护甲、血肉与痛感 |

- [ ] 区分装有发生器和护盾正在工作。仅战斗中且 `GearSlots.GENERATOR` 第 7 格有效时吸收、回充并显示。手持、背包、原版副手均无效。退战或卸下立即停用，快速重入不满盾。现有 `CombatResourcesPayload` 只给当前盾值，`FieldStatusInstrument` 无条件画轨道。显式区分未启用与启用但空盾，空盾显示回充状态。
- [ ] `CombatResources.shieldArcDegrees` 默认水平总角 120°，正面左右各 60°，角度词条按原始半角乘二，生存 122 另加 30°，总角限制在 0–360°。侧后方超出弧、无来源方向、原本绕过护盾的伤害不触发破盾保护。测试正面、实际边界、边界外与背后。
- [ ] 延迟盾沿用 `spendShield` 实际扣盾才重计时，默认基础 100 tick、每秒 2 点。正延迟应用 POW、装备与天赋，保留 0.5 秒下限。显式配置 0 秒时绕过该下限和一切等待，持续按正常资源 tick 回充，受击不暂停，入战与重新装备不会瞬间充满。切换型号不继承另一种盾的延迟策略。未指定哪款采用持续回复，先不把 296–301 中任一款指定为候选。
- [ ] `DamagePipeline.apply` 按方向、有效盾量、效率计算实际吸收和消耗。只有这次实际耗尽正盾量且开启保护，才免除同次结算的溢出。保留 `resolve` 的真实扣盾、文的破盾被动和回充计时。免除部分不算吸收、受伤、痛感或受击收益。空盾在回充前再挨一下没有通用保护。文的独立被动另算。
- [ ] `CombatLayerTest.shieldEfficiencyStretchesTheAbsorbedDamage`、`GearCombatChannelsTest.shieldEfficiencyBonusReducesWhatTheShieldCosts`、`SliceGameTest.overflowPastTheShieldEntersPain` 当前都验证溢出下传。保留为关闭保护的对照，配对增加开启保护的断言。另测恰好打空、极小余盾、同 tick 第二击、回充后再破、零延迟开保护与正延迟关保护，防止把两个字段绑定。多弹丸按实际伤害结算次数记录，暂不合并成整次开火。

### 本机对照结果

在主线 `15283ff` 的游戏代码上临时扩展 `EnvironmentDamageGameTest`。使用加载完成的生存玩家、椛、无主动格挡，同 tick 内在动作成功后立即调用 `hurtServer`，伤害为 6 的僵尸近战。各列是独立样本。第二组将攻击者放在正面，用 296 号发生器并由测试夹具预充，不能当成自然入战回充速度。

| 条件 | 站立 | 翻滚起手 | 滑铲起手 |
| --- | --- | --- | --- |
| 原版受伤计时字段 | 0 | 8 | 6 |
| 战斗内，无发生器 | 生命 −4.2，痛感 +1.8 | 生命 −4.2，痛感 +1.8 | 生命 −4.2，痛感 +1.8 |
| 战斗内，有充足护盾 | 盾 −6，生命不变 | 盾 −6，生命不变 | 盾 −6，生命不变 |
| 战斗外，强制预充作对照 | 生命 −6，盾不变 | 不适用 | 不适用 |

盾先承伤符合 §8.3。无盾时动作起手仍受伤确已复现。`CombatRoll.act` 写入原版 `invulnerableTime`，26.2 `LivingEntity.hurtServer` 的差额判定要求该值大于 10，`CombatDamage` 回写生命伤害前还会清零。建议在模组内保存动作免伤截止 tick，对未被护盾接住的适用攻击，在护甲和痛感之前判定。别给原版计时器加一个常数。保留虚空、摔落等现行环境伤害路径，天子的瞬移独立处理。先用普通角色验证起手、最后受保护一刻和过期首刻，再验椛、文和天子。两轮观察各通过 735 项含临时探针，撤回探针后 734 项基线通过。探针只记录数值，测试通过不能证明动作免伤生效。

### 四个模组里值得借鉴的做法

| 来源与实现 | 遇到的问题 | 放到本项目里怎么做 |
| --- | --- | --- |
| [StepUpBlocks](https://github.com/kabanod1m/StepUpBlocks) 的[按键与步高判断](https://github.com/kabanod1m/StepUpBlocks/blob/a92303665f2555bc1113f5db049a57062c11f897/src/main/java/org/winglessbirds/stepupblocks/event/ClientEndTickHandler.java#L24-L48) | 持续改步高会影响所有满足条件的移动，无法单独表达一次翻越后的硬直。这是适配限制 | 只借鉴按键、蹲伏、游泳的条件。普通台阶和半砖照常走，不常驻修改步高 |
| [ParCool 翻越](https://github.com/alRex-U/ParCool/blob/c17e61fd5281bf99eeb10b1de56b4c23bbcc327a/src/main/java/com/alrex/parcool/common/action/impl/Vault.java#L104-L138) 先测实际前移是否受阻，再测抬高后的通路 | [作者解释连续障碍间距太小时上一次动作尚未结束](https://github.com/alRex-U/ParCool/issues/255#issuecomment-2106254576)。另有[单机暂停后动画仍推进的报告](https://github.com/alRex-U/ParCool/issues/537) | 只上到安全顶面，不借用其 1.5 格围栏分支。用世界 tick 控制结束。同键按住不重复触发 |
| [Combat Roll](https://www.curseforge.com/minecraft/mc-mods/combat-roll) 支持方向输入，分别管[跳跃和自动跳跃](https://github.com/ZsoltMolnarrr/CombatRoll/blob/21ea9cbdb45b4abca4408c3a90bb2587b3711b29/common/src/main/java/net/combat_roll/mixin/ClientPlayerEntityMixin.java#L34-L64)、[独立免伤计时](https://github.com/ZsoltMolnarrr/CombatRoll/blob/21ea9cbdb45b4abca4408c3a90bb2587b3711b29/common/src/main/java/net/combat_roll/mixin/LivingEntityInvulnerable.java#L14-L35) | [维护者确认与 Better Combat 的挥击动画需要互斥](https://github.com/ZsoltMolnarrr/CombatRoll/issues/47#issuecomment-2206105726)，[旧版暂停时仍回充](https://github.com/ZsoltMolnarrr/CombatRoll/issues/45) | 翻滚读移动意图，枪口和镜头朝向独立。动作与近战、装填、应急用品共用现有动作校验。只借独立计时，避免绕开护盾顺序 |
| [FastMove 的尺寸与眼高处理](https://github.com/BeeeBea/FastMove/blob/f7ea3c7b37afb104f7b335e19453a29c792a803c/src/main/java/io/github/beeebea/fastmove/mixin/PlayerEntityMixin.java#L191-L202)，对照 [ParCool 定向减速](https://github.com/alRex-U/ParCool/blob/c17e61fd5281bf99eeb10b1de56b4c23bbcc327a/src/main/java/com/alrex/parcool/common/action/impl/Slide.java#L55-L72) | FastMove 有[下坡受伤和空中误触](https://github.com/BeeeBea/FastMove/issues/30)与[连按空中翻滚叠速](https://github.com/BeeeBea/FastMove/issues/66)报告。ParCool 有[枪械模组导致滑铲碰撞箱异常的报告](https://github.com/alRex-U/ParCool/issues/515)，[联机回弹未在作者单机复现](https://github.com/alRex-U/ParCool/issues/439#issuecomment-3392841521) | 单机先验真实碰撞、视点和枪口。落差保留重力与已有坠落距离。禁用空中再加速，联机回弹另测 |

### 建议试玩的三种动作

以下键位组合、硬直和姿态属于候选 MC 适配，翻滚与滑铲保留 [D50](../../../DECISIONS.md#d50--b5-翻滚与滑铲共用一条入口快速近战接上近战暴击通道) 的基础消耗和角色联动。

| 动作 | 起手与收益 | 代价和边界 |
| --- | --- | --- |
| 静音上翻 | 战斗中贴近障碍，向前、蹲伏加新按跳跃，默认 Ctrl + W + 空格。单按空格仍跳。只处理超过正常步高、不超过一格且能按原版高度跳上的顶面 | 先试 6 tick 抬升前移、4 tick 收势，共 0.5 秒。无无敌。可转头，锁射击、换弹、再次位移。碰头、无支撑、目标被占时拒绝，执行中受阻在安全位置停下 |
| 战术翻滚 | 地面非疾跑按 C，按方向键相对镜头八向滚，无方向沿视线。瞄准前方时能侧向离开射线 | 默认 15 精力、8 tick 保护。撞墙停止位移，不重置冷却。保留文补弹、椛免费近战和天子替代动作 |
| 滑铲 | 地面疾跑按 C，按实际前进方向滑行并减速，视角自由。用真实低姿态通过一格高空隙 | 默认 10 精力、6 tick 保护。和翻滚共享基础 20 tick 冷却。离地不补速度，停止后头顶不够高则保持低姿爬出，不强行站立、不续免伤 |

**静音验收要把三件事分开。** 原版 26.2 的自动跳跃会调用 `input.makeJump()`。行走音效和 `GameEvent.STEP` 可分别触发。模组敌人另有 `NoiseBus`。当前没有找到普通跳跃落地稳定发出 `NoiseKind.MOVE` 的路径。先用隔墙敌人比较走台阶、普通跳上一格和静音上翻。建议普通跳落地只记一次移动噪音，上翻不播放动作脚步或落地声，不向模组敌人发该次移动噪音。幽匿感测体是否响应单独记录，暂不全局屏蔽振动。保留压力板触发、其他玩家声音和同期枪声。

**首轮实机场景**　半砖、楼梯、一格台、围栏、顶板、连续障碍各走一次。侧滚贴墙，滑过一格高两格长的通道，再测冰面、下坡、断崖、暂停与恢复。每个动作核对位移、碰撞箱、眼高、枪口、扣费次数和恢复操作的时刻。骑乘、倒地和非战斗均不能起手。

## 每批验收与收尾

- [ ] 先跑本批单测，再跑构建和实际行为的 GameTest。每批独立提交，保留失败日志和修复后结果。按 #266 将说明和验证并入对应改动，避免单独为每个小步骤开 PR。候选提交跑现有 CI，不修改依赖锁定或跳过测试。

```powershell
$env:JAVA_HOME = 'C:\Users\114514\.jdks\jdk-25.0.5.1+2'
.\gradlew.bat --offline test --tests '*ProfileCodecTest' --tests '*CampSavedDataTest'
.\gradlew.bat --offline build
.\gradlew.bat --offline runGameTest
python -m unittest discover -s tools/gameplay/tests
.\gradlew.bat --offline runClient
```

- [ ] **首局验收**　在隔离客户端新建生存世界，关闭作弊，不开试验参数。看手册，K 学技能加属性，试切椛再切文。找营地、激活、首购、绑定、领枪、携带、射击。进食治疗并核对 HUD，拾取回收品，补弹，归库，搜索后换科研点，退出重进。记录枪数、每种弹量、安装件和三种余额。另以固定场景验证第二营地付费、拒绝旧报价和死亡不重发。不要用后台命令替代首局路径。
- [ ] **交付边界**　单机先验。双端并发、专服重启、配置与网络延迟安排后续专项，保留既有自动化。每批更新 `README.md`、`docs/工作站使用说明.md`、`docs/验收清单-v0.1.md` 对应入口，写清实际验证与未实测项。

## 仍未完成的非美术工作

| 顺序 | 剩余内容 | 进入下一步的依据 |
| --- | --- | --- |
| 紧随首局 | 核对技能与天赋的脚本效果、余下装备通道、伤害和数值。补全战斗输入中预留的瞄具、灯光、射击模式、给予、地图、侧身和观察 | 按实际操作与变化量验收。没有行为的键不要显示为可用 |
| 营地经营 | 核对 #19 九类设施与旧六站的对应关系、升级、金属队列、市场轮换、跨日委托、维修、重铸与重置。处理旧台最高 4 级与提案 3 级差异 | 旧报价、跨日、拆除、卸载重启无丢单。未实装服务不售卖 |
| 探索和失败后恢复 | 个人登记、主动撤离、濒死救援或撤回与损失、污染区和更多探索目标、单机队友 | 先验独自倒地可恢复，再校正死亡惩罚。跨角色共享等级等草案差异暂沿用现行规则 |
| 后期骑乘战斗 | 本阶段不开放。以后支持时将 `getJumpRidingScale()` 的蓄力比例绘为精力条上的蓝色覆盖层，沿用原版跳跃冷却 | 覆盖层按精力条全宽映射，与当前精力独立，释放或下坐骑后清除。当前版本非战斗骑乘仍用原版蓄力条 |
| 后续专项 | 服务器配置 WIP、多人回归、第三方兼容评估、长期平衡、发布验收 | 保持单机逻辑和服务端校验一致。无 Boss 竞技场维持现状，不开 Boss 框架、旧档迁移或 HURT 噪音任务 |
