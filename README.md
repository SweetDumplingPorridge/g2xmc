# G2 Depart × Minecraft

**请在创建世界前安装本模组。** 仅支持从创建时就已启用本模组的世界。不支持给已有世界中途加装，也不承诺旧版本存档兼容。测试和备份恢复请使用同一版本。

[单机生存下一阶段五批计划](docs/superpowers/plans/2026-12-27-single-player-loop.md) · [倒地召回与重生点](docs/工作站使用说明.md#倒地召回与重生点)。仅本地预览目录图标时，运行 `python tools/gameplay/build_icon_pack.py <图标目录>`（目录含 `icon_map.json` 及其相对路径 PNG），在 `runClient` 资源包中启用 `g2xmc-local-icons.zip`。停用后恢复默认模型。请勿分发该本地包。

非战斗状态打开背包，点击装备按钮。第 12 格放护符。装备增加容量后点“扩容背包”，右键下方物品存入，左键上方物品取出。卸装后超出容量的物品仍能取回。

**每日委托**　完成引导后，选中任务并点击「接受委托」。每天最多完成 3 条，辅助天赋「得过且过」每级再加 1 条和 100 科研点。详见[任务板规则](docs/工作站使用说明.md#每日委托)。

**第一次进营地**　退出战斗，右键任务板，选「初到营地」并接取。通讯台旁已经摆好八种工作站。开通军械库、弹药台、队员站三项免费授权后，拾取并就近放置这三台。逐步回任务板领取报酬，最后一次在当前背包预留 12 格。

[12 种营地设施、任务报酬和使用说明](docs/工作站使用说明.md)

战斗模式默认使用 Q 和 G，退出后恢复原版键位。旧开发实例会保留已存的键位。若仍显示 R/V 或 Y 切模式，请在「控制 → 按键绑定」里逐项重置 G2xMC 战斗按键，避免和换弹、进食等动作重叠。遇到存档异常先看[本版本玩家档备份、隔离与还原](docs/OPS-profile-recovery.md)。

### 切换角色

退出战斗后，在通讯台购买队员站授权。把队员站放在通讯台 16 格内，右键打开并确认切角。切回时保留该角色的属性、天赋和剩余点数。战斗外用 K 页分配属性和天赋、查看技能。首次访问营地解锁主动，必杀按该角色在指定层投入的天赋点升档。

K 页的 10 层共 120 个可选节点。每层可用 10 点，其中特殊最多 1 点，战斗、生存、辅助各最多 6 点。前 3、6、9 层分别投满 30、60、90 点解锁必杀的一、二、三档。战斗、生存或辅助单系投入 51 点会自动获得该系专精，不扣点数。技能页和天赋提示会显示当前进度。

调试服启用 `-Dg2xmc.debugCommands=true` 后，管理员可对自己执行 `/g2 debug anywhereSwitch true`，在战斗外临时恢复 K 页的角色页签。撤销管理员权限后本次连接仍可使用。重新授权后执行 `/g2 debug anywhereSwitch false` 或断开连接即可关闭。开关不写入存档。

### 军械库、弹药台与武器配件

在已授权营地放置并打开军械库。每个玩家在该世界首次有效开库时得到一把冲锋枪和 35 发标准备弹。选择枪械，点主武器位，退出界面后按 X 进入战斗，按 1 或 2 选枪，按 R 装填。可在军械库直接装卸配件，退战后也可按 J 管理已携带枪械的配件。归库会保留配件并将有限弹匣的余弹退回个人备弹。

玩家首次搜索野外补给箱时有机会将一把普通枪直接存入私人枪库。多余的同型号搜索枪卸完配件并归库后，可以在军械库确认兑换科研点。搜索所得的背包配件也可逐件兑换。

尸变体有几率掉落 173 种可回收杂物中的一种。将杂物放入拆解机，或手持杂物右键弹药台整组回收，按物品价值获得弹药原料。旧弹药回收品仅供调试。主手持纸、副手为空时右键轮选携带槽，双手空时右键打开弹药箱，有限备弹槽可按一批 3 原料换 6 发标准弹。潜行空手右键弹药台可卸下备弹，退还原料时计损耗。回收或退弹的原料若无法全部入账，物品或备弹保持原状。

在弹药台双手持纸升级，每级 3500 科研点，最多 4 级。主手空，副手纸切弹种、木棍造散装实物、弹药原料按表铸造、同种子弹补入备弹。切换前清空弹匣。配件默认开放，服务端可用 `-Dg2xmc.attachments=false` 关闭。

[![Build](https://github.com/SweetDumplingPorridge/g2xmc/actions/workflows/build.yml/badge.svg)](https://github.com/SweetDumplingPorridge/g2xmc/actions/workflows/build.yml)
[![GameTest](https://github.com/SweetDumplingPorridge/g2xmc/actions/workflows/gametest.yml/badge.svg)](https://github.com/SweetDumplingPorridge/g2xmc/actions/workflows/gametest.yml)
[![License: MITNC-1.0](https://img.shields.io/badge/License-MITNC--1.0-red.svg)](LICENSE)

把《G2 Depart》的玩法搬进 Minecraft Java 版 26.2：角色与技能、hitscan 枪械、
神印结构与尸变体转化。当前是**可玩的纵向切片**（战斗模式、九把枪械、配件、
战斗背包、听觉状态机、拆解机测试切片与多张原作数据表已落地），
不是完整移植；测试数字与已验证/未验证边界以本文件、[`PROGRESS.md`](PROGRESS.md)
与 [`DECISIONS.md`](DECISIONS.md) 为准。

---

## 现在能玩什么

| 系统 | 内容 |
| --- | --- |
| 角色 | 六个角色各有主动技能和被动。战斗操作只提供两个施法入口。动作和参数见 `character_actions.json`，缺少原作脚本的部分采用 MC 适配。 |
| 存档 | 六名角色共享 G2 等级、经验、扬升、个人枪库和备弹。属性、天赋、背包、装备和配枪各自保存。切角先退弹再恢复目标角色配枪，按 R 重新装填。战斗中禁止普通切角 |
| 成长 | 新角色各 2 点，每升一级加 1 天赋点，每 5 级加 2 属性点。首次打开营地后解锁 Q，前 3、6、9 层分别投足 30、60、90 点解锁 G 三档。100 级后继续累积经验扬升，保留等级与加点 |
| 枪械 | 9 种枪型按实例存入个人枪库，独立于物品栏，数值全部来自 `weapons.json`（伤害/射程/弹匣/换弹/射速/散布/噪音/穿甲/后坐/瞄准散布）；同型号共用玩家备弹，弹匣跟随携带槽 |
| 战斗模式 | X 进出，战斗中独占鼠标和按键。快捷栏锁定，对准倒地队友按 E 救起，E 搜刮箱桶，收枪后按 E 使用允许交互的设备。按 I 管理装备，4 开关手电。服务端复查物品和攻击请求。 |
| 救援与重生 | 战斗倒地后附近有队友站立就回满 10 秒。超时以 1 点生命召回最近安全营地，无处可去才死亡。成功召回默认每组随身物品有 50% 概率留在倒地处，遵守死亡不掉落。在通讯台可单独设置个人重生点。 |
| 目录物品 | 装备 666、使用物品 105、杂项 669、强化部件 76。含原始品质、套装编号与双语名称。全 1,516 件已接入[背包图标](docs/物品数据导出-使用说明-v0.1.md#7-背包图标)，新绘纹理统一为 64×64。 |
| 装备 | 12 格装备页，666 件正式装备，75 套正式归属，逐件允许词条池和强化、重铸。头盔、兜帽和外套共用第 5 格。刀和发生器只在专用格生效。玩家可在非战斗时使用扩容背包。 |
| 配件 | 八个槽，107 条数据，100 项进入武器台商店。枪械和槽位都需兼容。开关、安装和获取见[工作站使用说明](docs/工作站使用说明.md)。 |
| 战斗背包 | 普通玩家按 I 使用食物、拾取掉落或换装，E 搜刮准星所指的箱子或木桶 |
| 噪音与听觉 | 可插拔 `NoiseModel`（FIRE/RELOAD/EXPLOSION 等权重，半径上限 128）、32 条有界历史；听觉记忆与 `CALM/SUSPICIOUS/SEARCHING/COMBAT/RETURN` 状态机、受击反击优先与丢失视线搜索 LKP；调试 HUD 只读列表需 `-Dg2xmc.noiseHud=true` + GAMEMASTER |
| 敌人 | 刃臂、骨弓、跃蛛、囊爆、闪袭、重装。精英有偏侧骨刺、坏死皮肤、变调声与击退抗性，重装蓄力后直冲 |
| 转化 | 神印半径（32 格）内死亡，或被尸变体杀死 → 转化为尸变体；精英不参与转化 |
| 神印 | [三维度分叉神印](docs/superpowers/plans/2026-12-27-marker-and-necromorphs.md)有单核心、两翼、可击毁的刷怪笼和补给。靠近时触发首轮守卫，激活后周期召唤 |
| 巡逻 | 夜间与雷暴按区域等级（距神印远近）生成 2–12 只，高级区域带精英/首领 |
| 区块尸潮 | 白天也有巡逻。清剿减少当地潜在敌人，尸群会从邻区迁入。夜间和神印附近更容易引来两批围攻。枪声跨区块传播，雨声能掩护露天行动。[规则](DECISIONS.md#d218--区块尸潮与主世界雷暴) |
| 主世界雷暴 | 防空警报响起后有 3 分钟找掩体。雷暴期间可能在安静时遭遇尸潮，露天停留越久落雷越准。进屋可解除追踪。[复测与配置](docs/test-commands.md#区块尸潮与雷暴) |
| 经济 | 玩家绑定的废料、信用点、科研点。9 枪 × 8 弹种，标准配方 3 原料换 6 发。新手引导、商业交易、技术资料与营地购买由服务端结算。引导后从 6–8 条日常委托中挑选，跨日保留进度，达标自动发奖。 |
| 拆解机（测试切片） | 36 格内置容器、漏斗送入、两阶段拆解账本、正式回收原始表（515 条非零行）与价格基数资源；`/g2 kit` 的 5 scrap/件仅是测试夹具，目录物品采用 D175 的可配置整数适配 |
| 服务端配置 | `config/g2xmc-server.json`（`-Dg2xmc.config=<path>` 可覆盖）：`hearing`/`noise` 与 `combat.*` 模块已迁移，缺省/范围回退有日志 |

**S08 食物**　击杀者的当前角色学习 survival_008 后，按 D176 在尸变体与原版敌怪死亡时先检查掉落再计杀。手持使用、按 Y 自动进食，或在战斗背包里选择食物。默认恢复 5% 最大生命，末日盛宴将基础比例提升至 7%，支援 123 再按比例增加 30% 恢复量。学习末日盛宴后，进食还会缩短当前角色主动和必杀的冷却。食物的额外营养和独立增益仍待原作证据。

**装备菜单**　非战斗时点背包中的装备按钮。第 5 格共用头盔、兜帽和外套。普通点击交换时旧件移到光标，Shift 点击装备可放回背包。物品名字、附魔、自定义数据和词条随整件物品移动。刀、护盾发生器和涂装各有独立格，手持不提供正式装备加成。原版护甲穿戴统一进入十二格系统。

**装备与野外**　[12 格映射](docs/内容清单-v0.1.md#5-装备表12-类666-件已证实)沿用四个原版穿戴位和八个服务端持久槽。新世界生成补给营地、感染巢穴和无 Boss 竞技场。生成物可用以下命令检查。

```bash
python tools/gameplay/gen_set_rules.py --check
python tools/gameplay/generate_loot_policy.py --check
python tools/structures/gen_field_sites.py --check
```

正式品质掉落已按 D178 接到侵染怪击杀和野外箱。按 D134 不引入自创保底。

[12 月 24 日试玩反馈与复测说明](docs/demo-retest.md)

**营地**　开局潜行右键信号指南针，寻找未激活的通讯台。退出战斗，右键通讯台激活，选择队员站、军械库或弹药回收台。每类设施的全世界首次授权免费，初始营地保证免费。其他营地后续同类授权默认每项 40 信用点，需再次确认。工作站放在已授权通讯台 16 格内，首次使用时绑定。首次建账前可在 `config/g2xmc-server.json` 设置 `{"camp":{"standardFee":40}}`，同一版本重启沿用该世界首次登记时的价格。隔离验收脚本 `python tools/camp_acceptance.py` 需要 `CAMP_EULA_FILE` 指向已同意的服务器 EULA 文件。

**开发范围**　优先验证单机生存流程，调试命令仍受权限限制。最终美术、Boss 行为框架、datapack 覆盖和新增第三方依赖不在本批交付内。客户端交互、双人和真实玩家存档需要按[实机清单](docs/验收清单-v0.1.md)复验。

历史审查快照见 [`docs/REVIEW-G2还原度-v0.1.md`](docs/REVIEW-G2还原度-v0.1.md)。

---

## 环境要求

| 项 | 版本 |
| --- | --- |
| Minecraft | 26.2（无混淆） |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.161.0+26.2 |
| Java | 25（`JAVA_HOME` 必须指向 25） |
| Gradle | 通过 wrapper（9.x），无需本机安装 |

版本固定在 [`gradle.properties`](gradle.properties)，不要随意升降；改动流程见
[`docs/ENVIRONMENT.md`](docs/ENVIRONMENT.md)。

---

## 构建与测试

```bash
export JAVA_HOME=/path/to/jdk-25   # Windows: 指向 JDK 25 安装目录

./gradlew build          # 编译 + 单元测试 + 打包
./gradlew test           # 仅单元测试（650 项 / 80 个测试类）
./gradlew runGameTest    # 无头 GameTest 服务器
./gradlew runSurvivalClient    # 隔离生存客户端，截图保存在 run/survival-client/screenshots
python tools/gameplay/generate_items.py --check  # 核对物品表、语言、定义、图标与占位模型。省略 --check 可重新生成
python -m unittest discover -s tools/gameplay/tests   # Python 回归（82 项）
```

产物：`build/libs/g2xmc-<version>.jar`。

> 本机网络无法直连 `services.gradle.org` / `libraries.minecraft.net`，
> `build.gradle` 已优先走阿里云镜像，不要通过升级 Gradle 来"解决"网络问题。

## 运行开发客户端

```bash
./gradlew runClient      # run/client
./gradlew runServer      # run/server（已接受 EULA）
./gradlew runGameTest    # run/gametest
```

每个 run 使用独立目录，**不会**碰你的真实 `.minecraft`。`run/` 已被 git 忽略。

### 切片试玩步骤

**[实测命令与权限速查](docs/test-commands.md)** · [单机复测路线](docs/demo-retest.md) · [画面与动作参考](docs/ui-reference.md)

可瞄准的枪按住右键开镜，松开恢复。R 换弹，F 近战。轻型手枪打空会挂机，装填后复进。保留余弹换弹可在弹匣容量之外多留一发，霰弹枪和专属副武器例外。椛翻滚时会自动挥剑一次。幽香按 F 在前方生成带刺藤蔓，友方可以安全穿过。

按 `/` 输入 `/g2 help`。分类链接打开对应帮助页，命令示例只填入输入栏，按回车才执行。战斗中也能使用命令键，`T` 仍然使用应急治疗品。

| 权限 | 主要命令 |
| --- | --- |
| 所有人 | `/g2 help`、`/g2 info`、`/g2 skill list`、`/g2 skill <id>`、战斗操作 |
| 管理员 | `/g2 kit`、`/g2 character set <id>`、`/g2 skill unlock <id>`、`/g2 combat assign <0–2> <枪型>`、天赋、装备、营地管理 |
| 有调试权限的管理员 | `/g2 level set 90`、`/g2 loot roll big 3`、`/g2 cooldown clear`、刷怪、神印、噪音、附件和调试背包等 |

「管理员」= `commands/gamemaster` 权限（与 `/gamemode`、`/give` 同档），关闭作弊的单人世界不具备这项权限。

**单机测试**　开启允许命令后，存档所有者可以直接执行 `/g2 level set 90`。显式设置 `-Dg2xmc.debugCommands=false` 会禁用调试。局域网访客和独立服务器管理员还需要服务端开启 `-Dg2xmc.debugCommands=true`。开关不会向普通玩家授予调试权限。独立服务器示例如下。

```text
java -Dg2xmc.debugCommands=true -jar server.jar
```

```text
/g2 kit                 # 测试补给：轻型手枪+满备弹、64 废料点、四件 GOOD 锚点装备（测试胸甲含 VIT+2）、
                        # 弹药铸造机、拆解机方块、回收夹具×3、杂货×2；并填充武器槽
/g2 character set mmj   # 切换角色（aya / mmj / nue / res / ten / yuk）
/g2 spawn               # 默认刃臂，可选 melee、ranged、leaper、bomber、stalker、brute
/g2 spawn brute elite   # 在东侧 2 格生成精英重装，最后的 elite 可省略
/g2 marker              # 在南侧 16 格放置当前维度的神印，会覆盖地形，只在空旷测试区使用
/g2 convert             # 杀死附近一只原版生物，测试转化
/g2 skill list          # 技能点、解锁状态
/g2 skill unlock mmj_active   # 仅管理员可在到访营地前调试解锁
/g2 info                # 等级/点数/经济/扬升
/g2 noise               # 上一次噪音位置与半径；/g2 noise history 查看 32 条历史
/g2 attachment install muzzle   # 把副手消音器装到当前或首个携带的枪（同理 optic）
/g2 combat backpack open       # 战斗背包调试会话；/g2 combat eat <slot> 开始进食
/g2 locate              # 找最近的神印结构（worldgen 抽查用）
```

- `X` 进出战斗。战斗中左键射击、右键肩射，滚轮或 `1/2/3` 切换武器，`5` 收枪或拔枪。
- `R` 换弹，`F` 近战，`C` 翻滚或滑铲，左 Shift 冲刺，左 Ctrl 蹲伏。收枪后按 `E` 操作设备。战斗中按 `4` 切换手电，左 Alt 也可单独翻越。幽香按住 `Q` 引导魔炮，松开收招。
- `Q` 主动，`G` 必杀，`K` 成长页（天赋、属性、技能），`Z` 切视角。战斗时 C 向移动方向翻滚，静止时向前滚，疾跑时 C 滑铲。持续按住左 Ctrl 和 W，面向障碍靠近时点空格可静音翻越，最高 1.5 格。窄障碍默认翻到另一侧，越顶时新按方向键可停在上面。战斗后视角按 Tab 换肩，贴墙自动回到眼位。骑乘时不能切换战斗模式，战斗时不能上坐骑。`Y` 按背包索引 0 到 35 选择首个当前能吃的食物。食物和治疗共用使用进度，期间不能射击或换弹。
- 在普通背包中拿起绷带、治疗或再生药水，点击应急格放入。战斗中按 `T` [自用治疗](docs/emergency-treatment.md)，无需战斗背包权限。退战后恢复原版聊天键。
  配件整备使用 `J`，需通过服务端握手。默认开启，可用 `-Dg2xmc.attachments=false` 关闭
- 战斗中按 I，点“更换装备”进入 12 格穿戴界面。对准箱子或木桶按 E 即可搜刮。普通地形仍受保护，尸变体刷怪笼可用枪械和近战打破。
- 所有判定（伤害、冷却、转化、召唤、拆解）都在服务端执行，客户端只发意图

---

## 项目结构

```text
src/main/java/dev/g2xmc/
├─ G2xmc.java              入口：数据/组件/物品/方块/实体/事件/命令/网络注册
├─ registry/               物品、方块、数据组件
├─ data/                   JSON 定义表加载与正式回收/价格/品质权重/S08 表
├─ player/                 每角色存档（Attachment + Codec）、经济、拆解机与账本
├─ character/              六个角色定义、被动与属性重算
├─ skill/                  六角色技能、服务端执行与冷却
├─ talent/                 123 条天赋数据、进度与服务端裁决
├─ stats/ progression/     六维/属性通道、等级曲线
├─ combat/                 枪械、hitscan、战斗态/武器槽、伤害管线、瞄准/后坐/翻滚/倒地、战斗背包
├─ attachment/             消音器/瞄具、逐枪兼容、安装 API、C2S 意图与开发补给
├─ equipment/              十二格装备、穿戴词条、套装、强化、重铸与护甲
├─ loot/                   敌人与野外箱品质掉落、S08 食物生产逻辑
├─ noise/ hearing/         噪音模型/历史/HUD 快照、听觉记忆与警觉状态机
├─ entity/                 6 类尸变体 + 共享逻辑与转化
├─ world/                  神印结构/召唤/巡逻；camp/ M2 营地存档、授权和结算
├─ block/                  工作站、委托板、神印与刷怪笼方块
├─ event/ mixin/ net/      生命周期钩子、Mixin、C2S/S2C 协议与限流
├─ config/                 config/g2xmc-server.json 服务端配置
├─ command/                /g2 子命令与权限
└─ gametest/               无头 GameTest 入口与 MockConnection

src/client/java/dev/g2xmc/client/    HUD/屏幕/渲染器/按键/客户端交互与 Mixin
src/test/java/dev/g2xmc/             单元测试与决策索引检查
src/main/resources/data/g2xmc/gameplay/   运行期 JSON 定义表（枪/技能/天赋/角色/装备等）
docs/                                设计文档与决策记录（索引见 docs/README.md）
handoffs/                            各组交接文件（根 HANDOFF.md 为索引）
export/                              Blender 导出与作品参考图标（不是 mod 资源）
tools/gameplay/                      原作数据解码、生成脚本与 Python 回归
```

---

## 文档

| 文档 | 内容 |
| --- | --- |
| [`docs/README.md`](docs/README.md) | 文档索引（从这里开始） |
| [`docs/PLAN.md`](docs/PLAN.md) | 总体设计计划与各里程碑授权/状态 |
| [`docs/ENVIRONMENT.md`](docs/ENVIRONMENT.md) | 已验证版本、源码位置、构建/测试环境 |
| [`docs/详细设计-神印与转化-v0.1.md`](docs/详细设计-神印与转化-v0.1.md) | 尸变体、神印、转化、巡逻 |
| [`docs/详细设计-敌人与Boss-v0.1.md`](docs/详细设计-敌人与Boss-v0.1.md) | 敌人阵营与 Boss |
| [`docs/详细设计-属性与装备-v0.1.md`](docs/详细设计-属性与装备-v0.1.md) | 六维、词条、装备 |
| [`docs/逻辑实现文档-v0.1.md`](docs/逻辑实现文档-v0.1.md) | 系统实现映射 |
| [`docs/建模工具与流程-v0.1.md`](docs/建模工具与流程-v0.1.md) | Blockbench / Blender 工作流 |
| [`docs/物品数据导出-使用说明-v0.1.md`](docs/物品数据导出-使用说明-v0.1.md) | 原作物品表/图标怎么重跑、有哪些坑 |
| [`PROGRESS.md`](PROGRESS.md) | 当前进度、缺口、下一步（含 D86–D172 交付索引） |
| [`DECISIONS.md`](DECISIONS.md) | 技术决策与理由（编号只增不改） |
| [`handoffs/gpt/HANDOFF.md`](handoffs/gpt/HANDOFF.md) | 全仓库剩余项与实施交接（一次性任务包） |

---

## 原作数据导出（物品表与图标）

`export/` 下保存从原作提取的**参考数据**，不是运行期资源。三份产物：

| 路径 | 内容 |
| --- | --- |
| `export/G2物品总表.xlsx` | 1516 件物品：名称 / 描述 / 稀有度 / 变卖与拆解区间 / 75 套套装 / 词条范围 / 增益赋予规则（9 个 sheet） |
| `export/icons/` | 1516 张原作图标的 PNG + `图标索引.csv` + `icon_map.json` |
| `tools/gameplay/decoded/item_tables.json` | 上述表格的源数据（已解码，改表格不必再碰 pak） |

从仓库根目录运行。只更新 XLSX 时只需 `openpyxl`，不用 pak 或 Pillow：

```bash
python -m pip install "openpyxl>=3.1,<4"
python tools/gameplay/export_item_catalogue.py
```

默认会覆盖仓库中已提交的 `export/G2物品总表.xlsx`。只想试跑时，请用 `--out` 将结果写到仓库外的文件。

重解码或重新导出图标的命令、路径参数和 Python 环境准备见[物品数据导出使用说明](docs/物品数据导出-使用说明-v0.1.md#1-三条流水线)。

四条硬约束（详见 `docs/物品数据导出-使用说明-v0.1.md` 与 D61）：

1. 装备的文本/套装/价格取自**构建表** `table_equipment_info`；`table_EQ_info` 里这三列是空的。
2. 枚举的存储值是**序数**，不是条目名里的数字（`LV_2` 的条目名是 `NewEnumerator3`）。
3. 价格与拆解是**区间**；`0/0` 表示不能变卖/拆解，是数据不是 bug。
4. 图标只能**作为重绘参考**，不得并入 `assets/g2xmc`（PLAN §7 决策 #8：不复用原作像素）。

---

## 路线图

- [x] 六类尸变体的宿主模型与动作已接入，体感和极端地形仍需复测
- [x] HUD：弹药、技能冷却（Fabric HUD API）；战斗资源/噪音调试只读列表
- [x] 营地与各层天赋投入自动解锁角色技能，K 页查看层级
- [x] 弹药铸造机（3 废料点 → 6 发备弹；同型号共用玩家备弹，弹匣跟随携带槽）
- [x] 货币点数化（废料 / 信用点 / 科研点；死亡不丢）
- [x] 神印结构 worldgen 化（Jigsaw + NBT 模板）；尸变体转化与巡逻
- [x] 战斗模式 + 4 个武器槽（主 ×2 / 副 / 近战，独立于物品栏，`X` 键）
- [x] 战斗态操作：切枪门禁（滚轮或 `1/2/3`）、肩射（右键）、后坐回弹、翻滚/滑铲（`C`）、快速近战（`F`）、收枪（`5`）后设备交互（`E`）
- [x] 9 种枪械使用独立的私人枪库与角色配枪，枪体不占原版物品栏
- [x] 六个角色数据化 + 切换事务（各自保留加点、战斗中禁止；六角色技能与被动，每人 Q 一个主动，G 一个按天赋投入解锁的三档必杀）
- [x] 天赋树结构与界面（123 条，数值与动作分开结算，逐项效果仍待对照验证）
- [x] 噪音/听觉：可插拔模型、32 条历史、警觉状态机、受击反击/LKP、服务端配置模块迁移
- [x] 八槽配件和逐枪白名单，服务端确认装拆，普通玩家入口默认开启
- [x] 战斗背包、手动拾取、战斗换装与搜刮，隔离客户端已覆盖。
- [x] 12 格装备与扩容背包、逐件词条、强化、三种重铸和套装
- [x] 敌人与野外箱品质掉落、四类结构、六角色 S08 食物链（无额外保底）
- [x] 首营引导、12 种站台、六类日常委托、科研资料与 M2 营地结算
- [x] 9×8 弹药表、备弹、升级、八槽配件、服务端管理的配件来源
- [ ] 补全 92 种食物使用与商店过滤，补充贵重物和科研资料的生存来源
- [ ] 夜巡刷怪安全与独立雷暴事件
- [ ] 无作弊新档连续 30 分钟、真人双人和长期存档验收

---

## 贡献

先读 [`AGENTS.md`](AGENTS.md) 与 [`CONTRIBUTING.md`](CONTRIBUTING.md)。
提 PR 前至少跑 `./gradlew build`，涉及游戏行为再跑 `./gradlew runGameTest`；
工具脚本改动跑 `python -m unittest discover -s tools/gameplay/tests`。

## 许可

本项目以 **MIT + NO CLAUDE License (MITNC-1.0)** 发布：禁止 Anthropic, PBC
（含其关联公司、人员、代理及 Claude 等相关模型、产品和自动化管线）使用；
完整条款见 [`LICENSE`](LICENSE)，协议来源：
<https://github.com/the-shop/mitnc>。这是 **source-available**，不是 OSI
认证开源许可。第三方声明、Minecraft 商标与素材限制见
[`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md)。
Minecraft 是 Mojang Synergies AB 的商标，本项目与 Mojang/Microsoft 无关。

## 发生器参数

战斗中由第 7 格的发生器提供护盾。普通盾按全局延迟和属性修正回充，最低 10 tick。服务端可在 `config/g2xmc-server.json` 按型号覆盖。例如 `{"combat":{"generators":{"296":{"breakProtection":false,"rechargeDelaySeconds":0}}}}` 让 296 持续回充且破盾时照常结算溢出。省略延迟则沿用全局值。
