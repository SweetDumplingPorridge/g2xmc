# 审核组短期任务（更新：2026-12-13，PR #67 轮）

> 状态：`[ ]` 待做 / `[~]` 进行中 / `[x]` 完成。每轮结束把完成的搬到 `review.md` 的“状态/证据”。

## 下一轮开始时（先做）

- [x] 查 heads/评论：本轮只审 **#67 增量 `8255ae3...a4e9bd3`**（base/main `8867214`，Draft，
  `MERGEABLE`/`CLEAN`）→ **APPROVE**，发评论 **7677646621**。
- [ ] 下一轮先查：`#67` 是否被 owner squash 合并（记录合并 SHA；PR 标题 merge，别用带 BOM 的
  commit subject）、`#65`（`1901ba7`）是否推新 head / 被合并、main 是否已过 `8867214`；
  S4-4b-2（UI/键位/客户端发包）是否开分支/PR；#47（`4af34d8`）、#34/#37/#35 有无变动。
  ```powershell
  # 需要代理时由操作者先设置 HTTPS_PROXY / HTTP_PROXY（文档不写死主机与端口）
  gh pr view 67 --repo SweetDumplingPorridge/g2xmc --json state,headRefOid,baseRefOid,updatedAt
  gh pr view 65 --repo SweetDumplingPorridge/g2xmc --json state,headRefOid,updatedAt
  gh pr checks 67 --repo SweetDumplingPorridge/g2xmc
  gh api repos/SweetDumplingPorridge/g2xmc/compare/a4e9bd3...<new>
  ```
- [ ] 无新增量 → 写“本轮无新工作”，只更新本文件，不发评论。

## 未结事项（按优先级）

- [x] **#67（`a4e9bd3`）增量已复核 → APPROVE（D87 开发期）**，评论 7677646621。
  证据：`8255ae3...a4e9bd3` = 3 文件 +233/−30（`DECISIONS.md` 107、`SliceGameTest` +100、
  `InventoryMixin` 56），单提交、父 `8255ae3`、两点/三点一致；无夹带（无 gradle/wrapper/依赖/版本、
  无 `fabric.mod.json`/`src/client`/UI/网络/键位/`handoffs/`/MCTest；`CombatEating`/
  `CombatSlotVersions`/`CombatBackpack`/`mixins.json` 一行未动）。
  `pickSlot` TAIL：26.2 `Inventory:123-128` 两次裸 `items.set`、`setSelectedSlot:70-76` 只改字段 →
  TAIL 的 `selected` 是新选中槽，两个 bump 正好等于两次写；per-slot 对照保留；可达
  `ServerGamePacketListenerImpl:738 tryPickItem → :746 pickSlot`（`:702`/`:729`）。
  `add(-1,damaged)`：`:260-266` 直写、绕 `setItem`；HEAD 前只 `isEmpty()`、`getFreeSlot:101-109` 纯读
  → 同槽；满包 `-1` 被 `bumped()` 的 `slot<0` 过滤；非受损分支只 `setItem`/`grow` 故不记是对的；
  `isEmpty()` 早退消掉空栈幽灵账；`isDamaged()` 与方法体同对象同调用。
  新 2 条 GameTest：受损分支那条**双面**（`version(1)==1` + `version(0)` 不变 + 进食继续）、
  `pickSlot` 那条**单面**（只钉 HEAD 假阳性；删注入点仍绿 → P3）。
  D91 逐注入点 + 明写「10 点 ≠ 所有写路径关闭」+ 残余 5 条；索引锚点/日期未动，`DecisionsIndexTest` 6/6。
  CI 5/5 全在 `a4e9bd3`；build `PASSED=304 FAILED=0 SKIPPED=0`；gametest `All 221 required tests passed :)`。
  反向验证第 3–5 条对到 `SliceGameTest.java:5663/5709/5712`（head 源码实核）；第 1–2 条未重跑。
  P3：①`pickSlot` 用例只钉错误方向 ②`DECISIONS.md:2084`/`:2207` 仍写「D91 预留 D80」（上一轮 P3-6 未带掉）
  ③`normalClientEntryIsClosedByDefault` 格式。实机 M-1..M-8 全 NOT RUN。
