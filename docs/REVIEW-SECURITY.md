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

---

# 第四轮：主分支复审（issue #25，基线 `83e751b`）

issue #25 复审已合入的 `main`，列出两项 P1 上线项与三项 P2。逐条如下。

## P1-1 依赖完整性（SEC-07）— 本轮未动

这条与 #12 的 SEC-07 是同一件事，实现已存在于 **PR #16**（`security/dependency-verification`），
本轮不改它。审查者在 #16 下的补充意见指向同一个缺口：`verification-metadata.xml` 是
「CI 生成」而非「来源已验证」——生成工作流仍按现有仓库顺序解析，Aliyun 排在 Central 之前。

本轮**不宣称此项完成**。它需要：干净缓存 + 可信上游生成基线、逐项比对差异、
在待合并 SHA 上跑严格校验的 Build 与 GameTest。#16 的处理不在本分支范围内。

## P1-2 C2S 限流的边界 — 已记录，未改行为

审查者的表述是准确的：现有预算限的是**业务处理**，不是解码或分派前的流量上限。
本轮把这一点写进代码注释而不是让读者从类名推断：

- `RequestBudget` 类注释新增「What this bounds, and what it does not」一节，明确写出
  「不是连接层限流；字节照常到达、照常解码、服务端线程照常被调度」，
  并说明为什么拒绝路径仍只有一次 map 查询的成本。
- `G2xmc` 的接收器注释同步说明，并记录「廉价格式检查先跑、令牌在触碰注册表之前取用」。
- 复核了四个入口：`/g2` 的技能入口把 `Characters.of(...)` 这类目录查询放在预算**之后**，
  符合审查者「目录查询放到业务预算之后」的要求。

**未做且不声称完成**：生产服实际采用的连接层限制需要部署方记录，本轮无法验证，也未压测。
回归方面，`RequestBudgetTest` 已有的连射（40/2s 全通过）与「连射不饿死控制动作」两项
覆盖了审查者要求的「正常连射、换弹及技能输入不受影响」。

## P2-1 CodeQL 覆盖面 — 已修

审查者指出工作流只 `compileJava`，而 Loom 把客户端拆成独立源码集，所以客户端类
从没进过数据库。已修：

- 构建步骤改为 `./gradlew compileJava compileClientJava`。
- 增加一步断言 `build/classes/java/client` 至少有 1 个 `.class`，否则 job 失败并说明
  「CodeQL 会只看到 common 源码」。没有这一步，一次静默的空构建仍然会让 CodeQL 变绿。

本地实测：`client: 17 classes`、`main: 172 classes`。

- 新增 `python-tools` CI job，跑 `python -m unittest discover -s tools/gameplay/tests`。
  此前这些测试存在但**没有任何 CI 执行**。

## P2-2 工作簿导入的预算 — 已修

审查者指出 `read_workbook` 整块读入 XML，对不可信 XLSX 没有资源上限。已加：

| 预算 | 值 | 依据 |
| --- | --- | --- |
| `MAX_MEMBERS` | 4096 | 真实工作簿 9 个部件 |
| `MAX_MEMBER_BYTES` | 4 MiB | 单个 XML 部件的上限 |
| `MAX_TOTAL_BYTES` | 32 MiB | 解压总量 |
| `MAX_SHEETS` | 512 | 真实 9 表 |
| `MAX_ROWS_PER_SHEET` | 200 000 | 真实最多 1517 行 |
| `MAX_CELLS_PER_SHEET` | 2 000 000 | 同上，留两个数量级余量 |

选址在 `_budget()` 一处，所有读取都经过它。另外两处顺带加固：

- `z.read()` 返回的字节数再校验一次，覆盖中央目录谎报 `file_size` 的情况；
- 共享字符串索引越界时给出「引用了文件里不存在的共享字符串」，而不是在解析中途抛
  `IndexError`。

