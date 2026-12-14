# 程序组短期任务（program TODO）

> 只放可执行、可勾选的短期任务；完成即勾选并在 `HANDOFF.md` 更新 tip/证据。
> 每次开始工作先读 `HANDOFF.md` 和本文件，按顺序取最高优先级未完成项。

## 进行中

- [ ] **#73 S5 目标侧补丁（D95）`3f4bd4d`**：**Draft，已 APPROVE，等审核/owner 处置**。
      （★ head 在记录期间由 `fcf42e3` 前进到 `3f4bd4d`——后者只清理夹具/注释，仍是同 2 文件、
      同 8 条 GameTest、同断言文案。）
      `NoiseBus` 的类型过滤由 `entityTags().contains("g2_infected")`（**从未匹配任何实体**）改为
      `mob instanceof NecromorphMob`，最近玩家筛选补 `Necromorphs::canAttack`（收口 D83 的倒地）；
      方盒 `40×20×40` 与「每只 Mob 挑离自己最近的玩家」**逐位不变**。
      `build` **319 单测 / 38 类**、`runGameTest` **`All 229 required tests passed`**（main 227 + 2），
      `fcf42e3` 的 CI 5/5（`3f4bd4d` 的 CI 亦 5/5，但 319/229 未在本机对该 head 复跑）；三条反向验证精确失败后恢复。**分支只改 2 个文件**
      （`NoiseBus.java` + `NoiseGameTest.java`），无新依赖/版本/Mixin/client-only 类。
      实机/画面/多人/寻路 **NOT RUN**；球形听觉另立设计（属 S6）。
      **合入前不得声称 main 上的爆炸噪音会改目标。**
- [x] **S5-1 噪音事件模型与可插拔 `NoiseModel`（D94）**：**已合入 main `1ca95b1`**（#69；
      feature head `9a8da8a`，分支 `feat/20261213-s5-noise-model` / `.wt/s5-noise`，基线 `3290503`）。
      `NoiseEvent`（kind/位置/维度/来源/基础响度/乘数）+ `NoiseModel`（纯/有界/完备）+
      `WeightedNoiseModel`（占位数值逐位不变、新 `EXPLOSION` 2.5、上限 128）+ `NoiseSnapshot`；
      枪声**走**消音器（因子进事件）、换弹**不受**消音器（DEFERRED）、爆炸新增事件（唯一故意的
      AI 可观察增量）；`/g2 noise` 打印整个快照。`build` **319 单测 / 38 类**、
      `runGameTest` **All 227 required tests passed**；反向验证 3 条精确失败后恢复。
      实机/多人/画面/数值平衡 **NOT RUN**（合入 ≠ 实机通过）。
- [x] **#70 D91 测试缺口补强**（test-only）：**已合入 main `661c160`**（head `440a554`），
      记录 #71 → `8fae734`。`removeItemNoUpdate`/`clearContent` 在**恢复之前**断言版本已 `+1`
      （恢复本身也是挂钩写入，晚断言证明不了什么），`pickSlot` 补「被交换两槽各 `+1`、被吃槽不变」
      的正向断言；`SliceGameTest` +57/−2，不新增用例；`build` **304 单测**、
      `runGameTest` **221 全绿**（与当时 main 相同）；反向验证 3 条精确失败。
      **D91 的三个注入点现在有行为级覆盖**。
      （以上两条已合入，留在本节只作近期索引；当前唯一未关闭项见下面的 `#48` 与偶发条目。）
- [x] **#67 D91 战斗背包槽位写计数（关闭 D80）**：已合入 main `f4e9636`（head `a4e9bd3`），
      **304 单测 / 221 GameTest**；`CombatSlotVersions` 每玩家 `int[36]` 单调写计数 +
      `InventoryMixin` 10 注入点 + 7 GameTest；复审 P3 已修（`pickSlot`→TAIL、受损分支精确槽）；
      `DECISIONS.md` **D91**；仅覆盖已挂钩入口，残余见 D91；真实客户端/专服/多人/集成服加载
      **NOT RUN**。**普通玩家入口仍关闭**。