- [x] **#67（`8255ae3`）首轮已复核 → APPROVE**，评论 7677237767。两条事实性 P3
  （`pickSlot` HEAD、`add(-1,damaged)` 不记账）已由 `a4e9bd3` 闭合，本项结案。
- [ ] **#67 合入后**：测试组在 main 上跑 M-1..M-8（评论 7677646621 §9），重点是
  **M-7 进食中选取方块（中键）不取消**、**M-8 带耐久损耗物品拾取进别的槽不取消 / 进进食槽空位要取消**；
  前提 `-Dg2xmc.combatBackpack=true` + OP；证据 `run/logs/latest.log` + 截图 + `sha.txt`；失败按严重度开 issue。
- [ ] **#67 的 P3 清理（不单独开 PR）**：`DECISIONS.md` 的 D92/D93 编号说明（`:2084`/`:2207`）
  改写「D91 已占用」；`pickSlot` 用例补 `version(5)`/`version(新 selected)` 递增 + `version(0)` 不变的断言；
  `normalClientEntryIsClosedByDefault` 拆行。由下一个动 `DECISIONS.md`/`SliceGameTest` 的 PR 带掉。
- [ ] **S4-4b-2 开工前的口径**：客户端发包只发位置、服务端继续自解析；UI 不得绕过
  `AttachmentNetwork#requestInstall`；放开普通玩家入口是新决定（D94 起）；D80/D91 已由 #67 收口但要等实机。
- [x] **#65（`1901ba7`）已复核 → APPROVE（D87 开发期）**，评论 7676487378。
  证据：增量 `087e4a0...1901ba7` = 11 文件 +1317/−5，4 提交（`c7e1ed5`/`b4a0d1a`/`e1c6e48`/`1901ba7`），
  `merge-base = 087e4a0` 且两点/三点 `--stat` 一致；夹带检查通过（无 gradle/wrapper/依赖/版本、
  无 `src/client`、无 UI/获取、无 `handoffs/`、无 MCTest，`fabric.mod.json` 只 +1 gametest entrypoint）。
  包固定 4/3 `unsigned byte`（无集合/字符串/ItemStack/id/组件，`PacketBounds` 不必需——它只 bound
  VarInt 集合计数与 `readUtf`）；截断抛 RuntimeException（3 例单测）、255×4 解码后必 malformed、
  未知 code → malformed 无回落；`AttachmentSlot.code()` 显式 0/1，持久化仍走 id + 穷尽 switch。
  服务端全自解析（LOADOUT `loadout.get`｜INVENTORY `getInventory().getItem`，配件恒为背包栈；
  上界 `WeaponLoadout.SIZE=4` / 26.2 `Inventory:30 =36`）；门控 = 属性（只认显式 `true`）AND
  `commands/gamemaster`（`ServerPlayer:1874` → `getProfilePermissions`，与 vanilla `Player:1842` 同判据），
  接收器第一行、先于查表/额度/回包；`Channel.ATTACHMENT` 独立桶 4/窗口，断线 `G2Events:80`、
  停服 `ServerState:58` 清理；`Outcome`(10)↔`Reply.of`(10) 穷尽含 `MODIFIED_ATTACHMENT`，
  `changed()`/`reported()` 把静默三类钉住；LOADOUT `.copy()` + `finish()` 唯一写回点
  （`loadout.with → CombatSyncPayload.send → broadcastChanges`），拒绝零副作用；写法与
  `WeaponSlots:200/233` 一致，S4-4a 的 `/g2 attachment` 未改。D93 锚点↔标题 slug 一致、
  `DecisionsIndexTest` 6/6、**D91 仍空**、下一个 **D94**。CI 5/5 全在 `1901ba7`；
  build `PASSED=292 FAILED=0 SKIPPED=0`（`AttachmentIntentCodecTest` 13 / `RequestBudgetTest` 10 /
  `DecisionsIndexTest` 6）；gametest `All 214 required tests passed`。反向验证 3 条逐字对应。
  `b4a0d1a` 实测 `Reply.of` 只 9 case 而 `Outcome` 已 10 值 → 中间提交单独不编译，`e1c6e48` 修，
  squash 合入 + head 绿 → **P3 不阻断**。P3：①D93「落点」写 9 条 GameTest，实际 10 条
  ②门控的「属性这一半」无端到端覆盖（属性开/关都断言 DENIED，因为 mock 玩家非 OP；改成只看
  gamemaster 仍全绿）③静默三类 lang key 无可见路径 + malformed/门控失败不吃额度也不限流
  ④`weaponAt` 不自判界、`Reply.of` 无直接单测 ⑤弃用 `makeMockServerPlayerInLevel()`（既有）。
  实机 L-1..L-8 全 NOT RUN。