`test_workbook_budgets.py` 10 项，全部用小型合成夹具，每项只触发一个预算。
真实工作簿重导输出不变（9 表 / 1517 行）。

反向验证：把 `_budget` 改成空操作后，压缩炸弹用例精确失败。

## P2-3 SECURITY.md 与代码不一致 — 已修

审查者完全正确，两处都过时了：

- 「调试命令默认开启，生产服应设 `-Dg2xmc.debugCommands=false`」——实际是 **opt-in**，
  不设就没有；
- 「槽位数不从线路读取」——实际是**保留字段**并要求等于协议常量。

已改写为与代码一致，并新增一节说明开发（`./gradlew runX` 自动带 `-Dg2xmc.debugCommands=true`）
与生产（默认没有）的区别。同时把「secret scanning / 分支保护 / 生产 RCON」明确标为
维护者核对项，而不是声称已验证。

## 建议项：倒地/死亡/旁观者的行动规则 — 已实现并有测试

审查者的建议指向一个**真实缺口**：此前只有 `CombatRoll` 检查倒地标志，
`SkillExecutor` 与 `CombatNetwork` 都没有，所以答案取决于客户端发的是哪个包。

新增 `ActionGate`，把规则写成表并集中一处：

| 状态 | 技能 | 战斗动作 | 翻滚 |
| --- | --- | --- | --- |
| 存活、正常 | 可 | 可 | 可 |
| 存活但倒地 | 否 | 否 | 否 |
| 死亡 | 否 | 否 | 否 |
| 旁观 | 否 | 否 | 否 |

三个入口改为调用它。**明确不做**：装备与背包管理不受此门约束（审查者也提醒不要把
非战斗状态的合法操作误判为漏洞）。

GameTest 三项：倒地不能行动、硬直者仍可施法但不能翻滚、倒地施法被拒。

**一次测试空转的记录**：`castingWhileDownedIsRefused` 的第一版通过，但把门去掉后
它**仍然通过**——因为测试里的技能未解锁，施放本来就失败。补了一条对照断言
（健康状态下同一技能必须施放成功）之后，反向验证才真正失败
（`a downed player must not be able to cast wind_dash`）。

**一处未能自动化**：旁观者分支没有 GameTest。`setGameMode` 在 mock 玩家上不生效
（它要走 `connection.send`，mock 没有连接），测试写出来是假阳性，已删除而不是留一个
绿着的空壳。该分支的代码保留（`isSpectator` 检查），但**未由自动化覆盖**。

## 本轮验收

| 项 | 结果 |
| --- | --- |
| `./gradlew build` | 196/196 单测（与上一轮相同，本轮未加 Java 单测） |
| `./gradlew runGameTest` | **106/106**（上一轮 103） |
| Python 工具测试 | **20/20**（上一轮 10，新增 10 项预算测试） |
| 反向验证 | 工作簿预算、技能行动门各一次，均精确失败 |

## 未完成（不标为已解决）

- **SEC-07 / P1-1**：在 PR #16，需要来源可信的校验基线。
- **P1-2 的连接层限制**：需部署方记录，未压测。
- **P2-1 的抽取结果核对**：CI 会构建客户端并断言类存在，但「CodeQL 数据库确实包含
  这些类」只能从一次真实运行的日志确认，本轮未在 CI 上复核。
- **旁观者分支**：无自动化覆盖（见上）。
- 分支保护的实际必选检查、secret scanning、生产 RCON：维护者核对。

---

# 第五轮：PR #26 复审（`76bc24c`）—— 一处真实回归

审查者三条，前两条成立，第三条我此前的报告不实。逐条如下。

## 1. P1 回归：我的行动门删掉了倒地副武器还击（**我的错**）

PLAN §8.1 明确写：

> **Downed**: at 0 HP in combat mode the player is invulnerable, cannot ADS,
> **may fire the secondary weapon**; dies after 10s ... can be revived.

