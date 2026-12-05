# G2 Depart × Minecraft 还原度 Review v0.1

| 项 | 值 |
| --- | --- |
| 日期 | 2026-12-05 |
| 仓库 | `D:/G2_Depart_Minecraft_Version`（`origin/main`，HEAD `efdbf66`） |
| 目标读者 | 后续接手的维护模型 / 工程师 |
| 评估目标 | 还原 G2 游戏体验，聚焦四项：① 武器模块独立于物品栏 + 战斗模式；② 完整原版可搜刮物品与装备移植；③ 完整原版角色切换；④ 完整原版技能树与界面 |
| 证据纪律 | 本文只写**在本仓库或 `.dev-sources` 中实读到的内容**；推测一律标注「未验证 / 需复核」。凡是 API 名称都给出验证路径，后续模型改动前仍须按 `AGENTS.md` §3 复核 |

---

## 0. 结论摘要

当前仓库是一个**健康、可持续、但仍属纵向切片**的工程：构建与测试全绿（单测 52、GameTest 22）、数据层已抽出、决策记录完整（37 条）。但对照四项还原目标，**完成度都在 5%–25% 之间**，且四项中有三项会**突破现有冻结决策**（见 §7），必须先由 owner 重新评审并更新 `docs/PLAN.md`，否则按 `AGENTS.md` §0/§1 不能开工。

| 目标 | 完成度 | 一句话现状 | 主要阻塞 |
| --- | ---: | --- | --- |
| ① 战斗模式 + 武器独立于物品栏 | ~15% | 枪仍是「主手物品 + 右键」，无战斗模式、无武器槽、无翻滚/滑铲、无危险区域 | 需新玩法授权；移动控制可能需要 Mixin；Boss 实体不存在（危险区域无来源） |
| ② 搜刮物品与装备移植 | ~5% | 9 个物品、3 件原版护甲 + 1 护符；无词条/套装/强化/自建槽/掉落表/品质 | 666 装备 + 1516 物品的数据与美术量；26.2 无装备槽库；数据层不支持 datapack 覆盖 |
| ③ 完整角色切换 | ~30% | 2/6 角色，切换仅命令，被动硬编码；无 UI、无切换约束、无装备随角色存取 | 4 个角色缺数值与技能；原作技能效果未解码；切换语义与设计文档 §5.1 不一致 |
| ④ 技能树与界面 | ~10% | 4 个技能、1 级解锁、命令解锁；123 条天赋未建；无任何 GUI | 原作天赋效果在蓝图字节码中未解码；需 Screen + 服务端裁决 + 存档扩展 |

**最重要的三个可执行结论**：

1. **数据层是可复用的地基，但需要升级形态。** `dev.g2xmc.data`（Gson + classpath，fail-fast）已经让「加一条定义」变成「改 JSON」；要承载 666 装备 + 123 天赋 + 13 弹种 + 107 配件，应迁移到**注册表 / datapack 可覆盖**的加载方式（当前 `docs/PLAN.md` §3 明确把 datapack 覆盖列为 out of scope，属需授权变更）。
2. **客户端目前是测试盲区，但 26.2 已有解法。** Fabric 提供 `fabric-client-gametest-api-v1`（`FabricClientGameTest` / `ClientGameTestContext`，含截图、输入、tick 等待、包同步等待），本仓库**尚未接入**。战斗模式、GUI、危险区域渲染这类改动如果继续只靠「无显示会话无法验证」，会持续产生未验证代码。
3. **四项目标里 ①②④ 都会引入新的交互/渲染/移动控制面，必须先补测试基建再写功能**，否则会重演「规则对、单位错」（D35）与「墙钟 vs 游戏刻」（D37）这类只有驱动真实 tick 才暴露的缺陷。

---

## 1. 事实基线

| 项 | 值 | 证据 |
| --- | --- | --- |
| Minecraft | 26.2（无混淆、无 Yarn） | `gradle.properties:10`；`docs/ENVIRONMENT.md` |
| Fabric Loader / API / Loom | 0.20.1 / 0.161.0+26.2 / 1.19.7 | `gradle.properties:11-13` |
| Java | 25（`JAVA_HOME` 必须指向 25） | `AGENTS.md` §11 |
| 构建 | `./gradlew build` ✅（含单测）、`./gradlew runGameTest` ✅ | 2026-12-05 21:1x 实测 |
| 测试规模 | 单测 **52**（9 个测试类）、GameTest **22**（`SliceGameTest` 21 个 `@GameTest` 方法 + 参数化） | `build/test-results/test/*.xml`；`src/main/java/dev/g2xmc/gametest/SliceGameTest.java` |
| 代码规模 | common 约 55 个 Java 文件、client 11 个、test 9 个；资源含 9 把枪/4 技能 JSON、3 维度 jigsaw 结构、3 个 NBT 模板 | `src/` 目录 |
| 决策记录 | `DECISIONS.md` D1–D37，索引 37 行 | `DECISIONS.md` |
| 进度记录 | `PROGRESS.md` 按时间倒序，最新 2026-12-05 21:15 | `PROGRESS.md` |
| CI | `.github/workflows/build.yml`、`gametest.yml` | `.github/workflows` |

**源码与依赖可读性（对后续模型很关键）**：`.dev-sources/minecraft/{common,client}`（4849 + 2206 文件）、`.dev-sources/deps/fabric-api`（46 模块）、`.dev-sources/deps/fabric-loader`（183 文件）均已生成，`tools/sources.sh` 可重建。任何 API 疑问都应先查这里，而不是查 1.21 教程。

---

## 2. 现状盘点（代码级）

### 2.1 数据层

