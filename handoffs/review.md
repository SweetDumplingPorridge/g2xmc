# 交接文档 — G2xMC 审核组（更新：2026-12-13，PR #67 轮）

> 交接对象：接替**审核/复核**工作的 agent 或子代理（`g2-reviewer`）。
> 维护规则：只改本组文件（`handoffs/review*.md`）；`HANDOFF.md` 是共享索引，不改写。
> 配套文件：`handoffs/review-prompt.md`（启动上下文）、`handoffs/review-plan.md`（长期计划）、
> `handoffs/review-todo.md`（短期任务）。

## 0. 角色与边界

- 复核程序组/美术组 PR、在 PR 下发评论、给测试组写实机需求清单。
- **不改产品代码、不合并、不 push main、不 force-push、不改已发布提交信息。**
- **不动其它组 worktree**：`.wt/m2-pr`、`.wt/hunger`、`.wt/route40`、`.wt/s3a`、
  `.wt/test-toolchain`、`.wt/icon`、`.wt/pr34-*`、`.wt/pr39-*`、`.wt/visual-*` 等。
- 只给 APPROVE/BLOCK 建议；测试组只记 PASS/FAIL/BLOCKED/NOT RUN。
- **没有实机/命令证据不写 PASS**；静态审阅只能写“代码核对”。
- 每轮最多 2–3 个针对性工具调用；先查新提交/评论/PR；没有就写“本轮无新工作”。
- 每轮只产出一个 artifact（一条 PR 评论或一份清单），发完即停。
- **成功产出默认发布到 GitHub**（PR 评论/issue），并登记到本文件“已发布成果”表；
  不能只回复父级代理。发布失败要注明“未发布 + 原因”。
  **例外（`SECURITY.md` Publishing findings）**：未披露漏洞、凭据、敏感证据走私报渠道，
  公开侧只写“已在私报渠道处理”，不贴细节、不要求公开链接。
- 已合并/已审过的代码不重审，引用本文件与已有评论。

## 1. 当前状态（2026-12-13）

- **#67 开放 Draft**（head `a4e9bd3`，base（main）`8867214`，分支 `feat/20261213-d91-slot-version`）：
  `feat: close the combat backpack slot-version gap (D91)`。
  **两轮复核：`8255ae3` APPROVE（评论 7677237767）→ `a4e9bd3` APPROVE（评论 7677646621）**，
  均按 D87 开发期；实机项 M-1..M-8 全 NOT RUN。
  增量 `8255ae3...a4e9bd3` = **3 文件 +233/−30**（`DECISIONS.md` 107、`SliceGameTest` +100、
  `InventoryMixin` 56），单提交 `a4e9bd3`、父提交 `8255ae3`，两点/三点 `--stat` 一致、
  `--is-ancestor` 成立；**夹带检查通过**（无 gradle/wrapper/依赖/版本、无 `fabric.mod.json`、
  无 `src/client`、无 UI/网络/键位、无 `handoffs/`、无 MCTest；`CombatEating`/`CombatSlotVersions`/
  `CombatBackpack`/`g2xmc.common.mixins.json` 一行未动）。commit subject 带 UTF-8 BOM，
  **PR 标题干净 → squash 取 PR 标题，不影响 main**（不阻断）。
  本轮闭合上一轮两条**事实性 P3**：①`pickSlot` `HEAD`→**`TAIL`**（26.2 `Inventory:123-128`：
  `setSelectedSlot(getSuitableHotbarSlot())` → `tmp=items[selected]` → `items.set(selected,items[slot])`
  → `items.set(slot,tmp)`；两次都是裸 `items.set`、绕过 `setItem`，真正被写的是**参数槽**与**新 `selected`**，
  `setSelectedSlot`（`:70-76`）只改字段 → TAIL 处 `selected` 已是新值，两个 bump 正好等于两次写；
  per-slot 对照保留（仍两个精确槽，不是 `bumpedAll`）；可达性 `ServerGamePacketListenerImpl:738
  tryPickItem` → `:746 pickSlot`，调用点 `:702`/`:729`）。②`add(-1, damaged)` 补 `getFreeSlot()`
  精确槽（`:260-266` 是 `items.set` 直写；HEAD 前只做过 `isEmpty()` 且 `getFreeSlot()` `:101-109`
  是纯读 → 与方法体必然同槽；背包满 `-1` 被 `bumped()` 的 `slot<0` 过滤，与"没写"一致；
  非受损分支走 `addResource`（`:203-221`）只 `setItem`/`grow`，不记是对的；`isEmpty()` 早退
  消掉初版空栈幽灵账；钩子的 `isDamaged()` 与方法体 `:260` 同对象同调用 → 不会与分支分歧）。
  新 2 条 GameTest：`aDamagedItemPickedUpIntoAFreeSlotKeepsTheEat` **双面**（`version(1)==1`
  精确计数 + `version(0)` 不变 + 进食继续 → 同时排除"不记账""记两次""`bumpedAll`"）、
  `aPickSlotAwayFromTheEatenSlotKeepsTheEat` **单面**（只钉 HEAD 的假阳性方向；删掉注入点仍绿 → P3-1）。
  D91 改为**逐注入点**说明（精确 6 + `bumpedAll` 4）并明写「10 个点不等于所有写路径都已关闭」，
  残余扩到 5 条（原地改活栈 / `add(-1,undamaged)` / 窗口释放及其代价 / `int` 溢出 / 只有静态覆盖的
  注入点清单）；索引锚点与日期未动、只改 status 格加「复审 P3 已修」，`DecisionsIndexTest` **6/6 PASSED**
  （未削弱），下一个新号仍 **D94**。
  CI 5/5 全在 `a4e9bd3`（build 49144797599 / gametest 49144797551 / Analyze Java 49144797553 /
  CodeQL 151178445490 / python-tools）；build 日志 `PASSED=304 FAILED=0 SKIPPED=0`、
  gametest `221 tests are now running` → `All 221 required tests passed :)`（main 214 + 7）。
  反向验证第 3–5 条文案与代码位置逐字对上（`SliceGameTest.java:5663` / `:5709` / `:5712`，
  在 head 源码上核到同一行）；第 1–2 条沿用初版、本轮未重跑。
  剩余 P3：①新 `pickSlot` 用例只钉"错误方向"，删掉 `g2$bumpPickSlot` 仍绿（建议加 `version()` 断言）
  ②`DECISIONS.md:2084`/`:2207` 仍写「D91 预留/仍预留 D80」，与本 PR 的 D91 正文 `:2023` 自相矛盾
  （上一轮 P3-6 未带掉）③`normalClientEntryIsClosedByDefault` 签名与首条语句仍同一行（格式）。
- **#65 开放 Draft**（head `1901ba7`，base（main）`087e4a0`，分支 `feat/20261213-s4-attachment-net`，
  2026-12-13T16:34 更新，`mergeable=MERGEABLE`/`CLEAN`）：
  `feat: add server-resolved attachment install/remove packets (S4-4b-1)`。
  **2026-12-13 复核 `1901ba7`：APPROVE（D87 开发期；实机项全 NOT RUN）**，评论 7676487378。
  增量 `087e4a0...1901ba7` = **11 文件 +1317/−5**，4 提交（`c7e1ed5` 功能 → `b4a0d1a` 合并 main →
  `e1c6e48` 补 `MODIFIED_ATTACHMENT` 映射 → `1901ba7` D93）；`merge-base = 087e4a0`，
  两点/三点 `--stat` **完全一致**（无夹带 main、无丢失）。
  **夹带检查通过**：无 `build.gradle`/`gradle.properties`/`settings.gradle`/wrapper、无依赖/版本、
  无 Mixin、无 `src/client`、无 UI/屏幕/键位/配方/掉落、无 `handoffs/`、无 MCTest；
  `fabric.mod.json` 只 +1 gametest entrypoint；5 处删除全是枚举/逗号改写（`AttachmentSlot` 2、
  `RequestBudget` 2、`fabric.mod.json` 1）；`G2xmc` +4 只有 `AttachmentNetwork.init()`（唯一调用点）。
  **代码核对**：①包固定长度（install 4 / remove 3 个 `unsigned byte`，无集合/字符串/ItemStack/id/组件；
  `PacketBounds` 不必需——它只 bound VarInt 集合计数与 `readUtf`，本包两者皆无）；截断 →
  `readUnsignedByte` 越界抛 RuntimeException（单测 3 例）；255×4 可解码但 `valid()` 必拒；
  未知 code → `byCode()==null` → malformed，无 clamp/回落；`AttachmentSlot.code()` 显式 0/1
  （非 `ordinal()`），持久化仍走 id + 穷尽 `switch(slot)`（`WeaponAttachments:175`/`with`/`without`）不受影响。
  ②服务端全自解析：`weaponAt` = `Profiles.get(player).loadout.get(slot)`｜`getInventory().getItem(slot)`，
  配件恒为 `getInventory().getItem(partSlot)`；上界各取自来源（`WeaponLoadout.SIZE=4`、
  26.2 `Inventory.java:30 =36`），伪造位置→空栈→`NOT_A_GUN/EMPTY_ATTACHMENT/UNKNOWN_ATTACHMENT`。
  ③双门控 fail-closed：`entryEnabled()` 只认显式 `true`；`clientEntryAllowed` 再加
  `Permissions.COMMANDS_GAMEMASTER`，26.2 `ServerPlayer.java:1874 permissions()` →
  `server.getProfilePermissions(...)`（真实 OP 集，非 `Player:1845` 的 `NO_PERMISSIONS`），
  与 vanilla `Player:1842 canUseGameMasterBlocks` 同判据；门控在接收器第一行、先于查表/额度/回包。
  ④`RequestBudget.Channel.ATTACHMENT` 独立桶 4/窗口（`WINDOW_TICKS=20`），清理沿用
  `G2Events:80`（断线 per-UUID）与 `ServerState:58`（停服 `clearAll`）。⑤`Outcome`（10 值）↔
  `Reply.of`（10 case 穷尽，含 `MODIFIED_ATTACHMENT`）；`changed()` 只认 INSTALLED/REMOVED、
  `reported()` 只对 `DENIED/THROTTLED/MALFORMED` 为 false（单测钉住「静默的恰好这三个」）。
  ⑥`weaponAt` 的 LOADOUT 分支 `.copy()`（26.2 `ItemStack.copy()` 空栈返回 `EMPTY` 单例、非空复制组件）、
  `WeaponLoadout.with` 入参再复制 → 写回是唯一提交点，`finish()` 只在 `changed()` 后
  `loadout.with → CombatSyncPayload.send → broadcastChanges()`；拒绝路径零副作用零报文；
  写法与既有 `WeaponSlots:200/233` 一致，S4-4a 的 `/g2 attachment` 未改一行。
  ⑦D93 索引锚点↔`## D93 — …` 标题复算 slug 相同，`DecisionsIndexTest` 6/6 通过（硬校验锚点与日期）；
  **D91 仍无正文/索引行**（预留 D80），下一个新号 **D94**。
  CI 5/5 全在 `1901ba7`（`check-runs` 五个 `head_sha` 一致、全 success、无缺项）；
  build 日志实数 `PASSED=292 FAILED=0 SKIPPED=0`（`AttachmentIntentCodecTest` 13、`RequestBudgetTest` 10、
  `DecisionsIndexTest` 6）；gametest `214 tests are now running` → `All 214 required tests passed :)`
  （main 278/204 → +14/+10）。反向验证 3 条与断言串逐字对应（门控 DENIED、LOADOUT 写回
  `holds Optional.empty`、`MODIFIED_ATTACHMENT` 误映射）。`b4a0d1a` 实测 `Reply.of` 仅 9 case 而
  `Outcome` 已 10 值 → 该提交单独不编译，`e1c6e48` 修复；squash 合入 + head 绿 → **P3 不阻断**
  （只影响那段历史的 bisect/blame）。P3：①D93「落点」写 9 条 GameTest，实际 10 条
  ②门控的「属性这一半」无端到端覆盖（属性开/关都断言 DENIED，因为 mock 玩家不是 OP；
  改成只看 gamemaster 仍全绿）③静默三类的 lang key 无玩家可见路径 + malformed/门控失败不吃额度也不限流
  ④`weaponAt` 不自判界、依赖 `WeaponLoadout.get`/`Inventory.getItem` 越界返回空；
  `Reply.of` 无直接单测（编译期穷尽 + GameTest）⑤`makeMockServerPlayerInLevel()` 弃用（既有，本轮 +10 处）。