`WeaponSlots#fire` 早已实现这条（`sidearmAllowed` + 对主武器的显式拒绝，
L263「倒地中只能用副武器」）。而我第四轮在 `CombatNetwork.handle` 的**入口**
一刀切拒绝所有倒地动作——把这个设计里的「最后还击」整段删掉了，还把它称作
「统一入口」的成果。这是实质性回归，不是措辞问题。

**改法（按审查者要求按动作裁决）**：`ActionGate` 拆成按动词的判定：

| 状态 | 开火（副） | 开火（主） | 换弹 | 开镜 | 近战/技能/翻滚 |
| --- | --- | --- | --- | --- | --- |
| 正常 | 可 | 可 | 可 | 可 | 可 |
| 倒地 | **可** | 否 | 可 | 否 | 否 |
| 死亡/旁观 | 否 | 否 | 否 | 否 | 否 |

主/副武器的区分**不在这里重复**——它属于 `WeaponSlots#fire`，因为那里才知道槽位。
本类只回答「倒地仍可开火」，由该方法自行拒绝主武器。开镜（ADS）是 PLAN 明确禁止的
那一项，由 `canAim` 拒绝。

**测试**（审查者指出原有三项没覆盖副武器正例）：

- `aDownedPlayerCanFireTheSidearmButNotAMainWeapon`：倒地后副武器**能**开火，
  同时断言 `canFire` 为真、`canAct`/`canAim` 为假；
- `aDownedPlayerCannotFireAMainWeapon`：先证明健康时主武器能开火，再倒地拒绝；
- `theCommandAndPacketPathsAgreeForADownedPlayer`：指令路径与数据包路径都允许副武器。

反向验证：把 `canFire` 改回 `canAct`（即我的原错误），第一条精确失败
`a downed player must be allowed to fire (the sidearm last stand)`。

## 2. P2 工作簿：输出侧没有上限（成立）

审查者指出的三处都是真的：

1. `range(max(values) + 1)` 按**最大列索引**分配输出行——一个 `XFD1` 单元格（第 16384 列）
   就能凭一个 cell 生成 16384 元素的列表，而单元格计数预算抓不到（那只是 1 个 cell）；
2. 行上限数的是 `len(rows)`（产出值的行），不是遍历行——整张空行表被完整走过却不计入；
3. 同一部件被两个 sheet 条目引用时会重复解析、重复存行。

**改法**：

- `MAX_COLUMNS = 16384`（Excel 自身上限）与 `MAX_ROW_WIDTH = 4096`：列索引在**被当作长度之前**
  校验，行宽在构列表之前校验；
- 行数改为统计**遍历**行（`traversed`）；
- 新增 `MAX_TOTAL_CELLS`，跨工作表累计，防「每张都不超、合起来超」；
- `parsed_parts` 缓存，重复目标只解析一次。

真实工作簿重导输出不变（9 表 / 1517 行 / 最宽 16 列）。新增 5 项测试，都是小夹具。
反向验证：把宽度检查改成恒假，`a_far_right_cell_does_not_allocate_a_wide_row` 精确失败
（`WorkbookBudgetError not raised`）。

## 3. P2 天赋目录查询位置（成立，且我此前的说法不实）

我在第四轮回复里写「复核四个入口，目录查询都在取令牌之后」，但
`TalentSpendPayload` 的 **CODEC 解码时**就调用 `GameplayData.talent(id)`——解码在取令牌之前。
审查者引的是对的，我的说法是错的。

**改法**：解码只做格式检查（长度）；拆成两个方法——

- `hasValidFormat()`：只判空与长度，不碰注册表，可在取令牌**之前**调用；
- `isKnownTalent()`：真正的目录查询，handler 在取令牌**之后**调用。

`G2xmc` 的顺序现在是：格式检查 → 取令牌 → 目录查询 → 业务。

## 4. 文档小修（已改）