| 项 | 现状 | 路径 |
| --- | --- | --- |
| 定义表 | `weapons.json`（9 把原作枪，每行含 `original` 解码原值 + `mc` 派生值 + `source_row` + `blueprint`）、`skills.json`（4 技能 + `characters` 段 + `reference` 溯源段） | `src/main/resources/data/g2xmc/gameplay/` |
| 加载 | `GameplayData`：Gson 解析、classpath 读取、schema 校验、不可变 Map、重复 id / 悬空引用 fail-fast；`G2xmc.onInitialize` 首行 `GameplayData.init()` | `src/main/java/dev/g2xmc/data/GameplayData.java` |
| 比例换算 | 锚点 `light_pistol`，`mc = 锚点_mc × (原作 / 锚点原作)`，tick half-up；口径登记在 `weapons.json#conversion` | `weapons.json`、`DECISIONS.md` D36 |
| **缺口** | ① 不支持 datapack 覆盖 / 热重载（PLAN §3 明确 out of scope）；② 加载与 `G2Items` 静态初始化存在顺序耦合（`G2Items` 静态字段会先触发加载，注释已说明）；③ 定义字段大量**未接入运行时**：`spread` 9 把枪全为 0、`noise` 全为 1.0、`ammo_type` 全为 `g2xmc:ammo_light`；`skills.json` 的 `cost` / `power` / `max_level` / `gain_per_level` / `unlock_level` / `skill_point_cost` 只被单测读取，运行时只用 `cooldown_ticks` 与 `owner` | `weapons.json:31-87`、`skills.json`、`GameplayDataTest` |

### 2.2 武器与射击

| 项 | 现状 | 路径 |
| --- | --- | --- |
| 物品 | `GunItem` 只持 `weaponId`，数值全从定义读；弹匣在 `G2Components.MAGAZINE` 数据组件 | `combat/GunItem.java` |
| 开火 | 主手右键 → `use()`；潜行 + 右键换弹；`player.getCooldowns()` 做射速/换弹/空弹匣节流 | `GunItem:53-115` |
| 命中 | `Hitscan.fire`：`AABB` 扫掠 + `hasLineOfSight` + 取**最近单个** `LivingEntity`，`hurtServer(playerAttack)`；粒子与噪音 | `combat/Hitscan.java` |
| 弹药 | 只有 `ammo_light`；`countAmmo` / `consumeAmmo` 遍历背包 | `GunItem:117-141` |
| **缺口** | 无穿甲（设计文档 §5.3.1 的两档方案未实现）、无散布、无暴击、无全自动判定（依赖客户端长按重复发包 + item cooldown）、无后坐、无备弹上限、无配件、无弹种、无换弹类型、无穿射、STR 加成是硬编码 `×(1+0.04×str)`（与设计文档「STR 每点 +1.5% 近战 / 射击散布」不一致） | — |

### 2.3 物品与装备

| 项 | 现状 | 路径 |
| --- | --- | --- |
| 物品 | 9 个：`light_pistol`、`ammo_light`、`ammo_scrap`、`junk_valuable`、`tech_data`、野战外套/长裤/靴（`humanoidArmor(IRON, …)`）、`lucky_charm`（副手 +2 HP +1 护甲） | `registry/G2Items.java` |
| 组件 | `MAGAZINE`（持久化 + 网络同步）、`QUALITY`（0..5 品质） | `registry/G2Components.java` |
| **缺口** | `QUALITY` **全仓库无任何读写**（死代码）；装备无词条/强化/套装/耐久策略；无自建槽（gloves/belt/coat/back/charm/special）；无装备 GUI；无掉落表体系（击杀只有 3 行固定掉落）；神印箱用**原版**战利品表（`simple_dungeon` / `stronghold_corridor`） | `event/G2Events.java:58-66`、`tools/structures/gen_marker_template.py` |

### 2.4 角色

| 项 | 现状 | 路径 |
| --- | --- | --- |
| 角色 | 2 个：`aya`（+10% 移速）、`mmj`（+4 HP、+2 护甲）；技能组来自 `skills.json` | `character/Characters.java` |
| 存档 | `PlayerProfile`（Attachment，persistent + copyOnDeath）→ `Map<String, CharacterState>`，每角色独立 level/exp/skillPoints/statePoints/stats/skills；三货币 `credits`/`tech`/`scrap` + `ascension` | `player/PlayerProfile.java`、`player/Profiles.java` |
| 切换 | `/g2 character set <id>`；被动用固定 id 的 `AttributeModifier` 先移除再添加 | `command/G2Commands.java:38-56`、`Characters.applyPassive` |
| 六维 | `applyStats` 只接 VIT→MAX_HEALTH、STR→ATTACK_DAMAGE、AGI→MOVEMENT_SPEED；**DEX / INT / POW 完全未生效** | `Characters.applyStats` |
| **缺口** | 4 个角色（`nue`/`res`/`ten`/`yuk`）未实现；`Characters.of` 对未知 id **静默回退 aya**；切换无 UI、无「战斗中禁止切换」、无装备随角色存取、无技能点退回语义（设计文档 §5.1 要求）；`ensureDefaults` 只为已注册角色建档 | — |

### 2.5 技能与成长

| 项 | 现状 | 路径 |
| --- | --- | --- |
| 技能 | 4 个（`wind_dash` / `wind_blade` / `iron_wall` / `shield_bash`），效果是 `SkillExecutor` 里的 `switch` 硬编码；服务端校验「归属 → 解锁 → 冷却」 | `skill/SkillExecutor.java` |
| 解锁 | `SkillProgression.unlock` 扣 1 点、写入 `skills[id]=1`；新角色初始 2 点 | `skill/SkillProgression.java` |
| 冷却 | 服务端按 `Level#getGameTime()`；JOIN 补发、关服清空；客户端镜像按 level tick 递减（D37） | `SkillExecutor`、`client/hud/SkillCooldownState.java` |
| 成长 | `LevelCurve`：`400×1.1^(lv-1)` 公式近似（原作 100 行表未导入）、每级 +1 技能点、每 5 级 +2 属性点、满级归返 + 扬升（仅计数） | `progression/LevelCurve.java` |
| **缺口** | 无天赋树（原作 123 条 / 4 类 × 11 层）；技能只有 1 级（`max_level` 字段存在但无升级路径）；`cost` 未消耗任何资源（无耐力/弹药）；无技能 GUI；无加点 GUI（`/g2 state add` 命令硬编码）；经验只来自击杀固定 60 点 | — |

