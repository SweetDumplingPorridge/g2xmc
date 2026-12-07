# 图标生成流水线（本机）

> 把「原图 + 自然语言描述」变成**原创** Minecraft 物品图标候选。
> 产出只用于挑选风格，**不直接替换游戏资产**；最终入库必须人工批准。
>
> 对应 Issue #9。取舍与理由见 `DECISIONS.md` D62（SDXL 路线）与 **D63（pixy 路线，现行）**。

## 0. 现状

| 项 | 状态 |
| --- | --- |
| 引擎 | **harryfrz/pixy**（MIT，约 40M 参数，原生 16×16，调色板受限） |
| 权重 | `D:\G2AI\pixy`（`pytorch/model.safetensors` 159.7 MB） |
| 文本编码器 | `openai/clip-vit-base-patch32`（首次运行自动拉取，需 `HF_ENDPOINT` 镜像） |
| 12 件试产 | ✅ 12/12 成功，单件 **0.6–1.4 s**，全量 1516 件约 **62 分钟** |
| 全量 | 未开跑，等你选风格 |

### 为什么从 SDXL 换成 pixy

先按常规把 SDXL + 像素 LoRA 跑通了，但它**在 16×16 上不可用**：

| 现象 | 实测 |
| --- | --- |
| 768 下模型画的是约 2 px 一块的精细像素画 | 等效约 **384 格**细节，是 16 格的 24 倍 |
| 任何降采样 | 都只会糊成一片（已扫过 9 组参数） |
| 512 下轮廓能保，但 8 GB 显存频繁换页 | 单件 130–310 s，偶发 >10 min |
| 换平涂 LoRA 提高 denoise | 丢轮廓；或画出「贴纸白边方块」 |

pixy 的差别是结构性的：**输出本身就是 16×16**，且每个像素只能取自你给的调色板
（最多 32 色，透明另算）。论文数据也支持这条路：**图片引导 95.7% 像素级正确**，
纯文生图只有 69.9% —— 而我们每件都有原图。

## 1. 一条命令

```bat
set HF_ENDPOINT=https://hf-mirror.com
D:\G2AI\ComfyUI_windows_portable\python_embeded\python.exe tools\icons\run_batch.py --dry-run
D:\G2AI\ComfyUI_windows_portable\python_embeded\python.exe tools\icons\run_batch.py --manifest trial
D:\G2AI\ComfyUI_windows_portable\python_embeded\python.exe tools\icons\run_batch.py --limit 20
D:\G2AI\ComfyUI_windows_portable\python_embeded\python.exe tools\icons\run_batch.py --ids 1,15,168
D:\G2AI\ComfyUI_windows_portable\python_embeded\python.exe tools\icons\run_batch.py
```

用便携包的 Python 是为了免装依赖（torch 2.14.1+cu130 / transformers 5.21 已在里面）。
系统 Python 不参与。

