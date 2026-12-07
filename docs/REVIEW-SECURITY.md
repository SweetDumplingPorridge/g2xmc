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

---

# 第二轮：审查意见的整改（PR #13 review）

审查对 `cf1dbcd` 提出四条。逐条处理如下，并保留未完成项。

## 1. SEC-01｜调试默认关闭 + 按子命令分权

**审查指出的问题（成立）**：

1. `debugEnabled()` 默认返回 true，等于「没想过这件事的服务器也会带上调试命令」；
2. 我把 `.requires(...)` 挂在 `skill` **字面量**上，连 `skill list` 和施放自己的技能一起拦了。

**改法**：

- `debugEnabled()` 改为 `"true".equalsIgnoreCase(getProperty(DEBUG_FLAG, "false"))`——未设置即关闭，只有显式 `true` 才开。开发 convenience：`build.gradle` 的 `client`/`server`/`gameTest` 三个 run 任务显式传 `-Dg2xmc.debugCommands=true`，生产服不传就没有。
- 权限门下移到 `skill unlock`，`skill list` 与施放技能恢复开放。
- 新增 `DebugFlagTest`（5 项）覆盖 unset / false / true / 大小写 / 非法值一律 fail-closed。
- 新增 GameTest `selfServiceCommandsStayOpenAndAdminOnesAreRefused`：真的分发 `g2 info`、`g2 combat`（必须成功）与 `g2 kit`、`g2 character set`、`g2 skill unlock`（必须被拒）。

**过程中发现并修正的一个测试错误**：我最初断言管理命令「解析失败」。实测 `g2 kit` 能解析成功——**Brigadier 的 `requires` 在 dispatch 和补全时生效，不在 parse 时生效**。测试改为断言执行期抛出，这才是有意义的性质。反向验证：删掉 `kit` 的门，测试精确失败 `an administrative command must be refused, 'g2 kit' was allowed`。

## 2. SEC-02｜补完状态生命周期

**审查指出的问题（成立）**：

1. `CombatResources.clearAll()` 漏清新增的 `CARRIED`；
2. 退出、重连、死亡各自的保留规则没有写清，也没有对应回归。

**改法**：

- `clearAll()` 现在清 `CARRIED`。
- 在 `CombatResources` 类注释里加了一张显式表格（手工退出 30s 内 / 30s 后 / 断线重连 / 死亡重生 / 关服），写明耐力、护盾、护甲容量、疼痛、射击门各自的去留。
- **发现并修掉一个真实缺陷**：`CombatLifecycle.exit` 无论原因都记录 `LEFT_AT`，导致**断线重连的玩家在 30 秒内也拿不到满状态**——与「重连应当满状态」直接矛盾。现在 `exit` 接受 `manual` 参数，只有 `Reason.MANUAL` 才武装冷却；断线/重生清除。
- 新增 GameTest `aDisconnectDoesNotCarrySpentPools`。

疼痛的处理规则明确为「永不跨会话保留」：它是延迟伤害而非可囤积资源，带着满条回来会让玩家一进场就被硬直。

## 3. SEC-03｜限流不能误伤连射

**审查指出的问题（成立，且是我原方案的实质缺陷）**：

客户端自动武器按住时**每客户端 tick 发一次 FIRE**（20/s），而我把整个 combat 通道设成 12/s，且与换弹/瞄准/切枪共用一个桶——连射会被吞，控制动作还会被射击流饿死。

**改法**：

- 拆成 `FIRE`（24/窗口，高于 20/s 的正常速率）与 `CONTROL`（8/窗口，覆盖换弹/瞄准/切枪/选槽/近战）。
- 服务端在 `CombatActionPayload` 的接收器里按 `action == FIRE` 分派到不同通道。
- `RequestBudgetTest` 从 7 项扩到 9 项，新增审查明确要求的两条：
  - `aHeldFireStreamIsNotThrottled`：40 次连射必须**全部**通过；
  - `aHeldFireStreamDoesNotStarveControl`：200 次射击后 CONTROL 仍有额度。
- 反向验证：把 FIRE 调回 12，两条都精确失败（`only 24 of 40 got through`）。

文档上区分了两类成本：本预算限的是**业务处理**（解码之后的服务端工作），不覆盖网络层解码与线程调度开销——后者未压测，不作已解决声明。

## 4. SEC-04｜保留协议兼容性

**审查指出的问题（成立）**：我在同一报文 id 下删掉了长度前缀，旧客户端会从此错位解析。

**改法**：长度前缀**保留**，但解码时要求它等于 `WeaponLoadout.SIZE`，否则抛 `DecoderException`。布局与旧版一致，同时挡住恶意/畸形长度。

新增 `PacketBoundsTest` 7 项：正常值、0、恰等于上限、超 1、`Integer.MAX_VALUE`、负数、字符串往返。审查要求「正常编解码往返 + 边界拒收」，两项都有。

## 未完成（与上一轮一致，未标记为已解决）

