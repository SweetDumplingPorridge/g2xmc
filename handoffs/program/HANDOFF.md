# 程序组交接（program / `g2-program`）

## 2026-12-22 · WP4d

D186 扩容页交互及第 12 格护符。自动化已执行按钮包与模拟玩家死亡重生，真实双客户端和热键仍待验证。

## 2026-12-22 · WP5e

D185 只支持创建时已装模组的世界。验收使用同一构建。科研资料、消费与每日委托见[工作站说明](../../docs/工作站使用说明.md)。

## 2026-12-21 · WP6a

D184 角色技能、容器边界、档案保护与穿戴加成。按[档案恢复指引](../../docs/OPS-profile-recovery.md)核对隔离存档，备份时保持世界与玩家时间点一致。

## 2026-12-21 · WP5d

D183 六站操作与管理员验收见 [工作站说明](../../docs/工作站使用说明.md)。记录窗口权限、报价、双人和重启结果。

## 2026-12-21 · WP5c / WP6 E1–E2

D182 落地弹药台与配件通道。管理员按 README 验证切换、装卸和换枪回收。工作台配件购买行随工作站接入。

## 2026-12-21 · WP4c

D181 接入第 7 格发生器、第 8 格单甲损耗和服务端修理交易。下一批接护甲台管理员入口。

## 2026-12-21 · WP5b

D180 使营地价格随世界保存。新档建账前可设 camp.standardFee。核对首次免费和跨世界隔离时请保留两份原存档。

## 2026-12-21 · WP5a

D179 接入管理员营地终端，延续 #34 已有账目。重启验证使用模拟玩家，六次启动结果见 PROGRESS。旧草稿无需重复合并。继续核验 WP4 的战斗结算和 WP5 的其余工作方块。

## 2026-12-21 · WP4b

按 D178 复核装备菜单与正式掉落。已完成的批次见 [TODO](TODO.md) 和根 [PROGRESS](../../PROGRESS.md)。继续检查 B7 的发生器与单件护甲、D2 的工作方块以及 WP5、WP6 其余接线。进度以仓库当前分支和 CI 为准。

## 2026-12-20 · 接手基线

从 `8737d23`（#249，产品 `e01047d`）开始，按 [工作包](../gpt/HANDOFF.md) 推进。
本机 JDK 25 全量复跑 437 项单测（48 类）、346 项必跑 GameTest、38 项 Python 测试。
真实客户端、专服、多人与重启未验收。缺证据的参数按 D173 区分原始值和 MC 适配。
WP0 新增 5 项 JUnit 和 12 项 Python 回归，恢复反向探针后共 442 / 346 / 50 项通过。详见根 PROGRESS.md。
下文保留各阶段的历史 SHA 和验证记录。

> 只由程序组维护。启动顺序：`AGENTS.md` → `PROMPT.md` → 本文件 → `PLAN.md` → `TODO.md`。
> `HANDOFF.md`（仓库根）只是跨组索引，不要把本文件内容写回去。

## 历史基线（2026-12-16）

- 仓库：本仓库（根目录由操作者决定，下称 `<repo>`），GitHub `SweetDumplingPorridge/g2xmc`。
- **当前 `main` = `eb48b8f`**（`feat: wire disassembly menu to machine container and ledger (D130) (#163)`）：
  #163（D130）已合入；其下 `91cdaf5`（#162 docs）、`a3b9a35`（#161 D129）、`7d286e4`（#160 docs）、`0eac04c`（#159 D128）、`d27d925`（#158 docs）、`6957e7f`（#157 D127）、`7e5faab`（#156 docs）、`aeade21`（#155 D126）、`a862b27`（#154 docs）、`9be40f3`（#153 D125）、`cd3d3d9`（#152 docs）、`ecf119e`（#151 D124）、`874c226`（#149 docs）、`77e3141`（#148 D123）、`c385fa4`（#147 docs）、`bc58b50`（#146 D122）、`7e231c3`（#145 docs）、`a6e6f27`（#144 D121）、`fce3bc5`（#143 docs）、`a2cd281`（#142 D120）、`5cb04f3`（#141 docs）、`e60eebd`（#140 D119）、`038739e`（#139 docs）、`e3947bd`（#138 D118）、`ebfb33d`（#137 docs）、`e7336c6`（#136 D117）、`2a1e403`（#133 docs）、`6a21c9f`（#132 D116）、`bfbe95d`（#131 docs）、`c9bd80d`（#130 D115）、`f63fc8e`（#129 docs）、`bcf5268`（#128 D114）、`cdf90bf`（#127 docs）、`ca0bfc0`（#126 D113）、`ed0d9b1`（#125 docs）、`76db180`（#124 D112）、`54ce14f`（#122 docs）、`b080edb`（#121 D111）、`2a1069d`（#117 docs）、`99f6c7a`（#116 D110）、`eb7e61e`（#115 docs）、`267ea77`（#114 D109）、`42bf1fb`（#113 docs）、`ffd570c`（#112 D108）、`f7d1198`（#111 docs）、`fe0cda1`（#110 D107）、`b5efad7`（#109 docs）、`e0b1e23`（#108 D106）、`91eb645`（#107 docs）、`cbad77f`（#106 D105）、`af893b6`（#105 docs）、`d49d7ef`（#104 D104）、`437883c`（#103 docs）、`b774fb1`（#102 D103）、`554887b`（#100 test 记录）、`d7c4285`（#98 docs）、`51ef49d`（#99 弱视觉夹具隔离）、`d5ee5b2`（#97 S6-3 产品代码，D102）、
  `f0d50e8`（#96 test 记录）、`ceb8496`（#95 docs）、`9b5c9df`（#94 D101 修订四）、
  `cb53346`（#93 D101 修订三）、
  `857f050`（#91 记录 S6-2）、`b9e87a3`（#90 S6-2 + D101 修订一/二）、
  `2a92b22`（#89 HUD 视觉文档）、`e4088a4`（#87 S6-1，D100）、`be0b4f0`（#85 开火键）、
  `83b8e73`（#86 docs）、`cd7df8a`（#82 D99 记录收尾）、`efe8bee`（#81 S4-4b-2b）、
  `a746c40`（#78 S5-3，D97）、`49ef4b7`（#79 S4-4b-2a，D98）；
  **当前 main 计数 = 437 单测 / 48 类、`All 314 required tests passed`**（#163 在最新 head 实测；CI 5/5）。
- 上一轮基线（保留作历史）：`main` = `9b5c9df`（`fix: refuse non-visual target acquisition while hearing owns navigation (S6-2 D101 rev4) (#94)`）：
  #94（D101 修订四）与 #93（修订三）已合入；其下 `857f050`（#91 记录 S6-2）、`b9e87a3`（#90 S6-2 + D101 修订一/二）、
  `2a92b22`（#89 HUD 视觉文档）、`e4088a4`（#87 S6-1，D100）、`be0b4f0`（#85 开火键）、
  `83b8e73`（#86 docs）、`cd7df8a`（#82 D99 记录收尾）、`efe8bee`（#81 S4-4b-2b）、
  `a746c40`（#78 S5-3，D97）、`49ef4b7`（#79 S4-4b-2a，D98）；
  当时 main 计数 = 396 单测 / 47 类、`All 272 required tests passed`（#94 在 `e9df70d` 实测；CI 5/5）。
- 上一轮基线（保留作历史）：`main` = `857f050`（#91 记录），其下 `b9e87a3`（#90 S6-2）、
  `2a92b22`（#89 HUD 视觉验收文档）、`e4088a4`（#87 S6-1，D100）、`7c9581d`（#88 docs）、
  `be0b4f0`（#85 开火键）、`83b8e73`（#86 docs）、`cd7df8a`（#82 D99 记录收尾）、
  `efe8bee`（#81 S4-4b-2b）、`a746c40`（#78 S5-3，D97）、`49ef4b7`（#79 S4-4b-2a，D98）；
  当时 main 计数 = 395 单测 / 47 类、`All 266 required tests passed`
  （#90 在 `30fc93c` 实测；CI 5/5；#91 仅改 `DECISIONS.md` 与 `handoffs/program/*`）。
- 上一轮基线（保留作历史）：`main` = **`efe8bee`**（#81 S4-4b-2b，D99）；355 单测 / 242 GameTest。
- 上一轮基线（保留作历史）：`main` = **`122e4bb`**（S5-2 closeout #77），其下 `05df83c`
  （#76 S5-2，D96）；326 单测 / 39 类、233 GameTest。
- 上一轮基线（保留作历史）：`main` = **`e237281`**（`docs: record D95 for the noise target fix and correct the SHA counters
  (#74)`，只改 `DECISIONS.md` + `handoffs/program/*`）。其下 **`5ab0d74`**（**#73 S5 目标侧修正**，
  squash，D95；**产品代码只有 `NoiseBus.java` + `NoiseGameTest.java` 两个文件**）、
  `010b7a4`（#72 S5-1 记录收尾）、`1ca95b1`（**#69 S5-1 噪音事件模型**，squash；feature head
  `9a8da8a`）。更早：`8fae734`（**#71 D91 测试补强记录**，
  只改 `handoffs/`）、`661c160`（**#70 D91 test-only 补强**，`SliceGameTest` +57/−2、不加用例）、
  `3290503`（#68；**只改文档**：`DECISIONS.md` 的 D80 残余措辞 + `handoffs/`，含 review 组文件，
  **无产品代码**）、`f4e9636`（**#67 D91 战斗背包槽位写计数**，squash）、
  `8867214`（#66 handoffs 同步）、`3108e57`（**#65 S4-4b-1 C2S 意图 + 服务端自解析**，squash，D93）、
  `087e4a0`（#64 拒绝非默认组件配件，D92 修订一）、`39bcc65`（#63 handoffs 同步）、
  `edd6cac`（**#61 S4-4a 配件物品 + 服务端安装/卸下**，squash，D92）、
  `42ab068`（#62 D92 记录）、`0a387cb`（#60 只改 `.commandcode/agents/`）、`006ab67`（#53 文档）、
  `cee689f`（#59 记录收尾）、`1c1e00b`（#58 D90 记录）、`563f3f8`（#57 数字键守卫 squash）、
  `b3c53dc`（#56 S4 数据/效果），再往下是 #54/#47/#42/#49–#52/#39/#41/#44/#46。
- **上一轮 main**（`1ca95b1` / `5ab0d74`）基线计数：`build` **319 单测 / 38 类**（37 类 + `NoiseModelTest`）、
  `runGameTest` **`All 229 required tests passed`**
  （#61 的 275+3 / 190+10，#64 的 +0/+4，#65 的 +14/+10，#67 的 +12/+7，#69 的 +15/+6，
  #73 的 +0/+2；#70 改的是既有 3 条用例、#71/#72/#74 只改文档，三者都不改计数）。
  **产品代码含 #64、#65、#67、#69 与 #73**；`8867214`/`3290503`/`010b7a4`/`e237281` 只改文档，
  `661c160` 只改测试。
- **计数与 SHA 的对应（别混用；这是本轮修正的一处记录错误）**：
  - **304 单测 / 221 GameTest** = #70 自己的 head **`440a554`**（合入为 `661c160`）——**#69 之前**的
    基线，也是 D91 当时的计数。旧记录曾把这一行写成 319/227，是把后来的 S5-1 计数套到了 #70 上。
  - **319 单测 / 227 GameTest** = S5-1 落地后的组合基线：feature head **`9a8da8a`**，合入 main
    **`1ca95b1`**；docs 基线 **`010b7a4`** 上仍是这两个数。
  - **319 单测 / 229 GameTest** = #73 在 **`fcf42e3`** 上的实测值（= 上一条的 319/227 +
    `NoiseGameTest` 2 条；本条不加单测）。#73 的最终 head 是 `3f4bd4d`（只清理夹具/注释），
    229 没有在它上面复跑；**#73 已以 `5ab0d74` 合入 main，所以 main 现在是 319/229**。
  - **326 单测 / 233 GameTest** = **#76（S5-2）** 在 head **`80f0675`** 上实测（= main 的 319/229 +
    7 单测 + 4 GameTest）；head 的 `f363165` 只是 docs-only 提交，未在它上面复跑。
- S5 状态：**S5-1（噪音事件模型 + 可插拔 `NoiseModel`，D94）已合入 main `1ca95b1`**
  （feature head `9a8da8a`，分支 `feat/20261213-s5-noise-model` / `.wt/s5-noise`，基线 `3290503`）；
  该分支上 `build` **319 单测 / 38 类**、`runGameTest` **All 227 required tests passed**。
  S5-1 的「AI 目标响应」当时是空的（`g2_infected` 标签没有任何实体匹配，事件/快照是真的、
  **目标响应是零**），由 **D95 修正并已随 #73 合入 main `5ab0d74`**：
  `mob instanceof NecromorphMob` + `Necromorphs::canAttack`，规则（方盒 `40×20×40`、离怪最近）逐位不变。
  **S5-2（本条记录）接上了 Creeper 引信爆炸与事件历史**，并关闭了换弹消音器这条 DEFERRED，
  见 **D96 / PR #76**（Draft）。S5 仍未做的只有**噪音可视化/HUD**（已交云端工作组，PR #75）
  与**玩法平衡**（等 S6 听觉状态机）。
- S4 状态：S4-1/S4-2/S4-3 在 main（D89）；**S4-4a（D92）与其修订一（D92 rev1）已合入**
  （`edd6cac` / `087e4a0`）；**S4-4b-1（C2S 意图层，D93）已合入 `3108e57`**；
  **D80 的同 tick 槽位缺口已由 D91 实现并合入（#67，`f4e9636`）**；D91 只覆盖已挂钩的
  `Inventory` 写入口，残余见其正文；普通玩家入口仍未开放。
  **S4-4b-2a 安装界面/键位（#79，D98）与 2b 开发期补给（#81，D99）已合入**，但都只在
  显式 `-Dg2xmc.attachments=true` + GAMEMASTER 下可用；正式配方/掉落/商店仍未做，
  普通玩家入口仍未开放。
- JDK 25：由操作者设置 `JAVA_HOME` 指向本机 JDK 25；文档不写死安装路径。
  本机 `JAVA_HOME` 默认可能仍指向 JDK 21，跑 Gradle 前显式改成 JDK 25。
- 网络：Maven 用 Aliyun 镜像。本机 `git push` 正常；**`gh` 在 GraphQL/REST 都可能 TLS 握手超时**
  （本轮 `gh pr create` 与 `gh api` 均超时）。兜底：PowerShell `Invoke-RestMethod` 走 REST
  `https://api.github.com/repos/SweetDumplingPorridge/g2xmc/pulls`，token 用
  `git credential fill` 读取（不打印）；`curl.exe https://api.github.com/rate_limit` 可用来确认连通。
  文档不写死代理。
- 只跑 `runClient` / `runServer` / `runGameTest`，不启动用户真实 Minecraft。

## 开放 PR / 分支