每件产出在 `tools\icons\out\pixy\<id>\`：

| 文件 | 内容 |
| --- | --- |
| `candidate_0..3.png` | 4 张原生 16×16 RGBA 候选 |
| `sheet.png` | 4 张并排 ×8 放大，便于肉眼比 |
| `palette.json` | 这件用的调色板（取自原图） |

状态与实测在 `out\pixy\state.json`。

## 2. 每件怎么喂给模型

| 输入 | 取值 |
| --- | --- |
| 调色板 | **原图自身的颜色**（中位切分，≤32 色） |
| 引导图 | 原图缩到 16×16，alpha 取自连通域主体分割 |
| 提示词 | `prompts/prompts.jsonl` 里该 id 的 `positive`（类别/材质/颜色/轮廓） |

用 SCALE 检查过：同一 id 的四张候选只差细节，轮廓与主色一致。

## 3. 提示词

```bat
python tools\icons\build_prompts.py          :: 1516 条 -> prompts/prompts.jsonl
```

- 键是**原版 ID**，不是显示名 —— 显示名会重名（「魔女的迷之药剂」出现 41 次）。
- 只放最少的非敏感字段；不传参考图、不传整表、不调外部 API。
- 模板确定性（`MATERIALS` / `COLOURS` 词表），无合适 skill 时的默认路径。

## 4. 首图与两路输入验证（SDXL 阶段，已完成）

同一 seed 四组对照，16×16 平均像素距离（0 = 相同）：

| 对照 | 变化 | 距离 |
| --- | --- | ---: |
| A vs B | 参考图相同、**提示词**换成无关内容 | 6.0 |
| A vs C | 提示词相同、**去掉参考图**（空灰板） | 24.1 |
| A vs D | 输入相同、denoise 0.62 → 0.78 | 14.1 |

两路都确实影响采样；参考图影响最大。pixy 沿用同样的双输入设计。

## 5. 状态键与续跑

```text
key = sha256(id, 图标资源名, 提示词, 模型标签, seed, n, steps, cfg)
```

- 键相同且 `done` → 跳过，**不覆盖已批准的图**；
- 参考图缺失 → 记 `missing-reference` 继续；
- 单件异常 → 记 `failed` + 摘要继续，不中断整批；
- 写入「临时文件 → rename」，不扫描、不删除输出目录以外的东西。

`--force` 才重跑已完成项。`state.json` 里同时记单件耗时、调色板大小、像素统计
（不透明确数 / 覆盖率 / 颜色数 / 透明边框）。

## 6. 两组单变量对照（审查要求，已跑）

| 对照 | 变量 | 结果 |
| --- | --- | --- |
| 1440 vs 1441 | **只换文字**（源 PNG 字节相同） | **0.0% 不同** —— 图片引导下文字被完全忽略 |
| 1247 vs 1248 | **只换参考图**（同一条提示词） | **90.2% 不同**，轮廓 IoU 0.65 |

结论：**控制力全在图上，文字没有可测影响**。所以「力量 vs 体格」这类同源物品
只能靠**模板符号**区分，不能指望提示词。

复现：

```bat
python tools\icons\review_sheets.py controls
```

产出 `out\controls\`（含 `report.json` 与并排图）。

## 7. 为什么需要模板符号：16 组同源图标

`icon_map.json` 里 1456 张源图标覆盖 1516 件物品，**60 次冲突全部在强化部件**
（16 组；4 个「通用」家族各 7 件、每个适用范围各 4 件）。pak 按「家族 + 适用范围」
存图，不按效果存，所以同组物品的引导图**字节相同**，pixy 必然输出相同结果。

处理方式（与模型原始结果分开标注）：

- **A** 忠实原色（模型原始输出）；
- **B** Minecraft 风格化（限色 + 材质暗色描边）；
- **C** 在 B 上叠一个模板符号（十字/方/三角/折线/横杠/双横/点），
  只用于同组物品，**明确是模板产物，不是模型输出**。

## 8. B 版的规则（不是黑边贴纸）

从本机 26.2 客户端 jar 抽了 15 张原版 16×16 图标做量化参照：

| 指标 | 原版实测 | 我们的 B 版 |
| --- | --- | --- |
| 颜色数 | 6–11 | 11–16 |
| 亮度跨度 | 63–231 | 155–215 |
| 近黑像素占比 | 多为 0%，个别 29–70% | 21–62% |

具体做法（`style.py`）：

1. 限色（≤16）：median-cut 到目标色数；
2. 亮度分档（4 档，55% 混合）：保留主材质的 2–4 档明暗，不压成纯色块；
3. 轻微提亮（gamma 0.82 + 下限 28）：原图是打光在黑底上的，中调比原版暗；
4. **描边用材质自身最暗色**（再压暗到 55%），只在轮廓与外界相接处画 1px，
   不套纯黑外圈；
5. 不加白边、渐变、抖动噪点。

## 9. 已知限制

- pixy 只会画**单个 16×16 物体**；不做场景、更大尺寸、动画或文字。
- 在偏离训练分布的调色板上会选错色（官方也这么写）。我们用的是原图调色板，风险较低。
- 涂装/袜子这类**大面积纯色**物品，候选往往就是一大块色，差异很小 —— 属正常。
- 关掉 `HF_ENDPOINT` 时 `transformers` 会去连 huggingface.co 并超时，务必设镜像。
- SDXL 那套（`comfyui/`、`start_comfyui.bat`、`first_image.py`、`postprocess.py`）保留作对照，
  但**不再是主路径**；它需要 9 GB 权重且慢两个数量级。

---

# 第二引擎：minecraft-item-16px（`engine16/`）

Issue #9 追加要求：并行试产 `yuuki14202028/minecraft-item-16px`。它是 **SD 1.5 UNet 全量
微调**（2.14 GB diffusers 快照，非 LoRA），训练数据是 36.9 万张 16×16 Minecraft 物品贴图
×16 最近邻放大。**先并行试产，不跑全量、不替换游戏资产、不删旧东西。**

## 10. 环境（与 pixy / ComfyUI 完全隔离）

| 项 | 值 |
| --- | --- |
| Python | **3.12.15**，`D:\G2AI\venv-mc16`（uv 建的独立 venv；系统 Python 3.13 不动） |
| torch | 2.9.0+cu128 |
| diffusers / transformers | 0.35.2 / 4.56.2（**版本是硬约束，见下**） |
| 权重 | `D:\G2AI\mc-item-16px`（unet 1639 MB + text_encoder 235 MB + vae 160 MB） |
| 安装脚本 | `D:\G2AI\install-mc16.bat`（uv pip，日志 `D:\G2AI\pip-mc16.log`） |

```bat
D:\G2AI\install-mc16.bat
D:\G2AI\venv-mc16\Scripts\python.exe tools\icons\engine16\check_env.py
D:\G2AI\venv-mc16\Scripts\python.exe tools\icons\engine16\smoke.py
D:\G2AI\venv-mc16\Scripts\python.exe tools\icons\engine16\trial16.py --seeds 7,21 --strengths 0.8,0.9
D:\G2AI\venv-mc16\Scripts\python.exe tools\icons\engine16\compare16.py --cross
```

## 11. 模型的硬规则（照模型卡，不是猜的）

1. **256×256 生成，再按 16×16 方块平均折成 16×16**。不要用最近邻/面积重采样代替折叠。
2. **透明是洋红 (255,0,255)**，折完再按容差 `tol=100` 键出（VAE 会把键色晕开）。
3. **negative prompt 必须留空**。训练有 10% caption dropout，空串才是无条件路径；
   非空 negative 会把模型推出自己的分布并注入噪声（模型卡实测：`usb drive` 在非空
   negative 下任何 CFG 都出不来）。
4. 推荐采样：256px / guidance 9.0 / 30 步 / DPM-Solver++。

## 12. 踩过的坑（每条都实际卡过）

| # | 坑 | 现象 | 修法 |
| --- | --- | --- | --- |
| 1 | `uv venv` 建的 venv **没有 pip** | `No module named pip` | 用 `uv pip install --python <venv>\Scripts\python.exe` |
| 2 | cmd 里 `&` 连接多条命令 | `set` 与变量在解析阶段就展开，命令根本没跑（日志 0 字节） | 写 `.bat` 再调用 |
| 3 | 管道接 `| more` | `more` 是交互分页器，进程挂在等按键，下载从未开始 | 重定向到日志文件 |
| 4 | diffusers 0.36 + transformers 4.57 | `module transformers has no attribute CLIPImageProcessorPil` | 降到 0.35.2 / 4.56.2 |
| 5 | 快照的 `model_index.json` 由 diffusers 0.39 生成 | 声明了 `CLIPImageProcessorPil`，老版本没有 | 把 `feature_extractor` 置 `[null, null]`（SD1.5 流程不用它） |
| 6 | 仓库只提供 `tokenizer.json` | 没有 `vocab.json` / `merges.txt`，`CLIPTokenizer` 报 `NoneType` 路径 | 从 `tokenizer.json` 里拆出 `model.vocab` / `model.merges` 写成两个文件 |
| 7 | 直接传 `CLIPTokenizerFast` 给 diffusers | `is of type ... but should be PreTrainedTokenizer` | diffusers 只认慢速类，必须重建 `CLIPTokenizer` |
| 8 | raw `CLIPTokenizer(...)` 的 `model_max_length` 是天文数字 | `OverflowError: cannot fit 'int' into an index-sized integer` | 显式 `tok.model_max_length = 77` |
| 9 | 缺 `protobuf` | transformers 导入期直接抛错 | 装 `protobuf==6.33.0` |
| 10 | **strength 0.5–0.7** | 草图细节被抹平：环退化成灰团、符号消失、药瓶变成灰环 | 用 **0.8–0.9**；1px 级别的草图细节一律放弃，改 2–3px 粗笔画 |
| 11 | 首轮草图用了 1px 弧线/单像素嵌片 | 16×16 下经 VAE 编解码后不可恢复 | 符号改成实心 4×4 对比块 |

## 13. 四件试产结果（seed 7/21 × strength 0.8/0.9 = 16 张）

单件热跑 **1.2–2.3 s**（fp16 / 4060 8 GB），懒加载约 10 s，显存峰值约 4 GB。

与 pixy 的对照（`out/compare/compare.png`，每件一行：草图 / pixy / engine16×2，
1× 浅底、1× 深底、8×）：

| 物品 | pixy | engine16 |
| --- | --- | --- |
| 1440 / 1441 | 灰块，中央符号几乎看不出 | **双环 + 中央嵌片清楚**，十字 vs 方块可区分 |
| 1247（敞口短颈瓶） | 白色瓶，瓶口读不出 | 红塞 + 绿液清楚，但**长成了圆瓶**，不够「敞口」 |
| 1248（软木塞圆瓶） | 最接近原版药水 | 好，但整体偏灰 |

**结论：不是二选一。** engine16 在**金属/结构件**上明显强于 pixy（形状可读、符号可辨），
pixy 在**药瓶这类曲线+高饱和液体**上更接近原版风格。是否混用两套引擎按品类分派，
需要你定。

## 14. 跨分类验证（避免只对药瓶/金属件有效）

用同样的草图管线补了 3 件不同材质：

| 物品 | 结果 |
| --- | --- |
| 771 西洋骑士头盔 | **好**：有面甲缝、金属高光 |
| 636 木指环 | 轮廓在，但模型加了一条斜线瑕疵；细结构仍偏弱 |
| 587 透明裤袜 | 内容正确但**接近纯黑**，深底上几乎看不见（不是失败，是材质本身暗） |

产出 `out/cross/`。

## 15. 未做 / 边界

- **未跑全量**，未替换任何游戏资产。
- 草图是本仓库现画的（`engine16/sketches.py`），**不含导出原图的任何像素**。
- 模型卡声明训练素材许可混杂（235 种 license，含 ARR），生成物需自行确认原创性；
  **权重与参考图不入库**，生成图只留本机。
- 显存约 8 GB 的卡上**不要同时**加载 pixy 与本引擎：两者会互相换页。
  用完必须 `Engine16.close()`（会 `empty_cache`）。

---

# 复审后的清理版（`engine16/clean16.py` + `final16.py`）

复审要求「对比最终稿，而不是只比透明是否合格」。以下是这一轮查到的根因、做法与验收。

## 16. 为什么 120–144 色：根因是模型不画方块

在原始 256px 输出上按 16px 网格统计（`out/smoke/raw256.png`）：

| 指标 | 实测 |
| --- | --- |
| 每个 16px 方块内的不同颜色数 | 平均 **218**，最高 251 |
| 方块内通道跨度 | 平均 **155** |
| 整图不同颜色 | 18281 |

结论：**模型不是在画 16×16 的平涂方块，而是画了一张平滑的类摄影图**。
模型卡说「只在 16px 网格上作画」在本机和这个提示词下不成立。所以按 16 折平均
必然把细节混成大量中间色 —— 这就是 86–144 色的来源，不是折格写错了。

## 17. 清理版做了什么（只做这四件）

| 步骤 | 参数 | 目的 |
| --- | --- | --- |
| 去洋红晕边 | 曼哈顿距离 **≤180** 且 `G<90` | 折格把键色和主体平均出粉边（实测 636 有两个 `(200,30,173)`，距离 167） |
| 材质限色 | 保留出现频率最高的 7 色 + 1 个高光簇 | 落到原版 6–11 色区间 |
| 局部高光 | 取亮度前 4% 的均值，只保留**一个**高光色 | 不产生渐变坡道 |
| 模板补符号 | 仅 1440/1441，中央 6×6 嵌片 | 模型保不住中央标记，由模板补回并**分开标注** |

**没有做**：整圈黑描边。复审两次强调「不要统一套黑边」。

限色后实测：**7–10 色**（原版 6–11），洋红残留 0，边框占用 0–6。

## 18. 1247 的瓶塞问题（复审第 2 点）

在 strength 0.85 下，**5 个 seed 全部**把 1247 画成橙红瓶塞短颈瓶，和 1248 几乎无法区分
—— 模型对「药瓶」有很强的**带塞**先验，草图压不住。

| strength | 顶部 4 行橙色像素 | 结果 |
| --- | --- | --- |
| 0.85 | 2–4（画出瓶塞） | 与 1248 混淆 |
| 0.60 | 2 | — |
| **0.55 / 0.45** | **0** | 敞口：浅边 + 深内口 |

所以**按件设 strength**（`sketches.STRENGTH`），1247 用 0.55，其余 0.85。
prompt 里也必须显式写 `no cork`。现在 1247 是敞口浅边+深内口、1248 是橙色软木塞，
1× 下可盲分。

## 19. 按类别记录（`out/final/pass_fail.json`）

| 类别 | 物品 | 原始色数 | 清理后 | alpha 占用 | 边框 | 判定 |
| --- | --- | --- | --- | --- | --- | --- |
| 瓶罐 | 1247 | 92–95 | **8** | 104 | 0 | 通过（敞口，无塞） |
| 瓶罐 | 1248 | 113–127 | **8** | 118–130 | 4–6 | 通过（软木塞） |
| 结构件 | 1440 | 101–135 | **9–10** | — | — | 通过（模板十字） |
| 结构件 | 1441 | 123–144 | **9–10** | — | — | 通过（模板方孔） |
| 装备 | 771 头盔 | 89–97 | **7–8** | — | — | 通过（面甲缝可读） |
| 装备 | 636 木环 | 60–86 | **7–8** | — | — | **失败**：模型自带一条斜线瑕疵，需手修 |
| 装备 | 587 袜 | 73–96 | **8** | — | — | 部分：深底可读，但仍偏暗 |

## 20. 复现

```bat
D:\G2AI\venv-mc16\Scripts\python.exe tools\icons\engine16\final16.py
```
产出 `out/final/final_sheet.png`（原始 / 清理 / pixy 8×，另加 1× 盲分对）、
`report.json`、`pass_fail.json`、以及每件每 seed 的 `_raw.png` / `_clean.png` / `_final.png`。

# 第二轮复审（盖章 alpha / 盲分 / 636·587 / 续跑状态）

## 21. 盖章不再改 alpha（第 2 条）

旧 `stamp_glyph` 把 6×6 嵌片整块置为不透明，在四张里填掉了 3 张原本透明的像素。
新实现**从不写 alpha**：嵌片与符号只在已不透明的像素上改颜色，落在孔洞上的符号格
直接跳过。用**已保存的** `*_clean.png` 复查，不跑模型：

```bat
D:\G2AI\venv-mc16\Scripts\python.exe tools\icons\engine16\check_stamp.py
```

实测复现了审查给的数字，且盖章前后 alpha 逐像素一致：

| 图 | 旧代码会填掉的透明像素 | alpha 差异 | 改色像素 |
| --- | --- | --- | --- |
| 1440 s7 | **4** | 0 | 32（跳过 1 个符号格） |
| 1440 s21 | **5** | 0 | 31 |
| 1441 s7 | **6** | 0 | 24 |
| 1441 s21 | 0 | 0 | 36 |

`final16.py` 里加了断言：alpha 一变就直接抛错，不会静悄悄出图。

## 22. 1247/1248 盲分图（第 1 条）

```bat
D:\G2AI\venv-mc16\Scripts\python.exe tools\icons\engine16\blind_sheet.py
```

`out/blind/blind_bottles.png`：两只瓶 × 两个 seed 共 4 格，**顺序打乱、图上无标签**，
四行分别是 1× 浅底、1× 深底、2× 浅底（GUI scale 2）、2× 深底。答案在**另一个文件**
`blind_bottles_key.json`，图本身保持盲。

## 23. 636 / 587 重做（第 3 条）

本机这一轮没有图像输入，所以 636 的挑选不能靠"看着顺眼"，改成一个可复查的结构评分：
`杂散像素（不在最大连通域）` 权重最高、`必须恰好一个 20px 以上的内孔`、`色数落在 4–8`。

```bat
D:\G2AI\venv-mc16\Scripts\python.exe tools\icons\engine16\fix_cross.py    :: 两件都做
D:\G2AI\venv-mc16\Scripts\python.exe tools\icons\engine16\fix_cross.py --items 587
```

| 物品 | 旧（被拒） | 新 | 依据 |
| --- | --- | --- | --- |
| 636 木环 | 67 色、顶部有一处脱离主体的小块 | **8 色**，单孔 44px，杂散 0 | seed 3 结构评分最高 |
| 587 袜 | 106 色、材质亮度 20–44（比深底槽的 55 还暗） | **10 色**，左侧 7 颗冷灰反光、3 档明暗、暗部仍占 93% | seed 3 |

两点要记下：

- 587 的第一版判据被"越暗离背景越远"骗了——近黑像素在数值上对比很大，观感上正是
  审查说的"太暗"。改成直接量**冷灰反光像素数 + 暗部内部明暗档数**，并且限死
  `色数 ≤ 10`，不然会靠整体提亮刷分。
- 第一版把暗部乘 0.82，结果凭空造出 16 色和亮度 2–4 的近黑。现在暗部只**复用精灵
  自己已有的最暗两个色调**，色数只增加反光那 2 个。

`fix_sheet.py` 出对照图与逐项测量（`out/cross_fix/fix_sheet.png`、`fix_report.json`）。

## 24. 续跑状态机（第 4 条）

四条一起改：

| 问题 | 现在 |
| --- | --- |
| 状态全局共用 | `state.json` 放在 `--out` 里面，换目录不可能继承 done |
| 输入键是资源名 | 键里放 **PNG 字节摘要**（`file_sha256`），同名改内容会重跑 |
| 跳过不看产物 | 跳过前逐个校验 `candidate_*.png`：存在、非空、能解码、16×16 |
| dry-run 也落盘 | `--dry-run` 不写任何文件，连 missing-reference 记录也不写 |

验收脚本（**不跑 GPU**，引擎与调色板都注入成桩）：

```bat
D:\G2AI\venv-mc16\Scripts\python.exe tools\icons\check_batch_state.py
```

14 项全过：两个临时输出目录互不继承、同名换内容后 key 变且重跑、缺图 dry-run 不落盘、
删掉一个 candidate 后 done 失效并重跑、重跑后产物恢复。

**顺带修掉一个真回归**：`b5b09aa` 把 `build_input.build()` 从 2 个返回值改成 3 个，
`review_sheets.py` 改了、`run_batch.py` 没改，所以已提交的批处理一跑就
`too many values to unpack`。这是真跑出来的，不是读出来的。

## 25. 跨品类抽样（第 3 条后半）

`out/pixy_cross/` 重跑 5 件不同类目（手部 / 主武器 / 涂装 / 绷带 / 药粉），
用改好的 `run_batch.py` 端到端跑通，再查底板：

```bat
D:\G2AI\venv-mc16\Scripts\python.exe tools\icons\engine16\audit_alpha.py tools\icons\out\pixy_cross tools\icons\out\review
```

28 张（5 件 × 4 候选 + 复审 4 件 × 2 版）**0 张命中底板**。判据三条，单看边框不够：
全 256 像素不透明、四边全满、四角不透明且颜色接近。

但**要照实说**：底板检查通过不等于轮廓过关。0001 重型战斗手铠的候选零左侧有一条
脱离主体的竖条和 1 个孤立像素，这是 pixy 在复杂装备轮廓上的失败模式。

**engine16 不能当批量引擎**：它每件都要一张手绘 16×16 草图，`sketches.py` 只有 7 件。
它适合"少量重点物件精修"，1516 件全量只能走 pixy。

## 26. 本轮复现命令

```bat
set HF_ENDPOINT=https://hf-mirror.com
set PY=D:\G2AI\venv-mc16\Scripts\python.exe

