# 程序组交接（program / `g2-program`）

> 只由程序组维护。启动顺序：`AGENTS.md` → `PROMPT.md` → 本文件 → `PLAN.md` → `TODO.md`。
> `HANDOFF.md`（仓库根）只是跨组索引，不要把本文件内容写回去。

## 基线（2026-12-13）

- 仓库：本仓库（根目录由操作者决定，下称 `<repo>`），GitHub `SweetDumplingPorridge/g2xmc`。
- `main` = `cc19d72`：**S3 已全部合入**——#42（`0c24633`，squash，S3a/S3b/进度包）与
  #47（`cc19d72`，squash，S3c 战术背包）。其下是 `4d7271c`（#49/#50/#51/#52）与
  `9f9a0a4`（#39 S1+S2、#41 文档、#44 D82、#46 D83）。
- #42 最终计数：`build` **255 单测**、`runGameTest` **183 GameTest**；
  #47 合并后：**255 单测 / 185 GameTest**。
- JDK 25：由操作者设置 `JAVA_HOME` 指向本机 JDK 25；文档不写死安装路径。
- 网络：Maven 用 Aliyun 镜像；`gh` 的 GraphQL 端点在本机 TLS 超时，读取 PR/CI 状态改用 REST
  （`api.github.com` 可直连）。文档不写死代理。
- 只跑 `runClient` / `runServer` / `runGameTest`，不启动用户真实 Minecraft。

## 开放 PR / 分支

| PR | 分支 / worktree | tip | 状态 |
| --- | --- | --- | --- |
| **#56** | `feat/20261213-s4-attachments` / `.wt/s4-attachments` | `ed9bb64` | Draft；S4-1/S4-2/S4-3（D89）；273 单测 / 189 GameTest；本地审核 APPROVE，P3（`STREAM_CODEC` 无校验）已修；S4-4/UI/物品未做 |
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
