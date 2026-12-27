# Changelog

## [0.1.0-beta.1](https://github.com/SweetDumplingPorridge/g2xmc/releases/tag/v0.1.0-beta.1) — 2026-12-28

首次公开单机测试，请从[新世界开始](README.md)。当前版本不支持中途加装或迁移旧开发存档。

- 接取首营引导，解锁工作站和私人枪库。六人共享等级，独立保存背包、配装与天赋。完成引导后可接跨日保留进度的委托。
- 战斗模式接管移动、瞄准和治疗。倒地超时会尝试召回营地，随身物品可能留在倒地处。
- 神印周围出现六种尸变体。修复其中四种在神印范围外击杀生物时漏掉转化的问题。椛解盾时持盾回旋反击，再收剑盾。
- 区块记录潜在敌群和噪声。夜间交火可能引来增援。主世界雷暴前有警报，请及时寻找掩体。
- 自有内容升级到 MITNC-1.1。运行包和源码包附带许可与第三方声明，排除已停用的旧尸变体贴图。

### 开发记录

- Draw reinforcements to sustained player noise, especially at night or near a marker. A warning and a directional howl announce arrivals. Nearby players share the cooldown.
- Keep roaming patrols and noise reinforcements away from active camps and unsafe terrain. Both respect Peaceful difficulty and the mob spawning rule.

- Highlight the active character’s two primary attributes in amber on the growth screen.
- Show signed character attribute points separately from combat affixes on equipment tooltips, including upgrades and penalties.

- Show the downed pose and rescue countdown. Recall to the nearest safe active camp at 1 HP, leaving eligible stacks at the original fall site unless keepInventory is enabled. A nearby standing ally resets the countdown.
- Let players set a personal respawn point at an active camp terminal. A later bed or anchor can replace it.

- Stop camp station panels, warehouse stripes, markers and spawner bars from flickering as the camera turns.

- Build an optional local item icon pack from a supplied icon map without including it in the mod JAR.

- Apply talent bonuses to the affected actions, including rolling, aiming, eating and recovering scrap. Require worn equipment for conditional bonuses and penalties.

- Store real stacks in equipment-granted storage, retain overflow on shrink and require the kit charm in slot twelve.

- Apply catalogue research values and spending rewards, preserve claimed daily commissions, and limit supported installs to world creation.

- Apply per-character skills and passive effects, restrict combat menus, combine noise and concealment bonuses, and quarantine unreadable profiles.

- Add six operator-only workstations, session-bound quotes, per-player storage, equipment work, active character levels and six daily commission types.

- Keep the standard press at 3 scrap for 6 rounds. Add gated multi-ammo press controls, eight attachment slots and component-preserving returns.

- Apply generator and chest-plate effects to combat. Retain wear on the original stack, preserve its wear ratio across capacity changes and apply melee attributes once.

- Read camp.standardFee once per new camp ledger. Legacy worlds retain their historical 40-credit fee.

- Camp terminals now use the world ledger and persistent player receipts. Purchases remain restricted to administrators for testing.

- Operators open the twelve-slot equipment menu with /g2 gear open. Equipped affixes and formal sets feed effective attributes. Credited kills and field chests roll gear using the registered quality and level gates. Generated worldgen JSON uses LF for byte-identical verification on Windows.

- Recovered all 1516 English item names, twelve original equipment positions, 75 cumulative set rules and three field sites. The four armour slots back the original jacket, shoes, armour and socks positions. Eight independent slots include knife, shield and colour. Menu and live effects follow separately.

- Connected S08 drops, six character counters, held and backpack food consumption, healing, cooldown reduction and tooltip previews. The owner also authorized the arena without bosses, persistent M2 settlement with an admin-only payment screen, and the original Aya 3 / MMJ 2 skill layout.

- Registered 1,516 catalogue items with inherited models and 515 configurable recycle values. Original equipment quality codes determine pricing.

- Added a bilingual field guide (U), filtered debug noise by dimension and blocked hidden disassembly controls.

### Maintenance

- Validate internal XLSX worksheet targets and detect duplicate or dangling
  decision numbers in the program handoff. Keep the existing workbook budgets.

- Refresh the player controls, test checklist and development handoff against
  D172. Separate decoded facts from configurable Minecraft rules (D173).