- [x] **#65 S4-4b-1 C2S 意图层**：**已合入 main `3108e57`**（squash；当时 292 单测 / 214 GameTest，
      当前 main 319/227）；两个只带位置的意图包 + 服务端自解析 + `-Dg2xmc.attachments` 与
      GAMEMASTER 双门控 + `RequestBudget.Channel.ATTACHMENT` + overlay 反馈；D93 已写；
      反向验证 3 条精确失败。UI/键位、获取途径、实机全 DEFERRED / NOT RUN。
- [x] **#64 S4-4a 修订一**（#61 云端复审）：**已合入 main `087e4a0`**（squash）；`MODIFIED_ATTACHMENT`
      + D92 修订一；当时 278 单测 / 204 GameTest。合入后本条从“等处置”转为基线事实。
- [x] **#63 / #61 已合入 main `39bcc65`**：S4-4a（#61，`edd6cac`）与其记录（#62）已在 main；
      S4-4a 的复审结论由 #64 跟进并已合入。UI/获取途径仍是 S4-4b 的剩余部分（意图层见 #65）。
- [x] **#56 S4-1/S4-2/S4-3 复审**：已随 #56 合入 main `b3c53dc`；S4-4 的取舍已拆成
      S4-4a（#61，已合）、S4-4b-1（#65，本轮）与 S4-4b 的其余部分（未做）。
- [~] **#57（issue #55）真实客户端验证**：等测试组在合并后的 head 上跑——拔枪/收枪两姿态按 1–9
      槽位不动、退出战斗后恢复、创造/旁观照常、滚轮仍被拦、客户端启动日志无 mixin apply 失败、
      多人互不影响。drain 逻辑本身无法用 GameTest 覆盖，不得用 190 项 GameTest 代替。
- [~] **#47 T1–T8**：测试组在 main `cc19d72` 上实机（#42+#47+#46 已同栈），单独记录 SHA；
      不得用 185 项 GameTest 代替 T1–T8，也不得用 #42 的 183 计数。
- [ ] **#48 测试补强 `74b23e1`**：等待审核/owner 处置；已 CI 5/5、161 GameTest。
      若要求修改，只改 `SliceGameTest`，保持产品代码不变。
- [ ] **偶发：`SliceGameTest.skeletonKeepsItsBody`**（2026-12-13 复现一次）：共享关卡里
      skeleton 死亡后没转成 `NecromorphSkeleton`，报“conversion cap box”内 0 只，立即复跑通过。
      与 S4 无关；下次有人碰到时先确认是否转化被 cap/时序挡住，再决定是否加固，不要先弱化断言。
- [ ] **偶发：`SliceGameTest.transformedNecromorphVariantsDoNotTargetDownedPlayers`**
      （2026-12-13 在 `.wt/attach-components` 复现一次）：`variant 3 must drop a target that went
      down on tick 0`，同一次会话内立即复跑 204/204 通过。该测试不读配件代码，与上一条同性质；
      下次碰到先看 downed 状态与变体目标选择的时序，不要先放宽断言。

## 已完成（本轮）

- [x] **D91 / PR #67 `a4e9bd3` → main `f4e9636`**：用服务端**单调槽位写计数**覆盖 D80 的同 tick
      缺口——`CombatSlotVersions`（每玩家 `int[36]`，写入发生时递增、只增不减、写回原内容不撤销）+
      `InventoryMixin` 10 注入点（精确槽位 6 / 整体覆盖 4，`defaultRequire: 1`）+ `CombatEating`
      先比版本再比内容 + `g2xmc.common.mixins.json`（common，不是 server）；
      `build` **304 单测 / 37 类**、`runGameTest` **All 221 required tests passed**；
      复审 P3 已修（`pickSlot`→TAIL、受损分支记精确槽）+ 3 条反向验证；**D91**。
      仅覆盖已挂钩入口，残余见 D91；**普通玩家入口未开**；实机/多人 NOT RUN。