- **#64 开放 Draft**（head `c9269e2`，base（main）`39bcc65`，分支
  `fix/20261213-attachment-components`，2026-12-13T15:43 更新，`mergeable=MERGEABLE`/`CLEAN`）：
  `fix: reject modified attachment stacks on install (S4-4a follow-up)`。
  **2026-12-13 复核 `c9269e2`：APPROVE（D87 开发期；实机项全 NOT RUN）**，评论 7675387875。
  增量 `39bcc65...c9269e2` = **7 文件 +324/−25**，3 提交：`9abfd02`（代码+D92，4 文件 +233/−1）、
  `20b4d79`（`handoffs/program/*` ×3，+87/−24）、`c9269e2`（`handoffs/program/HANDOFF.md` +4）。
  **夹带检查通过**：`handoffs/` 只动程序组自己的 3 个文件，无 `review*`/`test`/`art`/`security`；
  无 `build.gradle`/`gradle.properties`/`settings.gradle`/wrapper、无 `fabric.mod.json`、无 `src/client`、
  无 UI/网络/C2S、无 MCTest、无版本/依赖、未碰 `.wt/s4-net`。
  26.2 核对：`isSameItemSameComponents`（`ItemStack.java:637-643`）= item + `Objects.equals(components)`，
  **不比较 count**；`PatchedDataComponentMap#equals`（`:223-225`）= prototype+patch，
  参照栈 `new ItemStack(item)` 的 patch 为空（`:22-24`）→ 改名/`custom_data`/附魔/lore/耐久任一即被拒，
  无需枚举组件类型；`set()`（`:73-77`）会把「与默认值相等」的条目从 patch 移除
  （→ D92 修订一的「保守边界」段比实现更严，P3-3）。`install` 顺序
  `requireServer → NOT_A_GUN → EMPTY → UNKNOWN → WRONG_SLOT → MODIFIED_ATTACHMENT → SLOT_OCCUPIED → set+shrink`
  （`:139-168`），两处写入最后且不可失败；两条拒绝都是 `Result.refused`（`changed()` 恒 false）。
  默认栈路径与 main 逐行一致（diff 对 `AttachmentInstall` 只有新增行，`remove` 只加 javadoc）；
  `roomFor`（`:252-259`）早已用同一 API。全仓 `Outcome` 的 `switch` 只有
  `G2Commands#describeAttachment`（`:86-96`），已补第 9 个分支（`:93`）；无 `ordinal()`/`values()`
  用于存档/网络；`fabric.mod.json` 无需改（同类已登记，新方法自动跑 → 200→204 即证据）。
  GameTest 4 条真 `ServerPlayer`+`ItemStack`：改名（count 2→仍 2、名字还在、枪无组件、
  `noiseMultiplier()==1.0`、显式 `MUZZLE` 复拒）/ `custom_data`（count 1→仍 1、组件还在、
  随后默认配件仍 INSTALLED）/ 卸下返回默认栈 / **并入同款未满堆（#61 P3-3 结案）**。
  反向验证 2 条与 `expect()` 的 `what + ": expected X, got Y"` 逐字对应，去守卫后必然 `INSTALLED`，
  只 2 条红符合预期。D92：正文只追加 `### D92 修订一`（原 D92 未改），索引行只改 status 格；
  `DecisionsIndexTest` 4 条正则都要求 `^## D`，h3 不影响计数/一对一 → CI 里 6/6 PASSED；
  **D93 仍空**（无 `## D93`、无 `[D93]` 索引行）。CI 5/5 全在 `c9269e2`、attempt 均 1；
  build 实测 `PASSED=278 FAILED=0 SKIPPED=0`，gametest `204 tests are now running` →
  `All 204 required tests passed :)`。P3：①程序组 HANDOFF 的 commit stat 写错（`9abfd02` 实为 4 文件）
  ②D92 索引行写「合入 main `39bcc65`」（#61 的 squash 是 `edd6cac`）③D92 修订一「保守边界」与
  `PatchedDataComponentMap#set` 实际不符 ④守卫排在 `SLOT_OCCUPIED` 前（回执优先级）
  ⑤`unmountingReturnsAPristineDefaultStack` 用同一谓词自证（但改名/额外数据两条已钉住真假两侧）
  ⑥新增 3 处 `makeMockServerPlayerInLevel()` 弃用。**完整组件保留仍 DEFERRED**；
  真实客户端/多人/UI/C2S NOT RUN。
- **main 已前进到 `39bcc65`**（`docs: sync the post-S4-4a handoffs and cloud test evidence (#63)`）：
  #61 已 squash 合入 `edd6cac`、D92 记录 `42ab068`；main 基线计数 **278 单测 / 200 GameTest**。
  上一轮（#61 轮）的 APPROVE 已生效，R-1..R-7 仍未实机。
- **#61 已合入**（原 head `fd1c1d5`，base（main）`0a387cb`，分支 `feat/20261213-s4-attachment-items`，
  squash → `edd6cac`）：`feat: add attachment items and server-side install/remove (S4-4a)`。
  **2026-12-13 复核 `fd1c1d5`：APPROVE（D87 开发期；实机 R-1..R-7 全 NOT RUN）**，评论 7673788169。
  以下为其合并前复核记录，保留作证据。
  增量 `0a387cb...fd1c1d5` = **15 文件 +911/−1**（1 提交），全在 S4-4a 范围内：`AttachmentInstall`
  (+244)、`AttachmentInstallGameTest` (+318)、`AttachmentItems` (+72)、`G2Commands` (+82)、
  `G2Items` (+22)、6 个资源文件（items/models/textures/lang）、`fabric.mod.json` (+1 entrypoint)、
  `AttachmentItemResourceTest` (+143)；**无** `build.gradle`/`gradle.properties`/`settings.gradle`/
  wrapper、无 `src/client`、无 UI/屏幕、无 C2S/网络、无配方/掉落、无 `handoffs/`、**无 `DECISIONS.md`**。
  核对通过：①物品注册 id 直接取自 `Attachments.SUPPRESSOR.id().getPath()`/`SCOPE`（`G2Items:85-88`），
  全仓无第二张映射表，栈→定义只走 `AttachmentItems.of` → `BuiltInRegistries.ITEM.getKey` →
  `Attachments.byId`；26.2 `Registry.java:58 getKey` / `:67 getValue(Identifier)` 均 `@Nullable`，
  `item()` 另挡 `Items.AIR`。②6 处资源同名，贴图实测 **16×16**（180 B / 168 B，PNG 头宽高 16）。
  ③`install` 校验顺序 `requireServer → NOT_A_GUN → EMPTY → UNKNOWN → WRONG_SLOT → SLOT_OCCUPIED →
  set+shrink(1)`（所有校验后才落组件），`remove` 顺序 `NO_ATTACHMENT → 定义/物品双保险 → roomFor
  → INVENTORY_FULL（枪上不动）→ 先进包后清槽`；26.2 `Inventory.java:30 INVENTORY_SIZE=36`、
  `:35 NOT_FOUND_INDEX=-1` 与用法一致；客户端调用抛 `IllegalStateException`。④`isGun` =
  `instanceof GunItem`，`G2Items:187-193 gun()` → `new GunItem(props, weaponId)`（九把枪全走此路）
  → 「未装过配件的枪」不会被拒；`WeaponAttachments:91-93 of()` = `getOrDefault(ATTACHMENTS, EMPTY)`
  与 D89 空组件语义一致；「带组件但非枪」被 `isGun` 先挡（GameTest 用石头+组件构造）。⑤`/g2 attachment`
  挂 `G2Permissions::debug` = `admin && debugEnabled()`（admin=`COMMANDS_GAMEMASTER`，
  debug=系统属性），服务端侧判定，注释写明 test entry only。⑥GameTest 10 条全走真实
  `ServerPlayer`+真实 `ItemStack`，断言具体 `Outcome` + 「两栈未改」双检查，含 NBT/网络 codec 双往返；
  `fabric.mod.json` 仅 +1 行、无 MCTest。⑦D92 正文+索引行**不在本 PR**，在 docs 分支
  `docs/20261213-s4-items-handoff`（`c97d633`，`DECISIONS.md` +61 + `handoffs/program/*`），
  索引行锚点↔`## D92` 标题一致、决策 1–6 与实现逐条对得上，并写明「**D91 已预留给 D80**」。
  CI 5/5、`check_run.head_sha` 去重后唯一 = `fd1c1d5`；build 日志 `PASSED=278 FAILED=0 SKIPPED=0`
  （`BUILD SUCCESSFUL`），gametest `200 tests are now running` → `All 200 required tests passed :)`
  （main 记录值 275/190 → +3/+10，与新增文件吻合）。反向验证抽查 5/8 条，失败串与断言/代码逐字对上
  （含 #3 的 `attachment g2xmc:scope fits OPTIC, not MUZZLE` 与 `WeaponAttachments:113-121` 抛出串一致
  → D89 纵深防御确为第二层）。P3：①**D92 不在本 PR 且该 docs 分支还没有 PR**（代码 3 处引用悬空，
  `DecisionsIndexTest` 不兜底）②`G2Permissions.debugEnabled()` 默认 `"false"`（注释写 "On by default"，
  main 既有漂移）→ 不加 `-Dg2xmc.debugCommands=true` 入口不可见 ③`roomFor` 的「并入已有同款未满堆」
  分支（`existing.grow`）无自动覆盖 ④`gun.set`/`shrink` 后无 `setChanged`/`broadcastChanges` 同步
  ⑤API 信任传入栈，S4-4b 的 C2S 必须自己从服务端背包解析 ⑥`makeMockServerPlayerInLevel()` 已
  `@Deprecated(forRemoval)`（既有）。
