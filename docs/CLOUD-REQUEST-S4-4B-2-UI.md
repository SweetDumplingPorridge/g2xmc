# 云端协作请求：S4-4b-2 配件安装 UI 与获取途径

> 状态：**请求（2026-12-14）**。S4 服务端切片已由本地程序组完成；本请求把
> **安装/卸下 UI、客户端发送路径与获取途径**交给云端工作组实现。本地审核组复核，
> 本地测试组做真实客户端验收，director 负责合并。
>
> 基线：`main = e237281`（产品代码 `5ab0d74`），319 单测 / 229 GameTest。

## 1. 已有接口（请复用，不要另造服务端规则）

- **服务端 API**：`src/main/java/dev/g2xmc/attachment/AttachmentInstall.java`
  - `install(player, gun, part[, slot])` / `remove(player, gun, slot)`
  - `Outcome`：`INSTALLED` / `REMOVED` / `NOT_A_GUN` / `EMPTY_ATTACHMENT` /
    `UNKNOWN_ATTACHMENT` / `WRONG_SLOT` / `SLOT_OCCUPIED` / `NO_ATTACHMENT` /
    `INVENTORY_FULL` / `MODIFIED_ATTACHMENT`
  - 安装消耗 1 个配件；卸下回背包，满了拒绝且不丢件；非默认组件（改名/额外数据）拒绝，
    原栈不动（D92 修订一）。
- **C2S 意图**：`src/main/java/dev/g2xmc/attachment/AttachmentNetwork.java`
  - `g2xmc:attachment_install_v1`：4 字节（`weaponSource`, `weaponSlot`, `partSlot`,
    `attachmentSlot`）；`g2xmc:attachment_remove_v1`：3 字节。
  - **只带位置**，服务端自己解析枪/配件栈；客户端不得传 `ItemStack`/组件/id 字符串（D93）。
  - 门控：`-Dg2xmc.attachments=true` **且** GAMEMASTER，fail-closed；
  - 限流：`RequestBudget.Channel.ATTACHMENT`，4 次/窗口；
  - 反馈：`AttachmentNetwork.Reply` 走现有 overlay，`DENIED`/`THROTTLED`/`MALFORMED` 静默。
- **物品/组件**：`g2xmc:suppressor` / `g2xmc:scope`（占位 16×16）；
  `G2Components.ATTACHMENTS` 持久化 + 网络 codec；`AttachmentSlot` 有显式 `code()/byCode()`。
- 相关决策：D89（数据/效果）、D92（S4-4a）、D93（C2S/服务端自解析）、D95（噪音目标侧）。

## 2. 请求范围

### S4-4b-2a：安装/卸下 UI + 客户端发送路径（优先）

- 提供一个客户端屏幕/面板：显示当前枪的 `MUZZLE` / `OPTIC` 槽、已装配件；
  列出背包中兼容的配件，支持安装/卸下；显示服务端 `Reply` 反馈。
- 键位与入口由云端决定，但请避开现有冲突（`E` 背包、`K` 天赋、`T` 聊天、`Q` 丢弃、
  `F` 副手、`X` 收枪、`1–9` 热键栏、`Z/C/H/V/R` 战斗键）。请在 PR 里写清最终键位。
- 客户端只发送 D93 的位置意图（复用现有 C2S 包；若必须扩包，固定长度 + 服务端自解析 +
  同样的门控/限流），**不得**信任客户端给的 `ItemStack` 或组件。
- 客户端代码放 `src/client/java`；渲染走 `GuiGraphics`/Blaze3D，不直接调 OpenGL。
- 普通玩家入口继续默认关闭；UI 先挂在现有 `-Dg2xmc.attachments=true` + GAMEMASTER 门控后。

### S4-4b-2b：获取途径（可第二个 PR）

- 配方 / 掉落 / 商店任一最小可玩路径，让玩家能获得 suppressor/scope；
- 不新增未授权原作素材；占位图标即可；
- 在玩家入口正式开放前，获取途径也应可被同一门控/开关关闭，或明确记录“开发期仅测试”。

## 3. 硬约束

- 服务端权威；不把 UI 选择当成已安装；所有结算走 `AttachmentInstall`。
- 不新增第三方库、不改 MC/Fabric/Loom/Gradle/JDK 版本、不擅自加 Mixin；
  26.2 API 以 `.dev-sources/minecraft` 或 `javap` 为准。
- 不复制原作像素/字体/权重；不把 MCTest 放进 jar/POM。
- 测试：codec/选择/门控/服务端路径用单测或 GameTest；真实客户端清单交本地测试组，
  GameTest/CI 不能写成实机 PASS。
- 不改本地程序/审核/测试/美术/安全组的 handoff；云端可在 PR 里写自己的设计/验收说明。

## 4. 验收要点

- 打开/关闭 UI 不改变服务端状态；未安装时显示空槽；安装/卸下后 UI 与服务端一致。
- 背包满、错槽、重复、非默认组件、无权限、超限流等反馈可见且不丢件。
- 伪造/越界 C2S 包被拒绝；普通权限无法触发安装；门控默认关闭。
- 真实客户端：键位不冲突、界面不裁切、语言正确、重开/切维度/死亡/倒地行为明确。
- PR 写清测试数、反向验证、未验证项；合并 ≠ 实机通过 ≠ 对玩家开放。

## 5. 协作方式

- 云端工作组在本 PR 回复：计划、最终键位、是否复用现有 C2S、预计拆几个 PR。
- 本地审核组复核代码与 CI；本地测试组在合并前后做真实客户端验收；
  director 按 D87 在无阻塞 + CI 绿时合并。
- 当前下一决策号：**D96**（请勿占用 D89/D92/D93/D94/D95）。