| PR | 分支 / worktree | tip | 状态 |
| --- | --- | --- | --- |
| **#247** | `fix/20261220-food-candidate-removal-fields` / `.wt/s08-food-candidate-removal-fields` | `492a4b0` → main `e01047d` | **已合入**（squash）；**D172**：按#118 Owner要求分离 `Candidate.itemIndexState` 与 `itemIndex`（item_index_2 写入方=EQ_index）；新增 state668/key101/202 移除第二行保第一行测试；D171加eq_0015同品质负对照；不接网络/背包/UI；**437单测/48类、346 GameTest**；真实槽位/堆叠/消耗/丢物 NOT RUN |
| **#245** | `test/20261220-excluded-special-catalogue-evidence` / `.wt/s08-excluded-special-catalogue` | `861044c` → main `a3c9896` | **已合入**（squash）；**D171**：8个特殊排除 item_index 均对应正式catalogue `eq_XXXX` 装备 source_row/quality6（原equipment rarity NewEnumerator7）；11个S08食物id与装备目录无碰撞；仅新增GameTest第3条（+1）；**437单测/48类、345 GameTest**；运行 NOT RUN |
| **#243** | `feat/20261220-food-backpack-removal` / `.wt/s08-food-backpack-removal` | `25a7838` → main `8521165` | **已合入**（squash）；**D170**：解码 `LOCO_remove_EQ_from_backpack`（Export2535）首个 item_index 匹配 `Array_Remove` 整行+后续保存/索引/UI侧效应；扩展只读 `removeFirstByItemIndex`/`RemovalResult` + GameTest第2条（+1）；不接背包/存档/UI；**437单测/48类、344 GameTest**；真实移除/堆叠/保存/运行 NOT RUN |
| **#241** | `fix/20261220-food-use-preview-local-gate` / `.wt/s08-food-use-preview-local-gate` | `57fc6a3` → main `40bb725` | **已合入**（squash）；**D169**：D168 P3修正：`FoodUsePreview` 非本地受控在选择前直接返回不消费/heal0/percent0；前置输入校验+Preview构造约束+断言；不接玩法/资源/物品/UI；**437单测/48类、343 GameTest**；运行 NOT RUN |
| **#239** | `feat/20261220-food-use-preview` / `.wt/s08-food-use-preview` | `ac44126` → main `4a15093` | **已合入**（squash）；**D168**：只读 `FoodUsePreview` 组合D167选择→D162量→D163门禁/夹取→D164百分比；GameTest新1条（+1）；无新证据/不接背包/物品/UI/HP/资源；**437单测/48类、343 GameTest**；真实顺序/消耗/物品/掉落 NOT RUN |
| **#237** | `feat/20261220-food-backpack-selection` / `.wt/s08-food-backpack-selection` | `b93e5ac` → main `3a0b4f9` | **已合入**（squash）；**D167**：解码 `item_use_and_destroy_food` 食物候选过滤（main1/use1且不在特殊排除表[40,168,197,216,225,256,266,625]）；新增只读 `FoodBackpackSelection` + GameTest（fabric.mod.json，+1）；不接背包/物品/UI；**437单测/48类、342 GameTest**；真实消耗/物品/掉落/运行 NOT RUN |
| **#235** | `test/20261220-s08-food-heal-percent-hardening` / `.wt/s08-food-heal-percent-hardening` | `b201ca0` → main `2430e1c` | **已合入**（squash）；**D166**：测试硬化：`displayPercent` NaN/±Inf 与 `formatTypeText(null)` 拒绝断言；无生产/资源/客户端变化；**437 单测/48类、341 GameTest**；运行 NOT RUN |
| **#233** | `fix/20261220-s08-food-heal-percent-fidelity` / `.wt/s08-food-heal-percent-fidelity` | `d18bfa5` → main `80f9991` | **已合入**（squash）；**D165**：D164 P3修正：`displayPercent` 改用无 FClamp 的 `rawFraction`，`amount` 保持 `[0,10000]`；补负/大加成分歧回归；不接玩法/控件/物品/资源；**437单测/48类、341 GameTest、Python38**；运行 NOT RUN |
| **#231** | `feat/20261220-s08-food-heal-percent` / `.wt/s08-food-heal-percent` | `20d698e` → main `1f1e50d` | **已合入**（squash）；**D164**：解码 `UI_item_hovered.update_block_4` + 枚举定义，S08食物主/使用ordinal1走 `{X}`→`Round(100×比例)+"%"` 分支；扩展只读 `S08FoodHeal.displayPercent`/`formatTypeText` + GameTest第3条，更新资源note；不接控件/物品/玩法；**437单测/48类、341 GameTest、Python38**；真实渲染/其他分支/运行时 NOT RUN |
| **#229** | `feat/20261220-s08-food-heal-apply` / `.wt/s08-food-heal-apply` | `73028a0` → main `061d864` | **已合入**（squash）；**D163**：解码 `reset_HP_step`（入口533120/块20434–20454）食物调用门禁与 `clamp(HP_current+amount,0,HP_max)`；扩展只读 `S08FoodHeal.applyFoodHeal` + GameTest 第2条（+1）；不接玩法；**437 单测/48类、340 GameTest**；真实网络/OFL/冷却/物品/运行时 NOT RUN |
| **#227** | `feat/20261220-s08-food-heal-formula` / `.wt/s08-food-heal-formula` | `2316482` → main `a44a489` | **已合入**（squash）；**D162**：解码 `use_food_self`（入口718758/块27019–27033）食物HP恢复公式，新增只读未接线 `S08FoodHeal` 原型 + GameTest（fabric.mod.json 注册，+1条）；不接玩法；**437 单测/48类、339 GameTest**；真实HP_max/变量单位/`{X}`/运行时/掉落 NOT RUN |
| **#225** | `data/20261220-s08-food-metadata` / `.wt/d161-s08-food-metadata` | `9489ff8` → main `235943e` | **已合入**（squash）；**D161**：`s08_food_table.json` 11行补 `type_text`/`flavour`/`icon`，保留字面 `{X}` 占位符，严格校验；不解释营养/效果/映射、不接生产；**437 单测/48类、338 GameTest、Python 38 tests**；`{X}`来源/营养/物品注册 NOT RUN |
| **#223** | `test/20261220-s08-default-service-consequence` / `.wt/s08-default-service-consequence` | `6de51f8` → main `51ed9d7` | **已合入**（squash）；**D160**：fresh未set附件 default1/ready 经 Service 在level3首次预览即正式候选并清2→7杀到9→第8杀arm→下一杀候选；补 restored(-1)/0 与 javadoc；不接生产/掉落；**437 单测/48类、338 GameTest**；运行 NOT RUN |
| **#221** | `fix/20261220-s08-talent-default-one` / `.wt/s08-talent-default-one` | `5c26a78` → main `8b6d54b` | **已合入**（squash）；**D159**：`Profiles.S08_FOOD_TALENT` 初始/回退改为 `S08FoodTalent.originalDefault()`（cache1/就绪，对齐原作CDO默认1），核心零态构造保留夹具；不接生产/掉落；**437 单测 / 48 类、337 GameTest**；重登/切角色/掉落 NOT RUN |
| **#219** | `feat/20261220-s08-save-default-one` / `.wt/s08-save-default-one` | `bcc4e9e` → main `5d96d2e` | **已合入**（squash）；**D158**：原作pak `GG_save_D` CDO 六槽S8默认均1；未接线 `S08CharacterCounts` 默认0→原作1/就绪并更新隔离/部分解码/观察值回归；不接 Profiles/生产/掉落；**437 单测 / 48 类、336 GameTest**；重登/切角色/掉落 NOT RUN |
| **#217** | `tools/20261220-s08-save-scanner` / `.wt/s08-save-scanner` | `8fedee1` → main `d164d74` | **已合入**（squash）；**D157**：新增只读GVAS S08存档扫描器 `scan_s8_saves.py` + 合成帧Python 2 tests；本地复现5148总.sav/2039 GG/707 GG含S8/唯一AYA值696,6,5,1（含1份其他路径），无1/其他角色字段；不提交存档/不接生产；**437 单测 / 48 类、336 GameTest、Python 38 tests**；运行对照 UNVERIFIED |
| **#215** | `test/20261219-s08-save-evidence` / `.wt/s08-save-evidence` | `689c1e6` → main `17a4f58` | **已合入**（squash）；**D156**：本地2039份GG_save_D夹具扫描：707含S8全为 `S8_kill_count_AYA` 值4/5/7/8、无1/其他角色字段；补4/5/7/8 codec读回仍未就绪回归；重登/切角色 UNVERIFIED；**437 单测 / 48 类、336 GameTest**；生产掉落 NOT RUN |
| **#213** | `feat/20261219-s08-character-slots` / `.wt/s08-character-slots` | `0ecc1aa` → main `834e473` | **已合入**（squash）；**D155**：按 #118 新要求加未接线六角色 S08 槽位形状原型 `S08CharacterCounts`；显式测试 cache1首次杀/武装哨兵编码相同读回皆ready；不接 Profiles/生产/掉落；**437 单测 / 48 类、335 GameTest**；原作真实存档重登/切角色/掉落 NOT RUN（未验证保留） |
| **#211** | `test/20261219-layout-and-numeric-boundaries` / `.wt/layout-and-numeric-boundaries` | `6ce7319` → main `64a064d` | **已合入**（squash）；**D154**：测试硬化：pitch23 宽度345/352/353行数/bar避让 + S08 numeric()契约（数字/+0接受，bool/非有限拒绝）；无生产/资源变化；**437 单测 / 48 类、334 GameTest、Python 36 tests**；真实渲染/S08物品 NOT RUN |
| **#209** | `feat/20261219-s08-death-order-preview` / `.wt/s08-death-order-preview` | `e27c6a4` → main `324cb51` | **已合入**（squash）；**D153**：S08 死亡顺序预览（`LT_loot_update`先于计杀）：阈值击只武装下一杀、下一杀返回候选后清就绪回2；不生成物品/不接生产；`S08FoodDeathOrderGameTest` 1 条；**437 单测 / 48 类、333 GameTest**；真实掉落/物品/客户端 NOT RUN |
| **#207** | `fix/20261219-s08-metadata-review-followups` / `.wt/s08-metadata-review-followups` | `86f39cd` → main `f0eb770` | **已合入**（squash）；**D152**：S08 元数据审核 P3 收尾：生成器拒 bool 当数值、Python 源值回归独立解码换算、javadoc补齐、移除恒真667自检；无资源/玩法变化；**437 单测 / 48 类、332 GameTest、Python 35 tests**；营养/效果/物品/掉落/客户端 NOT RUN |
| **#205** | `feat/20261219-s08-food-metadata` / `.wt/s08-food-metadata` | `efaefb3` → main `cb99669` | **已合入**（squash）；**D151**：S08 正式食物表补齐解码 `rarity_enum/price_money/price_bullet` 并严格源/加载校验（668 rarity4/30/0、672 rarity3/30）；不定义营养/效果/物品/掉落；**437 单测 / 48 类、332 GameTest、Python 35 tests**；营养/效果/物品/掉落/客户端 NOT RUN |
| **#203** | `feat/20261219-price-bases-candidate` / `.wt/price-bases-candidate` | `40b8eeb` → main `819579a` | **已合入**（squash）；**D150**：六档原始价格基数落成正式资源 + 只读回收候选中点（144=340.2/2=37.8/771=450/395缺席）；`FormalPriceBases` + `RecycleMidpoint` + GameTest 1 条 + Python 2 条；**437 单测 / 48 类、332 GameTest、Python 35 tests**；正式整数产出/舍入/机器/物品 NOT RUN |
| **#201** | `feat/20261219-s08-talent-service` / `.wt/s08-talent-service` | `395055e` → main `8f0937f` | **已合入**（squash）；**D149**：`S08FoodService` 按活动角色 `survival_008` 等级组合 S08 计数/阈值/就绪/选择（等级>0 代理 S8_on）；不接真实击杀/掉落/物品；`S08FoodServiceGameTest` 1 条；**437 单测 / 48 类、331 GameTest**；击杀/掉落/物品/独立S8_on/客户端 NOT RUN |
| **#199** | `fix/20261219-backpack-eating-bar-layout` / `.wt/backpack-eating-bar-layout` | `ac6d882` → main `0eb136a` | **已合入**（squash）；**D148**：按 #120 381×180 目标修紧凑侧栏列表遮进食进度条（rows 5→4、bottom109≤bar123），336×168 对照保持3/95≤107；`BackpackLayout` 移 common + `BackpackCompactLayoutGameTest` 1 条；**437 单测 / 48 类、330 GameTest**；真实客户端渲染 NOT RUN |
| **#197** | `feat/20261219-s08-food-drop` / `.wt/s08-food-drop` | `2ed361c` → main `e47fe98` | **已合入**（squash）；**D147**：按原作 `check_S_8_EX_food_drop` 静态规则实现 S08 掉落资格 + 含端点 0..10 固定种子选择原型（正式 11 食物表，返回 global id）；不清就绪、不改状态、不生成物品/不接生产；`S08FoodDropGameTest` 1 条；**437 单测 / 48 类、329 GameTest**；真实掉落/RNG 对齐/物品/客户端 NOT RUN |
| **#195** | `feat/20261219-s08-food-list` / `.wt/s08-food-list` | `5a591c7` → main `ed718cc` | **已合入**（squash）；**D146**：S08 原始 11 食物候选清单落成正式只读资源（从解码 use 校验，无667），`FormalS08FoodTable` 严格加载/畸形拒绝；不定义营养/效果/物品注册/随机算法/掉落接线；`FormalS08FoodTableGameTest` 1 条 + `test_s08_food_table.py` 2 条；**437 单测 / 48 类、328 GameTest**；物品/掉落/客户端 NOT RUN |
| **#193** | `feat/20261219-s08-food-pity-state` / `.wt/s08-food-pity-state` | `1019764` → main `7f3274a` | **已合入**（squash）；**D145**：按 v1.0.52 静态证据实现 S08 基础求生训练计数状态（30/20/10、就绪写 1、下一次击杀从 2 起算）与玩家持久化附件；不接击杀/食物掉落/物品/客户端；`S08FoodTalentGameTest` 1 条；**437 单测 / 48 类、327 GameTest**；击杀/掉落/食物/实机 NOT RUN |
| **#191** | `feat/20261219-recycle-source-alignment` / `.wt/recycle-source-alignment` | `3810414` → main `c1f0bb1` | **已合入**（squash）；**D144**：装备回收行保留原始 `quality_enum`；`FormalRecycleTable` 严格要求；Python 源值对齐测试核对 666 装备中点（144/2/395、杂物 771）；资源增字段；**437 单测 / 48 类、326 GameTest、recycle 4 tests**；正式产出/取整/注册/客户端 NOT RUN |
| **#189** | `feat/20261219-kit-recycle-fixture` / `.wt/kit-recycle-fixture` | `9d70dbe` → main `0704227` | **已合入**（squash）；**D143**：`/g2 kit` 增 `AMMO_RECYCLABLE x3 + RecycleAmount(5)` 测试夹具与未标记 `JUNK_VALUABLE x2` 零对照；`G2KitGameTest` 扩断言；**437 单测 / 48 类、326 GameTest**；真实命令/客户端/正式物品/定价 NOT RUN |
| **#187** | `fix/20261219-quality-review-followups` / `.wt/quality-review-followups` | `87e7704` → main `5287d14` | **已合入**（squash）；**D142**：品质权重加载器精确整数/类型校验与额外畸形拒绝；`QualityLootRoll` 重复栈组件/空栈拒绝测试；`G2KitGameTest` 三件无 affix 显式断言；无资源/玩法变化；**437 单测 / 48 类、326 GameTest**；生产/客户端 NOT RUN |
| **#185** | `feat/20261219-quality-loot-roll` / `.wt/quality-loot-roll` | `154e857` → main `02250f9` | **已合入**（squash）；**D141**：`QualityLootRoll` 将固定种子掉落表与正式品质权重串联，给掉落栈写 `EquipmentQuality` 组件（派生确定性品质流）；不接生产掉落/保底/cohort/物品生成；`QualityLootRollGameTest` 1 条；**437 单测 / 48 类、326 GameTest**；生产/客户端 NOT RUN |
| **#183** | `feat/20261219-quality-colors-kit` / `.wt/quality-colors-kit` | `4c3413dc` → main `2df01b7` | **已合入**（squash）；**D140**：`EquipmentQuality` 接入解码六档 RGB，客户端品质提示着色；`/g2 kit` 抽 `grantKit` 给四件锚点写 GOOD 品质（外套保留 VIT+2）；颜色断言 + `G2KitGameTest` 1 条；**437 单测 / 48 类、325 GameTest**；真实客户端渲染/命令链路/其余 662 件/普通入口 NOT RUN |
| **#181** | `test/20261219-disassembly-hopper-recovery` / `.wt/disassembly-hopper-recovery` | `d41d8c4` → main `0b68ef5` | **已合入**（squash）；**D139**：测试专用；真实漏斗送入机器后经生产菜单+机器账本拆解/重放不双计；机器被破坏时 pending 清理且不吞掉落栈；`DisassemblyMenuGameTest` 7 条；**437 单测 / 48 类、324 GameTest**；真实客户端/重启/515 物品/定价 NOT RUN |
| **#179** | `feat/20261219-formal-quality-weights` / `.wt/formal-quality-weights` | `83b7d3d` → main `c7c5ae1` | **已合入**（squash）；**D138**：`gen_quality_weights.py` + `quality_weights.json`（解码 6 档原始品质权重）+ `FormalQualityWeights` 严格解析/固定种子 `roll(seed)` 原型；不接掉落/保底/门控/物品生成；`FormalQualityWeightsGameTest` 1 条 + Python 2 条；**437 单测 / 48 类、322 GameTest**；掉率/品质门控/物品生成/保底/客户端 NOT RUN |
| **#177** | `fix/20261219-formal-recycle-hardening` / `.wt/formal-recycle-hardening` | `24e85a6` → main `a8d2f5b` | **已合入**（squash）；**D137**：收紧 `FormalRecycleTable`（section 白名单、字段/catalogue_id 规则、缺失字段可读报错、counts/total_rows 校验、移除恒真 `recyclable()`）与 `gen_recycle_table.py`（严格数值/1516 行/catalogue 校验）；资源不变；新增解析拒绝 GameTest + 3 条 Python 回归；**437 单测 / 48 类、321 GameTest、Python 3 tests**；未取整/注册/组件/生产/客户端 NOT RUN |
| **#175** | `feat/20261219-formal-recycle-table` / `.wt/formal-recycle-table` | `7162673` → main `4da8ab8` | **已合入**（squash）；**D136**：`gen_recycle_table.py` 生成 `recycle_table.json`（515 条非零原始字段：304 装备 `bullet_rate`、0 use、173 杂物/38 强化 `price_bullet` / 1516 行），`FormalRecycleTable` 严格加载校验，与夹具分离；不取整/不注册/不写组件/不接机器；`FormalRecycleTableGameTest` 1 条；**437 单测 / 48 类、320 GameTest**；取整/物品定义注册/组件/生产路径/客户端 NOT RUN |
| **#173** | `fix/20261219-backpack-narrow-pickup-feedback` / `.wt/backpack-narrow-pickup-feedback` | `a499b07` → main `bc96428` | **已合入**（squash）；**D135**：按 #120 评论 `7860379103`，`CombatBackpackScreen` 窄屏/紧凑布局复用 `pickup.*` 结果提示（展开列表底部 11px 状态条，按预留高度重算行数通常少 1；折叠/空列表动作状态行 60 tick；满包警告色），无服务端/协议/键位改动；新增满包 `INVENTORY_FULL` 不移动掉落 GameTest；**437 单测 / 48 类、319 GameTest**；真实客户端/窄屏渲染/网络/多人 NOT RUN |
| **#171** | `fix/20261219-remove-invented-drop-pity` / `.wt/remove-invented-drop-pity` | `2894e32` → main `61f409c` | **已合入**（squash）；**D134**：按 #118 Owner 新裁决（保底完全按原作、不自创）及 v1.0.52 只读调查（评论 `7863635760`：装备/敌人/宝箱/商店/任务均确认无次数保底，唯一 S08 食物天赋另计），移除 D133 `NecromorphLoot.onDeath` 自创 `LootPity` 计数写入；`LootPity`/`PityLoot` 保留为未接线原型并标注非正式；`LootPityGameTest` 3 条断言空附件不新建、预置计数不累加/不清除；**437 单测 / 48 类、318 GameTest**；S08/1.0.54/实机 NOT RUN |
| **#169** | `feat/20261219-pity-drop-wire` / `.wt/pity-drop-wire` | `c863356` → main `4012897` | **已合入**（squash）；**D133**：`NecromorphLoot.onDeath` 对 credited player 按本次掉落 0/非 0 记录 `Profiles.pity(killer)` 的 `necromorph_loot` miss 或清零，无击杀者不写；不改掉落/科技点，不设阈值/保底/配置；`LootPityGameTest` 3 条（固定种子 0/4192 走真实 `onDeath`）；**437 单测 / 48 类、318 GameTest**；阈值/保底内容/配置/真实生物与玩家/重启/客户端 NOT RUN |
| **#167** | `feat/20261219-pity-loot-integration` / `.wt/pity-loot-integration` | `b1cf4cf` → main `25e7915` | **已合入**（squash）；**D132**：`PityLoot` 调用方规则（表 ID/阈值/保底表/命中判定）串联 `SeededLootTable` 与 `LootPity`；未达阈值普通表+miss，达阈值下一次只滚保底表一次并清零，命中清零；`LootPityGameTest` 2 条；**437 单测 / 48 类、317 GameTest**；生产掉落/阈值/保底定义/配置/客户端 NOT RUN |
| **#165** | `feat/20261219-disassembly-menu-hardening` / `.wt/disassembly-menu-hardening` | `0a1e9dd` → main `5714307` | **已合入**（squash）；**D131**：`DisassemblyScreen` 去掉 selected/高亮，按钮与 Enter 固定发 `disassembleRequest(0)`（服务端按机器顺序处理）；测试扩至机器槽位 35、`EMPTY/NO_RECYCLE` 无账本项、内容变更清 pending、余额满保留 pending 重试；**437 单测 / 48 类、316 GameTest**；真实客户端/重启/515 物品定义/定价 NOT RUN |
| **#163** | `feat/20261219-disassembly-menu-container` / `.wt/disassembly-menu-container` | `a77f1e0` → main `eb48b8f` | **已合入**（squash）；**D130**：机器容器 9→36（复用 36 槽屏幕）；`DisassemblyLedger.Pending` 向后兼容 `source`/`machine_pos`；`Disassembly.prepareMachine/commitMachine/dismantleOnceMachine` 按 0..35 跳过空/0、首件非零配置产出、忽略选中槽、溢出整笔拒绝、机器缺失/变更清 pending；`DisassemblyMenu` 绑定机器容器（客户端 dummy 同步），块交互传机器；`EMPTY/NO_RECYCLE` 状态+文案；D123/D128/D129 测试适配机器夹具+新增恢复/顺序测试；**437 单测 / 48 类、314 GameTest**；真实客户端/重启/515 行物品定义/定价 NOT RUN |
| **#161** | `feat/20261219-disassembly-machine-container` / `.wt/disassembly-machine-container` | `76ff68d` → main `a3b9a35` | **已合入**（squash）；**D129**：`RecycleAmount` 组件（`g2xmc:recycle_amount` persistent+sync，负值拒绝）+ `DisassemblyMachineBlockEntity`（9 格自定 `WorldlyContainer`，槽位 0..8 跳过空/0，首件非零按配置给 scrap，余额溢出整笔拒绝、不扣物；save/load；支持漏斗送入、外部抽取未定义）；D123 菜单/5 scrap 夹具不变；GameTest 6 条（含禁止漏斗抽取/破坏掉落）；**437 单测 / 48 类、313 GameTest**；正式 515 行物品定义映射/菜单接线/外部抽取/实机 NOT RUN |
| **#159** | `feat/20261219-disassembly-block-gate` / `.wt/disassembly-block-gate` | `fba71dd` → main `0eac04c` | **已合入**（squash）；**D128**：`DisassemblyMachineBlock` 门禁接共享 `G2Permissions.admin`；新增 `DisassemblyMachineGameTest` 2 条（真实 `setBlock` + `BlockState.useWithoutItem`：非管理员拒绝不开菜单；GameTestServer 显式 GAMEMASTER op 后 `SUCCESS_SERVER` 开真实菜单；两玩家菜单/账本隔离且重放不串账）；无定价/普通入口改动；**437 单测 / 48 类、307 GameTest**；真实专服/客户端/重启 NOT RUN |
| **#157** | `feat/20261219-backpack-narrow-nearby` / `.wt/backpack-narrow-nearby` | `9184f80` → main `6957e7f` | **已合入**（squash）；**D127**：`CombatBackpackScreen` 窄屏（`x<116`）标题栏折叠按钮 + 背包内紧凑附近列表（侧栏/全宽覆盖，18px 行，最多 5，复用同一 `pickup(UUID)`），宽屏左栏不变；无新键位/服务端/普通态变化；新增 `closingOnlyTheBackpackRestoresAutoPickupWhileStillInCombat` 独立“只关包、不退战”回归；GameTest 1 条；**437 单测 / 48 类、305 GameTest**；真实窄屏/缩放/点击/网络 NOT RUN |
| **#155** | `feat/20261218-loot-pity` / `.wt/loot-pity` | `e38e228` → main `aeade21` | **已合入**（squash）；**D126**：P4 玩家隔离持久化连续未中计数 `LootPity`（`misses`/`recordMiss`/`recordHit`/`reset`/`guaranteeDue`，表上限 64，count codec >=1）+ `Profiles.LOOT_PITY` persistent+copyOnDeath；阈值/命中语义留调用方；无默认阈值/全局状态/生产掉落接线；`SeededLootTable` 滚动不变；GameTest 1 条；**437 单测 / 48 类、304 GameTest**；真实存档重启/死亡/掉落/配置/客户端 NOT RUN |
| **#153** | `feat/20261218-set-four-piece` / `.wt/set-four-piece` | `9530dd5` → main `9be40f3` | **已合入**（squash）；**D125**：四件锚点装备（field 3 + lucky_charm）自定映射套装 1 的 4 件档；`EquipmentSetBonuses.TIER_4` 累计快照 crit +6%/移速 +7.5%/闪避 +10%（不叠加各档）、`dodgeChance`；`DamagePipeline` 并入 `DODGE_CHANCE_PERCENT` 后按 caps clamp；`StatRecompute` 指纹沿用；无新组件/网络/界面；GameTest 1 条；**437 单测 / 48 类、303 GameTest**；其余 74 套/正式归属/比例确认/真实客户端 NOT RUN |
| **#151** | `feat/20261218-backpack-pickup-ui` / `.wt/backpack-pickup-ui` | `9ebc558` → main `ecf119e` | **已合入**（squash）；**D124**：战斗背包菜单视为手动路径；客户端左侧附近掉落物列表（4 格自定半径/最多 5 项）+ C2S `combat_backpack_pickup_v1` + `RequestBudget.PICKUP` + `pickupResponse`；无新键位/G 键；菜单打开关自动拾取、单击拾取、重放拒绝、关包退战恢复；**437 单测 / 48 类、302 GameTest**；真实客户端/网络/多人/UI NOT RUN |
| **#148** | `feat/20261218-disassembly-station` / `.wt/disassembly-station` | `c63acda` → main `77e3141` | **已合入**（squash）；**D123**：P5 真实拆解机方块/只读菜单/C2S/客户端屏幕接 D122 账本；管理员门控、5 scrap/item 夹具、占位模型、`/g2 kit` 来源；重复请求 `REPLAYED`、溢出 `MAX-1` 拒绝/`MAX-5` 成功；token 改为每次随机正 long 避免重启与旧回执重键；**437 单测 / 48 类、301 GameTest**；真实客户端/方块交互/世界重启/多人 NOT RUN |
| **#146** | `feat/20261218-disassembly-ledger` / `.wt/disassembly-ledger` | `b38856e` → main `bc58b50` | **已合入**（squash）；**D122**：P5 拆解持久化两阶段首片（玩家 attachment `pending`/`completed` 账本、CODEC 重启恢复、幂等 `REPLAYED`、登录 `recover`、溢出拒绝、按玩家隔离）；无方块/菜单/网络；**437 单测 / 48 类、299 GameTest**；真实世界存档/重启/菜单/UI NOT RUN |
| **#144** | `feat/20261218-manual-pickup` / `.wt/manual-pickup` | `f4239d8` → main `a6e6f27` | **已合入**（squash）；**D121**：战斗背包手动拾取服务端 API/附近列表（4 格自定半径）与 `ItemEntityMixin` 自动拾取门；仅在手动路径打开时取消 `playerTouch`；两人/满包/部分/关包/退战守恒；无新 C2S/UI/G 键；**437 单测 / 48 类、298 GameTest**；真实客户端/网络/UI NOT RUN |
| **#142** | `feat/20261218-attachment-whitelist` / `.wt/attachment-whitelist` | `bc6d9a5` → main `a2cd281` | **已合入**（squash）；**D120**：S4 现有消音器/瞄具服务端逐枪白名单（自定映射；camera/revolve 全拒绝、pistol_heavy 仅瞄具）；`AttachmentInstall` 先验后扣物并新增 `INCOMPATIBLE_GUN`；旧件仍可卸；不改效果/不接 109 行/来源仍为 `AttachmentSample`；**437 单测 / 48 类、297 GameTest**；真实来源/兼容表/客户端 NOT RUN |
| **#140** | `feat/20261218-seeded-loot-table` / `.wt/seeded-loot` | `6083ff3` → main `e60eebd` | **已合入**（squash）；**D119**：固定种子掉落表服务端首片（调用方表/权重/数量范围 + `roll(table, seed, rolls)` 纯函数；返回新堆栈归调用者；无全局/持久计数、无保底、不改 `NecromorphLoot`）；夹具固定 seed 验收；**437 单测 / 48 类、296 GameTest**；真实掉落/保底/重启持久计数 NOT RUN |
| **#138** | `feat/20261218-equipment-set-bonus` / `.wt/equipment-set` | `7300b0f` → main `e3947bd` | **已合入**（squash）；**D118**：P4 套装 2/3 件累计效果首片（field 三件→套装 1 自定映射；2 件暴击 +6%，3 件仍 +6% 另加移速 +7.5%，不叠档）；`g2xmc:equipment_set` + `EquipmentSetBonuses` + `CriticalHit`/`Characters`/`StatRecompute`；**437 单测 / 48 类、295 GameTest**；真实客户端/重登/4 件档/75 套 NOT RUN |
| **#136** | `fix/20261218-gametest-stability` / `.wt/test-stability` | `243bfd9` → main `e7336c6` | **已合入**（squash）；**D117**：hearing GameTest 夹具稳定化（清理残余生物 + 蜘蛛夹具隔离原版明亮随机清目标并前置断言）；**437 单测 / 48 类、294 GameTest 多次通过**；产品代码未改；转换偶发由 #134 另修 |
| **#132** | `feat/20261218-disassembly-overflow-guard` / `.wt/disassembly-overflow` | `f29a44f` → main `6a21c9f` | **已合入**（squash）；**D116**：拆解机余额溢出整笔拒绝；`Status.BALANCE_FULL` + `quote.scrap() > Long.MAX_VALUE - balance` 检查；`MAX-5` 成功、`MAX-1`/`MAX` 拒绝且不扣物；**437 单测 / 48 类、294 GameTest**；真实方块/菜单/持久化 NOT RUN |
| **#130** | `feat/20261218-vit-affix-slice` / `.wt/affix-slice` | `82b8960` → main `c9bd80d` | **已合入**（squash）；**D115**：P4 第二片单个 VIT 词条；`g2xmc:affix` 组件（1–16）+ `EffectiveStats` 合并 `vit` + `StatRecompute`；`/g2 kit` 给 `field_jacket` 加 `VIT +2`；客户端 tooltip 词条行；**437 单测 / 48 类、293 GameTest**；真实客户端/重登/多人 NOT RUN |
| **#128** | `feat/20261218-equipment-quality-slice` / `.wt/quality-slice` | `0914324` → main `bcf5268` | **已合入**（squash）；**D114**：P4 首片，`g2xmc:quality` 组件 + `EquipmentQuality` 6 档；仅 `/g2 kit` 固定来源给 `field_jacket`+`GOOD`；不改基础属性/价格/词条/掉落；客户端 tooltip 品质行；**437 单测 / 48 类、292 GameTest**；真实客户端画面/重登 NOT RUN |
| **#126** | `feat/20261218-disassembly-quote-slice` / `.wt/disassembly-slice` | `65a6a7b` → main `ca0bfc0` | **已合入**（squash）；**D113**：P5 首片拆解机服务端 `Disassembly` 报价/原子扣物/给 `scrap` 测试链路；无方块/菜单/命令/网络；夹具 `junk_valuable` + 5 scrap/item；非法/零产出不扣物；**437 单测 / 48 类、291 GameTest**；真实方块/菜单/持久化/并发 NOT RUN |
| **#124** | `feat/20261218-noise-hud-client` / `.wt/noise-hud` | `d66e3c7` → main `76db180` | **已合入**（squash）；**D112**：客户端只读噪音调试 HUD（复用 D97 `noise_hud_v1`，无 C2S/协议/世界标记）；`NoiseHudView` 本地 200 tick 过期/空窗口覆盖/切维度断线清空；`NoiseHudOverlay` 只读列表；**437 单测 / 48 类、290 GameTest**；真实客户端/画面/双客户端/专服 NOT RUN |
| **#121** | `feat/20261217-combat-downed-hunger-config` / `.wt/combat-downed` | `b4019d6` → main `b080edb` | **已合入**（squash）；**D111**：服务端配置 `combat.downed.floorHealth`/`slowAmount`、`combat.session.minHungerFraction`/`fullHunger` 4 值；默认取 `Downed`/`CombatSession` 常量；缺省/错类型/越界按 D101；**434 单测 / 47 类、290 GameTest**；实机/专服/多人/配置热改 NOT RUN |
| **#116** | `feat/20261217-combat-danger-zone-config` / `.wt/combat-danger` | `b5cf516` → main `99f6c7a` | **已合入**（squash）；**D110**：服务端配置 `combat.dangerZone`（telegraphTicks 30/defaultRadius 4.0/damage 4.0）；默认取 `DangerZones` 常量；缺省/错类型/越界按 D101；**430 单测 / 47 类、289 GameTest**；实机/专服/多人/配置热改 NOT RUN |
| **#114** | `feat/20261217-combat-melee-recoil-config` / `.wt/combat-melee` | `08e2d7b` → main `267ea77` | **已合入**（squash）；**D109**：服务端配置 `combat.melee`（reach 3.0/minFacing 0.5/staminaCost 10.0）+ `combat.recoil`（recoveryPerTick 0.65）；默认取 `QuickMelee`/`Recoil` 常量；缺省/错类型/越界按 D101；**426 单测 / 47 类、288 GameTest**；实机/专服/多人/配置热改 NOT RUN |
| **#112** | `feat/20261216-combat-damage-config` / `.wt/combat-damage` | `7cce693` → main `ffd570c` | **已合入**（squash）；**D108**：服务端配置 `combat.damage`（疼痛延迟 0.30 + 暴击/背刺 4 值）；默认取 `DamagePipeline`/`CriticalHit` 常量；缺省/错类型/越界按 D101；未使用的 `SPRINT_COST_PER_SECOND` 未迁；**422 单测 / 47 类、287 GameTest**；实机/专服/多人/配置热改 NOT RUN |
| **#110** | `feat/20261216-combat-resources-config` / `.wt/combat-resources` | `2a5fbe9` → main `fe0cda1` | **已合入**（squash）；**D107**：服务端配置 `combat.resources` 12 个已消费参数（耐力/护盾/疼痛）；默认取 `CombatResources` 常量；缺省/错类型/越界按 D101；未使用的 `SPRINT_COST_PER_SECOND` 与伤害/护甲常量未迁；**418 单测 / 47 类、286 GameTest**；实机/专服/多人/配置热改 NOT RUN |
| **#108** | `feat/20261216-combat-eating-backpack-config` / `.wt/combat-food` | `de34824` → main `e0b1e23` | **已合入**（squash）；**D106**：服务端配置 `combat.eating`（requestTtlTicks 200/1–1200）+ `combat.backpack`（sessionTicks 600/1–2400）2 值；默认取 `CombatEating`/`CombatBackpack` 常量；缺省/错类型/越界按 D101；`CombatResources`/伤害常量未迁；**414 单测 / 47 类、285 GameTest**；实机/专服/多人/配置热改 NOT RUN |
| **#106** | `feat/20261216-combat-aim-swap-config` / `.wt/combat-aim` | `b12b01b` → main `cbad77f` | **已合入**（squash）；**D105**：服务端配置 `combat.aim`（raiseTicks 4、stillSpeedSqr 0.0025）+ `combat.swap`（baseTicks 6）3 值；默认取 `AimState`/`WeaponSwap` 常量；缺省/错类型/越界按 D101；其余 combat 模块未迁；**410 单测 / 47 类、284 GameTest**；实机/专服/多人/配置热改 NOT RUN |
| **#104** | `feat/20261216-combat-roll-config` / `.wt/combat-roll` | `de6646d` → main `d49d7ef` | **已合入**（squash）；**D104**：服务端配置 `combat.roll` 5 值（无敌 8/6 tick、速度 1.2/1.55、冷却 20；范围 0–100/0–100/0–4/0–4/1–240）；默认来自 `CombatRoll` 常量；缺省/错类型/越界按 D101；其余 combat 模块未迁；**406 单测 / 47 类、283 GameTest**；反向验证 1 条；实机/专服/多人/配置热改 NOT RUN |
| **#102** | `feat/20261216-combat-config` / `.wt/combat-config` | `f8f2b58` → main `b774fb1` | **已合入**（squash）；**D103**：服务端配置 combat 模块（`downed`/`session`）5 个值迁移；默认值来自现有 public 常量、默认行为/玩法不变；缺省/错类型/越界处理；`apply` 日志含 combat 值、`reset` 自动恢复；其余 combat 模块未迁；**402 单测 / 47 类、282 GameTest**；3 条反向验证；实机/专服/多人/配置热改/外部路径 NOT RUN |
| **#97** | `feat/20261216-retaliation-priority` / `.wt/retaliation` | `3a24879` → main `d5ee5b2` | **已合入**（squash）；**S6-3 + D102**：受击反击优先于搜索/返回（Blacklist 式 LKP）；`ServerLivingEntityEvents.AFTER_DAMAGE`（`damageTaken > 0`、有效活体攻击者）→ 任意状态立即 `COMBAT`、target=attacker、LKP=attacker 位置、丢视线计时清零、清调查点/phase/视觉进度/重复线索、保留 `lastConsumedSequence` 与已有 anchor；`blocksTargetAcquisition` 非受击仍拒绝、命中路径先设 `COMBAT` 放行；D101 的 COMBAT 声音规则保持；不新增配置键/不改客户端/网络/渲染/依赖/版本/Mixin；**398 单测 / 47 类、`All 278 required tests passed`**；2 条反向验证精确失败（10 / 19 条）；实机/专服/多人/寻路/5 身体攻击/配置读写 NOT RUN |
| **#94** | `fix/20261215-enderman-hearing-target` / `.wt/enderman-hearing-target` | `e9df70d` → main `9b5c9df` | **已合入**（squash）；**D101 修订四（#93 审核评论 7742432482 P2-A + P3 #3）**：`SUSPICIOUS`/`SEARCHING`/`RETURN` 期间 `setTarget` 拒绝非视觉目标（`Necromorphs.blocksTargetAcquisition` + 5 身体覆盖 `setTarget`，无 Mixin/反射），封住末影人 `EndermanLookForPlayerGoal` 无 timestamp 重取与 5 身体 `SEARCHING` 受击假状态；`CALM` 对视/反击保留；弱视觉先设 `COMBAT` 再 `setTarget` 所以放行；`SEARCHING` 受击口径=**抑制不切 COMBAT**（**已被 D102 取代**）；**396 单测 / 47 类、`All 272 required tests passed`**；1 条反向验证 2 条精确失败；不改默认值/客户端/网络/配置键；实机/专服/多人/寻路/5 身体 NOT RUN |
| **#93** | `fix/20261215-hearing-retaliation-priority` / `.wt/hearing-retaliation` | `694db1f` / `61afc1f` → main `cb53346` | **已合并**（squash）；**D101 修订三（PR #90 合并后复查 P2 跟进）**：已有追击目标（含 `HurtByTargetGoal` 反击 target）在升级声音下清 target→`SEARCHING`/导航声源；低响度单条保持 `CALM` 且不打断但入重复窗口；`HeardResult` 显式返回升级；`clearTargetForHearing` 同时停 running target goals（26.2 `TargetGoal#canContinueToUse` 重设缓存 target）；**396 单测 / 47 类、`All 269 required tests passed`**；2 条反向验证精确失败；不改默认值/客户端/网络/配置键；实机/专服/多人/寻路 NOT RUN |
| **#90** | `feat/20261215-s6-2-hearing-state` / `.wt/s6-2-hearing` | `30fc93c` → main `b9e87a3` | **已合入**（squash）；**S6-2 + D101（含修订一、修订二）**：听觉优先状态机 + `InvestigateNoiseGoal` + 服务端配置 `config/g2xmc-server.json`（`hearing`/`noise`）；`NoiseBus.emit` 删除最近玩家 `setTarget`（D95 被取代，盒保留）；**修订一**：只移除广域 `NearestAttackableTargetGoal`（保留反应目标）、弱视觉扩到 `LivingEntity`、COMBAT 按 UUID 解析非玩家目标、真实 `MeleeAttackGoal` 伤害 GameTest；**修订二**：DWELL 继续占用 `MOVE`/停寻路（真 GoalSelector 验证不被游荡抢占、RETURN 可离开），`lastAcceptedHearingTick` 显式同 tick 优先听觉仲裁（`confirmTicks=1` 两种优先级对照）；**395 单测 / 47 类、`All 266 required tests passed`**；修订二 3 条反向验证；实机/专服/多人/寻路/平衡 NOT RUN；`HURT` 噪音发射点待 owner |
| **#87** | `feat/20261215-s6-1-hearing-memory` / `.wt/s6-1-hearing` | `eaf4525` → main `e4088a4` | **已合入**（squash）；**S6-1 + D100**：`HearingMemory` 只读值 + `NoiseBus#lastHeard`（`WeakHashMap` 弱键）；在既有 40×20×40 盒内为每只尸变体记录，先记忆后转向，不改目标/AI/客户端；359 单测 / 247 GameTest；实机/多人/AI 行为变化 NOT RUN |
| **#81** | `feat/s4-dev-attachment-supply` | `c8d03c0` → main `efe8bee` | **已合入**（squash）；**S4-4b-2b + D99**：J 屏幕开发测试补给，独立 C2S `attachment_sample_v1`（单字节槽码、服务端选物品/数量/目标格）+ D98 门控 + D93 预算；355 单测 / 242 GameTest；仅开发测试，不是正式获取/经济；实机/专服/多人 NOT RUN |
| **#79** | `feat/s4-attachment-workbench` | `facb336` → main `49ef4b7` | **已合入**（squash）；**S4-4b-2a + D98**：J 背包手配件屏幕 + 可选 `attachment_access_v1`；330 单测 / 233 GameTest；仅 INVENTORY，不含 LOADOUT/2b；实机/画面/多人 NOT RUN |
| **#78** | `feat/20261214-s5-3-noise-snapshot` / `.wt/s5-3` | `fb88c27` → main `a746c40` | **已合入**（squash）；**S5-3 + D97**：只读 S2C 快照 `g2xmc:noise_hud_v1`（最近 8 条：kind/位置/半径/来源/维度/`sequence`/`gameTime`）+ 双门控（`-Dg2xmc.noiseHud=true` 且 GAMEMASTER，fail-closed）+ ≤1 包/20 tick 且仅变化时发 + 无接收器（只读是结构事实）；**353 单测 / 42 类，240 GameTest**；六条反向验证精确失败；客户端 UI/渲染 **不做**，实机/HUD 画面/多人/原版客户端 **NOT RUN** |
| **#76** | `feat/20261214-s5-2-noise-followups` / `.wt/s5-2` | `80f0675` → main `05df83c` | **已合入**（squash）；**S5-2 + D96**：Creeper 引信爆炸接噪音（`CreeperMixin` @ `Creeper#explodeCreeper` HEAD，common 配置，只对 `ServerLevel`+`NecromorphCreeper` 生效）+ `NoiseBus` 有界 32 条 FIFO 历史 + `/g2 noise history` + 换弹消音器口径收口；**326 单测 / 39 类，233 GameTest**（`80f0675` 实测）；三条反向验证精确失败；那之后 UI/可视化交给云端组（PR #75），其**服务端契约**由 #78（D97）补上 |
| **#74** | `docs/20261214-noise-targets` / `.wt/noise-targets-docs` | → main `e237281` | **已合入**（squash）；只改 `DECISIONS.md` + `handoffs/program/*`，**无产品代码/无测试改动** |
| **#73** | `fix/20261214-noise-targets` / `.wt/noise-targets` | `3f4bd4d` → main `5ab0d74` | **已合入**（squash）；**S5 目标侧补丁 + D95**（`NoiseBus` 的类型过滤改 `instanceof NecromorphMob`、最近玩家加 `Necromorphs::canAttack`）+ `NoiseGameTest` 2 条；**319 单测 / 229 GameTest**（在 `fcf42e3` 上实测且 CI 5/5；`3f4bd4d` 只清理夹具/注释、仍同 2 文件同 8 条 GameTest）；三条反向验证精确失败；实机/画面/多人/寻路 **NOT RUN**，球形听觉另立设计 |
| **#71** | `docs/20261214-d91-test-followup` / `.wt/d91-tests-docs` | `7f7ab01` → main `8fae734` | **已合并**（squash）；只改 `handoffs/program/{HANDOFF,PROMPT,TODO}.md`，**无产品代码/无测试改动** |
| **#70** | `test/20261214-d91-restore-assertions` / `.wt/d91-tests` | `440a554` → main `661c160` | **已合并**（squash）；test-only；D91 测试缺口——`removeItemNoUpdate`/`clearContent` 在**恢复前**断言版本已 +1，`pickSlot` 补「被交换槽版本确实变化」的正向断言；`SliceGameTest` +57/−2，**304 单测 / 221 GameTest**（**它自己的 head `440a554`**，当时 main 还没合 #69，改的是既有 3 条用例所以不加计数）；反向验证 3 条精确失败；CI 5/5（首次 `build` 挂在 GitHub 侧工件上传 `The server is busy.`，`Build and test` 本身成功，重跑该 job 后全绿）；不碰产品代码/注入点 |
| **#69** | `feat/20261213-s5-noise-model` / `.wt/s5-noise` | `9a8da8a` → main `1ca95b1` | **已合并**（squash）；**S5-1 + D94**：`NoiseEvent`（kind/位置/维度/来源/基础响度/乘数）+ 可插拔 `NoiseModel` + 默认 `WeightedNoiseModel`（占位数值逐位不变 + `EXPLOSION` 2.5 + 上限 128）+ 枪声/换弹/爆炸接入 + `/g2 noise` 打印快照；**319 单测 / 227 GameTest**；反向验证 3 条精确失败；换弹不受消音器 **DEFERRED**；Creeper 引信/实机/多人/画面 **NOT RUN** |
| **#67** | `feat/20261213-d91-slot-version` / `.wt/d91-slot` | `a4e9bd3` → main `f4e9636` | **已合并**（squash）；**D91**：D80 同 tick 槽位缺口——`CombatSlotVersions` 单调写计数 + `InventoryMixin` 10 注入点 + 7 GameTest；**304 单测 / 221 GameTest**；复审 P3 已修（`pickSlot`→TAIL、受损分支精确槽）；仅覆盖已挂钩入口，残余见 D91；普通入口未开 |
| **#66** | `docs/20261213-post-s4-4b1-sync` / `.wt/director` | `807662f` → main `8867214` | **已合入**（squash）；只改 handoffs（程序组记录 + 共享事实），**无产品代码** |
| **#65** | `feat/20261213-s4-attachment-net` / `.wt/s4-net` | `1901ba7` → main `3108e57` | **已合并**（squash）；S4-4b-1：两个 C2S 意图包（只带位置）+ 服务端自解析 + `-Dg2xmc.attachments` 与 GAMEMASTER 双门控 + `RequestBudget.Channel.ATTACHMENT` + overlay 反馈；**292 单测 / 214 GameTest**；反向验证 3 条精确失败；`DECISIONS.md` **D93** |
| **#64** | `fix/20261213-attachment-components` / `.wt/attach-components` | `9abfd02` → main `087e4a0` | **已合并**（squash）；S4-4a 修订一：`Outcome.MODIFIED_ATTACHMENT`，安装拒绝非默认组件配件且原栈不动，卸下仍给默认栈（**D92 修订一**）；278 单测 / 204 GameTest |
| **#61** | `feat/20261213-s4-attachment-items` / `.wt/s4-items` | `fd1c1d5` → main `edd6cac` | **已合并**（squash）；S4-4a 配件物品（占位美术）+ 服务端 `AttachmentInstall` + 10 GameTest / 3 单测（D92）；UI/配方/掉落/网络入口仍无 |
| **#56** | `feat/20261213-s4-attachments` / `.wt/s4-attachments` | `ed9bb64` → main `b3c53dc` | **已合并**（squash）；S4-1/S4-2/S4-3（D89）；273 单测 / 189 GameTest |
| **#57** | `fix/20261213-hotbar-number-keys` / `.wt/hotbar-lock` | `f437683` → main `563f3f8` | **已合并**（squash）；issue #55 数字键守卫（**D90**）；275 单测 / 190 GameTest；真实客户端 NOT RUN |
| **#42** | `feat/20261212-s3a-combat-eat` / `.wt/s3a` | `0c24633` | **已合并**（squash）；S3a+S3b+进度包；255 单测 / 183 GameTest；C2S 默认关闭 |
| **#47** | `feat/s3c-tactical-backpack` / `.wt/s3c` | `cc19d72` | **已合并**（squash）；S3c 战术背包（D85/D86）；255 单测 / 185 GameTest；T1–T8 仍待实机 |
| **#48** | `test/20261212-creeper-fuse` / `.wt/fusetest` | `74b23e1` | Draft；test-only；真实 `SwellGoal` 缓存 + 主动点燃；161 GameTest；CI 5/5 |
| #34 | `auto/20261210-0340-m2-camp-wiring` / `.wt/m2-pr` | `154732b` | Draft；等测试组新 SHA 复跑；#31 剩余闸门 |
| #44 | `fix/20261212-death-hud` | `8baf923` | **已合并**（D82） |
| #46 | `fix/20261212-downed-state` | `9f9a0a4` 合并提交 | **已按 D87 合并**（D83）；C3a/C3b 实机 PASS，C3c/E/B 仍待测试组 |
| #43 | `fix/hud-on-death-screen` | `ebe5fd6` | 已关闭（被 #44 取代） |

