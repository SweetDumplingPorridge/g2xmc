# G2 Depart × Minecraft

**请在创建世界前安装本模组。** 仅支持从创建时就已启用本模组的世界。不支持给已有世界中途加装，也不承诺旧版本存档兼容。测试和备份恢复请使用同一版本。

管理员在非战斗状态执行 `/g2 gear open`。第 12 格放护符。装备增加容量后点“扩容背包”，右键下方物品存入，左键上方物品取出。卸装后超出容量的物品仍能取回。

[六个工作站的操作、费用和验收说明](docs/工作站使用说明.md)

技能默认键 R、V，Aya 另有 N。遇到存档异常先看[本版本玩家档备份、隔离与还原](docs/OPS-profile-recovery.md)。

### 弹药台与武器配件（管理员试验）

普通标准铸造沿用 3 原料换 6 发。管理员在弹药台双手持纸升级，每级 3500 科研点，最多 4 级。主手枪械，副手纸切弹种、木棍造散装实物、弹药原料按表铸造、同种子弹补入备弹。切换前清空弹匣。配件界面与配件箱掉落还需服务端启动参数 `-Dg2xmc.attachments=true`。

> WP4d · D186　扩容装备按实际穿戴提供储物空间，缩容后保留物品。测试护符与正式护符都只在第十二格生效。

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
| 角色 | 六个数据化角色（`aya` / `mmj` / `nue` / `res` / `ten` / `yuk`）。射命丸文（+10% 移速，疾风突进 / 风刃）与犬走椛（+4 HP +2 护甲，铁壁 / 盾击）的被动与技能已实现；其余四角色目前是数据定义，技能与被动显式未定（`ten`/`yuk` 伤害公式为文档通用回退，数值 UNKNOWN） |
| 存档 | 每个角色独立等级/经验/六维/技能，死亡不掉，切换角色不丢进度（战斗中禁止切换；未知角色 id 明确失败） |
| 成长 | 1–100 级曲线，每级 1 技能点，每 5 级 2 属性点；技能默认锁定，花 1 点解锁 |
| 枪械 | 9 把原作枪械均注册为物品，数值全部来自 `weapons.json`（伤害/射程/弹匣/换弹/射速/散布/噪音/穿甲/后坐/瞄准散布）；备弹按枪独立 |
| 战斗模式 | 服务端权威开关（`Y`）：4 个武器槽（主武器 ×2 / 副武器 / 近战，独立于快捷栏）、开火（`B`）、换弹（`G`）、切枪（`C`）、瞄准（`Z`）、收枪/拔枪（`X`）、快速近战（`H`）、翻滚（`Alt`；冲刺+翻滚为滑铲）；持枪时接管快捷栏与交互，收枪后恢复方块白名单（拉杆/按钮/门/活板门/栅栏门/床）；含耐力/护盾/疼痛/护甲/倒地与伤害分层；创造/旁观豁免 |
| 目录物品 | 装备 666、使用物品 105、杂项 669、强化部件 76。含原始品质、套装编号、双语名称和同名占位模型，未引入新贴图。 |
| 装备 | 四件锚点装备（野战外套 VIT+3/STR+1、长裤 AGI+3/VIT+1、靴 DEX+3/AGI+1、幸运护符 VIT+4）；品质组件（6 档 + 客户端 tooltip 颜色）；单个 VIT 词条测试切片（`/g2 kit` 外套）；field 套装 2/3/4 件累计效果（暴击/移速/闪避） |
| 配件 | 消音器 / 瞄具物品与数据效果（消音器只降枪声噪音，瞄具只收瞄准散布）；逐枪兼容白名单；服务端安装/卸下 API 与 C2S 意图（开发补给仅测试用途；完整 8 槽与获取途径未做，普通入口关闭） |
| 战斗背包 | 战斗态背包会话与进食进度、附近掉落列表手动拾取、窄屏折叠列表（C2S 默认关闭，需 `-Dg2xmc.combatBackpack=true` + GAMEMASTER） |
| 噪音与听觉 | 可插拔 `NoiseModel`（FIRE/RELOAD/EXPLOSION 等权重，半径上限 128）、32 条有界历史；听觉记忆与 `CALM/SUSPICIOUS/SEARCHING/COMBAT/RETURN` 状态机、受击反击优先与丢失视线搜索 LKP；调试 HUD 只读列表需 `-Dg2xmc.noiseHud=true` + GAMEMASTER |
| 敌人 | 尸变体 5 个身体类型：僵尸 / 骷髅 / 蜘蛛 / 苦力怕 / 末影人，各自保留来源 AI |
| 转化 | 神印半径（32 格）内死亡，或被尸变体杀死 → 转化为尸变体；精英不参与转化 |
| 神印 | 真正的 worldgen structure（三维度按间距生成）；平台 + 神印柱 + 2 个刷怪笼 + 战利品箱；玩家靠近触发守卫；激活后周期召唤 |
| 巡逻 | 夜间与雷暴按区域等级（距神印远近）生成 2–12 只，高级区域带精英/首领 |
| 经济 | 三种货币是玩家绑定的点数（废料 / 信用点 / 科研点，死亡不丢）；弹药铸造机收 3 废料点给当前枪 6 发备弹 |
| 拆解机（测试切片） | 管理员门控方块：36 格内置容器、漏斗送入、两阶段拆解账本、正式回收原始表（515 条非零行）与价格基数资源；`/g2 kit` 的 5 scrap/件仅是测试夹具，目录物品采用 D175 的可配置整数适配，普通玩家入口关闭 |
| 服务端配置 | `config/g2xmc-server.json`（`-Dg2xmc.config=<path>` 可覆盖）：`hearing`/`noise` 与 `combat.*` 模块已迁移，缺省/范围回退有日志 |

