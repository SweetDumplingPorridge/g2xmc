# 人工实机验收反馈：B7 HUD（2026-12-07）

> **验收方式**：owner 人工目视
> **对象**：`auto/20261207-1836-b7-combat-bar-hud` @ `00e1316`（= PR #20 当前 head）
> **环境**：干净 worktree `.wt/visual-00e1316`，`./gradlew runVerifyClient`，世界 `verify`
> **记录方**：审查组。**本报告只记录问题与证据，未修改任何代码。**

## 结论摘要

| 项 | 结果 |
| --- | --- |
| HUD：进战斗出现 / 数值跟随变化 / 退出立即消失 | ✅ **通过**（PR #20 一直挂着的「客户端目视未做」到此补齐） |
| B. 战斗态仍能拆方块（床），放回后方块消失 | ❌ 缺陷（既有 `CombatInteractionLock`） |
| C. 进战斗时自然回血与血量回写打架，心形抖动 | ❌ 缺陷（既有 `CombatSession`） |
| D. 战斗态未接管原版物品栏 / 交互 | ⚠️ 需求缺口（PLAN 未要求，属新口径，需 owner 裁定） |
| E. 护盾未测 | ⚠️ 测试环境限制（`verify` 世界禁用指令） |

B、C 均**不在 PR #20 的 HUD diff 内**（`CombatInteractionLock`、`CombatSession` 是既有代码），
因此不改变 PR #20 的 `REVIEW: APPROVE`；但它们是玩家可见缺陷，需单独立项。

---

## A. 已通过：HUD 三条验收

- 按 `Y` 进战斗 → 屏幕左侧、技能列表上方出现四条（耐力 / 护盾 / 护甲 / 忍痛），带「当前 / 上限」。
- 耐力随翻滚/近战消耗并回复；受伤时护盾 → 护甲 → 忍痛依次变化。
- 再按 `Y` 退出 → 四条立即消失，无残留旧值。
- 首帧之前不画空条（「不知道」与「空了」区分）目视成立。

结论：HUD 切片可视为**已人工目视通过**。

---

## B. 缺陷：战斗态仍可拆方块（床），放回后整块消失

### 复现

1. `Y` 进入战斗模式（生存）。
2. 左键拆一张床 → **可以拆掉**。
3. 手持床右键放回 → 床的两个方块**整体消失**（ghost 被服务端回滚）。

### 日志证据

`run/client/logs/latest.log` 中 **26 条**：

```
[21:03:02] [Server thread/WARN] (Minecraft) Mismatch in destroy block pos: BlockPos{x=0, y=0, z=0} BlockPos{x=-1, y=64, z=-157}
...
[21:05:39] [Server thread/WARN] (Minecraft) Mismatch in destroy block pos: BlockPos{x=126, y=63, z=-37} BlockPos{x=167, y=63, z=-46}
```

`BlockPos{0,0,0}` 是服务端的 `destroyPos` 默认值 —— 说明服务端**从未接收/接受**这次 START_DESTROY_BLOCK，
随后收到客户端的 `ABORT_DESTROY_BLOCK` 就报了 mismatch（vanilla `ServerPlayerGameMode.java:241-244`）。

### 根因

1. **左键策略与注释相反。**
   `CombatInteractionPolicy.isDevice`（`CombatInteractionPolicy.java:39-46`）把 `BedBlock` 视为 device；
   `CombatInteractionLock` 的左键分支（`CombatInteractionLock.java:61`）只在 `!blocksInteraction(state)` 时放行，
   而 `blocksInteraction = !isDevice` → **device 被放行**。
   同一文件的注释（`:46-48`）却写「Devices such as doors are still not attackable in combat mode」。
   **代码与注释相反**，床因此可拆。

2. **交互锁只拦服务端，客户端仍在预测。**
   两个回调都在 `level.isClientSide()` 时直接 `PASS`（`CombatInteractionLock.java:28`、`:50`）。
   Fabric 在**客户端**也会触发这两个回调（`.dev-sources/.../client/MultiPlayerGameModeMixin.java:80`、`:105`），
   所以客户端照原版流程预测拆/放，服务端拒绝 → ghost 方块、destroy 位置不匹配。

### 要改成什么

1. **左键：战斗态一律拒绝**（`GameType.CREATIVE/SPECTATOR` 仍放行），device 也不例外 —— 与注释一致，
   也符合 PLAN「block interaction locked in combat mode except devices」中「device 可 *使用*、不表示可拆」。
2. **客户端侧同步拒绝**：`level.isClientSide()` 时用 `ClientCombat.isActive()`（该标志由
   `CombatSyncPayload` 同步，见 `G2xmcClient.java:91`）判断，按同一规则返回 `InteractionResult.FAIL`。
   Fabric 的客户端 mixin 在 `FAIL` 时 `info.setReturnValue(false)` 且不会 `startPrediction`
   → 不预测、不发包，ghost 与 mismatch 一并消失。
3. **回归**：补一条 GameTest，断言战斗态下 `AttackBlockCallback` 对床、箱子等均返回 `FAIL`；
   客户端预测无法无头测试，需人工复验「拆不动、放不下、无 ghost」。
4. **顺带确认**：床的物品是否在 ghost 回滚中被消耗（本次未测，需复验）。

---

## C. 缺陷：进战斗时自然回血与血量回写打架，心形抖动

### 复现

