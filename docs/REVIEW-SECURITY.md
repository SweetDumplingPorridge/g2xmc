# 安全整改记录 — issue #12（2026-12-07 审计）

- **审计来源**：issue #12，基准提交 `d1c8395`
- **整改分支**：`security/audit-2026-12-07`，基于 `origin/main`（`d1c8395`）
- **技术栈不变**：Minecraft 26.2 / Fabric / Java 25
- **验收**：`./gradlew build` 177 单测全绿；`./gradlew runGameTest` 99/99；Python 10/10

---

## 逐条整改

### SEC-01（P0）管理与调试命令缺少权限控制 — 已修

`/g2` 的 12 个分支此前对所有玩家开放。现在是两档门：

| 门 | 判据 | 覆盖分支 |
| --- | --- | --- |
| `admin` | `permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)`（与 `/gamemode`、`/give` 同档） | `character`（可绕过战斗锁切角色）、`skill`（代扣点数解锁）、`kit`（发装备与点数）、`talent`（代扣点数） |
| `debug` | 同上 **且** `-Dg2xmc.debugCommands` 不为 `false` | `level`、`state`、`spawn`、`marker`、`convert`、`locate`、`noise` |

保留开放的分支：`info`（读自己的状态）、`combat`（自己的模式）、`skill list`、施放自己的技能——这些是自助操作，且服务端已有权威校验。

参数收紧：

- `level add` 的 amount 从 `integer(1)` 改为 `integer(1, 100)`。
- `state add` 的 key 加**六维白名单**（`str/vit/dex/agi/int/pow`），并给 `character set` / `state add` 加了 Tab 补全。

> 为什么门放在 `.requires(...)` 而不是 lambda 里：`requires` 会让无权者连 Tab 补全都看不到该分支，也不会进入执行体。

**26.2 差异**：`CommandSourceStack#hasPermission(int)` 已不存在，改为 `permissions().hasPermission(...)`；已在 `.dev-sources` 核对。

测试：`theAdminGateRefusesANormalPlayer`（GameTest）。

### SEC-02（P0）战斗状态转换导致资源与冷却重置 — 已修

审计指出的「重复进入」此前已由 `setCombat` 的同态短路解决；**未解决的是「退出后立刻重进」**：进入时 `refill` 会补满耐力、护盾与护甲容量。

修法：`CombatSession` 记录离开时间，`withinReentryCooldown` 判定 30 s 窗口内重进。窗口内：

- `CombatResources` 从 `CARRIED` 取退出时的实际值而不是新的满池；
- `G2Armor` 从 `REFILL_LOCKED` 取退出时的剩余容量。

30 s 长于这些池在这段时间的自然回复量，因此「退出再进」比「直接等回复」更亏，无法用来赢一场战斗。

测试：`reenteringCombatInsideTheCooldownKeepsConsumedPools`、`...KeepsTheSpentPlate`（GameTest）。反向验证：把冷却判定短路后，前者精确失败 `re-entering refilled stamina from 20.0 to 100.0`。

### SEC-03（P1）C2S 数据包缺少应用层限流 — 已修

新增 `net/RequestBudget`：每玩家、每通道、1 秒窗口的令牌桶。

| 通道 | 每窗口 | 理由 |
| --- | ---: | --- |
| `COMBAT` | 12 | 长按开火每发一次，最快约 2 tick 一发，留出连发余量 |
| `SKILL` / `DODGE` / `TALENT` | 4 | 点击类操作 |

拒下的请求**静默丢弃**——回一句错误本身就消耗了限流想省下的资源。断线与关服清理预算。

测试：`RequestBudgetTest` 7 项（突发截断、窗口恢复、通道互不饿死、玩家隔离、清空、时钟回拨）。

### SEC-04（P1）S2C 解码集合大小缺少边界校验 — 已修

新增 `net/PacketBounds`：读取集合长度与字符串前先校验上限。

| 报文 | 改动 |
| --- | --- |
| `CombatSyncPayload` | 槽位数改为**协议常量** `WeaponLoadout.SIZE`，不再从线上读；武器名截 128 字符 |
| `TalentSyncPayload` | 条目数 ≤ 256，id ≤ 64 字符 |
| `ProfileSyncPayload` | 条目数 ≤ 64，id ≤ 64 字符 |
| `DangerZonePayload` | 区域数 ≤ 128 |

越界时抛 `DecoderException`，由原版管线转成断连——对一个谎报自身报文结构的对端，这是正确结果。