**S08 食物**　击杀者的当前角色学习 survival_008 后，按 D176 在尸变体死亡时先检查掉落再计杀。手持使用，或在已授权的战斗背包会话中选择食物。默认恢复 5% 最大生命，末日盛宴提升至 7%，并缩短当前角色主动技能冷却。食物的额外营养和独立增益仍待原作证据。

**装备菜单**　管理员用 `/g2 gear open`。第 5 格共用头盔、兜帽和外套。普通点击交换时旧件移到光标，Shift 点击装备可放回背包。物品名字、附魔、自定义数据和词条随整件物品移动。刀、护盾发生器和涂装各有独立格，手持不提供正式装备加成。普通玩家保留原版穿戴入口。

**装备与野外**　[12 格映射](docs/内容清单-v0.1.md#5-装备表12-类666-件已证实)沿用四个原版穿戴位和八个服务端持久槽。新世界生成补给营地、感染巢穴和无 Boss 竞技场。生成物可用以下命令检查。

```bash
python tools/gameplay/gen_set_rules.py --check
python tools/gameplay/generate_loot_policy.py --check
python tools/structures/gen_field_sites.py --check
```

正式品质掉落已按 D178 接到侵染怪击杀和野外箱。按 D134 不引入自创保底。

**营地测试**　管理员使用 `/g2 camp register` 登记营地，在营地终端测试设施购买。首免按世界和设施类型记录，付费使用信用点。仅限管理员测试。首次建账前可在 `config/g2xmc-server.json` 设置 `{"camp":{"standardFee":40}}`，旧账本不重新定价。隔离验收脚本 `python tools/camp_acceptance.py` 需要 `CAMP_EULA_FILE` 指向已同意的服务器 EULA 文件。

**还没做**：畸变肢体（等外部模型）、护甲消耗和工作台接线、
其余 P5 工作方块（狸猫超市 / 仓库 / 洗点 / 护甲台 / 武器台 / 委托板）、
完整配件 8 槽与获取；剩余角色技能/被动、多弹种/备弹、弹药机 9×8 表；
客户端 GameTest（PLAN 决策 9 Deferred）、datapack 覆盖（out-of-scope）、第三方库（未采用）。
完整缺口见 [`PROGRESS.md`](PROGRESS.md) 与 [`docs/PLAN.md`](docs/PLAN.md)；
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
./gradlew runGameTest    # 无头 GameTest 服务器（594 项 required）
python tools/gameplay/generate_items.py --check  # 核对物品表、语言、定义和占位模型。省略 --check 可重新生成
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

**命令权限（2026-12-07 安全整改后）**

| 命令 | 谁能用 |
| --- | --- |
| `/g2 info`、`/g2 combat [on\|off]`、`/g2 combat assign <0-3>`、`/g2 skill list`、`/g2 skill <id>` | 所有人（自助） |
| `/g2 skill unlock <id>` | 管理员 |
| `/g2 kit`、`/g2 character set <id>`、`/g2 talent …` | 管理员 |
| `/g2 attachment install <slot>`、`/g2 attachment remove <slot>`、`/g2 combat backpack open\|close`、`/g2 combat eat <slot>` | 管理员 **且** 调试命令已开启 |
| `/g2 spawn`、`/g2 marker`、`/g2 convert`、`/g2 locate`、`/g2 noise [history]`、`/g2 level add`、`/g2 state add` | 管理员 **且** 调试命令已开启 |

「管理员」= `commands/gamemaster` 权限（与 `/gamemode`、`/give` 同档），单人存档默认就是。

**调试命令是 opt-in 的。** 它只在 JVM 参数 `-Dg2xmc.debugCommands=true` 时存在，
默认关闭——这样一台没专门配置过的服务器不会带上生成结构、搜索 200 区块这类命令。
`./gradlew runClient` / `runServer` / `runGameTest` 已经自动带上该参数，本地开发不受影响。
自己起服务器时要手动加：

```text
java -Dg2xmc.debugCommands=true -jar server.jar
```

```text
/g2 kit                 # 测试补给：轻型手枪+满备弹、64 废料点、四件 GOOD 锚点装备（外套含 VIT+2）、
                        # 弹药铸造机、拆解机方块、回收夹具×3、杂货×2；并填充武器槽
/g2 character set mmj   # 切换角色（aya / mmj / nue / res / ten / yuk）
/g2 spawn               # 生成一只尸变体
/g2 marker              # 就地生成神印结构（含刷怪笼/守卫/战利品箱）
/g2 convert             # 杀死附近一只原版生物，测试转化
/g2 skill list          # 技能点、解锁状态
/g2 skill unlock wind_dash   # 花 1 点解锁技能
/g2 info                # 等级/点数/经济/扬升
/g2 noise               # 上一次噪音位置与半径；/g2 noise history 查看 32 条历史
/g2 attachment install muzzle   # 把副手消音器装到主手枪（同理 optic）
/g2 combat backpack open       # 战斗背包调试会话；/g2 combat eat <slot> 开始进食
/g2 locate              # 找最近的神印结构（worldgen 抽查用）
```

- 技能：`R` / `V`；战斗模式：`Y`；开火：`B`；换弹：`G`；瞄准：`Z`；切枪：`C`；
  收枪/拔枪：`X`；快速近战：`H`；翻滚：`Alt`（冲刺时为滑铲）；天赋树：`K`；
  配件整备：`J`（开发期，仅服务端授权 + 访问握手时可用）
- 战斗背包在战斗态复用原版背包键（默认关闭的试用入口，需服务端显式开关 + GAMEMASTER）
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
├─ skill/                  4 个已实现技能、服务端执行与冷却
├─ talent/                 123 条天赋数据、进度与服务端裁决
├─ stats/ progression/     六维/属性通道、等级曲线
├─ combat/                 枪械、hitscan、战斗态/武器槽、伤害管线、瞄准/后坐/翻滚/倒地、战斗背包
├─ attachment/             消音器/瞄具、逐枪兼容、安装 API、C2S 意图与开发补给
├─ equipment/              品质、单 VIT 词条、field 套装 2–4 件效果
├─ loot/                   固定种子掉落表、品质权重原型、保底计数（未接线）、S08 食物生产逻辑
├─ noise/ hearing/         噪音模型/历史/HUD 快照、听觉记忆与警觉状态机
├─ entity/                 5 类尸变体 + 共享逻辑与转化
├─ world/                  神印结构/召唤/巡逻；camp/ M2 营地存档、授权和结算
├─ block/                  神印、弹药铸造机、拆解机、刷怪笼方块与 BlockEntity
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

- [ ] 自定义模型（双臂→触须）与动画
- [x] HUD：弹药、技能冷却（Fabric HUD API）；战斗资源/噪音调试只读列表
- [x] 技能点消费（`/g2 skill unlock`）
- [x] 弹药铸造机（3 废料点 → 6 发备弹；备弹按枪独立）
- [x] 货币点数化（废料 / 信用点 / 科研点；死亡不丢）
- [x] 神印结构 worldgen 化（Jigsaw + NBT 模板）；尸变体转化与巡逻
- [x] 战斗模式 + 4 个武器槽（主 ×2 / 副 / 近战，独立于物品栏，`Y` 键）
- [x] 战斗态操作：切枪门禁（`C`）、开镜双散布（`Z`）、后坐回弹、翻滚/滑铲（`Alt`）、快速近战（`H`）、收枪白名单（`X`）
- [x] 9 把枪械注册为物品（数值全取自 `weapons.json`）
- [x] 六个角色数据化 + 切换事务（退点、战斗中禁止；仅 aya/mmj 的 2+2 技能与被动已实现）
- [x] 天赋树结构与界面（123 条；数值效果仅接少量通道，其余待解码）
- [x] 噪音/听觉：可插拔模型、32 条历史、警觉状态机、受击反击/LKP、服务端配置模块迁移
- [x] 配件：消音器/瞄具数据与效果、逐枪白名单、服务端安装 API 与 C2S 意图（普通入口关闭）
- [x] 战斗背包/手动拾取原型与窄屏布局几何（C2S 默认关闭，真实客户端未验证）
- [ ] 装备完整系统（已有 666 件注册、12 格映射与 75 套正式归属，待接菜单、穿戴和强化）
  - 已有测试切片：品质组件与 tooltip 颜色、单个 VIT 词条、field 套装 2/3/4 件效果、固定种子掉落表/品质权重原型
- [ ] 品质掉落生产接线（4 类结构与 S08 食物链已接入）（D134：不得引入自创保底）
- [ ] 经济工作方块：拆解机已落管理员门控测试切片（36 槽容器、漏斗送入、两阶段账本、正式回收表）；规范化产出/定价/普通入口待定，其余五类工作方块未实现
- [ ] 弹药铸造机完整 9×8 表/升级、多弹种/备弹、完整配件 8 槽与获取途径
- [ ] 剩余角色技能/被动、Boss 框架（当前里程碑明确不含）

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