%PY% tools\icons\engine16\check_stamp.py      :: 盖章 alpha，不跑模型
%PY% tools\icons\engine16\blind_sheet.py      :: 1247/1248 盲分
%PY% tools\icons\engine16\fix_cross.py        :: 636/587（用 GPU，约 40 s）
%PY% tools\icons\engine16\fix_sheet.py
%PY% tools\icons\engine16\cross_sheet.py
%PY% tools\icons\check_batch_state.py         :: 续跑状态，不跑 GPU
%PY% tools\icons\engine16\audit_alpha.py tools\icons\out\pixy_cross
```

`dump16.py` 是这一轮的自检工具：把任意 16×16 渲染成文本网格（alpha 图 + 亮度图 +
调色板），没有图像输入时用它逐格看形状、孔洞和明暗。

```bat
%PY% tools\icons\engine16\dump16.py out\final\636_s7_clean.png --all
```

# 第三轮复审（36 件小批 / 直用判定）

## 27. 36 件的选样（可复现，不手挑）

```bat
%PY% tools\icons\engine16\select36.py
```

难例轴**从图标本身量**，不靠品类文字。第一版用槽位和共用类型描述选，结果 10 件都是
涂装（平涂色板）、"暗色"整槽命中——因为类型描述是按槽位共用的。现在按 16×16 主体掩码量：

| 轴 | 判据 | 选中 |
| --- | --- | --- |
| `parts` | 主体有 ≥2 个连通块且次块占比 ≥12% | 9 |
| `dark` | 主体平均亮度 < 90 | 8 |
| `complex` | 单块但外接框填充率 < 0.62 | 6 |
| `shared` | 与别的物品共用来源资源（强化件 16 组、同名件） | 6 |
| `plain` | 以上都不是，避免整批都是难例 | 7 |

分组配额 装备 18 / 消耗品 4 / 杂物 8 / 强化件 6，同类槽位上限 3（涂装 2），实际覆盖 17 个槽位。

## 28. 直用判定：对照原图轮廓，不用绝对阈值

```bat
%PY% tools\icons\engine16\classify36.py
%PY% tools\icons\engine16\report36.py
```

**"无底板"不是轮廓验收。** 第一版判据只查「单连通体 + 覆盖率合理」，结果 1122 铜戒指
拿到满分却是实心一块、没有内孔。现在每件都跟 `build_input` 生成的**原图 16×16 主体掩码**比：

| 指标 | 作用 |
| --- | --- |
| `iou` | 与原设轮廓的重合度（本批 144 张：min 0.49 / 中位 0.85 / max 1.00） |
| `outside` | 候选**落在原图轮廓之外**的像素数 |
| `holes` vs `ref_holes` | 原设是环、候选画成实心 → 需手修 |
| `comps` vs `ref_comps` | 部件数只查"比原设少"，不查"比原设多" |

`outside` 是我第二版的判据。前面试过"部件数 ±1"，但强化件原图本身就有 7 块，±1 会
把它们全放过去（28 件直用，明显过松）；而"小连通块一律算缺陷"又违反复审的警告
——小连通块可能是有效部件。`outside` 两头都不冤枉：多部件物件只要每块都落在原设位置上
就通过，多出来的那块会被抓住。

`check_outside.py` 把原图掩码和候选并排打出来，`X` 标出落在轮廓外的像素，便于复核。

结果（36 件）：

| 品类 | 总数 | 直用 | 需手修 | 不可用 |
| --- | ---: | ---: | ---: | ---: |
| 装备 | 18 | 5 | 13 | 0 |
| 消耗品 | 4 | 4 | 0 | 0 |
| 杂物 | 8 | 4 | 3 | 1 |
| 强化部件 | 6 | 6 | 0 | 0 |
| **合计** | **36** | **19** | **16** | **1** |

16 件需手修里 15 件是"有像素落在原设轮廓外"，1 件是部件数少于原设。抽验 150 流亡者匕首
（14 px 外溢，刀刃比原设宽约 1px，IoU 0.64）与 58 赤色拘束带（5 px 凸起，IoU 0.95），
都是真实可见的差异，不是判据误报。

**这些判定是机械可达性判定，不是视觉验收。** 直用只表示"这段脚本看不到缺陷"，
最终仍需实图确认。

## 29. 587 按复审配方重做

复审：亮边解决了完全看不见，但 1× 深底最扎眼的仍是一条直亮边；把亮边缩成短反光，
腰线或内侧腿缝留中间色，不要整体提亮。

现在 `readable_dark` 只做三件事：**2 像素**左上短反光、腰线一行中间色、两条内侧腿缝
中间色；中间色取自精灵自己的调色板（最接近亮度 70 的那一档），所以色数只增加反光那 2 个。
结果 10 色、暗部仍占 93%。

## 30. 1247 / 1248 最终稿

审查说可另挑"边沿更克制"的一张。`pick_bottle_final.py` 量的是外轮廓上的近白像素占比：

| 物品 | seed 7 | seed 21 | 结论 |
| --- | --- | --- | --- |
| 1247 | 38/38 = **100%** | 38/38 = **100%** | 挑不出来 |
| 1248 | 36/40 = 90% | 36/46 = **78%** | 选 seed 21 |

1247 两个种子的外轮廓**全是**近白玻璃，靠挑种子无法变克制。真要让浅白收敛成局部反光，
需要额外加一道玻璃工序，但那会让已通过的盲分图失效，所以没有擅自改。

## 31. 本轮复现命令

```bat
set HF_ENDPOINT=https://hf-mirror.com
set PY=D:\G2AI\venv-mc16\Scripts\python.exe

