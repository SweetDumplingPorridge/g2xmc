# 程序组短期任务（program TODO）

> 只放可执行、可勾选的短期任务；完成即勾选并在 `HANDOFF.md` 更新 tip/证据。
> 每次开始工作先读 `HANDOFF.md` 和本文件，按顺序取最高优先级未完成项。

## 进行中

- [ ] **确认 PR #42 的 CI**：push `9d34c0b` 已触发 `pull_request` 工作流
      （build/gametest/codeql）；本机 `gh` 访问 `api.github.com` 为 TLS 超时，无法读取结果。
      需要能联网的人核对全绿后再请审核组复审。
- [ ] **#48 测试补强 `74b23e1`**：等待审核/owner 处置；已 CI 5/5、161 GameTest。
      若要求修改，只改 `SliceGameTest`，保持产品代码不变。

## 等待外部决定（程序组不擅自推进）

- [ ] **#42 `9d34c0b`**：Draft，255 单测 / 183 GameTest；已普通 merge main `4d7271c`，
      审核组指出的机械冲突（`DECISIONS.md`/`PROGRESS.md`）已解，详见 `HANDOFF.md`
      「最近一次同步」。等审核组复审 + owner 决定是否按 D87 合入；合入前确认 D80 缺口处置
      与 S3c 实机计划。
- [ ] **#47 `2a50b79`**：Draft，255 单测 / 177 GameTest，CI 5/5。D86：必须等 #42 先合；
      #42 已移到 `9d34c0b`，所以 #47 需要先重新同步该 tip（否则回到已解掉的文档冲突），
      确认 diff 只剩 S3c，再触发新 head CI。
- [ ] **#47 T8**：#42 现在已含 #46（merge `9d34c0b`），#47 重新同步后也会含 #46；
      测试组仍需单独构建并记录 SHA，不得用 177 项 GameTest 代替 T8。
- [ ] **D80 槽位同 tick**：补服务端槽位版本/修改拦截前，普通玩家入口保持关闭。
      先设计（Inventory 变更拦截 vs 单调 version），写 D89 后再实现。
- [ ] **#34 `154732b`**：等测试组按新 SHA 复跑；处理赠品/坏回执/双人闸门后再谈 Ready。

## 下一步开发（优先级顺序）

1. [ ] **S4-1 配件数据模型**：`AttachmentSlot`（muzzle/optic）、`WeaponAttachments` record、
       `G2Components.ATTACHMENTS` 持久化/网络 codec；空/缺省值必须与当前数值一致。
2. [ ] **S4-2 射击效果接入**：`WeaponActions.shoot` 读取配件——
      消音器只降 `NoiseBus` 噪音（不改伤害/命中），瞄具只收瞄准散布（不改腰射）；
      无配件时保持现有行为。
3. [ ] **S4-3 测试**：codec round-trip、无配件基线不变、消音器降噪、瞄具散布、
      非法组合拒绝；至少一条 GameTest，反向验证关键生效分支。
4. [ ] **S4-4 获取/UI 后置**：只在服务端数据和效果稳定后，再接物品/安装界面；
      不提前开放普通玩家入口。
5. [ ] **S5-1 噪音模型**：把 S4 消音器接到统一 `NoiseModel`，补事件级测试。

## 收尾 / 记录

- [ ] 每完成一项：更新 `HANDOFF.md` 的 PR 表与基线、`PROGRESS.md`（产品进度）、
      必要时 `DECISIONS.md`；PR 描述与实际 commit/test 数一致。
- [ ] 新决策编号从 **D89** 起；索引行与正文标题同时改。
- [ ] 不把未跑的实机项写成 PASS；写 `NOT RUN` / `BLOCKED` 并注明原因。