SECURITY.md 原文「State-changing and debug branches require ...」确实过宽——
玩家自己的战斗操作与技能自助入口是有意开放的。已改为区分「管理/调试命令」与
「正常玩家功能」，并列出保留开放的项。C2S 一行也补上「解码只做格式检查，
目录查询在取令牌之后」。

## 本轮验收

| 项 | 结果 |
| --- | --- |
| `./gradlew build` | 196/196 |
| `./gradlew runGameTest` | **109/109**（上一轮 106） |
| Python 工具测试 | **25/25**（上一轮 20） |
| 反向验证 | 副武器规则、行宽上限各一次，均精确失败 |

## 仍未完成（与审查者一致）

- **SEC-07 / #16**：可信依赖基线，单独处理，不塞进本 PR。
- **连接层限流**：需部署方记录，不拿业务限额当上线证明。
- **CodeQL 数据库实际抽取内容**：本轮只确认 `compileClientJava` 执行且产出 17 个类，
  不能独立证明那些类进入了分析数据库。
- **GitHub GameTest**：原本 `gametest.yml` 只在 push 到 `main` 时触发，所以 PR 上根本
  没有这项检查——审查者只能看到本机报告。已加 `pull_request` 触发。现在 PR #26 上
  `gametest` 通过，日志确认 **109/109**，不再依赖本机结果。
- 分支保护 / secret scanning / 生产 RCON：维护者核对。

---

# 第六轮：Astra 终审（`06f321e`）—— 上一轮只修了「能开火」，没修「够得着」

审查者指出：持主武器倒地后，**普通输入切不到已有的副武器**。这是同一处设计被我破坏了两次：

- 第五轮我恢复了「倒地可开火副武器」；
- 但 SELECT / CYCLE 仍被 `canAct` 拦住，而玩家手里是主武器时，**唯一**能摸到副武器的路径
  就是这两个动作。等于把还击能力留在了够不着的槽里。

审查者还独立发现入口不一致：`/g2 combat select|cycle` 直达 `WeaponSlots`，绕过门。

## 改法：把规则下沉到动作发生的地方

上一轮我把判定放在 `CombatNetwork` 里，只修了一条入口。这次下沉到
`WeaponSlots.select` 与 `WeaponSwap.cycle`，两条入口调用同一方法，无从分叉。

| 状态 | 开火（副） | 开火（主） | 换弹 | 开镜 | 切到副武器 | 切到主武器 | 近战/技能/翻滚 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 正常 | 可 | 可 | 可 | 可 | 可 | 可 | 可 |
| 倒地 | **可** | 否 | 可 | 否 | **可** | 否 | 否 |
| 死亡/旁观 | 否 | 否 | 否 | 否 | 否 | 否 | 否 |

`ActionGate.canSelectSlot(player, slot)` 是这条规则的唯一表述：倒地时仅
`WeaponLoadout.SIDEARM` 可达。

`WeaponSwap.cycle` 在倒地时**直接跳到副武器槽**——否则普通轮换会走到主武器然后被拒，
仍然够不着。副武器槽为空时返回 -1，不赠枪。

## 测试（覆盖审查者点名的两条路径）

| 用例 | 覆盖 |
| --- | --- |
| `downedPlayerReachesAndFiresTheSidearmViaPackets` | 数据包入口：SELECT 到副武器 → 开火 → **弹匣 −1** |
| `downedPlayerReachesAndFiresTheSidearmViaCommands` | 指令入口：`g2 combat select` / `fire` → 同样 **弹匣 −1** |
| `downedPlayerCannotSelectAMainSlot` | 倒地时两条入口都拒绝主武器槽 |
| `aDownedPlayerWithNoSidearmIsNotGivenOne` | 无副武器时 cycle 返回 -1、槽仍空、开火失败 |

三条是对审查者要求的直接对应：持主武器倒地能用既有副武器、弹匣确实少一发、
没有副武器时不赠枪也不开火。

**反向验证**：