- **#60 开放**（head `2d56388`，base（main）`cee689f`，非 Draft）：
  `docs: keep review and test agent reports within disclosure rules`。
  **2026-12-13 复核 `2d56388`：APPROVE（纯文档/策略修正，无阻塞项）**，评论 7673012353。
  增量 `cee689f...2d56388` = **2 文件 +21/−16**，只改 `.commandcode/agents/g2-reviewer.md`(+12/−12)
  与 `.commandcode/agents/g2-test.md`(+9/−4)；无产品代码、无 `handoffs/`、无其它组 agent 定义。
  两份 front matter 未被触及（首个 hunk 在 `@@ -9`/`@@ -10`），head 上
  `name`/`description`/`tools`/`maxTurns`/`showOutput` 齐全（reviewer 7 项 tools / 80；
  test `tools: "*"` / 140）。相对链接 `../../SECURITY.md#publishing-findings` 从
  `.commandcode/agents/` 上溯两级 = 仓库根；`SECURITY.md` 在 head 第 12 行为
  `## Publishing findings` → 锚点成立。措辞与 `SECURITY.md` Publishing findings、D88 决策 1/2、
  `AGENTS.md` §9（"Do not ... publish anything without explicit instruction"）一致；
  「纯中间过程不发布」「不要把未发布写成已发布」「公开成果登记 permalink」均保留（未削弱）；
  交接文档不构成授权与 `SECURITY.md`「a handoff note is a reference, not an authorisation」对应。
  CI 5/5、`check_run.head_sha` 全为 `2d56388`（build/gametest/Analyze Java/CodeQL/python-tools 全
  `success`），`mergeable=MERGEABLE`/`CLEAN`。P3：①「当前授权」未界定来源（比 `SECURITY.md`
  的 default 更严，有过度自我审查风险）②`g2-test.md` 第 6 条登记口径收窄（SHA/证据路径未再点明）
  ③`g2-reviewer.md`「已占用到 D87；新号从 D88 起」是既有漂移（main 已到 D91，不在本 diff）。
  未验证：未启动 Command Code 加载这两份定义。
- **注意：本机 clone 落后远端**：工作区 `HEAD = b86df7e`（本轮已 `git fetch origin`；
  `main = 8867214`、PR 分支 `refs/tmp/pr67 = a4e9bd3`、`refs/tmp/main67 = 8867214`，且
  **`handoffs/review*.md` 与 main 里的受跟踪副本逐字节相同**）。核对远端文件必须先 fetch 再
  `git show <sha>:path` 或 `git show refs/tmp/pr67:path`；**别读本地工作区副本**——本地
  `SECURITY.md` 没有 Publishing findings 一节、`src/` 也是旧树，读到就会得出错误结论。
- **`main = 8867214`**（`docs: sync the S4-4b-1 closeout and correct D92/D93 (#66)`；本轮用
  `gh api repos/.../commits/main` + `compare/8867214...main` = **identical** 复核）。#65 已 squash
  合入 `3108e57`、#66 随后同步文档；**#67 的 base 就是 `8867214`（分支未落后 main）**；
  main 基线计数 **292 单测 / 214 GameTest**。
- **`main = 087e4a0`**（本轮 `git rev-parse origin/main` 复核；#64 已 squash 合入，D92 修订一进入 main，
  main 基线计数 **278 单测 / 204 GameTest**）。历史基线：`39bcc65`（#63）→ `563f3f8`（#57）→
  `b3c53dc`（#56）→ `3784a00`（#54）→ `0c24633`（#42）→ `9f9a0a4`（#46）。
- **#57 开放 Draft**（head `f437683`，base `b3c53dc`，issue #55，2026-12-13T09:47 更新，
  `mergeable=MERGEABLE`/`mergeStateStatus=CLEAN`）：`fix: block number-key hotbar switching in combat mode`。
  **2026-12-13 复核 `f437683`：APPROVE（D87 开发期；实机 C1–C10 全 NOT RUN）** ——
  增量 `b3c53dc...f437683` = 8 文件 +234/−5（`MinecraftMixin` 新增 79 行、`g2xmc.client.mixins.json` +1、
  `CombatHandPolicy.refusesHotbarSwitch`、`CombatHandPolicyTest` +22、`MixinEnvironmentTest` +44、
  `SliceGameTest` +60、`CombatClientInteraction`/`LocalPlayerMixin` 只改注释）；无 gradle/wrapper/依赖/版本、
  `fabric.mod.json` 未改、无 MCTest；服务端 `handleSetCarriedItem` 拒绝是 main 既有代码（本 PR 只给它首个测试）。
  26.2 核对：`Minecraft.java:1950 private void handleKeybinds()`（唯一调用点 `:1871`，被
  `:1869 gui.overlay()==null && gui.screen()==null` 守卫）、`:1969-1981` 循环 → `:1976 setSelectedSlot(i)`、
  `Options.java:666 public final KeyMapping[] keyHotbarSlots`、`KeyMapping.java:113 public boolean consumeClick()`；
  `keyHotbarSlots` 的 `consumeClick` 消费者全仓只有 `Minecraft:1972`（其余是 `getTranslatedKeyMessage()` 与
  屏幕 `matches(event)`）→ drain 不吞 E/Q/F/滚轮。真值表 `managed && !allowsHotbarSwitch(stance)`：
  两战斗 stance 拒，NORMAL/创造/旁观/`gameMode()==null` 放行；未拦 `Inventory#setSelectedSlot`
  （纠正包仍落地）。GameTest 有 out-of-combat 控制组 + 战斗内「槽位不动」+ `drainOutbound` 里必须出现
  `slot==3` 的 `ClientboundSetHeldSlotPacket`（vanilla `ServerGamePacketListenerImpl:1453-1465` 从不回包，
  故 correction 只能来自我们的注入）。CI 5/5、`head_sha` 全为 `f437683`、均 attempt 1；build 275
  `PASSED`/0 `FAILED`/0 `SKIPPED`（含两个新测试，`DecisionsIndexTest` 仍 6 条）、gametest
  `All 190 required tests passed`。反向验证 3 条映射到具体断言；**第 4 项诚实缺口成立**：删 drain 行无任何
  自动测试变红（无头服务端无 `Minecraft` 实例、client config 不加载，`MixinEnvironmentTest` 只查注册）。
  P3：客户端 drain 无自动化覆盖；镜像不一致的双向窗口；GameTest 绕过解码/真实往返；**D90 只在 docs 分支
  `docs/20261213-hotbar-lock`、不在本 PR**（合并顺序 + 该分支需单独审）；`makeMockServerPlayerInLevel()`
  弃用警告（既有）；容器屏幕内数字键不在 drain 范围（范围陈述要准）。评论 7670069799。
- **`main = 3784a00`**（`docs: record the S3 closeout and the cloud docs review (#54)`，经
  `gh api .../commits/main` 复核）；前一基线 `0c24633`（#42）、再前一基线 `9f9a0a4`（#46）。
  已合并：#39（S1+S2）、#41（文档）、**#44**（`8baf923`，D82）、**#46**（head `0ad7132`，D83）、
  #49/#50/#51/#52（handoff 文档集、g2-security 子代理、D89 基线）、**#42**（`9d34c0b` → `0c24633`）、
  **#54**（S3 收尾 + 云端文档复核 → `3784a00`）。
- **#56 已合入 main（`b3c53dc`）**（head `968e589`，base（main）`3784a00`，2026-12-13T08:52 更新）：
  `feat: add weapon attachment data and shooting effects (S4)`。以下为其合并前的复核记录（保留作证据）。
  **2026-12-13 复核 `968e589`：APPROVE（D87 开发期；实机/多人/画面 NOT RUN）** ——
  增量 `3784a00...968e589` = 12 文件 +814/−6（4 提交 `bae8a3b`/`3d79e8b`/`143cdfe`/`968e589`），
  无 gradle/版本/依赖改动、无 `src/client` 改动、无 MCTest 进 jar。
  空附件 = 现状：`mc.noise() * 1.0`（`WeaponActions:98`）、`AimState:139` 只缩放
  `spreadAdsDegrees()` 且 4 参 `spread` 内 `aimed = min(hip, ads)`、`raise==0 → hip` 精确；
  伤害/射程/穿甲原样、`Hitscan` 未改（`noise` 唯一消费者是 `NoiseBus.emit`）；
  `Hitscan.fire` 产品代码只有 `WeaponActions:98` 一个调用点 → 无绕过路径。
  持久化 `CODEC` 有 `.validate(checked)`（未知 id / 错槽拒绝），`with()` 抛异常，
  `multiplier()` 对错槽返回 1.0；`G2Components.ATTACHMENTS` 双 codec 齐全。
  `fabric.mod.json` 只加 `AttachmentGameTest`。D89 正文+索引行同轮新增，
  `DecisionsIndexTest` 不在 diff 内（未削弱）；`PLAN.md` §8.8 与实现一致。
  数值对账：`NoiseBus.radius = loudness*weight*8.0`、FIRE 1.4 → 11.2 / ×0.35 = 3.92，
  轻手枪 `3.0°/1.05°`、`×0.60 = 0.63°`（`weapons.json` 于 `968e589` 核对）。
  CI 5/5，五个 check_run `head_sha` 全为 `968e589`（build 49089478910 / gametest 49089478926 /
  Analyze 49089478948 / CodeQL 151003027002）：269 `PASSED`（14 条 `AttachmentCodecTest`）、
  `All 189 required tests passed`。反向验证 5 条全部映射到具体断言，抽查 2 条做数值对账
  （`1.0*1.4*8.0 = 11.2`、`0.35*1.4*8.0 = 3.9199999999999995`；`3.0*0.6 = 1.7999999999999998`）。
  P3-1 `STREAM_CODEC` 无 `.validate`，D89「网络包也进不来」偏强（创造模式
  `ServerboundSetCreativeModeSlotPacket` 可注入，效果侧仍不生效）；P3-2 效果**接线**只由 GameTest
  覆盖，不能拿 269 单测当接线证据；P3-3 `makeMockServerPlayerInLevel()` 在 26.2 已
  `@Deprecated(forRemoval)`（全仓既有 153 处，替代 API 语义不等价）。
  评论 7669395125。