## 本轮同步（2026-12-16，**PR #102：服务端配置按模块迁移——combat 模块（downed/session）**，D103）

- **基线 / 范围**：`origin/main` = **`554887b`**（#100 test 记录；产品源码同 `d5ee5b2` + #99 测试夹具）；
  隔离 worktree **`.wt/combat-config`**，分支 `feat/20261216-combat-config`；
  产品/决策提交 **`c93be55`**（本记录提交在其后），Draft PR **#102**
  （https://github.com/SweetDumplingPorridge/g2xmc/pull/102，head `c93be55` 起）。只迁移
  `combat.downed` + `combat.session` 共 5 个值：**默认值与玩法严格保持现状，不改客户端/网络/渲染/
  依赖/版本/Mixin**；未合并、未 push main，未改 `handoffs/review*`/`test*`/`art*`/`security*`
  或其它 worktree。
- **配置设计（D103，JSON 形状 / 键 / 默认 / 范围）**：
  - `combat.downed.timeoutTicks` = 200 tick，1–1200
  - `combat.downed.reviveHealthFraction` = 0.20（比例），0.0–1.0
  - `combat.downed.allyRadius` = 8.0 格，0.0–64.0
  - `combat.session.reentryCooldownTicks` = 600 tick，0–2400（0 = 关闭冷却）
  - `combat.session.exitRegenWindowTicks` = 200 tick，0–1200（0 = 关闭窗口）
  - `ServerConfig.Combat.Downed.DEFAULTS` / `Session.DEFAULTS` 直接引用现有 public 常量
    `Downed.TIMEOUT_TICKS/REVIVE_HEALTH_FRACTION/ALLY_RADIUS` 与
    `CombatSession.REENTRY_COOLDOWN_TICKS/EXIT_REGEN_WINDOW_TICKS`（唯一真值源，常量保留给
    测试/兼容并注明是默认值）。`ServerConfig.DEFAULTS` 包含 `Combat.DEFAULTS`；
    `ServerConfig.apply` 日志追加 5 个 combat 当前值；`ServerState.reset` 的
    `ServerConfig.reset()` 自动恢复默认。
  - 缺文件/缺模块/缺 `downed`/`session`/缺键 → 默认；错类型/非对象节 → WARN + 默认；
    越界 → WARN + 夹取到声明范围；记录构造器同范围校验。
- **代码接线**：`Downed.tick(player, allyNearby)` 用 `ServerConfig.current().combat().downed()
  .timeoutTicks()` 比较；`Downed.revive` 用 `getMaxHealth() * reviveHealthFraction` 且不低于
  `FLOOR_HEALTH`（不超过 max health）；`Downed.hasNearbyAlly` 用 `allyRadius` 的平方；
  `CombatSession.withinReentryCooldown` / `withinExitRegenWindow` 用配置 tick；`within` 原样保留
  （0 → `elapsed < 0` 恒假即关闭）。`Downed`/`CombatSession` 不缓存配置，每次调用读
  `ServerConfig.current()`（逻辑服务端线程），与 `HearingController` 口径一致。
- **本轮未迁移（后续模块，另开 D104+）**：`CombatRoll`、`AimState`、`WeaponSwap`、`CombatEating`、
  `CombatBackpack`、`CombatResources`、伤害/护甲常量等不在本轮；`docs/PLAN.md` §10 已记录迁移进度
  （`hearing`/`noise` = D101，`combat.downed`/`combat.session` = D103）与后续模块清单。
- **测试（JDK 25，`.wt/combat-config`，基线 `554887b`）**：
  - `cleanTest build` **402 单测 / 47 类**（0 失败 0 错误 0 跳过；398 + 4 条新 `ServerConfigTest`：
    `combatDefaultsMatchTheShippedConstantsAndMissingSectionsFallBack`、
    `partialCombatConfigOnlyChangesNamedKeysAndLeavesOtherModulesAlone`、
    `combatWrongTypesFallBackToDefaults`、`combatOutOfRangeValuesAreClamped`；既有
    `applyInstallsTheModelAndResetRestoresDefaults` 追加 combat 断言）。
  - `runGameTest` **`All 282 required tests passed`**（`282 GAME TESTS COMPLETE`；278 + 4 条新
    GameTest，复用 `SliceGameTest` 现有 downed/session 夹具）：
    `configuredDownedTimeoutChangesTheExpiryTick`（默认 200 第 5 tick 不超时；配置 5 第 5 tick 超时）、
    `configuredReviveFractionRestoresTheConfiguredFraction`（默认 0.20、配置 0.5 → 0.5×max、配置 0.0
    仍 ≥ `FLOOR_HEALTH`）、`configuredAllyRadiusChangesTheNearbyAllyResult`（10 格外默认 false、
    配置 12 true、配置 2 false）、`configuredSessionWindowsChangeThePredicates`（默认 0 tick 两窗口
    true；配置 0/0 均 false；配置 5/10 在 4/5/9/10 tick 精确翻边界）。既有 downed/session 测试保留且全绿。
  - **反向验证（改坏 → 精确失败 → 恢复；3 条）**：
    1. `Downed.tick` 读回常量 `TIMEOUT_TICKS` → `1 required tests failed`：
       `- g2xmc:slice_game_test_configured_downed_timeout_changes_the_expiry_tick: configured timeoutTicks=5 must expire exactly on tick 5 on tick 0`；
    2. `CombatSession.withinReentryCooldown` 读回常量 `REENTRY_COOLDOWN_TICKS` →
       `- g2xmc:slice_game_test_configured_session_windows_change_the_predicates: configured reentryCooldownTicks=0 must disable the cooldown on tick 0`；
    3. 去掉 `allyRadius` 夹取（解析上限 64→128 并放宽记录构造器）→
       `ServerConfigTest > combatOutOfRangeValuesAreClamped() FAILED — org.opentest4j.AssertionFailedError: allyRadius above 64 clamps to 64.0 ==> expected: <64.0> but was: <99.0>`。
    恢复后重跑 `cleanTest build` **402/47**、`runGameTest` **282/282 全绿**，无探针/日志残留。
- **NOT RUN / 不声称**：真实客户端、专用服务端/多人同步、真实专服目录下
  `config/g2xmc-server.json` 读写与 `-Dg2xmc.config` 外部路径实跑、配置热重载（只在
  `SERVER_STARTING` 读取一次）、真实游戏内手感/数值平衡、其它配置模块在真实环境中的交互均
  `NOT RUN`；`runGameTest` 只证明无头逻辑，不构成实机 PASS。
- **下一步**：等审核/owner 处置 #102；后续迁移模块另开决策（下一号 D104），不要批量塞进无关 PR。

## 本轮同步（2026-12-16，**PR #97：S6-3 受击反击优先于搜索（Blacklist 式 LKP）**，D102）

- **基线 / 范围**：`origin/main` = **`f0d50e8`**（#96 test/记录；#95 docs；产品源码同 `9b5c9df`）；
  隔离 worktree **`.wt/retaliation`**，分支 `feat/20261216-retaliation-priority`；
  产品/决策提交 **`cc84ee5`**（本记录提交在其后），Draft PR **#97**
  （https://github.com/SweetDumplingPorridge/g2xmc/pull/97，head `cc84ee5`）。只改受击这一路：
  **不改默认值/客户端/网络/渲染/依赖/版本/配置键；无 Mixin/反射**；未合并、未 push main，
  未改 `handoffs/review*`/`test*`/`art*`/`security*` 或其它 worktree。
- **参考口径**：《细胞分裂：黑名单》（GameAIPro2 ch.28 / GDC 2014 “Modeling Perception and
  Awareness in Splinter Cell: Blacklist”）的分级感知（suspicious → search → combat）、声音
  优先级/响度（quiet 不打断更高优先级）、受击暴露攻击者并进 combat、丢视线去最后已知位置
  （LKP）搜索再返回；搜索/返回期间出现更高优先级事件（受击）应切换而非保持假状态。
- **实现（26.2 实核）**：
  1. 伤害入口：`ServerLivingEntityEvents.AFTER_DAMAGE`
     （`.dev-sources/deps/fabric-api/fabric-entity-events-v1/.../ServerLivingEntityEvents.java:56`；
     由 `LivingEntity#hurtServer` 在伤害应用/护盾格挡后触发，仅服务端，致命伤不触发）；
     `HearingController.init()` 在 `G2xmc.onInitialize()` 注册，5 个身体无需各自挂钩。
     仅当 `damageTaken > 0`（完全格挡/零伤害忽略）、受伤实体是 `ServerLevel` 上 alive 的
     `Mob` + `NecromorphMob`、`DamageSource#getEntity()` 通过控制器既有 `validTarget`
     （alive/同维度/非创造旁观/非 `NecromorphMob`/`canAttack` 含 `Necromorphs.canAttack`
     排除倒地玩家）时触发；无攻击者（摔落/火/无主伤害）或无效攻击者（倒地/创造/旁观/
     另一尸变体/异维度）忽略且不改状态。
  2. `HearingStateMachine.onAttacked(state, attackerId, attackerPos, currentPos)`：任意状态
     （`CALM`/`SUSPICIOUS`/`SEARCHING`/`COMBAT`/`RETURN`）立即 → `COMBAT`；`targetId`=攻击者
     UUID、`lastConfirmedTargetPos`=攻击者位置、`targetLostTicks=0`；清 `investigatePoint`/
     `phase=NONE`/`phaseTicks`/视觉进度与候选/`recentClues`；**保留 `lastConsumedSequence`**；
     `anchor` 仅在为空时记录 mob 当前位置（已有则保留，供 COMBAT→LKP SEARCHING→RETURN）。
     `HearingController.retaliate(mob, attacker)` 新建/取得状态（`STATES.computeIfAbsent`），
     **先**进入 `COMBAT` **再** `mob.setTarget(attacker)`，因此 `blocksTargetAcquisition` 放行；
     `HurtByTargetGoal` 保留。已有 `COMBAT` 追 A 被 B 打 → target/LKP 切到 B、丢视线计时清零。
  3. 优先级：受击 > 搜索/返回（`SUSPICIOUS`/`SEARCHING`/`RETURN`）；**取代 D101 修订四第 4 条**
     （`SEARCHING` 受击抑制不切 `COMBAT`，原文保留并标已取代）；D101 其余口径保持：`COMBAT`
     期间低响度单条不打断、升级声音（loudness ≥ searching 或窗口内不同 sequence 达
     `repeat.count`）仍清 target 进 `SEARCHING`；`blocksTargetAcquisition` 对**非受击**外部
     目标在 `SUSPICIOUS`/`SEARCHING`/`RETURN` 仍拒绝。`InvestigateNoiseGoal` 在 `COMBAT`/有
     target 时让出（既有行为），攻击 Goal（`MeleeAttackGoal`）可运行。
  4. LKP 衔接：受击后丢视线沿用 `hearing.targetLoss.ticks`（20）→ 清 target → `SEARCHING` 去
     LKP → `RETURN` 回 anchor。`docs/PLAN.md` §11 记录该设计口径；`DECISIONS.md` 新增 D102
     （索引行 + 正文），D101 修订四第 4 条标注已被 D102 取代。
- **测试（JDK 25，`.wt/retaliation`，`cc84ee5`）**：`cleanTest build` **398 单测 / 47 类**
  （0 失败 0 错误 0 跳过，`DecisionsIndexTest` 6/6；396 + 2 新单测
  `aHitEntersCombatWithTheAttackerFromEveryAlertState`、
  `aSecondAttackerReplacesTheTargetAndResetsTheLossTimer`）；`runGameTest`
  **`All 278 required tests passed`**（`278 GAME TESTS COMPLETE`；272 基线，重命名/改写 1 条 +
  新增 6 条）。`searchingBodySuppressesARetaliationTargetForEveryBodyType` 改写为
  `searchingBodyRetaliatesAgainstItsAttackerForEveryBodyType`（5 个身体逐一真实 `hurtServer`
  → COMBAT + target=attacker + LKP=攻击者位置 + 清调查点/线索 + `InvestigateNoiseGoal` 让出 +
  12 tick 状态一致）；新增：`suspiciousBodyRetaliatesAgainstItsAttackerAndYieldsNavigation`
  （SUSPICIOUS 受击 → COMBAT/清阶段；真实 GoalSelector 下 `InvestigateNoiseGoal` 让出且
  `MeleeAttackGoal` 可运行）、`returningBodyRetaliatesAgainstItsAttackerAndKeepsItsAnchor`
  （RETURN 受击 → COMBAT 且保留原 anchor）、
  `combatTargetSwitchesToANewAttackerAndResetsTheLossTimer`（追 A 丢视线 5 tick 后被 B 打 →
  target=B/LKP=B/计时清零）、`invalidAttackersAndZeroDamageLeaveTheAlertStateUntouched`
  （倒地玩家/无主伤害/另一尸变体/`damageTaken=0` blocked 均不改状态）、
  `hitCombatLosesSightAfterGraceAndSearchesTheLastKnownPosition`（19 tick 保持、第 20 tick 清
  target → SEARCHING LKP=受击时攻击者位置，anchor=身体原位置）、
  `hitCombatKeepsTheD101SoundPriorityRules`（受击 COMBAT 后低响度不打断、升级大声按 D101 改道）。
  既有 `hurtByTargetRetaliatesAndTheHearingControllerLeavesItAlone` 与 `retaliationTarget*`
  只把受击后状态前置从 CALM 更新为 COMBAT（断言未削弱）。
- **反向验证 1（去掉伤害事件入口）**：临时注释 `HearingController.init()` → `10 required tests
  failed`，原文含
  `g2xmc:hearing_state_game_test_searching_body_retaliates_against_its_attacker_for_every_body_type:
  body type 0 hit while SEARCHING must switch to COMBAT: a hit must enter COMBAT, was SEARCHING on tick 0`、
  `...suspicious_body_retaliates...: a hit while SUSPICIOUS must switch to COMBAT: a hit must enter COMBAT, was SUSPICIOUS on tick 0`、
  `...returning_body_retaliates...: a hit while RETURN must switch to COMBAT: a hit must enter COMBAT, was RETURN on tick 0`、
  `...hit_combat_keeps_the_d101sound_priority_rules: the body must have a tracked alert state on tick 0`；
  恢复后全绿。
- **反向验证 2（恢复旧 `blocksTargetAcquisition` 恒拒绝）**：临时让任意非空 target 被拒绝 →
  `19 required tests failed`，受击目标测试精确失败（如
  `...searching_body_retaliates...: ... the body must target its attacker, targeted null on tick 0`、
  `...suspicious_body_retaliates...: ... targeted null on tick 0`、
  `...returning_body_retaliates...: ... targeted null on tick 0`、
  `...hurt_by_target_retaliates...: ... targeted null on tick 0`、
  `...hit_combat_keeps_the_d101sound_priority_rules: the hit must arm COMBAT: the body must target its attacker, targeted null on tick 0`）；
  恢复后重跑 `398/47`、**278/278 全绿**，无探针残留。
- **仍未做 / NOT RUN**：真实客户端、专用服务端 / 多人同步、真实寻路与追击手感、5 种身体各自
  攻击表现（骷髅射箭 / 蜘蛛扑咬 / 苦力怕起爆 / 末影人近战）、遮挡与 FOV 观感、数值平衡、真实
  专服目录下 `config/g2xmc-server.json` 读写、`HURT` 噪音发射点（仍待 owner）均 `NOT RUN`。
  `runGameTest` 只证明无头逻辑，不构成实机 PASS。
- **下一步**：等审核/owner 处置 #97；`HURT` 噪音发射点由 owner 决定；D102 已占用，下一号 D103。

## 本轮同步（2026-12-15，**PR #94：#93 审核 P2-A + P3 #3——听觉导航期间拒绝非视觉目标**，D101 修订四）

- **基线 / 范围**：`origin/main` = **`cb53346`**（#93 S6-2 D101 修订三已合入）；
  隔离 worktree **`.wt/enderman-hearing-target`**，分支 `fix/20261215-enderman-hearing-target`；
  产品/决策提交 **`3530e4f`**（本记录提交在其后），Draft PR **#94**
  （https://github.com/SweetDumplingPorridge/g2xmc/pull/94）。只修 PR #93 审核评论 7742432482 的
  P2-A（末影人保留的 `EndermanLookForPlayerGoal` 在 26.2 无 timestamp 守卫，清 target 后约
  6 tick 重取，复现「状态在 SEARCHING 但 AI 在追旧目标」）与 P3 #3（`SEARCHING` 时被击中
  留下假状态）。**不改裁决默认值 / 客户端 / 网络 / 配置键**；没有合并、没有 push `main`，
  没有改 `handoffs/review*`/`test*`/`art*`/`security*` 或其它 worktree。
- **26.2 实核**：`EndermanLookForPlayerGoal`（`EnderMan.java:102`）的 `canUse()`（`:496-499`）
  只看 `isBeingStaredBy || isAngryAt`，无 timestamp；`tick()`（`:545-548`）写 `this.target` 后
  调 `super.start()` → `NearestAttackableTargetGoal#start`（`:79-82`）的
  `this.mob.setTarget(this.target)`；`TargetGoal#canContinueToUse`（`:70`）与
  `HurtByTargetGoal#start`（`:61`）也都走 `Mob#setTarget`（`Mob.java:249-251`，public 非
  final）→ 不需要 Mixin/反射，覆盖 5 个身体类的 `setTarget` 即可拦截全部目标获取。