- `canSelectSlot` 改为恒假（即我原来的错误）→ **两条入口的测试同时失败**
  （`select must reach the sidearm while downed, active=0` 与
  `the command path must also reach the sidearm while downed`）——
  正好复现审查者说的入口不一致；
- `cycle` 在空槽时返回槽位号 → `a downed player ... is not given one` 失败
  （`cycling with no sidearm must not invent one, got 2`）。

## 本轮验收

| 项 | 结果 |
| --- | --- |
| `./gradlew build` | 196/196 |
| `./gradlew runGameTest` | **113/113**（上一轮 109） |
| Python | 25/25 |
| 反向验证 | 槽位规则、空槽不赠枪各一次，均精确失败 |

## 未做

- **#24 合入后的「收枪状态」**：审查者说等 #24 合并再覆盖。本轮不做，也不声称覆盖。
- #16 依赖来源、连接层限流、CodeQL 抽取内容、分支保护/RCON：保持原状，各自跟踪。

---

# 第七轮：复审 `9dbb844` —— 切槽没有同步给客户端

审查者两条，都成立。

## 1. P1：服务端改了槽，客户端不知道

`WeaponSwap.cycle` 调的是底层 `WeaponSwap.select`，它只写 `ACTIVE` map，**不发
`CombatSyncPayload`**。只有 `WeaponSlots.select` 才发。于是 C 键换到副武器后，客户端仍按
旧的主武器槽请求开火——玩家实际按的 C → F 序列断了。这是本轮最实质的一条：我上一轮把规则
放在 `WeaponSlots` 里是对的，但 `cycle` 绕过了它。

## 2. CYCLE 与 SELECT 的准入仍不一致

`cycle` 的倒地分支只判 `canFire`（活着）。死亡与旁观这两个状态**落进了普通轮换分支**，
直接调未经检查的底层 `select`；而显式 SELECT 会拒绝。同一件事两个答案。

## 改法

`cycle` 现在**委托给 `WeaponSlots.select`**——唯一同时「应用规则」和「发送同步」的入口：

- 多少槽可选由 `WeaponLoadout.nextOccupied` 决定（倒地时只有副武器）；
- 真正的切换与同步由 `WeaponSlots.select` 完成；
- 死亡/旁观直接返回 -1，不进任何分支。

`WeaponSwap.select` 保持为底层意图写入，不再被 `cycle` 直接调用。

## 3. 测试要能看见同步

审查者明确要求「不能把服务端内部槽变化当作已同步」。`ServerPlayNetworking.send` 需要真实的
`ServerGamePacketListenerImpl`，GameTest 的 mock 玩家没有连接，所以出站包无法从网上观察。

为此在 `CombatSyncPayload` 加了一个**测试观察者钩子**：`setObserver(Consumer)`，
生产路径为 null、行为不变；`send()` 先通知观察者再真正发包。这不是把测试塞进生产逻辑，
而是让「确实发过一次同步」这件事可断言。

新增三项测试：

| 用例 | 内容 |
| --- | --- |
| `cyclingToTheSidearmSendsSyncThenFires` | CYCLE → **观察到同步且 activeSlot 是副武器** → 逐 tick 等拔枪 → FIRE → 弹匣恰好 −1 |
| `cycleIsANoOpForADeadPlayer` | 死亡状态 CYCLE 返回 -1、槽不变、**不发同步** |
| `cycleAndSelectAgreeForAPlayerWhoCannotAct` | 无法行动时 `cycle` 与 `select` 都拒绝，槽不变 |

第二项用死亡而非旁观：`setGameMode` 在 mock 玩家上不生效（要走 `connection.send`），
旁观夹具会是个绿的假阳性。规则相同，所以用死亡态覆盖，并在注释里写明原因。

**反向验证**：把 `cycle` 改回直接调底层 `select` → `cyclingToTheSidearmSendsSyncThenFires`
精确失败 `cycle must send CombatSyncPayload; without it the client keeps the old slot`，
正是审查者描述的症状。