- **#53 开放**（head `701357f`，base 创建时 `4d7271c`）：`docs: fix security agent startup references`，
  **本轮 APPROVE**（文档-only、CI 5/5 全在 `701357f`、`mergeStateStatus=CLEAN`）。评论 7668400233。
  详见 §3。
- **D87 已生效**：开发期 PR 在无已知阻塞、CI 通过时可合并；**合并 ≠ 实机通过 ≠ 开放玩家入口**。
  未跑项必须记录，后续测试组复验；严重回归/安全/存档/多人一致性仍须先处理。
- **#42 已合并**（head `9d34c0b` → merge commit `0c24633`，2026-12-13T07:22）：
  S3a/S3b 服务端骨架 + D84 进度包 + D86 合并顺序。以下为合并前的复核记录（保留作证据）：
  代码核对通过；D80 槽位同 tick 缺口仍在（放开普通入口前的硬门槛）；C2S 普通入口默认关闭。
  **2026-12-13 复核 `9d34c0b`：APPROVE（按 D87 可合入；实机项仍 NOT RUN）** ——
  `mergeable=MERGEABLE`/`CLEAN`；冲突解决保留双方语义（D80/D81/D82/D83/D84/D87/D88 全在，索引连续、
  无重编号/删条目；`PROGRESS.md` 的 D83 条目与 S3a/S3b 条目并存）；增量 `10c9b7a..9d34c0b` 的 `src/` 改动
  与 main 的 #46 逐文件增删行数完全一致（无夹带产品代码）；#46 的 D83 守卫与 S3 钩子并存；
  CI 5/5 且三次 run 的 `head_sha` 均为 `9d34c0b`：`All 183 required tests passed`、
  单测 255（静态 249 `@Test` + 2×3 参数化，`src/test` 自 `10c9b7a` 未改）。P3：`HANDOFF.md` 第 18 行
  仍写 `10c9b7a`/175；`DECISIONS.md` 正文 D84 排在 D82/D83 前（append 顺序，索引正确）。
  上一轮 `10c9b7a` 的 BLOCK（仅合并机械性阻断）已由本次同步解除。
- **#47 开放 Draft**（head `4af34d8`，2026-12-13T07:34）：S3c 战术背包屏幕。
  **2026-12-13 复核 `4af34d8`：APPROVE（开发期合入，D87；实机 T1–T8 仍 NOT RUN）** ——
  `0c24633...4af34d8` 与 `0c24633 4af34d8` 输出一致（20 文件 +839/−70，merge base = main、main 已含）；
  父母 `2a50b79`+`0c24633`，无冲突残留；S3c 独有文件在 `2a50b79`↔`4af34d8` 逐字节相同（重放无丢失）；
  #42/#46 文件不在 diff；`fabric.mod.json` 保留 `SliceGameTest` 并新增 `CombatBackpackGameTest`；
  `G2xmc.java` v1 三注册+三接收器收敛为 `CombatBackpackMenu.init()`+`CombatBackpackNetwork.init()`
  （v1 仅 `CombatEatCodecTest` 引用；无接收器指向未注册 payload）；`CombatLifecycle` 只改
  `close(player, reason != DISCONNECT)`（#46 退战规则保留）；`open` 守卫 `!Downed` → `!ActionGate.canAct`
  （alive && !downed，**收紧**）并新增“已开菜单则拒绝”；CI 5/5 且 run `head_sha` 全为 `4af34d8`
  （CodeQL 49082259537 / Build 49082259617 / GameTest 49082259540）：255 `PASSED`、`All 185 required tests passed`。
  P3：`docs/COMBAT-BACKPACK-S3C.md` 与 D86 正文仍写 177 GameTest；PR 正文 “Analyze in_progress” 已过时。
  评论 7668499850。D86：先合 #42（已完成 `0c24633`），再让 #47 同步 main（已完成）→ 剩 owner 合并决定与 T1–T8。
- **#46 已合并**：`1077655` 上 #46-1..4 有 PASS 证据；变种/苦力怕/扶起/断线/重生
  **R1–R7 仍 NOT RUN**（清单见 #46 评论 7658702126），需在 main 上补验。
- **#43 已关闭**（superseded by #44）。
- **#34 Draft**（`154732b`，issue #31 M2）：测试组按新 SHA 复跑前不 ready。
- **#37 Draft**（`094f9c7`，MCTest 工具链）：测试组/工具链，不要抢改。
- **#35 Draft**（`5c21585`）/ #36：美术组，不动；视觉验收按 V-2..V-7 分项。
- 开放 issue：#45（downed，已由 #46 实现）、#38（S3）、#40（Mod 路线）、#31（M2）、
  #22（战斗态反馈）、#17（手册）、#12（安全）、#9（图标）。

## 2. PR / 决策地图

| PR | 分支 | tip | 状态 |
| --- | --- | --- | --- |
| #67 | `feat/20261213-d91-slot-version` | `a4e9bd3` | Draft；**APPROVE**（D91 槽位写计数 + `Inventory` 钩子；`8255ae3` 首审 APPROVE → `a4e9bd3` 修正 `pickSlot`→TAIL 与受损分支精确槽，增量 3 文件 +233/−30，CI 5/5 全在 `a4e9bd3` 304/221，评论 7677646621）；实机 M-1..M-8 NOT RUN，普通入口未开，S4-4b-2 待做 |
| #65 | `feat/20261213-s4-attachment-net` | `1901ba7` | Draft；**APPROVE**（S4-4b-1 两个 C2S 意图 + 服务端自解析 + 双门控 + 独立限流桶，增量 11 文件 +1317/−5，CI 5/5 全在新 head 292/214，评论 7676487378）；实机 L-1..L-8 NOT RUN，UI/获取/客户端发包 DEFERRED |
| #64 | `fix/20261213-attachment-components` | `c9269e2` | **已合并** → main `087e4a0`；**APPROVE**（S4-4a 修订一：拒绝非默认组件配件，增量 7 文件 +324/−25，CI 5/5 全在新 head 278/204，评论 7675387875）；实机 NOT RUN；完整组件保留 DEFERRED |
| #61 | `feat/20261213-s4-attachment-items` | `fd1c1d5` | **已合并** → `edd6cac`（main `39bcc65`）；**APPROVE**（S4-4a 物品+服务端安装/卸下，增量 15 文件 +911/−1，CI 5/5 全在 `fd1c1d5` 278/200，评论 7673788169）；实机 R-1..R-7 NOT RUN |
| #60 | `docs/agent-private-reporting-boundaries` | `2d56388` | **已合并** → `0a387cb`；**APPROVE**（纯文档/策略修正，2 文件 +21/−16，CI 5/5 全在 `2d56388`，评论 7673012353） |
| #42 | `feat/20261212-s3a-combat-eat` | `9d34c0b` | **已合并** → `0c24633`；S3-1..12/S3-13 未跑 |
| #57 | `fix/20261213-hotbar-number-keys` | `f437683` | **已合并** → `563f3f8`；**APPROVE**（#55 数字键，增量 8 文件 +234/−5，CI 5/5 全在 `f437683` 275/190，评论 7670069799）；实机 C1–C10 NOT RUN |
| #56 | `feat/20261213-s4-attachments` | `968e589` | Draft；**APPROVE**（S4-1/2/3，增量 12 文件 +814/−6，CI 5/5 全在新 head，评论 7669395125）；实机/多人 NOT RUN |
| #53 | `docs: fix security agent startup references` | `701357f` | 开放；**APPROVE**（文档-only，CI 5/5，评论 7668400233） |
| #47 | S3c 屏幕（基于 main 的整栈） | `4af34d8` | Draft；**APPROVE**（`4af34d8` 增量只含 S3c+D85/D86，CI 5/5，评论 7668499850）；T1–T8 未跑 |
| #46 | `fix/...downed` | `0ad7132` | **已合并** `9f9a0a4`；R1–R7 未跑 |
| #44 | `fix/20261212-death-hud` | `1cc928d` | **已合并** `8baf923` |
| #39 / #41 | — | — | 已合并；只读 |
| #34 / #37 / #35 / #36 | — | — | Draft，按测试组/美术组进度 |

