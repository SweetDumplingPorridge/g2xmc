# M0 · 状态归属与唯一写入方

- **状态**：设计文档，**未定稿**。本文件不含实现，也不代表 M2 已开工。
- **对照基线**：`main` @ `2b33623`（2026-12-08）。基线实测：`build --rerun-tasks`
  **203 单测 / 25 个测试类 / 0 失败**，`runGameTest` **125 项全过**（124 个 `@GameTest`
  + `minecraft:always_pass` 哨兵）。
- **为什么要有这一份**：M2（营地生成、登记、授权、工位绑定）要在现有代码上新增
  「世界级营地」这一层身份。加之前必须先把**现有状态的归属**写死，否则新层会和
  「玩家档案」「会话静态表」「方块实体 NBT」三条既有写入路径互相踩。

---

## 1. 现状：三个状态域（全部为代码实测）

| 域 | 载体 | 生命周期 | 谁持有 |
| --- | --- | --- | --- |
| **持久化 · 玩家** | `PlayerProfile`，挂在 Fabric `AttachmentType` 上 | 跨重登、跨死亡（`copyOnDeath`） | `Profiles.PROFILE`（`player/Profiles.java:10-15`） |
| **会话 · 玩家** | **18 个** `static Map<UUID, …>` 字段，分布在 **15 个类** | 一次战斗会话 / 一次登录 | 各 `combat/*` / `net` / `player` / `skill` 类自己 |
| **世界** | 两张按维度索引的静态表 + 方块实体 NBT | 一次服务器运行 / 区块 | `world/MarkerRegistry`、`combat/DangerZones`、`block/*BlockEntity` |

### 1a. 持久化域：`PlayerProfile` 是唯一权威来源

`player/PlayerProfile.java`（`SCHEMA = 3`，`:37`）持有**跨会话的一切**：

| 字段 | 行 | 说明 |
| --- | --- | --- |
| `schemaVersion` | `:48` | 存档版本，`fromCodec` 用 `Math.max(schema, SCHEMA)` 归一（`:86`） |
| `active` | `:49` | 当前角色 id |
| `characters` | `:50` | 每角色一份 `CharacterState`（等级/经验/技能点/属性点/技能/天赋/`paid` 台账） |
| `loadout` | `:52` | 4 槽 `WeaponLoadout`（枪械挂在**档案**里，不在物品栏） |
| `ascension` | `:54` | 扬升记录 |
| `credits` / `tech` / `scrap` | `:56` / `:58` / `:60` | **三种货币，各一个 `long`，就在档案上** |

**钱在哪里**——这是 M2 必须知道的一条：货币**不在** `Economy` 类里。`Economy`
（`player/Economy.java`）是无状态门面：`get`（`:56`）、`add`（`:69`）、`spend`（`:87`）
直接读写 `PlayerProfile` 的三个 `long` 字段。`legacyIndex`（`:39`）只是旧物品迁移用的一次性映射。

持久化机制：`AttachmentRegistry.persistent(PlayerProfile.CODEC)` + `SchemaCompat.preservingUnknown`
（`PlayerProfile.CODEC`，`:77`）。**没有 `SavedData`、没有自定义 NBT 写入、没有
`ServerPlayer` 的 profile mixin。**

### 1b. 会话域：18 个静态字段 / 15 个类

全部是 `static Map<UUID, …>`，**两个出口**：
`CombatLifecycle.exit`（退出战斗/断线）与 `ServerState.reset`（关服）。

**三个数字口径不同，别混用**（三个都自己数过，不是估的）：

| 口径 | 数字 | 含义 |
| --- | --- | --- |
| `static Map<UUID, …>` **字段** | **18** | 一张表一个。有多个的：`CombatSession`（`SESSIONS` + `LEFT_AT`）、`CombatResources`（`POOLS` + `CARRIED`）、`G2Armor`（`CAPACITY` + `REFILL_LOCKED`） |
| **类** | **15** | 上表字段分布在 15 个文件里 |
| `ServerState.reset` 清理的**调用** | **17** | 含两个**不是**按玩家索引的表（见下） |