- **实现**：新增 `Necromorphs.blocksTargetAcquisition(mob, target)`：`target == null` 放行；
  `HearingController.state(mob)` 为 `SUSPICIOUS`/`SEARCHING`/`RETURN` 时拒绝非空 target；
  `CALM`、未追踪、`COMBAT` 放行（`RETURN` 也拒绝的理由：控制器仍拥有导航，target 非空会让
  `InvestigateNoiseGoal` 让出并出现「RETURN 但在追人」）。5 个身体
  （`NecromorphEntity`/`NecromorphEnderman`/`NecromorphSkeleton`/`NecromorphSpider`/
  `NecromorphCreeper`）各自覆盖 `setTarget` 先查 helper 再 `super.setTarget`；`setTarget(null)`
  仍生效。控制器弱视觉在 `observeVision` 先设 `COMBAT` 再返回 `CONFIRMED`，所以确认后的
  `setTarget` 放行；`CALM` 下无声音的末影人对视与受击反击保持，**未删除该 goal**。
  **`SEARCHING` 受击口径=抑制，不切 `COMBAT`**：`HurtByTargetGoal` 的 `setTarget` 被拒，
  target 保持 null、状态仍 `SEARCHING`（5 身体一致，不出现「SEARCHING 但 target 非空」）；
  不选切 COMBAT 以免把状态机扩大为伤害转移并与「只有弱视觉/既有目标进 COMBAT」冲突。
  顺手修正 `Necromorphs` 过时 javadoc（审核 P3 #1）。`DECISIONS.md` 追加 **D101 修订四**
  （索引行与正文同步）。
- **测试（JDK 25，`.wt/enderman-hearing-target`，`3530e4f`）**：新增 3 条 GameTest，保留 #93 的
  3 条与所有既有测试：
  `endermanRetaliationTargetYieldsToALoudSoundAndStaysCleared`（末影人真实受击取得 target
  且 `isAngryAt` 为真 → emit ≥searching 声源 → `SEARCHING`、target null、调查点=声源、
  `InvestigateNoiseGoal` running/导航到声源列；再跑 25 个真实 mob tick + controller tick，
  逐 tick 断言 target 仍 null、状态仍 `SEARCHING`、goal 仍 running）、
  `calmEndermanStareStillAcquiresATarget`（CALM 无声音、玩家注视末影人眼睛，真实 mob tick 后
  target=玩家，证明对视保留）、`searchingBodySuppressesARetaliationTargetForEveryBodyType`
  （5 身体逐一在 SEARCHING 时真实 `hurtServer(playerAttack)`，12 tick 逐 tick 断言 target null
  且状态仍 SEARCHING）。`cleanTest build` **396 单测 / 47 类**（0 失败 0 错误 0 跳过，
  `DecisionsIndexTest` 6/6）；`runGameTest` **`All 272 required tests passed`**（269 + 3）。
- **反向验证（改坏→精确失败→恢复；1 条）**：把 `blocksTargetAcquisition` 临时改成恒
  `return false` → `2 required tests failed`：
  `g2xmc:hearing_state_game_test_enderman_retaliation_target_yields_to_aloud_sound_and_stays_cleared: the loud sound took priority over the enderman chase: InvestigateNoiseGoal must actually be running on tick 0`；
  `g2xmc:hearing_state_game_test_searching_body_suppresses_aretaliation_target_for_every_body_type: body type 0 must refuse the retaliation target while SEARCHING, targeted ServerPlayer[...] at tick 1 on tick 0`。
  恢复后重跑 396/47、**272/272 全绿**，无探针残留。
- **仍未做 / NOT RUN**：真实客户端、专服 / 多人、真实寻路与追击手感、5 种身体各自攻击表现
  （骷髅射箭 / 蜘蛛扑咬 / 苦力怕起爆 / 末影人近战）、遮挡与 FOV 观感、数值平衡、真实专服目录下
  `config/g2xmc-server.json` 读写、`HURT` 噪音发射点（待 owner）均 `NOT RUN`；`runGameTest`
  不构成实机 PASS。
- **下一步**：等审核/owner 处置 #94；`HURT` 噪音发射点由 owner 决定；D102 起新编号。

## 本轮同步（2026-12-15，**PR #93：合并后复查 P2 跟进——已有追击目标时的声音优先级**，D101 修订三）

- **基线 / 范围**：`origin/main` = **`857f050`**（#91 记录；其下 #90 S6-2 `b9e87a3` 已合入）；
  隔离 worktree **`.wt/hearing-retaliation`**，分支 `fix/20261215-hearing-retaliation-priority`；
  产品/决策提交 **`694db1f`**（本记录提交在其后），Draft PR **#93**
  （https://github.com/SweetDumplingPorridge/g2xmc/pull/93）。只修 PR #90 合并后复查 P2
  （评论 7740309075）：已有原版反击 target（状态可能是 CALM/未追踪）时升级声音优先、
  低响度单条不打断。**不改裁决默认值 / 客户端 / 网络 / 配置键**；没有合并、没有 push `main`，
  没有改 `handoffs/review*`/`test*`/`art*`/`security*` 或其它 worktree。
- **实现**：
  1. `HearingStateMachine.onHeard` 新增 `boolean hasExistingTarget` 并返回显式
     `HeardResult = IGNORED/ACCEPTED/UPGRADED`（`accepted()`/`upgraded()`）；控制器不再比较
     before/after 状态猜是否清 target，只在 `result.upgraded()` 时清。升级条件不变
     （loudness ≥ searching，或窗口内不同低门槛 sequence 达 `repeat.count`）。
  2. 已有 target（含 `HurtByTargetGoal` 设在 CALM 状态上的 target）视为已有追击：
     升级 → `SEARCHING`、调查点=声源、清 `mob.setTarget(null)` + 状态机 target 字段；
     单条低响度未升级 → 保留 target / 保持 `CALM` / 无调查点（不进入假搜索），但仍记录
     sequence 与 clue 且同 sequence 只消费一次；带 clue 的 CALM 状态留在控制器表内以支持
     窗口内第二条升级；`before == COMBAT` 既有行为（VISION_FIRST/低噪音不打断/升级改道）不变。
  3. **26.2 实核**：`TargetGoal#canContinueToUse` 在 running 时用缓存的 `targetMob` 再次
     `mob.setTarget(target)`，只清字段会被 `HurtByTargetGoal` 下一次清理 tick 重设并继续挡住
     `InvestigateNoiseGoal`。新增 `Necromorphs.clearTargetForHearing(mob)`：`setTarget(null)`
     + 通过 `NecromorphMob#releaseTargetGoals()`（5 个身体类型各自用继承的 protected
     `Mob#targetSelector` 停掉 running target goal，无反射/Mixin）确保清得掉。
- **测试（JDK 25，`.wt/hearing-retaliation`，`694db1f`）**：`cleanTest build` **396 单测 / 47 类**、
  0 失败 0 错误 0 跳过（395 + 1 条新单测
  `existingTargetCountsAsChaseAndOnlyAnUpgradeEntersSearching`）；
  `runGameTest` **`All 269 required tests passed`**（266 + 3 条新 GameTest：
  `retaliationTargetYieldsToALoudSoundAndInvestigatesTheSource`、
  `retaliationTargetIgnoresASingleQuietClue`、
  `retaliationTargetUpgradesOnASecondQuietSequenceInTheWindow`）。新增覆盖：真实受击得到
  `HurtByTargetGoal` target 后从不同方向 emit ≥searching 声源 → `SEARCHING`、
  `getTargetUnchecked()==null`、调查点=声源，并按真实 `GoalSelector`/`mob.tick()` 断言
  `InvestigateNoiseGoal` running 且导航目标=声源 block 列（ground pathfinder 允许 y ±1）；
  单条低响度保留 target/CALM/无调查点（不进入假搜索）、同 sequence 重放被拒且
  `InvestigateNoiseGoal` 不运行；窗口内第二条不同 sequence 升级清 target 并导航到最新声源。
  保留并跑通既有无声反击
  对照、DWELL 反击、COMBAT 低/高噪音测试。
- **反向验证（改坏→精确失败→恢复；2 条）**：
  1. 恢复旧控制器条件（只在 tracked `COMBAT` 退出时清 target，不改 CALM 既有反击 target）→
     新 GameTest 两条红（既有 COMBAT 测试仍绿）：
     `g2xmc:hearing_state_game_test_retaliation_target_yields_to_aloud_sound_and_investigates_the_source: the upgrading sound must clear the existing retaliation target, targeted ServerPlayer[...] on tick 0`；
     `g2xmc:hearing_state_game_test_retaliation_target_upgrades_on_asecond_quiet_sequence_in_the_window: the repeat upgrade must clear the retaliation target, targeted ServerPlayer[...] on tick 0`；
  2. 把清 target 条件放宽为 `result.accepted()`（单条低响度也清）→ 新 GameTest
     `g2xmc:hearing_state_game_test_retaliation_target_ignores_asingle_quiet_clue: a single quiet clue must not clear the retaliation target, targeted null on tick 0`，
     同时旧对照 `combat_quiet_is_ignored_and_loud_takes_priority` 与新升级用例前置条件红；
     两处恢复后重跑 396/47、**269/269 全绿**，无探针残留。
- **操作备注（如实记录）**：开 PR 时第一次误用了 scratchpad 里旧的 payload 文件，创建了
  重复 Draft **#92**（旧分支 `feat/20261215-s6-2-hearing-state`，内容等于已合入 #90）；
  已立即关闭（未合并）并在 #92 留说明评论 7741870726；本任务正确 PR 是 **#93**。
- **环境备注（不涉及仓库改动）**：本机本轮 Loom 配置期重新取 `version_manifest_v2.json` 时
  `piston-meta.mojang.com` 的 SSL 握手失败（全局 `mojang_minecraft_info.json` 已超 1 天缓存期），
  因此测试时用本地 HTTP 暴露缓存的 `~/.gradle/caches/fabric-loom/26.2/mojang_minecraft_info.json`
  并传 `-Ploom_version_manifests=http://127.0.0.1:8765/version_manifest_v2.json`；没有改
  `build.gradle` / `gradle.properties` / 版本 / 依赖。后续若同样失败可按此绕过（或等网络恢复）。
- **仍未做 / NOT RUN**：`HURT` 噪音发射点仍未加（待 owner 确认）；真实客户端、专服 / 多人、
  真实寻路与追击手感、5 种身体各自攻击表现（骷髅射箭 / 蜘蛛扑咬 / 苦力怕起爆 / 末影人近战）、
  遮挡与 FOV 观感、数值平衡、真实专服目录下 `config/g2xmc-server.json` 读写均 `NOT RUN`；
  `runGameTest` 不构成实机 PASS。
- **下一步**：等审核/owner 处置 #93；`HURT` 噪音发射点由 owner 决定；D102 起新编号。

## 本轮同步（2026-12-15，**PR #90 第二轮独立复审 P2-A / P2-B 修订**，D101 修订二，head `d30058b`）

- **范围**：只修独立复审评论 7735184777 的两条 P2 与必要测试；隔离 worktree
  **`.wt/s6-2-hearing`**，分支 `feat/20261215-s6-2-hearing-state`，基线
  `origin/main` = `2a92b22`，上一 head `7367c68`；产品/测试提交 **`d30058b`**
  （本记录提交在其后）。**不改裁决默认值 / 客户端 / 网络 / 配置键**；没有合并、
  没有 push `main`，没有改 `handoffs/review*`/`test*`/`art*`/`security*`。
- **P2-A：DWELL 不再让出 `MOVE`（26.2 源码实核）**：`GoalSelector` 的锁定标志只由
  `WrappedGoal#canBeReplacedBy` 抢占，条件是
  `this.isInterruptable() && candidate.getPriority() < this.getPriority()`（严格小于；
  同优先级也不能替换）。`InvestigateNoiseGoal`（优先级 1，`MOVE`+`LOOK`）的 `canUse` 在
  `phase == DWELL` 时继续返回 true，整个 DWELL 保持 running、`MOVE`/`LOOK` 锁定，
  `WaterAvoidingRandomStrollGoal`（优先级 7）及同/低优先级游荡无法启动；DWELL 的
  `tick`/`move` 调 `holdAt` 停止寻路并看向调查点，**不** `setDeltaMovement(0)`，正常
  导航/物理保留；`isInterruptable()` 仍是原版 `true`，`COMBAT`/已有目标仍由既有
  `activeState()` 让出（不压制 `SwellGoal`/攻击）。`RETURN` 后回锚点正常离开。
  新增 GameTest `dwellHoldsMoveAgainstLowerPriorityWanderAndReturnMovesAgain`：真实
  `GoalSelector`/`mob.tick()` 跑 20 tick DWELL，加确定性优先级 7 `MOVE` 测试目标
  `TakeoverStrollGoal`：断言 `InvestigateNoiseGoal` still running、测试目标未 start/tick、
  真实随机游荡未 running、水平漂移 ≤0.5；dwell 到期进 `RETURN` 后断言向锚点移动 ≥0.5。
- **P2-B：`vision.confirmTicks=1` 同 tick 优先听觉仲裁**：`HearingState` 新增
  `lastAcceptedHearingTick`（初值 `Long.MIN_VALUE`）；`HearingStateMachine.onHeard` 在被接受
  的有效新声音上记录当前仲裁 tick；`observeVision(..., long now)` 在 `HEARING_FIRST` 且
  `lastAcceptedHearingTick == now` 时显式拒绝确认（仍记录视觉进度，但不进 `COMBAT`、不清
  调查点；下一 tick 无新声音可确认）。`HearingController` 新增逻辑仲裁时钟 `currentTick()`：
  `tick(server)` 开头取值、末尾 +1，`NoiseBus.emit` 也用该值作 `now`，使同一次控制器 tick 的
  声音与视觉共享 tick 号，GameTest 冻结 `MinecraftServer#getTickCount()` 时仍每控制器 tick
  前进一次；`clear()` 归零。生产仍每 server tick 一次 `END_SERVER_TICK`，节奏/重复窗口不变。
  新增单测 `hearingFirstBlocksSameTickVisionConfirmationWithConfirmTicksOne`（同 tick 声音+
  可见目标+`confirmTicks=1` → `SUSPICIOUS`/调查点=声源/无 targetId；下一 tick 才 `COMBAT`）与
  `visionFirstConfirmsSameTickWithConfirmTicksOne`（同条件 `VISION_FIRST` → `COMBAT`/清调查点）；
  GameTest `confirmTicksOneHearingFirstKeepsTheSoundThisTick`（同 tick `SUSPICIOUS`+调查点保留+
  `mob.getTargetUnchecked()==null`；下一 tick `COMBAT`+live target=玩家）与
  `confirmTicksOneVisionFirstConfirmsTheSameTick`（同条件 `VISION_FIRST` → `COMBAT`+live
  target=玩家+target UUID+调查点清空）。默认 `HEARING_FIRST` 与既有 `VISION_FIRST` 断言未弱化。
- **测试（JDK 25，`.wt/s6-2-hearing`，`d30058b`）**：`cleanTest build` **395 单测 / 47 类**
  （393 + 2 新单测），0 失败 0 错误 0 跳过；`runGameTest` **`All 266 required tests passed`**
  （263 + 3 新 GameTest）。
- **反向验证（改坏→精确失败→恢复；3 条）**：
  1. 恢复旧 DWELL 让出 `MOVE`（`canUse` 只认 `navigationPoint() != null`）→
     `g2xmc:hearing_state_game_test_dwell_holds_move_against_lower_priority_wander_and_return_moves_again: InvestigateNoiseGoal must keep running during DWELL so MOVE stays locked on tick 0`；
  2. 去掉同 tick 优先声音门禁（`if (false && ...)`）→ 单测
     `HearingStateMachineTest > hearingFirstBlocksSameTickVisionConfirmationWithConfirmTicksOne FAILED — HEARING_FIRST must not let same-tick vision confirm over the accepted sound with vision.confirmTicks=1 ==> expected: <NONE> but was: <CONFIRMED>`；
     同一探针下 GameTest
     `g2xmc:hearing_state_game_test_confirm_ticks_one_hearing_first_keeps_the_sound_this_tick: HEARING_FIRST must keep SUSPICIOUS on the accepted sound tick with confirmTicks=1, was COMBAT on tick 0`；
  3. 单独去掉“已接受优先声音”标记 `state.setLastAcceptedHearingTick(now)` → 单测
     `the accepted sound tick must be recorded explicitly for arbitration ==> expected: <42> but was: <-9223372036854775808>`。
  三处恢复后重跑 `cleanTest build` 395/47、`runGameTest` **266/266 全绿**，无探针残留。
- **仍未做 / NOT RUN**：`HURT` 噪音发射点仍未加（待 owner 确认）；真实客户端、专服 / 多人、
  真实寻路与追击手感、5 种身体各自攻击表现（骷髅射箭 / 蜘蛛扑咬 / 苦力怕起爆 / 末影人近战）、
  遮挡与 FOV 观感、数值平衡、真实专服目录下 `config/g2xmc-server.json` 读写均 `NOT RUN`；
  `runGameTest` 不构成实机 PASS。
- **下一步**：push 到 PR #90 分支、等审核/owner 处置；`HURT` 噪音发射点由 owner 决定；
  S6-2 实机判据交测试组；D102 起新编号。

## 本轮同步（2026-12-15，**PR #90 审核 P2-1 / P2-2 + P3 修订**，D101 修订一，head `4271eee`）

- **范围**：只修审核评论 7734893094 的 P2-1 / P2-2 与顺手 P3；**不重写 S6-2、不改任何默认值**。
  隔离 worktree **`.wt/s6-2-hearing`**，分支 `feat/20261215-s6-2-hearing-state`，基线
  `origin/main` = `2a92b22`，上一 head `7f1d373`；产品/文档提交 **`4271eee`**（本记录提交在其后）。
  没有合并、没有 push `main`，没有改客户端 / 网络包 / 配置默认值 / `handoffs/review*`/`test*`/`art*`。
- **P2-1 保留/移除哪些原版 target 目标（26.2 实核）**：
  - 四个 `super.registerGoals()` 派生的身体改用 `Necromorphs::isWideAreaTargetGoal`
    （只移除 `NearestAttackableTargetGoal` 及其原版派生，例如蜘蛛的
    `Spider.SpiderTargetGoal`），**保留** `HurtByTargetGoal`、
    `EndermanLookForPlayerGoal`（26.2 里它是 `NearestAttackableTargetGoal` 的私有子类，
    按外层 `EnderMan` + 类名识别并显式保留）、`ResetUniversalAngerTargetGoal` 与所有非目标
    `goalSelector`。
  - `NecromorphEntity` 原本不调 `super.registerGoals()`、没有受击反击目标；**补注册**
    `targetSelector.addGoal(1, new HurtByTargetGoal(this))`（与 26.2 `Zombie` 同一构造器）。
  - `HearingController.step` 在非 `COMBAT` 状态**不再触碰 `mob.setTarget`**，所以
    `HurtByTargetGoal` 设的 target 在 CALM 下不会被清掉；`InvestigateNoiseGoal` 在
    `getTargetUnchecked() != null` 时让出移动，原版 `MeleeAttackGoal` 可照常反击。
  - **弱视觉候选从只扫 `ServerPlayer` 扩到 `LivingEntity`**：同维度、alive、非 spectator、
    `Necromorphs.canAttack`、非 `NecromorphMob`、非创造/旁观/倒地玩家、6 格、水平 FOV 70°、
    `hasLineOfSight`、连续 8 tick；村民 / 铁傀儡 / 海龟 / 末影螨在 6 格内仍会被弱视觉确认。
    扫描锚点保持原性能约束（已跟踪状态 + 存活玩家周围 `range+2` 盒内 `NecromorphMob`，
    不新增全实体扫描；已在跟踪表里的身体每 tick 扫 `LivingEntity` 候选）。
  - **COMBAT 目标按 UUID 在 `ServerLevel` 解析**：用 26.2 `Level#getEntity(UUID)` 取回
    `LivingEntity`（不再走 `PlayerList#getPlayer`），找不到即视为无效目标；倒地玩家仍由
    `Necromorphs.canAttack` 排除。
- **P2-2「COMBAT 之后真的会攻击」**：新增 GameTest
  `confirmedCombatTargetIsActuallyAttacked` —— 弱视觉确认 `COMBAT` 后手动 tick 身体，断言真实
  原版 `MeleeAttackGoal` 把确认目标（村民，可受伤的 `LivingEntity`）血量打下去；测试临时把
  `LevelData.gameTime` 抬到 ≥1000（GameTest 同步执行时 gameTime 为 7，会卡住
  `MeleeAttackGoal.canUse` 的 20 tick 获取门槛），结束恢复。**夹具 `ServerPlayer` 无法掉血**
  （26.2 `ServerPlayer#isInvulnerableTo` 在 `!connection.hasClientLoaded()` 时恒 true，
  `ServerPlayer.java:1265`），所以按建议改用可受伤的 `LivingEntity` 并写明。覆盖边界：
  「弱视觉确认 → 真实原版近战伤害」；**不覆盖**骷髅射箭 / 蜘蛛扑咬 / 苦力怕膨胀 / 末影人近战、
  寻路手感（仍按审核 R-2 交实机）。
- **新增 P2-1 GameTest（共 +5 条，`HearingStateGameTest` 11 → 16）**：
  `wideAutoTargetGoalIsRemovedButReactionGoalsStay`（只读内省 `Mob#targetSelector`：每个身体有
  `HurtByTargetGoal`、末影人有对视目标、无广域 `NearestAttackableTargetGoal`）、
  `removedAutoTargetGoalDoesNotLockOntoAPlayerInSight`（3 格有视线玩家被 tick 200 次仍无目标）、
  `hurtByTargetRetaliatesAndTheHearingControllerLeavesItAlone`（背后受击后 target 生效且
  控制器 5 tick 不清除、状态 CALM）、
  `weakVisionConfirmsANonPlayerLivingEntityAndKeepsItInCombat`（村民 8 tick 进 COMBAT，之后
  3 tick 按 UUID 保持目标、丢失计数为 0）、
  `confirmedCombatTargetIsActuallyAttacked`（真实近战伤害）。
- **P3**：`NecromorphEntity` 删未用 `NearestAttackableTargetGoal` import；`docs/PLAN.md` 新增
  §10「服务端配置按模块迁移、新功能参数随功能提供」（与 handoffs/PLAN 不变量同口径）；
  `HearingController.tick` 去掉每 tick `ArrayList` 拷贝与 `HashSet` 记录集、发现扫描仅在确有可见
  候选时创建状态对象、回到 CALM 且无进度/线索/目标的状态条目从表移除（保留 `WeakHashMap` 弱键与
  `clear()`）；`VISION_FIRST` + `COMBAT` 时声音只消费 sequence、不累积 `recentClues`，
  `HearingStateMachineTest > visionFirstKeepsProgressAndWinsTheConflict` 追加更强断言（未删旧断言）。
- **测试（JDK 25，`.wt/s6-2-hearing`，`4271eee`）**：`cleanTest build` **393 单测 / 47 类**，
  0 失败 0 错误 0 跳过（未新增单测方法，只加强既有单测断言）；`runGameTest`
  **`All 263 required tests passed`**（基线 258 + 5 条新 GameTest）。
- **反向验证（改坏→精确失败→恢复；3 条）**：
  1. 临时删掉 `NecromorphEntity` 的 `HurtByTargetGoal` 注册 → 2 条红：
     `g2xmc:hearing_state_game_test_wide_auto_target_goal_is_removed_but_reaction_goals_stay: body type 0 must keep HurtByTargetGoal so it retaliates, has [] on tick 0`；
     `g2xmc:hearing_state_game_test_hurt_by_target_retaliates_and_the_hearing_controller_leaves_it_alone: HurtByTargetGoal must set the attacker as the target, was null on tick 0`；
  2. 临时去掉 `NecromorphCreeper` 的 `removeAllGoals(Necromorphs::isWideAreaTargetGoal)` →
     `g2xmc:hearing_state_game_test_wide_auto_target_goal_is_removed_but_reaction_goals_stay: body type 3 must not keep a wide-area auto-target goal, has [NearestAttackableTargetGoal, HurtByTargetGoal] on tick 0`；
  3. 临时删掉 `NecromorphEntity` 的 `MeleeAttackGoal` 注册 →
     `g2xmc:hearing_state_game_test_confirmed_combat_target_is_actually_attacked: the vanilla melee attack goal must actually damage the confirmed target, target health stayed at 20.0 on tick 0`。
  三处恢复后重跑 `cleanTest build` 393/47、`runGameTest` **263/263 全绿**，无 `REVERSE-VERIFY`
  / 调试字符串残留。
- **仍未做（如实写明）**：第二轮独立复审（同一 PR 后一条评论）的两条 P2——`DWELL` 期间让出
  `MOVE` 可能被随机游荡抢占；`hearing.vision.confirmTicks=1` 时同 tick 视觉抢回
  `HEARING_FIRST`——**本轮按指示未处理**（下一项）；全仓仍**没有 `HURT` 噪音发射点**（受击只靠
  原版 `HurtByTargetGoal` 反击，不产生噪音）；**NOT RUN**：真实客户端、专服 / 多人、真实寻路、
  5 种身体各自攻击表现（骷髅射箭 / 蜘蛛扑咬 / 苦力怕起爆 / 末影人近战）、遮挡与 FOV 观感、
  数值平衡、真实专服目录下 `config/g2xmc-server.json` 读写。`runGameTest` 不构成实机 PASS。
- **下一步**：等审核/owner 处置 #90；下一项修第二轮独立复审两条 P2（DWELL 占用 MOVE、同 tick
  视觉/听觉仲裁）；`HURT` 噪音发射点是否加由 owner 确认；实机 R-1..R-8 交测试组；D102 起新编号。

## 本轮同步（2026-12-15，**S6-2：听觉优先警觉状态机 + 服务端配置**，PR #90，D101）

- **基线**：`origin/main` = **`2a92b22`**（#89 docs；产品基线 `e4088a4`）。隔离 worktree
  **`.wt/s6-2-hearing`**，分支 `feat/20261215-s6-2-hearing-state`，产品/docs 提交
  **`5229435`**（本记录提交在其后），Draft PR **#90**（REST 建，GraphQL 仍 TLS 超时）。
  没有合并、没有 push `main`，没有动其它 worktree，没有改 `handoffs/review.md` /
  `test.md` / `art*` / `security*` 或客户端/渲染/网络/依赖/版本/Mixin。
- **裁决落实（逐条）**：尸变体听觉优先；听觉盒沿用 `AABB.ofSize(position, 2r, r, 2r)`（水平半宽
  `r`、竖直半高 `r/2`，包围盒相交，不改球形、不加视线）；声音只让尸变体调查**声源位置**，
  `NoiseBus.emit` 删除 `mob.setTarget(nearestPlayer)`（**D95 的最近玩家规则被 S6-2 取代，盒与
  `NecromorphMob` 判据保留**）；追击中被足以升级警觉的新声音优先、低响度单条杂音不打断；
  同一 sequence 只消费一次；状态 `CALM/SUSPICIOUS/SEARCHING/COMBAT/RETURN`；`SUSPICIOUS` 也走
  调查点，`SEARCHING` 是升级后的搜索，两者共用搜索预算但断言不同。