在自然回血进行中按 `Y` 进战斗 → 心形**反复跳动**（看起来一直在回血）但血量不涨。

### 根因

`CombatSession.enforce`（`CombatSession.java:98-114`）每 tick：

- 把 `foodLevel` / `saturation` **写回进入战斗时的快照**；
- 若 `health > lastHealth`，把 `health` **写回去**。

调用点在 `ServerTickEvents.END_SERVER_TICK`（`G2xmc.java:136`、`:158`），即在玩家 tick（vanilla 回血）之后。

而 26.2 的自然回血条件（`.dev-sources/minecraft/common/net/minecraft/world/food/FoodData.java:44-57`）：

```java
if (naturalRegen && saturationLevel > 0.0F && player.isHurt() && foodLevel >= 20) {
    // 每 10 tick: heal(saturationSpent / 6)
} else if (naturalRegen && foodLevel >= 18 && player.isHurt()) {
    // 每 80 tick: heal(1)
}
```

**写回饥饿/饱和度并不会关闭回血条件**：`foodLevel` 仍 ≥ 18、`saturation` 仍 > 0，回血每 10 / 80 tick
照常触发；随后 `enforce` 又把 `health` 拉回。结果服务端每 10（或 80）tick 产生一次 `+1 / -1`，
客户端心形就抖一次 —— 与「刚好在自然回血的时间进战斗」完全吻合。

注意：设计文档里只写了「冻结饥饿」，**「战斗态完全禁回血」是代码自己加的**（`CombatSession.java:94-97` 的注释也承认了）。

### 要改成什么（需 owner 先定口径）

1. **推荐**：保留「冻结饥饿」，**删掉 health 回写**（即允许自然回血）。PLAN 只要求 freeze hunger；
   这样抖动立即消失，也不改变任何玩法承诺。
2. 若确实要「战斗态不回血」：不要靠回写。应在回血发生**之前**让它不满足条件
   （`NATURAL_HEALTH_REGENERATION` 逐玩家屏蔽，或把 `saturation` 压到 0 且 `food` 低于 18 ——
   后者会改变饥饿语义，需谨慎）。若用 Mixin 需按 AGENTS §4 说明为何 Fabric API 不够。
3. 若坚持回写 health：必须在客户端同时抑制健康同步，成本高且容易再引入 desync，不推荐。

---

## D. 需求缺口：战斗态未接管原版物品栏与交互

### 现象

战斗中快捷栏照常、可手持任意物品、可拆/放方块（仅部分右键被拒）。owner 的预期是：

> 战斗状态完全覆盖掉原版 MC 的物品栏和交互，只能用枪；收起枪的时候能与原版部分方块交互。

### 现状对照

- `docs/PLAN.md:133` 只写了两条：
  `3 weapon slots independent of the hotbar` 与
  `block interaction locked in combat mode except "devices"`。
- **没有**要求隐藏/禁用快捷栏，也没有要求「只能用枪」。

因此这是**新口径**，不是本 PR 的回归。建议：

1. 先写进 `docs/PLAN.md` / `DECISIONS.md`（例如 D67）：战斗态是否隐藏 hotbar、是否禁止切换物品、
   是否禁止攻击实体/方块、枪如何装备、收枪后的交互白名单是否等于现有 device 列表。
2. 再单独立项实现（B7 的「专属背包/菜单」或新切片），不要塞进 PR #20。

---

## E. 测试环境限制（影响本轮覆盖）

- `verify` 世界的 `level.dat` 读出：`GameType = 0`（生存）、`hardcore = 1`、`allowCommands = 0`
  → **所有 `/` 指令不可用**，因此护盾/受伤路径没测到，owner 也无法用指令表。
- `runVerifyClient` 不带 `-Dg2xmc.debugCommands=true`（只有 `client` / `server` / `gameTest` 带），
  `/g2 state`、`/g2 spawn`、`/g2 marker` 等 debug 分支也不可用。
- 建议下轮验收准备：**非 hardcore、开启作弊**的测试世界；需要内部状态时用
  `runClient`（自带 debug flag）+ `--quickPlaySingleplayer <world>`。

### 操作表（本轮实测可用）

**键位**（客户端日志原文）：
`Y 战斗开关，F 开火，G 换弹，Z 瞄准，C 切枪，H 近战，Alt 翻滚`

**指令**（需作弊 / OP）：

| 指令 | 用途 |
| --- | --- |
| `/g2 combat on` / `off` | 进 / 出战斗 |
| `/g2 kit`（OP） | 发测试装备 |
| `/g2 fill` | 把背包里的枪装进武器槽 |
| `/g2 fire <0-3>` / `/g2 reload <0-3>` | 开火 / 换弹 |
| `/g2 roll` / `/g2 melee` / `/g2 aim` | 翻滚 / 近战 / 瞄准 |
| `/g2 select <0-3>` / `/g2 cycle` | 选槽 / 循环切枪 |
| `/damage @s <n>`（原版） | 验证 护盾 → 护甲 → 忍痛 的变化顺序 |

---

## F. 对 PR #20 的影响

- HUD 切片**通过人工目视**，`REVIEW: APPROVE` 结论不变。
- B、C 是既有代码的玩家可见缺陷，建议单独开 issue / 切片处理；
- D 是需求变更，需 owner 裁定后进 PLAN / DECISIONS。

（本报告为只读记录，未修改任何源码。）
