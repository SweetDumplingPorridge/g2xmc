# 美术组交接（art）— 已拆分

> **本文件已拆分为四个文件**，与程序组同构。新会话请直接读新目录，不要以本文件的快照为准：
>
> | 文件 | 用途 |
> | --- | --- |
> | [`art/HANDOFF.md`](art/HANDOFF.md) | 当前状态、PR tip、已交付、阻塞 |
> | [`art/PLAN.md`](art/PLAN.md) | 长期方向与不变量 |
> | [`art/TODO.md`](art/TODO.md) | 短期可勾选任务 |
> | [`art/PROMPT.md`](art/PROMPT.md) | 初始化上下文（可直接复制的启动消息） |
>
> 项目级子代理：`.commandcode/agents/g2-art.md`。
> 只由美术组维护；程序组不抢改美术组 worktree（`.wt/visual-*`、`.wt/icon` 等）。

---

## 历史内容（拆分前，保留不删）

### 当前

- **PR #35** `feat/pixel-field-terminal-ui`：像素战术仪表与避难所天赋终端；#39 已把其 HUD
  实现带入 main（D77/D78），但 #35 仍有独立视觉验收。
- **PR #36** 美术组干净交接；**PR #37** 是测试工具链，不是美术。
- 视觉验收由测试组按 #39 评论的 V-1..V-7 清单执行；美术组按 FAIL 帧调整，不改服务端规则。

### 已合并到 main 的 HUD 相关

- `FieldStatusInstrument`、`FieldWeaponStrip`、`FieldSkillDial`、`FieldHudArt`、`G2Hud`。
- #44（D82）调整了护盾轨/时辰图避让、窄屏阈值与右边距；改的是布局，不改美术授权素材。
- 时辰/头像素材：`src/main/resources/assets/g2xmc/textures/gui/hud/`；授权记录见
  `docs/COMBAT-UI-VISUAL-ACCEPTANCE.md`。

### 边界

- 不把未授权的原作素材、字体、整包或代码放进仓库。
- HUD 数值来自服务端快照；未收到资源包显示横杠（未知，不是 0）。
- 视觉实机结果由测试组经审核组回传。