- **落点（产品代码 16 文件 + 测试 + 文档）**：新 `config/ServerConfig.java`（`hearing` 与
  `noise` 模块，`config/g2xmc-server.json`，`-Dg2xmc.config` 覆盖，缺省/类型错误/越界日志回退
  或夹取，`suspicious<=searching`，`maxRadius<=128` 硬上界）；新 `hearing/{AlertState,
  HearingPriority,HearingState,HearingStateMachine,HearingController}.java`（纯状态机 + 可注入
  配置 + `WeakHashMap<Mob,HearingState>` + tick 控制器：只推进已跟踪状态与存活玩家周围弱视觉盒内
  的尸变体，不每实体全扫）；新 `entity/InvestigateNoiseGoal.java`（只读状态，`SUSPICIOUS/
  SEARCHING` 走调查点、`RETURN` 走锚点、不覆盖 `COMBAT`，全部 5 种身体 `goalSelector` 优先级 1）；
  改 `NoiseBus`（删除直接 setTarget，盒内每只记录记忆后喂状态机；`clear()` 一并清状态与记忆）、
  `WeightedNoiseModel`（新增权重/`blocksPerLoudness`/`maxRadius` 构造器，默认仍返回
  `DEFAULT` 同一实例）、`G2xmc`（`ServerConfig.init()` + `HearingController.tick` 注册在
  `END_SERVER_TICK`）、`ServerState`（清 alert states、恢复默认配置/模型，日志加计数）、
  `Necromorphs` 及 5 个 `Necromorph*` 身体（删除自动 targetSelector 目标获取，注册
  `InvestigateNoiseGoal`，`canAttack`/`dropDownedTarget` 保留）、`NoiseModel` 注释、
  `fabric.mod.json`（登记 `HearingStateGameTest`）。
- **默认值/配置键**（详见 D101 正文）：`hearing.loudness.suspicious=0.25`、
  `searching=0.90`、`repeat.windowTicks=60`、`repeat.count=2`、`search.walkTicks=160`、
  `search.dwellTicks=100`、`return.ticks=160`、`targetLoss.ticks=20`、`vision.range=6.0`、
  `vision.fovDegrees=70`、`vision.confirmTicks=8`、`priority=HEARING_FIRST`；
  `noise.fire/reload/move/block/skill/hurt/explosion=1.4/0.6/0.5/0.8/1.0/0.7/2.5`、
  `blocksPerLoudness=8.0`、`maxRadius=128.0`。`VISION_FIRST` 仅可配置分支（单测覆盖）。
- **S5 测试按新裁决更新**：`NoiseGameTest` 两条旧 `setTarget(nearest)` 测试改为
  `anExplosionMakesTheNecromorphInvestigateTheBlastWithoutGrantingATarget` 与
  `aNoiseNeverTargetsADownedPlayerOrAnyPlayer`（保留盒/半径/普通僵尸对照/倒地前置，改为断言
  `target == null` + 爆炸点调查状态；不删弱其它断言）。S6-1 记忆测试原样保留。
- **测试（JDK 25，`.wt/s6-2-hearing`，head `5229435`）**：`build` **393 单测 / 47 类**，0 失败
  0 错误 0 跳过（基线 359/43；新增 `ServerConfigTest` 11、`HearingStateMachineTest` 17、
  `HearingVisionTest` 3、`ConfiguredNoiseModelTest` 3）；`runGameTest`
  **`All 258 required tests passed`**（基线 247 + `HearingStateGameTest` 11）。新增覆盖：
  非默认配置改变门槛/超时、同 sequence 只消费一次、两条不同 sequence 窗口内升级及过窗重计、
  搜索到达/停留/100 tick 返回/不可达 160 超时/返回超时、丢视线 20 tick 后不再 setTarget 并去
  最后确认位置、丢视线宽限期大声改去新声源/低响度不打断、弱视觉 8 tick 确认与听觉优先重置顺序、
  声音不授予玩家 target（状态 SUSPICIOUS/SEARCHING + 调查点=声源）、盒外 13 格不触发（按包围盒
  相交写前置）、5 种身体均注册 `InvestigateNoiseGoal`。
- **反向验证（改坏→精确失败→恢复；四处）**：
  1. 拆响度门槛（删 `loudness < suspicious` 检查）→ 单测 2 条红：
     `HearingStateMachineTest > thresholdsUseLoudnessAndIncludeTheBoundaries FAILED —
     a below-suspicious memory must not be consumed ==> expected: <false> but was: <true>`；
     `HearingStateMachineTest > nonDefaultLoudnessThresholdsChangeTheTransitions FAILED —
     0.3 is below the configured 0.5 suspicious threshold ==> expected: <false> but was: <true>`；
  2. 拆同 sequence 去重（`if (false && memory.sequence() <= ...)`）→
     `HearingStateMachineTest > sameSequenceIsConsumedOnlyOnce FAILED —
     the same sequence must be refused even with a new position ==> expected: <false> but was: <true>`；
  3. 拆听觉优先视觉进度重置 → `HearingStateMachineTest >
     hearingFirstResetsVisionProgressAndWinsTheConflict FAILED —
     the sound reset vision confirmation progress ==> expected: <0> but was: <7>`；
  4. 拆盒外（`NoiseBus` 盒竖直 `radius`→`radius*2`）→ GameTest
     `g2xmc:hearing_state_game_test_a_body_outside_the_box_does_not_react: a body outside the
     2r x r x 2r box must not react, state was dev.g2xmc.hearing.HearingState@... on tick 0`。
  四处恢复后完整 `build` 393/47、`runGameTest` 258/258 全绿，无探针残留。
- **一次既有偶发（如实记录）**：整轮 `runGameTest` 一次首跑撞 `SliceGameTest.skeletonKeepsItsBody`
  （`skeleton died but did not convert into a skeleton-bodied necromorph (necromorphs inside the
  conversion cap box: 0)`，见 `TODO.md` 偶发清单）；同会话立即复跑 **258/258 全绿**，未弱化断言，
  不归因于本切片。
- **NOT RUN（不声称）**：真实客户端、专用服务端/多人同步、实际寻路/追击手感、遮挡与 FOV 观感、
  数值平衡、原版客户端、真实专服目录下 `config/g2xmc-server.json` 读写（仅单测/GameTest 覆盖
  解析与 `-Dg2xmc.config` 属性路径）。`runGameTest` 不构成实机 PASS。
- **下一步**：等审核/owner 处置 #90；D102 起新编号；S6-2 实机判据交测试组；服务端配置今后
  新功能参数随功能提供、旧参数按模块迁移（不塞进本 PR）。

## 本轮同步（2026-12-15，**S6-1：听觉记忆（只读基础设施）**，PR #87，D100）

- **基线**：原 `origin/main` = **`be0b4f0`**（#85 开火键修复）；合入后 main = **`e4088a4`**。
  隔离 worktree **`.wt/s6-1-hearing`**，分支 `feat/20261215-s6-1-hearing-memory`，
  产品提交 **`eaf4525`**，PR **#87**（已审核 APPROVE、CI 5/5、squash 合入）。
  **没有**动 `.wt/cloud-*` 或其它 worktree，没有改 `handoffs/review.md` / `test.md` / `art*` / `security*`。
- **为什么是这一项**：`逻辑实现文档-v0.1.md` §5.5 把听觉写成
  `HearingSensor → HEARD_POS / HEARD_INTENSITY / LAST_HEARD_TICK → 状态迁移`。S5 系列
  （D94/D95/D96/D97）已经把噪音总线做成唯一入口，但总线上只有**全局**读数
  （`last()` / `history()`）：它回答"世界上最后响过什么"，**不回答"这个身体最后听见了什么"**。
  S6-1 只补这一块，且明确只读：记录，不判定。
- **既有盒/目标规则是否妨碍记忆**：**没有**。`emit` 里原本就
  `getEntitiesOfClass(Mob.class, AABB.ofSize(position, radius*2, radius, radius*2), mob -> mob.isAlive() && mob instanceof NecromorphMob)`
  ——枚举**在**「找最近的玩家」之前，盒内每只尸变体都进循环体，与有没有玩家无关。
  所以记忆写在循环体第一行即可，**盒、判据、`setTarget(nearest)`、优先级一行未改**。
  唯一需要顺带确认的是盒的**判定语义**：`Level#getEntitiesOfClass` 用的是实体
  **bounding box 与盒相交**，不是中心点包含（本轮"盒外"用例最初按 11 格竖直偏移写，
  结果尸变体 1.95 格高的包围盒插进了盒内下沿而假红，改成 13 格并把前置条件写成
  `!getBoundingBox().intersects(box)`）。
- **落点（3 改 + 2 新）**：新 `noise/HearingMemory.java`（record：
  position / gameTime / sequence / kind / loudness / radius；构造器拒绝 null、负、非有限；
  包内工厂 `of(sequence, gameTime, snapshot)` 一处装配，包外只能经 `lastHeard` 拿到）、
  `src/test/java/dev/g2xmc/HearingMemoryTest.java`（4 条）；改 `noise/NoiseBus.java`
  （`WeakHashMap<Mob, HearingMemory> hearing`、循环体内先记录、`remember(...)` 改回返回
  `HistoryEntry` 以复用 `sequence`、新 `lastHeard`、`clear()` 一并清空并写明计数口径）、
  `noise/NoiseGameTest.java`（+5 条）、`DECISIONS.md`（**D100**：索引行 + 正文）。
  **没有新依赖、没有版本变更、没有 Mixin、没有客户端/渲染/网络包、没有新包。**
- **`/g2 noise` 未改**：现有格式已覆盖 kind/位置/响度/半径/来源；本切片加一行会把"基础设施"
  变成"读数改造"，没有需求支撑。
- **测试（JDK 25，本机 `.wt/s6-1-hearing`，head `eaf4525`）**：`build` **359 单测 / 43 类**，
  0 失败 0 错误 0 跳过（main 355/42 + 4）；`runGameTest`
  **`247 GAME TESTS COMPLETE`、`BUILD SUCCESSFUL`、无 `required tests failed`**
  （main 242 + 5）。新增 GameTest：盒内听见→六字段与 snapshot 一致且 `sequence` 与最新历史条目
  相同；盒外（竖直 13 格、距离 < 20 半径但超出 `r/2` 竖直半高）不记；第二次噪音覆盖
  （kind/位置/响度/`sequence+1` 逐项）；`clear()` 后为空；**半径内没有玩家时仍记录且
  `target` 仍为 `null`**（"记忆不是 target 的副产物"）。
- **反向验证（改坏 → 确认精确失败 → 恢复）**：只删掉 `hearing.put(...)` 一条语句 →
  **4 条精确失败**，原文：
  1. `a body inside the box must remember the noise it heard on tick 0`；
  2. `a body must remember a noise it heard even when no player is in reach, so that hearing does not depend on the reaction succeeding on tick 0`；
  3. `precondition: the first noise must reach the body on tick 0`（覆盖用例前置）；
  4. `precondition: the body must have heard the noise on tick 0`（clear 用例前置）。
  恢复后 `build` 359/359、`runGameTest` 247/247 全绿。**"盒外不记"那条结构上抓不到漏记**
  （它断言"没有"），如实不计入反向验证。
- **DEFERRED（明确不做）**：警觉状态迁移 / Goal / Sensor / SmartBrainLib 类型 / 任何 AI 优先级；
  听觉与视觉的仲裁；记忆的持久化（实体移除即回收是设计，不是缺口）；球形听觉（D95 仍是方盒）。
- **NOT RUN**：真实客户端、专服/多人、**AI 行为变化**（S6-2 未做，本切片不改变任何行为）、
  画面/粒子、寻路。`runGameTest` 跑在专用服务端上，**不构成实机 PASS**。
- **下一步（S6-2，需 owner 输入）**：`逻辑实现文档` §5.5/§7 的
  `CALM/SUSPICIOUS/SEARCHING/COMBAT/RETURN` **迁移条件没有给出**（响度阈值、重复噪音升级窗口、
  到达记忆点后的停留、丢失目标后的回落、听觉与视觉的优先级）。这些是玩法数值，不是实现细节；
  owner 给出之前不动 AI，也只在那时谈重量/半径阈值（当前 `EXPLOSION_BASE_LOUDNESS` /
  权重 / `MAX_RADIUS` 全部未改）。
- **CI**：`gh pr create` 仍撞 GraphQL TLS 超时，本条 PR 走 REST 建（#87）；
  **本轮没有取 CI 结论**，359/247 是本机实测值。

## 本轮同步（2026-12-14，**S5-3：只读噪音快照契约（S2C）**，PR #78，D97）

- **基线**：`origin/main` = **`122e4bb`**（#77 S5-2/D96 记录收尾），产品代码 **`05df83c`**（#76）。
  隔离 worktree **`.wt/s5-3`**，分支 `feat/20261214-s5-3-noise-snapshot`，产品提交 **`9fd166e`**，
  Draft PR **#78**。**没有**合并、没有 push `main`、没有动 `.wt/cloud-*` 或其它 worktree。
  程序组记录在本 docs 分支 `docs/20261214-s5-3-handoff`（worktree `.wt/s5-3-docs`），
  **不开 PR、不合并**。
- **为什么是这一项**：云端工作组要求先确认「服务端历史与客户端调试数据的范围、权限、同步契约」，
  再做 S5 的 HUD（PR **#75**）。S5-1/S5-2 已经把事件、模型、32 条有界历史做完了，但读数只有
  `/g2 noise` 与 `/g2 noise history` 两种**服务端文本**，客户端 HUD 拿不到任何数据——所以 HUD
  无法只靠"消费现有东西"完成。本切片只补**契约与服务端发送**，**不做任何客户端代码**。
- **契约（D97 的五条）**：
  1. **只读**：`g2xmc:noise_hud_v1` 只注册在 `PayloadTypeRegistry.clientboundPlay()`，全仓库
     **没有任何 `registerGlobalReceiver`**，也没有 serverbound 注册 → 客户端收到后没有任何东西
     可调，「不能改服务端状态」是**结构事实**，不是校验条款。
  2. **不做 C2S 订阅**：发送端是服务端定时器，所以**没有新入口、没有新 `RequestBudget` 通道**
     （`RequestBudget` 的用途是限**请求**，而这条路径没有请求）。想要"少收包"的客户端用默认关闭
     的开关即可达成，不需要额外通道。
  3. **内容与上限**：最近 **8** 条（`NoiseBus` 32 条窗口的**最新 8 条**，从旧的那端截断），
     oldest first；每条 kind（**显式线码**，未知码 `DecoderException` 拒绝、不降级）/ x,y,z
     （`double`，与 `Vec3` 逐位一致）/ radius / source（`Optional<UUID>`，环境噪音是 `empty`
     而不是 null）/ dimension（**每条都带**，≤128 字符，构建时丢弃超长条目）/ `sequence` /
     `gameTime`。**四重有界**：构建器切 8、record 构造器拒绝更长、解码器用 `PacketBounds.count`
     在读条目**之前**拒绝超限计数、维度串用 `PacketBounds.string` 限长。
     布局固定：将来加字段必须开新 payload id（加长包体会让老客户端读错位）。
  4. **权限**：`-Dg2xmc.noiseHud=true`（只有显式 `true`）**且** `commands/gamemaster`，从
     **服务端自己的权限集**读（`ServerPlayer#permissions()`），门控**先于建包**；
     第三层 `ServerPlayNetworking.canSend` 跳过没宣告 channel 的客户端（原版客户端）。
     **普通玩家永远收不到** —— 这就是给云端 HUD 的数据范围。
  5. **频率**：每连接 **≤1 包/20 tick**，**且**只有窗口与上次不同才发。两个条件都在发送端
     （不依赖调用方 modulo，换调用方也不会退化成一 tick 一包）。状态按连接存在
     `WeakHashMap`，断线/换维度/门控关闭 `forget`，`ServerState.reset` → `clearAll()`；
     **空窗口也发一次**（HUD 要能区分"现在没有噪音"和"我还没收到过"）。
- **落点（4 改 + 5 新，产品代码 9 文件）**：新 `net/NoiseHudPayload.java`（payload + 定宽 codec +
  `of(history)` 窗口构建器 + `latestSequence()`）、`noise/NoiseHud.java`（`sendAllowed` 纯谓词、
  `tick`/`refresh`/`deliver`、`Outcome` 五值、`snapshot()`、`forget`、`clearAll`）、
  `noise/NoiseHudGameTest.java`（7 条）、`src/test/java/dev/g2xmc/NoiseHudCodecTest.java`（10 条）、
  `NoiseHudGateTest.java`（13 条）；改 `noise/NoiseKind.java`（显式线码 + `byCode`）、
  `G2xmc.java`（clientbound 注册 + 每 tick 刷新 + 断线/换维度 forget）、
  `ServerState.java`（`clearAll` + 日志多一个计数）、`gametest/MockConnection.java`
  （`lastNoiseHud`）、`fabric.mod.json`（登记新 GameTest 类）、`DECISIONS.md`（**D97**）。
  **没有新依赖、没有版本变更、没有 Mixin、没有 client-only 类、`src/client/java` 一行未改。**
- **测试（JDK 25，本机 `.wt/s5-3`，head `9fd166e`）**：`cleanTest build --console=plain`
  **349 单测 / 41 类**，0 失败 0 错误 0 跳过（main 326/39 + 23）；`runGameTest --console=plain`
  **`All 240 required tests passed`**（`240 GAME TESTS COMPLETE IN 9.868 s`，main 233 + 7）。
  新增 GameTest：普通玩家（属性开）→ `DENIED` 且线上无包、属性未设（operator 权限集）→`DENIED`、
  属性开 + GAMEMASTER → 过门控（mock 连接无法 `canSend`，因此断言 `UNSUPPORTED` 而不是 `SENT`）、
  窗口上线且字段逐项正确 / 20 tick 内不重复 / 变化才发 / 读窗口不消费 `NoiseBus.history()`、
  32 条历史 → 线上恰好最新 8 条（首条 `#24`）、`forget` 后同窗口重发、
  `clearAll()` 计数 + `ServerState.reset` 真的清窗口。
- **反向验证（改坏 → 确认精确失败 → 恢复；每次只拆一处）**：
  1. **拆权限半**（`sendAllowed` → `return optedIn;`）→ `1 required tests failed`：
     `g2xmc:noise_hud_game_test_an_ordinary_player_is_refused_even_when_the_server_opted_in: a normal player must be refused even with the property set: expected DENIED, got UNSUPPORTED on tick 0`；
  2. **拆属性半**（只留 `hasPermission`）→ `1 required tests failed`：
     `g2xmc:noise_hud_game_test_without_the_property_even_an_operator_gets_nothing: an unset property must refuse an operator too: expected DENIED, got UNSUPPORTED on tick 0`；
     同一改动下单测也红：`NoiseHudGateTest > theGamemasterPermissionAloneIsNotEnough() FAILED —
     without the opt-in property even an operator gets nothing ==> expected: <false> but was: <true>`；
  3. **拆 20 tick 节流**（`if (false && …)`）→ `3 required tests failed`，含
     `…the_window_reaches_the_wire_once_per_period_and_on_change: a second refresh inside the period must not send: expected THROTTLED, got UNCHANGED on tick 0`；
  4. **拆"变化才发"** → `1 required tests failed`：
     `…the_window_reaches_the_wire_once_per_period_and_on_change: an unchanged window must not be resent after the period: expected UNCHANGED, got SENT on tick 0`；
  5. **拆构建端截断**（`int from = 0`）→ `1 required tests failed`：
     `…a_full_history_reaches_the_wire_as_the_newest_eight: Unknown internal error: a noise HUD packet carries at most 8 entries, was 32`；
  6. **拆解码端上限**（`PacketBounds.count` → `readVarInt()`）→ 单测红：
     `NoiseHudCodecTest > aCountAboveTheCeilingIsRefusedBeforeAllocating() FAILED — Unexpected exception type thrown, expected: <io.netty.handler.codec.DecoderException> but was: <java.lang.IndexOutOfBoundsException>`。
  六处恢复后重跑：349/349、240/240 全绿（`git status` 无残留、无 `false &&` / `int from = 0` 标记）。
- **一次偶发（如实记录，与本轮无关）**：本轮有一次整轮 `runGameTest` 挂在
  `SliceGameTest` 的 `a dead cow without attack_damage did not convert`（服务器 tick 里抛
  `AssertionError` 并写了 crash report），**同一次会话内立即复跑 240/240 全绿**。该用例不读
  S5-3 的任何代码（本切片不碰转化/cap/marker），已记入 `TODO.md` 的偶发清单。
  首次 `runGameTest` 另有一次因 yggdrasil public key 取不到（`Read timed out`）而失败，属网络，
  与代码无关，重跑即过。
- **CI**：**本轮没有取 CI 结论**（`gh pr create` 仍撞 GraphQL TLS 超时，改用 REST 建 PR #78）；
  349/240 是本机实测值，不用 CI 日志替代。
- **DEFERRED（明确不做）**：
  1. **HUD / 屏幕 / 渲染 / 键位 / 语言文案** → 云端工作组 **PR #75**；本 PR 不写任何客户端类，
     不引用其测试数，两边结果不可互相替代；
  2. **C2S 订阅 / 按需拉取**（决策上否决；要做得先给 `RequestBudget` 新通道 + 字节率口径）；
  3. 历史的按 kind 分桶/统计、持久化（D96 DEFERRED 原样保留）；
  4. 按玩家/按维度差异化窗口（当前是服务器级一份窗口）；
  5. 位置/半径的压缩编码（1 包/秒、~90 字节/条，不值得优化）。
- **NOT RUN**：**真实客户端**（`canSend` 在真实 Fabric 客户端上是否为真、能否解码、没有接收器时
  客户端如何处置）、**HUD 画面**（没有任何渲染证据）、**专服/多人**（一名 GAMEMASTER 每秒 1 包
  而普通玩家 0 包；`WeakHashMap` 在异常断线下的清理）、**原版（未装 mod）客户端**（理论上被
  `canSend` 拦住，但未观测）、**1 Hz 的手感**。`runGameTest` 跑在专用服务端 + mock 连接上，
  **不构成实机 PASS**；mock 连接无法 `canSend`，所以"过门控"是用返回码证明的，不是用包证明的
  （这一层由反向验证 1/2 钉住）。
- **给云端组的消费契约**（也写在 D97 正文里）：channel `g2xmc:noise_hud_v1`；codec 由 common
  入口注册，所以同 build 的客户端已具备解码能力；`entries()` 是 oldest-first，**可能为空、也可能
  少于 8 条**；排序/去重用 `sequence`（`latestSequence()` 给最新一条），不要用 `gameTime`；
  渲染/屏幕/键位/文案归云端组，本 PR 不提供任何客户端类或额外入口。
- **下一步**：等审核处置 #78；S5 服务端到此收口，剩下的是云端组的 HUD 画面与 S6 听觉状态机
  （届时才谈 `EXPLOSION_BASE_LOUDNESS`/权重/上限/窗口 32 的平衡）。

## 本轮同步（2026-12-14，**S5-2：Creeper 引信噪音 + 有界事件历史 + 换弹口径**，PR #76，D96）

- **基线**：`origin/main` = **`e237281`**（#74 docs），产品代码 **`5ab0d74`**（#73）。
  隔离 worktree **`.wt/s5-2`**，分支 `feat/20261214-s5-2-noise-followups`，
  产品提交 **`80f0675`**，其后一个 docs-only 提交 **`f363165`**（只写 PR # 与实测 head）。
  **没有**合并、没有 push `main`、**没有开 PR 以外的动作**，也没有动 `.wt/cloud-*` 或其它 worktree。
- **为什么是这三件事**：D94 的 DEFERRED 列了「换弹不受消音器」与「**Creeper 引信爆炸未接**」，
  D95 的 DEFERRED 又重述了「`NoiseBus` 事件历史/分桶」与同一条 Creeper 缺口。
  三条都是 S5 自己写下的未完成项，本轮收口（可视化**不**收口，已交云端工作组 PR #75）。
- **Creeper 为什么是真缺口**：被转化的苦力怕 = `NecromorphVariants.typeFor(CREEPER)` →
  `G2Entities.NECROMORPH_CREEPER` → `NecromorphCreeper extends Creeper`，靠**原版引信**扩散，
  从不经过 `NecromorphEntity#die`；而 S5-1 接的两个爆炸点是「slam 结算」与「`NecromorphEntity`
  的 BOMBER 自杀」。所以地图上最响的东西恰好是噪音框架看不见的那一个。
- **注入点（已用 `javap` 在 26.2 的解析 jar 上逐字核对）**：`CreeperMixin` @
  `Creeper#explodeCreeper` 的 `HEAD`。`private void explodeCreeper();`（描述符 `()V`），
  全类**只有一个**同名方法，调用点**只有一处**（`Creeper#tick` 里 `swell >= maxSwell` 之后）。
  **否决 `ServerLevel#explode`**：它是全游戏所有爆炸的漏斗，要在里面认出一种实体就得对每一发爆炸
  做 `instanceof` 过滤，过滤器错一个判断就会把无关爆炸静默算到苦力怕头上——正是 D95 刚修过的缺陷；
  `explodeCreeper` 体内「这是谁的爆炸」的答案是 `this`，不需要过滤。选 `HEAD` 不选 `TAIL`：
  `HEAD` 在 `dead = true` / `discard()` **之前**，实体还是世界的正常成员。
  **不 `@Shadow` 任何原版字段**（只读 `level()`/`position()`/`getUUID()` + 自己类上的标志）。
- **作用域与配置**：先判 `NecromorphCreeper`（原版苦力怕立刻返回），再判
  `level() instanceof ServerLevel`（物理客户端惰性；单人世界里逻辑服务端与客户端同 JVM 不同 level，
  所以只发一次）。因此注册在 **common** 配置（`g2xmc.common.mixins.json` 的 `mixins` 数组），
  不是 server-only —— 与 `FoodDataMixin`/`InventoryMixin` 同一条理由，并由
  `MixinEnvironmentTest` 新增的一条守卫钉住「environment `*` + 该包 + `mixins` 数组 + 只注册一次」。
  `defaultRequire: 1`，目标找不到就启动即失败。
- **一次爆炸一条**：来源 = 该实体 UUID，位置 = 实体位置，响度复用 D94 共享锚点（20 格）；
  「一次」由 `NecromorphCreeper#claimFuseNoise()` **声明**（第二次返回 `false`），
  不是从原版控制流推断。与 `DangerZones` / `NecromorphEntity#die` 无交集，不重复计费。
  不走引信、被玩家直接打死的 `NecromorphCreeper` **不爆炸也不发噪音**（原版语义，不是新行为）。
- **事件历史**：`NoiseBus.HISTORY_LIMIT = 32`、内部 `Deque<HistoryEntry>`、FIFO 淘汰最旧、
  `history()` 返回 `List.copyOf` **只读副本**、`clear()` 与最近记录一起清空（`ServerState.reset`
  已经调它）。条目 = `(sequence, gameTime, snapshot)`：`sequence` 单调且 `clear()` 归零，
  是唯一可靠的**顺序**依据（GameTest 的 level `gameTime` 是冻结的），`gameTime` 供操作者对日志。
  `clear()` 返回值口径从「有记录 1」改成「丢掉的**条数**」——在 0/1 旧语义上完全兼容
  （`SliceGameTest` 的 `clear() == 0` 断言未改），但多记了「丢了多少」。
- **`/g2 noise history`**：仍挂 `G2Permissions::debug`；`noise` 原行为不变（打印最近一条），
  新增子命令打印整个窗口。每行含 **kind / 位置 / 半径 / 来源 / 时间**（`#sequence` 与 `t=` 并列）。
  行格式抽成包私有纯函数 `G2Commands.describeNoiseHistory`，因此不需要命令源或世界就能单测。
  空历史打印「噪音历史: 无记录」。
- **换弹口径（D96 决定，关闭 D94 DEFERRED 1）**：**保持「换弹不受消音器影响」**，因子恒 `1.0`，
  现有两条 GameTest（因子 1.0 / 受消音与裸枪半径相同）**原样保留、未弱化**。
  理由：消音器压的是**枪口报告**，弹匣入位是机械声；把换弹也压下去等于让消音器顺带送一份隐蔽收益，
  那是玩法平衡决定，计划书没有要求。该条从 **DEFERRED 升级为已决定的行为**：要反转必须新开决策写明理由。