- 决策编号占用：D74=#34，D75=#37，D76–D78=#39，D79=#41，D80/D81=#42，D82=#44，
  D83=#46，D84=#42 进度包，D85=#47 屏幕，D86=#47 合并顺序，D87=开发期合并政策，
  D88=披露分档/交接授权边界，**D89=#56 S4 配件数据模型与射击效果**，**D90=#57 数字键客户端预测缺口
  （拦按键不拦 `Inventory#setSelectedSlot`；正文+索引行随 #58 已入 main）**，
  **D91 = #67 S4/D80 槽位同 tick 缺口：`CombatSlotVersions` + `Inventory` 钩子（正文+索引行在
  PR #67 的 `a4e9bd3`，锚点 `#d91--战斗背包进食的槽位写计数用单调-version-关闭-d80-的同-tick-缺口`，
  随 #67 squash 入 main；未合并前 main 里仍无 D91）**，
  **D92=#61 S4-4a 配件物品与服务端安装/卸下（正文+索引行已随 #62 `42ab068` 入 main，
  索引锚点 `#d92--s4-4a-配件物品与服务端安装卸下的口径`）**；**D92 修订一（拒绝非默认组件配件）
  已随 #64 squash 进入 main `087e4a0`**（写法是追加 `### D92 修订一` + 只改索引行 status 格，
  **不占新号**）。**D93=#65 S4-4b-1 配件网络意图切片（正文+索引行在 PR #65 的 `1901ba7`，
  锚点 `#d93--s4-4b-1-配件安装与卸下的-c2s-意图与服务端自解析`，与标题 slug 复算一致）**。
  **新决策从 D94 起**（D91 已由 #67 占用，正文/索引行在 PR 分支 `a4e9bd3`，未合并前不在 main）。
- `DECISIONS.md` 正文与索引行（锚点+日期）必须同时改，`DecisionsIndexTest` 不能削弱。

## 3. 已发布清单与证据

- **#67 `a4e9bd3` 增量复核（2026-12-13，APPROVE/D87）**：`git diff --stat 8255ae3...a4e9bd3`
  = **3 文件 +233/−30**（`DECISIONS.md` 107、`SliceGameTest` +100、`InventoryMixin` 56）；
  单提交、父提交 `8255ae3`、两点/三点一致、`--is-ancestor` 成立；无夹带（见 §1）。
  26.2 `Inventory.java`：`pickSlot:123-128`（`setSelectedSlot(getSuitableHotbarSlot())` → 临时量 →
  `items.set(selected, items[slot])` → `items.set(slot, tmp)`）、`setSelectedSlot:70-76`（只改字段）、
  `getSuitableHotbarSlot:162-178`（返回 0..8）、`getFreeSlot:101-109`（纯读，满返回 -1）、
  `add:254-301`（`:255-257` 空栈 early return、`:260-266` 受损直写 `items.set`）、
  `addResource:194-221`（空槽 `setItem`、非空 `grow`）；`ItemStack.java:421-423` `isDamaged()`。
  可达性：`ServerGamePacketListenerImpl:738 tryPickItem` → `:746 pickSlot`（调用点 `:702`/`:729`）。
  GameTest：受损分支那条 `version(1)==1` + `version(0)` 不变（双面，排除"不记账/记两次/`bumpedAll`"）；
  `pickSlot` 那条只钉假阳性方向（删注入点仍绿 → P3）。反向验证第 3–5 条与
  `SliceGameTest.java:5663` / `:5709` / `:5712` 逐条对上（head 源码实核）。
  CI 5/5 全在 `a4e9bd3`；build `PASSED=304 FAILED=0 SKIPPED=0`；gametest `All 221 required tests passed :)`
  （main 214 + 7）。`MERGEABLE`/`CLEAN`，仍 Draft。评论 7677646621。
- **#67 `8255ae3` 首轮复核（2026-12-13，APPROVE/D87）**：`8867214...8255ae3` = 8 文件 +716/−14；
  10 个注入点与 `Inventory` 写入口逐条核对；两条 P3（`pickSlot` `HEAD` 不精确、`add(-1, damaged)`
  受损分支不记账）由 `a4e9bd3` 闭合。评论 7677237767。实机 M-1..M-6 未跑。
- **#65 `1901ba7` 增量复核（2026-12-13，APPROVE/D87）**：`git diff --stat 087e4a0...1901ba7`
  = **11 文件 +1317/−5**（`AttachmentNetwork` +454、`AttachmentNetworkGameTest` +439、
  `AttachmentIntentCodecTest` +247、`DECISIONS.md` +76、`RequestBudgetTest` +26、
  `AttachmentSlot` +31/−2、`RequestBudget` +16/−2、两份 lang 各 +13、`fabric.mod.json` +3/−1、
  `G2xmc` +4）。`merge-base = 087e4a0`，两点/三点一致。
  `Reply.of` 与 `AttachmentInstall.Outcome` 都是 10 项（含 `MODIFIED_ATTACHMENT`）→ 穷尽；
  `weaponAt` 只读服务端栈，LOADOUT 取副本、`finish()` 唯一写回点（`changed()` 之后）；
  门控 = 系统属性（只认显式 `true`）AND `commands/gamemaster`（`ServerPlayer:1874`），fail-closed；
  `Channel.ATTACHMENT` 4/窗口，断线 `G2Events:80` / 停服 `ServerState:58` 清理；
  包固定 4/3 字节、无集合/字符串（`PacketBounds` 不必需，理由见评论）；
  D93 锚点↔标题 slug 一致、`DecisionsIndexTest` 6/6、D91 仍空、下一个 D94。
  CI 5/5 全在 `1901ba7`；build 日志 `PASSED=292 FAILED=0 SKIPPED=0`（`AttachmentIntentCodecTest` 13、
  `RequestBudgetTest` 10、`DecisionsIndexTest` 6）；gametest `214 tests are now running` →
  `All 214 required tests passed :)`。
  `b4a0d1a` 实测 `Reply.of` 只有 9 case 而 `Outcome` 已 10 值 → 中间提交单独不编译，`e1c6e48` 修；
  squash 合入 + head 绿 → **P3 不阻断**。其余 P3（D93「9 条」实为 10 条、门控属性半边无端到端覆盖、
  静默 key 无可见路径、`weaponAt` 不自判界、弃用 API）见评论 §10。实机 L-1..L-8 全 NOT RUN。
- **#64 `c9269e2` 增量复核（2026-12-13，APPROVE/D87）**：`git diff --stat 39bcc65...c9269e2`
  = **7 文件 +324/−25**；逐提交 `9abfd02`(4 文件 +233/−1，含 `DECISIONS.md`)、`20b4d79`
  (`handoffs/program/HANDOFF|PROMPT|TODO` +87/−24)、`c9269e2`(`HANDOFF` +4/−0)。
  无 gradle/wrapper/依赖/版本、无 `fabric.mod.json`、无 `src/client`、无 MCTest；`handoffs/` 只动
  程序组自己的文件（`review*`/`test`/`art`/`security` 未动）。
  26.2 语义：`ItemStack.isSameItemSameComponents`（`ItemStack.java:637-643`）比 item +
  `Objects.equals(a.components, b.components)`，**不比 count**；`PatchedDataComponentMap#equals`
  （`:223-225`）= prototype+patch；`new ItemStack(item)` 的 patch 为空（`:22-24`）→ 改名/`custom_data`/
  附魔/lore/耐久任一即非默认。`PatchedDataComponentMap#set`（`:73-77`）把「等于默认值」的条目移出
  patch → 显式设成默认值**不会**被拒（D92 修订一「保守边界」段描述偏严，P3）。
  `install` 顺序（`:139-168`）`requireServer → NOT_A_GUN → EMPTY → UNKNOWN → WRONG_SLOT →
  MODIFIED_ATTACHMENT → SLOT_OCCUPIED → gun.set + shrink(1)`（写入最后、不可失败）；
  两条拒绝 `Result.refused` → `attachment()==null`、`changed()` false（`:91-108`）。默认栈路径
  与 main 逐行一致（`AttachmentInstall` 只有新增行，`remove` 只加 javadoc）；`roomFor`
  （`:252-259`）本就用同一 API。`Outcome` 的 `switch` 全仓只有 `G2Commands#describeAttachment`
  （`:86-96`），已补 `MODIFIED_ATTACHMENT`（`:93`）；无 `ordinal()`/`values()` 用于存档/网络；
  `fabric.mod.json` 无需改（同类已登记 → 204 而非 200）。GameTest 4 条真 `ServerPlayer`+`ItemStack`：
  改名（count 2→仍 2、`CUSTOM_NAME` 还在、`!gun.has(ATTACHMENTS)`、`isEmpty()`、
  `noiseMultiplier()==1.0`、显式 `MUZZLE` 复拒）/ `custom_data`（count 1→仍 1、组件还在、
  随后默认配件仍 INSTALLED）/ 卸下返回默认栈 / 并入同款未满堆（slot 3 由 1→2）。
  反向验证 2 条与 `expect()` 的 `what + ": expected X, got Y"` 逐字对应，去守卫必落 `INSTALLED`，
  只有 2 条红（其余 8 条测前置拒绝/卸下）。D92：正文只追加 `### D92 修订一`，索引行只改 status 格
  （锚点/日期未动）；`DecisionsIndexTest` 4 条正则要求 `^## D`，h3 不影响 → CI 6/6 PASSED；
  **D93 仍空**。CI 5/5 全在 `c9269e2`、attempt 均 1（Build 49129383715 / GameTest 49129383712 /
  CodeQL 49129383680）：build 实测 `PASSED=278 FAILED=0 SKIPPED=0`，gametest
  `204 tests are now running` → `All 204 required tests passed :)`。P3 见 §1。评论 7675387875。