15 个类与各自的字段名（完整清单，核对时用这个）：

| 类 | 字段 |
| --- | --- |
| `combat/AimState` | `AIM` |
| `combat/BossBars` | `BARS` |
| `combat/CombatResources` | `POOLS`、`CARRIED` |
| `combat/CombatRoll` | `READY_AT` |
| `combat/CombatSession` | `SESSIONS`、`LEFT_AT` |
| `combat/CombatState` | `ACTIVE` |
| `combat/Downed` | `DOWNED` |
| `combat/FireRateGate` | `READY_AT` |
| `combat/G2Armor` | `CAPACITY`、`REFILL_LOCKED` |
| `combat/QuickMelee` | `READY_AT` |
| `combat/Recoil` | `PENDING` |
| `combat/WeaponSwap` | `ACTIVE` |
| `net/RequestBudget` | `BUCKETS` |
| `player/StatRecompute` | `APPLIED` |
| `skill/SkillExecutor` | `COOLDOWNS` |

`ServerState.reset`（`ServerState.java:41-66`）清 17 项：`MarkerRegistry`、`BossBars`、
`SkillExecutor` 冷却、`CombatState`、`FireRateGate`、`CombatRoll`、`WeaponSwap`、`AimState`、
`Recoil`、`QuickMelee`、`DangerZones`、`StatRecompute`、`CombatSession`、`CombatResources`、
`G2Armor`、`Downed`、`RequestBudget`。

18 与 17 对不上的原因**不是漏清**：这 17 项里 `MarkerRegistry`
（`Map<ResourceKey<Level>, Set<BlockPos>>`）和 `DangerZones`（`Map<ResourceKey<Level>, List<Zone>>`）
是按**维度**索引的，不在这 18 个 `Map<UUID,…>` 里；而 `CombatResources` 的两张 `UUID` 表
只由一次 `clearAll()` 清掉。所以「18 个字段」「17 次清理调用」统计的是不同东西，
**不能互相校验**。要核对完整性时，请对着上面那张 15 个类的清单逐个数，不要拿一个总数去减。

**它刻意不清的**（写在这里，避免下一个人有疑问）：

1. `PlayerProfile` 及其 `loadout` —— 持久数据，归 attachment。
   **边界**：`Profiles.get`（`player/Profiles.java:24-28`）走
   `getAttachedOrCreate`，所以**在 attachment 尚未挂上时它会返回一个新建的实例**。
   M2 的结算服务若要「先读余额、再扣款」，必须接受同一个玩家在同一 tick 内拿到的是同一个对象，
   但**不能假设**它已经是存档里的那一份；正确做法是只经 `Profiles.get` 取一次、在这一份上改，
   不要在两步之间重新取。
2. `ItemStack` 上的 `G2Components.MAGAZINE` / `RESERVE` —— 跟着物品走。
3. 方块实体 NBT（`MarkerBlockEntity`、`NecromorphSpawnerBlockEntity`）。
4. 已施加到实体上的属性修饰符 —— 由 `CombatLifecycle.exit` 按会话移除。
5. **断开连接时不清冷却**：`G2Events` 的断线处理只退战斗、清 `StatRecompute` 与
   `RequestBudget`，`SkillExecutor` 的冷却表不动，所以重登后冷却仍然有效。
   `ServerState.reset` 里的 `SkillExecutor.clearCooldowns()` 是**关服**路径，两件事不冲突：
   断线保留是按设计（否则断线重连可刷冷却），关服全清是进程退出。
6. 不可变查找表（`GameplayData`、`Characters.ALL`、`TalentProgression`、`Economy.legacyIndex`）。

**一处已修（PR #30 审查）**：`noise/NoiseBus` 的 `lastPosition` / `lastRadius`
原本是两个裸静态字段、**没有任何清理路径**，违反 D34「新增静态表必须在断线与关服两条路径都可清理」。
现在补了 `clear()`（`noise/NoiseBus.java`）并在 `ServerState.reset` 调用，与其它表一起记日志。