### 2.6 敌人、结构、经济、客户端

| 模块 | 现状 | 缺口 |
| --- | --- | --- |
| 敌人 | 尸变体 5 身体（僵尸/骷髅/蜘蛛/苦力怕/末影人）+ 变种 + 精英/首领（`Attributes.SCALE` + BossBar）+ 神印转化 + 巡逻队 | 无月族（枪械人形敌人）、无 Boss、掉落非表驱动、无警戒状态机（设计文档 §12） |
| 结构 | 神印 = 真 Jigsaw（三维度、`size: 2`、核心 + 两种侧翼、陆地群系标签、beard_thin、离线渲染工具） | 无补给点 / 营地 / 侵染巢 / Boss 场（设计文档 §9.1 的四类结构只有 1 类） |
| 经济 | 只有弹药铸造机（`3 原料 → 6 发`，硬编码常量，右键交互无 GUI）；三货币字段**只在 `/g2 info` 打印，无任何增减路径** | 8 个工作方块缺 7 个；无商店 / 仓库 / 拆解 / 洗点 / 传送 / 武器台 / 护甲台；无委托板 |
| 客户端 | HUD（弹药 + 技能冷却，走 Fabric HUD API）、R/V 两键、5 个尸变体渲染器、模型导出与自检钩子 | 无任何 `Screen` / `AbstractContainerMenu`；无危险区域渲染；无战斗模式 HUD；无第三人称/相机动作表现 |
| 测试 | 单测覆盖纯逻辑（等级、Codec、计时、JSON schema、模板、冷却时钟）；GameTest 覆盖注册、被动、技能、铸造机、刷怪笼、结构、转化、血条、服务器生命周期 | **客户端零自动化覆盖**；HUD / 键位 / 渲染从未被自动验证（只有人工截图与 `G2SelfCheck` 日志） |

---

## 3. 目标 ①：战斗模式 + 武器模块独立于物品栏

### 3.1 需求拆解（用户原话）

> 武器模块独立于物品栏（在战斗模式下能够使用枪械武器与技能，可以看到 boss 攻击的危险区域，并且能够进行翻滚，滑铲等动作，但是与原版工作方块交互等会受到限制以防止误触，但是仍旧能够使用拉杆等原版器械）

拆成六个可验收子项：

| # | 子项 | 当前 |
| --- | --- | --- |
| A1 | 战斗模式状态（进入/退出，服务端权威） | 无 |
| A2 | 武器槽独立于物品栏（不依赖手持） | 无（`GunItem` 必须在主手） |
| A3 | 战斗模式下可用枪械与技能（按键驱动） | 部分（技能已有 R/V；枪依赖手持右键） |
| A4 | Boss 危险区域可视化 | 无（且无 Boss 实体） |
| A5 | 翻滚 / 滑铲等动作 | 无（原作有「翻滚无敌」属性与词条证据，滑铲无证据） |
| A6 | 战斗模式下限制工作方块交互、保留拉杆等器械 | 无 |

### 3.2 关键设计决策点（需 owner 定口径）

| 决策 | 选项 | 影响 |
| --- | --- | --- |
| 战斗模式触发 | ① 按键切换（推荐）② 自动（附近有敌对/进入神印半径）③ 持枪即进入 | 决定状态存哪（Attachment 字段 vs 派生态）、是否需要客户端预测 |
| 武器槽数量 | 原作「3 槽武器 + 8 槽配件」（`内容清单-v0.1.md` §7 武器配置台） | 决定容器与 GUI 复杂度 |
| 战斗模式下物品栏 | ① 完全锁定（推荐，防误触）② 只锁方块交互 ③ 锁热键栏 | 影响原版生存兼容性（开发计划书 §3 护栏 6「不接管原版战斗」） |
| 交互白名单 | 拉杆/按钮/门/活板门/床/末影箱等「器械」放行；工作台/熔炉/铁砧/箱子/桶等「工作方块」在战斗模式下拦截 | 需 owner 给出清单；实现上用 `instanceof` 方块类或自建 block tag |
| 危险区域来源 | ① 先给精英/神印守卫加带预警的技能（成本低）② 先做 Boss 框架（成本高，见 `详细设计-敌人与Boss-v0.1.md` §5.3） | 无 Boss 时危险区域没有施放者 |
| 翻滚/滑铲 | 翻滚有原作属性证据（DEX「翻滚无敌」、词条「翻滚无敌 S」）；滑铲**无原作证据**，属新增设计 | 需 owner 确认是否做滑铲 |

### 3.3 已验证的 26.2 / Fabric API 事实（可直接依赖）