- **#61 `fd1c1d5` 增量复核（2026-12-13，APPROVE/D87）**：`git diff --stat 0a387cb...fd1c1d5`
  = 15 文件 +911/−1（1 提交 `fd1c1d5`），文件清单全部在 S4-4a 范围内；无 `build.gradle`/
  `gradle.properties`/`settings.gradle`/wrapper、无 `src/client`、无 `handoffs/`、无 `DECISIONS.md`、
  无 MCTest 引用。物品：`G2Items:85-88` 用 `Attachments.SUPPRESSOR.id().getPath()` / `SCOPE.id().getPath()`
  注册 → `g2xmc:suppressor`/`g2xmc:scope` 与定义 id 同源；栈→定义只有
  `AttachmentItems.of` → `BuiltInRegistries.ITEM.getKey(item)` → `Attachments.byId`，无第二张表；
  26.2 `Registry.java:58 getKey` / `:67 getValue(Identifier)` 均 `@Nullable`，`item()` 另挡 `Items.AIR`。
  资源：`items/<id>.json`(model) + `models/item/<id>.json`(generated/layer0) + `textures/item/<id>.png`
  + 双语言 `item.g2xmc.<id>` 六处同名；两张 PNG 实测 16×16（180 B / 168 B）。API：`install` 顺序
  `requireServer → NOT_A_GUN → EMPTY_ATTACHMENT → UNKNOWN_ATTACHMENT → WRONG_SLOT → SLOT_OCCUPIED →
  set+shrink(1)`；`remove` 顺序 `NO_ATTACHMENT → 定义+物品双保险 → roomFor → INVENTORY_FULL（枪上不动）
  → 先进包后清槽`；26.2 `Inventory.java:30 INVENTORY_SIZE=36`、`:35 NOT_FOUND_INDEX=-1`；
  客户端调用抛 `IllegalStateException`。`isGun` = `instanceof GunItem`（`G2Items:187-193 gun()` →
  `new GunItem(props, weaponId)`，九把枪全走此路）→ 未装过配件的枪不被拒，与 D89
  `WeaponAttachments:91-93 of() = getOrDefault(ATTACHMENTS, EMPTY)` 一致；带组件非枪被先挡。
  命令：`.requires(G2Permissions::debug)` = `admin && debugEnabled()`（服务端判定）+ 注释 test entry only。
  GameTest 10 条真实 `ServerPlayer`+`ItemStack`、断言具体 `Outcome` 且校验两栈未改、含
  `ItemStack.CODEC` 与 `OPTIONAL_STREAM_CODEC` 双往返；`fabric.mod.json` 只 +1 entrypoint。
  D92 在 docs 分支 `c97d633`（索引行+正文一致、决策 1–6 对齐实现、D91 预留给 D80）。
  CI 5/5、`check_run.head_sha` 去重唯一 `fd1c1d5`；build `PASSED=278 FAILED=0 SKIPPED=0`、
  gametest `200 tests are now running` → `All 200 required tests passed :)`（main 275/190 → +3/+10）。
  反向验证抽查 5 条（#1/#2/#3/#6/#8）失败串与断言/源码逐字对应。P3 见 §1。评论 7673788169。

- **#57 `f437683` 增量复核（2026-12-13，APPROVE/D87）**：`git diff --stat b3c53dc...f437683`
  = 8 文件 +234/−5，无 gradle/wrapper/依赖/版本改动、`fabric.mod.json` 未改、无 MCTest；
  `handleSetCarriedItem` 拒绝不在 diff（main 既有）。26.2 逐点核对：`Minecraft.java:1950`
  `private void handleKeybinds()`（唯一调用点 `:1871`，` :1869` 要求 `gui.overlay()==null &&
  gui.screen()==null` → 界面内 drain 不跑）、`:1969-1981` 循环 → `:1976 setSelectedSlot(i)`、
  `Options.java:666 keyHotbarSlots`、`KeyMapping.java:113 consumeClick()`；`keyHotbarSlots` 的
  `consumeClick` 消费者只有 `Minecraft:1972`（其余为 `getTranslatedKeyMessage()` /
  `AbstractContainerScreen:346,511 matches(event)`）→ 不吞 E/Q/F/滚轮。真值表
  `managed && !allowsHotbarSwitch(stance)`（`allowsHotbarSwitch`=仅 NORMAL；`isManagedMode`=非
  CREATIVE/SPECTATOR 且非 null）→ 两战斗 stance 拒、NORMAL/创造/旁观/未知模式放行；未拦
  `Inventory#setSelectedSlot`（`LocalPlayerMixin` diff 只有 javadoc，纠正包仍落地）。GameTest
  `theServerRefusesTheHotbarChangeInCombatAndCorrectsTheClient`：out-of-combat 控制组（packet 3 → 槽 3）
  + `setCombat(true)` 断言 `COMBAT_DRAWN` + packet 6 → 槽仍 3 + `drainOutbound` 必须有
  `ClientboundSetHeldSlotPacket(slot=3)`；vanilla `ServerGamePacketListenerImpl:1453-1465` 从不回包，
  故 correction 只能来自我们的注入（`6 < Inventory.getSelectionSize()`，不走 invalid 分支）。
  CI 5/5、`check_run.head_sha` 全为 `f437683`（build 49094128766 / gametest 49094128867 /
  Analyze 49094128754 / CodeQL 151017666943 / python-tools），均 attempt 1：build 275 `PASSED`、
  0 `FAILED`、0 `SKIPPED`（含 `theNumberKeyGuardOnlyRefusesManagedPlayersInCombat`、
  `theHotbarNumberKeyMixinLoadsOnlyOnTheClient`；`DecisionsIndexTest` 仍 6 条），gametest
  `190 tests are now running` → `All 190 required tests passed :)`。反向验证 3 条映射到精确断言；
  **第 4 项缺口成立**（删 drain 行无红测）。P3：客户端 drain 无自动化覆盖；镜像不一致双向窗口；
  GameTest 绕过解码/真实往返；D90 只在 `docs/20261213-hotbar-lock`（本 PR 无 `DECISIONS.md`，
  `DecisionsIndexTest` 不兜底）；`makeMockServerPlayerInLevel()` 弃用警告（既有）；容器屏幕数字键
  （`ContainerInput.SWAP`）不在 drain 范围。评论 7670069799。

- **#56 `968e589` 增量复核（2026-12-13，APPROVE/D87）**：`git diff --stat 3784a00...968e589`
  = 12 文件 +814/−6（`attachment/` 5 件、`AimState`、`WeaponActions`、`G2Components`、
  `fabric.mod.json`、`AttachmentCodecTest`、`DECISIONS.md`、`docs/PLAN.md`），
  无 `gradle.properties`/`build.gradle`/`settings.gradle`/wrapper、无 `src/client`；
  `git grep -i mctest`（src + 三个构建文件）无匹配。
  效果口径：`WeaponActions:89` → `spreadDegrees`，`:98` `mc.noise() * attachments.noiseMultiplier()`；
  `AimState:139` 只缩放 `spreadAdsDegrees()`，4 参 `spread` 的 `aimed = min(hip, max(0, ads))` +
  `raise==0 → hip` 精确保证瞄具不收腰射；伤害/射程/穿甲原样；`Hitscan` 未改，
  其 `noise` 唯一消费者是 `NoiseBus.emit(...FIRE, noise)`；`Hitscan.fire` 在产品代码只有
  `WeaponActions:98` 一个调用点（`GunItem:68` 与 `WeaponSlots:280` 都走 `WeaponActions.shoot`）。
  codec：持久化 `CODEC` `.validate(checked)` 拒未知 id / 错槽，`with()` 抛异常，
  `multiplier()` 对错槽返回 1.0；`STREAM_CODEC` 无校验（P3-1）。
  `G2Components.ATTACHMENTS` `.persistent + .networkSynchronized` 双 codec。
  数值对账：`NoiseBus.radius = max(0, loudness*weight*8.0)`、FIRE `1.4` → 轻手枪 noise 1.0 = 11.2、
  `×0.35` = 3.92；`weapons.json`（`968e589`）轻手枪 `3.0°/1.05°`、`×0.60 = 0.63°`，与 D89/PLAN §8.8 一致。
  反向验证 5 条全部映射到具体断言；抽查数值对账 2 条：`1.0*1.4*8.0` 的 double 最短表示 = `11.2`、
  `0.35*1.4*8.0 = 3.9199999999999995`；`3.0*0.6 = 1.7999999999999998`（"瞄具连收腰射"破坏点唯一对应）。
  CI 5/5、`head_sha` 全为 `968e589`：269 `PASSED`（含 14 条 `AttachmentCodecTest`）、
  `All 189 required tests passed`。P3：`STREAM_CODEC` 无 `.validate`（D89「网络包也进不来」偏强）；
  效果接线只由 4 条 GameTest 覆盖（单测是纯函数）；`makeMockServerPlayerInLevel()` 已
  `@Deprecated(forRemoval)`。评论 7669395125。