两条边界，按审查意见写清：

- **只在关服清，不在断线清**。这是**一条**服务器级记录，不是按玩家分的状态；
  任何一个玩家断线就清全服调试记录是错的。D34 对这种表要求的也只是关服清理。
- **空记录不算「丢弃了 1 条」**：`clear()` 返回值只在真有记录时是 1，否则 0，日志不会虚报。

测试守住的是**接线**，不只是 `clear()` 本身：

| 测试 | 守住什么 |
| --- | --- |
| `theServerResetDropsTheNoiseRecord` | 调的是 `ServerState.reset`，不是 `clear()`；删掉 reset 里的调用 → `ServerState.reset must drop the noise record, radius was 11.2` |
| `clearingAnEmptyNoiseRecordReportsNothing` | 空记录返回 0，否则日志虚报 |

唯一读者仍是 `/g2 noise` 调试命令（`command/G2Commands.java:268`），所以从来不是玩家可见缺陷。

### 1c. 世界域：只有「维度」，没有「世界 / 营地」

- `MarkerRegistry.ACTIVE` 是 `Map<ResourceKey<Level>, Set<BlockPos>>`（`MarkerRegistry.java:19`）
  —— 键是**维度**，值只是坐标集合；没有 id、没有归属、没有名字。
- `DangerZones.ACTIVE` 同理（`DangerZones.java:85`）。
- `MarkerBlockEntity` / `NecromorphSpawnerBlockEntity` 把少量状态写进 NBT，
  但**只有冷却与开关**，没有所有者或营地 id。

**结论（明确的「不存在」）**：`camp`、`campId`、`worldId`、营地边界、设施、授权——
在当前 `src/main/java` 里**一个都没有**。M2 需要把它们**从零建立**，
现有代码里没有任何东西可以「接入」代替新建。

---

## 2. 唯一写入方（当前实际执行点）

不是结构性保证，**是约定 + 少量收口点**。写在这里是为了 M2 接入时有明确的模仿对象。

| 领域 | 唯一入口 | 证据 |
| --- | --- | --- |
| 玩家档案读写 | `Profiles.get / set` | `player/Profiles.java:24-32` |
| 三维属性重算与下发 | `Progression.publish` | `player/Progression.java:51-77` |
| 货币增减 | `Economy.add / spend` | `player/Economy.java:69`、`:87` |
| 战斗会话进出 | `CombatLifecycle.enter / exit` | `combat/CombatLifecycle.java` |
| 武器槽与激活槽 | `WeaponSlots.*`（`WeaponSwap` 只写 ACTIVE 表，由 `WeaponSlots.select` 统一发同步） | `combat/WeaponSlots.java:321`、`combat/WeaponSwap.java:155` |
| 动作准入 | `ActionGate`（按动词，不按玩家） | `combat/ActionGate.java:61-110` |

**薄弱点（如实记录）**：那 18 个会话静态字段（15 个类）都是包内可见的静态 map + 公开的
`put` 式修改器。「一个领域只拥有自己的字段」靠人守，编译器不帮忙。M2 若再加一张世界级存储，
应至少做到：私有 map、只暴露语义方法、并有 `clearAll()`。

---

## 3. M2 的所有权问题

### 3a. 已定规则（**不是待定**，来源见每条）

M2 规范在 PR #19（`dot/sanctuary-design-v02` @ `e3fccda`，**尚未合并**）的
`docs/ARCHITECTURE-MIGRATION-v0.2.md` §2「M2」条与 `docs/GAMEPLAY-DESIGN-v0.2.md` §2。
这两份文件**不在 `main` 上**，引用它们时必须连分支和 commit 一起写，不能当成已落地。

