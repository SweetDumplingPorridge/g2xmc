# 程序组交接（program / `g2-program`）

> 只由程序组维护。启动顺序：`AGENTS.md` → `PROMPT.md` → 本文件 → `PLAN.md` → `TODO.md`。
> `HANDOFF.md`（仓库根）只是跨组索引，不要把本文件内容写回去。

## 基线（2026-12-13）

- 仓库：本仓库（根目录由操作者决定，下称 `<repo>`），GitHub `SweetDumplingPorridge/g2xmc`。
- `main` = `3784a00`（`docs: record the S3 closeout and the cloud docs review (#54)`）：
  **S3 已全部合入**——#42（`0c24633`，squash，S3a/S3b/进度包）与
  #47（`cc19d72`，squash，S3c 战术背包），其上再叠 #54 的文档提交。
  其下是 `4d7271c`（#49/#50/#51/#52）与 `9f9a0a4`（#39 S1+S2、#41 文档、#44 D82、#46 D83）。
- 合并后的计数：`build` **255 单测**、`runGameTest` **185 GameTest**
  （本轮 #55 之后为 **257 单测 / 186 GameTest**）。
- JDK 25：由操作者设置 `JAVA_HOME` 指向本机 JDK 25；文档不写死安装路径。
- 网络：Maven 用 Aliyun 镜像；`gh` 的 GraphQL 端点在本机 TLS 超时，读取 PR/CI 状态改用 REST
  （`api.github.com` 可直连）。开 PR 用
  `Invoke-RestMethod -Method Post .../pulls`（`gh pr create` 会走 GraphQL 而超时）。
  文档不写死代理。
- 只跑 `runClient` / `runServer` / `runGameTest`，不启动用户真实 Minecraft。

## 开放 PR / 分支

| PR | 分支 / worktree | tip | 状态 |
| --- | --- | --- | --- |
| **#57** | `fix/20261213-hotbar-number-keys` / `.wt/hotbar-lock` | `2fce154` | Draft；issue #55 客户端数字键守卫（D89）；257 单测 / 186 GameTest；真实客户端 NOT RUN |
| **#42** | `feat/20261212-s3a-combat-eat` / `.wt/s3a` | `0c24633` | **已合并**（squash）；S3a+S3b+进度包；255 单测 / 183 GameTest；C2S 默认关闭 |
| **#47** | `feat/s3c-tactical-backpack` / `.wt/s3c` | `cc19d72` | **已合并**（squash）；S3c 战术背包（D85/D86）；255 单测 / 185 GameTest；T1–T8 仍待实机 |
| **#53** | `docs/fix-security-agent-handoff-links` | `701357f` | 云端文档 PR；本地审核 **APPROVE**（评论 7668400233）；等云端合并 |
| **#48** | `test/20261212-creeper-fuse` / `.wt/fusetest` | `74b23e1` | Draft；test-only；真实 `SwellGoal` 缓存 + 主动点燃；161 GameTest；CI 5/5 |
| #34 | `auto/20261210-0340-m2-camp-wiring` / `.wt/m2-pr` | `154732b` | Draft；等测试组新 SHA 复跑；#31 剩余闸门 |
| #44 | `fix/20261212-death-hud` | `8baf923` | **已合并**（D82） |
| #46 | `fix/20261212-downed-state` | `9f9a0a4` 合并提交 | **已按 D87 合并**（D83）；C3a/C3b 实机 PASS，C3c/E/B 仍待测试组 |
| #43 | `fix/hud-on-death-screen` | `ebe5fd6` | 已关闭（被 #44 取代） |

## 当前阻塞 / 不变量

1. **D86 已执行完毕**：#42 已合入 `0c24633`，#47 已同步并合入 `cc19d72`。
   剩下的是测试组 T1–T8（在 main 上实机）与 D80 收口；合并 ≠ 实机通过 ≠ 对玩家开放。
2. **D80 仍开放**（放普通入口前的硬门槛）：两次 tick 检查之间“改完又改回”不可见；需要
   服务端槽位版本或 Inventory 修改拦截。没有补上之前不得开放普通玩家入口。
3. **C2S/普通玩家入口默认关闭**：`-Dg2xmc.combatBackpack=true` + GAME MASTER；`/g2` 是
   唯一调试入口。#47 的实机清单 T1–T8 仍由测试组执行，程序组不代跑。
4. **#48 是测试补强**，产品代码未改；按 D87 可合入，但需审核/owner 处理。
5. **#46 的未完成实机项**：C3c 阈值瞬间、C2 预锁定、E 的苦力怕/末影人完整回归、B1/B2/B3。
   不把 GameTest 当作实机 PASS。
6. **#55 / #57 的真实客户端项未跑**：数字键守卫的 drain 逻辑与 mixin 实际 apply 只有
   真实客户端能证明；见下一节。不因为 257/186 通过就标 PASS。

## 本轮同步（2026-12-13，issue #55 客户端数字键守卫）

- **问题**：战斗模式下 1–9 数字键仍会切槽。26.2 的 `Minecraft#handleKeybinds`
  （`Minecraft.java:1969-1981`）自己 `consumeClick()` 九个 `options.keyHotbarSlots` 并直接
  `player.getInventory().setSelectedSlot(i)`，即**先预测、后发包**；服务端
  `handleSetCarriedItem` 拒绝并回 `ClientboundSetHeldSlotPacket` 纠正，客户端于是先错一个 tick。
  滚轮早有 `ClientHotbarScrollEvents`，数字键没有任何 FAPI 事件。
- **修法（D89）**：新增客户端 `MinecraftMixin`，在 `handleKeybinds` 的 `HEAD` drain
  `options.keyHotbarSlots[]`，判定走新增的
  `CombatHandPolicy#refusesHotbarSwitch(managed, stance)`。**没有**拦
  `Inventory#setSelectedSlot`（那条路径同时承载服务端纠正包）。服务端拒绝 + 纠正、
  滚轮事件、创造/旁观豁免全部保留；守卫只读本地玩家自己的按键与自己的 `ClientCombat`，
  hosted world 不会替客人决定。
- **改动面**（8 文件 +234/−5）：`src/client/.../mixin/client/MinecraftMixin.java`（新）、
  `g2xmc.client.mixins.json`、`combat/CombatHandPolicy.java`、`CombatHandPolicyTest`、
  `MixinEnvironmentTest`、`SliceGameTest`，以及 `LocalPlayerMixin` /
  `CombatClientInteraction` 的两处注释纠正（原文写“数字键由服务端拦”）。无版本变更。
- **验证**（JDK 25，本机 `.wt/hotbar-lock`）：`build` **257 单测** 0 失败 0 跳过；
  `runGameTest` **All 186 required tests passed**。+2 单测、+1 GameTest，没有删除或放宽任何
  既有测试。`CombatHandPolicy.allowsHotbarSwitch` 的 stance 真值表原本就有覆盖，本轮引用；
  `ServerGamePacketListenerMixin#handleSetCarriedItem` 此前**零自动化覆盖**，本轮是首个。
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
    未重编号、未删除、未改写任何旧条目；新决策编号仍是 **D89**。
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