- [ ] **#65 合入后**：测试组在 main 上跑 L-1..L-8（评论 7676487378 §12）；
  **L-2（属性开 + OP 的正路）目前无触发手段 → 记 BLOCKED**，随 S4-4b-2 的客户端发送一起验；
  证据 `run/logs/latest.log` + 截图 + `sha.txt`；失败按严重度开 issue。
- [ ] **D93 文档数字**：「落点」的「9 条 GameTest」应为 10 条（下一个动 `DECISIONS.md` 的 PR 带掉，
  不要为它单独开 PR，也不要削弱 `DecisionsIndexTest`）。
- [ ] **S4-4b-2 开工前的口径**（写给程序组，不由审核组实现）：先同步 main（`087e4a0` 之后）；
  客户端发包**必须**只发位置、服务端继续自解析；UI 不得绕过 `AttachmentNetwork#requestInstall`
  （否则丢掉门控/额度）；放开普通玩家入口是**新决定**（新号 D94 起），D80/D91 仍是硬门槛；
  给 L-2 留一条可触发的诊断路径（临时命令或 debug 门控键位）。
- [ ] **程序组记录**：`docs/20261213-s4-net-handoff`（`6521846`，基于 `087e4a0`）无 PR、不合并
  （PR #65 正文声明）；若日后要入 main 按 docs-only PR 单独审。
- [x] **#64（`c9269e2`）已复核 → APPROVE（D87 开发期）**，评论 7675387875。
  证据：增量 `39bcc65...c9269e2` = 7 文件 +324/−25（`9abfd02` 4 文件 +233/−1 含 D92、
  `20b4d79` 程序组 handoff ×3 +87/−24、`c9269e2` +4/−0）；夹带检查只动程序组自己的 handoff，
  无 gradle/wrapper/依赖/版本、无 `fabric.mod.json`、无 `src/client`、无 MCTest、未碰 `.wt/s4-net`。
  26.2：`ItemStack.java:637-643` 比 item+components（**忽略 count**）、`PatchedDataComponentMap#equals`
  `:223-225`（prototype+patch）、新栈 patch 空（`:22-24`）、`set` `:73-77` 会把「等于默认值」移出 patch；
  `install` 顺序 `:139-168`（守卫在 `set`/`shrink` 之前）、两条拒绝 `Result.refused`；
  默认栈路径与 main 逐行相同；`Outcome` 唯一 switch 在 `G2Commands:86-96` 已补 `:93`；
  4 条 GameTest 真 `ServerPlayer`+`ItemStack`（数量/名字/组件/枪上无配件/正例对照）；
  反向验证 2 条逐字对应；D92 修订一只追加 h3 + 改索引 status 格，`DecisionsIndexTest` 6/6，
  **D93 未占用**；CI 5/5 全在 `c9269e2` attempt 1，build 实测 278/0/0、gametest `All 204 required tests passed`。
  P3：①程序组 HANDOFF commit stat 写错 ②D92 索引行写 `39bcc65`（#61 squash 是 `edd6cac`）
  ③D92 修订一「保守边界」与 `set` 实际不符 ④守卫排在 `SLOT_OCCUPIED` 前 ⑤卸下测试用同一谓词自证
  ⑥新增 3 处弃用 API。实机全 NOT RUN。
