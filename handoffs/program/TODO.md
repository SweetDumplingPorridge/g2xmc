# 程序组短期任务（program TODO）

> 只放可执行、可勾选的短期任务；完成即勾选并在 `HANDOFF.md` 更新 tip/证据。
> 每次开始工作先读 `HANDOFF.md` 和本文件，按顺序取最高优先级未完成项。

## 进行中

- [ ] **#70 D91 测试缺口补强**（test-only，Draft，`440a554`）：`removeItemNoUpdate`/`clearContent`
      在**恢复之前**断言版本已 `+1`（恢复本身也是挂钩写入，晚断言证明不了什么），`pickSlot` 补
      「被交换两槽各 `+1`、被吃槽不变」的正向断言；`SliceGameTest` +57/−2，不新增用例；
      `build` **304 单测**、`runGameTest` **221 全绿**（与 main 相同）；反向验证 3 条精确失败。
      等审核/owner 处置；**合入前不声称 D91 的三个注入点已被行为级覆盖**。
      若要求修改，只改 `SliceGameTest`，保持产品代码与注入点不变。
- [x] **#67 D91 战斗背包槽位写计数（关闭 D80）**：已合入 main `f4e9636`（head `a4e9bd3`），
      **304 单测 / 221 GameTest**；`CombatSlotVersions` 每玩家 `int[36]` 单调写计数 +
      `InventoryMixin` 10 注入点 + 7 GameTest；复审 P3 已修（`pickSlot`→TAIL、受损分支精确槽）；
      `DECISIONS.md` **D91**；仅覆盖已挂钩入口，残余见 D91；真实客户端/专服/多人/集成服加载
      **NOT RUN**。**普通玩家入口仍关闭**。
- [~] **#65 S4-4b-1 C2S 意图层**：**已合入 main `3108e57`**（squash），main 基线 **292 单测 / 214 GameTest**；
      两个只带位置的意图包 + 服务端自解析 + `-Dg2xmc.attachments` 与 GAMEMASTER 双门控 +
      `RequestBudget.Channel.ATTACHMENT` + overlay 反馈；D93 已写；反向验证 3 条精确失败。
      UI/键位、获取途径、实机全 DEFERRED / NOT RUN。
- [~] **#64 S4-4a 修订一**（#61 云端复审）：**已合入 main `087e4a0`**（squash）；`MODIFIED_ATTACHMENT`
      + D92 修订一；278 单测 / 204 GameTest。合入后本条从“等处置”转为基线事实。
- [~] **#63 / #61 已合入 main `39bcc65`**：S4-4a（#61，`edd6cac`）与其记录（#62）已在 main；
      S4-4a 的复审结论由 #64 跟进并已合入。UI/获取途径仍是 S4-4b 的剩余部分（意图层见 #65）。
- [~] **#56 S4-1/S4-2/S4-3 复审**：已随 #56 合入 main `b3c53dc`；S4-4 的取舍已拆成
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
7. [ ] **S5-1 噪音模型**：把 S4 消音器接到统一 `NoiseModel`，补事件级测试。

## 收尾 / 记录

- [ ] 每完成一项：更新 `HANDOFF.md` 的 PR 表与基线、`PROGRESS.md`（产品进度）、
      必要时 `DECISIONS.md`；PR 描述与实际 commit/test 数一致。
- [ ] 新决策编号从 **D94** 起（D89=S4 配件、D90=#55 数字键守卫、D91=#67 槽位写计数、
      D92=S4-4a、D93=S4-4b-1 均已占用；S4-4a 的复审修订写在 **D92 修订一**、不占新号）；
      索引行与正文标题同时改。D91 的正文随 Draft #67，本 docs 分支不复制。
- [ ] 不把未跑的实机项写成 PASS；写 `NOT RUN` / `BLOCKED` 并注明原因。
- [ ] **发现（本轮 docs 同步）**：`DecisionsIndexTest` 只校验 `DECISIONS.md` 的索引↔正文，
  **不覆盖** `handoffs/program/PLAN.md` 的决策索引——所以本轮 `PLAN.md` 里的
  `D91=#67`（D91 正文只在 Draft #67 里）**没有任何机器检查**。若要收口，可在 docs 分支加一条
  只读检查（PLAN 索引行的编号 ⊆ `DECISIONS.md` 正文编号，或对"前向引用"显式白名单）。
  不在本轮做：本轮只允许改文档。

## 已完成（保留索引）

- [x] **D86 两步**：#42 合入 `0c24633`，#47 合入 `cc19d72`；255 单测 / 185 GameTest。
- [x] **issue #55 / #57**：数字键守卫（**D90**，初稿误记 D89——S4 先占用 D89）；`2fce154`
      并入 main `b3c53dc` 后 275 单测 / 190 GameTest。
- [x] **#56 / S4-1+S4-2+S4-3**：合入 main `b3c53dc`（D89）；main 基线 273 单测 / 189 GameTest。
      唯一剩余 S4 项是 S4-4（物品/获取/安装 UI）。
