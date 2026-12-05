# DECISIONS

重要技术决策记录，格式：编号 / 日期 / 决策 / 理由 / 影响面。
编号只增不改；被推翻的条目保留原文，只标注「已取代」并指向新编号。

## 索引

| 编号 | 日期 | 主题 | 状态 |
| --- | --- | --- | --- |
| [D1](#d1--切片阶段不接-gun-core自研-hitscan) | 2026-12-03 | 不接 Gun Core，自研 hitscan | 有效（临时架构） |
| [D2](#d2--不新建实体类型) | 2026-12-03 | 不新建实体类型 | 已取代 → D12 |
| [D3](#d3--玩家数据用-fabric-attachmentcopyondeath) | 2026-12-03 | 玩家数据用 Fabric Attachment | 有效 |
| [D4](#d4--技能由服务端裁决客户端只发槽位) | 2026-12-03 | 技能由服务端裁决 | 有效 |
| [D5](#d5--图标用脚本生成的占位图) | 2026-12-03 | 图标用脚本占位图 | 有效（待美术） |
| [D6](#d6--经验曲线用公式近似原作表) | 2026-12-03 | 经验曲线公式近似 | 有效（已知偏差） |
| [D7](#d7--护甲沿用原版铁质材料) | 2026-12-03 | 护甲沿用铁质材料 | 有效（临时） |
| [D8](#d8--262-api-与-121-教程不兼容全部以本地反编译源码为准) | 2026-12-03 | API 以本地源码为准 | 有效 |
| [D9](#d9--切片不做创造模式物品栏靠-g2-kit-发装备) | 2026-12-04 | 不做创造物品栏 | 有效（待补） |
| [D10](#d10--技能在切片阶段默认解锁技能点留给天赋树) | 2026-12-04 | 技能默认解锁 | 已取代 → D26 |
| [D11](#d11--无自定义-hud反馈先用聊天栏) | 2026-12-04 | 无 HUD，用聊天栏 | 已取代 → D25 |
| [D12](#d12--尸变体改为独立实体取代-d2) | 2026-12-04 | 尸变体改为独立实体 | 有效 |
| [D13](#d13--神印结构用区块加载事件放置不用-jigsaw) | 2026-12-04 | 区块加载放置神印 | 已取代 → D21 |
| [D14](#d14--转化用事件驱动不做实体扫描) | 2026-12-04 | 转化事件驱动 | 有效 |
| [D15](#d15--尸变体按来源分族而非单一实体) | 2026-12-04 | 尸变体按来源分族 | 有效 |
| [D16](#d16--神印召唤成功失败分开计时) | 2026-12-04 | 召唤成功/失败分开计时 | 有效 |
| [D17](#d17--实体皮肤由原版-uv-重上色生成) | 2026-12-04 | 皮肤由原版 UV 重上色 | 有效（衍生资源） |
| [D18](#d18--程序化附加肢体方案作废模型交外部制作) | 2026-12-04 | 程序化肢体作废 | 有效 |
| [D19](#d19--模型导出以运行时烘焙数据为准) | 2026-12-04 | 模型导出以烘焙数据为准 | 有效 |
| [D20](#d20--仓库规范化约定) | 2026-12-05 | 仓库规范化约定 | 有效 |
| [D21](#d21--神印改用原版-jigsaw--nbt-模板取代-d13) | 2026-12-05 | 神印改用 Jigsaw + NBT 模板 | 有效 |
| [D22](#d22--主世界神印只落在陆地群系自有标签-g2xmcmarker_land) | 2026-12-05 | 神印限定陆地群系 | 有效 |
| [D23](#d23--调试测试路径复用-worldgen-模板程序化结构退场) | 2026-12-05 | 调试路径复用模板 | 有效 |
| [D24](#d24--模板必须显式写入空气否则平台内会残留植被) | 2026-12-05 | 模板显式写入空气 | 有效 |
| [D25](#d25--hud-走-fabric-hud-api不写-mixin取代-d11) | 2026-12-05 | HUD 走 Fabric HUD API | 有效 |
| [D26](#d26--技能改为技能点解锁取代-d10) | 2026-12-05 | 技能点解锁技能 | 有效 |
| [D27](#d27--262-物品必须有-assetsg2xmcitemsidjson-模型定义) | 2026-12-05 | 物品 `items/*.json` 定义 | 有效 |
| [D28](#d28--弹药铸造机用右键交互不做-gui配方) | 2026-12-05 | 铸造机右键交互 | 有效（临时） |
| [D29](#d29--角色档案下发客户端profile_sync) | 2026-12-05 | 档案下发客户端 | 有效 |
| [D30](#d30--神印柱只有最底层方块驱动计时) | 2026-12-05 | 只有最底层方块计时 | 有效 |
| [D31](#d31--terrain_adaptation-保持-beard_thin否决-beard_box) | 2026-12-05 | 保持 `beard_thin` | 有效 |
| [D32](#d32--首领血条绑定实体生命周期事件不绑定实例) | 2026-12-05 | 首领血条生命周期 | 有效 |
| [D33](#d33--神印改为核心--侧翼多片段-jigsaw侧翼用战利品箱而非-vault) | 2026-12-05 | 神印多片段 + 侧翼变体 | 有效 |
| [D34](#d34--服务器级静态表显式清空冷却在登录时补发) | 2026-12-05 | 服务器级静态表生命周期 | 有效 |
| [D35](#d35--神印召唤计时以秒为单位每-20-tick-折算一秒) | 2026-12-05 | 召唤计时按秒折算 | 有效 |
| [D36](#d36--技能与武器改为-json-定义表数值按原作表等比例换算) | 2026-12-05 | 技能/武器数据化 + 比例换算 | 有效 |
| [D37](#d37--技能冷却的客户端镜像按游戏刻计数不按墙钟) | 2026-12-05 | 冷却镜像按游戏刻计数 | 有效 |

---

## D1 — 切片阶段不接 Gun Core，自研 hitscan

- **日期**：2026-12-03
- **决策**：轻型手枪用自研 `GunItem` + `Hitscan` 实现，保留 `Hitscan.fire(player, damage, range, noise)` 作为唯一入口。
- **理由**：Gun Core 需要额外依赖 + 数据包 mfunc，切片阶段引入会把「能不能编译」变成「能不能配好第三方库」。原作本身是 hitscan，自研行为一致。
- **影响**：后续接 Gun Core 时只替换 `Hitscan` 内部，`GunItem` 的弹匣/换弹/冷却逻辑不变。**这是临时决策，不是最终架构。**

## D2 — 不新建实体类型

- **日期**：2026-12-03
- **状态**：**已取代 → D12**（需求要求死亡转化与来源 AI，标签方案承载不住）
- **决策**：尸变体 = 原版僵尸 + `g2_infected` 标签 + 属性修饰符，不注册自定义 `EntityType`。
- **理由**：切片只需 1 种敌人；新建实体要处理刷怪蛋、渲染、属性注册、生成规则。用标签可立刻跑通，且与其它 mod 兼容。
- **影响**：后续加「变种/精英」仍走标签 + 数据，Boss 才考虑自定义实体。

## D3 — 玩家数据用 Fabric Attachment（copyOnDeath）

- **日期**：2026-12-03
- **决策**：`PlayerProfile` 存为 persistent attachment，`copyOnDeath()`，Codec 直接映射到 NBT。
- **理由**：不写自定义存档文件，天然跟随玩家数据；`copyOnDeath` 保证死亡不掉成长（与原作一致）。
- **影响**：schema 变更必须升 `schemaVersion` 并写迁移，否则老档解析失败。

## D4 — 技能由服务端裁决，客户端只发槽位

- **日期**：2026-12-03
- **决策**：客户端按键发 `SkillCastPayload(slot)`，服务端按「当前角色的技能表」解析槽位，再校验归属/冷却。
- **理由**：客户端不知道（也不该知道）自己能否放技能；发技能 id 会让作弊者直接指定任意技能。
- **影响**：加技能只改服务端 `Skills` + 角色表，客户端零改动。

## D5 — 图标用脚本生成的占位图

- **日期**：2026-12-03
- **决策**：9 张 16×16 PNG 由 `.deps/gen_items.py` 程序生成，不手绘。
- **理由**：切片阶段优先跑通链路；占位图能区分物品、不出现紫黑格即可。
- **影响**：正式美术按《内容清单》第 11 节「原版底图 + 叠加绘制」替换，路径不变。

## D6 — 经验曲线用公式近似原作表

- **日期**：2026-12-03
- **决策**：`expToNext(lv) = floor(400 * 1.1^(lv-1))`，不是原作 100 行精确表。
- **理由**：原作 1 级 400、100 级 12018，比例约 1.1；切片只需形状正确。
- **影响**：**已知偏差**，M2 前必须换成 `Table_LV` 的 100 行精确值（放在数据文件里，代码不动）。

## D7 — 护甲沿用原版铁质材料

- **日期**：2026-12-03
- **决策**：3 件野战装备用 `Properties.humanoidArmor(ArmorMaterials.IRON, ...)`。
- **理由**：26.2 的护甲走 `Equippable` + equipment asset JSON，自定义材质要额外资源与注册；切片先用铁质验证「穿戴 → 属性生效」链路。
- **影响**：M2 引入 12 类装备时替换为自定义 `ArmorMaterial` + 词条系统。

## D8 — 26.2 API 与 1.21 教程不兼容，全部以本地反编译源码为准

- **日期**：2026-12-03
- **决策**：所有 API 调用先查 `.dev-sources/minecraft` 或 `javap`，不凭记忆写。
- **理由**：本轮已踩到 8 处差异（`EntityTypes` 拆分、`entityTags()`、`serverboundPlay()`、`BuiltInRegistries` 等）。
- **影响**：新增任何 API 调用前先 grep 源码；AGENTS.md 第 3 条已明确。

## D9 — 切片不做创造模式物品栏，靠 `/g2 kit` 发装备

- **日期**：2026-12-04
- **决策**：不注册 `CreativeModeTab`，测试物品由命令发放。
- **理由**：26.2 的物品组注册路径尚未在本地源码中确认，为一个测试便利引入未知 API 不划算；`/give g2xmc:light_pistol` 同样可用。
- **影响**：正式版必须补物品栏分组，否则玩家在创造模式找不到物品。

## D10 — 技能在切片阶段默认解锁，技能点留给天赋树

- **日期**：2026-12-04
- **状态**：**已取代 → D26**（改解锁制后每一点都有去处，不再是纯计数）
- **决策**：`Characters` 的 `skills` 列表即"已解锁"，不走技能点消费；技能点只累计。
- **理由**：切片要先验证「按键 → 服务端校验 → 效果 → 冷却」链路，解锁逻辑会引入额外失败点。
- **影响**：M2 接天赋树时必须改成「已学技能集合」，否则点数经济是假的。

## D11 — 无自定义 HUD，反馈先用聊天栏

- **日期**：2026-12-04
- **状态**：**已取代 → D25**（Fabric 已有官方 HUD 注册 API，不需要 Mixin）
- **决策**：弹药、冷却、升级提示都走 `sendSystemMessage`。
- **理由**：26.2 的 HUD 层注册 API 与 1.21 差异较大，需单独查证；切片优先跑通玩法。
- **影响**：手感差，属已知缺口 1 号，下一步补。

## D12 — 尸变体改为独立实体（取代 D2）

- **日期**：2026-12-04
- **决策**：注册 `g2xmc:necromorph`（继承 `Zombie` 以复用渲染与基础 AI），变种/精英/来源存为 entity tag；不再用「原版怪 + 标签」。
- **理由**：新需求要求主动攻击所有原版生物、死亡转化、继承远程攻击，标签方案无法承载。继承 `Zombie` 而不是 `Monster`，是为了直接复用 `ZombieRenderer`，避免客户端渲染注册失败（无显示环境无法调试渲染）。
- **影响**：D2 作废。后续新增变种只加 `Variant` 分支，不加实体类型。

## D13 — 神印结构用区块加载事件放置，不用 Jigsaw

- **日期**：2026-12-04
- **状态**：**已取代 → D21**（已改为原版 Jigsaw + NBT 模板，最终由 D21 定案）
- **决策**：`ServerChunkEvents.CHUNK_LOAD` 里按区块坐标哈希 + 稀有度放置神印平台。
- **理由**：Jigsaw 需要结构 NBT 模板与 worldgen JSON，切片阶段无法验证；事件放置能在三个维度生效且可测试。
- **影响**：结构不会参与原版 `/locate structure`，也不会被结构地形适配。正式版应替换为 Feature/Jigsaw，`MarkerStructures.build()` 可原样复用。

## D14 — 转化用事件驱动，不做实体扫描

- **日期**：2026-12-04
- **决策**：死亡时查 `MarkerRegistry`（内存中的已激活神印坐标集合），不遍历世界找方块。
- **理由**：转化是低频事件，但世界扫描是高频开销；BlockEntity 在加载/移除时维护集合，查询是 O(神印数)。
- **影响**：区块卸载后神印不在集合里（BE 被移除），远处生物死亡不会转化——符合「玩家在附近才生效」的设计预期。

## D15 — 尸变体按来源分族，而非单一实体

- **日期**：2026-12-04
- **决策**：注册 5 个实体类型（zombie / skeleton / spider / creeper / enderman），共享 `Necromorphs` 逻辑。
- **理由**：26.2 的渲染器与实体类型绑定，单类型无法在运行时切换模型；分族还能免费继承原版 AI（射箭、自爆、瞬移）。
- **影响**：新增来源生物要加一个实体类型 + 一个渲染器；转化上限统计改用 `NecromorphMob` 接口。

## D16 — 神印召唤成功/失败分开计时

- **日期**：2026-12-04
- **决策**：成功召唤 → 20–60 分钟随机；无人靠近或达上限 → 1 分钟。
- **理由**：统一长冷却会让"玩家刚靠近"白等 20 分钟；统一短冷却会被刷精英。
- **影响**：`summonAtMarker` 必须返回布尔值；`MarkerBlockEntity.summon_timer` 存秒数，随区块保存。

## D17 — 实体皮肤由原版 UV 重上色生成

- **日期**：2026-12-04
- **决策**：读取原版 zombie/skeleton/spider/creeper/enderman 贴图，按亮度映射到自定义 5 色板，生成 5 张异化皮肤。
- **理由**：手写 64×64 UV 分区极易错位（第一版就错位，皮肤发白）。
- **影响**：**这是衍生资源**，正式发布前应替换为原创美术，避免版权问题。

## D18 — 程序化附加肢体方案作废，模型交外部制作

- **日期**：2026-12-04
- **决策**：删除 `NecromorphArmLayer`/`NecromorphArmModel`，不再用代码拼附加几何体。
- **理由**：26.2 的层渲染需要自己处理骨骼锚点与旋转方向，两次迭代都出现朝向错误；且附加体挂在原版身体上，玩家会误认为原版生物被改。
- **影响**：在自定义模型到位前，尸变体只靠皮肤区分。模型由美术在 Blender 完成后回灌。

## D19 — 模型导出以运行时烘焙数据为准

- **日期**：2026-12-04
- **决策**：客户端加 `G2XMC_EXPORT=1` 钩子，dump `EntityModelSet.bakeLayer` 的部件树为 JSON，再转 OBJ / Blender 骨架。
- **理由**：原版生物模型是代码生成的，资源包内没有可导出的模型文件；烘焙结果是唯一权威数据（含真实枢轴/立方体）。
- **影响**：升级 Minecraft 版本后需重跑导出；骨骼名必须与部件名一致，否则回灌时对不上。

## D20 — 仓库规范化约定

- **日期**：2026-12-05
- **决策**：默认分支 `main`；CI 分两条（build 必须绿，gametest 单独跑）；许可证沿用 `All-Rights-Reserved`；文档索引固定在 `docs/README.md`。
- **理由**：mod 仓库要能被外部贡献者一眼看懂；GameTest 需要下载完整游戏，单独 workflow 避免拖慢每个 PR 的基础构建。
- **影响**：徽章里的 `OWNER/REPO` 需替换为真实地址；公开前必须处理衍生贴图版权（D17）。

## D21 — 神印改用原版 Jigsaw + NBT 模板（取代 D13）

- **日期**：2026-12-05
- **决策**：三个维度的神印结构 JSON 改为 `minecraft:jigsaw`，起始池 `g2xmc:marker/start` 指向 7×4×7 的 NBT 模板 `g2xmc:marker/marker`；`size: 1`（单片段，暂不做连接件扩增）；`terrain_adaptation: beard_thin`。D13 的「自定义 `StructureType` + 程序化片段」停止使用。
- **理由**：D13 的程序化片段虽然能跑，但不贴合地形、内容写死在代码里（改布局要改 Java）、也无法复用原版的结构放置/战利品/方块实体链路。Jigsaw + 模板是原版标准路径，改布局只改数据。
- **关键约束（踩过）**：`size` 必须 ≥ 1。`JigsawPlacement.addPieces` 只在 `if (maxDepth > 0)` 内部执行 `pieces.forEach(builder::addPiece)`，`size: 0` 会得到「生成点存在但 `StructureStart` 为空」，表现为启动无报错、`/locate` 搜满半径找不到。
- **影响**：模板是二进制 NBT，因此用 `tools/structures/gen_marker_template.py`（仅标准库）生成并入库，保证可审查、可重生成；数据包只认 `.nbt`，`.snbt` 仅用于 dev 的测试结构目录。下界不能投影到 `WORLD_SURFACE_WG`（那是基岩顶），改用 `start_height.absolute = 33`。`MarkerStructure` 已无数据引用（D23 已清理）。

## D22 — 主世界神印只落在陆地群系（自有标签 `#g2xmc:marker_land`）

- **日期**：2026-12-05
- **决策**：`marker_overworld` 的 `biomes` 由 `#minecraft:is_overworld` 改为自有标签 `data/g2xmc/tags/worldgen/biome/marker_land.json`（6 个原版陆地类别标签 + 14 个点名群系，共 40 个群系）。刻意排除 9 个海洋、2 个河流、3 个洞穴群系与 `deep_dark`。
- **理由**：`#minecraft:is_overworld` 把全部海洋与河流也算作"主世界"，神印因此会生成在海底；海底神印的刷怪笼与守卫无法正常接敌，观感上也不像"地表遗迹"。洞穴群系不是地表群系，结构起点又投影到 `WORLD_SURFACE_WG`，被选中时会得到错位的落点。
- **为什么不写代码**：这是纯数据约束，原版结构都走 `biomes` 字段；写 Mixin 去改 `Structure.checkBiome` 属于侵入且更难验证。
- **维护约束**：标签里用 `#minecraft:is_forest` 这类组合标签而非逐条枚举，原版给这些类别新增群系时自动覆盖；若日后新增海洋类群系，需要确认它没被某个组合标签带进来。
- **验证方式**：JSON 单测锁定标签引用并禁止水体/洞穴条目；GameTest 用加载后的注册表断言 11 个水体群系被拒、plains/forest/beach/savanna 被接受。断言写成 `helper.assertTrue`，失败原因进测试报告。

## D23 — 调试/测试路径复用 worldgen 模板，程序化结构退场

- **日期**：2026-12-05
- **决策**：删除 `MarkerStructure` + `G2Structures`（`g2xmc:marker` 的 `StructureType` / `StructurePieceType`）；`MarkerStructures.build` 改为从 `StructureTemplateManager` 取 `g2xmc:marker/marker` 并 `placeInWorld`，`origin = center.below().offset(-3, 0, -3)`（柱心位于模板局部 `(3, 1..3, 3)`）。
- **理由**：`/g2 marker`、dev demo、3 个转化 GameTest 原来自带一套手写布局，与模板只是「长得像」：刷怪笼是原版 `minecraft:spawner`（`setEntityId` 只能刷基础尸变体），箱子是手填物品而非战利品表。两套布局迟早会分叉，且调试时看到的东西不能代表真实生成。删掉程序化结构后，`g2xmc:marker` 这个 id 也不再被任何结构或数据引用。
- **代价**：调试命令不再「先清空基座上方 5 格」，在山地就地执行 `/g2 marker` 可能被地形埋住——这与 worldgen 的行为一致（worldgen 靠 `beard_thin` 贴合），可接受。
- **验证**：GameTest 断言构建器输出为 49 基座 / 3 核心 / 2 `necro_spawner` / 1 箱，且箱子保有战利品表；真实世界 `forceload` 后离线解析确认 worldgen 与调试路径布局一致。

## D24 — 模板必须显式写入空气，否则平台内会残留植被

- **日期**：2026-12-05
- **决策**：`gen_marker_template.py` 在 7×3×7 的平台体积内、除结构方块外的全部位置写入 `minecraft:air`（141 条），模板方块数 55 → 196。
- **理由**：`StructureTemplate.placeInWorld` 只会处理模板里列出的方块，没列出的位置原样保留。实测白桦林样本的平台内残留 4 个 `birch_leaves`、另一处残留 `wildflowers`——树叶直接长在神印柱里。原版结构模板同样靠空气条目清场，缺失是生成器的疏漏而非设计取舍。
- **代价**：模板体积从 178 B 增到 722 B；放置时会清掉坡地上高于基座的地形（形成切面），与 `beard_thin` 只向下填充的行为叠加后，坡地边缘仍可能悬空（实测 8 处中 2 处，最大为单角 5 格）。
- **验证**：单测 `footprintAboveThePlatformIsClearedToAir`（角落为空气、空气 141 条、柱心仍是 `g2xmc:marker`）；真实世界 3 个新样本（含 `dark_forest`）`volume_hard=0`，旧模板的白桦林样本仍是 4。
- **未决（已关闭）**：是否把主世界 `terrain_adaptation` 从 `beard_thin` 换成 `beard_box` 以消除边缘悬空 —— 已做 A/B 并否决，见 **D31**。

## D25 — HUD 走 Fabric HUD API，不写 Mixin（取代 D11）

- **日期**：2026-12-05
- **决策**：弹药行与技能冷却行用 `HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, ...)` 注册 `HudElement`，绘制全部经 `GuiGraphics`；冷却秒数由服务端 `SkillCooldownPayload` 下发。提交 `c45136b`。
- **理由**：AGENTS §4 要求 Fabric 优先。26.2 的 Fabric API 已提供 `net.fabricmc.fabric.api.client.rendering.v1.hud`，无需 Mixin 注入原版 `Hud` 的渲染循环；而 26.2 恰好拆分过 `Gui`/`Hud` 类，Mixin 目标比 API 更易随版本失效。
- **影响**：HUD 代码只存在于 `src/client/java`（AGENTS §5/§6）；新增一行 HUD 只需再加一个 `HudElement`，不触碰原版类。客户端不自行推算冷却，避免与服务端计时漂移。

## D26 — 技能改为技能点解锁（取代 D10）

- **日期**：2026-12-05
- **决策**：技能默认锁定；`SkillProgression.unlock` 校验「归属 + 已解锁 + 有点数」后扣 1 点并永久解锁，入口 `/g2 skill unlock <id>`；新角色初始 2 点，正好解锁本命两个技能。提交 `2a41569`。
- **理由**：D10 把技能点留成纯计数，成长与技能没有打通，升级获得的点数没有去处，等于点数经济是假的。改为解锁制后每一级都有即时收益；初始 2 点避免新角色开局无技能可用。
- **影响**：`CharacterState.skillLevel(id) > 0` 是唯一的「已解锁」判据，施法前由服务端拦截并提示解锁命令（`SkillExecutor`）；`ALREADY_UNLOCKED` 与 `NO_POINTS` 分别返回，重复解锁不扣点（GameTest `skill_unlock_spends_one_point` 覆盖）。

## D27 — 26.2 物品必须有 `assets/g2xmc/items/<id>.json` 模型定义

- **日期**：2026-12-05
- **决策**：12 个物品各自补一份 `assets/g2xmc/items/<id>.json`（物品定义，指向 `models/item/<id>`），与既有 `models/item/<id>.json` 并存；CI 增加一致性校验，缺一个就构建失败。提交 `5a16e0c` + `4fc170a`。
- **理由**：26.2 起客户端从 `items/` 下的定义文件解析物品模型，只有 `models/item/` 时找不到定义，物品渲染成紫黑「缺模型」方块。这是实测症状——曾被误判为资源没被打进 jar，那是另一个真问题，但不是这个症状的主因。
- **影响**：新增物品必须同时提交 `models/` 与 `items/` 两处，否则 CI 直接失败（`ItemResourcesTest` 守卫）；`models/` 只负责几何与贴图引用。

## D28 — 弹药铸造机用右键交互，不做 GUI/配方

- **日期**：2026-12-05
- **决策**：`g2xmc:ammo_press` 手持 3 份弹药原料右键 → 产出 6 发轻型弹药（`SCRAP_COST = 3` / `AMMO_YIELD = 6`），无 GUI、不接配方系统。提交 `834775d`。
- **理由**：切片目标是打通「捡废料 → 造弹 → 开枪」闭环。GUI 需要菜单类型注册与容器同步，是 M3 完整工作方块的工作量；右键交互能立刻验证经济链路。
- **影响**：正式版若改 GUI，`AmmoPressBlock.press` 的业务逻辑可原样搬进 `BlockEntity`；在此之前 `/g2 kit` 仍是备用发放路径。

## D29 — 角色档案下发客户端（`profile_sync`）

- **日期**：2026-12-05
- **决策**：服务端在登录、切换角色、解锁技能后发 `ProfileSyncPayload(active, unlockedSkills)`，客户端 `ClientProfile` 只读镜像；HUD 不再假定默认角色。提交 `588d5a5`。
- **理由**：HUD 要知道「当前角色」和「哪些技能已解锁」才能显示正确的技能行，而按 AGENTS §5 客户端不得自行读取存档或被当作权威数据源，只能渲染服务端下发的状态。
- **影响**：新增「客户端可见」的档案字段时必须同步改 payload 类型与 `ProfileSync.send` 的调用点；客户端不得把镜像写回服务端。

## D30 — 神印柱只有最底层方块驱动计时

- **日期**：2026-12-05
- **决策**：`MarkerBlockEntity.isCore` 定义为「下方不是 `g2xmc:marker`」；只有核心块执行守卫生成与召唤计时，柱体上方两块为纯装饰。提交 `588d5a5`。
- **理由**：3 格高的柱子每格都带 BlockEntity，不判定的话一根柱子会跑 3 份计时器与 3 次守卫 roll（表现为每个周期召 3 只精英）。用「下方是否同类方块」判定不需要额外的方块状态字段，模板与调试路径都不必区分。
- **影响**：模板若把核心挪到柱体中段或顶部，判定即失效——布局变更必须保证核心在最底层（`MarkerTemplateTest` 已锁定柱心在局部 `(3, 1..3, 3)`）。注意 `CHANGELOG` 早期写作「顶部核心」，实为最底层。

## D31 — `terrain_adaptation` 保持 `beard_thin`，否决 `beard_box`

- **日期**：2026-12-05
- **决策**：三个维度的神印结构继续用 `beard_thin`，并用单测锁定；不再尝试 `beard_box`。提交 `95ab486`。
- **理由（源码判据）**：`Beardifier.compute`（`.dev-sources/.../Beardifier.java:133`）中 `BEARD_THIN` 取 `dy = blockY - groundY`，`BEARD_BOX` 取 `dy = |blockY - groundY|`；核 `exp(-d²/16)` 关于 y 对称，`value` 因子两者共用同一个 `dyToGround`，因此**地面及以下的密度贡献逐位相同**。悬空发生在基座以下，box 在结构上无法补；唯一差异在平台上方：box 的挖空强度是 thin 的 3–4 倍（`-0.188` vs `-0.051`），会削掉更多周边地表与植被。
- **实测**：固定种子 `g2xmc-marker-ab` 的 8 个落点，`spread=0`（49 根基座柱各自贴地），平台外 1/2/4 格环落差 `0.0`（1 处 `1.0`）。原版所有地表结构（村庄、前哨、沼泽小屋、搁浅沉船、废墟）都用 `beard_thin`，`beard_box` 仅远古城市一例。
- **影响**：残余边缘悬空（上一世界 8 处中 2 处，落差 2 与 5）不再通过 terrain_adaptation 解决。若必须消除，只剩「模板向下加 1–3 层地基裙边」一条路，且平地落点也会多出一圈可见基座 → 观感决策，留待 owner。
- **验证**：`MarkerStructureJsonTest.markerKeepsBeardThinTerrainAdaptation`（3 维度参数化）；反向改成 `beard_box` 会以 `expected: <beard_thin> but was: <beard_box>` 精确失败。

## D32 — 首领血条绑定实体生命周期事件，不绑定实例

- **日期**：2026-12-05
- **决策**：`BossBars` 通过 Fabric 官方的 `ServerEntityEvents.ENTITY_LOAD` / `ENTITY_UNLOAD` 维护跟踪集合：载入时若实体带 `g2_boss` 标签就重建跟踪并立即 `update`，卸载时同时清 `TRACKED` 与 `BARS`；`tick` 的清扫改为调用 `remove(uuid)`；`update` 遍历 `bar.getPlayers()` 副本剔除「跨维度或超 48 格」的观众。
- **理由**：血条原来绑定在 `makeBoss` 时的实体实例上。区块重载/服务器重启后实体由 NBT 重建，标签在而跟踪表不在，血条永久消失（这是 12-04 记录的已知缺口）；区块卸载走 `Entity#setRemoved(UNLOADED_TO_CHUNK)`（`PersistentEntitySectionManager.java:224`）而**不调用** `Entity#remove`，所以 `NecromorphEntity.remove` 里的清理永远不会触发，血条会冻结在玩家屏幕上。这两个方向都不是「多调一次 update」能修的，必须把归属挂到 load/unload 事件上。
- **为什么不写 Mixin**：Fabric API 已提供这两个事件，AGENTS §4 要求 API 优先；事件同时覆盖世界生成、刷怪、转化、维度切换等所有入口，比在每个实体类里手写跟踪更不易漏。
- **影响**：新增首领来源只要打 `g2_boss` 标签即可获得血条，不必在实体类里再调 `track`（`makeBoss` 中的调用保留，用于「生成后立刻可见」）；`NecromorphEntity.remove` 的清理留作幂等兜底。客户端零改动，仍然只接收原版 BossEvent 包。
- **验证**：GameTest `bossBarComesBackAfterChunkReload`（UNLOAD 清条 → LOAD 重建并重新显示给 48 格内玩家）与 `bossBarIsDroppedWhenTheBossDies`（骷髅体首领 `discard` 后由 tick 清扫清条）。反向验证：注释掉 `BossBars.init()` 后前者在「bar survived the unload」断言处失败。

## D33 — 神印改为「核心 + 侧翼」多片段 Jigsaw，侧翼用战利品箱而非 vault

- **日期**：2026-12-05
- **决策**：神印从单片段改为「核心 + 侧翼」两层 Jigsaw：核心（7×4×7）在 `(0,1,3)` / `(6,1,3)` 各挂一个 `g2xmc:marker/side` 连接件，侧翼（4×3×5）两种变体从 `g2xmc:marker/side` 池抽取，结构 `size: 1 → 2`。调试与测试路径改用 `JigsawPlacement.generateJigsaw`，锚点为核心模板 `(3,0,3)` 的 `g2xmc:marker/root` 连接件。
- **理由**：单片段神印只有「平台 + 柱 + 两个刷怪笼」，搜刮与遭遇密度都不够，而多片段 Jigsaw 正是原版表达「主殿 + 侧室」的标准做法。用连接件而不是把侧室写进同一张模板，是因为侧室要随机出现在不同方位、并在两种变体里随机——模板做不到，池可以。
- **为什么侧翼的 `target` 必须是 `minecraft:empty`**：`JigsawBlock.canAttach` 只校验 `source.target == target.name`，不反向校验。侧翼若把自己的 target 也设为 `g2xmc:marker/side`，depth 2 内它就会在自己身上再长一层侧翼；指向 `minecraft:empty` 后池解析为空，链式生长自然终止。
- **为什么不用 `minecraft:vault`**：vault 需要试炼钥匙才能开启，本 mod 目前没有这类物品，放进去等于给玩家一个打不开的奖励。改用战利品箱（`chests/stronghold_corridor`）承担「宝库变体」的意图；等钥匙系统落地再换回 vault 只需改模板 NBT。
- **关键约束（踩过）**：`StructurePoolElement.getGroundLevelDelta()` 在 26.2 返回 **1**，`JigsawPlacement` 据此把整段下移一格。因此调试路径的锚点必须放在**柱底**（`center`）而不是基座层（`center.below()`），否则基座会埋进地里一格。
- **影响**：`size` 与 `MarkerStructures.MAX_DEPTH` 必须同步（单测已锁）；核心模板 `(3,0,3)` 被锚点占用，其 `final_state` 必须写回 `g2xmc:marker_base` 才不会在平台上留洞；侧翼的 `final_state` 一律为 air，兼作开口清场。要「四向侧翼」只需在核心另外两条边各加一个连接件，池不用改。
- **验证**：种子 `g2xmc-wings` 实测 3 处，每处 111 个基座（49 + 31 + 31）、3 柱、3–4 刷怪笼、1–3 箱、**残留 jigsaw 0 个**；`tools/render_site.py` 渲染三处确认侧翼与基座同层贴地。单测 `MarkerTemplateTest`（连接件 NBT / final_state / 侧翼不可再生长 / 模板坐标唯一）与 GameTest `markerBuilderPlacesTheWorldgenTemplate`（侧翼存在、jigsaw 全部解析）共同守护。

## D34 — 服务器级静态表显式清空，冷却在登录时补发

- **日期**：2026-12-05
- **决策**：新增 `ServerState.init()`，监听 Fabric 的 `ServerLifecycleEvents.SERVER_STOPPED`（`MinecraftServer#stopServer` 的 TAIL），在其中清空三张服务器级静态表——`MarkerRegistry`、`BossBars`（含 `TRACKED`）、`SkillExecutor` 冷却表——并打一行带计数的 INFO；另在 `G2Events` 的 JOIN 里、`ProfileSync.send` 之后调用 `SkillExecutor.syncCooldowns(player)`，把仍在冷却的技能剩余 tick 补发客户端。
- **理由（已证实的缺口）**：`SkillExecutor.COOLDOWNS` 以玩家 UUID 为键，只在施法成功时写入，**全仓库没有任何移除路径**（不断线清、不随存档结束清）。客户端 `SkillCooldownState` 每次连接都是空表且从不查询服务端，于是在冷却内重连会看到绿色「就绪」，施法却被服务端以「冷却中」拒绝；同一 JVM 换一个存档，新世界还会继承上一个世界最长 20 秒的冷却。
- **被实测否证的部分**：原本的假设是「关服不调用 `BlockEntity#setRemoved`，印记表会跨存档泄漏，导致新世界在旧坐标触发转化」。源码上 `ServerLevel#unload` 确实是唯一会走到 `clearAllBlockEntities` → `setRemoved` 的路径，而它的唯一调用者是 `ChunkMap` 的卸载队列；但实测关服时该队列确实被处理了——dev server 放 1 个印记（外加世界自带自然印记），日志为 10 次 register 对 10 次 unregister、`dropped 0 markers`；带 `g2_boss` 标签召唤的尸变体同样在实体卸载路径上被清（`dropped 0 boss bars`）。因此印记与血条不存在实质性泄漏，`ServerState` 对这两张表只是**显式声明生命周期**，不宣称修掉了不存在的 bug。
- **为什么不改成按 server 实例键控/弱引用**：那样每次查询都要传 server 上下文（`MarkerRegistry.isWithinActive` 的调用点全部变形），且回收时机取决于 GC；显式生命周期事件可测、可观测，也更容易在没有卸载路径时兜住。
- **影响**：以后新增服务器级静态表必须在这里登记清空；关服日志会输出 `dropped N markers, N boss bars, N skill cooldown holders`，可直接用来验证钩子是否触发。`syncCooldowns` 的发送时机与既有 `ProfileSync.send` 相同（D29），不新增包类型。
- **验证**：4 项 GameTest——`markerStateDoesNotOutliveTheServer`（注册 → 转化成功 → reset → 不再转化）、`bossBarStateDoesNotOutliveTheServer`、`skillCooldownsDoNotOutliveTheServer`、`joinResyncsLiveCooldowns`（空集合 / 冷却项带正 tick / 就绪项不入列）。反向验证：把 `reset` 的三行改成 `= 0`，前三条分别精确失败。实机：`runServer` + RCON `setblock`、`summon`、`/stop` 走真实关服路径，计数与临时 register/unregister 探针一致（探针已移除）。
- **未覆盖**：`syncCooldowns` 的调用点（JOIN 钩子内那一行）没有自动化测试，只断言了「该发什么」；客户端收到后的 HUD 表现仍需显示会话目视。

## D35 — 神印召唤计时以秒为单位，每 20 tick 折算一秒

- **日期**：2026-12-05
- **决策**：召唤计时抽成纯类 `world/SummonClock`（秒 + 亚秒 tick 计数），`MarkerBlockEntity#tick()` 每 tick 调用一次，但**每 20 tick 才让秒数减一**；过期只在命中零的那一次返回 true，直到 `reset` 才可再次触发。存档键仍是 `summon_timer`，单位仍是秒。
- **理由（已证实的缺陷）**：`MarkerBlockEntity` 原先是 `if (--secondsUntilSummon > 0) return;`，而 BlockEntity 的 `tick()` 每游戏刻调用一次（`MarkerBlock#getTicker`）。设计文档与 D16 的「成功 20–60 分钟、失败 1 分钟」因此快了 20 倍：1200「秒」实际 60 秒，60「秒」实际 3 秒。纯函数 `MarkerCooldowns.nextDelaySeconds` 是对的，单测也全绿——错在**消费方**把 tick 当秒，这类「规则对、单位错」的缺陷只有驱动真实 `tick()` 才暴露。
- **为什么不改成以 tick 存盘**：设计文档（`docs/详细设计-神印与转化-v0.1.md`）与 D16/D30 都把 `summon_timer` 定义为秒，且数值 1200/60 直接对应分钟级区间；改成 tick 会让既有存档的 1200 变成 60 秒（反而更慢 20 倍的反向迁移），还要写迁移逻辑。
- **影响**：亚秒余量不入存档，区块重载最多提前/推迟 1 秒；`SummonClock` 不依赖 Minecraft 类，可纯单测；新增召唤节奏相关改动只需改这个类和 `MarkerCooldowns`。
- **验证**：单测 `SummonClockTest` 5 项（19/20/40 tick 边界、1 分钟 = 1200 tick、20 分钟 = 24000 tick 且只触发一次、过期不重复触发、reset 丢弃亚秒余量）；GameTest `markerSummonTimerAdvancesInSecondsNotTicks` 驱动真实 `MarkerBlockEntity#tick()`，断言 19 tick 不减、20 tick 减 1、40 tick 减 2。反向验证：把 `SummonClock#tick()` 的 `ticksUntilNextSecond` 门槛去掉（每 tick 减秒）→ 该 GameTest 在「19 tick 就掉了一秒」处精确失败。

## D36 — 技能与武器改为 JSON 定义表，数值按原作表等比例换算

- **日期**：2026-12-05
- **决策**：把技能与武器的定义从 Java 抽到 `src/main/resources/data/g2xmc/gameplay/*.json`，由 `dev.g2xmc.data.GameplayData` 在初始化时一次性加载（惰性单例 + `init()` fail-fast，schema 校验，不可变 Map）。`GunItem` 只持有 `weaponId`，全部数值从 `WeaponDefinition` 读；`Skills` / `Characters` 从 `SkillDefinition` 构建但保持 `Def` / `of()` / `all()` / `magazine()` 签名不变。数值采用**以现有 `light_pistol` 为锚点的等比例换算**，而不是沿用硬编码常量，也不是直接照搬 UE 原值。
- **理由（授权与事实基础）**：owner 要求「技能更加还原原版 G2 的角色」「武器从物品中独立出来」，随后确认「按默认口径做」并纠正「数值我不是说了要用比例转换的吗」。16:20 一轮因 `docs/PLAN.md` 仍是 placeholder（AGENTS §0 禁止未授权玩法代码）且原作数值被误判为「未解码」而停手；本轮先在 PLAN.md §2–§6 完成授权登记，再从 UAssetAPI dump 的 `Exports[0].Table.Data`（而非只有标签的 `Exports[0].Data`）解出 `Table_gun_data` 10 行 × 40 字段、`table_spell_data` 123 行、`table_skill_CD` 6 行，才具备还原依据。
- **换算口径**：锚点 `light_pistol`（6.0 伤害 / 32 格 / 12 发 / 30t 换弹 / 6t 射速）对应原作 row 1（375 / 1600 / 12 / 2.5s / 0.2s）；`mc = 锚点_mc × (原作 / 锚点原作)`，系数 damage 0.016、range 0.02、reload 12、fire 30，计数 1:1，1 s = 20 tick。UE 与 Minecraft 量纲不同，直接抄原值没有意义；以锚点取比例既保留原作枪与枪之间的强弱关系，又让可玩物品数值不变。tick 值统一 **half-up（`Math.round`）** 并写进 `weapons.json#conversion.rounding`：初版用向偶取整（4.5→4）与守护公式的单测冲突，首次 `build` 精确失败于 `ar fire rate ticks ==> expected: <5> but was: <4>`，统一后 `ar/rf/lmg/revolve` 为 5/23/5/5。
- **刻意不做的部分（避免臆造）**：`table_skill_CD` 没有可读的 `character_type` 列，无法把任何一行对应到具体技能，因此 4 个运行时冷却保持 160/120/400/200，只把 6 档秒数的 ×20 tick 换算作为溯源登记；原作效果逻辑在蓝图字节码里、未解码，`spread` / `noise` 也没有运行时通道，均沿用锚点值。9 把枪只交定义表、不注册为物品（M1 计划书「先 3 种」），技能组不改 3+2 布局（会动存档 / 键位 / 既有测试），模型与动画按 owner 要求暂缓。
- **为什么不引入第三方库 / Mixin / datapack 热重载**：Gson 2.14.0 已在 Minecraft 的 compileClasspath 上，纯 JDK 即可解析；数据层不引用任何 Minecraft 类，因此可脱离游戏引导做单测。热重载会牵扯注册表冻结（AGENTS §7）与客户端 / 服务端一致性，超出本里程碑范围，作为已知限制记录。
- **影响**：以后调武器 / 技能数值只改 JSON；新增定义必须同时补 `GameplayDataTest` 的溯源与引用断言。`G2xmc.onInitialize()` 首行 `GameplayData.init()` 保证表损坏时启动即失败，而不是运行到第一次开枪才炸。HUD、命令、网络包未改动；`SliceGameTest.itemsAreRegistered` 增加一条断言，验证物品容量与默认 stack 组件均取自武器定义，GameTest 总数仍为 22。
- **验证**：`./gradlew build` ✅ 46/46 单测（新增 `GameplayDataTest` 10 项：schema 完整性、9 行溯源值、比例公式逐行重算、锚点回算、引用一致性、`SkillExecutor` 4 个 case 与 JSON 集合相等、CD ×20 换算、运行时冷却不变）；`./gradlew runGameTest` ✅ 22/22。反向验证：把 `conversion.coefficients.damage` 0.016→0.017、`light_pistol.mc.damage` 6.0→6.5，`anchorRoundTripsToTheOriginalRuntimeValues` 与 `conversionFormulaReproducesEveryDerivedValue` 精确失败（`expected 6.0 but was 6.5`、`expected 6.375 but was 6.5`），恢复后全绿。另把 `G2Items` 的默认弹匣组件硬编码为 11 → `itemsAreRegistered` 精确失败于 `default magazine component must match the weapon definition`，确认新增的运行时断言非空转。
- **未覆盖**：定义表不支持 datapack 覆盖 / 热重载；其余 8 把枪的定义未接入运行时；原作技能效果逻辑与 3+2 技能组布局未还原。

## D37 — 技能冷却的客户端镜像按游戏刻计数，不按墙钟

- **日期**：2026-12-05
- **决策**：新增纯 record `skill/CooldownClock`（剩余 tick、秒数**向上取整**、过期后保持 0），服务端 `SkillExecutor` 的「冷却中」消息与 `remainingCooldowns` 改用它换算；客户端 `SkillCooldownState` 从「记录到期毫秒」改为「持 `CooldownClock` 并按**客户端 level tick** 递减」，由 `ClientTickEvents.END_LEVEL_TICK` 在 `level.tickRateManager().runsNormally()` 时驱动，并在 `ClientPlayConnectionEvents.DISCONNECT` 清空。
- **理由（已证实的缺陷）**：服务端冷却以 `Level#getGameTime()` 计量，客户端镜像却用 `System.currentTimeMillis()`。26.2 源码里三条链路都能证明两者不同步：`Minecraft#tick` 只在 `!this.pause` 时调用 `level.tick()`；`IntegratedServer#tickServer` 在 `paused` 时走 `tickPaused()`，不 tick 任何 level；`ClientLevel#tick` 与 `ServerLevel#tick` 都只在 `tickRateManager().runsNormally()` 时推进 gameTime。于是单人游戏按下 Esc 暂停期间，服务端冷却冻结而 HUD 的墙钟倒计时继续走——恢复后 HUD 显示绿色「就绪」，施法却被服务端以「冷却中」拒绝；系统时钟被校正（NTP / 手动改时间）会造成同样的偏差。
- **为什么不用「客户端 gameTime 差值」**：`ClientLevel#setTimeFromServer` 会把时间同步到服务端当前维度的 gameTime，而各维度时间独立，跨维度时可能倒退或前跳，差值会失真；自减计数只依赖「level tick 是否发生」，与时间同步无关。
- **为什么不用 `END_CLIENT_TICK`**：`Minecraft#tick` 在暂停菜单打开时仍会执行（`clientTickCount++`），只有 `ClientLevel#tick` 停止；`END_CLIENT_TICK` 由 `MinecraftMixin` 注入 `Minecraft#tick` 的 RETURN，暂停期间照样触发，会重新引入同样的错位。
- **影响**：以后客户端要镜像任何「服务端按 gameTime 计量」的计时器，都必须按 level tick 驱动，而不是墙钟或客户端 tick。`G2Hud` 无改动（`remainingSeconds(id)` 签名不变）；HUD 与服务端拒绝消息现在同为向上取整，不会出现「HUD 显示 0s 但仍被拒」。`SkillCooldownState.clear()` 让断线后的残留不会带进下一次连接（此前静态表只靠服务端 JOIN 补发覆盖）。
- **验证**：`./gradlew build` ✅ 52/52 单测（新增 `CooldownClockTest` 6 项：1 tick 仍显示 1 秒、向上取整边界、过期为 0、递减到 0 不变负、暂停不消耗、负数与溢出钳制）；`./gradlew runGameTest` ✅ 22/22。反向验证：把 `remainingSeconds()` 改成向下取整 → `oneRemainingTickStillShowsOneSecond`（`expected: <1> but was: <0>`）与 `secondsRoundUp`（`expected: <2> but was: <1>`）精确失败，恢复后全绿。
- **未覆盖**：客户端接线（`END_LEVEL_TICK` 驱动、`DISCONNECT` 清空）与 HUD 实际显示未经显示会话目视；GameTest 运行在逻辑服务端，无法驱动客户端 level tick，因此这一侧只有纯逻辑被单测覆盖。