- [ ] **#64 合入后**：测试组在 main 上补跑 #61 的 R-1..R-7，并新增一条「带改名的配件安装被拒、
  原栈不动、枪上无组件」（前提 `-Dg2xmc.debugCommands=true` + OP；证据 `run/logs/latest.log` + 截图 + `sha.txt`）。
- [x] **S4-4b-1 开工前的口径**（写给程序组，不由审核组实现）：先同步 main（`39bcc65` 之后）；
  C2S 处理器必须自己从服务端背包解析枪与配件（#61 P3-5）；把 `MODIFIED_ATTACHMENT` 纳入
  客户端可见的拒绝映射（现在只有 debug 门控的 `/g2` 回执）；补 `inventory.setChanged()`/
  `broadcastChanges()`（#61 P3-4）；D80/D91 仍是普通玩家入口硬门槛；**D93 预留给它**。
  → **已由 #65（`1901ba7`）逐条落实并复核**：自解析（`weaponAt`）、`MODIFIED_ATTACHMENT` 映射 +
  两种语言 + GameTest、写回后 `broadcastChanges()`、门控 fail-closed、D93 落地。本项结案。
- [ ] **完整组件保留（DEFERRED）**：把配件栈的 patch 连同 id 持久化 / 卸下回写原栈，
  需要新组件 + codec + 存档兼容 + 同步设计 —— 需新决策条目（**D94 起的空号**），不要塞进 D92 修订一。
- [x] **#61 的 D92 收口**已随 #62（`42ab068`）入 main，索引行锚点与正文一致，本项结案。
- [x] **#61 的 P3-3**（`roomFor` 并入同款未满堆无覆盖）由 #64 的
  `unmountingMergesIntoAnExistingPartialPile` 补上，本项结案。

- [x] **#61（`fd1c1d5`）已复核 → APPROVE（D87 开发期）**，评论 7673788169；
  **已 squash 合入 main `edd6cac`**（main 现为 `39bcc65`）。证据：增量 `0a387cb...fd1c1d5`
  = 15 文件 +911/−1，全在 S4-4a 范围；无 gradle/wrapper/依赖/版本、
  无 `src/client`、无 UI/C2S/配方、无 `handoffs/`、无 MCTest；物品 id 取自 `Attachments.*.id().getPath()`
  （`G2Items:85-88`）无第二张表；6 处资源同名 + 两张 PNG 实测 16×16；`install`/`remove` 校验顺序与
  9 个 `Outcome` 逐条核对（含「所有校验后才 set+shrink(1)」「背包满枪上不动」「先进包后清槽」）、
  26.2 `Inventory.java:30/35`；`isGun`=GunItem（`G2Items:187-193`）与 D89 空组件语义一致；
  `/g2 attachment` 挂 `G2Permissions::debug`=admin+debugEnabled；GameTest 10 条真实 ServerPlayer+
  ItemStack 且已在 `fabric.mod.json` 登记；CI 5/5 `head_sha` 去重唯一 `fd1c1d5`、
  build `PASSED=278 FAILED=0 SKIPPED=0`、gametest `All 200 required tests passed :)`；
  反向验证抽查 5 条（#1/#2/#3/#6/#8）逐字对应。P3：①**D92 不在本 PR 且 docs 分支无 PR**
  （→ 已由 #62 `42ab068` 入 main，结案）②`debugEnabled()` 默认 `false`（注释写 on-by-default，
  main 既有漂移）③`roomFor` 的「并入同款未满堆」分支无覆盖（→ 已由 #64 补测，结案）
  ④无 `setChanged`/`broadcastChanges` 同步（仍未处理，见 S4-4b-1 口径）
  ⑤API 信任传入栈 ⑥`makeMockServerPlayerInLevel()` 弃用。实机 R-1..R-7 全 NOT RUN
  （合入后归测试组，见上「#64 合入后」一条）。

