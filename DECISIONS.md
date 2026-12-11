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
| [D7](#d7--护甲沿用原版铁质材料) | 2026-12-03 | 护甲沿用铁质材料 | 已取代 → D46 |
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
| [D38](#d38--删除未使用的-quality-数据组件) | 2026-12-05 | 删除未使用的 QUALITY 组件 | 有效 |
| [D39](#d39--战斗模式的交互白名单用方块类判断不走-block-tag) | 2026-12-05 | 战斗模式交互白名单 | 有效 |
| [D40](#d40--危险区域用显式-tick-计数而不是-gametime-截止时间) | 2026-12-05 | 危险区域用 tick 计数 | 有效 |
| [D41](#d41--角色定义入库六角色齐全但只写已解码字段) | 2026-12-05 | 角色定义入库 | 有效 |
| [D42](#d42--角色切换是服务端事务并退还已投入的技能点) | 2026-12-05 | 角色切换事务 | 有效 |
| [D43](#d43--天赋树只实现结构与裁决效果字段保持未解码) | 2026-12-05 | 天赋树只做结构 | 部分取代 → D45 |
| [D44](#d44--自定义护甲材质只改-asset-id不改数值v02-美术接入) | 2026-12-05 | 自定义护甲 asset + v0.2 美术 | 有效 |
| [D45](#d45--用-ue-mcp-派子代理解码原作数据天赋数值接入只映射有真实通道的属性) | 2026-12-05 | 解码原作数据 + 天赋数值接入 | 部分取代 → D46 |
| [D46](#d46--战斗形态--属性点装备化单维上限-282) | 2026-12-05 | 战斗形态 + 属性点（282） | 有效 |
| [D47](#d47--战斗态伤害接管事件改写不变量疼痛只延迟血肉部分) | 2026-12-06 | 战斗态伤害接管 + 疼痛口径 | 有效 |
| [D48](#d48--b4-审查修复护盾方向性硬直兜底回血声明) | 2026-12-06 | B4 审查修复与待裁口径 | 有效 |
| [D49](#d49--b5-操作层四个槽位主--副--近战切枪倒计时双散布开镜后坐回弹) | 2026-12-06 | B5 槽位 / 切枪 / 开镜 / 后坐 | 有效 |
| [D50](#d50--b5-翻滚与滑铲共用一条入口快速近战接上近战暴击通道) | 2026-12-06 | B5 翻滚滑铲 + 快速近战 | 有效 |
| [D51](#d51--战斗会话只有一个出口退出即清实体效果重复入战是空操作) | 2026-12-06 | 战斗会话单一出口 | 有效 |
| [D52](#d52--枪伤类别与穿甲解耦新增-g2_bullet-承载普通弹的类别) | 2026-12-06 | 枪伤类别与穿甲解耦 | 有效 |
| [D53](#d53--危险区域按维度归属不再共享一份全局列表) | 2026-12-06 | 危险区域按维度归属 | 有效 |
| [D54](#d54--切角色时用同一规则复核副武器槽放不下就拒绝切换) | 2026-12-06 | 切角色复核副武器 | 有效 |
| [D55](#d55--角色状态只有一个发布入口天赋自动节点按门槛幂等授予) | 2026-12-06 | 状态发布入口 + 自动节点 | 有效 |
| [D56](#d56--未来-schema-的字段原样保留副武器在读档时归一化) | 2026-12-06 | 未来字段保留 + 副武器归一 | 有效 |
| [D57](#d57--经济用点数而不是物品备弹挂在枪上技能退款按实付) | 2026-12-06 | 经济点数化 + 备弹 + 退款 | 有效 |
| [D58](#d58--存档根版本号必须显式写入) | 2026-12-06 | 存档根版本号显式写入 | 有效 |
| [D59](#d59--弹药走两级回收品--原料--备弹1-损失落在卸弹而不是换弹) | 2026-12-06 | 两级弹药 + 卸弹 1% | 有效 |
| [D60](#d60--物品目录的解码--生成分界与战利品按数值分档) | 2026-12-06 | 物品目录 + 战利品分档 | 有效 |
| [D61](#d61--物品文本套装价格改用构建表图标作为重绘参考部分取代-d60) | 2026-12-06 | 文本/套装/价格改用构建表 | 有效 |
| [D62](#d62--物品目录接入导出表价格口径以-d61-的倍率公式为准) | 2026-12-06 | 目录接入导出表 | 有效 |
| [D63](#d63--退弹按铸造比率折算修正-3-铸-6-退-5-的材料套利) | 2026-12-06 | 退弹按铸造比率折算 | 有效 |
| [D64](#d64--安全整改命令分权重进战斗不补资源报文边界与限流) | 2026-12-07 | 安全整改 SEC-01..06 | 有效 |
| [D65](#d65--安全整改第二轮调试-opt-in按子命令分权射击与控制分额度报文布局不变) | 2026-12-07 | 安全整改第二轮（PR #13 审查） | 有效 |
| [D67](#d67--战斗态接管物品栏收枪是三态的开关) | 2026-12-07 | 战斗态接管物品栏（issue #22 D） | 有效 |
| [D68](#d68--issue-25-复审整改行动门集中工作簿预算codeql-覆盖客户端安全说明对齐代码) | 2026-12-08 | issue #25 复审整改 | 有效 |
| [D72](#d72--m0-状态归属先成文再开-m2世界级身份用-saveddata不复用既有注册表) | 2026-12-08 | M0 状态归属（营地前置） | 设计稿，未实现 |
| [D73](#d73--m2-内核落在-main-上结算协议进内核本身) | 2026-12-09 | M2 授权内核 + 结算协议 | 内核已实现，未接线 |
| [D74](#d74--issue-31-切片真实世界存档--可恢复结算--临时交互) | 2026-12-09 | issue #31 真实存档接线 | 已实现，付费入口关闭 |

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

- **状态**：**已取代 → D46**（护甲改为 G2 护甲系统，材质防御归零，外观走 D44 的 equipment asset）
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

## D38 — 删除未使用的 `QUALITY` 数据组件

- **日期**：2026-12-05
- **决策**：删除 `G2Components.QUALITY`（`g2xmc:quality`）。审查报告 §2.3 指出它注册后全仓库无任何读写。
- **理由**：注册表里挂一个永远没人读写的组件，会让后来的维护者误以为「品质系统已实现」。要么接进掉落/装备系统，要么删；本阶段还没有装备词条与品质数据（P4），所以选择删除，等品质系统落地时按需重建（届时 schema 会带真实取值范围与语义）。
- **影响**：没有存档能含该组件（从未写入），删除无迁移成本。若玩家手上有异常数据，未知组件会被忽略而不是导致解析失败。

## D39 — 战斗模式的交互白名单用方块类判断，不走 block tag

- **日期**：2026-12-05
- **决策**：`CombatInteractionPolicy` 用 `instanceof` 判定「器械」（拉杆、按钮、门、活板门、栅栏门、床），其余方块在战斗模式下拒绝右键与左键破坏。白名单写在 Java，不新增 block tag。
- **理由**：需要放行的是一组**行为语义**（无库存、无合成），`instanceof` 恰好表达这一点；block tag 需要新的数据文件、要随原版新增方块维护，且无法自动覆盖模组的同族方块。判断是纯函数，可单测。
- **实现约束**：Fabric 的 `UseBlockCallback`/`AttackBlockCallback` 在**旁观者检查之前**触发（见其 javadoc），因此代码自己判断 `GameType`，创造/旁观不受限制。
- **影响**：以后要放行新的方块族，只改 `CombatInteractionPolicy.isDevice`。**不复用该白名单判断「能否破坏」以外的语义**，避免把玩法规则混进方块分类。

## D40 — 危险区域用显式 tick 计数，而不是 `gameTime` 截止时间

- **日期**：2026-12-05
- **决策**：`DangerZones.Zone` 持有 `ticksRemaining`，由 `ServerTickEvents.END_SERVER_TICK` 每 tick 递减到 0 时结算；不再用 `level.getGameTime()` 的绝对截止时间。
- **理由（实测缺陷）**：初版用 `expiresAt = gameTime + 30`，GameTest 里**永远不结算**——GameTest 关卡不推进 `gameTime`，而服务端 tick 事件照常触发。这类「换个时钟就不动」的问题在真实客户端暂停时也会出现（D37 是同一族）。tick 计数与渲染单位一致，也更容易测试。
- **影响**：区域跨维度时按各自 level 的 tick 推进（`G2xmc` 遍历 `server.getAllLevels()`）；关服时随 `ServerState` 清空。以后新增「按时间推进」的战斗状态，优先用 tick 计数而非墙钟或 gameTime。

## D41 — 角色定义入库：六角色齐全，但只写已解码字段

- **日期**：2026-12-05
- **决策**：新增 `data/g2xmc/gameplay/characters.json`，收录原作全部六个角色（aya/mmj/nue/res/ten/yuk）。`Characters` 改为从数据层构建。技能伤害公式只写已解码的四条（`详细设计-属性与装备-v0.1.md` §2.2）；`ten`/`yuk` 标 `generic: true` 走文档给出的通用兜底公式，并在 `skillDamageKnown()` 里如实返回 UNKNOWN。
- **理由**：审查报告 §5.1 要求六个角色，但四个缺技能组与被动设计（PLAN §7 决策 10）。把定义补齐可以让切换、属性、天赋界面有目标，同时不给未解码内容编数值。
- **刻意不做**：`nue/res/ten/yuk` 的 `skills` 为空、`passive` 为 `*_unset`、中文显示名沿用 id。`CharacterDataTest` 锁定「不得臆造技能组」，`effectIsExplicitlyUndecoded` 同族断言锁定被动必须显式声明未定。
- **影响**：`PlayerProfile.ensureDefaults` 现在为六个角色建档；存档体积增加 4 个空 `CharacterState`。`Characters.of` 仍对未知 id 抛错（P0 已改），不静默回落。

## D42 — 角色切换是服务端事务，并退还已投入的技能点

- **日期**：2026-12-05
- **决策**：`CharacterSwitch.switchTo(player, id, allowInCombat)` 统一处理：校验角色存在 / 非当前角色 / 非战斗（除非显式允许）→ 计算目标角色已花技能点并退回 + 清空该角色技能等级 → 写 `active` → 重刷被动与六维 → 下发 `profile_sync`/`combat_sync`/`talent_sync`。`/g2 character set` 走 `allowInCombat = true`（管理员路径）。
- **理由**：`逻辑实现文档-v0.1.md` §5.1 明确「重置 skillLevels 并把已投入的技能点退回，否则换角色会亏点」。退回额**从已记录的等级反算**，不额外存计数器，因此对旧存档同样正确。
- **影响**：切换会重置目标角色的技能等级（这是设计语义，不是 bug）；测试 `switchingRefundsSpentSkillPoints` 同时断言「退回 2 点」与「等级归零」，防止把退点误实现成免费解锁。

## D43 — 天赋树只实现结构与裁决，效果字段保持未解码

- **状态**：**部分已被 D45 取代**。结构与裁决规则仍有效；「效果字段保持未解码」「33 条单级未标注」两点已被 D45 的解码结果推翻（`talents.json` 升到 schema 2，effect 已按原作数值填上，单级天赋与前置已逐行确定）。保留原文以便追溯。
- **日期**：2026-12-05
- **决策**：新增 `talents.json`（123 条，4 类 × 11 层，层 11 仅战斗/生存/辅助各 1 条），`TalentRules` 实现层解锁（每层 3 点）、`max_level`、51 点自动获得第 11 层节点；`TalentProgression` 做服务端裁决；`TalentScreen` + `talent_sync`/`talent_spend` 双包做界面。**每条天赋的 `effect` 全为 `null`**，界面明确显示「原作数值尚未解码」。
- **理由**：`table_spell_data` 的 `spell_gain_type_value_per_LV` 未解码（D36 同源结论），给 123 条编数值会直接违反「不臆造」。结构与点数经济是可验证的，先把这层做实，数值到位后只补 JSON。
- **刻意不做**：33 条「只有 1 级」的天赋**未标注是哪 33 条**（文档只给数量），因此全部保持 `max_level: 3`，并把这一点写进 `talents.json#source.rules.one_level_node_note` 与审查遗留项。
- **影响**：`CharacterState` 新增 `talents` 映射（与 `skills` 分开，两套点数互不干扰）。天赋消耗 `skillPoints`，**不消耗**六维属性点（`详细设计-属性与装备-v0.1.md` §3）。客户端界面为纯展示 + 点击请求，服务端每次重校验，篡改 UI 无法买未解锁节点。
- **验证**：`TalentRulesTest` 9 项（123 条结构、每层 3 条、层 11 分布、阈值 3/9/27/51、锁层、满级、点数、`effect` 必须为空）；GameTest 5 项（切换被动、战斗中拒绝、退点、扣点、锁层与满级）。


## D44 — 自定义护甲材质只改 asset id，不改数值；v0.2 美术接入

- **日期**：2026-12-05
- **决策**：野战三件套改用自建 `ArmorMaterial`（`G2Items.FIELD_MATERIAL`），其**全部数值字段复用 `ArmorMaterials.IRON`**，只把 `assetId` 换成 `g2xmc:field`；新增 `assets/g2xmc/equipment/field.json` 声明 `humanoid` 与 `humanoid_leggings` 两层，并把 `necromorph_arm`/`necromorph_growth` 明确记为「未被引用、等模型」。
- **理由（已证实的症状）**：26.2 的穿戴外观不走物品图标，而是 `Item#humanoidArmor` → `Equippable.assetId` → `assets/<ns>/equipment/<id>.json` → `textures/entity/equipment/<layer>/<id>.png`（`EquipmentClientInfo.Layer#getTextureLocation`）。此前 `ArmorMaterials.IRON` 的 `asset_id` 是 `minecraft:iron`，所以不论物品贴图画成什么样，**身上永远是原版铁甲**。这是 D7「护甲沿用铁质材料」留下的副作用，D7 的数值问题仍然有效，本条只解决外观。
- **为什么数值不动**：换数值等于在没有依据的情况下改平衡（原作装备数值未解码，P4 才做词条/套装）。只换 asset id 是可验证的最小改动。
- **影响**：以后新增自定义护甲外观，必须同时建 `equipment/<id>.json` + 两张 64×32 层贴图，否则静默回落原版。新增护甲后要确认 `Equippable` 组件真的带上了 asset id——`SliceGameTest.fieldArmourResolvesToOurEquipmentAsset` 同时断言材质和每件物品的 `EQUIPPABLE` 组件。
- **验证**：`ArtAssetTest`（8 张贴图存在性 + PNG 尺寸 + `equipment/field.json` 内容）；GameTest 断言 `assetId == g2xmc:field` 且三件物品的 `EQUIPPABLE.assetId` 一致。反向验证：把材质临时改回 `ArmorMaterials.IRON.assetId()` → 精确失败 `was minecraft:iron`；删掉 `ammo_press.png` → 单测精确失败 `missing merged texture`。两次均已恢复。
- **送达校验**：v0.2 的 8 张与原包 SHA-256 逐字节一致；合并前用 8×8 占用网格把 6 张实体/护甲贴图与原版 26.2 客户端贴图逐块比对（骷髅/蜘蛛/末影人/护甲腿部 0 处不符，爬行者 1 处为原版孤立像点），确认是按各自原版 UV 画的而非互相复制。


## D45 — 用 UE MCP 派子代理解码原作数据；天赋数值接入，只映射有真实通道的属性

- **状态**：**「只映射 5 个通道」部分已被 D46 取代**（8 大系统实现后，更多属性/词条通道生效）；解码结论与天赋接入仍然有效。
- **日期**：2026-12-05
- **决策**：接 owner 授权，用 codex 侧配置的 `unreal-bridge` MCP 数据源（本机 `D:/G2Depart_ModVersion`）派三个子代理并行解码天赋、配件、装备三类表，产物落到 `tools/gameplay/decoded/`（不参与运行时）。本轮把**天赋**接入运行时：`talents.json` 由解码结果生成（schema 2），`TalentModifiers` 只把 5 个有真实通道的效果键接到玩法，其余保留为数据。
- **为什么没用在线 MCP 会话**：`ue427 doctor` 报告的 editor pid 13188 已不存在、`\\.\pipe\UE427PuerTSMCP_G2ModSDK_*` 也不存在——`Saved/MCPPuerTSBridge/session.json`（19:09）是陈旧清单。为不启动 UE4.27 GUI（重副作用）而是直接用盘上已有的 UAssetAPI JSON dump，它们与编辑器读的是同一份资产。
- **解码结论（可复核）**：
  - `table_spell_data` 125 行 = **123 条真实天赋 + 2 条 SDK 探针**（row 124/125，ASCII 名与 "SDK talent data probe" 文案），生成器显式排除。
  - 效果规则：`value_per_level × 等级 = 该等级总加成`，负值为削减；解码方用原文描述里的 L1/L2/L3 数字反向验证 **75/75 命中**。
  - 61 行有数据驱动效果（40 纯数值 + 19 数值+脚本），**64 行效果在蓝图字节码**、数据侧无解 → 标 `script_driven: true` 且 `effects: []`，不编数值。
  - **33 条单级天赋**逐行确定（30 special + 121/122/123）；**6 条前置**（64→4、65→5、67→7、68→8、70→10、71→11，均需前置满 3 级）。
  - 顺带修正 3 处名称（#21/#107/#122；#122 原作是「河童」不是「河童」以外的「河城」）。
- **只映射有真实通道的属性**：`TalentModifiers.SUPPORTED` 仅含 `s01_movement_speed_gain`（→ MOVEMENT_SPEED）、`s13_melee_DMG_gain`（→ 近战）、`s12_shooting_DMG_gain`（→ 枪伤）、`s11_shooting_spread_gain`（→ 散布）、`s09_reloading_timer_gain`（→ 换弹）。63 个效果键里其余描述的是 MC 没有的 G2 系统（护盾/耐力/后坐/掉落率/隐蔽），映射过去等于发明机制，一律不接。`S19_ammo_max_gain` 也不接：弹匣容量写死在物品组件里且 HUD 无玩家上下文，需先改客户端同步。
- **影响**：`talents.json` schema 1→2（新增 description / prerequisite / script_driven / effects[]）；`TalentDefinition`、`TalentRules.prerequisiteMet`、`TalentProgression`（新增 `PREREQUISITE` 结果）、`Characters.applyStats`、`WeaponActions`、`TalentScreen`（tooltip 显示每级/当前数值与前置）随之更新。天赋加点后会立即重算属性，无需重登。
- **验证**：单测 **80** 项（`TalentRulesTest` 15 项：123 条结构、33 单级、59 有效果、64 纯脚本、6 前置、通道白名单、缩放钳制）；GameTest **40** 项（新增「解码效果真的到达属性」「未满足前置被拒」）。另写 `tools/gameplay/verify_spot_check.py` 独立复核原始 dump 与解码 JSON 的 10 项标量（不同实现，0 失败）。反向验证两条：禁用移速通道 → `0.11 -> 0.11` 精确失败；禁用前置检查 → `got SPENT` 精确失败。
- **未接入（本轮）**：配件（109 行已解码，8 槽真实为 laser/grip/**knife**/butt/mag/scope/muzzle/tripod，设计文档的「charm」不存在）、装备（1516 行已解码，666 件装备；**词条与套装在出货数据里全为空**，必须由 `table_gain_type_data` × `table_gain_type_random` 生成）。

## D46 — 战斗形态 + 属性点装备化（单维上限 282）

- **日期**：2026-12-05
- **授权**：owner 连续三份回执；计划正文见 `~/.commandcode/plans/combat-modality-plan-v6.md`（v2–v5 均作废）。
- **决策（口径）**：
  1. **双形态**：常规态 = 原版 MC；战斗态 = G2。进入战斗态冻结饥饿并快照为耐力上限
     （`属性上限 × (0.10 + 0.90 × hunger/20)`），关闭自然回血，只能持枪/近战；
     被动区分 `always` / `combat`。HP≤0 在战斗态进入**倒地**（无敌、禁开镜、副武器还击、10s 无人则死、可救）。
  2. **属性点**：装备给属性点，不再给护甲；**单维上限 282** =
     12 槽 × 16（红装最高单属性 192）+ 可分配 42（等级 40 + 初始 2）+ 强化 12×2×2（48）。
     `stats.json` 的每点是 `目标@282 / 282`，目标见计划 §2（伤害三维 ×2、生命 40、护甲 20、
     闪避/暴击 35%、换弹 ×0.7、移速 +20%、噪音 ×0.8）。`LevelCurve` 需补发初始 2 点。
  3. **伤害分层**：`护盾 → 闪避 → 覆盖比例拆分 → 护甲/血肉各按 1/eff(类型) 扣减 → 忍痛 → 倒地`。
     护盾承担的部分不触发闪避/免伤/忍痛；三类型远程/近战/法术分别由护盾/护甲/血肉擅长。
     原版 `ARMOR` 不再为玩家减伤，改用 `bypasses_armor` 接管自算。
  4. **护甲换算**：`coverage = 护甲值/20`、`eff = 1 + 韧性×0.05`（参数入 `armor.json`），
     锚点 = 皮革整套↔G2 灰色(LV_1)、下界合金整套↔G2 红色(LV_6)；容量池独立耐久、归零不消失、
     需修甲台/搜刮点/随军匠人修复；G2 独有装备（非护甲板）无耐久。
  5. **武器槽**：主武器 0–2、副武器固定 1 且必带、近战 1。副武器锁定：天子=双持转轮、
     射命丸文=照相机、其余轻/重手枪二选一。情有独钟可双持相同主武器（备弹独立）或两把不同特殊弹。
     近战切枪 tick 复用原版 `attack_speed`（约攻击间隔一半）。
  6. **弹药**：弹药原料/申购点/科研点改为玩家点数、死亡不损失；旧弹药物品删除并一次性折算；
     备弹按枪铸造；副武器无限；重型手枪特种弹耗尽回落无限；换枪回收损失 1%（向上取整）。
  7. **暴击/背身**：基础率 + 弱点命中（包围盒高度近似）+ 技能必暴；背身以**目标朝向**为基准，
     60° 背后 ×1.5，技能可 120°/180° 且 ×2，与暴击乘算。
- **取代关系**：D7（护甲沿用铁质）作废；D44 只保留外观部分；D45 的「只映射 5 个通道」作废
  （8 系统全部实现后，更多词条/属性通道生效）。
- **数据缺口（不臆造）**：G2 装备主表 1516 行的 6 个词条 Map 全空、护甲容量只是随机词条，
  灰/红整套的绝对护甲效率只在蓝图字节码；因此护甲换算按 owner 给定的 MC 锚点反推，
  两端百分比参数留在 `armor.json` 待定。
- **实施**：B1（数据层 `stats.json` + `StatChannel`/`StatDefinition`/`StatRules`/`StatMath` + 加载器 + 单测）
  已完成；B2–B7 按计划推进。B1 验证：`StatsDesignTest` 7 项（含 282 上限、预算恒等式、
  毕业算式逐通道、超限不叠加、负值归零、概率钳制）。



## D47 — 战斗态伤害接管：事件改写不变量，疼痛只延迟血肉部分

- **日期**：2026-12-06
- **背景**：B4 要实现 PLAN §8.4 的伤害分层（`护盾 → 闪避 → 覆盖拆分 → 护甲/血肉 → 忍痛 → 倒地`）。
  原版把护甲做成一次百分比减伤，无法插层，也无法在玩家身上「先扣护盾再拆覆盖」。
- **决策 1（接管方式）**：只对**战斗态玩家**接管。`ServerLivingEntityEvents.ALLOW_DAMAGE` 里跑
  `DamagePipeline`，取消原版伤害，再用 `g2xmc:g2_ballistic|g2_impact|g2_arcane` 重新施加剩余血量伤害。
  理由：`ALLOW_DAMAGE` 早于原版护甲，只能取消不能改数值；重新施加是唯一能「改写」的位置。
  - 三个类型都在 `#minecraft:bypasses_armor`（不再双计原版护甲）与
    `#minecraft:bypasses_cooldown`（每发子弹都算，不被 10 tick 无敌窗口吞掉）。
  - 递归防护用类型判断（`DamageKind.isOwnDamage`），不是线程标志位。
  - **只接管有攻击者的伤害**：摔落/火焰/溺水等按原版规则。战斗态改变的是「怎么打」，
    把岩浆灌进护甲容量池等于发明机制。
  - 穿甲（`#minecraft:bypasses_armor` 的 `gunshot_ap`）在管线里跳过覆盖拆分，
    否则接管会把 AP 弹的穿甲属性吃掉。
- **决策 2（疼痛口径，偏离计划原文并记录）**：计划原文写「忍痛对【护甲承担 + 血肉承担】累加」，
  实现只对**血肉承担**部分延迟 30%。理由：忍痛是「延迟到之后按真实伤害扣血」的缓冲，
  护甲承担的部分已由容量池支付，再延迟一次就是同一份伤害收两遍钱。护盾承担的部分同样不进忍痛。
  这条差异在 `PROGRESS.md` 与 `DamagePipeline` 类注释里都写明；若 owner 认为应改成「纯硬直计量
  （不延迟扣血）」，需要新增第二个计量值，属设计变更。
- **决策 3（护甲容量参数）**：`capacity = 护甲值 × 4`（满 20 护甲 = 80 点容量）。G2 的护甲容量原值
  未解码，这是标定参数，写在 `armor.json` 的 `capacity.per_armor_point` 并注明「非还原值」；
  覆盖比例与效率的锚点（皮革 0.35/1.0、合金 1.0/1.6）则是 owner 已接受的值，单测逐条锁死。
- **决策 4（倒地用 1 HP 表达）**：原版把 `health <= 0` 当作死亡并每 tick 重试，无法表达「0 HP 还活着」。
  倒地状态由 `Downed` 的标记作为权威，血量固定为 1（`FLOOR_HEALTH`）且置无敌；
  离开战斗态即视为死亡，重生/断线清空状态。`Downed.tick` 返回「该不该死」而不是自己调 `die()`，
  以便无头测试判定边界。
- **决策 5（弱点用包围盒高度近似）**：G2 按部位登记弱点，本轮无逐怪解码数据，
  取「命中点落在包围盒上部 25% 即弱点」（`WEAK_POINT_HEIGHT = 0.75`），常量集中在一处。
  背身以**目标朝向**为基准，背后 60° → ×1.5，与暴击乘算。
- **影响面**：新增 `combat/{DamageKind,DamageLayer,ArmorMath,G2Armor,DamagePipeline,CriticalHit,Downed,CombatDamage}`、
  `data/ArmorRules`、`armor.json`、三个伤害类型 + 两个 tag；`CombatResources.absorb` 拆成
  `spendShield`/`addPain`（护盾与忍痛改由管线按顺序调用）；`Hitscan` 接入暴击/背身/弱点；
  `WeaponActions` 的枪伤由 `str × 4%` 改为数据层的 `gun_damage_percent`（原写法与 `stats.json` 矛盾）。
- **未覆盖**：客户端连接的「重施加真的落地」路径（GameTest 的 mock player 永远
  `connection.hasClientLoaded()` 为假，`ServerPlayer#isInvulnerableTo` 直接拒绝伤害，
  所以只能直接调用事件回调验证这一层）、近战暴击（等 B5 的近战武器）、
  护甲容量持久化与修甲台（B7/P4）、犬走椛「无闪避转免伤」与天赋把背身扩到 120°/180°（需角色/天赋数据支撑）。

## D48 — B4 审查修复：护盾方向性、硬直兜底、回血声明

- **日期**：2026-12-06
- **背景**：审查分支 `review/b4-damage-layer` 对 `34e7254` 出了一份报告
  （`docs/REVIEW-B4-2026-12-06.md`）。逐条复核后：R1 为阻断级（救起被回血回滚打回 1 HP），
  R2/R5/R6/R9/R10 成立并已修；R3/R4/R8 是口径与设计选择，留待 owner 裁定，不擅自改。
  本条不推翻 D47：D47 的"接管方式"与"忍痛只延迟血肉"仍然有效，本条只补它没定死的三个细节。
- **决策 1（护盾是方向性防御）**：护盾只吸收**正面锥**内的伤害，锥宽
  `CombatResources.SHIELD_ARC_DEGREES = 120`（总夹角，±60°）。理由：PLAN §8.3 明确写
  "shield (generator + frontal arc)"，而此前 `BASE_SHIELD_ANGLE` 零引用、背后伤害照吃。
  计划里"正面 60° 基准"没有区分半角/全角，这里统一按**总夹角**理解，与
  `armor.json` 的 `dodge.arc_degrees` 同约定，且改动点只有一个常量。
  - 无攻击者位置的结算一律视为锥外（危险源没有方向可挡）。
  - **护盾发生器物品仍未实现**：装备容器在 P4，先按"有护盾值即生效"运行，已登记为缺口。
- **决策 2（忍痛满条硬直用通用兜底）**：满条 → 移速 −60% 且禁止开火；降到
  `PAIN_STUN_RELEASE_FRACTION = 0.5` 解除。理由：G2 的硬直时长与强度未解码，
  只能用文档化的通用兜底；单阈值（只在满条那一下）会让硬直只持续 1 tick，因为满条的
  同一 tick 就开始消痛，所以必须有释放阈值这条滞回。开火拦截放在 `WeaponActions.shoot`
  （枪械唯一的开火实现），手持路径与武器槽路径同时生效。
- **决策 3（有意回血必须显式声明）**：`CombatSession.enforce` 继续把所有"未声明"的血量上升
  当自然回血回退；救起这类合法回血必须调用 `CombatSession.acceptHealth(player)` 把新血量写回基线。
  理由：这是 D47 之前遗留的一个真实缺陷——倒地期间基线钉在 1 HP，救起到 20% 会在下一 tick 被
  打回 1 HP 并立刻可被再次击倒。该入口同时是将来治疗道具的收窄点。
- **决策 4（三条留待 owner，未擅自实现）**：
  1. **R3 覆盖/容量是否分离**。审查建议 `coverage` 只读"扣掉 VIT 之后的护甲值"。但本 mod 的装备
     只给属性点、不给原版护甲值，一旦分离，**覆盖比例恒为 0、护甲层永远不生效**；所以这不是修 bug，
     而是换设计。选项：A 保持"一币两用"（VIT 同时给生命/容量/覆盖/耐力）并接受"VIT 在防御上过强"；
     B 增加独立的"护甲覆盖率"词条通道，随 P4 的词条系统落地；C 让装备直接提供原版护甲值。
  2. **R4 忍痛是否也延迟护甲份额**。审查给的示例代码会把同一份伤害在容量池与血量各扣一次；
     要改必须先定"忍痛是延迟扣血，还是纯硬直计量"。当前实现是延迟扣血，故只延迟血肉份额。
  3. **R8 爆炸归类**。三类型（远程/近战/法术）没有覆盖爆炸，现按远程处理；可选"明确按远程"
     或"单列第四类"。
- **影响面**：`CombatResources`（护盾弧常量、硬直集合与滞回、`addPain` 触发硬直）、
  `DamagePipeline`（`Input.inShieldArc`、`withinArc` 泛化）、`CombatSession.acceptHealth`、
  `Downed.revive`、`CombatDamage.onAllowDeath`、`CriticalHit.isWeakPoint(AABB, Vec3)`、
  `WeaponActions`（硬直时拒绝开火）、`G2Armor.tick` 注释；测试各加一组。
- **验证**：单测 113、GameTest 61 全绿；R1/R2/R5 三条反向验证均精确失败后恢复
  （`revive restored 4.0 but the next tick forced 1.0` /
  `a shot from behind must not be absorbed, absorbed 4.25532` / `a full bar must stagger...`）。
- **未覆盖**：R9（虚空不再转倒地）无自动化——GameTest 的 mock player 无法死亡；
  护盾发生器、护甲容量持久化与修甲台属 P4；近战暴击属 B5。

## D49 — B5 操作层：四个槽位（主 + 副 + 近战）、切枪倒计时、双散布开镜、后坐回弹

- **日期**：2026-12-06
- **背景**：B4 关闭伤害层后进入 B5（计划 v5 §4.3/§4.4/§4.7/§4.9、v6 §3）。B5 的六件事里，
  槽位语义、切枪门禁、开镜、后坐是一组（都属于「怎么拿枪、怎么打准」）；翻滚与近战属另一组（D50）。
  审查 R7（近战暴击未接）明确归 B5，已在 D50 落地。
- **决策 1（四个槽位，角色决定副武器）**：`WeaponLoadout.SIZE` 3 → 4，槽 0/1 = 主武器
  （0–2 把，可空），槽 2 = 固定副武器，槽 3 = 近战。副武器槽只接受 `characters.json`
  新字段 `sidearm` 里登记的武器 id（aya = 照相机、ten = 双持转轮、其余 = 轻/重手枪），
  规则集中在 `WeaponSlots.refusalReason(slot, isGun, weaponId, allowed)`（无物品依赖，可单测）。
  理由：计划 §4.7 的表格是硬要求；把「能不能放」写成纯函数，是因为它有四个调用点
  （主手交换、库存填充、命令、客户端同步），散落判断必然漂移。
  - **旧档兼容**：record 的紧凑构造器把 list 补齐到 4，三槽旧档无损读入。
  - **「必带副武器」未强制**：不发物品（那是经济决策，随 B6 的点数与备弹一起做），
    只在槽位规则上保证「放进去的必须是该角色允许的副武器」。已登记为缺口。
- **决策 2（切枪是倒计时，不是 gameTime 截止）**：`WeaponSwap` 每 tick 自减 `remaining`，
  不存绝对截止时间。理由有两条且都有前科：① 单人暂停时服务端冻结，倒计时必须一起冻结
  （D37 的同类问题，客户端冷却镜像就是栽在墙钟上）；② GameTest 关卡不推进 `gameTime`（D40），
  绝对截止时间在测试里永远「未到期」，切枪门禁将无法被自动化验证。
  - 时长：枪 ↔ 枪 = `BASE_SWAP_TICKS = 6 / (1 + swap_speed_percent)`；任何涉及近战槽的切换
    复用原版 `getCurrentItemAttackStrengthDelay() / 2`（计划原文「约攻击间隔一半」）。
  - **进入战斗态免切枪**（`WeaponSwap.equip`）：打开战斗模式不是「换枪」，让第一枪等 6 tick
    只是给开关加税。此后每一次 `select` 都要付切换时间。
- **决策 3（开镜 = 两套散布 + 抬镜进度）**：`weapons.json` 每把枪新增
  `spread_ads_degrees = spread_degrees × 0.35`（`conversion.aim.ratio`，比例而非臆造）
  与 `raise_ticks = 4`。开镜按 0 → 1 插值两套锥角：抬镜到满**且**静止（水平速度 ≤ 0.05 格/tick）
  时随机散布归零；抬镜到满但在移动仍吃开镜锥角。倒地瞬间掉镜、且不能重新开。
  理由：计划要求「完全开镜且静止时随机散布为 0」，但没给过渡时间；插值比布尔开关更贴合「抬镜」
  这一动作，而「静止」必须真按速度判定，否则开镜等于永久精准。
- **决策 4（后坐：锚点 × 每发伤害，回弹分片施加）**：`Table_gun_data` 的 40 字段里没有后坐列
  （已解码 6 个），所以后坐是**登记过的作者锚点**：轻手枪 0.9° 纵向 / 0.3° 横向 / 3 tick 回弹，
  其余按 `damage / 6.0` 等比缩放（`weapons.json#recoil_conversion`，单测逐把复算）。
  STR 经 `recoil_percent` 缩放（282 点 −29%）。
  - 施加方式：开火后 `forceSetRotation(相对)` 一次性给足，之后每 tick 反向施加剩余量的 65%，
    3 tick 后剩余 < 10% 即丢弃。**回弹只用相对旋转**，玩家自己压枪的动作不会被绝对角度覆盖。
  - 与 D37 同类：回弹由服务端 tick 驱动，暂停即冻结。
- **影响面**：`WeaponDefinition.Mc`（+4 字段）、`GameplayData`（解析 + 校验开镜锥 ≤ 腰射锥、后坐 ≥ 0）、
  `weapons.json`、`characters.json`（schema 1 → 2，新增 `sidearm`）、`CharacterDefinition`、
  `WeaponLoadout`、`WeaponSlots`、`WeaponActions`（按槽取散布 + 打后坐）、新增
  `Recoil`/`AimState`/`WeaponSwap`、`CombatSyncPayload`（activeSlot + aiming）、
  `CombatActionPayload`（AIM/SELECT/MELEE/CYCLE）、客户端键位与 HUD、`ServerState`、`/g2 combat`。
- **验证**：单测 123（新增 `WeaponHandlingTest` 10 项：后坐锚点逐把复算、开镜比例、后坐方向与
  STR 缩放、3 tick 回弹 > 90%、静止归零、抬镜夹取、切枪 6 tick 与 AGI、近战切枪取半、槽位准入、
  四槽布局）；GameTest 68（新增 7 项）。反向验证一次打三处：去掉 `Recoil.apply`、把「静止」条件
  短路、让 `canFire` 恒真 → 三条测试各自精确失败后恢复。
- **未覆盖**：开镜的视觉（视野缩放/枪模位移）与滑铲的降身位都需要客户端渲染（见 D50）；
  情有独钟双持同枪的「备弹独立」随 B6；副武器无限备弹随 B6。

## D50 — B5 翻滚与滑铲共用一条入口，快速近战接上近战暴击通道

- **日期**：2026-12-06
- **背景**：计划 v5 §4.1/§4.9 要求翻滚与滑铲都消耗耐力、都有短暂无敌帧、都只在战斗态可用；
  §4.7 还要求近战槽有独立的快速近战。B4 遗留的近战暴击（审查 R7）必须在这里接上。
- **决策 1（一条入口，疾跑决定形态）**：`CombatRoll.act(player, slideWanted)` 是唯一实现，
  `roll()` 是它的特例。`slideWanted && isSprinting()` 才滑铲——冲刺状态由服务端判定，
  客户端不能自称「我在冲刺」。翻滚 15 耐力 / 8 tick 无敌 / 1.2 格每 tick + 小跳；
  滑铲 10 耐力 / 6 tick 无敌 / 1.55 格每 tick 且不下压垂直速度（原版摩擦就是「前冲减速」）。
  冷却 `20 tick × (1 + roll_cooldown_percent)`（DEX 282 点 −29%）。
  理由：两套几乎相同的代码放在两个方法里，迟早出现「翻滚能用、滑铲忘了扣耐力」这类漂移。
- **决策 2（快速近战是独立动作，不是原版左键）**：战斗态下左键被原版攻击占用但主手不一定是近战武器，
  所以近战走 `QuickMelee.attack()`：3 格内、正面（dot ≥ 0.5）、有视线、最近的一个目标；
  10 耐力；冷却 = 原版攻击间隔 / `(1 + attack_speed_percent)`。
  伤害 = `max(1, ATTACK_DAMAGE)` × `(1 + melee_damage_percent)`，再乘 `CriticalHit.multiplier`
  ——**枪械与近战现在共用同一套暴击/背身公式**，暴击率按 `melee_crit_chance` 通道取（R7 关账）。
  打空也算一次挥击（扣耐力、出声、进冷却），否则「挥空无反馈」会被误认为按键失灵。
- **决策 3（滑铲的降身位不做假）**：计划要求滑铲「降身位」，26.2 里没有不改客户端就改碰撞箱/相机高度的
  公开 API。用 `Pose.SWIMMING` 之类的姿势伪造会同时改碰撞箱与判定，属于「看起来像但行为错」，
  所以只做速度与无敌帧，降身位留作客户端渲染缺口。
- **决策 4（六角色特例不做）**：aya/铃仙徒手、犬走椛/鵺自带、天子切副武器、幽香瞬发藤蔓——
  这些是角色数据里的开关，数据未解码，本轮只做通用近战。犬走椛「翻滚时免费近战」同理。
- **影响面**：`CombatRoll`（act/slide/耐力/冷却）、`CombatResources`（`SLIDE_COST`）、新增
  `QuickMelee`、`CombatNetwork`/`CombatActionPayload`（MELEE）、`/g2 combat roll|melee`、
  `ServerState` 清理表。
- **验证**：GameTest `rollAndSlideSpendStamina`（翻滚扣耐力、滑铲更便宜、空条拒绝）、
  `quickMeleeHitsAndCostsStamina`（真的掉血、扣耐力、同 tick 二次挥击被冷却拒绝）。
- **未覆盖**：滑铲降身位（客户端）、六角色近战特例（数据）、按键重绑定后的手感（需显示会话）。

## D51 — 战斗会话只有一个出口，退出即清实体效果，重复入战是空操作

- **日期**：2026-12-06
- **背景**：架构审查（`docs/REVIEW-ARCH-B5-2026-12-06.md` P1-1）指出同一件事由三处各自维护：
  手动退出、断线/重生、关服清表。逐条核实成立，并复现出一条**玩家可见**的缺陷。
- **缺陷（已复现）**：满忍痛硬直写的是实体上的 `MOVEMENT_SPEED` 临时修饰符，移除它的唯一代码是
  `CombatResources.tick`，而该 tick 只对**战斗态**玩家运行。于是"满条硬直 → 退出战斗"会永久留下
  −60% 移速，直到再次进入战斗并把忍痛条降下来。
- **决策 1（单一出口）**：新增 `CombatLifecycle.exit(player, Reason)`，`Reason = MANUAL /
  DISCONNECT / RESPAWN`。它统一做：关战斗标志、退会话快照、**退池并移除实体修饰符**
  （`CombatResources.exit` 新增，移 `pain/stun`）、清护甲池、清 `FireRateGate`/`WeaponSwap`/
  `AimState`/`Recoil`/`QuickMelee`、处理倒地、按需发一次 `CombatSyncPayload`。
  - 各原因保留真正不同的语义：`MANUAL` 下倒地者按"离开战斗即死亡"结算；`DISCONNECT`/`RESPAWN`
    只丢状态不杀人，且 `DISCONNECT` 不发包（客户端已不在，重连由 JOIN 自己发）。
  - `ServerState` 继续负责关服时的静态表清空（那时已没有玩家实体可清）。
- **决策 2（重复入战是空操作）**：`setCombat` 先比较当前状态，相同就直接回一包快照并返回。
  原先 `CombatState.set` 返回新值、`setCombat` 却拿返回值与新值比较，比较结果恒假但**仍然**
  执行 `CombatSession.enter` + `refill`：客户端只要重复请求"进入战斗"，就能反复重置饥饿快照、
  补满护盾/护甲/耐力（等于无限回血）。
- **决策 3（快照与状态同源）**：`CombatSyncPayload.of` 仍从权威状态读活动槽与开镜，但因为退出时
  这些表被清掉，重连后快照里不可能再出现"非战斗但开镜"的组合。测试直接断言这一点。
- **影响面**：新增 `CombatLifecycle`；`WeaponSlots`（`toggleCombat`/`setCombat` 改为委托，
  删掉私有的 `exitCombat`）、`CombatResources.exit`、`G2Events`（DISCONNECT/AFTER_RESPAWN 改走同一入口）。
- **验证**：GameTest 新增 3 项——`leavingCombatRemovesTheStaggerSlow`（退出后移速回到基准）、
  `reEnteringCombatKeepsThePools`（重复入战不改耐力/忍痛）、`disconnectExitDropsHandlingState`
  （断线后活动槽 −1、不开镜、无后坐，且快照一致）。反向验证：让 `exit` 在设完标志后直接返回 →
  三项精确失败（`the stagger flag survived the exit` / `the active slot survived the disconnect`）。
- **未覆盖**：`SERVER_STOP` 不作为 `Reason` 枚举值——那一刻没有玩家实体可清，静态表由
  `ServerState` 处理；进维度的客户端危险圈残留见 D53。

## D52 — 枪伤类别与穿甲解耦，新增 `g2_bullet` 承载普通弹的类别

- **日期**：2026-12-06
- **背景**：架构审查 P1-2。核实成立：`Hitscan` 把一发拆成穿甲段（`gunshot_ap`）与普通段，
  普通段原先用 `player.damageSources().playerAttack(player)`；而 `DamageKind.of` 认的是
  `#is_projectile` / `#is_explosion` / `magic` 等标签，`player_attack` 一个都不占 → **枪击被判成近战**，
  管线于是用"近战"的效率读护盾（远程才 1.25）与护甲（近战擅长），混合弹两段还可能落到不同类别。
- **决策**：类别（远程/近战/法术）与"是否绕过护甲"保持两个独立属性，两者都不再依赖原版标签的巧合。
  新增伤害类型 `g2xmc:g2_bullet`（**不进** `#minecraft:bypasses_armor`，也不进 `#bypasses_cooldown`），
  由 `Hitscan` 用于普通段；`DamageKind.of` 显式把它映射到 `RANGED`；`gunshot_ap` 继续承担穿甲段。
  - `g2_bullet` **不进** `isOwnDamage`：它是"传入"类型，必须照常走分层；重施加仍用 `g2_ballistic`。
  - 不给 `g2_bullet` 打 `#is_projectile` 标签：那会顺手改变原版减伤通道（弹射物保护等），
    属于未授权的平衡改动；显式映射只影响本 mod 的分层判定。
  - 死亡提示新增 `death.attack.g2xmc.bullet`（zh/en）。
- **影响面**：`damage_type/g2_bullet.json`、`DamageKind`、`Hitscan`、两个 lang 文件。
- **验证**：GameTest `gunshotKeepsItsRangedCategory` 分两段：① 类型映射与标签归属（普通段 ranged
  且不穿甲、AP 段 ranged 且穿甲、`player_attack` 仍是 melee、`g2_bullet` 不算 own damage）；
  ② 真实路径——用 `Hitscan.fire` 打一个僵尸，断言 `getLastDamageSource()` 的类型（普通段是
  `g2_bullet`，全穿甲段是 `gunshot_ap`）。反向验证：把 `Hitscan` 改回 `playerAttack` →
  `the normal half must be applied as g2_bullet, got ... player_attack` 精确失败。
- **未覆盖 / 待定**：`gunshot_ap` 不在 `#minecraft:bypasses_cooldown`，所以 10 tick 无敌帧内
  第二发 AP 命中只结算超出部分（实测 `pierced=4.0 / normal=0.5` 时后一段才是"最后一击"）。
  这属于"每发子弹是否都算"的平衡口径，**未擅自改**，已登记为待裁定项。
  另：真实客户端连接下的伤害链仍需单独验收（mock player 无法受伤，见 D47）。

## D53 — 危险区域按维度归属，不再共享一份全局列表

- **日期**：2026-12-06
- **背景**：架构审查 P1-4。核实成立：`G2xmc` 每个服务端 tick 遍历**所有**维度调用
  `DangerZones.tick(level)`，而 `ACTIVE` 是全局一份列表且 `Zone` 没有维度字段 → 倒计时被推进
  N 次（主世界+下界+末地 = 3 倍速），到点又在"恰好这次传入"的维度结算。
- **决策**：`ACTIVE` 改为 `Map<ResourceKey<Level>, List<Zone>>`。归属、计时、结算、广播四处
  都只读 `level.dimension()` 对应的那一份；新增 `active(ServerLevel)`（payload/测试用）与
  `clear(ServerLevel)`（测试隔离），`active()` 仍返回跨维度汇总供诊断，`clear()` 清全部。
- **影响面**：仅 `DangerZones`（`DangerZonePayload.broadcast(level, List)` 签名未变）。
- **验证**：GameTest `dangerZonesBelongToTheirDimension`：主世界公告 → 下界 tick 5 次后倒计时不变
  （`30 -> 30`），随后主世界跑满 30 tick 恰好结算一次。反向验证：把 `tick` 改成读全局列表 →
  `another dimension advanced the zone's countdown: 30 -> 25` 精确失败。
- **未覆盖**：玩家跨维度时客户端已绘制的圈不会立刻清（`DangerZoneRenderer.clear()` 只在断线时调）。
  影响仅是视觉残留，待 B7 统一客户端快照时处理。

## D54 — 切角色时用同一规则复核副武器槽，放不下就拒绝切换

- **日期**：2026-12-06
- **背景**：架构审查 P1-3。核实成立：武器栏存在账户级 `PlayerProfile` 里（共享），副武器白名单
  却随当前角色（aya=照相机、ten=转轮，两者不相交）；`assign` 时校验，`CharacterSwitch` 不校验，
  实际开火也不再校验 → 切角色能把"合法装备"变成"非法组合"。
- **决策**：保持账户共享武器栏（不改成每角色一份，那是更大的设计变更）。切换前用**与装入相同的规则**
  （`CharacterSwitch.sidearmCompatible`）复核副武器槽：
  - 不兼容 → 收回背包（`Inventory#add`，枪不可叠放，所以"有空槽"就是成功条件），
    组件与弹匣随 `ItemStack.copy()` 原样保留；成功后发一次 `CombatSyncPayload` 并提示。
  - 背包无空位 → **拒绝切换**，返回 `Result.SIDEARM_NO_SPACE`，什么都不移动。
    理由：审查明确要求"不丢掉物品、组件或弹匣"；"自动掉在地上"会制造掉落物，
    "静默吞掉"更差。命令层给出明确提示，让玩家先腾一格。
  - 校验放在**退款之前**：被拒绝的切换不能提前退点或改属性。
- **影响面**：`CharacterSwitch`（`Result.SIDEARM_NO_SPACE`、`sidearmCompatible`、`returnSidearm`）、
  `/g2 character set` 的失败提示。
- **验证**：GameTest 两项——`switchingCharacterReturnsAnIncompatibleSidearm`（相机回到背包、
  槽位清空、角色已切换）、`switchingCharacterRefusesWithoutInventoryRoom`（背包塞满 → 返回
  `SIDEARM_NO_SPACE`，角色未变、相机仍在槽里、目标角色点数未被退款）。反向验证：短路该项检查 →
  两条精确失败（`the incompatible sidearm must leave the rack` / `got SWITCHED`）。
- **未覆盖**：读档归一化（存档里就存在不兼容副武器）尚未处理——审查建议"装入、切换、读档三处同规则"，
  读档那处需要定"载入时静默收回还是提示"，留待 B6 存档边界一起做；满背包读档同样会撞上同一问题。

## D55 — 角色状态只有一个发布入口，天赋自动节点按门槛幂等授予

- **日期**：2026-12-06
- **背景**：架构审查 P2-5 指出「升级/解锁/点天赋/切角色各自维护一份发布逻辑」，并点名 D43 的
  51 点自动节点「未授予」。逐条核实：**三条都成立**，其中前两条能落到玩家可见的症状上。
- **缺陷 1（自动节点不可获得）**：`TalentRules.isAutoNode` 让 `canLevelUp` 对第 11 层恒假，
  而全仓库没有第二处授予路径 → 51 点投满后节点既不能买也没被给，`battle_121` 的
  「枪械伤害 +7.5%、散布 −5%、近战 +15%」等**已解码**效果永远不会生效。这不是平衡问题，
  是「数据有值、通道也在，但节点拿不到」。
- **缺陷 2（客户端快照过期）**：升级分支只 `applyStats`，既不发 `ProfileSync` 也不发
  `TalentSyncPayload`；技能解锁只发 `ProfileSync`，而天赋界面头部的点数来自
  `TalentSyncPayload`。于是「升级拿到的新点数」在界面上要等到切角色或重登才可用。
- **缺陷 3（UI 与服务端判断不一致）**：界面只调 `canLevelUp`（层解锁 + 点数 + 满级），
  不看前置；服务端 `spend` 看前置 → 绿节点点下去被拒。
- **决策 1（一个发布入口）**：新增 `player/Progression.publish(player)`，固定四步：
  归一化存档（补自动节点）→ 重算属性 → 记录 `StatRecompute` 指纹 → 发两个快照。
  登录、重生、升级、技能解锁、点天赋、切角色全部改走它。
  - 不把战斗状态并进来：它是会话状态，有 `CombatLifecycle` 自己的生命周期（D51），
    混进「进度发布」会让退出战斗也得走这条路，语义反而更乱。
  - 升级路径收进 `Progression.awardExp(player, amount)`：它负责 `LevelCurve.addExp`、转生、
    提示与一次发布，事件回调只剩「判定击杀者是玩家」。
- **决策 2（一条裁决规则）**：`TalentRules.refusal(...)` 返回唯一原因
  （`ALLOWED / MAXED / AUTO_NODE / NO_POINTS / LAYER_LOCKED / PREREQUISITE`），
  服务端 `spend`、`canSpend`、命令列表、客户端渲染全部读它。判定顺序沿用服务端历史顺序
  （满级 > 自动节点 > 点数 > 层解锁 > 前置），所以既有测试的期望值不变。
  `canLevelUp` 保留为 `refusal(...) == ALLOWED` 的薄封装，避免两套顺序。
- **决策 3（自动节点：免费、幂等、不计入投入）**：`TalentProgression.grantAutoNodes(state)`
  在 `currentLevel <= 0 && categoryPoints >= 51` 时写入等级 1，**不扣技能点**。
  - 幂等：等级已 >0 即不再写，所以登录、切角色、消费、重生各跑一次只授予一次；
    存档往返也不会双计（单测用 `CharacterState.copy()` 模拟读档验证）。
  - `categoryPoints` 跳过第 11 层：授予不是「投入」。否则刚授予就从 51 变 52，
    以后每新增一个阈值都会被免费节点顶偏 1；界面上的「已投入」也会与规则文案（51）矛盾。
  - 选择「授予即写入 `talents`」而不是「按门槛动态计算」：`TalentModifiers` 是遍历
    `talents` 求和的，动态计算需要改那条热路径，且存档里看不出玩家是否已获得。
- **决策 4（`categoryPoints` 只留一份实现）**：反向验证时第一次只破坏了 `TalentRules` 里的
  纯函数，GameTest 全绿——因为 `TalentProgression` 里还有一份手写循环在跑。两份同名规则
  各自演化正是审查说的「分散」，现已合并为一份（带 `category` 过滤参数）。
- **影响面**：新增 `player/Progression`；`TalentRules`（`Refusal`/`refusal`/`shouldGrantAuto`/
  `categoryPoints` 签名）、`TalentProgression`（`grantAutoNodes`、`refusal`、`Result.AUTO_NODE`、
  `describeRefusal`）、`SkillProgression`、`CharacterSwitch`、`G2Events`、`G2Commands`、
  `TalentScreen`（共用裁决 + 第 11 层标记）。
- **验证**：单测 123 → 127（`refusal` 顺序、授予幂等、授予不计入投入、51 点授予一次且
  `battle_121` 的 +7.5% 真的进入 `GUN_DAMAGE` 通道）；GameTest 75 → 77
  （`fiftyOnePointsAutoGrantTheLayerElevenNode` 走真实 `spend` 路径；`sharedRefusalReportsAnUnmetPrerequisite`）。
  三轮反向验证分别精确失败：授予短路、跳层失效、忽略前置（后者同时打挂既有的
  `prerequisiteTalentIsEnforced`，证明 `spend` 确实委托给了共享函数）。
- **未覆盖 / 待裁定**：① 客户端渲染未目视（颜色、「自」标记、tooltip 新行）；② `special` 类别
  数据里没有第 11 层节点，投满 51 点拿不到东西——按「数据即真相」保持现状，是否补一条需 owner
  与原作数据支持，不臆造；③ 自动节点目前与「花点满级」同色，若要区分需表现层取舍；
  ④ 读档归一化只做了自动节点，副武器与 `PlayerProfile` v1/v2 往返仍归 B6。

## D56 — 未来 schema 的字段原样保留，副武器在读档时归一化

- **日期**：2026-12-06
- **背景**：B6 存档边界。逐条核实三项要求，其中两项是**可复现的真缺陷**，一项依赖尚未实现的
  B6 经济（旧物品迁移 / 定价），不凭空实现。
- **缺陷 1（静默数据丢失）**：`PlayerProfile`/`CharacterState` 的字段全是 `optionalFieldOf`，
  schema 3 的存档能正常读入，但 `fromCodec` 把版本号改回 `SCHEMA`、未知字段在编码时消失。
  下一次自动保存即完成一次「看起来合法」的降级。旧 javadoc 声称的 "never silently lose a save"
  与实现相反。证据：旧实现上 `{"schema":3,...}` 读入再写回，断言精确失败于 `expected: <3> but was: <2>`。
- **缺陷 2（权限漏洞）**：副武器白名单只在 `assign` 与切角色时校验。存档是持久化的，旧存档
  （白名单出现之前写的）或角色表改动后的存档可以带着别的角色的副武器**开火**——把守卫短路后
  GameTest 报 `an illegal sidearm must not fire on tick 0`，即真的打出去了。
- **决策 1（保留而不是丢弃）**：新增 `player/SchemaCompat.preservingUnknown`，解码时记录声明清单
  之外的键（存成 `Dynamic`，与 NbtOps/JsonOps 无关），编码时合并回地图，**已知键优先**。
  - 为什么不做「拒绝写回」：Fabric attachment 每次保存都会编码，要真正不写就得接管持久化；
    而「读了但不存」等于瞒着玩家丢掉本会话进度，代价更大。
  - 为什么保留版本号而不是降级：降级会让未来的构建把已经升级过的数据再迁移一次；保留则让新版
    仍然认得自己的存档。规则定为 `max(载入值, SCHEMA)`：v1→2（本次保存后文件确实是 v2 形态），
    v3 保持 3（不虚构更高版本）。
  - 为什么字段清单要写成常量而不是从 codec 反推：反推依赖「编码默认实例」能吐全所有键，而
    `optionalFieldOf(name, default)` 在值等于默认值时**不写该字段**（实测默认实例编码为 `{}`），
    反推会得到空集。清单 + 双向测试（已知字段不被当未知 / 声明字段确实被编码）更可靠。
  - 覆盖范围：`PlayerProfile` 与 `CharacterState`（嵌套层级）；`WeaponLoadout` 是 record，
    无处存保留块，其内部未知字段仍会丢——已在 javadoc 明写，schema 号是主要信号。
- **决策 2（读档归一化 + 使用守卫）**：`CharacterSwitch.normalizeSidearm(player)` 在登录时把与
  当前角色不符的副武器收回背包（复用切角色路径的 `returnSidearm`，背包满则 `NO_SPACE` 且不移动）；
  `WeaponSlots.fire`/`reload` 增加 `sidearmAllowed` 守卫，被拒时**惰性**再试一次归一化。
  - 归一化函数本身静默，提示由调用方给：登录时说一次；开火路径可能被连点，不能每次刷屏。
  - 选择「收敛」而不是「永久拒绝」：背包满时玩家清出一个格子后应当自动恢复，不必重登。
- **顺带发现（记录，不是缺陷）**：DFU 10 的 `optionalFieldOf(name, default)` 在值等于默认值时省略
  该字段，所以新档默认值不落盘、由读档默认值补齐。字段清单测试因此必须给非默认值，这一点已写进
  测试注释，避免后来者以为测试空转。
- **影响面**：新增 `player/SchemaCompat`；`PlayerProfile`（`FIELDS`、`foreign()`、
  `unknownFieldNames()`、版本号取 max）、`CharacterState`（`FIELDS`、`unknownFieldNames()`、
  `copy()` 携带保留块）、`CharacterSwitch`（`NormalizeResult`、`normalizeSidearm`）、
  `WeaponSlots`（`sidearmAllowed`）、`G2Events`（登录归一化 + 外来存档告警）。
- **验证**：单测 127 → 132（v1 往返、未来 schema 保留、字段清单双向守护、已知字段不被遮蔽）；
  GameTest 77 → 81（三槽补四槽、机架随存档往返、非法副武器读档收回、非法副武器不能开火）。
  反向验证两轮均精确失败：`preservingUnknown` 退化为原 codec；`sidearmAllowed` 短路。
- **未覆盖 / 待裁定**：① `WeaponLoadout` 内部未知字段（见上）；② 未来 schema 的玩家可见提示
  （当前只写日志），口径 A/B/C 已写入 PROGRESS 待裁定，按 A 推进；③ 满背包迁移与改价前已支付
  金额口径依赖 B6 经济，作为其验收条件。

## D57 — 经济用点数而不是物品，备弹挂在枪上，技能退款按实付

- **日期**：2026-12-06
- **背景**：B6 经济。核实的两个前提：① `PlayerProfile` 早有 `credits/tech/scrap` 三计数，但 `scrap`
  从无写入路径，真正流通的是 `ammo_scrap` / `junk_valuable` / `tech_data` / `ammo_light` 四个物品；
  ② 换弹直接从背包扣 `ammo_light`，没有"每枪备弹"这个概念。于是 PLAN §8.5 的六项要求在代码里
  都没有落点，且同一份余额存在两套真相（计数与物品）。
- **决策 1（货币只留点数）**：三种货币统一由 `player/Economy` 读写 `PlayerProfile` 的计数，物品形式
  只作为**旧存档的迁移载体**存在。
  - 为什么不是"物品与点数并存"：并存就是两份真相，复制物品、`drop` 产物、死亡掉落都会让点数与物品
    对不上；而 `copyOnDeath` 的计数本来就满足"死亡不丢"。
  - 迁移（`Economy.migrate`）在登录时执行：清空物品 → 记点，天然幂等，且**不需要背包空格**（这正是
    「满背包迁移不丢账」）。旧实现把产物 `add` 进背包、失败就 `drop`，满背包时是"掉在地上"而非入账。
  - 汇率（1 / 25 / 10）与铸造台价格产量（3 → 6）都写进 `economy.json` 并注明 **authored**：原作
    经济表未解码，写死在 Java 里会让"这是不是原作数值"变得不可区分。
  - 旧物品 id 在 `Economy.init()`（物品注册之后）解析，typo **启动即失败**：否则旧存档那堆物品会永远
    换不成点数，且没有任何报错。
- **决策 2（备弹挂在枪上）**：新增组件 `g2xmc:reserve`，容量 = 弹匣 × `economy.reserve.magazines`。
  - 为什么不做账户级备弹表：PLAN §8.5 要"每个武器各自的备弹"，双持同型枪要"备弹独立"。挂在
    `ItemStack` 上这两条同时成立，且天然随存档/交换/掉落移动，不需要额外的清理路径（对比
    `SkillExecutor` 的 UUID 表与 D34 的泄漏教训）。
  - 换弹是"退余弹 + 取一整匣"的**单次事务**：先算完退款与余额，再决定是否写入。失败零副作用是刻意
    的——否则"备弹不足"的拒绝路径会把余弹洗进备弹，等于用小弹匣换大储备。
  - `unlimited(def, slot)` 的判据是**槽位 + 数据**：副武器槽恒无限（PLAN §8.5），`economy.json` 里
    列出的枪（`pistol_heavy`，内容清单记其默认弹种无限）恒无限。同一把照相机进主槽仍消耗备弹，
    所以"无限"不是枪的属性。
  - 备弹容量与汇率一样是 authored（`ammo_pack` 未解码），但**容量也进 JSON**：owner 拿到原作列后
    改一行即可，不必改代码。
- **决策 3（退款按实付）**：`CharacterState.paid` 记录解锁时实际扣掉的点数，退款读账本。
  - 触发点是"改价前已支付金额口径"：旧实现解锁恒扣 1 点、退款读**当前**表价，方向相反。表价 >1 时
    "1 点解锁 → 切角色退 N 点"可以无限铸点（当前表价全为 1，属潜伏缺陷）。现在解锁按声明价扣、
    退款按账本退，两侧同源。
  - 旧存档没有账本项：回退到 `max(1, skillPointCost)`，与历史行为逐字一致，所以老存档不会突然多退
    或少退。
  - 账本随技能等级一起清空（切角色退款时），否则同名技能二次解锁会把旧价再退一次。
  - 为什么必须提 schema 号：`paid` 本身是加法字段，但**看不见账本的旧构建会把退款算错**，这比"少
    一个未知字段"严重，所以 `SCHEMA` 2 → 3，让旧构建的 `foreign()` 生效并原样保留字段（D56）。
- **决策 4（1% 落点）**：PLAN §8.5 的「swapping weapons refunds 1% (rounded up) less」实现在"换弹把
  弹匣余弹退回备弹"这一步，`refund(n) = n - ceil(n × 1%)`：任何非空退款至少损失 1 发，所以"每打一发
  就补满"有成本。为什么不放在 `assignHeld`：本模型里弹匣随枪走，换枪不移动任何子弹，那条路径上没有
  "退回"可扣。另一种读法（卸下武器时结算）记入 PROGRESS 待裁定，改它只需动 `WeaponActions.reload`
  的调用点。
- **决策 5（战利品直接记点）**：尸变体掉落改为给击杀者记点，非玩家击杀不掉落。
  - 理由同上：物品形态是同一份余额的第二份真相；而且躺在地上的物品要等玩家下次登录才转换，中间
    可能被别的会话/存档状态割裂。
  - 代价是"环境击杀无收益"，这一点与"货币玩家绑定"自洽，已记入口径与待裁定。
- **影响面**：新增 `data/EconomyRules`、`player/Economy`、`combat/WeaponReserve`、
  `data/g2xmc/gameplay/economy.json`、组件 `RESERVE`；改 `GameplayData`（加载 + 校验）、
  `WeaponActions`（换弹改备弹，删 `ammoItem/countAmmo/consumeAmmo`）、`WeaponSlots.reload`（传槽位）、
  `AmmoPressBlock`（收点数喂枪，补 `useWithoutItem`）、`G2Events`（迁移 + 战利品）、`CharacterState`
  （`paid`）、`CharacterSwitch`/`SkillProgression`（账本）、`PlayerProfile.SCHEMA`、`G2Commands`
  （kit/info）。
- **验证**：单测 132 → 143、GameTest 81 → 88。反向验证三轮均精确失败：退款取整去掉损失（单测 2 项）、
  迁移/账本/扣费同时破坏（GameTest 3 项，文案各自对上）、退款取整改 floor（GameTest 备弹断言
  `reserve is 1`，证明游戏内路径与单测走同一份实现）。
- **未覆盖**：客户端铸造台交互未目视（按 26.2 的 `useItemOn → TryWithEmptyHandInteraction →
  useWithoutItem` 顺序实现，已在 `.dev-sources` 核对服务端回退）；HUD 不显示备弹（随 B7）；
  备弹不分弹种；`+备弹量` 类天赋通道尚无落点。

## D58 — 存档根版本号必须显式写入

- **日期**：2026-12-06
- **决策**：`PlayerProfile` 的根 `schema` 标记覆盖整份存档，包括嵌套的 `CharacterState`。
  `SchemaCompat` 只负责未知字段的保留，不为各层独立编号。
- **理由**：DFU 的 `optionalFieldOf` 会省略等于缺省值的字段。不能用当前 `SCHEMA` 当缺省值，
  否则写出的新档会缺版本号，旧版可能错过告警。固定用 0 表示缺失；`fromCodec` 以
  `Math.max(载入值, SCHEMA)` 归一，既允许读取未标记旧档，也保留显式的未来版本号。
- **影响**：修复前没有版本号的档案须经修复版重新保存才会写入标记。NBT 回归测试直接检查编码后的
  根标签及嵌套的技能实付账本；它不替代 Fabric Attachment 的完整落盘测试。

## D59 — 弹药走两级（回收品 → 原料 → 备弹），1% 损失落在卸弹而不是换弹

- **日期**：2026-12-06
- **背景**：B6 首版把「1% 损失」读成"换弹时把弹匣余弹退回备弹并扣 1%"，但本模型里弹匣随枪走，
  换枪不移动任何子弹，"退回"这个动作其实不发生在换弹。owner 的二次裁决把弹药链拆成两级：
  尸变体掉**弹药回收品**，铸造台把回收品回收成**弹药原料**点数，点数再铸成备弹。
- **决策 1（1% 落在卸弹）**：`economy.unload` = `loss_percent: 1` + `floor` + `minimum_loss: 1`。
  任何非空卸弹至少损失一份原料，所以「打空 → 卸弹 → 重铸」不是无损循环；二次卸弹是 no-op。
- **决策 2（换枪自动退弹）**：枪离开槽位时先卸弹再落位。否则换枪等于把余弹存进一个不再被读的地方。
- **决策 3（战利品只用小怪档）**：`table_enemy_loot_row` 索引的是 G2 自己的 104 个敌人，
  而本 mod 的尸变体是原版生物代理，逐行映射会是猜测。先对所有尸变体套用小怪-切割者组
  （1–22 行）的中位值（9%，1–3 件），精英/Boss 档（0.75–1.0，6–18 件）留待映射确定。
- **决策 4（普通击杀不给货币点数）**：货币是玩家绑定的点数，主要来源应是市场与日常任务，
  本切片没有那两块。科研点只沿天赋 `battle_006`（认清现状，1/2/3 点/杀）发放。
- **影响**：`economy.json` 的 `status` 从 `authored` 改为 `mixed`，逐字段标注「解码 / owner 裁决 /
  authored」。`reserve.magazines` 4 → 9。新增物品 `ammo_recyclable`。旧 `refund` 段删除。
  26.2 的 `Registry#getValue` 是 `@Nullable`（缺失返回 null 而非 air），两处新代码已据此写 null 检查。
## D60 — 物品目录的「解码 / 生成」分界，与战利品按数值分档

- **日期**：2026-12-06
- **背景**：原版 	able_EQ_info 1516 行里有 666 件装备。全表扫描确认三个字段是**空的**：
  `item_price_money/bullet/tech` 全为 0、`item_text_13` 全为 null、
  `item_suit_type_162` 全为 -1。真实价格不在物品行，而在 `table_price_info`
  （按品质 6 档：100/60 → 600/360）。
- **决策 1（分界写进数据）**：`catalogue.json` 的每一行都记 `provenance`，
  并在 `source` 段声明「名称/槽位/品质 = 解码；描述/价格/套装 = 生成」。
  这样后续解码补上某个字段时，不会被误当成一直是手的。
- **决策 2（正态而非均匀）**：每件物品的价格以它的品质档值为 μ、窗口 `±20%`，
  按正态分布取值后夹紧。均匀分布会让三分之二的物品堆在两端，档位的数字就失去意义。
  窗口宽度是 authored，改 `gen_catalogue.py --spread` 即重算。
- **决策 3（战利品按数值分档，不按名字）**：`table_enemy_loot_row` 的名称里没有精英/Boss
  标记、`monster_type_26` 全空，所以只能用数值切：普通 = 分数概率 / 1–4 件，
  精英 = 0.75 / 1–6 件，Boss = 1.0 / 1–18 件，另有 12 行不掉落。三档分别写到
  `economy.json`，由 `g2_boss`/`g2_elite` 标签路由。
- **影响**：新增 `Catalogue`/`CatalogueItem`/`CataloguePricing` 与
  `tools/gameplay/gen_catalogue.py`、`tools/gameplay/decoded/decode_enemy_loot.py`。
  `EconomyRules.Loot` 由单档改为三档。666 件物品**尚未注册成 MC 物品**：
  注册需要逐件贴图与模型，等美术就位。

## D61 — 物品文本/套装/价格改用构建表，图标作为重绘参考（部分取代 D60）

- **日期**：2026-12-06
- **背景**：D60 在 `table_EQ_info`（运行时行表）里查到 `item_text_13` 全 null、
  `item_suit_type_162` 全 -1、`item_price_*` 全 0，据此判定「描述、套装归属、价格只能生成」。
  后续在**构建表**里找到了真实数据 —— 这些值不是不存在，只是不在运行时表里：
  `table_equipment_info.item_text_30`（类型描述）/ `item_chat_31`（专属风味文本）/
  `item_suit_type_104`（套装归属）/ `item_price_money_rate_19` 与 `item_price_bullet_rate_21`（价格倍率）。
- **决策 1（构建表是文本与价格的权威源）**：装备的文本、套装、价格一律取
  `table_equipment_info`；`table_EQ_info` 只用于核对 1516 行覆盖面。
  `item_text` 是**按槽位共用**的模板（12 种），`item_chat` 才是每件独有的风味文本（665 种），
  两者分列导出，不再拼成一段。
- **决策 2（价格是真实倍率，不是生成值）**：变卖 = 基础价[品质] × `item_price_money_rate` ×
  U[0.8,1.2]；拆解 = 基础价[品质] × `item_price_bullet_rate` × U[0.8,1.2] × 1.05。
  反编译自 `MP_equipment_builder_main.get_EQ_price` 与 `PE_item_random_value_*`。
  因此 D60 的「±20% 正态取样」在真实值可用后**只是临时占位**，不是最终口径。
- **决策 3（套装归属存在）**：75 套全部有归属，共 230 件；其余 436 件 `item_suit_type = -1`。
  D60 关于「套装无归属」的结论**只对运行时表成立**，在此更正。
  档位语义：`suit_gain_map_LV_N` 是穿满 N 件的**累计**总加成，官方 `suit_gain_info_N` 是**增量**文案，两者都导出。
- **决策 4（显示换算只有两处例外）**：百分比词条 ×100；**护盾角度 ×2 成度数**；
  护盾回复延迟/绷带冷却/耐力回复延迟 按 1S→10%、2S→10%、0.5S→10% 折算成百分比。
  依据是逐档比对 `table_EQ_suit_info_show`（220 档中 219 档逐字吻合）。
  `plus_is_gain = false` 的词条在显示层一律呈现为减益方向。
- **决策 5（图标是参考，不是资产）**：导出 1516 张 PNG 供美术重绘参照，
  沿用 D5 / PLAN §7 决策 #8「占位图标、不复用原作像素」。**不得并入 `assets/g2xmc`**。
  文件名的数字与 `item_icon` 索引值不相等，映射靠「槽位分组 + 组内顺序」，
  已在 `docs/物品数据导出-使用说明-v0.1.md` §5 写死规则，不要自行推算。
- **决策 6（本次不改 `catalogue.json`）**：真实值已落库到 `item_tables.json`，
  但重算 `catalogue.json` 会动到 666 行既有数据与 `CatalogueTest` 的断言，
  按 owner 口径**另起一次**做。在此之前 `catalogue.json` 的 `source` 段仍然诚实描述其生成性质。
- **影响**：新增 `tools/gameplay/decoded/decode_item_tables.py`（pak → `item_tables.json`）、
  `tools/gameplay/decode_item_icons.py`（pak → PNG + 索引）、
  `tools/gameplay/export_item_catalogue.py`（JSON → `export/G2物品总表.xlsx`）、
  `docs/物品数据导出-使用说明-v0.1.md`。
  `export/icons/` 约 16 MB 入仓，理由是重跑需要 15 GB 的 pak 与两个外部工具，
  而美术会反复取用；与 `export/blender/` 存原作派生素材的先例一致。
- **仍未做**：`catalogue.json` 的重算；666 件物品的 MC 物品注册；套装效果接属性通道；
  逐件装备允许的词条池未展开。

## D62 — 物品目录接入导出表；价格口径以 D61 的倍率公式为准

- **日期**：2026-12-06
- **背景**：D60 的 catalogue 里描述为空、价格是按品质档 ±20% 正态生成、套装归属为空。
  D61 从**构建表**导出到 export/G2物品总表.xlsx，这三项都有真实数据。
- **决策 1（导出表覆盖生成值）**：catalogue.json 重新由
  	ools/gameplay/import_workbook.py 生成——描述 666/666 条、
  价格为**每件物品各自的**区间（不再是品质档推导）、套装归属 230 件、
  图标路径 666 条（仅作重绘参考，**不并入 ssets/g2xmc**，遵守 D61 决策 5）。
- **决策 2（品质以原始 dump 为准）**：导出表的「稀有度」列与原始 pak dump 有 2 行不一致
  （第 144 行 BAR-22 冰水酒、第 395 行；原始数据均为 NewEnumerator5 / LV_4_very_good）。
  对照原始 dump 的 item_LV_28 后判定 **dump 正确、导出表有误**，因此品质取 dump，
  并在 catalogue.json 的 disputes[] 里逐行记录，供导出侧核对。
- **决策 3（价格中点 vs 区间）**：表里存的是区间**中点**，区间本身一并保留。
  owner 要的「区间内正态赋值」落在**结算时**（CataloguePricing.draw），
  而不是写表时——这样物品的标价稳定、每次成交才浮动。
  注：D61 反编译得到的真实公式是 基础价 × rate × U[0.8,1.2]（均匀分布），
  与 owner 描述的正态分布不同；本实现保留正态取样但以真实区间为窗口，两者不冲突时以真实区间为界。
- **决策 4（顺带修掉的测试竞态）**：三个转换 GameTest 用 succeedWhen 在**第一个 tick**
  就抛错判定失败，而转换要到死亡被处理的下一 tick 才发生，导致随机失败（CI 上已出现两次）。
  改为「目标未达且尸体已消失」才判定失败。
- **影响**：CatalogueItem 增加 icon 字段、Price/Range 改为 double
  （区间含 226.8 这类小数）、Suit.SuiteTier 增加 channel/alue
  （套装效果可直接接线，不必解析文案）。Catalogue 的套装成员索引改为从 items 反推。

## D63 — 退弹按铸造比率折算，修正 3 铸 6 退 5 的材料套利

- **日期**：2026-12-06
- **背景**：经济审查（PR #10，P1）指出铸造与退弹的单位不一致：`press` 是
  **3 材料 → 6 发**，而 `unload` 把**每发按 1 材料**计价。于是「铸 3 → 得 6 发 → 退 6 发」
  返回 `6 - max(1, floor(6×1%)) = 5` 材料，**每轮净赚 2**，且退弹清零使循环可重复。
  玩家绑定货币挡不住这个循环，因为它只改余额不改来源。
- **决策 1（换算率只写在铸造表里）**：`EconomyRules.Press.materialPerRound()` 返回
  `scrapCost / rounds`，`materialFor(n)` 给出 n 发的材料值。退弹先按这个比率折算成材料，
  再扣 1% 损耗。**同一份算术服务两个方向**，不会各自漂移。6 发的材料值是 3，扣损耗后 2，
  严格低于铸造成本 3。
- **决策 2（损耗按材料计，不按发数计）**：损耗的意义是「往返一次的成本」，而成本发生在材料上。
  按发数算会得出「6 发扣 1 发」这种与货币无关的结论。改为按材料算后，
  `floor` + 最少 1 在两个单位上语义一致。
- **决策 3（清除发数与返还材料分开表示）**：`WeaponReserve.unload` 返回
  `Unloaded(roundsRemoved, material)`。1 发只值 0.5 材料，所以「清空备弹但返还 0」是合法结果；
  交互成功与否看 `changed()`（有没有动到备弹），不看金额。这修掉了审查 P2 指出的
  「手持与战斗槽退 1 发结果不同」——前者已改动却报失败，后者因提前返回没写回。
- **影响**：`economy.json` 无需改动（3:6 与 1% 都是既有值）；`unloadLoss`/`unloadReturn`
  的形参语义从「发数」改为「材料值」；两个 GameTest 与三个单测跟进新期望
  （100 发 → 49 材料，不再是 99）。新增 `pressAndUnloadNeverCreatesMaterial`
  （真实铸造+退弹循环，断言余额不增）与 `pressAndUnloadCannotBeArbitraged`（纯算术）。
- **顺带（审查 P3）**：`decode_item_icons.py` 的临时解包目录改用
  `tempfile.TemporaryDirectory`，把 `unpack()` 纳入上下文；此前解包抛错会遗留目录。

## D64 — 安全整改：命令分权、重进战斗不补资源、报文边界与限流

- **日期**：2026-12-07
- **背景**：issue #12 的网络审计（基准 `d1c8395`）指出四类问题：`/g2` 全分支无权限要求、
  退出再进战斗可补满资源、C2S 无限流、S2C 集合长度直接用于分配。整改记录见
  `docs/REVIEW-SECURITY.md`。
- **决策 1（两档权限门）**：`/g2` 分成 `admin` 与 `debug` 两档，都用
  `.requires(...)` 而不是在 lambda 里判断——`requires` 会让无权者连补全都看不到。
  `admin` 用 `Permissions.COMMANDS_GAMEMASTER`（与 `/gamemode` 同档）；
  `debug` 额外受 `-Dg2xmc.debugCommands` 控制，便于生产服整体关闭诊断命令。
  `info`/`combat`/`skill list`/施放自己的技能保持开放：它们是自助操作，服务端已有权威校验。
- **决策 2（重进窗口内保留消耗）**：进入战斗才 `refill` 是有意的（一次战斗应当从满状态开始），
  但不能变成「掉血就退出重进」。`CombatSession` 记录离开时间，30 s 窗口内重进时
  `CombatResources` 与 `G2Armor` 从各自的 carried map 取退出时的实际值。30 s 长于
  这些池的自然回复量，所以该操作比直接等回复更亏。窗口外仍照常补满。
- **决策 3（限额与越界即断连）**：`RequestBudget` 每玩家每通道 1 s 窗口，拒下的请求
  **静默丢弃**（回错误本身就要花掉限流省下的资源）。`PacketBounds` 在分配前校验集合长度与
  字符串上限，越界抛 `DecoderException` 让原版管线断连——对谎报自身报文结构的对端这是正确结果。
  `CombatSyncPayload` 的槽位数改为协议常量，不再从线上读。
- **决策 4（凭据与构建完整性）**：`dev_rcon.py` 从 `G2_RCON_PASSWORD` 读密码并拒绝非回环主机；
  wrapper 固定 `distributionSha256Sum`（官方发布值，与本机缓存实测哈希交叉验证一致）。
- **未完成**：Gradle dependency verification / locking（网络受限且需要 owner 裁定镜像哈希，
  详见整改报告）；`main` 分支保护与 secret scanning 属于仓库设置，代码改不了。

## D65 — 安全整改第二轮：调试 opt-in、按子命令分权、射击与控制分额度、报文布局不变

- **日期**：2026-12-07
- **背景**：审查者审 PR #13（``cf1dbcd``）后指出四处问题，全部成立：调试默认开启、
  ``skill`` 整枝被门拦住、射速额度低于自动武器发送速率、同一报文 id 下改了布局。
- **决策 1（调试默认关闭）**：``debugEnabled()`` 改为只有显式 ``-Dg2xmc.debugCommands=true``
  才为真。理由：默认开启意味着「没想过这件事的服务器」也会带上 ``/g2 marker`` 这类命令，
  默认值应当是安全的那个。开发便利由 ``build.gradle`` 的三个 run 任务显式传参保住。
- **决策 2（门按子命令，不按枝叶）**：权限门下移到 ``skill unlock``；``skill list`` 与
  施放技能对玩家开放。判据是「这个操作会不会替玩家花掉资源或改变权威状态」，
  ``unlock`` 会扣点数所以拦截，看列表和施放自己的技能不会。
- **决策 3（射击与控制分通道）**：``FIRE`` 24/秒、``CONTROL`` 8/秒。原先统一 12/秒低于
  自动武器 20 次/秒的发送速率，等于吞掉连射；且两者共桶会互相饿死。
  射击额度的作用只是给包速率设上限，真正的节奏仍由服务端 ``FireRateGate`` 决定。
- **决策 4（保留既有报文布局）**：``CombatSyncPayload`` 的槽位数前缀**保留**，
  解码时要求它等于 ``WeaponLoadout.SIZE``，不等则断连。同一报文 id 下删字段会让旧客户端
  从该字段之后全部错位，代价大于收益。
- **决策 5（生命周期规则显式化）**：重进冷却只对 ``Reason.MANUAL`` 生效；断线与重生
  清除冷却、照常满状态。原先对所有原因都记录离开时间，会让重连的玩家在 30 秒内拿不到
  满状态——与「重连应当满状态」矛盾。疼痛永不跨会话保留（它是延迟伤害，不是可囤积资源）。
- **测试**：单测 177 → 191，GameTest 99 → 100。新增测试都做了反向验证
  （删门 / 调低额度后精确失败）。
- **未完成**：SEC-07 依赖完整性校验与锁定；SEC-08 分支保护与 secret scanning（仓库设置）。

## D68 — issue #25 复审整改：行动门集中、工作簿预算、CodeQL 覆盖客户端、安全说明对齐代码

- **日期**：2026-12-08
- **编号说明**：D66 已被 issue #22 的分支占用（多个 `auto/*` 分支都引用它），
  为避免合并后重号，本条用 D68（D67 随后也被 issue #24 的分支占用）。
- **背景**：issue #25 复审已合入的 `main @ 83e751b`。两条 P1 中，依赖完整性属 PR #16，
  本轮不动；限流边界只需写清。三条 P2 为 CodeQL 覆盖面、工作簿预算、安全说明滞后。
  另有一条建议：把倒地/死亡/旁观者的可行动规则写下来并由共用入口执行。
- **决策 1（行动门集中一处）**：新增 `ActionGate`，`SkillExecutor.cast`、`CombatNetwork.handle`、
  `CombatRoll.act` 都改为调用它。此前只有翻滚检查倒地标志，技能入口完全没有，
  于是「倒地能不能放技能」取决于客户端发的是哪个包。规则写成表放在类注释里。
  装备与背包**不受此门约束**——复审也提醒不要把非战斗状态的合法操作误判为漏洞。
- **决策 2（工作簿预算）**：`read_workbook` 加成员数、单部件字节、解压总量、工作表数、
  行数、单元格数六个上限，全部经由 `_budget()` 一处。数值取自真实工作簿再留两个数量级，
  目标是拒绝病理输入而不误伤正常文件。另加两处顺带加固：`z.read()` 结果再校验一次
  （防中央目录谎报大小）、共享字符串越界给出可读错误而不是 `IndexError`。
- **决策 3（CodeQL 必须编译客户端）**：Loom 把 client 拆成独立源码集，原工作流只
  `compileJava`，客户端类从未进入数据库。改为两个一起编译，并**断言 client 类存在**——
  否则一次静默空构建仍会让 CodeQL 变绿，正是这条要防的失效模式。
- **决策 4（安全说明跟随代码）**：SECURITY.md 两处已过时（调试默认值、槽位数字段），
  改为与实现一致，并把开发与生产的差异单列一节。
- **测试**：GameTest 103 → 106，Python 10 → 20。
- **一次测试空转的教训**：`castingWhileDownedIsRefused` 第一版把门去掉后仍然通过，
  因为测试技能未解锁，施放本来就失败。补了健康状态下的对照断言后反向验证才成立。
  今后凡「应该被拒」的断言，都必须先证明同一动作在允许状态下能成功。
- **未完成**：旁观者分支无自动化覆盖（`setGameMode` 在 mock 玩家上不生效）；
  SEC-07 在 PR #16；连接层限流需部署方记录；分支保护/secret scanning/生产 RCON 由维护者核对。


### D68 修订（PR #26 二审后）

审查指出我在实现 D68 时引入了一处回归：把行动门放在 CombatNetwork.handle 入口一刀切拒绝倒地玩家，
删掉了 PLAN §8.1 明确保留的「倒地可开火副武器」。WeaponSlots#fire 本就实现该规则，
入口拦截把它覆盖了。

现行规则按**动作**而非按玩家裁决：倒地可开火（副武器，主武器仍被 WeaponSlots#fire 拒绝）与换弹，
不可开镜/近战/施法/翻滚。同时工作簿预算补上输出侧三处上限，天赋消费包的目录查询移到令牌之后。
### D68 修订二（Astra 终审后）

上一轮的修复只做了一半：恢复了「倒地可开火」，但没恢复「倒地能切到副武器」。
玩家手持主武器倒地时，select / cycle 是唯一能摸到副武器的路径，拦掉它们等于把
还击能力留在够不着的槽里。

规则已下沉到动作本身（WeaponSlots.select、WeaponSwap.cycle），指令与常规输入
共用同一实现，不再有一方绕过。倒地时仅副武器槽可达；cycle 直接跳到副武器槽，
空槽不赠枪。
### D68 修订三（复审 9dbb844 后）

WeaponSwap.cycle 原来直接调底层 select，只改服务端 ACTIVE map、不发 CombatSyncPayload，
所以 C 键换槽后客户端仍按旧槽开火；死亡与旁观还会落进未检查的分支。现在 cycle 委托
WeaponSlots.select——唯一同时应用规则与发送同步的入口，死亡/旁观直接返回 -1。

为让「确实发出过同步」可以断言（mock 玩家没有连接，出站包无法从网上观察），
CombatSyncPayload 增加测试观察者钩子，生产路径为 null。
### D68 修订四（复审 822c81 后）

上一轮加的静态观察者在 ServerPlayNetworking.send 之前触发，只能证明构造了快照，
删掉真实发推行断言仍然绿。已删除。

GameTest 的 mock 玩家本就用 EmbeddedChannel 建了真实连接，所以改为从 channel 的
outbound 队列读取 ClientboundCustomPayloadPacket 中真正的 CombatSyncPayload
（gametest/MockConnection）。这样删掉发推行会让测试失败，证明的是传输而非构造。
---

## D67 — 战斗态接管物品栏：收枪是三态的开关

- **日期**：2026-12-07
- **背景**：人工实机验收（issue #22 D）指出战斗态没有接管原版物品栏：快捷栏照常、
  可手持任意物品、可拆放方块（只有部分右键被拒）。owner 的口径是「战斗状态完全覆盖掉
  原版 MC 的物品栏和交互，只能用枪；收起枪的时候能与原版部分方块交互」。
- **决策 1（三态，而不是两态）**：规则需要区分「战斗态且持枪」与「战斗态但收枪」：
  - `NORMAL` —— 未进战斗，全部放行；
  - `COMBAT_DRAWN` —— 有激活武器槽：**世界整体关闭**，门/拉杆/床与工作台一样被拒；
  - `COMBAT_HOLSTERED` —— 战斗态但四把武器全收起：**device 白名单恢复**（沿用 D39 的
    门/拉杆/按钮/陷阱门/栅栏门/床），但**拆方块仍然一律拒绝**。
  这三条集中在 `CombatHandPolicy`（纯函数，服务端裁决与客户端预测共用一份，不复制规则）。
- **决策 1b（收枪只恢复方块交互，不恢复实体攻击）**：这是初审 BLOCK-ARCH-1 指出的
  「代码与口径矛盾」的正式答案。owner 裁定：**收枪后仍然不能徒手打任何实体**
  （生物、村民、盔甲架都不行），因为 PLAN §8.1 的口径是「only guns and melee」。
  device 恢复、近战与枪械可用，这三者并不矛盾：门是「与世界交互」，打怪是「造成伤害」。
  由 `CombatHandPolicyTest.sheathingDoesNotRestoreHandAttacks` 与
  `SliceGameTest.sheathedCombatStillRefusesHandAttacks` 双向锁住，防止下一个人把它
  当成遗漏「修好」。
- **决策 1c（创造/旁观豁免收进同一个函数）**：初审 BLOCK-TEST-1：服务端四处回调都判
  `CREATIVE/SPECTATOR` 放行，客户端一处都没判，于是创造模式玩家在战斗态被客户端拦死。
  现在 `CombatHandPolicy.isManagedPlayer(Player)` 是唯一判据，两侧都调它，
  `SliceGameTest.creativeAndSpectatorAreExemptFromCombatRules` 锁住三种模式。
- **决策 1d（游戏态未知时不算受管）**：复审 NOTE 指出 `Player#gameMode()` 是 `@Nullable`，
  客户端 `AbstractClientPlayer` 在 `PlayerInfo` 到达前（登录/重生的最初几 tick）返回 null。
  口径定为「**未知 = 不受管**」：那几 tick 里客户端本就无从判断模式，拦下来只会误伤正常交互；
  放行最多让客户端多预测一次，服务端仍用真实模式裁决。判定拆成纯函数
  `isManagedMode(GameType)`（可接受 null）供单测锁定，`isManagedPlayer` 只是取模式再转发。
- **决策 1e（客户端逻辑端过滤）**：终审第 1 点：客户端注册的四个交互回调是**两端共用事件**，
  而集成服（局域网）里客户端与服务端同进程。不过滤 `level.isClientSide()`，
  就会用**主机**的 `ClientCombat` 镜像去裁决访客的交互。现在四个回调在
  `!level.isClientSide()` 时一律 `PASS`，客户端这一半只为本地玩家作答，服务端仍是所有人的权威。
  HUD 与滚轮没有 `Player` 参数，改走 `managedStance()`：取本地玩家，无玩家或豁免模式读作 `NORMAL`
  （即显示原版 hotbar，避免「hotbar 被藏起来又没有玩家可问」）。
- **决策 1f（豁免规则覆盖全部手部路径，不只方块回调）**：终审第 2 点：创造/旁观豁免原先只在
  方块回调里有，HUD、滚轮、`LocalPlayer#drop`、服务端 `handleSetCarriedItem`/`handlePlayerAction`
  都没判。现在**每一条**手部与快捷栏路径都先问 `isManagedPlayer`，
  `everyHandRuleHonoursTheSameExemption` 覆盖这条。
- **决策 1g（CYCLE 必须走发快照的入口）**：终审第 1 点：`CYCLE` 原先直接调底层
  `WeaponSwap.cycle`，它只写 ACTIVE map、**不发快照**；而客户端判断门/拉杆是否可用靠的是
  **镜像槽位**。于是「收枪 → 按 C」会出现服务端已持枪拒绝、客户端仍按收枪预测，直到别的动作
  触发同步。这一条与 #26 的整改重合：#26 已把 `WeaponSwap.cycle` 本身改为委托
  `WeaponSlots.select`（唯一同时应用规则与发送同步的入口），因此本分支**不再保留自己的发送层**，
  也不保留 `sendCount` 计数——叠在 #26 上会变成重复发送。测试读 `MockConnection` 从真实
  `EmbeddedChannel` 取出报文，断言 C 发**一条**正确槽位的同步，再按 C 而槽位没动时是**零条**。
- **决策 1h（右键实体单独拦，救人显式例外）**：终审第 2 点：右键实体是**独立的 Fabric 入口**，
  左键攻击与使用物品都覆盖不到，所以持枪时仍能开村民交易。现在两端都注册 `UseEntityCallback`
  （覆盖决策 6 原先「不动该事件」的说法）。救倒地队友是唯一例外，在监听器里**显式先判**
  （`isReviving`），不依赖注册顺序——Fabric 事件在第一个非 `PASS` 处截断，靠顺序等于埋一个静默故障。
  收枪**不恢复**实体交互（只恢复方块白名单），由 `combatRefusesRightClickingEntitiesInBothStances`
  锁住，救援由 `aDrawnCombatPlayerRevivesADownedAlly` 通过 **已注册回调链**驱动并断言目标真被扶起。
- **决策 1i（倒地不改姿态）**：终审第 2 点补充：倒地时按 X 会走 `firstOccupied()` 直接装备，
  而它能是**主武器**——正是 `ActionGate.canSelectSlot` 明确拒绝的槽。现在倒地时 X 不改变姿态
  （`toggleHolster` 直接返回），副武器仍靠 C 跳到已有副武器槽；姿态没变时不发同步。
- **决策 2（收枪是显式动作）**：`WeaponSwap.toggleHolster` 把激活槽置为 `-1`，而不是让
  `cycle` 绕过所有槽。这样「收枪」是可判定、可同步的状态（`CombatSyncPayload.activeSlot`
  本来就是 `-1`，**报文布局不变**）。收枪的枪 `canFire` 自然为 false，不能用来偷偷开火。
  键位 `X`，避开已占用的 F/G/Z/C/H/Y/Alt/T。
- **决策 3（隐藏 hotbar 用 `replaceElement` 而不是 `removeElement`）**：Fabric 的
  `removeElement` 是**单向**的（层上的 `isRemoved` 一旦置位无法恢复），而 hotbar 必须在退出
  战斗后回来。`replaceElement` 每帧可逆，且能借 Fabric 自己的 `HudMixin`，**不需要我们写
  Mixin**（AGENTS §4 Fabric 优先）。
- **决策 4（实体攻击用 `AttackEntityCallback`，不用 `ALLOW_DAMAGE`）**：`QuickMelee` 用的是
  同一个 `playerAttack` DamageSource，在伤害层无法区分 H 键近战与左键；用
  `AttackEntityCallback`（挂在 `Player#attack` 上）天然放过 `QuickMelee`，H 键近战保留。
- **决策 5（哪些必须写 Mixin）**：Fabric 覆盖不到的三处才写，其余全部走官方事件：
  - 服务端 `handleSetCarriedItem`（数字键/pick-block 切槽的权威点，且原版不回包，
    拒绝时必须自己回 `ClientboundSetHeldSlotPacket`）；
  - 服务端 `handlePlayerAction` 的 `DROP_ITEM` / `DROP_ALL_ITEMS` / `SWAP_ITEM_WITH_OFFHAND`
    （拒绝后补 `ClientboundSetPlayerInventoryPacket`，否则客户端留 ghost 叠）；
  - 客户端 `LocalPlayer#drop`（它在发包**之前**本地扣物品）。
  **不拦 `Inventory#setSelectedSlot`**：服务端自己的 `ClientboundSetHeldSlotPacket` 也要走
  它，拦了会把纠正包一起吃掉，客户端会卡在错误槽位。滚轮用
  `ClientHotbarScrollEvents.ALLOW`，数字键由服务端拒绝并回包。
- **决策 6（`UseEntityCallback` 由本分支加锁，救人显式放行）**：原先是 `CombatDamage`
  独占该事件处理右键实体（救人），本分支因此不动它。终审指出漏了普通实体交互，改为两端
  都注册，救人改由决策 1h 的 `isReviving` 显式放行，而不是靠谁先注册——见决策 1h。
- **测试**：单测 `CombatHandPolicyTest` 5 项（三态解析、hotbar 隐藏、四类手部动作、
  收枪恢复 device 但不恢复拆方块、战斗外全放行）；GameTest
  `sheathingRestoresDeviceInteractionButNotBreaking` 走真实 `setCombat`/`holster`，
  断言收枪后门可用、拆仍拒、且 `canFire` 为 false。
  反向验证：把 `COMBAT_DRAWN` 改回按 device 判定 →
  精确失败 `a drawn weapon must refuse the lever on tick 0`。
- **与 D39 的关系**：device 白名单本身不变，变的是「什么时候生效」——从「战斗态始终生效」
  收紧为「只有收枪时才生效」。D39 的方块分类仍然有效。
- **未覆盖**：客户端预测无法无头测试——**拆不动 / 放不下 / 无 ghost / 收枪后能开门 /
  hotbar 真的消失了**，都需要人工实机复验；hotbar 隐藏在小窗口与大 GUI 比例下的观感也
  需要显示会话。这些已写进 PROGRESS。

---

## D72 — M0 状态归属先成文，再开 M2；世界级身份用 SavedData，不复用既有注册表

- **日期**：2026-12-08
- **背景**：M2（营地生成、登记、授权、工位绑定）要在现有代码上新增「世界级营地」这一层。
  在此之前必须先写清现有状态的归属，否则新层会和「玩家档案」「18 个会话静态字段（15 个类）」
  「方块实体 NBT」三条既有写入路径互相踩。审查组对 PR #27（`FacilityAuthorization` 内核）
  的评估也把「M0 未做」列为开工前置之一。
- **决策 1（先文档，后代码）**：M0 本轮只产出 `docs/STATE-OWNERSHIP-M0.md`，
  不新增 Java 文件、不新增测试、不动版本矩阵。理由：M2 的写入边界一旦定错，
  后面方块、UI、网络都会照着错的边界写，改起来比改文档贵得多。
  （唯一的例外是审查后单独补的 `NoiseBus.clear()`，见下方「发现」，它不混在文档提交里。）
- **决策 2（现有只有三个状态域）**：持久化玩家（`PlayerProfile`，Fabric attachment + Codec）、
  会话玩家（**18 个** `static Map<UUID,…>` 字段，分布在 **15 个类**；两个出口
  `CombatLifecycle.exit` 与 `ServerState.reset`）、
  世界（两张按维度索引的静态表 + 方块实体 NBT）。**没有** `camp` / `campId` / `worldId` /
  营地边界 / 设施——M2 要从零建立，现有代码里没有可「接入」的替代物。
- **决策 3（世界级状态用 `SavedData`，跨维度取主世界那份）**：营地、通讯台与设施绑定属
  **世界存档级**，新增独立 `SavedData` 承载。**首免台账必须跨维度共用**（玩法稿 §2：
  「同一世界，每类设施仅第一次购买免费，不按维度另算」），所以取
  `server.overworld().getDataStorage()`（`ServerLevel.java:271` 就是这么用的），
  **不要**用 `level.getDataStorage()`——那是按维度各存一份（`ServerChunkCache.java:102`）。
  **不复用 `MarkerRegistry`**——它是「当前已加载区块」的运行时集合，关服即清，语义相反。
  也**不塞进 `PlayerProfile`**：授权属营地、余额属玩家，混在一起会让「谁付钱」变模糊。
- **决策 4（身份不用坐标，也不用 `SavedData` 根键）**：营地 id 用稳定 UUID，
  **随营地记录建立时生成**并持久化——不要等玩家登记撤离点才生成（登记是撤离资格，不是营地身份）。
  `worldId` 必须**每个存档唯一且持久**；**不能用 `SavedData` 的根键当 id**，那个键是所有存档共用的常量。
  坐标会因结构移动与区块卸载而失效，同样不能当身份。
- **决策 5（设计稿已定的规则，直接照做，不留待定）**：以下四条在
  `GAMEPLAY-DESIGN-v0.2.md` §2（PR #19 分支，**尚未合并**）已经写死，M0 不重新讨论：
  ① 拆除**不恢复**首免（拆工作站只解绑、拆通讯台只停用营地，区块卸载不算拆除）；
  ② **任何玩家**用**自己的申购点**购买该台公用绑定权，绑定权是公用的，不按使用者重复扣费；
  ③ **只有免费首购**才检查半径内有无对应初级工作站，有则记「不送」且不留补发资格，无才掉 1 个；
  **付费购买始终不赠送**；④ 首免台账跨维度共用。唯一真正没写的规则是**退款／易主**。
- **决策 6（结算必须可恢复，不能「先扣再写」）**：PR #30 复审 P1 指出上一版写成了
  「先 `Profiles.get` → `Economy.spend` → 再写营地 `SavedData`」，读起来像可接线方案，**它不是**。
  两份状态**独立落盘**（玩家 attachment 跟着玩家存档，营地台账跟着世界存档），
  同一 tick 执行也不能保证同一次提交：中断在扣款之后、写台账之前，就是「扣了钱没授权」。
  所以必须按 #19 的 M2 规范做可恢复的结算协议：先持久化结算意图 →
  改两侧 → 标记完成；两侧各自按结算 id 去重；重放幂等，**任何情况下不二次扣款**；
  赠品掉落有独立去重标记；验收**必须包含中断后重载**，不能只测正常停服。
- **发现（已修）**：`noise/NoiseBus` 的 `lastPosition` / `lastRadius` 原本是两个裸静态字段、
  **没有任何清理路径**，违反 D34。已补 `clear()` 并在 `ServerState.reset` 调用。
  **只在关服清，不在断线清**（这是服务器级的一条记录，不是按玩家的状态）；
  **空记录不算丢弃 1 条**（返回值只在真有记录时是 1）。
  由 `theServerResetDropsTheNoiseRecord` 锁住**接线**——删掉 reset 里的调用 →
  `ServerState.reset must drop the noise record, radius was 11.2`；
  另由 `clearingAnEmptyNoiseRecordReportsNothing` 锁返回值。
- **影响面**：文档提交只新增 `docs/STATE-OWNERSHIP-M0.md` 与 `docs/README.md` 的一行索引；
  另有独立的 `fix:` 提交给 `NoiseBus` 补 `clear()`（+2 GameTest）。都不改变玩家可见行为
  ——`NoiseBus` 的读者只有调试命令。
- **未实现 / 不决定**：`FacilityAuthorization`（PR #27）仍是 owner 草稿，`base` 挂在
  尚未合并、当前 `CONFLICTING` 的 PR #19 上。本决策不决定它的去留，也不声称 M2 已开工。

---

## D73 — M2 内核落在 main 上，结算协议进内核本身

- **日期**：2026-12-09
- **背景**：D72 的文档已合入 main（`0c160e3`）。owner 指定继续推进 M2 落地。
  PR #27 的 `FacilityAuthorization` 规则内核已通过审查，但它叠在未合并的 #19 上，
  且审查组当时提了两个缺口：**「谁付钱」没进模型**，以及**原子性只是约定**
  （`plan` 返回一个 `Plan`，由调用方自己应用，没有机制保证两侧一起提交）。
- **决策 1（基于 main 重新切，不叠 dot 分支）**：内核搬到 `origin/main` 的新分支上。
  why：叠在会移动的树上干活，每次 rebase 都要重解，而且 #19 当前 `CONFLICTING`。
- **决策 2（付款人进 `Quote`）**：`quote(...)` 增加 `payer` 参数并记录在 `Quote` 里。
  why：余额属玩家、授权属营地，不记付款人则这笔支出无从审计。`plan` 复验时用
  `quoted.payer()` 重新报价，保证扣的是当初报价的那个账户，不是确认时碰巧在线的那个。
- **决策 3（结算协议进内核，不是「以后再补」）**：新增 `FacilitySettlement`，
  把 `场景意图 → 两侧效果 → 标记完成` 做成可重放的三段，并定义两个端口
  `Journal`（意图存储）与 `Effects`（三个幂等效果）。`recover()` 在启动时补齐未完成项。
  why：**这是 D72 决策 6 的落地形式**。玩家档案与世界台账独立落盘，同一 tick 也不等于
  同一次提交；不在内核里把这层做出来，接线的人一定会写成「先扣再写」。
  接口只定性质、不定存储格式（`SavedData` 的文件布局仍未定，属 D72 §3b 的待定项）。
- **决策 4（幂等在效果侧，不靠调用方自觉）**：`Effects` 的每个 `applyX` 都先问
  `xApplied(settlementId)`。`Journal.save` 在效果之前写一次意图，最后写一次完成标记。
  why：恢复路径就是「把没做完的整个重放一遍」，只有效果本身幂等，重放才安全。
- **决策 5（`FeeKind` 取自报价，不取自金额）**：写成 `plan.fee() == 0 ? FIRST_FREE : STANDARD`
  是错的——**零元标准价**是一次真实的付费购买（不消耗首免、不赠礼）。
  测试 `zeroStandardFeeStillDoesNotAcceptAnExpiredFirstFreeQuote` 就是为这条存在的。
- **决策 6（负数标准价改成 `Refusal`，不抛异常）**：`plan` 原来会抛 `IllegalArgumentException`，
  与其它所有拒绝路径的失败模式不一致。新增 `Refusal.INVALID_STANDARD_FEE`。
  `quote` 仍抛——那是构造参数错，与「这个购买被拒绝」不是一回事。
- **测试**：从 #27 的 7 条扩到 **25 条**单测（`FacilityAuthorizationTest` **12** +
  `FacilitySettlementTest` **13**）。补的是审查组点名的四个口子：null 入参、负数标准价、
  同营地连续购买、付款人记录；另加结算的四种中断点。
  （第一版这里写的是「13 + 8」，实际一直是 12 + 9——数字和清单又不同源，PR #32 NOTE-1 抓到。）
- **PR #32 复审的三条必修（API 形状，接线前必须改）**：
  1. **`settle` 不再自己生成结算 id**，改为收调用方的 `settlementId`，重复 id 返回
     `Duplicate` 且不扣款。原因：内部 `randomUUID()` 会让「同一次操作的重试」变成两笔结算，
     双击就是二次扣款。`Settled` 同时返回 `resultingWorld` / `resultingCamp`，
     调用方不必再回存储重读——正是这个「留一手」让旧版看起来能用。
  2. **余额带属主**：`Balance(owner, amount)` 替代裸 `long`，且必须等于 `quoted.payer()`。
     旧版允许「报价给 Alice、余额查的是 Bob」通过，然后按 Alice 扣款。
  3. **`recover` 的前置条件写进接口**：它不重读台账，因此必须在本世界接受任何新结算之前完成；
     `recovered(boolean)` 就是这个闸门。旧版只写「每次启动都可以调」，没有声明顺序。
- **另修 NOTE**：测试替身的 `applyAuthorization` 原来无条件把设施加进世界认领，与接口注释相反，
  导致「付费不消耗世界首免」在结算层**没有任何断言**（只有 `plan` 层测了）。替身改为按
  `kind()` 分支，并显式断言付费结算后 `claimedInLedger` 仍为空。
- **反向验证（四处，均精确失败后恢复）**：
  1. 去掉 `Effects` 的幂等判断 → `recovery must not debit the player again ==> expected: <1> but was: <2>`
     （**双重扣款**，这正是协议要防的）；
  2. 去掉过期报价校验 → 3 条失败，含 `expected: <STALE_QUOTE> but was: <Plan[fee=0, ...]>`；
  3. 允许付费购买带赠品 → `the record refuses an impossible combination`；
  4. 去掉重复 id 检查 → `a double click must not be two settlements`；
     去掉余额属主检查 → `a quote priced for Alice must not be approved against Bob's money`；
     替身改回无条件认领 → `the double starts empty, so a paid purchase has to leave it empty`。
- **PR #32 复审第二轮的三条必修（闸门形同虚设）**：
  1. **`recovered()` 从未被 `settle` 调用**——它只是把传入的 boolean 原样返回，等于没约束。
     现在改为**真正的占位**：同一 camp×facility（免费购买还包括 world×facility）有未完成意图时，
     新的结算对该键返回 `Pending`（不是 `Refused`，因为「还没恢复完」不是拒绝），
     **不相干的键照常放行**——一个卡住的条目不能拖住别的。
  2. **同一 id 的未完成态不能只回 `Duplicate`**：现在分三种——已完成 → 返回原收据；
     未完成 → **续跑**（效果按 id 幂等，所以「扣款后响应丢失」是重试而不是二次购买）；
     付款人或设施不符 → `Mismatched`，**绝不返回旧记录**，否则错配的请求会以为自己的购买成功了。
  3. **持久写入必须只有一个入口**：`apply` 里已经调 `Effects.applyAuthorization` 并标完成，
     却又把快照返回给调用方「提交」——那是第二条写入路径，调用方拿旧快照写回会覆盖后来的购买。
     `Settled` 现在**只返回收据**，快照字段已删除。
- **PR #32 复审第二轮的另外两条**：`recover` 改为 `Recovery(completed, blocked)`，
  **一条失败不会中断其余**（「暂时做不了」与「已持久完成」分开报告）；
  `Journal.unfinished()` 的契约写明必须返回快照。
- **PR #32 复审第三轮（受理边界必须读权威台账）**：上一轮的占位只覆盖「有意图在飞」，
  没覆盖「这张报价是照着已经变了的台账定的」。A 挂起时挡住 B，但 A 完成后 B 的**旧**
  免费报价又会被按旧快照判为免费 → 一份首免两份。修法：新增 `Ledger` 端口，
  `settle` 在受理边界**自己读**世界台账与营地授权再 `plan`，不再接受调用方快照。
  旧免费报价得到 `Refusal.STALE_QUOTE`，必须重新报价，且只能按付费购买。
  另三处：`Recovery` 改为 `Map<UUID, Failure(reason, permanent)>`
  （`Effects.Unavailable` = 可重试，其它异常 = 需人工），`recover` **从不释放**可能已扣款的意图；
  `Mismatched` 不再携带旧记录。
- **付款边界不在本内核（留给 #31）**：不同营地是不同台账键，但是**同一个钱包**。
  同一玩家的付费意图在扣款前挂起时，不能再用「已承诺的那笔余额」走另一营地的购买。
  这属权威付款适配器（预留余额，或按 payer×currency 串行化），M0/本切片不接真实存档。
- **PR #32 复审第五轮（同营地占位分支从未被测试覆盖）**：`firstUnfinishedFor` 的 `sameCamp`
  分支此前**没有任何测试能让它为 true**——把 `sameCamp` 强制改为 `false`，全套仍然全绿。
  它保护的是**付费购买的二次扣款**：付费不占世界键，同一营地第二笔只靠它挡。
  已补 `anUnfinishedPaidIntentBlocksASecondPaidPurchaseAtTheSameCamp`，并用同一 probe 验证
  会精确失败。另采纳三条 NOTE：`plan` 降为**包内可见**（`settle` 是唯一入口，公开它即可
  「配对错账户」绕开校验）；`Ledger`/`Effects` 的 Javadoc 明说**两者必须指向同一份存储**；
  `Recovery.permanent()` 的永久占键需要明确的人工处置流程，已列入 #31 验收。
- **验收**：`build --rerun-tasks` **237/237（27 类）**；`runGameTest` **127 全过**；
  camp 两个测试类 **12 + 22 = 34**。
- **反向验证（三处新增，均精确失败后恢复）**：
  1. 去掉占位 → `expected: <Pending> but was: <Settled>`；
  2. 未完成 id 当重复处理 → `retryingAnUnfinishedIdResumes...` 失败；
  3. 去掉错配检查 → `a mismatched request must not be told its own purchase succeeded`。
- **未实现 / 不声称**：
  - **没有接线**：没有方块、掉落、UI、网络、存档实现；`Journal`/`Effects` 没有任何生产实现。
  - **并发未测**：两人抢同一首免的用例属集成/双人服，纯类测不了。内核只保证
    「同一结算 id 重放不出重复」，不保证「两个不同结算 id 抢同一个首免」——那要靠
    调用方在服务端单线程里重读台账，D72 已写明。
  - 「中断后重载」的**真实**重载未测，用的是内存 Journal 模拟重启。
  - PR #19 / #27 的合并顺序仍未定。

---

## D74 — issue #31 切片：真实世界存档 + 可恢复结算 + 临时交互

- **日期**：2026-12-09
- **背景**：D73 的内核是纯逻辑，`Journal`/`Effects` 没有生产实现，等于不能接线。
  issue #31 要求先用**一种设施 + 两个已激活营地 + 仅测试可用的服务端入口**跑通，
  并验证「已扣款、未授权」时重启能补上授权而不再扣一次。
- **决策 1（世界级用 `server.getDataStorage()`）**：营地、首免与回执放
  `CampSavedData`，挂在**服务端级**存储。理由与 D72 一致：首免按世界一次，
  放维度级会变成每个维度一次。
- **决策 2（26.2 的 `SavedData` 没有 save/load）**：它只有 `setDirty()`，序列化全由
  `SavedDataType` 的 `Codec` 承担。所以实现只持有状态，字段变更后 `setDirty()`；
  `roundTrip()` 用 `NbtOps` 跑同一对 encode/decode，测试用它在不重启的前提下模拟重载。
- **决策 3（Journal 与 Ledger 是同一个对象）**：`CampSavedData` 同时实现两个端口的后端，
  `reader()` 与写入方法操作同一批 map。审查组第 4、5 轮反复要的「受理读的必须是效果写的」
  由此成为结构性事实，不再靠调用方自觉。
- **决策 4（`worldId` 首次生成后持久化）**：不用 `SavedData` 的根键——那是所有存档共用的常量
  （D72 §3d 已写明）。首次访问生成 UUID 并随存档写出。
- **决策 5（回执取代「journal + 完成标记」两份记录）**：一条回执同时记
  paid / authorized / giftDone / complete。两份记录会漂移；一份不会。
- **决策 6（恢复先于任何新结算）**：挂 `SERVER_STARTED`，先 `recover` 再清预留。
  与 D73 的闸门要求一致，这次是真正执行而不只是声明。
- **决策 7（余额预留按 payer × currency）**：扣款持久化后释放。这样「另一营地用同一钱包」
  在扣款落盘前看不到那笔钱；落盘后再买就只剩余额本身，不会重复预留。
- **决策 8（无效营地在写意图前拒绝）**：未知 / 停用 / 异维度都不写回执、不扣款、不占首免。
  「未激活营地」不是「空授权的合法营地」。
- **决策 9（赠品无可赠则记「不送」）**：`WEAPON_VAULT` 与 `EXPEDITION_MEMBER_STATION`
  目前没有物品。按设计「没有对应初级工作站就不送、也不补发」，`applyGift` 直接把
  `giftDone` 置真，而不是抛永久失败把键锁死。
- **决策 10（通讯台临时交互，GUI 留给美工组）**：`camp_terminal` 方块右键登记营地并把
  购买选项打印到聊天，购买走 `/g2 camp buy`（`requires(admin)`）。服务端入口
  `CampPurchases.buy` 不随 UI 改动，美工组接 GUI 时只换前端。
- **反向验证（三处，均精确失败后恢复）**：
  1. `paymentApplied` 恒假 → `recovery must not charge again: 420 should still be 460`
     （**真的二次扣款**）；
  2. 回执不记录已扣款 → 2 条单测失败；
  3. 免费购买不消耗世界首免 → `the world first-free must be consumed`。
- **验收**：`build --rerun-tasks` **247/247（28 类）**；`runGameTest` **132 全过**，连跑两次稳定。
- **未覆盖 / 不声称**：
  - **真实进程重启**没测，用的是 codec 往返。
  - 赠品**物品实体**被玩家捡走后再重启：测的是回执上的 `giftDone`，不是实体本身。
  - 双人服实机未做；跨维度争首免在单进程里构造，不是两个真实客户端。
  - 付费入口**仍然关闭**（命令是 admin-only），issue #31 的验收项未全部通过前不开。

### D74 修订（PR #32 复审 5 条必修）

1. **玩家侧扣款台账**：`PlayerProfile.schemaVersion` 3 → 4，新增 `settled`（结算 id 列表，
   上限 `SETTLED_KEEP = 64`）。`applyPayment` 先问 `hasSettled`，只有没记录才 `Economy.spend`
   并 `markSettled`。**为什么必须这样**：余额与世界回执**分别落盘**，「回执 paid=false」不能证明
   没扣过款；而玩家档案与余额在同一份存档里，所以它才是权威的「这笔扣过没有」。
   修复前，回执丢失 paid 标记会让恢复再扣一次。
2. **恢复不只在启动**：`SERVER_STARTED` 的全局恢复跑在**无人在线**时，付费意图因此永远卡住。
   新增 `CampPurchases.recoverFor(server, payer)`，挂在玩家 JOIN，只处理该 payer 的未完成回执。
3. **预留由每次 `buy` 独占，`finally` 恰好释放一次**：旧代码在 `applyPayment` 内释放，
   后续步骤失败时会**多释放一次**（扣掉别人的预留）；而 `Pending`、已完成重试、异常路径
   根本不释放。现在所有非扣款结果都释放，且只释放一次。
4. **赠品资格由服务端计算**：`buy` 不再接受 `giftDue` 参数。`FacilityGift.isGiftDue` 在
   通讯台半径 `SEARCH_RADIUS = 16` 内查同类工作站，有则不送。付费购买恒不送。
   （原来命令永远传 `true`，等于 UI 可以给自己发一台工作台。）
5. **货币是信用点**：owner 裁定 **信用点（`Currency.CREDITS`）就是设计里的「申购点」**，
   不是科研点。`STANDARD_FEE = 40` 一并作为定价记录在案。
6. **拆通讯台停用营地**：`CampTerminalBlock` 通过 26.2 的 `affectNeighborsAfterRemoval`
   （`onRemove` 已不存在）调用 `deactivateCampAt`；活塞移动不算拆除。
   **同坐标重新放置会重新激活同一个营地**（`registerCamp` 在 inactive 时复活而不是新建），
   否则玩家拆一次就丢掉已买的授权。
7. **小的 NOTE 一并处理**：回执的 `complete` 也参与 OR（重放不会撤销已完成）；
   `receipts` 改 `LinkedHashMap` 让 `unfinished()` 的顺序可预期；
   `Facility`/`FeeKind` 解码遇未知名字给可读错误而不是整档失败；
   `Mismatched` 映射为 `Rejection.SETTLEMENT_ID_REUSED` 而不是 `STALE_QUOTE`；
   `FacilityGift` 注释与实现对齐（无物品记「不送」，不抛永久失败）。
- **反向验证（新增两处，均精确失败后恢复）**：
  1. 让 `applyPayment` 忽略玩家台账 → `the replay must not charge again: 420 should still be 460`；
  2. 把 `finally` 改成只在 `Refused` 时释放 → `a retry of a settled id must release its
     reservation, was 80`（两笔泄漏叠加）。
- **验收**：`build --rerun-tasks` **253/253（28 类）**；`runGameTest` **135 全过**。
- **仍未做/不声称**：方块没有 model/lang/texture（美工组）；玩家与通讯台的距离校验
  （admin-only 期间可接受，正式付费入口前必须补）；`PlayerProfile` 升到 schema 4 后
  旧档按既有 `SchemaCompat` 规则读取（缺 `settled` 视为空，已有测试）。

### D74 修订二（PR #32 复审第二轮）

- **A. GameTest 不可重复**：`theGiftIsDecidedByWhatIsAlreadyInTheWorld` 在世界里放了压机却不清理，
  而 `run/gametest/world` 是持久目录 → 第二次跑必失败。已改为 `finally` 里恢复为空气，
  **连跑两次确认 136 全过**；反向验证（禁用清理）能复现 `no workstation near the terminal`。
  **教训**：GameTest 写世界必须自带清理，不能依赖测试结束后的世界重置。
- **B. 「未知回执不炸整档」原先只是声明**：`Codec.listOf` 严格，一条坏条目让整列表解析失败；
  `SavedDataStorage.readSavedData` 把解析失败变成「无数据」，`computeIfAbsent` 随即新建空台账，
  **下一次保存还会覆盖旧文件**——这是整档数据丢失，不是「可读的 per-entry 错误」。
  现在 `lenientList(...)` 逐条解码、坏条目丢弃并记日志，用于 `camps` 与 `receipts`；
  `world` 缺省时生成新 id 而不是让整档失败。测试**真的注入** `FOURTH_FACILITY` 并断言其余数据存活。
- **C. `recoverFor` 原先没有测试，且同步顺序有误**：`aLostPaidFlag` 走的是全量 `recover`，
  JOIN 钩子没人测；而且 `Progression.publish` 在恢复**之前**，恢复若扣款，客户端会先收到旧余额。
  现在 `recoverFor` 提到 `publish` 之前（注释说明原因），并新增
  `aStalledChargeIsFinishedWhenThePayerIsRecovered`：两个玩家的未完成回执，只有指定的 payer 被扣款，
  另一个（在线且有钱）**不受影响**。反向验证：去掉 payer 过滤 → 该测试精确失败。
- **NOTE-1**：`everyNonChargeOutcomeReleasesItsReservation` 补了 `Pending` 一档。
- **NOTE-5（`SETTLED_KEEP = 64`）**：保留窗口按「回执在未落盘前的最长重试期」估计，
  远大于实际（一次购买只有几 tick）。超窗后若某张极老回执的 `paid` 丢失，理论上仍可能二次扣款，
  但目前没有路径能让回执存活那么久而不被完成或转入人工处理。
- **NOTE-4（反向残余）**：本轮只闭合「二次扣款」。**反方向——世界回执 `paid=true` 但玩家档案没落盘
  ——玩家会拿到一份未扣款的授权**。这是两份存档无法原子提交的另一侧，取舍是
  **「宁可少收、不可多扣」**；是否需要对账留待 #31 决定。
- **NOTE-6（活塞）**：活塞移动不触发停用，通讯台已不在原坐标而旧营地仍 `active`，设计没写这一语义。
  暂记为**待 owner 裁定**（移动算拆除 / 迁移 / 忽略），不自行决定。
- **验收**：`build --rerun-tasks` **255/255（28 类）**；`runGameTest` **136 全过，连跑两次**。

### D74 修订三（PR #32 复审第三轮，APPROVE + 6 NOTE）

- **先纠正我自己的一个错误结论**：修订二里我写「一条坏条目会让 `readSavedData` 返回 null、
  整档丢失、下次保存覆盖」。实测（探针直接按 storage 的方式读取）：`SavedDataStorage.readSavedData`
  用的是 **`resultOrPartial`**，而列表类错误是**部分结果**，因此台账**没有丢**——坏条目被丢弃，
  其余照常返回，只是多打一条 error 日志。真正会返回 null 的只有「`data` 整个不是 compound」这一种。
  所以修订二的宽松解码**不是在救丢失的数据**，它的真实价值是：让加载变成干净成功（`result()` 有值），
  并且能被丢弃条目带上 settlement id 记日志，便于对账。
- **NOTE-1（外层仍严格）**：确实存在——`CompoundTag.CODEC.listOf()` 遇到非 compound 元素会让整个列表
  成为错误（部分结果）。已改为 `ANY_TAG.listOf()` 逐条过滤。测试改为断言 `result()`（干净成功），
  这样「改回严格」的变异才会精确失败；原来的 `resultOrPartial` 断言把变异掩盖了（两次都绿）。
- **NOTE-2（`world` 只覆盖缺失）**：也成立。`optionalFieldOf(name, default)` 只在字段**缺失**时用默认值，
  存在但非法会让整个 codec 失败（这条我先误判过：探针当时没撤掉 `LENIENT_UUID`，所以看到 `isError=false`；
  撤掉后测试立刻失败，才定位到误判）。现用 `Codec.either(UUIDUtil.CODEC, ANY_TAG)` 兜底。
- **NOTE-3（丢弃日志没有 id）**：已补，日志带 settlement id 与 camp id；`#31` 验收里要写明对账流程。
- **NOTE-4（break/JOIN 无端到端测试）**：
  - 新增 `demolishingTheTerminalDisablesTheCampAndReplacingItRevivesIt`：真的放一个 `camp_terminal`、
    真的右键、真的 `destroyBlock`、再放回并右键，断言 active→inactive→同 id 复活。
  - 首版用绝对断言 `camps().size() == 1`，**第二次跑就挂**（gametest 世界与 server 级台账都持久，
    每次运行的 structure 原点不同会新增营地）——这正是上一轮必修 A 的同类错误。已改为相对计数
    （`campsBefore + 1`），连跑两次通过。
  - 反向验证：把 `deactivateCampAt` 调用改成 `&& false` → 该测试精确失败。
  - JOIN 钩子本身仍没有 GameTest（需要模拟登录），`recoverFor` 是直接调用；这一点不声称已覆盖。
- **NOTE-5（措辞）**：`isGiftDue` 对无物品的设施**恒为 false**，回执记的是「无赠品义务」，
  不是「记成已给」。`FacilityGift` 的 javadoc 与分支注释已改。
- **NOTE-6（活塞）**：仍记作**待 owner 裁定**；本轮不实现。
- **验收**：`build --rerun-tasks` **257/257（28 类）**；`runGameTest` **137 全过，连跑两次**。
- **反向验证 ×4**：① 外层改严格 → 非 compound 测试失败；② `world` 改严格 → 非法 world 测试失败；
  ③ 回执列表改严格 → 两个回执测试失败；④ 禁用拆除钩子 → 方块测试失败。

### D74 修订四（PR #34 首轮，Issue #31 的三条闸门）

- **1. 余额预留改为从权威意图推导**：删掉内存 `RESERVED`（`reserve`/`release`/`reservedFor`/
  `clearReservations` 一并删除），改为 `CampPurchases.spokenFor(data, profile, payer)`：
  遍历**持久化**的未完成意图，累加**尚未落款的**（`!profile.hasSettled(id)`）非零费用。
  - 为什么不是计数器：计数器在调用结束就释放，且不跨重启；这正是复审指出的「没跨过一次调用」。
  - 已扣款的不再计入：余额已经扣掉，再预留就是双重占用。
  - 当前这次尝试在 `spokenFor` 之后才写意图，因此不会给自己预留。
  - 测试改为**走真实路径**：`aSecondCampCannotSpendBalanceHeldByAnUnpaidIntent` 让 `applyPayment`
    抛 `Unavailable`，得到「意图已记、未扣款」的真实状态，再断言另一营地被
    `INSUFFICIENT_BALANCE` 拒绝；随后用 `recover` 完成首笔，余额归零，再充值即可买第二笔。
    反向验证：把 `available` 改回 `balance` → 该测试精确失败（另一营地买到）。
- **2. 付款权威改为玩家存档**：`Effects.paymentApplied` 由 `(UUID)` 改为 `(Record)`。
  - 0 元购买直接为真（没有钱要核对）。
  - 非 0 元：玩家在线时读 `profile.hasSettled(id)`；离线则抛 `Unavailable`（可重试），
    因为此时无法区分「已扣」和「存档丢了」，猜哪边都是 bug。
  - 世界回执的 `paid` 降级为**缓存**，不再作为付款证据。
  - 新增 `aWorldReceiptAloneDoesNotProveTheChargeLanded`（另一种落盘顺序：世界回执 paid、玩家档未落盘）
    → 恢复必须补扣一次并授权；再次恢复不重复扣。
    反向验证：把 `paymentApplied` 改回读回执 `paid` → 该测试精确失败（余额仍是 500，白拿授权）。
- **3. `SETTLED_KEEP = 64` 取消**：玩家档的 `settled` 不再淘汰。原上限让「旧回执丢失也能去重」
  依赖窗口大小，正是复审点名的风险。现在每条**付费**结算保留一个 16 字节 id，不设自动淘汰；
  在存在跨存档确认之前，任何淘汰规则都不安全。`ProfileCodecTest` 改为断言 500 条全保留。
- **仍未做（按复审建议留作 #31 后续闸门）**：
  - 坏回执的**隔离**与对账线索（现在仍是丢弃 + 带 id 日志）。
  - 赠品「生成实体」与「写标记」不是一次提交，重启的漏发/补发无法保证。
  - 真实进程重启（本轮用 codec 往返 + 清空玩家档模拟；未起第二个 JVM 进程）。
    这一点在 PR 里如实写明，不当作已验证。
- **验收**：`build --rerun-tasks` **257/257（28 类）**；`runGameTest` **139 全过，连跑两次**。
- **反向验证 ×2**：付款权威改回世界回执、预留改回裸余额，各自精确失败后已恢复。

### D74 修订五（PR #34 复审：完成回执的对账）

- **必修（完成回执掩盖未落盘的扣款）**：`recover` / `recoverFor` 只遍历 `journal.unfinished()`，
  所以 `complete=true` 的回执永远不会被再看一眼。若玩家档丢了（余额全额、`settled` 无此 id），
  世界侧是「已付款、已授权、已完成」，钱却从未扣——这是免费授权的真实路径，也是复审
  「不能让完成回执掩盖未持久化的效果」那句没被覆盖的部分。
  复审给的探针（把种子记录改成 `complete=true`）我照做，确实在**修复前**返回 `got 0`。
- **修法**：`recoverFor(server, payer)` 在未完成循环之后调用
  `reconcileCharges(server, data, payer)`：扫描该付款人**所有** `fee > 0` 的回执，
  `!profile.hasSettled(id)` 就补扣一次并记账。理由仍是「余额与扣款台账在同一份玩家存档」。
  - 只处理在线付款人：离线时没有权威可对。
  - 余额不足时**不静默放过**：记 warn，保持未记账，下次登录再试。
  - 免费回执（`fee == 0`）不参与。
  - 这条对账只挂在登录路径：启动扫描时没人上线，无法读玩家档。
- **测试**：`aCompletedReceiptDoesNotHideALostCharge`（完成回执 + 玩家档丢失 → 登录补扣一次，
  第二次登录不再扣）。反向验证：去掉 `reconcileCharges` 调用 → 精确失败
  （`the login path must charge the lost receipt, got 0`）。
- **NOTE-1（跨重启）**：跨营地用例在断言前先 `data.roundTrip()`，再验证 `spokenFor` 仍是 `fee`，
  即预留确实来自持久意图而不是对象内状态。
- **NOTE-2（`settled` 无界）**：本轮仍不淘汰。写进 #31 后续闸门：只有在世界侧能确认
  「该 settlement 已完成且不可能再被重放」之后，才允许按该确认淘汰；在此之前淘汰没有安全依据。
  `hasSettled` 目前是 O(n)，若档案规模成为问题，先换 O(1) 结构再谈淘汰。
- **NOTE-3（重试计入）**：`spokenFor` 注释已写清——同一 id 的重试会把自己的意图计入一次，
  但 `settle` 的 existing 分支在读取 `available` 之前就返回，所以不存在二次预留。
- **NOTE-4**：PR 描述按本轮实际状态重写。
- **验收**：`build --rerun-tasks` **257/257（28 类）**；`runGameTest` **140 全过，连跑两次**。

### D74 修订六（PR #34 复审 APPROVE 后的 5 条 NOTE）

- **NOTE-1（真实新 JVM 重启）已做**：新增 `RestartProbe`（`src/test/java`，独立 main）与
  `RestartProbeTest`。做法：
  - 测试把世界档与玩家档各自 encode 成 NBT 写盘；
  - 用 `CLASSPATH` 环境变量（避免 Windows 命令行长度与反斜杠转义）启动**第二个 JVM**，
    `RestartProbe` 在全新进程里用生产 codec 读回两份存档，调用生产判定
    `CampPurchases.unpaidReceipts`，打印一行 `PROBE unpaid=… balance=… settled=… authorized=…`；
  - `--charge` 模式用生产的 `CampPurchases.charge`（`Economy.spend` + `markSettled`）扣款并把
    玩家档写回，于是**第三个 JVM** 读的是第二个进程写下的文件。
  - 两种落盘顺序都覆盖：玩家档先落（世界回执丢 paid）→ 不欠钱；世界档先落（complete）→ 欠钱，
    第二个进程扣一次，第三个进程为 0。
  - 反向验证 2 条：判定改成「跳过完成回执」→ B 场景失败；判定忽略玩家档 → A、B 都失败。
  - **边界**：它验证的是「存档内容 + 判定」，不启动 Minecraft 服务器；服务端完整路径仍由 GameTest 覆盖。
- **NOTE-2（`settled` 查询成本）**：`PlayerProfile.settled` 由 `List` 改为 `LinkedHashSet`，
  `hasSettled` 变 O(1)，codec 仍按 list 写。剩余成本是每次登录线性扫该世界的回执；
  `reconcileCharges` 只对在线付款人运行，暂不建 payer 索引，规模成为问题时再加。
- **NOTE-3（永远付不起）**：明确取舍——**不产生负债**。回执保持未付、授权保留，每次登录重试并告警，
  日志直接写「free authorization until covered」；是否撤销授权/记为坏账，留给 #31 决定。
- **NOTE-4（测试用活数据）**：`recoverFor` 增加 `(server, data, payer)` 重载（生产委托给原方法），
  `aCompletedReceiptDoesNotHideALostCharge` 改为对 `roundTrip()` 后的世界档执行，第二次登录再用
  一次全新的 `roundTrip()`。JOIN 钩子本身仍无端到端测试，这一点继续不声称。
- **NOTE-5**：闸门 3（坏回执隔离/对账、赠品实体与标记原子性）本轮不动，仍在 #31 清单里。
- **验收**：`build --rerun-tasks` **259/259（29 类，含两个跨进程用例）**；
  `runGameTest` **140 全过，连跑两次**。
- **反向验证 ×2**：跳过完成回执 / 忽略玩家档，`RestartProbeTest` 各自精确失败后已恢复。

### D74 修订七（PR #34 复审 APPROVE 后的 4 条 NOTE）

- **NOTE-1（探针读写的是 codec payload，不是真实存档包装）已改**：
  - 世界文件按 `SavedDataStorage` 的真实形状写与读：gzip NBT 外层 `{data: <payload>, DataVersion: <int>}`；
    测试里 `SharedConstants.tryDetectVersion()` 后 `NbtUtils.addCurrentDataVersion`，探针读 `data` 并报告版本。
  - 玩家文件按 Fabric 持久化附件的真实形状写与读：
    `{"fabric:attachments": {"g2xmc:profile": <payload>}}`（键名从 Fabric API 字节码确认：
    根键 `fabric:attachments`，附件 id 用 Identifier 字符串）。
  - `--charge` 写回时**保持同一包装**，所以第三个进程读的仍是真实格式。
  - **边界仍如实**：探针不运行 `SavedDataStorage` / attachment 的代码，只复现它们的磁盘形状；
    fixup 与 attachment 注册逻辑仍由进程内测试覆盖。反向验证：把探针改成直接读根标签 →
    世界解码失败、测试精确失败。
- **NOTE-2（`readAllBytes` 先于 `waitFor`，超时不生效）已改**：探针输出重定向到文件，
  先 `waitFor(120s)`（超时则 `destroyForcibly`）再读文件。反向验证：让探针 sleep 60s 并把测试超时
  临时改成 3s → 测试在 3s 失败（`must finish within 3s`），不再挂死；已恢复 120s。
- **NOTE-3（`settled` 增长 / 登录线性扫描）**：接受为显式取舍，留在 #31；查询已 O(1)，
  payer 索引与淘汰规则等跨存档确认。
- **NOTE-4（JOIN 钩子无端到端）**：继续不声称；`recoverFor` 由测试直接调用。
- **验收**：`build --rerun-tasks` **259/259（29 类）**；`runGameTest` **140 全过，连跑两次**。
- **反向验证 ×2**：裸 payload 读取、探针挂死时的超时，各自精确失败后已恢复。

### D74 修订八（PR #34 复审 BLOCK）

- **BLOCK-1（`RestartProbeTest` 在 Windows 偶发 `MalformedInputException`）**：
  - 原因与复审一致：子进程 stdout 走平台编码（本机 GBK），任何非 ASCII 字节都会让
    `Files.readString(..., UTF_8)` 抛异常，并把子进程真正的输出掩盖掉；CI 是 Linux UTF-8 所以没暴露。
  - 修法（同时做）：给子进程加 `-Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8`；
    测试改用 `new String(Files.readAllBytes(logFile), UTF_8)`——替换非法字节而不是抛异常，
    退出码与原始输出始终能报出来。
  - 反向验证：让探针向 stderr 写 GBK 原始字节 `D6 D0`（非法 UTF-8）——
    **旧读法**精确复现 `MalformedInputException: Input length = 1`；**新读法**同一输入通过。
  - 复审要求「连跑 3 次再写 259/259」：`build --rerun-tasks` **连跑 3 次全过**（每次 259/259）。
- **BLOCK-2（`PROGRESS.md` 的「全库 `14 张` 检索 0 命中」不成立）**：
  - 实测 `git grep -n "14 张"`：改前 `PROGRESS.md` 3 处（一条仍写着旧数、一条是错误的 0 命中结论、一条是「已改正」的说明）。
  - 修法：旧数就地改为「18 字段、15 类会话静态表」；「0 命中」改写为真实范围（当时只检索了 `docs/`）。
  - **数字更正**：上一版这里写「改完命中 2 处」是错的——那次检索在本轮新增的 `PROGRESS.md` 说明行**之前**运行，而该行本身就含这个词。
    改完后的同一次检索：`PROGRESS.md` **3 处**（两行本轮说明 + 「顺带修」行的历史引述）、
    `DECISIONS.md` **2 处**（本条记录自身）、`docs/` 与 `README.md` **0 处**。
  - 已移除散文里的绝对行号：日志会增长，行号必然失效，上一轮的数字就是这样变旧的。
- **验收**：`build --rerun-tasks` **259/259（29 类），连跑 3 次**；`runGameTest` **140 全过，连跑两次**。

### D74 修订九（云端子代理复审 `dfe4aac`：真实服务端验收）

- **新增真实服务端验收入口** `runCampAcceptance`（Loom run，独立目录 `run/camp-acceptance`）
  + `CampAcceptanceHarness`（仅当该目录存在 phase 文件时注册，正常服务器不受影响）。
  它用 **真实 dedicated server 进程**、真实世界/玩家存档、真实 `placeNewPlayer`（会触发 JOIN）
  跑五个阶段：
  1. 扣款成功后让授权失败 → 停机（世界写回执 paid、未授权；玩家档余额减少）；
  2. 重启 + JOIN → 授权补齐、余额不变；
  3. 再登录一次 → 状态不变（幂等）；
  4. 再买一笔、授权失败，然后丢掉世界回执（模拟世界写没落盘）→ 停机；
  5. 重启 + JOIN → 世界回执被重建、授权补齐、不再扣款、pending 清空。
  五段在 `runCampAcceptance` 连续五次启动中全部 PASS。
- **发现并修掉一个真实 bug（JOIN 时机）**：Fabric 的 `ServerPlayConnectionEvents.JOIN`
  在 `PlayerList.placeNewPlayer` **注册玩家之前**触发（实测 `getPlayer(uuid)` 为 null）。
  旧实现按 UUID 查玩家档，于是登录恢复永远拿不到玩家档、付费意图永远只能延后。
  现在 JOIN 把玩家对象直接传给 `recoverFor`；`effects`/`reconcileCharges` 接受一个玩家解析器，
  生产按 UUID 查、JOIN 用传进来的对象。这个 bug 只有真实 JOIN 能暴露，进程内测试与探针都没有。
- **补上「玩家已扣款、世界意图未落盘」的恢复**：玩家档新增 `pending`（与余额同一次保存的
  购买内容：结算 id、世界/营地 id、设施/类型名、费用、赠品标志）。登录恢复先用它重建设失的
  世界回执（`paid=true` 是事实：该条目只在扣款之后写入同一份存档），再走正常恢复；
  世界回执完成后清掉该条目。未知设施/类型名（更新版本写的存档）跳过并保留，不丢。
  `PlayerProfile` 的 `FIELDS` 也补了 `pending`，否则它会被当成未知字段。
- **测试**：新增 GameTest `aLostWorldReceiptIsRebuiltFromThePlayerSave`；`ProfileCodecTest`
  增加 pending 往返；真实服务器五阶段见上。
- **验收**：`build --rerun-tasks` **260/260（29 类）**；`runGameTest` **141 全过，连跑两次**；
  `runCampAcceptance` **五次启动全部 PASS**。
- **仍不做**：赠品实体/标记的原子性、损坏回执隔离、双人实机（云端第 2、3 项）。

### D74 修订十（PR #34 复审 BLOCK + P2/P3 建议；测试组 P0 全绿）

- **BLOCK-1（恢复中的第二次中断仍可能丢授权）已修**：「回执 `complete`」是**内存**状态，
  世界记录只是 `setDirty`。若玩家档先保存了「清 pending」，而补建的世界回执没落盘，下次登录
  又只剩已扣款的 id。现在 `CampSavedData` 在解码时记录 `completeAtLoad`，登录清理**只**删除
  加载时已完成的回执；本次进程里刚补完的条目保留到下一次登录确认。
  - 验收从五段扩到六段：phase 4 断言 `pendingKept=true`，phase 5 重启后断言
    `pendingCleared=true` 且余额不变。六次启动全部 PASS。
- **BLOCK-2（重建前核验身份）已修**：`replayPending` 现在要求
  `pending.worldId == data.worldId`、营地存在且 active、且没有属于别人的同 id 回执；
  任一不满足就保留 pending 并告警，不建回执、不授权。新增 GameTest
  `aPendingIntentFromAnotherWorldOrCampIsNotGranted`（异世界 + 缺失营地，均不授权、均保留）。
- **BLOCK-3（验收入口随主源码发布）已加固**：双重门控——JVM 必须带
  `-Dg2xmc.campAcceptance=true`（只有 `campAcceptance` run 会设），且运行目录存在 phase 文件；
  `ServerState.init` 在属性为真时才触碰该类。普通服务器两者都不满足，无法放置玩家或停机。
  彻底移到独立 source set 留作后续（Loom 的 run source 配置需要单独验证，本轮不冒险）。
- **P2-1（pending 解码过严）已修**：`PENDING_LIST` 逐条解码，坏条目丢弃并记日志，
  不会让整个 profile 附件失效（否则余额与全部授权一起丢失）。补
  `ProfileCodecTest.anUnreadablePendingEntryDoesNotCostTheProfile`。
  注释同步修正：未知设施/类型是**保留字符串、恢复时跳过**，不是加载时丢弃。
- **P2-2** 与 BLOCK-2 同一处，已合并处理。
- **P2-3（验收不自启动、脏目录不可重复）已修**：新增 `tools/camp-acceptance.ps1`，
  先清 world/phase/result/idem，写 EULA 与 `server.properties`，再连续六次启动并逐段检查，
  任何 FAIL 退出码非 0。README 的「构建与测试」补上该命令（并顺手把两处过期计数改为
  261 / 142）。
- **P3-5（升级前的 `settled` 无法重建丢失回执）**：记录为边界。`pending` 只覆盖本 build
  之后的付费；schema 3/早期 schema 4 的玩家档只有 id，世界回执丢失时无法重建购买内容。
  不声称「所有反向顺序都已覆盖」的旧档场景。
- **P3-6（pending 只在登录清理）**：清理改为「加载时已完成」后自然延后一次登录，数量仍受
  信用点约束；未再加时限/上限。
- **测试组 P0 全绿**（外部证据）：真客户端 terminal smoke ×2、真 dedicated server + 真客户端
  首免/赠品与付费重登 ×2、`runCampAcceptance` ×5 独立复跑；P1 失败注入 BLOCKED（缺
  real-client 注入开关）、双真客户端 NOT RUN。本轮据此不声称「真实客户端恢复已验证」。
- **验收**：`build --rerun-tasks` **261/261（29 类）**；`runGameTest` **142 全过，连跑两次**；
  `tools/camp-acceptance.ps1` **六次启动全部 PASS**。

### D74 修订十一（PR #34 复审 BLOCK 之二；测试组 P0-1..5）

- **阻塞（同 id 不同购买身份仍会清 pending）已修**：清理与重建共用 `samePurchase` 判定
  （payer、world、camp、facility、kind、fee 全等），并且仍要求回执在 `completeAtLoad` 里。
  只有「已落盘且确属本笔」的回执才确认并删除 pending；身份不符的保留。
  新增 GameTest `aReusedSettlementIdDoesNotClearThePendingIntent`：同 id、已加载完成、
  但营地不同 → pending 保留、余额不变、不授权。
- **阻塞（验收脚本假绿）已修**：判定改由 `tools/camp_acceptance.py` 完成——
  每次启动必须至少一条 `ACCEPTANCE PASS`、无 FAIL、退出码 0，否则失败；
  全部结束后校验 result 的精确序列（phase1、phase2×2 含 second login、phase3、
  phase4 `pendingKept=true`、phase5 `pendingCleared=true`）。缺证据直接失败。
  未跑到 harness 时会超时（`CAMP_ACCEPTANCE_TIMEOUT`，默认 600s）并杀掉 gradlew 进程树，
  而不是挂住。反向验证：去掉 `-Dg2xmc.campAcceptance=true` → 第 1 次启动 90s 超时，
  退出码 1，无残留 java 进程。
  - 跨平台：Python + Gradle wrapper（`gradlew`/`gradlew.bat`），不再硬编码 JDK 路径；
    `tools/camp-acceptance.ps1` 变薄包装（转发退出码）；README 改列 Python 入口。
- **P3-4（`completeAtLoad` 只在加载时快照）**：措辞更正——确认发生在**下一次服务器重启 /
  重新加载存档**时，而不是「下一次登录」；同一会话重登不会清理，无资金风险。
- **P3-5（`removeIf` 每项复制 Set）**：`completeAtLoad` 提到 lambda 外，一次复制。
- **P3-7（`PENDING_LIST` 非 list / 编码失败）**：字段存在但不是 list 时记日志并按空处理；
  编码逐条容错，一条编不出来不会让整份 profile 保存失败。
- **P3-6（pending 条目本身不保留未知字段）**：记为边界。`SchemaCompat` 只包 profile/character；
  pending 是短生命周期的内部记录，若将来需要跨版本演进，再给它加同样的包装。
- **测试组增量（`00bd033` + 工具链）**：P0-1 六段验收 ×2、P0-2 客户端 smoke ×2、
  P0-3 首免+赠品重启 ×2、P0-4 付费重启 ×2、P0-5 双门控负向 PASS；
  P1 失败注入 BLOCKED、双真客户端 NOT RUN；测试组明确未构造「同 id 身份不符」夹具。
- **验收**：`build --rerun-tasks` **261/261（29 类）**；`runGameTest` **143 全过，连跑两次**；
  `python tools/camp_acceptance.py` **六次启动、序列断言全部 PASS**。

### D74 修订十二（PR #34 复审：回归夹具无效）

- **复审发现（成立，我的错）**：`aReusedSettlementIdDoesNotClearThePendingIntent` 用
  `putJournal(new Record(..., complete=false), ...)` 造“加载时已完成”的回执，但
  `putJournal` 的 `complete = record.complete() || previous.complete()`，没有 previous，
  所以写出的回执**不是** complete，`completeAtLoad` 为空；清理的第一条就不成立，
  测试覆盖的是“未加载完成”的分支。把清理里的 `samePurchase` 删掉它仍然通过。
- **修法**：夹具改用 `putReceipt(new Receipt(..., paid=true, authorized=true, giftDone=true, complete=true))`，
  并显式断言 `loaded.completeAtLoad().contains(id)`，确保测的是目标场景。
- **反向验证**：临时去掉清理里的 `samePurchase` → 该测试精确失败
  （`a different purchase with the same id must not clear the pending entry, was 0`）；
  恢复后 143 全过。
- **教训（第二次同类）**：测试名声称的场景必须由夹具**结构上**成立，不能靠注释或直觉；
  这次是 `putJournal` 的 OR 语义把 `complete` 吞掉了。以后涉及 flag 的夹具，先断言前置状态。
- **顺手**：本机 Loom 的缓存锁在之前负向测试被杀进程后失效，重新配置时尝试下载版本清单；
  用 `GRADLE_OPTS` 的 `https.proxyHost/Port` 指向本地代理后恢复，未改仓库配置。
- **验收**：`build --rerun-tasks` **261/261（29 类）**；`runGameTest` **143 全过，连跑两次**。

