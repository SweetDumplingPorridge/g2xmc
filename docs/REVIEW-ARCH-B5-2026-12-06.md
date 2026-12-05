# G2XMC B5 架构审查

基线：[`5081cc1`](https://github.com/SweetDumplingPorridge/g2xmc/commit/5081cc10ac871741761cb61b81111d3ee0e36bcc)。范围：战斗会话、伤害输入、角色/存档、客户端投影。只提交审查文档，不改玩法、代码、存档或版本。以下是独立审阅并交叉核对的静态证据；未重新运行 Gradle 或连接客户端。文中建议的回归测试尚未实现。

## 总结

问题不在于包名不够多，而在于同一个事实由多处各自维护：战斗是否有效、当前角色允许哪件武器、角色还剩多少可用点数。入口各自写若干字段、恢复若干状态、发若干包，其中一个入口漏掉一步就会得到一个代码上可表示、玩法上不该存在的组合。下一步不要全仓换架构。先统一三处：**会话生命周期、持久化状态变更、变更后的客户端快照**。伤害纯函数、Fabric 客户端/服务端源码分离、声明式玩法表都值得保留。

## P1：当前版本中能推导出玩家可见问题

### 1. 会话退出没有单一所有者，旧状态可留到会话外

[退出战斗只清一组状态](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/combat/WeaponSlots.java#L87-L98)，[断线/重生清另一组](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/event/G2Events.java#L51-L77)，[关服第三次列举](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/ServerState.java#L41-L57)。这不是三套刻意区分的玩法规则：名单不一致，且清表和清玩家实体上的效果不是同一回事。

- 满忍痛后的减速是实体上的临时属性修饰。[移速修饰由 CombatResources 写入和移除](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/combat/CombatResources.java#L305-L326)，但[日常 tick 只推进战斗玩家](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/G2xmc.java#L113-L134)。满忍痛退出后，当前实体仍可能保留减速，直到之后有路径负责移除。仅清 UUID 的池子不等于移除实体修饰。
- 断线和重生不清开镜、切枪、后坐和快速近战记录。[重新入战仅在没有活动槽时重新装备](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/combat/WeaponSlots.java#L40-L55)；[同步包也独立读活动槽和开镜](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/net/CombatSyncPayload.java#L80-L87)。于是新连接可构造出“非战斗但仍开镜”的服务器快照，随后进入战斗还能拾起旧会话中的状态。

还有一个同源缺口：[`CombatState.set` 返回新值](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/combat/CombatState.java#L26-L41)，而 [`setCombat` 用返回值和新值比较、仍会无条件回填池子](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/combat/WeaponSlots.java#L65-L85)。已在战斗态重复执行同一个开启请求，不应清空忍痛或补满护盾/护甲。

**先修这一项。** 先建统一的会话退出入口（带退出原因和玩家对象），清临时记录、移除该会话施加的实体效果，再发布一次快照；手动退出、断线和重生从同一入口进入。保留各原因真正不同的语义，例如手动退出倒地的结算、有意跨重连保留的技能冷却、关服清理。最小回归：退出硬直后移速恢复；断线/重生后没有旧开镜和切枪；重连时技能冷却按原有规则保留；重复入战是空操作。先统一入口，不必在第一条 PR 里搬完所有静态表。

### 2. 伤害在适配层丢失类别，公式正确也算不对

[Hitscan 将一发拆为穿甲和普通两部分](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/combat/Hitscan.java#L106-L119)。穿甲部分有专用类型；普通部分由 vanilla `playerAttack` 传入。[DamageKind 用类型/标签分类，其他默认近战](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/combat/DamageKind.java#L69-L79)；Java 26.2 原版 `is_projectile` / `is_explosion` 不含 `player_attack`。对战斗态目标，[伤害管线按类别读取护盾、护甲和血肉的效率](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/combat/DamagePipeline.java#L166-L185)；[配表确实给近战与远程不同的效率](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/resources/data/g2xmc/gameplay/armor.json#L5-L20)。因此普通枪击走近战系数，混合弹的两段甚至走不同类别。不是护甲数值需要重调，是输入语义在边界丢了。

**修法：** 保留传入的“远程/近战/法术”，并让“是否绕过护甲”保持独立。不要把传入枪伤直接标成已结算的 `g2_ballistic`，现有防递归逻辑会跳过它。最小回归同时断言普通枪击、混合弹两段、真正近战的类别与护盾消耗。保留纯 `DamagePipeline.apply` 测试并增加实际入口的测试；[现有致死 GameTest 直接调事件，无法证明重施伤害落地](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/gametest/SliceGameTest.java#L1148-L1181)。实际连接的伤害链仍需单独验收。

### 3. 角色的准入规则只在装备时发生，没覆盖角色切换

[武器栏是账户共享](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/player/PlayerProfile.java#L29-L39)，[副武器白名单却随当前角色](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/combat/WeaponSlots.java#L135-L155)。[切角色只修改角色与技能状态、重算并发包](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/character/CharacterSwitch.java#L71-L89)，不重新验证武器栏；[实际使用不再检查该角色的副武器白名单](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/combat/WeaponSlots.java#L207-L238)。当前已有不相交的副武器：[aya 为 camera，ten 为 revolve](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/resources/data/g2xmc/gameplay/characters.json#L12-L60)。所以合法的旧角色装备切换后可变成不兼容状态，现有[准入测试只覆盖装入动作](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/gametest/SliceGameTest.java#L1490-L1523)。

**修法：** 先保持账户共享的既有设计。若要最保守修复，切换前检查并提示玩家先卸下冲突装备；如果希望自动收回到背包，要先定满背包时的策略，不丢掉物品、组件或弹匣。用同一规则做装入、切换、读档归一化的判定，届时再决定是否改成每角色独立武器栏。回归测试包含不同角色、满背包和弹匣保存；拒绝切换也不能提前退款或改属性。

### 4. 危险区是维度状态，却由全局列表持有

[`G2xmc` 每个服务端 tick 遍历各维度](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/G2xmc.java#L99-L105)，但 [`DangerZones` 全局只有一份 `ACTIVE`，区域没有维度字段](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/combat/DangerZones.java#L38-L90)。[每个维度都会推进同一组区域；到时在当前传入的维度结算](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/combat/DangerZones.java#L93-L132)。因此倒计时可能按维度数加速，到点可能作用于另一维度同坐标；[`DangerZonePayload` 又只向传入维度的玩家广播](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/net/DangerZonePayload.java#L51-L65)，原维度玩家可能收不到移除。

**修法：** 和玩家会话类似，先确定归属：计时、结算、广播都从创建它的 `ServerLevel` 取同一份区域集合。独立小 PR 即可。两维度同坐标，验证仅原维度在第 30 个 tick 结算一次，另一维度不显示也不受影响；检查进入/离开维度时的清除快照。

## P2：投影、迁移和后续扩展

### 5. 点数只有一份，客户端刷新却分散在多个入口

[升级增加技能点](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/progression/LevelCurve.java#L30-L39)，[击杀升级的入口只提示并重算属性](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/event/G2Events.java#L99-L115)。[技能解锁从同一池扣点](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/skill/SkillProgression.java#L38-L47)，但[命令只发已解锁技能的 ProfileSync](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/command/G2Commands.java#L124-L132)；[用于天赋界面的点数走 TalentSync](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/net/TalentSyncPayload.java#L53-L68)。[打开界面只读客户端缓存](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/client/java/dev/g2xmc/client/screen/TalentScreen.java#L285-L292)。后果分别是升级后可显示旧的较少点数、解锁技能后可显示旧的较多点数。另一个同类问题是[节点颜色只检查层级、等级和点数](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/client/java/dev/g2xmc/client/screen/TalentScreen.java#L165-L179)，而[服务端还检查具体前置节点](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/talent/TalentProgression.java#L85-L111)。

另外，[D43](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/DECISIONS.md#L393-L401) 定义单分类投入 51 点免费自动获得第 11 层；[纯规则将其识别为自动节点](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/talent/TalentRules.java#L40-L67)，但 [实际提交](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/talent/TalentProgression.java#L85-L112) 只写入被点击的节点，从未在跨过门槛时自动授予，还会对已达门槛后的点击按普通购买扣点。补一个跨过 51 不额外扣点、保存再加载不双计、效果与快照一致的回归。

**修法：** 先不重写网络协议。让升级、解锁、点天赋、切角色在成功提交后走统一的角色状态发布入口，原有两种包可继续发送；把资格及原因提成共享纯函数，服务端仍做最终裁决。验证这些操作完成后无需重登，UI 点数与服务端一致；前置不足的节点不会被标成“可购买”。B7 增加 HUD 前，应用同样的原则：UI 读取服务端快照，不让每个事件自己拼出状态。

### 6. B6 改经济和存档之前，需要明确写回策略

[PlayerProfile Codec 仅定义当前字段且读入后强制写回当前版本](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/player/PlayerProfile.java#L17-L68)。目前 v1 缺少 loadout 的增量读取有默认值，不能据此宣称 v1 升级坏了。但未来更高版本字段经旧版载入再保存，有静默丢失风险。另外，[ensureDefaults 用存档是否含 active 判断合法](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/player/PlayerProfile.java#L71-L79)，而[角色定义按现行注册表查且未知时抛错](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/character/Characters.java#L50-L64)。后续下架角色时有出现“存档有这个人、游戏已不认识”的组合。

B6 之前先划清长期档案、账户经济、会话临时状态。补 v1/v2 的往返样例，保证新旧物品/货币迁移幂等、满背包也不丢账；对未知未来版本拒绝破坏性写回或原样保留，不伪装成 v2；保留退役角色历史但选择有效活动角色。另一个随以后改价才出现的风险：[现行解锁固定扣 1 点](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/skill/SkillProgression.java#L39-L65)，[退款按当前定义的价格](https://github.com/SweetDumplingPorridge/g2xmc/blob/5081cc10ac871741761cb61b81111d3ee0e36bcc/src/main/java/dev/g2xmc/character/CharacterSwitch.java#L38-L49)。当前技能表价格都是 1，这不是已确认的现存点数结算故障；改价前锁定已支付金额的迁移口径。

## 建议的 PR 顺序

1. **先做会话关闭与属性清理**：不改存档格式、玩法参数或网络协议；先补生命周期回归。
2. **单独修枪伤输入语义和危险区归属**（两个小 PR）：对照 26.2 与现有测试；不要改 D48 尚待裁定的覆盖率、忍痛、爆炸归类。
3. **角色切换与共享武器栏兼容**：先定不兼容装备处置，直到可确保物品与弹匣守恒。
4. **B6 前定存档边界、B7 前统一快照**：可并行设计，但各自做独立小改动。不要靠“多加几处 send/clear”把新功能接进已经分散的状态所有权。
