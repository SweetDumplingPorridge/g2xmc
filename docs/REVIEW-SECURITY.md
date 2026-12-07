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

### SEC-07（P1）依赖供应链验证不足 — **已启用（元数据由 CI 生成）**

**本机生成不可行，已实测三次（2026-12-07）**：

1. 联网执行 `--write-verification-metadata sha256 help`：
   `ca.weblite:java-objc-bridge:1.1` 需要从 `libraries.minecraft.net` 取，而该主机在本网络
   **直接终止 TLS 握手**（`Remote host terminated the handshake`）。
2. 把 Maven Central 上的 `java-objc-bridge` / `jsr305` / `listenablefuture` /
   `j2objc-annotations` 预热进共享缓存后改用 `--offline`：这一步通过了。
3. 再往下需要 `com.mojang:jtracy:1.0.37` 的 linux/macos natives 与 `org.lwjgl:*`
   的跨平台 natives。**`jtracy` 在 Maven Central 与 Aliyun 镜像实测均为 404**，
   只存在于 `libraries.minecraft.net`——这一项在本网络无解。

根因：`--write-verification-metadata` 会解析**全部**配置（含各平台的 natives），
而日常 `build` 只需要当前平台的构件，所以构建一直是绿的，问题只在生成元数据时暴露。

**因此改为在 CI 生成**：`.github/workflows/verification-metadata.yml`
（`workflow_dispatch`）在 GitHub runner 上跑同一条命令，产物作为 artifact 上传。
哈希因此来自官方仓库，而不是拿本地镜像构件凑数。

已提交 `gradle/verification-metadata.xml`：**184 个组件**，覆盖
`com.mojang`(8) / `org.lwjgl`(12) / `net.fabricmc`(14) / `ca.weblite`(1) 等。
文件一旦存在，Gradle **默认即严格校验**，无需再手写 `--dependency-verification=strict`。

**唯一豁免（必须说明）**：Loom 把下载到的 26.2 jar 在本地合并成
`net.minecraft:minecraft-common-*` / `minecraft-clientOnly-*`，合并后的字节取决于生成机器，
CI 的哈希不可能等于开发者机器上的。因此对**恰好这两个名字**加了 `trusted-artifacts` 条目，
正则写死在 `gradle/verification-metadata.xml` 的 `<configuration>` 里，不覆盖整个 `net.minecraft` 组；
Loom **下载**的输入仍在校验范围内。

**依赖锁定：未启用。** 元数据能挡住「同一坐标被换成不同字节」，而 locking 解决的是
「传递依赖版本漂移」；本仓库版本由 `gradle.properties` 显式钉死，收益低于维护成本。
若要求一并锁定，需要 owner 另行拍板。

**维护方式**：任何依赖升级（含 Dependabot 合并后）都必须重跑该工作流、提交新的元数据，
否则 CI 会因校验不匹配而失败——这是该机制的本意，不是缺陷。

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

**仓库设置（2026-12-07 经 API 核对/开启）**：

- `secret scanning`、`secret scanning push protection`：**已启用**（审计时已存在，非本轮开启）；
- `Dependabot security updates`、`vulnerability alerts`：**本轮开启**（此前为关闭）；
- non-provider patterns 与 validity checks 两项：`PATCH` 返回 200 但状态不变，
  疑似当前套餐/UI 下才能设置，**未开启**，如实记录；
- `main` 分支保护：**已启用（保守形态）**——禁止强推、禁止删除分支、要求 `build` 与
  `Analyze Java` 两个检查通过。**没有开启「必须走 PR」**：那会改变所有人的推送方式，
  属于策略决定而非缺陷修复，留待 owner 明示。`strict=false`（不强制分支领先）以避免
  无谓的 rebase 摩擦；`enforce_admins=false` 保留管理员应急通道。

**开启 Dependabot 后的副作用（已处理）**：它立刻提了两个 PR，其中
`gradle-wrapper 9.8.2 → 9.9.3` 会作废 SEC-06 固定的 `distributionSha256Sum`，
并违反 `AGENTS.md` §11「不要靠升级 Gradle 绕过被墙的下载」。已关闭该 PR，
并在 `.github/dependabot.yml` 的 `ignore` 里补上 `gradle-wrapper` / `gradle`。
另一个 actions 组 PR 保留待审：它改到了 `gametest.yml`，而该工作流只在 push 到 `main`
时触发，PR 检查无法覆盖，因此不宜无人确认就合并。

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
- [x] SEC-07 依赖完整性校验（元数据由 CI 生成并已提交；依赖锁定未启用，理由见上）
- [~] SEC-08 Actions 固定 SHA、CodeQL、Dependabot、secret scanning / push protection、
      Dependabot security updates 均已就绪；`main` 分支保护待 owner 决定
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
