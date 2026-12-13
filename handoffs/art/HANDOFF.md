# 美术组交接（art HANDOFF）

> 只由美术组维护。程序/审核/测试/安全组不改本文件，也不进美术组工作树。
> 长期方向见 `PLAN.md`，短期任务见 `TODO.md`，启动上下文见 `PROMPT.md`。
> 本文的 tip 与计数是**快照**：动手前用 `git log`、`gh pr view` 复核。

## 基线与开放 PR（快照 2026-12-12）

| PR | 分支 | tip | 状态 | 内容 |
| --- | --- | --- | --- | --- |
| #11 | `feat/icon-pipeline` | `fedf93a` | Draft / Open | 图标流水线、文本集合、HUD 解包与素材 |
| #35 | `feat/pixel-field-terminal-ui` | `5c21585` | Draft / Open | 像素战术仪表与避难所天赋终端（HUD 视觉） |
| #36 | `feat/art-tools-clean-handoff` | `d869d5c` | Draft / Open | 美术工具链与干净交接 |
| #37 | `feat/mctest-toolchain` | `094f9c7` | Draft / Open | MCTest 26.2 测试工具链（非美术） |

`main` 基线见共享 `HANDOFF.md`。美术组不改 `src/`，因此不持有产品代码 tip。

## 工作树

| 路径 | 分支 | 用途 |
| --- | --- | --- |
| `.wt/icon` | `feat/icon-pipeline` | 图标流水线、文本集合、HUD 解包（#11） |
| `.wt/visual-*` | — | #35 视觉工作树 |
| 主工作区 | — | 本组四文件与 `.commandcode/agents/g2-art.md` |

## #11 已交付（按 commit 顺序）

| commit | 内容 |
| --- | --- |
| `deff378` / `32fdae1` | pixy 图标流水线：`guides + palette`、4 候选、状态机可续跑 |
| `30f37d3` | 盲测图各自洗牌；强化件标记 5×5 成型、alpha 逐像素不变 |
| `3b5e3a6` | 模板化绘制：Mojang `create-item` 格式、102 模板、102/102 无损往返 |
| `f66e31f` | 按**轮廓**而非模板名分散；34 件 → 30 种轮廓 |
| `a970c84` | 语义选型（`semantics.py`）与手绘素材包（`artist_pack.zip`，768 KB） |
| `0dcc3a7` | 全量文本集合：22,474 条 pak 文本 + 既有解码，14 个 JSONL |
| `d1ebbb6` | UI 字符串：`UnrealLocres` 读 `Game.locres`，中文 6,095 / 英文 5,520 |
| `33203a0` | HUD Widget 结构：9 蓝图 / 425 Widget，锚点·offset·绝对矩形 |
| `fedf93a` | HUD 素材：6 角色剪影（256²）+ 12 时刻图标（64²），带 alpha |

产物位置（均在本机，`out/` 已 gitignore）：

- 图标流水线：`tools/icons/`（pixy、`engine16/`、`prompts/`、`review_sheets.py`）
- 模板库与语义选型：`tools/icons/engine16/{build_templates,paint,paint_items,semantics}.py`
- 文本集合：`tools/gameplay/decoded/g2_text_bundle/`（已入库）
- HUD 结构：`tools/gameplay/decoded/hud_out/`（已入库）
- HUD 素材：`tools/gameplay/decoded/hud_images/`（**不入库**，见 `HUD-IMAGES.md`）

## 结论性事实（可复用，不必重测）

- **pixy 在图片引导下完全忽略提示词**：1440/1441 输入除 prompt 外全同，输出 256 格逐格相同。
- **1247 必须 strength ≤0.6**：0.85 时 5 个 seed 全部画出橙红瓶塞，与 1248 无法区分。
- **engine16（SD1.5）不画方块**：单个 16px 块内平均 218 种颜色，块平均折格必然混色。
- **自由配色不可用**：无调色板时 16 张里 9 张全屏不透明、主色占比 0.01–0.03。
- **模板路线的上限是轮廓数**：`blade` 组 6 模板只有 1 种轮廓，组内必然复用。
- **UAssetAPI 对象引用是 1-based**：按 0-based 读，Widget 树只剩根节点。
- **设计分辨率 1920×1080**：由全屏 `RetainerBox` offsets `0,0,1920,1080` 确认。
- **`HUD_player_main` 是 Actor 蓝图**（3D Plane/HoloVfx），没有 UMG 布局。

## 未决 / 阻塞

1. **图标风格口径未定稿**：pixy / engine16 / 模板三方案并存，需 owner 决定是否分品类分派。
2. **模板复用未彻底解决**：34 件只用 30 种轮廓，且 4 件被塞进语义不符的形状。
3. **HUD 文案 key 对不上**：Widget 里 32 位 FText key 与已解包的 `Game.locres` key 不匹配。
4. **字体授权未确认**：`CORNERSTONE_Font` 状态未知；Barlow 为 OFL。均未复制文件。
5. **时刻图标无静态绑定**：`Image_time` 与 `Image_time_anim` 共用 `T_time_001`，切换在蓝图函数里。
6. 实机视觉验收不在美术组，由测试组执行、经审核组回传。

## 交接给下一轮

- 先读 `TODO.md` 的 P0，再决定是否继续 #35 第二批（护盾外框 + HUD 武器小图）。
- 若 owner 已定风格口径，先按口径收敛产线，不要继续并行铺三条路线。
- 任何新导出都要记 `pak 版本 + 源资源路径`；授权不明就只记不复制。
