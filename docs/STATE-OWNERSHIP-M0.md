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

**一处已修（PR #30 审查 NOTE-3）**：`noise/NoiseBus` 的 `lastPosition` / `lastRadius`
原本是两个裸静态字段、**没有任何清理路径**，违反 D34「新增静态表必须在断线与关服两条路径都可清理」。
现在补了 `clear()`（`noise/NoiseBus.java`）并在 `ServerState.reset` 调用，与其它 17 项一起记日志。
唯一读者仍是 `/g2 noise` 调试命令（`command/G2Commands.java:268`），所以这从来不是玩家可见缺陷。
由 `theNoiseBusForgetsTheLastEmissionOnReset` 锁住：把 `clear()` 改成空操作 →
`the radius must be forgotten, was 11.2`。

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

**薄弱点（如实记录）**：14 张会话表都是包内可见的静态 map + 公开的 `put` 式修改器。
「一个领域只拥有自己的字段」靠人守，编译器不帮忙。M2 若再加一张世界级静态表，
应至少做到：私有 map、只暴露语义方法、并有 `clearAll()`。

---

## 3. M2 需要新增的四个所有权问题（本文件只提问与给建议，不实现）

| # | 问题 | 现状 | 建议 |
| --- | --- | --- | --- |
| 1 | `worldId` / `campId` 是什么 | 不存在 | 世界 id 用 `MinecraftServer` 的存档标识或 `SavedData` 根 key；营地 id 用稳定 UUID，首次登记时生成并持久化。**不要**用坐标当身份（结构会移动、区块会卸载） |
| 2 | 世界台账存哪里 | 不存在；玩家档案是 attachment，**世界级没有对应机制** | 新增 `SavedData`（世界存档级），保存：每类设施的世界首免台账、营地列表（id、通讯台维度+坐标、激活状态）、每台通讯台已购绑定权、每设施唯一绑定。**不复用 `MarkerRegistry`**（那是已加载区块的运行时集合，关服即清） |
| 3 | 拆除是否恢复首免 | 未定 | 设计稿（`GAMEPLAY-DESIGN-v0.2.md` §2）写「**不恢复**」。建议照此，因为恢复会让「拆了再买」变成刷免费额度的路径 |
| 4 | 谁付钱 | `FacilityAuthorization` 的 `plan(...)` 收一个 `balance` 参数，但**没有把钱和玩家关联** | 结算服务负责：先 `Profiles.get(player)` → `Economy.spend(profile, currency, fee)` → 再写世界台账。**授权属营地、余额属玩家**，是单向支出，目前没有退款/易主规则，需裁定 |

关于第 4 条再补一句：`FacilityAuthorization` 的 `Plan` 明确写着「不是回执、不是持久事务」
（`FacilityAuthorization.java` 的记录注释）。所以**扣款与世界台账写入必须在同一个服务端边界内**，
不能先 `plan` 缓存结果、过一会儿再提交——这条已写进 `docs/FACILITY-AUTHORIZATION-SLICE.md`
的接入顺序第 1、2 条，本文件不重复。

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

来源：`docs/ARCHITECTURE-MIGRATION-v0.2.md` 开头与 D70。「未公测的旧切片存档不做兼容」
——不转换旧档的 XP / 扬升 / 装备 / 余额；验收用**新档 + 独立测试世界**。
需要时通过新存储标识或显式拒绝来避免旧档被静默按新格式写回；**不自动删除**个人世界。
「不兼容旧档」不等于「不做持久化」：保存、重载、重连、维度切换、重启回归照常验。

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

1. ~~`NoiseBus` 两个静态字段加不加 `clear()`~~ —— **已按 PR #30 NOTE-3 修掉**，见 §1b 末段。
2. 世界台账用 `SavedData` 还是别的；`worldId` 取 `MinecraftServer` 的哪个标识。
3. 拆除不恢复首免是否直接写进 DECISIONS（设计稿 §2 已有文字，但未编号）。
4. 「授权属营地、余额属玩家」的单向支出是否需要退款/易主规则。
