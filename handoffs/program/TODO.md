# 程序组短期任务（program TODO）

> 只放可执行、可勾选的短期任务；完成即勾选并在 `HANDOFF.md` 更新 tip/证据。
> 每次开始工作先读 `HANDOFF.md` 和本文件，按顺序取最高优先级未完成项。

## 进行中

- [ ] **核对 PR #47 `4af34d8` 的 CI**：push 已触发 `build` / `gametest` / `Analyze Java` /
      `python-tools`，读取时全部 `in_progress`。本机 `gh` 的 GraphQL 端点 TLS 超时，
      用 REST（`api.github.com`）或让能联网的人确认全绿。
- [ ] **#48 测试补强 `74b23e1`**：等待审核/owner 处置；已 CI 5/5、161 GameTest。
      若要求修改，只改 `SliceGameTest`，保持产品代码不变。

## 等待外部决定（程序组不擅自推进）

- [ ] **#47 `4af34d8`**：Draft（程序组不改 Draft、不合并）。已并入 `origin/main` `0c24633`，
      `origin/main...HEAD` 只剩 S3c 的 20 文件（+839/−70）；255 单测 / 185 GameTest。
      等审核组按新 head 复审 + owner 决定合入时机；合入前确认 D80 处置与 T1–T8 证据。
- [ ] **#47 T1–T8**：测试组按 `4af34d8`（或更新 head）构建并记录精确 SHA。
      现在 #47 已通过 main 带上 #42 与 #46，不再需要额外叠加分支；但仍须单独构建、
      单独出记录，不得用 185 项 GameTest 代替 T1–T8，也不得用 #42 的 183 计数。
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

- [x] **D86 第一步**：#42 以 squash 合入 `main` `0c24633`；最终 255 单测 / 183 GameTest。
- [x] **D86 第二步**：`.wt/s3c` 普通 merge `origin/main` → `4af34d8`，diff 只剩 S3c；
      详见 `HANDOFF.md`「最近一次同步」。
