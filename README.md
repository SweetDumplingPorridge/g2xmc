# G2 Depart × Minecraft

[![Build](https://github.com/SweetDumplingPorridge/g2xmc/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/SweetDumplingPorridge/g2xmc/actions/workflows/build.yml)
[![GameTest](https://github.com/SweetDumplingPorridge/g2xmc/actions/workflows/gametest.yml/badge.svg?branch=main)](https://github.com/SweetDumplingPorridge/g2xmc/actions/workflows/gametest.yml)
[![MITNC 1.1](https://img.shields.io/badge/License-MITNC--1.1-b45a32)](LICENSE)

**单机生存测试 · Fabric 26.2**　[下载 Beta 4](https://github.com/SweetDumplingPorridge/g2xmc/releases/tag/v0.1.0-beta.4)

> **当前开发分支**　加入小地图扫描、批量交易和连续近战，整合扩容背包和弹药工坊，有限备弹基础上限翻倍。以下操作说明对应本分支。已发布的 Beta 4 仍用手持信号指南针。
>

> **Beta 4 内容**　[枪口跟随与人机工效](docs/character-combat.md#枪口跟随与人机工效)适用于玩家手里的八种枪和普通照相机。转身时看亮环，贴墙时看橙红挡线，换配件时可预览工效。客户端和服务端需使用同一开发版。
>
> **Beta 3 内容**　队员免费同步同型号弹种，自动使用[主动和必杀](docs/character-combat.md#队员何时出招)，每次倒地可在一秒后救起主人。[六类日常](docs/工作站使用说明.md#每日委托)共 12 条，包含天然补给营和侵染巢的现场任务。请新建世界测试。
>
> **Beta 2 内容**　新增[弱点与背击反馈](docs/character-combat.md#精确射击和绕后)、[食品与野外搜查](docs/工作站使用说明.md#野外搜查与食品)、[队员站单人随行和救援](docs/工作站使用说明.md#带一名队员出发)。使用新建世界测试，已发布的 Beta 1 保持原有规则。

白天用小地图扫描营地，整备武器、分配天赋，再出发搜刮补给。入夜后，枪声会引来附近的尸变体。听见远处的群吼时，记得给自己留一条回营的路。

[下载 Beta 4 运行包](https://github.com/SweetDumplingPorridge/g2xmc/releases/download/v0.1.0-beta.4/g2xmc-0.1.0-beta.4.jar) · [版本说明与校验文件](https://github.com/SweetDumplingPorridge/g2xmc/releases/tag/v0.1.0-beta.4) · [报告问题](https://github.com/SweetDumplingPorridge/g2xmc/issues/new)

> [!IMPORTANT]
> 请先安装模组，再创建**启用结构生成的新世界**。当前版本不支持在已有世界中途加装，也不保证能读取早期开发存档。建议建立独立实例并备份存档。

## 安装

| 组件 | 本次测试使用的版本 |
| --- | --- |
| Minecraft Java 版 | 26.2 |
| Java | 25 |
| [Fabric Loader](https://fabricmc.net/use/installer/) | 0.20.1 |
| [Fabric API](https://modrinth.com/mod/fabric-api/versions) | 0.161.0+26.2 |

1. 在启动器中建立上表对应的 Fabric 实例，确认使用 Java 25。
2. 把 Fabric API 和本次测试的 `g2xmc-*.jar` 放进该实例的 `mods` 文件夹。只保留一份 G2xMC，GitHub 的源码压缩包无需安装。
3. 启动游戏，创建普通生存世界。正常游玩无需开启作弊。建议首次测试只安装上述两个模组。

## 第一次出击

1. **找到首营**。按 `V` 扫描未激活的营地。左上小地图的色弧指示大概方向，按键时已在 32 格内的通讯台发光 5 秒。先到任务板接取「初到营地」，再右键通讯台激活营地，解锁六人的主动技能。
2. **开通设施**。通讯台列出十种许可。首营已有七种设施，激活时自动开通。再免费领取军械库、弹药工坊和队员站，捡起方块并放在通讯台 16 格内。
3. **装好第一把枪**。首次打开激活的军械库，冲锋枪和起始弹药会进入私人枪库。将枪装入第一主武器槽，按 `X` 进入战斗，按 `1` 选枪，按 `R` 装填。枪械独立于原版物品栏。
4. **回板领奖**。按引导访问弹药台、队员站和仓库，每步回任务板领取。连同首枪，共有五种无配件主武器。最后一步请在原版背包和快捷栏合计留出 11 个空格，领取第二套营地设施和开通信道的费用。
5. **整备队员**。当前角色先领一套含护盾发生器的灰装，其余角色首次切回时领取。只自动穿入空槽，已穿的装备保留。满包时腾出空间，再开任务板或切回该角色补领。

引导结束后，任务板开放日常委托。已接任务跨日保留进度，达标后自动结算。每天默认可完成 3 条，「得过且过」最高提高到 6 条。弹药台可拆解搜刮到的回收品，用所得原料补充有限备弹。

[工作站、委托和营地旅行](docs/工作站使用说明.md) · [角色、装备与技能](docs/character-combat.md)

## 战斗操作

战斗模式会接管大部分原版按键。搭乘坐骑时无法切换模式，进入战斗后也不能上马。以下为默认键位。

| 按键 | 用途 |
| --- | --- |
| `X` / `K` | 切换战斗模式 / 战斗外查看成长、加点 |
| `V` | 扫描未激活营地、已激活营地或活跃神印。在背包切换，三种模式共用 30 秒冷却 |
| 左键 / 按住右键 / `R` / `B` | 开火 / 瞄准 / 换弹 / 切换射击模式，部分专属武器有独立规则 |
| `1` / `2` / `3` / `4` / `5` | 两个长枪槽 / 专属或备用武器 / 手电筒 / 收枪 |
| `F` / `Q` / `G` | 近战（按住连击） / 主动技能 / 必杀技 |
| 左 Shift / 左 Ctrl / `C` | 疾跑 / 潜行 / 向移动方向闪避或滑铲 |
| 左 Ctrl + `W`，接近障碍时按空格 | 翻越最高 1.5 格的障碍，也可使用左 Alt 专用键 |
| `E` / `I` / `T` / `Y` | 交互或救援 / 战斗背包 / 应急治疗 / 进食 |
| `Z` / Tab | 切换第一、第三人称 / 切换肩位 |

战斗外按 `E` 打开整合背包，战斗中按 `I`。按住 Shift 点装备即可换穿，旧装备回到原格。两个界面都能用 Ctrl + 左键存入扩容格，左键取回，Shift + 左键从扩容格直接换装。战斗中点击已穿戴的装备可卸下。将指针移到物品上可查看出售和基础回收价。到狸猫超市或弹药工坊[勾选交易清单](docs/工作站使用说明.md#批量出售和回收)，确认前可检查实际总额。

应急格接受绷带和可饮用的治疗、再生药水。用完时按原版槽位顺序自动补入第一组符合条件的物品。护盾发生器只在战斗模式生效，要把受击方向纳入护盾覆盖角度。

### 六人共用等级，分别配装

到队员站换人。角色各自保存背包、快捷栏、副手、应急格、12 格装备、属性、天赋和配枪选择。末影箱、营地仓库和私人枪库共享。切人时枪械退弹归库，配件随枪保存。

| 角色 | 主要属性 | 主动技能 Q | 必杀技 G |
| --- | --- | --- | --- |
| 射命丸文 | 敏捷、灵巧 | 风之开道，空中可跳过蓄势 | 高速摄影 |
| 犬走椛 | 力量、体质 | 铁壁铜墙，再按一次回旋收盾 | 前方蓄力斩 |
| 封兽鵺 | 灵巧、意志 | 正体不明 | 深渊 |
| 铃仙 | 智力、敏捷 | 兔的逃脱术 | 火箭 |
| 比那名居天子 | 力量、智力 | 开天 | 强化双左轮 |
| 风见幽香 | 体质、意志 | 按住引导元祖魔炮，松手收招 | 不朽者 |

成长页中橙黄色的两项主要属性会影响当前角色的技能。**必杀技看天赋投入**。前 3 层投满 30 点解锁第一档，前 6 层满 60 点、前 9 层满 90 点继续升档。每层共 10 点，特殊最多 1 点，战斗、生存、辅助各最多 6 点。100 级后继续获得经验可扬升，等级保持 100。

### 留意三种警报

- **远处传来群吼**。噪声和附近潜在尸群共同决定增援。夜间、暗处和神印附近更危险。清剿可以降低局部压力，邻区的尸群也会迁入。
- **主世界响起防空警报**。默认有 3 分钟预警。寻找有屋顶的掩体，雷暴期间持续露天活动会招来越来越准的落雷。
- **倒地倒计时**。默认 8 格内没有站立的存活队友才倒数 10 秒。超时以 1 点生命召回最近可用的激活营地，优先当前维度，其次主世界。没有可用营地才死亡。通讯台设置的个人重生点与自动召回独立。

召回时每组符合条件的随身物品默认有 50% 概率留在原维度的倒地处。已穿装备、枪库、野外手册和唯一道具受保护。开启 `keepInventory` 后召回不掉物品。

## 参与测试

优先反馈新档引导、换角后重进世界、倒地召回、连续射击和雷暴。多人长时联机、大型整合包以及不同渲染后端仍需实测。提交 [Issue](https://github.com/SweetDumplingPorridge/g2xmc/issues/new) 时请附版本、种子、角色、操作步骤、预期与实测结果。日志请先隐去个人路径和服务器地址。

[复测路线](docs/demo-retest.md) · [管理员命令与权限](docs/test-commands.md) · [玩家资料恢复](docs/OPS-profile-recovery.md)

<details>
<summary>开发、构建与验证</summary>

使用 JDK 25 和仓库内的 Gradle Wrapper。Windows PowerShell 可将下列 `./gradlew` 换成 `.\gradlew.bat`。开发实例位于仓库的 `run/` 下。

```sh
./gradlew build
./gradlew runGameTest
./gradlew runSurvivalClient
./gradlew runSurvivalClient -PscanTradeTest
```

运行包位于 `build/libs/`。手动联调使用 `./gradlew runClient` 和 `./gradlew runServer`。Python 工具先安装 `tools/requirements.txt` 中的依赖，再执行 `python -m unittest discover -s tools/gameplay/tests`。

[开发计划](docs/PLAN.md) · [环境与版本](docs/ENVIRONMENT.md) · [文档索引](docs/README.md) · [设计决策](DECISIONS.md) · [变更记录](CHANGELOG.md) · [贡献指南](CONTRIBUTING.md)

</details>

## 许可与归属

项目自有内容采用 **[MIT + No Capture License 1.1](LICENSE)**（`LicenseRef-MITNC-1.1`）。这是源码可见许可，含排除条款。许可条件以仓库全文为准，模板来自[上游 v1.1](https://github.com/the-shop/mitnc/blob/v1.1/LICENSE)。

第三方名称、素材与依赖各有其适用条款，见[第三方声明](THIRD_PARTY_NOTICES.md)。本项目为非官方同人模组，与 Mojang、Microsoft 及原作权利人无隶属关系。
