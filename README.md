# G2 Depart × Minecraft

[![Build](https://github.com/SweetDumplingPorridge/g2xmc/actions/workflows/build.yml/badge.svg)](https://github.com/SweetDumplingPorridge/g2xmc/actions/workflows/build.yml)
[![GameTest](https://github.com/SweetDumplingPorridge/g2xmc/actions/workflows/gametest.yml/badge.svg)](https://github.com/SweetDumplingPorridge/g2xmc/actions/workflows/gametest.yml)
[![License: MITNC-1.0](https://img.shields.io/badge/License-MITNC--1.0-red.svg)](LICENSE)

把《G2 Depart》的玩法搬进 Minecraft Java 版 26.2：角色与技能、hitscan 枪械、
神印结构与尸变体转化。当前是**可玩的纵向切片**，不是完整移植。

---

## 现在能玩什么

| 系统 | 内容 |
| --- | --- |
| 角色 | 射命丸文（+10% 移速，疾风突进 / 风刃）、犬走椛（+4 HP +2 护甲，铁壁 / 盾击） |
| 存档 | 每个角色独立等级/经验/六维/技能，死亡不掉，切换角色不丢进度 |
| 成长 | 1–100 级曲线，每级 1 技能点，每 5 级 2 属性点；技能默认锁定，花 1 点解锁 |
| 枪械 | 轻型手枪：12 发弹匣、6t 射速、30t 换弹、32 格 hitscan、开枪产生噪音 |
| 装备 | 野战外套/长裤/靴、幸运护符（+2 HP +1 护甲） |
| 敌人 | 尸变体 5 个身体类型：僵尸 / 骷髅 / 蜘蛛 / 苦力怕 / 末影人，各自保留来源 AI |
| 转化 | 神印半径（32 格）内死亡，或被尸变体杀死 → 转化为尸变体；精英不参与转化 |
| 神印 | 真正的 worldgen structure（三维度按间距生成）；平台 + 神印柱 + 2 个刷怪笼 + 战利品箱；玩家靠近触发守卫；激活后周期召唤 |
| 巡逻 | 夜间与雷暴按区域等级（距神印远近）生成 2–12 只，高级区域带精英/首领 |
| 经济 | 三种货币是玩家绑定的点数（死亡不丢）；弹药铸造机收 3 废料点，喂当前枪 6 发备弹，闭合「搜刮 → 铸弹 → 射击」循环 |

**还没做**：畸变肢体（等外部模型）；完整移植（装备词条/套装、天赋树界面、
经济工作方块）见 [`PROGRESS.md`](PROGRESS.md) 的「已知缺口」。
完整清单见 [`docs/REVIEW-G2还原度-v0.1.md`](docs/REVIEW-G2还原度-v0.1.md)。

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
./gradlew test           # 仅单元测试（52 项）
./gradlew runGameTest    # 无头 GameTest 服务器（22 项，含真实世界转化链路）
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
| `/g2 info`、`/g2 combat [on\|off]` | 所有人（自助） |
| `/g2 skill list`、`/g2 skill <id>` | 所有人（看自己的技能、施放自己的技能） |
| `/g2 skill unlock <id>` | 管理员 |
| `/g2 kit`、`/g2 character set <id>`、`/g2 talent …` | 管理员 |
| `/g2 spawn`、`/g2 marker`、`/g2 convert`、`/g2 locate`、`/g2 noise`、`/g2 level add`、`/g2 state add` | 管理员 **且** 调试命令已开启 |

「管理员」= 权限等级 2（与 `/gamemode`、`/give` 同档），单人存档默认就是。

**调试命令是 opt-in 的。** 它只在 JVM 参数 `-Dg2xmc.debugCommands=true` 时存在，
默认关闭——这样一台没专门配置过的服务器不会带上生成结构、搜索 200 区块这类命令。
`./gradlew runClient` / `runServer` / `runGameTest` 已经自动带上该参数，本地开发不受影响。
自己起服务器时要手动加：

```text
java -Dg2xmc.debugCommands=true -jar server.jar
```

```text
/g2 kit                 # 手枪（满弹匣 + 满备弹）+ 废料点 + 三件套 + 护符
/g2 character set mmj   # 切换角色（aya / mmj）
/g2 spawn               # 生成一只尸变体
/g2 marker              # 就地生成神印结构（含刷怪笼/守卫/战利品箱）
/g2 convert             # 杀死附近一只原版生物，测试转化
/g2 skill list          # 技能点、解锁状态
/g2 skill unlock wind_dash   # 花 1 点解锁技能（新角色自带 2 点）
/g2 info                # 等级/点数/经济/扬升
/g2 noise               # 上一次噪音位置与半径
/g2 locate              # 找最近的神印结构（worldgen 抽查用）
/g2 kit                 # 含弹药铸造机，可当场试「3 废料点 → 6 发备弹」
```

- 开枪：右键；换弹：潜行 + 右键；技能：`R` / `V`
- 所有判定（伤害、冷却、转化、召唤）都在服务端执行，客户端只发意图

---

## 项目结构

```text
src/main/java/dev/g2xmc/
├─ G2xmc.java              入口：注册表、事件、命令、网络
├─ registry/               物品、方块、数据组件
├─ player/                 每角色存档（Attachment + Codec）
├─ character/              角色定义、被动与六维加成
├─ skill/                  技能数据与服务端执行
├─ combat/                 枪械、hitscan、转化、BossBar
├─ entity/                 5 类尸变体 + 共享逻辑
├─ world/                  神印注册表、结构生成、召唤、巡逻
├─ block/                  神印方块与 BlockEntity
├─ progression/            等级曲线
├─ event/                  登录、重生、击杀、开发演示钩子
├─ command/                /g2 子命令
├─ net/                    C2S 技能包
└─ gametest/               22 项行为测试

src/client/java/dev/g2xmc/client/   渲染器注册、按键、模型导出钩子
src/test/java/dev/g2xmc/            纯逻辑单测（等级、Codec、计时规则）
docs/                               设计文档与决策记录
export/blender/                     骨骼/网格导出与 Blender 导入脚本
export/icons/                       原作图标的 PNG 参考（不是 mod 资源）
tools/gameplay/                     原作数据解码与表格导出
```

---

## 文档

| 文档 | 内容 |
| --- | --- |
| [`docs/README.md`](docs/README.md) | 文档索引（从这里开始） |
| [`docs/PLAN.md`](docs/PLAN.md) | 总体设计计划 |
| [`docs/详细设计-神印与转化-v0.1.md`](docs/详细设计-神印与转化-v0.1.md) | 尸变体、神印、转化、巡逻 |
| [`docs/详细设计-敌人与Boss-v0.1.md`](docs/详细设计-敌人与Boss-v0.1.md) | 敌人阵营与 Boss |
| [`docs/详细设计-属性与装备-v0.1.md`](docs/详细设计-属性与装备-v0.1.md) | 六维、词条、装备 |
| [`docs/逻辑实现文档-v0.1.md`](docs/逻辑实现文档-v0.1.md) | 系统实现映射 |
| [`docs/建模工具与流程-v0.1.md`](docs/建模工具与流程-v0.1.md) | Blockbench / Blender 工作流 |
| [`docs/物品数据导出-使用说明-v0.1.md`](docs/物品数据导出-使用说明-v0.1.md) | 原作物品表/图标怎么重跑、有哪些坑 |
| [`PROGRESS.md`](PROGRESS.md) | 当前进度、缺口、下一步 |
| [`DECISIONS.md`](DECISIONS.md) | 技术决策与理由 |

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
- [x] HUD：弹药、技能冷却（Fabric HUD API）
- [x] 技能点消费（`/g2 skill unlock`）
- [x] 弹药铸造机（3 废料点 → 6 发备弹，右键交互；备弹按枪独立、副武器无限）
- [x] 货币点数化（废料 / 信用点 / 科研点；死亡不丢，旧物品登录时无损转换）
- [x] 神印结构 worldgen 化（Jigsaw + NBT 模板）
- [x] 战斗模式 + 4 个武器槽（主 ×2 / 副 / 近战，独立于物品栏，Y 键）
- [x] 战斗态操作：切枪门禁（C 切换）、开镜双散布（Z）、后坐回弹、翻滚/滑铲（Alt）、快速近战（H）
- [x] 9 把枪械注册为物品（数值全取自 `weapons.json`）
- [x] 六个原作角色（数据化）+ 切换事务（退点、战斗中禁止）
- [x] 天赋树结构与界面（123 条；数值效果待解码）
- [ ] 装备词条 / 套装 / 自建槽
- [ ] 经济工作方块（拆解 / 超市 / 仓库 / 洗点）

---

## 贡献

先读 [`AGENTS.md`](AGENTS.md) 与 [`CONTRIBUTING.md`](CONTRIBUTING.md)。
提 PR 前至少跑 `./gradlew build`，涉及游戏行为再跑 `./gradlew runGameTest`。

## 许可

本项目以 **MIT + NO CLAUDE License (MITNC-1.0)** 发布：禁止 Anthropic, PBC
（含其关联公司、人员、代理及 Claude 等相关模型、产品和自动化管线）使用；
完整条款见 [`LICENSE`](LICENSE)，协议来源：
<https://github.com/the-shop/mitnc>。这是 **source-available**，不是 OSI
认证开源许可。第三方声明、Minecraft 商标与素材限制见
[`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md)。
Minecraft 是 Mojang Synergies AB 的商标，本项目与 Mojang/Microsoft 无关。
