# Changelog

格式参考 [Keep a Changelog](https://keepachangelog.com/)，版本遵循 `0.MINOR.PATCH`。

## [0.1.0-slice] — 2026-12-04

首个可玩切片：能进世界、选角色、开枪、放技能、被尸变体追。

### Added

- 双角色：射命丸文（+10% 移速 / 疾风突进 / 风刃）、犬走椛（+4 HP +2 护甲 / 铁壁 / 盾击）
- 每角色独立存档（`PlayerProfile` + `CharacterState`，Attachment + Codec，死亡不掉）
- 等级曲线 1–100、技能点/属性点、满级归返 + 扬升
- 轻型手枪：12 发弹匣、6t 射速、30t 换弹、32 格 hitscan、噪音
- 装备：野战外套/长裤/靴、幸运护符；弹药原料/值钱杂物/技术资料
- 尸变体：5 个身体类型（僵尸/骷髅/蜘蛛/苦力怕/末影人），保留来源 AI
- 死亡转化：神印半径内或死于尸变体之手
- 神印结构：主世界/下界/末地生成，刷怪笼、精英守卫、战利品箱
- 神印召唤：成功 20–60 分钟，失败 1 分钟；同神印上限 8
- 夜间/雷暴巡逻队，按区域等级 0–3 出兵
- 精英体型缩放 + 首领 BossBar
- 命令：`/g2 character|info|level|state|skill|kit|spawn|marker|convert|noise`
- 单测 12 项、GameTest 8 项、GitHub Actions 构建与 GameTest 工作流
- Blender 导出：`export/blender/`（6 套骨骼/网格 JSON + OBJ + 导入脚本）

### Added (post-slice)

- 弹药铸造机：右键消耗 3 份弹药原料产出 6 发轻型弹药
- 开枪/换弹的动作栏反馈
- HUD：右下角弹药计数、左下角技能冷却倒计时（服务端下发冷却包）
- 技能点消费：技能默认锁定，`/g2 skill unlock <id>` 花 1 点解锁，新角色初始 2 点
- 神印改为真正的 worldgen structure（自定义 `StructureType` + 程序化片段），
  三个维度各自的结构与 structure_set，取代区块加载放置
- 尸变体刷怪笼方块：玩家 16 格内每 10–20 秒产出 1 只，本地上限 6
- 自然神印首次被靠近时生成 1 近战精英 + 1 远程精英守卫
- `/g2 locate`：按结构标签查找最近神印，便于抽查生成质量
- 神印改由 **Jigsaw** worldgen 生成：起始池 `g2xmc:marker/start` + 7×4×7 NBT 模板
  （49 基座 + 3 核心 + 2 刷怪笼 + 1 战利品箱），参与 `/locate structure` 与地形贴合；
  模板由 `tools/structures/gen_marker_template.py` 生成
- 神印落点按维度区分：下界用绝对高度 33（不投影到基岩顶），主世界/末地投影到地表
- 只有最底层核心方块驱动召唤计时：三层神印柱不再各跑一份计时器（此前会三倍召唤）
- 客户端镜像当前角色与已解锁技能（`profile_sync` 包），HUD 不再固定显示默认角色
- 修复：26.2 物品模型定义 `assets/g2xmc/items/*.json` 缺失导致所有物品显示紫黑方块
- 修复：结构 `size: 0` 时 Jigsaw 起始片段不会被加入 `StructureStart`，导致神印永不生成
- 修复：主世界神印改用自有陆地群系标签 `#g2xmc:marker_land`（40 个群系），
  不再生成于海洋/河流/洞穴群系；新增单测与 GameTest 双重守护
- 移除：程序化神印结构 `MarkerStructure` 与 `g2xmc:marker` 结构类型/片断类型注册（D21 遗留）
- 改进：`/g2 marker`、dev demo 与转化 GameTest 改为放置与 worldgen 相同的 NBT 模板，
  不再维护第二套手写布局（此前刷怪笼是原版 spawner、箱子是手填物品）
- 工具：`tools/dev_rcon.py`（无头服务器命令）、`tools/inspect_chunk.py`（离线区块解析）、
  `tools/check_marker_sites.py`（落点贴合/群系汇总）
- 修复：神印模板未写入空气，森林里的树叶会留在平台内部；模板现在显式清空 7×3×7 平台体积

- 神印改为「核心 + 侧翼」多片段 Jigsaw（`size: 2`）：核心在东西两侧各挂一个连接件，
  侧翼随机落在 ±X / ±Z，两种变体——`side_spawner`（多一个刷怪笼）与 `side_cache`
  （多一个战利品箱）。侧翼的 `target` 指向 `minecraft:empty`，避免在 depth 2 内链式生长；
  没有用 `minecraft:vault`，因为本 mod 还没有试炼钥匙
- 调试路径（`/g2 marker`、dev demo、转化测试）改用 `JigsawPlacement.generateJigsaw`，
  与 worldgen 同一装配入口；此前手工 `placeInWorld` 会把 jigsaw 方块留在世界里
- 工具：`tools/render_site.py` 从存档离线渲染等距 PNG（无显示会话时的视觉抽查手段）
- 技能与武器改为 JSON 数据驱动（`docs/PLAN.md` 首个已授权里程碑）：新增
  `data/g2xmc/gameplay/weapons.json`、`skills.json` 与 `dev.g2xmc.data` 注册表；
  `GunItem` 退化为只持有 weapon id 的载体，`Skills` / `Characters` 从定义表构建，
  对外 API 签名不变，HUD / 命令 / 网络包无需改动；`itemsAreRegistered` 增加一条断言，
  校验物品容量与默认 stack 组件都取自武器定义（GameTest 总数仍 22）
- 9 把原作枪的解码数值与「按锚点等比例换算」派生值一并入库（锚点 `light_pistol`，
  系数 damage ×0.016 / range ×0.02 / reload ×12 / fire ×30，计数 1:1，1 s = 20 tick，
  tick 值 half-up）；第 10 行 PTRD/PTRS SDK 测试武器按计划书 §2 排除
- 技能表字段对齐 `table_spell_data`，`reference` 段登记 `table_skill_CD` 6 档秒数的
  ×20 tick 换算与 aya / mmj 原作技能资产清单；运行时 4 个冷却保持原值，不臆造映射
- 新增 `GameplayDataTest` 10 项：锁 JSON schema 完整性、原作数值溯源、比例换算公式、
  JSON ↔ 运行时 ↔ 效果实现引用一致性

### Fixed (post-slice)

- 修复：技能冷却的 HUD 倒计时改按游戏刻计数，不再按墙钟。服务端以 `Level#getGameTime()`
  计量冷却，客户端镜像却记录到期毫秒；单人游戏暂停期间服务端冷却冻结而 HUD 继续倒计时，
  恢复后 HUD 显示绿色「就绪」、施法却被服务端以「冷却中」拒绝（系统时钟被校正时同样会偏差）。
  现在由 `ClientTickEvents.END_LEVEL_TICK` 在 level 正常 tick 时驱动递减，断开连接时清空；
  HUD 与服务端拒绝消息统一为秒数向上取整。新增纯类 `skill/CooldownClock` 与 6 项单测
- 修复：神印召唤计时快了 20 倍。计时字段以秒为单位，却被每游戏刻减一，导致设计里的
  「成功 20–60 分钟」实际是 60–180 秒、「失败 1 分钟」实际是 3 秒；现在由 `SummonClock`
  每 20 tick 折算一秒，存档键 `summon_timer` 与单位仍为秒，旧存档无需迁移
- 修复：重连后技能冷却的 HUD 与服务端不一致。服务端冷却表不随连接重置，而客户端镜像每次连接都是空的，
  于是在冷却内重连会看到绿色「就绪」、施法却被拒「冷却中」；现在登录时补发剩余冷却
- 新增：三张服务器级静态表（印记注册表、首领血条、技能冷却）在 `SERVER_STOPPED` 统一清空并记录条数。
  实测印记与血条本就被卸载路径清掉，真正残留的是技能冷却表——它没有别的移除路径，换存档后最长 20 秒仍在冷却
- 修复：首领 BossBar 的归属改为跟随实体生命周期（`ServerEntityEvents.ENTITY_LOAD/UNLOAD`）。
  此前血条绑定在生成时的实体实例上，区块重载或重启后 `g2_boss` 标签犹在却不再有血条；
  区块卸载只调用 `setRemoved(UNLOADED_TO_CHUNK)`，血条会冻结在屏幕上不消失。顺带修正
  跨维度玩家不会被移出血条的问题；非 `NecromorphEntity` 身体的首领也不再残留血条

### Investigated

- `terrain_adaptation: beard_box` rejected for all three Marker dimensions with source
  evidence (`Beardifier` gives bit-identical contributions at and below the ground line,
  so it cannot close an overhang) plus an 8-site measurement on a fixed seed; the choice
  of `beard_thin` is now locked by `MarkerStructureJsonTest.markerKeepsBeardThinTerrainAdaptation`
- Tooling: `check_marker_sites.py` reports a `ring_drop` ground profile 1/2/4 blocks
  outside the platform, `dev_rcon.py` accepts `G2_RCON_TIMEOUT` (a 20 s cap broke
  `/locate` on fresh worlds)

### Known issues

- 畸变肢体未实现，尸变体暂以异化皮肤区分（待外部模型）
- 苦力怕变体爆炸仍破坏方块
- 神印陆地落点的视觉贴合（悬空/埋入山体）未做截图抽查
- 武器 / 技能定义表在模组初始化时一次性加载，不支持 datapack 覆盖或热重载
- `table_skill_CD` 缺少可读 `character_type`，运行时 4 个技能冷却仍沿用切片值，
  未映射到原作 CD 表；原作技能效果逻辑在蓝图字节码中，尚未解码
- 9 把枪目前只交定义表，只有 `light_pistol` 注册为物品；其余 8 把未接入运行时
- 技能冷却 HUD 的客户端接线（level tick 驱动、断线清空）尚未在显示会话中目视验收，
  只有纯换算逻辑被单测覆盖