### SEC-05（P1）开发 RCON 硬编码密码 — 已修

`tools/dev_rcon.py` 不再内置密码：改为读 `G2_RCON_PASSWORD`，未设置直接退出；并拒绝非回环主机（除非显式 `G2_RCON_ALLOW_REMOTE=1`）。

同时**轮换了本机 `run/server/server.properties` 里的开发密码**（该目录被 `.gitignore` 排除，从未入库；`git ls-files run/` 为 0）。

> 已在开发服使用过 `g2dev` 的人需要自行改密。

### SEC-06（P1）Gradle Wrapper 完整性校验缺失 — 已修

`gradle-wrapper.properties`：

- 新增 `distributionSha256Sum`，值取自**官方发布的校验和**
  （`https://services.gradle.org/distributions/gradle-9.8.2-bin.zip.sha256` →
  `21bd5da2de49b642904077f38c0efdc7778e92b3ed0889392dca61b97e389607`），
  并与本机缓存的 distribution zip 实测哈希交叉验证一致。
- `validateDistributionUrl=false` → `true`。
- `retries=0` → `3`（网络抖动不该变成构建失败）。

验证：`./gradlew --version` 正常输出 9.8.2。

### SEC-07（P1）依赖供应链验证不足 — **未完成**

审计建议启用 Gradle dependency verification 与 dependency locking。**本轮未做**，原因：

1. 启用 verification 需要为当前全部依赖生成校验元数据，而本机网络对
   `libraries.minecraft.net` / `services.gradle.org` 受限（见 `docs/ENVIRONMENT.md`），
   生成过程需要完整解析一次依赖树，无法在当前网络下可靠完成；
2. 生成后的元数据会把 Aliyun 镜像的构件哈希固化下来，若镜像与中央仓构件不一致，
   需要人工逐个裁定——这属于需要 owner 拍板的决策，不适合在安全整改里单方面决定。

**建议**：待网络条件允许时，于干净环境执行
`./gradlew --write-verification-metadata sha256 help`，逐条审核新增条目，再开启
`--dependency-verification=strict`。此项已记入下方剩余清单。

### SEC-08（P1–P2）CI/CD 与主分支保护 — 部分完成

已做（代码层面）：

- 两个工作流的所有 `uses:` **固定为完整 commit SHA**（`actions/checkout`、
  `actions/setup-java`、`gradle/actions/setup-gradle`、`actions/upload-artifact`、
  `github/codeql-action/*`），并注明原标签。
- `checkout` 显式 `persist-credentials: false`——默认会把 `GITHUB_TOKEN` 留在
  `.git/config` 里供后续步骤读取，而本仓库的 CI 没有推送动作。
- 新增 `.github/dependabot.yml`（gradle / github-actions / pip），并**排除**
  `net.fabricmc:*`、`net.minecraft:*`、`com.mojang:*`、`fabric-loom`——这些是
  `AGENTS.md` §2 要求锁定的版本，不能让机器人挪动。
- 新增 `.github/workflows/codeql.yml`（Java，push / PR / 每周）。

**需要仓库管理员在 GitHub 设置里做，代码改不了**：

- 启用 `main` 的分支保护与必需状态检查（审计时 API 返回未保护）；
- 开启 secret scanning / push protection。

## 已有安全设计（复核确认）

审计列出的四项经复核属实：伤害服务端权威计算、武器槽越界保护与天赋 ID 长度限制、
开发运行目录隔离、CI 使用 `contents: read` 且无 `pull_request_target`。

## 剩余清单

- [x] SEC-01 命令权限
- [x] SEC-02 状态转换
- [x] SEC-03 C2S 限流 + 参数校验
- [x] SEC-04 编解码边界
- [x] SEC-05 RCON 凭据
- [x] SEC-06 Wrapper SHA-256
- [ ] SEC-07 依赖完整性校验与锁定（网络受限 + 需 owner 裁定，见上）
- [~] SEC-08 Actions 已固定 SHA、已加 CodeQL/Dependabot；分支保护与 secret scanning 需仓库设置
- [x] SECURITY.md
- [ ] 补全源码、Git 历史及二进制审计（审计方自己声明未完成）

## 未验证项（如实声明）

- 未在真实客户端验证权限拒绝与限流的行为表现；GameTest 覆盖的是服务端判定。
- 未做高频请求压测，`RequestBudget` 的阈值是按报文语义估算的，不是实测调出来的。
- 未复跑原版 pak 导出。