%PY% tools\icons\engine16\select36.py         :: 选样
%PY% tools\icons\run_batch.py --ids <36个ID> --out tools\icons\out\pixy_r36_v1
%PY% tools\icons\engine16\classify36.py       :: 直用/需手修/不可用
%PY% tools\icons\engine16\report36.py         :: 分品类统计与逐件依据
%PY% tools\icons\engine16\check_outside.py 150 58
%PY% tools\icons\engine16\pick_bottle_final.py
```

36 件批处理实测：**32.2 s**（含模型加载），单件 0.58–1.13 s，全部成功。

---

# 第四轮复审（统计口径修正 / 全候选分级 / 首批 10 件）

复审对第三轮提出三条修正。以下是每条的处理与实测。

## 32. 统计口径：两个像素数必须分开

复审：「"253 手修像素"应改成"最大连通块之外的像素"……不能拿来估工时」。

旧报告把 `opaque - largest` 叫作「手修像素」并用来估工时，两个方向都错：

- **多算**：本来就该分开的部件（两件式卡扣、盒与盖）被算成了要修的像素；
- **漏算**：与主体粘连的凸点确实要修，却因为属于最大块而不被计入。

现在 `classify36.measure` 同时产出两个数，报告里分列：

| 口径 | 含义 | 能不能估工时 |
| --- | --- | --- |
| `off_main` 块外像素 | 最大连通块之外的像素 | **不能**，含合法独立部件 |
| `outside` 超轮廓像素 | 超出**原设轮廓**的像素 | 可以，这才是真多余 |

实测两口径差异很大，正好证明不能混用：

| 品类 | 块外像素 | 超轮廓像素 |
| --- | ---: | ---: |
| 装备 | 40 | 155 |
| 消耗品 | 4 | 2 |
| 杂物 | 129 | 47 |
| 强化部件 | **80** | **4** |
| 合计 | 253 | 208 |

强化件是最典型的反例：块外 80 像素，超轮廓只有 4 —— 那 80 个几乎全是**卷轴本来就有的独立段落**。

## 33. `parts` 判据：改成次块

复审：「现在测的是最大块 ≥12%，不是报告写的次大块」。

确认属实，已改。`select36.metrics` 现在单独给 `second`，判据是
`comps >= 2 and second / opaque >= 0.12`。

**这条修正会让选样显著变化**（36 件里换掉 14 件），但那 14 件**没有已生成的候选**，
而本轮明确不重跑生成。所以：判据已修正并入库；已生成的 36 件**保持原样**，
用修正后的判据重新评级（而不是换样本）；旧选样备份在 `out/r36/ids36_prev.json`。

## 34. 每张候选都出机械分级

复审：「当前是先按分数选一张再评级……请展示每张的机械分级，再由人挑款」。

新增 `show_candidates.py`：36 件 × 4 张 = **144 张全部单独评级**，
色块标注判定，白点标出旧规则选中的那张。产物 `out/r36/candidates_all.png`
与 `candidates_all.json`。实测 **24 / 36** 件至少有一张过脚本门槛。

## 35. 首批 10 件（游戏内验收候选）

复审：「从现有图里选 8–12 件，给出 ID／候选号／是否要修，以及原尺寸明暗底」。

`pick_first_batch.py` 直接从已生成的候选里选，**不重跑生成**：

| ID | 候选 | 品类 | 判定 | IoU | 超轮廓 | 色数 |
| ---: | ---: | --- | --- | ---: | ---: | ---: |
| 763 | 3 | 消耗品 | 直用 | 0.93 | 1 | 16 |
| 908 | 1 | 杂物 | 直用 | 0.92 | 2 | 16 |
| 379 | 0 | 装备 | 直用 | 0.82 | 0 | 19 |
| 379 | 1 | 装备 | 直用 | 0.85 | 2 | 20 |
| 771 | 0 / 2 / 3 | 杂物 | 直用 | 1.00 | 0 | 17–18 |
| 157 | 0 | 装备 | 直用 | 1.00 | 0 | 14 |
| 262 | 3 | 装备 | 直用 | 0.99 | 0 | 22 |
| 668 | 2 | 消耗品 | 直用 | 0.98 | 0 | 18 |

**明确排除**（复审点名的缺陷项，单独列出而不是悄悄丢掉）：
667 左边留有小残块（四版都有）、1100 四版全碎成色块、1122 候选 3 有凸点。

产物：`out/first_batch/first_batch_1x.png`（原尺寸，浅/深底各一）、
`first_batch_6x.png`（6× 检视）、`first_batch.json`。

**已知问题**（已在本轮修正）：771 的 0/2/3 并非字节相同——实测 **108–155 像素不同**，
只是共享轮廓、仅材质有差异。首批不应因此占三格，已改为一件一张。

## 36. 本轮的边界

- **未重跑生成**，未跑 1,516 件，未替换游戏资产，PR #11 仍 draft。
- 旧权重、旧缓存**一个都没移动或删除**。
- 1247 保留已通过的盲分版，未改动。
- 本节所有产物都在 `out/`（已 gitignore）。

---

# 第五轮复审（卷轴盲图重做 / 标记形状 / 隔离预览资源）

## 37. 卷轴盲图：四个 sheet 各自独立洗牌

复审指出的问题：上一版**两个底色和放大图复用同一列顺序**，读者可以先看 4× 放大图
再反推 1×，等于绕过了判定。

现在 `marked_sheet.py` 出四张**互不相关**的图，每张一个独立 seed：

| sheet | 顺序 |
| --- | --- |
| `blind_1x_light.png` | 1511, 1510, 1508, 1509 |
| `blind_1x_dark.png` | 1511, 1508, 1510, 1509 |
| `blind_zoom_light.png` | 1508, 1509, 1511, 1510 |
| `blind_zoom_dark.png` | 1508, 1511, 1509, 1510 |

答案单独存 `answer_key.json`，不印在图上。

## 38. 四种标记的形状做开

复审：「先把四种标记的形状做开（点、横、叉、折角），用壳体已有明暗色，保持 alpha 原样」。

标记从 4×4 改成 **5×5 满幅**，并让四者在**面积与拓扑**上不同，而不只是位置：

| 标记 | 形状 | 面积 |
| --- | --- | ---: |
| 点 | 实心 3×3 块 | 9 |
| 横 | 5×2 满宽横杠 | 10 |
| 叉 | 5×5 通高十字 | 9 |
| 折角 | 开口 V | 5 |

约束仍然全部满足（实测，不是声明）：

- **alpha 逐像素相同**，轮廓像素数不变；
- **色数 17 → 17**，没有新增颜色（底板与符号都用壳体自带的亮/暗色）；
- 两两差异从原来的 4–6 像素扩大到 **7–12 像素**。

## 39. 隔离预览：美术侧资源已就绪，注册留给 owner

复审冻结了三张基线（**379 c1、771 c0、157 c0**，379 c0 作 A/B 对照），
并说「可用独立预览命名空间做人造载体」。

`export_preview.py` 产出可直接复制的完整资源集（**未写入 `src/main/resources`**，
**未注册任何 Java 物品** —— 那属于 mod 本体改动，不在美术侧范围）：

```
out/preview/assets/g2xmc/
  textures/item/preview_boots_a.png     379 c1   baseline
  textures/item/preview_boots_b.png     379 c0   A/B control
  textures/item/preview_helmet.png      771 c0   baseline
  textures/item/preview_blade.png       157 c0   baseline
  models/item/*.json                    与项目现有 ammo_light.json 同格式
  items/*.json                          与项目现有 items/ 同格式
  lang/en_us.json
  install.md                            复制位置与待办
```

模型/物品定义 JSON 是**对照项目里已有的 `ammo_light.json` 写的**，不是凭记忆。

## 40. 本轮复现

```bat
set PY=D:\G2AI\ComfyUI_windows_portable\python_embeded\python.exe
%PY% tools\icons\engine16\mark_shared.py      :: 5x5 标记
%PY% tools\icons\engine16\marked_sheet.py     :: 四张独立洗牌盲图
%PY% tools\icons\engine16\export_preview.py   :: 三张基线的可导入资源
%PY% tools\icons\engine16\pick_first_batch.py :: 首批表
```




