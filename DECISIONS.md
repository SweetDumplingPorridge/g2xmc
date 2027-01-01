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
| [D76](#d76--战斗状态不再冻结饥饿实时精力上限入战初始化与回血限速38-s1s2) | 2026-12-12 | #38 战斗饥饿与精力（S1+S2） | 已实现，Draft PR #39 |
| [D77](#d77--战斗-hud-接入美术组像素仪表并同步精力上限与护盾) | 2026-12-12 | 战斗 HUD 接入美术组像素仪表 + 资源同步 | 已接入，待实机目视 |
| [D78](#d78--s2-的食物回血限速必须双端加载物理客户端承载整合服) | 2026-12-12 | S2 的 mixin 双端加载 | 已修，待实机 |
| [D79](#d79--通用功能优先评估成熟-fabric-modissue-40) | 2026-12-12 | 通用功能 Mod 接入路线（issue #40） | 首批结论已记录；PickLoot 小样已跑，其余候选未联调 |
| [D80](#d80--s3a战斗背包进食的服务端骨架issue-38-s3) | 2026-12-12 | S3a 背包进食服务端骨架 | Draft，未接 S3c |
| [D81](#d81--s3b背包会话c2s-限流与-requestidissue-38-s3) | 2026-12-12 | S3b 背包会话与 C2S | Draft，显式会话，非菜单 |
| [D82](#d82--死亡屏隐藏-hud并让-s2-停止死亡玩家issue-38-边缘缺陷) | 2026-12-12 | 死亡屏 HUD / S2 死亡门控与 HUD 布局 | 已合并 #44，主世界实机 PASS |
| [D83](#d83--downed-状态一致性ai-不吃倒地目标饥饿暂停退战不假死issue-45) | 2026-12-12 | Downed 状态一致性（issue #45） | 已合并 #46，待实机复验 |
| [D84](#d84--s3c-进食进度包服务端权威可选-s2cissue-38) | 2026-12-12 | S3c 进食进度 S2C | 已随 #42 合入 0c24633，无客户端 UI |
| [D85](#d85--s3c-战术背包用服务端容器试行issue-38) | 2026-12-13 | S3c 真实战术背包屏幕 | Draft #47；实验开关默认关闭 |
| [D86](#d86--s3c-整栈合并顺序42-先47-后issue-38) | 2026-12-12 | #47 整栈合并顺序 | 已执行：#42 于 0c24633 合入，待 #47 复审 |
| [D87](#d87--开发期合并与实机验收分开) | 2026-12-13 | 开发期合并与实机验收分开 | 生效 |
| [D88](#d88--公开仓库的信息披露边界与交接文档的授权边界) | 2026-12-12 | 披露分档、交接文档授权边界、去机器专属值 | 生效 |
| [D89](#d89--s4-配件的数据模型与射击效果口径消音器瞄具) | 2026-12-13 | S4 配件组件、消音器/瞄具效果口径 | Draft；物品/UI 后置（S4-4） |
| [D90](#d90--客户端预测缺口在输入层拦而不是拦-inventorysetselectedslot) | 2026-12-13 | 客户端预测缺口在输入层拦 | 生效 |
| [D91](#d91--战斗背包进食的槽位写计数用单调-version-关闭-d80-的同-tick-缺口) | 2026-12-13 | 槽位单调写计数 + `Inventory` 钩子，关闭 D80 同 tick 缺口 | 已随 #67 合入 main `f4e9636`；**复审 P3 已修**（`pickSlot`→TAIL、受损分支记精确槽）；仅覆盖已挂钩入口，残余见正文；实机/多人 NOT RUN；普通入口未开 |
| [D92](#d92--s4-4a-配件物品与服务端安装卸下的口径) | 2026-12-13 | S4-4a 配件物品 id、服务端安装/卸下口径 | 已随 #61 合入 main `39bcc65`；**修订一**：拒绝非默认组件的配件，卸下仍返回默认栈（完整保留 DEFERRED） |
| [D93](#d93--s4-4b-1-配件安装与卸下的-c2s-意图与服务端自解析) | 2026-12-13 | S4-4b-1 C2S 意图、服务端自解析、门控/限流/反馈 | 已随 #65 合入 main `3108e57`；UI/获取途径/实机仍 DEFERRED |
| [D94](#d94--s5-噪音事件模型与可插拔-noisemodel) | 2026-12-13 | S5 噪音事件模型 + 可插拔 `NoiseModel`（枪声/换弹/爆炸接入） | 已随 #69 合入 main `1ca95b1`（feature head `9a8da8a`，基线 `3290503`）；换弹不受消音器 DEFERRED；Creeper 引信/实机/多人/画面 NOT RUN；**目标侧口径由其后的 D95 更正**（原 `g2_infected` 过滤不匹配任何实体） |
| [D95](#d95--噪音目标侧的尸变体判定与最近玩家口径d94-更正) | 2026-12-14 | 噪音目标侧：统一尸变体判定 + 保留「离怪最近」+ 排除倒地（D94 更正） | 已随 #73 合入 main `5ab0d74`（产品 head `6b53a2e`；实测/CI 基线 `fcf42e3`）；实机/多人/画面 NOT RUN，球形听觉另立设计 |
| [D96](#d96--s5-2-苦力怕引信噪音与有界历史) | 2026-12-14 | S5-2：Creeper 引信爆炸接噪音、有界事件历史、换弹消音器口径 | 已随 #76 合入 main `05df83c`（产品 head `80f0675`）；UI/可视化 DEFERRED 给云端组（PR #75），实机/多人 NOT RUN |
| [D97](#d97--s5-3-只读噪音快照的-s2c-契约) | 2026-12-14 | S5-3：只读噪音快照 `g2xmc:noise_hud_v1` 的 S2C 契约（给云端 HUD 消费） | 已随 #78 合入 main `a746c40`（base `49ef4b7`，产品 head `fb88c27`）；门控 = 属性 + GAMEMASTER、≤8 条、≤1 包/20 tick 且仅变化时发、只读无接收器；真实客户端/HUD 渲染/多人 NOT RUN |
| [D98](#d98--s4-4b-2a-背包手配件屏幕与访问协商) | 2026-12-14 | S4-4b-2a：背包手配件屏幕（J）、可选 `attachment_access_v1` 访问协商、复用 D93 意图 | 已随 #79 合入 main `49ef4b7`；仅背包手，不含 LOADOUT/2b 获取；实机/画面/多人 NOT RUN |
| [D99](#d99--s4-4b-2b-开发期配件补给) | 2026-12-14 | S4-4b-2b：开发期配件补给 `g2xmc:attachment_sample_v1`（单字节槽码、服务端选物品/数量/目标格、复用 D98 门控与 D93 预算） | 已随 #81 合入 main `efe8bee`（产品 head `c8d03c0`，原 head `3fd019e`；base `91f8940`）；仅开发测试，不是正式获取/经济；实机/专服/多人 NOT RUN |
| [D100](#d100--s6-1-听觉记忆只读) | 2026-12-15 | S6-1：听觉记忆（只读）`HearingMemory` + `NoiseBus#lastHeard` | 已实现（Draft PR，分支 `feat/20261215-s6-1-hearing-memory`）；只记录、不迁移状态、不改 AI；S6-2 迁移条件待 owner；实机/多人 NOT RUN |
| [D101](#d101--s6-2-听觉优先警觉状态机与服务端配置) | 2026-12-15 | S6-2：听觉优先警觉状态机（CALM/SUSPICIOUS/SEARCHING/COMBAT/RETURN）+ `InvestigateNoiseGoal` + 服务端统一配置 `config/g2xmc-server.json`（`hearing`/`noise`） | 已随 #90 合入 main `b9e87a3`（记录 #91 `857f050`）；**取代 D95 的最近玩家 `setTarget`**，保留 `AABB.ofSize(position,2r,r,2r)` 盒；**修订二**：DWELL 继续占用 `MOVE`、同 tick 优先听觉仲裁（`vision.confirmTicks=1`）；**修订三**：已有追击目标（含原版反击 target）在升级声音下清 target 并进 SEARCHING/导航声源，低响度单条不打断；**修订四**：`SUSPICIOUS`/`SEARCHING`/`RETURN` 期间 `setTarget` 拒绝非视觉目标（封住末影人 `EndermanLookForPlayerGoal` 无 timestamp 重取与 5 身体受击假状态；`CALM` 对视/反击保留）；**修订四第 4 条（`SEARCHING` 受击抑制不切 `COMBAT`）已被 D102 取代**，其余口径保持；实机/专服/多人/寻路 NOT RUN |
| [D102](#d102--s6-3-受击反击优先于搜索blacklist-式-lkp) | 2026-12-16 | S6-3：受击反击优先于搜索/返回（Blacklist 式分级感知与 LKP）：伤害事件直接进入 `COMBAT` 锁定攻击者 | 已实现（Draft PR，分支 `feat/20261216-retaliation-priority`，基线 `f0d50e8`）；逻辑服务端 `ServerLivingEntityEvents.AFTER_DAMAGE`（`damageTaken > 0`、有效活体攻击者），任意状态→`COMBAT`、target=攻击者、LKP=攻击者位置、丢视线计时清零、清调查阶段/视觉进度/重复线索、保留 `lastConsumedSequence` 与已有 anchor；D101 的 COMBAT 声音规则与非受击 `blocksTargetAcquisition` 拒绝保持不变；不新增配置键/不改客户端/网络/渲染/依赖/版本/Mixin；398 单测 / 47 类、278 GameTest；实机/专服/多人/寻路/5 身体攻击/配置读写 NOT RUN |
| [D103](#d103--服务端配置combat-模块downedsession) | 2026-12-16 | 服务端配置：combat 模块（`downed`/`session`）5 个值迁移，默认值与玩法严格不变 | 已实现（Draft PR，分支 `feat/20261216-combat-config`，基线 `554887b`）；`ServerConfig` 新增 `combat.downed.{timeoutTicks,reviveHealthFraction,allyRadius}` 与 `combat.session.{reentryCooldownTicks,exitRegenWindowTicks}`，默认来自现有 public 常量；缺省/缺模块/缺键→默认、错类型 WARN+默认、越界 WARN+夹取；`Downed`/`CombatSession` 逻辑改读 `ServerConfig.current().combat()`（不缓存）；`apply` 日志含 combat 值、`reset` 自动恢复；其余 combat 模块未迁（后续 D104+）；402 单测 / 47 类、282 GameTest；实机/专服/多人/配置热改/外部路径 NOT RUN |
| [D104](#d104--服务端配置combatroll-模块) | 2026-12-16 | 服务端配置：combat.roll 模块（翻滚/滑铲无敌、速度、冷却）5 个值迁移，默认行为不变 | 已实现（Draft PR，分支 `feat/20261216-combat-roll-config`，基线 `437883c`）；默认取现有 `CombatRoll` 常量 8/6/1.2/1.55/20；范围 0–100/0–100/0–4/0–4/1–240；缺省/错类型/越界按 D101 口径；`CombatRoll` 读 `ServerConfig.current().combat().roll()`；其余 combat 模块未迁 |
| [D105](#d105--服务端配置combataimswap-模块) | 2026-12-16 | 服务端配置：combat.aim + combat.swap 模块（抬枪 tick、静止阈值、切枪基础 tick）3 个值迁移，默认行为不变 | 已实现（Draft PR，分支 `feat/20261216-combat-aim-swap-config`，基线 `af893b6`）；默认取现有 `AimState`/`WeaponSwap` 常量 4/0.0025/6；范围 raiseTicks 1–100、stillSpeedSqr 0–1、baseTicks 1–20；缺省/错类型/越界按 D101 口径；`AimState`/`WeaponSwap` 读配置；`CombatEating`/`CombatBackpack`/`CombatResources`/伤害常量未迁 |
| [D106](#d106--服务端配置combateatingbackpack-模块) | 2026-12-16 | 服务端配置：combat.eating + combat.backpack 模块（进食请求 TTL、背包会话 TTL）2 个值迁移，默认行为不变 | 已实现（Draft PR，分支 `feat/20261216-combat-eating-backpack-config`，基线 `91eb645`）；默认取现有 `CombatEating`/`CombatBackpack` 常量 200/600；范围 requestTtlTicks 1–1200、sessionTicks 1–2400；缺省/错类型/越界按 D101 口径；`CombatEating`/`CombatBackpack` 读配置；`CombatResources`/伤害常量未迁 |
| [D107](#d107--服务端配置combatresources-模块) | 2026-12-16 | 服务端配置：combat.resources 模块（耐力/护盾/疼痛 12 个已消费参数）迁移，默认行为不变 | 已实现（Draft PR，分支 `feat/20261216-combat-resources-config`，基线 `b5efad7`）；默认取现有 `CombatResources` 常量（100/12/1.2/15/10/2/5/120/0.5/2/-0.6/0.5）；范围按字段；缺省/错类型/越界按 D101 口径；`CombatResources`/`CombatRoll`/`DamagePipeline` 读配置；未使用的 `SPRINT_COST_PER_SECOND` 与伤害/护甲常量未迁 |
| [D108](#d108--服务端配置combatdamage-模块) | 2026-12-16 | 服务端配置：combat.damage 模块（疼痛延迟比例 + 暴击/背刺 5 个参数）迁移，默认行为不变 | 已实现（Draft PR，分支 `feat/20261216-combat-damage-config`，基线 `f7d1198`）；默认取现有 `DamagePipeline`/`CriticalHit` 常量（0.30/1.5/0.75/60/1.5）；范围 painFraction 0–1、critMultiplier 1–10、weakPointHeight 0–1、backstabArcDegrees 0–360、backstabMultiplier 1–10；缺省/错类型/越界按 D101 口径；`DamagePipeline`/`CriticalHit` 读配置；未使用的 `SPRINT_COST_PER_SECOND` 未迁 |
| [D109](#d109--服务端配置combatmeleerecoil-模块) | 2026-12-17 | 服务端配置：combat.melee + combat.recoil 模块（近战距离/朝向/耐力、后坐力恢复）4 个值迁移，默认行为不变 | 已实现（Draft PR，分支 `feat/20261217-combat-melee-recoil-config`，基线 `42bf1fb`）；默认取现有 `QuickMelee`/`Recoil` 常量（3.0/0.5/10.0/0.65）；范围 reach 0.5–10、minFacing -1–1、staminaCost 0–1000、recoveryPerTick 0–1；缺省/错类型/越界按 D101 口径；`QuickMelee`/`Recoil` 读配置；未使用的 `SPRINT_COST_PER_SECOND` 未迁 |
| [D110](#d110--服务端配置combatdangerzone-模块) | 2026-12-17 | 服务端配置：combat.dangerZone 模块（预警 tick、默认半径、伤害）3 个值迁移，默认行为不变 | 已实现（Draft PR，分支 `feat/20261217-combat-danger-zone-config`，基线 `eb7e61e`）；默认取现有 `DangerZones` 常量（30/4.0/4.0，新增 `STRIKE_DAMAGE`）；范围 telegraphTicks 1–200、defaultRadius 0.5–32、damage 0–100；缺省/错类型/越界按 D101 口径；`DangerZones`/`NecromorphEntity` 读配置 |
| [D111](#d111--服务端配置combatdownedfloorhealthslowamount-与-session-饥饿模块) | 2026-12-17 | 服务端配置：`combat.downed.floorHealth`/`slowAmount` 与 `combat.session.minHungerFraction`/`fullHunger` 4 个值迁移，默认行为不变 | 已实现（Draft PR，分支 `feat/20261217-combat-downed-hunger-config`，基线 `2a1069d`）；默认取 `Downed`/`CombatSession` 常量（1.0/-0.85/0.10/20.0，`SLOW_AMOUNT` 改 public 默认源）；范围 floorHealth 0.1–100、slowAmount -1–0、minHungerFraction 0–1、fullHunger 1–20；`Downed`/`CombatSession` 读配置；未使用的 `SPRINT_COST_PER_SECOND` 未迁 |
| [D112](#d112--噪音调试-hud-客户端只读列表) | 2026-12-18 | S5/S6 首片：客户端只读噪音调试 HUD，复用 D97 `noise_hud_v1`，不新增 C2S/协议/世界标记 | 已实现（Draft PR，分支 `feat/20261218-noise-hud-client`，基线 `54ce14f`）；`NoiseHudView` 缓存最新快照，本地 200 tick 过期（停发不立刻清空），空窗口覆盖旧记录；切维度/断线清空；`NoiseHudOverlay` 只读列表；不新增 C2S/协议/世界标记；真实客户端/画面 NOT RUN |
| [D113](#d113--拆解机首片服务端报价扣物与-scrap-测试链路) | 2026-12-18 | P5 首片：拆解机服务端报价/扣物/给玩家 `scrap` 测试链路，默认不开放 | 已实现（Draft PR，分支 `feat/20261218-disassembly-quote-slice`，基线 `ed0d9b1`）；`Disassembly` 仅服务端 API（无方块/菜单/命令/网络），由调用方传入固定 `Rule`；夹具用 `junk_valuable` + 5 scrap/item，不采用 15/30/45% 作默认值、不改 3 scrap→6 发；输入非法/产出为零不扣物；GameTest 1 条；真实方块/菜单/持久化/并发 NOT RUN |
| [D114](#d114--p4-首片野战外套与已知品质档) | 2026-12-18 | P4 首片：现有野战外套 + 一个已知品质档（GOOD），接通品质组件的存档/同步与客户端 tooltip | 已实现（Draft PR，分支 `feat/20261218-equipment-quality-slice`，基线 `cdf90bf`）；`g2xmc:quality` 组件绑定 `EquipmentQuality` 6 档；仅 `/g2 kit` 固定测试来源签发 `field_jacket`+`GOOD`；不改基础属性/价格/词条/掉落；无组件旧物品保持原行为；客户端 tooltip 追加品质行；GameTest 1 条；真实客户端画面/重登 NOT RUN |
| [D115](#d115--p4-首片单个-vit-词条) | 2026-12-18 | P4 第二片：单个 VIT 词条走现有 `EffectiveStats`/`StatRecompute` 属性通路，换装只结算一次、脱下撤回 | 已实现（Draft PR，分支 `feat/20261218-vit-affix-slice`，基线 `f63fc8e`）；`g2xmc:affix` 组件 `EquipmentAffix(vitality 1–16)` persistent+sync；`EffectiveStats.equipmentPoints` 合并到 `vit`；仅 `/g2 kit` 固定来源给 `field_jacket` 加 `VIT +2`（不改 `STAT_POINTS`）；客户端 tooltip 追加词条行；GameTest 1 条；真实客户端/重登/多人 NOT RUN |
| [D116](#d116--拆解机余额溢出整笔拒绝) | 2026-12-18 | 拆解机结算前校验权威余额容量，装不下完整收益时整笔拒绝、不扣物 | 已实现（Draft PR，分支 `feat/20261218-disassembly-overflow-guard`，基线 `bfbe95d`）；`Status.BALANCE_FULL`；`quote.scrap() > Long.MAX_VALUE - balance` 在 shrink/add 前拒绝；GameTest 增加 `balanceOverflowRejectsWholeRequestWithoutDeducting`（`MAX-5` 成功、`MAX-1`/`MAX` 拒绝且库存余额不变）；437 单测 / 48 类、294 GameTest；真实方块/菜单/持久化 NOT RUN |
| [D117](#d117--听力-gametest-夹具稳定化) | 2026-12-18 | 修复 hearing GameTest 既有的夹具污染与蜘蛛明亮环境随机清目标偶发失败，不改产品代码/不放宽断言 | 已实现（Draft PR，分支 `fix/20261218-gametest-stability`，基线 `2a1e403`）；`spawnBody` 清理夹具附近非玩家/非尸变体生物；蜘蛛夹具移除原版 `SpiderAttackGoal`（明亮环境每 tick 1% 随机清目标）并以前置断言固定；反向验证移除隔离 → 前置断言精确失败后恢复；437 单测 / 48 类、294 GameTest 多次通过；转换偶发由 #134 另修 |
| [D118](#d118--p4-套装-23-件累计效果首片) | 2026-12-18 | P4 第二片：field 三件套映射到套装 1，2/3 件只取最高档累计 Map，不重复叠加 | 已实现（Draft PR，分支 `feat/20261218-equipment-set-bonus`，基线 `ebfb33d`）；自定测试映射 `field_jacket/pants/boots` → 套装 1「幻想超限书屋」（原数据无归属）；`g2xmc:equipment_set` 组件 persistent+sync；2 件暴击率 +6%（枪/近战通道）、3 件仍 +6% 另加移速 +7.5%；`CriticalHit`/`Characters.applyStats` 接线，`StatRecompute` 指纹含套装；无组件旧堆栈保持原行为；GameTest 1 条；437 单测 / 48 类、295 GameTest；真实客户端/重登/4 件档/75 套 NOT RUN |
| [D119](#d119--p4-固定种子掉落表首片) | 2026-12-18 | P4 第三片：可固定种子验收的加权掉落表服务端首片；保底另做，计数归调用者/无持久状态 | 已实现（Draft PR，分支 `feat/20261218-seeded-loot-table`，基线 `038739e`）；`SeededLootTable` 纯函数：调用方 `Table(id, Entry(item, weight, min..max))`，`roll(table, seed, rolls)` 用 `RandomSource.create(seed)` 加权选条目并滚数量；返回新 `ItemStack` 归调用者；无全局计数/无持久化/无保底、不改现有 `NecromorphLoot`；GameTest 夹具表（非生产值）固定 seed 123456789 验收；437 单测 / 48 类、296 GameTest；真实掉落接线/保底/重启持久计数 NOT RUN |
| [D120](#d120--s4-配件逐枪白名单首片) | 2026-12-18 | S4 配件首片：现有消音器/瞄具服务端逐枪白名单；旧件可卸、不合法装配不扣物；获取来源仍为现有 `AttachmentSample` | 已实现（Draft PR，分支 `feat/20261218-attachment-whitelist`，基线 `5cb04f3`）；`AttachmentCompatibility` 自定映射（light_pistol 双向；pistol_heavy 仅瞄具；shotgun/smg/ar/rf/lmg 双向；camera/revolve 无），`AttachmentInstall` 先验白名单再扣物并新增 `INCOMPATIBLE_GUN`；`remove` 不查白名单使旧件可卸；`AttachmentNetwork`/命令/语言补结果；不改现有效果、不接 109 行、普通入口关闭；GameTest 1 条；437 单测 / 48 类、297 GameTest；真实来源/兼容表/客户端 NOT RUN |
| [D121](#d121--战斗手动拾取首片) | 2026-12-18 | S4/S3 首片：战斗背包手动拾取服务端 API/附近列表 + 登录物品自动拾取关闭条件 | 已实现（Draft PR，分支 `feat/20261218-manual-pickup`，基线 `fce3bc5`）；`CombatManualPickup`（4 格自定附近半径；`nearby`/`pick` 原子部分接收，满包不动物）；`manualPathOpen` = 战斗态 + ActionGate + 战斗背包 session；`ItemEntityMixin` 仅在手动路径打开时取消 `playerTouch`，普通态/关包/退战恢复；返回 `PICKED_UP/PARTIAL/INVENTORY_FULL/NOT_FOUND/NOT_OPEN/INVALID/NOT_ALLOWED`；GameTest 1 条；437 单测 / 48 类、298 GameTest；真实客户端/网络/UI NOT RUN |
| [D122](#d122--p5-拆解持久化两阶段首片) | 2026-12-18 | P5 持久化首片：玩家 attachment 两阶段拆解账本（prepare/commit/recover）与幂等回执；方块/菜单另开 | 已实现（Draft PR，分支 `feat/20261218-disassembly-ledger`，基线 `7e231c3`）；`DisassemblyLedger` persistent+copyOnDeath；`prepare` 只写 pending（先验 quote/余额容量）；`commit` 重验槽位/物品/余额容量后一次性扣物给 scrap 并记回执（上限 256）；重复请求 `REPLAYED` 不双扣；`JOIN` 调 `recover`；按玩家隔离；无方块/菜单/网络；GameTest 1 条；437 单测 / 48 类、299 GameTest；真实存档重启/菜单/UI NOT RUN |
| [D123](#d123--p5-拆解机方块菜单首片) | 2026-12-18 | P5 工作站首片：真实拆解机方块、服务端只读菜单、C2S 意图与客户端屏幕，接 D122 账本；5 scrap/item 仅夹具且管理员门控 | 已实现（Draft PR，分支 `feat/20261218-disassembly-station`，基线 `c385fa4`）；`DisassemblyMachineBlock` + 注册/占位模型/语言 + `/g2 kit` 来源；`DisassemblyMenu` 36 格只读 + 随机正 long token/request 幂等 request id；`DisassemblyNetwork` 4 字段 C2S + `RequestBudget.DISASSEMBLY`；`accept` 走 `dismantleOnce`、重复 request `REPLAYED`；溢出 `MAX-1` 拒绝 `MAX-5` 成功；`DisassemblyScreen` 客户端界面；普通入口/生产规则仍未开放；GameTest 2 条；437 单测 / 48 类、301 GameTest；真实客户端/方块交互/世界重启/多人 NOT RUN |
| [D124](#d124--战斗背包附近物列表与拾取界面) | 2026-12-18 | S4/S3 第二片：战斗背包菜单视为手动路径，客户端附近物列表 + C2S 单击拾取，复用 D121 服务端 API | 已实现（Draft PR，分支 `feat/20261218-backpack-pickup-ui`，基线 `874c226`）；`manualPathOpen` 认打开且仍有效的 `CombatBackpackMenu`；`CombatBackpackMenu.pickupRequest/acceptPickup` + `pickupResponse` DataSlot；`CombatBackpackNetwork.PickupPayload` 五字段 C2S + `RequestBudget.PICKUP`；`CombatBackpackScreen` 左侧 4 格半径附近列表（最多 5 项）、点击发送、状态文案；无新键位/普通态变化；GameTest 1 条；437 单测 / 48 类、302 GameTest；真实客户端/网络/多人/UI NOT RUN |
| [D125](#d125--p4-套装-4-件档与闪避通道) | 2026-12-18 | P4 套装下一片：现有四件锚点补套装 1 的 4 件档，接真实闪避通道；仍为自定映射 | 已实现（Draft PR，分支 `feat/20261218-set-four-piece`，基线 `cd3d3d9`）；`G2Items.LUCKY_CHARM` 携带 `EQUIPMENT_SET=FIELD`，`EquipmentSetBonuses` 新增 `TIER_4`（crit +6%/移速 +7.5%/闪避 +10%，最高档快照不叠加）与 `dodgeChance`；`DamagePipeline` 将套装闪避并入 `DODGE_CHANCE_PERCENT` 后按 caps clamp；`StatRecompute` 指纹沿用；GameTest 1 条；437 单测 / 48 类、303 GameTest；其余 74 套/正式套装归属/比例确认/真实客户端 NOT RUN |
| [D126](#d126--p4-保底计数持久化首片) | 2026-12-18 | P4 掉落后续：按玩家隔离的持久化连续未中计数附件，阈值/命中判定留给调用方；不接生产掉落 | 已实现（Draft PR，分支 `feat/20261218-loot-pity`，基线 `a862b27`）；`LootPity`（`misses`/`recordMiss`/`recordHit`/`reset`/`guaranteeDue`，表上限 64，count codec 拒绝 <1）+ `Profiles.LOOT_PITY` persistent+copyOnDeath；无默认阈值/全局状态/生产掉落接线；`SeededLootTable` 不改滚动；GameTest 1 条；437 单测 / 48 类、304 GameTest；真实存档重启/死亡/生产掉落/配置/语义 NOT RUN |
| [D127](#d127--战斗背包窄屏折叠附近列表与只关包验证) | 2026-12-19 | S4/S3 交互补片：窄屏（左边距 <116）时战斗背包内折叠附近列表 + 独立“只关包不退战”拾取恢复验证 | 已实现（Draft PR，分支 `feat/20261219-backpack-narrow-nearby`，基线 `7e5faab`）；`CombatBackpackScreen` 窄屏在标题栏加折叠按钮，展开后按可用高度显示 18px 行列表（侧栏/全宽覆盖，点击复用 `pickup(UUID)`），宽屏左栏不变；无新键位/服务端/普通态变化；GameTest 1 条；437 单测 / 48 类、305 GameTest；真实窄屏/缩放/点击/网络 NOT RUN |
| [D128](#d128--p5-拆解机方块门禁与多玩家隔离回归) | 2026-12-19 | P5 工作站补片：拆解机方块门禁改接共享 `G2Permissions.admin`，补真实放置方块的非管理员拒绝/管理员打开与双玩家菜单隔离 GameTest | 已实现（Draft PR，分支 `feat/20261219-disassembly-block-gate`，基线 `d27d925`）；`DisassemblyMachineBlock` 使用 `G2Permissions.admin(createCommandSourceStack())`；新增 `DisassemblyMachineGameTest` 2 条（实际 setBlock + BlockState.useWithoutItem：非管理员 FAIL/无菜单/方块保留，显式 GAMEMASTER op 后 SUCCESS_SERVER 并打开真实菜单；两名玩家各自菜单/账本只动自己并拒绝跨玩家重放）；437 单测 / 48 类、307 GameTest；真实专服/客户端/重启/生产定价 NOT RUN |
| [D129](#d129--p5-拆解机内置容器与正式回收量首片) | 2026-12-19 | P5 拆解机正式输入/产出首片：按物品组件回收量，内置 9 格容器按槽位顺序取第一件非零、跳过零；支持漏斗送入；不接 D123 菜单/666 物品定义 | 已实现（Draft PR，分支 `feat/20261219-disassembly-machine-container`，基线 `7d286e4`）；`RecycleAmount`（`g2xmc:recycle_amount` 持久化+同步，负值拒绝）+ `DisassemblyMachineBlockEntity`（`WorldlyContainer` 9 格自定首片；`processFirst` 0..8 顺序跳过空/0，余额溢出整笔拒绝，消费 1 件、按配置给 scrap；save/load；允许漏斗送入、`canTakeItemThroughFace=false` 禁止外部抽取；破坏方块由原版 `preRemoveSideEffects` 对 Container 掉落内容）；测试夹具值与正式解码表分离；GameTest 6 条；437 单测 / 48 类、313 GameTest；菜单接线/666/1516 物品定义映射/外部抽取/实机 NOT RUN |
| [D130](#d130--p5-拆解机菜单接内置容器与机器账本首片) | 2026-12-19 | P5 菜单接线：36 格机器容器绑定只读菜单，请求按槽位顺序用配置回收量产出，D122 账本支持机器来源 pending/commit/recover | 已实现（Draft PR，分支 `feat/20261219-disassembly-menu-container`，基线 `91cdaf5`）；容器 9→36（复用屏幕）；`DisassemblyLedger.Pending` 增加向后兼容 `source`/`machine_pos`；`Disassembly.prepareMachine/commitMachine/dismantleOnceMachine`（0..35 跳过空/0，首件正量，忽略选中槽位；余额溢出整笔拒绝；机器缺失/变更清 pending）；菜单/方块绑定 `machine` 并在 `accept` 走机器账本；新状态 `EMPTY/NO_RECYCLE` + en/zh；D123/D128/D129 现测改为机器夹具并新增机器槽位/恢复测试；437 单测 / 48 类、314 GameTest；真实客户端/世界重启/515 物品定义/生产定价 NOT RUN |
| [D131](#d131--p5-拆解机界面语义与机器账本边界回归) | 2026-12-19 | P5 补片：屏幕去掉选中槽语义、直接发送首个可拆处理请求；补 EMPTY/NO_RECYCLE、槽位 35、内容变更清 pending、余额满重试回归 | 已实现（已合入 #165 `5714307`）；`DisassemblyScreen` 移除 selected 选择/高亮，按钮与 Enter 固定发 `disassembleRequest(0)`，服务端按机器顺序处理；`DisassemblyMenuGameTest` 扩至 5 条（机器槽位 35、EMPTY/NO_RECYCLE 无账本项、变更清 pending、余额满保留 pending 重试成功）；437 单测 / 48 类、316 GameTest；真实客户端/重启/515 物品定义/定价 NOT RUN |
| [D132](#d132--p4-保底计数与固定种子掉落表串联首片) | 2026-12-19 | P4 保底首片：`PityLoot` 按调用方给定的表 ID/阈值/保底表和命中判定串联 `SeededLootTable` 与 `LootPity`，不设默认阈值或生产掉落 | 已实现（已合入 #167 `25e7915`）；未达阈值滚普通表并记录 miss，达到阈值后下一次滚保底表一次并清零；`hitTest` 只判普通表结果；补跨 codec 保留、阈值触发、保底仅出一次、命中清零和非法规则拒绝 GameTest；437 单测 / 48 类、317 GameTest；生产掉落/阈值/保底内容/配置/客户端 NOT RUN |
| [D133](#d133--p4-尸变体击杀掉落接入保底计数首片) | 2026-12-19 | P4 保底计数接线：玩家击杀 `NecromorphLoot.onDeath` 后按本次掉落 0/非 0 记录该玩家 `LootPity` miss 或清零，表 ID 固定 `necromorph_loot`；不设阈值/保底奖励/配置 | 已实现（已合入 #169 `4012897`，随后由 D134 撤销生产接线）；`PITY_TABLE` 常量；有无击杀者与 miss/hit 分支；固定种子 0/4192 GameTest 走真实 `onDeath`；437 单测 / 48 类、318 GameTest；阈值/保底内容/配置/真实掉落/重启/客户端 NOT RUN |
| [D134](#d134--p4-按原作裁决撤销自创击杀掉落保底计数接线) | 2026-12-19 | P4 保底纠偏：按 #118 Owner 裁决与原作 v1.0.52 调查，撤销 D133 在 `NecromorphLoot.onDeath` 的自创保底计数写入，保留 D126/D132 为未接线原型并标注非正式 | 已实现（已合入 #171 `61f409c`）；`NecromorphLoot` 移除 `PITY_TABLE`/`recordPityOutcome`/调用，掉落与科技点不变；`LootPity`/`PityLoot` javadoc 标注未接生产原型；`LootPityGameTest` 断言空附件不新建、预置计数不累加/不清除；原作调查报告回复 #118 评论 `7863635760`；437 单测 / 48 类、318 GameTest；S08 食物天赋/1.0.54/实机/客户端 NOT RUN |
| [D135](#d135--s4s3-战斗背包窄屏复用拾取结果提示) | 2026-12-19 | S4/S3 交互补片：窄屏/紧凑战斗背包复用同一 `pickup.*` 结果反馈，满包用警告色；不改服务端/协议/键位 | 已实现（已合入 #173 `bc96428`）；`CombatBackpackScreen` 共享结果文案/颜色，窄屏展开列表底部预留 11px 状态条（按预留高度重算可见行数，通常少 1 行）或折叠/空列表时写动作状态行，60 tick 内显示；满包 GameTest 1 条；437 单测 / 48 类、319 GameTest；真实客户端/窄屏渲染/网络/多人 NOT RUN |
| [D136](#d136--p5-正式回收原始数据表首片) | 2026-12-19 | P5 数据首片：从解码主表生成 515 行非零原始弹药原料回收字段的正式资源（304 装备 `bullet_rate` + 173 杂物/38 强化件 `price_bullet`，use 0），与测试夹具分离；不做取整/产出推导/物品注册 | 已实现（已合入 #175 `4da8ab8`）；`gen_recycle_table.py` + `recycle_table.json` + `FormalRecycleTable` 严格加载器；`FormalRecycleTableGameTest` 校验 304/0/173/38、515/1516 行、样本/重复键/非正数拒绝/无夹具；437 单测 / 48 类、320 GameTest；取整/Item.Properties/注册/组件/生产物品/客户端 NOT RUN |
| [D137](#d137--p5-正式回收表加载器与生成脚本校验补片) | 2026-12-19 | P5 补片：收紧 D136 加载器 section/字段/catalogue_id/counts/缺失字段校验，生成脚本严格校验源行数/数值，补 Python 回归与解析拒绝 GameTest；资源内容不变 | 已实现（已合入 #177 `a8d2f5b`）；`FormalRecycleTable` 白名单/强类型/无 `recyclable()`；`gen_recycle_table.py` 严格数值与 1516 行/catalogue 校验；`test_recycle_table.py` 3 条 + GameTest 2 条（解析拒绝 7 例）；437 单测 / 48 类、321 GameTest、Python 3 tests；未取整/未注册/未接生产/客户端 NOT RUN |
| [D138](#d138--p4-正式品质掉落权重表与固定种子抽取原型) | 2026-12-19 | P4 数据/原型首片：从解码 `table_loot_LV_random` 生成 6 档原始品质权重资源，严格加载与固定种子抽取原型；不接掉落/保底/物品生成，不推断 small/normal/big 映射 | 已实现（已合入 #179 `c7c5ae1`）；`gen_quality_weights.py` + `quality_weights.json`（bad..forget 6 行原始权重）+ `FormalQualityWeights`（严格解析拒绝 + `roll(seed)`）；`FormalQualityWeightsGameTest` 1 条 + Python 2 条；437 单测 / 48 类、322 GameTest；掉率/品质门控/物品生成/保底/客户端 NOT RUN |
| [D139](#d139--p5-拆解机漏斗送入菜单链与机器移除恢复回归) | 2026-12-19 | P5 补片：真实漏斗送入后经生产菜单+机器账本完成拆解与重放；机器被破坏时 pending 清理且不吞掉落物 | 已实现（已合入 #181 `0b68ef5`）；测试专用，无生产代码改动；`DisassemblyMenuGameTest` 扩至 7 条；437 单测 / 48 类、324 GameTest；真实客户端/重启/515 物品/定价 NOT RUN |
| [D140](#d140--p4-品质颜色显示与四件测试补给品质) | 2026-12-19 | P4 品质补片：`EquipmentQuality` 接入解码颜色并在客户端品质提示着色；固定 `/g2 kit` 给四件锚点写 GOOD 品质（外套保留 VIT+2） | 已实现（已合入 #183 `2df01b7`）；颜色断言 + `G2KitGameTest` 1 条；437 单测 / 48 类、325 GameTest；真实客户端渲染/普通玩家/全 666 品质/属性价格掉落 NOT RUN |
| [D141](#d141--p4-固定种子掉落表写入品质组件原型) | 2026-12-19 | P4 原型：`QualityLootRoll` 结合固定种子掉落表与正式品质权重，为每次掉落栈写入 `EquipmentQuality` 组件；不接生产掉落/保底/物品生成 | 已实现（已合入 #185 `02250f9`）；`QualityLootRollGameTest` 1 条；437 单测 / 48 类、326 GameTest；生产掉落/保底/cohort/等级门控/物品生成/客户端 NOT RUN |
| [D142](#d142--p4-品质相关审核-p3-收尾) | 2026-12-19 | P4 补片：品质权重加载器精确整数/类型校验与测试补强；`QualityLootRoll` 重复结果组件与空栈拒绝测试；`G2KitGameTest` 三件无 affix 显式断言 | 已实现（已合入 #187 `5287d14`）；无玩法/资源变化；437 单测 / 48 类、326 GameTest；生产/客户端 NOT RUN |
| [D143](#d143--p5-测试补给加入拆解机回收夹具) | 2026-12-19 | P5 补片：固定管理员 `/g2 kit` 增加 `RecycleAmount(5)` 的 3 件弹药回收品测试栈与 2 件未标记零回收量对照栈，方便实机验证拆解机；不接正式产出/定价 | 已实现（已合入 #189 `0704227`）；`G2KitGameTest` 扩断言；437 单测 / 48 类、326 GameTest；真实命令链路/客户端/正式物品/定价 NOT RUN |
| [D144](#d144--p5-正式回收映射源值回归与原始品质枚举保留) | 2026-12-19 | P5 数据回归：装备正式回收行保留原始 `quality_enum`；补源值对齐测试核对 666 装备中点（含 144/2/395 与杂物 771），不定义正式产出/取整 | 已实现（已合入 #191 `c1f0bb1`）；`recycle_table.json` 增 `quality_enum`；`FormalRecycleTable` 严格要求；`test_recycle_table.py` 源值对齐；437 单测 / 48 类、326 GameTest；正式产出/注册/客户端 NOT RUN |
| [D145](#d145--p4-s08-食物保底计数状态机与持久化原型) | 2026-12-19 | P4 原作保底首片：按 v1.0.52 静态证据实现 S08 基础求生训练计数状态（30/20/10 阈值、就绪写 1、下一次击杀从 2 起算）与玩家持久化；不接击杀/食物掉落/物品/客户端 | 已实现（已合入 #193 `7f3274a`）；`S08FoodTalent` + `Profiles.S08_FOOD_TALENT`；`S08FoodTalentGameTest` 1 条；437 单测 / 48 类、327 GameTest；击杀/掉落/食物物品/存档实机 NOT RUN |
| [D146](#d146--p4-s08-原始食物候选清单正式资源与严格加载) | 2026-12-19 | P4 数据片：把原作 S08 的 11 个食物 global id 落成正式只读资源并从解码 `use` 表校验；附严格加载器与畸形拒绝；不定义营养/效果/物品/随机算法/掉落接线 | 已实现（已合入 #195 `ed718cc`）；`gen_s08_food_table.py` + `s08_food_table.json`；`FormalS08FoodTable` + `FormalS08FoodTableGameTest`；437 单测 / 48 类、328 GameTest；食物物品/掉落/客户端 NOT RUN |
| [D147](#d147--p4-s08-掉落资格与固定种子选择原型) | 2026-12-19 | P4 原型：按原作 `check_S_8_EX_food_drop` 的 `S8_on && S8_is_enable` 与包含式 `RandomIntegerInRange(0,lastIndex)`，用正式 11 食物表与固定种子选出候选 global id；不清就绪、不改状态、不生成物品/不接生产 | 已实现（已合入 #197 `e47fe98`）；`S08FoodDrop` + `S08FoodDropGameTest` 1 条；437 单测 / 48 类、329 GameTest；真实掉落/因果 RNG/物品/客户端 NOT RUN |
| [D148](#d148--p4-窄屏背包进食进度条避让与布局几何回归) | 2026-12-19 | P4 补片：按 #120 的 381×180/336×168 目标修正紧凑侧栏展开列表遮住进食进度条的问题；布局几何移到 common 并加 GameTest；不改协议/服务端/键位 | 已实现（已合入 #199 `0eb136a`）；`BackpackLayout` 公共化 + 防遮挡 guard；`BackpackCompactLayoutGameTest` 1 条；437 单测 / 48 类、330 GameTest；真实客户端渲染 NOT RUN |
| [D149](#d149--p4-s08-天赋等级服务与资格组合) | 2026-12-19 | P4 服务片：把现有 `survival_008` 天赋等级接入 S08 计数/阈值/就绪/掉落选择组合；等级>0 视为天赋开启；仍不接真实击杀/掉落或物品注册 | 已实现（已合入 #201 `8f0937f`）；`S08FoodService` + `S08FoodServiceGameTest` 1 条；437 单测 / 48 类、331 GameTest；击杀/掉落/物品/S8_on独立开关/客户端 NOT RUN |
| [D150](#d150--p5-正式装备价格基数与回收候选中点) | 2026-12-19 | P5 数据/校验片：把解码 `table_price_info` 六档原始基数落成正式只读资源，并计算只读回收候选中点（原始枚举→弹药基数×raw×1.05；非装备直接 raw）；不定义正式整数产出/舍入/机器接线 | 已实现（已合入 #203 `819579a`）；`gen_price_bases.py` + `price_bases.json`；`FormalPriceBases` + `RecycleMidpoint` + GameTest；437 单测 / 48 类、332 GameTest、Python 35 tests；正式整数产出/舍入/机器/物品 NOT RUN |
| [D151](#d151--p4-s08-食物候选表补齐原始稀有度与价格字段) | 2026-12-19 | P4 数据片：S08 正式食物表补齐解码 `rarity_enum`/`price_money`/`price_bullet` 并严格校验；不定义营养/效果/概率/物品注册/掉落 | 已实现（已合入 #205 `cb99669`）；生成器/资源/加载器/GameTest 更新；437 单测 / 48 类、332 GameTest、Python 35 tests；营养/效果/物品/掉落/客户端 NOT RUN |
| [D152](#d152--p4-s08-元数据审核-p3-收尾) | 2026-12-19 | P4 补片：S08 元数据生成器拒绝 bool 当数值；Python 源值回归独立解码换算；更新严格解析 javadoc；移除恒真 667 自检；无资源/玩法变化 | 已实现（已合入 #207 `f0eb770`）；`gen_s08_food_table.py` 拒 bool + test + javadoc；437 单测 / 48 类、332 GameTest、Python 35 tests；营养/效果/物品/掉落/客户端 NOT RUN |
| [D153](#d153--p4-s08-死亡顺序预览与阈值击不掉落回归) | 2026-12-19 | P4 原型：按原作 `LT_loot_update`（S08 掉落检查）先于 `API_kill_enemy_P2P`（计杀）实现纯预览组合；阈值击只武装下一杀不掉落，下一杀返回候选后清就绪回2 | 已实现（已合入 #209 `324cb51`）；`previewEnemyDeath` + `S08FoodDeathOrderGameTest` 1 条；437 单测 / 48 类、333 GameTest；真实掉落/物品/客户端 NOT RUN |
| [D154](#d154--p4-布局-pitch23-与数值契约测试硬化) | 2026-12-19 | P4 补片：补 D148 pitch=23 紧凑侧栏 345/352/353 宽度边界测试；新增 D152 生成器 `numeric()` 数值/字符串接受与 bool/非有限拒绝契约测试；无生产行为变化 | 已实现（已合入 #211 `64a064d`）；`BackpackCompactLayoutGameTest` 第2条 + Python 第3条；437 单测 / 48 类、334 GameTest、Python 36 tests；营养/效果/物品/真实渲染 NOT RUN |
| [D155](#d155--p4-s08-六角色槽位形状原型与静态存档歧义记录) | 2026-12-19 | P4 原型：按 #118 新对照要求建模静态 `GG_save_D.S8_kill_count_*` 六角色槽位原型；显式测试 cache=1 首次杀/武装哨兵编码相同读回皆 ready；不接 Profiles/生产/掉落，保留未验证 | 已实现（已合入 #213 `834e473`）；`S08CharacterCounts` + GameTest 1 条；437 单测 / 48 类、335 GameTest；真实原作存档/重登/切角色/掉落 NOT RUN |
| [D156](#d156--p4-s08-原作存档夹具扫描证据与普通计数读回回归) | 2026-12-19 | P4 证据片：扫描本地 2039 份 GG_save_D 夹具，707 份含 S8 且只有 `S8_kill_count_AYA` 值4/5/7/8、无1/其他角色字段；补普通计数4/5/7/8 codec 读回仍未就绪回归；重登/切角色仍 UNVERIFIED | 已实现（已合入 #215 `17a4f58`）；`S08CharacterCountsGameTest` 第2条；437 单测 / 48 类、336 GameTest；真实重登/切角色/生产掉落 NOT RUN |
| [D157](#d157--p4-s08-原作存档扫描工具与字段解析回归) | 2026-12-19 | P4 工具片：新增只读 GVAS S08 存档扫描器与合成帧单测，复现统计（总计5148 .sav、2039 GG_save_D、707 GG含S8、唯一AYA值696/6/5/1，含1份其他路径证据）；不提交存档/不接生产，运行结论仍UNVERIFIED | 已实现（已合入 #217 `d164d74`）；`scan_s8_saves.py` + Python 2 tests；437 单测 / 48 类、336 GameTest、Python 38 tests；真实重登/切角色/掉落 NOT RUN |
| [D158](#d158--p4-s08-六槽原型对齐原作-gg_save_d-默认值1) | 2026-12-19 | P4 证据纠正：从原作 pak 抽取 `GG_save_D` CDO 确认六个 `S8_kill_count_*` 默认值均1；未接线 `S08CharacterCounts` 默认由0改为原作默认1/就绪，更新隔离/部分解码/观察值回归；运行结论仍UNVERIFIED | 已实现（已合入 #219 `5d96d2e`）；`S08FoodTalent.restored` + `S08CharacterCounts` 默认1；437 单测 / 48 类、336 GameTest；真实重登/切角色/生产掉落 NOT RUN |
| [D159](#d159--p4-s08-玩家附件默认状态对齐原作默认1) | 2026-12-19 | P4 证据纠正：`Profiles.S08_FOOD_TALENT` 注册/获取初始器使用 `S08FoodTalent.originalDefault()`（cache1/就绪），对齐原作 CDO 默认1；核心构造函数保留零态测试夹具；不接生产掉落，运行结论仍UNVERIFIED | 已实现（已合入 #221 `8b6d54b`）；`originalDefault` + `Profiles` 初始器 + GameTest 1 条；437 单测 / 48 类、337 GameTest；真实重登/切角色/生产掉落 NOT RUN |
| [D160](#d160--p4-s08-默认1就绪的服务后果回归与-p3-小补齐) | 2026-12-19 | P4 测试/证据片：未显式设置的 fresh 附件经 `S08FoodService` 在 level3 激活时首次死亡即返回正式候选，随后按阈值清回2→7杀到9→第8杀arm→下一杀掉落；补 `restored(-1)` 拒绝/`restored(0)` 零态断言与附件 javadoc；不接生产掉落，运行仍UNVERIFIED | 已实现（已合入 #223 `51ed9d7`）；`S08FoodServiceGameTest` 第2条 + 断言；437 单测 / 48 类、338 GameTest；真实重登/切角色/生产掉落 NOT RUN |
| [D161](#d161--p4-s08-食物元数据补齐type_textflavouricon-与-x-占位符证据) | 2026-12-19 | P4 元数据片：`s08_food_table.json` 11 行补原作 `type_text`/`flavour`/`icon`；保留 `type_text` 原文字面 `{X}` 占位符，不解释其数值来源/营养/效果/icon 映射；生成器/严格加载器/源值测试同步 | 已实现（已合入 #225 `235943e`）；`FormalS08FoodTable.Entry` 9字段 + 生成器校验 + `FormalS08FoodTableGameTest`/Python 扩充；437 单测 / 48 类、338 GameTest、Python 38 tests；`{X}`来源/营养/效果/物品注册 NOT RUN |
| [D162](#d162--p4-s08-食物生命值恢复公式只读原型use_food_self-静态证据) | 2026-12-19 | P4 效果公式片：解码 `Player_BP_Child` Ubergraph 的 `use_food_self` 块（入口718758/块27019–27033），确认食物恢复生命值而非饱食度，公式 `HP_max * clamp((1+skill+equip+suit)*(0.05+(S3_on?0.02:0)),0,10000)`；新增未接线只读 `S08FoodHeal` 原型与 GameTest | 已实现（已合入 #227 `a44a489`）；`S08FoodHeal` + `S08FoodHealGameTest`（fabric.mod.json 注册，+1条）；437 单测 / 48 类、339 GameTest；真实 HP_max/变量单位/`{X}`替换/运行时/物品掉落 NOT RUN |
| [D163](#d163--p4-s08-食物恢复应用reset_hp_step-门禁与夹取只读预览) | 2026-12-19 | P4 效果应用片：解码 `reset_HP_step`（入口533120/块20434–20454）食物调用 `(amount,false,false)` 的本地受控/倒地门禁、check_gain=false ×1.0、`clamp(HP_current+amount,0,HP_max)` 与 `set_HP_current`/`OFL_HP_check`；扩展只读 `S08FoodHeal.applyFoodHeal` 与 GameTest | 已实现（已合入 #229 `061d864`）；`ResetResult` + `applyFoodHeal` + GameTest 第2条；437 单测 / 48 类、340 GameTest；真实网络同步/OFL/冷却/物品/运行时 NOT RUN |
| [D164](#d164--p4-s08-食物-x-占位符-ui-百分比替换只读预览) | 2026-12-19 | P4 展示证据片：解码 `UI_item_hovered.update_block_4` 与主/使用枚举定义，确认全部11个S08食物走主枚举ordinal1/使用ordinal1分支，`{X}`替换为 `Round(100×食物恢复比例)+"%"`；扩展只读 `S08FoodHeal.displayPercent`/`formatTypeText` + GameTest 第3条，并更新正式表 note | 已实现（已合入 #231 `1f1e50d`）；437 单测 / 48 类、341 GameTest、Python 38 tests；真实控件渲染/其他分支/物品/运行时 NOT RUN |
| [D165](#d165--p4-s08-食物-ui-百分比无-fclamp-保真修正) | 2026-12-19 | P4 审核 P3 修正：`UI_item_hovered.update_block_4` 百分比分支无 FClamp；拆出 `rawFraction`，`displayPercent` 不再经 `amount()` 夹取，`amount` 仍保留 HP 恢复的 `[0,10000]` FClamp；补负加成/大加成分歧回归 | 已实现（已合入 #233 `80f9991`）；`S08FoodHeal` + GameTest 断言；437 单测 / 48 类、341 GameTest、Python 38 tests；运行/控件/物品 NOT RUN |
| [D166](#d166--p4-s08-食物-ui-百分比-finite-与-null-测试硬化) | 2026-12-19 | P4 测试硬化：`displayPercent` 补 NaN/±Infinity 三个输入拒绝断言，`formatTypeText` 补 null 类型拒绝断言；无生产行为变化 | 已实现（已合入 #235 `2430e1c`）；GameTest 断言扩充；437 单测 / 48 类、341 GameTest；运行 NOT RUN |
| [D167](#d167--p4-食物背包候选选择item_use_and_destroy_food-静态原型) | 2026-12-19 | P4 选择证据片：解码 `item_use_and_destroy_food`（Export 2714），按背包顺序选首个 main=1/use=1 且不在特殊排除表 `[40,168,197,216,225,256,266,625]` 的条目；11个S08食物均不在排除表；新增只读 `FoodBackpackSelection` 与 GameTest，不接背包/物品 | 已实现（已合入 #237 `3a0b4f9`）；`FoodBackpackSelection` + GameTest（fabric.mod.json，+1条）；437 单测 / 48 类、342 GameTest；真实背包/物品/UI/消耗/掉落 NOT RUN |
| [D168](#d168--p4-食物使用静态顺序组合预览foodusepreview) | 2026-12-19 | P4 组合预览：按 D167选择→D162恢复量→D163 `reset_HP_step`门禁/夹取→D164百分比显示 的顺序新增未接线只读 `FoodUsePreview` 与 GameTest；无新原证据、不接背包/物品/UI/玩家HP | 已实现（已合入 #239 `4a15093`）；`FoodUsePreview` + GameTest（fabric.mod.json，+1条）；437 单测 / 48 类、343 GameTest；真实顺序/消耗/UI/物品/掉落 NOT RUN |
| [D169](#d169--p4-食物使用预览非本地受控门禁提前p3-修正) | 2026-12-19 | P4 审核 P3 修正：原 `item_use_and_destroy_food` 语句4–5先校验 `IsLocallyControlled`，非本地不选择/不消费；`FoodUsePreview` 提前本地门禁，前置输入校验并强化 `Preview` 构造约束；补断言 | 已实现（已合入 #241 `40bb725`）；`FoodUsePreview` + GameTest 断言；437 单测 / 48 类、343 GameTest；真实调用/消耗/物品/运行时 NOT RUN |
| [D170](#d170--p4-食物背包移除loco_remove_eq_from_backpack-静态原型) | 2026-12-19 | P4 移除证据片：解码 `LOCO_remove_EQ_from_backpack`（Export 2535），本地受控下按背包顺序匹配 `item_index_2` 后 `Array_Remove` 删除首个整行并调用保存/索引调整/清空重排/绷带计数更新；扩展只读 `removeFirstByItemIndex`/`RemovalResult` + GameTest，不接背包/存档/UI | 已实现（已合入 #243 `8521165`）；437 单测 / 48 类、344 GameTest；真实数组移除/保存/索引/UI/掉材/运行 NOT RUN |
| [D171](#d171--p4-排除特殊-item_index-与原装备目录证据关联回归) | 2026-12-19 | P4 证据回归：8 个特殊排除 item_index_state 在原解码 equipment 行均为 rarity NewEnumerator7，且在正式 catalogue.json 中均为对应 source_row/quality6 装备；11个S08食物id与装备目录无碰撞；仅新增 GameTest 断言 | 已实现（已合入 #245 `a3c9896`）；GameTest +1；437 单测 / 48 类、345 GameTest；运行 NOT RUN |
| [D172](#d172--p4-食物背包状态字段与移除键分离按-owner-要求补区分用例) | 2026-12-19 | P4 按 #118 Owner 要求补区分：追到 `item_index_2=EQ_index`（写入方 buy/loot builder）、`item_index_state_144=STR_EQ.item_index_state_144`；将 `Candidate` 拆为 state/index 两字段，移除按 `itemIndex`；新增 state均668、key101/202 移除第二行保第一行测试；D171 增 eq_0015 同品质负对照 | 已实现（已合入 #247 `e01047d`）；437 单测 / 48 类、346 GameTest；真实槽位/堆叠/界面/消耗/掉落 NOT RUN |
| [D173](#d173--原作证据与可配置适配规则) | 2026-12-20 | 记录原作依据和 Minecraft 适配差异 | 有效 |
| [D174](#d174--手册快捷键与交互边界) | 2026-12-20 | U 打开双语只读手册（11 章，可改键）。调试噪音只显示当前维度，拆解面板隐藏时禁止发送。 | 有效 |
| [D175](#d175--物品注册与回收整数适配) | 2026-12-20 | 注册 1516 件目录物品，515 件非零回收物品按配置写入废料数。 | 有效 |
| [D176](#d176--食物结算与六角色存档) | 2026-12-20 | 11 种 S08 食物已接入击杀掉落、手持与战斗背包进食、恢复和提示。 | 技能布局由 D188 取代，其余有效 |
| [D177](#d177--十二格装备与野外结构) | 2026-12-20 | 确认原作十二格映射、75 套与 230 件归属，补齐营地、感染巢穴和无 Boss 竞技场。 | 有效 |
| [D178](#d178--专用装备菜单与正式品质掉落) | 2026-12-21 | 管理员可用 /g2 gear open 操作 12 格，接入逐件词条、套装、击杀与野外箱掉落。 | 有效 |
| [D179](#d179--营地设施结算与存档恢复) | 2026-12-21 | 管理员可登记营地、在终端试购设施，登录时核对世界账本和玩家付款记录。 | 有效 |
| [D180](#d180--营地标准价按世界保存) | 2026-12-21 | 营地首次建账时读取 camp.standardFee，旧档和默认值均为 40 信用点，后续配置变化不改价。 | 有效 |
| [D181](#d181--发生器与单件护甲结算) | 2026-12-21 | 第 7 格发生器提供装备护盾，第 8 格单件护甲按磨损比例保存，修理只扣实际费用。 | 有效 |
| [D182](#d182--多弹种与八槽武器配件) | 2026-12-21 | 弹药台新增 9 枪 × 8 弹种和四级升级，配件导入 107 行，100 行可用。 | 有效 |
| [D183](#d183--六种工作站与每日委托) | 2026-12-21 | 六种工作站使用管理员试验入口，菜单按会话与报价核对交易，装备、仓库和委托在服务端结算。 | 有效 |
| [D184](#d184--角色技能与存档保护) | 2026-12-21 | 按活动角色分配技能键，接入战斗容器限制、天赋和穿戴效果，隔离无法读取的档案。 | 技能布局由 D188 取代，其余有效 |
| [D185](#d185--科研资料与委托结算) | 2026-12-22 | 接入 53 项科研点数值、累计消费返奖和装备收益，重掷保留已领奖的委托。 | 有效 |
| [D186](#d186--背包扩容与第十二格护符) | 2026-12-22 | 扩容装备按实际穿戴提供储物空间，缩容后保留物品。测试护符与正式护符都只在第十二格生效。 | 有效 |
| [D187](#d187--动作天赋的结算条件) | 2026-12-22 | 区分常驻、动作和穿戴条件，按当前角色结算。 | 有效 |
| [D188](#d188--战斗输入与角色能力) | 2026-12-22 | 战斗模式接管输入，六人各一主动和三档必杀，应急治疗独立一格。原图限本地开发占位。 | 已裁定，分批实施 |
| [D189](#d189--应急治疗用品的结算与存档) | 2026-12-22 | 独立应急格与手持共享消费、冷却、补货和再生存档规则。 | 有效 |
| [D190](#d190--战斗快捷键与背包会话) | 2026-12-22 | 按键治疗与进食独立于战斗背包，开关菜单保留进度。 | 已实施，待双人实机 |
| [D191](#d191--单机生存入口与私人枪库) | 2026-12-23 | 普通玩家开放玩法，调试保留权限，枪库跨营地，弹药跟人。 | 已实施 |
| [D192](#d192--骑乘限制与战斗方位指示器) | 2026-12-23 | 战斗禁止骑乘，骑乘禁止切换战斗状态，定位并入顶部方位指示器。 | 已实施 |
| [D193](#d193--按发生器配置破盾保护与回充延迟) | 2026-12-23 | 战斗与第 7 格共同启用护盾，独立设置破盾保护和回充延迟。 | 已实施 |
| [D194](#d194--战术动作以服务端伤害结算为准) | 2026-12-23 | 翻滚与滑铲先判保护帧，低姿态不会续免伤。 | 已实施 |
| [D195](#d195--枪械实例与弹药分开持久化) | 2026-12-23 | 枪库用独立实例保存安装件，按型号共享玩家备弹。 | 已实施 |
| [D196](#d196--队员站切角与调试开关) | 2026-12-24 | 正常切角移到队员站，K 页调试入口按连接开启。 | 已实施 |
| [D197](#d197--单机试玩反馈) | 2026-12-26 | 营地解锁、动作时序、射程、肩视角和野外搜索。 | 开发候选 |
| [D198](#d198--必杀等级与技能镜头) | 2026-12-26 | 必杀等级、施放视角、风之开道与天子开场。 | 开发候选 |
| [D199](#d199--战斗输入与实测命令) | 2026-12-26 | 保留翻越短按，按权限展示命令。 | 开发候选 |
| [D200](#d200--角色成长与重算) | 2026-12-26 | 角色独立加点、降级洗点、满级扬升。 | 开发候选 |
| [D201](#d201--翻滚近战与装填) | 2026-12-26 | 边缘翻滚、角色近战、空仓和战术换弹。 | 开发候选 |
| [D202](#d202--技能演出hud-与演示证据) | 2026-12-26 | 按录像校准时序、技能镜头与双弧显示。 | 开发候选 |
| [D203](#d203--忍痛与技能树) | 2026-12-26 | 剩余伤害立即扣血，必杀看各层投入。 | 开发候选 |
| [D204](#d204--实测输入与营地交互) | 2026-12-26 | 接近时缓存翻越，工作站按服务端实物报价。 | 开发候选 |
| [D205](#d205--攻击时序与符卡音效) | 2026-12-26 | 命中与声音跟随动作阶段，逐发装霰弹。 | 开发候选 |
| [D206](#d206--目录物品图标与染色) | 2026-12-26 | 图标按全局编号接入，区分大小卷轴与原版染色。 | 开发候选 |
| [D207](#d207--战斗饥饿与精力上限) | 2026-12-26 | 按未结算的消耗细分饥饿，分摊精力上限的突降。 | 开发候选 |
| [D208](#d208--全目录背包图标) | 2026-12-27 | 补齐 1,388 件图标，验证全目录模型与客户端图集。 | 开发候选 |
| [D209](#d209--战斗操作与光照) | 2026-12-27 | 修正翻越、方向输入和技能节奏，改用原版方块光照。 | 开发候选 |
| [D210](#d210--共享成长与角色物品) | 2026-12-27 | 共享等级和经验，分别保管背包、装备与配枪。 | 开发候选 |
| [D211](#d211--枪弹射程与命中反馈) | 2026-12-27 | 实弹远距保留衰减伤害，碰撞处按材质扬起碎屑。 | 开发候选 |
| [D212](#d212--初始营地与角色培养) | 2026-12-27 | 免费首营、一次性引导、分角色配装、技能树和枪斗术。 | 开发候选 |
| [D213](#d213--日常委托与得过且过) | 2026-12-27 | 引导后开放候选委托，保留未完成进度，按日自动结算并补齐天赋差额。 | 开发候选 |
| [D214](#d214--用正式杂物补给弹药) | 2026-12-27 | 173 种可拆杂物进入尸变体掉落池，旧回收品只用于调试。 | 开发候选 |
| [D215](#d215--神印营地与六类尸变体) | 2026-12-27 | 三维度单核心神印、六种身体、精英抗击退与听觉提示，暂时隐藏模组穿戴层。 | 开发候选 |
| [D216](#d216--倒地召回与营地重生点) | 2026-12-27 | 附近队友重置救援窗口，超时以 1 点生命召回，通讯台可设个人重生点。 | 开发候选 |
| [D217](#d217--区域噪声与尸潮) | 2026-12-28 | 同区域累计噪声，危险地带与夜间更敏感，尸潮只追查声源。 | 由 D218 更新 |
| [D218](#d218--区块尸潮与主世界雷暴) | 2026-12-28 | 清剿、整群迁移、声响耐受、昼夜巡逻和雷暴预警。 | 开发候选 |
| [D219](#d219--犬走椛持盾回旋收招) | 2026-12-28 | 举盾反击转满一圈后收剑盾，保留伤害次数与防御结束时机。 | 开发候选 |
| [D220](#d220--首次公开测试与许可升级) | 2026-12-28 | 单机新世界 Beta 1 发行范围、MITNC-1.1 和旧资源排除。 | Beta 1 |
| [D221](#d221--弱点与背击) | 2026-12-28 | 原作第 75 项修正怪物背击角，准星按服务端实伤反馈。 | Beta 2 开发 |
| [D222](#d222--野外补给和食品) | 2026-12-28 | 补全恢复食品，首搜增加变卖品和资料，不售无效服务。 | Beta 2 开发 |
| [D223](#d223--一名后备角色随行) | 2026-12-28 | 队员站出战、救援、借枪、有限弹药和八项协同。 | Beta 2 开发 |
| [D224](#d224--单人队员的作战与救援) | 2026-12-28 | 队员免费同步弹种，自动出招，发现后分担仇恨并在主人倒地时救援。 | Beta 3 开发 |
| [D225](#d225--六类可完成的日常与现场验证) | 2026-12-28 | 十二条日常、十八档报价，按实际收入、有效击杀和自然地点结算。 | Beta 3 开发 |
| [D226](#d226--肩视角准星和实际弹道) | 2026-12-29 | 以肩后准星选择方向，弹道从角色视点复查掩体。 | Beta 3 开发 |
| [D227](#d227--玩家误击与队员自动攻击) | 2026-12-30 | 玩家误击按正常增伤结算，真人伤害遵守 PvP 和队伍设置，AI 自动攻击免友伤。 | Beta 3 开发 |
| [D228](#d228--下一批的手持武器转向) | 2026-12-30 | 规划玩家枪口转速、出射点与浮动准星。本批保持 D226。 | 下一批方案 |
| [D229](#d229--手持枪口和人机工效) | 2026-12-31 | 玩家枪械和普通相机从受工效限制的枪口发射。配件参与工效，准星跟随实际落点。 | Beta 4 开发 |
| [D230](#d230--背包入口与野外扫描) | 2027-01-01 | 生存背包整合合成与快速换装，V 扫描替代信号指南针物品。 | Beta 5 开发 |
| [D231](#d231--勾选交易与实际报价) | 2027-01-01 | 批量出售与回收按清单结算，有限备弹基础上限翻倍。 | Beta 5 开发 |
| [D232](#d232--肩视角与动作衔接) | 2027-01-02 | 肩位探测独立于回退位置，按住近战可衔接同类武器动作。 | Beta 5 开发 |
| [D233](#d233--背包和工作站整合) | 2027-01-02 | 同屏穿戴、扩容和取回，合并弹药工坊，通讯台列出十项许可。 | Beta 5 开发 |
| [D234](#d234--尸变体表面重叠) | 2027-01-02 | 对六类模型的烘焙表面检查共面重叠。 | Beta 5 开发 |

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

> 部分更新。神印与尸变体的当前实现见 D215。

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

> 部分更新。神印与尸变体的当前实现见 D215。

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

> 部分更新。神印与尸变体的当前实现见 D215。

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

> 部分更新。神印与尸变体的当前实现见 D215。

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

> 部分更新。模组穿戴外显见 D215。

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
- **后续**：D203 替代延迟扣血规则。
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
- **后续**：D203 替代忍痛伤害结算，保留硬直。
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

> 部分更新。掉落物种类和回收定价见 D214。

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

## D76 — 战斗状态不再冻结饥饿：实时精力上限、入战初始化与回血限速（#38 S1+S2）

- **日期**：2026-12-12

> 编号说明：D74 被未合并的 PR #34 占用，D75 被未合并的 PR #37（MCTest 工具链）占用；
> 本条目用 D76，使三张 PR 可以任意顺序落地。

- **取消食物拦截**：`CombatSession` 不再每 tick 写回食物/饱和度快照，也不再回滚生命。
  原版消耗度结算照常运行；`acceptHealth` 变为空操作（复活路径保留调用）。
- **精力上限只在战斗内随饥饿**：`staminaMultiplier = inSession ? 0.10 + 0.90 * food/20 : 1.0`。
  登录/重生与非战斗读取不缩放；上限下降裁剪当前精力，上升只扩容量、不免费填充。
- **入战初始化**：精力 = 有效上限 × `clamp(饱和度 ÷ 当前饱食度, 0, 1)`（饱食度 0 → 0）；
  护盾 0；只跳过入战触发的初始回复延迟。600 tick 内手动重入保留剩余精力与**已获得的回复延迟**
  （`Carried` 同时保存两个 `ReadyAt`）；登录/重生仍为满。
- **回血限速（`FoodDataMixin`，server）**：战斗中跳过饱和度快速分支，食物分支 1 HP /
  `max(10, ceil(2000/maxHealth))` tick（20 HP → 100），仍付原版 6 点消耗值；手动退出后 200 tick
  内只禁用饱和度快回，食物分支保持 80 tick；窗口外不 cancel。
  - **饥饿与回血分开计时**：G2 接管 tick 时把原版 `tickTimer` 停在 0；饥饿伤害用 `G2_STARVE`
    （**只在首次从原版接管时**从 `tickTimer` seed；G2→G2 切换保留已累计值；80 tick 清零，非饥饿
    分支清零；**吃回 18+ 的回血分支也清 `G2_STARVE`**，否则 79 的饥饿相位会穿过一个回血 tick，
    下一次空条从 80 开始立即掉血），回血用 `G2_REGEN`（每次状态切换重置，且 `food<=0` 的饥饿
    分支也清零，饥饿期间不得续用已中断的回血进度）。交接回原版时只把饥饿相位还给 `tickTimer`
    （仅 `food<=0`），食物/快回
    一律从 0 开始；共享一个计数会让 99 个 100-tick 战斗进度在 80-tick 窗口的第一 tick 兑现
    （PR #39 BLOCK），窗口结束只恢复快回资格。早期版本 cancel 整 tick 并用私有计数同时接管饥饿
    伤害、冻结了原版计时器——已拆开。三个静态表由 `ServerState.reset` 清理。
- **验证**：`build` 通过（**240** 单测）；`runGameTest` **145 全过**（含 `minecraft:always_pass`，此前 142；D77/D78 后单测 248、GameTest 150）。新增：
  战斗内第 100 tick 回血且饱和度无效；窗口内第 80 tick 回血且饱和度快回禁用；入战按饱和度初始化
  （10/5 → 50%、零饱食度 → 0、护盾 0）；非战斗上限与饥饿无关；短时重入保留延迟；99 个战斗 tick
  后退出，窗口第一 tick 不回血；手动退出后断线重连保留运行中的退出窗口。
- **窗口内饥饿进度不兑现（PR #39 最后一个 BLOCK）**：窗口内 `food=0` 推进 70 个饥饿 tick → 进食到
  20/10 → 窗口结束（199 在窗内、200 在窗外）→ 下一 tick 不得回血。反向验证：把交接改成无条件带回
  饥饿进度 → `health was 20.0 (was 19.0)` 精确失败。该回归此前在夹具上失败，根因不是 `setCombat`：
  撤下的夹具用 `Reason.DISCONNECT` 退战，而只有手动退出才开窗口；并且 mock 玩家前 60 tick
  `hasClientLoaded=false` 免伤、食物数据也不会被服务器自动 tick。
- **补充用例**：入战保留已赚的 80 tick 饥饿相位（seed 原版计时器；反向验证：seed 0 →
  `health was 19.0`）；退战把相位还回一次、不重复伤害；每次回血付 6 消耗值（反向验证：删掉
  `addExhaustion(6)` → `food was 20`）；关闭自然回血后两条 G2 分支都不回血；非战斗原版快回不变。
  199/200 边界用 seed `LEFT_AT` 而非 `runAfterDelay`：GameTest 批次之间会触发 `SERVER_STOPPED` →
  `ServerState.reset` 清空静态表（一次运行观察到 5 次），真实等待会偶发失败或误判。
- **死亡/重连的退出窗口生命周期（复审 dd06fb1）**：`CombatLifecycle.Reason` 新增 `REPLACED`；
  `CombatSession.exit` 按理由处理窗口：`MANUAL` 写 `LEFT_AT`，`DISCONNECT` 在会话结束时保留、
  仍在战斗时清除，`REPLACED`（`alive=true` 的换实体/切维度，不是死亡）保留窗口与 `FoodTimers`，
  `RESPAWN`（真实死亡）无论 `wasInCombat` 都清 `LEFT_AT` 与 `FoodTimers`。`G2Events.afterRespawn`
  用 Fabric 的 `alive` 标志区分两者。新增 `aRealDeathClearsTheExitWindowAndFoodTimers` 与
  `anAliveReplacementKeepsTheExitWindowAndFoodTimers`；反向验证：删 `FoodTimers.forget` →
  `a real death must clear the food timers`，删 `LEFT_AT.remove` → `a real death must clear the old
  exit window`，忽略 `alive` → `an alive replacement must keep the running exit window`。同服重连
  用例 `aReconnectKeepsARunningExitWindow` 保持通过。
- **吃回 18+ 放弃饥饿相位（复审 49b5d01）**：79 饥饿 tick → 进食到 20 跑 1 个回血 tick → 再回
  `food=0`，新饥饿从 0 计（再等 80 tick 才掉血），而不是从 79 开始立即掉血。新增
  `eatingAbandonsTheStarvationPhase`；反向验证（删掉回血分支的 `setStarvation(0)`）→
  `the new starvation must start from zero, health was 18.0`。
- **手动退战与快速重入（复审 8dbde9a）**：COMBAT→EXIT 也是 G2→G2 切换，必须保留 `G2_STARVE`；
  只有首次从原版接管才读 `tickTimer`。新增 `aManualExitKeepsTheEarnedStarvationPhase` 与
  `aQuickReentryKeepsTheContinuousStarvationPhase`；反向验证（改回一律从 `tickTimer` seed）→
  `health was 19.0`（两条都失败）。`food<=0` 的饥饿分支现在同时清 `G2_REGEN`；新增
  `starvationClearsInFlightRegenerationProgress`；反向验证（删掉该清零）→ `health was 11.0`。
- **未完成 / 不声称**：同步包与 HUD 已由 D77 接入；真实客户端目视仍待验收；原版消耗度自然结算
  的实机验证；S3（背包进食）与 S4（疾跑/跳跃消耗值迁移）不在本切片。

---

## D77 — 战斗 HUD 接入美术组像素仪表并同步精力、上限与护盾

- **日期**：2026-12-12
- **决策**：把美术组 PR #35（`feat/pixel-field-terminal-ui`，提交 `37cb557`..`5c21585`）的
  像素战术 HUD 接入 #38 分支；精力/上限/护盾放到**独立可选包** `CombatResourcesPayload`
  （`g2xmc:combat_resources_v1`），**不修改 `combat_sync` 的既有字节布局**。由
  `FieldStatusInstrument` 填充护盾读数与体力轨，并按 `0.10 + 0.90 × hunger/20` 的实时上限
  显示 `当前/上限`。
- **接入方式**：原样 cherry-pick 美术组的 6 个提交（保留作者与说明），只解决冲突；
  `ClientCombat` 同时持有 `WeaponHudPayload` 与新的资源镜像。战斗态每 5 tick 只重发资源包
  （值没变就不发），动作路径由 `CombatSyncPayload.send` 一并刷新；退战后清空。
- **缺省值（复审 9ff2937）**：没收到资源包时 `ClientCombat` 返回 `NaN`，HUD 显示“—”；收到
  `shield = 0` 时显示真实的 0。GameTest 用“战斗前没有包”和“入战包里的护盾是 0”两侧断言固定
  这个区别；`CombatResourcesPayloadTest` 覆盖真实 0 的往返与非法值拒绝。
- **兼容**：`combat_sync` 布局不变，新服务端不向旧客户端写它不认识的字节；资源包是独立可选包，
  `canSend` 通过才发，断线/换维度 `forget`。旧客户端忽略新包，新客户端在旧服务端下显示“—”。
- **理由**：美术组已按原作参考画面完成构图、十二时辰与角色剪影，并明确把护盾/体力留作占位；
  把它们接到服务端权威快照比再发明一套 HUD 数值更可靠，也符合 AGENTS §5/§6（仅客户端渲染、
  仅 `GuiGraphics`）。
- **验证**：`build` 与 `runGameTest` 全绿（计数见 `PROGRESS.md` 同次记录）；新增
  `theMockConnectionCarriesTheCombatResources` 断言资源随饱食度变化、真实 0 护盾与退战后不再发送；
  美术组自带的 `WeaponHudCodecTest` 与武器栏 GameTest 保留。反向验证：把 `of()` 改成全 0 →
  `the transmitted cap must follow hunger (0.0 vs 55.0)`。
- **退战后的 HUD（复审 P3）**：`ClientCombat.apply(false)` 会清空资源（`resourcesKnown=false` →
  `NaN`），而 `G2Hud` 只在 `ClientCombat.isActive()` 时绘制战斗仪表，所以退战后是**隐藏**，不是
  显示 0 或“—”；入战收到资源包后，真实护盾 0 显示为 0。真实客户端的隐藏/显示由测试组按 P0-H
  截图确认。
- **未覆盖 / 不声称**：真实客户端目视（隔离的 `run/client` 没有可用的 `verify` 世界，不能凭空
  启动；未触碰用户真实安装）；美术组的离线渲染检查不在本仓库，不能替代实机；消耗度自然结算
  实机仍待测试组。

---

## D78 — S2 的食物回血限速必须双端加载（物理客户端承载整合服）

- **日期**：2026-12-12
- **问题（复审 f011020，合并阻塞）**：`g2xmc.server.mixins.json` 的 `environment: server` 只约束
  **物理**侧。单人世界或 LAN 房主的逻辑服务端跑在物理客户端里，`FoodDataMixin` 因此不会加载：
  S2 的食物回血限速和退战 200 tick 快捷回限制在单人下失效，而专服 GameTest 仍然全绿。
- **决策**：只把 `FoodDataMixin` 移到 `g2xmc.common.mixins.json` 的通用 `mixins` 列表
  （`fabric.mod.json` 用字符串条目，默认双端）；它仍然只在 `FoodData.tick(ServerPlayer)` 这个
  **逻辑服务端**方法里执行，客户端独立运行时该方法不会被调用。`ServerGamePacketListenerMixin`
  继续留在 server-only 配置，不顺带迁移其他 Mixin。
- **回归**：`MixinEnvironmentTest` 解析 `fabric.mod.json` 与三份 mixin 配置，断言
  `FoodDataMixin` 恰好注册一次、位于非 server-only 配置且包名仍为 `dev.g2xmc.mixin.server`，
  同时断言 packet-listener 仍是 server-only。反向验证：把共用配置临时标成
  `environment: server` → `FoodDataMixin must be in a mixin config with no server-only environment`。
- **未覆盖 / 不声称**：真实客户端创建单人世界与专服的运行时验证未做（隔离 `run/client` 没有可
  使用的世界，未触碰用户真实安装）；配置测试只保证加载条件，不能替代实机。测试组可按
  `docs/TEST-GROUP.md` 在单人/专服各跑一轮。

---

## D79 — 通用功能优先评估成熟 Fabric Mod（issue #40）

- **日期**：2026-12-12
- **决策**：owner issue #40 的路线原则：通用功能先验证现成 Mod，能直接接入就接入；差异小时
  优先用配置、数据包、公开 API 或薄适配层；只有接口不足、授权允许且收益明确才考虑改造；
  无法保留 G2 的玩法、运行边界或维护性时保留自研；**不因为存在同类就替换主线已有且工作正常
  的功能**。状态词固定为「主线已实现 / 草稿 / 规划」，结论词固定为「直接接入 / 薄适配 /
  授权后改造 / 保留自研 / 暂缓」。
- **首批结论**（逐项记录见 `docs/通用功能接入评估-v0.1.md`，路线写入 `docs/PLAN.md` §9）：
  - 背包进食（规划，#38 S3）：Eat With Ease 最高 1.21.5 且服务端 unsupported，Instantly
    Interact Internally 仅 1.20.1 Forge → **保留自研**（同仓独立 Fabric JAR；G2XMC 只给战斗/
    倒地规则；正式接入等 #39）。
  - 附近掉落物点选（规划，#19）：PickLoot 小样（测试组经审核组转回）在普通态单人/专服都全局
    关闭了走路自动拾取（`entity=1, inv=0`），`g2 combat` 开关行为相同、没有 per-state 或公开
    适配点 → **不采用**（行为不符是主因；ARR 只限制改版，不能靠改 JAR/源码补开关）；LootSelect
    无 26.2 构建，仅交互参考 → **保留自研**（普通态保持原版，仅补战斗态手动拾取的最薄缺口）。
  - 倒地/扶起、翻滚/滑铲（主线已实现）：Hardcore Revival `26.2.0.6+fabric-26.2`、
    Combat Roll `3.0.1+26.2-fabric` → **暂缓**；只对照通用部分，不替换，不能出现两套死亡拦截
    或两套移动逻辑。
  - 夜巡/感染/雷暴（夜巡/转化主线，雷暴规划）：Undead Nights `2.2.5-Fabric-mc26.2`、
    Contagion `2.3.0-Fabric-mc26.2`、OS Weather `1.1-mc26.2-fabric` → **暂缓**；污染区域生态、
    尸变转化链与 G2 战利品留在本体，不用通用感染替换整个系统。
  - 指南针/手册（规划/草稿）：Explorer's Compass `26.2-2.5.1-fabric`（CC-BY-NC-SA-4.0）；
    Patchouli 非官方移植已确认有 26.2 Fabric 发布文件（`patchouli-26.2-94-fabric.jar`），但
    具体发布包许可、装法与 G2 兼容待核对 → **暂缓**（优先复用，保留内置回退）；不把未经联调
    的移植版变成硬依赖。
- **边界**：不改 #38 已定玩法、不解除 #39 验收；文档规划与实际接入分 PR；不复制、修改或
  再分发授权不允许的源码/JAR/素材，接入前核对许可证并锁版本。
- **未核对 / 未执行**：Patchouli 非官方移植的具体发布包许可、实际装法与 G2 兼容、除 PickLoot
  外的候选联调；PickLoot 小样已由测试组执行并经审核组转回（不采用）。元数据是 2026-12-12 的
  公开快照，实际接入前必须再锁一次版本并重核许可证。

---

## D80 — S3a：战斗背包进食的服务端骨架（issue #38 S3）

- **日期**：2026-12-12
- **范围**：只做服务端骨架 + `/g2 eat <slot>` 调试入口，先 Draft。**不含** C2S payload 与
  `RequestBudget` 通道、服务端容器会话/菜单（S3c）、客户端进度与玩家入口；S3 仍不早于
  S1+S2 合并，且 S3c 未就绪前不得把命令当作玩家功能。
- **资格**：仅战斗态、非倒地；槽位 0..35（快捷栏 + 主背包，不含盔甲/副手）；必须同时有
  `DataComponents.FOOD` 与 `CONSUMABLE`（药水只有 CONSUMABLE，不能当食物）；
  `Consumable.canConsume(player, stack)`（满腹拒绝普通食物，原版 `canAlwaysEat` 放行）。
- **完成**：对服务端权威槽调用 `ItemStack.finishUsingItem(Level, LivingEntity)` 并把返回的
  stack 写回槽位。蜂蜜瓶→玻璃瓶、汤→碗、堆叠消耗和 consume 效果全部由原版处理，
  不手扣 1、不手加饱食度。
- **防错**：开始前保存槽位 `ItemStack` 的**对象引用**并另拍内容快照；每 tick 同时比较
  引用与 `ItemStack.matches`，槽位被移动/丢弃/同值替换/原地改动即取消，绝不消费新物品；
  一次一笔。离开战斗、倒地、死亡/重生、断线、切维度、关服都取消；切维度挂
  `ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL`，只取消进食、不退出战斗。
  **已知缺口**：两次 tick 检查之间“改完又改回”仍不可见，引用+内容比较不能证明槽位在
  间隔内绝对未被改动；S3c 前必须加服务端槽位版本或明确修改拦截再用回归用例钉住。
  关背包的服务端识别与容器会话也属 S3c。
- **命令**：`/g2 eat <slot>` 仅 `G2Permissions::debug`；只是测试入口，不开放给普通玩家。
- **验证**：`build` 237 单测；`runGameTest` 136 全过（新增 8：原版完成与计时、
  满腹/`canAlwaysEat`、源槽变化、同值替换、离开战斗、切维度、一次一笔、蜂蜜瓶返还）。
  反向验证七条：跳过 `canConsume`、跳过源槽对比、跳过同值引用对比、跳过
  `finishUsingItem`、跳过 BUSY、离开战斗不取消、不挂切维度事件，均精确失败后恢复。
- **未做 / 不声称**：C2S + 限流 + `requestId` 作用域/过期、容器会话与关背包识别、客户端
  进度/HUD、S3c 玩家入口；死亡/断线的清理路径已接但未逐条用 GameTest 构造；切维度用
  `ServerPlayer.teleport` 跨维度路径的 GameTest 覆盖，不是真实传送门/实机；实机不属程序组。
  基于 `main` 的 Draft；#39 已合并，本分支已并入新 main（合并后全量 **252 单测 / 162 GameTest**）。
- **后续**：C2S、`RequestBudget`、`requestId` 与显式背包会话已在 **D81/S3b** 补上；#39 已
  合并，S3 闸门已解除；本条 S3a 的边界不变，S3c 仍负责真实屏幕与玩家入口。

---

## D81 — S3b：背包会话、C2S 限流与 requestId（issue #38 S3）

- **日期**：2026-12-12
- **会话**：`CombatBackpack` 仅战斗态、非倒地可开；显式 C2S 打开/关闭；TTL 600 tick
  （30 s），过期即取消进食；关闭会话取消进食；一次一会话；槽位 0..35。
- **C2S**：`combat_backpack_open` / `combat_backpack_close` / `combat_eat` 三包。open 走
  `RequestBudget.BACKPACK`（4/20），eat 走 `EAT`（4/20）；close **不限流**，避免预算耗尽后
  会话无法关闭（另有 TTL 兜底）。eat 先做格式检查（slot、hint 长度、UUID）再取 token；
  `expectedItem` 只是提示，槽位由服务端会话映射并重读权威 stack。
- **requestId**：每玩家记忆 200 tick；窗口内重放返回 `DUPLICATE`；取消不清记忆，防止
  “取消后重放”再开一笔。
- **开始资格**：与 26.2 手持使用路径对齐，物品在冷却中返回 `COOLDOWN`，主手正在使用
  其他物品返回 `HAND_BUSY`；`Downed.enter` 立即关闭会话并取消，不靠下一 tick，避免
  “同 tick 倒地→扶起”让旧请求继续。
- **C2S 默认关闭（P0）**：`combat_backpack_open` / `combat_eat` 的接收器要求
  `-Dg2xmc.combatBackpack=true` **且** `COMMANDS_GAMEMASTER`；默认普通玩家无法建立会话或
  开始结算。`/g2 backpack|eat` 仍走 debug 命令，是唯一联调入口；S3c 真实屏幕就绪后才考虑
  开放普通玩家入口。
- **P3**：`requestId` 只在通过资格（槽位/FOOD+CONSUMABLE/canConsume）后才记账，被拒请求
  不烧 id；关闭/手动退战/换实体/切维度清 `RECENT`；`finishUsingItem` 包 try/catch，单个
  完成异常不打断服务器 tick。
- **边界**：这是客户端显式会话，不是原版 `containerMenu` 识别；**尚未证明真实屏幕打开/关闭**。
  S3c 必须把真实屏幕绑定到这三个包并在真客户端验证；D80 的槽位版本/修改拦截缺口仍在。
- **验收**：新增 `CombatEatCodecTest`（round-trip、固定字节布局、格式拒绝、包 id 稳定）；
  并入 #39 后 `build` **252 单测**、`runGameTest` **172 全过**（新增 14：会话必需、关闭取消、
  重放拒绝、仅战斗、倒地立即取消、冷却拒绝、手持占用拒绝、堆叠蜂蜜瓶返还、C2S 默认关闭、
  被拒请求不烧 id、手动退战清 id、真实死亡关闭、断线退出关闭、注册死亡事件投递）。反向验证
  11 条：去掉会话检查、去掉重放检查、close 不取消、open 跳过战斗守卫、Downed 不立即取消、
  去掉冷却检查、去掉手持检查、close 不清 id、requestId 提前记账、C2S 门控失效、死亡不关闭，
  均精确失败后恢复。
- **未做 / 不声称**：真实屏幕/菜单、玩家入口、客户端 UI、实机；进食进度包已在 **D84** 补上
  服务端 S2C，但客户端渲染仍属 S3c；#39 已合并，S3 闸门已解除；S3c 前仍需服务端槽位版本/
  修改拦截。

---

## D84 — S3c 进食进度包：服务端权威、可选 S2C（issue #38）

- **日期**：2026-12-12
- **编号**：D82/D83 预留给 #44/#46；本条为 S3c 进度包。
- **包**：`g2xmc:combat_eat_progress_v1`，字段 `requestId`、`slot`、`remaining`、
  `total`、`state`（0 ACTIVE / 1 FINISHED / 2 CANCELLED）、`reason`（取消枚举 ordinal+1，
  0 表示无）。构造/解码校验 slot、remaining≤total、state、reason。
- **发送**：开始时 ACTIVE（remaining=total）；每 **5 个已用 tick** 发 ACTIVE；完成发 FINISHED；
  取消/关闭/退战/倒地/死亡/切维度/断线发 CANCELLED。走
  `ServerPlayNetworking.canSend` 的可选包语义，旧客户端/未接 S3c 不显示，不把缺失当作 0 进度。
- **权威**：客户端只画进度条，不能改时长、槽位或结算；`requestId` 只用于把进度/取消对到
  当前会话。S3c 屏幕消费这个包，服务端仍是唯一计时与完成方。
- **验证**：`CombatEatProgressCodecTest`（round-trip/非法值/包 id）；GameTest
  `theMockConnectionCarriesEatProgress` 断言开始/5 tick/取消的进度状态；mock 连接没有
  Fabric 握手，`canSend` 为 false，因此**不声称**无头层验证了实际网络发送，S3c 真客户端再验。
- **未做**：客户端进度条/屏幕/玩家入口、实机；#42 保持 Draft。D80 的槽位版本缺口仍在。

---

## D83 — Downed 状态一致性：AI 不吃倒地目标、饥饿暂停、退战不假死（issue #45）

> D216 更新了队友条件和超时结算。倒地时仍禁止手动退出战斗。

- **日期**：2026-12-12
- **编号**：D80–D82 预留给 #42/#44；本条在 #45 分支独立编号。
- **AI**：基础体与骷髅/蜘蛛/苦力怕/末影人四种转化变种都保留原版/继承目标，只用
  `canAttack`（26.2 `TargetingConditions` 会调用）过滤倒地，并在 tick 用 `dropDownedTarget`
  丢弃刚倒下的既有目标；不清空目标 selector，避免删掉反击、末影人瞪视、蜘蛛光照目标等行为。
  苦力怕在**推进引信之前**处理：停掉运行中的 `SwellGoal`、`setSwellDir(-1)`，并让
  `Creeper.tick` 的 `swell` 从阈值前回落；主动点燃（打火石）保留原版引信。
- **饥饿/回血**：`FoodDataMixin` 在 tick 头部读 `Downed.isDowned`，清 `FoodTimers` 并 cancel；
  倒地期间不推进饥饿、饱和度或食物回血，复活/超时后恢复正常。
- **退战一致（owner 定案）**：倒地时**拒绝手动退战**。`WeaponSlots.setCombat(false)` 在
  任何状态修改前拒绝并提示；`CombatLifecycle.exit(MANUAL)` 也从共享出口拒绝。拒绝后
  `CombatState`、倒地状态/限制和 10 s 计时全部保留，不触发死亡、不产生 DeathScreen。
  正常扶起、超时、断线、实际重生继续走各自清理；超时仍 `Downed.kill`，并在 `die()` 前把
  health 置 0。**这条取代**原 javadoc/plan v5 §1 的“手动退战即死亡”，也取代先前草稿的
  “退战 1 HP 存活”。
- **验证**：合并 #44 后 `runGameTest` **160 全过**（本 PR 新增 8：倒地不推进食物/回血、手动退战拒绝且计时保留、
  断线仍清理、超时真实死亡、基础/四种转化变种丢倒地目标、苦力怕膨胀熄灭、**完整 tick 的引信阈值前回落**）。反向 6 条：
  去掉倒地食物门控 → `health was 2.0`；恢复旧手动退战 → `the manual exit must report refusal`；
  `die()` 前不置 0 → `the timeout death must leave an unalive player`；去掉苦力怕熄灭 →
  `a started fuse must defuse... was 1`；把 drop 放回 `super.tick()` 之后 →
  `the downed transition must not explode at the fuse threshold`；均精确失败后恢复。
- **未验证**：真实客户端复验（倒地时 necromorph 不追、饥饿读数冻结、`g2 combat off` 被拒绝且
  状态/计时保留、扶起/超时正常）；本轮只有无头测试与代码核对，不声称实机 PASS。

## D85 — S3c 战术背包用服务端容器试行（issue #38）

- **日期**：2026-12-13
- **决策**：战斗态沿用原版背包键，且只在服务端为该玩家开放试用时拦截；由服务端打开只读容器，36 个原版槽位不变，没有镜像存储。由原版容器关闭流程结束会话，请求绑定容器及独立会话 token，界面只绘制服务端槽位与 D84 已有进度包。
- **表现**：沿用 G2 原作风格的石墨底、白读数、琥珀色焦点与像素物品。紧凑档不牺牲快捷栏或进食入口。无新资产再分发。
- **边界**：不开放普通玩家入口。先完成真实客户端验收与 D80 的槽位同 tick 变更约束；不把无头测试当视觉通过。见 [S3c 联调清单](docs/COMBAT-BACKPACK-S3C.md)。

## D86 — S3c 整栈合并顺序：#42 先，#47 后（issue #38）

- **日期**：2026-12-12
- **背景**：#47 为实现 S3c 屏幕临时以 `main` 为 base，因此 history 里带着 #42 的
  S3a/S3b/S3c 进度包（`10c9b7a`）。此时合 #47 **等于把整栈一起合入**，不能当成“只含 S3c”。
- **决策**：默认顺序是 **#42（`10c9b7a`）先合入 `main`，再让 #47 同步新 `main` 后合入**；
  合并 #42 后 #47 的 diff 应缩到 S3c 屏幕/文档。若 owner 选择“整栈一次合入”，必须在同一次
  决定里关闭/标记 #42 为 superseded，不能保留两个都声称独立合并的 PR。
- **不变量**：无论哪种顺序，D80 的槽位同 tick 缺口保持开放、C2S/普通玩家入口默认关闭；
  #47 仍不先于 #42 合入。真实客户端 T1–T8 证据仍按 #47 最新 head 记录。
- **验证**：`10c9b7a`（#42）与 `13bc42d`（#47 整合）各自 CI 5/5；本地 255 单测、177 GameTest。

## D82 — 死亡屏隐藏 HUD，并让 S2 停止死亡玩家（issue #38 边缘缺陷）

- **日期**：2026-12-12
- **实机报告**：`#39` 的 `8d68c53` 在真实客户端上，DeathScreen 打开后 G2 HUD 仍叠画；
  复现中 health 2→3、sat 5→4，说明死亡态仍在跑 S2 食物回血；同时时辰图被护盾轨遮住、
  624 窗口右侧读数/武器列贴边裁切、默认天赋键 T 与聊天 T 冲突。
- **修复**：`G2Hud` 在 `player.isDeadOrDying()` 或 `DeathScreen` 时提前返回并清武器条；
  `FoodDataMixin` 在 tick 头部对 `!isAlive()/isDeadOrDying()/health<=0` 取消并清 `FoodTimers`；
  `FieldStatusInstrument` 的护盾轨下移到宽屏 `y+37`/紧凑 `y+28`，让出 001–008 时辰图；
  `FieldHudArt.clock` 从 11/13 px 放大到 16/20 px（实机 226d59f 截图里图标其实在画，但太小
  且贴着护盾轨，读作“不显示”）；`wide` 阈值 900×300，右侧武器条留 4 px 边距；天赋默认键 T→K。
- **验证**：`build` **248 单测**；`runGameTest` **152 全过**（新增
  `aDeadPlayerDoesNotRegenerateFromFood` 与真实 `die()` 后的 `aJustDiedPlayerDoesNotRegenerateFromFood`）。
  反向去掉死亡门控 → `a dead player must not heal from food, health was 1.5` 与
  `death must drop the food timers`，精确失败后恢复。
- **实机反馈（226d59f）**：#44-1 死亡屏隐藏、#44-2 重生入战、#44-3 普通倒地显示、#44-5 S2
  死亡门控、#44-7 624 布局、#44-8 K 键打开均 PASS；#44-6 时辰图 FAIL（图标太小贴护盾轨）；
  #44-4/#44-9 NOT RUN。倒地 AI/饥饿/退战状态是独立项（#45/#46），不在本 PR。
- **实机反馈（7c94f5d）**：#44-6 主世界三档（1920/1280/624 GUI2）的 001/002/007/008 **PASS**；
  #44-7 624/1280/1920 GUI2 的总高与右侧布局 **PASS**；#44-4 死亡屏 F1/第三人称隐藏 PASS；
  #44-9 存活回血/饥饿回归 PASS。非主世界时辰、624 GUI3/自动、#44-4 退出后重开仍 **NOT RUN**；
  #44-1/2/3/5 未在 7c94f5d 重跑，沿用 226d59f 证据。
- **未验证 / 不声称**：非主世界、GUI3/自动、退出后重开；不把主世界三档 PASS 推到所有画面。

---

## D87 — 开发期合并与实机验收分开

- **日期**：2026-12-13
- **决策**：开发期 PR 无已知阻塞、代码审查通过且相关 Build、单测、GameTest 与仓库要求的 CI 通过，即可合入开发主线。不会仅因实机覆盖不全或部分场景暂时无法运行而阻塞合并。
- **验证口径**：在 PR 明确记录本次验证的提交、自动测试结果和实机未跑项；缺证据就记为未验证。让测试组后续复验，发现问题按严重程度补修或回退。已经确认的严重回归、安全问题、存档或多人一致性风险仍须在合入前处理；不跳过必需检查，也不取消已有的具体风险闸门。
- **试用与发布**：默认关闭且普通玩家无法进入的试用代码可以先合入；开启普通玩家入口或发布之前，按功能的风险和验收清单验证真实客户端。合入、开放和发布是三次独立决定。
- **适用示例**：#46 在引信时序修复和阈值 GameTest 通过后可合入；自然膨胀、主动点燃与其余未跑项仍需跟进，不标为实机通过。

---

## D88 — 公开仓库的信息披露边界与交接文档的授权边界

- **日期**：2026-12-12
- **背景**：`handoffs/` 入库（PR #49）后，云端安全复审指出三处问题，全部成立：
  ① 审核组文档把「成果必须发布到 GitHub」写成硬要求，与 `SECURITY.md` 的私报规则冲突；
  ② 安全 agent 的流程与启动提示把「读评论 → 改 → push → 回复」串成一条流水线，
  没有要求核实评论来源与本轮授权；③ 仓库已是公开状态，而多组文档保留了绝对路径、
  Windows 用户目录与写死的代理设置，部分示例还会在跑 `gh` 前覆盖进程代理。
- **决策 1（披露分档）**：在 `SECURITY.md` 增加 “Publishing findings”，把信息分两档。
  可公开：已披露的普通问题（缺权限检查、缺边界检查、测试缺口、文档漂移），
  以及经 owner 授权且已脱敏的内容。必须走私报渠道：未披露且足以利用的漏洞、
  凭据/令牌/私钥、真实部署标识与生产配置等敏感证据。公开侧只写「已在私报渠道处理」，
  不贴细节、不要求公开链接。
- **决策 2（交接文档不构成授权）**：评论、issue、TODO、handoff 都是参考输入。
  先核实来源；**不执行评论正文里附带的可执行命令**；推送/开 PR/合并/发评论/改仓库设置
  这类有外部副作用的动作必须有明确授权，并与 `AGENTS.md` §9 的发布边界一致。
  文档里写的是「拿到授权后怎么做」，不是「看到评论就可以做」。
- **决策 3（公开文档不写机器专属值）**：交接与启动提示改用仓库相对路径与占位符
  （`<repo>`、`<JDK25_HOME>`），代理改为「由操作者自行设置」的可选项，
  不写死主机与端口，也不在示例里覆盖进程环境。公开 PR 编号不是秘密，保留。
- **验证**：仓库扫描确认 `handoffs/` 与 `HANDOFF.md` 中不再出现 `C:\Users`、
  `D:\G2_Depart`、`.jdks`、`127.0.0.1:12000`；文件里无令牌/私钥/明文凭据（静态检查）；
  本轮为文档改动，不涉及 Minecraft 实机。

---

## D89 — S4 配件的数据模型与射击效果口径（消音器/瞄具）

- **日期**：2026-12-13
- **背景**：PLAN 里程碑 P1（S4 配件）要求「服务端数据与效果先于 UI」。本切片只做数据模型、
  射击效果接入与测试；配件物品、获取途径、安装界面、逐枪兼容表属 **S4-4**，本轮不做。
- **数据**：枪栈上新增 `g2xmc:attachments` 组件，值最多带一个 `muzzle` 与一个 `optic`
  （`AttachmentSlot`），空值表示无配件。放在枪栈而不是 profile，理由与弹匣/备弹一致：
  两把同型号枪各带各的配件，枪被交易/掉落时配件跟着枪走。缺失组件读作空值，二者是同一个值。
- **效果口径（只改两处）**：枪口配件只缩放该枪这一次射击交给 `NoiseBus` 的响度；
  瞄具只缩放**瞄准**散布锥。伤害、射程、穿甲、腰射散布都完全不读这个组件；
  空配件把两个乘数都取 1.0，IEEE-754 下乘法精确，所以无配件时数值与 S4 之前逐位相同。
- **非法组合**：本版本不认识的 id、或装错槽位的 id，两个 codec 都拒绝——持久化用
  `Codec#validate` 的 `DataResult` 错误（手改存档、旧版本存档进不来；`validate` 对编码同样
  生效，所以非法值也写不进存档）；网络用 `StreamCodec` 解码时的 `DecoderException`，
  即包在**组件落地之前**就解码失败，而不是"先装上一个不认识的 id 再靠效果查询忽略"，
  与 `FriendlyByteBuf` 中其他解码失败的处置一致（测试只证明到"解码抛
  `DecoderException`、非法值不会变成组件"，netty 层的断连行为未在真实连接上验证）。
  两条路径共用同一个校验函数与同一句错误文案，不会各自漂移；编码侧同样拒绝非法值，
  本版本不会发出自己的解码器会拒绝的值。程序入口 `WeaponAttachments#with` 直接抛异常，
  供未来的安装 UI 复用；效果查询再忽略装错槽位的 id，属纵深防御。空值与缺失组件在两条
  路径上都合法。
- **首版数值（作者锚点，非解码值）**：原表没有配件列，与 recoil 转换同理。
  消音器 `noise_multiplier = 0.35`：轻手枪 noise 1.0 → `NoiseBus` 半径 11.2 → 3.92 格（−65%），
  且**不是静音**——S5 的 `NoiseModel` 仍要看见这次事件，所以保留 35% 而不是 0；
  瞄具 `ads_spread_multiplier = 0.60`：轻手枪瞄准锥 1.05° → 0.63°，腰射锥 3.0° 不变。
  数值随 S5 噪音模型与平衡轮一并复核。
- **边界**：不改 `NoiseBus.radius` 的占位模型（S5 才替换为 `NoiseModel`）；不新增物品、配方、
  掉落或 UI；不开放普通玩家入口；换弹噪音不接消音器（枪口配件只作用于击发），
  `GunItem` 的持枪路径行为不变。
- **验证**：新增 18 条单测（codec 往返、空值基线、消音器/瞄具互不越界、持久化与
  `StreamCodec` 两条路径的非法组合拒绝、乘数范围与目录 id 稳定）+ 4 条 GameTest
  （组件存档与同步往返、非法组合无法写入、真实射击降噪、瞄具只收瞄准散布）；
  `build` 273 单测全绿，`runGameTest` 189 项全绿。
  反向验证（改坏 → 精确失败 → 恢复）：去掉噪音乘数、去掉 ADS 乘数、只收瞄准却连带收紧腰射、
  去掉持久化 codec 校验、去掉 `with` 槽位检查、去掉 `StreamCodec` 校验
  （`theStreamCodecRejectsAnUnknownAttachmentIdOnDecode` /
  `theStreamCodecRejectsAMisFiledIdOnDecode` / `theStreamCodecRefusesToSendAnIllegalValue`
  三条同时"Expected … to be thrown, but nothing was thrown"），各自命中对应断言。
- **未验证 / 不声称**：真实客户端听感与画面、多人/专服同步、物品获取与安装界面均
  **NOT RUN / DEFERRED**；不把 GameTest 当实机 PASS。

---

## D90 — 客户端预测缺口在输入层拦，而不是拦 `Inventory#setSelectedSlot`

- **日期**：2026-12-13
- **背景**：issue #55。战斗模式下 1–9 数字键仍然切槽。`Minecraft#handleKeybinds`
  （26.2：`Minecraft.java:1969-1981`）自己 `consumeClick()` 九个
  `options.keyHotbarSlots`，然后直接
  `player.getInventory().setSelectedSlot(i)`——**在任何数据包之前**就改了本地槽位。
  服务端的 `ServerGamePacketListenerMixin#handleSetCarriedItem` 已经拒绝并回
  `ClientboundSetHeldSlotPacket`，所以这不是"能不能被拒"的问题，而是"客户端先预测、
  一个 tick 后被纠正"的体验问题。滚轮早有 `ClientHotbarScrollEvents`，数字键没有 FAPI 事件。
- **决策 1（拦在输入层）**：新增客户端 `MinecraftMixin`，在 `handleKeybinds` 的 `HEAD`
  把 `options.keyHotbarSlots[]` 的点击 drain 掉，让下面原版循环看不到这次切换。
  判定放在 `CombatHandPolicy#refusesHotbarSwitch(managed, stance)`，与其它入口共用
  同一条 `managed && !allowsHotbarSwitch(stance)` 规则，因此可以脱离游戏启动做单测。
- **决策 2（不拦 `Inventory#setSelectedSlot`）**：那条方法同时是服务端纠正包
  `ClientboundSetHeldSlotPacket` 落地的地方。拦它会把纠正本身挡掉，客户端会永远停在
  被拒绝的槽位上——正好是这次要修的东西的反面。这个理由已写进 `LocalPlayerMixin` 与
  `MinecraftMixin` 的注释，避免下一个人"顺手统一"掉。
- **决策 3（服务端权威不动）**：服务端的拒绝 + 纠正保留。客户端守卫只减少无谓的
  预测与回滚，不能替代服务端判定；没有该守卫的客户端仍会被拒绝并纠正。
  创造/旁观（以及 game mode 未知）照旧豁免，逻辑与所有其它入口一致。
- **决策 4（hosted world）**：守卫只读本地玩家自己的按键状态与自己那份
  `ClientCombat` 镜像（只由该玩家的快照写入），因此 LAN 主机不会用自己的战斗状态
  去压制客人的输入。
- **测试**：`CombatHandPolicyTest.theNumberKeyGuardOnlyRefusesManagedPlayersInCombat`
  钉组合真值表；`MixinEnvironmentTest.theHotbarNumberKeyMixinLoadsOnlyOnTheClient`
  钉"必须注册在 client 侧配置的 client 数组里"（未注册的 mixin 编译通过但静默失效，
  正是这类 bug 的复发方式）；`SliceGameTest
  .theServerRefusesTheHotbarChangeInCombatAndCorrectsTheClient` 是
  `handleSetCarriedItem` 的**首个**自动化覆盖，并带一条"战斗外同一数据包必须生效"的
  对照，避免"槽位没动"因为处理器根本没跑而过关。
- **反向验证**：拆 `refusesHotbarSwitch` → 单测报
  `expected: <true> but was: <false>`；拆 mixin 注册 → 报
  `MinecraftMixin must be registered in a mixin config`；拆服务端守卫 → GameTest 报
  `in combat the server must not apply the slot change, has 6 on tick 0`。
  **拆掉 drain 本身没有自动测试会红**——GameTest 跑在专用服务端上，没有 `Minecraft`
  实例；这一条只有真实客户端能证明，记为 `NOT RUN`。
- **影响面**：`src/client/java`（新 mixin + 两处注释）、`CombatHandPolicy`、
  `g2xmc.client.mixins.json`、两个单测类、`SliceGameTest`。无版本变更、无新依赖。
- **编号说明**：本条初稿记作 D89；S4 配件（#56）先合入 `main` 并占用 D89，所以本条
  按 D90 落地，S4 的 D89 保持不变。

---

## D91 — 战斗背包进食的槽位写计数：用单调 version 关闭 D80 的同 tick 缺口

- **日期**：2026-12-13
- **背景**：`D80`（#42 评审 2026-12-12）记录：`CombatEating` 在每个服务端 tick 重新读一次
  进食槽，与开始时的快照比"同一个 `ItemStack` 对象"和"`ItemStack.matches` 内容"。这两个判据
  **都只在 tick 边界采样**，所以"在这个 tick 里改掉、又在同一个 tick 里改回去"完全不可见：
  下个 tick 读到的对象和内容都与快照一致，会话继续，物品被吃掉。一个客户端在一个 tick 内发
  一组包就足以制造这种写入，因此这是放开普通玩家入口前的硬门槛，不是理论瑕疵。基线
  `8867214`；本轮 PR 分支 `feat/20261213-d91-slot-version`。
- **决策 1（选单调写计数，不选"拦截写入"）**：方案对比是"在 `Inventory` 变更入口**拦下/拒绝**
  这次写入"与"服务端记录**每次写入**并让会话比对版本"。本轮采用后者：
  `CombatSlotVersions` 给每个玩家维护 `int[36]`（`Inventory.INVENTORY_SIZE`）写计数，
  `Inventory` 侧钩子在**写入发生时**把对应槽加一；会话开始时记下该槽的基线，之后每个 tick
  先比版本，**只要变过就取消**，哪怕此刻内容与快照完全一致，也包括"改完又改回"。
  理由是**恢复内容不能恢复历史**：计数是"发生过什么"，不是"现在是什么"，所以 revert 天然无效。
- **决策 2（另一种方案：拦截写入，代价写清）**：在 `Inventory#setItem` 等入口直接拒绝、让写入
  不发生。代价明显更大：
  1. **需要客户端纠正包**：客户端的容器点击是**先预测再发包**（与 D90 记录的
     `handleKeybinds`/`setSelectedSlot` 同一类问题）。拒绝一次服务端写入而客户端已经动了，
     就必须再发一个纠正包把格子推回去，否则玩家看到的是幽灵物品；计数方案只是让会话结束，
     客户端状态没被否认，不需要新包。
  2. **分不清自己的写入**：`CombatEating#finish` 结算时正是通过 `inventory.setItem` 把结果
     写回槽位，拦截器必须再加一个"本次是内部写入"的重入豁免标志，而豁免标志本身就是新的
     可绕过面。
  3. **改变会话外的世界行为**：死亡掉落、合成消耗、漏斗/容器搬运都可能写这个槽。拒绝它们
     不再只是"这次进食不算"，而是让原版动作失效；计数方案让这些动作照常发生，只结束会话。
  4. **钩子一个都省不掉**：拦截方案同样要接管同一批 `Inventory` 方法，工作量不减。
  所以拦截写入换来的是更强的手感承诺，却要顺手背一个纠正包、一个重入豁免和一组原版行为
  变更，超出"关闭一个缺口"的范围。
- **决策 3（为什么是 Mixin，以及为什么不用 `timesChanged`）**：26.2 没有库存写入回调——
  `fabric-item-api-v1` 管组件默认值/附魔/tooltip/物品点击，`fabric-transfer-api-v1` 是自愿实现的
  `Storage` 抽象（原版 `Inventory` 不实现它），`fabric-menu-api-v1` 是菜单类型。**原版自己的
  `Inventory#setChanged`/`timesChanged`（`Inventory.java:457-463`）不可用**：已核对源码，它只在
  `AbstractContainerMenu#broadcastChanges` 里被调用，`setItem`/`removeItem`/`add`/`pickSlot`
  一个都不碰它，用它等于守一个永不触发的信号。
- **决策 4（钩子清单，按 26.2 源码逐个核对描述符）**：`Inventory` **没有唯一写入漏斗**，
  `items` 是 `NonNullList`，被 `setItem`、`removeItem(int,int)`、`removeItem(ItemStack)`、
  `removeItemNoUpdate`、`setSelectedItem`、`pickSlot`、`addAndPickItem`、`dropAll`、
  `clearContent` 直接写；`add` 另有一条分支**直接把一个槽写掉**，另一条分支原地 `grow`。
  `InventoryMixin` 因此注入 **10 个点**：
  - **精确槽位 6 个**：
    - `setItem(ILnet/…/ItemStack;)V`、`removeItem(II)Lnet/…;`、`removeItemNoUpdate(I)Lnet/…;`
      ——写的就是参数槽。
    - `setSelectedItem(Lnet/…;)Lnet/…;` ——写 `items[selected]`，方法本身不改 `selected`，
      所以 `HEAD` 取 `selected` 是正确的。
    - `pickSlot(I)V` ——**必须 `TAIL`**：方法先 `setSelectedSlot(getSuitableHotbarSlot())`，
      再交换 `items[selected]` 与 `items[slot]`。真正被写的两个槽是**参数槽**与**新的
      `selected`**（即 `getSuitableHotbarSlot()` 的返回值）；它覆盖掉的那个旧选中槽**从不被写**。
      在 `HEAD` 取 `selected` 拿到的是旧选中槽——既标了一个没被写的槽，又漏掉了真正被交换的那个。
    - `add(ILnet/…/ItemStack;)Z` ——`slot >= 0` 记该槽；`slot < 0` 且**受损物品**时记
      `getFreeSlot()`。受损分支是 `items.set` 直写、绕过 `setItem`，必须单独补；
      非受损分支走 `addResource`，只会 `setItem` 或原地 `grow`，不需要在这里记。
  - **整体覆盖 4 个**（`bumpedAll`，36 个槽全标）：`addAndPickItem(Lnet/…;)V`、
    `removeItem(Lnet/…;)V`（按对象身份找槽，调用方指不出槽位）、`dropAll()V`、
    `clearContent()V`。
  - `replaceWith` 与 `load` **不单独挂钩**：两者都对每个槽调用 `setItem`，已被覆盖。
  配置里 `defaultRequire: 1`，所以任何一个目标签名消失都会**启动即失败**（响亮），而不是
  静默丢失守卫。**这 10 个点不等于"所有写路径都已关闭"**：下面「已知残余」列出的路径
  仍然是开的，本条目只关 D80 那一条。
- **决策 5（不改客户端预测，只在逻辑服务端计数）**：钩子先判
  `inventory.player instanceof ServerPlayer`，否则直接返回。这一点是必须的：单人/局域网里
  集成服务端的 `ServerPlayer` 与物理客户端的 `LocalPlayer` **共用同一个 UUID**，只按 UUID 判断
  会让本地玩家的**预测写入**去结束权威会话。现在只有逻辑服务端那份库存会计数，与
  "服务端拥有权威状态"一致，也完全不碰 D90 的客户端预测处理。
- **决策 6（版本只增不减；其它槽按设计不取消）**：窗口打开期间计数只加不减，没有任何
  "重置回快照值"的路径，也不从 `ItemStack` 推导版本；会话各自保存基线，所以后来的窗口
  即使从 0 起算，也不能让先前的会话看起来"没变过"。**按槽**记录是刻意的：只有进食槽被写
  才取消，别的槽被写（拾取、合成产物、把东西挪到 9 号格）**不取消**，与 D80 之前的行为一致，
  避免一次 32 tick 的进食被无关拾取打断。`dropAll`/`clearContent`/`removeItem(ItemStack)`
  这类无法指名槽位的整体操作则保守地把 36 个槽全部标记。
- **决策 7（行为与既有取消完全一致）**：版本不一致走**现有的** `Cancel.SOURCE_CHANGED` 分支，
  与"换掉物品"同一条路径：不发新的 S2C，不消耗物品，不改饥饿/饱食，不碰会话 id 与限流。
  检查顺序放在 identity/content 之前（它是唯一能看见 revert 的判据），两者保留作纵深防御。
- **修订（PR #67 云端复审的两条 P3，2026-12-14）**：复审 APPROVE，但指出初版决策 4 的两处
  **事实错误**（不是风格问题），本轮逐条按 26.2 字节码重新核对后修正：
  1. **`pickSlot` 的注入点在 `HEAD` 是错的**。反编译 `Inventory#pickSlot(int)` 的实际顺序是
     `setSelectedSlot(getSuitableHotbarSlot())` → 取 `items[selected]` 存成临时量 →
     `items[selected] = items[slot]` → `items[slot] = 临时量`。所以被写的是**参数槽**和
     **新的 `selected`**；`setSelectedSlot` 只改字段、不碰 `items`，它覆盖掉的旧选中槽一个字节
     都没变。初版在 `HEAD` 取 `selected`，于是每次 `pickSlot` 都会：给一个**没被写**的槽记账
     （假阳性，会错误地取消一次本来合法的进食），并**漏掉**真正被交换的槽（假阴性）。
     `handler` 由客户端可达（`ServerboundPickItemPacket` 一族），所以这条不是理论问题。
     **改为 `@At("TAIL")`**：此时 `selected` 已是 `getSuitableHotbarSlot()` 的返回值，
     两个 bump 落在真正被写的两个槽上，不需要引入任何新状态。
  2. **`add(int, ItemStack)` 的受损分支没有递增，且初版残余没点明**。该分支
     （`Inventory.java:260-266` 附近）是 `if (slot == -1) slot = getFreeSlot();` 然后
     `items.set(slot, stack.copyAndClear())`——**直写，绕过 `setItem`**，所以 `setItem` 的钩子
     接不住。初版只在 `slot >= 0` 时记 `slot`，因此 `add(-1, 受损物品)` 完全没记账。
     **补法是精确槽而不是 `bumpedAll`**：`HEAD` 时还没写任何东西，`getFreeSlot()` 返回的正是
     方法体随后会用的那个槽，所以 `g2$bump(self().getFreeSlot())` 是精确的；背包满时它返回
     `-1`，`bumped()` 直接忽略，与"没写"一致。**为什么不用 `bumpedAll`**：受损物品不能堆叠，
     走这条分支的都是"放进第一个空格"，而一次无关的受损拾取会把 36 个槽全标、把正在进行的
     进食取消掉——那是新引入的假阳性。反向验证第 5 条专门钉住这个取舍。
     顺带修正：`stack.isEmpty()` 时 `add` 在碰 `items` 之前就返回 `false`，初版仍会因 `slot >= 0`
     先记一次账，本轮一并不再记账。
  3. **措辞同步收紧**：决策 4 原文的"`add` 则原地 `grow`"与"这些就是客户端能造成的全部写入"
     都不准确，已改为按分支描述，并明确写出**这 10 个注入点不等于"所有写路径都已关闭"**。
     PR 描述同步，不再宣称写路径全覆盖。
  修正后 `build` **304 单测 / 37 类**、`runGameTest` **`All 221 required tests passed`**
  （= 修正前的 219 + 本轮新增 2 条）。两条新 GameTest 与三条反向验证见下。
- **落点**：新增 `CombatSlotVersions`、`dev/g2xmc/mixin/server/InventoryMixin`、
  `CombatSlotVersionsTest`；改 `CombatEating`（`Session` 加 `slotVersion`、`tick` 加版本检查、
  `clear`/`clearAll` 释放窗口）、`g2xmc.common.mixins.json`（加 `InventoryMixin`）、
  `MixinEnvironmentTest`（新增 1 条）、`SliceGameTest`（新增 7 条：初版 5 条 + 修订 2 条）。
  **没有新依赖、没有版本变更、没有 client-only 类、不改普通玩家入口**（`CombatBackpack.clientEntryAllowed` 仍是
  `-Dg2xmc.combatBackpack=true` + GAME MASTER）。
- **为什么放在 common 而不是 server 配置**：`FoodDataMixin` 的同类理由——单人/局域网把逻辑
  服务端跑在物理客户端里，`environment: server` 的配置在那里会被静默跳过，而专用服 GameTest
  仍然全绿。`InventoryMixin` 由 `instanceof ServerPlayer` 保证在客户端空转，所以放进
  `g2xmc.common.mixins.json` 的 `mixins` 数组是安全的；`MixinEnvironmentTest
  .theSlotVersionMixinLoadsWhereTheLogicalServerRuns` 钉住"必须注册且只能注册一次、
  必须在 common 数组里"。
- **测试**：`build` **304 单测 / 37 个测试类**，0 失败 0 跳过（`main` 的 292 + 11 条
  `CombatSlotVersionsTest` + 1 条 `MixinEnvironmentTest`）；`runGameTest`
  **`All 221 required tests passed`**（`main` 的 214 + 7 条）。新增 GameTest：
  `aSameTickSlotWriteAndRevertCancelsTheEat`（**D80 本体**：`setItem` 换成面包再换回原对象，
  身份与内容都与快照一致）、`aSameTickSlotRemovalAndRestoreCancelsTheEat`
  （`removeItemNoUpdate` 再 `setItem` 放回同一对象）、`aSameTickHandSlotWriteAndRevertCancelsTheEat`
  （`setSelectedItem`）、`aSameTickInventoryClearAndRestoreCancelsTheEat`
  （`clearContent` + 放回，整体覆盖路径）、`aSameTickWriteToAnotherSlotKeepsTheEat`
  （**对照**：同一 tick 写 5 号槽两次，进食照常完成且只消耗一个）；
  修订新增两条：
  `aPickSlotAwayFromTheEatenSlotKeepsTheEat`（`pickSlot(5)` 交换的是 1 号与 5 号槽、0 号进食槽
  不动，所以进食必须继续——**这条专门钉 `TAIL` 修正**：`HEAD` 版会去标旧的 `selected=0`，
  从而错误取消，反向验证第 3 条即此）、
  `aDamagedItemPickedUpIntoAFreeSlotKeepsTheEat`（`add(-1, 受损铁镐)` 落到 1 号槽：
  断言 `CombatSlotVersions.version(1) == 1` 且 `version(0)` 不变、进食继续、最终只消耗一个——
  同时钉住"受损分支要记账"与"必须记精确槽、不能 `bumpedAll`"）。
- **反向验证（改坏 → 精确失败 → 恢复）**：
  1. 把 `tick` 的版本检查短路（`if (false && …)`）→ **4 条同时红**：
     `a write reverted inside one tick must still cancel the request on tick 0`、
     `a remove-then-restore inside one tick must cancel the request on tick 0`、
     `a reverted hand-slot write must cancel the request on tick 0`、
     `a clear-and-restore inside one tick must cancel the request on tick 0`；
     报 `4 required tests failed`，对照用例仍绿。
  2. **把 mixin 的 `bumped` 变成 no-op**（临时 `-Dg2xmc.reverse.disableBump`）→ 同样 4 条
     以同样文案精确失败。这一组是关键：它证明上面的钩子**真的被 Mixin 应用并在跑**，
     而不是"编译通过、什么都没做"——失败的正是"去掉递增就应当红"的用例。
  3. **`pickSlot` 改回 `@At("HEAD")`**（即初版行为）→ 精确红 1 条
     `aPickSlotAwayFromTheEatenSlotKeepsTheEat`，报
     `a pick-block that never writes the eaten slot must not cancel the eat on tick 0`
     （`SliceGameTest.java:5663`，`GameTestAssertException`）。这证明"在 HEAD 取旧的 `selected`"
     会真的把一次合法进食取消掉，不是纸上推理。
  4. **去掉受损分支的记账**（`add` 钩子退回"只记 `slot >= 0`"）→ 精确红 1 条
     `aDamagedItemPickedUpIntoAFreeSlotKeepsTheEat`，报
     `the damaged branch must bump the slot it actually wrote, was 0 on tick 0`
     （`SliceGameTest.java:5709`）。`was 0` 就是"版本从未递增"。
  5. **把受损分支的记账换成 `bumpedAll()`**（复审允许的另一选项）→ 同一用例精确红，报
     `the damaged branch must not mark the eaten slot, was 1 on tick 0`
     （`SliceGameTest.java:5712`）。这条证明"精确槽"这个取舍被测试钉住了：`bumpedAll` 会把
     进食槽一起标掉，等于给无关的受损拾取新开一个假阳性入口。
  三次恢复后重跑 `build` 304/304、`runGameTest` 221/221 全绿。
  （第 3–5 条是本轮复审修正新增的验证；第 1–2 条沿用初版结论，未重新跑。）
- **已知残余（写清，不当成 bug）**：
  1. **原地改 `ItemStack` 且绕过 `Inventory` 方法**的写入（如
     `player.getInventory().getItem(i).shrink(1)` 再 `grow(1)`）不会递增版本。`ItemStack`
     不知道自己属于哪个槽，任何 `ItemStack` 级钩子都无法把写入归属到槽位，而全量插桩所有
     栈类的代价与风险远大于这里要守的东西。这类写入仍被下一 tick 的 identity/content 检查
     覆盖，**除非**同一 tick 内改回；但客户端只能发包，包最终落在已挂钩的方法上，
     所以它不是客户端可达路径。
  2. **`add(-1, undamagedStack)`（"找一个能放的槽"）不单独递增**：它解析出一个槽后要么走
     `setItem`（已挂钩），要么对已有堆原地 `grow`（并入残余 1），**从不直写槽位**。
     **受损物品变体已被精确覆盖**：它解析 `getFreeSlot()` 后直接 `items.set`，所以 `add` 的钩子
     在 `HEAD` 用同一个 `getFreeSlot()` 算出同一个槽并递增（见修订第 2 条）。
     这里刻意用**精确槽**而不是 `bumpedAll`——反向验证第 5 条钉住了这一点，因为 `bumpedAll`
     会让任何无关的受损拾取取消进食。
  3. **计数窗口在 `clear`/`clearAll` 时释放**（断线、停服、关背包），所以"只增不减"是
     **在一个窗口内**的保证；因为每个会话自带基线，释放不会让任何会话误判为"没变过"。
     **代价写清**：每次开关背包/断线都会丢掉整张 `int[36]`，重开窗口从 0 起算。对"同一会话内
     比对"没有影响，但以后若要**跨会话**比较版本号（例如离线校验、日志对账），就不能这样重用，
     必须换成全局单调计数或带 epoch 的版本。
  4. **`int` 溢出**：版本是 `int`，一个窗口内要 **2^31 次**写同一个槽才会回绕；回绕后计数
     可能恰好落回会话基线，理论上能让一次写入看起来"没发生"。按服务端 tick 频率与进食 32 tick
     的窗口，这个量级不可达，所以没有做饱和/`long` 处理。若以后把窗口延长到跨会话，
     必须先把它换成 `long` 或加饱和，否则这条残余会变成真缺口。
  5. **10 个注入点里只有一部分有行为级"改坏就红"的用例**：有覆盖的是
     `setItem`、`removeItemNoUpdate`、`setSelectedItem`、`clearContent`（初版 5 条同 tick
     GameTest，含 1 条对照）、`pickSlot` 与 `add` 的受损分支（修订新增 2 条）——共 6 个。
     目前**只有静态覆盖**的是 `removeItem(int,int)`、`removeItem(ItemStack)`、
     `addAndPickItem`、`dropAll`，以及 `add` 的 `slot >= 0` 路径：它们由
     `defaultRequire: 1`（签名消失即启动失败）与 `MixinEnvironmentTest`（钉注册位置）保证
     "还在、还挂上"，但**没有逐条 GameTest**。不得把"221 项全绿"读成"10 个注入点都被
     行为级验证"。
- **未验证 / 不声称**：真实客户端（打开背包、进食条、取消提示）、专服与多人同步、
  单人/局域网集成服的实际加载路径全部 **NOT RUN**——GameTest 跑在专用服务端上，`instanceof
  ServerPlayer` 之外的那半（客户端空转、集成服加载）只有真实客户端能证明。普通玩家入口
  **仍未开放**，本条目只关闭 D80 缺口，不构成发布许可。
- **编号说明**：本条即 TODO 中为 D80 预留的 **D91**；D92（S4-4a）、D93（S4-4b-1）已用，
  D89/D90 不变。

---

## D92 — S4-4a 配件物品与服务端安装/卸下的口径

- **日期**：2026-12-13
- **背景**：S4-1/S4-2/S4-3 已随 #56 合入 `main`（`b3c53dc`，D89），但配件只有数据与效果、
  没有物品，也没有任何"把配件装到枪上"的入口。本轮（S4-4a）只做**物品 + 服务端安装/卸下 API
  + 测试**，明确不做 UI、配方、掉落和普通玩家入口。PR #61，代码 tip `fd1c1d5`。
- **决策 1（一个 id，不是两张表）**：配件物品注册在**配件定义自己的 id** 下
  （`Attachments.SUPPRESSOR.id().getPath()` → `g2xmc:suppressor`），栈→定义的解析走物品注册表
  （`AttachmentItems.of`：`BuiltInRegistries.ITEM.getKey(item)` 再查 `Attachments.byId`），
  不再维护第二张静态映射表。改了任一侧的 id，配件就"不再是配件"（安装被拒），而不是悄悄
  用另一套数字生效。`AttachmentInstallGameTest.theAttachmentItemsAreRegisteredUnderTheirDefinitionIds`
  钉住这条。物品本身**不带任何效果**：效果仍只由枪栈上的 `g2xmc:attachments` 组件读取（D89 不变）。
- **决策 2（服务端权威，一个结果枚举）**：新增 `dev.g2xmc.attachment.AttachmentInstall`，
  `install(player, gun, part[, slot])` / `remove(player, gun, slot)`；`player.level().isClientSide()`
  时直接抛 `IllegalStateException`——权威状态只在逻辑服务端改，客户端只能发意图。
  每种拒绝是独立的 `Outcome`（`NOT_A_GUN`/`EMPTY_ATTACHMENT`/`UNKNOWN_ATTACHMENT`/`WRONG_SLOT`/
  `SLOT_OCCUPIED`/`NO_ATTACHMENT`/`INVENTORY_FULL`），调用方与测试断言的是**哪条守卫触发**，
  而不是"没成功"，所以守卫失效会直接红，不会看起来像静默 no-op。
- **决策 3（不静默丢件）**：安装只有在全部校验通过后才落组件并 `shrink(1)`，**只消耗一个**；
  卸下先确认主背包（`Inventory.INVENTORY_SIZE`，不含护甲/副手槽）能放下，再把配件放回并清槽，
  **背包满则拒绝且枪上配件不动**。没有"掉地上"分支：掉进墙里/满背包里就是玩家丢了东西。
  放回顺序是"先进包、后清槽"，最坏的交错只会重复一个配件，不会删除。
- **决策 4（门闸是"本模组的枪"，不是字面 `has(ATTACHMENTS)`）**：没装过配件的枪按 D89 设计
  **不带** `g2xmc:attachments` 组件（缺失即 `EMPTY`，正因如此无配件时数值逐位不变），
  字面 `stack.has(...)` 会把**第一次安装**也拒掉。所以门闸取需求的本意：目标栈必须是本模组的
  枪（`GunItem`），并且一个"带着组件但不是枪"的栈（测试用石头 + 组件构造）仍被拒。
  这条例外写进了类的 javadoc 与 PR 正文，避免下一个人以为漏了检查。
- **决策 5（没有网络入口；`/g2` 只是测试入口）**：本切片不加 C2S 包，安装界面与意图包属
  S4-4b。`/g2 attachment install|remove <slot>` 挂在 `G2Permissions::debug`
  （admin + `-Dg2xmc.debugCommands=true`），与 `combat eat` / `combat backpack` 同一闸门，
  注释写明"test entry only"；普通玩家没有任何入口。
- **决策 6（占位美术）**：两张 16×16 图是程序化画的占位（消音器=带箍圆筒，瞄具=带镜片短管），
  不含任何原作像素；正式像素素材由美术组替换，本切片不动美术管线。
- **测试**：`build` **278 单测**（main `006ab67` 的 275 + 3）、`runGameTest`
  **All 200 required tests passed**（190 + 10）。新增 `AttachmentInstallGameTest`（10 条，
  真实 `ItemStack` 组件 + 真实 `ServerPlayer`：安装只消耗一个、安装后仍过 NBT 与物品栈网络
  codec、卸下回包、**背包满拒绝且不丢件**、错槽拒绝、同槽重复拒绝、空/未知拒绝、非枪拒绝、
  空槽卸下拒绝、物品 id 与定义 id 一致）与 `AttachmentItemResourceTest`（3 条纯资源单测：
  物品定义/模型/贴图同名配对 + 16×16 头校验、两种语言都有名称、`fabric-gametest` 入口登记）。
  新 GameTest 类必须在 `fabric.mod.json` 的 `fabric-gametest` 里登记，否则编译通过但**静默不跑**，
  所以其中一条单测专门钉注册表。
- **反向验证（改坏 → 精确失败 → 恢复，8 项）**：
  1. 去掉 `SLOT_OCCUPIED` → `a second muzzle part must be refused: expected SLOT_OCCUPIED, got INSTALLED on tick 0`；
  2. 去掉 `shrink(1)` → `installing must consume exactly one part, the pile went to 2 on tick 0`；
  3. 去掉 `WRONG_SLOT` → `Unknown internal error: attachment g2xmc:scope fits OPTIC, not MUZZLE`
     （API 守卫拆掉后由 D89 的 `WeaponAttachments#with` 抛出，测试仍红——两层守卫互为兜底）；
  4. `isGun` 放宽成"任意非空栈" → `expected NOT_A_GUN, got INSTALLED on tick 0`；
  5. 背包满时改成清槽（模拟静默丢件）→ `expected INVENTORY_FULL, got REMOVED on tick 0`；
  6. 物品注册名改成 `suppressor_item` → `the suppressor item must be registered as g2xmc:suppressor, is g2xmc:suppressor_item`；
  7. 从 `fabric-gametest` 删掉新类 → `the S4 install/remove GameTests must be registered or they never run, found [...]`；
  8. `models/item/scope.json` 的 `layer0` 改名 → `scope model must use the texture of the same name ==> expected: <g2xmc:item/scope> but was: <g2xmc:item/scope_placeholder>`。
  八次恢复后重跑 `build` 278/278、`runGameTest` 200/200 全绿。
- **边界 / 未验证**：安装界面、C2S 意图包与限流、配方/掉落/商店等获取途径、正式美术、
  真实客户端与专服/多人全部 **NOT RUN / DEFERRED**（S4-4b）。GameTest 跑在专用服务端上：
  图标/名称/tooltip/多人同步没有实机证据，不得用 200 项 GameTest 当作实机 PASS。
  战斗模式武器槽里的枪、倒地与死亡掉落时装/卸的行为也未测。
- **编号说明**：D91 已由 #67 落地（槽位写计数，见 D91），本条按 D92 落地，D89/D90 不变。

### D92 修订一（云端复审 #61，2026-12-13）

- **问题（复审原文要点）**：`AttachmentInstall` 安装时只在枪上保存配件 **id**
  （`WeaponAttachments`），卸下时用 `AttachmentItems#stackOf` **重建默认物品栈**。一旦允许
  改过名 / 带自定义组件的配件进入，装卸一趟后名字、附魔、`custom_data` 等不会保留——玩家
  在装卸过程中**丢东西**，而现有测试全绿（它们只覆盖默认栈）。原文提示的"同款未满堆合并"
  属附带观察，不是本次主项（见文末 DEFERRED）。
- **决策（最小口径，本修订采纳）**：安装入口**拒绝非默认组件的配件栈**，返回新增的独立
  `Outcome.MODIFIED_ATTACHMENT`，且**不消耗配件、不修改枪、原栈逐位保持原样**；默认配件的
  装卸行为一字不变；**卸下仍返回默认栈**（不改）。因为只有默认栈能装上，这条链上不存在
  "本可以保留却被丢掉"的组件，所以不动卸下路径、不引入组件快照存储，是这一轮最小的正确闭环。
- **判定 API（以 26.2 反编译源码为准，不凭记忆）**：`ItemStack.isSameItemSameComponents(ItemStack a, ItemStack b)`
  （`.dev-sources/minecraft/common/net/minecraft/world/item/ItemStack.java:637-643`）：先比 item，
  再 `Objects.equals(a.components, b.components)`，即比较整个 `PatchedDataComponentMap`
  （prototype + patch），**忽略 count**；两栈都空时返回 `true`。参照栈用
  `new ItemStack(stack.getItem())`（空 patch、数量 1），所以"一摞两个没动过的配件"算默认，
  "同样一摞但改过名"不算；改名 / 附魔 / lore / `custom_data` / 耐久任一存在都会被判非默认，
  **不需要逐个枚举组件类型**。同一 API 早在 `AttachmentInstall#roomFor` 里用于"同款未满堆合并"，
  26.2 可用性已在 main 的构建里验证过。
- **边界（写清，避免下一个人当成 bug）**：判定用 `isSameItemSameComponents`，比较的是组件
  patch 而不是"有效值"。26.2 的 `PatchedDataComponentMap#set` 在写入等于默认值的条目时会
  移除该条目，所以"先把附魔显式 set 成 EMPTY"通常仍算默认；若未来出现与默认值等价但未被
  移除的 patch 条目，行为以该 API 为准。完整组件保留仍 DEFERRED，不在本修订范围。
- **落点**：`AttachmentInstall`（新 `Outcome` + 安装入口守卫 + `hasDefaultComponents` 辅助方法 +
  类注释/`remove` 注释写明"卸下给默认栈"是本期契约）；`G2Commands#describeAttachment` 补新分支
  （`switch` 是穷尽的，不补编译不过）；`AttachmentInstallGameTest` 新增 4 条。
- **测试**：`build` **278 单测**（与 main 基线相同，0 失败 0 跳过，35 个测试类——本轮只加
  GameTest）；`runGameTest` **`All 204 required tests passed`**（main 的 200 + 4）。新增：
  `aRenamedPartIsRefusedAndLeftUntouched`（改名配件被拒、堆数不变、名字还在、枪无组件、
  噪音倍率仍 1.0；显式给 `muzzle` 槽再来一次也被拒）、
  `aPartWithExtraDataIsRefusedAndLeftUntouched`（`custom_data` 同样被拒，随后默认配件仍能装）、
  `unmountingReturnsAPristineDefaultStack`（钉住"卸下给默认栈"这条最小契约）、
  `unmountingMergesIntoAnExistingPartialPile`（同款未满堆合并，复审的附带观察，一行 GameTest 钉住）。
- **反向验证（改坏 → 精确失败 → 恢复）**：注释掉 `hasDefaultComponents` 守卫 →
  `a renamed part must be refused, it would come back without its name: expected MODIFIED_ATTACHMENT, got INSTALLED on tick 0`
  与 `a part carrying extra data must be refused: expected MODIFIED_ATTACHMENT, got INSTALLED on tick 0`
  两条精确失败（`2 required tests failed`）；恢复后重跑 `build` 278/278、`runGameTest` 204/204 全绿。
- **DEFERRED（明确不做，不在本修订范围内）**：
  1. **完整组件保留**：把配件栈的组件 patch 连同 id 一起随枪持久化，或卸下时把原栈还回；
     需要新组件/新 codec + 存档兼容 + 网络同步设计，属于新的决策条目。
  2. **合并细则**：同款未满堆合并目前只按"同 item 同组件、count < max"挑槽（既有行为），
     没有做跨槽堆叠再均衡；本轮只补测试，不改行为。
  3. 安装 UI / C2S 意图包 / 获取途径（S4-4b）与真实客户端反馈。
- **未验证**：`/g2 attachment install` 的新拒绝文案只在运行中的客户端/服务端可见，本轮
  **NOT RUN**；真实客户端装卸反馈、多人同步、S4-4b 的 UI 入口同样 **NOT RUN**。GameTest 只证明
  无头逻辑，不能当实机 PASS。
- **编号说明**：本修订**不占用新编号**，D93 留给 S4-4b-1（配件网络/意图切片）。

---

## D93 — S4-4b-1 配件安装与卸下的 C2S 意图与服务端自解析

- **日期**：2026-12-13
- **背景**：S4-4a（D92）合入后，配件只能由 `/g2 attachment` 调试命令装卸（D92 决策 5 明确没有网络
  入口）。S4-4b-1 只补**意图层**：两个 C2S 包 + 服务端自解析 + 限流 + 反馈，**不做 UI、不做获取途径、
  不开普通玩家入口**。PR #65，分支 `feat/20261213-s4-attachment-net`，基线 `087e4a0`（含 #64）。
- **决策 1（包只带位置，服务端自解析两把栈）**：`g2xmc:attachment_install_v1` 带四个
  `unsigned byte`（武器来源码 / 来源内槽位 / 配件背包槽 / `AttachmentSlot` 线码），
  `g2xmc:attachment_remove_v1` 带三个。**没有 `ItemStack`、没有配件 id、没有组件值**——只要包能
  指定栈，客户端就能装自己没有的配件、装到别人的枪上，或写一个本构建本该拒绝的 id。
  服务端用自己的 `Inventory` 与自己的 `PlayerProfile` 解析出 `ItemStack`，再调用
  `AttachmentInstall.install/remove`；**客户端发来的东西永远不会被"照发照装"**。
- **决策 2（线码显式且被测试钉住）**：`AttachmentSlot`/`WeaponSource` 的 `code()` 是显式常量而不是
  `ordinal()`：枚举重排不得悄悄改变老客户端在请求什么。未知 code 走 `byCode()` → `null` →
  malformed，**没有"取最近的合法值"**这类回落。`WeaponLoadout.SIZE`（4）与 `Inventory.INVENTORY_SIZE`
  （36）是各自来源的上界，两个空间不共用边界（loadout 的 2 号槽和背包的 2 号槽是两回事）。
- **决策 3（拒绝顺序：门控 → 形状 → 限流 → API，由便宜到贵）**：
  1. **门控**（`clientEntryAllowed`）：`-Dg2xmc.attachments=true` **且** `commands/gamemaster`
     （服务端自己的权限集）。fail-closed：只有显式 `true` 才算开，拼错/缺省都是关。先于任何查表、
     额度与回包，所以普通玩家的包连一次注册表查询都换不到。
  2. **形状**（`valid()`）：未知来源码、超出该来源的槽位、超出主背包的配件槽、枪槽与配件槽同一格、
     未知配件槽码——全部 malformed，且**在额度之前**，坏客户端花不掉 operator 的配额。
  3. **限流**：`RequestBudget.Channel.ATTACHMENT`，每窗口 4 次，**独立桶**（装配件不吃换弹/瞄准的
     子弹；被断开/停服时由既有钩子清理）。
  4. **API 自己**：`AttachmentInstall` 重查一遍解析出的栈（是枪 / 是已知配件 / 合这个槽 / 槽是空的 /
     背包放得下）并是唯一改栈的地方。网络层不做第二套判定。
- **决策 4（反馈走现有 overlay，不新增 S2C）**：过了门控与形状检查的请求各回一条
  `ServerPlayer#sendOverlayMessage`（`g2xmc.attachment.<reply>`，两种语言都有；有单测枚举
  `Reply.values()` 逐个查 key）。`DENIED` / `THROTTLED` / `MALFORMED` **静默**：回它们就等于让被刷或
  无权的客户端命令服务端发包，正是限流要挡的事。`Reply` 是独立枚举、`Reply.of(Outcome)` 是**穷尽
  switch**，所以 API 加一个新 `Outcome` 是编译错误而不是静默折成"失败"。
- **决策 5（战斗武器槽按副本解析 + 显式写回）**：`WeaponLoadout` 是不可变 record，`get()` 返回的却是
  它内部持有的**活** `ItemStack`。就地改它"碰巧"能持久化（record 只是不复用引用，不冻结元素），
  但这依赖"元素恰好是活栈"这个实现细节。所以 LOADOUT 来源在 `weaponAt` 里 `.copy()`，成功后
  `profile.loadout = profile.loadout.with(slot, gun)` 提交、再 `CombatSyncPayload.send` 重发
  （HUD 从战斗快照渲染）。背包槽仍就地改，由 `containerMenu.broadcastChanges()` 同步。
  两处都只在 `Reply.changed()` 之后发生，拒绝不可能产生报文。
- **决策 6（合并 #64 的新 Outcome）**：`087e4a0` 给 `AttachmentInstall.Outcome` 加了
  `MODIFIED_ATTACHMENT`（非默认组件的配件拒绝安装，D92 修订一）。本轮补 `Reply.MODIFIED_ATTACHMENT`
  + 映射 + 两种语言文案，并加一条 GameTest 从**网络层**（服务端解析 → API → 回复）验证它，
  避免"#64 的拒绝在网络层被折成 unknown 或被装上"。这条拒绝是**会回报**的（不是静默三类之一），
  因为玩家需要知道配件为什么没装上。
- **落点**：新增 `src/main/java/dev/g2xmc/attachment/AttachmentNetwork.java`（两个 payload +
  `WeaponSource` + `Reply` + 门控 + 自解析 + 写回）、`AttachmentNetworkGameTest.java`
  （10 条 GameTest）、`src/test/java/dev/g2xmc/AttachmentIntentCodecTest.java`（13 条单测）；
  改 `AttachmentSlot`（显式线码 + `byCode`）、`RequestBudget`（新 `Channel.ATTACHMENT` + 单测）、
  `G2xmc`（`AttachmentNetwork.init()`）、`fabric.mod.json`（登记 GameTest 类）、两种语言。
  **没有新依赖、没有版本变更、没有 Mixin、没有 client-only 类**。
- **测试**：`build` **292 单测 / 36 个测试类**，0 失败 0 跳过（main 278 + 14）；
  `runGameTest` **`All 214 required tests passed`**（main 204 + 10）。新增覆盖：包 round-trip 与固定
  长度（4/3 字节）、截断包解码抛错、所有越界/未知 code、枪槽与配件槽同一格、线码稳定性、
  每个 `Reply` 都有两种语言、静默三类恰好是 `DENIED/THROTTLED/MALFORMED`、GameTest 类已登记；
  GameTest 侧：背包枪 + 背包配件由服务端解析并只消耗一个、战斗武器槽写回后仍保有弹匣、卸下回到
  裸枪基线且配件回包、伪造枪位/配件位被拒且不消耗、错槽被拒、七个越界包全部 malformed 且不花额度、
  默认关闭且普通玩家永远进不来、刷 4 次后第 5 次 THROTTLED 且不写报文、带自定义组件的配件报
  `MODIFIED_ATTACHMENT`。
- **反向验证（改坏 → 精确失败 → 恢复，三条同时拆、一次跑出）**：
  1. 拆掉门控 → `an unset property must refuse the install intent: expected DENIED, got INSTALLED on tick 0`；
  2. 拆掉 LOADOUT 写回 → `the profile must keep the mounted part, holds Optional.empty on tick 0`；
  3. 把 `MODIFIED_ATTACHMENT` 误映射成 `UNKNOWN_ATTACHMENT` →
     `a part with a component of its own must be refused, not mounted: expected MODIFIED_ATTACHMENT, got UNKNOWN_ATTACHMENT on tick 0`。
  三条合起来报 `3 required tests failed`；恢复后重跑 `build` 292/292、`runGameTest` 214/214 全绿。
  第 2 条只有配合「决策 5 的副本解析」才成立——这也是本轮把 `weaponAt` 改成 `.copy()` 的原因：
  否则写回无法被任何测试区分。
- **DEFERRED / 未验证**：
  1. **UI/屏幕/键位**：没有。安装界面与 HUD 图标/tooltip 镜像属后续切片；
  2. **获取途径**：配方、掉落、商店都没有，`/g2 attachment` 仍是 operator 唯一的手动入口；
  3. **真实客户端发包路径**：本切片不含客户端发送代码，包目前只由测试（以及后续 UI）触发；
  4. **实机 / 专服 / 多人 / 画面**：全部 **NOT RUN**。GameTest 跑在专用服务端 + mock 连接上，
     不构成真实客户端或多人同步的 PASS；
  5. **`RequestBudget` 的跨维度/跨世界清理**沿用既有钩子，未针对配件单独加压测试。
- **编号说明**：D91 已由 #67 落地（S3 槽位写计数），本条按 D93 落地；D89/D90/D92 不变。

---

## D94 — S5 噪音事件模型与可插拔 NoiseModel

- **日期**：2026-12-13
- **背景**：S4（D89）的消音器只在**调用点**把响度预先乘掉
  （`Hitscan.fire(..., mc.noise() * attachments.noiseMultiplier(), ...)`），事件本身在总线上不可见：
  没人能说清「这一枪的基础响度是多少、因子是多少」。而 `NoiseBus.radius(loudness, kind)` 是一段写死的
  `switch` 占位模型——没有上限、没有替换点，也没有地方能断言「换弹与枪声的差别」。S5-1 只做**事件 + 模型**
  这一层：枪声/换弹/爆炸统一走同一个事件，S4 的消音器接到同一模型上，补事件级测试。
  **不改 AI 目标规则、不改任何声音资源、不加可视化界面**（那是后续切片）。
  D89 写 `Attachments` 时已经预告了这一步（0.35 的因子刻意不压到 0，因为「让消音器什么都不发」会在
  S5 换上真模型时把事件悄悄删掉）。
- **决策 1（事件是输入，模型是结果）**：新增 `NoiseEvent` record，字段就是发射方知道的四类事实：
  `kind`（`NoiseKind`）、`position`（`Vec3`）、`dimension`（`Identifier`，不是 `ServerLevel` 引用，
  这样一条快照可以描述任何维度而不持有世界）、`source`（`Optional<UUID>`，环境噪音为空）、
  `baseLoudness`（发射方自己的响度，`>= 0`）、`multiplier`（枪口配件因子，无配件时**恰好** `1.0`）。
  发射点不计算半径、也不认识半径；`NoiseBus.emit(level, event)` 解析后把 `NoiseSnapshot`
  （事件 + 最终响度 + 最终半径）留作**消费者读的唯一值**：`/g2 noise` 打印它，AI 目标读它的 `radius()`。
  `NoiseBus.resolve(event)` 与总线状态无关（只读模型、不写状态），所以模型算术不需要世界就能断言，
  而「一次动作只发一条事件」也就成了对总线的观察，而不是对常量表的复述。
- **决策 2（基础响度与乘数分开，不预乘）**：`baseLoudness` 与 `multiplier` 是两个字段，由模型相乘。
  理由：预乘之后模型与调试读数都无法区分「这把枪本来安静」和「这一枪被消音」；而且因子一旦为 0 就会把
  事件**静默删除**（0 半径），而不是「更轻」。分开之后 S4 的消音器对 S5 是**可见的**，
  且 `x * 1.0` 在 IEEE-754 下是精确的，所以「没装消音器」是逐位相同的结论，不是近似。
- **决策 3（非法值拒绝，不 clamp；上限在模型侧）**：`NoiseEvent` 的规范构造器逐字段校验——
  `kind`/`position`/`dimension`/`source` 非空（没有来源是 `Optional.empty()`，不是 `null`）、
  位置三个分量有限、`baseLoudness` 有限且 `>= 0`、`multiplier` 落在 `(0, 1]`：
  因子 0 被拒（会删掉事件而不是压低它），因子 > 1 被拒（配件不得放大噪音，D89 的口径）。
  这样坏调用点在**发射点**就炸，而不是产出一个没人能解释的 0 半径事件。
  唯一**必须由模型而不是调用方兜**的边界是半径上限：合法但荒谬的响度（数据包或未来技能写 `1e308`）
  仍必须得到有限半径——见决策 5。
- **决策 4（`NoiseModel` 的边界：纯、有界、完备）**：接口只有 `loudness(event)` 与 `radius(event)`，
  三条契约写进接口注释并被测试钉住：
  1. **纯**：不访问世界、不持有静态状态、不修改事件，所以模型可以被手搓的事件反复调用，
     也可以在一次发射里被调用两次；
  2. **有界**：两个结果都必须有限且 `>= 0`；违反者由 `NoiseSnapshot` 的构造器抛 `IllegalArgumentException`
     并**点名** `loudness`/`radius`（不吞异常、不悄悄折成 0——一个 `NaN` 半径会决定谁听见枪声）；
  3. **完备**：每个 `NoiseKind` 都必须有规则，没有 `default -> 0`；`WeightedNoiseModel` 构造时缺任何
     一个 kind 的权重都直接拒绝，所以新增 kind 是一次**有意的决定**，不会继承一个 0 权重。
- **决策 5（默认模型保留占位数值，逐位不变；新增一个上限）**：`WeightedNoiseModel`：
  `loudness = baseLoudness x multiplier`，`radius = min(MAX_RADIUS, loudness x weight(kind) x 8)`。
  权重是构造参数，`DEFAULT` = FIRE 1.4 / RELOAD 0.6 / MOVE 0.5 / BLOCK 0.8 / SKILL 1.0 / HURT 0.7 /
  EXPLOSION 2.5。与 S4 之前逐位一致的数字：手枪（`noise = 1.0`）仍是 **11.2 格**、换弹（`0.5`）**2.4 格**、
  技能 `1.0` **8 格**、最响技能 `1.4` **11.2 格**——S5 进场**没有**顺手重平衡任何东西。
  新数字只有 `EXPLOSION`：占位模型里根本没有它（S5 之前没有爆炸发噪音）。
  新增 `MAX_RADIUS = 128`：占位模型只有 `Math.max(0.0, ...)`、没有上限，而无限半径等于
  「整层所有尸变体都听见」；`Math.min` 同时把无限乘积折到上限。128 远高于任何作者值（最响的爆炸是 20）。
  模型是**可替换**的（`NoiseBus.setModel` 返回被替换的那个，`clear()` 恢复出厂模型），
  所以后续平衡、或测试里「全部响一倍」的模型，都不需要改任何调用点。
- **决策 6（枪声：走消音器，并且经过事件而不是调用点）**：`WeaponActions.shoot` 把基础响度
  `mc.noise()` 与因子 `attachments.noiseMultiplier()` **分别**交给 `Hitscan.fire(...)`，后者发
  `NoiseEvent.ofPlayer(player, FIRE, noise, noiseMultiplier)`。伤害、射程、穿甲、腰射/瞄准散布都不看因子。
  `Hitscan.fire` 保留不带因子的重载（内部用 `MAX_MULTIPLIER`），因此 `SliceGameTest` 的两处既有调用一行未改。
  S4 在 `AttachmentGameTest` 里的那条断言随口径改成「基础值不变 + 因子是消音器的 + 半径按因子缩小」，
  而不是「总线收到的 loudness 已经是乘过的」。
- **决策 7（换弹**不受**消音器影响——本期明确 DEFERRED）**：
  `NoiseEvent.ofPlayer(player, RELOAD, 0.5)`，因子恒为 `1.0`：消音器压的是枪声的报告，不是弹匣入位。
  「换弹该不该被消音器影响」是需要音频/隐身玩法口径的决定，不在本切片；所以它被写成**行为**而不只是注释：
  两条 GameTest 断言「受消音枪的换弹因子仍是 1.0」与「受消音与裸枪的换弹半径相同」。
- **决策 8（爆炸：新增事件，本期唯一故意的 AI 可观察增量）**：新增 `NoiseKind.EXPLOSION` 与共享锚点
  `NoiseEvent.EXPLOSION_BASE_LOUDNESS = 1.0`（x 权重 2.5 x 8 = **20 格**）。
  两个发射点：`DangerZones` 的 slam 结算（来源 = `zone.caster()`，位置 = zone 中心）与
  `NecromorphEntity` 的 BOMBER 自爆（来源 = 该实体）。**这两处在 S5 之前不产生任何噪音**，
  现在会在 20 格内把 `g2_infected` 的目标改到「半径内最近的活着的玩家」——这是本期**唯一**会改变
  AI 行为的地方，写在这里而不是留给下一个人去发现。枪声/换弹/近战/技能的事件参数逐位不变，
  所以「本来会被惊动的」一个都没有变多。两个爆炸共用同一个锚点常量，避免两处漂移。
- **决策 9（无来源的调用点也走同一个模型，没有旁路）**：保留
  `NoiseBus.emit(level, position, kind, loudness)` 重载（内部构造因子 `1.0`、来源为空的完整事件），
  给不关心归属的调用点用。本轮把 `QuickMelee` 与 `SkillExecutor` 的四处
  `emit(level, player.position(), kind, x)` 换成 `NoiseEvent.ofPlayer(...)`：位置仍是 `player.position()`、
  响度不变，**只是记录多了 `source`**。
- **决策 10（生命周期沿用 D34）**：模型与最近快照都是**服务端级静态量**，由 `ServerState.reset` 调
  `NoiseBus.clear()` 一起丢弃——**包括模型**，所以测试装进去的自定义模型不会漏进下一个世界或下一条测试；
  单个玩家断线**不**清（这是一条服务器级记录，不是按玩家状态，D34 的既有口径）。
- **落点**（11 改 + 6 新）：新增 `src/main/java/dev/g2xmc/noise/NoiseEvent.java`、`NoiseModel.java`、
  `NoiseSnapshot.java`、`WeightedNoiseModel.java`、`NoiseGameTest.java`（6 条 GameTest）、
  `src/test/java/dev/g2xmc/NoiseModelTest.java`（15 条单测）；改 `NoiseBus`（事件入口 + `resolve` +
  `model()`/`setModel`/`last()`/`lastLoudness()`，删掉 `radius(loudness, kind)`）、`NoiseKind`
  （新 `EXPLOSION` + 逐值注释）、`Hitscan`、`WeaponActions`、`QuickMelee`、`SkillExecutor`、`DangerZones`、
  `NecromorphEntity`、`G2Commands`（`/g2 noise` 改为打印整个快照）、`AttachmentGameTest`
  （S4 断言按新口径改写）、`fabric.mod.json`（登记 `NoiseGameTest`）。
  **没有新依赖、没有版本变更、没有新增 Mixin、没有 client-only 类。**
- **测试**：`build` **319 单测**（main 304 + 15），`runGameTest` **`All 227 required tests passed`**
  （main 221 + 6）。新增 GameTest：真实开枪只发**一条** FIRE（基础响度/因子 1.0/来源/维度/位置逐项断言，
  半径等于占位的 11.2）、受消音枪只改**同一条事件**的因子（基础值不动、半径 3.92 < 11.2）、
  真实换弹只发一条 RELOAD 且因子恒 1.0（裸枪与受消音枪半径相同）、真实 slam 在结算前一 tick
  **没有**噪音记录而结算后**恰好**一条 EXPLOSION（来源 = caster、位置 = 中心、半径 20）、
  BOMBER 自爆一条 EXPLOSION（来源 = 该实体）、快照不被后续发射改写且只有 `clear()` 才丢。
  单测侧补：占位数值逐位复现、每个 kind 都有正权重且爆炸最响、因子只乘一次且 `x1.0` 精确、
  事件字段与环境事件无来源、模型可替换并恢复、`clear()` 恢复出厂模型、非法事件被拒、违反契约的模型
  （`NaN` 半径）被拒并点名、荒谬响度撞上限、权重表缺 kind 被拒、快照是值，以及
  **`fabric-gametest` 登记检查**——原因是本轮第一次 `runGameTest` 报了一个「全绿」的套件，
  里面**一条**噪音测试都没跑（新类没登记进入口点）。这条单测就是那次教训的产物。
- **反向验证（改坏 → 确认精确失败 → 恢复；每次只拆一处）**：
  1. **枪声乘数**：把 `Hitscan` 的事件改回预乘（`noise * noiseMultiplier`，即 S4 的调用点写法）→
     `2 required tests failed`：
     `g2xmc:attachment_game_test_the_suppressor_lowers_the_noise_of_areal_shot: the suppressor must not rewrite the weapon's own loudness, got 0.35 on tick 0`
     与 `g2xmc:noise_game_test_the_suppressor_lowers_only_the_shot_event: the suppressor must not rewrite the weapon's loudness, carried 0.35 on tick 0`；
  2. **换弹 emit**：删掉 `WeaponActions.reload` 里的 `NoiseBus.emit` → `2 required tests failed`：
     `g2xmc:noise_game_test_the_snapshot_outlives_the_action_until_the_reset: the bus must report the latest emission on tick 0`
     与 `g2xmc:noise_game_test_a_real_reload_emits_one_unsuppressed_event: one reload must emit exactly one noise event, emitted 0 on tick 0`；
  3. **爆炸 emit**：删掉 `DangerZones` 结算处的 EXPLOSION 事件 → `1 required tests failed`：
     `g2xmc:noise_game_test_a_real_explosion_emits_one_explosion_event: one strike must emit exactly one noise event, emitted 0 on tick 0`。
  三处恢复后 `git status`/`git diff --stat` 与反向前逐字一致（11 文件 +248/−61、6 个新增文件），
  随后重跑完整 `build` 319/319 与 `runGameTest` 227/227 全绿。
- **DEFERRED（明确不做，不在本切片范围内）**：
  1. **换弹不受消音器**：见决策 7，留给后续隐身/音频口径；
  2. **Creeper 引信爆炸未接**：原版苦力怕的爆炸**没有**经过 `NoiseBus`，本轮只接了本模组的 BOMBER 自爆
     与 slam。要让原版爆炸发噪音需要原版爆炸/引信侧的钩子（并与 #48 的引信测试对齐），属独立切片；
  3. **声音/音量**：本轮不改任何 sound event——消音器只改 AI 可听半径与调试读数，「听起来更小」不在本期
     （音频资源归 S10/美术线）；
  4. **`BLOCK` / `HURT`**：两个 kind 仍没有发射点（权重保留，因为权重表必须完整）；
  5. **可视化**：除既有的 `ParticleTypes.NOTE` 调试粒子（每 4 game tick）外没有新的可视化，
     没有噪音指示 HUD、没有半径调试渲染。
- **未验证 / 不声称（全部 NOT RUN）**：
  1. **实机 / 画面**：`/g2 noise` 的新文案、NOTE 粒子、AI 是否真的走向噪音，全部只有无头证据；
  2. **专服 / 多人**：目标选择与最近快照都是服务器级静态量；「一个人的枪声惊动另一个人的尸变体」是
     既有行为，但本轮没有实机或真实连接验证；
  3. **AI 目标规则本身**：GameTest 只断言事件与半径（输入），「谁被重新指向」需要活体 AI 行为，没有跑；
  4. **数值平衡**：`EXPLOSION_BASE_LOUDNESS = 1.0`、权重 2.5、上限 128 都是作者锚点（原作表没有 noise 列），
     未做玩法平衡验证；
  5. GameTest 跑在专用服务端上，**不构成实机 PASS**。
- **编号说明**：D91=#67、D92=S4-4a、D93=S4-4b-1 均已占用，本条按 D94 落地（Draft PR **#69**，
  分支 `feat/20261213-s5-noise-model`，基线 `3290503`）；索引行与正文标题同步。
- **更正（2026-12-14，见 D95；正文不改）**：上面决策 8 里「20 格内把 `g2_infected` 的目标改到
  最近的活着的玩家」是**当时的事实描述错误**——重定向循环读的标签是 `g2_infected`，而本项目任何实体都
  只带 `Necromorphs.TAG = "g2_necromorph"`，所以那一行代码**从来没有匹配到任何 Mob**：事件、快照、
  `/g2 noise`、半径都是真的，**目标响应是零**。因此本条「唯一故意的 AI 可观察增量」在 `1ca95b1` 上
  **并不成立**，由 **D95** 修正目标侧后它才成立。本条的其余决策（1–7、9–10）与数值不受影响，
  索引行状态已同步；原文保留为历史证据。

## D95 — 噪音目标侧的尸变体判定与最近玩家口径（D94 更正）

- **日期**：2026-12-14
- **背景**：S5-1（#69，`1ca95b1`）合入后，云端独立二审给出 **P2**：`NoiseBus.emit` 的重定向循环用
  `mob.entityTags().contains("g2_infected")` 过滤，而正常生成/转化的尸变体带的是
  `Necromorphs.TAG = "g2_necromorph"`（`Necromorphs.init` 打的标签）。`g2_infected` 在整个仓库里
  **只有这一行**在读、没有任何地方写，于是「爆炸事件已发出」**不等于**「尸变体会响应」——
  D94 决策 8 声称的 AI 可观察增量实际上没有发生。同一处最近玩家筛选也没有排除倒地玩家（D83 之后
  仍然缺这条）。本条只修目标筛选，不改事件模型、权重、半径、发射点。
- **决策 1（统一尸变体判定用 `mob instanceof NecromorphMob`，不用标签）**：
  `NecromorphMob` 是项目既有的**类型级**唯一谓词——生成上限计数（`NecromorphSpawner`、
  `NecromorphSpawnerBlockEntity`）、转化守卫与附近上限（`NecromorphConversion`）、
  `/g2` 清理（`G2Events`）、以及多条既有 GameTest 全都用它。五个身体类型
  （`NecromorphEntity` / `NecromorphSkeleton` / `NecromorphSpider` / `NecromorphCreeper` /
  `NecromorphEnderman`）都 `implements NecromorphMob`，所以正常生成、转化、精英、Boss、变种
  **一次性全覆盖**，不需要第二张清单跟着漂移。
  **为什么不选 `Necromorphs.TAG`**：标签是运行期字符串，写错不会编译失败——本条的缺陷本身就是
  「字符串标签写错、编译器与既有测试都看不见」。`Necromorphs.init` 仍然打
  `g2_necromorph` / `g2_variant:*` / `g2_elite` / `g2_boss` 标签（变体解析与 `BossBars` 还在用），
  但「谁听噪音」不再依赖字符串。
- **决策 2（保留旧目标规则：方盒 + 离怪最近）**：目标集合仍是**以事件为中心**的
  `2r × r × 2r` 方盒（爆炸 20 格 → **40×20×40**，不是球形），盒内每只尸变体仍挑
  **以该 Mob 为中心、`radius` 内最近**的存活玩家——**不是**以爆炸点最近。
  这两条是 S5 之前的行为，D94 已声明「不改 AI 目标规则」；把它们改成球形或「离爆炸点最近」
  会同时改掉枪声/换弹的既有行为，属于**新设计**（见 DEFERRED），不在本条。
  方盒只是粗筛，真正的距离判据是玩家与 **Mob** 之间的球（`distanceToSqr(mob) <= r²`）。
- **决策 3（倒地玩家排除走 `Necromorphs.canAttack`）**：最近玩家筛选在 `Player::isAlive` 之后加
  `Necromorphs::canAttack`，与 `Necromorphs.addTargets` 里 `TargetingConditions` 用的是同一个谓词，
  所以「AI 不会吃的目标」与「噪音不会指的目标」不会漂移（D83）。
  **为什么不能只靠 `Mob.setTarget` 兜**：26.2 的 `Mob.setTarget`（`.dev-sources/minecraft/common/
  net/minecraft/world/entity/Mob.java:249-251`）会走 `asValidTarget`（同文件 `237-243`），把
  创造/旁观/`!canAttack`（含倒地）的玩家**静默丢掉**。如果循环先选中倒地者，`setTarget` 什么也不写，
  这只 Mob 就**一个目标都没有**，哪怕旁边还站着可攻击的玩家——噪音被丢掉一半。
  反向验证 2 正是这个现象（`targeted null`）。
- **决策 4（事件记录 ≠ 目标响应）**：`NoiseBus.last()` / `/g2 noise` 只能证明「事件发了、模型算了」，
  不能证明「有身体响应」。任何关于目标响应的声明都必须断言 Mob 的**实际目标**
  （测试里是 `getTargetUnchecked()`，实机看行为），并且夹具里的玩家必须**真的可被选为目标**——
  创建/旁观玩家会被 `Mob.setTarget` 丢掉，用它们做夹具会得到**假绿**。本条的两条 GameTest 因此
  自己注册 SURVIVAL 玩家，并用 `mob.canAttack(player)` 当前置断言。
- **决策 5（N-4 实机判据，给测试组）**：证明「离怪最近而不是离爆炸最近」的实机做法是——
  把一只**正常生成**的尸变体放在与爆炸点**同层**、且在 `40×20×40` 盒内；放两名玩家，
  一名**离爆炸更近**、一名**离怪更近**；触发爆炸（`DangerZones` slam 结算或 BOMBER 自爆）后
  **断言实际目标 = 离怪更近者**。
  - **不要**用「怪物有没有走到那条玩家身边」当证据：寻路、视线、地形、AI 冷却都会影响结果，
    而且两种规则（离爆炸/离怪）都可能走到同一个人身边，区分不了。
  - **不要**用「事件/快照/半径对不对」代替：那正是本条修掉的假证据。
  - 真正的**球形听觉**或**以爆炸点为中心**的规则要单独立设计与决策（属 S6 听觉状态机），
    不在本条的「顺手改」范围。
- **落点**（2 改 + 0 新）：`noise/NoiseBus.java`（类型过滤换成 `instanceof NecromorphMob`、
  最近玩家加 `Necromorphs::canAttack`、类注释写清谁听、盒形与距离口径）、
  `noise/NoiseGameTest.java`（+2 条 GameTest、+夹具 `survivalPlayer` / `parkForeignPlayers`）。
  **没有新依赖、没有版本变更、没有 Mixin、没有 client-only 类、没有改事件/模型/权重/半径/发射点。**
- **测试**（JDK 25，本机 `.wt/noise-targets`，head `fcf42e3`）：`cleanTest build --console=plain`
  **319 单测 / 38 类**，0 失败 0 错误 0 跳过（与 main `010b7a4` 相同，本条不加单测）；
  `runGameTest --console=plain` **`All 229 required tests passed`**（`229 GAME TESTS COMPLETE`，
  main 的 227 + 本条 2）。`fcf42e3` 的 CI **5/5 全绿**（`build` / `gametest` / `Analyze Java` /
  `CodeQL` / `python-tools`，`build` 与 `gametest` 两个 job 均为 `success`）。
  新增：**离怪最近**（正常生成路径 `NecromorphSpawner.spawn` 生成尸变体，同一盒内另放普通僵尸；
  A 站在爆炸点上、离怪 6 格，B 离爆炸 10 格、离怪 4 格；断言目标 = B、事件半径仍 20、
  普通僵尸目标不动）与**倒地排除**（倒地者离怪 2 格、站立者 8 格；断言噪音跳过倒地者落到站立者，
  并保留「站立时两人都可攻击」的对照）。
  **夹具约束**（写进测试注释）：`makeMockServerPlayerInLevel()` 恒报 CREATIVE，
  而 `Mob.setTarget` / `canBeSeenAsEnemy` 会丢掉创造玩家，所以两条用例通过 `placeNewPlayer`
  自建 SURVIVAL 玩家，把别的用例遗留的 mock 玩家停在 y=250（只改 y，不加载区块）。
- **head 变更（2026-12-14，本条记录之后）**：上面整段是在 PR head **`fcf42e3`** 上实测的；其后分支
  又进了一个 **`3f4bd4d`**（`fix: clean up the noise targeting fixtures and correct the retarget
  comment`），它才是**现在的 head**。该提交只做夹具与注释整理：仍是那 **2 个文件**
  （`NoiseBus.java` / `NoiseGameTest.java`）、仍是 `instanceof NecromorphMob` +
  `Necromorphs::canAttack` + `2r × r × 2r` 方盒 + 离怪最近、仍是 **8 条 `@GameTest`**（6 既有 +
  本条 2，方法名逐字一致）、三条反向验证引用的断言文案逐字未变；只多了一个 `dropPlayers` 辅助。
  所以 **319 / 229 是 `fcf42e3` 上的实测值，没有在本机对 `3f4bd4d` 复跑**。不过 `3f4bd4d` 的 CI
  随后已 **5/5 全绿**（`build` / `gametest` / `Analyze Java` / `CodeQL` / `python-tools`），
  即该 head 上编译与两套测试都通过；**具体条数仍以 `fcf42e3` 的实测 319/229 为准**
  （没有从 CI 日志里取数，不用它替代实测计数）。
- **最终 head = `6b53a2e`（2026-12-14）**：在该 head 上复跑 `build` 319/38、`runGameTest` 229/229、
  CI 5/5；`3f4bd4d`/`6b53a2e` 只做夹具清理与注释修正，不改变过滤/盒形/离怪最近规则。
- **反向验证（改坏 → 确认精确失败 → 恢复；每次只拆一处）**：
  1. **把类型过滤改回 `g2_infected`**（即原缺陷）→ `2 required tests failed`：
     `g2xmc:noise_game_test_an_explosion_retargets_the_necromorph_nearest_to_the_mob: the player nearest to the mob must be the noise target, was null on tick 0`
     与 `g2xmc:noise_game_test_a_downed_player_is_never_the_chosen_noise_target: the noise must fall through to the next attackable player, targeted null on tick 0`；
  2. **删掉 `.filter(Necromorphs::canAttack)`** → `1 required tests failed`：
     `g2xmc:noise_game_test_a_downed_player_is_never_the_chosen_noise_target: the noise must fall through to the next attackable player, targeted null on tick 0`；
  3. **完全去掉类型过滤**（`mob -> mob.isAlive()`，用来证明「普通僵尸」那条对照不是摆设）→
     `1 required tests failed`：
     `g2xmc:noise_game_test_an_explosion_retargets_the_necromorph_nearest_to_the_mob: a plain zombie is not a necromorph, its target must not move, was ServerPlayer['noise-target-player'/5, l='ServerLevel[Test Level]', x=..., y=-55.00, z=...] on tick 0`。
  三处恢复后重跑：`build` 319/319、`runGameTest` 229/229 全绿，`git status` 干净，
  分支只含上述 2 个文件。**注意反向验证 2 的第一次尝试（只放一个倒地玩家）是绿的**——
  因为 `Mob.asValidTarget` 已经不肯把倒地者写进目标，那次「证明」什么也不算；
  改成「倒地者更近 + 站立者更远」之后才精确失败。这条经验写进决策 4。
- **DEFERRED（明确不做）**：
  1. **球形听觉 / 以爆炸点为中心**：见决策 5，属 S6 的听觉状态机，另立决策；
  2. **旁观/创造玩家过滤**：本条只收口 D83 的倒地；创造/旁观仍由 `Mob.asValidTarget` 兜，
     要显式排除再说（多人服里创造玩家会不会「吸引」尸变体是玩法问题，不是缺陷）；
  3. **`NoiseBus` 事件历史/分桶/可视化**：D94 的 DEFERRED 清单不变；
  4. **Creeper 引信爆炸接 `NoiseBus`**：仍不做（原版苦力怕爆炸不经总线）。
- **未验证 / 不声称（全部 NOT RUN）**：
  1. **实机 / 画面**：`/g2 noise` 文案、NOTE 粒子、AI **是否真的走向**目标——GameTest 断言的是
     「目标被写成谁」，不是寻路/视线/实际追击；
  2. **专服 / 多人**：目标筛选与最近快照仍是服务器级静态量，没有真实连接验证；
  3. **数值平衡**：本条没改任何数值（半径/权重/上限逐位不变），因此也没有新的平衡结论；
  4. GameTest 跑在专用服务端上，**不构成实机 PASS**；N-4 的实机判据见决策 5，由测试组执行。
- **编号说明**：D91=#67、D92=S4-4a、D93=S4-4b-1、D94=#69 均已占用，本条按 **D95** 落地
  （Draft PR **#73**，分支 `fix/20261214-noise-targets`，基线 main `010b7a4`，head `3f4bd4d`，
  实测 head `fcf42e3`）；索引行与正文标题同步。**新编号从 D96 起。**

## D96 — S5-2 苦力怕引信噪音与有界历史

- **日期**：2026-12-14
- **背景**：S5 系列有三处自己写下的缺口。D94 的 DEFERRED 列了两条——「换弹不受消音器」与
  「**Creeper 引信爆炸未接**」；D95 的 DEFERRED 又重述了「`NoiseBus` 事件历史/分桶/可视化」
  与同一条 Creeper 缺口。这三条不是新需求，是 S5-1/S5-1 更正留下的已知未完成项，本条把它们收口
  （其中可视化**不**收口，见 DEFERRED）。
  **为什么 Creeper 是个真缺口而不是遗漏**：被转化的苦力怕由
  `NecromorphVariants.typeFor(CREEPER)` → `G2Entities.NECROMORPH_CREEPER` 产生，是
  `NecromorphCreeper`（`extends Creeper`）。它扩散靠**原版引信**，从不经过
  `NecromorphEntity#die`，而 S5-1 接的两个爆炸点正是「slam 结算」与「`NecromorphEntity` 的
  BOMBER 自杀」。于是地图上最响的东西恰好是噪音框架**看不见**的那一个。
  本切片**只做服务端**：不做 HUD、不做半径渲染、不做任何可视化——可视化已交给云端工作组
  （PR **#75**），本条**不碰**那条线，也不把它的产物算进本切片的测试数。
- **决策 1（注入点选 `Creeper#explodeCreeper` 的 `HEAD`，不选 `Level#explode`）**：
  26.2 的 `Creeper` **没有**可用的钩子：Fabric API 没有爆炸回调，引信在 `Creeper#tick` 内部推进，
  引爆是 **private** 的 `explodeCreeper()`。签名在已解析的 26.2 jar 上用 `javap` 逐字核对：
  `private void explodeCreeper();`（描述符 `()V`），全类**只有这一个**同名方法，
  调用点也**只有一处**（`Creeper#tick` 里 `swell >= maxSwell` 之后），方法体本身在
  `level() instanceof ServerLevel` 不成立时是空操作。目标唯一，所以注入点无歧义。
  `ServerLevel#explode` 是 public、看起来更「稳」，但**否决**了它：它是**全游戏所有爆炸**的漏斗，
  要在里面认出一种实体就得对每一发爆炸做 `instanceof` 过滤，而过滤器错一个类型判断就会把
  无关爆炸**静默**算到苦力怕头上——正是 D95 刚修过的那类「字符串/判据错了但没人看得见」的缺陷。
  `explodeCreeper` 体内「这是谁的爆炸」的答案是 `this`，**不需要过滤**。
  选 `HEAD` 而不是 `TAIL`：`HEAD` 在 `dead = true` 与 `discard()` **之前**跑，实体还是世界的正常成员，
  `NoiseBus.emit` 枚举它时不会碰到一个已被移除的实体；而且位置还没被本 tick 的移动改过。
  `@Mixin` 类**不 `@Shadow` 任何原版字段**：钩子只读公开 API（`level()`、`position()`、
  `getUUID()`）和自己类上的一个标志，26.2 内部字段改名不会连带打断它。
- **决策 2（来源 = 该实体 UUID，位置 = 实体位置，一次爆炸一条）**：事件是
  `NoiseEvent.of(level, EXPLOSION, creeper.position(), Optional.of(creeper.getUUID()), …)`，
  响度复用 D94 的共享锚点 `EXPLOSION_BASE_LOUDNESS = 1.0`（权重 2.5 × 8 = **20 格**），
  因子 `MAX_MULTIPLIER = 1.0`（没有配件能作用于引信）。三个爆炸发射点共用同一锚点，因此
  「slam / BOMBER / 引信」不会各自漂移出不同的半径。
  **「一次」是声明而不是假设**：`NecromorphCreeper#claimFuseNoise()` 第二次调用返回 `false`。
  引信路径今天靠构造只走到钩子一次（出去的路上 `discard()` 了实体），但「靠构造」是测试
  **证明不了**的东西，「一个标志」才证得了；同一实体的第二次 EXPLOSION 会变成一次 20 格重定向
  的重复计费。
- **决策 3（作用域：只有 `ServerLevel` + `NecromorphCreeper`，原版苦力怕静默）**：
  `NecromorphCreeper` 判定在最前面，普通 `Creeper` 立刻返回；`instanceof ServerLevel` 让钩子在
  **物理客户端**上完全惰性（客户端的 `Creeper#tick` 跑在 `ClientLevel` 上）。单人世界的逻辑服务端
  与物理客户端**同 JVM 不同 level**，所以噪音只由权威侧发一次，不会双发。
  因为要覆盖「单人世界里逻辑服务端跑在客户端里」，`CreeperMixin` 注册在
  **common** 配置（`g2xmc.common.mixins.json` 的 `mixins` 数组）而不是 server-only 配置——
  与 `FoodDataMixin`/`InventoryMixin` 同一条理由。`defaultRequire: 1` 让目标找不到时**编译期/启动期**
  就失败，而不是悄悄不注入（本仓库有过「未注册的 mixin 编译通过、功能静默消失」的先例，所以
  `MixinEnvironmentTest` 里加了一条专门的登记守卫）。
  **不与既有发射点重复**：`DangerZones` 的 slam 只在 zone 结算时发，`NecromorphEntity#die` 只对
  `Variant.BOMBER` 的**僵尸系**尸变体发；`NecromorphCreeper` 既不是 slam zone 也不是
  `NecromorphEntity`，三条路没有交集。不走引信、被玩家直接打死的 `NecromorphCreeper`
  **不爆炸也不发噪音**——这本来就是原版苦力怕的语义，不是本条新增的行为。
- **决策 4（事件历史：有界 32 条、FIFO、只读副本、`clear()` 一并清空）**：
  `NoiseBus` 新增 `HISTORY_LIMIT = 32`、一个内部 `Deque<HistoryEntry>` 与
  `history()`。条目是 `NoiseBus.HistoryEntry(sequence, gameTime, snapshot)`：
  `sequence` 是单调计数器（`clear()` 归零），`gameTime` 是发射时的 `level.getGameTime()`。
  **两个时间都要**：`sequence` 是**顺序**的唯一可靠来源（GameTest 的 level `gameTime` 是冻结的，
  同一测试里的两次发射用 tick 分不开），`gameTime` 是操作者拿日志对时用的。
  **为什么有界**：这是调试读数，不是日志；无界的静态表会随服务器年龄增长，且违反 D34
  「每张静态表都要有终止状态」。**为什么 FIFO 而不是「留最响的」**：历史回答的是
  「刚才按顺序发生了什么」，一条紧跟爆炸之后的安静换弹不该被挤掉。
  `history()` 返回 `List.copyOf(...)`——**副本**，调用者走着走着不会有新发射插进来，
  也不会拿到可变内部表。
  `clear()` 的返回值口径**从「有记录返回 1」改成「返回丢掉的条数」**：因为每条发射都会被记住，
  这个数在 0/1 的旧语义上**完全兼容**（旧契约 `1` ↔ 现在 `1`，旧契约 `0` ↔ 现在 `0`），
  但多记录了「丢了多少」这一位，`ServerState.reset` 的关服日志因此更准确。
- **决策 5（`/g2 noise history` 仍在 debug 门控后，格式抽成纯函数）**：
  命令树里 `noise` 保留原行为（打印最近一条），新增子命令 `noise history`；两者都在
  `G2Permissions::debug` 之下（`admin` + `g2xmc.debugCommands`），普通玩家**无法**触达。
  输出每行含 **kind / 位置 / 半径 / 来源 / 时间**（`#sequence` 与 `t=gameTime` 并列）：
  缺任何一项读数都会变得不可分辨——只有半径分不出「消音枪」与「换弹」，只有 kind 分不出
  两次射击哪次更响。行格式抽成 `G2Commands.describeNoiseHistory(List<HistoryEntry>)`
  （包私有、纯函数），这样它不需要命令源或世界就能被单测钉住。
  历史为空时打印「噪音历史: 无记录」，而不是打一个空列表。
- **决策 6（换弹口径：**保持不受消音器影响**，D94 DEFERRED 1 就此关闭）**：
  D94 把「换弹该不该被消音器压」留成 DEFERRED。本条的结论是**保持现状**：
  `NoiseEvent.ofPlayer(player, RELOAD, 0.5)` 因子恒 `1.0`，现有两条 GameTest
  （「受消音枪的换弹因子仍是 1.0」「受消音与裸枪的换弹半径相同」）**原样保留、不弱化**。
  理由：消音器压的是**枪口报告**，弹匣入位是机械声，二者不是同一条声源；把换弹也压下去等于
  让消音器顺带送一份**隐蔽收益**，那是玩法平衡决定（也会与「音效是否听起来更小」的音频口径纠缠），
  计划书没有要求它，S4 的配件语义也只写了「只改噪音、不改成命中」。
  所以本条把它从 **DEFERRED** 升级为**已决定的行为**：将来要反过来（换弹也受消音器），
  必须新开一条决策写明设计理由，而不是改一个常量。
- **落点**（6 改 + 2 新）：新增 `src/main/java/dev/g2xmc/mixin/server/CreeperMixin.java`、
  `src/test/java/dev/g2xmc/command/NoiseHistoryOutputTest.java`（6 条单测）；
  改 `noise/NoiseBus.java`（`HISTORY_LIMIT`、`HistoryEntry`、`Deque` + `remember`、`history()`、
  `clear()` 清历史并把返回值改成条数）、`entity/NecromorphCreeper.java`
  （`fuseNoiseEmitted` / `claimFuseNoise()` / `fuseNoiseEmitted()`）、
  `command/G2Commands.java`（`/g2 noise history` + `describeNoiseHistory`）、
  `resources/g2xmc.common.mixins.json`（登记 `CreeperMixin`）、
  `noise/NoiseGameTest.java`（+4 条 GameTest）、`src/test/java/dev/g2xmc/MixinEnvironmentTest.java`
  （+1 条登记守卫）。
  **没有新依赖、没有版本变更、没有 client-only 类、没有改权重/半径/上限、没有改枪声与换弹的
  事件参数。**
- **测试**（JDK 25，本机 `.wt/s5-2`，基线 `origin/main` = `e237281` / 产品代码 `5ab0d74`）：
  `build --console=plain` **326 单测 / 39 类**，0 失败 0 错误 0 跳过（基线 319/38，本条 +7：
  `NoiseHistoryOutputTest` 6 条 + `MixinEnvironmentTest` 1 条）；
  `runGameTest --console=plain` **`All 233 required tests passed`**（`233 GAME TESTS COMPLETE`，
  基线 229，本条 +4）。新增 GameTest：
  1. **真实 `NecromorphCreeper` 引信爆炸**：`NecromorphSpawner.spawnBody(… NECROMORPH_CREEPER …)`
     生成真实实体 → `ignite()` → 手动逐 tick 推进真实 `Creeper#tick` 直到引爆；
     断言事件**恰好一条**、kind = EXPLOSION、响度 = 共享锚点、因子 = 1.0、
     来源 = 该实体 UUID、位置 = **引爆那一 tick 之前**记录的位置、维度 = 该 level、
     半径 = 20、历史恰好一条，以及「第二次 `claimFuseNoise()` 被拒」；
  2. **原版苦力怕对照**：`EntityTypes.CREEPER` 同样 `ignite()` 并真的引爆（先断言**确实炸了**，
     否则「没有噪音」只是因为引信没跑），断言发射数 0、`last()` 为空、历史为空；
  3. **历史有界/FIFO/顺序**：连发 40 条（`HISTORY_LIMIT + 8`），断言长度停在 32、
     最旧一条是第 9 条（`sequence == 8`）、最新等于第 40 条、相邻 `sequence` 严格 +1、
     且**按位置**验证被淘汰的正是最前面 8 条（「留最响的」实现骗不过这条）、
     `lastPosition()` 与最新历史条目是同一发射；
  4. **`clear()` 连历史一起清**：3 条后 `clear() == 3`、历史与 `last()` 都空、
     再 `clear() == 0`、之后 `sequence` 从 0 重新开始。
  单测侧：行格式逐项（kind / 位置 / 半径 / 来源 / `#sequence` / `t=gameTime`）、
  无来源打印「无来源」且不出现 `null`、行序 = 条目序、空历史产生 0 行、`HISTORY_LIMIT == 32`、
  清空后历史为空且不超过窗口；`MixinEnvironmentTest` 新增「`CreeperMixin` 必须注册在
  environment `*` 的配置、位于 `dev.g2xmc.mixin.server` 包的 `mixins` 数组、且只注册一次」。
- **反向验证（改坏 → 确认精确失败 → 恢复；每次只拆一处）**：
  1. **删掉 Creeper 的 emit**（把 `CreeperMixin` 里那条 `NoiseBus.emit(...)` 注释掉，
     `claimFuseNoise()` 之前的判定全部保留）→ `1 required tests failed`：
     `g2xmc:noise_game_test_a_necromorph_creeper_fuse_emits_one_explosion_event: one fuse detonation must emit exactly one noise event, emitted 0 on tick 0`；
  2. **破坏历史上限**（删掉 `remember` 里的 `while (history.size() > HISTORY_LIMIT) removeFirst()`）→
     `1 required tests failed`：
     `g2xmc:noise_game_test_the_noise_history_keeps_the_newest_emissions_in_order: the history must stop at 32 entries, kept 40 of 40 on tick 0`；
  3. **把 `CreeperMixin` 从 common 配置里摘掉**（新守卫自身的反向验证）→
     `MixinEnvironmentTest` `5 tests completed, 1 failed`：
     `theCreeperFuseMixinLoadsWhereTheLogicalServerRuns() … CreeperMixin must be registered in a mixin config: an unregistered mixin compiles fine and silently stops the creeper fuse from emitting noise ==> expected: <true> but was: <false>`。
  三处恢复后重跑：`build` 326/326、`runGameTest` 233/233 全绿。
- **DEFERRED（明确不做，不在本切片范围内）**：
  1. **UI / 可视化 / HUD**：已交给**云端工作组**（PR **#75**），本切片不写任何屏幕、渲染、
     半径指示或叠加层；本条只做 `/g2 noise history` 的**聊天栏文本**读数。
     两边的测试数**不可互相替代**，本条不引用 #75 的任何结果，也不声称与之集成；
  2. **球形听觉 / 以爆炸点为中心**：目标规则仍是 D95 的 `2r × r × 2r` 方盒 + 离怪最近，
     本条一行未改；要改属 S6 听觉状态机，另立决策；
  3. **`BLOCK` / `HURT`**：仍然没有发射点（权重保留，因为权重表必须完整）；
  4. **声音/音量**：不改任何 sound event；「听起来更小」属音频线（S10/美术）；
  5. **历史的按 kind 分桶 / 统计**：本条只做**一个**有界 FIFO 窗口，
     没有 per-kind 计数、没有分桶查询、没有把历史下发客户端；
  6. **历史的持久化**：`clear()` 之后不保留，不写盘（这是服务器级静态量，D34）。
- **未验证 / 不声称（全部 NOT RUN）**：
  1. **实机 / 画面**：苦力怕引信在真实客户端上是否**听起来**更响、`/g2 noise history` 的排版在
     真实聊天栏里的观感、引信爆炸是否真的把附近的尸变体引向目标——全部只有无头证据；
     GameTest 断言的是「事件与目标被写成什么」，不是寻路/视线/实际追击；
  2. **专服 / 多人**：历史是服务器级静态量；「一个人的引信爆炸惊动另一个人的尸变体」是既有
     规则的自然推论，但本条没有真实连接验证；
  3. **Mixin 在单人世界的实机加载**：`MixinEnvironmentTest` 只证明**配置**是 common，
     没有在真实单人世界里跑过一次引信爆炸；`runGameTest` 跑在专用服务端上，**不构成实机 PASS**；
  4. **数值平衡**：本条没有改任何数值（20 格引信半径沿用 D94 锚点），因此没有新的平衡结论；
  5. **历史窗口大小 32 的手感**：32 是作者锚点，不是玩测结论。
- **编号说明**：D91=#67、D92=S4-4a、D93=S4-4b-1、D94=#69、D95=#73 均已占用，本条按 **D96**
  落地（Draft PR **#76**，分支 `feat/20261214-s5-2-noise-followups`，基线 `origin/main` = `e237281`，
  产品代码 `5ab0d74`，实测 head `80f0675`）；索引行与正文标题同步。**新编号从 D97 起。**
  本条记录的 **326 单测 / 233 GameTest 是 `80f0675` 上的实测值**；其后只追加了一次
  「写入 PR # 与实测 head」的 docs-only 提交（只动 `DECISIONS.md`，不改产品代码、不改测试），
  没有在该 head 上复跑，也不用 CI 结果替代实测计数。

## D97 — S5-3 只读噪音快照的 S2C 契约

- **日期**：2026-12-14
- **背景**：云端工作组要求先确认「服务端历史与客户端调试数据的范围、权限、同步契约」，再做
  S5 的 HUD（PR **#75**）。S5-1/S5-2 已经把事件模型、可插拔模型和有界 32 条历史做完了，但读数
  只有两种，且**都只在服务端**：`/g2 noise`（最近一条）与 `/g2 noise history`（聊天栏文本）。
  任何客户端 HUD 都拿不到数据，所以 HUD 无法只靠"消费现有东西"完成。
  本切片只做**契约与服务端发送**：不做屏幕、不做渲染、**不新增任何客户端类**（`src/client/java`
  一行未改），HUD 的画法归云端组。基线 `origin/main` = `122e4bb`（S5-2/D96 已合入，326 单测 /
  233 GameTest）。
- **决策 1（一个只读 S2C 包，没有 C2S 订阅入口）**：channel 是 `g2xmc:noise_hud_v1`，在
  `PayloadTypeRegistry.clientboundPlay()` 注册（`G2xmc.onInitialize`，common 入口，所以同 build
  的客户端两侧都知道这个类型与它的 codec）。**全仓库没有任何**
  `registerGlobalReceiver(NoiseHudPayload.TYPE, …)`，也没有任何 serverbound 注册，因此
  「客户端用这个包改变服务端状态」**在结构上不成立**，不是靠字段校验拦住的：客户端收到之后
  没有任何东西可调。
  **为什么不做 C2S 订阅**：数据是服务器自己的读数，"谁能看、看多少、多久看一次"全部由服务端
  决定；加一个订阅意图只会多出一个需要限流的入口（`RequestBudget` 存在的理由是**请求**要花
  服务端业务开销，而这里一个请求都不会有），换来的唯一好处是"不想看的客户端省下 1 包/秒"——
  用默认关闭的开关即可等价达成。所以本切片**不新增任何 C2S 通道，也没有新的 budget 通道**。
- **决策 2（内容与上限：8 条、固定结构、逐项有界）**：包体 = 一个计数 + 该数量的定宽条目。
  每条的字段与理由：
  1. `kind`：写成 `NoiseKind#code()` 的**显式常量**（0=FIRE … 6=EXPLOSION），不是 `ordinal()`
     ——在枚举中间插一个 kind 会让老客户端把 `3` 读成别的意思。未知 code **拒绝**（
     `DecoderException`），不降级、不映射到邻居：降级会让 HUD 静默画出"少一条"。
  2. `x/y/z`：`double`，与 `Vec3` 逐位一致，不做定点压缩（读数不该有舍入误差）。
  3. `radius`：`double`，模型算出来的最终值，不是 `loudness`。HUD 要画的就是它。
  4. `source`：`Optional<UUID>`，环境噪音明确写成 `empty` 而不是 `null`/零 UUID。
  5. `sequence`：`NoiseBus` 的单调计数器，是**唯一可靠的排序键**（GameTest 的 level `gameTime`
     冻结，同 tick 多条只能靠它分先后）。
  6. `gameTime`：发射时刻的 level 时间，供操作者与日志对表。
  7. `dimension`：**每条都带**，长度上限 128 字符（`PacketBounds.string` 读）。历史是服务器级
     的，可以同时含多个维度的记录；按"接收者所在维度"过滤会让读数说谎，所以选择带维度而不是
     过滤。超出上限的条目在**构建时**被丢弃（id 不可截断，截断后什么都不指），而不是让整包炸在
     服务端 tick 里。
  **为什么是 8**：HUD 一屏能显示的量；`NoiseBus.HISTORY_LIMIT` 的 32 是给文本读数的窗口，不是
  包大小。截断**从旧的那端**（`history.size() - MAX_ENTRIES` → 末尾），所以列表最后一条永远是
  最新的。**双重上限**：构建器只取 8 条、record 构造器拒绝更长的列表（这是编程错误，不是对端
  输入）、解码器用 `PacketBounds.count` 在读任何条目之前拒绝超限计数（SEC-04 的口径）。
  布局是**固定的**：将来加字段要开新 payload id，而不是把包体加长——加长会让老客户端把后面的
  字段读错位（与 `CombatSyncPayload` 保留长度前缀同一条理由）。
- **决策 3（权限：属性 + GAMEMASTER，两条件缺一即不发，fail-closed）**：`-Dg2xmc.noiseHud=true`
  **且** `commands/gamemaster`，与 `combatBackpack`/`attachments`/`debugCommands` 同一条
  "只有显式 `true` 才算开"的规则（未设、拼错、`false` 一律 off）。权限从**服务端自己的**权限集
  读：`ServerPlayer#permissions()` → `MinecraftServer#getProfilePermissions`（26.2 的
  `PermissionSet`），没有任何客户端输入参与判定，所以改过的客户端谈不过去。
  **门控先于建包**：默认配置下每玩家每 tick 只花一次 `System.getProperty` 就返回，不发包、不建
  payload、不碰 registry。**第三层是 `ServerPlayNetworking.canSend`**：客户端没有宣告这个
  channel（例如没装本 mod 的原版客户端）就跳过并发 `UNSUPPORTED`，不会给一个解不出来的客户端
  发包。**普通玩家永远收不到**，这就是"给云端 HUD 的数据范围"：GAMEMASTER + 显式开关。
- **决策 4（频率：≤1 包/20 tick，且只有窗口真的变了才发）**：两个条件**并列**，缺一不发：
  1. **节流**：同一连接上两次发包间隔 ≥ `PERIOD_TICKS = 20`（1 s）。一场交火里噪音事件可以是
     每秒几发，HUD 不需要比 tick 更细。
  2. **变化**：与"该连接上次拿到的窗口"逐字段相等则不发（`UNCHANGED`）。空闲服务器不会每秒
     重发同样的 8 条。
  两个条件都在 `deliver` 里，**不依赖调用方的 modulo**：调用方每 tick 调一次，20 tick 的上限由
  发送端自己保证（换一个调用方也不会退化成一 tick 一包）。相等时顺手把"上次检查时间"推到当前，
  所以一个不变的窗口是"每 20 tick 一次比较"而不是"每 tick 一次比较"。
  **状态按连接存**（`ServerGamePacketListenerImpl` → `WeakHashMap`），断线
  (`ServerPlayConnectionEvents.DISCONNECT`)、换维度
  (`ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL`)、门控关闭都会 `forget`，所以一个
  新的会话/新的客户端世界不会继承旧窗口的"没变化"结论；`ServerState.reset` 调 `clearAll()`
  （D34：每张服务器级静态表都要有结束语）。**空窗口也发一次**：HUD 必须能区分"现在没有噪音"和
  "我还没收到过"。
- **决策 5（这是读数，不是玩法；只读有测试而不是只有注释）**：本切片**不改任何发射点**、不改
  权重/半径/半径上限/`EXPLOSION` 锚点、不改 AI 目标、不改声音；`NoiseBus` 一行未改，包的内容
  是 `NoiseBus#history()` 的**副本**（`List.copyOf` + 逐字段转换，单元测试钉住
  `entries()` 不可写）。所以"客户端能看到"与"客户端能影响"是两件事：能看到是因为服务端每秒
  读一次自己的历史，能影响需要一条 C2S 路径，而那条路径本切片没有建。
- **云端 HUD 的消费方式（给 PR #75 的契约）**：
  - channel：`g2xmc:noise_hud_v1`；codec 由 common 入口注册，同 build 的客户端自动具备解码能力。
  - 内容：`List<Entry>`，**oldest first**，最后一条最新；空列表 = 服务端当前没有记录。
  - 每条：`kind`（用 `NoiseKind.byCode` 取，未知 code 会在解码时被拒）、`position()`
    （`x/y/z`）、`radius`、`source`（`Optional<UUID>`）、`dimension`、`sequence`、`gameTime`。
  - 去重/排序请用 `sequence`（`latestSequence()` 给出最新一条），`gameTime` 可能相等。
  - 上限：一次最多 8 条、维度字符串 ≤128 字符；**不要**假设"每次都是 8 条"或"每秒一定收到"。
  - 渲染、屏幕、键位、语言文案归云端组；本切片不提供任何客户端类、不提供 `/g2` 之外的入口。
- **落点**（5 改 + 5 新）：新 `net/NoiseHudPayload.java`（payload + 定宽 codec + 窗口构建器）、
  `noise/NoiseHud.java`（门控 + 节流 + 发送 + 生命周期）、`noise/NoiseHudGameTest.java`（7 条）、
  `src/test/java/dev/g2xmc/NoiseHudCodecTest.java`（10 条）、`NoiseHudGateTest.java`（13 条）；
  改 `noise/NoiseKind.java`（显式线码 + `byCode`）、`G2xmc.java`（注册 + 每 tick 刷新 + 断线/
  换维度 forget）、`ServerState.java`（`clearAll` + 日志）、`gametest/MockConnection.java`
  （`lastNoiseHud`）、`fabric.mod.json`（登记新 GameTest 类）。**没有新依赖、没有版本变更、
  没有 Mixin、没有 client-only 类、没有动 `src/client/java`。**
- **测试（JDK 25，本机 `.wt/s5-3`，合并 UI #79 后 base `49ef4b7`）**：
  `cleanTest build --console=plain` **353 单测 / 42 类**，0 失败 0 错误 0 跳过
  （本条切片单独 349/41；合并 #79 后 353/42）；
  `runGameTest --console=plain` **`All 240 required tests passed`**（`240 GAME TESTS COMPLETE`，
  main 233 + 7）。
  新增 GameTest：普通玩家（属性开）→ `DENIED` 且线上无包、属性未设（operators 权限集）→
  `DENIED`、属性开 + GAMEMASTER → 过门控（mock 连接无法 `canSend`，所以断言 `UNSUPPORTED`
  而不是 `SENT`）、窗口上线 + 20 tick 内不重复 + 变化才发（逐字段校验 kind/位置/半径/来源/
  sequence，并断言 `NoiseBus.history()` 未被消费）、32 条历史 → 线上恰好最新 8 条（首条
  `#24`）、`forget` 后同窗口重发、`clearAll()` 计数 + `ServerState.reset` 真的清窗口。
  新增单测：codec round-trip（含/不含来源、空窗口）、构造器拒绝超限、解码拒绝超限计数/
  未知 kind/NaN 位置/负半径/负 sequence/非法与超长维度、门控真值表（4 种组合 + 高权限）、
  属性 fail-closed（`""`/`false`/`yes`/`1` 全 off，`true`/`TRUE` on，未设 off）、窗口取最新 8/
  永不超上限/字段保真/来源为 `empty`/副本不可写/超长维度条目被丢弃、GameTest 类已登记。
- **反向验证（改坏 → 确认精确失败 → 恢复；每次只拆一处）**：
  1. **去掉权限那一半门控**（`sendAllowed` 改成 `return optedIn;`）→ `1 required tests failed`：
     `g2xmc:noise_hud_game_test_an_ordinary_player_is_refused_even_when_the_server_opted_in: a normal player must be refused even with the property set: expected DENIED, got UNSUPPORTED on tick 0`；
  2. **去掉属性那一半门控**（只留 `hasPermission`）→ `1 required tests failed`：
     `g2xmc:noise_hud_game_test_without_the_property_even_an_operator_gets_nothing: an unset property must refuse an operator too: expected DENIED, got UNSUPPORTED on tick 0`；
     同一改动下单测也红：`NoiseHudGateTest > theGamemasterPermissionAloneIsNotEnough() FAILED —
     without the opt-in property even an operator gets nothing ==> expected: <false> but was: <true>`
     （`13 tests completed, 1 failed`）；
  3. **去掉 20 tick 节流**（`if (false && …)`）→ `3 required tests failed`，含
     `g2xmc:noise_hud_game_test_the_window_reaches_the_wire_once_per_period_and_on_change: a second refresh inside the period must not send: expected THROTTLED, got UNCHANGED on tick 0`；
  4. **去掉"窗口变化才发"**（同一个 `if` 变 `false &&`）→ `1 required tests failed`：
     `g2xmc:noise_hud_game_test_the_window_reaches_the_wire_once_per_period_and_on_change: an unchanged window must not be resent after the period: expected UNCHANGED, got SENT on tick 0`；
  5. **去掉构建端的截断**（`int from = 0`）→ `1 required tests failed`：
     `g2xmc:noise_hud_game_test_a_full_history_reaches_the_wire_as_the_newest_eight: Unknown internal error: a noise HUD packet carries at most 8 entries, was 32`
     （构造器上限同时被钉住）；
  6. **去掉解码端的上限**（`PacketBounds.count` 改回 `readVarInt()`）→ 单测红：
     `NoiseHudCodecTest > aCountAboveTheCeilingIsRefusedBeforeAllocating() FAILED — Unexpected exception type thrown, expected: <io.netty.handler.codec.DecoderException> but was: <java.lang.IndexOutOfBoundsException>`
     （`10 tests completed, 1 failed`）。
  六处恢复后重跑：`cleanTest build` 353/353、`runGameTest` 240/240 全绿
  （本条切片单独 349/349；合并 UI #79 后 353/353）。
- **DEFERRED（本切片明确不做）**：
  1. **HUD / 屏幕 / 渲染 / 键位 / 语言文案** → 云端工作组 PR **#75**；本 PR 不写任何客户端类，
     也不引用它的测试数，两边结果不可互相替代；
  2. **C2S 订阅 / 按需拉取**：不做（见决策 1）；将来若要做，必须走 `RequestBudget` 新通道并
     先解决"每个客户端可以要求多少字节/秒"；
  3. **历史的按 kind 分桶/统计、持久化**（D96 的 DEFERRED 原样保留）；
  4. **按玩家/按维度差异化窗口**：当前是服务器级一份窗口，所有人看到同样的 8 条；
  5. **位置/半径的压缩编码**：本切片用 `double`，包 ~90 字节/条，1 包/秒不值得优化。
- **未验证 / 不声称（全部 `NOT RUN`）**：
  1. **真实客户端**：`canSend` 在真实 Fabric 客户端上的行为（会不会因为 common 注册就宣告
     channel）、收到包后的解码、以及**有没有接收器**时的表现——本切片没有接收器，所以只有
     真实客户端能证明"不发/收到的处理"到底是哪一种；
  2. **HUD 画面**：没有任何画面证据，也没有像素/排版结论；
  3. **专服 / 多人**：一名 GAMEMASTER + 一名普通玩家同时在线时，前者每秒 1 包、后者 0 包，
     只有真实连接能证明；`WeakHashMap` 在异常断线下的清理也没有实机证据；
  4. **原版（未装 mod）客户端**：理论上被 `canSend` 拦住，但没有实机；
  5. **1 Hz 的手感**：20 tick 是作者锚点，不是玩测结论。
  `runGameTest` 跑在专用服务端 + mock 连接上，**不构成实机 PASS**；mock 连接无法 `canSend`，
  所以"过门控"是用返回码证明的，不是用包证明的（这一层由反向验证 1/2 钉住）。
- **编号说明**：D94=#69、D95=#73、D96=#76 均已占用，本条按 **D97** 落地
  （分支 `feat/20261214-s5-3-noise-snapshot` / worktree `.wt/s5-3`，本条基于 `122e4bb`，
  合并 UI #79 后 base `49ef4b7`）；索引行与正文标题同步。**新编号从 D99 起。**

## D98 — S4-4b-2a 背包手配件屏幕与访问协商

- **日期**：2026-12-14
- **背景**：云端工作组按 #75 请求交付 #79（产品 head `facb336` → 合并 `49ef4b7`）：
  J（可重绑）在非战斗、无其它菜单时打开 field kit，只处理 **背包手（INVENTORY）**；
  选中 MUZZLE/OPTIC + 兼容栈 + 确认；占用槽需先卸下；获取途径（2b）不在本 PR。
- **决策 1（服务端权威/只发位置）**：UI 复用 D93 的 install/remove 位置意图，不扩包、
  不传 `ItemStack`/组件/id、不客户端结算、不乐观改库存、不自动重试；选中不等于已安装。
- **决策 2（可选访问协商）**：新 S2C `attachment_access_v1`（1 字节），服务端告知 D93
  属性 + GAMEMASTER 门控与 UI 可用性；**无握手 = 无入口**；普通玩家仍被拒；客户端本地
  开关不能证明远端授权。
- **决策 3（取消/生命周期）**：手/配件替换、count/component 变化、死亡/倒地/维度/玩家替换/
  失去权限/断线关闭或重置；40 tick 本地 debounce 只是显示，不是服务端限流/响应；不声称
  能看见同 tick 换回，也不冻结传输中的槽。
- **决策 4（范围）**：只做背包手；LOADOUT 需要逐槽配件组件镜像，另立切片；2b 获取途径
  另开 PR；渲染只在 `src/client/java`，走 `GuiGraphics`，无直接 GL。
- **测试/证据**：#79 CI 5/5，330 单测 / 233 GameTest；真实客户端、视觉/布局、J 冲突、
  多人、包捕获 **NOT RUN**（清单见 #79 评论）。
- **编号说明**：D97=#78（S5-3）已使用；本条按 **D98** 落地；D99=#81 已占用；
  新编号从 **D100** 起。

## D99 — S4-4b-2b 开发期配件补给

- **日期**：2026-12-14
- **背景**：云端 #81（head `3fd019e`，base `91f8940`）在已合入 #79/D98 的 J 屏幕上增加
  “开发测试补给”，用于隔离测试世界；不是商店、经济、配方、掉落或账号终身首免，
  也不接战斗 LOADOUT。
- **决策 1（新独立 C2S）**：`g2xmc:attachment_sample_v1` 只收单字节 MUZZLE/OPTIC 码；
  物品 id、数量、目标格全部由服务端决定；客户端不写包内物品、不预测成功、不自动重发。
- **决策 2（服务端资格/预算）**：复用 D98 的 `availableTo`（显式
  `-Dg2xmc.attachments=true` + GAMEMASTER，存活、非旁观、非战斗、非倒地）；共享 D93
  `RequestBudget.ATTACHMENT` 4 次/20 tick；未授权/未知槽/限流静默，业务结果走原版 overlay。
- **决策 3（补给规则）**：只在背包 0–35 没有“物品 + 组件都相同”的默认样本且有空格时
  补 1 个；绝不顶替、不修改改名/改组件栈、满包不掉落；穿戴/存箱/转移后可再补，
  不是防流通经济系统。
- **预算口径（P3）**：`INVALID` 在 `tryConsume` 之前返回，畸形码不吃额度；
  `PRESENT`/`FULL` 与 `GRANTED` 一样消耗一次令牌；客户端 `stocked()` 为真时不发包，
  只有客户端快照落后时才会烧掉一次安装额度。`broadcastChanges()` 走
  `player.containerMenu`，与 D93 同口径；本屏幕要求无其它菜单，实际不可达。
- **决策 4（客户端交互）**：补给按钮只在服务端宣告通道后出现；点击两次确认；
  切换操作/换槽/已观察背包变化取消原确认；空手可补、不可装；只在隔离测试世界使用。
- **测试/证据**：#81 CI 5/5，355 单测 / 242 GameTest；覆盖 0–255 单字节码、固定长度、
  截断、双语、非授权/关闭、满包、重复、共享预算、末格。本地完整 Gradle/反向变异/实机/
  专服/多人/跨版本 **NOT RUN**。
- **编号说明**：D97=#78、D98=#79 已占用；本条按 **D99** 落地；新编号从 **D100** 起。

## D100 — S6-1 听觉记忆（只读）

- **日期**：2026-12-15
- **背景**：`逻辑实现文档-v0.1.md` §5.5 把听觉写成
  `HearingSensor → 记忆 HEARD_POS / HEARD_INTENSITY / LAST_HEARD_TICK → 触发状态迁移`，
  `详细设计-敌人与Boss-v0.1.md` §5.1 的听觉行写「走 SmartBrainLib 的自定义传感器，读噪音总线」。
  S5 系列（D94/D95/D96/D97）已经把噪音总线做成唯一入口，但总线上与"听"有关的只有
  `last()` / `history()` 这一类**全局**读数：它们回答"世界上最后响过什么"，**没有回答
  "这个身体最后听见了什么"**。本条补的就是这一块，范围写死在只读基础设施：记录，不判定。
- **决策 1（`HearingMemory` 是扁平值，不是 `NoiseSnapshot` 的包装）**：新增 record
  `noise/HearingMemory(position, gameTime, sequence, kind, loudness, radius)`。六个字段全部
  取自**同一次**解析结果，由包内工厂 `HearingMemory.of(sequence, gameTime, snapshot)` 一处
  装配，调用点无法把字段顺序写反；工厂是包级可见，所以包外唯一的读取入口是
  `NoiseBus#lastHeard`，一条记忆无法被伪造。**不持有快照**：快照描述"别人做了什么"
  （来源 UUID、维度、配件因子都在里面），记忆描述"这个身体听见了什么"；只留解析后的结果，
  那么之后换 `NoiseModel`（D94 的可插拔点）也不能把已经发生的这一次听见重新解释成另一个答案。
  构造器**拒绝而不夹取**非法值（null 位置/种类、非有限位置、负 `gameTime`、负 `sequence`、
  负或非有限响度、负或非有限半径），与 `NoiseEvent`/`NoiseSnapshot` 同口径：非法值只能来自
  写坏的调用点，静默夹取会留下一条没人能解释的记忆。`radius` 也校验，因为它是总线**真实用过
  的盒半径**——一条声称 20 格、实际盒只有 2.4 格的记忆，是对"发生了什么"的谎报。
- **决策 2（记录点 = 目标选择已在枚举的同一个盒，先记忆后转向）**：不改盒、不改目标规则、
  不改 `setTarget(nearest)`。`NoiseBus.emit` 里原本就有
  `AABB.ofSize(position, radius * 2, radius, radius * 2)` + `NecromorphMob` 判定（D95 的统一
  判据），记忆就写在那个循环体的**第一条语句**，然后才算"离该怪最近的玩家"。**顺序有意义**：
  记录是事实，转向是后果；盒里没有玩家、玩家已倒地、玩家是创造模式时转向不会发生，记忆却已经
  落下——这正是"记忆不是 target 的副产物"的可测试形式。`sequence` 直接复用
  `remember(...)` 现在返回的 `HistoryEntry.sequence()`，所以同一次发射在
  `/g2 noise history` 里和某个身体的记忆里是**同一个号**，"这个身体记的是哪一次噪音"可以
  对着历史核对，而不必用时间戳猜（GameTest 的 level `gameTime` 是冻结的，只有 `sequence`
  能分辨同 tick 的两次发射，理由与 D96 相同）。
- **决策 3（`WeakHashMap<Mob, HearingMemory>`，只逻辑服务端线程访问）**：按身体存，不按
  玩家/维度/全局存；键弱引用，尸体被移除并失去强引用后条目可回收，静态表不会随服务器年龄
  增长（D34 的终止状态要求）。**键的选择先看了 26.2 源码**：`Entity#equals` 比的是
  `getId()`、`hashCode()` 就是 id（反编译源码 `Entity.java` 已核对），实体 id 来自单调计数器，
  所以两个不同身体不会塌成一条；如果凭"对象引用比较"的直觉选键，这段推断就是错的，所以写在这里。
  读写都只在逻辑服务端线程（与总线其余状态一致），因此不加锁、不加并发结构。
- **决策 4（`clear()` 一并清空记忆，返回计数口径不变）**：`ServerState.reset` 已经在调
  `NoiseBus.clear()`，**调用方一字未改**。记忆跟着清，理由比"顺手"强：记忆是关于
  **这个世界里的某个身体**的事实，跨世界留下会让下一个世界的身体开局就相信自己听过一个
  已经消失的世界的枪声。返回值仍然是**历史**被丢弃的条数，**不把记忆计入**：一次发射会给
  盒内每个身体留一条记忆，计数只反映"当时加载了哪些实体"，而且 `WeakHashMap` 的 `size()`
  本身不是调用方可依赖的量（可达性受 GC 影响）。既有断言（`dropped == 3`、空表 `== 0`）
  因此不需要改，也不需要削弱。
- **决策 5（只记录；不迁移状态、不改 AI、不引入 SmartBrainLib）**：本条**不**新增
  `Goal`、`Sensor`、`MemoryModuleType`、`AlertState`，不改任何 `setTarget` 判定与目标优先级，
  不改客户端/渲染/网络包/包结构，`/g2 noise` 的输出**一字未改**（现有格式已覆盖
  kind/位置/响度/半径/来源；本切片加一行会把"基础设施"变成"读数改造"，没有需求支撑）。
  `AGENTS.md` §1 规定引入第三方库需 owner 同意，D1 也为"切片阶段不接第三方运行时、先自研"
  立过先例；§5.5 的 `HearingSensor` 是**设计意图**而不是既有依赖，而"身体记住了什么"是
  任何实现（SmartBrainLib、原版 `Brain`、自研 Goal）都要读的输入，所以先落地它不欠技术债。
- **S6-2 的前置（需 owner 输入，本条不猜）**：§5.5/§7 要求"触发状态迁移"，但
  `CALM/SUSPICIOUS/SEARCHING/COMBAT/RETURN` 的**迁移条件没有给出**：多大响度算可疑、
  多少 tick 内第二次噪音升级、走到记忆点后停留多久、找不到目标何时回落、听觉与视觉哪个优先。
  这些是玩法数值而不是实现细节，在 owner 给出之前不动 AI，避免把"我猜的状态机"焊进行为与后续存档。
- **测试/证据**：`build` **359 单测 / 0 失败**（基线 355；新增 `HearingMemoryTest` 4 条：
  六字段取自同一次解析、值语义、非法值拒绝、零值合法）；`runGameTest` **247 项全绿**
  （基线 242；`NoiseGameTest` 新增 5 条：`aBodyInTheBoxRemembersTheNoiseItHeard`、
  `aBodyOutsideTheBoxRemembersNothing`、`aSecondNoiseReplacesWhatTheBodyHeard`、
  `clearingTheNoiseRecordDropsTheHeardMemory`、`aBodyWithNoPlayerInReachStillRemembersTheNoise`）。
  **反向验证**：删掉 `hearing.put(...)` 一条语句 → 247 项里 **4 条失败**，原文分别为
  `a body inside the box must remember the noise it heard`、
  `a body must remember a noise it heard even when no player is in reach, so that hearing does
  not depend on the reaction succeeding`、
  `precondition: the first noise must reach the body`、
  `precondition: the body must have heard the noise`；恢复后全绿。
  "盒外不记"那条**结构上**抓不到漏记（它断言的是"没有"），所以不把它算进反向验证。
  真实客户端 / 专服 / 多人 / AI 行为变化 **NOT RUN**。
- **编号说明**：本条按 **D100** 落地；新编号从 **D101** 起。

## D101 — S6-2 听觉优先警觉状态机与服务端配置

- **日期**：2026-12-15
- **背景**：owner 在 PR #87 评论（2026-12-15）给出 S6-2 裁决：尸变体视觉很差、**听觉优先**；
  听觉判定直接沿用 `NoiseBus` 的 `AABB.ofSize(position, 2*r, r, 2*r)`（水平半宽 `r`、竖直半高
  `r/2`，包围盒相交语义，**不改球形、不额外加视线判定**）。声音只让尸变体调查**声源位置**，
  不凭空获取玩家身份或实时位置；因此 `NoiseBus.emit` 不再直接 `mob.setTarget(nearestPlayer)`
  ——**D95 的「最近玩家 setTarget」被 S6-2 取代，盒子几何与 `NecromorphMob` 判据保留**。无新的
  有效声音时，才依赖近距离、无遮挡的弱视觉。已有追击期间，由足以升级警觉的新声音优先；低响度
  单条杂音不打断追击；**同一条听觉记忆 / 同一个 `sequence` 只消费一次**。本条按原文落地。
- **决策 1（听觉优先状态机）**：新增纯逻辑 `hearing/AlertState`（`CALM` / `SUSPICIOUS` /
  `SEARCHING` / `COMBAT` / `RETURN`）、`HearingState`（每身体的可变状态与计时器）、
  `HearingStateMachine`（可注入 `ServerConfig.Hearing`，无世界依赖）、`HearingController`
  （服务端静态表 `WeakHashMap<Mob, HearingState>` + tick 控制器）。`SUSPICIOUS`（单条达到低门槛
  的低响度线索）与 `SEARCHING`（高响度或重复升级）都走调查点的**共用搜索预算**，区别在到达
  方式与测试断言。`NoiseBus.emit` 在既有盒内为每只尸变体先写 `HearingMemory`，再把同一
  `HearingMemory` 交给 `HearingController.onHeard`；**删除**原来的「离怪最近玩家」筛选与
  `setTarget` 直连。
- **决策 2（全部默认值、范围与配置键）**：服务端配置是 `config/g2xmc-server.json`，可用
  `-Dg2xmc.config=<path>` 覆盖；只在逻辑服务端 `SERVER_STARTING` 读取/安装，客户端无入口
  （无网络包/无命令/无客户端读取）。模块只含 `hearing` 与 `noise`；**不迁移全项目存量参数**。
  | 配置键 | 默认 | 单位 / 范围 |
  | --- | ---: | --- |
  | `hearing.loudness.suspicious` | 0.25 | 响度，0–10，必须 ≤ `searching` |
  | `hearing.loudness.searching` | 0.90 | 响度，0–10 |
  | `hearing.repeat.windowTicks` | 60 | tick，1–1200 |
  | `hearing.repeat.count` | 2 | 次，2–10 |
  | `hearing.search.walkTicks` | 160 | tick，1–1200 |
  | `hearing.search.dwellTicks` | 100 | tick，0–1200 |
  | `hearing.return.ticks` | 160 | tick，1–1200 |
  | `hearing.targetLoss.ticks` | 20 | tick，0–200 |
  | `hearing.vision.range` | 6.0 | 格，0–64 |
  | `hearing.vision.fovDegrees` | 70 | 度（总角），0–360 |
  | `hearing.vision.confirmTicks` | 8 | tick，1–200 |
  | `hearing.priority` | `HEARING_FIRST` | `HEARING_FIRST` / `VISION_FIRST` |
  | `noise.fire` | 1.4 | 权重，>0 |
  | `noise.reload` | 0.6 | 权重，>0 |
  | `noise.move` | 0.5 | 权重，>0 |
  | `noise.block` | 0.8 | 权重，>0 |
  | `noise.skill` | 1.0 | 权重，>0 |
  | `noise.hurt` | 0.7 | 权重，>0 |
  | `noise.explosion` | 2.5 | 权重，>0 |
  | `noise.blocksPerLoudness` | 8.0 | 格/响度，>0 |
  | `noise.maxRadius` | 128.0 | 格，>0，硬安全上界 128（超过夹到 128） |
  缺文件/缺模块/缺键静默使用默认；类型错误记录日志并回退默认；数值越界记录日志并夹到范围；
  `suspicious > searching` 时把 `suspicious` 夹到 `searching`；`maxRadius` 非正/非有限回退
  128、超过 128 夹到 128（模型构造器也拒绝 >128）。`WeightedNoiseModel` 新增接收
  `weights / blocksPerLoudness / maxRadius` 的构造器；默认配置仍返回 `WeightedNoiseModel.DEFAULT`
  同一实例，现有默认数值逐位不变。服务端启动调用 `ServerConfig.init()` 安装模型与状态机；
  `ServerState.reset` 清 `HearingController` 并把配置/模型恢复默认。
- **决策 3（响度规则、重复升级与消费一次）**：解析后的 `loudness ≥ suspicious` → `SUSPICIOUS`，
  `≥ searching` → 直接 `SEARCHING`；门槛与用于求 `r` 的类型权重分开。`repeat.windowTicks` 内
  听到 `repeat.count` 条**不同 sequence** 且达到低门槛 → `SEARCHING`，去最新有效声源；窗口按
  tick 过期后重新计数（边界含窗口长度：相差 60 tick 仍算在内，61 tick 过期）。同一个 sequence
  只消费一次（重复/更旧的 sequence 直接忽略，不计入重复窗口、不重置搜索）。低响度线索在
  `SUSPICIOUS`/`SEARCHING`/`RETURN` 中更新调查点并重置搜索预算；`RETURN` 中新线索重新调查且
  保留原起始锚点。
- **决策 4（搜索/停留/返回与不可达超时）**：走向调查点最多 `search.walkTicks`（不可达或走不到
  也超时）；到达（3D 距离 ≤ 2 格）后停留 `search.dwellTicks`；停留期间无新线索 → `RETURN`；
  返回起始锚点或超过 `return.ticks` → `CALM`。`search.dwellTicks=0` 到达即返回。`SUSPICIOUS` 与
  `SEARCHING` 共用这些预算；`InvestigateNoiseGoal` 只读状态（`SUSPICIOUS`/`SEARCHING` 走
  `WALK` 时去调查点，`RETURN` 去锚点，`DWELL`/`COMBAT`/`CALM` 不接管移动），注册在全部 5 种
  `Necromorph*` 身体的 `goalSelector`（优先级 1，`MOVE`/`LOOK`），不覆盖 `COMBAT`。
- **决策 5（弱视觉确认与优先级分支）**：弱视觉候选必须存活、可攻击（排除倒地/创造/旁观）、
  距离 ≤ `vision.range`、在 `vision.fovDegrees` 总角水平视野内（±一半）、且 `hasLineOfSight`
  无遮挡；同一候选连续 `vision.confirmTicks` 个 tick 才确认进入 `COMBAT` 并 `setTarget`；候选
  消失/切换会重置进度。默认 `HEARING_FIRST`：新有效声音**重置视觉确认进度**并优先调查声源。
  `VISION_FIRST` 作为可配置分支实现（不默认启用）：声音不重置视觉进度，视觉确认/已有目标优先
  于听觉（含追击中不被大声打断）；单测覆盖该分支。**只有 `COMBAT` 才设置 `mob.setTarget(...)`，
  且只由弱视觉确认或既有目标（宽限期内保留）产生**；为了保证这一点，移除尸变体上自动
  `targetSelector` 目标获取（`Necromorphs.addTargets` 删除、各子类清空继承的 target goals），
  避免 36 格原地「看到就锁」的旧行为绕过弱视觉与听觉优先。
- **决策 6（丢目标 20 tick 与最后确认位置）**：`COMBAT` 中每 tick 检查当前目标：有效且有视线则
  刷新 `lastConfirmedTargetPos` 与计时；丢视线容忍 `targetLoss.ticks`（默认 20），期间保留既有
  目标；宽限期内满足升级条件的新声音（`HEARING_FIRST`）清目标并去新声源调查；达到 20 tick 仍
  不可见/无效则 `setTarget(null)`，转入 `SEARCHING` 走向**最后确认的位置**（不是玩家实时位置），
  搜索期间不持续追踪不可见目标。单个低响度杂音不打断追击；默认 `HEARING_FIRST` 下高响度或
  达到重复升级条件的新声音优先（`VISION_FIRST` 分支除外）。
- **决策 7（`ServerState.reset` 与 `NoiseBus.clear` 生命周期）**：`HearingController.clear()`
  清空全部弱键状态；`NoiseBus.clear()` 一并清空听觉记忆与状态（保持历史计数返回值口径不变）；
  `ServerState.reset` 在清 `NoiseBus` 前调用 `HearingController.clear()`（日志新增 `{} alert
  states`），并调用 `ServerConfig.reset()` 恢复默认配置与默认 `WeightedNoiseModel`。控制器
  `HearingController.tick(server)` 注册在 common 的 `ServerTickEvents.END_SERVER_TICK`：只推进
  **已跟踪状态**与**存活玩家周围弱视觉范围盒内**的 `NecromorphMob`，不每实体每 tick 全量扫描。
- **S5 测试按新裁决更新（非删弱）**：`NoiseGameTest` 的旧 D95 测试
  `anExplosionRetargetsTheNecromorphNearestToTheMob` 改为
  `anExplosionMakesTheNecromorphInvestigateTheBlastWithoutGrantingATarget`（保留盒/半径/普通僵尸
  对照断言，改为断言 `SEARCHING` + 调查点=爆炸点 + `target == null`）；旧 D83 测试
  `aDownedPlayerIsNeverTheChosenNoiseTarget` 改为 `aNoiseNeverTargetsADownedPlayerOrAnyPlayer`
  （保留倒地/站立玩家与半径前置，断言任何玩家都不是 target 且仍在爆炸点 `SEARCHING`）。
  S6-1 的记忆测试全部原样保留。
- **测试/证据**：本机 JDK 25，`build` **393 单测 / 47 类** 0 失败 0 错误 0 跳过（基线 359/43；
  新增 `ServerConfigTest` 11、`HearingStateMachineTest` 17、`HearingVisionTest` 3、
  `ConfiguredNoiseModelTest` 3）；`runGameTest` **`All 258 required tests passed`**（基线 247 +
  `HearingStateGameTest` 11，另更新 2 条旧 S5 测试名称/断言不改计数）。新增覆盖：非默认配置改变
  门槛与超时、同 sequence 只消费一次、两条不同 sequence 在 60 tick 内升级、搜索到达/停留/返回/
  不可达超时、丢视线 20 tick 后不再 setTarget、宽限期大声改去新声源/低响度不打断、弱视觉 8 tick
  确认与听觉优先重置、在位玩家不在 6 格时不因声音获得 target、盒外（13 格竖直）不触发且按包围盒
  相交写前置、全部 5 种身体注册 `InvestigateNoiseGoal`。一次整轮 `runGameTest` 首跑撞既有偶发
  `SliceGameTest.skeletonKeepsItsBody`（转化 cap 内 0 只，见 `TODO.md` 偶发清单），下一次重跑
  **258/258 全绿**；不把该偶发归因于本切片，也不弱化该断言。
  **反向验证（改坏→精确失败→恢复）**：
  1. 拆响度门槛（删 `loudness < suspicious` 检查）→ 单测 2 条红：
     `thresholdsUseLoudnessAndIncludeTheBoundaries`: `a below-suspicious memory must not be consumed ==> expected: <false> but was: <true>`；
     `nonDefaultLoudnessThresholdsChangeTheTransitions`: `0.3 is below the configured 0.5 suspicious threshold ==> expected: <false> but was: <true>`；
  2. 拆同 sequence 去重（`if (false && memory.sequence() <= ...)`）→ 单测
     `sameSequenceIsConsumedOnlyOnce`: `the same sequence must be refused even with a new position ==> expected: <false> but was: <true>`；
  3. 拆听觉优先视觉进度重置 → 单测 `hearingFirstResetsVisionProgressAndWinsTheConflict`:
     `the sound reset vision confirmation progress ==> expected: <0> but was: <7>`；
  4. 拆盒外（`NoiseBus` 盒竖直从 `radius` 改 `radius * 2`）→ GameTest
     `g2xmc:hearing_state_game_test_a_body_outside_the_box_does_not_react: a body outside the 2r x r x 2r box must not react, state was dev.g2xmc.hearing.HearingState@... on tick 0`。
  四处恢复后重新完整 `build` 与 `runGameTest` 全绿，`git diff` 无探针残留。
- **未验证 / 不声称（NOT RUN）**：真实客户端、专用服务端与多人同步、实际寻路/追击手感、
  视觉遮挡与 FOV 的真实观感、数值平衡（默认值是 owner 给出的锚点，未做试玩调参）、
  原版客户端、`config/g2xmc-server.json` 在真实专服目录的读写（仅单测/GameTest 覆盖解析与
  `-Dg2xmc.config` 属性路径）。GameTest 只证明无头逻辑，不构成实机 PASS。
- **编号说明**：D101 按本条落地；下一号 **D102**。
- **修订一（PR #90 审核 P2-1 / P2-2 + P3，2026-12-15）**：不改默认值，不重写状态机；
  修订决策 5 的「移除全部 targetSelector」为**只移除广域自动索敌**，并把弱视觉目标从
  只扫玩家扩到任意可攻击的 `LivingEntity`。
  1. **保留/移除哪些原版 target 目标（26.2 实核）**：四个 `super.registerGoals()` 派生的身体
     （`NecromorphCreeper` / `NecromorphSkeleton` / `NecromorphSpider` / `NecromorphEnderman`）
     现在用 `Necromorphs::isWideAreaTargetGoal` 过滤，只移除
     `NearestAttackableTargetGoal`（含 `Spider.SpiderTargetGoal` 这类原版派生），保留
     `HurtByTargetGoal`、`EndermanLookForPlayerGoal`（对视激怒；26.2 里它是
     `NearestAttackableTargetGoal` 的私有子类，按外层 `EnderMan` + 类名识别并显式保留）、
     `ResetUniversalAngerTargetGoal` 以及所有非目标 `goalSelector` 目标。
     `NecromorphEntity` 不调用 `super.registerGoals()`，因此**补注册**
     `targetSelector.addGoal(1, new HurtByTargetGoal(this))`（与 `Zombie` 同一构造器）。
     受击反应与对视激怒都不影响弱视觉 6 格 / 听觉优先；全仓仍**没有** `HURT` 噪音发射点
     （受击只靠原版 `HurtByTargetGoal` 反击，不产生噪音）——这条仍按审核 R-3 交实机记录。
  2. **受击目标不被控制器清掉**：`HearingController.step` 在非 `COMBAT` 状态从不写
     `setTarget(null)`（只有 `COMBAT` 丢目标/无效目标或 `onHeard` 从 `COMBAT` 升级打断时才清），
     所以 `HurtByTargetGoal` 设的 target 在 CALM 下保持不变；`InvestigateNoiseGoal` 在
     `mob.getTargetUnchecked() != null` 时让出移动控制，原版 `MeleeAttackGoal` 可照常反击。
     `weakVisibleTarget` 的候选**从 `ServerPlayer` 扩到 `LivingEntity`**：同维度、alive、
     非 spectator、`Necromorphs.canAttack`、非 `NecromorphMob`、非创造/旁观/倒地玩家、6 格、
     水平 FOV 70°、`hasLineOfSight`、连续 8 tick；因此村民 / 铁傀儡 / 海龟 / 末影螨在 6 格内
     仍可被弱视觉确认（不是永久丢失）。扫描锚点保持既有性能约束：每 tick 只推进已跟踪状态与
     存活玩家周围 `range + 2` 盒内的 `NecromorphMob`（非玩家候选不新增全实体扫描；已在跟踪
     表内的身体每 tick 都会扫 `LivingEntity` 候选）。
  3. **非玩家 COMBAT 目标按 UUID 在 `ServerLevel` 解析**：`HearingController` 用 26.2 的
     `Level#getEntity(UUID)`（`Level.java:864`，同维度实体表）取回 `LivingEntity`；找不到
     或不再是 `LivingEntity` 即视为无效目标（走既有 20 tick 宽限/丢失路径）；不再走
     `PlayerList#getPlayer`，所以村民等非玩家目标在 `COMBAT` 中能保持并刷新最后确认位置。
  4. **P2-2「COMBAT 之后真的会攻击」自动覆盖**：新增 GameTest
     `confirmedCombatTargetIsActuallyAttacked` —— 弱视觉确认 `COMBAT` 后，手动 tick 该身体，
     断言真实原版 `MeleeAttackGoal` 把确认目标（村民，可受伤的 `LivingEntity`）的血量打下；
     测试期间临时把 `LevelData` 的 `gameTime` 抬到 ≥1000（绕开 `MeleeAttackGoal.canUse` 的
     20 tick 获取门槛，GameTest 主体同步执行时 gameTime 停在 7），结束后恢复。**说明**：夹具
     `ServerPlayer`（`placeNewPlayer` + `EmbeddedChannel`）在 26.2 里
     `ServerPlayer#isInvulnerableTo` 因 `!connection.hasClientLoaded()` 恒为 true
     （`ServerPlayer.java:1265`），所以 mock/夹具玩家无法掉血；按审核建议改用可受伤的
     `LivingEntity`（村民）断言真实掉血。该测试覆盖到「弱视觉确认 → 真实原版近战目标造成伤害」，
     不覆盖骷髅射箭 / 蜘蛛扑咬 / 苦力怕膨胀 / 末影人近战或寻路手感（仍按审核 R-2 交实机）。
     新增其余 P2-1 GameTest：`wideAutoTargetGoalIsRemovedButReactionGoalsStay`（读
     `Mob#targetSelector` 只读内省，钉住每个身体保留 `HurtByTargetGoal`、末影人保留对视目标、
     无 `NearestAttackableTargetGoal`）、
     `removedAutoTargetGoalDoesNotLockOntoAPlayerInSight`（正面 3 格有视线玩家被 tick 200 次
     仍不被自动锁定）、`hurtByTargetRetaliatesAndTheHearingControllerLeavesItAlone`（背后
     受击后 `HurtByTargetGoal` 设 target，控制器 5 tick 不清除、状态保持 CALM）、
     `weakVisionConfirmsANonPlayerLivingEntityAndKeepsItInCombat`（村民 8 tick 确认 `COMBAT`，
     之后 3 tick 通过 UUID 解析保持目标且不涨丢失计数）。
  5. **P3 顺手项**：`NecromorphEntity` 删除未使用的 `NearestAttackableTargetGoal` import；
     `docs/PLAN.md` 新增「服务端配置按模块迁移、新功能参数随功能提供」计划项（§10）；
     `HearingController.tick` 去掉每 tick 的 `ArrayList` 拷贝与 `HashSet` 记录集（直接迭代弱表
     并用迭代器清理），发现扫描只在确有可见候选时创建状态对象（不再 `computeIfAbsent` 后同 tick
     删掉），且**回到 CALM 且没有视觉进度/线索/目标的状态条目会从表里移除**（弱键清理保留；
     同一 sequence 只消费一次由状态机在单个状态实例内保证，生产端每次 emit 都是新 sequence 且
     不重放）；`VISION_FIRST` + `COMBAT` 时声音只消费 sequence、不累积 `recentClues`
     （避免旧重复计数被带进下一次搜索），`HearingStateMachineTest > visionFirstKeepsProgressAndWinsTheConflict`
     追加断言（更强断言，不删原断言）。
  6. **测试/证据（修订一）**：`build` **393 单测 / 47 类**（本修订只改既有单测加断言，不新增
     单测方法）、`runGameTest` **`All 263 required tests passed`**（原 258 + 5 条新
     `HearingStateGameTest`）。三条反向验证（改坏→精确失败→恢复）：① 删掉
     `NecromorphEntity` 的 `HurtByTargetGoal` 注册 → 2 条红
     （`wideAutoTargetGoalIsRemovedButReactionGoalsStay: body type 0 must keep HurtByTargetGoal so it retaliates, has []`
     与 `hurtByTargetRetaliatesAndTheHearingControllerLeavesItAlone: HurtByTargetGoal must set the attacker as the target, was null`）；
     ② 去掉 `NecromorphCreeper` 的 `removeAllGoals(Necromorphs::isWideAreaTargetGoal)` →
     `wideAutoTargetGoalIsRemovedButReactionGoalsStay: body type 3 must not keep a wide-area auto-target goal, has [NearestAttackableTargetGoal, HurtByTargetGoal]`；
     ③ 删掉 `NecromorphEntity` 的 `MeleeAttackGoal` 注册 →
     `confirmedCombatTargetIsActuallyAttacked: the vanilla melee attack goal must actually damage the confirmed target, target health stayed at 20.0`。
     恢复后重跑完整 `build` 393/47、`runGameTest` 263/263 全绿。
  7. **仍未做 / NOT RUN**：第二轮独立复审提出的两条 P2（`DWELL` 期间让出 `MOVE` 可能被随机游荡
     抢占；`hearing.vision.confirmTicks=1` 时同 tick 视觉抢回 `HEARING_FIRST`）**未在本修订
     处理**（下一项，需单独改状态机仲裁与 Goal 控制）；`HURT` 噪音发射点仍未加；实机 / 专服 /
     多人 / 真实寻路 / 5 种身体攻击表现 / 遮挡与 FOV 观感 / 数值平衡仍 `NOT RUN`。
- **修订二（PR #90 第二轮独立复审 P2-A / P2-B，2026-12-15）**：只修评论 7735184777 的两条 P2
  与必要测试；**不改裁决默认值 / 客户端 / 网络 / 配置键**，不重写状态机。
  1. **P2-A：`DWELL` 期间不让出 `MOVE`（26.2 源码实核）**：
     `GoalSelector` 的锁定标志只能被 `WrappedGoal#canBeReplacedBy` 抢占，其条件是
     `this.isInterruptable() && candidate.getPriority() < this.getPriority()`（严格小于，同优先级
     也不能替换）。`InvestigateNoiseGoal`（优先级 1，`MOVE`+`LOOK`）的 `canUse` 现在在
     `phase == DWELL` 时仍返回 true，因此整个 DWELL 期间 goal 保持 running、`MOVE`/`LOOK` 保持
     锁定，`WaterAvoidingRandomStrollGoal`（优先级 7）或同/低优先级游荡无法启动。DWELL 的
     `tick`/`move` 调 `holdAt`：停止当前寻路并看向调查点，**不** `setDeltaMovement(0)`，正常
     导航/物理保持；`isInterruptable()` 保持原版 `true`，战斗目标仍由既有的 `activeState()`
     让出逻辑（`COMBAT` 或 `getTargetUnchecked() != null` 时返回 null）释放，不靠不可中断锁
     压制 `SwellGoal`/攻击目标。`RETURN` 开始后 `navigationPoint()` 回到锚点并正常寻路离开。
     新增 GameTest `dwellHoldsMoveAgainstLowerPriorityWanderAndReturnMovesAgain`：用真实
     `GoalSelector`/`mob.tick()`（不是只调控制器）跑 20 tick DWELL，加入一个确定性的优先级 7
     `MOVE` 测试目标（`TakeoverStrollGoal`）并断言 `InvestigateNoiseGoal` 仍 running、
     `TakeoverStrollGoal` 未 start/tick、真实 `WaterAvoidingRandomStrollGoal` 未 running、
     水平漂移 ≤ 0.5；然后让 dwell 到期进入 `RETURN`，断言向锚点导航缩短距离 ≥ 0.5。
  2. **P2-B：显式同 tick 优先听觉仲裁（`vision.confirmTicks=1`）**：
     `HearingState` 新增 `lastAcceptedHearingTick`（初值 `Long.MIN_VALUE`）；状态机 `onHeard`
     在接受有效新声音时记录当前仲裁 tick；`observeVision(..., long now)` 在
     `HEARING_FIRST` 且 `lastAcceptedHearingTick == now` 时**显式拒绝确认**（仍记录视觉进度，
     但不进入 `COMBAT`、不清空调查点；下一 tick 无新声音可正常确认），不再靠“清零进度”间接
     实现优先级。`HearingController` 增加逻辑仲裁时钟 `currentTick()`：`tick(server)` 开头取
     当前值、末尾加一，`NoiseBus.emit` 也把该值作为 `now` 传入 `onHeard`，因此同一次控制器
     tick 内的声音与视觉观察共享同一 tick 号，而 GameTest 冻结
     `MinecraftServer#getTickCount()` 时仍保持“每控制器 tick 前进一次”；`clear()` 将该时钟
     归零（连同 `NoiseBus.clear`/`ServerState.reset` 生命周期）。生产端仍是每 server tick 一次
     `END_SERVER_TICK`，节奏与重复窗口算术不变。
     新增对照测试：单测 `HearingStateMachineTest >
     hearingFirstBlocksSameTickVisionConfirmationWithConfirmTicksOne`（同 tick 有效声音 + 可见
     目标 + `confirmTicks=1` → `SUSPICIOUS`、调查点=声源、无 `targetId`；下一 tick 才确认
     `COMBAT`）与 `visionFirstConfirmsSameTickWithConfirmTicksOne`（同条件 `VISION_FIRST` →
     视觉确认 `COMBAT`、清调查点）；GameTest
     `confirmTicksOneHearingFirstKeepsTheSoundThisTick`（同 tick 断言 `SUSPICIOUS` + 调查点
     保留 + `mob.getTargetUnchecked() == null`；下一 tick 断言 `COMBAT` + live target=玩家）
     与 `confirmTicksOneVisionFirstConfirmsTheSameTick`（同条件 `VISION_FIRST` 断言 `COMBAT` +
     live target=玩家 + 目标 UUID + 调查点清空）。默认 `HEARING_FIRST` 行为与 `VISION_FIRST`
     既有断言不弱化（既有单测只补上显式 tick 参数）。
  3. **测试/证据（修订二）**：`cleanTest build` **395 单测 / 47 类**，0 失败 0 错误 0 跳过
     （393 + 2 条新单测）；`runGameTest` **`All 266 required tests passed`**（263 + 3 条新
     GameTest）。三条反向验证（改坏→精确失败→恢复）：
     ① 恢复旧 DWELL 让出 `MOVE` 行为（`canUse` 只认 `navigationPoint() != null`）→ GameTest
     `g2xmc:hearing_state_game_test_dwell_holds_move_against_lower_priority_wander_and_return_moves_again: InvestigateNoiseGoal must keep running during DWELL so MOVE stays locked on tick 0`；
     ② 去掉同 tick 优先声音门禁（`if (false && ...)`）→ 单测
     `HearingStateMachineTest > hearingFirstBlocksSameTickVisionConfirmationWithConfirmTicksOne FAILED — HEARING_FIRST must not let same-tick vision confirm over the accepted sound with vision.confirmTicks=1 ==> expected: <NONE> but was: <CONFIRMED>`，
     同时 GameTest
     `g2xmc:hearing_state_game_test_confirm_ticks_one_hearing_first_keeps_the_sound_this_tick: HEARING_FIRST must keep SUSPICIOUS on the accepted sound tick with confirmTicks=1, was COMBAT on tick 0`；
     ③ 单独去掉“已接受优先声音”标记 `state.setLastAcceptedHearingTick(now)` → 单测
     `the accepted sound tick must be recorded explicitly for arbitration ==> expected: <42> but was: <-9223372036854775808>`。
     三处恢复后重跑 `cleanTest build` 395/47、`runGameTest` **266/266 全绿**，无探针残留。
  4. **仍未做 / NOT RUN（修订二）**：`HURT` 噪音发射点仍未加（待 owner 确认）；真实客户端、
     专用服务端 / 多人同步、真实寻路与追击手感、5 种身体各自攻击表现（骷髅射箭 / 蜘蛛扑咬 /
     苦力怕起爆 / 末影人近战）、遮挡与 FOV 观感、数值平衡、真实专服目录下
     `config/g2xmc-server.json` 读写均 `NOT RUN`。GameTest 只证明无头逻辑，不构成实机 PASS。
- **修订三（PR #90 合并后复查 P2 跟进：已有反击目标时的声音优先级，2026-12-15）**：只修已有
  追击目标（含 `HurtByTargetGoal` 设的原版反击 target，状态可能是 `CALM`/未追踪）与升级声音的
  优先级；**不改裁决默认值 / 客户端 / 网络 / 配置键**。
  1. **已有 target 视为已有追击，状态机显式返回是否升级**：`HearingStateMachine.onHeard`
     新增 `boolean hasExistingTarget` 参数并返回显式枚举 `HeardResult`
     （`IGNORED` / `ACCEPTED` / `UPGRADED`，含 `accepted()` 与 `upgraded()`）；控制器不再比较
     前后状态猜是否清目标，而是只在 `result.upgraded()` 时清既有 target。升级条件不变：
     解析 loudness ≥ `hearing.loudness.searching`，或低门槛不同 sequence 在
     `repeat.windowTicks` 内达到 `repeat.count`。升级成立时进入 `SEARCHING`、调查点=声源，
     并清除 `mob.setTarget(null)` 与状态机 target 字段（`targetId` / `lastConfirmedTargetPos` /
     `targetLostTicks`）。
  2. **低响度单条不打断追击，但仍记入重复窗口**：已有 target（哪怕状态是 `CALM`）时收到
     未升级的安静声音，保留 target、**不**进入 `SEARCHING`/`SUSPICIOUS` 的“假搜索”状态
     （显式选择：状态保持 `CALM`，调查点为空），但 sequence/clue 仍被记录且同 sequence 只消费
     一次，供窗口内第二条不同 sequence 升级；控制器会把带线索的 `CALM` 状态留在表内，否则
     下一条无法升级。`before == COMBAT` 的既有行为保持不变（`VISION_FIRST` 不打断、低噪音不
     打断、`HEARING_FIRST` 升级改道）。
  3. **清 target 必须同时停掉会重设它的原版 target goal（26.2 实核）**：`TargetGoal#canContinueToUse`
     在 running 时用缓存的 `targetMob` 再次 `mob.setTarget(target)`，所以只清字段会在下一次
     target-selector 清理 tick 被 `HurtByTargetGoal` 重设，`InvestigateNoiseGoal` 仍被挡住。
     `Necromorphs.clearTargetForHearing(mob)` 先 `setTarget(null)`，再通过
     `NecromorphMob#releaseTargetGoals()`（5 个身体类型各自用继承的 protected
     `Mob#targetSelector` 实现，无需反射/Mixin）停掉 targetSelector 中正在运行的 goal。
     停机后同一击的 `HurtByTargetGoal` timestamp 已消费，不会立刻重取目标。
  4. **测试/证据（修订三）**：新增 GameTest
     `retaliationTargetYieldsToALoudSoundAndInvestigatesTheSource`（真实受击得到
     `HurtByTargetGoal` target 后，从不同方向 emit ≥searching 声音：状态=SEARCHING、
     `getTargetUnchecked()==null`、调查点=声源，并按真实 `GoalSelector`/`mob.tick()` 断言
     `InvestigateNoiseGoal` running 且导航到声源所在 block 列）、
     `retaliationTargetIgnoresASingleQuietClue`（target 保留、状态保持 CALM、无调查点、线索
     计数=1、同 sequence 重放被拒、`InvestigateNoiseGoal` 不运行）、
     `retaliationTargetUpgradesOnASecondQuietSequenceInTheWindow`（第二条不同低门槛 sequence
     升级 SEARCHING、清 target、调查点=最新声源、导航到最新声源）与单测
     `existingTargetCountsAsChaseAndOnlyAnUpgradeEntersSearching`（显式
     `HeardResult.IGNORED/ACCEPTED/UPGRADED` 断言）。保留并跑通既有无声反击对照、DWELL 反击、
     COMBAT 低/高噪音测试。`cleanTest build` **396 单测 / 47 类**（395 + 1 条新单测），0 失败
     0 错误 0 跳过；`runGameTest` **`All 269 required tests passed`**（266 + 3 条新 GameTest）。
     两条反向验证（改坏→精确失败→恢复）：① 恢复旧控制器条件（只在 tracked `COMBAT` 退出时清
     target，不覆盖 `CALM` 下的既有反击 target）→ 新 GameTest 两条红：
     `g2xmc:hearing_state_game_test_retaliation_target_yields_to_aloud_sound_and_investigates_the_source:
     the upgrading sound must clear the existing retaliation target, targeted ServerPlayer[...] on tick 0`
     与
     `g2xmc:hearing_state_game_test_retaliation_target_upgrades_on_asecond_quiet_sequence_in_the_window:
     the repeat upgrade must clear the retaliation target, targeted ServerPlayer[...] on tick 0`
     （既有 COMBAT 测试保持绿）；② 把清 target 条件放宽到 `result.accepted()`（单条低响度也清）→
     新 GameTest
     `g2xmc:hearing_state_game_test_retaliation_target_ignores_asingle_quiet_clue:
     a single quiet clue must not clear the retaliation target, targeted null on tick 0`
     以及旧对照 `combat_quiet_is_ignored_and_loud_takes_priority`、新升级用例前置条件同时红。
     两处恢复后重跑 `cleanTest build` 396/47、`runGameTest` **269/269 全绿**，无探针残留。
  5. **仍未做 / NOT RUN（修订三）**：`HURT` 噪音发射点仍未加（待 owner 确认）；真实客户端、
     专用服务端 / 多人同步、真实寻路与追击手感、5 种身体各自攻击表现（骷髅射箭 / 蜘蛛扑咬 /
     苦力怕起爆 / 末影人近战）、遮挡与 FOV 观感、数值平衡、真实专服目录下
     `config/g2xmc-server.json` 读写均 `NOT RUN`。GameTest 只证明无头逻辑，不构成实机 PASS。
- **修订四（PR #93 审核评论 7742432482 的 P2-A + P3 #3，2026-12-15）**：只修「状态在
  `SUSPICIOUS`/`SEARCHING`/`RETURN` 但原版 target goal 又取回目标」；**不改默认值 / 客户端 /
  网络 / 配置键**，不加 Mixin / 反射，不改 `HearingStateMachine` 状态图。
  1. **26.2 实核：末影人为什么能绕过修订三**：`EndermanLookForPlayerGoal` 26.2 是
     `NearestAttackableTargetGoal` 的私有子类（`EnderMan.java:102` 注册）。它的 `canUse()`
     （`EnderMan.java:496-499`）只判 `isBeingStaredBy || isAngryAt`，**没有 timestamp 守卫**；
     `tick()`（`:545-548`）在 `aggroTime` 耗尽后写字段 `this.target = pendingTarget` 再调
     `super.start()` → `NearestAttackableTargetGoal#start`（`NearestAttackableTargetGoal.java:79-82`）
     的 `this.mob.setTarget(this.target)` → **最终仍走 `Mob#setTarget`**（`Mob.java:249-251`
     public 非 final）。此外 `TargetGoal#canContinueToUse`（`TargetGoal.java:70`）也会对缓存
     `targetMob` 再调 `mob.setTarget(target)`，`HurtByTargetGoal#start`（`HurtByTargetGoal.java:61`）
     同样调 `mob.setTarget(...)`；`TargetGoal.targetMob` 字段只被读、不被直接写入目标。
     所以**不必 Mixin / 反射**：在 5 个身体类覆盖 `setTarget` 即可拦截所有目标获取入口。
  2. **落点（最小修法）**：`Necromorphs.blocksTargetAcquisition(mob, target)`：`target == null`
     一律放行；`HearingController.state(mob)` 为 `SUSPICIOUS` / `SEARCHING` / `RETURN` 时拒绝
     非空 target，`CALM`、未追踪与 `COMBAT` 放行。5 个身体
     （`NecromorphEntity` / `NecromorphEnderman` / `NecromorphSkeleton` / `NecromorphSpider` /
     `NecromorphCreeper`）各自覆盖 `public void setTarget(LivingEntity)`，先查 helper 再
     `super.setTarget(target)`；`setTarget(null)` 仍然生效（`clearTargetForHearing`、
     `targetSelector` 停 goal、`dropDownedTarget` 不受影响）。控制器弱视觉在
     `observeVision` 里**先把状态设成 `COMBAT` 再返回 `CONFIRMED`**，`discover`/`step`/`COMBAT`
     分支随后调用 `mob.setTarget(...)` 时状态已是 `COMBAT`，因此弱视觉确认与 COMBAT 保持
     目标全部放行；`CALM` 下无声音的末影人对视（`EndermanLookForPlayerGoal`）与受击反击
     （`HurtByTargetGoal`）原样保留，**没有删除该 goal**。
  3. **为什么 `RETURN` 也拒绝**：`InvestigateNoiseGoal.activeState()` 在
     `mob.getTargetUnchecked() != null` 时返回 null 并让出移动，`RETURN` 与
     `SUSPICIOUS`/`SEARCHING` 一样由控制器拥有导航；若 `RETURN` 允许外部目标，就会出现
     「状态 `RETURN` 但 AI 在追人」，直到 160 tick 返回超时才自愈。所以三个由控制器
     拥有导航的状态统一拒绝非视觉目标。
  4. **SEARCHING 时被玩家打的口径：抑制，不切 `COMBAT`**。`HurtByTargetGoal` 的
     `mob.setTarget(lastHurtByMob)` 被 `setTarget` 守卫拒绝，`mob.getTargetUnchecked()` 保持
     null、状态保持 `SEARCHING`（不会出现“SEARCHING 但 target 非空”），`lastHurtByMob` 仍记录、
     `HurtByTargetGoal` 因 `targetMob` 为 null 在下一 tick 自行停下；不选“受击即切 COMBAT”
     是因为那会把状态机从纯听/视觉裁决扩大成伤害转移，且与「只有弱视觉确认/既有目标进 COMBAT」
     的修订一/二口径冲突。实机里同一击不会在之后自动反击，玩家在回到 `CALM` 后再打一下
     （timestamp 变化）仍会正常反击。5 个身体都经由自己的 `setTarget` 覆盖，口径一致。
  5. **顺手 P3 #1**：`Necromorphs` 类 javadoc 里过时的「those existing targets are not cleared by
     the hearing controller」改为修订三/四的实际口径（升级声音清目标、控制器拥有导航时拒绝
     非视觉目标）。
  6. **测试（修订四）**：新增 3 条 GameTest，保留 #93 的 3 条与所有既有测试：
     - `endermanRetaliationTargetYieldsToALoudSoundAndStaysCleared`：末影人用真实受击经
       `HurtByTargetGoal` 拿到 target（前置断言 `isAngryAt` 为真，即 `EndermanLookForPlayerGoal`
       会持续重试），emit ≥searching 声源 → `SEARCHING`、target null、调查点=声源、
       `InvestigateNoiseGoal` running 并导航到声源列；随后再跑 **25 个真实 `mob.tick()` +
       controller tick**（覆盖 `adjustedTickDelay(5)`→`reducedTickDelay(5)` 约 3–6 tick 的重取窗口），
       每 tick 断言 target 仍 null、状态仍 `SEARCHING`、`InvestigateNoiseGoal` 仍 running，
       且若仍在导航则目标仍是声源列。
     - `calmEndermanStareStillAcquiresATarget`：CALM、无声音，玩家在 3 格前注视末影人眼睛，
       真实 `mob.tick()` 后 `getTargetUnchecked() == player`，证明没有删掉对视行为。
     - `searchingBodySuppressesARetaliationTargetForEveryBodyType`：对 5 个身体逐一在
       `SEARCHING` 状态下真实 `hurtServer(playerAttack)`，跑 12 tick，逐 tick 断言 target 仍 null
       且状态仍 `SEARCHING`（选定“抑制”口径，不是切 COMBAT）。
     `cleanTest build` **396 单测 / 47 类**（0 失败 0 错误 0 跳过，无新增单测），
     `runGameTest` **`All 272 required tests passed`**（269 + 3 条新 GameTest）。
     **反向验证（去掉抑制 → 精确失败 → 恢复）**：把 `blocksTargetAcquisition` 临时改成恒
     `return false`（旧行为）→ `2 required tests failed`：
     `g2xmc:hearing_state_game_test_enderman_retaliation_target_yields_to_aloud_sound_and_stays_cleared:
     the loud sound took priority over the enderman chase: InvestigateNoiseGoal must actually be running on tick 0`
     （末影人在重取窗口内被 `EndermanLookForPlayerGoal` 重新设目标，调查目标被挡住退出）与
     `g2xmc:hearing_state_game_test_searching_body_suppresses_aretaliation_target_for_every_body_type:
     body type 0 must refuse the retaliation target while SEARCHING, targeted ServerPlayer[...] at tick 1 on tick 0`。
     恢复后重跑 `cleanTest build` 396/47、`runGameTest` **272/272 全绿**，无探针残留。
  7. **仍未做 / NOT RUN（修订四）**：真实客户端、专用服务端 / 多人同步、真实寻路与追击手感、
     5 种身体各自攻击表现（骷髅射箭 / 蜘蛛扑咬 / 苦力怕起爆 / 末影人近战）、遮挡与 FOV 观感、
     数值平衡、真实专服目录下 `config/g2xmc-server.json` 读写、`HURT` 噪音发射点（待 owner）
     均 `NOT RUN`。GameTest 只证明无头逻辑，不构成实机 PASS。
  8. **已取代（D102）**：本条修订四第 4 条「`SEARCHING` 时被玩家打的口径：抑制，不切
     `COMBAT`」已被 **D102（S6-3 受击反击优先于搜索）** 取代——受击现在通过逻辑服务端伤害
     事件直接进入 `COMBAT`、锁定攻击者并记录 LKP，`blocksTargetAcquisition` 仍对**非受击**的
     外部目标在 `SUSPICIOUS`/`SEARCHING`/`RETURN` 拒绝（受击路径先设 `COMBAT` 再设 target，
     因此放行）。修订四第 1–3、5–7 条及其余 D101 口径（非视觉目标拒绝、`CALM` 对视/反击、
     修订三的 COMBAT 声音规则等）保持有效。

## D102 — S6-3 受击反击优先于搜索（Blacklist 式 LKP）

- **日期**：2026-12-16
- **状态**：已实现（Draft PR，分支 `feat/20261216-retaliation-priority`，基线 `main` = `f0d50e8`，
  产品源码同 9b5c9df / #94）；**取代 D101 修订四第 4 条**（`SEARCHING` 受击抑制）；本条只改
  受击这一路，不新增配置键、不改默认值、不改客户端/网络/渲染/依赖/版本/Mixin。
- **背景 / 参考**：用户明确要求“受击反击优先于搜索”。参考《细胞分裂：黑名单》
  （Splinter Cell: Blacklist）的潜行感知设计（GameAIPro2 ch.28 / GDC 2014 “Modeling Perception
  and Awareness in Splinter Cell: Blacklist”）：感知/警觉是分级状态（suspicious → search →
  combat），声音事件有优先级与响度，安静事件不打断更高优先级状态；被击中会暴露攻击者方位并
  进入 combat/反击；丢失视线后不持续追踪不可见目标，而是去**最后已知位置（Last Known
  Position, LKP）**搜索，最后回到巡逻/返回；搜索/返回期间出现更高优先级事件（受击）应切换，
  而不是维持“看起来在搜索但实际不对”的假状态。本项目不实现 Blacklist 的视觉骨骼/掩体/群体
  对话等，只把上述原则映射到现有 `HearingController`/`HearingStateMachine`（已有
  `lastConfirmedTargetPos` 与 `targetLoss.ticks=20` 丢视线 → `SEARCHING` LKP）。
- **伤害事件入口（26.2 实核，Fabric API 优先，无 Mixin/反射）**：
  - 使用 `ServerLivingEntityEvents.AFTER_DAMAGE`（`.dev-sources/deps/fabric-api/
    fabric-entity-events-v1/net/fabricmc/fabric/api/entity/event/v1/ServerLivingEntityEvents.java:56`）。
    其 javadoc 明确：由 `LivingEntity#hurtServer` 在伤害应用后（或护盾格挡后）触发、仅服务端、
    致死死伤不触发；`damageTaken` 是实际承受的伤害（已计护盾等，未计护甲减伤）。在
    `G2xmc.onInitialize()` 调 `HearingController.init()` 注册；5 个身体无需各自挂钩。
  - **触发条件**（`HearingController.afterDamage`，包内可见以便 GameTest 直接驱动零伤害守卫）：
    `damageTaken > 0`（完全格挡/零实际伤害 `<= 0` 忽略，避免纯格挡误触）；受伤实体是 `Mob`
    且 `instanceof NecromorphMob`、处于 `ServerLevel`、alive 且未 removed；`source.getEntity()`
    是 `LivingEntity` 且通过控制器既有 `validTarget`（alive/未 removed、同维度、非创造/旁观、
    非 `NecromorphMob`、`mob.canAttack` 含 `Necromorphs.canAttack`，倒地玩家不算）。无攻击者
    （摔落、火、无主伤害/爆炸）或无效攻击者（倒地/创造/旁观玩家、另一具尸变体、异维度、已死）
    一律忽略，不改变状态。致命一击不触发事件（已死身体不反击）。
- **状态迁移（受击最高优先级）**：
  - 新 `HearingStateMachine.onAttacked(state, attackerId, attackerPos, currentPos)`：无论当前是
    `CALM`/`SUSPICIOUS`/`SEARCHING`/`COMBAT`/`RETURN`，立即 → `COMBAT`；`targetId = attacker
    UUID`、`lastConfirmedTargetPos = attacker.position()`、`targetLostTicks = 0`；清
    `investigatePoint = null`、`phase = NONE`、`phaseTicks = 0`；清视觉确认进度/候选；清
    `recentClues`（受击覆盖搜索，旧 sound 线索不得残留升级）；**保留** `lastConsumedSequence`
    去重语义（受击不是声音，已消费 sequence 重放仍被拒）；`anchor` 仅当为 null 时记录
    `currentPos`（已有 anchor 保留，供 COMBAT→LKP SEARCHING→RETURN 使用）。
  - 新 `HearingController.retaliate(mob, attacker)`：`STATES` 无跟踪状态时新建并放入（`COMBAT`
    不属于可丢弃的 CALM）；**先**由状态机进入 `COMBAT`，**再** `mob.setTarget(attacker)`，
    因此 5 个身体的 `setTarget` 覆盖（`Necromorphs.blocksTargetAcquisition`）放行；
    `HurtByTargetGoal` 保留且不被阻断。已有 `COMBAT` 追 A 时被 B 打：目标切到 B、LKP 更新为 B
    位置、丢视线计时清零（Blacklist 式“受击暴露攻击者方位”）。
  - `InvestigateNoiseGoal` 在 `COMBAT` 或存在 target 时让出导航（既有 `activeState()` 行为），
    受击后真实 `GoalSelector` 的攻击 Goal（如 `MeleeAttackGoal`）可运行。
  - 受击后若丢失视线：沿用 `hearing.targetLoss.ticks`（默认 20）→ 清 target → `SEARCHING`
    去 `lastConfirmedTargetPos`（LKP），不持续追不可见目标；随后 `RETURN` 回 anchor，这是
    Blacklist LKP 映射。不新增配置键，复用既有 `targetLoss.ticks`。
- **优先级（明确口径）**：
  1. **受击反击 > 搜索/返回**（`SUSPICIOUS`/`SEARCHING`/`RETURN`）——这是 D102 相对 D101
     修订四的唯一裁决变化：旧「`SEARCHING` 受击抑制 target、保持 `SEARCHING`」被取代。
  2. 既有 D101 规则保持：`COMBAT` 期间低响度单条杂音不打断；达到升级条件的新声音仍按 D101
     优先（loudness ≥ searching 或窗口内不同 sequence 达 `repeat.count` → 清 target/停 target
     goals → `SEARCHING` 导航声源）。受击进入 `COMBAT` 后沿用同一套 COMBAT 声音规则，不另设
     屏蔽（默认不改 D101 的 COMBAT 规则）。
  3. `blocksTargetAcquisition` 对**非受击**的外部 target 获取（末影人对视、旧 target goal 等）
     在 `SUSPICIOUS`/`SEARCHING`/`RETURN` 仍拒绝；`CALM` 与 `COMBAT` 放行；受击路径通过先进入
     `COMBAT` 放行，`setTarget(null)` 始终放行。
- **测试（本机，JDK 25，基线 `f0d50e8`）**：
  - `cleanTest build` **398 单测 / 47 类**，0 失败 0 错误 0 跳过（396 + 2 条新单测：
    `HearingStateMachineTest > aHitEntersCombatWithTheAttackerFromEveryAlertState`（5 状态逐一
    断言 COMBAT/target/LKP/清阶段与线索/清视觉进度/保留或捕获 anchor/保留已消费 sequence）与
    `aSecondAttackerReplacesTheTargetAndResetsTheLossTimer`（COMBAT 丢视线 5 tick 后 B 受击 →
    target/LKP=B、计时清零、再丢 20 tick → SEARCHING LKP=B））。
  - `runGameTest` **`All 278 required tests passed`**（`278 GAME TESTS COMPLETE`，272 基线：
    #94 的 `searchingBodySuppressesARetaliationTargetForEveryBodyType` 按新裁决重命名/改写为
    `searchingBodyRetaliatesAgainstItsAttackerForEveryBodyType`（5 个身体逐一真实 `hurtServer`
    后断言 COMBAT + target=attacker + LKP=攻击者位置 + 清调查点/线索 + `InvestigateNoiseGoal`
    让出 + 12 tick 状态一致），并新增 6 条 GameTest：
    `suspiciousBodyRetaliatesAgainstItsAttackerAndYieldsNavigation`（SUSPICIOUS 真实受击 →
    COMBAT/target/LKP/清调查阶段、真实 GoalSelector 下 `InvestigateNoiseGoal` 让出且
    `MeleeAttackGoal` 可运行）、`returningBodyRetaliatesAgainstItsAttackerAndKeepsItsAnchor`
    （RETURN 受击 → COMBAT 且保留原 anchor）、
    `combatTargetSwitchesToANewAttackerAndResetsTheLossTimer`（追 A 丢视线 5 tick 后被 B 打 →
    target=B/LKP=B/计时清零）、`invalidAttackersAndZeroDamageLeaveTheAlertStateUntouched`
    （倒地玩家、无主伤害、另一尸变体三种无效攻击者以及 `damageTaken=0`/blocked 直接入口 →
    SEARCHING 状态/target/调查点不变）、
    `hitCombatLosesSightAfterGraceAndSearchesTheLastKnownPosition`（受击后丢视线 19 tick 保持、
    第 20 tick 清 target → SEARCHING LKP=受击时攻击者位置，anchor=身体原位置，调查 Goal 恢复）、
    `hitCombatKeepsTheD101SoundPriorityRules`（受击进入 COMBAT 后单条低响度不打断、升级大声按
    D101 清 target → SEARCHING 新声源）。既有 `hurtByTargetRetaliatesAndTheHearingController
    LeavesItAlone` 与 `retaliationTarget*` 系列只把受击后的状态前置从 CALM 更新为 D102 的
    COMBAT（断言未削弱）；其余既有 396 单测 / 272 GameTest 未删除或弱化。
  - **反向验证 1（去掉伤害事件入口）**：临时注释掉 `G2xmc.onInitialize()` 的
    `HearingController.init()` → `10 required tests failed`，关键原文：
    `g2xmc:hearing_state_game_test_searching_body_retaliates_against_its_attacker_for_every_body_type:
    body type 0 hit while SEARCHING must switch to COMBAT: a hit must enter COMBAT, was SEARCHING on tick 0`；
    `g2xmc:hearing_state_game_test_suspicious_body_retaliates_against_its_attacker_and_yields_navigation:
    a hit while SUSPICIOUS must switch to COMBAT: a hit must enter COMBAT, was SUSPICIOUS on tick 0`；
    `g2xmc:hearing_state_game_test_returning_body_retaliates_against_its_attacker_and_keeps_its_anchor:
    a hit while RETURN must switch to COMBAT: a hit must enter COMBAT, was RETURN on tick 0`；
    `g2xmc:hearing_state_game_test_combat_target_switches_to_anew_attacker_and_resets_the_loss_timer:
    a second attacker must replace the existing chase: the attacker must be the tracked target, was <UUID> on tick 0`；
    `g2xmc:hearing_state_game_test_hit_combat_keeps_the_d101sound_priority_rules:
    the body must have a tracked alert state on tick 0`。
  - **反向验证 2（恢复旧 `blocksTargetAcquisition` 恒拒绝）**：临时把 `blocksTargetAcquisition`
    改成任意非空 target 都返回 true → `19 required tests failed`，受击目标测试精确失败：
    `g2xmc:hearing_state_game_test_searching_body_retaliates_against_its_attacker_for_every_body_type:
    body type 0 hit while SEARCHING must switch to COMBAT: the body must target its attacker, targeted null on tick 0`；
    `g2xmc:hearing_state_game_test_suspicious_body_retaliates_against_its_attacker_and_yields_navigation:
    a hit while SUSPICIOUS must switch to COMBAT: the body must target its attacker, targeted null on tick 0`；
    `g2xmc:hearing_state_game_test_returning_body_retaliates_against_its_attacker_and_keeps_its_anchor:
    a hit while RETURN must switch to COMBAT: the body must target its attacker, targeted null on tick 0`；
    `g2xmc:hearing_state_game_test_hurt_by_target_retaliates_and_the_hearing_controller_leaves_it_alone:
    the hit must arm COMBAT toward the attacker: the body must target its attacker, targeted null on tick 0`；
    `g2xmc:hearing_state_game_test_hit_combat_keeps_the_d101sound_priority_rules:
    the hit must arm COMBAT: the body must target its attacker, targeted null on tick 0`。
    两处恢复后重跑 `cleanTest build` 398/47、`runGameTest` **278/278 全绿**，无探针残留。
- **仍未做 / NOT RUN**：真实客户端、专用服务端 / 多人同步、真实寻路与追击手感、5 种身体各自
  攻击表现（骷髅射箭 / 蜘蛛扑咬 / 苦力怕起爆 / 末影人近战）、遮挡与 FOV 观感、数值平衡、真实
  专服目录下 `config/g2xmc-server.json` 读写、`HURT` 噪音发射点（仍待 owner）均 `NOT RUN`。
  GameTest 只证明无头逻辑，不构成实机 PASS。
- **编号说明**：D101 已占用；本条按 **D102** 落地；下一号 **D103**。

## D103 — 服务端配置：combat 模块（downed/session）

- **日期**：2026-12-16
- **状态**：已实现（Draft PR，分支 `feat/20261216-combat-config` / `.wt/combat-config`，基线 `main` = `554887b`，产品源码同 `d5ee5b2` + #99 测试夹具）。按 `docs/PLAN.md` §10 的「服务端配置按模块迁移」，本轮只迁移 `combat.downed` 与 `combat.session` 的 5 个值：**默认值与玩法平衡严格保持现状，不改客户端/网络/渲染/依赖/版本/Mixin**。
- **背景**：D101 建立了服务端统一配置 `config/g2xmc-server.json`（`hearing`/`noise`），并规定存量参数按模块逐个迁移、不塞进无关 PR。`Downed` 与 `CombatSession` 的 5 个常量仍是硬编码，运维/调试无法在不改代码的情况下调整倒地超时、救起比例、友军半径、重进冷却与退出回血窗口；本轮只把这 5 个值接入同一配置入口。
- **JSON 形状 / 键名 / 单位 / 默认 / 范围**：

  ```json
  {
    "combat": {
      "downed": {
        "timeoutTicks": 200,
        "reviveHealthFraction": 0.20,
        "allyRadius": 8.0
      },
      "session": {
        "reentryCooldownTicks": 600,
        "exitRegenWindowTicks": 200
      }
    }
  }
  ```

  | 配置键 | 默认 | 单位 / 范围 |
  | --- | ---: | --- |
  | `combat.downed.timeoutTicks` | 200 | tick，1–1200 |
  | `combat.downed.reviveHealthFraction` | 0.20 | 比例（`maxHealth × fraction`），0.0–1.0 |
  | `combat.downed.allyRadius` | 8.0 | 格，0.0–64.0 |
  | `combat.session.reentryCooldownTicks` | 600 | tick，0–2400（0 = 关闭冷却） |
  | `combat.session.exitRegenWindowTicks` | 200 | tick，0–1200（0 = 关闭窗口） |

- **默认值唯一来源**：`ServerConfig.Combat.Downed.DEFAULTS` 直接引用
  `Downed.TIMEOUT_TICKS` / `Downed.REVIVE_HEALTH_FRACTION` / `Downed.ALLY_RADIUS`，
  `ServerConfig.Combat.Session.DEFAULTS` 直接引用
  `CombatSession.REENTRY_COOLDOWN_TICKS` / `CombatSession.EXIT_REGEN_WINDOW_TICKS`；
  现有 public 常量保留（测试/兼容用）并注明是配置默认值，避免两份真值漂移。
  `ServerConfig.DEFAULTS` 包含 `Combat.DEFAULTS`；`ServerState.reset` 既有的
  `ServerConfig.reset()` 会自动恢复默认；`ServerConfig.apply` 的日志追加 5 个 combat 当前值。
- **非法值处理**：缺文件/缺 `combat` 模块/缺 `downed`/`session` 子节/缺键 → 静默默认；
  `downed`/`session` 或 `combat` 不是对象 → WARN + 该节默认；类型错误（字符串/布尔/对象/小数
  写进整数字段等）→ WARN + 该项默认；数值越界 → WARN + 夹取到声明范围（含上下界可达）；
  记录构造器同样校验范围/有限值（解析后二次兜底）。
- **代码接线**：`Downed.tick(player, allyNearby)` 的超时比较读
  `ServerConfig.current().combat().downed().timeoutTicks()`；`Downed.revive` 用
  `getMaxHealth() * reviveHealthFraction` 且不低于 `FLOOR_HEALTH`（并保持 `≤ getMaxHealth()`）；
  `Downed.hasNearbyAlly` 用 `allyRadius` 的平方比较；`CombatSession.withinReentryCooldown` /
  `withinExitRegenWindow` 读 `ServerConfig.current().combat().session()` 对应 tick；
  `within(player, ticks)` 原样保留（`ticks = 0` 时 `elapsed < 0` 恒假，即关闭该窗口）。
  `Downed` / `CombatSession` 不缓存配置，每次调用都读 `ServerConfig.current()`（逻辑服务端线程），
  与 `HearingController` 的配置口径一致。
- **本轮未迁移（后续模块，另开 D104+）**：`CombatRoll`、`AimState`、`WeaponSwap`、
  `CombatEating`、`CombatBackpack`、`CombatResources`、伤害/护甲常量等**不在本轮**；
  不一次性全迁。`docs/PLAN.md` §10 已记录当前迁移进度（`hearing`/`noise` = D101，
  `combat.downed`/`combat.session` = D103）与上述后续模块清单。
- **测试（本机 JDK 25，`.wt/combat-config`，基线 `554887b`）**：
  - `cleanTest build` **402 单测 / 47 类**（0 失败 0 错误 0 跳过；基线 398 + 4 条新单测，全部在
    `ServerConfigTest`：`combatDefaultsMatchTheShippedConstantsAndMissingSectionsFallBack`
    断言 5 个默认值等于现有常量且缺模块/缺节回退；`partialCombatConfigOnlyChangesNamedKeysAndLeavesOtherModulesAlone`
    断言半缺只改点名键且 hearing/noise 互不影响、反向亦成立；`combatWrongTypesFallBackToDefaults`
    覆盖错类型与非对象节；`combatOutOfRangeValuesAreClamped` 覆盖 5 个键上下界夹取与边界值可用）。
    既有 `applyInstallsTheModelAndResetRestoresDefaults` 追加 combat 当前值/恢复默认断言。
  - `runGameTest` **`All 282 required tests passed`**（`282 GAME TESTS COMPLETE`；基线 278 + 4 条新
    GameTest，复用 `SliceGameTest` 现有 downed/session 夹具）：`configuredDownedTimeoutChangesTheExpiryTick`
    （默认 200 在第 5 tick 不超时；配置 `timeoutTicks=5` 第 4 tick 不超时、第 5 tick 超时）、
    `configuredReviveFractionRestoresTheConfiguredFraction`（默认 0.20；配置 0.5 → 0.5×maxHealth；
    配置 0.0 → 仍不低于 `FLOOR_HEALTH`）、`configuredAllyRadiusChangesTheNearbyAllyResult`
    （10 格友军在默认 8 格外为 false，配置 12 为 true，配置 2 又为 false）、
    `configuredSessionWindowsChangeThePredicates`（默认 0 tick 时两个窗口为 true；配置两者为 0
    后 `within…` 均翻转为 false；配置 5/10 后按 4/5/9/10 tick 精确翻边界）。既有 downed/session
    测试全部保留并通过，默认行为不变。
  - **反向验证（改坏 → 精确失败 → 恢复；3 条）**：
    1. 把 `Downed.tick` 的超时读回常量 `TIMEOUT_TICKS` → GameTest 精确失败：
       `- g2xmc:slice_game_test_configured_downed_timeout_changes_the_expiry_tick: configured timeoutTicks=5 must expire exactly on tick 5 on tick 0`（`1 required tests failed`）；
    2. 把 `CombatSession.withinReentryCooldown` 读回常量 `REENTRY_COOLDOWN_TICKS` → GameTest 精确失败：
       `- g2xmc:slice_game_test_configured_session_windows_change_the_predicates: configured reentryCooldownTicks=0 must disable the cooldown on tick 0`（`1 required tests failed`）；
    3. 临时去掉 `allyRadius` 的越界夹取（解析上限 64→128，并同步放宽记录构造器校验）→ 单测精确失败：
       `ServerConfigTest > combatOutOfRangeValuesAreClamped() FAILED — org.opentest4j.AssertionFailedError: allyRadius above 64 clamps to 64.0 ==> expected: <64.0> but was: <99.0>`。
    三处恢复后重跑 `cleanTest build` **402/47**、`runGameTest` **282/282 全绿**，无探针/日志残留。
- **NOT RUN / 不声称**：真实客户端、专用服务端/多人同步、真实专服目录下
  `config/g2xmc-server.json` 读写与 `-Dg2xmc.config` 外部路径实跑、配置热重载（本设计只在
  `SERVER_STARTING` 读取一次，不热改）、真实游戏内手感/数值平衡、其它已迁移模块在真实环境中的
  交互；`runGameTest` 只证明无头逻辑，不构成实机 PASS。
- **编号说明**：D102 已占用；本条按 **D103** 落地；下一号 **D104**。

## D104 — 服务端配置：combat.roll 模块

- **日期**：2026-12-16
- **背景**：按 D101/D103 的“服务端配置按模块迁移”要求，迁移 `CombatRoll` 的 5 个现有参数；默认值严格保持现状，不改玩法平衡。
- **键/默认/范围**（JSON 位于 `combat.roll`）：
  - `combat.roll.invulnerableTicks` = 8（tick，0–100）
  - `combat.roll.slideInvulnerableTicks` = 6（tick，0–100）
  - `combat.roll.speed` = 1.2（格/tick，0.0–4.0）
  - `combat.roll.slideSpeed` = 1.55（格/tick，0.0–4.0）
  - `combat.roll.cooldownTicks` = 20（tick，1–240）
- **决策**：默认值直接引用现有 `CombatRoll` public 常量，避免两份真值；`CombatRoll.act` 读配置的速度与无敌 tick，`cooldownTicks` 读配置基数并保留 `max(1, round(base*(1+percent)))`；缺省/缺键→默认、错误类型 WARN+默认、越界 WARN+夹取；`apply` 日志含 roll 值，`reset` 恢复。
- **未迁移**：`AimState`、`WeaponSwap`、`CombatEating`、`CombatBackpack`、`CombatResources`、伤害/护甲常量；后续另开 D105+，不批量迁移。
- **测试**：`ServerConfigTest` 新增 4 条（默认对齐常量、半缺只改点名键、错类型回退、越界夹取），并在 apply 测试追加 roll 字段；`SliceGameTest` 新增 `configuredRollSettingsChangeTheMoveAndCooldown`（非默认 33/44/2.0/2.5/7 改变 roll 无敌/速度/冷却与 slide 无敌/速度）。本机 **406 单测 / 47 类、`All 283 required tests passed`**；反向验证：把 `CombatRoll` 的速度读回常量 `ROLL_SPEED/SLIDE_SPEED` → `configuredRollSettingsChangeTheMoveAndCooldown` 精确失败（`1 required tests failed`，断言 `configured speed=2.0 must apply`），恢复后 283/283 全绿。
- **NOT RUN**：真实客户端、专服/多人、真实配置冷启动/外部路径/热重载、手感/平衡；GameTest 只证明无头逻辑。
- **编号说明**：D103 已占用；本条按 **D104** 落地；下一号 **D105**。

## D105 — 服务端配置：combat.aim/swap 模块

- **日期**：2026-12-16
- **背景**：继续按 D101/D103 的“服务端配置按模块迁移”要求，迁移 `AimState` 与 `WeaponSwap` 的 3 个现有参数；默认值严格保持现状，不改玩法平衡。
- **键/默认/范围**（JSON 位于 `combat.aim` / `combat.swap`）：
  - `combat.aim.raiseTicks` = 4（tick，1–100）
  - `combat.aim.stillSpeedSqr` = 0.0025（速度平方阈值，0.0–1.0）
  - `combat.swap.baseTicks` = 6（tick，1–20；`WeaponSwap.MAX_SWAP_TICKS=20` 仍是硬上限）
- **决策**：默认值直接引用 `AimState.RAISE_TICKS`/`AimState.STILL_SPEED_SQR`/`WeaponSwap.BASE_SWAP_TICKS` 现有 public 常量；`AimState.progress/tick/isStill` 与 `WeaponSwap.swapTicks` 读 `ServerConfig.current().combat()`（不缓存）；缺省/缺键→默认、错误类型 WARN+默认、越界 WARN+夹取；`apply` 日志含 aim/swap 值，`reset` 恢复。
- **未迁移**：`CombatEating`、`CombatBackpack`、`CombatResources`、伤害/护甲常量；后续另开 D106+，不批量迁移。
- **测试**：`ServerConfigTest` 新增 4 条（默认对齐常量、半缺只改点名键、错类型回退、越界夹取），apply 测试追加 aim/swap 字段；`SliceGameTest` 新增 `configuredAimAndSwapSettingsChangeBehavior`（raiseTicks 8 第 8 tick 才满、stillSpeedSqr 0.5 的 0.6/0.8 速度对照、swap baseTicks 10）。本机 **410 单测 / 47 类、`All 284 required tests passed`**；反向验证：把 `AimState.tick` 读回常量 `RAISE_TICKS` → `configuredAimAndSwapSettingsChangeBehavior` 精确失败（`1 required tests failed`），恢复后 284/284 全绿。
- **NOT RUN**：真实客户端、专服/多人、真实配置冷启动/外部路径/热重载、手感/平衡；GameTest 只证明无头逻辑。
- **编号说明**：D104 已占用；本条按 **D105** 落地；下一号 **D106**。

## D106 — 服务端配置：combat.eating/backpack 模块

- **日期**：2026-12-16
- **背景**：继续按 D101/D103 的“服务端配置按模块迁移”要求，迁移 `CombatEating`/`CombatBackpack` 的 2 个现有 TTL 参数；默认值严格保持现状，不改玩法平衡。
- **键/默认/范围**（JSON 位于 `combat.eating` / `combat.backpack`）：
  - `combat.eating.requestTtlTicks` = 200（tick，1–1200）
  - `combat.backpack.sessionTicks` = 600（tick，1–2400）
- **决策**：默认值直接引用 `CombatEating.REQUEST_TTL_TICKS`/`CombatBackpack.SESSION_TICKS` 现有 public 常量；`CombatEating.startIn` 的请求去重 TTL 与 `CombatBackpack.open` 的会话到期时间读 `ServerConfig.current().combat()`（不缓存）；缺省/缺键→默认、错误类型 WARN+默认、越界 WARN+夹取；`apply` 日志含 eating/backpack 值，`reset` 恢复。
- **未迁移**：`CombatResources` 与伤害/护甲常量；后续另开 D107+，不批量迁移。
- **测试**：`ServerConfigTest` 新增 4 条（默认对齐常量、半缺只改点名键、错类型回退、越界夹取），apply 测试追加 eating/backpack 字段；`SliceGameTest` 新增 `configuredBackpackSessionTicksChangeTheExpiry`（默认 >20 tick；配置 sessionTicks=25 后到期 ≤25；requestTtlTicks=15 生效）。本机 **414 单测 / 47 类、`All 285 required tests passed`**；反向验证：把 `CombatBackpack.open` 读回常量 `SESSION_TICKS` → `configuredBackpackSessionTicksChangeTheExpiry` 精确失败（`1 required tests failed`），恢复后 285/285 全绿。
- **NOT RUN**：真实客户端、专服/多人、真实配置冷启动/外部路径/热重载、手感/平衡；GameTest 只证明无头逻辑。
- **编号说明**：D105 已占用；本条按 **D106** 落地；下一号 **D107**。

## D107 — 服务端配置：combat.resources 模块

- **日期**：2026-12-16
- **背景**：继续按 D101/D103 的“服务端配置按模块迁移”要求，迁移 `CombatResources` 当前被玩法逻辑消费的 12 个参数；默认值严格保持现状，不改玩法平衡。`SPRINT_COST_PER_SECOND` 目前无任何消费点，因此不迁入配置（避免“配置了但无效”）。
- **键/默认/范围**（JSON 位于 `combat.resources`）：
  - `baseStamina` = 100.0（1–10000）
  - `staminaRegenPerSecond` = 12.0（0–1000）
  - `baseStaminaDelaySeconds` = 1.2（0–60）
  - `rollCost` = 15.0（0–10000）
  - `slideCost` = 10.0（0–10000）
  - `shieldRegenPerSecond` = 2.0（0–1000）
  - `baseShieldDelaySeconds` = 5.0（0–60）
  - `shieldArcDegrees` = 120.0（0–360）
  - `painCapFraction` = 0.50（0–10）
  - `painDecayPerSecond` = 2.0（0–1000）
  - `painStunMovePenalty` = -0.6（-1–0）
  - `painStunReleaseFraction` = 0.5（0–1）
- **决策**：默认值直接引用 `CombatResources` 现有 public 常量；`CombatResources` 的容量/延迟/回复/疼痛/硬直、`CombatRoll` 的翻滚/滑铲消耗、`DamagePipeline` 的护盾弧读 `ServerConfig.current().combat().resources()`（不缓存）；缺省/缺键→默认、错误类型 WARN+默认、越界 WARN+夹取；`apply` 日志含 12 个值，`reset` 恢复。
- **未迁移**：未使用的 `SPRINT_COST_PER_SECOND` 与伤害/护甲常量；后续另开 D108+，不批量迁移。
- **测试**：`ServerConfigTest` 新增 4 条（默认对齐常量、半缺只改点名键、错类型回退、越界夹取），apply 测试追加资源字段；`SliceGameTest` 新增 `configuredCombatResourcesChangeDelaysAndRollCost`（默认延迟 >20 tick；配置 stamina/shield 延迟 2.0/1.0 秒后为 ≥40/≤20 tick；rollCost=30 实际扣 30）。本机 **418 单测 / 47 类、`All 286 required tests passed`**；反向验证：把 `staminaDelayTicks` 读回常量 `BASE_STAMINA_DELAY_SECONDS` → `configuredCombatResourcesChangeDelaysAndRollCost` 精确失败（`1 required tests failed`），恢复后 286/286 全绿。
- **NOT RUN**：真实客户端、专服/多人、真实配置冷启动/外部路径/热重载、手感/平衡；GameTest 只证明无头逻辑。
- **编号说明**：D106 已占用；本条按 **D107** 落地；下一号 **D108**。

## D108 — 服务端配置：combat.damage 模块

- **日期**：2026-12-16
- **背景**：完成 D107 留下的“伤害/护甲流水线常量”迁移。护甲规则本身已在 `armor.json`/`ArmorRules` 数据中，不在 Java 常量；本轮迁移 `DamagePipeline` 与 `CriticalHit` 的 5 个已消费伤害常量，默认行为不变。
- **键/默认/范围**（JSON 位于 `combat.damage`）：
  - `painFraction` = 0.30（0–1）
  - `critMultiplier` = 1.5（1–10）
  - `weakPointHeight` = 0.75（0–1）
  - `backstabArcDegrees` = 60.0（0–360）
  - `backstabMultiplier` = 1.5（1–10）
- **决策**：默认值直接引用 `DamagePipeline.PAIN_FRACTION`、`CriticalHit.BASE_CRIT_MULTIPLIER`/`WEAK_POINT_HEIGHT`/`BASE_BACKSTAB_ARC_DEGREES`/`BACKSTAB_MULTIPLIER`；`DamagePipeline.apply` 的疼痛延迟、`CriticalHit.isWeakPoint`/`backstabMultiplier`/`multiplier` 读 `ServerConfig.current().combat().damage()`（不缓存）；缺省/缺键→默认、错误类型 WARN+默认、越界 WARN+夹取；`apply` 日志含 5 个值，`reset` 恢复。
- **未迁移**：`SPRINT_COST_PER_SECOND` 仍无消费点，不迁。其余战斗数值（近战/后坐力/危险区等）未在本轮范围，后续按需另行决策。
- **测试**：`ServerConfigTest` 新增 4 条（默认对齐常量、半缺只改点名键、错类型回退、越界夹取），apply 测试追加 damage 字段；`SliceGameTest` 新增 `configuredDamageSettingsChangePainAndCriticalRules`（painFraction=0.5 时 10 点肉体伤害 5 延迟/5 进 HP；weakPointHeight=0.5 时 0.6 高度暴击；critMultiplier=2.0；backstabArc=120/multiplier=2.5 在 130° 生效）。本机 **422 单测 / 47 类、`All 287 required tests passed`**；反向验证：把 `DamagePipeline` 疼痛比例读回常量 `PAIN_FRACTION` → `configuredDamageSettingsChangePainAndCriticalRules` 精确失败（`1 required tests failed`），恢复后 287/287 全绿。
- **NOT RUN**：真实客户端、专服/多人、真实配置冷启动/外部路径/热重载、手感/平衡；GameTest 只证明无头逻辑。
- **编号说明**：D107 已占用；本条按 **D108** 落地；下一号 **D109**。

## D109 — 服务端配置：combat.melee/recoil 模块

- **日期**：2026-12-17
- **背景**：继续服务端配置按模块迁移，把近战与后坐力的 4 个已消费战斗参数移入 `combat.melee`/`combat.recoil`；默认行为不变。此前提到的既有 GameTest `succeedWhen` 时序偶发仍属独立测试稳定性问题，本轮不改测试机制。
- **键/默认/范围**（JSON 位于 `combat.melee` / `combat.recoil`）：
  - `combat.melee.reach` = 3.0（0.5–10）
  - `combat.melee.minFacing` = 0.5（-1–1）
  - `combat.melee.staminaCost` = 10.0（0–1000）
  - `combat.recoil.recoveryPerTick` = 0.65（0–1）
- **决策**：默认值直接引用 `QuickMelee.REACH`/`MIN_FACING`/`STAMINA_COST` 与 `Recoil.RECOVERY_PER_TICK`；`QuickMelee.attack`/`findTarget` 与 `Recoil.recover`/`tick` 读 `ServerConfig.current().combat()`（不缓存）；缺省/缺键→默认、错误类型 WARN+默认、越界 WARN+夹取；`apply` 日志含 4 个值，`reset` 恢复。
- **未迁移**：`SPRINT_COST_PER_SECOND` 仍无消费点，不迁；其余战斗数值（如 `DangerZones` 等）后续按需另行决策。
- **测试**：`ServerConfigTest` 新增 4 条（默认对齐常量、半缺只改点名键、错类型回退、越界夹取），apply 测试追加 melee/recoil 字段；`SliceGameTest` 新增 `configuredMeleeAndRecoilSettingsChangeBehavior`（recoveryPerTick=0.25 时 10° 留 7.5°；staminaCost=20 实际扣 20；reach=4.5/minFacing=0.25 生效）。本机 **426 单测 / 47 类、`All 288 required tests passed`**；反向验证：把 `QuickMelee` 耐力消耗读回常量 `STAMINA_COST` → `configuredMeleeAndRecoilSettingsChangeBehavior` 精确失败（`1 required tests failed`），恢复后 288/288 全绿。
- **NOT RUN**：真实客户端、专服/多人、真实配置冷启动/外部路径/热重载、手感/平衡；GameTest 只证明无头逻辑。
- **编号说明**：D108 已占用；本条按 **D109** 落地；下一号 **D110**。

## D110 — 服务端配置：combat.dangerZone 模块

- **日期**：2026-12-17
- **背景**：继续按 D101/D103 的服务端配置按模块迁移，把 `DangerZones` 的 3 个已消费参数移入 `combat.dangerZone`；默认值/行为不变。为保持“默认值常量唯一来源”，给原先硬编码的 4.0 伤害补了 `DangerZones.STRIKE_DAMAGE` 常量。
- **键/默认/范围**（JSON 位于 `combat.dangerZone`）：
  - `telegraphTicks` = 30（1–200）
  - `defaultRadius` = 4.0（0.5–32）
  - `damage` = 4.0（0–100）
- **决策**：默认值引用 `DangerZones.TELEGRAPH_TICKS`/`DEFAULT_RADIUS`/`STRIKE_DAMAGE`；`DangerZones.announce` 读警告 tick，`DangerZones.strike` 读伤害，`NecromorphEntity` 的精英砸地读默认半径；缺省/缺键→默认、错误类型 WARN+默认、越界 WARN+夹取；`apply` 日志含 3 个值，`reset` 恢复。
- **仍未迁移**：`SPRINT_COST_PER_SECOND`（无消费点）、`Downed.FLOOR_HEALTH`/`SLOW_AMOUNT`、`CombatSession.MIN_HUNGER_FRACTION`/`FULL_HUNGER`；后续按模块另行决策。
- **测试**：`ServerConfigTest` 新增 4 条 + apply 扩充；`SliceGameTest` 新增 `configuredDangerZoneSettingsChangeTelegraphAndDamage`（telegraphTicks=5 时 4 tick 未爆、第 5 tick 命中；damage=7 扣血；defaultRadius=2.0 生效）。本机 **430 单测 / 47 类、`All 289 required tests passed`**；反向验证：把 `announce` 读回 `TELEGRAPH_TICKS` → 新测试精确失败（`1 required tests failed`），恢复后 289/289。首跑/恢复后复跑遇到既有 hearing 夹具偶发（`body type 2`、附近 Chicken），与 D110 无关，复跑通过。
- **NOT RUN**：真实客户端、专服/多人、真实配置冷启动/外部路径/热重载、手感/平衡；GameTest 只证明无头逻辑。
- **编号说明**：D109 已占用；本条按 **D110** 落地；下一号 **D111**。

## D111 — 服务端配置：combat.downed.floorHealth/slowAmount 与 session 饥饿模块

- **日期**：2026-12-17
- **背景**：继续按 D101/D103 的服务端配置按模块迁移，迁移 `Downed`/`CombatSession` 剩余 4 个已消费参数；默认行为/玩法不变。`Downed.SLOW_AMOUNT` 由 private 改 public，使其继续作为默认值唯一来源。
- **键/默认/范围**：
  - `combat.downed.floorHealth` = 1.0（0.1–100）
  - `combat.downed.slowAmount` = -0.85（-1–0）
  - `combat.session.minHungerFraction` = 0.10（0–1）
  - `combat.session.fullHunger` = 20.0（1–20）
- **决策**：默认值引用 `Downed.FLOOR_HEALTH`/`SLOW_AMOUNT` 与 `CombatSession.MIN_HUNGER_FRACTION`/`FULL_HUNGER`；`Downed.enter/revive` 读倒地血量与移动惩罚，`CombatSession.hungerMultiplier/staminaMultiplier` 读饥饿下限与满饥饿值；缺省/缺键→默认、错误类型 WARN+默认、越界 WARN+夹取；`apply` 日志含 4 个值，`reset` 恢复。
- **仍未迁移**：`SPRINT_COST_PER_SECOND` 当前无消费点，不迁。
- **测试**：`ServerConfigTest` 新增 4 条（默认对齐常量、半缺只改点名键、错类型回退、越界夹取），apply 测试追加 downed/session 字段；`SliceGameTest` 新增 `configuredDownedAndHungerSettingsChangeBehavior`（fullHunger=10 时食物 10 给满 stamina 倍率；minHungerFraction=0.25 半饥饿 = 0.625；floorHealth=0.5 时倒地血量钉在 0.5）。本机 **434 单测 / 47 类、`All 290 required tests passed`**；反向验证：把 `Downed.enter` 血量读回常量 `FLOOR_HEALTH` → 新测试精确失败（`1 required tests failed`），恢复后 290/290；期间多次遇到既有 `skeletonKeepsItsBody` / hearing 夹具偶发，均复跑通过。
- **NOT RUN**：真实客户端、专服/多人、真实配置冷启动/外部路径/热重载、手感/平衡；GameTest 只证明无头逻辑。
- **编号说明**：D110 已占用；本条按 **D111** 落地；下一号 **D112**。

## D112 — 噪音调试 HUD 客户端只读列表

- **日期**：2026-12-18
- **背景**：按云端在 issue #120 的首片决定，先接 D97 的只读噪音快照客户端侧；不新增 C2S、世界标记、协议字段或新键位。
- **决策**：
  - 客户端只注册 `g2xmc:noise_hud_v1` 接收器，把最新 `NoiseHudPayload` 存入 `NoiseHudView`；不读取/不写入任何服务端状态。
  - 本地缓存 TTL = `NoiseHud.PERIOD_TICKS × 10 = 200` tick；停发（节流或窗口未变化）不立即清空，超过 TTL 才过期；空 payload 是真实空窗口，会清掉旧条目。
  - 切维度（`AFTER_CLIENT_LEVEL_CHANGE`）与断线（`DISCONNECT`）清空缓存；`NoiseHudOverlay` 左上角显示只读列表（最新在前），不添加世界标记。
  - 门控/协商/频率沿用 D97：`-Dg2xmc.noiseHud=true` + `commands/gamemaster` + `canSend` + 每连接 20 tick/变化时发送；服务端不发清空包，客户端靠 TTL 过期。
- **测试**：`NoiseHudViewTest` 3 条（停发缓存/边界过期、空快照覆盖、清空与时钟回退）；本机 build 437 单测 / 48 类、`compileClientJava` 通过（GameTest 290 条由 CI 复跑确认）。反向验证：把 TTL 边界 `>` 改为 `>=` → `stoppedSendsKeepTheCacheUntilTheLocalGraceExpires` 精确失败，恢复后通过。
- **NOT RUN**：真实客户端渲染/画面、双客户端、专服/多人、`-Dg2xmc.noiseHud` 实机门控与快照过期、切维度/断线实际观感；GameTest 无法验证客户端渲染。
- **编号说明**：D111 已占用；本条按 **D112** 落地；下一号 **D113**。

## D113 — 拆解机首片服务端报价扣物与 scrap 测试链路

- **日期**：2026-12-18
- **背景**：按云端在 issue #119 的首片决定，先做拆解机的服务端报价、扣物、给玩家 `scrap` 测试链路；默认不开放，不做方块/菜单/命令/网络；产出为零或输入不合法时不扣物；固定测试值只用于夹具，不把 15/30/45% 当机台默认值，不改现有 `3 scrap → 6 发` 铸弹。
- **实现**：`dev.g2xmc.player.Disassembly` 提供只读 `quote`（纯 stack 与玩家背包槽两种）与原子 `dismantle`；`Rule(Item input, long scrapPerItem)` 必须由调用方显式提供，无生产默认规则；`Quote.empty()` 与 `Result.Status`（`DISMANTLED`/`INVALID_INPUT`/`ZERO_OUTPUT`）区分拒绝原因；仅 `DISMANTLED` 才 `stack.shrink` 后 `Economy.add(SCRAP)`；没有命令、网络、菜单或方块入口。夹具使用 `g2xmc:junk_valuable` 与固定 5 scrap/item（仅测试值）。
- **测试**：`DisassemblyGameTest.quoteAndDismantleAreAtomicForAllowedInvalidAndZeroOutput` 覆盖报价不扣物、允许项 2→10 scrap、错误物品不扣不增、零产出不扣不增；本机 **437 单测 / 48 类、`All 291 required tests passed`**（`fabric.mod.json` 已登记新 GameTest entrypoint）；反向验证：去掉输入物品校验 → 新测试精确失败（`1 required tests failed`），恢复后 291/291；运行期间遇到既有 hearing 夹具偶发，复跑通过。
- **NOT RUN**：真实方块/菜单/UI、持久化与中断恢复、多人并发争同一件、正式规则/15/30/45%/舍入/天赋、真实客户端验收；下一片再接方块/菜单/持久化。
- **编号说明**：D112 已占用；本条按 **D113** 落地；下一号 **D114**。

## D114 — P4 首片野战外套与已知品质档

- **日期**：2026-12-18
- **背景**：按云端在 issue #118 的首片决定：只做一件现有野战装备 + 一个已知品质档，固定测试来源；不动基础属性、价格、词条或掉落；旧 `QUALITY` 组件已按 D38 移除，按实际读写需求重建 `g2xmc:quality` 并接通存档、同步与客户端显示；未带品质的旧物品保持原行为。
- **实现**：`dev.g2xmc.equipment.EquipmentQuality` 定义解码到的 6 档（`bad/normal/good/very_good/epic/forget`，code 0–5；`CODEC` 按 id 拒绝未知值，`STREAM_CODEC` 按 code 拒绝未知值）；`G2Components.QUALITY` 以 `persistent(...).networkSynchronized(...)` 绑定 item stack；`/g2 kit` 作为固定测试来源给 `field_jacket` 写入 `GOOD`（`LV_3_good`）；客户端 `ItemTooltipCallback` 给带品质的栈追加“品质：<display>”行；基础属性、价格、词条、掉落和其他物品未改。
- **测试**：`EquipmentQualityGameTest.fieldJacketQualitySurvivesSaveAndSyncAndUnmarkedStacksStayOld` 覆盖组件写入、ItemStack persistence 往返、network codec 往返、属性点未变、无组件旧物品保持空品质、未知品质 id 拒绝；本机 **437 单测 / 48 类、`All 292 required tests passed`**；反向验证：把 `EquipmentQuality.setOn` 改为空操作 → 新测试精确失败（`1 required tests failed`），恢复后 292/292。
- **NOT RUN**：真实客户端 tooltip 画面、真实重登存档、多人同步观感；GameTest 只验证组件与编解码；完整品质数值/词条/套装/掉落另开切片。
- **编号说明**：D113 已占用；本条按 **D114** 落地；下一号 **D115**。

## D115 — P4 首片单个 VIT 词条

- **日期**：2026-12-18
- **背景**：按云端 issue #118 的第二片建议：单个 VIT 词条走现有属性通路，换装只结算一次，脱下撤回；固定测试来源仍是 `/g2 kit`；不改基础属性、价格、掉落或词条滚动系统。
- **实现**：`dev.g2xmc.equipment.EquipmentAffix(int vitality)`（范围 1–16；`CODEC` 与 `STREAM_CODEC` 拒绝越界值）；`G2Components.AFFIX`（`g2xmc:affix`）persistent + networkSynchronized；`EffectiveStats.equipmentPoints` 在装备槽扫描中把词条的 `vitality` 合并到 `vit`，不重写 `STAT_POINTS`，因此沿用现有 `StatRecompute` 指纹/节流路径；`/g2 kit` 固定给 `field_jacket` 写入 `EquipmentQuality.GOOD` + `EquipmentAffix(2)`；客户端 `ItemTooltipCallback` 追加“词条：VIT +N”行；其他装备/旧堆栈无组件时保持原行为。
- **测试**：`EquipmentAffixGameTest.vitAffixAppliesOnceOnEquipAndWithdrawsOnUnequip` 覆盖外套 3 VIT + 词条 2 VIT = 5、`StatRecompute.tick` 首次 true / 再次 false、脱下后首次 true / VIT 撤回、max health 回落、词条与品质 ItemStack persistence/network 往返、无词条旧堆栈保持原行为、`STAT_POINTS` 未被改写；本机 **437 单测 / 48 类、`All 293 required tests passed`**；反向验证：移除 `EffectiveStats` 的 affix 合并 → 新测试精确失败（`1 required tests failed`），恢复后 293/293。
- **NOT RUN**：真实客户端 tooltip 画面、真实重登、多人同步观感、完整词条池/数值滚动/掉落；GameTest 只验证属性通路与编解码。
- **编号说明**：D114 已占用；本条按 **D115** 落地；下一号 **D116**。

## D116 — 拆解机余额溢出整笔拒绝

- **日期**：2026-12-18
- **背景**：云端在 issue #119 给下一张真实工作站 PR 补充的验收项：报价乘法不溢出只说明报价可表示，不代表玩家余额还能装下完整收益；余额不足时应整笔拒绝，不扣物；回执自然等于实际到账。按该验收项在 D113 的 `Disassembly` 服务上先收口保护，不新增玩家入口。
- **实现**：`Status` 新增 `BALANCE_FULL`；`dismantle` 在 `shrink`/`Economy.add` 之前读取 `Economy.get(profile, SCRAP)`，若 `quote.scrap() > Long.MAX_VALUE - balance` 返回 `BALANCE_FULL` 且不改库存/余额；`Long.MAX_VALUE - 5` 可成功到账 5，`Long.MAX_VALUE - 1` 与 `Long.MAX_VALUE` 整笔拒绝。
- **测试**：`DisassemblyGameTest.balanceOverflowRejectsWholeRequestWithoutDeducting` 覆盖上述三个余额边界及库存/余额不变；本机 **437 单测 / 48 类、`All 294 required tests passed`**；反向验证：移除余额容量检查 → 新测试精确失败（`1 required tests failed`），恢复后 294/294；运行中仍遇既有 hearing `body type 2` 偶发，复跑通过。
- **NOT RUN**：真实方块/菜单/UI、持久化与中断恢复、多人并发争同一件、正式规则/15/30/45%/舍入/天赋、真实客户端验收。
- **编号说明**：D115 已占用；本条按 **D116** 落地；下一号 **D117**。

## D117 — 听力 GameTest 夹具稳定化

- **日期**：2026-12-18
- **背景**：D112–D116 多张 PR 的 CI/本地复跑反复出现 hearing GameTest 偶发失败：`searching_body_... body type 2` 的 `targeted null`，以及其他 hearing 用例里错误目标（如 Chicken）。经代码核对，`SpiderAttackGoal.canContinueToUse` 在明亮环境（`getLightLevelDependentMagicValue() >= 0.5F`）下每 tick 有 1% 概率 `setTarget(null)`，这是原版蜘蛛行为，不是 hearing 状态机问题；同时复用的 GameTest arena 可能残留非夹具生物。
- **实现（仅测试夹具）**：`HearingStateGameTest.spawnBody` 在刷出尸变体后清理附近 `32×24×32` 区域内、非玩家且非 `NecromorphMob` 的活体实体；对 `NecromorphSpider` 移除 `SpiderAttackGoal`（按类名匹配的 `MeleeAttackGoal` 子类），使 hearing 断言只受状态机影响。`searching_body...` 增加前置断言：蜘蛛夹具不得再注册 `SpiderAttackGoal`。产品代码、断言强度、GameTest 数量均未变。
- **测试**：本机 **437 单测 / 48 类、`All 294 required tests passed`**；多次连续 GameTest 通过；反向验证：移除蜘蛛夹具的目标隔离 → `searching_body...` 的前置断言精确失败（`1 required tests failed`），恢复后 294/294。`skeletonKeepsItsBody` 等转换偶发另由 PR #134 处理（本轮不动）。
- **NOT RUN**：真实客户端/专服；本 PR 只改测试夹具，不涉及游戏行为；另记录既有 hearing 环境清理未单独做反向。
- **编号说明**：D116 已占用；本条按 **D117** 落地；下一号 **D118**。

## D118 — P4 套装 2/3 件累计效果首片

- **日期**：2026-12-18
- **背景**：按云端 #118 的第二片：一套已确认映射的 2/3 件装备，只取最高已解锁档的累计效果，不将两档重复相加。原解码数据 75 套只有定义、`item_suit_type` 全为 `-1`，因此本片自定测试映射：现有 `field_jacket`/`field_pants`/`field_boots` 三件 → 套装 1「幻想超限书屋」；不把这层归属声称为原值。取解码套装的 `suit_gain_map_LV_1`/`LV_2` 数值：2 件暴击率 +6%；3 件为累积 LV2 快照（暴击率仍 +6%，另加移速 +7.5%），不把 LV1+LV2 相加；4 件档不在本片范围，其他套装/75 套全量不接。
- **实现**：`EquipmentSet(id 1–75; FIELD=1)` + `G2Components.EQUIPMENT_SET`（`g2xmc:equipment_set`，persistent + networkSynchronized，越界拒绝）；`field_*` 三件经由 `G2Items.armour` 携带 `EquipmentSet.FIELD`，基础 `STAT_POINTS` 未改；`EquipmentSetBonuses` 只统计六个装备槽中的 field 套件数，按最高解锁档返回整张累计通道 Map（2 件 `GUN/MELEE_CRIT_CHANCE_PERCENT=0.06`；3 件再加 `MOVEMENT_SPEED_PERCENT=0.075`）；`CriticalHit.critChance` 加上暴击套装值并仍受 caps 钳制；`Characters.applyStats` 以 `set/movement_speed` 修饰符施加移速并在每次重算前移除旧值；`StatRecompute` 指纹纳入套装地图；无组件旧堆栈/非套件物品保持原行为；本片无新 UI/tooltip。
- **测试**：`EquipmentSetGameTest.fieldSetBonusUsesHighestCumulativeTierOnceAndWithdraws` 覆盖 1 件无效果、2 件暴击 +6%（枪/近战两通道）、`StatRecompute.tick` 首次 true/再次 false、3 件暴击仍 0.06 而非 0.12、移速 +0.075 进入原版属性、脱下三件/两件逐步撤回并回落、旧无组件堆栈无套装效果、组件 persistence/network 往返；本机 **437 单测 / 48 类、`All 295 required tests passed`**；反向验证：移除 `CriticalHit` 的套装暴击读取 → 新测试在第 2 件暴击断言处精确失败（`1 required tests failed`），恢复后 295/295。
- **NOT RUN**：真实客户端 tooltip/角色面板、真实重登与多人同步、4 件档与回避率 +10%、其他 74 套套装、原版归属映射；套装归属为本片自定映射，不代表原数据结论。
- **编号说明**：D117 已占用；本条按 **D118** 落地；下一号 **D119**。

## D119 — P4 固定种子掉落表首片

- **日期**：2026-12-18
- **背景**：按云端 #118 第三片：一张可用固定种子验收的掉落表，保底另做，先明确计数归属和跨重启。本片只做服务端纯函数/测试夹具，不接生产掉落，不把测试夹具数值声称成原值。
- **实现**：`dev.g2xmc.loot.SeededLootTable`：`Entry(Item, weight>=1, minCount>=1, maxCount>=minCount)` 与 `Table(id, entries 非空)` 构造校验；`roll(Table, long seed, int rolls)` 用 `RandomSource.create(seed)` 先按权重抽条目、再在 inclusive count 范围滚数量；`rolls=0` 返回空，负数/空表/零权重/反向范围拒绝。返回新的 `ItemStack` 列表，计数与物品由调用者持有（击杀实体/玩家侧负责生成或持久化），本片没有全局静态计数、没有持久化状态、没有保底；既有 `NecromorphLoot` 的生产掉落路径未改，因此跨重启仍由同 `(table, seed, rolls)` 得到同一结果，不依赖进程内状态。保底/持久计数将另开切片并先确定归属。
- **测试**：`LootTableGameTest.fixedSeedRollsAreRepeatableAcrossTableInstances` 使用仅测试夹具表（`ammo_recyclable` weight 3, 1..2；`junk_valuable` weight 1, 2..2），固定 seed `123456789`、5 次 roll 钉死向量 `[ammo_recyclablex2, ammo_recyclablex1, ammo_recyclablex1, junk_valuablex2, ammo_recyclablex2]`；同内容新表实例结果一致、返回新鲜堆栈、0 roll 为空、非法构造/负 roll 拒绝；本机 **437 单测 / 48 类、`All 296 required tests passed`**；反向验证：`roll` 忽略 seed 改用 `RandomSource.create(0L)` → 固定 seed 断言精确失败（`1 required tests failed`），恢复后 296/296。
- **NOT RUN**：生产掉落表接线、真实击杀掉落与掉落物实体、保底算法、计数归属/持久化卷宗、真实重启存档验收、品质/多条目权重原值确认、真实客户端/多人。
- **编号说明**：D118 已占用；本条按 **D119** 落地；下一号 **D120**。

## D120 — S4 配件逐枪白名单首片

- **日期**：2026-12-18
- **背景**：按云端 #120 的配件切片：只做现有消音器/瞄具、一种获取来源、服务端逐枪白名单；旧件可卸，不合法装配不扣物；不改现有效果，不批量接 109 行，普通玩家入口继续关闭；正式来源和兼容表仍需确认。本片不把自定白名单声称为已确认的原版兼容表。
- **实现**：新增 `AttachmentCompatibility` 逐枪白名单，按现有枪械类型自定映射：`light_pistol`/`shotgun`/`smg`/`ar`/`rf`/`lmg` 允许枪口与瞄具，`pistol_heavy` 只允许瞄具，`camera`/`revolve` 及未知枪型两槽均不允许；参考解码选配表的槽位覆盖作为来源，但现有消音器/瞄具是本模组自建件，正式兼容表待确认。`AttachmentInstall.install` 在槽位校验后、任何扣物/写组件之前检查白名单，失败返回新增 `Outcome.INCOMPATIBLE_GUN`（附定义、`changed()` false），不消耗配件且不改枪；`remove` 仍不检查白名单，旧的不合法挂件照常可卸并返还。`AttachmentNetwork.Reply` 与 `/g2 attachment` 文案、en_us/zh_cn 增加对应结果；获取来源仍只有现有操作员/测试入口 `AttachmentSample`，未新增生产来源，普通玩家入口保持关闭；没有改消音/瞄具效果，没有接入其他 107 行配件。
- **测试**：`AttachmentCompatibilityGameTest.whitelistRejectsIllegalGunsWithoutConsumingAndOldPartsStillUnmount` 遍历 9 把枪 × 枪口/瞄具：允许组合安装成功且只消耗 1 件；不允许组合返回 `INCOMPATIBLE_GUN`、配件数量不变、枪无附件组件；旧 camera 挂着的消音器+瞄具仍可两次卸下并返还到背包；`AttachmentSample` 对普通 mock 玩家的 `request` 返回 `DENIED` 且不发件。本机 **437 单测 / 48 类、`All 297 required tests passed`**；反向验证：移除白名单检查 → 新测试在 `pistol_heavy/MUZZLE` 处精确失败（`got INSTALLED`），恢复后 297/297。
- **NOT RUN**：真实客户端/配额与权限演示、真实玩家 `AttachmentSample` 授予、正式获取来源、原版 109 行兼容/数值确认、完整 8 槽、效果改动、真实多人/重登；白名单映射为自定测试口径，不代表原版兼容结论。
- **编号说明**：D119 已占用；本条按 **D120** 落地；下一号 **D121**。

## D121 — 战斗手动拾取首片

- **日期**：2026-12-18
- **背景**：按云端 #120 第二片：战斗手动拾取按战斗背包附近物列表做，不另设 G 键；服务端在有效手动路径开放时才关闭战斗自动拾取，普通态不变；验两人争同一件、满包/部分接收、退战与关包，不复制、不吞物。本片先做服务端 API + 物品实体自动拾取门；未接客户端列表/新协议。
- **实现**：`CombatManualPickup`：`manualPathOpen` = 战斗态 active + `ActionGate.canAct` + 战斗背包 session open；`nearby(player)` 返回 4 格自定半径内（原数据无距离，首片 authored）按距离/ UUID 排序的物品副本列表；`pick(player, entityId, requested)` 拒绝未开路径/创造模式/非法请求/非附近或不存在实体；先复制 `ItemStack` 交给 `Inventory.add`，只按实际 `moved` 从物品实体扣除，数量为零 `INVENTORY_FULL` 不动实体，部分成功返回 `PARTIAL`，取净返回 `PICKED_UP`；保留 `NOT_FOUND`/`INVALID`/`NOT_ALLOWED`。新增 `ItemEntityMixin`（common mixin）在 `ItemEntity.playerTouch` HEAD 仅在 `blocksAutoPickup` 为真（等价 `manualPathOpen`）时取消；关包、退战、过期后恢复原版自动拾取，普通态完全不变；没有新 C2S、UI、G 键或菜单改动。
- **测试**：`CombatManualPickupGameTest.manualPickupOnlyClosesAutoPickupWhilePathOpenAndConservesItems` 覆盖：手动路径打开时 `playerTouch` 不拾取、关闭后恢复；两人生存玩家争同一 2 件跌落，第一人 1 件 `PARTIAL`、第二人 1 件 `PICKED_UP`，实体清空后第三人 `NOT_FOUND`，背包合计守恒；满包 `INVENTORY_FULL` 且实体不动；只有一格的半满背包只收 1 件并守恒；关包/退战返回 `NOT_OPEN`，退战后普通拾取恢复；本机 **437 单测 / 48 类、`All 298 required tests passed`**；反向验证：`blocksAutoPickup` 临时返回 false → “auto-pickup must be closed while the manual path is open”精确失败，恢复后 298/298。
- **NOT RUN**：真实客户端附近物列表/点击/网络 C2S、真实多人网络时序、掉落物合并/生命周期/动画音效、权限门控演示、正式附近距离口径、界面与 `CombatBackpackScreen` 接线。
- **编号说明**：D120 已占用；本条按 **D121** 落地；下一号 **D122**。

## D122 — P5 拆解持久化两阶段首片

- **日期**：2026-12-18
- **背景**：云端 #119 第二片要求真实方块/菜单和持久化，并验同一请求重复提交、多人并发、意图与两侧效果之间中断后重启，不双扣、双发或吞物。本片先做可持久化的两阶段交易账本与恢复/幂等链路（服务端 API），方块、菜单和客户端入口留到下一片；仍不采用 15/30/45% 机台默认值，测试夹具继续 5 scrap/item。
- **实现**：`DisassemblyLedger`（pending + completed 两表，CODEC 持久化，`current > MAX_COMPLETED(256)` 丢弃最旧回执）作为玩家 Fabric attachment `g2xmc:disassembly_ledger`（persistent + copyOnDeath + initializer），与玩家档案/背包一起存档；`Disassembly.prepare` 在 quote 与权威余额容量检查通过后只写 pending（库存/余额不变），已存在 pending 不重复写，已完成请求直接返回 `REPLAYED` 与回执；`Disassembly.commit` 重新定位原槽位、校验物品 id/数量与权威余额容量（先检查后 shrink/add），一次扣物并给 scrap，移除 pending 并记录回执；物品/槽位失配移除 pending 且不改库存/余额；`dismantleOnce` = prepare + commit（幂等）；`recover` 遍历本玩家 pending 并 commit，由 `G2Events.JOIN` 在登录时调用；账本按玩家隔离，无全局静态状态；原有 `dismantle` 未改。仍无方块/菜单/命令/C2S/UI，也没有客户端入口。
- **测试**：`DisassemblyLedgerGameTest.prepareSurvivesRestartAndCommitIsIdempotentPerPlayer` 覆盖 prepare 不改库存/余额且写 pending、ledger CODEC encode/decode 模拟意图与效果之间重启、`recover` 恰好应用一次并把 pending 转 completed、第二次 recover 为 0、重复 request 返回 `REPLAYED` 且不双扣、新 request 正常应用一次、相同 request id 在第二名玩家上独立应用、余额 `Long.MAX_VALUE - 1` 时 prepare 返回 `BALANCE_FULL` 且不写 pending 不扣物；本机 **437 单测 / 48 类、`All 299 required tests passed`**；反向验证：`recover` 临时空操作 → 恢复断言精确失败（`was 0`），恢复后 299/299。
- **NOT RUN**：真实方块/菜单/UI、真实世界存档并重启玩家 NBT 与背包、实际并发线程/网络同一请求、pending 物品失配后的恢复策略、正式规则/舍入/15/30/45%、真实客户端/多人；本片是无方块/菜单的服务端账本首片。
- **编号说明**：D121 已占用；本条按 **D122** 落地；下一号 **D123**。

## D123 — P5 拆解机方块菜单首片

- **日期**：2026-12-18
- **背景**：按云端 #119 第二片：真实方块/菜单和持久化，验同一请求重复提交、多人并发、意图与两侧效果之间中断后重启，不双扣、双发或吞物。D122 已有玩家账本；本片接真实方块/菜单/客户端屏幕/C2S 意图。生产定价未确认，继续使用 D113 的 5 scrap/item 测试夹具、不采用 15/30/45%；方块交互仅 `COMMANDS_GAMEMASTER` 可用，物品只由管理员 `/g2 kit`/创造路径给出，无普通合成或掉落入口。
- **实现**：新增 `G2Blocks.DISASSEMBLY_MACHINE`/`DISASSEMBLY_MACHINE_ITEM` 与 `DisassemblyMachineBlock`（右键打开菜单，非管理员收到提示并拒绝）；占位 blockstate/item definition/item model 复用现有铸造机模型贴图，补 en_us/zh_cn 文案；`DisassemblyMenu` 为 36 格只读真实库存视图，`ExtendedMenuType` 注册、每次随机正 `long` token（源自 UUID，避免重启后 `token=1` 与持久旧回执重键）与 request sequence，`disassembleRequest(slot)` 生成请求，`accept` 以 `"menu:<token>:<request>"` 调 D122 `Disassembly.dismantleOnce(..., 1, RULE)`，重复请求返回 `REPLAYED` 原回执，结果写 DataSlot 并广播；`DisassemblyNetwork` 新增 `disassembly_request_v1` 四字段 C2S（menuId/slot/session/request，无物品/规则字段），服务端校验菜单实例/menuId/格式、`RequestBudget.Channel.DISASSEMBLY` 每窗口 4，再交菜单处理；`DisassemblyScreen` 客户端只读网格、选槽与“拆解”按钮/Enter 发送，关闭/E 退出，显示状态文案；`G2xmc` 注册菜单和网络，`G2xmcClient` 用 `MenuScreens` 注册屏幕，`/g2 kit` 增加拆解机方块；不新增键位/方块实体/合成/掉落。
- **测试**：`DisassemblyMenuGameTest.menuRequestUsesLedgerAndReplaysWithoutDoubleCredit` 覆盖真实菜单打开与槽位只读（`clicked` 不移物）、首次请求 `DISMANTLED` 1 件→5 scrap、同请求重放返回 `REPLAYED` 且不双扣、余额 `Long.MAX_VALUE - 1` 请求返回 `BALANCE_FULL` 且物品/余额不变、`Long.MAX_VALUE - 5` 成功到账至 `Long.MAX_VALUE`；`newMenuTokenDoesNotReplayAnOldReceipt` 覆盖旧回执保留时新菜单 token 变化、相同 request 1 在新菜单下真实拆解而非 `REPLAYED`；本机 **437 单测 / 48 类、`All 301 required tests passed`**；反向验证：将菜单 request id 加入 `System.nanoTime()` 破坏幂等 → 重放断言精确失败（`a replayed request must return the receipt`），恢复后 301/301；修复重度审核 P2（token 重启碰撞），另本机运行中既有转尸偶发已复跑通过。
- **NOT RUN**：真实客户端屏幕绘制/点击/与服务器 DataSlot 同步、真实方块放置与管理员右键/非管理员拒绝、真实多人并发请求与网络时序、真实世界存档并重启、占位模型外观/正式美术、生产定价/舍入/15/30/45%、多人同请求跨重连、完整方块交互动画/音效；本片仍为测试夹具与管理员门控，不宣称普通玩家已开放。
- **编号说明**：D122 已占用；本条按 **D123** 落地；下一号 **D124**。

## D124 — 战斗背包附近物列表与拾取界面

- **日期**：2026-12-18
- **背景**：按云端 #120 第二片：战斗手动拾取按已经定好的战斗背包附近物列表做，不另设 G 键；服务端在有效手动路径开放时才关闭战斗自动拾取，普通态不变；验两人争同一件、满包/部分接收、退战与关包，不复制、不吞物。D121 已做服务端 API/门控；本片补真实战斗背包菜单路径识别、客户端附近列表与 C2S 单击拾取。
- **实现**：`CombatManualPickup.manualPathOpen` 在战斗态 + `ActionGate.canAct` 下同时认可 `CombatBackpack.isOpen` 或当前打开且 `stillValid` 的 `CombatBackpackMenu`（实际屏幕路径），普通态仍 false；`CombatBackpackMenu` 新增 `pickupRequest(UUID)`（menuId + 实体 UUID 双 long + session + request 序号）与 `acceptPickup`，调用 D121 `CombatManualPickup.pick(player, uuid, 1)`，`pickupResponse` DataSlot 记录结果，复用 `acceptedRequest` 拒绝重复请求；`CombatBackpackNetwork` 新增 `combat_backpack_pickup_v1` 五字段 C2S（不含物品/数量），仅对 opt-in/GM 参与者注册接收，校验 payload/菜单实例/menuId/stillValid 与 `RequestBudget.Channel.PICKUP` 4/窗口；`CombatBackpackScreen` 在左侧空间足够时（`p.x() >= 116`）绘制客户端附近 `ItemEntity` 列表（与 D121 同 4 格自定半径、按距离排序最多 5 项），点击行发送拾取意图（5 tick 去抖），显示 PICKED_UP/PARTIAL/INVENTORY_FULL 等状态文案，不新增键位/屏幕/普通态行为；en_us/zh_cn 补列表与结果文案。
- **测试**：`CombatBackpackPickupGameTest.menuNearbyPickupUsesServerPathAndRejectsReplay` 使用生存测试玩家，`CombatBackpackMenu.forServer` 设为当前 container 并进入战斗态：确认菜单为有效手动路径、打开期间 `playerTouch` 不自动拾取、`pickupRequest` + `acceptPickup` 把 1 件掉落移动到背包且 removed、响应为 `PICKED_UP`、同请求重放被拒绝且不复制物品；恢复 inventoryMenu/关包/退战后普通自动拾取恢复。本机 **437 单测 / 48 类、`All 302 required tests passed`**；反向验证：`manualPathOpen` 临时不认菜单路径 → “open combat backpack menu must be the valid manual path”精确失败，恢复后 302/302；运行中既有转尸偶发已复跑通过。
- **NOT RUN**：真实客户端左侧附近列表面板绘制/点击/坐标系、真实 opt-in/GM 服务器网络与 `canSend` 协商、真实多人/延迟下的列表刷新与拾取、真实背包同步、正式附近距离/列表数量上限、客户端与服务器 DataSlot 结果同步、完整视觉/音效；仍无新键位/G 键。
- **编号说明**：D123 已占用；本条按 **D124** 落地；下一号 **D125**。

## D125 — P4 套装 4 件档与闪避通道

- **日期**：2026-12-18
- **背景**：沿 #118 套装下一档，把现有四件锚点装备补齐套装 1「幻想超限书屋」的 4 件档。原值调查给出 4 件再加闪避 +0.10，同时提醒该合计接近属性预算、是否原样采用需 owner/云端确认；本片按同 D118 的测试映射继续采用解码档位做可验证链路，明确不把它宣称为已确认的正式套装归属或全 75 套规则，也不改基础属性或其余套装。
- **实现**：`EquipmentSetBonuses` 新增 `TIER_4`（保留 2 件 crit +6%、3 件再加移速 +7.5% 的累计快照，4 件再加闪避 +10%，仍只取最高已解锁档整张 Map、不把两档相加）与 `dodgeChance(Player)`；`G2Items.LUCKY_CHARM` 的 `Item.Properties` 增加 `EQUIPMENT_SET=FIELD`，与 `field_jacket/field_pants/field_boots` 组成自定四件映射（`EquipmentSet` 文档同步；仍保留其 4 VIT）；`DamagePipeline.resolve` 在读取 `DODGE_CHANCE_PERCENT` 后加 `EquipmentSetBonuses.dodgeChance(player)`，再按 `statCaps().dodgeChance()` 统一 clamp，不写 `STAT_POINTS`；`StatRecompute` 继续以 `EquipmentSetBonuses.fingerprint` 感知档位变化，`/g2 kit` 既有四件来源不改；无新组件、网络或界面。
- **测试**：`EquipmentSetGameTest.fourthPieceUnlocksDodgeAndWithdrawsOnUnequip`：验证幸运护符携带套装 1 且仍为 4 VIT、三件时 `dodgeChance == 0` 且 5% roll 不闪避；把护符放副手成为第四件后 `active` 为 crit .06 / 移速 .075 / 闪避 .10 的 LV3 快照、`dodgeChance == .10`、`StatRecompute.tick` 首次 true/再次 false、`DamagePipeline.resolve` 对前方 5% roll 真正闪避且 `healthDamage == 0`；卸下护符后档位回到 3 件、闪避通道归零、recompute 一次、5% roll 不再闪避。本机 **437 单测 / 48 类、`All 303 required tests passed`**；反向验证：临时去掉 `DamagePipeline` 的套装闪避并入 → “the four-piece dodge must be used by the damage pipeline”精确失败（返回 dodged=false/healthDamage=7.0），恢复后 303/303。
- **NOT RUN**：真实客户端/装备栏界面、真实重登录与多人同步、其余 74 套及其 4 件档、原版真实套装归属与 4 件档比例审批、所有权重/掉落确认、完整 4 件档被运维拒绝或改值后的回归、实机/专服/双客户端；`lucky_charm/field_* → 套装 1` 仍是自定测试映射。
- **编号说明**：D124 已占用；本条按 **D125** 落地；下一号 **D126**。

## D126 — P4 保底计数持久化首片

- **日期**：2026-12-18
- **背景**：在 D119 固定种子掉落表之后处理 #118 的“保底另做，先明确计数归属和跨重启”。云端尚未拍板“每 N 次必出某件还是某品质”及阈值；本片只实现按玩家隔离、可跨重启保存的连续未中计数附件，把阈值和“什么算命中”明确留给调用方/未来配置，不接生产敌人掉落、不编默认保底次数或品质权重，也不改 `SeededLootTable` 的确定性滚动。
- **实现**：新增 `dev.g2xmc.loot.LootPity`：按 `table` id 保存连续未中次数（每玩家最多 64 张表，值为 >=1，`recordMiss` 饱和到 `Integer.MAX_VALUE`）；`recordHit(table)` 清该表计数并返回是否清零，`reset(table)` 清并返回旧值，`guaranteeDue(table, threshold)` 仅做 `misses >= threshold` 的纯判断且拒绝阈值 <1/负计数，`tableIds()` 暴露已跟踪表；`Profiles.LOOT_PITY` 以 `g2xmc:loot_pity` 注册为 persistent + copyOnDeath 的玩家 attachment，`Profiles.pity/setPity` 读写；测试重置钩子只用于夹具。无全局计数、无配置键、无掉落/击杀路径、无 UI/网络改动；`SeededLootTable` 文档改为指向独立 `LootPity` 并声明仍未接线。
- **测试**：`LootPityGameTest.pityCountsPersistPerPlayerAndResetOnHit`：新玩家 misses=0/未达阈值；连续 miss 递增、表之间独立、`guaranteeDue` 对 caller 阈值判定；`LootPity.CODEC`（NbtOps）往返保存 2 张表计数并 `Profiles.setPity` 模拟重启后保留；第二名玩家同表不共享、其记录不改变第一名；`recordHit` 清本表且不影响另一表、无计数器返回 false、`reset` 移除表；拒绝阈值 0、负 misses、空白表 id。本机 **437 单测 / 48 类、`All 304 required tests passed`**；反向验证：`recordHit` 临时不清计数 → “recording a hit must clear an existing counter”精确失败，恢复后 304/304。
- **NOT RUN**：真实世界存档/重启/死亡后 copyOnDeath 实测、生产敌人/箱子掉落与击杀调用方、保底阈值/品质还是某件的最终口径、配置键与热改、表上限 64 触发与跨玩家并发、真实客户端/专服/双客户端；本片不宣称已启用保底。
- **编号说明**：D125 已占用；本条按 **D126** 落地；下一号 **D127**。

## D127 — 战斗背包窄屏折叠附近列表与只关包验证

- **日期**：2026-12-19
- **背景**：云端 #120 补验收指出：D124 在背包仍放得下但左边距少于 116 GUI 单位时，左侧附近列表既不画也不接收点击，而服务端仍因背包菜单有效而禁止自动拾取，形成开包时两条路径同时不可用的窗口；同时原 GameTest 一起关包/清调试会话/退战，不能独立证明“只关包、不退战”自动拾取恢复。本片按建议优先在背包内做折叠的附近列表，复用同一拾取请求，不加 G 键、不改普通态，并补独立回归。
- **实现**：`CombatBackpackScreen` 增加 `compactLayout(p) = p.x() < 116`：窄屏时在标题栏右侧（计数左边）绘制 78×15 折叠按钮 `附近掉落物 N v/>`，点击切换 `nearbyExpanded`；展开后在背包内绘制紧凑列表（`side` 模式在右侧面板 `actionX` 起、否则在内容区全宽；起点 `y+20`，18px 行，行数按 `actionY()-4` 自动收敛，最多 5 项），每行物品图标 + 截断名称×数量，点击行调用既有 `pickup(UUID)` 发出同一 `combat_backpack_pickup_v1` 意图，悬停显示物品 tooltip；展开覆盖区吞掉底层槽位点击/悬停，不误选格；标题截断避让按钮；宽屏 `x >= 116` 的左侧面板保持不变；未改服务端、网络、`CombatManualPickup`、`BackpackLayout`、普通态或键位。新增 `CombatBackpackPickupGameTest.closingOnlyTheBackpackRestoresAutoPickupWhileStillInCombat`：战斗态不变，菜单打开时 `playerTouch` 被阻止；仅调用 `player.closeContainer()`（不调用 `CombatBackpack.close`/不退战/不碰调试会话）后 `CombatState` 仍 active、`manualPathOpen` 为 false，下一件掉落由普通自动拾取收走。
- **测试**：本机 **437 单测 / 48 类、`All 305 required tests passed`**；反向验证：临时让 `manualPathOpen` 在战斗态恒 true → 新测试 “closing only the backpack must end the manual path” 精确失败（同时既有 D121 也因 broader probe 失败），恢复后 305/305。窄屏折叠 UI 的绘制/点击无自动化客户端测试，只做过编译与代码静态核对。
- **NOT RUN**：真实客户端窄屏/大 GUI 缩放/缩小窗口布局、折叠按钮与展开列表的绘制/命中/遮挡/滚出、真实网络协商下的点击拾取与结果文案、宽屏左栏回归观感、实际“只关包不退战”观感与真实自动拾取、多人/双客户端、服务端/客户端同步；本片未运行实机。
- **编号说明**：D126 已占用；本条按 **D127** 落地；下一号 **D128**。

## D128 — P5 拆解机方块门禁与多玩家隔离回归

- **日期**：2026-12-19
- **背景**：云端 #119 最新口径再次把真实专服/方块/管理员与非管理员/重启/双客户端证据列为 NOT RUN，并要求后续分别记证据。本片先用自动化覆盖真实世界中已放置的拆解机方块交互与管理权限切换、以及两名玩家各自打开拆解菜单的账本/余额隔离；同时把方块门禁与 `/g2` 管理员门禁统一到 `G2Permissions.admin`，避免两处权限判断漂移。固定 5 scrap/item 仍只作为测试夹具，不改为生产定价，不改弹药台。
- **实现**：`DisassemblyMachineBlock.open` 不再直接查 `Permissions.COMMANDS_GAMEMASTER`，改用 `G2Permissions.admin(serverPlayer.createCommandSourceStack())`（注释同步，`G2Permissions` 文档注明工作站方块共享 admin gate；非管理员仍 `FAIL` 并关闭菜单，方块行为不变）。新增 `DisassemblyMachineGameTest`：`placedBlockRejectsNonAdminAndOpensForGamemaster` 用 `helper.setBlock` 放置 `g2xmc:disassembly_machine`，通过 `BlockState.useWithoutItem` 和 `BlockHitResult` 调真实交互；非管理员返回 `FAIL`、不开菜单、方块保留；用 `PlayerList.op(identity, Optional.of(LevelBasedPermissionSet.GAMEMASTER), Optional.empty())` 显式授予 GameTestServer 的权限（其默认 operator 权限为 level 0 `ALL`，不能直接用默认 op），断言权限成立、交互返回 `SUCCESS_SERVER`、`containerMenu` 是真实 `DisassemblyMenu` 且 `stillValid`，最后 deop 并清理玩家；`twoPlayersUseSeparateMenusAndLedgers` 让两名玩家各开自己的菜单（菜单实例不同且各自 `stillValid`），各拆自己 1 件 `junk_valuable` 得 5 scrap，第一名重放不改变第二名余额，双方账本各自保留自己的 `menu:<token>:<request>` 回执。
- **测试**：本机 **437 单测 / 48 类、`All 307 required tests passed`**（新增 2 条 GameTest；先前夹具修正：GameTestServer 默认 op 权限 `ALL` 不足以通过 `COMMANDS_GAMEMASTER`，改为显式 `LevelBasedPermissionSet.GAMEMASTER`；两名玩家的容器 id 各自从 0 计数不要求不同，改为断言不同实例且各自有效）。反向验证：临时删掉 `DisassemblyMachineBlock` 的管理员门禁 → “a non-admin interaction must be refused, got Success[...]”精确失败，恢复后 307/307。
- **NOT RUN**：真实专服/客户端方块放置模型与交互演出、真实权限连接/重连与 op/deop 同步、真实双客户端并发/网络时序、真实世界存档重启、客户端 `DisassemblyScreen` 与 DataSlot 同步、生产物品白名单/定价/舍入、普通玩家获取入口；GameTest 只验证服务端逻辑，未跑实机。
- **编号说明**：D127 已占用；本条按 **D128** 落地；下一号 **D129**。

## D129 — P5 拆解机内置容器与正式回收量首片

> 工作站的勾选批量回收见 D231，保留原有容器和单件操作的处理路径。

- **日期**：2026-12-19
- **背景**：按 #119 的 Owner 裁决开始落正式拆解机口径：正式回收对象看物品数据里“弹药原料回收量”是否非零，不把分类当作第二道门槛；非零即产、为零跳过且不扣物；输出为物品配置的回收量，D123 固定 5 只用于测试；拆解机从自己的内置容器按原版漏斗取料顺序处理第一件可拆解物；漏斗可以送入物品；本决策不改弹药台 `3 scrap → 6 发`。切片先做可独立验收的内置容器/漏斗/回收量组件与处理核心，不把 D123 仍绑定玩家背包的固定 5 测试菜单声称为正式入口；正式 666/1516 物品定义与菜单接线另开。
- **数据核对（分开记录，不写入生产夹具）**：核对已提交的 `tools/gameplay/decoded/item_tables.json`：装备 666 行中 `bullet_rate > 0` 304 行、0 为 362 行；`use` 105 行 `price_bullet` 全为 0；`misc` 669 行中金属废料类 137 行与甜食材料类 36 行 `price_bullet > 0`，其余杂货/技术类为 0；`upgrade_mods` 76 行中 38 行 `price_bullet > 0`；共 515 行有非零原始回收字段。该统计只用于确认“非零才可拆”的边界，不代表正式物品定义已注册或数值已拍板；`RecycleAmount` 组件是当前物品栈承载点，测试用 0/3/5/7/9 均只属于夹具，不写入任何现有物品默认定义。
- **实现**：新增 `dev.g2xmc.player.RecycleAmount(long amount)`（拒绝负值；持久化 CODEC 与 VAR_LONG 网络编解码；缺省/空栈视为 0）并注册 `G2Components.RECYCLE_AMOUNT`（`g2xmc:recycle_amount`，persistent + networkSynchronized）。`DisassemblyMachineBlock` 改为 `EntityBlock`，注册 `G2Blocks.DISASSEMBLY_MACHINE_BE` 并在 `block` 创建 `DisassemblyMachineBlockEntity`。该方块实体实现 `WorldlyContainer`/`Container`：9 格（首片自定，非解码）内置容器；`saveAdditional`/`loadAdditional` 用 `ContainerHelper` 持久化；所有槽位对漏斗送入开放、`canTakeItemThroughFace` 拒绝（本片不定义外部抽取）；`processFirst(ServerPlayer)` 按槽位 0→8 顺序跳过空槽与回收量 ≤0 的槽，遇到第一件非零回收量物品时先按权威 scrap 余额检查容量（溢出返回 `BALANCE_FULL`、不扣物不加钱），再消耗 1 件并把该物品配置的回收量记入 scrap；返回 `EMPTY/NO_RECYCLE/BALANCE_FULL/PROCESSED/UNAVAILABLE`、槽位和到账值。没有 tick/燃料/自动计时；D123 `DisassemblyMenu` 与 `RULE=5` 原样保留为管理员测试路径，未改弹药台/现有测试夹具/普通玩家入口。
- **测试**：新增 `DisassemblyMachineContainerGameTest` 6 条：前槽零回收量+后槽正回收量时只处理后槽且零槽不扣；非金属 `Items.APPLE` 配非零回收量可产出；仅剩零回收量返回 `NO_RECYCLE`、清空返回 `EMPTY`；余额 `MAX-1` 拒绝且不扣、`MAX-5` 精确成功到 `MAX`；真实 `Blocks.HOPPER` 经 `HopperBlockEntity.pushItemsTick` 把物品送入内置容器后走同一 `processFirst`（夹具按原版一 tick 一件修正为单件）；回收量组件经 ItemStack NBT/网络往返、未标记为 0、负值拒绝；方块实体 `saveWithFullMetadata`/`loadWithComponents` 后槽位与回收量保留；`hopperCannotExtractFromMachineButBreakingDropsContents` 确认真实漏斗 `suckInItems` 不能从机器抽取、`helper.destroyBlock` 后方块消失且容器物品带组件掉落在世界中（使用原版 `BlockEntity.preRemoveSideEffects` 对 `Container` 的自动掉落；审核首轮 P0 提到的“破坏丢库存/只进不出”已由此覆盖，未加会双掉的自定义移除钩子）。本机 **437 单测 / 48 类、`All 313 required tests passed`**；反向验证：把“回收量 ≤0 跳过”临时改为 `< 0` → “the first positive slot after a zero slot must be processed, got Result[outcome=PROCESSED, slot=0, scrap=0]”精确失败，恢复后 313/313；审核 P0 复核后补掉落/禁止抽取测试。
- **NOT RUN**：正式解码 515 行到实际物品定义/Item.Properties 的生成与注册（666/1516 物品尚未逐件落地）、D123 菜单/屏幕/账本切换到内置容器与真实产出（当前仍是管理员测试 5 scrap 夹具，`processFirst` 尚无正式菜单调用点）、外部漏斗从拆解机抽取规则（裁决明确未定义，当前拒绝）、真实专服/客户端/世界重启/双客户端、生产定价/舍入/天赋比例/甜食等分类细目、普通玩家获取入口；本片未启用正式生产保底/定价。
- **编号说明**：D128 已占用；本条按 **D129** 落地；下一号 **D130**。

## D130 — P5 拆解机菜单接内置容器与机器账本首片

- **日期**：2026-12-19
- **背景**：接续 D129 的 Owner 裁决（#119）：真实菜单不能再是玩家背包的固定 5 测试夹具，拆解机应从自己的内置容器按原版槽位顺序取第一件回收量非零的物品并按配置回收量产出；同时保留 D122 账本的幂等回执与跨重启 pending 语义。本片把 D123 管理员工作站菜单和方块交互切到内置容器/配置产出，D113/D116/D122 的玩家背包测试 API 保持可回归。
- **实现**：`DisassemblyMachineBlockEntity.SLOTS` 由 9 扩为 36（首片自定，复用以 36 槽为布局的现有只读屏幕），`getSlotsForFace` 覆盖 0..35。`DisassemblyLedger.Pending` 增加向后兼容的 `source`（默认 `"player"`）与 `machine_pos` 字段，5 参构造保留；旧持久化 JSON 仍按 player 读取。`Disassembly` 新增 `prepareMachine(player, requestId, pos)` / `commitMachine` / `dismantleOnceMachine`：prepare 按 0..35 跳过空槽及回收量 ≤0 槽，记录首个正回收量槽到 ledger pending（source=machine、machine_pos、item id、slot、count=1、scrapPerItem=scrap=当前配置），不扣物；commit 重新取得该位置机器、校验槽位/物品/数量/`RecycleAmount` 与余额容量后扣 1 件并给 scrap、完成回执；机器不存在/内容变化清 pending（不吞物）；`recover` 自动分派机器 pending；`dismantleOnceMachine` 幂等重放。请求中的选中槽位只作界面参数，服务端始终按机器容器顺序处理。`DisassemblyMenu.SLOTS=36`，服务端槽位绑定机器容器、客户端使用 `SimpleContainer(36)` 由原版同步；`openFor(serverPlayer, machine)`；`accept` 调 `dismantleOnceMachine(machine.getBlockPos())`，`stillValid` 校验机器仍在原位置；`DisassemblyMachineBlock` 打开菜单前取得方块实体并传入；新增 `Status.EMPTY/NO_RECYCLE` 以及 en/zh 状态文案。旧的 `DisassemblyMenu.RULE`/固定 5 菜单测试路径删除；D113/D122 的玩家背包 `Disassembly.dismantle/prepare/commit/dismantleOnce` 保持原样供底层测试与历史回执兼容。
- **测试**：更新 D123 `DisassemblyMenuGameTest` 为真实机器容器夹具（5 scrap 仅由测试给栈写 `RecycleAmount(5)`）：新 token 重放隔离、只读槽点击不移物、首次拆解/重放/余额溢出 `MAX-1` 拒绝与 `MAX-5` 成功；新增 `machineRequestUsesFirstRecyclableInOrderAndRecoversPending`：前槽零回收量、选中零槽请求仍只处理后槽正量 7 scrap，第二可拆槽保留；`prepareMachine` 不扣物，经 `DisassemblyLedger.CODEC` 往返后 `recover` 一次扣 9 并到账，二次 recover 不双发。D128 双玩家测试改为各自机器容器+`RecycleAmount(5)` 基准；D129 容器测试改为 36 槽并保持 6 条；本机 **437 单测 / 48 类、`All 314 required tests passed`**。反向验证：把 `prepareMachine` 槽位扫描临时倒序 → “the first positive slot must be consumed for its configured seven scrap”精确失败，恢复后 314/314。
- **NOT RUN**：真实客户端 36 槽机器容器屏幕/点击/与服务器槽位同步、真实管理员右键方块打开画面、真实专服/世界存档重启后 machine pending 与容器持久化、双客户端并发/网络时序、正式 515 行解码物品定义/Item.Properties 与回收量组件生成、生产定价/舍入/天赋比例/普通玩家入口、外部漏斗抽取规则；`DisassemblyScreen` 布局未改（复用 36 格）。本片未启用普通玩家获取入口。
- **编号说明**：D129 已占用；本条按 **D130** 落地；下一号 **D131**。

## D131 — P5 拆解机界面语义与机器账本边界回归

- **日期**：2026-12-19
- **背景**：接 D130 审核的 P3 缺口：服务端已按机器容器槽位顺序处理第一件可拆解物，但客户端 `DisassemblyScreen` 仍要求先选中槽位并高亮所选槽，语义与服务端不一致；同时 `EMPTY/NO_RECYCLE`、槽位 35 范围、机器内容变更清 pending、余额满保留 pending 重试等早退分支缺少专门回归。本片只修客户端交互语义并补服务端边界测试，不改机器顺序/账本/产出规则，也不接 515 行正式物品定义。
- **实现**：`DisassemblyScreen` 移除 `selected` 槽位选择与高亮；操作按钮始终可点（不再依赖选中槽），点击按钮或 Enter 固定发 `menu.disassembleRequest(0)`（槽位字段为有效索引，服务端按机器槽位顺序处理），保留 5 tick 去抖、`canSend` 与状态文案；槽位仅作悬停 tooltip/展示，不再修改选择状态；无新键位/协议/服务端改动。
- **测试**：`DisassemblyMenuGameTest` 扩至 5 条：原机器顺序/重放/恢复测试把第二个可拆栈改到槽位 35，覆盖 0..35 范围；新增 `machineMenuReportsEmptyAndNoRecycleWithoutLedgerEntry`：空机器返回 `EMPTY`、只有零回收量栈返回 `NO_RECYCLE`、均不扣物/不入账/不创建 pending 或 completed；新增 `machinePendingClearsOnChangeAndSurvivesBalanceFullRetry`：`prepareMachine` 后回收量变更 → `commit` 返回 `INVALID_INPUT` 并移除 pending、不扣物不入账；余额 `MAX-1` 时 `commit` 返回 `BALANCE_FULL` 且 pending/物品/余额保留，余额恢复后重试 `DISMANTLED` 一次并转 completed。本机 **437 单测 / 48 类、`All 316 required tests passed`**；反向验证：临时让内容失配分支保留 pending → “invalidated machine pending must be removed”精确失败，恢复后 316/316（中间一次既有转尸偶发已复跑通过）。
- **NOT RUN**：真实客户端屏幕按钮/Enter/悬停/状态文案与槽位同步、真实世界重启后的机器容器与 pending、双客户端/网络时序、515 行正式物品定义/组件生成、生产定价/舍入/普通入口、外部漏斗抽取；屏幕槽位仍只读展示，不宣称客户端画面已实测。
- **编号说明**：D130 已占用；本条按 **D131** 落地；下一号 **D132**。

## D132 — P4 保底计数与固定种子掉落表串联首片

- **日期**：2026-12-19
- **背景**：接 #118 的“保底另做”与 D119/D126 的边界：固定种子掉落表和玩家持续未中计数已分别存在，但两者尚未串联；owner/云端尚未给出最终保底定义（阈值、必出物品或品质、配置项）。本片只提供由调用方完全控制策略的纯函数组合，不写死任何阈值、保底内容或生产掉落表，也不改变 `NecromorphLoot`/现有掉落。
- **实现**：新增 `dev.g2xmc.loot.PityLoot`。`Rule(tableId, threshold, guaranteed)` 校验非空表 ID、`threshold >= 1`、非空保底表；`Result(stacks, guaranteed, missesAfter)` 防御复制列表并校验 `missesAfter >= 0`。`roll(normal, seed, rolls, pity, rule, hitTest)`：若 `pity.guaranteeDue(tableId, threshold)` 为真，下一次调用只滚 `guaranteed` 表一次（`rolls` 传 1）、`recordHit` 清零计数并返回 `guaranteed=true, missesAfter=0`；否则滚动 `normal` 表（调用方传入种子和次数），`hitTest` 仅检查普通表结果，命中时清零返回 `missesAfter=0`，未命中时 `recordMiss` 并返回累计未中数。`hitTest` 不参与保底表选择，保底表也不与普通表叠加。
- **测试**：`LootPityGameTest` 新增 `pityRollUsesCallerGuaranteedTableAfterThresholdAndResets`（总 2 条）：测试夹具普通表仅 `junk_valuable` 1 个、保底表 `ammo_recyclable` 2 个、调用方阈值 2、命中判定仅认 `ammo_recyclable`；第 1 次普通 miss=1，经 `LootPity.CODEC` 往返重挂后第 2 次 miss=2 且 `guaranteeDue` 为真；第 3 次只出保底表 2 个且不混普通表、计数清零；第 4 次回到普通表 miss=1；先存 1 个 miss 再滚普通表命中时计数清零；零阈值与空表 ID 的规则被拒绝。本机 **437 单测 / 48 类、`All 317 required tests passed`**；反向验证：临时忽略 `guaranteeDue` 分支 → “the threshold must roll the guaranteed table on the next request”精确失败，恢复后 317/317。
- **NOT RUN**：最终保底阈值/必出物品或品质定义、生产掉落表接入/`NecromorphLoot` 调用、配置项（`ServerConfig`）、质量权重、真实掉落/存档重启/多人/客户端；本片未启用普通玩家入口或新掉落。
- **编号说明**：D131 已占用；本条按 **D132** 落地；下一号 **D133**。

## D133 — P4 尸变体击杀掉落接入保底计数首片

- **日期**：2026-12-19
- **背景**：接 D126（玩家持久连续未中计数）、D132（调用方保底表组合）与 #118 的“保底另做，先明确计数归属和跨重启”：现有尸变体击杀掉落尚未记录任何保底计数，owner 也尚未给出最终阈值、必出物品/品质或配置项。本片只接通现有击杀掉落的计数归属：有击杀玩家时，按本次 `NecromorphLoot.onDeath` 实际掉落数量是否为 0 记 miss 或 hit；不改变掉落几率/数量/物品，不触发保底，不选默认阈值。
- **实现**：`NecromorphLoot` 新增公开表常量 `PITY_TABLE = "necromorph_loot"`；`onDeath` 在已有掉落计算后、对有 `killer` 的击杀调用包内 `recordPityOutcome(killer, dropped)`：`dropped > 0` 时 `Profiles.pity(killer).recordHit(PITY_TABLE)` 清零，否则 `recordMiss(PITY_TABLE)` 累加；`killer == null` 不记录，无击杀归属时不写任何玩家。未改动 `LootPity`/`PityLoot` 规则，也未调用 `PityLoot.roll` 或设置阈值/保底表/配置键；现有 `NecromorphLoot` 的掉落率、数量、科技点结算与弹药台比例均不变。
- **测试**：`LootPityGameTest` 新增 `necromorphKillRecordsMissAndClearsOnDrop`（总 3 条）：用真实 `NecromorphLoot.onDeath`，以固定随机种子 `0`（小怪档 0.09 几率下 `nextDouble=0.731` 不中）确认掉落 0 且该玩家 `necromorph_loot` 计数为 1；固定种子 `4192`（`nextDouble=0.0893 < 0.09`，掉落 1..3）确认掉落 ≥1 且计数清零；无击杀者调用不改计数。本机 **437 单测 / 48 类、`All 318 required tests passed`**；反向验证：临时从 `onDeath` 移除 `recordPityOutcome` 调用 → “a credited kill with no drop must increment the killer's pity misses”精确失败，恢复后 318/318。
- **NOT RUN**：最终保底阈值/必出物品或品质、配置项、`PityLoot` 在击杀路径的阈值触发、质量权重、真实尸变体实体/真实玩家击杀与物品掉落、存档重启/多人/客户端；测试夹具用 `ItemEntity` 走小怪档与固定随机种子，不代表实机掉落已验证；未启用普通玩家保底效果或新掉落。
- **编号说明**：D132 已占用；本条按 **D133** 落地；下一号 **D134**。

## D134 — P4 按原作裁决撤销自创击杀掉落保底计数接线

- **日期**：2026-12-19
- **背景**：Owner 在 #118 新裁决（2026-12-19T06:41:09Z）：「保底完全按原作，不自创」：原作有保底的来源按原规则实现，原作没有保底的来源 G2XMC 也不加；D132（#167）是未接正式掉落的原型，其 N+1/计数/替换整批不算正式规则。云端跟进评论 `7863229014` 要求先断开普通 `onDeath` 计数写入（或默认关闭），保留 D126/D132 独立原型和测试，不清玩家存档、不把已累积的试验计数当正式数据，回归默认击杀不新建、不累加也不清除保底状态，原掉落与科技点照旧。本地只读调查 v1.0.52 原件（回复见 #118 评论 `7863635760`）：敌人击杀掉落、宝箱/地图容器、商店/每日刷新、任务奖励均**确认无**次数保底；唯一确认有的“必出”是天赋 S08「基础求生训练」额外掉落一份食物（30/20/10 次击杀阈值、击杀者本人、按 6 个角色存 `GG_save_D`），不是装备掉落保底；装备单件生成必得词条、S120 上限增加、S72 当次掉率增加均不是连续未中保底。1.0.54 与运行时实测未核对。按裁决，D133 把自创保底计数接到尸变体击杀掉落路径不符合原作，本片撤销该生产接线。
- **实现**：`NecromorphLoot` 移除 D133 的 `PITY_TABLE` 常量、`recordPityOutcome` 方法与 `onDeath` 中的调用；`onDeath` 恢复为只做原有 116 行逻辑（掉落几率/数量/物品与科技点结算不变）。`LootPity` 与 `PityLoot` 保留为未接生产掉落路径的原型，类注释明确标注 #118 裁决确认原作无装备/敌人掉落连续未中保底，不得在无原作证据时接入生产掉落；D126 的玩家附件仍注册但击杀掉落不写、不读。未实现 S08 食物保底、未新增装备掉落保底、未改弹药台比例/配置/客户端。
- **测试**：`LootPityGameTest` 将 D133 的 `necromorphKillRecordsMissAndClearsOnDrop` 改为 `necromorphKillDoesNotWriteSelfInventedPityCounters`（仍 3 条）：先以空附件用真实 `NecromorphLoot.onDeath` + 固定种子 `0`（不掉落）/`4192`（掉落）断言不新建任何计数/表集合仍为空；再预置 `necromorph_loot=3`、`other_fixture=1`，同种子与无击杀者调用断言计数与表集合均不被累加或清除。未改动/清空任何已有玩家存档或 `Profiles.LOOT_PITY` 注册。本机 **437 单测 / 48 类、`All 318 required tests passed`**；反向验证：临时在 `onDeath` 写入 `recordMiss("necromorph_loot")` → 空附件段 “a default credited miss must not create a new pity counter”精确失败（加入空附件断言前旧探针曾在预置段“a credited kill with no drop must not write a self-invented necromorph_loot counter”失败），恢复后 318/318。
- **NOT RUN**：S08 食物天赋实现与运行时触发偏移/多人边界验证、1.0.54 与 v1.0.52 的资产差异、原作编辑器源图、真实尸变体/玩家击杀与存档重启/客户端；调查证据见 #118 评论，未把静态字节码解读当作实机通过。
- **编号说明**：D133 已占用；本条按 **D134** 落地；下一号 **D135**。

## D135 — S4/S3 战斗背包窄屏复用拾取结果提示

- **日期**：2026-12-19
- **背景**：接 #120 独立复核评论 `7860379103`：`CombatBackpackScreen` 的拾取结果只在宽屏左侧附近列表面板下方显示；窄屏/紧凑布局下虽然发的是同一个 `pickupRequest(UUID)`，满包时看起来像点了没反应，且窄屏最多可见行数/文字遮挡尚未实机核对。复核建议普通玩家开放前让窄屏复用同一结果提示，不改服务端或键位；真实客户端/网络/多人仍 NOT RUN。
- **实现**：`CombatBackpackScreen` 抽出共享 `pickupStatusText()`/`pickupStatusColor()`，继续使用现有 `menu.g2xmc.combat_backpack.pickup.*` 文案（不新增 lang/服务端/协议/键位），宽屏分支复用它，`INVENTORY_FULL` 统一显示警告色 `WARNING`。紧凑布局（`p.x()<116`，含窄屏和侧栏紧凑）：点击附近列表发出拾取请求时记录 `lastPickupFeedbackTick`，在 60 tick 内显示最近结果；窄屏列表展开且非空时在列表底部预留 `COMPACT_STATUS_HEIGHT=11` 的状态条并纳入 `compactPanelAt` 点击吞没与 `compactRows` 计算（按预留高度重算可见行数，通常少 1 行，平时仍最多 5 行），文字放在状态条内不覆盖列表行/动作按钮；列表折叠或附近为空时改在动作状态行显示，60 tick 后恢复原有吃食提示/拒绝文案。未改服务端菜单、网络包、协议字段、键位、普通玩家入口或宽屏左栏布局。
- **测试**：`CombatBackpackPickupGameTest` 新增 `pickupWithFullInventoryReportsFullWithoutMovingDrop`（总 3 条）：用 36 格各 `cobblestone ×64` 填满玩家背包，通过真实 `CombatBackpackMenu.pickupRequest` / `acceptPickup` 拾取 1 个钻石掉落，断言接受返回 false、`pickupResponseCode` 为 `INVENTORY_FULL.ordinal()+1`、掉落物仍存活且数量 1、玩家未获得钻石。本机 **437 单测 / 48 类、`All 319 required tests passed`**；反向验证：临时把 `CombatBackpackMenu.acceptPickup` 对 `INVENTORY_FULL` 写入 `PICKED_UP` 响应码 → “a full inventory must report INVENTORY_FULL, got 1”精确失败，恢复后 319/319（中间一次既有网络/偶发失败已复跑通过）。
- **NOT RUN**：真实客户端窄屏/宽屏/侧栏紧凑渲染、按钮/列表点击、状态条与文字遮挡（含侧栏紧凑布局与吃食进度条同时出现时）、60 tick 反馈时序、GUI 缩放/分辨率、真实满包玩家/存档重启、双客户端/多人/网络时序、普通玩家入口；本片只对客户端渲染代码做静态核对，不把代码审查当客户端实测。
- **编号说明**：D134 已占用；本条按 **D135** 落地；下一号 **D136**。

## D136 — P5 正式回收原始数据表首片

- **日期**：2026-12-19
- **背景**：接 #119 拆解机 Owner 裁决：通用可拆解条件是物品数据里的弹药原料回收量不为 0（并非按分类设第二道硬门槛），产出给弹药原料；测试夹具与正式数据分开。D129–D135 的回收量均来自测试夹具（`RecycleAmount` 组件手写值），正式 515 行仍未落表。本片只把已解码主表里的非零原始回收字段固化为正式数据资源与校验加载器；不选取取整/产出推导规则，不注册物品，不写 `Item.Properties`，不生成/写入 `RecycleAmount` 组件，不接拆解机生产路径。
- **实现**：新增 `tools/gameplay/gen_recycle_table.py`，仅读仓库已提交的 `tools/gameplay/decoded/item_tables.json`（并用 `catalogue.json` 给装备行带上 `eq_XXXX` 交叉引用），写 `src/main/resources/data/g2xmc/gameplay/recycle_table.json`。资源 schema 1、`total_rows=1516`、按 section 统计 `equipment=304 / use=0 / misc=173 / upgrade_mods=38`，共 **515** 条；字段 `equipment → bullet_rate`，`use/misc/upgrade_mods → price_bullet`；每条含 `key=section:global_id`、`global_id`、`field`、`raw`（原值，不取整），装备额外带 `catalogue_id`；零值行一律省略，夹具值不进表。新增 `dev.g2xmc.data.FormalRecycleTable`（`current()` 加载 classpath 资源；严格校验 schema、section 对应字段、正有限 raw、唯一 key、装备必须有 `catalogue_id`、`counts` 与实际条目一致；提供 `size/totalRows/entry/entries/count/counts`），无生产玩法调用。`fabric.mod.json` 的 `fabric-gametest` 注册新 GameTest。
- **测试**：新增 `FormalRecycleTableGameTest.formalRecycleTableMatchesDecodedPositiveRows`：断言 515 条/1516 行、304/0/173/38 计数合计 515；样本 `equipment:1` raw=2.0/`bullet_rate`/`eq_0001`、`equipment:2` raw≈0.20000000298023224、`equipment:26` 零值省略、`misc:771` raw=450.0、`upgrade_mods:1440` raw=120.0、`upgrade_mods:1477` raw=240.0、use 段为空；逐条断言 key 唯一、raw 正且有限、非装备不带 `catalogue_id`、不存在 `test_fixture:*` 测试夹具。本机 **437 单测 / 48 类、`All 320 required tests passed`**；反向验证：临时把资源 `equipment:1` 的 raw 从 2.0 改为 3.0 → “equipment:1 must keep decoded bullet_rate 2.0 and eq_0001, got … raw=3.0”精确失败，恢复后 320/320（中间既有网络/偶发失败已复跑通过）。
- **NOT RUN**：取整/舍入与产出推导规则、515/1516 件的实际物品定义与 `Item.Properties`/注册、向真实物品栈写入 `RecycleAmount` 组件、拆解机生产物品接入、原始 decoded JSON 的重新解码复跑、真实客户端/存档重启；本片只是数据与加载器，未启用普通玩家或生产拆解产出。
- **编号说明**：D135 已占用；本条按 **D136** 落地；下一号 **D137**。

## D137 — P5 正式回收表加载器与生成脚本校验补片

- **日期**：2026-12-19
- **背景**：接 D136 审核 P3：加载器缺少 section 白名单、`total_rows` 仅 `>=1`、缺字段会抛 NPE、`recyclable()` 恒真；生成脚本无源行数断言且 `numeric()` 遇非法值静默当 0。本片只收紧数据加载/生成校验并补回归，不改变已提交资源内容，不新增取整/产出推导/物品注册/组件/生产机器接线。
- **实现**：`FormalRecycleTable` 增加 `SECTIONS = equipment/use/misc/upgrade_mods` 白名单；`Entry` 校验 section 在表内、字段必须与 section 对应、装备必须有非空 `catalogue_id`、非装备不得携带 `catalogue_id`；删除恒真的 `recyclable()`（调用方按 `raw() > 0` 判断）。`parse` 严格校验 schema/total_rows/counts/entries 均为数字/对象类型，拒绝未知 section、缺失四个 section 任一 counts、counts 与条目不一致、`total_rows < entries.size()`；新增 `requiredInt`/`requiredDouble`/严格 `requiredString`，缺失 `global_id`/`raw` 抛出可读 `IllegalStateException` 而非 NPE。`gen_recycle_table.py` 的 `numeric()` 拒绝 bool/None/非数值字符串/非有限/负数（仍接受解码的 `+0` 写法），`build` 校验字段存在、`runtime_row_count` 等于四段行数、所有装备行有 catalogue 且 catalogue 行数等于装备行数；生成结果与已提交资源逐字节/逐值一致（未改资源）。
- **测试**：`FormalRecycleTableGameTest` 更新既有断言为 `raw() > 0`，新增 `formalRecycleTableParserRejectsMalformedRows`（共 2 条）：有效最小表可解析，缺失 `global_id`、`raw=0`、未知 section、counts 不匹配、缺失 use count、`total_rows=0`、非装备带 `catalogue_id` 均按精确消息拒绝。新增 `tools/gameplay/tests/test_recycle_table.py` 3 条 Python 测试：`build(DEFAULT_DECODED, DEFAULT_CATALOGUE)` 与提交 `recycle_table.json` 逐项相等、515/1516 与 304/0/173/38 计数/样本/键唯一/无夹具/catalogue 规则；`numeric` 接受 `+0` 并拒绝非法值；`build` 拒绝 `runtime_row_count` 错误、缺字段、非法数值与缺 catalogue。本机 **437 单测 / 48 类、`All 321 required tests passed`、Python 3 tests OK**；反向验证：临时禁用非装备 `catalogue_id` 拒绝 → “malformed recycle table must be rejected: non-equipment recycle entry must not carry a catalogue id”精确失败，恢复后 321/321。
- **NOT RUN**：取整/舍入与产出推导、515/1516 件实际物品定义与 `Item.Properties`/注册、向真实物品栈写 `RecycleAmount` 组件、拆解机生产接入、raw decoded 重解码复跑、真实客户端/存档重启；资源内容未改、未启用普通玩家/生产拆解产出。
- **编号说明**：D136 已占用；本条按 **D137** 落地；下一号 **D138**。

## D138 — P4 正式品质掉落权重表与固定种子抽取原型

- **日期**：2026-12-19
- **背景**：D118 解码资料中已有 `table_loot_LV_random` 的六档品质权重（`equipment_affixes.json` 6 行，原值 0.36893999576568604 / 0.30847999453544617 / 0.22924000024795532 / 0.0646200031042099 / 0.021539999172091484 / 0.007180000189691782，source display LV_1_bad..LV_6_forget），且报告明确品质到 small/normal/big 档位权重与等级门控仍 UNKNOWN。本片只把这份已解码六档原始权重固化为正式数据资源与严格加载器，并提供纯固定种子抽取原型；不接任何生产掉落/保底规则（遵守 #118 原裁决：不自创保底）、不选等级门槛、不推断 cohort 映射、不生成物品或写组件；不改变现有掉落/概率/物品/客户端。
- **实现**：新增 `tools/gameplay/gen_quality_weights.py`，只读已提交 `tools/gameplay/decoded/equipment_affixes.json` 的 `table_loot_LV_random`，校验 6 行/row_count=6/codes 0..5 各一次/显示名非空/权重正有限/总和 1±1e-5，写 `src/main/resources/data/g2xmc/gameplay/quality_weights.json`（schema 1、来源、note、`weights[{quality,code,source_id,weight}]`，不取整）。新增 `dev.g2xmc.data.FormalQualityWeights`：严格加载/`parse` 校验 schema、正好 6 档、quality 顺序对应 code 0..5 且不重复、code 与枚举一致、source_id 非空、weight 正有限、总和 1±1e-5；提供 `weights()`/`weight(quality)`/`totalWeight()` 与纯函数 `roll(long seed)`（`RandomSource.create(seed).nextDouble()*totalWeight` 累计扣权重，固定种子结果稳定；欠浮点尾差回退末档）。无生产玩法调用；`fabric.mod.json` 注册新 GameTest。
- **测试**：新增 `FormalQualityWeightsGameTest.formalQualityWeightsMatchDecodedTableAndRollSeeded`：断言 6 档完整顺序与解码权重/source_id；`roll` 固定种子 4096→BAD、608→NORMAL、0→GOOD、2048→VERY_GOOD、5760→EPIC、5189→FORGET 且重复调用一致；畸形表拒绝未知 quality、code 不匹配、weight=0、总和不等于 1、空 source_id、非 6 档数组。新增 `tools/gameplay/tests/test_quality_weights.py` 2 条：生成结果与提交资源逐项相等、顺序/权重/总和；`build` 拒绝 row_count 错、总和非 1、code 越界、非数值权重。本机 **437 单测 / 48 类、`All 322 required tests passed`、Python 2 tests OK**；反向验证：临时让 `roll` 恒返回 BAD → “seed 608 must draw NORMAL, got BAD”精确失败，恢复后 322/322。
- **NOT RUN**：实际品质掉落/物品生成、small/normal/big 档位映射、等级门控、掉落表接线、保底规则（按 #118 不自创）、物品定义/注册/组件、客户端/存档重启/多人；本片只是数据与纯抽取原型，未启用普通玩家/生产掉落。
- **编号说明**：D137 已占用；本条按 **D138** 落地；下一号 **D139**。

## D139 — P5 拆解机漏斗送入菜单链与机器移除恢复回归

- **日期**：2026-12-19
- **背景**：接 #119 Owner 裁决的验收口径「漏斗送入后能参与同一取料流程」，以及 D130/D131 的机器缺失/pending 清理边界：D129 的漏斗测试只直接调用 `machine.processFirst`，未覆盖真实菜单+机器账本路径；D130/D131 覆盖了内容变更/余额不足，未覆盖机器被破坏后 pending 清理与掉落物不丢失。本片只补测试，不改产品代码/服务端行为/物品/定价/客户端。
- **实现**：仅修改 `src/main/java/dev/g2xmc/player/DisassemblyMenuGameTest.java`，新增 2 条 GameTest（该类增至 7 条，`Disassembly.java` 等生产代码未改）：`hopperInsertedStackProcessesThroughMachineMenuAndLedger` 用真实 `Blocks.HOPPER` + `HopperBlockEntity.pushItemsTick` 将带 `RecycleAmount(9)` 的栈送入机器槽 0，经 `DisassemblyMenu.openFor` + `menu.disassembleRequest(0)` + `menu.accept` 走生产机器账本，断言 DISMANTLED、输入消耗、scrap=9、pending 清空且 completed 回执存在，重放返回 REPLAYED 不重复入账；`destroyedMachineClearsPendingWithoutSwallowingDroppedStack` 先 `openFor` 并 `prepareMachine` 记录 pending，再 `helper.destroyBlock` 破坏机器并确认容器栈以 `RecycleAmount(9)` 掉落，随后菜单 `accept` 因 `stillValid` 拒绝、`Disassembly.commit` 返回 INVALID_INPUT、pending/completed 均清空且 scrap=0、掉落栈仍存活未吞。
- **测试**：本机 **437 单测 / 48 类、`All 324 required tests passed`**；反向验证：临时在 `Disassembly.commitMachine` 的机器缺失分支移除 `ledger.removePending(requestId)` → “a missing machine must clear pending without consuming or crediting”精确失败，恢复后 324/324。
- **NOT RUN**：真实客户端/菜单渲染/网络/专服存档重启/双客户端、正式 515 行物品定义/Item.Properties/注册/组件生成、生产定价/舍入、外部漏斗从拆解机抽取规则、普通玩家入口；本片未新增生产行为。
- **编号说明**：D138 已占用；本条按 **D139** 落地；下一号 **D140**。

## D140 — P4 品质颜色显示与四件测试补给品质

- **日期**：2026-12-19
- **背景**：D114 首个品质切片只给野战外套写 GOOD；D118 原值报告已解码六档品质颜色（`equipment_enums.json` 的 `STR_EQ_LV_color`：0xCCCCCC / 0x0ECC0F / 0x0841CC / 0xCC1A7D / 0xCC6108 / 0xCC0909），但客户端提示只有纯文本；`/g2 kit` 固定测试补给只给外套写品质，另外三件锚点装备没有品质。本片只把解码颜色接入枚举/客户端品质提示，并把固定测试补给的 GOOD 品质覆盖到四件锚点（外套保留 VIT+2 词条）；不改基础属性、价格、词条、掉落、普通玩家入口或现有 662 件未注册装备。
- **实现**：`EquipmentQuality` 增加 `color` 字段与 `color()` 访问器，六档使用上面已解码 RGB（由解码 float×255 核对）；客户端 `G2xmcClient` 的 `ItemTooltipCallback` 对品质提示行使用 `.withStyle(style -> style.withColor(quality.color()))`。`G2Commands` 抽出包内 `grantKit(ServerPlayer)`（命令 `/g2 kit` 调它，内容/顺序/64 scrap/武器槽填充与以前一致），对 `FIELD_JACKET/FIELD_PANTS/FIELD_BOOTS/LUCKY_CHARM` 均写 `GOOD` 品质；仅外套继续写 `EquipmentAffix(2)`。无新物品、无语言/协议/键位/服务端行为变化。
- **测试**：`EquipmentQualityGameTest` 既有用例增加六档颜色断言（0xCCCCCC/0x0ECC0F/0x0841CC/0xCC1A7D/0xCC6108/0xCC0909）；新增 `G2KitGameTest.kitGivesAllAnchorsGoodQualityAndKeepsJacketAffix`：调用 `G2Commands.grantKit`，断言四件锚点都在背包且为 GOOD 品质、外套保留 VIT+2、其余三件无 affix、scrap=64。本机 **437 单测 / 48 类、`All 325 required tests passed`**；反向验证：临时不为长裤写 GOOD 品质 → “field pants must carry the GOOD kit quality, got Optional.empty”精确失败，恢复后 325/325。
- **NOT RUN**：真实客户端 tooltip 颜色渲染/字体/中文宽度、真实 `/g2 kit` 管理员命令链路与权限源码路径、其余 662 件装备品质/属性/价格/掉落/词条随机、普通玩家获取入口、真实存档重启/多人；本片不宣称客户端画面已实测。
- **编号说明**：D139 已占用；本条按 **D140** 落地；下一号 **D141**。

## D141 — P4 固定种子掉落表写入品质组件原型

- **日期**：2026-12-19
- **背景**：D119 的 `SeededLootTable` 能做固定种子物品/数量抽取，D138 的 `FormalQualityWeights` 能做固定种子六档品质抽取，D140 的 `EquipmentQuality` 已可用于物品栈；但两者尚未串联，掉落栈不会带品质。本片提供纯函数原型：同一张表、同一 seed、同一 roll 数生成确定的物品/数量并为每个栈写入所选品质组件；不接生产掉落/保底（遵守 #118 不自创）、不选 small/normal/big cohort/等级门控、不注册物品、不改现有掉落/客户端。
- **实现**：新增 `dev.g2xmc.loot.QualityLootRoll`：`Rolled(ItemStack stack, EquipmentQuality quality)` 防御复制并拒绝空栈；`roll(table, seed, rolls, qualities)` 校验非空/rolls>=0，调用 `SeededLootTable.roll(table, seed, rolls)` 保持物品/数量基线，再以 `RandomSource.create(seed ^ 0x9E3779B97F4A7C15L)` 派生独立确定性品质流，每个栈 `nextLong()` 交给 `FormalQualityWeights.roll` 选档，`EquipmentQuality.setOn(stack)` 写入组件后返回不可变结果列表；rolls=0 返回空列表。无生产调用方；`fabric.mod.json` 注册新 GameTest。
- **测试**：新增 `QualityLootRollGameTest.qualityLootRollIsDeterministicAndTagsStacks`：固定夹具表（`junk_valuable` 权重1/1个 + `ammo_recyclable` 权重1/2个）seed 12345 滚32次；断言结果物品/数量与 `SeededLootTable.roll` 基线逐项一致、每个栈可读出与返回值一致的 `EquipmentQuality` 组件、同 seed 两次结果物品/数量/品质完全一致、32次覆盖至少2档、0 roll 为空、负 roll 拒绝。本机 **437 单测 / 48 类、`All 326 required tests passed`**；反向验证：临时移除 `quality.setOn(stack)` → “roll 0 must carry its recorded quality component”精确失败，恢复后 326/326。
- **NOT RUN**：生产敌人/宝箱/商店/任务掉落接线、保底规则（按 #118 不自创）、small/normal/big 档位映射、等级门控、实际物品定义/注册/Item.Properties、客户端/存档重启/多人；本片只是原型，未启用普通玩家/生产掉落。
- **编号说明**：D140 已占用；本条按 **D141** 落地；下一号 **D142**。

## D142 — P4 品质相关审核 P3 收尾

- **日期**：2026-12-19
- **背景**：D138/D140/D141 审核遗留的 P3：`FormalQualityWeights.parse` 的 `getAsJsonArray` 在非数组时抛 ClassCastException、`getAsInt` 会截断小数 code、缺 schema 类型校验；测试中 `Long.MIN_VALUE` 自比恒真；`QualityLootRollGameTest` 重复断言未读取第二份栈且未测空栈拒绝；`G2KitGameTest` 的“其余锚点无 affix”只弱断言长裤。本片只收紧校验/测试，不改数据资源、玩法数值、掉落、物品或客户端。
- **实现**：`FormalQualityWeights` 增加 `requiredInt(row, key, owner)`：要求 JSON 数值并 `getAsBigDecimal().intValueExact()`，拒绝小数/溢出等非精确整数；schema 先按数值读取再判 1；`weights` 先用 `isJsonArray()` 校验再取，避免 Gson CCE；缺失/类型错的消息可读（`quality weights table is missing numeric schema` / `quality weight row has invalid integer code` / `quality weight row is missing numeric weight` / `quality weights must be an array`）。有效六档资源与 `roll(seed)` 行为不变。
- **测试**：`FormalQualityWeightsGameTest` 将恒真 `Long.MIN_VALUE` 自比改为 seed 42 的确定性检查，并新增 4 个畸形表拒绝：weights 非数组、code=0.5、weight 字符串、schema 字符串；`QualityLootRollGameTest` 改为断言第二个 `Rolled` 栈也带对应品质组件，并新增 `new Rolled(ItemStack.EMPTY, GOOD)` 被拒绝；`G2KitGameTest` 明确断言长裤/靴子/幸运符均存在且无 affix。本机 **437 单测 / 48 类、`All 326 required tests passed`**；反向验证：临时把 `requiredInt` 改为 `getAsInt()` 容忍小数截断 → “malformed quality weights must be rejected: quality weight row has invalid integer code”精确失败，恢复后 326/326。
- **NOT RUN**：生产掉落/保底/cohort/等级门控/物品定义注册/客户端/存档重启/多人；未改任何资源或玩法行为。
- **编号说明**：D141 已占用；本条按 **D142** 落地；下一号 **D143**。

## D143 — P5 测试补给加入拆解机回收夹具

> D233 将独立拆解机移出调试补给与生存流程。

- **日期**：2026-12-19
- **背景**：D123 起拆解机的固定 5 scrap 仅作为测试夹具；D140 之后 `/g2 kit` 给管理员机器/锚点装备，但没有带 `RecycleAmount` 的输入栈，管理员无法仅靠固定测试补给实机验证机器；D136 的正式 515 行回收表尚未接物品定义/注册。本片只在固定管理员 `/g2 kit` 测试补给中增加两件测试栈：`AMMO_RECYCLABLE` 3 个并写入测试用 `RecycleAmount(5)`（D123 同一测试值，不是正式产出），以及未标记 `JUNK_VALUABLE` 2 个作为零回收量对照；不改变机器逻辑、正式回收表、物品注册/组件生成、定价或普通玩家入口。
- **实现**：`G2Commands.grantKit` 在机器方块物品之后追加两栈：`new ItemStack(G2Items.AMMO_RECYCLABLE, 3)` 写 `new RecycleAmount(5)`；`new ItemStack(G2Items.JUNK_VALUABLE, 2)` 不写组件（0）。其余 kit 内容、顺序（在两件方块物品后新增）、GOOD 品质四锚点、外套 VIT+2、64 scrap、武器槽填充与权限/消息保持不变；无协议/键位/客户端改动。
- **测试**：`G2KitGameTest.kitGivesAllAnchorsGoodQualityAndKeepsJacketAffix` 增加断言：找到 `AMMO_RECYCLABLE` 栈数量 3 且 `RecycleAmount.of == 5`；找到 `JUNK_VALUABLE` 栈数量 2 且 `RecycleAmount.of == 0`；保留既有四锚点品质/affix/scrap 断言。本机 **437 单测 / 48 类、`All 326 required tests passed`**；反向验证：临时移除 `new RecycleAmount(5).setOn(recyclableFixture)` → “the kit recycle fixture must carry recycle amount 5”精确失败，恢复后 326/326。
- **NOT RUN**：真实 `/g2 kit` 管理员命令链路/权限源码路径、真实客户端菜单/拆解流程/存档重启/双客户端、正式 515 行物品定义/Item.Properties/注册/组件生成、生产定价/舍入、普通玩家入口；测试 5 值保持测试专用、未混入正式表。
- **编号说明**：D142 已占用；本条按 **D143** 落地；下一号 **D144**。

## D144 — P5 正式回收映射源值回归与原始品质枚举保留

- **日期**：2026-12-19
- **背景**：接 #119 评论 `7867458545`：D136/D137 的正式回收表已按 `source_row/global_id` 对齐 666 件装备，但需补一组源值回归验证原表品质枚举与目录中点的连接（重点是 144 / 2 / 395 与杂物 771），且不得靠改显示品质来修报价；正式整数产出、随机范围和取整仍未确定。本片只在正式回收行保留原始 `quality_enum` 并新增 Python 源值对齐回归，不改目录显示品质/价格、不定义正式产出/取整、不改机器/物品/客户端。
- **实现**：`gen_recycle_table.py` 对装备正回收行从 `item_tables.equipment.rarity_enum` 读取原始枚举并写入 `quality_enum`（缺失则报错）；重新生成 `recycle_table.json`，304 条装备行多该字段，非装备行不带。`FormalRecycleTable` 新增 `EQUIPMENT_QUALITY_ENUMS`（NewEnumerator0/3/4/5/6/7）与 `Entry.qualityEnum`：装备必须为非空且属于原始枚举集合、非装备不得携带；`parse` 读取可选字符串 `quality_enum`，补畸形拒绝（缺/未知枚举）。
- **测试**：`FormalRecycleTableGameTest` 断言 `equipment:1` NewEnumerator4、`equipment:2` NewEnumerator5、`equipment:144` NewEnumerator6 且 raw≈1.2000000476837158 / `eq_0144`、`equipment:395` 零值省略、`misc:771` 无 `quality_enum`；逐条校验装备枚举合法/非装备无枚举；解析拒绝缺枚举与未知 NewEnumerator1。`tools/gameplay/tests/test_recycle_table.py` 增加 `test_source_value_alignment_for_formal_mapping`：从 `equipment_enums` 解析枚举值、`table_price_info` 解析品质弹药基数，按 `base × bullet_rate × 1.05` 对 666 件装备计算候选并与目录中点比较，最大偏差 0.075（worst 446）；144 核对 `NewEnumerator6 → 基数270 → 340.2`，并显式证明误用 `equipment_quality.json` 的展示 `NewEnumerator5 → 180 → 226.8` 不匹配；2 核对 0.2 不得截断为 0、候选 37.8；771 为直接 `price_bullet=450`；395 倍率0/目录0/正式表缺席。本机 **437 单测 / 48 类、`All 326 required tests passed`、`test_recycle_table.py` 4 tests OK**；反向验证：临时放宽缺 `quality_enum` 拒绝 → “malformed recycle table must be rejected: equipment recycle entry needs a quality enum”精确失败，恢复后 326/326。
- **NOT RUN**：正式整数产出/取整/随机范围、515/1516 件实际物品定义与 `Item.Properties`/注册、向真实物品栈写 `RecycleAmount` 组件、拆解机生产定价接入、目录显示品质修正、客户端/存档重启/多人；本片只做数据字段与源值回归，未改任何产出/价格/显示品质。
- **编号说明**：D143 已占用；本条按 **D144** 落地；下一号 **D145**。

## D145 — P4 S08 食物保底计数状态机与持久化原型

- **日期**：2026-12-19
- **背景**：Owner 在 #118（2026-12-19T06:41:09Z）裁决「保底完全按原作，不自创」。本地只读 v1.0.52 静态调查（评论 `7863635760`）确认唯一“必出”规则为天赋 S08「基础求生训练」：击杀者本人计数；阈值 `clamp(40 - S8_LV*10, 10, 30)`（LV1=30 / LV2=20 / LV3=10）；满足阈值时保存 `1` 作为就绪标志，下一次怪物死亡额外给一份食物；就绪后的下一次击杀把计数写回 `2`；按角色/玩家保存单个整数。此次调查未核对 1.0.54、未启动原作实机、字节码静态解读非运行时验证；本片只落计数状态与持久化，不新增自创保底，也不接击杀/掉落。
- **实现**：新增 `dev.g2xmc.loot.S08FoodTalent`，保存单个 `cache` 整数与运行时 `readyForDrop` 标志；默认 `cache=0`、未就绪；`thresholdForLevel` 逐字使用 `Math.clamp(40 - level*10, 10, 30)`（LV0/1=30、LV2=20、LV3=10、超出 clamp 10）；`recordEnemyKill(level)` 按原字节码：`next=cache+1`、`armed=next>=threshold`、`ready=armed`、`cache=armed?1:next`（因此就绪后的下一次击杀从 cache=2 重新计数）；`CODEC` 只持久化这一个非负整数，解码时 `cache==1` 恢复 `readyForDrop=true`（对应 `CC_S_08_load_kill_count` 的 `cache==1 → is_enable=true`，包括静态解读中计数 1 与就绪哨兵 1 的歧义，不擅自“修正”）；负数加载拒绝。`Profiles.S08_FOOD_TALENT` 为 persistent + copyOnDeath 的玩家附件（`g2xmc:s08_food_talent`），提供 `s08FoodTalent(player)` / `setS08FoodTalent`。不修改 `LootPity`、`PityLoot`、`NecromorphLoot`、现有食物/物品或客户端。
- **测试**：`S08FoodTalentGameTest`（fabric-gametest 入口注册）覆盖阈值表；LV1 从 0 开始 29 杀不就绪、第 30 杀就绪且 cache=1、下一次击杀清除就绪并回到 cache=2、再从 2 起 28 杀就绪；LV2 第 20 杀就绪/重计 2；LV3 第 10 杀就绪/重计 2/从 2 起 8 杀再次就绪；NBT codec 只写单个 IntTag、1 恢复就绪、29 恢复未就绪、负数拒绝；两名玩家附件隔离。本机 **437 单测 / 48 类、`All 327 required tests passed`**；反向验证：临时不在就绪时写哨兵 1（cache=next）→ “arming must write the saved sentinel 1 and set ready”精确失败，恢复后 327/327。
- **NOT RUN**：真实击杀事件接线（`API_kill_enemy_P2P`/尸变体死亡顺序先 `LT_loot_update` 后计数是否等价）、11 种食物（668/672/674/675/676/680/681/682/691/692/714）的物品定义/随机列表/额外掉落、S8_on/S8_LV 天赋解锁与等级来源、六角色存档槽（G2XMC 单人档案）、真实存档重启/多人/友方 AI 分支、1.0.54 差异、客户端与实机；本片为未接线的状态/持久化原型，不是完整 S08 行为。
- **编号说明**：D144 已占用；本条按 **D145** 落地；下一号 **D146**。

## D146 — P4 S08 原始食物候选清单正式资源与严格加载

- **日期**：2026-12-19
- **背景**：D145 落下了 S08 计数状态原型；#118 原作 v1.0.52 静态证据（评论 `7863635760`）列出 S08 额外食物随机列表 `LT_EX_drop_food_S08_random_array` 的 11 个 global id：668 烤土司 / 672 烤土豆 / 674 咸水角 / 675 洋葱圈 / 676 牛角面包 / 680 袋装曲奇 / 681 糊塌子 / 682 鲷鱼烧 / 691 迅捷能量饮料 / 692 干面包 / 714 椰蓉，明确不含 667。本片只把该候选清单落成正式只读数据并与已解码 `item_tables.use` 交叉核对，不推断任何随机抽取顺序、概率算法、营养/效果、物品定义、注册或击杀掉落接线；不新增自创规则。
- **实现**：新增 `tools/gameplay/gen_s08_food_table.py`，按原列表硬编码 11 个 global id（显式源值，不自动猜测），从 `tools/gameplay/decoded/item_tables.json#use` 校验每行存在、name 非空、kind_enum 非空后生成 `src/main/resources/data/g2xmc/gameplay/s08_food_table.json`（schema 1、source/note、foods 11 行，字段仅 `global_id`/`name`/`kind_enum`，保持原始顺序；生成器显式拒绝 667 与重复）。新增 `FormalS08FoodTable` 严格解析/加载器：schema=1、恰好 11 行、id 正整数且≠667、全局 id 唯一、保持原列表顺序、name/kind_enum 为非空字符串、整数用 `getAsBigDecimal().intValueExact()`；对外仅提供不可变 entries/按 id 查询/contains/globalIds，不含抽取/掉落/物品注册。`FormalS08FoodTableGameTest` 注册 fabric-gametest 入口。未改 `S08FoodTalent`/`Profiles`/`LootPity`/`NecromorphLoot`/`G2Items`/客户端。
- **测试**：Python `test_s08_food_table.py` 2 条：committed 资源深相等生成结果；11 个 id 精确顺序（668/672/674/675/676/680/681/682/691/692/714）、无 667、name/kind_enum 与解码 `use` 行逐项一致；坏源行（缺 668、空 name、缺 kind_enum）被拒。Java `FormalS08FoodTableGameTest` 校验当前资源 11 条/顺序/不含667/668 的 kind=NewEnumerator3/714 存在/非 S08 id 不在表；valid 11 行可解析，并拒绝 schema=2、仅 10 行、重复 id、667、空 name、缺 kind_enum、错误顺序（含对应精确消息）。本机 **437 单测 / 48 类、`All 328 required tests passed`、`test_s08_food_table.py` 2 tests OK**；反向验证临时放开 667 拒绝 → “rejection should mention 'S08 food list must not include 667', got: S08 food order must match original list at index 10, got 667”失败，恢复后 328/328。
- **NOT RUN**：随机抽取/顺序算法（原列表 RNG 实现未核对）、11 种食物的营养/效果、物品定义/`Item.Properties`/配方/模型/贴图/注册、真实掉落接线与击杀事件、S8_on/S8_LV 天赋解锁、客户端/存档重启/多人、1.0.54 与实机；本片只做正式候选数据资源和严格读取，不改变任何玩法。
- **编号说明**：D145 已占用；本条按 **D146** 落地；下一号 **D147**。

## D147 — P4 S08 掉落资格与固定种子选择原型

- **日期**：2026-12-19
- **背景**：D145 已落 S08 计数/就绪状态，D146 已落 11 个食物候选的正式只读表。原作 v1.0.52 静态辅助函数 `check_S_8_EX_food_drop`（`PP_slasher` 抽取，见 scratchpad）显示：只有击杀者为 `Player_BP_Child`（或友方 AI 分支）且 `S8_on == true` 与 `S8_is_enable == true` 时，才取列表 `LastIndex` 并调用 `RandomIntegerInRange(0, lastIndex)`（含端点）选 1 个食物，`Array_Add` 到当前掉落数组；该函数**不**清除 `S8_is_enable`/计数，下一次击杀由 `CC_S_08_kill_count` 清零就绪并回 cache=2，且 `LT_loot_update` 先检查 S72 再检查 S08，`API_kill_enemy_P2P` 之后才调用计数函数。此片按此静态规则做未接线、固定种子的选择原型；不改生产掉落、不决定引擎 RNG 对齐、不创建物品、不消耗状态。
- **实现**：新增 `dev.g2xmc.loot.S08FoodDrop`：`roll(talent, talentOn, seed)` / 可注入表的 `roll(table, talent, talentOn, seed)`；不满足 `talentOn && talent.readyForFoodDrop()` 返回 `Result.none()`（id=0）；否则 `lastIndex = table.size()-1`，用 `RandomSource.create(seed).nextInt(lastIndex+1)`（对应含端点 `0..10` 均匀索引，固定种子原型）从 `FormalS08FoodTable.current()` 取条目并返回 `Result(true, globalId)`。`Result` 校验 selected 时 id≥1、未选中 id=0。**不**修改 `S08FoodTalent` 的 cache/ready、不写玩家附件、不触碰 `NecromorphLoot`/`LootPity`/`PityLoot`/`G2Items`/客户端；class javadoc 标明未接线原型、未接天赋解锁/等级、未注册食物物品、未声称与 Unreal RNG 流逐位一致。
- **测试**：`S08FoodDropGameTest`（注册 fabric-gametest 入口）覆盖：未就绪时即使 talentOn=true 或 false 都不选；LV3 第 10 杀就绪后 talentOn=false 仍拒绝且不破坏就绪；talentOn=true 在 64 个种子上对同一 seed 重复调用返回相同 id、所选 id 均属于正式 11 行表且≠667、跨 seed 观察到 >1 种食物、调用后 ready/cache=1 不变；再调用 `recordEnemyKill(3)` 清就绪并回 cache=2 后再次不选；`Result` 非法 selected/0 与 unselected/非0 被拒。本机 **437 单测 / 48 类、`All 329 required tests passed`**；反向验证临时固定 index=0 → “seeded S08 rolls must vary across seeds, saw [668]”精确失败，恢复后 329/329。
- **NOT RUN**：与 `LT_loot_update`→`API_kill_enemy_P2P` 死亡时序的生产接线、真实击杀者/友方 AI 分支、Unreal `RandomIntegerInRange` 与 Minecraft `RandomSource` RNG 流的一致性、11 种食物物品定义/`Item.Properties`/营养/效果/注册/掉落生成、S8_on/S8_LV 解锁与等级来源、六角色存档槽、真实存档重启/多人、客户端/实机与 1.0.54；本片仅选择原型，不改变任何玩法。
- **编号说明**：D146 已占用；本条按 **D147** 落地；下一号 **D148**。

## D148 — P4 窄屏背包进食进度条避让与布局几何回归

- **日期**：2026-12-19
- **背景**：接 #120 评论 `7867459093`：测试组得到可复现 GUI 目标 381×180（展开紧凑侧栏、≥5 附近候选、拾取结果与进食进度条同时出现，检查进度条是否被后绘制列表遮住）与 336×168 进度条遮挡对照。按现有布局公式复算：381×180 → compact side 布局 `x=6,y=6,pitch=27,width=369,height=168,actionY=131,barY=123`；有空拾取状态条时 5 行紧凑列表 `listY=26`、高 `5*18+11=101`，底边 y=127，覆盖后绘制的 y=123..125 进度条；336×168 → `actionY=115,barY=107`，列表 3 行底边 y=95，不重叠。D135 的屏幕改动本身不改；本片只修紧凑侧栏进食中的列表高度避让，真实渲染仍未实机验证。
- **实现**：把 `BackpackLayout` 从 `src/client/java/dev/g2xmc/client/screen` 移到 common `dev.g2xmc.combat`（公开 record + 公共常量/方法，纯 GUI 单位几何，无客户端类依赖），供 GameTest 直接覆盖；行为/公式不变，客户端 `CombatBackpackScreen` 导入并委托其常量与 `compactListX/Width/Y`、`compactRows`。`BackpackLayout.compactRows(nearbyCount, reserveStatus, reserveEatingBar)` 在 `side && reserveEatingBar` 时增加 4px 底部 guard（因为侧栏进度条在 `actionY()-8`、原列表底限 `actionY()-4`），把列表底边限制到进度条上沿或以上；客户端传入 `p.side() && progress != null`（仅进食进度存在时）。点击检测 `compactPanelAt`/`nearbyRowAt` 与绘制共用 `compactRows`，行数/命中区同步；非侧栏/非进食路径不变，服务端/协议/菜单/键位未改。
- **测试**：新增 common `BackpackCompactLayoutGameTest`（已注册 fabric-gametest 入口）：381×180 命中 compact side 公式与 barY=123，带拾取状态+进食条时 rows=4、列表底边=109 ≤ 123，无进食条时仍为 5 行；336×168 对照保持 rows=3、底边=95 ≤ 107；300×150 compact non-side 保持 4 行且在 action row/bar 之上。本机 **437 单测 / 48 类、`All 330 required tests passed`**；反向验证临时移除 guard → “381×180 with pickup status and eating bar must show 4 rows, got 5”精确失败，恢复后 330/330。
- **NOT RUN**：真实客户端 381×180 / 336×168 渲染截图、进度条/百分比文字与列表内容遮挡的像素级检查、GUI 缩放/不同字体、拾取结果与进食进度同时出现时的完整客户端时序、存档重启/多人；本片只做几何公式与 GameTest，未声称屏幕已实机通过；无服务端/协议/物品改动。
- **编号说明**：D147 已占用；本条按 **D148** 落地；下一号 **D149**。

## D149 — P4 S08 天赋等级服务与资格组合

- **日期**：2026-12-19
- **背景**：现有 `talents.json` 已有 `survival_008`（S08 基础求生训练：3 级、script_driven、无普通 effects，描述 30/20/10 杀后下一次额外一份食物）；D145 已落玩家计数/就绪附件，D146 已落正式 11 食物表，D147 已落资格+固定种子选择原型。本片加服务层把这些部件按当前**活动角色**的 `survival_008` 等级组合起来；把等级>0 当作原作 `S8_on` 的当前 G2XMC 代理（原作有独立运行时开关，未核对独立 toggle 语义），并明确写入文档。仍不接真实怪物死亡事件/`NecromorphLoot`、不注册食物物品、不生成物品、不写客户端；未新增自创阈值/概率。
- **实现**：新增 `dev.g2xmc.loot.S08FoodService`：`TALENT_ID = "survival_008"`；`level(Player)` 读取 `Profiles.get(player).current().talentLevel(TALENT_ID)`；`talentOn = level > 0`；`threshold(Player)` 委托 `S08FoodTalent.thresholdForLevel(level)`（LV1=30/LV2=20/LV3=10，clamp 10..30）；`recordEnemyKill(Player)` 在 level<=0 时直接返回 false 且不触碰附件，否则调用玩家 S08 附件的 `recordEnemyKill(level)`；`foodDropDue(Player)` = `talentOn && readyForFoodDrop`；`rollFoodDrop(Player, seed)` 委托 `S08FoodDrop.roll(attachment, talentOn, seed)`，不清状态、不生成物品。未改现有 `S08FoodTalent`/`S08FoodDrop`/`FormalS08FoodTable`/`Profiles`/`NecromorphLoot`/`LootPity`/`PityLoot`/`G2Items`/客户端。
- **测试**：`S08FoodServiceGameTest`（注册 fabric-gametest 入口）覆盖：新角色 level=0/off、threshold=30、服务击杀不推进附件（cache 保持 0）、不 due、不 roll；设为1级后 threshold30，29 杀不 arm→cache29、第30杀 arm cache1/due、seed 5 的 roll 返回正式11表内候选且 ready/cache1 不变、下一杀清就绪回 cache2；重置附件后 2 级 threshold20 第20杀 arm；3 级 threshold10 第10杀 arm；arm 后把等级清零：due/roll 被挡、击杀不推进且保留 cache1/ready、重新设回3级后恢复暴露该 armed 状态。本机 **437 单测 / 48 类、`All 331 required tests passed`**；反向验证临时去掉 `level<=0` 短路 → “an inactive S08 talent must leave the attachment cache untouched”精确失败，恢复后 331/331。
- **NOT RUN**：真实击杀事件接线（`LT_loot_update`/`API_kill_enemy_P2P` 顺序）、原作独立 `S8_on` 开关语义（当前以等级>0 代理）、友方 AI 分支、Unreal/MC RNG 对齐、11 种食物物品定义/营养/效果/注册/掉落生成、六角色存档槽与切换后的实机行为、真实存档重启/多人、客户端与 1.0.54；本片只是服务组合原型，不改变任何生产玩法。
- **编号说明**：D148 已占用；本条按 **D149** 落地；下一号 **D150**。

## D150 — P5 正式装备价格基数与回收候选中点

- **日期**：2026-12-19
- **背景**：D144 已在正式回收行保留原始 `quality_enum` 并核对到目录中点；其公式依赖解码 `table_price_info` 的六档弹药/金钱基数（`item_type_1_Equip_LV_Enum` 原始枚举→基数）。本片把六档基数从 `equipment_affixes.json#table_price_info` 落成正式只读资源，并把候选计算做成 common 只读校验 API；仍不定义正式整数产出、取整、随机范围或拆解机/物品接线，也不改目录显示品质/价格。
- **实现**：新增 `tools/gameplay/gen_price_bases.py`，严格解析 6 行 `table_price_info`：校验 row_count、code 0..5、`raw` 原始枚举非空、display_name 非空、money/bullet base 为正有限数值，按 code 排序生成 `src/main/resources/data/g2xmc/gameplay/price_bases.json`（原值 100/130/175/245/355/600 与 60/90/135/180/270/360；原始枚举 NewEnumerator0/3/4/5/6/7）。新增 `FormalPriceBases` 严格解析/加载器：schema=1、恰好 6 tiers、code 必须按 0..5 顺序、原始枚举唯一、source_id 非空、money/bullet 有限 >0、code 精确整数；提供只读 tiers/tier(qualityEnum)/bulletBase；`RecycleMidpoint.candidate(entry[,bases])`：装备通过原始 `qualityEnum`→`bulletBase × raw × 1.05` 返回未舍入候选 double，非装备直接返回 raw（例如杂物 771=450），未知枚举抛错；javadoc 明确仅为校验候选中点，不是正式输出/取整、不接机器。无现有类/资源/客户端改动。
- **测试**：Python `test_price_bases.py` 2 条：committed 源相等、6 档原始枚举/source_id/基数与解码逐项一致；缺表、5 行、坏 code、空枚举、0 基数拒绝。Java `FormalPriceBasesGameTest`：当前 6 档与首/第5/第6行精确值；`RecycleMidpoint` 装备 144=340.2（误用显示枚举 NewEnumerator5=226.8 且差>100）、装备 2≈37.8 且未被截断为 0、杂物 771 直接 450、395 缺席；遍历 515 条正式回收条目候选均有限>0且非装备等于 raw；valid 6 行解析与 schema2、7 行、错 code、重复枚举、money=0、source_id 非字符串拒绝。本机 **437 单测 / 48 类、`All 332 required tests passed`、Python 35 tests OK**；反向验证临时把候选因子改为 1.0 → “equipment 144 candidate must be 340.2, got 324.00001287460327”精确失败，恢复后 332/332。
- **NOT RUN**：正式整数产出/取整/随机范围、拆解机生产定价接线、515/1516 件物品定义/注册/组件、目录显示品质修正、真实客户端/存档重启/多人、1.0.54 与实机；本片仅正式原始基数资源与只读候选中点校验，不改变任何玩法或产出。
- **编号说明**：D149 已占用；本条按 **D150** 落地；下一号 **D151**。

## D151 — P4 S08 食物候选表补齐原始稀有度与价格字段

- **日期**：2026-12-19
- **背景**：D146 的 `s08_food_table.json` 只有原列表 11 个 global id 与解码 `name/kind_enum`；未来物品定义/注册还需要同一行的原始稀有度与价格字段。本片从 `item_tables.json#use` 补齐这 11 行的 `rarity_enum`、`price_money`、`price_bullet`（原始数值），加严格源校验与加载校验；仍不推断营养、食物效果、随机抽取/概率、物品定义/Item.Properties/注册、掉落或客户端，不新增自创规则。
- **实现**：`gen_s08_food_table.py` 对每个原列表 id 额外读取 `rarity_enum`（非空字符串）、`price_money`（严格数值 >0）、`price_bullet`（严格数值 >=0；解码 `"+0"` 转原始 0.0，拒绝非数值/非有限/负值），写入 `s08_food_table.json` 每行 6 字段（`global_id/name/kind_enum/rarity_enum/price_money/price_bullet`）；note 更新为仅原始字段、不含营养/效果/注册/掉落；保留 11 个原 id 顺序与 667 排除。`FormalS08FoodTable.Entry` 增 `rarityEnum/priceMoney/priceBullet`，校验 rarity 非空、money 有限且 >0、bullet 有限且 >=0；parser 对新字段做字符串/数值类型严格校验并保持 11 行/顺序/唯一/无667 校验。现有 `S08FoodTalent/S08FoodDrop/S08FoodService` 及其他资源/客户端未改。
- **测试**：Python `test_s08_food_table.py` 2 条更新：每行字段集合精确 6 个，与解码 `use` 的 name/kind/rarity/price_money/price_bullet 逐项一致（`"+0"` 作为 0.0），并拒绝缺 `rarity_enum`、price_money=0、price_bullet=-1、price_money 非数值。Java `FormalS08FoodTableGameTest` 增加 668 的 rarity NewEnumerator4/price 30/0、672 的 rarity NewEnumerator3/30、全表 rarity 非空/price 有效断言，以及 parser 拒绝缺 rarity_enum、money=0、bullet=-1、money 非数值（精确消息）。本机 **437 单测 / 48 类、`All 332 required tests passed`、Python 35 tests OK**；反向验证临时把 money 校验放宽为 `<0` → “malformed S08 food table must be rejected: S08 food price_money must be finite and > 0”精确失败，恢复后 332/332。
- **NOT RUN**：11 种食物的营养/饱食度/效果、随机抽取顺序/概率、物品定义/Item.Properties/配方/模型/贴图/注册、真实掉落/击杀接线、S8_on/S8_LV 独立开关、六角色实机切换/存档重启/多人、客户端/1.0.54 与实机；本片仅补齐正式只读候选表的原始字段，不改变任何玩法。
- **编号说明**：D150 已占用；本条按 **D151** 落地；下一号 **D152**。

## D152 — P4 S08 元数据审核 P3 收尾

- **日期**：2026-12-19
- **背景**：D151 独立复核指出 S08 元数据生成器 `numeric()` 把 Python `bool` 当数值（`True`→1.0）、`float` 重复转换、Python 源值对照复用了被测函数，以及 `FormalS08FoodTable.parse` javadoc 未更新；另生成器有对固定元组恒真的 667 自检。本片只做审核 P3 收尾，不改正式 `s08_food_table.json`、加载器行为或任何玩法。
- **实现**：`gen_s08_food_table.py` 的 `numeric()` 显式对 `isinstance(value, bool)` 先拒绝，仅接受 int/float/str 并可转有限 float（消除 bool 被当作 1/0 与重复 float）；移除 `any(global_id == 667)` 恒真自检（原列表常量不含 667，正式加载器仍拒绝 667）；Python `test_s08_food_table.py` 新增独立 `decoded_decimal` 解释 `"+0"/"+0.0"` 与 float，逐项对照 decoded 的 money/bullet 不再调用生成器 `numeric()`；新增 `price_money=True` 假源拒绝断言；`FormalS08FoodTable.parse` javadoc 补齐 non-blank name/kind/rarity、money>0、bullet>=0。
- **测试**：本机 **437 单测 / 48 类、`All 332 required tests passed`、Python 35 tests OK**；反向验证临时去掉 bool 拒绝 → `test_build_rejects_bad_source_rows` 在 `price_money=True` 断言“ValueError not raised”精确失败，恢复后 Python 35/35。正式资源与 D151 完全一致，无 GameTest/Unit 数量变化。
- **NOT RUN**：营养/饱食度/效果、随机抽取顺序/概率、item 定义/Item.Properties/配方/模型/贴图/注册、真实掉落/击杀接线、独立 `S8_on`/`S8_LV`、六角色实机/存档重启/多人、客户端/1.0.54 与实机；本片仅测试/加载器注释与生成器输入硬化。
- **编号说明**：D151 已占用；本条按 **D152** 落地；下一号 **D153**。

## D153 — P4 S08 死亡顺序预览与阈值击不掉落回归

- **日期**：2026-12-19
- **背景**：原作 v1.0.52 静态调查（#118 评论 `7863635760`）明确 `MG_AI_enemy_slasher_main` 死亡流程先 `LT_loot_update`（其中 `check_S_8_EX_food_drop` 检查 S8_on/S8_is_enable 并选食物），后 `API_kill_enemy_P2P`（`CC_S_08_kill_count` 计杀/清就绪）。D149/D147 分别有资格/选择原型但未组合死亡顺序；本片加未接线的纯预览方法验证：凑满阈值的那一杀只武装下一杀不立即掉食物；下一杀先返回候选再清就绪并回 cache=2；不生成物品、不接实体死亡事件。
- **实现**：`S08FoodService.previewEnemyDeath(Player, long seed)`：先读取 `foodDropDue(player)`，若 ready 则 `rollFoodDrop(player, seed)` 得到候选（否则 none），再调用 `recordEnemyKill(player)` 计杀/清就绪；返回本次掉落前检查的 `S08FoodDrop.Result`。talent 关闭时 foodDropDue=false、recordEnemyKill 不推进附件。javadoc 明确为未接线的死亡顺序预览，不 spawn 物品、不挂任何死亡 hook。未改 `S08FoodTalent`/`S08FoodDrop`/`FormalS08FoodTable`/`NecromorphLoot`/`LootPity`/`PityLoot`/`G2Items`/客户端。
- **测试**：新增 `S08FoodDeathOrderGameTest`（注册 fabric-gametest 入口，3 级）：前 9 次 preview 均未选且 cache 从1递增到9/未 due；第10次（达到阈值）返回 none，但 cache=1/ready=true（仅武装下一杀）；第11次返回正式 11 表内候选，随后 cache=2/ready=false/未 due；第12次 none 且 cache=3；等级清零并重置附件后 3 次 preview 均 none、cache 保持0。本机 **437 单测 / 48 类、`All 333 required tests passed`**；反向验证临时先计杀再检查掉落 → “the threshold kill itself must not drop: original checks drop before counting”精确失败，恢复后 333/333。
- **NOT RUN**：真实尸变体死亡接线与 `LT_loot_update`/`API_kill_enemy_P2P` 运行时顺序、真实击杀者/友方 AI、11 种食物营养/效果/物品定义/注册/掉落生成、独立 `S8_on` 开关、Unreal RNG 对齐、六角色实机/存档重启/多人、客户端与 1.0.54；本片仅死亡顺序预览，不改变任何生产玩法。
- **编号说明**：D152 已占用；本条按 **D153** 落地；下一号 **D154**。

## D154 — P4 布局 pitch23 与数值契约测试硬化

- **日期**：2026-12-19
- **背景**：D148 审核 P3 指出侧栏 pitch=23 的宽度区间（约 345–353）行数会从 4 降到 3 未点明；D152 审核 P3 指出 Python 源值 oracle 未镜像生成器对 bool/非有限的拒绝。本片只补自动化测试，不改生产逻辑/资源/玩法。
- **实现**：无生产代码改动。`BackpackCompactLayoutGameTest` 增加 `compactPitch23WidthsReserveEatingBarWithNoOverlap`：对 345/352/353×168 校验 fit 为 pitch=23、width=333、height=152、y=8、x=6/9/10、side+compact，actionY=117/barY=109；带拾取状态+进食条时 rows=3、底边=93≤109；无进食条时 rows=4、底边=111 会超过 109（证明 guard 在该宽度区间实际生效）。Python `test_s08_food_table.py` 增加 `test_numeric_contract_accepts_numbers_and_strings_but_rejects_bool_nonfinite`：锁定 `numeric()` 接受 0/1/1.5/"+0"/"+0.0"/"2.5"，并以 ValueError 拒绝 True/False/None/object/\"abc\"/\"nan\"/\"inf\"/\"-inf\"/\"1e999\" 与 nan/inf/-inf 浮点。
- **测试**：本机 **437 单测 / 48 类、`All 334 required tests passed`、Python 36 tests OK**；反向验证临时去掉 bool 拒绝 → 定向运行 numeric 契约测试在 `assertRaises(ValueError)` 处“ValueError not raised”精确失败，恢复后 Python 36/36。
- **NOT RUN**：真实客户端 345/352/353 宽度渲染与像素遮挡、GUI 缩放/字体、拾取+进食完整时序、存档重启/多人；S08 营养/效果、随机概率、物品定义/注册、真实掉落/击杀、独立 S8_on、客户端/1.0.54 仍 NOT RUN；本片仅测试硬化。
- **编号说明**：D153 已占用；本条按 **D154** 落地；下一号 **D155**。

## D155 — P4 S08 六角色槽位形状原型与静态存档歧义记录

- **日期**：2026-12-19
- **背景**：接 #118 新评论 `7876814669`：首次接真实掉落前需用**原作实际存档**确认两件事：① 三级第1杀后 `cache=1, ready=false` 与第10杀武装后 `cache=1, ready=true` 经现有只存整数 codec 读回都变成 `ready=true`，重登后下一杀是否多出食物；② 等级来自当前角色而计数是玩家共用一份，但 v1.0.52 静态调查是六份角色计数，需确认 A 武装切到 B 是否继承就绪、切回 A 是否保留。本地检查 `D:\G2Depart_ModVersion\build\ReleaseProbe\...\GG_save_D_*.sav` 夹具未检出 `S8_kill_count` 字段，且无原作运行环境/真实玩家存档可用于重登与切角色实测；因此本片不宣称运行结论、不接正式掉落，只按静态 `GSS_S_8_load_data`/`SSS_S_8_save_data` 的 `character_type` switch 建模六角色槽位形状并显式锁定编码歧义为未验证。
- **实现**：新增未接线 `dev.g2xmc.loot.S08CharacterCounts`：六个固定原角色 id `aya/mmj/nue/yuk/ten/res`，每槽持有独立 `S08FoodTalent`（单整数 cache + ready）；`CODEC` 为 string→S08FoodTalent 的 map，编码全部六槽，解码缺失槽回默认0、未知键/空值拒绝；提供 `slot/cache/ready/recordEnemyKill(character,level)`（仅操作该角色槽）。javadoc 写明这是静态六字段形状原型、实际原作存档/重登/切角色与哨兵歧义运行结果未验证，未挂玩家附件、不改 `Profiles.S08_FOOD_TALENT`（仍为单人原型）、不改 `S08FoodService`/`S08FoodDrop`/`NecromorphLoot`/物品/客户端，不接真实掉落。
- **测试**：新增 `S08CharacterCountsGameTest`（注册 fabric-gametest 入口）：六槽顺序与默认0/未就绪；aya 10次3级击杀（9次不arm、第10次 arm cache1/ready）不触碰 mmj；mmj 首杀得到 cache=1/ready=false（静态计数1与哨兵1歧义），独立10杀后 arm；aya 下一杀清就绪回 cache2 不影响 mmj；构造 aya cache1未就绪 + mmj cache1就绪，NBT codec 往返后两槽均 cache1/ready=true（显式记录“两个1读回都 ready”）；未知槽键经 codec 拒绝、未知 `slot("bad")` 抛错；`Profiles.s08FoodTalent` 仍是单人原型 cache1未就绪（说明生产/附件尚未切换）。本机 **437 单测 / 48 类、`All 335 required tests passed`**；反向验证临时让 `recordEnemyKill` 忽略角色参数都写 aya 槽 → “mmj's first-kill count is cache=1 with ready=false”精确失败，恢复后 335/335。
- **NOT RUN**：**原作真实存档的重登/切角色实测**（①第1杀/第10杀重登后下一杀是否多出食物；②A 武装切 B 是否继承、切回 A 是否保留）未取得证据，保持 UNVERIFIED；`Profiles`/`S08FoodService` 仍用单人附件未切换六槽；真实死亡接线、11 食物营养/效果/物品定义/注册/掉落生成、独立 `S8_on`、RNG 对齐、多人/存档重启/客户端/1.0.54 全部未跑；本片仅未接线静态形状原型，不改变玩法。
- **编号说明**：D154 已占用；本条按 **D155** 落地；下一号 **D156**。

## D156 — P4 S08 原作存档夹具扫描证据与普通计数读回回归

- **日期**：2026-12-19
- **背景**：接 D155/#118 对两项原作运行对照的未验证保留。本机对 `D:\G2Depart_ModVersion` 下全部 `.sav` 只读扫描：2039 份 `GG_save_D*.sav` 中 707 份含 S8 字段，且**全部只有 `S8_kill_count_AYA`**，值分布为 4（695份）/5（6份）/7（5份）/8（1份）；未检出 `S8_kill_count_MMJ/NUE/YUK/TEN/RES`、未检出值 `1`（武装哨兵或首次杀歧义态）、也未包含重登/切角色运行样本。该证据只说明实际存档夹具中观察到的是普通单整数字段 4/5/7/8 与仅 AYA 字段存在，不能回答① cache1 首次杀/武装重登行为、② A/B 切角色继承保留，两项仍 UNVERIFIED；不提交任何游戏存档文件，不接生产掉落。
- **实现**：无生产代码/资源改动。`S08CharacterCountsGameTest` 增加 `originalSaveObservedCountsRoundTripAsPlainUnreadyCaches`：对实际存档观察值 4/5/7/8，逐次调用 aya 3级击杀（均未达阈值）得到对应 cache 且未就绪；NBT codec 往返后 cache 保持原值且仍未就绪（与 cache=1 读回 ready=true 歧义对照）。其余既有隔离/歧义/Profiles未切换断言保留。
- **测试**：本机 **437 单测 / 48 类、`All 336 required tests passed`**；反向验证暂不新增（测试直接绑定观察值；D155 反向探针已覆盖槽隔离）；无资源/玩法改动。
- **NOT RUN/UNVERIFIED**：① 原作实际重登后第1杀/第10杀下一杀是否多出食物；② A 武装切 B/切回 A 的继承保留；原作 v1.0.52 独占真实玩家存档、其他角色字段样本、独立 `S8_on`、真实死亡/掉落接线、11 食物营养/效果/物品定义/注册、RNG 对齐、多人/存档重启/客户端/1.0.54 全部未完成；本片仅本地存档扫描证据与普通整数读回回归。
- **编号说明**：D155 已占用；本条按 **D156** 落地；下一号 **D157**。

## D157 — P4 S08 原作存档扫描工具与字段解析回归

- **日期**：2026-12-19
- **背景**：D156 手工扫描记录 2039 份 GG_save_D / 707 含 S8，审核侧复算出现 2047/2039 口径差异；为可复现，本片把只读扫描做成 `tools/gameplay/scan_s8_saves.py`，按 GVAS property frame（`S8_kill_count_*` ASCII 名后 NUL、类型 FString `IntProperty\0`、size=4、array_index=0、has_guid=0、4字节小端值）解析并输出聚合 JSON；不写回/复制/提交任何游戏存档，不接生产，仍保留 #118 两项运行对照 UNVERIFIED。
- **实现**：新增 `scan_s8_saves.py`：`decode_value(data, match)` 严格验证长度/type/size/index/guid 并返回 int（非 plain IntProperty 或截断返回 None）；`scan(root)` 遍历 `.sav`（忽略其他扩展名），统计全部 `.sav`、GG_save_D 文件、GG 含 S8、其他路径含 S8、按角色字段计数与 `character:value` 计数；CLI `--root` 默认 `D:\G2Depart_ModVersion` 输出 JSON。新增 `tools/gameplay/tests/test_scan_s8_saves.py` 2 条：合成 GVAS property frame 扫描（含嵌套目录/忽略非sav/拒绝 has_guid/array_index/错误 type/非 GG 文件计数/值分布）；截断与错误 type 拒绝。无 Java/资源/客户端/生产改动。
- **验证**：本机对本地 Archive root 运行 scanner 输出：`total_sav=5148`、`gg_save_d_files=2039`、`gg_save_d_with_s8=707`、`other_s8_files` 1份（`...runtime-weapon-trace-isolated-0.2.26-r2\evidence\round-2-before-correction-GG_save_D_0.sav`）、`field_counts_by_character={"AYA":708}`、`value_counts` AYA:4=696/AYA:5=6/AYA:7=5/AYA:8=1（GG-only 707 = 695/6/5/1）；无 MMJ/NUE/YUK/TEN/RES 字段、无值1、无运行重登/切换样本。Python 单测 38 tests OK（新增2），Java 437 单测 / 48 类、`All 336 required tests passed`未改；反向验证临时把读取偏移-1 → 合成扫描值变 1024/2048/1280，精确失败，恢复后38/38。
- **NOT RUN/UNVERIFIED**：① 原作真实重登后第1杀/第10杀下一杀是否多出食物；② A 武装切 B/切回 A 的继承保留；v1.0.52真实玩家存档与其他角色字段样本、真实死亡/掉落接线、食物营养/效果/物品定义/注册、独立 `S8_on`、RNG 对齐、多人/存档重启/客户端/1.0.54 均未完成；本片仅只读扫描工具与合成解析回归，不改变玩法。
- **编号说明**：D156 已占用；本条按 **D157** 落地；下一号 **D158**。

## D158 — P4 S08 六槽原型对齐原作 GG_save_D 默认值1

- **日期**：2026-12-19
- **背景**：D155/D157 原型默认六槽 cache=0；D156 夹具扫描只看到 AYA 非1值（4/5/7/8）。本片直接从原作 v1.0.52 pak 只读抽取 `G2_depart/Content/player_character_BP/00_char_bp/save/GG_save_D.uasset/.uexp`，UAssetGUI 转 JSON 后确认 `Default__GG_save_D_C` 中 `S8_kill_count_AYA/MMJ/NUE/YUK/TEN/RES` 六个 IntProperty 默认值均为 `1`；本地 ReleaseProbe 多个 `GG_save_D-readback.json` 同样为六个1。实际 `.sav` 夹具只出现被改变/序列化的 AYA 值 4/5/7/8，其它槽保持默认值；这解释了缺失槽应按原作默认1处理，而不是0。仍不宣称重登/切角色运行时行为已验证，不接生产掉落。
- **实现**：`S08FoodTalent` 新增 package-private `restored(int cache)`（拒绝负数，`cache==1` 恢复 ready=true，codec `fromSavedCache` 复用之）；`S08CharacterCounts` 增加 `DEFAULT_SAVED_COUNT=1`，构造与缺失槽默认均使用 `S08FoodTalent.restored(1)`（cache1/ready），`fromMap` 仍拒绝未知键/空值；其他规则/类/资源/客户端未改。javadoc 记录原作 pak CDO 与 ReleaseProbe readback 证据及运行未验证。
- **测试**：`S08CharacterCountsGameTest` 更新：六槽 fresh 为 cache1/ready；aya 首杀从默认1清到 cache2/未就绪不触 mmj；再7次未 arm，第9次从默认1达到阈值 arm cache1/ready，下一杀清回2；mmj 独立同流程；部分 codec（仅 `aya=4`）缺失槽回默认 cache1/ready；原观察值 4/5/7/8 从默认1经 observed-1 次击杀得到未就绪 cache 并经 codec 读回保持；未知键/槽仍拒绝；Profiles 仍单人原型。本机 **437 单测 / 48 类、`All 336 required tests passed`**；反向验证临时 `DEFAULT_SAVED_COUNT=0` → “fresh slot must use original CDO default cache1/ready for aya”精确失败（两测试失败），恢复后 336/336。
- **NOT RUN/UNVERIFIED**：#118 两项原作实际重登/切角色运行对照仍缺真实运行证据；`Profiles`/`S08FoodService` 仍单人附件未切换六槽；真实死亡/掉落接线、11食物营养/效果/物品定义/注册、独立 `S8_on`、RNG对齐、多人/存档重启/客户端/1.0.54 均未完成；本片只校正未接线六槽原型默认值，不改变玩法。
- **编号说明**：D157 已占用；本条按 **D158** 落地；下一号 **D159**。

## D159 — P4 S08 玩家附件默认状态对齐原作默认1

- **日期**：2026-12-19
- **背景**：D158 已从原作 v1.0.52 `GG_save_D` CDO 确认六个 `S8_kill_count_*` 默认值均为 1；但 `Profiles.S08_FOOD_TALENT` 注册初始器与 `s08FoodTalent(player)` 获取回退仍用 `new S08FoodTalent()`（默认 cache0/未就绪），与新证据不一致。本片把**玩家持久化附件**的默认状态对齐原作默认 1（cache1/就绪）；保留 `new S08FoodTalent()` 零态构造作为状态机/测试夹具，不修改既有 D145/D147/D149/D153 状态机测试语义；仍不接真实掉落/生产，运行重登/切角色仍 UNVERIFIED。
- **实现**：`S08FoodTalent` 增 `ORIGINAL_SAVED_DEFAULT=1` 与 `public static originalDefault()`（内部 `restored(1)`，cache1/ready）；`S08CharacterCounts.DEFAULT_SAVED_COUNT` 引用该常量。`Profiles.S08_FOOD_TALENT` `.initializer(S08FoodTalent::originalDefault)`，`Profiles.s08FoodTalent(player)` 的 `getAttachedOrCreate` 回退也改为 `S08FoodTalent::originalDefault`；`new S08FoodTalent()` 仍保持 cache0/未就绪。未改 `S08FoodService`/`S08FoodDrop`/`S08FoodDeathOrder`/`NecromorphLoot`/物品/客户端/生产掉落。
- **测试**：`S08FoodTalentGameTest` 新增 `freshPlayerAttachmentUsesOriginalDefaultOne`：不显式 set 的玩家通过 `Profiles.s08FoodTalent` 得到 cache1/ready，NBT codec 往返仍 cache1/ready；既有 D145 阈值/转移/flags/codec 测试未改。本机 **437 单测 / 48 类、`All 337 required tests passed`**；反向验证临时把 `s08FoodTalent` 回退改回 `S08FoodTalent::new` → “fresh attachment must use original GG_save_D CDO default cache1/ready”精确失败，恢复后 337/337。
- **NOT RUN/UNVERIFIED**：① 原作真实重登 cache1/武装行为与切角色继承仍缺运行样本；实际玩家存档默认/序列化时点、`Profiles`/`S08FoodService` 切六槽、真实死亡/掉落接线、11食物营养/效果/物品定义/注册、独立 `S8_on`、RNG 对齐、多人/存档重启/客户端/1.0.54 均未完成；本片仅将未接线的玩家附件默认状态对齐原作默认 1，不改变玩法。
- **编号说明**：D158 已占用；本条按 **D159** 落地；下一号 **D160**。

## D160 — P4 S08 默认1/就绪的服务后果回归与 P3 小补齐

- **日期**：2026-12-19
- **背景**：D159 把玩家持久化附件默认状态对齐原作 CDO 默认 1（cache1/就绪），但既有 `S08FoodServiceGameTest` 都先显式 `setS08FoodTalent(new S08FoodTalent())` 零态夹具，未覆盖“未显式设置 fresh 附件”经服务路径的静态后果；审核也指出 `restored` 负值分支/`ORIGINAL_SAVED_DEFAULT` 与 `READY_SENTINEL` 同值缺测试，以及默认 1 接线后果未点名。本片只补测试/javadoc，不改任何规则、资源、生产掉落或 Profiles/Service 逻辑，运行重登/切角色仍 UNVERIFIED。
- **实现/测试**：`S08FoodServiceGameTest` 新增 `freshDefaultOneAttachmentMakesFirstActiveDeathDue`：fresh mock player 未 set 附件 → cache1/ready 但 level0 `foodDropDue=false`；level3 激活 → `foodDropDue=true`；首次 `previewEnemyDeath` 返回正式 11 表候选并把 cache 清回2/未就绪；随后7次预览不掉落且 cache 3..9；第8次预览 `selected=false` 且 arm cache1/ready/due；下一次预览返回正式候选并清回2。`S08FoodTalentGameTest` fresh 方法增断言 `restored(-1)` 抛 IAE、`restored(0)` 为 cache0/未就绪零态夹具。`Profiles.S08_FOOD_TALENT` javadoc 点名默认1/ready 的静态后果并保留运行 UNVERIFIED。未改 `S08FoodService`/`S08FoodDrop`/生产掉落/物品/客户端。
- **验证**：本机 **437 单测 / 48 类、`All 338 required tests passed`**；反向验证临时把 `Profiles.s08FoodTalent` 回退改回 `S08FoodTalent::new` → `freshPlayerAttachmentUsesOriginalDefaultOne` 与 `freshDefaultOneAttachmentMakesFirstActiveDeathDue` 两条均以 “fresh attachment must use original GG_save_D CDO default cache1/ready”/“an unset fresh attachment must start at original default cache1/ready”精确失败（2 failed），恢复后 338/338。
- **NOT RUN/UNVERIFIED**：① 原作真实重登默认1/cache1 的首次击杀/第10杀下一杀食物表现；② A 武装切 B/切回 A 继承；实际存档序列化时机、`Profiles`/`S08FoodService` 切六槽、真实死亡/掉落接线、11食物营养/效果/物品定义/注册、独立 `S8_on`、RNG 对齐、多人/存档重启/客户端/1.0.54 均未完成。本片仅记录/锁定静态默认1经服务的后果，不改变玩法。
- **编号说明**：D159 已占用；本条按 **D160** 落地；下一号 **D161**。

## D161 — P4 S08 食物元数据补齐（type_text/flavour/icon 与 {X} 占位符证据）

- **日期**：2026-12-19
- **背景**：D151 的正式 `s08_food_table.json` 只保留 id/name/kind/rarity/price。原始解码 `item_tables.use` 中 11 个 S08 食物行还带有 `type_text`、`flavour`、`icon`：11 条 `type_text` 均包含字面 `{X}`（"恢复{X}点..."，原文长度86）、`flavour` 均非空、`icon` 均为负整数（668=-122，714=-210，其余唯一负值）；这些字段不解释 `{X}` 的数值/来源，也不确定营养、效果或图标映射。本片只把原始字符串/整数作为正式只读元数据留存并严格校验，不做物品定义/注册/客户端/掉落接线，`{X}` 来源、营养/效果与运行时仍 NOT RUN/UNVERIFIED。
- **实现**：`tools/gameplay/gen_s08_food_table.py` 从 `item_tables.json#use` 校验并写入每个 11 行固定的 9 字段（新增 `type_text`、`flavour`、`icon`）；拒绝缺失/空白 `type_text`、缺少 `{X}`、缺失/空白 `flavour`、非整数/bool/浮点/缺失 `icon`；`note`/docstring 明确 `{X}` 及营养/效果/映射未定。`FormalS08FoodTable.Entry` 增加 `typeText`/`flavour`/`icon`（type_text 非空且必须保留字面 `{X}`，flavour 非空，icon 为严格整数）；`parse` 读取三个新字段并沿用严格 11 行/顺序/唯一 id/价格校验；资源由生成器重新生成（`s08_food_table.json` schema 仍 1，11 行 9 字段）。未改服务/掉落/状态机/物品/客户端。
- **测试/验证**：`FormalS08FoodTableGameTest` 扩充确认 668 带 `{X}`/flavour/icon=-122、714 icon=-210、11 行均含 `{X}`/非空 flavour/负 icon，并新增拒绝类别：缺 `type_text` 字符串、空白 `type_text`、缺 `{X}` 字面、缺 `flavour`、空白 `flavour`、缺/非整数 `icon`；Python `test_s08_food_table.py` 扩充逐行对照 decoded 源 `type_text`/`flavour`/`icon`、9 字段集合、`{X}`/负 icon 断言与坏源拒绝（缺/空白 text、缺 placeholder、缺/空白 flavour、bool/float/缺 icon）。本机 **437 单测 / 48 类、`All 338 required tests passed`**、Python **38 tests OK**；反向验证临时移除 Entry 的 `{X}` 检查 → GameTest 精确失败 “malformed S08 food table must be rejected: S08 food type_text must retain the literal {X} placeholder”，恢复后通过。
- **NOT RUN/UNVERIFIED**：`{X}` 占位符数值/来源与格式化，营养/饥饿/效果，icon 映射/纹理/语言/物品定义与注册，真实死亡/掉落接线，`S8_on` 独立语义，重登/切角色运行，RNG 对齐，多人/存档重启/客户端/1.0.54。
- **编号说明**：D160 已占用；本条按 **D161** 落地；下一号 **D162**。

## D162 — P4 S08 食物生命值恢复公式只读原型（use_food_self 静态证据）

- **日期**：2026-12-19
- **背景**：D151/D161 的 `type_text` 原文字面为“消耗以恢复{X}生命值”（非饱食度），但未解释效果。本片直接解码原始 `Player_BP_Child` 资产：`use_food_self` stub（Export 713）调用 `ExecuteUbergraph_Player_BP_Child` 并传入口常量 `718758`；Ubergraph 字节码块 27019–27033 即该入口的静态实现：`Add_FloatFloat(1.0, food_Heal_skill_gain%) → + food_Heal_equipment_gain% → + bandge_Heal_EQ_suit_gain%`；`___float_Variable_108=0`、`___float_Variable_109=0.02`、`___bool_Variable_112=S3_on`、`SwitchValue` 选 0/0.02 后 `Add(0.05, 选值) → Multiply(两者) → FClamp(…,0,10000) → Multiply(HP_max, …) → reset_HP_step(amount,false,false)`，随后 `UI_menu_backpack_update_HP`、`S_68_reset_HP`、`SK_skill_003_eat_skill_CD`、`BG_play_eat_food_sound`。该静态公式只描述恢复 HP 的候选量，不代表真实 HP_max、S3_on 来源、增益变量单位、`reset_HP_step` 截断、`{X}` 文本替换或运行时效果已验证。
- **实现**：新增未接线只读 `dev.g2xmc.loot.S08FoodHeal`：常量 `BASE_FRACTION=0.05`、`S3_ON_BONUS=0.02`、`MAX_FRACTION=10000.0`；`amount(hpMax, foodHealSkillGain, foodHealEquipmentGain, bandageHealSuitGain, s3On)` 按上述顺序计算 `hpMax * clamp((1+skill+equip+suit)*(0.05+(s3On?0.02:0)),0,10000)`；输入必须有限、`hpMax>=0`（负值/non-finite 抛 IAE）。未接吃东西/物品/掉落/玩家 HP，未改服务/资源/客户端；`fabric.mod.json` 注册测试类。
- **测试/验证**：新增 `S08FoodHealGameTest`：默认 HP100→5；S3_on→7；+0.1/+0.05/+0.05 加成→12/16.8；负乘积 clamp 0；巨大加成 clamp 10000 后 HP200→2,000,000；HP_max0→0；NaN/±Infinity/负 hpMax 拒绝。本机 **437 单测 / 48 类、`All 339 required tests passed`**；反向验证临时 `BASE_FRACTION=0.04` → GameTest 精确失败 “default food heal must be HP_max * 0.05”，恢复后 339/339。
- **NOT RUN/UNVERIFIED**：真实 `HP_max` 数值与单位、`food_Heal_skill_gain%`/`food_Heal_equipment_gain%`/`bandge_Heal_EQ_suit_gain%` 的运行时取值/含义、`S3_on` 来源与真实开关语义、`reset_HP_step`/`S_68_reset_HP`/`SK_skill_003_eat_skill_CD`/UI 更新细节、`{X}` 文本替换/数值、物品定义/注册与物品消耗、真实死亡/掉落接线、独立 `S8_on`、重登/切角色运行、RNG、多人/存档重启/客户端/1.0.54。
- **编号说明**：D161 已占用；本条按 **D162** 落地；下一号 **D163**。

## D163 — P4 S08 食物恢复应用（reset_HP_step 门禁与夹取只读预览）

- **日期**：2026-12-19
- **背景**：D162 只算 `use_food_self` 的候选量；实际 `use_food_self` 随后调用 `reset_HP_step(amount,false,false)`。本片从原始 `Player_BP_Child` 解码 `reset_HP_step` stub（Export 886，入口 533120）对应 Ubergraph 块 20434–20454：`IsLocallyControlled` 为假直接返回；`down_reset_` 为 false 时要求 `!Is_down? && !Is_down/GetUp_anim && !CC_TEN_down_skill_start` 否则返回；`check_gain_` 为真用 `1+bandge_Heal_skill_gain%+bandge_Heal_equipment_gain%+bandge_Heal_EQ_suit_gain%`、为假用常量 `1.0`；随后 `Multiply_FloatFloat(HP_to_reset, 选值)`、`Add(HP_current, …)`、`FClamp(…,0,HP_max)`、`set_HP_current(…)`、`OFL_HP_check`。食物调用固定 `check_gain_=false`（不重复加成）且 `down_reset_=false`（受倒地/起身/TEN 倒地技能门禁）。真实 `HP_current` 同步、OFL、玩家状态标志与运行时仍未验证。
- **实现**：`S08FoodHeal` 增 `public record ResetResult(boolean applied, double hp)` 与 `applyFoodHeal(currentHp, hpMax, healAmount, locallyControlled, isDown, isDownGetUpAnim, tenDownSkillStart)`：校验数值有限且 `hpMax>=0`；任一 `locallyControlled=false` 或三个倒地相关 flag 为真时返回 `applied=false, hp=currentHp`（不改变）；否则返回 `applied=true, hp=clamp(currentHp+healAmount,0,hpMax)`。只读纯函数，不接吃东西/物品/玩家 HP/掉落/服务/资源/客户端；`check_gain_=true` 的绷带加成路径未纳入（食物调用固定 false）。
- **测试/验证**：`S08FoodHealGameTest` 增第2条：HP90+5→95；HP98+5→clamp100；HP2-5→clamp0；hpMax0→0；非本地受控/Is_down?/Is_down/GetUp_anim/CC_TEN_down_skill_start 分别返回 applied=false 且 HP 保持90；currentHp/hpMax/healAmount non-finite 与负 hpMax 拒绝。本机 **437 单测 / 48 类、`All 340 required tests passed`**；反向验证临时去掉 upper clamp → GameTest 精确失败 “food reset_HP_step must clamp current HP to HP_max”，恢复后 340/340。
- **NOT RUN/UNVERIFIED**：`set_HP_current` 的实际同步/网络/上限内部、`OFL_HP_check` 行为、真实本地受控与三个玩家状态源、`S_68_reset_HP`、`SK_skill_003_eat_skill_CD` 及吃东西动画/冷却/物品消耗、真实 `HP_current`/`HP_max` 取值、`{X}` 替换、物品定义/注册、真实吃食物运行、死亡/掉落接线、`S8_on`、重登/切角色、RNG、多人/存档重启/客户端/1.0.54。
- **编号说明**：D162 已占用；本条按 **D163** 落地；下一号 **D164**。

## D164 — P4 S08 食物 `{X}` 占位符 UI 百分比替换只读预览

- **日期**：2026-12-19
- **背景**：D161 保留字面 `{X}`、D162 给出食物恢复比例公式。本片从原 pak 解码 `G2_depart/Content/TD_Dynamic_Crosshair/UI_main_button/UI_item_mouse_widget/UI_item_hovered`（Export 13 `update_block_4`）及枚举定义 `item_type_0_main_Enum`/`item_type_2_Use_Enum`：枚举资产明示 `main NewEnumerator1 -> 1`、`use NewEnumerator3 -> 1`；原始 `table_use_info` 的 11 个 S08 食物行全部为 `main NewEnumerator1`、`use NewEnumerator3`、`misc NewEnumerator0`。`update_block_4` 把 `item_text_cache` 以字面 `{X}` 拆分：对 `item_class_main` 字节 1 进入 `Switch(item_class_use)`，字节 0/1 走带百分号分支（字节2用原 text）。该分支计算食物比例：`(0.05 + (S3_on ? 0.02 : 0)) × (1 + food_Heal_skill_gain% + food_Heal_equipment_gain% + bandge_Heal_EQ_suit_gain%)`（与 D162 一致），`×100` 后 `Round` 取整转字符串，拼回 `Split_LeftS + 数字 + "%" + Split_RightS` 并 `SetTextPropertyByName(buff_effect_text, …)`。因此 S08 食物 `{X}` 的静态显示值是四舍五入后的整数百分比 + `%`。其他分支（如 use 字节0/2、main字节2等）、真实控件渲染与运行时值仍未验证。
- **实现**：`S08FoodHeal` 增 `displayPercent(foodHealSkillGain, foodHealEquipmentGain, bandageHealSuitGain, s3On)`（调用 D162 `amount(1.0,…)` 后 `Math.round(fraction * 100)` 取整）与 `formatTypeText(typeText, …)`（校验非空且含字面 `{X}`，仅替换首个 `{X}` 为 `百分比%`）。只读预览，不接控件/物品/吃食物/掉落/服务/资源/客户端；更新 `tools/gameplay/gen_s08_food_table.py` note/docstring 与正式 `s08_food_table.json` note（保留 raw 字面 `{X}` 原字段，不改变数据行）及 `FormalS08FoodTable` javadoc，记录 `{X}` 显示来源。`S08FoodHealGameTest` 增第3条：默认 5%、S3_on 7%、加成 6%/8%、5.05→5、5.95→6；样例与正式表 668 文本替换；空白/缺 `{X}` 拒绝。
- **测试/验证**：本机 Python **38 tests OK**（生成器重生成资源与提交一致）；**437 单测 / 48 类、`All 341 required tests passed`**；反向验证临时把 `Round` 改为 `Math.floor` → GameTest 精确失败 “5.95 must round to 6”，恢复后 341/341。
- **NOT RUN/UNVERIFIED**：UI 实际渲染/字体/本地化/布局与 `{X}` 多占位符行为、`S3_on`/`S26_on` 来源与运行时取值、三个增益变量真实值/单位、其他 `item_class_main/use/misc` 展示分支、`Round` 恰好 .5 的运行时边界、icon 映射/纹理/语言、物品定义/注册/消耗、真实吃食物与恢复、死亡/掉落接线、`S8_on`、重登/切角色运行、RNG、多人/存档重启/客户端/1.0.54。
- **编号说明**：D163 已占用；本条按 **D164** 落地；下一号 **D165**。

## D165 — P4 S08 食物 UI 百分比无 FClamp 保真修正

- **日期**：2026-12-19
- **背景**：D164 审核 P3 指出 `displayPercent` 通过 D162 `amount(1.0,…)` 继承了 `[0,10000]` FClamp 和 `hpMax>=0` 形式，而原 `UI_item_hovered.update_block_4` 百分比分支（`0.05+(S3_on?0.02:0)` × 食物加成 ×100 → Round）没有 FClamp。对普通正值无差异，但负加成/极大加成会产生不同结果。本片只修正只读预览与测试，不改变原证据或任何玩法/控件/物品/资源/客户端。
- **实现**：`S08FoodHeal` 抽出私有 `rawFraction(skill,equip,suit,s3On) = (1+skill+equip+suit) * (0.05+(s3On?0.02:0))`；`amount` 仍 `clamp(rawFraction, 0, 10000) * hpMax`；`displayPercent` 直接 `Math.round(rawFraction * 100)`，仅保留 finite 输入校验，不再继承 `amount()` 的夹取；`formatTypeText` 复用 `displayPercent` 不变；javadoc 记录无 FClamp 证据。
- **测试/验证**：`S08FoodHealGameTest` 第3条增断言：`displayPercent(-2,0,0,false) == -5`（无下夹取）；`displayPercent(2_000_000,0,0,false) == 10_000_005`（无上夹取）；同时 `amount(100,-2,…)=0`、`amount(100,2_000_000,…)=1,000,000`（HP 恢复仍保留 FClamp）；原有 5/7/6/8/5.05/5.95 与文本替换断言保持。本机 **437 单测 / 48 类、`All 341 required tests passed`**、Python **38 tests OK**；反向验证临时在 `displayPercent` 恢复 clamp → GameTest 精确失败 “UI percent branch has no FClamp; negative bonus must stay -5”，恢复后 341/341。
- **NOT RUN/UNVERIFIED**：真实 UI 渲染/字体/本地化/多占位符、`S3_on`/`S26_on` 来源值、增益变量运行时值/单位、其他 main/use/misc 分支、Round 恰好 .5 边界、icon/纹理/语言、物品定义/注册/消耗、真实吃食物/HP 恢复、死亡/掉落接线、`S8_on`、重登/切角色、RNG、多人/存档重启/客户端/1.0.54。
- **编号说明**：D164 已占用；本条按 **D165** 落地；下一号 **D166**。

## D166 — P4 S08 食物 UI 百分比 finite 与 null 测试硬化

- **日期**：2026-12-19
- **背景**：D164/D165 审核 P3 指出 `displayPercent` 的 finite 输入拒绝与 `formatTypeText` 的 null 输入未覆盖（仅测了空白字符串/缺占位符）。本片只补测试断言，不改生产实现、资源、控件、物品、掉落或客户端；`{X}` 多占位符、Round .5 边界等仍保持 NOT RUN。
- **实现/测试**：`S08FoodHealGameTest` 第3条新增：`formatTypeText(null, …)` 以 “S08 food type_text must not be blank” 拒绝；`displayPercent` 的 `food_Heal_skill_gain%=NaN`、`food_Heal_equipment_gain%=+Infinity`、`bandge_Heal_EQ_suit_gain%=-Infinity` 分别以对应 “must be finite” 消息拒绝。未改 `S08FoodHeal` 代码。
- **验证**：本机 **437 单测 / 48 类、`All 341 required tests passed`**（无新增条数）；反向验证临时移除 `displayPercent` 三个 finite 检查 → GameTest 精确失败 “invalid S08 food heal input must be rejected: food_Heal_skill_gain% must be finite”，恢复后 341/341。
- **NOT RUN/UNVERIFIED**：真实 UI 渲染/字体/本地化/多占位符、`S3_on`/`S26_on` 来源值、增益变量运行时值/单位、其他 main/use/misc 展示分支、Round 恰好 .5 边界、icon/纹理/语言、物品定义/注册/消耗、真实吃食物/HP 恢复、死亡/掉落接线、`S8_on`、重登/切角色、RNG、多人/存档重启/客户端/1.0.54。
- **编号说明**：D165 已占用；本条按 **D166** 落地；下一号 **D167**。

## D167 — P4 食物背包候选选择（item_use_and_destroy_food 静态原型）

- **日期**：2026-12-19
- **背景**：D162–D164 给出食物使用/显示公式，但未描述从背包取出哪份食物。本片解码原始 `Player_BP_Child` Export 2714 `item_use_and_destroy_food`：`SetArray EQ_specal_item_state_index_cache = [40,168,197,216,225,256,266,625]`；`get? = false`；要求 `IsLocallyControlled`；`item_load_backpack(false)`；遍历 `EQ_backpack_array`；仅当 `item_class_self_USE_129_... == 1 && item_class_main_5_... == 1` 且 `EQ_specal_item_state_index_cache` 不包含 `item_index_state_144_...` 时，置 `get?=true`、`LOCO_remove_EQ_from_backpack(item)`、break；若 `main_menu` 有效且能转成 `UI_Layer_1_Backpack` 则 `update_all_slot(false)`；返回 `get_food?=get?`。因此食物使用选择的背包顺序是“首个主类1/使用类1且不在8项特殊排除表内的条目”；11个S08食物 id 均不在该排除表。背包移除、UI 更新与函数返回值在实际运行中的状态未接/未验证。
- **实现**：新增未接线只读 `dev.g2xmc.loot.FoodBackpackSelection`：常量 `FOOD_MAIN_CLASS_ORDINAL=1`、`FOOD_USE_CLASS_ORDINAL=1`、`EXCLUDED_SPECIAL_INDEX_STATES=[40,168,197,216,225,256,266,625]`；record `Candidate(itemIndexState, mainClassOrdinal, useClassOrdinal)`；`isConsumableFood(Candidate)` 校验 main/use 且不在排除表；`firstConsumableFoodIndex(List<Candidate>)` 返回首个位置或 -1（空/无匹配）。未改背包、物品、UI、服务、资源、客户端；`fabric.mod.json` 注册测试类。
- **测试/验证**：新增 `FoodBackpackSelectionGameTest`：排除表精确顺序；main0/use1、main1/use0、8个排除 id 均不可用；11个 S08 id 均不在排除表且单独选中 index0；混合背包 [main0/use1, main1/use0, 40, 668, 672] 选出 index3；[625,668,672] 跳过625选 index1；空/只含排除项返回 -1。本机 **437 单测 / 48 类、`All 342 required tests passed`**；反向验证临时移除排除表检查 → GameTest 精确失败 “special excluded index 40 must not be consumable as food”，恢复后 342/342。
- **NOT RUN/UNVERIFIED**：实际背包顺序/容器型背包/多堆叠处理、`IsLocallyControlled`/`item_load_backpack`/`LOCO_remove_EQ_from_backpack`/`update_all_slot` 运行时行为、数量扣减、食物消耗后 UI 刷新、11 食物物品定义/注册、真实吃食物/HP 恢复、掉落/死亡接线、`S8_on`、重登/切角色、RNG、多人/存档重启/客户端/1.0.54。
- **编号说明**：D166 已占用；本条按 **D167** 落地；下一号 **D168**。

## D168 — P4 食物使用静态顺序组合预览（FoodUsePreview）

- **日期**：2026-12-19
- **背景**：D162–D167 分别证明恢复量、`reset_HP_step` 门禁/夹取、UI 百分比、背包选择。本片不引入新原作数值或规则，只按原始调用顺序组合现有只读预览：`item_use_and_destroy_food` 先选/移背包食物（D167）→若找到则 `use_food_self`（D162）算量并调 `reset_HP_step(amount,false,false)`（D163）→物品提示 UI 百分比（D164）。真实游戏里 `use_food_self`/背包移除/UI 刷新/网络/HP 或调用顺序仍为 NOT RUN；本片无生产接线。
- **实现**：新增 `dev.g2xmc.loot.FoodUsePreview`：record `Preview(boolean consumed, int backpackIndex, double healAmount, S08FoodHeal.ResetResult application, int displayedPercent)`（`consumed` 必须与 `backpackIndex>=0` 一致，否则 IAE）；`previewUse(backpack, currentHp, hpMax, skill, equip, suit, s3On, locallyControlled, isDown, isDownGetUpAnim, tenDownSkillStart)`：先 `firstConsumableFoodIndex`，无候选返回 consumed=false/index=-1/heal=0/applied=false/percent=0；有候选则调 D162 `amount`、D163 `applyFoodHeal`、D164 `displayPercent`。只读纯函数，不改背包/物品/UI/HP/资源/客户端；`fabric.mod.json` 注册测试类。
- **测试/验证**：新增 `FoodUsePreviewGameTest`：混合背包先跳过 main0/use1 与排除40，选中668 index2；默认 HP90/100→heal5→95、显示5%；空背包或仅排除项→consumed=false/heal0/percent0；倒地时仍选中668/预览heal5/percent5但 applied=false HP保持90；非本地受控同样选中但阻止应用；起身动画/TEN倒地技能各阻止应用；S3_on→heal7→97/7%；加成0.1/0.05/0.05→heal6→96/6%；加成+S3_on→heal8.4→98.4/显示8%；当前98+5 clamp到100。本机 **437 单测 / 48 类、`All 343 required tests passed`**；反向验证临时忽略 `isDown` 门禁 → GameTest 精确失败 “food selection happens before reset_HP_step; down gate blocks HP application only”，恢复后 343/343。
- **NOT RUN/UNVERIFIED**：真实调用/时序（消耗物品后倒地/本地受控变化、`get_food?` 使用方、`LOCO_remove_EQ_from_backpack`、`update_all_slot`、UI 刷新）、真实背包顺序/堆叠/数量扣减、`HP_current`/`HP_max` 运行值、`S3_on`/`S26_on` 与三增益变量真实值/单位、真实物品定义/注册/消耗、真实吃食物与 HP 恢复、UI 文本渲染、死亡/掉落接线、`S8_on`、重登/切角色、RNG、多人/存档重启/客户端/1.0.54。
- **编号说明**：D167 已占用；本条按 **D168** 落地；下一号 **D169**。
- **D169 更正（superseded 部分）**：本片当时将“非本地受控”描述为仍选中/预览但阻止 HP 应用，与 Export 2714 语句 4–5 先校验 `IsLocallyControlled` 不符；D169 已改为非本地直接不选择/不消费/不预览，详见 D169。

## D169 — P4 食物使用预览非本地受控门禁提前（P3 修正）

- **日期**：2026-12-19
- **背景**：D168 审核 P3 指出 `item_use_and_destroy_food`（Export 2714）语句 4–5 在进入背包扫描前先检查 `IsLocallyControlled`；非本地受控时跳过扫描/移除路径，`get_food?` 保持 false，后续 `use_food_self` 调用也不会发生。D168 `FoodUsePreview` 原先仍先选背包并返回 consumed=true，与证据不符；同时无候选 early return 绕过输入 finite/`hpMax>=0` 校验、`Preview` 构造允许 `consumed=false` 配任意负索引或 null application。本片只修正只读预览与测试，不接背包/物品/UI/玩家 HP/资源/客户端。
- **实现**：`FoodUsePreview.previewUse` 在任何早返回前校验 `currentHp`/`hpMax`/三个增益 finite 与 `hpMax>=0`；`locallyControlled=false` 时在调用 `firstConsumableFoodIndex` 之前直接返回 `Preview(false,-1,0,ResetResult(false,currentHp),0)`；`Preview` 构造拒绝 null application、`consumed=true` 且 index<0、`consumed=false` 且 index!=-1，消息明确。javadoc 记录 D169 门禁证据；其他 D162–D167 规则/服务/资源/控件未改。
- **测试/验证**：`FoodUsePreviewGameTest` 更新非本地断言为 consumed=false/index=-1/heal0/applied=false/HP90/percent0；并新增断言：`Preview(false,-2,...)`、`Preview(true,-1,...)`、`Preview(...,null,...)` 拒绝；空背包下 `currentHp=NaN`、`hpMax=-1`、`skill=NaN` 仍以对应消息拒绝。既有选择/门禁/数值/夹取断言保持。本机 **437 单测 / 48 类、`All 343 required tests passed`**；反向验证临时移除本地受控早退 → GameTest 精确失败 “not locally controlled must not select/consume/heal (original gate inside item_use_and_destroy_food)”，恢复后 343/343。
- **NOT RUN/UNVERIFIED**：真实 `IsLocallyControlled`/调用时序/状态变化、`get_food?` 使用方、背包移除/UI 刷新、真实背包顺序/堆叠/数量、`HP_current`/`HP_max`、`S3_on`/`S26_on` 与增益变量值/单位、真实物品定义/注册/消耗、真实吃食物/HP 恢复、UI 渲染、死亡/掉落接线、`S8_on`、重登/切角色、RNG、多人/存档重启/客户端/1.0.54。
- **编号说明**：D168 已占用；本条按 **D169** 落地；下一号 **D170**。

## D170 — P4 食物背包移除（LOCO_remove_EQ_from_backpack 静态原型）

- **日期**：2026-12-19
- **背景**：D167/D168 只做选择与只读组合，未描述移除细节。本片解码原始 `Player_BP_Child` Export 2535 `LOCO_remove_EQ_from_backpack`：`drop_EQ = InputPin`；要求 `IsLocallyControlled`（否则 Pop 返回）；`item_index_cache=0`；`item_load_backpack(false)`；顺序扫描 `EQ_backpack_array`，比较 `CallFunc_Array_Get_Item.item_index_2_... == InputPin.item_index_2_...`；匹配时设 `item_index_cache=InputPin.item_index_2`、`Array_Remove(EQ_backpack_array, loop_index)`、break；循环后调用 `item_save_backpack(false)`、`item_bag_array_index_change_single(item_index_cache, -1)`、`EQ_clear_and_fit_bag_array()`、`item_update_bandage_count()`、`UI_update_bandage_count(bandage_count)`。移除是删除该条目整行（无数量递减字段），重复同 index 时删除首个。真实 `Array_Remove`/保存/索引重映射/绷带计数/UI/多堆叠仍 NOT RUN。
- **实现**：`FoodBackpackSelection` 增 `RemovalResult(boolean removed, int removedBackpackIndex, List<Candidate> remaining)`（构造拒绝移除标记与索引不一致：`removed=true` 需 index>=0，`removed=false` 需 index==-1，remaining 非空）与 `removeFirstByItemIndex(List<Candidate>, int itemIndexState)`：在输入副本上顺序匹配首个 itemIndexState 并删除该位置返回 remaining；未匹配返回 removed=false/-1/原内容；输入原列表不变。未改背包/存档/索引/UI/服务/资源/客户端、未接玩法。
- **测试/验证**：`FoodBackpackSelectionGameTest` 新增第2条：混合背包 [998,668,672,668] 移除668返回 removed=true/index1/remaining[998,672,668]，原输入仍4项且索引1为668；缺失714返回 removed=false/-1/同内容；空背包返回无移除；`RemovalResult(false,-2,[])` 被拒绝。本机 **437 单测 / 48 类、`All 344 required tests passed`**；反向验证临时跳过 `remaining.remove(index)` → GameTest 精确失败 “removal must delete the first matching item_index row and keep the duplicate”，恢复后 344/344。
- **NOT RUN/UNVERIFIED**：真实 `EQ_backpack_array`/堆叠数量、`item_load_backpack`/`item_save_backpack`/`item_bag_array_index_change_single`/`EQ_clear_and_fit_bag_array`/`item_update_bandage_count`/`UI_update_bandage_count` 运行时、无匹配路径的 item_index_cache=0 后续行为、真实背包/UI 刷新、物品定义/注册/消耗、真实吃食物/HP 恢复、死亡/掉落接线、`S8_on`、重登/切角色、RNG、多人/存档重启/客户端/1.0.54。
- **编号说明**：D169 已占用；本条按 **D170** 落地；下一号 **D171**。

## D171 — P4 排除特殊 item_index 与原装备目录证据关联回归

- **日期**：2026-12-19
- **背景**：D167 特殊排除表 `[40,168,197,216,225,256,266,625]` 来自 Export 2714，但此前只记录为整数；本片核对原 decoded `item_tables.equipment` 与正式 `catalogue.json`：这 8 个 id 都不是 use/misc/upgrade 行，全部在 equipment 表中为 `rarity_enum = NewEnumerator7`，且在 `catalogue.json` 中分别对应 `eq_0040/0168/0197/0216/0225/0256/0266/0625`（`source_row` 对齐、`quality=6`、slot 混合 glove/weapon/jacket/mage）；11 个 S08 food id（668/672/674/675/676/680/681/682/691/692/714）均大于装备目录最大 source_row 666 且无 `eq_XXXX` 碰撞。说明该特殊排除表针对原特殊装备 id，而不是 S08 食物；仅作证据回归，不改代码常量、背包、物品、UI、掉落或玩法。
- **实现/测试**：`FoodBackpackSelectionGameTest` 新增第3条 `excludedSpecialStatesAreQualitySixEquipmentInFormalCatalogue`：对固定 8 个 id 断言仍存在于 `EXCLUDED_SPECIAL_INDEX_STATES`，并在 `GameplayData.catalogue().item("eq_%04d")` 存在且 `sourceRow==id`、`quality==6`；对 11 个 S08 id 断言 catalogue 无对应装备碰撞。无生产实现改动，`fabric.mod.json` 未变。
- **验证**：本机 **437 单测 / 48 类、`All 345 required tests passed`**；反向验证临时从 `EXCLUDED_SPECIAL_INDEX_STATES` 移除 625 → 新 GameTest 精确失败 “excluded special id 625 must remain in the original exclusion list”（共3条失败，含既有常量/过滤断言），恢复后 345/345。
- **NOT RUN/UNVERIFIED**：排除表在真实背包/物品使用/UI 中的运行时作用、实际存档内这些特殊装备行的 main/use 类值、真实背包顺序/堆叠/移除/保存/UI、物品定义/注册/消耗、真实吃食物/HP 恢复、掉落/死亡接线、`S8_on`、重登/切角色、RNG、多人/存档重启/客户端/1.0.54。
- **编号说明**：D170 已占用；本条按 **D171** 落地；下一号 **D172**。

## D172 — P4 食物背包状态字段与移除键分离（按 Owner 要求补区分用例）

- **日期**：2026-12-19
- **背景**：Owner 在 #118 评论 `7882685271` 要求：D170/D171 接线前补区分用例——原作候选判断读 `item_index_state`，移除却比对 `item_index_2`；当前 Java 两处都用 `itemIndexState`，两行均668夹具不能证明等价。先追 `item_index_2` 写入方，再测两行 catalogue state 都668、移除键分别101/202（合成夹具），请求移除第二行验证第一行仍在；MC 接线以服务端实际槽位/堆栈为准，不从原作数组删整行直接推扣除数量。并指出 D171 排除证据是显式八项而非品质规则：装备15为同 NewEnumerator7/quality6 但不在排除表的负对照。
- **证据（写入方）**：原 `Player_BP_Child` `LOCO_item_buy_EQ_to_backpack`（Export2859）、`_custom_index`（2860）、`LOCO_item_loot_EQ_to_backpack`（2525）等构造背包行时：`item_index_2 = InstanceVariable(EQ_index)`，`item_index_state_144 = STR_EQ.item_index_state_144`；`EQ_fix_item_STR`（3102）循环比 `item_index_2 == EQ_item_index_cache`，并以 `item_index_state_144` 调 `EQ_build_equip`/`EQ_build_use_item`/`EQ_build_Misc_*`。解码 equipment 中 `NewEnumerator7` 共150行（catalogue quality6为149，缺395，见既有记录）；`eq_0015` 为 quality6、sourceRow15 且不在显式排除表。因此两字段语义不同，`item_index_2` 绑定 `EQ_index` 槽/索引而 `item_index_state_144` 是目录/使用行状态 id。实际运行时 `EQ_index` 槽位与堆栈仍 UNVERIFIED。
- **实现**：`FoodBackpackSelection.Candidate` 改为 `(itemIndexState, itemIndex, mainClassOrdinal, useClassOrdinal)`；`isConsumableFood` 仍用 `itemIndexState`（含显式排除表判断）；`removeFirstByItemIndex(backpack, itemIndex)` 改为比较 `candidate.itemIndex()`；`Candidate` 四周所有测试夹具显式提供两字段（不再用同一值隐式代替）。`FoodUsePreview`/选择逻辑不变。javadoc 记录 D172 写入方证据和字段区别；未改背包/存档/UI/物品/服务/资源/客户端/传输。
- **测试/验证**：新增 `removalUsesStoredItemIndexNotCatalogueState`：两行 state 均668、keys 101/202，候选选择 index0；请求移除 key202 删除第二行并保留第一行 state668；用 state668 作为 key 查找不删除任何行；请求 key101 删除第一行保留第二行。`excludedSpecialStatesAreQualitySixEquipmentInFormalCatalogue` 增 `eq_0015`（sourceRow15、quality6、不在排除表）负对照，并断言同品质但未列入排除表的 Candidate(15,15,1,1) 仍合格。既有 D167/D170/D171 断言显式更新到四字段并保留。本机 **437 单测 / 48 类、`All 346 required tests passed`**；反向验证临时把移除比较退回 `candidate.itemIndexState() == itemIndex` → 新 GameTest 精确失败 “requesting stored removal key 202 must remove second row and keep first 668-state row”，恢复后 346/346。
- **NOT RUN/UNVERIFIED**：真实 `EQ_index` 槽位/堆栈与 `item_index_2` 运行时值、实际存档特殊装备行 main/use 值、真实背包顺序/多堆叠/扣除数量/保存/索引重映射/UI刷新、物品定义/注册/消耗、真实吃食物/HP恢复、死亡/掉落接线、`S8_on`、重登/切角色、RNG、多人/存档重启/客户端/1.0.54；Owner 指出两处只影响接线前验收，仍无实机消费/玩家丢物证据。
- **编号说明**：D171 已占用；本条按 **D172** 落地；下一号 **D173**。

## D173 — 原作证据与可配置适配规则

- **日期**：2026-12-20
- **依据**：Owner 在全仓接手时授权，优先查原始数据，缺少证据的规则可由实施组设计成可配置的 Minecraft 适配，并标明差异。
- **理由**：工作簿显示品质、蓝图枚举和运行时行为可能不同。例如 D150 的候选中点无法证明整数结算规则。保留源字段才能在新证据出现时重算。
- **实施**：每条适配写明作用域、单位、默认值、有效范围和无效配置的处理，服务端负责判定。原始字段缺证据仍记 UNKNOWN。可配置默认值只代表本模组，后续证据替代适配时另记决策并检查存档兼容。
- **范围**：仅适用于已有里程碑。D87 的验收边界、D134 的保底裁决、#119 的弹药台比例及 #120 的 HURT 关闭状态继续有效。

## D174 — 手册快捷键与交互边界

- **日期**：2026-12-20
- J 已分配给配件，手册改用 U。按当前字体宽度分页，目录用实际页码跳转。不引入手册依赖。
- 噪音保留服务端快照与顺序，只在渲染前按维度过滤。HURT 仍关闭。拆解最小可用区域为 220×176，鼠标与两种 Enter 共用发送门禁。
- 转化测试按唯一名字等待并检查实体类型。引信测试直接检查缓存目标的 SwellGoal，避免下一次原版 AI tick 掩盖回归。主动点火的爆炸路径独立覆盖。

## D175 — 物品注册与回收整数适配

- **日期**：2026-12-20
- 物品注册号由原作全局号和所属表决定，保留独立的展示目录。装备限堆 1，其余 64。使用现有模型作占位，每件提供同名定义和继承模型。中文取解码名称，英文缺翻译时显示类别和编号。未解码的食物营养、附加效果和图标保持未知。
- D150 的候选值没有证明原作的取整方式。按 D173 在 classpath 的 recycle_pricing.json 区分公式证据与 MC 适配。装备取原始品质枚举对应的弹药基数 × 原始倍率 × 1.05，其余取原始数值。注册采用确定值，正数四舍五入且至少 1。可配置系数与下限，随机区间仅供报价函数使用。修改后须重建并重启。
- 144 默认 340，2 默认 38，771 默认 450，395 无组件。机器继续只取首个可回收槽位，测试夹具 5 和弹药机 3 换 6 均保持。漏斗只进不出，普通玩家门禁保持。

## D176 — 食物结算与六角色存档

- **日期**：2026-12-20
- 复核原作 v1.0.52 的 Player_BP_Child（Export 3112）。布娃娃锁输入、死亡、倒地或起身、抵抗动画、正在使用五项任一为真即拒绝。只读逻辑覆盖 32 种输入。MC 运行时使用存活、旁观、倒地和手持或背包占用状态，未映射的独立动画保持未知。
- 击杀归属取服务端 getKillCredit，所有尸变体身体类型先按旧状态判定、再计杀。每角色默认 1 且 ready，阈值 30/20/10。兼容旧单值，首次读取迁到当前角色。新槽分别保存 cache 和 ready，避免把第一次计数 1 误认成必出。未证原作重登、独立 S8_on 和友方 AI 细节，沿用 D149 的天赋等级代理。MC 用实体随机种子均匀抽 11 项，未对齐原引擎随机流。D134 继续有效。
- 恢复和提示走各自的 D162–D166 公式，已有 special_003 激活时 7%，否则 5%，无证据的独立增益不虚构。使用服务端实际槽位、堆栈身份、内容副本和写入版本，进食成功走原版消耗一件及创造豁免。MC 的饥饿和饱和度默认均不增加，允许满饥饿进食。天赋按当前角色技能基础冷却的 1% 就近取整到 tick，至少 1 且不超过剩余时间。参数见 s08_adaptation.json，未还原额外状态、必杀、独立动画或原图。
- 后续范围按 2026-12-20 Owner 追加授权。WP4 建立无 Boss 竞技场。WP5 接入 M2 可恢复结算和存档，付费界面仅管理员测试。WP6 取代 D36 暂缓项，按原作 Aya 3、MMJ 2 调整技能布局，保留既有存档 ID。以上三项在各自工作包验证。

## D177 — 十二格装备与野外结构

- **日期**：2026-12-20
- 2026-12-20 Owner 选择严格 12 格。原作 UI_child_L1_layer_char_slot 的 Export 13 get_all_char_slot 和 Export 12 get_char_slot_array 各次 SetArray 顺序一致。参见《内容清单》第 5 节，取代原版副手优先、6 个自建槽和涂装写武器的旧方案。头盔、兜帽和所有外套共用第 5 格，胸甲和鞘翅共用第 8 格。四格直接引用玩家原版穿戴数据，保留附魔、飞行及已有存档。八格由服务端玩家附件保存，沿用现有绑定玩家规则，死亡保留。角色切换不复制装备。刀和护盾各有专用格。手持不计入正式装备。
- 原版装备入口的禁用和专用菜单一起接线，避免锁住现有物品。该批交付槽位、注册、存档和判定。实际穿戴效果、强化、重铸、修理、品质掉落、菜单和旧入口处理仍由 WP4 后续接线。
- 从原作 table_equipment_info 和英文 L10N 提取 1516 个物品英文短名及 666 份装备池。必选候选 1566 项，正向 7593 项中随机 7301、小 167、大 125，反向 5716 项。State_must_gain 为空，State_must_type 仍有 6 个护盾和 52 个护甲固定值。46 件背包另取 bag_gain_necessarily 映射通道 49。未打包原表资产或原图。
- 从解码表重建 75 套、230 件，2/3/4 件档分别覆盖 75/50/30 套，只取实际解锁的最高累计档。逐件比对 ID、装备类、物理槽和套装归属。单 VIT 和原型套装不作为正式数值证据。
- 掉落表保留解码器基于数量和概率推断的分组，不能把它当成原作逐行标签。104 行对照分组统计，使用同一行的概率和数量区间。箱子概率和等级门槛明确标作 MC 适配，遵守 D134。三类新结构用原版拼接池与独立宝箱表。竞技场不注册 Boss。

## D178 — 专用装备菜单与正式品质掉落

- **日期**：2026-12-21
- D177 的第 5 格由头盔、兜帽、外套互斥共用。第 6、8、11 格复用玩家原有脚、胸、腿数据。其余 8 格保存在玩家附件里，物品栈整体复制并持久化。刀和发生器只在各自专用槽贡献装备属性。管理员的旧入口禁用，普通玩家仍能使用原版护甲栏，避免试验期间锁住装备。权限由服务端复核，旧栏点击、创造模式直接写槽和右键穿戴缺少对应的 Fabric 拦截事件，使用已核对 26.2 描述符的 common Mixin。
- 从 666 个装备池、55 × 4 个区间和 76 件改造件生成 gear_rules.json。固定值为 6 个发生器的通道 15、52 件护甲的通道 19 和 46 件背包的通道 49。池选择器 0 允许随机档，1–3 指定档。原始表缺少概率和成长依据时按 gear_adaptation.json 中的职业分类、主副属性点、抽档权重、负面概率和重铸成长配置。未生成词条的目录样品仍有固定基础值，非法词条拒绝编辑和加成。
- 只从 12 个物理槽读取装备。每位玩家各自缓存不可变数值，槽位写入或原版穿戴位上的物品组件变化即重新计算。正式套装和旧 field 样品分开计数，所有属性先合计再限幅。已接入可映射的属性通道，护盾、单件甲和其余专用通道继续在后续批次接线。
- 按同一解码行抽取怪物掉落概率与数量，限有玩家归属的侵染怪。野外箱仅向 field_site 追加物品，保留原箱奖励。按等级解锁后重新归一化六档权重，不设置额外保底。D144 的 144、395 在展示表同为第 4 档，实物分别为第 5、6 档。保留原表计数，按注册实物的 186/64/67/105/94/150 分档限制掉落。等级和箱子规则见 loot_policy.json，均标为 MC 适配。
- 通过 522 项单测（60 类）、413 项 GameTest 和 82 项 Python 回归。反向验证同时破坏数值符号、等级门槛、加成叠加、槽位组件与创造写入拦截，5 项单测和 13 项 GameTest 失败。逐文件恢复后全量复跑通过。

## D179 — 营地设施结算与存档恢复

- **日期**：2026-12-21
- 按项目负责人确认接入 M2 结算、存档和管理员测试界面。移植旧草稿 #34 的可用部分，沿用其信用点口径和试验标准价 40。此价用于兼容旧回执，不能据此认定原作定价。此前 D74 为该草稿的预留编号，现行结论以 D179 为准。
- 每类设施在一个世界内只有一次免费资格，授权归营地。只有免费首购可发赠品。交易前复查管理员、营地、维度、位置、距离、会话、请求序号和报价，过期免费报价不会直接扣钱。普通玩家不能打开付费界面。
- 世界 SavedData 保存营地、授权、免费资格、回执和进行中的交易，玩家档保存扣费记录、待恢复项和赠品标记。按世界与结算 ID 核对双方，登录时补齐已落盘的一侧缺失的效果。跨世界不重放。赠品通过固定实体 ID、玩家档和世界回执防止重复发放。
- 已验证正常保存退出、模拟缺失回执和登录重放。独立回滚玩家档与世界档可能丢失赠品或免费资格。未验证断电、强杀、磁盘故障或真实多人并发。退款和易主策略不在本次管理员试验内。

## D180 — 营地标准价按世界保存

- **日期**：2026-12-21
- 原作资料只确认币种。40 为 #34 试验值，按负责人授权作为可配置的 MC 适配。服务端 config/g2xmc-server.json 中 camp.standardFee 为正整数，范围 1 至 2147483647。首次建立世界账本时锁定，旧账本缺 standard_fee 按 40 读取。每类设施每世界一次首免和管理员门不变。
- 标准交易、重放、回执校验、菜单报价都读取同一账本。26.2 的 ClientboundContainerSetDataPacket 写有符号短整数，菜单用两个 DataSlot 传价，低位还原时保留全部 16 位。请求不含客户端定价。
- 非默认价 98305 的自动化测试在隔离 GameTest 服务器同步切换测试账本并在 finally 还原。已覆盖终端购买、只扣一次、回执重载和授权。D179 的六次独立重启使用默认价，未用非默认价重跑六次。

## D181 — 发生器与单件护甲结算

- **日期**：2026-12-21
- 按原作设备分类读取 6 件发生器和 52 件护甲。没有发生器时不启用装备护盾。胸甲真实物品栈携带损耗，换装、进出战斗和增减容量加成均不免费修复。提示显示单件容量和损耗率，服务端结算用穿戴总值。保留旧式原版护甲处理。
- 接入护盾、体力、痛感、环境和背刺伤害以及各伤害层与类别效率。42 表示间隔，负值使消痛加快。快速近战读取已经结算的原版属性，避免重复叠加力量和敏捷。原作没有给出可直接照搬的 MC 单位换算，单甲按 0.1 换算。修甲试验默认 10 信用点，启动参数 -Dg2xmc.plateRepair.credits 可覆盖，工作台入口另批接入。
- Fabric 的 ALLOW_DAMAGE 无法改写伤害量。核对 26.2 源码后在两种服务端的 ServerPlayer.hurtServer 入口改写环境伤害，限战斗态，排除带来源实体、穿透无敌和本模组回写伤害。保留原伤害源和原版处理。
- 实测溺水、绕过无敌和实体攻击的最终血量。模拟连接按正常协议发送加载完成包。反向探针破坏效率符号、环境减伤、修理费用、痛感容量和损耗比例，5 项单测和 5 项 GameTest 报错，逐文件恢复后复跑。

## D182 — 多弹种与八槽武器配件

- **日期**：2026-12-21
- 原始换算率和兼容矩阵见 ammo_conversion.json 和 attachment_rules.json。零相容项不开放。铸造升级写入玩家 press_level，旧档按 0 级。每级 3500 科研点、转化率每级加 5%，最高 4 级。默认 DEF 保留 #119 的 3 原料换 6 发。按表铸造向上取整、保守退弹和弹种伤害倍率属于 MC 适配。
- 普通入口保留既有回收与标准铸造。管理员双手持纸升级，持枪时副手纸切换弹种，木棍铸散弹药物品，副手弹药原料选择按表铸造，副手同弹种实物补入备弹。不同种类单独保存，弹匣有弹时禁止切换。装备词条 2、3、8、9 分别影响射速、射程、弹匣、备弹。容量变小时保留全部弹药。
- 配件保留旧码 0/1，并补足八个槽位。正式配件保存单件完整物品栈，拆卸归还组件。两个旧样品沿用 D92 拒绝非默认组件，不消费物品。增减弹匣容量时先校验备弹空间。管理员试验开关 -Dg2xmc.attachments=true。野外箱配件追加独立于 D178 正式装备。交易按原表点数购入一件且只交付一次，原作永久研究解锁和仅脚本效果未确认，未虚构能力。

## D183 — 六种工作站与每日委托

> 部分更新。每日委托的领取与跨日规则见 D213。

- **日期**：2026-12-21
- 本批按交接 D2 的六种方块实施，操作说明见 docs/工作站使用说明.md。服务端按玩家、距离、方块、战斗状态、权限、会话令牌、递增序号和报价版本校验。仓库、委托板状态用玩家附件保存。按世界日刷新，持续在线每 200 刻复查每日科研点，避免重复发放。领取会预检信用点和科研点上限。
- 依据内容清单 §12.1，get_ECO_enemy 与 get_ECO_map 按实际获得的信用点推进。指定敌人、精英替代按击杀计，拆解和出售按件数。每日三条委托。原作未确认的奖励数值按本模组试验参数，未开放普通玩家工作站。
- 当前六站范围内由两个工作台共用五种装备操作。原作缺少对应材料的证据，强化走正式改造件，其他操作按 gear_workshop_materials.json 配置。武器台购买配件还需显式打开 D182 配件试验开关，购买由市场交付一次。护甲台购买角色一级用 100 科研点，正常走升级、技能点、属性点与扬升，补甲调用 D181 交易。仓库每级 150 格，默认上限 4 级与升级费用 3500 信用点均为 MC 配置。
- 反向探针破坏超市扣款、报价校验、仓库组件、洗点成本、强化材料、升级扣款和领奖去重，触发 21 项 GameTest 失败。恢复后在 D182 基线上复跑。原版僵尸随机装备铁矛时有近战最短距离，一格攻击夹具固定为空手，保留伤害断言。

## D184 — 角色技能与存档保护

- **日期**：2026-12-21
- 延续 D176 的 3+2 口径。Aya 使用 R、V、N，MMJ 使用 R、V，其余四名角色各有两项 MC 动作。保留已知角色与天赋数据，缺少可执行原作脚本时，动作和参数由 character_actions.json 定义为 MC 适配。服务端核对当前角色、技能和冷却。突进分步检查碰撞，技能伤害检查队伍和 PvP，命中失败不施加击退。
- 角色被动、天赋和装备加成各走一次。按 gear_rules.json，33 是有符号行动声响，34 是正向隐蔽。玩家动作声响在原配件倍率上乘 1 + 33，弱视觉发现距离乘 1 − 34，MC 因子限定 0.05 至 1。没有开启 HURT。没有现成消费系统的属性不据此增加新玩法。
- 战斗中服务端限制容器，保留战斗背包白名单。迁移 v1 至 v4，较新版本保留可透传字段并提示。损坏的档案保留原数据，在登录奖励和迁移前断开连接。恢复流程见 docs/OPS-profile-recovery.md。
- 反向探针分别破坏损坏档隔离、容器门禁、友军保护和技能伤害计算，捕获 2 项单测与 6 项 GameTest 失败。另把隐蔽符号翻转、跳过装备降噪，捕获 3 项单测和 2 项 GameTest 失败。

## D185 — 科研资料与委托结算

> 部分更新。重掷和发奖规则见 D213。

- **日期**：2026-12-22
- Owner 明确以创建世界时已安装本模组为前提，无须支持旧版本存档，也不支持给游玩中的世界中途加装。取代前文对跨版本支持的要求。保留同一版本玩家数据的存读、校验、隔离与恢复，不把既有字段容错当成兼容承诺。
- 原始 table_Misc_info 的 item_price_tech_point_36 字段在中英文表中逐 ID 一致，1387–1439 共 53 项。按物品编号使用，避免同名物品串值。原作文字要求在营地或据点使用。依逻辑实现文档 7.4，MC 管理员在非战斗状态下距有效营地终端 8 格以内手持右键交付一件，余额不足以完整入账时拒绝。
- 仅已完成的信用点消费累计至 2000，整笔发放一次 500 科研点，满额保留待领。营地重放、失败、退款不重复计入。46、47、48 限真实掉落、经验和信用点奖励，排除固定交易。50 仅在拆解机按整件取整，测试夹具不加成，保留基础值和报价供对账。没有新增死亡惩罚。
- 天赋 35 每级扩一条每日委托，已发出的当日行保留，次日重新按活动角色计算。重掷只替换未领取项，全领后不扣款。委托参数和买级单价在 workstation_rules.json。

## D186 — 背包扩容与第十二格护符

> 独立扩容页和战斗限制由 D233 的同屏操作替代。

- **日期**：2026-12-22
- D177 的 12 格不变。通道 49 取正整数格，管理员非战斗状态从装备页打开独立储物页。MC 适配按双箱上限 54 格，在玩家附件存真实 ItemStack，死亡随玩家保留。容量减少只影响新存入，超出部分仍可取。保留原版 36 个主背包格，不扩大战斗背包或进食权限。
- 两区仅接受当前窗口的原版按钮意图，按实际可用空间转移。保留组件和数量，创造满包也拒绝吞物。撤权、战斗、旧窗口和越界输入不能移动物品。旧窗口按 26.2 原版服务端逻辑核对容器 ID。
- 非目录测试装备也必须放到相应穿戴格。野战甲、裤、靴与第 12 格幸运护符共用一次计数，主副手不提供属性或套装效果。保留凑齐四件的闪避与卸下归零测试。
- 验证包含连接模拟玩家接受原版容器包与死亡重生请求，不能代替真实客户端或网络时序验收。

## D187 — 动作天赋的结算条件

- **日期**：2026-12-22
- 依据 `data/g2xmc/gameplay/talents.json` 的原始键、单位和说明，常驻属性沿用原通道，动作读取当前角色对应的键。轻型护甲和极端护甲的收益及代价都要求穿戴正式护甲，容量变化保留磨损比例。背包条件只看第 9 格。瞄准加速在换枪、倒地及退出战斗时移除。
- MC 适配按实际动作区分翻滚与近战。护盾容量沿用装备单位换算，隐蔽只改变索敌距离，物品掉率只作用于现有装备掉落试验。特殊弹收益只放大正向增益。食物的天赋倍率在 S08 公式中计算一次。
- 天赋 60、83 的文字明确指向子弹原料拆解率，因此和装备通道 50 相加，按变化量绝对值向下取整再恢复正负号，正产量至少保留 1。铸造机仍为 3 换 6。脚本空表、绷带、U 技能和没有对应伤害类型的 other 键暂不生效。

## D188 — 战斗输入与角色能力

- **日期**：2026-12-22
- Owner 选择以原作角色表替代蓝图数量推断。原始 UI_table_ability 48 行按六人各八行排列，每人有种族特性、三个被动、一个主动、三档同一必杀。替代 D176、D184 的 3+2 布局。战斗时接管键鼠，按 DefaultInput.ini 用 Q 主动、G 必杀、T 自用治疗。非战斗保留玩家 MC 操作。文的相机和天子的双左轮为锁定副武器。
- 应急治疗格独立于十二个装备位。首版只接绷带和可饮用的治疗、再生药水，按实际使用时间结算，耗尽按原版背包索引升序补货。绷带相关增益适用于整类。
- 本机提供的物品图标可单独生成开发资源包。仅此本地占位调整先前参考用途限制，保留发布边界。像素、解包文件与整包均不入仓或发布。
- 本次只落地图标工具和[实施计划](docs/superpowers/plans/2026-12-22-combat-and-emergency.md)。其余行为仍以对应实现合入为准。

## D189 — 应急治疗用品的结算与存档

- **日期**：2026-12-22

绷带和可饮用的治疗、再生药水共用一格、一个冷却和一组增益。玩家可用普通生存背包存取，战斗 T 键不依赖管理员试验入口。只在最后一件实耗后按普通背包 0 到 35 的顺序补货。手持和 T 共用原版消费流程，免费使用不产生空瓶，取消不消费。手动取走不触发补货。

原版再生会暂时隐藏较弱的效果。为避免重登后加成丢失或普通再生被放大，存档随原版效果链顺序另存本次倍率。只给带加成的玩家写入该字段。配方、可调时间和验收见[应急治疗](docs/emergency-treatment.md)。

## D190 — 战斗快捷键与背包会话

- **日期**：2026-12-22

X 使用服务端确认的战斗状态切换输入。默认键位来自原作配置，已有 MC 与模组改键保留。E 在战斗中保留对倒地队友的救援，设备交互仍需先收枪。角色使用同一组 Q/G 入口。切换角色后清除原角色的瞄准状态，防止旧修饰符继续生效。

T 治疗与 Y 进食共用玩家的使用倒计时。Y 按普通背包索引 0 到 35 选择首个当前可吃的食物，这是 MC 适配。快捷键不依赖管理员菜单，开关 I 和调试会话过期都不应清除它们的进度。只有从菜单发起的进食随该菜单关闭而取消。退战、死亡、断线等仍按玩家生命周期清理。原因及回归见[五批交付记录](docs/superpowers/plans/2026-12-22-combat-and-emergency.md)。

## D191 — 单机生存入口与私人枪库

选角入口由 D196 取代。其余规则继续有效。

- **日期**：2026-12-23

优先打磨关闭作弊的单机生存。现有玩法取消管理员与试验启动参数前置，保留动作、距离、归属、物资与费用校验。调试命令仍限管理员或更高权限，已有调试开关继续有效。服务器配置只留 WIP，专服策略后续处理。K 成长页在战斗外提供选角、属性和技能操作。战斗界面整合原版生命、经验进度与等级、饥饿值，退出战斗恢复原版显示。沿用默认文与相机。普通玩家可按 #19 激活公共营地、购买设施绑定权。

避免枪在原版物品栏与配装中各存一份。同一世界每名玩家跨营地共用自己的枪库。枪械独立于原版物品，配件随枪，弹匣和备弹随玩家，存枪自动退弹。首次成功打开任一激活军械库发一把冲锋枪，换营地、换角色、死亡均不重发。成功切到椛、鵺、铃仙或幽香时直接装备轻型手枪，缺少才免费补发。切回文或天子时自动存回普通副武器并保留配件，装回专属副武器。搜索所得的多余枪械与配件可在营地兑换科研点。

本条调整 D54 的普通枪退回路径和 D182、D183、D185、D186 等条目中的试验权限范围。以上是已裁定目标，具体生效以分批实现为准。[实施计划](docs/superpowers/plans/2026-12-23-survival-and-armory.md) 区分维护者裁定与暂拟的 MC 适配。

## D192 — 骑乘限制与战斗方位指示器

- **日期**：2026-12-23

当前阶段不支持骑乘战斗。战斗中即使收枪也不能上坐骑。骑乘期间禁止主动进入或退出战斗，须先下坐骑。拒绝切换时保持原状态，允许下坐骑。死亡、重生和断线清理仍然执行。

战斗 HUD 顶部方位指示器显示原版定位标记，底部不再重复显示定位条。战斗外保持原版显示。后续版本开放骑乘战斗时，再把坐骑跳跃蓄力映射为精力条上的蓝色覆盖层，独立于实际精力值。实施与验收见[第一批计划](docs/superpowers/plans/2026-12-23-survival-and-armory.md)。

## D193 — 按发生器配置破盾保护与回充延迟

- **日期**：2026-12-23

沿用 D48 的正面防护角和 D181 的发生器槽。仅在战斗中且第 7 格装有有效发生器时启用护盾。护盾仍先于普通闪避结算。发生器可分别设置破盾保护和回充延迟，容纳两种不同的防护方式。

- 普通盾默认开启破盾保护。实际扣盾刷新回充延迟。一次有效命中耗尽盾量时，只免除这次的溢出伤害。保留实际扣盾和破盾触发，空盾不能继续免伤。
- 关闭破盾保护时，超出盾量的部分沿用原有后续结算。可配合零延迟持续回复，受击不暂停回复。持续回复盾是候选类型，本条不指定具体型号。

伤害免除、实际消耗和破盾后的角色被动分别处理。详见[第一批护盾与战术动作调研](docs/superpowers/plans/2026-12-23-survival-and-armory.md#第一批补充调研--护盾和战术动作)。

## D194 — 战术动作以服务端伤害结算为准

- **日期**：2026-12-23

按设计 §8.3 先由有效护盾承伤并开始回充冷却。剩余伤害再判动作免伤，保护帧内不扣生命、不增加痛感。没有发生器也能获得动作保护。翻滚与滑铲分别保护 8 和 6 tick，低顶延长低姿势时不延长保护。翻越采用 MC 适配的短时分段位移与恢复期，保留碰撞与原版方块交互。战斗 HUD 复用原版同步的生命、吸收、饥饿、经验与定位数据。

## D195 — 枪械实例与弹药分开持久化

- **日期**：2026-12-23

枪库按玩家存储实例 ID、型号、来源与安装件。携带槽指向实例，单独记录装填量。同型号按弹种共享备弹，换弹种前要清空该型号所有弹匣。归库时有限弹药转回备弹，即使背负上限下降也不抹去已有弹药。无限弹匣不会转入有限池。首枪配套标准弹暂按一匣适配，容量不足的部分在后次开库补齐。

## D196 — 队员站切角与调试开关

- **日期**：2026-12-24

根据项目负责人补充裁定，战斗外的正常切角只在队员站提供。K 保留属性、天赋和技能。队员站沿用现有公共设施的激活、授权、绑定和首免结算，配方采用设施框架、任意床和纸作为 MC 适配。切角请求到达服务端时再次校验当前菜单、距离、同维度及有效绑定。

为便于撤掉管理员权限后继续按普通玩家验证，调试命令只切换本人当前连接的权限。仅授予 OP 不会自动开启。断开后清除，切换仍受战斗、存活和成长快照版本约束。

## D197 — 单机试玩反馈

必杀等级由 D198 更新。

- **日期**：2026-12-26

依据 12 月 24 日对 a6a6f02 的实测。D191 的手动技能学习由首次成功打开营地和角色等级自动解锁取代。保留 D196 的队员站切角。每个角色的自动解锁记零支出，防止在切角和重置天赋时多退点。原作门槛没有确证，暂将三档放在角色等级 1、10、20，可在 skills.json 中调整。世界须从本版新建。

翻越的客户端跳跃预测和服务端落脚判断共用碰撞形状。服务端决定动作和伤害，保护时长独立于动作时长。枪械仍存入个人枪库。双手与武器模型只供渲染，第三人称跟踪玩家使用相同的动作消息。换肩和避障只改当前帧，保留用户视角选项。摄影补光只影响客户端画面。

自然营地的核心模板包含通讯台。区块加载时记录实际坐标，没有已知目标时才按当前世界生成规则异步验证候选点。候选点只作导航，不能据此付费或激活。调参数值、证据和待复测项目见[试玩记录](docs/demo-retest.md)。

## D198 — 必杀等级与技能镜头

- **日期**：2026-12-26
- **后续**：D203 替代必杀等级门槛。

按负责人补充的规则，首次访问营地解锁主动，六人必杀分别按自身等级 30、60、90 自动进阶。替代 D197 的临时门槛。为使取消、续时和落地衔接与实际动作一致，服务端只在阶段变化时同步技能表现。客户端沿用肩部避障，仅改变渲染视角，保留玩家视角选项。

文的风之开道沿起手朝向旋转，气流按实际通过的路径采样。空中施放的镜头保持至落地卸力结束。天子必杀开场展示与免伤共用时间窗，后续强化独立继续。铃仙瞬发动作缺少持续状态，默认后滚 18 tick、火箭 12 tick。三项时长均为可调的 MC 适配值，天子开场默认 16 tick。

## D199 — 战斗输入与实测命令

- **日期**：2026-12-26
- **后续**：D204 修订单机调试和交互入口。

按住左 Ctrl 和 W 贴住单块时，空格点按曾经在按键分发中被提前消费。移动采样现在统一读取按下事件和持续状态。服务端在原版输入快照被覆盖前保留一次潜行跳跃，限下一次战斗判定消费，继续检查地面、碰撞、行动限制。Fabric 无逐次原版输入变更事件，沿用已有服务端数据包 Mixin 在线程切换后记录。

战斗保留打开命令输入栏的能力，战斗绑键冲突时优先战斗操作。帮助页按实际权限过滤，仅点击分类时直接打开下一页。配枪可创建新枪，改为管理员操作。设级、装备批量抽取和清冷却同时要求管理员和服务端调试开关。抽装备沿用正式品质与掉率，不模拟击杀和开箱副作用。

## D200 — 角色成长与重算

- **日期**：2026-12-26
- **后续**：D203 修订重算时的必杀门槛。

按项目负责人对降级与扬升的裁定，属性、天赋和各自余额跟随角色。每名角色从各 2 点起步。每一级新增 1 天赋点，每 5 级新增 2 属性点。升降级与魔界之石共用等级上限，修正异常余额时避免把历史余额再退一次。精确降级同时免费重置当前角色的属性、天赋和付费技能，自动技能按营地与等级重新授予。切角保留属性与天赋。

满级经验继续推动玩家的扬升等级，保留当前 100 级与分配，沿用 1,000 阶上限。原作满级经验表没有确证，MC 沿用原有曲线，下一次成本为向下取整的 400 × 1.1^(99 + 当前扬升等级)。

## D201 — 翻滚、近战与装填

> 连续近战与切入动作见 D232。

- **日期**：2026-12-26
- **后续**：D205 补充近战前摇和逐发装填。

离开边缘的翻滚按重力继续下落，保护窗口仍使用原始结束时刻。椛滚动时自动使用一次大剑，与同一刻手动近战共用一次免费机会。该次挥剑和幽香的藤蔓对中立生物及玩家保守排除，避免自动引战。幽香以可通过、会造成伤害和击退的短时区域封锁地点，避免放置实际方块破坏存档。每人最多 3 丛，默认持续 100 tick，同一目标在 10 tick 内不会重复受创。根部和持续时间由服务端确定。范围和时长是 MC 适配。

武器原有弹量字段包含膛内弹，入库仍一次性退回，避免另存一份弹量造成复制。普通非空换弹可比弹匣多一发，霰弹枪和专属副武器除外。打空后的额外耗时沿用各武器空仓参数。轻型手枪打空显示后锁套筒，只有装填成功才播复进声。瞄准使用持续按住，松开、失焦、切枪或退出战斗解除。后坐每 tick 默认回收剩余偏移的 14%。

## D202 — 技能演出、HUD 与演示证据

- **日期**：2026-12-26
- **后续**：D205 替代天子伤害节奏和必杀音效来源。

依据负责人提供的[截图与录像](docs/ui-reference.md)修订 D197 和 D198 的表现。录像中穿有毕业装备，保留服务端属性、装备、等级与资源计算。以阶段事件驱动动画和临时视角，天子开天保持三段伤害，间隔调整为 24 tick，最终落地表现 10 tick 不延长无敌。天子必杀开场后即可恢复视角，强化持续使用独立倒计时。幽香魔炮在前摇、发射与收招期间固定位置，外骨骼保留原装备与弹量。

战斗 HUD 区分背部双环与第一人称底部双弧。ULTRA 读取真实解锁与冷却。准星使用服务端散布和有效射程，退出战斗恢复原版显示。新增声音采用原创合成，游戏内影片和静态截图只作为参考。测试覆盖见[单机复测记录](docs/demo-retest.md)。

## D203 — 忍痛与技能树

- **日期**：2026-12-26

据负责人实测，护盾、护甲等结算完的剩余伤害当场全扣生命，忍痛独立累积并自然消退，不再追扣。椛举盾期间只累积忍痛。同步给 HUD 的忍痛与举盾状态以服务端为准。

按技能页截图和负责人确认，当前角色前 3、6、9 层实投满 30、60、90 点分别解锁三档必杀。每层最多 10，特殊最多 1，战斗、生存、辅助各最多 6。高层投入不倒填低层，升降级、洗点和切角都按同一规则重算。首次访问营地解锁主动的规则保留。第一层 12 项及适配说明见[角色战斗](docs/character-combat.md)。

## D204 — 实测输入与营地交互

- **日期**：2026-12-26

战斗时先按住潜行和前进，靠近障碍点跳。蹲行很慢，提前点按容易错过触发距离。在前方 1.15 格内已有候选障碍时，最多等 8 tick，松开跳跃仍有效。松开方向或潜行即取消。服务端复核碰撞与落点。战斗允许 I 换装和 E 打开箱桶，保持原版锁和距离校验。尸变体营地刷怪笼另有生命值。

营地菜单沿用实际背包、私人枪库、已激活营地及服务端报价。弹药台按携带位置区分无限备弹，显示和扣款共用规则。单机存档所有者开作弊就能调试，显式关闭优先。其他玩家仍需管理员权限和调试开关。

## D205 — 攻击时序与符卡音效

- **日期**：2026-12-26

手动近战按键时起势，在打击时刻检查朝向、距离与目标。翻滚自动斩仍独立触发。霰弹枪按壳入膛，中断保留已装入的弹药。高射速攻击通过专用伤害类型绕过受击冷却，避免改写生物对原版攻击的无敌帧。

天子双枪可按住开火，Q 默认 12 次、间隔 4 tick、末次三倍。文的 G 在进入蓄力和蓄力结束时各播放一次负责人提供的音效，避免通用必杀声提前响起。录像定位、声音对应与适配边界见[实测参考](docs/ui-reference.md)。

## D206 — 目录物品图标与染色

- D208 更新尺寸与剩余图标的处理。

- **日期**：2026-12-26

根据负责人提供的清单、图样和确认的两款卷轴，目录图标用全局 ID 配对，避免重名覆盖。新绘图交付 32×32 或 64×64，本批取 64×64。手甲需核对五指，卷轴分别按低、高阶共用细、厚模板。金属部件和魔女药剂引用原版模型，按物品定义着色，不捆绑原版纹理。未接入的条目保持占位，进度及复测方法见[背包图标](docs/物品数据导出-使用说明-v0.1.md#7-背包图标)。

## D207 — 战斗饥饿与精力上限

- **日期**：2026-12-26

玩家反馈战斗中饥饿与精力上限一起跳档。保留原版食物、饱和度、自然回复和饥饿伤害的整数结算。饱和度用完后，战斗换算把尚未结算的消耗除以 4，从饥饿值中扣除。和平难度不预扣。跨过整数时原版已结算的部分不会再次扣除。

服务端按每 tick 最多下降 0.1 点的速度接近目标。4 点突降约分摊 2 秒，吃饭立即提高上限，原版饥饿清零立即回到下限。这是 MC 操作手感适配。换算结果同时供行动规则、战斗 HUD 和背包读取，离开战斗丢弃。满饥饿和零饥饿的默认上限仍为角色基础值的 100% 和 10%。战斗资源数据包使用 v4，客户端与服务端须同步更新。

## D208 — 全目录背包图标

- **日期**：2026-12-27

按负责人给出的分组图和提示词，补齐 1,388 件。所有新绘图采用 64×64 透明 PNG。保留 D206 的两款卷轴模板和原版资源染色，生成器遇到缺图时报告对应 ID，防止重新导出后悄悄回到分类占位图。图集排版和物品名称都可能重复或错位，最终以 UID 绑定独立模型。食物与医疗参考格出现错位时，按物品含义校正硕鼠、烤土豆和绷带等对应关系。

## D209 — 战斗操作与光照

- **日期**：2026-12-27

按单机反馈与录屏调整。

- 翻越优先落在最近的首级台面。窄栏后没落脚点时停顶。潜行与前进可以在空格前持续按住。Windows 中文输入法可能拦截 Ctrl 加空格，仅在游戏聚焦、战斗接管、无界面、左 Ctrl 已按住且跳跃绑定空格时补查空格物理状态。保留左 Alt，不改系统输入法设置。
- 位置由服务端碰撞检测决定。两次确认位置之间客户端插值，第一人称显示撑手，第三人称显示侧身收腿。C 读取本刻移动方向，静止向前。肩后镜头只平滑前景切换的视差校正。HUD 按组件合并绘制，降低大量小矩形的交叠检测开销。
- 手电使用本地原版方块光照引擎临时发光，射线 16 格，照点 15 级，远处补近光 9 级。只改变持灯者的可见亮度，避免在服务端留下光源或改变刷怪。
- 文地面 Q 后跳 7 tick、蓄势 9 tick。幽香 Q 按住引导，释放按键或失去输入时收招。魔炮使用提供的 se_nep00 持续段。天子开天逐次播放左轮枪声。
- 椛每次受击积累忍痛都重启消痛延迟，默认 20 tick，配置项为 `mmj.guard.painDelayTicks`。之后举盾也能消退。满条仍触发硬直与解盾。忍痛永远不会在消退时扣血。

## D210 — 共享成长与角色物品

- **日期**：2026-12-27

按负责人最新切角规则，替代旧计划中各角色独立等级及共用随身物品的部分。

- 经验只结算一次，所有角色共享 G2 等级、本级进度和扬升。升级保留各自加点，调试降级给全部角色免费重分。读到实测档不同进度时选等级最高、同级经验最多的一条，不累加。
- 活动角色沿用原版物品栏和现有装备附件。切角收起物品组件、数量、选中格、副手、映射护甲、八个专用槽、扩展背包、近战及应急格。激活时取出并撤掉存档内对应副本。末影箱和营地仓库不参与交换。光标持物、合成格有物或另开容器时拒绝切角，避免物品跨角色转移。
- 枪库和备弹按玩家保存，角色只记枪的实例 ID。切人先退弹，随后按目标槽位取回，配件随原枪。已兑换的实例跳过。轻型手枪自动补位不能抢占已经恢复的主武器。

## D211 — 枪弹射程与命中反馈

- **日期**：2026-12-27

试玩确认实弹在基础射程后仍应造成伤害。

- 有效射程沿用基础射程的 75%，之后线性降至基础射程处的 25% 并保持。相机仍在有效范围外归零。实弹命中检测限已加载区块和原版视线判定的 128 格，不因开火加载远处地形。尸变体刷怪笼沿用同一衰减曲线。
- 取消射线沿途的末地烛粒子和人工命中标记。击中方块时使用碰撞面的原版方块碎屑，取破坏前的方块状态。弹道上的生物挡住子弹时，背后墙面不产生碎屑。

## D212 — 初始营地与角色培养

> D233 将首营与引导奖励更新为通讯台及十项设施。

> 部分更新。引导结束后的任务板见 D213。

- **日期**：2026-12-27

依据玩家提供的站台录像、技能树截图和发放规则，试玩版优先让普通生存玩家在首个营地走通准备、换人、出击流程。每日委托的入口顺延，保留独立科研日结。

- 固定首营摆放通讯台和八个工作站。其余三项通过既有免费授权取实物和就近绑定。若世界首免已在别处使用，首营激活时补齐缺项。野外营地继续使用原模板和价格。投送信标单独放置，衣柜预览并入队员站，暂不提供皮肤。
- 引导按玩家记录接取、设施访问和领奖。首开冲锋枪计入五种主武器。额外一套包含通讯台在内的 12 个方块，信用点按世界实际三项授权价格发放。灰装分角色、分槽抽取，按种子重现同一件，记录已交付槽位。这样能保留各自穿戴和库存，也能只重试满包造成的缺件。
- K 页沿用本地角色表和天赋表中的 120 个手动节点、6 条前置与 3 项自动专精。层门槛沿用 MC 版跨系累计规则，专精仍按单系 51 点计算。每层上限 10，特殊 1、其余每系 6。必杀只看前 3、6、9 层的投入。队友效果用同维度原版队伍判定。危机直觉每 30 秒给学习者发送半径 30 格的快照，按 2 格归并，显示 6 秒。
- 录像片尾的枪斗术按一次近战处理。侧身出枪、接触帧开火和收招共约 0.8 秒，命中只结算一次，不扣弹。天子自身的战斗补弹仍按原时钟执行。
- 站台使用原版材质和分块模型，运行 `python tools/station_models.py` 可重建。研发沿用实体配件按件付费的 MC 经济，配件和枪械实例绑定。以上交互、数值与双人联动仍需真人试玩。

## D213 — 日常委托与得过且过

> 2026-12-28　D225 更新任务池、计量和报酬，保留共享名额、跨日与结算规则。

- **日期**：2026-12-27

更新 D183、D185、D212 的委托部分。

- 玩家确认采用手动接取、达标自动结算。主世界每 24,000 刻换日，一局探索可能跨过多天，因此只替换未接和已结算的行。进度、已接目标和报酬一起存档，跨维度、换营地、换人和重登都沿用玩家的同一份记录。回拨时间不重置已付奖励。
- 「得过且过」对应原作辅助类第 35 项。每级多接一条，每日科研点多 100。基础每天最多完成 3 条，满级 6 条。为避免切人或洗点重复得利，保留当天已取得的最高名额，科研点只补差额。次日重新按当时的角色计算。若带过来的任务比当前上限多，保留进度，达标条目按顺序在可用名额内结算。第 3 条额外 500 科研点，每日只发一次。
- 本机原作随机任务表的 4101、4401 与 4801–4803、4901–4903 对应击杀、搜刮、拆解与出售。拆解和出售追加档位按 15 和 30 级开放。4201 在 20 级开放指定目标，4301 在 30 级开放，后者暂用 MC 的精英尸变体。尚无对应地点、阵营或首领的任务不参与抽取。
- MC 版保留 6 至 8 个候选，目标不足时同类可出现双倍数量和报酬。重掷只改未接候选，替换前比较整组任务，单纯换序不收钱。名额按已结算和执行中的总数控制。进度取自真实交易和击杀事件，当前刻末发奖，避免在扣除或入账过程中再次修改钱包。交易失败和余额不足不会丢失待发奖励。
- 每日基础科研点、第三条奖励、重掷费用、任务数量及各档酬劳采用 MC 版经济参数，见 `workstation_rules.json` 和[工作站说明](docs/工作站使用说明.md#每日委托)。具体重做范围另见[神印和尸变体下一阶段计划](docs/superpowers/plans/2026-12-27-marker-and-necromorphs.md)。

## D214 — 用正式杂物补给弹药

- **日期**：2026-12-27

应玩家要求封存 D59 的单一测试掉落物。保留「收集杂物、回收原料、补充备弹」两级经济。

- 生存掉落池只取 `items.json` 中 `misc` 段且原表 `price_bullet` 大于零的 173 行。沿用 `economy.json` 普通、精英、首领的概率与数量。原表没有提供这些杂物与 MC 敌人的一一对应，暂按每组均匀抽一种，减少背包占用。旧 `ammo_recyclable` 保留给管理员工具和测试，不加入掉落池。
- 可手持对应杂物在弹药台一次回收整组，也可在拆解机处理。基础值使用物品的正式回收组件，两边都按件应用装备和天赋加成。整组入账失败时不消耗物品。弹药台不会自动处理装备、强化部件和没有回收值的杂物。只有成功拆掉的正式杂物才从这条快捷操作累计委托进度。

## D215 — 神印营地与六类尸变体

- **日期**：2026-12-27

玩家实测发现持续射击能压住精英，外套图标还会出现在头顶。以下调整与[神印重做和验收](docs/superpowers/plans/2026-12-27-marker-and-necromorphs.md)一同生效。

- 三个维度分别选用对应的中央模板，复用两类侧翼。只保留一只驱动转换和召唤的眼。守卫按重装、骨弓分别记录放置结果，保存到下一秒的剩余刻数，避免反复读档重发守卫或延后计时。召唤围绕神印所在高度检查落脚、体型和空间，避免在下界顶层生成。
- 让蜘蛛和重装分属跃蛛与重装两种实体。转化、神印、巡逻、委托、听觉、战利品与调试共用六种身份。四种近战在起手时锁定方向，给横移留下空间，伤害由服务端在动作窗口内判定一次。原作记录没有这些 MC 宿主的逐刻帧表，动作、音高和抗性按 MC 试玩参数处理。
- 精英增加 0.8 原版击退抗性。原版每次非零击退都会折半水平动量，所以玩家枪械在精英受击动作中再次命中时保留原速度，穿甲和普通伤害仍分别结算。精英重装只在蓄力和冲锋时临时抵抗原版击退，撞墙、命中、目标消失或冲锋结束即解除，始终可以被击杀。普通敌人不变。已有两种增援来源，暂不额外引入受击召援。
- 造型改用残存宿主皮肤、肌腱、骨质和不对称肢体的叠层。精英有局部骨刺和坏死色差。装甲、荧光胸章和冠饰版本在 [art/unused/rift-armor](art/unused/rift-armor/) 留档，构建不加载该目录。
- 沿用原版声音事件、空间衰减和敌对生物音量。按体型变调，精英攻击提示每次起手播放一次。声音不额外写入 AI 噪音总线。
- 玩家装备预览和世界中的模组穿戴层暂时隐藏，避免原版把第 5 格的图标当作头饰。只清理客户端渲染状态，保留真实物品、属性、背包图标、原版穿戴和手中战斗模型。

## D216 — 倒地召回与营地重生点

> 信号指南针已由 D230 的扫描功能取代，扫描无需持有物品。

> 2026-12-28　D224 更新了 AI 队员施救规则。

- **日期**：2026-12-27

玩家实测无法判断倒地后还剩多少救援时间。按本次裁定，战斗中的自动召回和真正死亡后的重生使用两个不同的目的地规则。

- 服务端记录倒地维度和方块坐标。默认 8 格内有站立、存活的非旁观队友，救援窗持续回满 200 刻，队友无需进入战斗。双方都没有队伍时按合作处理。全部离开或倒下才开始倒数，重新站起也会重置。战斗态队友仍可按 E 施救。倒地姿态和 HUD 使用同一开始时间，重登恢复待结算状态。
- 没人救起时，按倒地点到通讯台的直线距离选择最近的已激活安全营地。先查本维度，失败再按维度坐标比例折算到主世界。逐个检查边界、实际方块、地面和净空，未加载的候选各有 100 刻异步加载时间。成功后退出战斗，生命为 1。找不到落点才走原死亡流程，避免重复掉落。
- MC 适配按整组独立抽取，`combat.downed.itemLossRate` 默认 0.5，区间 0～1。装备的死亡惩罚倍率作用于概率。`keepInventory` 开启时全保留。快捷栏、主背包、副手、扩容格、应急格参与，爱财如命保护主背包开头的 1～3 格。跳过身穿装备、其他角色、私人枪库、仓库和 `#g2xmc:unique_items`，普通不可堆叠物也参与。信号指南针在唯一标签里，U 野外手册为界面，预留可选实体物品标记。成功在原维度倒地点生成实际物品实体后才清空原格，保留数量和组件。
- 通讯台可手动设置个人重生点，不覆盖玩家已有的床，除非本人点击。两者共用原版重生记录，后设者生效，投送信标不能代设。原版只提供床和锚的非强制落点判定，故在服务器原版解析入口补充通讯台判定。真正死亡时复查通讯台和安全位置，失效交回原版。自动召回不会改写个人重生点。

## D217 — 区域噪声与尸潮

> 区域累计、巡逻、雷暴和存档规则已由 [D218](#d218--区块尸潮与主世界雷暴) 更新。

- **日期**：2026-12-28

原先枪声只能惊动附近已有的尸变体，空旷地带的枪战几乎没有代价。按玩家实测，原作按区域累计噪声，越危险的地方越容易触发。触发时清零，冷却时减速积累。警告伴随远吼，室内有回声。以下范围、系数和时长为 MC 试玩值。

- 同一维度内距声源区域中心 48 格内的玩家共用累计值。采用最近区域，按实际噪声半径除以 11.2 格计量。默认一发基础响度 1 的未消音枪声计 1，消音、装备和属性在噪声系统里只结算一次。枪械、相机、发出声响的技能、归属于玩家的爆炸和开采硬度至少 1.5 的方块参与。移动、换弹、受伤和怪物叫声不触发尸潮。
- `config/g2xmc-server.json` 的 `noise.hordeThreshold` 默认 16，范围 1～128。夜间或雷雨乘 0.30。现有神印危险等级 0～3 分别乘 1、0.65、0.45、0.32。每 5 秒自然减 1，只有新的声响才能触发。按游戏刻计时，睡觉和调时只影响昼夜门槛。卸载世界清空区域。
- `noise.hordeCooldownTicks` 默认 900，范围 200～7200。触发后立刻清零，冷却时按一成累计，最多存到门槛的四分之一。冷却结束本身不出怪，清场不会自动循环。
- 普通地区白天目标 6 只，夜间或雷雨 10 只，每级危险度再加 2 只。距触发点 15～23 格分两组入场，间隔 40 刻。第一只成功抵达才向附近玩家发一次警告，远吼来自它的位置，依听者头顶遮蔽情况切换原创回声版本。新来的敌人只得到触发位置的搜索线索，发现玩家仍走听觉和视野系统。
- `noise.hordeCap` 默认 18，范围 0～36，设为 0 关闭噪声尸潮。每组入场前计入横向各 48 格、垂直各 20 格内已有活尸变体。安静时的夜巡平均每 90 秒判中一次，在 24～36 格外尝试落点。关闭尸潮时仍有夜巡，上限 18。和平难度和关闭生物生成时两者都停用。
- 已激活营地周围水平 16 格、上下 12 格内不累计且不投放，避开玩家脚边、液体、危险地面、无净空和未加载区域。附近无合法落点就不发警告。独立雷暴事件仍属后续工作。

## D218 — 区块尸潮与主世界雷暴

- **日期**：2026-12-28

按玩家的区块模拟草稿和迁移试验，取代 D217 的临时听音区域、刷怪频率及雷暴安排。保留玩家声源过滤、两批入场、调查最后声源、远吼和室内回声。以下数值为 MC 单机适配初值。

### 清剿与迁移

- H 是区块内潜在的尸变体数量，由驻留和迁移两部分组成。区块缺省为 24。尸变体在死亡地点扣 1，计入环境死亡。生成、回收、卸载和出潮都不扣。刷怪前另查周围活体数量，防止把同一批潜在敌人反复刷出来。
- 每秒只访问玩家周围 6 区块内已加载的列，每维度上限 1024 列，按近到远合并。使用 `getChunkNow`，模拟不请求新地形。改动随区块保存，玩家离开后休眠，超过 72000 游戏刻未访问视同外界。查询和调试不延长寿命。
- 每列每 100～200 刻更新一次。边缘低于 24 时最多补 1。激活营地所在列减 8，未摧毁神印所在列在 H 低于 120 时加 4，营地优先。相邻四列中，随机从比本列高出 10 以上的一列转入差值的 1%～50%，至少 1。连续清剿会引起最长 6 步的迁移，每列冷却 40 刻，200 刻后连锁重置，单次不会折返或跳过空档。
- 聚集时将部分驻留量及四邻的一部分编为同向移动的群体。共享 0.1 度航向、定点步进余量与期限，以四邻交替逼近任意方向，按方向补偿步频。每 4 轮小群可加入相邻大群。碰撞继承较大群的方向，超过 64 有机会向一侧分出约四分之一至三分之一，分支保护 3 步。未加载边界暂停移动，无离线补跑。普通迁移、分裂、合并均守恒。

### 噪声与出潮

- N 是快速消退的声响刺激。声源到区块边缘的最近距离为 d 格，权重为 `1/(1+(d/8)²)`，32 格截断。每次只查最多 25 列，每列只结算一次。H 越高增益越大。每 5 秒减 1，营地附近衰减加快。雨中露天声源的听觉半径乘 0.75。
- T 是环境听觉阈值。夜间和神印降低基础门槛，持续响声缓慢提高耐受，安静时回归基线。久处黑暗、封闭空间、神印附近叠加降低耐受，营地周边与普通降雨抬高门槛。最终倍率限于基础门槛的 0.5～2 倍。
- 只有声源所在列 H 和此前的 N 均大于 T，新声响才调度一波。周边共享冷却，清零 N 并重置耐受，冷却时按一成累计且最多存四分之一。H 同时影响巡逻频率和每批数量。活体上限、和平难度、禁刷和营地保护仍优先。

### 灾害

- 只接管主世界降雨和雷暴标志同时成立的天气。预警 3600 游戏刻，随后默认持续 1200 刻。预警和出潮状态随世界保存。警报使用独立合成的双转子防空警报，最后 30 秒加密。睡觉清除天气或管理员取消会结束事件。
- 雷暴即使无枪声也尝试一波。第一只确实入场才记为成功。若无合法玩家、落点或容量，持续重试至事件结束，禁止强行穿过营地保护。每名野外玩家每 5 秒接受一次定向落雷，误差随露天时间缩小，进入屋顶下清除该玩家的追踪。另保留原版天气中的随机落雷。
- 参数及管理员复测见[单机测试命令](docs/test-commands.md#区块尸潮与雷暴)。

## D219 — 犬走椛持盾回旋收招

- **日期**：2026-12-28

按玩家实测说明，主动收盾或忍痛溢出触发反击时，左手保留盾，右手持大剑，角色转满一圈后再收剑盾。服务端在原有技能结束消息中附加收招时长，仍在解除防御时结算一次伤害。死亡、退战和取消不播反击。客户端只转人物模型，保留技能镜头至收势结束，其他已获准的动作可以打断收势。

时长采用 MC 试玩值，`gameplay/skills.json` 中的 `mmj.guard.releaseTicks` 默认 16 刻，限制为 6～40 刻。最后四分之一留给收剑盾。原演示文件在本轮无法读取，未逐帧标定。

## D220 — 首次公开测试与许可升级

- **日期**：2026-12-28
- **范围**：按负责人裁定，先审查和验证 #277，合入主线后从 main 对应提交构建并标记预发行版。Beta 1 面向新建的单机生存世界，联机负载和旧存档迁移不在本轮验收范围。
- **许可**：从 0.1.0-beta.1 起，自有内容使用 [MIT + No Capture 1.1](https://github.com/the-shop/mitnc/blob/v1.1/LICENSE) 的标签版本，替换为 G2xMC 的版权行。保留历史版本原许可，第三方素材单独声明。
- **打包**：D17 的旧衍生皮肤已由当前两张模型贴图替代。保留开发源文件和原测试，但从运行包及源码包排除五张旧皮肤和两张停用图层。两包均带完整许可和第三方声明。

## D221 — 弱点与背击

- **日期**：2026-12-28
- 第 75 项「迂回突破」只支持放宽角度。以原表为准，修订 PLAN 8.6 和 D108 在怪物侧的旧判定。怪物身体正后方总角默认 120°，一名持有者 180°，两名以上 210°。服务器可单改 `combat.damage.mobRearArcDegrees`，0 关闭。玩家受背击沿用 D108 的独立角度与减免。
- 用实际散布后的线段和第一处遮挡，先取最近实体，再按身体朝向和宽高比较弱点及躯干的首次交点。六类尸变体、僵尸与骷髅有形状，其余按配置高度兜底。形状是 MC 的近似。近战没有准星落点，保留 D50 的暴击率与技能必暴，取消眼高判头。
- 暴击与背击各最多一次，沿用默认各 ×1.5。原表未给出背面另一次必暴或天赋 ×2 的依据。D211 的方块碎屑不变。服务器只向射手确认已接受的命中，穿甲两部分合一，客户端同刻合并标记，6 刻后清除。

## D222 — 野外补给和食品

- **日期**：2026-12-28
- 检查原表后将 D176 的使用链扩至 668～770 共 103 种恢复食品。未发现不同的恢复说明，沿用相同恢复和使用时序。特殊掉落表仍为 11 种，绷带保持独立。1516 暂无可执行服务，不进货架。纯变卖品可卖不可买。
- `field_site` 箱子首次有效搜索额外独立抽取至多一件随身发现，使用世界种子和容器标识决定，避免改动原箱生成的随机序列。优先入包，满包放到箱旁。世界记录与玩家领取标记均能拦截重复发放。普通和神印周边概率分别配置于 `armory_finds.json`，属 MC 适配。443 种变卖品用于交易，53 种资料沿用通讯台附近的科研兑换。

## D223 — 一名后备角色随行

> 2026-12-28　D224 更新派遣供弹、仇恨、救援和施法。

- **日期**：2026-12-28
- 延续独立角色背包和私人枪库。只有本人在有效队员站会话中可派遣。主人附件持有唯一在场实体，身份比较同时拒绝过期实体操作。队员不单独存盘，直接读取原后备角色，避免复制物品和首次切角奖励。默认可徒手或拨一匣，另可选最多三匣。
- 配枪按 UUID 锁定，标准弹按型号从现有备弹一次拨出，射击减少实数，追加补给预留归还空间。自动保存时在同一武器存档内写入当刻收队后的余额，不改在线余额。重登时已结清，不再重放单独的退弹记录。切换、死亡、跨维、离线、召回和队员失效均收队。
- 延续 D216 真人救援。队员默认在 8 格内主动救人，进入 2 格且无遮挡后持续 40 刻。首次有效接触才暂停倒计时，失联后同次倒地不再反复暂停。队员倒地时主人可交互救起，逾时仅撤队。救援打断换弹。
- 队员只在主人开火或一方遇袭后向明确敌人射击。枪线同时核对原方向和散布结果，瞄躯干，按自身枪、属性和配件计算。枪声发自队员，所属玩家关联听觉及尸潮。主人收基础经验和普通委托进度。要求亲手命中的效果仍认实际攻击者，食物计数归实际击杀角色。
- 按原表核对 16、39、54、75、84、96、101、120。共享弹药要求两把同型号、不同编号的主武器，AI 自学不增加玩家容量。第 120 项合计封顶 3，不加普通尸变体。首轮不接 AI 主动和必杀、双持、多名队员。人数、时长、寻路预算和拨弹方式为 MC 适配。

## D224 — 单人队员的作战与救援

- **日期**：2026-12-28

取代 D223 中有关配额、开火噪声和接触救援的规定。继续保留一名队员、按 UUID 借枪、撤回与身份检查。

- 枪和配件仍属私人枪库。队员的弹匣、射速和换弹独立计时，弹药免费。只读取主人携带的同型号枪所选弹种，换人、退出或收队均无备弹出入账。
- 每只尸变体分别判断是否发现主人。发现后可转向队员。子弹、范围、延时伤害都复核敌我和视线，不替主人加噪声。击杀归属只处理一次，保留亲手命中与实际击杀角色的区别。
- 主人每次倒下，存活且未倒地的在场队员立即中断动作，待命也传送，连续救援 20 个服务器刻，不退施法冷却。队员先倒地则按原有救援、召回规则处理。
- 按[本机原作调查](docs/superpowers/plans/2026-12-28-companion-tactics.md#原作如何决定出招)每 26 刻评估威胁和双方血量。六人读取各自已解锁技能、档位与冷却，施法过程跟随本次派遣，无需接管玩家输入。MC 的视线、可站立落点、动作中断和目标筛选是额外限制。权重在 `gameplay/skills.json`。

## D225 — 六类可完成的日常与现场验证

- **日期**：2026-12-28

沿用 D213 的玩家共享名额、跨日保留、自动结算和第 3 条科研奖。

- 采用[日常核对表](docs/superpowers/plans/2026-12-28-daily-objectives.md#核对结果)的 12 项、18 档报价。4301、4601 与 15 项挑战仅保留记录。移除替代委托。三档清剿计中大型尸变体，MC 暂将跃蛛排除，其余已登记尸变体计入。拆解与出售按每次实际到账分别累计原料和信用点。
- MC 用已探索到的自然结构代替固定地图坐标。每秒只在玩家附近已加载的 3×3 起点区块识别核心，保留最近登记的 48 处。地点任务星级取原任务最低档与玩家 1、15、30 级档位中的较高者。候选不足时少列，不凭空派发目标。
- 任务实例冻结地点、报价和进度。勘察须在 8 格内连续 40 刻无尸变体，标记按箱子、单垛、堆垛去重，击毁按指定异常源最终破坏者结算。仅选中地点失效时允许免费改派，保留类别位。无可替换地点可免费放弃。未加载不判损毁。区块记录被移除的原目标，覆盖爆炸、活塞等非玩家操作。
- 金额与装备在结算前核验，满包时保存实际奖励，留出空位后补领。余额或暂存容量不足则保留完成进度等待结算，避免扣名额后发不全。关键值与奖励见 `gameplay/workstation_rules.json`。

## D226 — 肩视角准星和实际弹道

> 本条的普通武器出射规则和配件范围由 D229 更新。

- **日期**：2026-12-29

旧镜头按 40 格内的方块平滑收敛，敌人站在远处墙面之前时会出现视差。切肩或贴近前景时，准心也可能落后于瞄准方向。

- 保持镜头平行，肩位偏移随换肩和避障缩小。开火包只增加一字节有界偏移，不接受命中点或目标编号。两端应使用同一开发版本。
- 服务器从肩位视线取最近实体或方块，再从角色眼睛向该点计算散布和真实碰撞。极近处按至少半格前向距离限制偏角。第一人称和窄处回退取零偏移，保持原有射击规则。
- 测距复用无散布弹道。准星对应射击中心，墙后探头、弹药散布和移动中的网络延迟仍可能影响命中。相机摄影锥和外骨骼射击沿相同方向。

## D227 — 玩家误击与队员自动攻击

- **日期**：2026-12-30

补充 D224。负责人确认伤害方向决定友伤规则。

- AI 自动射击、技能、持续和溅射效果继续排除队友，友军挡在射线上时可停火。玩家主动攻击能伤及 AI 队员，致命伤进入原来的倒地救援流程。队员不会因此攻击玩家。
- 对真人目标按服务端 `ServerPlayer.canHarmPlayer` 检查 PvP 与计分板队伍设置。保留椛翻滚自动挥剑、幽香藤蔓等原本只筛选敌怪的限制。
- 命中的增伤和追加效果走同一条伤害路径。战斗玩家受到攻击时，Fabric 钩子取消原始伤害并重算防御，外层返回值不能单独代表是否命中。实际扣减生命或吸收生命也认定为命中。免伤、闪避和禁友伤不能凭空触发追伤。

## D228 — 下一批的手持武器转向

> 本条的普通武器出射规则和配件范围由 D229 更新。

- **日期**：2026-12-30

负责人要求保留即时视角，让枪口跟随速度体现武器差异。下一批计划对玩家的八种实弹武器和普通照相机使用《绝地潜兵 2》的工效参照。技能、必杀与 AI 继续走原有判定。近战不使用枪口规则。

[方案与逐枪来源](docs/superpowers/plans/2026-12-30-handheld-aim.md)记录了工效、角速度试调、掩体边界和验收方法。现有公开资料只支持工效和相对手感，换算值仍需实测。Beta 3 不启用这项变化，D226 和 D227 继续有效。

## D229 — 手持枪口和人机工效

- **日期**：2026-12-31
- **范围**　落实 D228，并按负责人补充要求接入配件。替代 D226 的普通枪械与相机出射点，保留肩位构图、技能和队员的原有判定。D227 的友伤规则继续生效。

镜头独立响应。服务端从玩家视线、肩位和掩体求目标，分别计算左右手方向。每个服务器刻只有一份转角预算。MC 在刻末回调之后仍会处理网络任务，此时的开火使用下一刻预算，下一次刻末不得重复转向。肩位更新单独限流，避免换肩动画挤掉开镜或换弹。手持状态存于实体的临时附件，枪库只存配件。

支点按站姿和倒地姿态分别偏移。前伸量来自原版持物变换和九个体素模型的负 Z 端点。眼睛、支点、枪口三点间先查遮挡。实弹飞行只加一次散布，最远探测仍受视点周围 128 格限制，衰减按角色到交点距离。相机按镜头的锥角、视线和硬射程筛选，遇到实体仍可拍到同一画面中的其他目标。提前开火和贴脸命中都只结算一次。

客户端按同一算法预测，渲染只插值。亮环以实际视场投影无散布交点，命中提示读取服务器交点。方向包按刻和序号丢弃过时状态。玩家和观察者都看见持枪姿势，第一人称按手模视场单独投影。动作、枪口后坐和随机散布会使单帧画面与预测交点有差异。

[参数与依据](docs/superpowers/plans/2026-12-30-handheld-aim.md)列出公开参照与 MC 试调规则。未从本机可读配置确认潜兵内部转速函数。初始工效取参考枪默认配置后的面板值，标准件修正为零，按本模组安装的配件加总后限至 0～100，避免重复计算默认镜具。当前存档格式不变，网络包有变化，客户端和服务端须同版。

## D230 — 背包入口与野外扫描

> D233 将扩容格、战斗换装与随身背包放在同一界面。

- **日期**：2027-01-01

普通生存玩家沿用可改键的原版背包键，直接打开服务端 12 格装备菜单。保留原版物品栏、副手、2×2 合成、配方书和应急格。创造物品浏览与坐骑容器保留各自入口。战斗背包和装备页共用服务端快速换装逻辑。替换直接交换原物品栈并尊重绑定限制，同型号装备也只交换一次。

信号指南针物品和配方退出注册。小地图只采样客户端已有区块。V 触发一次扫描，玩家的持久状态记录模式和下次可用时间，同一玩家切换角色、模式和维度共用 600 tick。远处只下发八向方位。距离判定按扫描时的玩家位置到目标方块中心的三维距离计算，含 32 格。近处通过只发给该玩家的原版发光方块展示实体标记 100 tick，不写世界实体。扫描不加载目标区块。未激活营地的异步候选只给方向。神印坐标随世界存档，卸载区块时保留，停用或拆除时移出。

## D231 — 勾选交易与实际报价

- **日期**：2027-01-01

交互参考 [Shattered Pixel Dungeon 的单件与整组选择](https://github.com/00-Evan/shattered-pixel-dungeon/blob/f04c9b092c9ebd8f7b2bb1e23fc67c30a39c3200/core/src/main/java/com/shatteredpixel/shatteredpixeldungeon/windows/WndTradeItem.java#L105-L124)和 [Cataclysm DDA 的清单、差额与确认](https://github.com/CleverRaven/Cataclysm-DDA/blob/master/src/trade_ui.cpp)。背包提示按单件与整组显示基础价值。工作站清单显示服务端实际应付的信用点或弹药原料。为避免误拆装备，批量快捷选择限普通回收品。勾选与取消只改变本地清单。确认时提交窗口、会话、报价版本与 36 个格子的数量。服务端在第一次扣物前核对所有选中栈的组件、数量、单价和余额。漏斗改动、旧报价、重复包和溢出都不能造成部分成交。日常按实际入账累计。

有限枪械基础备弹上限按 18 个基础弹匣计算，保留无限备弹、单个弹匣容量、弹种与修正系数、补给单价。

## D232 — 肩视角与动作衔接

- **日期**：2027-01-02

原来镜头碰墙回中会把下一次碰撞探测也移到中线。侧面有墙、正后方通畅时，静止镜头在两种结果间反复跳动。现在持续探测玩家请求的肩位，回中和恢复设不同的余量。极窄处仍回退第一人称。

服务端统一发出持枪动作。入战、解除收枪与切枪显示拔枪，收起武器显式跳过。客户端在技能、翻越和近战结束时恢复持枪，后续动作可以接管。播放入战动画不增加开火等待。按住近战键重复发送意图，由服务端检查前摇、命中、精力和下次可出手时间。同角色同槽位在收回前可接短动作。椛的回旋反击和蓄力斩在攻击结束后开放衔接。切换角色或武器不能继承衔接。

## D233 — 背包和工作站整合

- **日期**：2027-01-02

生存、战斗窗口都展示角色原有的扩容格。窗口中的展示格只供同步，实际物品仍由服务端附件持有。Ctrl 点击存入，点击取出，Shift 点击装备原位交换，容量减少留下的超限格只许取出。战斗背包直接展示和卸下身上十二格装备。进食、交易和合成仍各自校验原来的可用范围。

弹药工坊同时承担补给和回收。共用方块、许可、原料余额，保留漏斗送入的独立机内库存。原拆解机仅保留注册和回归夹具。通讯台的已授权、首次免费、可售状态各用一个同步字段，避免十项设施与投送模式共用位。首营已有设施随首次激活一并授权，另三项照常领取。通用工作站在激活营地范围内使用最近营地许可，野外保留独立使用。引导按同一份清单补发通讯台和十件设施，附十份本世界许可费。

## D234 — 尸变体表面重叠

- **日期**：2027-01-02

同一部位多个盒子的外表面重合时，改变观察方向会让深度测试交替选中不同颜色。用原版模型膨胀量错开连续表层，调整腿间距及跳跃型各对腿节厚度，限制跳跃型和自爆型相邻腿的内摆范围，保持 UV 和碰撞箱。客户端测试读取实际模型顶点，用面法向、平面距离和投影区间排查同向共面重叠。检查只在测试执行，正常渲染不逐帧扫描网格。
