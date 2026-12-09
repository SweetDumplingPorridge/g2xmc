# 正式版 HUD 结构数据（供 #35 对照标注）

从正作 pak 解包的 **UMG Widget 布局**。只含结构数据，**不含贴图、字体、脚本**。

- 来源版本：`G2Depart_v1.0.52`，pak v11（`G2_depart-WindowsNoEditor.pak`）
- 解包链：`repak get` → `UAssetGUI tojson` → `parse_widgets.py`
- 设计分辨率：**1920×1080**（依据：全屏 `RetainerBox` offsets = `0,0,1920,1080`）

## 文件

| 文件 | 内容 |
| --- | --- |
| `hud_layout.json` | 每个 Widget 一条：路径、类名、锚点、偏移、对齐、z 序、绝对矩形、归一化矩形、文本 key |
| `hud_layout.md` | 同上，按 Widget 蓝图分组的可读表格 |
| `hud_layout.png` | 1920×1080 下的元素框线示意图（结构草图，非截图） |

## 覆盖的 Widget 蓝图

| 蓝图 | Widget 数 | 说明 |
| --- | ---: | --- |
| `W_UI_main_right` | 194 | **右侧读数区**：护盾轨、护盾角、时刻、护甲覆盖、技能 CD 圆环 |
| `W_Crosshair` | 74 | 准星与命中指示 |
| `HUD_AI_HP` | 36 | 敌人血条／护盾条 |
| `HUD_other_player_HP` | 36 | 其他玩家血条 |
| `UI_CD_player_main` | 20 | 冷却主面板 |
| `UI_CD_player_bar` | 11 | 冷却条 |
| `UI_boss_info` | 11 | Boss 血条与名称 |
| `W_overall_UI` | 9 | 成就弹窗 |
| `UI_HUD_back_enemy_child` | 4 | 背后敌人方向 FX |

`HUD_player_main` 与 `W_crosshair_type` 是 **Actor 蓝图**（3D HUD：Plane/HoloVfx/
`SM_CirclePad` 组件 + RoboBars 圆环材质），**没有 UMG 2D 布局**，因此不在表内。

## 测量字段说明

| 字段 | 含义 |
| --- | --- |
| `anchor` | UMG 锚点 (min)-(max)。本 HUD 绝大多数为 `(0,0)-(0,0)`，即相对父级左上角绝对定位 |
| `offset(l,t,w,h)` | 原始像素偏移。锚点为 0 时 `l,t` 是相对父级的位置，`w,h` 是尺寸 |
| `rect` | 沿父链累加后的绝对矩形（1920×1080 坐标系） |
| `norm` | `rect ÷ (1920,1080)` |
| `z` | ZOrder |
| `text` | TextBlock 的 FText key（32 位十六进制） |

## 已知未解析（按「量不到写未知」处理）

1. **显示文本**：TextBlock 只存 FText key，如
   `ADB4A1D84CAB508929D0DCBED969`。这些 key 与已解包的 `Game.locres`
   （6,095 条，key 同为 32 位十六进制）**不匹配**，所以本包不提供具体文案，
   表中标为「未解析」。若要文案，需要定位 HUD 专用的 localisation 表。
2. **贴图引用**：`Brush` / `Background` 大多未序列化（运行时赋值），
   因此每个元素用哪张图**未知**。
3. 示意图只画有非零尺寸的框，嵌套父级若有 0 尺寸偏移，子元素位置会集中显示。

## 复现

```bat
python tools\gameplay\decoded\extract_hud.py    :: pak -> hud_pack/*.json（需 repak + UAssetGUI）
python tools\gameplay\decoded\hud_report.py     :: hud_pack -> hud_out/
```

## 方法上值得记录的一点

UAssetAPI 的**对象引用是 1-based**：正值 v 指 export `v-1`，负值指 import。
按 0-based 读会让每棵 Widget 树只剩根节点。用 8 个 HUD 蓝图实测：1-based 时
slot 的 Parent 100% 落在面板类、Content 100% 落在 Widget 类；0-based 时每文件错
4–16 处。
