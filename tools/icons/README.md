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