| 需求 | 可用 API | 验证路径 |
| --- | --- | --- |
| 拦截方块右键 | `UseBlockCallback`（返回 `SUCCESS` 取消后续、`FAIL` 取消且不发包、`PASS` 继续；注意注释：钩子在 spectator 检查**之前**，需自行判游戏模式） | `.dev-sources/deps/fabric-api/fabric-events-interaction-v0/.../UseBlockCallback.java` |
| 拦截方块破坏/攻击 | `AttackBlockCallback`、`PlayerBlockBreakEvents`、`ClientPlayerBlockBreakEvents` | 同目录 |
| 拦截物品使用 / 实体交互 | `UseItemCallback`、`AttackEntityCallback`、`UseEntityCallback` | 同目录 |
| 白名单方块类 | `LeverBlock`、`ButtonBlock`、`DoorBlock`、`ChestBlock`、`BarrelBlock`、`AnvilBlock`、`CraftingTableBlock`、`FurnaceBlock`、`RepeaterBlock`、`NoteBlock`、`DispenserBlock` 等均存在 | `.dev-sources/minecraft/common/net/minecraft/world/level/block/` |
| 危险区域渲染 | `LevelExtractionEvents`（提取阶段）+ `LevelRenderEvents`（绘制阶段）+ `LevelRenderContext#submitNodeCollector()`；26.2 是**两阶段**模型，与 1.21 的 `WorldRenderEvents` 不同 | `.dev-sources/deps/fabric-api/fabric-rendering-v1/.../level/` |
| 渲染状态附加 | `FabricRenderState`（把 mod 数据挂到原版 render state） | 同上（`LevelRenderEvents` javadoc） |
| 位移驱动 | `Entity#setDeltaMovement`、`Entity#hurtMarked`（public）、`LivingEntity#travel(Vec3)`、`ServerPlayer#teleportTo` | `.dev-sources/minecraft/common/.../Entity.java:241,3722`、`LivingEntity.java:2411`、`ServerPlayer.java:1665` |
| 客户端自动化测试 | `FabricClientGameTest` + `ClientGameTestContext`（截图、输入、tick 等待、`waitForClientboundPackets` 等）；Loom 侧用 `fabricApi.configureTests { createSourceSet = true; modId = '…' }` | `.dev-sources/deps/fabric-api/fabric-client-gametest-api-v1/.../package-info.java` |
| 自定义菜单与界面 | `MenuType`（common 注册）+ `MenuScreens.register(MenuType, ScreenConstructor)`（client） | `.dev-sources/minecraft/client/net/minecraft/client/gui/screens/MenuScreens.java:59`；`common/.../world/inventory/MenuType.java` |

**不可用 / 需谨慎**：

- Fabric **没有**玩家移动事件。翻滚/滑铲要么走「服务端每 tick `setDeltaMovement` + `hurtMarked`」（不改原版移动逻辑，行为可被原版摩擦/碰撞覆盖），要么 Mixin `LivingEntity#travel` / `Player#tick`（按 `AGENTS.md` §4 需先论证无 API 可用、确认描述符与调用点）。**建议先做前者**。
- 26.2 禁止直接 GL（`AGENTS.md` §6），危险区域必须走 `submitNodeCollector` / `RenderType` / `VertexConsumer` 抽象；且 26.2 有 OpenGL 与实验性 Vulkan 双后端，任何自定义渲染都要考虑后端差异。
- 战斗模式下的「全自动」不能依赖 `Item#use` + item cooldown（那依赖客户端长按重复发包），需服务端按 `fire_rate_ticks` 自行节流。

### 3.4 与现有决策的冲突

| 现有决策 | 冲突点 |
| --- | --- |
| `DECISIONS.md` D1「不接 Gun Core，自研 hitscan」 | 战斗模式若要 9 枪 + 配件 + 换弹类型，是否重评 Gun Core（需新第三方库，`AGENTS.md` §1 要求询问） |
| 开发计划书 §2 决策 11「角色 = 叠加被动 + 技能组，不改玩家基础属性」 | 战斗模式 + 翻滚/滑铲会接管移动与交互 |
| 开发计划书 §3 护栏 6「不接管原版战斗」 | 战斗模式限制交互、部分接管输入 |
| 开发计划书 §2 决策 20「Boss 首版不做」 | 危险区域需要施放者 |
| `docs/PLAN.md`「No further gameplay work is authorized by this file」 | 全部四项都属于新玩法 |

---

## 4. 目标 ②：完整原版可搜刮物品与装备移植

### 4.1 原作规模（`docs/内容清单-v0.1.md`，实读原作 v1.0.52 资产）

| 类别 | 原作数量 | 当前 |
| --- | ---: | --- |
| 装备 | 666 件 / 12 类（原版 4 槽 + 自建 6 槽，无头盔） | 3 件护甲 + 1 护符 |
| 词条 | 55 条（7009/7301 条标注 random，666 件 `State_must_gain` 全空 → 全部随机） | 0 |
| 套装 | 75 套（只有 2/3/4 件档，`LV_n` 是累积快照，取最高档整张 Map，不要三档叠加） | 0 |
| 强化 / 重铸 | 76 种强化件（19×4 档）、强化上限按装备等级档、重铸三模式 | 0 |
| 物品主表 | 1516 行（装备 666 / 使用 105 / 金属废料 137 / 甜食材料 36 / 杂货贵重 443 / 技术资料 53 / 强化部件 76） | 4 个杂物类占位 |
| 弹药 | 13 行 → 8 枚举（含霰弹系、相机胶卷、灵力弹） | 1 种 |
| 配件 | 107 行 / 8 槽 | 0 |
| 掉落 | `STR_enemy_loot_info` + `table_enemy_loot_row` + 4 档 loot box | 3 行硬编码 |
| 美术 | ≈1772 图标 + 9 GUI → 模板化压缩到 ≈320 张（≈80 小时） | 9 张占位图标 |

### 4.2 关键技术问题

