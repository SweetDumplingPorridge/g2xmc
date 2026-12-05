# DECISIONS

重要技术决策记录，格式：编号 / 日期 / 决策 / 理由 / 影响面。

---

## D1 — 切片阶段不接 Gun Core，自研 hitscan

- **日期**：2026-12-03
- **决策**：轻型手枪用自研 `GunItem` + `Hitscan` 实现，保留 `Hitscan.fire(player, damage, range, noise)` 作为唯一入口。
- **理由**：Gun Core 需要额外依赖 + 数据包 mfunc，切片阶段引入会把「能不能编译」变成「能不能配好第三方库」。原作本身是 hitscan，自研行为一致。
- **影响**：后续接 Gun Core 时只替换 `Hitscan` 内部，`GunItem` 的弹匣/换弹/冷却逻辑不变。**这是临时决策，不是最终架构。**

## D2 — 不新建实体类型

- **日期**：2026-12-03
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
- **决策**：`Characters` 的 `skills` 列表即"已解锁"，不走技能点消费；技能点只累计。
- **理由**：切片要先验证「按键 → 服务端校验 → 效果 → 冷却」链路，解锁逻辑会引入额外失败点。
- **影响**：M2 接天赋树时必须改成「已学技能集合」，否则点数经济是假的。

## D11 — 无自定义 HUD，反馈先用聊天栏

- **日期**：2026-12-04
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
- **影响**：模板是二进制 NBT，因此用 `tools/structures/gen_marker_template.py`（仅标准库）生成并入库，保证可审查、可重生成；数据包只认 `.nbt`，`.snbt` 仅用于 dev 的测试结构目录。下界不能投影到 `WORLD_SURFACE_WG`（那是基岩顶），改用 `start_height.absolute = 33`。`MarkerStructure` 已无数据引用，待清理。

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
- **未决**：是否把主世界 `terrain_adaptation` 从 `beard_thin` 换成 `beard_box` 以消除边缘悬空，需要先做 A/B 并确认下界/末地不受影响。