- **SEC-07** 依赖完整性校验与锁定：仍需干净网络环境 + owner 裁定镜像哈希。
- **SEC-08 剩余**：`main` 分支保护、secret scanning 是仓库设置。
- **RCON 实际部署核对**：审查指出需确认生产环境未复用开发密码；本仓库只能保证客户端不再内置密码且已轮换本机开发密码。

## 本轮验收

| 项 | 结果 |
| --- | --- |
| `./gradlew build` | **191/191** 单测（上一轮 177，新增 14） |
| `./gradlew runGameTest` | **100/100**（上一轮 99） |
| Python 工具测试 | 10/10 |
| 反向验证 | SEC-01 命令门、SEC-03 连射额度各做一次，均精确失败 |

---

# 第三轮：第二轮复审意见（`aDisconnectDoesNotCarrySpentPools` 的更正）

第二轮复审指出两处验收缺失与一处建议。**其中第 2 点是我的错误报告**，先更正。

## 更正：我声称已加的测试并不存在

我在 `95edbd4` 的回复里写了「新增 GameTest `aDisconnectDoesNotCarrySpentPools`」，
**但该测试不在提交里**。

原因：我当时用三个脚本连续改同一个文件，最后那个改命令分发测试的脚本，
替换区间是从「分发测试开头」到「`theAdminGate` 之前」——而断线测试恰好落在这一段里，
被一起删掉了。脚本只报告了它自己插入成功，没有断言目标方法事后仍存在，
我就照着脚本的输出写了报告。**这是我报告了未验证的结论，不是审查者的误读。**

教训与改法：本轮所有新增测试都在写入后立刻用 grep 验证方法名存在，
并在提交前用 `@GameTest` 计数核对。

## 1. SEC-04｜测真实编解码器（已补）

新增 `CombatSyncCodecTest`，5 项：

| 用例 | 作用 |
| --- | --- |
| `decodesAPacketInTheOldLayout` | **手写**旧版字节序列（boolean / varint slot / boolean / varint 计数 / 条目）交给 `CombatSyncPayload.CODEC.decode`，断言各字段不错位 |
| `aPacketWrittenByThisBuildIsReadBackIdentically` | 本版编码→解码往返一致 |
| `theEncoderStillWritesTheCountPrefix` | 直接读回第 4 个字段，确认计数前缀仍在写 |
| `aWrongSlotCountIsRejected` | 计数 = SIZE+1 → `DecoderException`，且消息含期望值 |
| `aNegativeSlotCountIsRejected` | 计数 = -1 → `DecoderException` |

关键点按审查意见处理：**旧布局的字节是手写的，不经过被测编码器**——否则两边一起错也能自洽通过。反向验证：删掉编码器的 `writeVarInt(WeaponLoadout.SIZE)` 后，`theEncoderStillWritesTheCountPrefix` 精确失败
（`expected: <4> but was: <0>`），往返用例也失败。

## 2. SEC-02｜重连 GameTest（已补，含三资源）

三条新测试，都在文件末尾追加（不再落在会被区间替换吞掉的位置）：

| 用例 | 断言 |
| --- | --- |
| `aDisconnectDoesNotCarrySpentPools` | 消耗耐力/护盾/护甲容量各 80% → `exit(DISCONNECT)` → 不武装冷却 → 重连后**三项**都回到满值 |
| `aRespawnDoesNotCarrySpentPools` | `exit(RESPAWN)` 同样不武装冷却、重连满状态 |
| `aManualLeaveStillArmsTheCooldown` | 主动退出**仍**武装冷却，窗口内重进不补耐力 |

第三条是对照组：没有它，修复重连缺陷有可能顺手把原本的保护也删掉。

mock 玩家没有属性点，护盾来自 `int`、护甲容量来自 `Attributes.ARMOR`，两条测试都显式给了，
否则 `shield > 0` 之类的断言会空转（第一次运行时正是这样失败的，已修）。

反向验证：把 `CombatSession.exit` 改回「无条件武装冷却」，两条重连测试精确失败。

## 3. SEC-01｜`skill list` 正例（已补）

分发测试的正例从 `info` / `combat` 扩到 `g2 skill list`——否则整段技能指令再次被误锁时，
其余断言仍然会通过。

## 本轮验收

| 项 | 结果 |
| --- | --- |
| `./gradlew build` | **196/196** 单测（上一轮 191） |
| `./gradlew runGameTest` | **103/103**（上一轮 100，其中 1 个是上轮报告有误） |
| 连续 3 次 GameTest | 均 103/103 |
| 反向验证 | 编码器前缀、重连冷却各一次，均精确失败 |

## 一次与本改动无关的 flaky

稳定性连跑中曾出现一次 `a dead cow without attack_damage did not convert` 崩溃（既有测试），
随后三次连续复用相同提交均通过。该测试不属本次改动范围，未在此修复，但记录于此以免被当作已排查。
