# 程序组短期任务（program TODO）

> 只放可执行、可勾选的短期任务；完成即勾选并在 `HANDOFF.md` 更新 tip/证据。
> 每次开始工作先读 `HANDOFF.md` 和本文件，按顺序取最高优先级未完成项。

## 进行中

- [~] **#56 S4-1/S4-2/S4-3 复审**：Draft、本地审核 APPROVE，P3（`STREAM_CODEC` 无校验）已修；
      剩余是审核/owner 处置（不合并、不改 Draft）与 S4-4 的取舍。
- [~] **#47 T1–T8**：测试组在 main `cc19d72` 上实机（#42+#47+#46 已同栈），单独记录 SHA；
      不得用 185 项 GameTest 代替 T1–T8，也不得用 #42 的 183 计数。
- [ ] **#48 测试补强 `74b23e1`**：等待审核/owner 处置；已 CI 5/5、161 GameTest。
      若要求修改，只改 `SliceGameTest`，保持产品代码不变。
- [ ] **偶发：`SliceGameTest.skeletonKeepsItsBody`**（2026-12-13 复现一次）：共享关卡里
      skeleton 死亡后没转成 `NecromorphSkeleton`，报“conversion cap box”内 0 只，立即复跑通过。
      与 S4 无关；下次有人碰到时先确认是否转化被 cap/时序挡住，再决定是否加固，不要先弱化断言。

## 已完成（本轮）

- [x] **#56 P3 修复**：`WeaponAttachments.STREAM_CODEC` 加与 `CODEC` 等价的校验
      （共用 `rejection`；解码 `DecoderException`、编码 `IllegalStateException`）；
      `AttachmentCodecTest` +4 条（14 → 18），反向验证三条精确失败后恢复；
      `build` 273 单测 / `runGameTest` 189 全过；D89 与 PLAN §8.8 措辞改为准确表述。
- [x] **#42** 已 squash 合入 `0c24633`；255 单测 / 183 GameTest。
- [x] **#47** 已 squash 合入 `cc19d72`；255 单测 / 185 GameTest；审核 APPROVE（评论 7668499850）。
- [x] **#53** 云端文档 PR `701357f`：本地审核 APPROVE（评论 7668400233），等云端合并。

## 等待外部决定（程序组不擅自推进）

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

## 已完成（保留索引）

- [x] **D86 两步**：#42 合入 `0c24633`，#47 合入 `cc19d72`；255 单测 / 185 GameTest。