- [x] **#57（`f437683`）已复核 → APPROVE（D87 开发期）**，评论 7670069799；**已合入 main `563f3f8`**。
  证据：增量 `b3c53dc...f437683` = 8 文件 +234/−5；无 gradle/wrapper/依赖/版本、`fabric.mod.json` 未改、
  无 MCTest；`handleSetCarriedItem` 拒绝是 main 既有。26.2 核对 `Minecraft:1950` `private void
  handleKeybinds()`（唯一调用点 `:1871`，`:1869` 要求无 screen/overlay）、`:1969-1981`→`:1976
  setSelectedSlot(i)`、`Options:666`、`KeyMapping:113`；`keyHotbarSlots` 的 `consumeClick` 消费者只有
  `Minecraft:1972` → drain 不吞 E/Q/F/滚轮。真值表 `managed && !allowsHotbarSwitch(stance)`
  （两战斗 stance 拒；NORMAL/创造/旁观/`gameMode()==null` 放行）；未拦 `Inventory#setSelectedSlot`
  （`LocalPlayerMixin` diff 只有 javadoc）。GameTest 有 out-of-combat 控制组 + 战斗内槽位不动 +
  `drainOutbound` 必须出现 `ClientboundSetHeldSlotPacket(slot=3)`（vanilla `ServerGamePacketListenerImpl:
  1453-1465` 从不回包）。CI 5/5 `head_sha` 全为 `f437683`：build 275 `PASSED`/0 FAILED/0 SKIPPED、
  gametest `All 190 required tests passed`；反向验证 3 条映射到精确断言、**第 4 项诚实缺口成立**
  （删 drain 行无红测）。实机 C1–C10 全 NOT RUN。
- [ ] **#60 合并后**：记录合并 SHA；确认 owner 侧重新加载子代理（`g2-reviewer`/`g2-test`）才算生效；
  未加载前不要把新边界当成既有行为。（#60 复核结论见 `review.md` §1/§3，评论 7673012353。）
- [ ] **#57 合入前/后**：D90 正文+索引行已随 #58 入 main，无需再单独审；仍需确认代码与 D90 一起生效。
- [ ] **#57 实机 C1–C10**（测试组，合并后 main）：C1 mixin 应用日志（`defaultRequire:1`，解析失败会崩启动）、
  C2/C3 战斗内 1–9 两 stance、C4 退战恢复、C5 创造/旁观豁免（含 C+数字存/取）、C6 滚轮回归、
  C7 E/Q/F/T/鼠标键未被吞、C8 专服双人互不影响 + 重连、C9 伪造 set-carried-item 被纠回且服务端日志无
  `tried to set an invalid carried item`、C10 ~200ms 延迟下无「先闪过再纠正」。
  证据：`run/logs/latest.log` + 截图 + `sha.txt`；失败按严重度开 issue。
- [x] **#56（`968e589`）已复核 → APPROVE（D87 开发期）**，评论 7669395125；**已合入 main `b3c53dc`**。
  证据：增量 `3784a00...968e589` = 12 文件 +814/−6 / 4 提交；无 gradle/版本/依赖、无 `src/client`、
  无 MCTest 进 jar；空附件逐位等旧值（`mc.noise()*1.0`、`AimState:139` 只缩放 `spreadAdsDegrees()`、
  `raise==0 → hip` 精确）；`Hitscan` 未改、`noise` 唯一消费者 `NoiseBus.emit`；
  `Hitscan.fire` 产品代码只有 `WeaponActions:98` 一个调用点（无绕过路径）；
  持久化 codec `.validate(checked)` + `with()` 抛异常 + `multiplier()` 忽略错槽；
  `G2Components.ATTACHMENTS` 双 codec；`fabric.mod.json` 只加 `AttachmentGameTest`；
  D89 正文+索引同轮、`DecisionsIndexTest` 未动；`PLAN.md` §8.8 与实现一致；
  数值对账 `11.2 / 3.92 / 0.63°`；CI 5/5 全在 `968e589`（269 `PASSED` 含 14 条 codec 测试、
  `All 189 required tests passed`）；反向验证 5 条映射到断言 + 2 条数值对账。
  未结：实机听感/画面、多人同步、S4-4 全 NOT RUN/DEFERRED。
  **P3-1 `STREAM_CODEC` 无 `.validate`（D89「网络包也进不来」偏强）→ 必须在 S4-4 或放开创造/多人前处理。**