1. **数据承载形态**：`GameplayData` 是「两张 JSON + classpath + 一次性加载」。666 装备 + 55 词条 + 75 套装 + 123 天赋若继续堆进单文件，会变成不可维护的大 JSON；建议迁移到 `data/g2xmc/<type>/<id>.json` + 注册表/datapack 重载（设计文档 §3.1 原本就是这么设计的，被 PLAN §3 划为 out of scope）。**这是需要授权的架构变更。**
2. **装备槽位**：26.2 Fabric **无** Curios / Trinkets / Accessories（开发计划书 §12 已实测），自建 6 槽（gloves/belt/coat/back/charm/special）必须自己实现「容器 + Menu + 穿脱 AttributeModifier + 存档」。设计文档 §5.7 给了 `SlotProvider` 两级解析方案（原版优先、溢出自建），可直接沿用。
3. **词条 → 属性**：`详细设计-属性与装备-v0.1.md` §7.2/§7.3 给了「固定 UUID modifier + 先加总再 clamp + 百分比线性相加」规则；`Characters` 已有可复用的 add/remove 模式。55 条词条里含护盾、耐力、忍痛、隐蔽等**MC 不存在**的自建属性 → 需要自建 attribute 或自建数值层（不能全塞进 `AttributeModifier`）。
4. **数值缩放**：§7.1 明确「绝对值缩放、百分比原样搬」（HP `1000+5×VIT` → `20+0.1×VIT`）。当前实现里 VIT 是 `+2 HP/点`（等于 0.1 心），与文档一致；但 STR/AGI 的实现与文档每点增益表不一致（见 §2.2/§2.4）。
5. **搜刮体验**：当前神印箱用的是**原版**战利品表，击杀掉落是 3 行硬编码。要「完整可搜刮」需要：掉落表数据驱动 + 品质（`QUALITY` 组件已注册但未使用）+ 保底 + 4 类结构（补给点/营地/侵染巢/Boss 场）。
6. **美术是硬瓶颈**：1772 → 320 张的压缩策略（底型复用 + 色相变体 + 符号叠加 + 品质描边 + 占位）已在 `内容清单-v0.1.md` §11 制定，但**没有自动化管线**（`tools/assets/` 只有 4 个生成脚本）。建议先做「占位图 + 数据齐全」，让玩法不阻塞于美术。

### 4.3 验收建议

- 单测：定义表 schema 完整性、词条合并规则、套装取档、掉落表引用（沿用 `GameplayDataTest` / `MarkerStructureJsonTest` 的做法）。
- GameTest：穿脱装备 modifier 净值为 0、装备容量随角色、掉落表在真实击杀中生效。
- 客户端 GameTest：装备 GUI 打开/拖拽/关闭。

---

## 5. 目标 ③：完整原版角色切换

### 5.1 现状与缺口

| 项 | 现状 | 目标 |
| --- | --- | --- |
| 角色数 | 2（aya、mmj） | 6（aya / mmj / nue / res / ten / yuk；`详细设计-属性与装备-v0.1.md` §2.2 已给各角色技能基础伤害公式，ten/yuk 标注 UNKNOWN） |
| 定义方式 | `Characters` 静态 Map + `applyPassive` 里 `if/else` 硬编码 | 数据驱动（角色定义表 + 被动实现注册） |
| 技能组 | 来自 `skills.json#characters`（2+2）；原作是 aya 3（风/锤/护甲）+ mmj 2（盾/剑） | 3+2 重排（会动存档、键位、既有测试 → D36 明确列为需单独决策） |
| 切换入口 | `/g2 character set <id>` | 角色选择 UI（`Screen`）+ 服务端裁决 |
| 切换语义 | 每角色独立 `CharacterState`；切换只换 `active` 并重刷被动 | 设计文档 §5.1 还要求：战斗中禁止切换、装备存回/取出、背包满则拒绝切换、技能点退回 |
| 未知 id | `Characters.of` **静默回退 aya** | 应显式报错或拒绝（避免把「不存在的角色」伪装成 aya） |
| 六维 | 只有 VIT/STR/AGI 生效 | 六维全生效（DEX/INT/POW 目前空转） |

### 5.2 关键技术点

- **切换必须是服务端事务**：写 `active` → 移除旧被动 modifier → 应用新被动 → 校验/迁移装备与背包 → `ProfileSync` → 同步技能槽位与冷却。`Characters.applyPassive` 已有「先 remove 再 add」的幂等模式，可直接扩展。
- **键位与 HUD 的耦合**：HUD 用 `i == 0 ? "R" : "V"` 标注键位（`client/hud/G2Hud.java:62`），一旦技能组变成 3+2，HUD 与键位映射都必须改成数据驱动，否则第三个技能会显示错误的键位。
- **存档**：`PlayerProfile.SCHEMA = 1`，新增角色/字段需要迁移链（设计文档 §4.3 要求「失败则重置默认并 WARN，绝不静默丢档」；当前代码无迁移逻辑，`fromCodec` 直接 `ensureDefaults`）。

---

## 6. 目标 ④：完整原版技能树与界面

### 6.1 原作结构（`内容清单-v0.1.md` §4）

- **123 条天赋**：4 类（特殊 30 / 战斗 31 / 生存 31 / 辅助 31）× 11 层，每层每类 3 条；每级 1 点，最高 3 级（33 条只有 1 级）；同类别累计 51 点自动获得第 11 层节点。
- 数值来源：`table_spell_data`（123 行，含 `spell_max_Lv`、`spell_gain_type_value_per_LV`）—— 已解码入库为 `skills.json#reference`；`table_skill_CD`（6 行）**缺 `character_type`，无法映射到具体技能**（D36 明确不臆造映射）。
- **效果逻辑仍在蓝图字节码中、未解码** → 只有「数值型且不依赖脚本」的天赋可数据驱动；`内容清单-v0.1.md` §4.1 已给出 aya 首批 ≈30 条建议清单。
- 属性点与技能点是两条线：属性点**不参与**技能解锁（`详细设计-属性与装备-v0.1.md` §3）；洗点费用 = 已分配点数 × 200 科研点。

### 6.2 现状与缺口