- **落点（7 改 + 2 新，产品代码 9 文件）**：新 `mixin/server/CreeperMixin.java`、
  `src/test/java/dev/g2xmc/command/NoiseHistoryOutputTest.java`；改 `noise/NoiseBus.java`、
  `entity/NecromorphCreeper.java`、`command/G2Commands.java`、`noise/NoiseGameTest.java`、
  `resources/g2xmc.common.mixins.json`、`src/test/java/dev/g2xmc/MixinEnvironmentTest.java`、
  `DECISIONS.md`（**D96**）。**没有新依赖、没有版本变更、没有 client-only 类，
  没有改权重/半径/上限，没有改枪声与换弹的事件参数。**
- **测试（JDK 25，本机 `.wt/s5-2`，head `80f0675`）**：`cleanTest build --console=plain`
  **326 单测 / 39 类**，0 失败 0 错误 0 跳过（main 319/38 + 7）；`runGameTest --console=plain`
  **`All 233 required tests passed`**（`233 GAME TESTS COMPLETE`，main 229 + 4）。
  新增 GameTest：真实 `NecromorphCreeper` 引信爆炸（`spawnBody` → `ignite()` → 逐 tick 推进真实
  `Creeper#tick` → 断言恰好一条 EXPLOSION、kind/响度/因子/来源/**引爆前记录的位置**/维度/半径 20/
  历史 1 条 + 第二次 `claimFuseNoise()` 被拒）、**原版苦力怕对照**（先断言**确实炸了**，再断言
  0 发射、`last()` 与历史皆空）、历史有界/FIFO/顺序（连发 40 → 停在 32、最旧是第 9 条、
  最新是第 40 条、相邻 `sequence` +1、**按位置**验证被淘汰的正是最前 8 条）、
  `clear()` 连历史一起清（`== 3` → 皆空 → 再 `== 0` → `sequence` 从 0 重开）。
  新增单测 7 条：`NoiseHistoryOutputTest` 6 条（行格式逐项 / 无来源打印「无来源」且不出现 `null` /
  行序=条目序 / 空历史 0 行 / `HISTORY_LIMIT == 32` / 清空后为空且不超窗口）+
  `MixinEnvironmentTest` 1 条（mixin 登记守卫）。
- **反向验证（改坏 → 确认精确失败 → 恢复；每次只拆一处）**：
  1. **删掉 Creeper 的 emit**（注释掉 `CreeperMixin` 里那条 `NoiseBus.emit`，其余判定保留）→
     `1 required tests failed`：
     `g2xmc:noise_game_test_a_necromorph_creeper_fuse_emits_one_explosion_event: one fuse detonation must emit exactly one noise event, emitted 0 on tick 0`；
  2. **破坏历史上限**（删掉 `remember` 里的 FIFO trim）→ `1 required tests failed`：
     `g2xmc:noise_game_test_the_noise_history_keeps_the_newest_emissions_in_order: the history must stop at 32 entries, kept 40 of 40 on tick 0`；
  3. **把 `CreeperMixin` 从 common 配置摘掉**（新守卫自身的反向验证）→ `5 tests completed, 1 failed`：
     `MixinEnvironmentTest.theCreeperFuseMixinLoadsWhereTheLogicalServerRuns() … CreeperMixin must be registered in a mixin config: an unregistered mixin compiles fine and silently stops the creeper fuse from emitting noise ==> expected: <true> but was: <false>`。
  三处恢复后重跑：`cleanTest build` 326/326、`runGameTest` 233/233 全绿，`DecisionsIndexTest` 6/6。
- **CI**：本轮**没有**取 CI 结论（`gh` 在本机的 Go TLS 握手仍超时，改用 REST 建 PR）；
  326/233 是本机实测值，不用 CI 日志替代。
- **DEFERRED（明确不做）**：
  1. **UI / 可视化 / HUD** → **云端工作组 PR #75**，本 PR 不碰、也不引用其测试数；本切片只做
     聊天栏文本读数；
  2. 球形听觉 / 以爆炸点为中心（仍走 D95 的方盒 + 离怪最近，一行未改；属 S6）；
  3. `BLOCK` / `HURT` 仍无发射点；声音/音量未改；
  4. 历史的按 kind 分桶/统计、历史下发客户端、历史持久化。
- **NOT RUN**：实机/画面（真实客户端上的引信听感、`/g2 noise history` 在真实聊天栏的排版、
  爆炸是否真的把尸变体引向目标）、专服/多人、**Mixin 在单人世界的实机加载**、
  数值平衡、历史窗口 32 的手感。`runGameTest` 跑在专用服务端上，**不构成实机 PASS**。
- **下一步**：等审核处置 #76；S5 的服务端部分到此收口，剩下的是云端组的可视化和 S6 听觉状态机
  （届时才谈 `EXPLOSION_BASE_LOUDNESS`/权重/上限的平衡）。

## 本轮同步（2026-12-14，S5 目标侧：#73 的 D95 记录 + 计数口径修正，docs 分支 `docs/20261214-noise-targets`）

- **背景**：S5-1（#69，`1ca95b1`）合入后，云端独立二审给出 **P2**：`NoiseBus.emit` 的重定向循环
  用 `mob.entityTags().contains("g2_infected")` 过滤，而**没有任何实体带这个标签**（项目打的是
  `Necromorphs.TAG = "g2_necromorph"`）。所以「爆炸事件已发出」**不等于**「尸变体会响应」——
  D94 决策 8 声称的 AI 可观察增量在 main 上**实际上没有发生**。修法在 **#73**
  （`fix/20261214-noise-targets` / `.wt/noise-targets`，head **`3f4bd4d`**，实测基线 `fcf42e3`，
  基线 main `010b7a4`，**Draft，已 APPROVE，未合并**），决策记为 **D95**。
- **本轮范围：只收 docs**。worktree `.wt/noise-targets-docs`，分支
  `docs/20261214-noise-targets`，基线 main **`010b7a4`**（= #72 squash）。**没有开 PR、没有合并、
  没有 push `main`**；**没有动 `.wt/noise-targets`**，也没有改任何产品代码/测试。
- **改动（5 文件）**：
  1. `DECISIONS.md`：新增 **D95**（索引行 + 正文，anchor 与正文标题一致）+ **D94 索引行**状态改为
     「已随 #69 合入 main `1ca95b1`」+ D94 正文尾部追加**「更正（见 D95）」**段（原文不动，
     旧 Draft head 保留为历史证据）。
  2. `handoffs/program/HANDOFF.md`：PR 表加 **#73** 行、**修正 #70 的计数**、新增
     「计数与 SHA 的对应」小段、S5 状态与阻塞项 8 补 D95、本节。
  3. `handoffs/program/TODO.md`：进行中加 #73；新增 **N-4 实机判据**条目（交测试组）；
     新决策编号改为 **D96**。
  4. `handoffs/program/PLAN.md`：已完成基线加 S5 目标侧修正、技术主线第 3 条改写、
     新增不变量 **「事件记录 ≠ 目标响应（D95）」**、决策索引加 D95 / 新号 D96，
     并写明「D95 是本分支手写的唯一例外、合入时整段丢弃本分支版本」。
  5. `handoffs/program/PROMPT.md`：基线加 #73/#95、计数口径一行、新号 D96。
- **D95 的五条口径（详见 `DECISIONS.md`）**：
  1. 统一尸变体判定用 **`mob instanceof NecromorphMob`**（不是 `g2_infected` 字符串）——五个身体
     类型 `NecromorphEntity`/`Skeleton`/`Spider`/`Creeper`/`Enderman` 都 `implements NecromorphMob`，
     所以**正常生成/转化/精英/Boss/变种一次性全覆盖**；标签写错不会编译失败，正是本条缺陷本身。
  2. **保留旧目标规则**：以事件为中心的 `2r × r × 2r` 方盒（爆炸 20 格 → **40×20×40，不是球形**），
     盒内每只 Mob 挑**离自己最近**的存活玩家（**不是离爆炸最近**）。改成球形/靠爆炸点属**新设计**。
  3. **倒地玩家不得被选为目标**：最近玩家筛选加 `Necromorphs::canAttack`，**在 `setTarget` 之前**——
     因为 `Mob.setTarget` 会经 `asValidTarget`（26.2 `Mob.java:249-251`）把倒地/创造/旁观者
     **静默丢掉**，只靠它就等于让这只 Mob 一个目标都没有（D83 的收口）。
  4. **事件记录 ≠ 目标响应**：`NoiseBus.last()` / `/g2 noise` / 快照只能证明事件与模型，
     不能证明有身体响应；声明目标响应必须断言 Mob 的**实际目标**，且夹具玩家必须真的可被选为目标
     （创造/旁观夹具 = 假绿）。
  5. **N-4 实机判据（交测试组，`NOT RUN`）**：见 `TODO.md` 同名条目——同层盒内放正常生成的尸变体，
     两名玩家「离爆炸更近 / 离怪更近」，触发爆炸后**断言实际目标 = 离怪更近者**；
     **不要**用寻路是否走到当证据，**不要**用事件/半径当证据；**真正的球形听觉另立设计**（属 S6）。
- **测试（#73，本机 `.wt/noise-targets`）**：在 head **`fcf42e3`** 上实测 `build` **319 单测 / 38 类**、
  `runGameTest` **`All 229 required tests passed`**（main 的 227 + 本条 2，本条不加单测），
  该 head 的 CI **5/5 全绿**（`build` 与 `gametest` job 均 `success`）。
  **三条反向验证**（每次只拆一处）：① 过滤改回 `g2_infected` → `was null on tick 0`；
  ② 删 `.filter(Necromorphs::canAttack)` → `targeted null on tick 0`；
  ③ 完全去掉类型过滤 → 「普通僵尸目标不得移动」那条红。原文见 D95 正文。
- **head 已在记录期间前进（必须知道）**：写记录时 PR head 变成了 **`3f4bd4d`**
  （`fix: clean up the noise targeting fixtures and correct the retarget comment`，2026-12-14 推送）。
  核对结果：**仍是 2 个文件**（`NoiseBus.java` / `NoiseGameTest.java`，PR `changed_files=2`）、
  仍是 `instanceof NecromorphMob` + `Necromorphs::canAttack` + `2r × r × 2r` 方盒 + 离怪最近、
  仍是 **8 条 `@GameTest`**（方法名逐字一致）、三条反向验证引用的断言文案逐字未变，只多一个
  `dropPlayers` 辅助。**319/229 没有在本机对 `3f4bd4d` 复跑**；该 head 的 CI 随后已 **5/5 全绿**
  （`build` / `gametest` / `Analyze Java` / `CodeQL` / `python-tools`），即该 head 上两套测试都通过，
  但**具体条数仍以 `fcf42e3` 的实测 319/229 为准**（不从 CI 日志取数）。
- **本轮 docs 分支验证（JDK 25，`.wt/noise-targets-docs`，基线 `010b7a4`）**：
  1. `cleanTest test --tests dev.g2xmc.DecisionsIndexTest` → **6/6 PASSED**
     （XML 记 `tests=6 failures=0 errors=0 skipped=0`），即 D95 索引行 ↔ 正文标题/日期一致。
  2. **反向验证两条（改坏 → 精确失败 → 恢复）**：
     - 把 D95 索引锚点改成 `#d95--broken-anchor` → `indexLinksAndDatesMatchTheBody` 红：
       `D95 index anchor must target its own heading ==> expected: <d95--噪音目标侧的尸变体判定与最近玩家口径d94-更正> but was: <d95--broken-anchor>`；
     - 删掉 D95 索引行 → **3 条红**：`index rows and numbered entries must be one-to-one ==>
       expected: <89> but was: <88>`、`D95 index row must contain a section link ==> expected: not <null>`、
       `DECISIONS.md has entries with no index row: [95] — add them to 索引…`。
     两处恢复后重跑 **6/6 全绿**，`DECISIONS.md` 回到逐字节一致。
  3. `build --console=plain` → **BUILD SUCCESSFUL**，`build/test-results/test/TEST-*.xml` 汇总
     **38 类 / 319 用例 / 0 失败 0 错误 0 跳过**，与 main `010b7a4` 的 319/38 一致
     （本分支不改产品代码，也不新增测试）。
  4. `runGameTest` 在**本分支没有跑**（`NOT RUN`）：本分支相对 main 只改 `DECISIONS.md` 与
     `handoffs/program/*.md`；**229** 是 #73 的 `fcf42e3` 上的结论，**227** 是 main 的结论，
     都不声称在本分支复跑。
- **D95 的残余（仍未收口）**：① **球形听觉/以爆炸点为中心**未做（属 S6，需另立决策）；
  ② 创造/旁观玩家过滤仍由 `Mob.asValidTarget` 兜，未显式排除（多人服玩法问题）；
  ③ `NoiseBus` 仍只留最近一条、服务器级静态量，无历史/分桶/可视化；
  ④ **Creeper 引信爆炸仍未接 `NoiseBus`**（原版苦力怕爆炸不经总线，仍 DEFERRED）。
- **未验证 / 不声称（全部 `NOT RUN`）**：**实机 / 画面**（`/g2 noise` 文案、NOTE 粒子、
  AI **是否真的走向**目标——GameTest 断言的是「目标被写成谁」，不是寻路/视线/实际追击）、
  **专服 / 多人**、**N-4 实机判据**、**数值平衡**（#73 没改任何数值）。
  GameTest 跑在专用服务端上，**不构成实机 PASS**。
- **决策编号**：**D95 已被 #73 占用**，所以**新编号从 D96 起**（D91=#67、D92=S4-4a、
  D93=S4-4b-1、D94=#69、D95=#73）。下面旧同步节里那句「新决策编号从 D95 起」是**当时**的事实，
  按「不重写旧条目」保留，不要照它取号。
- **未做**：未合并 PR #73、未开 PR、未 push `main`、未改 Draft 标记、未改版本/依赖；
  未改根 `HANDOFF.md`、未改 `handoffs/review.md`/`test.md`/`art.md`/`security` 文件，
  未碰 `.wt/noise-targets` 与其它 worktree。
- **下一步**：**#73 合入后**由测试组按 N-4 判据在 main 上实机；合入时本 docs 分支的 D95 必须
  **整段丢弃、改用 main 的版本**（否则重复编号，`decisionNumbersAreUnique` 会红）。
  开发侧下一步仍是 `TODO.md` 的 S5-2（Creeper 引信 → 换弹口径 → 可视化 → 事件历史 → 平衡）。

## 本轮同步（2026-12-14，docs 分支并入 main `1ca95b1`：#69 已合入，#70/#71 记录保留）

- **背景**：`docs/20261213-s5-handoff`（`.wt/s5-docs`）是 S5-1 的**记录分支**（不开 PR、不合并，
  由 director 统一处置）。它原本基于 `fda59c1`（其父 `3290503`），里面写的 #69 是「Draft、
  feature tip `da87d27`」的旧快照；而 #69 已被 owner 以 squash 合入 main `1ca95b1`，
  #70（`661c160`）、#71（`8fae734`）也已在 main。本轮只做一次**普通 merge** 把本分支对齐到真实状态。
- **操作**：`git status` 确认工作树干净（无未提交改动、无半反证残留）→ `git fetch origin --prune`
  → `git merge origin/main`（`1ca95b1`）。**普通 merge，无 rebase、无 force-push、未改任何已发布
  提交信息**。产出 merge commit **`4fdd6e0`**（父母 `fda59c1` + `1ca95b1`），随后一个只改本节
  前后标题措辞的 **`f6faa98`**；分支 tip 以 `git log` 为准（本轮记录提交 `fda59c1..f6faa98`）。
- **冲突（3 个文件）与处置**：`handoffs/program/HANDOFF.md`、`PROMPT.md`、`TODO.md` 是两侧都新增
  段落/表格行，`handoffs/program/PLAN.md` 自动合并（#70/#71 没碰它）。处置原则：
  **两侧都保留，不丢任一侧**——
  1. **#70/#71 的 D91 测试补强记录整段保留**：PR 表的 `#70` 行（含首次 `build` 挂在 GitHub 侧
     工件上传 `The server is busy.`、重跑后 CI 5/5 的原始经过）、`本轮同步（2026-12-14，D91 云端
     复核的测试缺口…）` 一整节（含三条反向验证失败原文），以及 `TODO.md` 的 #70 条目与
     `PROMPT.md` 的 #70 摘要。这些只把状态从「Draft」改成「已合入 `661c160`」，事实与原文一字不动。
  2. **S5-1 记录保留**：下面 `上一轮同步（S5-1 落地时…）` 一节（落点、D94 八条口径、三条反向验证
     原文、方法记录）原样保留，只把「Draft / 未合并 / feature tip `da87d27`」改成
     「feature head `9a8da8a` → 已合入 main `1ca95b1`」。
  3. **基线 / 计数 / 状态改为事实**：main `1ca95b1`、`build` 319 单测 / 38 类、
     `runGameTest` `All 227 required tests passed`；`#70` 只改既有 3 条用例、`#71` 只改 handoffs，
     所以两者都不改计数。
- **D94 不复制**：`DECISIONS.md` 的 D94 索引行与正文随 #69 在 main；本分支**上一版没有复制**
  （避免合并前索引/正文漂移），本次 merge 后由 main **原样带入**，依旧没有任何手工抄写。
  新决策编号从 **D95** 起（D91/D92/D93/D94 已占用）。
- **三条反向验证原文保留**（S5-1 落地时的证据，逐字未改）：
  1. **枪声乘数**（`Hitscan` 改回预乘）→ `2 required tests failed`：
     `g2xmc:attachment_game_test_the_suppressor_lowers_the_noise_of_areal_shot: the suppressor must not rewrite the weapon's own loudness, got 0.35 on tick 0`
     与 `g2xmc:noise_game_test_the_suppressor_lowers_only_the_shot_event: the suppressor must not rewrite the weapon's loudness, carried 0.35 on tick 0`；
  2. **换弹 emit 删掉** → `2 required tests failed`：
     `g2xmc:noise_game_test_the_snapshot_outlives_the_action_until_the_reset: the bus must report the latest emission on tick 0`
     与 `g2xmc:noise_game_test_a_real_reload_emits_one_unsuppressed_event: one reload must emit exactly one noise event, emitted 0 on tick 0`；
  3. **爆炸 emit**（`DangerZones` 结算处）删掉 → `1 required tests failed`：
     `g2xmc:noise_game_test_a_real_explosion_emits_one_explosion_event: one strike must emit exactly one noise event, emitted 0 on tick 0`。
- **验证（JDK 25，本机 `.wt/s5-docs`，merge 后）**：
  1. `cleanTest test --tests "dev.g2xmc.DecisionsIndexTest" --console=plain` → **6/6 PASSED**
     （`build/test-results/test/TEST-dev.g2xmc.DecisionsIndexTest.xml` 记
     `tests=6 failures=0 errors=0 skipped=0`），与 main 的 `DECISIONS.md`（含 D94 正文）一致。
  2. `build --console=plain` → **BUILD SUCCESSFUL**，`test` 任务 **319 个用例 PASSED / 0 FAILED**
     （日志 `319 PASSED`、`0 FAILED`），与 main `1ca95b1` 的 319 单测一致——merge 带入的产品代码
     在本分支上能编译且单测全绿。
  3. `runGameTest` 在**本分支没有跑**（`NOT RUN`）：本分支相对 main 只改 `handoffs/program/*.md`，
     227 项 GameTest 的结论取自 main `1ca95b1` 的合并记录，不声称在本分支复跑。
- **未做 / 不声称**：未合并、未开 PR、未 push `main`、未改版本/依赖、未新增 Mixin；
  未改根 `HANDOFF.md`、未改 `DECISIONS.md`、未碰 review/test/art/security 文件与其它 worktree。
  真实客户端/专服/多人/画面仍未跑（`NOT RUN`）——GameTest 与单测都不构成实机 PASS。
- **下一步（S5-2）**：Creeper 引信爆炸接 `NoiseBus`、换弹是否受消音器（DEFERRED）、噪音可视化/HUD、
  事件历史与分桶、玩法平衡（等 S6 听觉状态机）。前向引用一律标「正文在 #69/main」。

## 再上一轮同步（2026-12-13，S5-1 落地时：噪音事件模型与可插拔 NoiseModel，PR #69）

- **背景**：S4（D89）的消音器只在**调用点**预乘响度（`mc.noise() * attachments.noiseMultiplier()`），
  事件在总线上不可见；`NoiseBus.radius(loudness, kind)` 是写死 `switch` 的占位模型（无上限、无替换点）。
  S5-1 只做事件与模型这一层：枪声/换弹/爆炸走同一个 `NoiseEvent`，S4 的消音器接到同一模型上。
  基线 `main` `3290503`（#68 只改文档）；worktree `.wt/s5-noise`，分支
  `feat/20261213-s5-noise-model`，feature head **`9a8da8a`**，已由 owner 以 squash 合入
  main **`1ca95b1`**（PR #69）。
- **落点**（11 改 + 6 新）：新增 `noise/NoiseEvent.java`（record：kind / position / dimension
  `Identifier` / source `Optional<UUID>` / baseLoudness / multiplier，构造器逐字段校验）、
  `NoiseModel`（`loudness` + `radius` 两个方法，纯 / 有界 / 完备三条契约）、`NoiseSnapshot`
  （事件 + 结果；违反契约的模型在这里被拒并**点名**），`WeightedNoiseModel`（权重表是构造参数，
  `DEFAULT` = FIRE 1.4 / RELOAD 0.6 / MOVE 0.5 / BLOCK 0.8 / SKILL 1.0 / HURT 0.7 / EXPLOSION 2.5；
  `radius = min(128, loudness x weight x 8)`）、`NoiseGameTest`（6 条）、`NoiseModelTest`（15 条）。
  改 `NoiseBus`（事件入口 + `resolve` + `model()`/`setModel`/`last()`/`lastLoudness()`，删掉
  `radius(loudness, kind)`）、`NoiseKind`（新 `EXPLOSION`）、`Hitscan`、`WeaponActions`、`QuickMelee`、
  `SkillExecutor`、`DangerZones`、`NecromorphEntity`、`G2Commands`（`/g2 noise` 打印整个快照）、
  `AttachmentGameTest`（S4 断言按新口径改写）、`fabric.mod.json`（登记 `NoiseGameTest`）。
  **没有新依赖、没有版本变更、没有新增 Mixin、没有 client-only 类。**
- **口径（`DECISIONS.md` **D94**；索引行与正文随 #69 合入 main `1ca95b1`，本 docs 分支 merge 后
  是同一份、无手工复制）**：
  1. 事件是输入、模型是结果：发射点只陈述事实（kind/位置/维度/来源/基础响度/乘数），不计算半径；
     `NoiseSnapshot` 是消费者读的唯一值。
  2. 基础响度与配件因子**分开**：预乘会让「这把枪本来安静」与「这一枪被消音」不可区分，因子为 0 还会
     静默删掉事件；`x1.0` 在 IEEE-754 下精确，所以「没配件」是逐位相同的结论。
  3. 非法值拒绝、不 clamp；唯一由**模型**兜的边界是半径上限（128 格）——否则合法但荒谬的响度会变成
     `Infinity`，而无限半径等于「整层所有尸变体都听见」。
  4. 默认模型保留占位数值逐位不变（手枪 11.2 / 换弹 2.4 / 技能 8.0 与 11.2 格），唯一新数字是
     `EXPLOSION`（20 格）。
  5. **枪声走消音器**：因子进事件，伤害/射程/穿甲/散布不看它；`Hitscan.fire` 保留无因子重载，
     `SliceGameTest` 的两处调用一行未改。
  6. **换弹不受消音器（DEFERRED）**：`RELOAD` 事件因子恒 1.0，并有两条 GameTest 把这条决定钉成行为。
  7. **爆炸新增事件，是本期唯一故意的 AI 可观察增量**：`DangerZones` 的 slam 结算（来源 = caster）
     与 `NecromorphEntity` 的 BOMBER 自爆（来源 = 该实体）此前**完全不发噪音**；D95 之后，
     20 格内的 `NecromorphMob` 会改目标到**离自己最近**的活着的可攻击玩家（旧 `g2_infected`
     过滤实际没有实体匹配，见 D95）；枪声/换弹/近战/技能的事件参数逐位不变。
  8. 生命周期沿用 D34：模型与最近快照都是服务端级静态量，`ServerState.reset` → `NoiseBus.clear()`
     连模型一起丢，测试装的模型不会漏进下一个世界。
- **测试（JDK 25，本机 `.wt/s5-noise` feature head `9a8da8a`）**：`cleanTest build` **319 单测 / 38 类**，
  0 失败 0 错误 0 跳过（main 304 + 15）；`runGameTest` **`All 227 required tests passed`**
  （main 221 + 6）；`cleanTest test --tests dev.g2xmc.DecisionsIndexTest` **6/6 PASSED**。
  这两个计数随后由 #69 的 squash 合并成为 main `1ca95b1` 的实际基线。
  **本 docs 分支**（`.wt/s5-docs`）只改 `handoffs/program/*.md`，`DECISIONS.md` 与产品代码零改动，
  因此落地时只跑了 `cleanTest test --tests dev.g2xmc.DecisionsIndexTest` **6/6**
  （`build/test-results/test/TEST-dev.g2xmc.DecisionsIndexTest.xml` 记 `tests=6 failures=0`）；
  本次 merge 到 `1ca95b1` 后又跑了一遍同一目标，仍 **6/6**，另跑了完整 `build`
  （**319 PASSED / 0 FAILED**，见上一节）；`runGameTest` 在本分支仍**没有**跑，不声称它跑过。
- **反向验证（改坏 → 确认精确失败 → 恢复；每次只拆一处）**：
  1. **枪声乘数**：`Hitscan` 改回预乘 → `2 required tests failed`：
     `g2xmc:attachment_game_test_the_suppressor_lowers_the_noise_of_areal_shot: the suppressor must not rewrite the weapon's own loudness, got 0.35 on tick 0`
     与 `g2xmc:noise_game_test_the_suppressor_lowers_only_the_shot_event: the suppressor must not rewrite the weapon's loudness, carried 0.35 on tick 0`；
  2. **换弹 emit** 删掉 → `2 required tests failed`：
     `g2xmc:noise_game_test_the_snapshot_outlives_the_action_until_the_reset: the bus must report the latest emission on tick 0`
     与 `g2xmc:noise_game_test_a_real_reload_emits_one_unsuppressed_event: one reload must emit exactly one noise event, emitted 0 on tick 0`；
  3. **爆炸 emit**（`DangerZones` 结算处）删掉 → `1 required tests failed`：
     `g2xmc:noise_game_test_a_real_explosion_emits_one_explosion_event: one strike must emit exactly one noise event, emitted 0 on tick 0`。
  三处恢复后 `git status` / `git diff --stat` 与反向前逐字一致（11 改 +248/−61、6 新），再跑完整
  319/227 全绿。
- **方法记录（可复用）**：Fabric 的 `-Dfabric-api.gametest.filter=<资源选择器>`
  （`GameTestSystemProperties.FILTER`）能只跑匹配的用例，测试 id 形如
  `g2xmc:<snake(类名_方法名)>`（如 `g2xmc:noise_game_test_*`），支持 `*`/`?`；
  经 `JAVA_TOOL_OPTIONS` 传给被 fork 的 run JVM 即可，**不必改 `build.gradle`**。本轮三次反向验证
  各约 25–35 s（整轮 227 项约 36 s，两者都不慢，但过滤能立刻指出是哪一条红）。
- **`PROGRESS.md` 未改**：它最新一条仍是 2026-12-13 的 S3c（D85），S4 的 #56/#61/#64/#65、#67 的 D91
  与本轮 S5-1 都没进过它；只补一行会让它更不一致，重写 S3c/S4 那一段属无关大改，留待单独一轮。
- **未验证 / 不声称（全部 NOT RUN / DEFERRED）**：真实客户端与画面（`/g2 noise` 新文案、NOTE 粒子、
  AI 是否真的走向噪音）、专服 / 多人、数值平衡（爆炸锚点 1.0 / 权重 2.5 / 上限 128）、
  **Creeper 引信爆炸未接**（原版苦力怕爆炸不经 `NoiseBus`）、换弹受不受消音器影响（DEFERRED）、
  声音/音量未改（消音器只改 AI 可听半径与调试读数）、`BLOCK`/`HURT` 仍无发射点。
  GameTest 跑在专用服务端上，**不构成实机 PASS**。