- [x] **#53（`701357f`）已复核 → APPROVE**，评论 7668400233（文档-only）。
  证据：diff 仅 `.commandcode/agents/g2-security.md`(+5/−6) 与 `handoffs/security/HANDOFF.md`(+1/−1)，
  三方 diff `0c24633...701357f` 同；必读编号 1–5 连续、“先读 1–3”一致、5 个目标文件在 head 存在；
  `../../.commandcode/agents/g2-security.md` 解析正确；全仓无 `handoffs/agents/g2-security.md` 残留；
  授权/硬性边界/工作方式/SECURITY.md 私报口径未改；CI 5/5 全部 `head_sha=701357f`
  （`Analyze Java` attempt 1 = gson 2.14.0/asm 9.10.1 依赖解析失败，attempt 2 重跑通过）。
  → 审核侧结案；合并由 owner 执行，**未验证 Command Code 本机加载**。
- [ ] **#47（`4af34d8`）已复核 → APPROVE（D87，开发期合入）**，评论 7668499850。
  证据：`0c24633...4af34d8` 与两点 diff 均为 20 文件 +839/−70；main 是祖先、父母 `2a50b79`+`0c24633`、
  无冲突标记；S3c 独有文件在 `2a50b79`↔`4af34d8` 无差异（重放无丢失）；`fabric.mod.json` 保留
  `SliceGameTest`+新增 `CombatBackpackGameTest`；`G2xmc.java` v1 三注册+三接收器收敛为
  `CombatBackpackMenu.init()`+`CombatBackpackNetwork.init()`，注册↔接收器一一对应、v1 仅 codec 测试引用；
  `CombatLifecycle` 单行改动（#46 规则保留）；`open` 守卫收紧（`canAct`=alive&&!downed）；CI 5/5 全在
  `4af34d8`（255 单测 / `All 185 required tests passed`）。
  未结：T1–T8 全 NOT RUN；D80 开放；解除 Draft/放开普通入口前需 T1、T4 实机。
  P3：`docs/COMBAT-BACKPACK-S3C.md` 与 D86 正文仍写 177 GameTest；PR 正文 “Analyze in_progress” 过时。
- [ ] **#47 合入后**：owner 合并决定 → 记录合并 SHA；T1–T8 由测试组按 `docs/COMBAT-BACKPACK-S3C.md`
  在 main 上补验；失败按严重度开 issue（可复用 #38/#45）；不把合并写成实机通过、不放开普通玩家入口。
- [ ] **#42 合入后**（`0c24633`）：S3-1..12 / S3-13 / 真实屏幕实机补验归测试组；D80 仍是放开普通入口前的硬门槛；
  `HANDOFF.md` 第 18 行（#42=`10c9b7a`/175）待文档 owner 带掉。
- [ ] **#46 R1–R7（已合并，未实机）**：在 `0c24633` 或更新 main 上补验；失败开 issue（可复用 #45）。
- [ ] **#35 剩余视觉**：非主世界时辰、624 GUI3/自动、F1 退出后重开、V-7 参考帧矩阵。
- [ ] **#34**：测试组新 SHA 复跑；#31 剩余闸门。
- [ ] **#37**：工具链只在 dev/loopback，不进 jar/POM。

## 维护动作（每轮）

- [x] **成果默认发布到 GitHub 并把链接登记到 `review.md`**（本轮：#67 评论 7677646621 已登记）。
      例外：未披露漏洞/凭据/敏感证据走 `SECURITY.md` 的私报渠道，公开侧不贴细节、不要求链接。