| # | 问题 | **已定**口径 | 出处 |
| --- | --- | --- | --- |
| 1 | 拆除是否恢复首免 | **不恢复**。拆工作站只解绑；拆通讯台只停用营地；两者都不恢复世界首免，也不补发此前没送的工作站。区块卸载不算拆除 | 玩法稿 §2「解绑、停用与拆除」 |
| 2 | 谁付钱 | **任何玩家**都可以在已激活的通讯台上用**自己的申购点**购买该台的设施绑定权。绑定权是**公用**的，不按使用者重复扣费 | 玩法稿 §2「先买绑定权」 |
| 3 | 什么时候送工作站 | **只有免费首购**才检查半径内是否已有对应初级工作站；有则记「不送」且不留补发资格，无则在通讯台旁掉 1 个。**付费购买始终不赠送** | 玩法稿 §2「首购赠送仅判定一次」 |
| 4 | 首免台账的作用域 | **同一世界、每类设施仅第一次购买免费**，不按玩家、营地或维度另算 → 台账必须**跨维度共用** | 玩法稿 §2「先买绑定权」 |

这四条以前被我写成「未定 / 需裁定」，是错的：设计稿已经写死了，M0 只负责把它们**接到状态归属上**。

### 3b. 真正待定的部分

- **退款 / 易主规则**：设计稿没写。授权属营地、余额属玩家，所以「谁付钱」与「谁拥有」天然分离；
  营地停用后已购绑定权是否可转移，目前没有规则。
- **结算协议的具体存储格式**：见 3c，只定必须满足的性质，不定文件布局。
- **`worldId` 的取值**：见 3d。

### 3c. P1：同一服务端调用**不等于**同一次存档提交

这是本文件上一版最严重的错误：它写成了「先 `Profiles.get` → `Economy.spend` → 再写营地 `SavedData`」
的顺序，读起来像一条可接线的方案。**它不是。**

原因：两份状态**独立落盘**——玩家档案是 Fabric attachment（跟着玩家存档写），
营地台账是 `SavedData`（跟着世界存档写）。即使这两步在同一个 tick、同一个方法里执行，
**中断点可以落在任意中间位置**：崩在扣款之后、写台账之前，就变成「扣了钱但没有授权」；
反过来则「有授权但没扣钱」。`FacilityAuthorization` 的 `Plan` 自己也写明「不是回执、不是持久事务」。

所以 M2 必须按 #19 的 M2 规范做**可恢复的结算协议**，最低要求（这些是性质，不是实现）：

1. **先写意图，后改两侧状态**。结算开始前，把
   `(结算 id, worldId, campId, facility, 付款人, 应付费用, 是否赠送)` 持久化到**单一**权威存储里，
   再依次改玩家余额与世界台账，最后把该记录标记为「已完成」。
2. **两侧都要能去重**。玩家档案需要记住「这个结算 id 已经扣过」，世界台账需要记住
   「这个结算 id 已经授权过」。只在一侧记，重启后另一侧无法判断该补还是该退。
3. **重放必须幂等**。加载时遇到未完成的记录，按「哪一侧已生效」补齐另一侧；
   两侧都已生效就只改标记。**任何情况下都不能二次扣款。**
4. **赠品掉落有独立的去重标记**，且与结算记录同源。不能先记账再掉一个乱不了号的物品——
   重启后无法判断那一件是不是已经掉过。设计稿要求「不能把无去重的物品掉落当作已结算」。
5. **验收必须包含中断后重载**，不能只测正常停服。规范列的场景：重试、断电／重启、
   两个玩家同时买同类（含不同维度）最多一笔免费且最多一个赠品。

> 存储协议本身可以另做（单独的设计/实现 PR）。M0 的结论只有一条：
> **授权流程不许「先扣再写」**，必须能从中断点恢复。

### 3d. 其余所有权问题（建议，未实现验证）

