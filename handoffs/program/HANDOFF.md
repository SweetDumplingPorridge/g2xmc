# 程序组交接（program / `g2-program`）

> 只由程序组维护。启动顺序：`AGENTS.md` → `PROMPT.md` → 本文件 → `PLAN.md` → `TODO.md`。
> `HANDOFF.md`（仓库根）只是跨组索引，不要把本文件内容写回去。

## 基线（2026-12-13）

- 仓库：本仓库（根目录由操作者决定，下称 `<repo>`），GitHub `SweetDumplingPorridge/g2xmc`。
- `main` = `4d7271c`：#49/#50 交接文档入库、#51 注册 g2-security、#52 同步交接基线与
  D89 编号；产品代码基线仍是 `9f9a0a4`，已包含 #39（S1+S2）、#41（issue #40 文档）、
  #44（D82 HUD/死亡门控）、#46（D83 downed 状态）。
- JDK 25：由操作者设置 `JAVA_HOME` 指向本机 JDK 25；文档不写死安装路径。
- 网络：Maven 用 Aliyun 镜像；`gh`/Loom 需要代理时由操作者自行配置，文档不写死。
- 只跑 `runClient` / `runServer` / `runGameTest`，不启动用户真实 Minecraft。

## 开放 PR / 分支

| PR | 分支 / worktree | tip | 状态 |
| --- | --- | --- | --- |
| **#42** | `feat/20261212-s3a-combat-eat` / `.wt/s3a` | `9d34c0b` | Draft；S3a+S3b+S3c 进度包（D80/D81/D84）；已合并 main `4d7271c`（merge `9d34c0b`，父母 `10c9b7a`+`4d7271c`），审核组所指的机械冲突已解；255 单测 / 183 GameTest；CI 已随 push 触发，结果**未核对**；C2S 默认关闭 |
| **#47** | `feat/s3c-tactical-backpack` / `.wt/s3c` | `2a50b79` | Draft；S3c 战术背包（D85）+ 合并顺序（D86）；含 #42 栈（旧 tip `10c9b7a`）；255 单测 / 177 GameTest；CI 5/5；**需按新 #42 重新同步** |
| **#48** | `test/20261212-creeper-fuse` / `.wt/fusetest` | `74b23e1` | Draft；test-only；真实 `SwellGoal` 缓存 + 主动点燃；161 GameTest；CI 5/5 |
| #34 | `auto/20261210-0340-m2-camp-wiring` / `.wt/m2-pr` | `154732b` | Draft；等测试组新 SHA 复跑；#31 剩余闸门 |
| #44 | `fix/20261212-death-hud` | `8baf923` | **已合并**（D82） |
| #46 | `fix/20261212-downed-state` | `9f9a0a4` 合并提交 | **已按 D87 合并**（D83）；C3a/C3b 实机 PASS，C3c/E/B 仍待测试组 |
| #43 | `fix/hud-on-death-screen` | `ebe5fd6` | 已关闭（被 #44 取代） |

## 当前阻塞 / 不变量

1. **D86 合并顺序**：#42 新 tip `9d34c0b` 先合入 `main`，再让 #47 同步新 main 后合入。
   若 owner 选择整栈一次合入，必须在同一决定中把 #42 标为 superseded。
   #47 当前包含 #42 整栈（仍在旧 tip `10c9b7a`），不能当作“只含 S3c”合入；
   #42 移动后 #47 必须重新同步，否则会退回到已解掉的 `DECISIONS.md`/`PROGRESS.md` 冲突。
2. **D80 仍开放**：两次 tick 检查之间“改完又改回”不可见；S3c 前需要服务端槽位版本/修改拦截。
   没有补上之前不得开放普通玩家入口。
3. **C2S/普通玩家入口默认关闭**：`-Dg2xmc.combatBackpack=true` + GAME MASTER；`/g2` 是
   唯一调试入口。#47 的实机清单 T1–T8 仍由测试组执行。
4. **#48 是测试补强**，产品代码未改；按 D87 可合入，但需审核/owner 处理。
5. **#46 的未完成实机项**：C3c 阈值瞬间、C2 预锁定、E 的苦力怕/末影人完整回归、B1/B2/B3。
   不把 GameTest 当作实机 PASS。

## 最近一次同步（2026-12-13，#42 合并 main）

- 操作：`.wt/s3a`（分支 `feat/20261212-s3a-combat-eat`，原 tip `10c9b7a`）用普通 merge 并入
  `origin/main`（`4d7271c`），产出 merge commit `9d34c0b`（父母 `10c9b7a` + `4d7271c`）；
  未 rebase、未 force-push、未改已发布提交信息。合并前确认该 worktree 无未提交改动，
  没有把根工作区或别组 worktree 的改动带进来。推送是普通 fast-forward
  `10c9b7a..9d34c0b`。
- 冲突：只有 `DECISIONS.md`（2 处）与 `PROGRESS.md`（1 处）两个文档文件，均按“保留双方语义”处理。
  `DECISIONS.md` 索引表现在按数字顺序各列一次 D80/D81/D82/D83/D84/D87/D88；正文保留分支的
  D80/D81/D84 与 main 的 D83，D82 两侧相同故只留一份；未重编号、未删除、未改写任何旧条目。
  main 上没有 D85/D86（它们在 #47 上），所以这一侧没有可保留的内容；下一个新号仍是 **D89**。
  `PROGRESS.md` 保留 main 的 12-12 D83（#46）条目与分支的 12-12 S3b（D81）/S3a（D80）条目，
  按新→旧排列，没有覆盖任何一方。
- 代码文件（`CombatLifecycle`/`Downed`/`WeaponSlots`/`G2Commands`/`SliceGameTest`）自动合并，
  另做了语义核对：#46 的 D83 守卫（倒地拒绝手动退战、`die()` 前把 health 置 0）与分支的 S3 钩子
  （退战与 `Downed.enter` 处 `CombatBackpack.close`）同时存在；`SliceGameTest` 正好是两侧测试
  方法的并集（182 个 `@GameTest`，无重复、无丢失）。
- 验证（JDK 25）：`build` **255 单测** 0 失败；`runGameTest` **183 全过**。
  175→183 的 +8 全部来自 #46 的 D83 GameTest（#46 未新增单测），不是本次合并新增的测试。
- 仍未验证（写 `NOT RUN` / `BLOCKED`，不得当作 PASS）：S3-1..12 实机清单、S3-13、真实屏幕
  打开/关闭、T1–T8、D80 槽位同 tick 缺口收口，以及 #46 的 C3c/C2/E/B1–B3。
- CI：push 已触发 PR #42 的 `pull_request` 工作流（build/gametest/codeql）；本机 `gh` 访问
  `api.github.com` 为 TLS 超时，**运行结果未核对**，需要能联网的人确认 5/5。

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

## 下一步

见 `TODO.md`。长期方向见 `PLAN.md`。完成一项后更新本文件的 PR 表、`TODO.md` 和
`PROGRESS.md`（如涉及产品进度）。