- **未做（落地当时）**：未合并、未 push `main`、未改 Draft、未改版本/依赖、未新增 Mixin；
  未碰 review/test/art/security 文件与其它 worktree。程序组记录在本 docs 分支
  `docs/20261213-s5-handoff`（worktree `.wt/s5-docs`），**D94 的索引行与正文随 #69，本分支当时
  没有复制**（复制会让索引/正文在合并前漂移并在合并时冲突）；#69 合入后由 merge 原样带入。
  **已知盲区（仍在）**：`DecisionsIndexTest` 只校验 `DECISIONS.md`、**不读 `PLAN.md`**，
  所以下面 `PLAN.md` 决策索引里的 `D94=#69` 这一行没有任何机器检查（D94 正文现在已在
  `DECISIONS.md`，所以漂移风险只剩 `PLAN.md` 的索引行本身）。

## 上一轮同步（2026-12-14，D91 云端复核的测试缺口：恢复前断言，PR #70 → main `661c160`）

- **复核提出（非阻塞）**：D91（#67）把 `removeItemNoUpdate` / `clearContent` 算作独立行为覆盖，
  但两条 GameTest 都是「移除/清空 → **用已挂钩的 `setItem` 恢复** → 断言进食取消」。
  恢复这一步自己就会递增版本，所以删掉 remove/clear 的注入点，两条用例**依然是绿的**；
  `pickSlot` 那条只有「进食没被取消」的**否定**断言，注入点被删同样绿——缺正向覆盖。
- **改法（只改测试）**：`SliceGameTest` 的三条既有用例，+57/−2，不新增用例：
  1. `aSameTickSlotRemovalAndRestoreCancelsTheEat`：`removeItemNoUpdate(0)` 之后、**恢复之前**
     （槽仍为空）断言 `version(0) == beforeRemoval + 1`；恢复后再断言 `== afterRemoval + 1`，
     说明恢复是**第二次**写入、各计一次。
  2. `aSameTickInventoryClearAndRestoreCancelsTheEat`：同样在恢复前断言被吃槽 `+1`，
     并额外断言无关的 5 号槽也 `+1`（钉住整体覆盖 `bumpedAll`，不是只顺手记了 0 号槽）。
  3. `aPickSlotAwayFromTheEatenSlotKeepsTheEat`：先断言 `getSelectedSlot() == 1`
     （`getSuitableHotbarSlot()` 的空热键槽），再断言**被交换的两个槽各 `+1`**（目标 1 号、源 5 号），
     同时保留「被吃槽 0 号版本不变」——这三条合起来就是「注入点存在且只标它真正写过的槽」。
  断言用**精确值**而非 `>`：GameTest 方法体在同一个服务端 tick 内跑完，不会插入别的写入，
  精确值同时钉住「一次写入只记一笔」。原断言全部保留，没有删除/放宽。
- **测试（JDK 25，本机 `.wt/d91-tests` head `440a554`）**：`clean build --console=plain`
  **304 单测 / 37 类**，0 失败 0 跳过；`runGameTest --console=plain`
  **`All 221 required tests passed`**（`221 GAME TESTS COMPLETE`）。与 main 一致——本 PR 不加用例。
- **反向验证（三次各删一个 `@Inject`，每次失败数恰好 1，恢复后重跑全绿）**：
  1. 删 `removeItemNoUpdate` 注入点 →
     `removeItemNoUpdate must bump the eaten slot on its own, before any restore, was 0 -> 0 on tick 0`；
  2. 删 `clearContent` 注入点 →
     `clearContent must bump the eaten slot on its own, before any restore, was 0 -> 0 on tick 0`；
  3. 删 `pickSlot` 注入点 →
     `pickSlot must mark the slot it writes with items.set, was 0 -> 0 on tick 0`。
  恢复后 `git diff` 确认 `InventoryMixin.java` 与 `origin/main` 逐字节一致；PR 只有
  `SliceGameTest.java` 一个文件。
- **范围**：**test-only**。不改产品代码、不改注入点、不改 `CombatSlotVersions`/`CombatEating`
  行为；不改版本/依赖；当时没有占用新决策编号（D94 后来由 #69 的 S5-1 占用，本 PR 不涉及）；
  未碰 review/test/art/security 文件与 `.wt/s5-noise`。**程序组记录在本 docs 分支**，不混进 #70。
- **未验证 / 不声称**：真实客户端、专服/多人、单人/局域网集成服的 mixin 加载路径 **NOT RUN**；
  221 项 GameTest 不是实机 PASS。D91 正文的残余（未挂钩的原地 `ItemStack` 修改、
  `add(-1, undamaged)` 等）**不受影响**。
- **docs 分支验证**（JDK 25，本机 `.wt/d91-tests-docs`，tip `0356c5d`）：`build --console=plain`
  **304 单测** 0 失败 0 跳过、`runGameTest --console=plain`
  **`All 221 required tests passed`**——与 main 一致（本分支只改 `handoffs/program/*`，
  产品代码与 `DECISIONS.md` 零改动，未新增/改动任何测试）。
- **已合入**：owner 以 squash 合入 main **`661c160`**（#70）；其记录 #71 随后合入 **`8fae734`**。
  所以 D91 的三条用例现在**能**在恢复前/正向断言里单独证明那三个注入点在递增版本——
  「合入前不要声称」这条限制到此解除；main 的计数随后由 #69 推到 319/227（`1ca95b1`）。

## 更早一轮同步（2026-12-13，D91：战斗背包进食的槽位写计数，PR #67 → main `f4e9636`）

- **背景**：D80（#42 评审 2026-12-12 记录）指出 `CombatEating` 每个服务端 tick 重读进食槽，与
  开始时的快照比「同一个 `ItemStack` 对象」+「`ItemStack.matches` 内容」。两个判据**都只在 tick
  边界采样**，所以「在这个 tick 改掉、又在同一个 tick 改回去」完全不可见：下个 tick 读到的对象与
  内容都与快照一致，会话继续，物品被吃掉。客户端在一个 tick 内发一组包就足以制造这种写入，
  因此这是放开普通玩家入口前的硬门槛。基线 `main` `8867214`；分支
  `feat/20261213-d91-slot-version`（`.wt/d91-slot`），tip **`8255ae3`**，**Draft PR #67**
  （`mergeable_state=clean`，未合并）。
- **方案（写进 `DECISIONS.md` D91）**：选**单调写计数**，不选「在 `Inventory` 入口拦截写入」。
  新增 `CombatSlotVersions`——每玩家 `int[36]`（`Inventory.INVENTORY_SIZE`）写计数，服务端
  `Inventory` 侧钩子在**写入发生时**把对应槽加一；会话开始时记下该槽基线，`tick` **先**比版本，
  变过即走既有的 `Cancel.SOURCE_CHANGED`，**哪怕内容此刻与快照完全一致**。关键是
  **恢复内容不能恢复历史**：计数记录「发生过什么」而不是「现在是什么」，所以 revert 天然无效，
  也没有任何「计数重置回快照值」的路径。按槽记录是刻意的：只有进食槽被写才取消，别的槽被写
  （拾取、合成产物、挪到 9 号格）不打断一次 32 tick 的进食。
- **为什么是 Mixin（已核对 26.2 源码）**：26.2 没有库存写入回调——`fabric-item-api-v1` 管组件
  默认值/附魔/tooltip/点击，`fabric-transfer-api-v1` 是**自愿实现**的 `Storage`（原版 `Inventory`
  不实现），`fabric-menu-api-v1` 是菜单类型。原版 `Inventory#setChanged`/`timesChanged`
  （`Inventory.java:457-463`）也**不可用**：它只在 `AbstractContainerMenu#broadcastChanges` 里被
  调用，`setItem`/`removeItem`/`add`/`pickSlot` 一个都不碰它。`Inventory` **没有唯一写入漏斗**，
  因此 `InventoryMixin` 注入 **10 个点**：精确槽位 6 个（`setItem`、`removeItem(II)`、
  `removeItemNoUpdate`、`setSelectedItem`、`pickSlot`、`add(I,ItemStack)Z` 的 `slot >= 0` 分支），
  整体覆盖 4 个（`addAndPickItem`、`removeItem(ItemStack)`、`dropAll`、`clearContent`）；
  `replaceWith`/`load` 逐槽调 `setItem`，已被覆盖。配置 `defaultRequire: 1`，任何目标签名消失都
  **启动即失败**，不会静默丢守卫。
- **配置放 common 而不是 server**：单人/局域网把逻辑服务端跑在物理客户端里，`environment: server`
  在那里会被**静默跳过**，而专用服 GameTest 仍会全绿（与 `FoodDataMixin` 同理）。
  **不碰客户端预测**：钩子先判 `inventory.player instanceof ServerPlayer`；单人/局域网里集成服的
  `ServerPlayer` 与客户端 `LocalPlayer` **共用同一个 UUID**，只按 UUID 判会让本地玩家的预测写入
  结束权威会话。D90 的客户端处理一行未改。
- **落点**（8 文件 +716/−14）：新 `combat/CombatSlotVersions.java`、
  `mixin/server/InventoryMixin.java`、`g2xmc.common.mixins.json`（新增 common 配置条目）、
  `CombatEating`（tick 先比版本）、`SliceGameTest` +5、`CombatSlotVersionsTest`（11 条）、
  `MixinEnvironmentTest`（+1，钉住配置归属）、`DECISIONS.md`（**D91**，116 行）。
  **没有新依赖、没有版本变更、没有 client-only 类、没有改 review/test/art/security 文件。**
- **测试（JDK 25，本机 `.wt/d91-slot` head `8255ae3`）**：`build` **304 单测 / 37 类**，
  0 失败 0 跳过（main 的 292 + 11 + 1）；`runGameTest` **`All 219 required tests passed`**
  （main 的 214 + 5）。新增 GameTest：同 tick 换面包再换回**原对象**（D80 本体）/
  `removeItemNoUpdate` 再放回 / `setSelectedItem` 换手槽再换回 / `clearContent` + 放回（整体覆盖
  路径）/ **对照**：同 tick 写 5 号槽两次，进食照常完成且只消耗一个。
- **反向验证 A/B（两组都是「4 条同时红、对照组仍绿」，各自恢复后重跑 304/304、219/219 全绿）**：
  - **A. 短路 `tick` 的版本检查**（`if (false && …)`）→ `4 required tests failed`：
    `a write reverted inside one tick must still cancel the request on tick 0`、
    `a remove-then-restore inside one tick must cancel the request on tick 0`、
    `a reverted hand-slot write must cancel the request on tick 0`、
    `a clear-and-restore inside one tick must cancel the request on tick 0`。
  - **B. 把 mixin 的 `bumped` 变成 no-op**（临时 VM 参数）→ 同样 4 条以同样文案精确失败。
    这组是关键：证明钩子**真的被 Mixin 应用并在跑**，不是「编译通过、什么都没做」。
    临时改动与 VM 参数均已恢复，`git diff` 无残留。
- **已知残余（D91 正文写清，不是 bug）**：绕过 `Inventory` 方法直接原地改 `ItemStack`
  （`getItem(i).shrink()` 再 `grow()`）**不递增版本**——`ItemStack` 不知道自己属于哪个槽，任何
  `ItemStack` 级钩子都无法归属槽位；这类写入仍由下一 tick 的内容比较覆盖，**除非**同 tick 改回，
  而客户端只能发包、包最终落在已挂钩的方法上，所以不是客户端可达路径。
  另：`add(-1, stack)`（找空位）不递增，否则任何无关拾取都会取消进食。
- **未验证 / 不声称（全部 NOT RUN）**：**真实客户端**（打开背包、进食条、取消提示）；
  **专服/多人同步**；**单人/局域网集成服的实际加载路径**——`MixinEnvironmentTest` 只钉住配置归属，
  `instanceof ServerPlayer` 之外那半（客户端空转）只有真实客户端能证明。GameTest 跑在专用服务端 +
  mock 连接上，不构成实机 PASS。
- **普通玩家入口仍未开放**：`CombatBackpack.clientEntryAllowed` 仍是
  `-Dg2xmc.combatBackpack=true` + GAME MASTER。D91 只关闭 D80 缺口，**不构成发布许可**，
  也不替代 S3c 的实机清单 T1–T8。
- **程序组记录在本 docs 分支**（`docs/20261213-d91-handoff`），不混进 #67；`DECISIONS.md` 的 D91
  索引行与正文随 #67，本分支**没有**复制（复制会让索引/正文在合并前先漂移并在合并时冲突）。
- **docs 分支验证**（JDK 25，本机 `.wt/d91-docs`）：
  `./gradlew cleanTest test --tests "dev.g2xmc.DecisionsIndexTest" --console=plain --no-daemon`
  → **6/6 PASSED，0 失败 0 错误 0 跳过**（`build/test-results/test/TEST-dev.g2xmc.DecisionsIndexTest.xml`
  记 `tests=6`）。该分支只改 `handoffs/program/*`，产品代码与 `DECISIONS.md` 零改动，所以完整
  `build` 计数应与 main 的 292/36 类一致，**本轮没跑**（未声称）。
  **已知盲区**：`DecisionsIndexTest` 只校验 `DECISIONS.md`，**不读 `PLAN.md`**，因此上面
  `PLAN.md` 决策索引里的 `D91=#67`（正文只在 #67）不会被任何测试发现写错；已记入 `TODO.md`。
- **`PROGRESS.md` 未改**：它最新一条是 2026-12-13 的 S3c（D85），**S4 的 #56/#61/#64/#65 与 #66
  从未进过它**；本轮只补 D91 一行会让它更不一致，重写 S4/D80 那一段属无关大改，留待单独一轮。
  提醒：该 S3c 条目仍写着「同 tick 外部源槽变更约束仍待完成」，D91 合入后需与它一起改。

## 上一轮同步（2026-12-13，S4-4b-1：配件安装/卸下的 C2S 意图，PR #65 → main `3108e57`）

- **背景**：S4-4a（D92）只有服务端 API 与 `/g2 attachment` 调试入口。S4-4b-1 只补**意图层**：
  两个 C2S 包 + 服务端自解析 + 限流 + 反馈；**不做 UI、不做获取途径、不开普通玩家入口**。
- **包只带位置**：`g2xmc:attachment_install_v1`（4 字节）/ `g2xmc:attachment_remove_v1`（3 字节），
  字段是「武器来源（战斗武器槽 / 主背包）+ 来源内槽位 + 配件所在背包槽 + `AttachmentSlot` 线码」。
  没有 `ItemStack`、没有配件 id、没有组件值。固定长度、无字符串/集合，`valid()` 逐字节范围校验；
  未知 code → `byCode()` 返回 `null` → malformed（不 clamp、不回落）。线码是显式常量不是
  `ordinal()`，并有单测钉住，枚举重排不得改变老客户端在请求什么。
- **服务端自解析**：服务端用自己的 `Inventory` 与 `PlayerProfile` 解析两把栈，再调用 S4-4a 的
  `AttachmentInstall`；**客户端发来的东西永远不会被"照发照装"**。
- **拒绝顺序（便宜到贵）**：门控 → 形状 → 限流 → API。形状检查在额度之前，垃圾包花不掉额度；
  API 自己再查一遍并是唯一改栈的地方。
- **门控默认关闭**：`-Dg2xmc.attachments=true` **且** `commands/gamemaster`（服务端自己的权限集），
  缺一即拒绝；fail-closed，只有显式 `true` 才算开。普通玩家在本切片没有任何入口。
- **限流**：`RequestBudget.Channel.ATTACHMENT`，每窗口 4 次，**独立桶**（改配件不吃换弹/瞄准额度）。
- **反馈**：过了门控与形状检查的请求各回一条 overlay（`sendOverlayMessage`，不新增 S2C 包）；
  `DENIED`/`THROTTLED`/`MALFORMED` **静默**——回它们等于让被刷/无权的客户端命令服务端发包。
- **战斗武器槽的写回（本轮修掉的一个真实缺陷）**：上一轮把写回注释成探针、留了个未使用局部变量，
  工作树停在半反证状态。恢复时发现更根本的问题：`WeaponLoadout` 是不可变 record，但 `get()` 返回
  它内部持有的**活** `ItemStack`，就地改"碰巧"能持久化，写回因而无法被任何测试区分。
  现在 LOADOUT 来源在 `weaponAt` 里 `.copy()`，成功后 `profile.loadout = profile.loadout.with(slot, gun)`
  显式提交并 `CombatSyncPayload.send` 重发；背包槽仍就地改并由容器同步。
- **合并 `main` `087e4a0`（#64）**：`AttachmentInstall.Outcome` 新增 `MODIFIED_ATTACHMENT`，
  `Reply.of` 是穷尽 switch，普通 merge 后**先编译失败**（守卫按设计生效），随后补
  `Reply.MODIFIED_ATTACHMENT` + 两种语言文案 + 一条 GameTest（`e1c6e48`），
  钉住「服务端解析出的配件带自定义组件时，网络层报它自己的拒绝，而不是装上去或被折成 unknown」。
- **落点**：新 `attachment/AttachmentNetwork.java`（payload + `WeaponSource` + `Reply` + 门控 +
  自解析 + 写回）、`AttachmentNetworkGameTest`（10 条 GameTest）、
  `src/test/java/dev/g2xmc/AttachmentIntentCodecTest.java`（13 条单测）；改 `AttachmentSlot`
  （显式线码 + `byCode`）、`RequestBudget`（新 `Channel.ATTACHMENT` + 1 条单测）、`G2xmc`
  （`AttachmentNetwork.init()`）、`fabric.mod.json`（登记 GameTest 类）、两种语言、
  `DECISIONS.md`（**D93**）。**没有新依赖、没有版本变更、没有 Mixin、没有 client-only 类。**
- **测试（JDK 25，本机 `.wt/s4-net` head `1901ba7`）**：`cleanTest build --console=plain`
  **292 单测 / 36 类**，0 失败 0 错误 0 跳过（main 278 + 14）；
  `runGameTest --console=plain` **`All 214 required tests passed`**（main 204 + 10）。
  新 GameTest 类已登记进 `fabric.mod.json` 的 `fabric-gametest`，并由单测钉住这条登记。
- **反向验证（三条守卫同时拆、一次跑出三条精确失败，`3 required tests failed`）**：
  1. 拆门控 → `an unset property must refuse the install intent: expected DENIED, got INSTALLED on tick 0`；
  2. 拆 LOADOUT 写回 → `the profile must keep the mounted part, holds Optional.empty on tick 0`；
  3. 把 `MODIFIED_ATTACHMENT` 误映射成 `UNKNOWN_ATTACHMENT` →
     `a part with a component of its own must be refused, not mounted: expected MODIFIED_ATTACHMENT, got UNKNOWN_ATTACHMENT on tick 0`。
  恢复后重跑 292/292、214/214 全绿。
- **提交**：`c7e1ed5` 功能 → `b4a0d1a` 合并 main → `e1c6e48` 新 Outcome 映射 → `1901ba7` D93；
  PR **#65** 已由 owner 以 squash 合入 main `3108e57`（2026-12-13）；随后 #66 把程序组记录
  同步进 main `8867214`（只改 handoffs）。
- **未验证 / 不声称**：安装界面/键位、配方/掉落/商店等获取途径、客户端发包路径（本切片不含客户端
  发送代码）、HUD 图标与 tooltip 镜像、真实客户端/专服/多人/画面 → 全部 **NOT RUN / DEFERRED**。
  GameTest 跑在专用服务端 + mock 连接上，不构成实机 PASS。
- **PROGRESS.md 未改**：它最新一条是 2026-12-10 的 M2 记录，S3/S4（#55/#56/#61/#64）都没有进过它；
  只补 S4-4b-1 一行会让它更不一致，重写属于无关大改，留待单独一轮。

## 本轮同步（2026-12-13，S4-4a 修订一：#61 云端复审的配件组件口径，PR #64）

- **复审提出**：`AttachmentInstall` 安装时只在枪栈上保存配件 **id**（`WeaponAttachments`），
  卸下时用 `AttachmentItems#stackOf` **重建默认物品栈**。如果允许改过名 / 带自定义组件的配件
  进入，装卸一趟后名字/附魔/`custom_data` 全部丢失 —— 玩家丢东西，而当时 10 条 GameTest 全绿
  （它们只覆盖默认栈）。
- **本轮口径（最小，写进 `DECISIONS.md` D92 修订一）**：安装入口**拒绝非默认组件的配件栈**，
  新增独立 `Outcome.MODIFIED_ATTACHMENT`，**不消耗、不修改枪、原栈逐位保持原样**；默认配件的
  安装/卸下行为一字不变；**卸下仍返回默认栈**（因为链上只可能有默认栈，所以无从丢组件）。
  **完整组件保留 DEFERRED**（要新组件 + codec + 存档兼容 + 同步设计，另开决策）。
- **隔离 worktree**：`.wt/attach-components`，分支 `fix/20261213-attachment-components`，
  `git worktree add ... origin/main`（`39bcc65`）→ 代码提交 **`9abfd02`**（4 文件 +233/−1，
  含 D92 修订一）→ 记录提交在其后。**未触碰 `.wt/s4-net`（S4-4b-1）**。
- **API 确认（不凭记忆）**：26.2 `.dev-sources/minecraft/common/net/minecraft/world/item/ItemStack.java:637-643`
  的 `isSameItemSameComponents(ItemStack, ItemStack)` 比较 item + 整个 `PatchedDataComponentMap`，
  **忽略 count**；参照栈用 `new ItemStack(stack.getItem())`（空 patch）。判非默认不需要枚举组件类型。
  该 API 在 `AttachmentInstall#roomFor`（同款未满堆合并）早就用过，26.2 可用性已由 main 的构建证明。
- **落点**：`AttachmentInstall`（新 `Outcome`、安装入口守卫、`hasDefaultComponents` 辅助、
  类注释与 `remove` 注释写明"卸下给默认栈"是本期契约）；`G2Commands#describeAttachment` 补新分支
  （穷尽 `switch`，不补编译不过，仅 debug 门控的 `/g2 attachment …`）；`AttachmentInstallGameTest` +4。
- **测试（JDK 25，本机 `.wt/attach-components`）**：`build --console=plain` **278 单测**
  0 失败 0 跳过（35 个测试类，与 main 相同——本轮只加 GameTest）；
  `runGameTest --console=plain` **`All 204 required tests passed`**（main 的 200 + 4）。
  新增：`aRenamedPartIsRefusedAndLeftUntouched`（改名配件被拒：堆数与名字不变、枪无组件、
  噪音倍率仍 1.0；显式指定 muzzle 槽再来一次也被拒）、
  `aPartWithExtraDataIsRefusedAndLeftUntouched`（`custom_data` 同样被拒，随后默认配件仍能装）、
  `unmountingReturnsAPristineDefaultStack`（钉住"卸下给默认栈"）、
  `unmountingMergesIntoAnExistingPartialPile`（复审的附带观察，只补测试不改行为）。
- **反向验证**：注释掉 `hasDefaultComponents` 守卫 → `2 required tests failed`：
  `a renamed part must be refused, it would come back without its name: expected MODIFIED_ATTACHMENT, got INSTALLED on tick 0`
  与 `a part carrying extra data must be refused: expected MODIFIED_ATTACHMENT, got INSTALLED on tick 0`；
  恢复后重跑 278/278、204/204 全绿。
- **偶发（与本轮无关，如实记录）**：第一次 `runGameTest` 挂在
  `SliceGameTest.transformedNecromorphVariantsDoNotTargetDownedPlayers`
  （`variant 3 must drop a target that went down on tick 0`），立即复跑 204/204 通过；
  该测试不读配件代码。已记入 `TODO.md` 的偶发清单，不弱化断言。
- **未验证 / 不声称**：真实客户端、`/g2 attachment install` 的新拒绝文案、多人同步、
  S4-4b/S4-4b-1 的全部入口 **NOT RUN**。GameTest 只证明无头逻辑，不是实机 PASS。
- **CI**：普通 push `39bcc65..9abfd02`（代码）、`9abfd02..20b4d79`（本记录）后，`20b4d79` 上
  **5/5 全绿**（`build` / `gametest` / `Analyze Java` / `CodeQL` / `python-tools`）；
  PR #64 仍 Draft、`mergeable_state=blocked`（Draft + 待审），未合并、未改 Draft 标记。
  记录类提交若再追加，结论以其自身 head 为准。
- **未做**：未合并、未 push main、未改 Draft、未改版本/依赖、未改 review/test/art/security 文件。
  D93 未占用（留给 S4-4b-1）。

## 本轮同步（2026-12-13，S4-4a：配件物品 + 服务端安装/卸下，PR #61）

- **背景**：S4-1/S4-2/S4-3（#56 → `b3c53dc`）只有数据与效果，没有任何物品，也没有"把配件装到
  枪上"的入口。本轮只做 **物品 + 服务端 API + 测试**；UI、配方、掉落、普通玩家入口按任务约定
  全部不做。
- **隔离 worktree**：`.wt/s4-items`，分支 `feat/20261213-s4-attachment-items`，
  `git worktree add ... origin/main`（当时 `006ab67`）→ 代码提交 **`fd1c1d5`**（15 文件 +911/−1）。
  push 后开 **Draft PR #61**（REST 创建；`gh` GraphQL 超时）。main 在本轮进行中前进到
  `0a387cb`（#60 只改 `.commandcode/agents/`，与本 PR 无文件重叠），PR base 自动跟上，未 rebase。
- **物品**：`G2Items.SUPPRESSOR` / `SCOPE` 注册在**配件定义自己的 id** 下
  （`Attachments.*.id().getPath()`），所以物品 id 与 `Attachments` 目录不可能漂移；栈→定义解析走
  物品注册表（`AttachmentItems`），不建第二张表。资源：`items/*.json` + `models/item/*.json` +
  两张程序化画的 16×16 占位 PNG + `en_us`/`zh_cn` 名称。物品不带效果，效果仍读枪栈的
  `g2xmc:attachments`（D89 不动）。
- **API**：`dev.g2xmc.attachment.AttachmentInstall` — `install(player, gun, part[, slot])` /
  `remove(player, gun, slot)`，客户端侧调用直接抛异常；每个拒绝是独立 `Outcome`
  （`NOT_A_GUN`/`EMPTY_ATTACHMENT`/`UNKNOWN_ATTACHMENT`/`WRONG_SLOT`/`SLOT_OCCUPIED`/
  `NO_ATTACHMENT`/`INVENTORY_FULL`）。安装只在全部校验后落组件并 `shrink(1)`；卸下先确认主背包
  有位置再放回，**背包满则拒绝且枪上配件不动**（无掉落分支、不静默丢件）。
- **门闸口径（写进 D92）**：需求里的"枪有 `ATTACHMENTS` 组件"无法按字面 `has(...)` 判——按 D89，
  没装过配件的枪本来就不带组件（缺失即 `EMPTY`，这正是无配件数值逐位不变的原因），字面检查会把
  第一次安装也拒掉。实际门闸 = 目标栈是本模组的 `GunItem`；"带组件但非枪"的栈仍被拒（有测试）。
- **调试入口**：`/g2 attachment install|remove <slot>`，挂 `G2Permissions::debug`
  （admin + `-Dg2xmc.debugCommands=true`），主手=枪、副手=配件，注释写明 test entry only。
  **没有**网络入口/C2S 包，普通玩家无路径。
- **测试**：`build` **278 单测**（main 275 + 3，0 失败 0 跳过，35 个测试类）；
  `runGameTest` **`All 200 required tests passed`**（main 190 + 10）。
  新增 `AttachmentInstallGameTest`（10 条，真实 `ItemStack` 组件 + 真实 `ServerPlayer`）与
  `AttachmentItemResourceTest`（3 条纯资源单测）。新 GameTest 类已登记进 `fabric.mod.json` 的
  `fabric-gametest`——不登记会编译通过但静默不跑，所以有一条单测专门钉这个注册表。