格式参考 [Keep a Changelog](https://keepachangelog.com/)，版本遵循 `0.MINOR.PATCH`。

### Security (issue #25)

- 新增 `ActionGate`：技能/战斗/翻滚三个入口共用同一套按动作的裁决。
  **倒地玩家仍可开火副武器**（PLAN §8.1 的最后还击），也能**切换到副武器槽**——
  手持主武器倒地时，切槽是唯一能摸到副武器的路径，拦掉它就等于把还击能力留在了
  够不着的槽里。不能开镜、不能用主武器、不能近战/施法/翻滚；死亡与旁观不能行动。
  槽位规则下沉到 `WeaponSlots.select`；`WeaponSwap.cycle` 委托给它，因此换槽一定会
  发送 `CombatSyncPayload`（此前 cycle 走底层 setter，服务端换了槽而客户端仍在开旧枪），
  且死亡/旁观与显式选槽行为一致
- 工作簿导入的输出侧也加上限：行宽按列索引校验（防止单个远列单元格撑出巨型列表）、
  行数统计遍历行而非产出行、跨表累计单元格上限、重复部件只解析一次
- 天赋消费包的解码不再查目录：解码只做长度检查，目录查询移到取预算令牌之后
- 工作簿导入加上解压与解析预算（成员数、单部件字节、解压总量、工作表数、行数、单元格数），
  超额时干净退出而不是被撑爆；同时修掉共享字符串越界时的 `IndexError`
- CodeQL 现在也编译客户端源码集，并断言客户端类确实产出（否则静默空构建仍会变绿）
- 新增 Python 工具的 CI 任务；此前这些测试存在但没有 CI 执行
- `SECURITY.md` 与代码对齐：调试命令是 opt-in、`combat_sync` 保留槽位数字段
- 写明 `RequestBudget` 的边界：它限的是业务处理，不是连接层流量


### Docs

- **M0 状态归属成文（D72）**：新增 `docs/STATE-OWNERSHIP-M0.md`，写清现有三个状态域
  （持久化 `PlayerProfile`、**18 个**会话静态字段分布在 **15 个类**、世界级静态表 + 方块实体 NBT）、
  每个域的唯一写入方，以及 M2 营地系统要新建什么。**纯文档，无运行时改动。**
  - §3a 把设计稿**已定**的四条规则写死（拆除不恢复首免、任何玩家用自己的申购点购买、
    只有免费首购才检查并赠送、付费不赠送），不再标成待定；真正待定的只有退款／易主
  - §3c 写明「同一服务端调用不等于同一次存档提交」：玩家 attachment 与世界 `SavedData`
    独立落盘，所以结算必须可恢复（意图 → 两侧 → 完成，按结算 id 去重，重放幂等），
    不能「先扣再写」
  - 首免台账跨维度共用，取 `server.overworld().getDataStorage()`；`worldId` 不能用
    `SavedData` 根键（那是所有存档共用的常量）

### Fixed

- `NoiseBus` 的最后一次噪音记录（`lastPosition` / `lastRadius`）此前没有任何清理路径，
  与「新增静态表必须在断线与关服两条路径都可清理」不符。现在 `ServerState.reset` 会清掉它
  并与其它表一起记日志，**只在关服清、不在断线清**（这是服务器级一条记录，不是按玩家状态），
  空记录返回 0 不虚报。唯一读者是 `/g2 noise` 调试命令，玩家不可见。
  由 `theServerResetDropsTheNoiseRecord` 锁住**接线**（删掉 reset 里的调用即失败）
  与 `clearingAnEmptyNoiseRecordReportsNothing` 锁返回值。

### Added

- **M2 营地设施授权内核 + 结算协议（D73）**：`world/camp/FacilityAuthorization`
  （报价 → 用最新台账/价格/余额复验 → `Plan` 或 `Refusal`）与 `FacilitySettlement`
  （意图 → 两侧效果 → 完成标记，可重放恢复）。纯 Java，不依赖 Minecraft 类，**尚未接线**。
  - 首免**世界级、按设施类型**，授权**按营地**；免费报价不会静默变成付费购买
  - `Quote` 记录**付款人**：余额属玩家、授权属营地，不记付款人则支出无从审计
  - 结算协议把扣款与授权做成**按结算 id 幂等**的效果，重启后 `recover()` 补齐未完成项，
    **任何路径都不会二次扣款**——这是防止「先扣再写」的机制，不只是约定
  - 付费购买**永不**带赠品；零元标准价是付费购买，不是首免
  - **重试去重**：结算 id 由调用方给，同一次操作重试返回原收据而不是再扣一次款；
    **未完成的 id 会续跑**（效果幂等），错配的付款人/设施返回 `Mismatched`
  - **余额带属主**：`Balance(owner, amount)` 且必须等于报价的付款人
  - **占位是强制的**：同一营地×设施（免费购买含世界×设施）有未完成意图时，
    新的结算对该键返回 `Pending`，不相干的键不受影响；**付费购买只占自己的营地键**，
    已由付费档用例正反两面锁住
  - **受理边界读权威台账**：`Ledger` 端口由 `settle` 自己读取再报价，
    不接受调用方可能已过期的快照；旧免费报价会得到 `STALE_QUOTE`，必须重新报价
  - **只返回收据**：`Settled` 不带快照，持久写入只有 `Effects` 一个入口
  - **恢复区分可重试与需人工**：`Effects.Unavailable` 归为可重试，其它异常归为永久；
    恢复从不释放可能已扣款的意图
  - 单测 34 条（`FacilityAuthorizationTest` 12 + `FacilitySettlementTest` 22）

- **战斗态接管原版物品栏（issue #22 D，D67）**：按 PLAN §8.1 的新口径，战斗模式分「持枪」
  与「收枪」两态。**持枪时世界整体关闭**：快捷栏隐藏、不能切槽、不能用物品、不能放置或
  拆方块、不能徒手打生物。**收枪（新键 X）后**恢复原版的 door/lever/button/trapdoor/fence
  gate/bed 交互，但拆方块仍然一律拒绝。规则集中在 `CombatHandPolicy` 纯函数里，服务端裁决
  与客户端预测共用一份；隐藏 hotbar 用 Fabric 的 `replaceElement`（可逆），只有切槽、丢弃、
  副手交换三处因为 Fabric 没有事件才写 Mixin

### Security

- 安全整改（issue #12 / D64）：整改记录见 `docs/REVIEW-SECURITY.md`
- **SEC-01**：`/g2` 的状态变更与调试分支改为需要 `commands/gamemaster` 权限。
  调试命令改为 **opt-in**：只有 `-Dg2xmc.debugCommands=true` 时才存在，未设置即关闭
  （开发用的 `runClient`/`runServer`/`runGameTest` 已自动带上该参数）。权限按**子命令**
  区分：`skill list` 与施放自己的技能对玩家开放，只有 `skill unlock`、`kit`、
  `character set`、`talent` 等需要管理员。`level add` 参数夹到 1..100，
  `state add` 只接受六维属性 id
- **SEC-02**：退出后 30 s 内重进战斗不再补满耐力、护盾与护甲容量，
  防止「掉血就退出重进」变成免费回血。该冷却只对**主动退出**生效：
  断线重连与死亡重生照常满状态（规则写成表格记在 `CombatResources` 类注释里，
  三种情形各有 GameTest 覆盖）
- **SEC-03**：新增 `RequestBudget`，每玩家每通道 1 秒窗口限流；被拒的请求静默丢弃，
  断线与关服清理。射击意图与控制动作分开计额度（射击 24/秒，控制 8/秒），
  避免自动武器 20 次/秒的连射被限流吞掉，也避免连射饿死换弹/瞄准/切枪
- **SEC-04**：新增 `PacketBounds`，四个服务端→客户端报文在分配前校验集合长度与字符串上限。
  `CombatSyncPayload` **保留**原有的槽位数前缀（不改变报文布局），但要求它等于协议常量，
  否则直接断连。`CombatSyncCodecTest` 用手写的旧版字节序列验证真实编解码器的兼容性，
  不只是测通用 buffer 助手
- **SEC-05**：`tools/dev_rcon.py` 从环境变量读密码，未设置即退出，并拒绝非回环主机
- **SEC-06**：Gradle wrapper 固定 `distributionSha256Sum`（官方发布值，与本机缓存实测一致），
  重新启用 `validateDistributionUrl`
- **SEC-08**：CI 的所有 `uses:` 固定到完整 commit SHA；`checkout` 关闭凭据持久化；
  新增 Dependabot 与 CodeQL 配置；`.gitignore` 补 secrets 规则


### Fixed

- **材料套利（经济审查 P1）**：铸造是 3 材料 → 6 发，退弹却按每发 1 材料计价，
  「铸 3 → 退 6 发」返回 5 材料，每轮净赚 2 且可无限重复。退弹现在先按铸造比率
  （`EconomyRules.Press.materialPerRound()`）折算成材料再扣损耗：6 发值 3 材料，扣损耗后 2，
  严格低于成本。新增 `pressAndUnloadNeverCreatesMaterial`（真实循环，断言余额不增）
  与 `pressAndUnloadCannotBeArbitraged`（纯算术）
- **退弹成败判定（经济审查 P2）**：`WeaponReserve.unload` 改返回
  `Unloaded(roundsRemoved, material)`。1 发只值 0.5 材料，所以「清空备弹但返还 0」是合法结果；
  交互成功与否看 `changed()` 而不是金额。修掉了手持路径「已改动却报失败」与
  战斗槽路径「因提前返回没写回」不一致的问题
- **解包失败遗留临时目录（经济审查 P3）**：`decode_item_icons.py` 改用
  `tempfile.TemporaryDirectory` 把 `unpack()` 纳入上下文；此前解包抛错会留下临时目录
- 三个转换 GameTest 的竞态：`succeedWhen` 在**第一个 tick** 就抛错判定失败，而转换要到
  死亡被处理的下一 tick 才发生，导致 CI 上随机失败两次。改为「目标未达**且**尸体已消失」
  才判失败；连跑 3 次均 95/95
- `Catalogue` 的套装成员索引改为从 items 反推：此前由调用方传入空 Map，
  会让每个套装都显示成没有成员

### Changed

- `unloadLoss`/`unloadReturn` 的形参语义从「发数」改为「材料值」，损耗按材料计而非按发数计
  （损耗是往返成本，成本发生在材料上）。100 发布弹现在退 49 材料，不再是 99
- `CatalogueItem.Price` / `Range` 改用 `double`（区间含 226.8 这类小数）；
  `CatalogueItem` 增加 `icon`；`Range` 增加 `midpoint()` 与 `contains(double)`
- 品质以原始 pak dump 为准：导出表的稀有度列有 2 行与 dump 不一致（第 144、395 行），
  核对 `item_LV_28` 后判定 dump 正确，逐行记入 `catalogue.json` 的 `disputes[]`

### Added（物品目录接入导出表，D62）

- 物品目录接入导出表（部分取代 D60）：`catalogue.json` 改由
  `tools/gameplay/import_workbook.py` 从 `export/G2物品总表.xlsx` 生成。描述 **666/666**、
  价格改为**每件物品各自的真实区间**、套装归属 **230 件**、图标路径 666 条
  （仅作重绘参考，不并入 `assets/g2xmc`，遵守 D61 决策 5）
- 套装效果接线准备：导出表给出 **155 个档位**，每档带通道名与原始增量值，
  `Suit.SuiteTier` 新增 `channel`/`value`，不必再解析中文文案
- 原作物品数据导出（D61）：`export/G2物品总表.xlsx`（9 个 sheet，1516 件物品）、
  `export/icons/`（1516 张原作图标 PNG + 索引）、`tools/gameplay/decoded/item_tables.json`
- 解码脚本 `tools/gameplay/decoded/decode_item_tables.py`：从 pak 取 11 张表（装备/消耗/杂物/
  强化部件/套装/套装展示/价格/词条字典/词条范围/随机步进/运行时行表），产出可复核的 JSON
- 图标脚本 `tools/gameplay/decode_item_icons.py`：解 DXT1 与 B8G8R8A8 两种纹理，
  按「槽位分组 + 组内顺序」映射到物品；输出 PNG、`icon_map.json`、`图标索引.csv`
- 表格脚本 `tools/gameplay/export_item_catalogue.py`：从 `item_tables.json` 重建工作簿，
  改样式或加列不必再碰 pak
- 文档 `docs/物品数据导出-使用说明-v0.1.md`：流水线、五条坑、公式、图标映射规则、未完成项
- 物品目录（D60）：`data/Catalogue` + `CatalogueItem` + `CataloguePricing`，收录原作
  `table_EQ_info` 的全部 **666 件装备**与 **75 套套装**。名称/槽位/品质从原作解码；
  描述、变卖价、拆解价按 owner 口径**生成**——当时判定这三列只有生成一条路（`item_text_13` 全 null、
  `item_price_*` 全 0、`item_suit_type_162` 全 -1），真实价格只在 `table_price_info` 里按品质六档给出。
  **此结论已被 D61 部分取代**：上述空值只存在于运行时表，构建表里文本/套装/倍率齐全。
- 价格区间 + 正态分布：每件物品的变卖价/拆解价以品质档值为 μ、±20% 为窗口，按正态分布取样后夹紧，
  并记录取样所用的窗口（`price.sell_range` / `dismantle_range`）以便复核
- 套装：75 套各有名称、原作描述（`suit_chat`）与 2/3/4 件的分层加成文案（`suit_gain_info_1..3`）
- 美术/描述/名称/价格四条通道预留：`CatalogueItem.id` 即贴图注册键，`description` 字段已入结构待填
- 生成器：`tools/gameplay/gen_catalogue.py`（seed + spread 可调）与
  `tools/gameplay/decoded/decode_enemy_loot.py`

### Changed

- 战利品按三档（D60）：`economy.json` 的 `loot` 由单档改为 `small`/`elite`/`boss` 三行，
  数值来自解码的 `table_enemy_loot_row`（104 行）：普通 48 行分数概率 1–4 件、精英 19 行 0.75、1–6 件、
  Boss 25 行 1.0、1–18 件（12 行不掉落）。`NecromorphLoot.tierOf` 按 `g2_boss`/`g2_elite` 标签路由
- `NecromorphEntity.isBoss()` 新增：此前只有 `TAG_BOSS` 常量，没有读取方法

### Added（B6 经济，D59）

- 两级弹药（D59）：新增物品 `ammo_recyclable`（弹药回收品）。尸变体掉落它，铸造台按
  `economy.recycle.scrap_per_item` 回收成废料点数，点数再由 `press` 铸成备弹——「回收品 → 原料 → 备弹」
  三段各有唯一入口。新增 `loot/NecromorphLoot`：掉落概率与件数取自解码的 `table_enemy_loot_row`
  （小怪-切割者组中位 9%、1–3 件），科研点只沿天赋 `battle_006`（认清现状）按等级发放
- 卸弹口径（D59）：`economy.unload`（1%、floor、最少损失 1 份原料）。`WeaponReserve.unloadLoss/
  unloadReturn` 为可测纯函数，`unload(player, gun)` 清零备弹并折算原料，二次调用是 no-op
- 换枪自动退弹（D59）：`WeaponSlots` 的两条换装路径都先卸弹再落位；铸造台 `sneak` 右键提供手动卸弹

### Fixed

- 26.2 `Registry#getValue` 是 `@Nullable`（缺失返回 `null`，不回退 air）：`NecromorphLoot.lootItem`
  原按 `== Items.AIR` 判断会漏判 null，`AmmoPressBlock.isRecyclable` 原把可能为 null 的值直接传给
  `stack.is(...)`（26.2 只有 `is(Predicate<Holder<Item>>)` 重载）会 NPE。两处改为显式 null 检查
- `SliceGameTest` 缺 `Entity` import（且 `EntityTypes` 与 `Attributes` 的 import 被压在同一行），
  `EconomyRulesTest` 仍按旧的 `refund`/4 字段 `EconomyRules` 构造 —— 上一轮遗留的编译中断已补齐

### Changed

- 备弹容量 `reserve.magazines` 4 → **9**（owner 口径），按**基础弹匣**计算，弹匣配件不会连带抬高上限
- `economy.json` 的 `status` 由 `authored` 改为 `mixed`，逐段标注「解码 / owner 裁决 / authored」；
  删除旧的 `refund` 段

### Added（经济点数化，D57）

- 经济点数化（D57）：新增 `data/g2xmc/gameplay/economy.json` + `data/EconomyRules`（三货币的旧物品
  汇率、铸造台价格与产量、备弹容量、退款损失比例，全部注明 authored，只有 1% 退款损失来自 PLAN §8.5）
  与 `player/Economy`（`get/add/spend/migrate`，饱和运算、`spend` 全有或全无）。废料 / 信用点 / 科研点
  从此只存在于玩家档案里，`copyOnDeath` 保证死亡不丢
- `Economy.migrate(player)`：登录时把旧货币物品一次性转成点数（`ammo_scrap`/`ammo_light` → 废料 1:1、
  `junk_valuable` → 信用点 1:25、`tech_data` → 科研点 1:10）。清空物品即入账，**不需要背包空格**，
  重复执行不会二次入账
- 每枪备弹：新增组件 `g2xmc:reserve` 与 `combat/WeaponReserve`（容量 = 弹匣 × 4、写入夹上限、
  `refund` 取整、`unlimited` 判定）。备弹挂在枪的 `ItemStack` 上，因此双持两把同型枪的备弹天然独立
- 副武器恒不耗备弹、`pistol_heavy` 按内容清单的无限默认弹种兜底；判据是"槽位 + 数据"，同一把枪进
  主槽仍然消耗备弹
- 铸造台改为**收废料点数、喂某一把枪的备弹**：手持枪喂该枪，空手喂战斗态当前槽（并写回机架）；
  备弹已满或点数不足时一分不扣
- 技能退款账本 `CharacterState.paid`（技能 → 实付点数）：解锁按声明价扣、切角色按账本退；
  `PlayerProfile.SCHEMA` 2 → 3
- `/g2 kit` 改为发放"满弹匣 + 满备弹"的枪与废料点数；`/g2 character info` 补印废料
- `EconomyRulesTest`（8 项）+ `ProfileCodecTest` 2 项 + `CharacterDataTest` 1 项
- 存档字段保留 `player/SchemaCompat.preservingUnknown`（D56）：把本版本不认识的字段以 `Dynamic`
  存下并在保存时合并回写，已知字段优先；`schemaVersion` 取 `max(载入值, SCHEMA)`（v1 升到 2、
  未来的 v3 保持 3），`PlayerProfile.foreign()` 供登录告警。`PlayerProfile` 与 `CharacterState` 均套用
- `CharacterSwitch.normalizeSidearm(player)`：读档后把与当前角色不符的副武器收回背包（背包满则
  保留但不可用），登录时执行；`WeaponSlots.fire`/`reload` 增加副武器白名单守卫并在被拒时惰性重试归一化
- `ProfileCodecTest` 覆盖 v1→v2 无损往返、未来 schema 字段与版本号保留、声明字段清单与实际编码键一致

### Fixed

- **货币有两份真相（点数化没落地）**：`scrap` 计数从无写入路径，流通物是四个物品；满背包时铸造台
  把产物 `drop` 到地上而不是入账。现在货币只有点数一份真相，旧物品在登录时无损转换
- **技能退款可能凭空铸点（潜伏）**：解锁恒扣 1 点、退款读**当前**表价，任一技能定义价 > 1 时
  "1 点解锁 → 切角色退 N 点"可无限循环。现在两侧都读账本，旧存档无账本项时回退表价
- **换弹不区分武器**：此前所有枪共享背包里的同一种弹药物品，没有每枪备弹；失败路径还会在拒绝时
  改动状态。现在换弹从本枪备弹取一整匣，且"备弹不足"是零副作用失败
- 尸变体掉落由物品改为给击杀者记点（玩家绑定货币不再以物品形式躺在地上，避免第二次转换/丢弃）
- 移除已无调用者的 `WeaponActions.ammoItem/countAmmo/consumeAmmo`

### Fixed

- **未来版本存档被降级写回（静默数据丢失）**：此前所有字段都是 `optionalFieldOf`，schema 3 的存档
  能读入但未知字段在下次保存时被抹掉，且版本号被强行改回 2。现在未知字段原样保留，版本号不再降低
- **存档里的非法副武器仍可开火**：副武器白名单只在装备与切角色时校验，读档不校验、开火也不校验，
  旧存档（白名单出现之前写的）或角色表改动后的存档可以带着别的角色的副武器开枪。现由读档归一化 +
  开火/装填守卫双重拦截
- 角色状态统一发布入口 `player/Progression.publish(player)`（D55）：归一化存档 → 重算属性 → 记录指纹 →
  发送 `ProfileSync` 与 `TalentSyncPayload`。登录、重生、升级、技能解锁、点天赋、切角色全部改走它
- 天赋第 11 层自动节点真正生效：本类别投入 51 点后由 `TalentProgression.grantAutoNodes` 免费授予
  （幂等、不扣点、不计入"已投入"）；此前 `isAutoNode` 让它不可购买而无人授予，`battle_121` 的
  「枪械伤害 +7.5%」等解码效果永远不生效
- `TalentRules.refusal(...)`：把"能否提升/为何不能"收成唯一纯函数（`MAXED / AUTO_NODE / NO_POINTS /
  LAYER_LOCKED / PREREQUISITE`），服务端裁决、命令列表与客户端渲染共用
- `/g2 talent list` 每行显示拒绝原因；天赋界面第 11 层节点标「自」并在 tooltip 说明自动获得规则
- B5 架构审查修复（`docs/REVIEW-ARCH-B5-2026-12-06.md` P1）：
  - **战斗会话唯一出口**：新增 `CombatLifecycle.exit(player, Reason)`，手动退出 / 断线 / 重生走同一
    入口；新增 `CombatResources.exit(player)` 负责移除实体上的修饰符（满忍痛硬直此前会把 −60% 移速
    永久留在退出战斗的玩家身上，因为移除它的代码只对战斗态玩家运行）
  - **枪伤类别**：新增伤害类型 `g2xmc:g2_bullet`（普通弹、不穿甲），`Hitscan` 普通段改用它，
    `DamageKind.of` 显式映射为远程；此前普通段用 `player_attack`，被判成近战，护盾远程效率与
    护甲近战效率全用错。类别与"是否穿甲"从此是两个独立属性
  - **危险区域按维度归属**：`DangerZones` 由一份全局列表改为 `Map<dimension, List<Zone>>`，
    倒计时/结算/广播只读本维度，修掉"每 tick 被每个维度各推进一次（三倍速）并在传入维度结算"
  - `death.attack.g2xmc.bullet` 中英文案
- B5 操作层（后坐/开镜/槽位/切枪/翻滚/近战）：
  - **四个武器槽**：`WeaponLoadout` 由 3 槽扩为 4（0/1 主武器、2 副武器、3 近战），旧三槽存档无损读入；
    准入规则集中为 `WeaponSlots.refusalReason(slot, isGun, weaponId, allowed)`（主槽只收枪、副槽只收
    角色登记的副武器、近战槽只收非枪），`/g2 combat assign|fire|reload` 参数放宽到 0–3
  - **副武器锁定数据**：`characters.json` schema 1→2 新增 `sidearm`（aya=照相机、ten=双持转轮、
    其余=轻/重手枪），`CharacterDefinition` 携带，`WeaponSlots.allowedSidearms(player)`
  - **切枪门禁**：新增 `combat/WeaponSwap`，切枪倒计时期间不能开火；枪↔枪 6 tick ÷ AGI 切枪通道，
    涉及近战槽时取原版攻击间隔一半；进入战斗态免切枪；切枪强制落镜
  - **开镜**：`weapons.json` 每把枪新增 `spread_ads_degrees`（腰射锥 × 0.35）；新增 `combat/AimState`
    （抬镜 4 tick、锥角插值、满镜且静止时随机散布归零、倒地落镜且不能开镜）
  - **后坐**：`weapons.json` 每把枪新增 `recoil_vertical/horizontal/recovery_ticks`（轻手枪锚点
    0.9°/0.3°/3 tick，按每发伤害缩放）；新增 `combat/Recoil`（相对旋转上抬、每 tick 回弹 65%、
    STR 通道缩放、多枪叠加）
  - **翻滚 / 滑铲**：`CombatRoll.act(player, slideWanted)` 统一入口，扣耐力（15 / 10）、
    8 / 6 tick 无敌、DEX 缩短冷却；冲刺 + 翻滚键 = 滑铲（冲刺状态由服务端判定）
  - **快速近战**：新增 `combat/QuickMelee`（3 格正面、10 耐力、冷却取原版攻击间隔、伤害走近战通道，
    并接入 `CriticalHit` 的暴击/背身/弱点——B4 审查 R7 关账）
  - 客户端：Z 开镜、C 切枪、H 近战，开火改为打服务端认定的当前槽；HUD 标出当前槽、副/近标签与开镜状态
  - `CombatSyncPayload` 增 `activeSlot`/`aiming`；`CombatActionPayload` 的 `SELECT` 由空实现改为真正切换，
    新增 `AIM`/`MELEE`/`CYCLE`；`ServerState` 与离战清空四张新表
- 属性点数据层（B1）：`stats.json` 定义六维 × 25 个通道，**单维上限 282**
  （12 槽 × 16 + 可分配 42 + 强化 48）；`StatChannel`（封闭枚举）、`StatDefinition`、`StatRules`
  （budget/caps/baseline/graduation）、`StatMath`（求和/夹取/缩放/概率钳制）；
  `GameplayData` 加载并校验预算恒等式
- 原作数据解码：`tools/gameplay/decoded/`（天赋 123 条 + 枚举、配件 109 行 + 8 槽、装备 1516 行 +
  55 词条 + 75 套装），由三个子代理从本机 UAssetAPI dump 解码，附独立复核脚本
- 天赋数值：`talents.json` schema 2，收录解码后的每级数值、单级标记（33 条）、前置（6 条）、
  原文描述；`TalentModifiers` 把移速/近战/枪伤/散布/换弹五个通道接到玩法
- 天赋前置条件：`TalentRules.prerequisiteMet` + `TalentProgression.Result.PREREQUISITE`
- 天赋界面 tooltip 显示每级/当前数值、前置与「另有脚本效果」
- P1 战斗模式：服务端权威的 `g2xmc:combat_sync`；3 个武器槽独立于物品栏（`WeaponLoadout` 存入
  `PlayerProfile`，schema 1→2，旧档无损）；开火/换弹/翻滚客户端意图包；服务端 `FireRateGate`
  按 `fire_rate_ticks` 节流；战斗模式下拦截工作方块、放行拉杆/按钮/门/活板门/栅栏门/床
- P1 HUD：战斗模式武器行（槽位、名称、弹匣），替代手持枪械弹药行
- P2 武器运行时：9 把原作枪全部注册为物品（`G2Items.guns()`），全部数值取自 `weapons.json`；
  按武器 `ammo_type` 取弹；`spread_degrees`（锚点 20/11 换算）与 `armour_pierce`（AP 弹走
  `g2xmc:gunshot_ap` + `#minecraft:bypasses_armor`）；`automatic` 逐行登记，客户端长按开火
- P2 危险区域：精英尸变体砸地预警，`danger_zones` 包 + 26.2 `LevelRenderEvents` 提交流程
  （`submitCustomGeometry`，不碰 GL）绘制收缩圆环
- P3 角色数据化：`characters.json` 收录六个原作角色；`Characters` 从数据层构建；
  技能伤害公式只写已解码的四条（aya/mmj/nue/res），ten/yuk 走通用兜底并标 UNKNOWN
- P3 切换事务：`CharacterSwitch`（战斗中禁止、退还已投入技能点、重刷被动与六维、三包同步）
- P3 天赋树：`talents.json` 123 条（4 类 × 11 层）；`TalentRules` 层解锁与 51 点自动节点；
  `TalentProgression` 服务端裁决；`TalentScreen` 界面（T 键）+ `talent_sync`/`talent_spend`；
  `/g2 talent list` 与 `/g2 talent spend`
- P0–P3 命令：`/g2 combat [on|off|assign|fill|fire|reload|roll]`
- B2 属性点装备：`STAT_POINTS` 组件（`Map<String,Integer>`，持久化 + 同步）+
  `StatPointsCodec`、`EffectiveStats`（等级点 + 已装备槽位点，含指纹）、`StatRecompute`（每 10 tick 按指纹重算）；
  野战三件套与护符改为给属性点，材质防御归零；`Characters.applyStats` 完全由 `stats.json` 驱动；
  新角色初始 2 点属性点
- B3 战斗会话 + 三池：`CombatSession` 进入时快照饥饿并把耐力上限按
  `0.10 + 0.90 × hunger/20` 换算、冻结饥饿、回退该 tick 的自然回血；`CombatResources` 实现
  耐力（疾跑/翻滚消耗、延迟后 12/s 回复、STR 重置返还）、护盾（INT 容量、延迟后 2/s、正面弧）、
  忍痛（30% 延迟、2/s 转真实伤害、满条硬直）；死亡/断线/关服清空
- B4 伤害分层：`armor.json` + `ArmorRules`/`ArmorMath`（覆盖比例、逐层逐类型效率、
  皮革 0.35/1.0 与合金 1.0/1.6 锚点）、`G2Armor` 独立容量池、`DamagePipeline`
  （护盾 → 闪避 → 覆盖拆分 → 护甲容量/溢出 → 血肉效率 → 忍痛 → 血量，纯函数 + 实时结算）；
  `CombatDamage` 在 `ALLOW_DAMAGE` 接管战斗态玩家伤害并以 `g2_ballistic`/`g2_impact`/`g2_arcane`
  重施加（进 `#bypasses_armor` 与 `#bypasses_cooldown`）；暴击（含弱点：包围盒上部 25%）与
  背身（目标朝向背后 60° → ×1.5，与暴击乘算）接入 hitscan；`Downed` 倒地（1 HP 表达、无敌、
  移速 −85%、10 s 无队友则死、右键救起、离开战斗态视为死亡）

### Fixed

- 角色状态快照分散（D55）：
  - **升级后天赋界面点数不更新**：`AFTER_DEATH` 的升级分支只重算属性、不发任何快照，天赋界面头部仍显示
    旧点数，新点数对应的节点被画成"点数不足"，必须切角色或重登才能用。现由
    `Progression.awardExp` 统一发布
  - **解锁技能后天赋界面点数不更新**：该路径只发 `ProfileSync`，而界面点数来自 `TalentSyncPayload`
  - **前置未满足的节点被画成可点**：界面只判断层解锁与点数，服务端却会以 `PREREQUISITE` 拒绝。
    现在两侧都读 `TalentRules.refusal`
  - **`categoryPoints` 两份实现合一**：`TalentRules` 的纯函数与 `TalentProgression` 的手写循环可能各自
    演化；反向验证中只破坏前者时测试全绿（因为无人调用），已合并为一份
- 架构审查 P1 修复（`docs/REVIEW-ARCH-B5-2026-12-06.md`）：
  - **满忍痛硬直退出战斗后永久减速**：移除修饰符的代码只对战斗态玩家运行，退出后无人清理。
    改由 `CombatResources.exit` 在会话出口移除；GameTest `leavingCombatRemovesTheStaggerSlow` 守住
  - **重复「进入战斗」等于免费回血**：`setCombat` 拿返回值与新值比较（恒假）却仍执行
    `CombatSession.enter` + `refill`。现在状态相同即返回，只补发一次快照；
    `reEnteringCombatKeepsThePools` 守住
  - **断线/重生不清开镜、切枪、后坐、近战冷却**：统一出口后一并清理，且快照不再可能给出
    「非战斗但开镜」；`disconnectExitDropsHandlingState` 守住
  - **枪击被判成近战**（见 Added 中的 `g2_bullet`）；`gunshotKeepsItsRangedCategory` 守住
  - **切角色可造出非法副武器组合**：`CharacterSwitch` 切换前复核；不兼容则收回背包，
    背包放不下就拒绝切换并保持原状（`SIDEARM_NO_SPACE`）；两条 GameTest 守住
  - **危险区倒计时按维度数加速**（见 Added 中的按维度归属）；`dangerZonesBelongToTheirDimension` 守住
- B4 审查反馈（`docs/REVIEW-B4-2026-12-06.md`）：
  - **救起被回血回滚**：`CombatSession.enforce` 把任何血量上升当自然回血，倒地期间基线是 1 HP，
    所以救起到 4 后下一 tick 被强制打回 1、再挨一下立刻二次倒地。新增 `CombatSession.acceptHealth`
    作为「有意回血」入口，`Downed.revive` 调用它；GameTest `reviveSurvivesTheNextCombatTick` 守住
  - **护盾此前没有正面锥**：`BASE_SHIELD_ANGLE` 零引用，背后伤害照吃。改为 `SHIELD_ARC_DEGREES`
    （总夹角 120° = ±60°），护盾与闪避共用 `withinArc`；GameTest `shieldOnlyCoversTheFront` 守住
  - **忍痛满条硬直此前只有常量**：`painOverflowing` 无调用者。现在满条进入硬直（移速 −60%、禁止开火），
    降到半条解除；GameTest `fullPainBarStaggersAndBlocksFiring` 守住
  - **虚空 / `/kill` 被转成倒地**：`onAllowDeath` 现在放行 `#bypasses_invulnerability`
  - **弱点单测空转**：原先断言「常量的值等于 0.75」，即使删掉判定逻辑也通过；改为真跑
    `heightFraction` / `isWeakPoint`（含 0.74 否、0.75 是、零高包围盒）
  - `G2Armor.tick` 补注释：换更好的甲只夹上限不补满，避免换甲白嫖修理
- 危险区域倒计时原以 `gameTime` 绝对值计量，GameTest 关卡不推进 gameTime 导致永不结算；
  改为显式 tick 计数（D40）
- `WeaponLoadout` 的空槽用 `ItemStack.OPTIONAL_CODEC` 编码：普通 `CODEC` 拒绝 air，
  导致空武器槽无法写进持久化 attachment
- 未知角色 id 不再静默回退 `aya`，改为显式抛错（D41）
- 六维：AGI 由 +0.5%/点 改为文档的 +0.2%/点；STR 改为「基础攻击 × 1.5%/点」

### Removed

- `G2Components.QUALITY` 数据组件（注册后全仓库无读写，D38）

### Changed

- 武器槽由 3 个扩为 4 个（主 0/1、副 2、近战 3），客户端开火改为「服务端认定的当前槽」，
  切枪/开镜/近战接入新键位（Z / C / H）；HUD 武器行标出当前槽并区分副武器与近战
- 战斗模式翻滚键不再固定普通翻滚：冲刺时按滑铲处理（服务端读冲刺状态）
- 进入战斗模式时自动选中第一个已装备槽且不计切枪时间
- 美术 v0.2 接入（8 张）：`ammo_press` / `necro_spawner` 方块贴图、4 张分族尸变体皮肤
  （骷髅/蜘蛛/自爆/潜行）、野战套装的 2 张穿戴层贴图；与原包 SHA-256 逐字节一致
- **野战套装的外观接入**：原 `ArmorMaterials.IRON` 的 `asset_id` 是 `minecraft:iron`，
  26.2 的穿戴贴图由 `Equippable.assetId → assets/<ns>/equipment/<id>.json` 决定，
  所以此前无论物品贴图怎么画，身上始终是原版铁甲。现改为自建 `ArmorMaterial`
  （数值仍复用铁质）指向 `g2xmc:field`，新增 `assets/g2xmc/equipment/field.json`
- 美术：合并 owner 重绘的 23 张像素资产（17 物品、2 方块、3 实体贴图、1 模组图标），
  与 `G2XMC-Pixel-Assets.zip` 逐字节一致；`tools/assets/gen_items.py` 默认跳过手工贴图，
  只有 `--force` 才重绘
- 打包：`G2XMC-Pixel-Assets.zip` 移出 `src/main/resources/`（原本会被打进 jar），
  保留在 `tools/assets/source/` 作溯源

### Known issues

- 战斗态伤害的重施加只有真实客户端连接才能落地：GameTest 的 mock player
  `connection.hasClientLoaded()` 永远为假，`ServerPlayer#isInvulnerableTo` 会拒绝一切伤害，
  所以该层用「直接调用 `ALLOW_DAMAGE`/`ALLOW_DEATH` 回调」验证
- 忍痛只延迟血肉承担的部分（护甲份额由容量池支付，见 D47）；护甲容量 `×4` 是标定参数，
  G2 原值未解码
- 近战暴击/背身已接入快速近战（B5）；护甲容量池未持久化、无修甲台
- 开镜的视野缩放/枪模位移与滑铲的降身位需要客户端渲染，尚未实现（只有数值与判定）
- `gunshot_ap` 不在 `#minecraft:bypasses_cooldown`：10 tick 内的第二发穿甲命中只结算增量，「每发子弹是否都算」属平衡口径，待 owner 裁定
- 存档里已存在的不兼容副武器尚未在读档时归一化（随 B6 存档边界处理）；跨维度时客户端危险圈不会立即清除
- 「副武器必带」只做了槽位白名单，未强制发放；副武器无限备弹与按枪备弹已在 B6 经济落地（D57），
  「强制发弹」仍属装备/经济决策
- 备弹容量（4 个弹匣）、旧货币汇率（1 / 25 / 10）、铸造台价格产量均为 authored 数值：原作的
  `ammo_pack` 列与经济表尚未解码；备弹不分弹种，`+备弹量` 类天赋通道也还没有落点
- HUD 不显示备弹数字（只在换弹/铸造时用 overlay 文案报一次）；铸造台的空手/手持交互按 26.2 的
  `useItemOn → TryWithEmptyHandInteraction → useWithoutItem` 顺序实现，未经显示会话目视
- 货币玩家绑定后，非玩家击杀的尸变体不再掉落任何东西（口径见 D57 决策 5）
- 护盾/护甲/忍痛三条 HUD 未做（B7）；犬走椛「闪避转免伤」与天赋背身角度扩展缺数据
- 天赋中 64 条的效果在蓝图字节码里，未解码，`effects` 为空并标 `script_driven`
- 63 个天赋效果键中只有 5 个有忠实通道；其余（护盾/耐力/后坐/掉落率/隐蔽等）属 G2 专有系统，
  仅作数据保存，不生效
- 装备的词条与套装在出货数据里全为空，必须由 `table_gain_type_data × table_gain_type_random` 生成
- nue/res/ten/yuk 无技能组与被动设计（PLAN §7 决策 10），显式标记 `*_unset`
- 天赋界面与 v0.2 美术均未经显示会话目视；无客户端 GameTest
- `necromorph_arm.png` / `necromorph_growth.png` 暂无代码引用（等自定义肢体模型）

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