| 项 | 现状 | 缺口 |
| --- | --- | --- |
| 技能 | 4 个，效果 `switch` 硬编码，1 级 | 技能等级（`max_level`）、每级增益、消耗（耐力/弹药）、前摇 |
| 天赋树 | 无 | 123 条定义、4×11 网格、层解锁规则、点数校验、效果映射 |
| 界面 | 无任何 `Screen` | 技能树界面、角色选择界面、属性加点界面、装备界面 |
| 裁决 | 服务端（`SkillProgression.unlock`）✅ | 需扩展为「等级校验 + 层解锁 + 幂等 + 返还」 |
| 存档 | `CharacterState.skills: Map<String,Integer>` | 需区分「主动技能等级」与「天赋等级」，并记录已花费点数 |

### 6.3 关键技术点

- **天赋效果需要「数值型先行 + 机制型后置」**：数值型（伤害 %、换弹 %、护盾值…）可用 `AttributeModifier` 或武器定义修正实现；机制型（召唤、诱饵、弹幕）需要新代码。建议先按 `内容清单` §4.1 的 30 条做纯数据天赋。
- **界面**：`MenuType` + `AbstractContainerMenu`（common）+ `MenuScreens.register`（client）；天赋树是纯展示 + 点击请求，可用 `Screen` + C2S 包，不必做容器槽位。**所有裁决在服务端**，客户端只发「我要点这条」。
- **客户端测试**：GUI 是当前最大的未验证面，接入 `fabric-client-gametest-api-v1` 后可自动点界面并截图比对。
- **不要用属性点卡技能**（设计文档 §3 明确）。

---

## 7. 需要 owner / PLAN 授权的决策清单

按 `AGENTS.md` §0/§1，以下都必须先问；无人值守的自动化**不得自行决定**：

| # | 决策 | 为什么必须问 |
| --- | --- | --- |
| 1 | 战斗模式是否立项、口径是什么（触发方式 / 武器槽数 / 物品栏是否锁定 / 交互白名单） | 新玩法系统；与开发计划书 §2 决策 11、§3 护栏 6 冲突 |
| 2 | 翻滚 / 滑铲是否做（滑铲无原作证据） | 新玩法；可能需要 Mixin |
| 3 | Boss / 危险区域：先做精英预警技能，还是先做 Boss 框架 | 与「Boss 首版不做」冲突 |
| 4 | 是否重新评估 Gun Core / GeckoLib / SmartBrainLib / YACL（新增第三方库） | `AGENTS.md` §1 + D1 |
| 5 | 数据层是否迁移到注册表 / datapack 可覆盖 | 改 `docs/PLAN.md` §3 的 out-of-scope |
| 6 | 装备自建 6 槽是否做（无第三方槽位库） | 大型系统 + 存档 schema 变更 |
| 7 | 技能组是否改 3+2 布局 | 动存档、键位、既有测试（D36 已标为需单独决策） |
| 8 | 美术策略与预算（≈320 张 / ≈80 小时）谁承担、是否先全占位 | 决定是否阻塞玩法开发 |
| 9 | 是否接入 `fabric-client-gametest`（改 `build.gradle` + 新 source set） | 构建配置变更；`AGENTS.md` §1 |
| 10 | 角色中文名与技能主题（开发计划书 §11 阻塞项 2） | 4 个新角色的内容定义 |

---

## 8. 风险登记

| # | 风险 | 影响 | 缓解 |
| --- | --- | --- | --- |
| R1 | **客户端零自动化覆盖** | HUD/键位/渲染/GUI 改动无法验证，持续积累未验证代码 | 接入 `fabric-client-gametest-api-v1`（已验证存在）；沿用 `verifyClient` run + 截图 |
| R2 | **数据与美术量** | 666 装备 / 1516 物品 / 123 天赋 / 107 配件；≈320 张图 | 数据先全占位、美术分批；模板 + 变体压缩；不阻塞玩法 |
| R3 | **存档迁移** | `PlayerProfile.SCHEMA=1`，新增角色/装备/天赋必然要迁移 | 设计迁移链 + `schemaVersion` 递增 + 失败 WARN 不清档；补 Codec 单测 |
| R4 | **渲染后端** | 26.2 有 OpenGL 与实验性 Vulkan；自定义危险区域渲染需两边都过 | 只用 `LevelRenderEvents` / `submitNodeCollector` 抽象，禁直接 GL；`runVerifyClient` 截图回归 |
| R5 | **移动控制** | 翻滚/滑铲无 Fabric 事件；Mixin 有兼容风险 | 先服务端 `setDeltaMovement` + `hurtMarked` 方案；真要 Mixin 时按 `AGENTS.md` §4 论证并锁描述符 |
| R6 | **性能** | 危险区域渲染、噪音总线、掉落表、大量自定义属性 | 事件驱动 + 限频；`AGENTS.md` §7；避免每 tick 全量扫描 |
| R7 | **多人** | 战斗模式/武器槽/危险区域都是新同步面 | 状态全部服务端权威；客户端只发意图；补多人 GameTest |
| R8 | **原作效果未解码** | 天赋/技能机制型效果无事实基础 | 只做数值型；不臆造（沿用 D36 的克制口径） |
| R9 | **版权** | 原游戏音频/图标/角色名 | 音频外置或自制；图标走「原版底图 + 叠加重绘」不直接复用像素（`内容清单` §11.2） |
| R10 | **文档漂移** | README 与实现不一致（见 §9.4） | 改代码时同步文档（`AGENTS.md` §10） |

---

## 9. 维护须知（给后续模型）

### 9.1 构建与测试

```bash
export JAVA_HOME="/c/Program Files/Java/oracleJdk-25"   # 或 Temurin 25；必须 25
./gradlew build --rerun-tasks        # 编译 + 52 单测 + 打包
./gradlew runGameTest                # 无头 GameTest（22 项）
./gradlew runClient / runServer      # 隔离目录 run/client、run/server
```