- [x] **S4-4b-1 / PR #65** `1901ba7`（`c7e1ed5` 功能 + `b4a0d1a` 合并 main + `e1c6e48` 映射 + `1901ba7` D93）：
      `AttachmentNetwork`（install/remove 意图包、`WeaponSource`、`Reply`、门控、自解析、写回）+
      `AttachmentNetworkGameTest` 10 条 + `AttachmentIntentCodecTest` 13 条 + `RequestBudget` 新通道；
      `build` **292 单测 / 36 类**、`runGameTest` **All 214 required tests passed**；
      反向验证 3 条精确失败后恢复；**D93**。
      同时修掉上一轮留下的半反证状态：恢复 LOADOUT 写回，并把战斗武器槽改成**副本解析**
      （否则写回无法被任何测试区分）。

- [x] **S4-4a 修订一 / PR #64** `9abfd02`：安装入口拒绝**非默认组件**配件
      （新 `Outcome.MODIFIED_ATTACHMENT`，不消耗、不快照、原栈不动），卸下仍返回默认栈；
      `AttachmentInstallGameTest` +4（改名被拒 / `custom_data` 被拒 / 卸下给默认栈 / 同款未满堆合并）；
      `build` **278 单测**、`runGameTest` **All 204 required tests passed**；反向验证 2 条精确失败；
      新增 **D92 修订一**（索引行同步，未占用 D93）；完整组件保留 DEFERRED。

- [x] **S4-4a / PR #61** `fd1c1d5`：配件物品（`g2xmc:suppressor` / `g2xmc:scope`，16×16 占位美术）
      + 服务端 `AttachmentInstall`（独立 `Outcome`、只消耗 1 个、背包满拒绝不丢件）+ debug 门控的
      `/g2 attachment …`；`AttachmentInstallGameTest` 10 条 + `AttachmentItemResourceTest` 3 条；
      `build` **278 单测** / `runGameTest` **All 200 required tests passed**；8 项反向验证已记录；
      新增 **D92**；UI/C2S/配方/掉落/正式美术 DEFERRED（S4-4b）。
- [x] **#56 P3 修复**：`WeaponAttachments.STREAM_CODEC` 加与 `CODEC` 等价的校验
      （共用 `rejection`；解码 `DecoderException`、编码 `IllegalStateException`）；
      `AttachmentCodecTest` +4 条（14 → 18），反向验证三条精确失败后恢复；
      `build` 273 单测 / `runGameTest` 189 全过；D89 与 PLAN §8.8 措辞改为准确表述。
- [x] **issue #55 / PR #57** `2fce154`：战斗模式数字键守卫（D90）；并入 `b3c53dc` 后
      275 单测 / 190 GameTest；三项反向验证已记录；真实客户端 NOT RUN。Draft 等审核。
- [x] **#42** 已 squash 合入 `0c24633`；255 单测 / 183 GameTest。
- [x] **#47** 已 squash 合入 `cc19d72`；255 单测 / 185 GameTest；审核 APPROVE（评论 7668499850）。
- [x] **#53** 云端文档 PR `701357f`：本地审核 APPROVE（评论 7668400233），等云端合并。

## 等待外部决定（程序组不擅自推进）

- [x] **D80 槽位同 tick**：已设计并实现为 **D91**（#67 `f4e9636`），见「已完成（本轮）」。
      仅覆盖已挂钩的 `Inventory` 写入口，残余见 D91；**普通玩家入口仍关闭**；合 PR ≠ 实机通过。
