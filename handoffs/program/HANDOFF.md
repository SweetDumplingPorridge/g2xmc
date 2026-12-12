# 程序组交接（program / `g2-program`）

> 只由程序组维护。启动顺序：`AGENTS.md` → `PROMPT.md` → 本文件 → `PLAN.md` → `TODO.md`。
> `HANDOFF.md`（仓库根）只是跨组索引，不要把本文件内容写回去。

## 基线（2026-12-12）

- 仓库：`D:\G2_Depart_Minecraft_Version`，GitHub `SweetDumplingPorridge/g2xmc`。
- `main` = `9f9a0a4`：已包含 #39（S1+S2）、#41（issue #40 文档）、#44（D82 HUD/死亡门控）、
  #46（D83 downed 状态）。
- JDK 25：`C:\Users\114514\.jdks\jdk-25.0.5.1+2`；Gradle 前设置 `JAVA_HOME`。
- 网络：Maven 用 Aliyun 镜像；`gh`/Loom 需要时使用 `127.0.0.1:12000` 代理。
- 只跑 `runClient` / `runServer` / `runGameTest`，不启动用户真实 Minecraft。

## 开放 PR / 分支

| PR | 分支 / worktree | tip | 状态 |
| --- | --- | --- | --- |
| **#42** | `feat/20261212-s3a-combat-eat` / `.wt/s3a` | `10c9b7a` | Draft；S3a+S3b+S3c 进度包（D80/D81/D84）；255 单测 / 175 GameTest；CI 5/5；C2S 默认关闭 |
| **#47** | `feat/s3c-tactical-backpack` / `.wt/s3c` | `2a50b79` | Draft；S3c 战术背包（D85）+ 合并顺序（D86）；含 #42 栈；255 单测 / 177 GameTest；CI 5/5 |
| **#48** | `test/20261212-creeper-fuse` / `.wt/fusetest` | `74b23e1` | Draft；test-only；真实 `SwellGoal` 缓存 + 主动点燃；161 GameTest；CI 5/5 |
| #34 | `auto/20261210-0340-m2-camp-wiring` / `.wt/m2-pr` | `154732b` | Draft；等测试组新 SHA 复跑；#31 剩余闸门 |
| #44 | `fix/20261212-death-hud` | `8baf923` | **已合并**（D82） |
| #46 | `fix/20261212-downed-state` | `9f9a0a4` 合并提交 | **已按 D87 合并**（D83）；C3a/C3b 实机 PASS，C3c/E/B 仍待测试组 |
| #43 | `fix/hud-on-death-screen` | `ebe5fd6` | 已关闭（被 #44 取代） |

## 当前阻塞 / 不变量

1. **D86 合并顺序**：#42 `10c9b7a` 先合入 `main`，再让 #47 同步新 main 后合入。
   若 owner 选择整栈一次合入，必须在同一决定中把 #42 标为 superseded。
   #47 当前包含 #42 整栈，不能当作“只含 S3c”合入。
2. **D80 仍开放**：两次 tick 检查之间“改完又改回”不可见；S3c 前需要服务端槽位版本/修改拦截。
   没有补上之前不得开放普通玩家入口。
3. **C2S/普通玩家入口默认关闭**：`-Dg2xmc.combatBackpack=true` + GAME MASTER；`/g2` 是
   唯一调试入口。#47 的实机清单 T1–T8 仍由测试组执行。
4. **#48 是测试补强**，产品代码未改；按 D87 可合入，但需审核/owner 处理。
5. **#46 的未完成实机项**：C3c 阈值瞬间、C2 预锁定、E 的苦力怕/末影人完整回归、B1/B2/B3。
   不把 GameTest 当作实机 PASS。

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
$env:JAVA_HOME='C:\Users\114514\.jdks\jdk-25.0.5.1+2'
$env:HTTPS_PROXY='http://127.0.0.1:12000'
$env:HTTP_PROXY='http://127.0.0.1:12000'
cd D:\G2_Depart_Minecraft_Version\.wt\<worktree>
.\gradlew.bat build --console=plain
.\gradlew.bat runGameTest --console=plain
```

- 26.2 源码：`.dev-sources/minecraft/common`、`.dev-sources/minecraft/client`、
  `.dev-sources/deps/fabric-api/<module>`。
- 屏幕访问是 `Gui.screen()` / `minecraft.gui.screen()`，没有 `Minecraft.screen`。

## 下一步

见 `TODO.md`。长期方向见 `PLAN.md`。完成一项后更新本文件的 PR 表、`TODO.md` 和
`PROGRESS.md`（如涉及产品进度）。