- **#47 `4af34d8` 增量复核（2026-12-13，APPROVE/D87）**：`git diff --stat 0c24633...4af34d8`
  与 `0c24633 4af34d8` 相同 = 20 文件 +839/−70（无 #42/#46 文件）；`git merge-base --is-ancestor
  0c24633 4af34d8` 成立，merge 父母 `2a50b79`+`0c24633`，全树无冲突标记；S3c 独有 7 个文件
  （screen 三件 + `CombatBackpackMenu`/`Network`/`GameTest` + `docs/COMBAT-BACKPACK-S3C.md`）在
  `2a50b79`↔`4af34d8` 之间无差异 → 重放无丢失；`fabric.mod.json` 同时保留 `SliceGameTest` 与
  `CombatBackpackGameTest`，lang 纯新增；`G2xmc.java` 仅两处 hunk（v1 三注册+三接收器 →
  `CombatBackpackMenu.init()`+`CombatBackpackNetwork.init()`），其余四个接收器原样保留；
  注册↔接收器一一对应（v2 Open/Eat 注册 + JOIN 内 pilot 接收器；`CombatEatProgressPayload` 在
  `G2xmc:90` 注册 + 客户端 `G2xmcClient:103` 接收），v1 三包全仓仅 `CombatEatCodecTest` 引用；
  `CombatLifecycle` 单行 `close(player, reason != DISCONNECT)`；`open` 守卫 `!Downed` →
  `!ActionGate.canAct`（alive && !downed，收紧）+ 已开菜单拒绝。CI 5/5、`head_sha` 全为 `4af34d8`：
  255 `PASSED`（build 49082259617）、`All 185 required tests passed`（gametest 49082259540）、
  CodeQL 49082259537、python-tools。评论 7668499850。

- **#53 `701357f` 代码核对（文档-only，2026-12-13）**：diff 仅 2 文件（+6/−7，三方 diff
  `0c24633...701357f` 同）；必读 1–5 连续且“先读 1–3”与列表一致，5 个目标文件在 head 全部存在；
  `handoffs/security/HANDOFF.md` 的 `../../.commandcode/agents/g2-security.md` 解析正确且目标存在；
  `git grep "handoffs/agents/g2-security" 701357f` 无匹配，剩 3 处引用均指向 `.commandcode/`；
  授权/硬性边界/工作方式/SECURITY.md 私报口径未改。CI 5/5 全部 `head_sha=701357f`；
  `Analyze Java` 首次失败 = CodeQL run `49079700826` attempt 1 的 `Could not resolve gson:2.14.0 /
  asm:9.10.1`（依赖解析），attempt 2 重跑通过，无代码改动。评论 7668400233。
- **#47 T1–T8**（整栈 S3a/b/S3c）：入口/改键/鼠标键、只读、进食与返回容器、关闭重开、
  生命周期、伪造请求、布局语言、与 #46 交互。评论 7657308253。
- **#46 清单 v4**（A/B/C/D/E，历史）与**合并后 R1–R7**：死亡屏/死亡门控、双人扶起、
  断线/重生、四变种、苦力怕三态、命令/按键口径、非倒地 AI 回归。评论 7658702126。
- **#42 S3-1..12**（v4）：会话、进食、取消、开始资格、防重、格式、死亡/断线/切维度；
  S3-13 进度包在 S3c 前 NOT RUN。评论 7652792383 / 7656003859。
- **#35 V-1..V-7**：V-1 PASS；V-2 时辰图、V-3 武器栏、V-4 624 裁切、V-5 T 键、V-6 DeathScreen/S2
  已由 #44 修复并有部分实机 PASS；剩余 NOT RUN：非主世界时辰、624 GUI3/自动、F1 退出后重开、V-7 参考帧矩阵。
- #34 按 `tools/camp-acceptance.ps1` / `camp_acceptance.py` 与测试组 P0 口径复跑。
- 测试组约束：隔离 worktree + SHA；独立客户端/端口/存档；只回环控制；只回收本轮进程；
  不打开玩家付费入口；没有证据不写 PASS。

### 已发布成果（供其它子代理引用）

| 对象 | 内容 | 链接 |
| --- | --- | --- |
| #67 | `a4e9bd3` D91 槽位写计数**增量**复核：**APPROVE**（D87；增量 3 文件 +233/−30、单提交父=8255ae3、两点/三点一致；`pickSlot` TAIL 落在真正被写的两个槽且保留 per-slot 对照、`setSelectedSlot` 只改字段、可达 `tryPickItem:738→746`；`add(-1,damaged)` 的 `getFreeSlot()` 在 HEAD 与方法体必然同槽、满包 -1 被 `bumped()` 过滤、`isEmpty()` 早退正确、非受损分支不记是对的、`isDamaged()` 同对象同调用；新 GameTest 受损那条双面（`version(1)==1`+`version(0)` 不变）、`pickSlot` 那条单面；D91 逐注入点 + 明写"10 点 ≠ 全路径关闭" + 残余 5 条；`DecisionsIndexTest` 6/6 未削弱、下一号 D94；CI 5/5 全在 `a4e9bd3` 304/221；反向验证 3 条对到 `SliceGameTest.java:5663/5709/5712`；commit subject BOM 不阻断；P3×3；实机 M-1..M-8 NOT RUN） | https://github.com/SweetDumplingPorridge/g2xmc/pull/67#issuecomment-7677646621 |
| #67 | `8255ae3` D91 首轮复核：**APPROVE**（D87；8 文件 +716/−14、10 个注入点 vs `Inventory` 写入口逐条核对、per-slot 对照齐备、`ServerPlayer` 门控与 common mixin 配置理由成立、CI 5/5 全在 `8255ae3` 304/219；P3×7 中两条为事实错误（`pickSlot` HEAD、`add(-1,damaged)` 不记账）→ 由 `a4e9bd3` 闭合；实机 M-1..M-6 NOT RUN） | https://github.com/SweetDumplingPorridge/g2xmc/pull/67#issuecomment-7677237767 |
| #65 | `1901ba7` S4-4b-1 配件网络意图复核：**APPROVE**（D87；11 文件 +1317/−5、merge-base=base 且两点/三点一致、无夹带/版本/依赖/客户端代码；包固定 4/3 字节无集合字符串（`PacketBounds` 不必需）、截断/255/未知 code 全拒、`AttachmentSlot` 显式线码不影响持久化；服务端全自解析 + `valid()` 双空间上界；门控=属性 AND `commands/gamemaster`（`ServerPlayer:1874`）fail-closed；`Channel.ATTACHMENT` 独立桶 4/窗口并沿用断线/停服清理；`Outcome`↔`Reply` 10 项穷尽含 `MODIFIED_ATTACHMENT`、静默三类被单测钉住；LOADOUT `.copy()` + `finish()` 唯一写回点、与 `WeaponSlots:200/233` 同写法；D93 锚点↔标题一致、`DecisionsIndexTest` 6/6、D91 仍空、下一个 D94；CI 5/5 全在 `1901ba7` 292/214；反向验证 3 条逐字对应；`b4a0d1a` 中间提交不编译按 P3 不阻断；P3×5；实机 L-1..L-8 全 NOT RUN，UI/获取/客户端发包 DEFERRED） | https://github.com/SweetDumplingPorridge/g2xmc/pull/65#issuecomment-7676487378 |
| #64 | `c9269e2` S4-4a 修订一（拒绝非默认组件配件）复核：**APPROVE**（D87；7 文件 +324/−25、夹带检查只动程序组 handoff、`isSameItemSameComponents`+`PatchedDataComponentMap#equals` 逐行核对含「忽略 count」、守卫在 set/shrink 之前、默认栈路径与 main 逐行相同、`Outcome` 唯一 switch 已穷尽、4 条 GameTest 真 `ServerPlayer`+`ItemStack` 且真断言数量/原栈/枪上无配件、反向验证 2 条逐字对应、D92 修订一索引一致且 D93 未占、CI 5/5 全在 `c9269e2` 278/204；P3×6；实机全 NOT RUN，完整组件保留 DEFERRED） | https://github.com/SweetDumplingPorridge/g2xmc/pull/64#issuecomment-7675387875 |
| #61 | `fd1c1d5` S4-4a 物品+服务端安装/卸下复核：**APPROVE**（D87；15 文件 +911/−1；id 与 `Attachments` 同源无第二张表、6 处资源同名 + 贴图实测 16×16、`install/remove` 校验顺序与 9 个 `Outcome` 核对、`isGun`=GunItem 与 D89 空组件语义一致、`/g2` admin+debug 双门控、GameTest 真实 `ServerPlayer`+`ItemStack` 且已登记、无 MCTest/版本/依赖/夹带；CI 5/5 全在新 head 278/200；反向验证抽查 5 条逐字对应；**D92 在 docs 分支且该分支无 PR**；实机 R-1..R-7 NOT RUN） | https://github.com/SweetDumplingPorridge/g2xmc/pull/61#issuecomment-7673788169 |
| #60 | `2d56388` agent 定义披露边界复核：**APPROVE**（纯文档/策略修正，2 文件 +21/−16；front matter 未触及、`../../SECURITY.md#publishing-findings` 锚点在 head 成立、措辞与 D88 决策 1/2 + SECURITY.md + AGENTS.md §9 一致；"纯中间过程不发布/不把未发布写成已发布"未削弱；无夹带；P3×3；未验证 Command Code 加载） | https://github.com/SweetDumplingPorridge/g2xmc/pull/60#issuecomment-7673012353 |
| #57 | `f437683` #55 数字键复核：**APPROVE**（D87；8 文件 +234/−5、26.2 行号/签名逐点核对、drain 只碰 `keyHotbarSlots`、真值表含创造/旁观/未知模式豁免、未拦 `setSelectedSlot`、纠正包 GameTest 带控制组、CI 5/5 全在新 head 275/190；**诚实缺口：drain 行无自动覆盖**；实机 C1–C10 NOT RUN；D90 在 docs 分支） | https://github.com/SweetDumplingPorridge/g2xmc/pull/57#issuecomment-7670069799 |
| #56 | `968e589` S4 配件增量复核：**APPROVE**（空附件逐位等旧值、消音器只走 `NoiseBus`、瞄具只收 ADS、codec/组件完整、CI 5/5 全在新 head 269/189、反向验证 5 条映射 + 2 条数值对账；P3：stream codec 未校验、接线只由 GameTest 覆盖、弃用 API；实机/多人 NOT RUN） | https://github.com/SweetDumplingPorridge/g2xmc/pull/56#issuecomment-7669395125 |
| #47 | `4af34d8` 同步增量复核：**APPROVE**（diff 只剩 S3c+D85/D86、v1 接收器已收敛、守卫收紧、CI 5/5 跑在新 head、T1–T8 NOT RUN） | https://github.com/SweetDumplingPorridge/g2xmc/pull/47#issuecomment-7668499850 |
| #53 | `701357f` 文档复核：**APPROVE**（必读编号/相对链接/无旧引用/边界未动；CI 5/5 全在新 head） | https://github.com/SweetDumplingPorridge/g2xmc/pull/53#issuecomment-7668400233 |
| #47 | 整栈 T1–T8 清单 + 鼠标键/合并顺序 | https://github.com/SweetDumplingPorridge/g2xmc/pull/47#issuecomment-7657308253 |
| #47 | 首轮 S3c-1..8 代码核对 | https://github.com/SweetDumplingPorridge/g2xmc/pull/47#issuecomment-7656184853 |
| #46 | 合并后 R1–R7 补验清单 | https://github.com/SweetDumplingPorridge/g2xmc/pull/46#issuecomment-7658702126 |
| #46 | 苦力怕引信复核 + 清单 v4 | https://github.com/SweetDumplingPorridge/g2xmc/pull/46#issuecomment-7657726192 |
| #46 | `removeAllGoals` 阻塞与收窄建议 | https://github.com/SweetDumplingPorridge/g2xmc/pull/46#issuecomment-7656958986 |
| #42 | `9d34c0b` 增量复核：**APPROVE**（冲突已解、CI 跑在新 head、实机 NOT RUN） | https://github.com/SweetDumplingPorridge/g2xmc/pull/42#issuecomment-7668100431 |
| #42 | `10c9b7a` 增量复核：BLOCK（合并冲突 + CI 重跑） | https://github.com/SweetDumplingPorridge/g2xmc/pull/42#issuecomment-7667844018 |
| #42 | 服务端调试清单 v4（S3-1..12） | https://github.com/SweetDumplingPorridge/g2xmc/pull/42#issuecomment-7652792383 |
| #42 | D84 进度包复核（S3-13 NOT RUN） | https://github.com/SweetDumplingPorridge/g2xmc/pull/42#issuecomment-7656003859 |
| #45 | downed 状态三项缺陷 issue | https://github.com/SweetDumplingPorridge/g2xmc/issues/45 |

## 4. 未验证 / 不能声称