- [x] 有新证据 → 更新 `handoffs/review.md` 第 1/3/4 节（本轮已加 #67 段、PR 表、已发布表、未验证段）。
- [ ] 有阶段变化 → 更新 `handoffs/review-plan.md`（本轮无阶段变化：仍是 S4-4b 主线 + 开发期 D87）。
- [x] 本文件勾掉已完成、追加下一轮项。

## 已知缺口 / 提醒

- **本机 clone 落后远端**：工作区 `HEAD = b86df7e`，但 `main = 8867214`（本轮 fetch 为
  `refs/tmp/main67`；#66 已把 `handoffs/*` 变成受跟踪文件，本地改动与 main 版本逐字节相同）。
  核对远端文件必须先 `git fetch origin` 再 `git show <sha>:path`；`git grep <sha> -- path` 也可直接查远端树。
  PR 分支可 `git fetch origin <branch>:refs/tmp/prXX` 后读 `refs/tmp/prXX:path`（本轮 #67 用此法）。
  直接读本地工作区副本会得出错误结论（本地 `SECURITY.md` 缺 Publishing findings 一节、`src/` 是旧树）。
- **读远端 UTF-8 的坑**：`gh api`/`gh api --jq` 走 PowerShell 管道会按 GBK 解码，
  中文可能吞掉相邻 ASCII（本轮实测把 `APPROVE` 显示成不匹配）。要核对正文就
  `cmd /c "gh api ... > file"` 落盘后用 `read_file` 读；发长中文评论用 `gh pr comment --body-file`。
- **`grep` 工具会静默返回 “No matches found”**（scratchpad 文件已实测），即使内容明明存在；
  改用 `read_file` 或 PowerShell `Select-String`。别把 “no matches” 当成 “不存在”。
- **`gh api` 输出中文经 PowerShell 管道会报 `ConvertFrom-Json` 无效 JSON**；要落盘就
  `cmd /c 'gh api ... --jq .body > file'`（按字节保留 UTF-8），或用 `--body-file` 发评论。
- `docs/TEST-GROUP.md` 不存在；测试组约定以 `handoffs/test.md` 为准。
- `.commandcode/agents/*.md` 是**进仓库**的（`.gitignore` 第 64–66 行 `.commandcode/*` +
  `!.commandcode/agents/`、`!.commandcode/agents/**`）；别再重复“子代理不进仓库”的旧说法。
- `grep` 工具搜 `src` 可能返回 no matches；用 `Select-String -Path ... -Pattern ...` 回退。
- 决策编号：D90 已随 #58 入 main；**D91 = #67（`CombatSlotVersions` + `Inventory` 钩子，正文+索引行在
  PR #67 的 `a4e9bd3`，随 squash 入 main）**；**D92 = #61 S4-4a（正文+索引行已随 #62 `42ab068` 入 main）**；
  **D92 修订一（拒绝非默认组件配件）已随 #64 入 main**，不占新号；**D93 = #65 S4-4b-1（随 `3108e57` 入 main）**。
  **新号从 D94 起**；`DECISIONS.md` 正文与索引行同时改。注意 D92/D93 的「编号说明」仍写着「D91 预留 D80」
  （`DECISIONS.md:2084`/`:2207`，与 `:2023` 矛盾），属 #67 的 P3，由下一个动该文件的 PR 带掉。
- 本机工具：`gh` 需在 **PowerShell** 里设置 `$env:HTTPS_PROXY='http://127.0.0.1:12000'` 才通
  （cmd 里 `set HTTPS_PROXY` 会报 `error connecting to http`；直连偶发 TLS handshake timeout）；
  cmd 里没有 `head`/`Select-String`，管道过滤一律走 `powershell -Command`。
- 26.2 事实：`Minecraft` 无 `screen`（用 `Gui.screen()`）；`TargetingConditions` 会调用 `canAttack`；
  `Mob.getTargetUnchecked()` 存在。
- 已合并 ≠ 已实机 ≠ 可对玩家开放（D87）。