| # | 问题 | 现状 | 建议 |
| --- | --- | --- | --- |
| 1 | `campId` | 不存在 | 稳定 UUID，**随营地记录建立时生成**并持久化。**不要**等玩家登记撤离点才生成——登记是撤离资格，不是营地身份 |
| 2 | `worldId` | 不存在 | 必须**每个存档唯一且持久**。**不能用 `SavedData` 的根键当 id**：根键是所有存档共用的常量（`g2xmc:camps` 之类），拿它当 id 等于所有存档同名。用存档自身的标识或首次创建时写入的一枚 UUID |
| 3 | 台账存哪里 | 不存在 | `SavedData`。**跨维度共用**靠 `server.overworld().getDataStorage()`（`ServerLevel.java:271` 就是这个用法），不要用 `level.getDataStorage()`——那是**按维度**各存一份（`ServerChunkCache.java:102`） |
| 4 | 世界 id 不做身份 | — | 坐标会因结构移动、区块卸载而失效，不能当身份 |

关于「不复用 `MarkerRegistry`」：那是**当前已加载区块**的运行时集合，`ServerState.reset` 关服即清，
与「跨重启的营地台账」语义相反。这条上一版就写对了，维持。


---

## 4. 「替换哪个旧入口，唯一新入口是什么」（M0 要求每条 PR 写明）

M2 各步的旧/新入口对照。**当前都还没有新入口**，这张表是给后续 PR 填的骨架：

| 能力 | 旧入口（现状） | 新入口（M2 目标） | 备注 |
| --- | --- | --- | --- |
| 钱 | `Economy.add/spend` 直接改档案 | 不变，但**只能**由结算服务调用 | 不给 UI / 命令直接改余额 |
| 营地身份 | 无 | 新的世界级 `CampRegistry`（`SavedData`） | 不复用 `MarkerRegistry` |
| 设施状态 | 无 | 新的 `FacilityInstanceState` | 绑定关系放世界台账 |
| 战斗态地面拾取 | 原版拾取入口 | 见 M4，不在 M2 | 本文件不涉及 |

---

## 5. 新档基线（owner 已确认口径，转述而非新决定）

来源：PR #19（`dot/sanctuary-design-v02` @ `e3fccda`，**尚未合并，不在 `main` 上**）的
`docs/ARCHITECTURE-MIGRATION-v0.2.md` 开头与 D70。「未公测的旧切片存档不做兼容」
——不转换旧档的 XP / 扬升 / 装备 / 余额；验收用**新档 + 独立测试世界**。
需要时通过新存储标识或显式拒绝来避免旧档被静默按新格式写回；**不自动删除**个人世界。
「不兼容旧档」不等于「不做持久化」：保存、重载、重连、维度切换、重启回归照常验。

> 这些文件在合并进 `main` 之前都只是分支上的内容。写实现 PR 引用它们时，
> 必须带上分支与 commit，不要写成 `docs/XXX.md` 就当它已落地。

---

## 6. 本文件**不**包含的东西

- 本文件对应的提交是**纯文档**：不新增 Java 文件、不新增测试、不改 `build.gradle` 或版本矩阵。
  （NOTE-3 的 `NoiseBus` 修复是**另一个 `fix:` 提交**，不混在文档提交里。）
- 不实现营地、设施、方块、掉落、UI、网络或存档格式。
- 不定 `FacilityAuthorization` 的去留——那是 PR #27，目前是 owner 草稿，
  `base` 挂在尚未合并（且当前 `CONFLICTING`）的 PR #19 上。
- 没有实机验收结论；本文件的所有数字都来自 `build --rerun-tasks` 与 `runGameTest` 的实跑输出。

---

## 7. 待裁定（不阻塞本文档）

1. ~~`NoiseBus` 两个静态字段加不加 `clear()`~~ —— **已修**，见 §1b 末段。
2. 结算协议的**具体存储格式**（文件布局、记录结构）。性质见 §3c，实现可以另开 PR。
3. `worldId` 取哪个持久标识（§3d 只排除「用 `SavedData` 根键」这一种做法）。
4. **退款 / 易主规则**：营地停用后已购绑定权能否转移。设计稿没写，这是唯一真正缺的规则。

不属于待定（§3a 已定）：拆除不恢复首免、任何玩家用个人申购点购买、免费首购才检查并赠送、
付费不赠送、首免台账跨维度共用。