## 本轮验收

| 项 | 结果 |
| --- | --- |
| `./gradlew build` | 196/196 |
| `./gradlew runGameTest` | **116/116**（上一轮 113） |
| Python | 25/25 |
| 反向验证 | 切槽不同步，一次精确失败 |

## 未做

- **#24 合入后的收枪状态**：审查者已说明等 #24 落地再覆盖。
- **实机烟测**：本轮只有 GameTest 与静态复审，没有跑真实客户端；观察者钩子证明的是
  「服务器发出了这条同步」，不是「客户端渲染正确」。这一点不宣称。
- #16 依赖来源不在本次修订内。

---

# 第八轮：复审 `a822c81` —— 钩子证明不了传输，改用真实 channel

审查者接受业务修法，但指出两点。

## 1. 测试钩子在 `ServerPlayNetworking.send` **之前**触发

这条是对的，而且是我上一轮引入的取巧：观察者在真正发包之前就被调用，所以把最后一行
`ServerPlayNetworking.send` 删掉，断言**依然全绿**。它证明的是「构造了正确的快照并走到
发送入口」，不是「包发出去了」。

**改法**：删掉静态观察者，改为读连接 channel 实际写出的包。

`GameTestHelper.makeMockServerPlayerInLevel` 其实是用 `EmbeddedChannel` 建了一条真实
`Connection` 并 `placeNewPlayer` 注册的（`GameTestHelper` L398-400），所以出站包真的落在
channel 的 outbound 队列里。新增 `gametest/MockConnection`：

- `channelOf(player)` 反射取出 `ServerGamePacketListenerImpl.connection` 与
  `Connection.channel`（两者都是 private，反射只读取，不为测试放宽生产访问）；
- `lastCombatSync(player)` 从 outbound 队列里找 `ClientboundCustomPayloadPacket`，
  再取它包的 `CombatSyncPayload`。

**反向验证（审查者要求的那个）**：把 `send()` 里的
`ServerPlayNetworking.send(player, of(player))` 换成 `of(player)`——即构造但不发送——
两条测试**同时失败**：

- `the mock connection ... the sync must reach the connection's channel, not just be constructed`
- `cycle must put a combat sync on the wire; without it the client keeps the old slot`

旧的钩子方案在这种情况下会全绿。这就是审查者说的差别。

## 2. SELECT 拒绝用例对着已激活的 0 槽是 no-op

也对。`activeSlot` 本来就是 0，`select(player, 0)` 命中 `current == slot` 直接返回 false，
哪怕死亡准入整个消失也照样通过。

**改法**：

- 第二个主武器槽（slot 1）也装上枪；
- 加存活对照：活着时 `select(player, 1)` **必须成功**，否则下面的拒绝说明不了任何事；
- 死亡后再断言 `select(player, 1)` 被拒。

**反向验证**：把 `canSelectSlot` 里的 `alive` 检查去掉，
`cycleAndSelectAgreeForAPlayerWhoCannotAct` 精确失败
`select must refuse a real switch too`。修之前它抓不到这个。

## 本轮验收

| 项 | 结果 |
| --- | --- |
| `./gradlew build` | 196/196 |
| `./gradlew runGameTest` | **117/117**（上一轮 116） |
| Python | 25/25 |
| 反向验证 | ① 去掉真实发送 → 两条传输测试失败；② 去掉死亡准入 → SELECT 用例失败 |

## 未做

- **实机客户端验证**：审查者给了二选一，我选了「捕获测试连接实际写出的包」这条。
  它现在证明包进了连接管线，但仍不等于「客户端渲染正确」；真实 26.2 客户端烟测没做，
  如实标注。
- **#24 收枪状态**：审查者已说明这一分支不需要等 #24，等的是另一项；本轮未覆盖收枪。
- #16 依赖来源不在本次修订内。