**本机环境坑（已踩过）**：

- 进程环境变量 > 32KB 会导致 fork 子进程失败（gradle test worker / runServer 直接 exit 5）→ 用 `env -i` 只保留 `PATH` / `JAVA_HOME` / `USERPROFILE` / `HOME` / `SystemRoot` / `TEMP` / `TMP` 运行 gradle。
- 网络：`services.gradle.org`、`libraries.minecraft.net`、GitHub release 被墙；`build.gradle` 已把阿里云镜像放在首位，**不要通过升级 Gradle 来"修"网络**。
- `runServer` 就绪判断不能只看 `latest.log`（旧 RCON 行会命中），要探测 25575 端口；命令不能 pipe 进 `runServer`，必须走 `tools/dev_rcon.py`（RCON，超时用 `G2_RCON_TIMEOUT`）。

### 9.2 测试纪律（`AGENTS.md` §8 + 既有实践）

- 纯逻辑抽成不依赖 Minecraft 的类（`SummonClock`、`CooldownClock`、`GameplayData`、`MarkerCooldowns`）→ 单测。
- 需要世界/实体/服务端的走 GameTest；**「规则对、单位错」只有驱动真实 `tick()` 才暴露**（D35 教训）。
- 每次改动都要做**反向验证**：故意改坏实现，确认对应断言精确失败，再恢复。仓库历史里每一轮都这么做，不要省。
- 用 `--rerun-tasks` 避免缓存假绿。
- 不要为了让构建通过而删/跳/弱化测试。

### 9.3 已验证的 26.2 API 差异与坑（不要重新踩）

| 坑 | 事实 |
| --- | --- |
| 无混淆、无 Yarn | `implementation` 而非 `modImplementation`；`jar` 而非 `remapJar` |
| 物品模型 | 26.2 必须有 `assets/<ns>/items/<id>.json`，只放 `models/item` 会变紫黑方块（D27） |
| 方块注册 | `Properties.setId(...)` 必须调用，否则启动 NPE「Block id not set」 |
| API 改名 | `WorldChunk`→`LevelChunk`；`ChunkPos` 移到 `world.level`；`ResourceKey.location()`→`identifier()`；`BlockPos.getCenter()`→`Vec3.atCenterOf`；`Level.getDayTime()`→`getGameTime()` |
| Jigsaw `size: 0` | 起始片段永不进 `StructureStart`，`/locate` 搜不到且无报错（必须 ≥1） |
| Jigsaw 高度 | `StructurePoolElement.getGroundLevelDelta()` 在 26.2 返回 **1**，锚点要放柱底 |
| 结构模板 | 必须显式写空气条目，否则平台内残留植被（D24）；一坐标一条目，后写覆盖 |
| 渲染事件 | 26.2 是 extraction + drawing 两阶段（`LevelExtractionEvents` / `LevelRenderEvents`），不是 1.21 的 `WorldRenderEvents` |
| 客户端 tick | `ClientTickEvents.END_CLIENT_TICK` 在暂停菜单打开时**仍触发**；只有 `ClientLevel#tick` 会停（D37） |
| 服务端时间 | `ServerLevel#tickTime()` 只在 `tickRateManager().runsNormally()` 时推进；单人暂停时 `IntegratedServer` 走 `tickPaused()`，不 tick level |
| 数据组件 | 自定义 `DataComponentType` 需 `persistent(Codec)` + `networkSynchronized(...)` 才会存档/同步 |

### 9.4 文档漂移（建议随手修）

| 位置 | 问题 |
| --- | --- |
| `README.md:37` | 写 `Fabric API 0.155.2+26.2`，实际 `gradle.properties` 是 `0.161.0+26.2`（`docs/ENVIRONMENT.md` 也是 0.161.0） |
| `README.md:52-53` | 写「单测 31 项 / GameTest 21 项」，实际 52 / 22 |
| `README.md:135-142` | 路线图把**已完成**的 HUD、技能点消费、弹药铸造机仍列为未做；「更多枪械与配件」表述与 9 枪定义表已入库的事实不符 |
| `README.md:109` | 结构树写「gametest 8 项行为测试」，实际 22 |
| `README.md:26` | 「下界/末地神印的落点高度仍沿用主世界高度图」——下界已改 `start_height.absolute=33`（12:40 一轮），该句已过时 |
| `G2Components.QUALITY` | 注册后无任何使用（死代码），要么接入品质系统，要么删除并记决策 |
| `weapons.json` | 9 把枪 `spread` 全 0、`noise` 全 1.0、`ammo_type` 全 `ammo_light` —— 溯源已完成但运行时无通道，容易被误读为「已还原」 |
| `skills.json` | `cost` / `power` / `max_level` / `gain_per_level` / `unlock_level` / `skill_point_cost` 未接入运行时 |
| `PlayerProfile` | `credits` / `tech` / `scrap` / `ascension` 只读不写（除 `ascension` 在归返时 +1） |
| `Characters.of` | 未知 id 静默回退 `aya`，会掩盖数据错误 |

### 9.5 每次改动的文档义务（`AGENTS.md` §10）

- `PROGRESS.md`：顶部加一节（做了什么 / 根因 / 验收 / 反向验证 / 未覆盖 / 待办）。
- `CHANGELOG.md`：Added / Fixed / Investigated / Known issues。
- `DECISIONS.md`：**编号只增不改**；被推翻的条目保留原文并标「已取代 → Dxx」；索引表同步。
- `docs/PLAN.md`：新玩法必须先在这里登记授权（§2–§6），再写代码。

---

## 附录 A：现有测试清单

