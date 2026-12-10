# HUD 角色剪影与时刻图标（本机产物）

供 PR #35 的美术组取用。**图片本身不入库**（原作美术，按约定只留本机），
这里记录来源、绑定关系与可复现方法。

生成位置（本机）：

```
tools/gameplay/decoded/hud_images/
  original/            原生尺寸，带透明通道
  pixel/               32×32 最近邻像素化稿（暂定尺寸）
  index.json           每张图的来源、尺寸、格式、映射
  verify_sheet.png     6 角色 + 12 时刻对照图
  time_labels_zoom.png 时刻图标 3× 放大（可读标签）
```

## 绑定关系（从 Widget 解析，不是猜的）

来源蓝图：`TD_Dynamic_Crosshair/UI_main_screen/W_UI_main_right`

| Widget | 实际绑定贴图 |
| --- | --- |
| `Image_player_profile` | `RoboBars/Textures/new/01_aya/Player_profile_aya` |
| `Image_time` | `RoboBars/Textures/new/Misc/UI_time/T_time_001` |
| `Image_time_anim` | 同上（同一张 `T_time_001`） |
| `Image_shield_angle` | `RoboBars/Textures/new/Misc/S_shield_angle` |
| `shield_edge` | `RoboBars/Textures/new/UI_shield_edge` |

解析方式：`Brush` 是 SlateBrush，其中的 `ResourceObject` 指向 `Texture2D` 导入项，
再沿 `OuterIndex` 链还原包路径。

## 角色剪影（6）

`RoboBars/Textures/new/0N_<code>/Player_profile_<code>`，256×256，PF_B8G8R8A8：

`aya`（射命丸文）、`mmj`、`nue`、`yuk`、`ten`、`ris`。
其余五者的中文名未从资产中确认，只记 asset code，不臆造。

## 时刻图标（12）

`RoboBars/Textures/new/Misc/UI_time/T_time_001..012`，64×64，PF_B8G8R8A8。
十二地支，标签已烘进图内（见 `time_labels_zoom.png`）：

| 编号 | 地支 | 标签 |
| --- | --- | --- |
| 001 | 子 | 午夜 |
| 002 | 丑 | 深夜 |
| 003 | 寅 | 凌晨 |
| 004 | 卯 | 拂晓 |
| 005 | 辰 | 清晨 |
| 006 | 巳 | 晌午 |
| 007 | 午 | 正午 |
| 008 | 未 | 下午 |
| 009 | 申 | 傍晚 |
| 010 | 酉 | 逢魔 |
| 011 | 戌 | 入夜 |
| 012 | 亥 | 夜晚 |

## 时刻读数的字体（不复制字体文件）

`Text-time` 与 `Text-shield_angle*` 的 `Font` 属性解析结果：

| Widget | 字体 | 字型 | 字号 | 包路径 | 许可 |
| --- | --- | --- | ---: | --- | --- |
| `Text-time` | CORNERSTONE_Font | Default | 12 | `/Game/RoboBars/Font/CORNERSTONE_Font` | **未确认** |
| `Text-time_2` | Barlow_Condensed | Barlow_Condensed_Bold | 12 | `/Game/CompShooterHUD/Fonts/Barlow_Condensed` | SIL OFL 1.1（Barlow, J. Tribby） |
| `Text-shield_angle` | CORNERSTONE_Font | Default | 12 | 同上 | **未确认** |
| `Text-shield_angle2` | Barlow_Condensed | Barlow_Condensed_Bold | 10 | 同上 | SIL OFL 1.1 |

**没有复制任何字体文件。** CORNERSTONE_Font 授权未确认；Barlow 虽是 OFL，
但按「第三方字体不复制」的约定也只记录不导出。

## 复现

```bat
python tools\gameplay\decoded\export_hud_images.py
```

依赖本机 pak + `repak`；贴图解码复用 `tools/gameplay/decode_item_icons.py`
（支持 PF_DXT1 / PF_B8G8R8A8）。