- [ ] **#34 `154732b`**：等测试组按新 SHA 复跑；处理赠品/坏回执/双人闸门后再谈 Ready。
- [ ] **N-4 实机判据（D95 决策 5，交测试组；程序组不代跑，状态 `NOT RUN`）**：证明「离怪最近」
      而不是「离爆炸最近」——把一只**正常生成**的尸变体放在与爆炸点**同层**、且在 `40×20×40` 盒内；
      两名玩家，一名**离爆炸更近**、一名**离怪更近**；触发爆炸（`DangerZones` slam 或 BOMBER 自爆）
      后**断言实际目标 = 离怪更近者**。
      **不要**用「怪物有没有走到那条玩家身边」当证据（寻路/视线/地形/AI 冷却都会影响，两种规则
      也可能走到同一个人身边）；**不要**用事件/快照/半径对不对代替（那正是 D95 修掉的假证据）。
      需要等 **#73 合入**后在 main 上跑，否则测的是缺陷版本（目标响应为零）。


## 下一步开发（优先级顺序）

1. [x] **S4-1 配件数据模型**：`AttachmentSlot`（muzzle/optic）、`WeaponAttachments` record、
       `G2Components.ATTACHMENTS` 持久化/网络 codec；空/缺省值必须与当前数值一致。
       已随 #56 合入 main `b3c53dc`（D89）。
2. [x] **S4-2 射击效果接入**：`WeaponActions.shoot` 读取配件——
       消音器只降 `NoiseBus` 噪音（不改伤害/命中），瞄具只收瞄准散布（不改腰射）；
       无配件时保持现有行为。已随 #56 合入 main `b3c53dc`。
3. [x] **S4-3 测试**：codec round-trip、无配件基线不变、消音器降噪、瞄具散布、
       非法组合拒绝；至少一条 GameTest，反向验证关键生效分支。
       已随 #56 合入（+18 单测 / +4 GameTest）。
4. [x] **S4-4a 物品 + 服务端安装/卸下**：`g2xmc:suppressor` / `g2xmc:scope` 物品（16×16 占位
       美术 + 定义/模型/语言）、`AttachmentInstall`（`install`/`remove`，独立 `Outcome`，
       背包满拒绝且不丢件）、debug 门控的 `/g2 attachment …`；10 GameTest / 3 单测，
       `build` 278 / `runGameTest` 200 全绿；D89 未改动，新增 **D92**。已随 #61 合入 main
       `edd6cac`；复审修订一（拒绝非默认组件配件）随 #64 合入 `087e4a0`（D92 rev1）。
5. [x] **S4-4b-1 C2S 意图层**：两个只带位置的 `Serverbound*` 意图包 + **服务端自己解析**玩家背包/
   `PlayerProfile` 里的枪与配件栈（不信客户端给的栈引用）+ `RequestBudget.Channel.ATTACHMENT`
   （4/窗口，独立桶）+ `-Dg2xmc.attachments` 与 GAMEMASTER 双门控 + overlay 反馈；
   `build` 292 / `runGameTest` 214 全绿；新增 **D93**。PR **#65** 已以 squash 合入 main
   `3108e57`。**不含**屏幕/键位与获取途径。
6. [ ] **S4-4b 安装界面 + 获取途径**：屏幕与交互（含 HUD 图标/tooltip 镜像）、配方/掉落/商店、
   普通玩家入口开关；实机验收归测试组。开工前先看清：D91 已随 #67 合入，覆盖已挂钩的
   `Inventory` 写入口，残余见 D91；入口开关直接沿用「写计数 + 服务端复核」结论，不要再另起一套；
   新界面要不要复用 #65 的意图包也要在这里定（目前没有客户端发送代码）。
7. [x] **S5-1 噪音模型**：把 S4 消音器接到统一 `NoiseModel`，补事件级测试。已落地为 **D94**
   并**以 squash 合入 main `1ca95b1`**（PR #69，`feat/20261213-s5-noise-model`，feature head
   `9a8da8a`）：事件 + 模型 + 快照三层分离，枪声/换弹/爆炸统一入口，`build` 319 / `runGameTest` 227。
   剩余部分见下一条 S5-2。