**单测（52）**：`CooldownClockTest`(6)、`GameplayDataTest`(10)、`ItemResourcesTest`(2)、`LevelCurveTest`(6)、`MarkerStructureJsonTest`(9)、`MarkerTemplateTest`(8)、`MarkerTimerTest`(3)、`ProfileCodecTest`(3)、`SummonClockTest`(5)。

**GameTest（22）**：`itemsAreRegistered`、`profileDefaultsAndPassiveApply`、`skillRespectsCooldown`、`skillUnlockSpendsOnePoint`、`ammoPressConvertsScrap`、`necromorphSpawnerEmitsWhenPlayerIsNear`、`markersUseJigsawAndLoadTheirTemplate`、`overworldMarkerOnlyAcceptsLandBiomes`、`markerBuilderPlacesTheWorldgenTemplate`、`onlyTheBottomMarkerBlockActsAsCore`、`skeletonInheritsRangedVariant`、`bossBarComesBackAfterChunkReload`、`bossBarIsDroppedWhenTheBossDies`、`markerSummonTimerAdvancesInSecondsNotTicks`、`skeletonKeepsItsBody`、`passiveMobConvertsWithoutAttackAttribute`、`deathInsideMarkerConverts`、`markerStateDoesNotOutliveTheServer`、`bossBarStateDoesNotOutliveTheServer`、`skillCooldownsDoNotOutliveTheServer`、`joinResyncsLiveCooldowns`（+ 参数化/模板相关项）。

**覆盖盲区**：客户端全部（HUD、键位、渲染器、未来的 GUI / 危险区域 / 战斗模式表现）；多人；长时性能；真实世界地形观感（仅离线工具 `check_marker_sites.py` / `render_site.py` 替代）。

## 附录 B：原作数据与设计文档索引

| 资产 | 位置 | 状态 |
| --- | --- | --- |
| 9 枪解码原值 + 派生值 | `src/main/resources/data/g2xmc/gameplay/weapons.json` | ✅ 入库（`Table_gun_data` 10 行，第 10 行 PTRD 排除） |
| 技能表 + CD 溯源 | `src/main/resources/data/g2xmc/gameplay/skills.json` | ✅ 入库（`table_spell_data` 123 行 / `table_skill_CD` 6 行仅登记） |
| 原作逆向工程 | `D:/G2Depart_ModVersion`（`research/PTRD`、`docs/`、`assets/`） | 只读调研来源，非运行时依赖 |
| 内容清单（9 枪 / 13 弹 / 123 天赋 / 666 装备 / 8 工作方块 / 委托板 / 美术规范） | `docs/内容清单-v0.1.md` | ✅ |
| 属性·词条·套装·数值缩放 | `docs/详细设计-属性与装备-v0.1.md` | ✅ |
| 敌人·月族·Boss | `docs/详细设计-敌人与Boss-v0.1.md` | ✅ |
| 神印·转化 | `docs/详细设计-神印与转化-v0.1.md` | ✅ |
| 实现映射（架构 / 数据层 / 核心链路 / 经济 / 雷暴 / 结构 / 网络 / 警觉状态机 / 测试计划） | `docs/逻辑实现文档-v0.1.md` | ✅（部分已被实现推翻，如 Gun Core 桥接、角色切换语义） |
| 路线图与冻结决策 | `docs/G2xMC-开发计划书-v0.1.md` | ✅（§2 决策、§3 护栏与本次目标冲突，见 §7） |
| 实机验收清单 | `docs/验收清单-v0.1.md` | ✅（大量 ⬜ 未验收） |
| 工具与 MCP 候选 | `docs/TOOLING.md` | ✅ |

## 附录 C：建议的实施顺序（供后续模型参考，非授权）

> 前提：owner 先完成 §7 的决策并更新 `docs/PLAN.md`。以下顺序按依赖与风险排列，每阶段都应可独立验收。

| 阶段 | 内容 | 关键验收 |
| --- | --- | --- |
| **P0 基线** | 决策落地到 PLAN.md；接入 `fabric-client-gametest`（改 `build.gradle` + 新 source set）；修 §9.4 文档漂移；清理死代码 | `build` / `runGameTest` 全绿 + 客户端 GameTest 能跑通一个空用例 |
| **P1 战斗模式骨架** | 战斗模式状态（服务端）+ 武器槽（Attachment 容器）+ 开火键 + 服务端节流 + 交互限制（`UseBlockCallback` 等 + 白名单）+ HUD 改造 | GameTest：战斗模式下工作方块被拒、拉杆放行、武器槽开火扣弹匣；客户端 GameTest：按键开火与 HUD |
| **P2 武器运行时 + 危险区域** | 9 枪注册为物品/武器槽条目、弹种、穿甲两档、散布、全自动、配件（先消音器 + 瞄具）；telegraph 数据包 + `LevelRenderEvents` 渲染；精英预警技能 | 单测：定义表与运行时一致；GameTest：穿甲/弹匣/全自动；客户端 GameTest：危险区域渲染截图 |
| **P3 角色与技能树** | 6 角色定义 + 切换 UI + 切换事务；天赋定义表（先数值型 30 条）+ 技能树 `Screen` + 服务端裁决 + 存档迁移 | 单测：迁移链、点数校验；GameTest：切换事务与层解锁；客户端 GameTest：界面点击 |
| **P4 装备与搜刮** | 物品注册管线（占位图）、装备定义 + 词条 + 套装 + 自建槽、掉落表 + 品质 + 保底、4 类结构 | 单测：词条合并/套装取档；GameTest：穿脱净值 0、掉落表生效 |
| **P5 经济与工作方块** | 三货币读写、拆解机、超市、仓库、洗点、护甲台、武器台、委托板 | GameTest：拆解→造弹→卖货闭环 |

---

*本报告只做评估与建议，不含代码改动；未提交到 Git。*