- **#67 的实机项全部 NOT RUN**（清单 M-1..M-8 见评论 7677646621 §9）：
  M-1 进食正常；M-2 同槽移走/放回取消；M-3 其它格写入不取消；M-4 Q 丢弃取消；M-5 关背包/断线/
  重生清理；M-6 单人集成服 + 专服各一遍；**M-7（本轮修正 A）进食中选取方块（中键）取非进食槽物品
  不取消、取走进食槽则取消**；**M-8（本轮修正 B）带耐久损耗物品 `add(-1, damaged)` 进背包不取消、
  捡进进食槽所在空位则取消**。前提 `-Dg2xmc.combatBackpack=true` + OP，证据 `run/logs/latest.log`
  + 截图 + `sha.txt`。`304 / 221` 只算 CI 通过（headless 专用服务端 + mock 连接），不是实机 PASS。
  **不能声称真实客户端 / 专服 / 多人 / 单人集成服加载已验证**（`instanceof ServerPlayer` 之外那半
  只有真客户端能证明）；**不能声称普通玩家能进食**（入口仍未开）；**不能声称 D80「在所有写路径上」
  关闭**（10 个注入点 + 5 条残余，且 `pickSlot` 的行为级用例只覆盖假阳性一面，见 P3-1）。
- **#65 的实机项全部 NOT RUN**（清单 L-1..L-8 见评论 7676487378 §12）：
  L-1 未设置属性 + OP → 包被静默丢弃且枪/件不变；**L-2 属性开 + OP 的正路目前无触发手段
  （没有 UI/命令/客户端发包代码）→ BLOCKED，随 S4-4b-2 才可验**；L-3 背包枪+件安装与客户端即时可见/
  重连持久化；L-4 战斗武器槽写回与 HUD；L-5 卸下回裸枪基线/背包满不丢件；L-6 带改名配件被拒且件不耗；
  L-7 同窗口 5 连刷第 5 次静默；L-8 专服双人/跨维度/重连额度清理。
  `292 / 214` 只算 CI 通过（headless 专用服务端 + mock 连接），不是实机 PASS。
  **不能声称「玩家可以安装/卸下配件」**（无 UI、无获取途径、无客户端发包），也不能声称真实客户端/
  多人/画面/重连已验证。D93 的 DEFERRED 1–5 全部保持；D93 正文「落点」写 9 条 GameTest
  而实际 10 条（P3，随下次 docs 改动修）。
- **#64 的实机项全部 NOT RUN**：`/g2 attachment install` 的新 `MODIFIED_ATTACHMENT` 文案、
  带改名/`custom_data` 配件的真实拒绝手感、客户端是否立刻看到组件变化、重连持久化、
  专服双人无串扰。**完整组件保留是 DEFERRED**（D92 修订一 DEFERRED 1）——当前是「拒绝」，
  不是「保留」；不能声称玩家装/卸配件后组件不会丢，也不能声称「玩家可以安装/卸下配件」
  （仍无 UI、无 C2S、无获取途径）。`278 / 204` 只算 CI 通过（headless），不是实机 PASS。
  另：`SliceGameTest.transformedNecromorphVariantsDoNotTargetDownedPlayers` 在本分支偶发一次
  （立即复跑通过、不读配件代码），如实保留、不弱化断言。

- #61 的实机 R-1..R-7 全部 NOT RUN：入口门控（普通玩家 vs OP vs 未加 `-Dg2xmc.debugCommands=true`）、
  两件物品的图标/名称/16×16 像素与 `en_us`、装/卸的命令回执与只消耗一个、背包满不丢件、
  **客户端是否立刻看到枪栈组件变化（P3-4 的实机现象）与重连后持久化**、专服双人无串扰。
  `All 200 required tests passed` 只算 CI 通过（headless 专用服务端，无客户端屏幕/无真实连接）；
  **不能声称「玩家可以安装/卸下配件」**（无 UI、无 C2S、无获取途径），也不能声称渲染/听感/多人同步已验证。
  D92 未进 main 前，代码里 3 处 D92 引用是悬空的；D80/D91 仍是放开普通入口的硬门槛。

- #56 的 S4 实机项全部 NOT RUN：真实客户端听感（消音器是否"听起来"小）、枪口/瞄具画面、HUD 提示；
  多人/专服同步（只验过 `ItemStack` codec 往返）；S4-4 物品/获取/安装 UI **DEFERRED**（普通玩家入口未开）；
  非法值在真实存档与真实创造注入路径下的表现（P3-1）**NOT RUN**。
  269 单测只覆盖纯函数，效果**接线**由 4 条 headless GameTest 覆盖——都不等于实机通过。
  `runGameTest` 的 `All 189 required tests passed` 只算 CI 通过。
- #57 的实机 C1–C10 全部 NOT RUN：mixin 应用日志、战斗内 1–9 两 stance、退战恢复、创造/旁观豁免、
  滚轮回归、其它键位（E/Q/F）未受影响、多人互不影响、伪造请求被纠回、延迟下无「先闪过再纠正」。
  **尤其 C1 与 C2**：`MinecraftMixin` 的方法体（drain）没有任何自动化覆盖（无头服务端无 `Minecraft`
  实例、client mixin config 不加载），`All 190 required tests passed` 只证明服务端那半 + 注册/真值表。
  合并 ≠ 实机通过 ≠ 对玩家开放。
- #47 的 T1–T8 全部未实机（含鼠标绑定键、首按不闪原版、关闭重开、整栈交互）；
  `4af34d8` 只做了代码核对 + CI 5/5（255/185），**不证明**真实屏幕/握手/按键/鼠标关闭重开/
  D84 实机进度/真实传送门取消。解除 Draft 或放开普通入口前至少需 T1、T4 实机 + D80 收口。
- #46 的 R1–R7 未跑：变种目标、苦力怕自然膨胀/打火石/阈值瞬间、双人扶起、断线/重生、非倒地 AI 回归。
- #42（已于 `0c24633` 合入）的 S3-1..12 实机（服务端调试入口）、S3-13 进度包真实网络发送、
  S3c 玩家入口、真实屏幕、D80 槽位同 tick 缺口 —— 需在 main 上补验；
  无头 `All 183 required tests passed` / 255 单测只算“CI 通过”。
- #35 的剩余画面项（非主世界、GUI3/自动、F1 重开、V-7）。
- #34 的 #31 剩余闸门；#37 的工具链仍是 Draft。
- **#53**：未启动 Command Code 加载 `.commandcode/agents/g2-security.md`，未验证本机子代理注册/启动；
  相对链接只做静态路径核对，未在 GitHub 渲染页实际点击。CI 5/5 只说明文档改动没破坏构建/测试。
- **#60**：未启动 Command Code 加载 `.commandcode/agents/g2-reviewer.md` / `g2-test.md`，
  未验证子代理注册/启动与行为变化；`../../SECURITY.md#publishing-findings` 只在文件层面核对
  路径与标题锚点，未在 GitHub 渲染页点击；CI 5/5 只说明文档改动没破坏构建/测试。
  **合并 ≠ 生效**：需要 owner 合并后重新加载子代理，才谈得上新边界真的约束行为。
- `4af34d8`（`2a50b79` 之后的同步 merge）已审：APPROVE，见 §1/§3；剩余 P3 只是文档数字（177→185）。
- 合并后的功能不等于对玩家开放（D87）。

## 5. 下一步

见 `handoffs/review-todo.md`；长期路线见 `handoffs/review-plan.md`。

## 6. 硬性规则

- 不 merge、不 push main、不 force-push、不改已发布提交信息、不改产品代码/其它组 worktree。
- 不把 MCTest 放进 jar/POM；不暴露 25599/25565；不打开玩家付费入口来通过测试；
  不削弱/跳过 `DecisionsIndexTest` 或任何既有测试。
- 不启动用户真实 Minecraft；只用 `runClient`/`runServer`/`runGameTest`。
- 不提交 `run/`、`build/`、`.gradle/`、`.dev-sources/`、`logs/`、崩溃报告、存档、密钥。
- 不擅自升级 MC/Fabric/Loader/Loom/Gradle/JDK，不加第三方库。

## 7. 环境与命令

- JDK 25：由操作者设置 `JAVA_HOME` 指向本机 JDK 25；文档不写死安装路径。
- 网络：需要代理时由操作者自行设置 `HTTPS_PROXY`/`HTTP_PROXY`；Gradle 需要时加
  `-Dhttps.proxyHost=127.0.0.1 -Dhttps.proxyPort=12000 -Dhttp.proxyHost=127.0.0.1 -Dhttp.proxyPort=12000`。
- `shell_command` 在 Windows 下是 cmd；PowerShell 命令用 `powershell` 工具。
- 只读检查：
  ```powershell
  # 需要代理时由操作者先设置 HTTPS_PROXY / HTTP_PROXY（文档不写死主机与端口）
  gh pr view 47 --repo SweetDumplingPorridge/g2xmc --json state,isDraft,headRefOid,updatedAt
  gh pr checks 47 --repo SweetDumplingPorridge/g2xmc
  gh api repos/SweetDumplingPorridge/g2xmc/compare/<a>...<b>
  ```
- 26.2 API 以 `.dev-sources/minecraft/common|client` 或 `javap` 为准。已确认：
  `Minecraft` 无 `screen`，屏幕用 `Gui.screen()`；`TargetingConditions` 会调用 `targeter.canAttack`；
  `Mob.getTargetUnchecked()` 存在。
- 已知工具问题：本仓库用 `grep` 工具搜 `src` 可能返回 no matches，改用
  `Select-String -Path ... -Pattern ...`。
- 子代理定义在 `.commandcode/agents/g2-*.md`，**进仓库共享**：`.gitignore` 第 64–66 行是
  `.commandcode/*` + `!.commandcode/agents/` + `!.commandcode/agents/**`，
  即只有 `.commandcode/agents/` 例外会被跟踪，其余 `.commandcode/` 仍留本地。
  （2026-12-13 修正：此前“整目录被忽略、不进仓库”的说法已过时。）
  `handoffs/` 在本机 clone 里仍是未跟踪的工作区文件。

## 8. 工作纪律（避免打转）

- 先查新提交/评论；无变动写“本轮无新工作”并停。
- 每轮 2–3 个针对性调用；不要全仓扫描、不反复读同一文件。
- 只审增量；引用历史评论与本文件。
- 每轮只发一个 artifact；发完停。
- 开始重复同一论证时立即停下写“本轮结论”。
- 最终回复简短；细节放 PR 评论。