8. [ ] **S5-2 噪音的其余部分（下一步开发从这里开始）**（按此顺序）：
   1. **Creeper 引信爆炸接进 `NoiseBus`**：原版苦力怕爆炸不经总线；需要原版爆炸/引信侧的钩子，
      并与 #48 的引信测试（`test/20261212-creeper-fuse`）对齐，避免两套引信观测口径；
   2. **换弹是否受消音器影响**：D94 决策 7 明确 DEFERRED，等隐身/音频口径与 S6 的听觉状态机一起定；
   3. **噪音可视化**：调试粒子已有（每 4 game tick 的 `NOTE`），但没有 HUD 指示/半径渲染；
      PLAN 的 P2 里程碑把「调试可视化」算在 S5 里；
   4. **事件历史与分桶**：`NoiseBus` 现在只留**最近一条**、服务器级静态量；按玩家/维度分桶或保留
      短历史都要先想清生命周期（D34）与内存上限；
   5. **玩法平衡**：`EXPLOSION_BASE_LOUDNESS = 1.0`、权重 2.5、上限 128 都是作者锚点（原作表没有
      noise 列），要等 S6 敌人听觉状态机落地后再调。

## 收尾 / 记录

- [ ] 每完成一项：更新 `HANDOFF.md` 的 PR 表与基线、`PROGRESS.md`（产品进度）、
      必要时 `DECISIONS.md`；PR 描述与实际 commit/test 数一致。
- [ ] **`PROGRESS.md` 的欠账（已连续多轮未改）**：它最新一条仍是 2026-12-13 的 S3c（D85），
      S4 的 #56/#61/#64/#65、#67 的 D91 与 S5-1（#69/D94）都没进过它，而且 S3c 那条还写着
      「同 tick 外部源槽变更约束仍待完成」（D91 已关闭）。**需要单独一轮**把它重写到当前状态，
      不要在每个功能 PR 里塞一行（只会让它更不一致）。
- [ ] 新决策编号从 **D96** 起（D91=#67 槽位写计数、D92=S4-4a、D93=S4-4b-1、D94=#69 S5-1 噪音
      模型、**D95=#73 S5 目标侧** 均已占用；S4-4a 的复审修订写在 **D92 修订一**、不占新号）；
      索引行与正文标题同时改。D91/D94 的正文已随 #67 / #69 在 main `1ca95b1` 上，
      **D95 的正文目前只在 #73 与 docs 分支 `docs/20261214-noise-targets` 上、尚未进 main**——
      合入前不要把 D95 当成 main 的事实来引用。
- [ ] 不把未跑的实机项写成 PASS；写 `NOT RUN` / `BLOCKED` 并注明原因。
- [ ] **发现（仍未收口）**：`DecisionsIndexTest` 只校验 `DECISIONS.md` 的索引↔正文，
  **不覆盖** `handoffs/program/PLAN.md` 的决策索引——`PLAN.md` 里的 `D91=#67`、`D94=#69`
  仍没有任何机器检查（D94 正文现在已在 `DECISIONS.md`，风险只剩 `PLAN.md` 的索引行本身）。
  若要收口，可在 docs 分支加一条只读检查（PLAN 索引行的编号 ⊆ `DECISIONS.md` 正文编号，
  或对"前向引用"显式白名单）。本轮只改文档，不实现该检查。

## 已完成（保留索引）

- [x] **D86 两步**：#42 合入 `0c24633`，#47 合入 `cc19d72`；255 单测 / 185 GameTest。
- [x] **issue #55 / #57**：数字键守卫（**D90**，初稿误记 D89——S4 先占用 D89）；`2fce154`
      并入 main `b3c53dc` 后 275 单测 / 190 GameTest。
- [x] **#56 / S4-1+S4-2+S4-3**：合入 main `b3c53dc`（D89）；main 基线 273 单测 / 189 GameTest。
      唯一剩余 S4 项是 S4-4（物品/获取/安装 UI）。