- **反向验证（8 项，每次只拆一处，跑完还原）**：
  1. 去掉 `SLOT_OCCUPIED` → `a second muzzle part must be refused: expected SLOT_OCCUPIED, got INSTALLED on tick 0`；
  2. 去掉 `shrink(1)` → `installing must consume exactly one part, the pile went to 2 on tick 0`；
  3. 去掉 `WRONG_SLOT` → `Unknown internal error: attachment g2xmc:scope fits OPTIC, not MUZZLE`
     （由 D89 的 `WeaponAttachments#with` 兜底抛出，测试仍红）；
  4. `isGun` 放宽成"任意非空栈" → `expected NOT_A_GUN, got INSTALLED on tick 0`；
  5. 背包满时改成清槽（模拟静默丢件）→ `expected INVENTORY_FULL, got REMOVED on tick 0`；
  6. 物品注册名改成 `suppressor_item` → `the suppressor item must be registered as g2xmc:suppressor, is g2xmc:suppressor_item`；
  7. 从 `fabric-gametest` 删掉新类 → `the S4 install/remove GameTests must be registered or they never run, found [...]`；
  8. `models/item/scope.json` 的 `layer0` 改名 → `scope model must use the texture of the same name ==> expected: <g2xmc:item/scope> but was: <g2xmc:item/scope_placeholder>`。
  八次恢复后重跑：278/278、200/200 全绿。
- **未验证 / 不声称**：安装界面、C2S 意图包与限流、配方/掉落/商店等获取途径、正式美术、
  真实客户端与专服/多人、战斗模式武器槽里的枪与倒地/死亡掉落时装卸的交互——全部
  `NOT RUN / DEFERRED`（S4-4b）。GameTest 跑在专用服务端上，图标/名称/tooltip/多人同步没有
  实机证据；不得用 200 项 GameTest 当作实机 PASS。
- **未做**：未合并、未 push main、未改 Draft、未改版本/依赖；未碰 review/test/art/security 文件。
  程序组记录在本 docs 分支 `docs/20261213-s4-items-handoff`，不混进 #61。

## 当前阻塞 / 不变量

1. **D86 已执行完毕**：#42 已合入 `0c24633`，#47 已同步并合入 `cc19d72`。
   剩下的是测试组 T1–T8（在 main 上实机）；合并 ≠ 实机通过 ≠ 对玩家开放。
2. **D91 已合入 `f4e9636`；普通玩家入口仍关闭**：D80 的同 tick 缺口（两次 tick 检查之间
   “改完又改回”不可见）已由 **D91** 用服务端**单调槽位写计数**覆盖已挂钩的 `Inventory`
   写入口；`pickSlot`/受损分支的复审 P3 已修，D91 正文仍列明残余（int 溢出、未行为级覆盖的
   注入点、窗口释放成本）。云端复核指出的「remove/clear 的取消可由恢复那一次 `setItem` 解释、
   `pickSlot` 无正向覆盖」已由 **#70**（test-only，**已合入 main `661c160`**，记录 #71 `8fae734`）
   补齐：`removeItemNoUpdate`/`clearContent` 在恢复前断言版本已 `+1`，`pickSlot` 断言被交换的
   两槽各 `+1`。所以这三个注入点的行为级覆盖现在成立。**D91 合入不等于实机通过，也不等于对玩家开放**。
   普通玩家入口继续保持关闭。
3. **C2S/普通玩家入口默认关闭**：`-Dg2xmc.combatBackpack=true` + GAME MASTER；`/g2` 是
   唯一调试入口。#47 的实机清单 T1–T8 仍由测试组执行，程序组不代跑。
4. **#48 是测试补强**，产品代码未改；按 D87 可合入，但需审核/owner 处理。
5. **#46 的未完成实机项**：C3c 阈值瞬间、C2 预锁定、E 的苦力怕/末影人完整回归、B1/B2/B3。
   不把 GameTest 当作实机 PASS。
6. **#55 / #57 的真实客户端项未跑**：数字键守卫的 drain 逻辑与 mixin 实际 apply 只有
   真实客户端能证明；见下一节。不因为 275/190 通过就标 PASS。
7. **S4-4b 的剩余部分**：S4-4a（物品 + 服务端 API，D92）、其修订一（D92 rev1）和
   S4-4b-1（C2S 意图层，**已合入 main `3108e57`**，D93）都已落地，但**安装界面/键位**与
   **配方、掉落、商店等获取途径**仍不存在；普通玩家入口仍未开放。
   `/g2 attachment …` 与 C2S 意图都挂在 debug/operator 门控后面，不是玩家路径。
   实机验收（图标/名称/多人同步/装卸反馈）`NOT RUN`，归测试组，程序组不代跑。
   D80 已由 **D91**（#67，`f4e9636`）覆盖已挂钩入口；残余见 D91；放开普通玩家入口仍是**独立决定**。
8. **S5 服务端已收口（S5-1 `1ca95b1` + 目标侧 `5ab0d74` + S5-2 `05df83c` + S5-3 契约在 #78），
   但服务器上普通玩家仍看不到任何噪音指示**：
   噪音模型（D94，#69）只改「事件 → 响度/半径」这一层与 AI 的可听范围；它**不改声音资源**，
   也没有 HUD/可视化，所以「装上了但听不出差别」是预期而不是缺陷。
   S5-1 在 `1ca95b1` 上的「AI 目标响应」曾经是**零**（`g2_infected` 过滤从未匹配任何实体），
   已由 **D95** 修正并随 **#73 合入 main `5ab0d74`**（`instanceof NecromorphMob` +
   `Necromorphs::canAttack`，方盒与「离怪最近」逐位不变）——所以 **main 上爆炸噪音现在真的会改目标**。
   **S5-2（#76 → main `05df83c`，D96）** 补上了最后两处服务端缺口：**Creeper 引信爆炸**（`CreeperMixin` @
   `Creeper#explodeCreeper` HEAD，原版苦力怕静默）与 **有界 32 条 FIFO 事件历史** +
   `/g2 noise history`；换弹是否受消音器已**决定为「不受」**（D96 决策 6，关闭 D94 DEFERRED 1）。
   **S5-3（#78，Draft，D97）** 补上了读数**离开服务端**的唯一缺口：只读 S2C 快照
   `g2xmc:noise_hud_v1`（最近 8 条 + kind/位置/半径/来源/维度/sequence/gameTime），
   只发给 `-Dg2xmc.noiseHud=true` **且** GAMEMASTER 的玩家（fail-closed），每连接
   ≤1 包/20 tick 且仅变化时发，**没有任何接收器**所以客户端改不了任何东西。
   S5 仍欠的只有**云端组的 HUD 画面**（PR #75，消费 D97 的契约）与**玩法平衡**
   （等 S6 听觉状态机）。实机、真实客户端、多人、画面、数值平衡全部 `NOT RUN`。
9. **S6-3 / D102（#97 Draft）**：受击反击优先于搜索/返回，任意状态受击 → `COMBAT` + target=攻击者
   + LKP=攻击者位置，丢视线 20 tick 后 `SEARCHING` LKP 再 `RETURN`；**D101 修订四第 4 条
   （`SEARCHING` 受击抑制）已被 D102 取代**，D101 其余口径（非受击 `blocksTargetAcquisition`
   拒绝、COMBAT 声音规则、`CALM` 对视/反击）保持。无新配置键。实机/专服/多人/寻路/5 身体攻击/
   配置读写 `NOT RUN`；`HURT` 噪音发射点仍待 owner。

## 最近一次同步（2026-12-13，#55 修复分支并入 S4 之后的 main，D89→D90 重编号）

- **背景**：S4（#56）以 `b3c53dc` 合入 main，占用了 **D89**。而 #55 的 docs 分支把数字键守卫
  记成了 D89。两者相撞，因此本轮把 #55 的决策统一改记为 **D90**，S4 的 D89 一字不动；
  D80 的槽位同 tick 设计决策为 **D91**（已由 #67 落地），新决策从 **D94** 起。
- **修复分支**（`.wt/hotbar-lock`）：`git fetch origin --prune` → `git merge origin/main`
  （普通 merge，无 rebase、无 force-push）。**零冲突**：`SliceGameTest` 只有 #55 在改
  （S4 的 GameTest 是独立新文件 `AttachmentGameTest`，并在 `fabric.mod.json` 的
  `fabric-gameTest` 入口追加一行，已自动合并），`DECISIONS.md`/`PROGRESS.md` 在修复分支
  本来就没被改。产出 merge commit **`f437683`**（父母 `2fce154` + `b3c53dc`）。
  合并后 `git diff --stat b3c53dc...HEAD` 只剩 #55 的 8 个文件，没有 S4 内容被回退。
- **修复分支验证**（JDK 25，本机）：`build` **275 单测** 0 失败 0 跳过（34 个测试类）；
  `runGameTest` **All 190 required tests passed**。等于 main 的 273/189 加上本 PR 的 +2/+1，
  与预期一致；没有删除、跳过或放宽任何既有测试。反向验证沿用 `2fce154` 那一轮的结论
  （合并没有触碰三条反向验证涉及的代码路径）。
- **docs 分支**（`.wt/hotbar-lock-docs`）：`git merge origin/main` **有冲突**，共 3 个文件
  `DECISIONS.md`、`handoffs/program/HANDOFF.md`、`handoffs/program/TODO.md`（均为两侧都新增
  索引行/条目）。`handoffs/program/PLAN.md`/`PROMPT.md`、`docs/PLAN.md` 自动合并。
  冲突一律“两侧都保留”，再把 #55 的编号 D89 → D90 改准。
- **重编号落点**（只改引用，不改 S4 的 D89 条目内容）：
  - `DECISIONS.md`：索引行 `D89=#55…` → `D90=…`，正文标题 `## D90 — 客户端预测缺口在输入层拦…`，
    并在条尾加一句编号说明；`D89 — S4 配件…` 保持原样。
  - `handoffs/program/PLAN.md`：`#55（D89）`→`#55（D90）`、不变量的 `（D89）`→`（D90）`、
    决策索引 `D89=#55…`→`D89=#56（S4）…，D90=#55…`、`新决策从 D90 起`→`D91 起`。
  - `handoffs/program/PROMPT.md`：`#55 …（D89）`→`（D90）`、`新编号从 D90 起`→`D91 起`。
  - `handoffs/program/TODO.md`：`写 D90 后再实现`（D80）→`写 D91 后再实现`、
    `新决策编号从 D90 起`→`D91 起`。
  - `handoffs/program/HANDOFF.md`：PR 表与本节，`D89`→`D90`（S4 那几行仍是 D89）。
- **docs 分支验证**（JDK 25，本机 `.wt/hotbar-lock-docs`）：`DecisionsIndexTest` **6 条全绿**；
  完整 `build` **273 单测** 0 失败 0 跳过（docs 分支不新增测试，与 main 基线一致）。
  反向验证（改坏 → 精确失败 → 恢复）：
  1. 把 D90 索引行的锚点改回 `#d89-…` → `indexLinksAndDatesMatchTheBody` 报
     `D90 index anchor must target its own heading ==> expected: <d90--客户端预测缺口在输入层拦而不是拦-inventorysetselectedslot> but was: <d89--…>`。
  2. 删掉 D90 索引行 → `everyEntryHasAnIndexRow` 报
     `DECISIONS.md has entries with no index row: [90] — add them to 索引 so the decision is findable`，
     `indexAndBodyCountsMatch` 报 `expected: <84> but was: <83>`。
  两次恢复后重跑 `DecisionsIndexTest`：6/6 绿。
- **CI**：修复分支普通 push `2fce154..f437683` 触发 PR #57 的新一轮 head CI，
  `f437683` 上 **5/5 全绿**（`build` / `gametest` / `Analyze Java` / `CodeQL` / `python-tools`）；
  PR 仍是 Draft（未改）、`mergeable_state=clean`。docs 分支没有 PR，只是记录分支的普通 push
  `ee4c9f5..39b645a`。
- **未做**：未合并 PR、未改 Draft、未动 S4-4/物品/UI、未改 review/test/art/security 文件；
  docs 仍留在这条独立分支，不混进修复 PR #57。

## 本轮同步（2026-12-13，issue #55 客户端数字键守卫）

- **问题**：战斗模式下 1–9 数字键仍会切槽。26.2 的 `Minecraft#handleKeybinds`
  （`Minecraft.java:1969-1981`）自己 `consumeClick()` 九个 `options.keyHotbarSlots` 并直接
  `player.getInventory().setSelectedSlot(i)`，即**先预测、后发包**；服务端
  `handleSetCarriedItem` 拒绝并回 `ClientboundSetHeldSlotPacket` 纠正，客户端于是先错一个 tick。
  滚轮早有 `ClientHotbarScrollEvents`，数字键没有任何 FAPI 事件。
- **修法（D90）**：新增客户端 `MinecraftMixin`，在 `handleKeybinds` 的 `HEAD` drain
  `options.keyHotbarSlots[]`，判定走新增的
  `CombatHandPolicy#refusesHotbarSwitch(managed, stance)`。**没有**拦
  `Inventory#setSelectedSlot`（那条路径同时承载服务端纠正包）。服务端拒绝 + 纠正、
  滚轮事件、创造/旁观豁免全部保留；守卫只读本地玩家自己的按键与自己的 `ClientCombat`，
  hosted world 不会替客人决定。
- **改动面**（8 文件 +234/−5）：`src/client/.../mixin/client/MinecraftMixin.java`（新）、
  `g2xmc.client.mixins.json`、`combat/CombatHandPolicy.java`、`CombatHandPolicyTest`、
  `MixinEnvironmentTest`、`SliceGameTest`，以及 `LocalPlayerMixin` /
  `CombatClientInteraction` 的两处注释纠正（原文写“数字键由服务端拦”）。无版本变更。
- **验证**（JDK 25，本机 `.wt/hotbar-lock`，S4 合入前的 `2fce154`）：`build` **257 单测**
  0 失败 0 跳过；`runGameTest` **All 186 required tests passed**。+2 单测、+1 GameTest，没有删除或放宽任何
  既有测试。`CombatHandPolicy.allowsHotbarSwitch` 的 stance 真值表原本就有覆盖，本轮引用；
  `ServerGamePacketListenerMixin#handleSetCarriedItem` 此前**零自动化覆盖**，本轮是首个。
  并入 main `b3c53dc` 之后（`f437683`）重跑：`build` **275 单测** 0 失败 0 跳过、
  `runGameTest` **All 190 required tests passed**——与“main 273/189 + 本 PR 的 +2/+1”一致。
- **反向验证**（每次只拆一处，跑完还原）：
  1. `refusesHotbarSwitch` 改成 `return false` → 单测
     `theNumberKeyGuardOnlyRefusesManagedPlayersInCombat` 失败：
     `expected: <true> but was: <false>`。
  2. `g2xmc.client.mixins.json` 删掉 `MinecraftMixin` → `MixinEnvironmentTest
     .theHotbarNumberKeyMixinLoadsOnlyOnTheClient` 失败：
     `MinecraftMixin must be registered in a mixin config ...`。
  3. 服务端 `handleSetCarriedItem` 注入改成直接 `return` → GameTest 失败：
     `in combat the server must not apply the slot change, has 6 on tick 0`。
  三次还原后重跑：257/257、186/186 全绿。
- **拆不掉的部分（如实记录）**：把 `MinecraftMixin` 里 drain 的那几行删掉**没有任何自动测试
  会红**。GameTest 跑专用服务端，没有 `Minecraft` 实例，`handleKeybinds` 根本不执行；
  mixin 是否真的 apply 也只在客户端启动时体现（`defaultRequire: 1`，目标方法解析失败会直接
  崩启动）。以下全部 **NOT RUN**，交测试组：拔枪/收枪两姿态按 1–9 槽位不动；退出战斗后恢复；
  创造/旁观照常；滚轮仍被拦；客户端启动日志无 mixin apply 失败；多人下一个人的战斗状态不影响
  另一个人的数字键。
- **未做**：未合并、未 push main、未改版本/加依赖、未改 review/test/art/security 的交接文件。
  程序组记录在本 docs 分支，不混进修复 PR。
- **PROGRESS.md 未改**：它是 M1 阶段的快照（“5 个行为测试”“无 HUD”），与本轮修复没有可对齐的
  行；重写它属于无关大改，留待单独一轮处理。


## 最近一次同步（2026-12-13，PR #56 的 P3 修复：`STREAM_CODEC` 校验）

- 背景：PR #56（S4 配件）本地审核 **APPROVE**，留一条 P3——`WeaponAttachments.STREAM_CODEC`
  没有校验，而 D89 写成“网络包也进不来”，比实现更强。本轮只修这一项。
- 实现：`STREAM_CODEC` 由 `composite(...)` 改为 `UNCHECKED_STREAM_CODEC.map(解码校验, 编码校验)`；
  校验逻辑抽成 `WeaponAttachments#rejection`，持久化 `CODEC` 与网络 codec 共用同一函数和
  同一句错误文案，避免两条路径漂移。解码抛 `DecoderException`（netty 的解码失败类型），
  编码抛 `IllegalStateException`；空值与缺失字段在两条路径上都合法（不做过度收紧）。
- 测试：`AttachmentCodecTest` 14 → **18** 条，新增 4 条（手工拼缓冲区的解码路径，而非只测
  持久化 codec）：`theStreamCodecRejectsAnUnknownAttachmentIdOnDecode`、
  `theStreamCodecRejectsAMisFiledIdOnDecode`、`theStreamCodecRefusesToSendAnIllegalValue`、
  `theStreamCodecStillAcceptsEmptyOnTheWire`。
- 反向验证：把 `STREAM_CODEC` 改回未校验的 `composite` → 前三条精确失败
  （“Expected io.netty.handler.codec.DecoderException to be thrown, but nothing was thrown” /
  “Expected java.lang.IllegalStateException …”），第 4 条（仍在接受空值）按预期通过 → 恢复。
- 验证计数（JDK 25，本机）：`build` **273 单测** 0 失败 0 跳过；`runGameTest`
  **`All 189 required tests passed`**。注意：第一次 `runGameTest` 挂在
  `SliceGameTest.skeletonKeepsItsBody`（“skeleton died but did not convert …”，cap 内 0 只），
  与本轮改动无关（实体转化路径不读配件）；立即复跑通过，属既有偶发，已记入 `TODO.md`。
- 文档：D89 的“非法组合”与“验证”两条改为准确表述（持久化 `DataResult`；网络
  `DecoderException`；并注明 netty 层断连行为未在真实连接上验证）；`docs/PLAN.md` §8.8
  同步；未改写任何旧决策条目。
- 未验证 / 不声称：真实客户端与真实连接上的丢包/断连行为、多人同步、S4-4（物品/获取/安装 UI）
  全部 **NOT RUN / DEFERRED**；不把 GameTest 当实机 PASS。
- 范围：未改 Draft 状态、未合并、未触碰 S4-4/UI/物品，也未改 review/test/art/security 文件。
- CI：普通 push `968e589..9fc5f6c` 触发 PR #56 的新一轮；`9fc5f6c` 首跑时 `CodeQL`（Analyze Java）
  挂在 `./gradlew compileJava compileClientJava`，原因是 Maven Central 对 Loom 的 buildscript
  依赖返回 **HTTP 429 Too Many Requests**（gson / asm / kotlin-metadata-jvm），与本轮代码无关；
  重跑该 job 后 `9fc5f6c` **5/5 全绿**（`build`/`gametest`/`Analyze Java`/`CodeQL`/`python-tools`）。
  记录类提交会再触发一轮，结论以其自身 head 为准。
- 代码提交：`ed9bb64`（6 文件 +189/−28，含 D89/PLAN/本文件的记录）。本轮程序记录的最后一次
  文档提交排在其后（只改记录，不改代码），推送后的实际 tip 见 PR #56 的 head 或 `git log`。

## 最近一次同步（2026-12-13，#47 并入 #42 之后的 main）

- **2026-12-13 合并**：#47 `4af34d8` 经审核 APPROVE 后以 squash 合入 main `cc19d72`；
  255 单测 / 185 GameTest；D86 两步完成。T1–T8 仍未跑。
- 操作：`.wt/s3c`（分支 `feat/s3c-tactical-backpack`，原 tip `2a50b79`）先 `git fetch
  origin --prune`，确认无未提交改动，然后普通 `git merge origin/main` 并入 `0c24633`，
  产出 merge commit **`4af34d8`**（父母 `2a50b79` + `0c24633`）；未 rebase、未 force-push、
  未改任何已发布提交信息。普通 push `2a50b79..4af34d8`（fast-forward），PR #47 新 CI 已触发。
- 为什么不是简单 fast-forward：#47 里带着 #42 的**原始提交栈**（旧 tip `10c9b7a`），
  而 #42 是以 squash 形式进 main。三方合并基点仍是 `8baf923`，因此 `#42` 两侧的同一批文件
  会被重新判定为“双方都新增”。
- 冲突与处置（8 个文件）：
  - `G2xmc.java`（`UU`）：S3c 把三个 v1 包的注册与 C2S 接收器搬进了
    `CombatBackpackMenu.init()` / `CombatBackpackNetwork.init()`。**注意**：普通合并不只在一处
    冲突——相对合并基点，HEAD 侧“加了又删”，git 于是把 main 的 v1 接收器块**静默保留**了下来
    （第 141–179 行）。这部分必须手工收敛，否则会给未注册的 payload 类型注册接收器、
    初始化即失败。最终按 HEAD（S3c）侧处理，只留两个 `init()` 调用。
  - `CombatBackpack.java`、`CombatEating.java`、`CombatBackpackOpenPayload.java`、
    `CombatBackpackClosePayload.java`、`CombatEatPayload.java`（`AA`）：取 S3c 侧。
    依据：`git diff 10c9b7a 9d34c0b` 对这 5 个文件为空，说明 #42 在 `10c9b7a` 之后没有再改它们，
    S3c 侧内容 = main + S3c 增量。另核对 `CombatBackpack.open` 的守卫由
    `Downed.isDowned` 换成 `ActionGate.canAct`（= alive && !downed），**不是**放宽。
  - `CombatLifecycle.java`（`UU`）：保留 main 的 #46 内容（倒地拒绝手动退战等），
    只加 S3c 的一行 `CombatBackpack.close(player, reason != Reason.DISCONNECT)`。
  - `DECISIONS.md`、`PROGRESS.md`（`UU`）：保留双方语义。索引行按编号列 D82/D83/D84/D85/D86/
    D87/D88；正文保留 main 的 D83，再接分支的 D85/D86（D82 两侧相同只留一份）。
    未重编号、未删除、未改写任何旧条目；新决策编号仍是 **D89**（该轮当时的“下一个编号”；
    之后再演进为 D89=#56 S4、D90=#55 数字键守卫，见本文最上面一节）。
- 自动合并但做了语义核对：`SliceGameTest` / `Downed` / `WeaponSlots` / `G2Commands` /
  `entity/*` / `FoodDataMixin` 与 `origin/main` **逐字节一致**（零 diff），#46 的修复没有被回退。
- 结果：`git merge-base --is-ancestor origin/main HEAD` 成功；
  `git diff --stat origin/main...HEAD` = **20 文件 +839/−70**，与实际文件列表：
  `DECISIONS.md`、`PROGRESS.md`、`docs/COMBAT-BACKPACK-S3C.md`、
  `src/client/java/dev/g2xmc/client/G2xmcClient.java`、
  `.../client/screen/{BackpackLayout,CombatBackpackInput,CombatBackpackScreen}.java`、
  `src/main/java/dev/g2xmc/G2xmc.java`、
  `.../combat/{CombatBackpack,CombatBackpackGameTest,CombatBackpackMenu,CombatBackpackNetwork,CombatEating,CombatLifecycle}.java`、
  `.../net/{CombatBackpackClosePayload,CombatBackpackOpenPayload,CombatEatPayload}.java`、
  `src/main/resources/assets/g2xmc/lang/{en_us,zh_cn}.json`、`src/main/resources/fabric.mod.json`。
  不再出现 #42 的 S3a/S3b 代码文件（`ServerState`/`G2Events`/`G2Commands`/`SliceGameTest`/
  `CombatEatProgressPayload`/`RequestBudget` 等已与 main 一致，不在 diff 内）。
- 验证（JDK 25，本机）：`build` **255 单测** 0 失败 0 跳过；
  `runGameTest` **185 全过**（`All 185 required tests passed`）= #42 的 183（含 #46 的 +8）
  \+ S3c 新增的 2（`realMenuIsReadOnlyAndCloseCancels`、
  `recycledContainerIdDoesNotRecycleItsEatSession`）。本轮没有新增/删除/弱化任何测试，
  因此没有新的反向验证条目。
- 仍未验证（写 `NOT RUN` / `BLOCKED`，不得当作 PASS）：真实客户端 T1–T8、真实屏幕打开/关闭、
  D80 槽位同 tick 缺口，以及 #46 的 C3c/C2/E/B1–B3。
- CI：push 已触发 PR #47 的新 head CI，`4af34d8` 上 **5/5 全绿**
  （`build` / `gametest` / `Analyze Java` / `CodeQL` / `python-tools`）；
  PR 状态 `mergeable=true`、`state=blocked`（Draft + 待审），Draft 标记未改动。
- PR 描述已同步到真实提交（去掉“本 PR 含 #42 整栈”“177 GameTest”“13bc42d CI 5/5”等旧结论）。

## 上一次同步（2026-12-13，#42 并入 main 之前）

- `.wt/s3a` 用普通 merge 把 `origin/main`（`4d7271c`）并入 #42，产出 `9d34c0b`
  （父母 `10c9b7a` + `4d7271c`）；当时只有 `DECISIONS.md`/`PROGRESS.md` 文档冲突。
- 该 tip 随后由 owner 以 squash 合入 main，成为 `0c24633`；计数 255 单测 / 183 GameTest
  （175→183 的 +8 全部来自 #46 的 D83 GameTest）。

## 程序组职责

- 产品代码：`src/main/java` 为 common（不得 import `net.minecraft.client.*`）；
  `src/client/java` 仅渲染/输入/屏幕。
- 服务端权威：客户端只发意图；计时、槽位、结算、AI 目标都在逻辑服务端。
- Fabric API 优先，Mixin 仅在无 API 时使用；先查 26.2 反编译源码再写签名。
- 每个行为变更都要有单测或 GameTest；至少 `./gradlew build`，玩法改动加 `runGameTest`。
- 新增守卫/回归测试要反向验证：移除守卫 → 确认精确失败 → 恢复。
- 设计决策写入 `DECISIONS.md` 的下一个编号；索引行和正文标题同时改。
- 程序组不直接联系测试组；实机请求写在给审核组的 PR 评论里。

## 环境命令

```powershell
# JAVA_HOME 由操作者指向本机 JDK 25（文档不写死路径）
# 需要代理时由操作者先设置 HTTPS_PROXY（文档不写死）
# 需要代理时由操作者先设置 HTTP_PROXY（文档不写死）
cd <repo>/.wt/<worktree>
.\gradlew.bat build --console=plain
.\gradlew.bat runGameTest --console=plain
```

- 26.2 源码：`.dev-sources/minecraft/common`、`.dev-sources/minecraft/client`、
  `.dev-sources/deps/fabric-api/<module>`。
- 屏幕访问是 `Gui.screen()` / `minecraft.gui.screen()`，没有 `Minecraft.screen`。
- 核对 PR/CI（本机 `gh` GraphQL 超时）：
  `Invoke-RestMethod https://api.github.com/repos/SweetDumplingPorridge/g2xmc/pulls/47`

## 下一步

见 `TODO.md`。长期方向见 `PLAN.md`。完成一项后更新本文件的 PR 表、`TODO.md` 和
`PROGRESS.md`（如涉及产品进度）。
