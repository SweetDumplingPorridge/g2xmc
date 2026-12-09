# 正式版 HUD Widget 结构与测量

由 pak 解包得到，**不含贴图、字体、脚本**。设计分辨率 **1920×1080**
（依据：全屏 RetainerBox 的 offsets 为 0,0,1920,1080）。

约定：

- `anchor` 为 UMG 锚点（min/max）；本 HUD 除少数外为 (0,0)，即相对父级左上角绝对定位。
- `offset(l,t,w,h)` 为原始像素值，`rect` 为按父级累加后的绝对矩形。
- `norm` 为 rect ÷ (1920,1080)。
- `text` 为 FText key，`显示文本` 由已解包的 LocRes 回填；未命中写「未解析」。

## HUD_AI_HP

| depth | widget | class | anchor | offset(l,t,w,h) | rect@1920x1080 | norm(x,y,w,h) | z | 显示文本 |
| ---: | --- | --- | --- | --- | --- | --- | ---: | --- |
| 0 | CanvasPanel_0 | CanvasPanel |  | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 1 | &nbsp;&nbsp;InvalidationBox_main | InvalidationBox | (0,0)-(0,0) | 0,0,800,300 | 0,0,800,300 | 0.0,0.0,0.4167,0.2778 | 0 |  |
| 2 | &nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_main | CanvasPanel | (0,0)-(0,0) | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 3 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel-shield | CanvasPanel | (0,0)-(0,0) | 0,72,800,0 | 0,72,800,0 | 0.0,0.0667,0.4167,0.0 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;shield_Bar | ProgressBar | (0,0)-(0,0) | 0,0,800,0 | 0,72,800,0 | 0.0,0.0667,0.4167,0.0 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_shield_curent | CanvasPanel | (0,0)-(0,0) | 0,0,800,20 | 0,72,800,20 | 0.0,0.0667,0.4167,0.0185 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HorizontalBox_shield_text | HorizontalBox | (0,0)-(0,0) | 0,0,800,20 | 0,72,800,20 | 0.0,0.0667,0.4167,0.0185 | 0 |  |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_shield_current | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 0,72,0,0 | 0.0,0.0667,0.0,0.0 | 0 | 未解析 |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_359 | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 0,72,0,0 | 0.0,0.0667,0.0,0.0 | 0 | 未解析 |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_shield_max | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 0,72,0,0 | 0.0,0.0667,0.0,0.0 | 0 | 未解析 |
| 3 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_armor | CanvasPanel | (0,0)-(0,0) | 0,104,800,0 | 0,104,800,0 | 0.0,0.0963,0.4167,0.0 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Armor_Bar | ProgressBar | (0,0)-(0,0) | 0,0,800,0 | 0,104,800,0 | 0.0,0.0963,0.4167,0.0 | 0 |  |
| 3 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel-HP | CanvasPanel | (0,0)-(0,0) | 0,144,800,76 | 0,144,800,76 | 0.0,0.1333,0.4167,0.0704 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_1 | CanvasPanel | (0,0)-(0,0) | 0,0,800,76 | 0,144,800,76 | 0.0,0.1333,0.4167,0.0704 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HP_Bar | ProgressBar | (0,0)-(0,0) | 0,0,800,76 | 0,144,800,76 | 0.0,0.1333,0.4167,0.0704 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_HP_curent | CanvasPanel | (0,0)-(0,0) | 0,30,790,20 | 0,174,790,20 | 0.0,0.1611,0.4115,0.0185 | 0 |  |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HorizontalBox_1 | HorizontalBox | (0,0)-(0,0) | 0,0,790,20 | 0,174,790,20 | 0.0,0.1611,0.4115,0.0185 | 0 |  |
| 7 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_HP_current | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 0,174,0,0 | 0.0,0.1611,0.0,0.0 | 0 | 未解析 |
| 7 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_1 | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 0,174,0,0 | 0.0,0.1611,0.0,0.0 | 0 | 未解析 |
| 7 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_HP_max | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 0,174,0,0 | 0.0,0.1611,0.0,0.0 | 0 | 未解析 |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_armor_curent | CanvasPanel | (0,0)-(0,0) | 0,50,790,20 | 0,194,790,20 | 0.0,0.1796,0.4115,0.0185 | 0 |  |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HorizontalBox_armor_text | HorizontalBox | (0,0)-(0,0) | 0,0,790,20 | 0,194,790,20 | 0.0,0.1796,0.4115,0.0185 | 0 |  |
| 7 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_armor_current | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 0,194,0,0 | 0.0,0.1796,0.0,0.0 | 0 | 未解析 |
| 7 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_2 | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 0,194,0,0 | 0.0,0.1796,0.0,0.0 | 0 | 未解析 |
| 7 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_armor_max | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 0,194,0,0 | 0.0,0.1796,0.0,0.0 | 0 | 未解析 |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;BorderHP_B1 | Border | (0,0)-(0,0) | 0,0,4,78 | 0,144,4,78 | 0.0,0.1333,0.0021,0.0722 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;BorderHP_B2 | Border | (0,0)-(0,0) | 796,0,4,78 | 796,144,4,78 | 0.4146,0.1333,0.0021,0.0722 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;BorderHP_B3 | Border | (0,0)-(0,0) | 0,0,800,4 | 0,144,800,4 | 0.0,0.1333,0.4167,0.0037 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;BorderHP_B4 | Border | (0,0)-(0,0) | 0,74,800,4 | 0,218,800,4 | 0.0,0.2019,0.4167,0.0037 | 0 |  |
| 3 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_info | CanvasPanel | (0,0)-(0,0) | 0,220,800,80 | 0,220,800,80 | 0.0,0.2037,0.4167,0.0741 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_name_block | Border | (0,0)-(0,0) | 0,16,50,50 | 0,236,50,50 | 0.0,0.2185,0.026,0.0463 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HorizontalBox_info | HorizontalBox | (0,0)-(0,0) | 80,0,720,80 | 80,220,720,80 | 0.0417,0.2037,0.375,0.0741 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_name | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 80,220,0,0 | 0.0417,0.2037,0.0,0.0 | 0 | 未解析 |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_LV | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 80,220,0,0 | 0.0417,0.2037,0.0,0.0 | 0 | 未解析 |
| 3 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_Dist | CanvasPanel | (0,0)-(0,0) | 0,0,800,70 | 0,0,800,70 | 0.0,0.0,0.4167,0.0648 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_Dist | TextBlock | (0,0)-(0,0) | 0,0,800,60 | 0,0,800,60 | 0.0,0.0,0.4167,0.0556 | 0 | 未解析 |

## HUD_other_player_HP

| depth | widget | class | anchor | offset(l,t,w,h) | rect@1920x1080 | norm(x,y,w,h) | z | 显示文本 |
| ---: | --- | --- | --- | --- | --- | --- | ---: | --- |
| 0 | CanvasPanel_0 | CanvasPanel |  | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 1 | &nbsp;&nbsp;InvalidationBox_main | InvalidationBox | (0,0)-(0,0) | 0,0,800,300 | 0,0,800,300 | 0.0,0.0,0.4167,0.2778 | 0 |  |
| 2 | &nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_main | CanvasPanel | (0,0)-(0,0) | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 3 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel-shield | CanvasPanel | (0,0)-(0,0) | 0,72,800,0 | 0,72,800,0 | 0.0,0.0667,0.4167,0.0 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;shield_Bar | ProgressBar | (0,0)-(0,0) | 0,0,800,0 | 0,72,800,0 | 0.0,0.0667,0.4167,0.0 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_shield_curent | CanvasPanel | (0,0)-(0,0) | 0,0,800,20 | 0,72,800,20 | 0.0,0.0667,0.4167,0.0185 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HorizontalBox_shield_text | HorizontalBox | (0,0)-(0,0) | 0,0,800,20 | 0,72,800,20 | 0.0,0.0667,0.4167,0.0185 | 0 |  |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_shield_current | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 0,72,0,0 | 0.0,0.0667,0.0,0.0 | 0 | 未解析 |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_359 | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 0,72,0,0 | 0.0,0.0667,0.0,0.0 | 0 | 未解析 |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_shield_max | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 0,72,0,0 | 0.0,0.0667,0.0,0.0 | 0 | 未解析 |
| 3 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_armor | CanvasPanel | (0,0)-(0,0) | 0,104,800,0 | 0,104,800,0 | 0.0,0.0963,0.4167,0.0 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Armor_Bar | ProgressBar | (0,0)-(0,0) | 0,0,800,0 | 0,104,800,0 | 0.0,0.0963,0.4167,0.0 | 0 |  |
| 3 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel-HP | CanvasPanel | (0,0)-(0,0) | 0,144,800,76 | 0,144,800,76 | 0.0,0.1333,0.4167,0.0704 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_1 | CanvasPanel | (0,0)-(0,0) | 0,0,800,76 | 0,144,800,76 | 0.0,0.1333,0.4167,0.0704 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HP_Bar | ProgressBar | (0,0)-(0,0) | 0,0,800,76 | 0,144,800,76 | 0.0,0.1333,0.4167,0.0704 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_HP_curent | CanvasPanel | (0,0)-(0,0) | 0,30,790,20 | 0,174,790,20 | 0.0,0.1611,0.4115,0.0185 | 0 |  |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HorizontalBox_1 | HorizontalBox | (0,0)-(0,0) | 0,0,790,20 | 0,174,790,20 | 0.0,0.1611,0.4115,0.0185 | 0 |  |
| 7 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_HP_current | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 0,174,0,0 | 0.0,0.1611,0.0,0.0 | 0 | 未解析 |
| 7 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_1 | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 0,174,0,0 | 0.0,0.1611,0.0,0.0 | 0 | 未解析 |
| 7 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_HP_max | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 0,174,0,0 | 0.0,0.1611,0.0,0.0 | 0 | 未解析 |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_armor_curent | CanvasPanel | (0,0)-(0,0) | 0,50,790,20 | 0,194,790,20 | 0.0,0.1796,0.4115,0.0185 | 0 |  |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HorizontalBox_armor_text | HorizontalBox | (0,0)-(0,0) | 0,0,790,20 | 0,194,790,20 | 0.0,0.1796,0.4115,0.0185 | 0 |  |
| 7 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_armor_current | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 0,194,0,0 | 0.0,0.1796,0.0,0.0 | 0 | 未解析 |
| 7 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_2 | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 0,194,0,0 | 0.0,0.1796,0.0,0.0 | 0 | 未解析 |
| 7 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_armor_max | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 0,194,0,0 | 0.0,0.1796,0.0,0.0 | 0 | 未解析 |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;BorderHP_B1 | Border | (0,0)-(0,0) | 0,0,4,78 | 0,144,4,78 | 0.0,0.1333,0.0021,0.0722 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;BorderHP_B2 | Border | (0,0)-(0,0) | 796,0,4,78 | 796,144,4,78 | 0.4146,0.1333,0.0021,0.0722 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;BorderHP_B3 | Border | (0,0)-(0,0) | 0,0,800,4 | 0,144,800,4 | 0.0,0.1333,0.4167,0.0037 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;BorderHP_B4 | Border | (0,0)-(0,0) | 0,74,800,4 | 0,218,800,4 | 0.0,0.2019,0.4167,0.0037 | 0 |  |
| 3 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_info | CanvasPanel | (0,0)-(0,0) | 0,220,800,80 | 0,220,800,80 | 0.0,0.2037,0.4167,0.0741 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_name_block | Border | (0,0)-(0,0) | 0,16,50,50 | 0,236,50,50 | 0.0,0.2185,0.026,0.0463 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HorizontalBox_info | HorizontalBox | (0,0)-(0,0) | 80,0,720,80 | 80,220,720,80 | 0.0417,0.2037,0.375,0.0741 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_name | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 80,220,0,0 | 0.0417,0.2037,0.0,0.0 | 0 | 未解析 |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_LV | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 80,220,0,0 | 0.0417,0.2037,0.0,0.0 | 0 | 未解析 |
| 3 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_Dist | CanvasPanel | (0,0)-(0,0) | 0,0,800,70 | 0,0,800,70 | 0.0,0.0,0.4167,0.0648 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_Dist | TextBlock | (0,0)-(0,0) | 0,0,800,60 | 0,0,800,60 | 0.0,0.0,0.4167,0.0556 | 0 | 未解析 |

## HUD_player_main

> 这是 **Actor 蓝图**（3D HUD，使用 Plane/HoloVfx 组件），不是 UMG Widget，因此没有 2D 布局数据。

## UI_CD_player_bar

| depth | widget | class | anchor | offset(l,t,w,h) | rect@1920x1080 | norm(x,y,w,h) | z | 显示文本 |
| ---: | --- | --- | --- | --- | --- | --- | ---: | --- |
| 0 | CanvasPanel_0 | CanvasPanel |  | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 1 | &nbsp;&nbsp;CanvasPanel_main | CanvasPanel | (0,0)-(0,0) | 0,0,550,60 | 0,0,550,60 | 0.0,0.0,0.2865,0.0556 | 0 |  |
| 2 | &nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_R | CanvasPanel | (0,0)-(0,0) | 490,0,60,60 | 490,0,60,60 | 0.2552,0.0,0.0312,0.0556 | 0 |  |
| 3 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_BG_002 | Border | (0,0)-(0,0) | 0,0,60,60 | 490,0,60,60 | 0.2552,0.0,0.0312,0.0556 | 0 |  |
| 2 | &nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_L | CanvasPanel | (0,0)-(0,0) | 0,0,480,60 | 0,0,480,60 | 0.0,0.0,0.25,0.0556 | 0 |  |
| 3 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_BG_001 | Border | (0,0)-(0,0) | 0,0,480,60 | 0,0,480,60 | 0.0,0.0,0.25,0.0556 | 0 |  |
| 3 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_music_disable | TextBlock | (0,0)-(0,0) | 80,5,320,40 | 80,5,320,40 | 0.0417,0.0046,0.1667,0.037 | 0 | — 未开放 — |
| 3 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_music_name | TextBlock | (0,0)-(0,0) | 10,4,420,0 | 10,4,420,0 | 0.0052,0.0037,0.2188,0.0 | 0 | 1.醉意朦胧之晨 - 车万石 |
| 3 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_music_length | TextBlock | (0,0)-(0,0) | 10,32,420,20 | 10,32,420,20 | 0.0052,0.0296,0.2188,0.0185 | 0 |  |
| 3 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_BG_player_icon_1 | Border | (0,0)-(0,0) | 504,14,31,31 | 504,14,31,31 | 0.2625,0.013,0.0161,0.0287 | 0 |  |
| 3 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Button_CD_play | Button | (0,0)-(0,0) | 0,0,550,60 | 0,0,550,60 | 0.0,0.0,0.2865,0.0556 | 0 |  |

## UI_CD_player_main

| depth | widget | class | anchor | offset(l,t,w,h) | rect@1920x1080 | norm(x,y,w,h) | z | 显示文本 |
| ---: | --- | --- | --- | --- | --- | --- | ---: | --- |
| 0 | CanvasPanel_0 | CanvasPanel |  | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 1 | &nbsp;&nbsp;CanvasPanel_28 | CanvasPanel | (0,0)-(0,0) | 0,0,1920,1080 | 0,0,1920,1080 | 0.0,0.0,1.0,1.0 | 0 |  |
| 2 | &nbsp;&nbsp;&nbsp;&nbsp;Border_BG_01 | Border | (0,0)-(0,0) | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 2 | &nbsp;&nbsp;&nbsp;&nbsp;Border_BG_02 | Border | (0,0)-(0,0) | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 2 | &nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_main | CanvasPanel | (0,0)-(0,0) | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 3 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_CD | CanvasPanel | (0,0)-(0,0) | -320,-900,1800,1800 | -320,-900,1800,1800 | -0.1667,-0.8333,0.9375,1.6667 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_CD_X_BG | Border | (0,0)-(0,0) | 4,13,98,114 | -316,-887,98,114 | -0.1646,-0.8213,0.051,0.1056 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_CD_001 | Border | (0,0)-(0,0) | 0,0,1800,1800 | -320,-900,1800,1800 | -0.1667,-0.8333,0.9375,1.6667 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_CD_X | Border | (0,0)-(0,0) | 4,13,98,114 | -316,-887,98,114 | -0.1646,-0.8213,0.051,0.1056 | 0 |  |
| 2 | &nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_under | CanvasPanel | (0,0)-(0,0) | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 3 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_down_slot_1 | Border | (0,0)-(0,0) | 0,0,1920,1080 | 0,0,1920,1080 | 0.0,0.0,1.0,1.0 | 0 |  |
| 3 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_down_slot_2 | Border | (0,0)-(0,0) | -5,-518,1909,42 | -5,-518,1909,42 | -0.0026,-0.4796,0.9943,0.0389 | 0 |  |
| 3 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_exit | CanvasPanel | (0,0)-(0,0) | 0,932,65,148 | 0,932,65,148 | 0.0,0.863,0.0339,0.137 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_exit_icon | Border | (0,0)-(0,0) | 20,40,35,70 | 20,972,35,70 | 0.0104,0.9,0.0182,0.0648 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Button_exit | Button | (0,0)-(0,0) | 0,0,65,148 | 0,932,65,148 | 0.0,0.863,0.0339,0.137 | 0 |  |
| 3 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_camp_name | TextBlock | (0,0)-(0,0) | 104,956,240,60 | 104,956,240,60 | 0.0542,0.8852,0.125,0.0556 | 0 | 留声机 |
| 3 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_camp_info | TextBlock | (0,0)-(0,0) | 104,1024,225,0 | 104,1024,225,0 | 0.0542,0.9481,0.1172,0.0 | 0 | - 播放令人怀念的乐曲 - |
| 2 | &nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_roll | CanvasPanel | (0,0)-(0,0) | 45,80,570,820 | 45,80,570,820 | 0.0234,0.0741,0.2969,0.7593 | 0 |  |
| 3 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;ScrollBox_CD_bar | ScrollBox | (0,0)-(0,0) | 0,0,570,820 | 45,80,570,820 | 0.0234,0.0741,0.2969,0.7593 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;VerticalBox_CD_bar | VerticalBox | (0,0)-(0,0) | 0,0,0,0 | 45,80,0,0 | 0.0234,0.0741,0.0,0.0 | 0 |  |

## UI_HUD_back_enemy_child

| depth | widget | class | anchor | offset(l,t,w,h) | rect@1920x1080 | norm(x,y,w,h) | z | 显示文本 |
| ---: | --- | --- | --- | --- | --- | --- | ---: | --- |
| 0 | CanvasPanel_0 | CanvasPanel |  | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 1 | &nbsp;&nbsp;CanvasPanel_skill_13 | CanvasPanel | (0,0)-(0,0) | 0,0,900,900 | 0,0,900,900 | 0.0,0.0,0.4688,0.8333 | 0 |  |
| 2 | &nbsp;&nbsp;&nbsp;&nbsp;Border_back_enemy_arror | Border | (0,0)-(0,0) | 0,0,900,900 | 0,0,900,900 | 0.0,0.0,0.4688,0.8333 | 0 |  |
| 2 | &nbsp;&nbsp;&nbsp;&nbsp;Border_back_enemy_arror_FX | Border | (0,0)-(0,0) | 0,0,900,900 | 0,0,900,900 | 0.0,0.0,0.4688,0.8333 | 0 |  |

## UI_boss_info

| depth | widget | class | anchor | offset(l,t,w,h) | rect@1920x1080 | norm(x,y,w,h) | z | 显示文本 |
| ---: | --- | --- | --- | --- | --- | --- | ---: | --- |
| 0 | CanvasPanel_top | CanvasPanel |  | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 1 | &nbsp;&nbsp;ScaleBox_118 | ScaleBox | (0,0)-(0,0) | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 2 | &nbsp;&nbsp;&nbsp;&nbsp;SizeBox_146 | SizeBox | (0,0)-(0,0) | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 3 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_main | CanvasPanel | (0,0)-(0,0) | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_Boss_HP_BG | CanvasPanel | (0,0)-(0,0) | -42,-390,840,100 | -42,-390,840,100 | -0.0219,-0.3611,0.4375,0.0926 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_Boss_HP_BG | Border | (0,0)-(0,0) | 0,0,0,0 | -42,-390,0,0 | -0.0219,-0.3611,0.0,0.0 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;ProgressBar_Boss_HP_bar_cache | ProgressBar | (0,0)-(0,0) | 41,0,630,12 | -1,-390,630,12 | -0.0005,-0.3611,0.3281,0.0111 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;ProgressBar_Boss_HP_bar | ProgressBar | (0,0)-(0,0) | 41,0,630,12 | -1,-390,630,12 | -0.0005,-0.3611,0.3281,0.0111 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_boss_name | CanvasPanel | (0,0)-(0,0) | 570,90,190,50 | 570,90,190,50 | 0.2969,0.0833,0.099,0.0463 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_Boss_name | Border | (0,0)-(0,0) | 0,0,0,0 | 570,90,0,0 | 0.2969,0.0833,0.0,0.0 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_boss_name | TextBlock | (0,0)-(0,0) | 25,-22,160,0 | 595,68,160,0 | 0.3099,0.063,0.0833,0.0 | 0 | 未解析 |

## W_Crosshair

| depth | widget | class | anchor | offset(l,t,w,h) | rect@1920x1080 | norm(x,y,w,h) | z | 显示文本 |
| ---: | --- | --- | --- | --- | --- | --- | ---: | --- |
| 0 | Canvas_main | CanvasPanel |  | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 1 | &nbsp;&nbsp;ScaleBox_118 | ScaleBox | (0,0)-(0,0) | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 2 | &nbsp;&nbsp;&nbsp;&nbsp;SizeBox_146 | SizeBox | (0,0)-(0,0) | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 3 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_138 | CanvasPanel | (0,0)-(0,0) | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Center_Dot | Border | (0,0)-(0,0) | 0,0,6,6 | 0,0,6,6 | 0.0,0.0,0.0031,0.0056 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Inside_CenterDot | Border | (0,0)-(0,0) | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Canvas_Crosshair | CanvasPanel | (0,0)-(0,0) | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Indicator_TopLeft | Border | (0,0)-(0,0) | -10,-10,6,18 | -10,-10,6,18 | -0.0052,-0.0093,0.0031,0.0167 | 0 |  |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Inside_TopLeft | Border | (0,0)-(0,0) | 0,0,0,0 | -10,-10,0,0 | -0.0052,-0.0093,0.0,0.0 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Indicator_BottomLeft | Border | (0,0)-(0,0) | -10,10,6,18 | -10,10,6,18 | -0.0052,0.0093,0.0031,0.0167 | 0 |  |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Inside_BottomLeft | Border | (0,0)-(0,0) | 0,0,0,0 | -10,10,0,0 | -0.0052,0.0093,0.0,0.0 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Indicator_TopRight | Border | (0,0)-(0,0) | 10,-10,6,18 | 10,-10,6,18 | 0.0052,-0.0093,0.0031,0.0167 | 0 |  |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Inside_TopRight | Border | (0,0)-(0,0) | 0,0,0,0 | 10,-10,0,0 | 0.0052,-0.0093,0.0,0.0 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Indicator_BottomRight | Border | (0,0)-(0,0) | 10,10,6,18 | 10,10,6,18 | 0.0052,0.0093,0.0031,0.0167 | 0 |  |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Inside_BottomRight | Border | (0,0)-(0,0) | 0,0,0,0 | 10,10,0,0 | 0.0052,0.0093,0.0,0.0 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Top | Border | (0,0)-(0,0) | 0,-1,6,18 | 0,-1,6,18 | 0.0,-0.0009,0.0031,0.0167 | 0 |  |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Inside_Top | Border | (0,0)-(0,0) | 0,0,0,0 | 0,-1,0,0 | 0.0,-0.0009,0.0,0.0 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Bottom | Border | (0,0)-(0,0) | 0,1,6,18 | 0,1,6,18 | 0.0,0.0009,0.0031,0.0167 | 0 |  |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Inside_Bottom | Border | (0,0)-(0,0) | 0,0,0,0 | 0,1,0,0 | 0.0,0.0009,0.0,0.0 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Left | Border | (0,0)-(0,0) | -1,0,18,6 | -1,0,18,6 | -0.0005,0.0,0.0094,0.0056 | 0 |  |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Inside_Left | Border | (0,0)-(0,0) | 0,0,0,0 | -1,0,0,0 | -0.0005,0.0,0.0,0.0 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Right | Border | (0,0)-(0,0) | 1,0,18,6 | 1,0,18,6 | 0.0005,0.0,0.0094,0.0056 | 0 |  |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Inside_Right | Border | (0,0)-(0,0) | 0,0,0,0 | 1,0,0,0 | 0.0005,0.0,0.0,0.0 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_damage_effect_X | CanvasPanel | (0,0)-(0,0) | 0,0,256,256 | 0,0,256,256 | 0.0,0.0,0.1333,0.237 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;hit_image_1 | Image | (0,0)-(0,0) | 20,-20,45,12 | 20,-20,45,12 | 0.0104,-0.0185,0.0234,0.0111 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;hit_image_2 | Image | (0,0)-(0,0) | 20,20,45,12 | 20,20,45,12 | 0.0104,0.0185,0.0234,0.0111 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;hit_image_3 | Image | (0,0)-(0,0) | -20,-20,45,12 | -20,-20,45,12 | -0.0104,-0.0185,0.0234,0.0111 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;hit_image_4 | Image | (0,0)-(0,0) | -20,20,45,12 | -20,20,45,12 | -0.0104,0.0185,0.0234,0.0111 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_crosshair_2 | CanvasPanel | (0,0)-(0,0) | 0,0,256,256 | 0,0,256,256 | 0.0,0.0,0.1333,0.237 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Image | Image | (0,0)-(0,0) | 0,0,25,25 | 0,0,25,25 | 0.0,0.0,0.013,0.0231 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Image_camera_cross_hair | Image | (0,0)-(0,0) | 0,0,240,240 | 0,0,240,240 | 0.0,0.0,0.125,0.2222 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Image_arrow | Image | (0,0)-(0,0) | 0,0,25,25 | 0,0,25,25 | 0.0,0.0,0.013,0.0231 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;SB_DamageIndicator | SizeBox | (0,0)-(0,0) | 0,0,1024,1024 | 0,0,1024,1024 | 0.0,0.0,0.5333,0.9481 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Scale_DamageIndicator | ScaleBox | (0,0)-(0,0) | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;b__DamageIndicator | Border | (0,0)-(0,0) | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 7 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;WB_DamageIndicator_Base | WB_DamageIndicator_Base_C | (0,0)-(0,0) | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_text_info | CanvasPanel | (0,0)-(0,0) | 60,-38,0,50 | 60,-38,0,50 | 0.0312,-0.0352,0.0,0.0463 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_text_reloading | TextBlock | (0,0)-(0,0) | 0,8,0,17 | 60,-30,0,17 | 0.0312,-0.0278,0.0,0.0157 | 0 | Reloading |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_text_info | TextBlock | (0,0)-(0,0) | 0,25,0,25 | 60,-13,0,25 | 0.0312,-0.012,0.0,0.0231 | 0 | 自由视角 |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_distence | CanvasPanel | (0,0)-(0,0) | 60,-64,0,25 | 60,-64,0,25 | 0.0312,-0.0593,0.0,0.0231 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HorizontalBox_distence | HorizontalBox | (0,0)-(0,0) | 0,0,0,25 | 60,-64,0,25 | 0.0312,-0.0593,0.0,0.0231 | 0 |  |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_distence | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 60,-64,0,0 | 0.0312,-0.0593,0.0,0.0 | 0 |  |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_M | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 60,-64,0,0 | 0.0312,-0.0593,0.0,0.0 | 0 | M |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_1 | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 60,-64,0,0 | 0.0312,-0.0593,0.0,0.0 | 0 | / |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_weapon_range | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 60,-64,0,0 | 0.0312,-0.0593,0.0,0.0 | 0 |  |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 60,-64,0,0 | 0.0312,-0.0593,0.0,0.0 | 0 | M |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_get_up_bar | CanvasPanel | (0,0)-(0,0) | 0,0,128,128 | 0,0,128,128 | 0.0,0.0,0.0667,0.1185 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_get_up_time | Border | (0,0)-(0,0) | 0,0,128,128 | 0,0,128,128 | 0.0,0.0,0.0667,0.1185 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_get_up_time | TextBlock | (0,0)-(0,0) | 46,55,40,20 | 46,55,40,20 | 0.024,0.0509,0.0208,0.0185 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_TP_bar | CanvasPanel | (0,0)-(0,0) | 0,0,128,128 | 0,0,128,128 | 0.0,0.0,0.0667,0.1185 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_TP_time | Border | (0,0)-(0,0) | 0,0,128,128 | 0,0,128,128 | 0.0,0.0,0.0667,0.1185 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_TP_time | TextBlock | (0,0)-(0,0) | 46,55,40,20 | 46,55,40,20 | 0.024,0.0509,0.0208,0.0185 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_skill_timer_bar | CanvasPanel | (0,0)-(0,0) | 0,0,160,160 | 0,0,160,160 | 0.0,0.0,0.0833,0.1481 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_skill_timer_bar | Border | (0,0)-(0,0) | 0,0,160,160 | 0,0,160,160 | 0.0,0.0,0.0833,0.1481 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_skill_timer | TextBlock | (0,0)-(0,0) | 0,0,40,20 | 0,0,40,20 | 0.0,0.0,0.0208,0.0185 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_info | CanvasPanel | (0,0)-(0,0) | -150,350,300,50 | -150,350,300,50 | -0.0781,0.3241,0.1562,0.0463 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_text_debuff_info | TextBlock | (0,0)-(0,0) | 0,-12.5,300,25 | -150,337.5,300,25 | -0.0781,0.3125,0.1562,0.0231 | 0 | 翻滚挣脱吸附的怪物 |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_text_heal_info_1 | TextBlock | (0,0)-(0,0) | 0,12.5,300,25 | -150,362.5,300,25 | -0.0781,0.3356,0.1562,0.0231 | 0 | 按{X}键使用绷带 |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_game_info | CanvasPanel | (0,0)-(0,0) | 30,-75,400,75 | 30,-75,400,75 | 0.0156,-0.0694,0.2083,0.0694 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;VerticalBox_game_info | VerticalBox | (0,0)-(0,0) | 0,0,0,0 | 30,-75,0,0 | 0.0156,-0.0694,0.0,0.0 | 0 |  |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_OL_info | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 30,-75,0,0 | 0.0156,-0.0694,0.0,0.0 | 0 | 未解析 |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_map_name | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 30,-75,0,0 | 0.0156,-0.0694,0.0,0.0 | 0 | 未解析 |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_map_ver | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 30,-75,0,0 | 0.0156,-0.0694,0.0,0.0 | 0 | 未解析 |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_map_location | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 30,-75,0,0 | 0.0156,-0.0694,0.0,0.0 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_UI_weapon_show | CanvasPanel | (0,0)-(0,0) | -160,-12.25,160,255.5 | -160,-12.2,160,255.5 | -0.0833,-0.0113,0.0833,0.2366 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;UI_crosshair_weapon_show_1 | UI_crosshair_weapon_show_C | (0,0)-(0,0) | -160,-63,160,60 | -320,-75.2,160,60 | -0.1667,-0.0697,0.0833,0.0556 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;UI_crosshair_weapon_show_2 | UI_crosshair_weapon_show_C | (0,0)-(0,0) | -160,0,160,60 | -320,-12.2,160,60 | -0.1667,-0.0113,0.0833,0.0556 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;UI_crosshair_weapon_show_3 | UI_crosshair_weapon_show_C | (0,0)-(0,0) | -160,63,160,60 | -320,50.8,160,60 | -0.1667,0.047,0.0833,0.0556 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_UI_S13_back_caution | CanvasPanel | (0,0)-(0,0) | 0,230,500,135 | 0,230,500,135 | 0.0,0.213,0.2604,0.125 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_S13_1 | Border | (0,0)-(0,0) | 0,28,300,60 | 0,258,300,60 | 0.0,0.2389,0.1562,0.0556 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_S13_2 | Border | (0,0)-(0,0) | 0,-8,315,60 | 0,222,315,60 | 0.0,0.2056,0.1641,0.0556 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_S13_3 | Border | (0,0)-(0,0) | 0,-44,330,60 | 0,186,330,60 | 0.0,0.1722,0.1719,0.0556 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_UI_radio_info | CanvasPanel | (0,0)-(0,0) | -230,90,230,130 | -230,90,230,130 | -0.1198,0.0833,0.1198,0.1204 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_145 | Border | (0,0)-(0,0) | 0,0,0,0 | -230,90,0,0 | -0.1198,0.0833,0.0,0.0 | 0 |  |

## W_UI_main_right

| depth | widget | class | anchor | offset(l,t,w,h) | rect@1920x1080 | norm(x,y,w,h) | z | 显示文本 |
| ---: | --- | --- | --- | --- | --- | --- | ---: | --- |
| 0 | CanvasPanel_main | CanvasPanel |  | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 1 | &nbsp;&nbsp;ScaleBox_87 | ScaleBox | (0,0)-(0,0) | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 2 | &nbsp;&nbsp;&nbsp;&nbsp;SizeBox_113 | SizeBox | (0,0)-(0,0) | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 3 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_83 | CanvasPanel | (0,0)-(0,0) | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;RetainerBox_UI_main_roundeffect | RetainerBox | (0,0)-(0,0) | 0,0,1920,1080 | 0,0,1920,1080 | 0.0,0.0,1.0,1.0 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel-UI_main | CanvasPanel | (0,0)-(0,0) | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_UI_M_main | CanvasPanel | (0,0)-(0,0) | 0,-100,1920,200 | 0,-100,1920,200 | 0.0,-0.0926,1.0,0.1852 | 0 |  |
| 7 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;RetainerBox_M_main | RetainerBox | (0,0)-(0,0) | 0,-100,1920,200 | 0,-200,1920,200 | 0.0,-0.1852,1.0,0.1852 | 0 |  |
| 8 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_down_UI | CanvasPanel | (0,0)-(0,0) | 0,0,0,0 | 0,-200,0,0 | 0.0,-0.1852,0.0,0.0 | 0 |  |
| 9 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_skill_CD_info | CanvasPanel | (0,0)-(0,0) | -960,-200,1920,200 | -960,-400,1920,200 | -0.5,-0.3704,1.0,0.1852 | 0 |  |
| 10 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_skill_CD | CanvasPanel | (0,0)-(0,0) | 0,-40,326,341 | -960,-440,326,341 | -0.5,-0.4074,0.1698,0.3157 | 0 |  |
| 11 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;image_U_skill_CD | Image | (0,0)-(0,0) | 0,0,180,180 | -960,-440,180,180 | -0.5,-0.4074,0.0938,0.1667 | 0 |  |
| 11 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;image_skill_CD | Image | (0,0)-(0,0) | 0,0,140,140 | -960,-440,140,140 | -0.5,-0.4074,0.0729,0.1296 | 0 |  |
| 11 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;image_skill_CD_down | Image | (0,0)-(0,0) | 0,0,140,140 | -960,-440,140,140 | -0.5,-0.4074,0.0729,0.1296 | 0 |  |
| 11 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;image_U_skill_CD_down | Image | (0,0)-(0,0) | 0,0,180,180 | -960,-440,180,180 | -0.5,-0.4074,0.0938,0.1667 | 0 |  |
| 11 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_U_skill_CD_text | TextBlock | (0,0)-(0,0) | 32,12,150,41 | -928,-428,150,41 | -0.4833,-0.3963,0.0781,0.038 | 0 | ULTRA |
| 11 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_335 | Border | (0,0)-(0,0) | 0,-180,1920,50 | -960,-620,1920,50 | -0.5,-0.5741,1.0,0.0463 | 0 |  |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_UI_R_main | CanvasPanel | (0,0)-(0,0) | -396,-390,930,800 | -396,-390,930,800 | -0.2062,-0.3611,0.4844,0.7407 | 0 |  |
| 7 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_UI_R_main_trans | CanvasPanel | (0,0)-(0,0) | 0,0,0,0 | -396,-390,0,0 | -0.2062,-0.3611,0.0,0.0 | 0 |  |
| 8 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;RetainerBox_R_phas_count | RetainerBox | (0,0)-(0,0) | 30,110,800,400 | -366,-280,800,400 | -0.1906,-0.2593,0.4167,0.3704 | 0 |  |
| 9 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel-R1 | CanvasPanel | (0,0)-(0,0) | 0,0,0,0 | -366,-280,0,0 | -0.1906,-0.2593,0.0,0.0 | 0 |  |
| 10 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel-shield | CanvasPanel | (0,0)-(0,0) | -200,-123,390,90 | -566,-403,390,90 | -0.2948,-0.3731,0.2031,0.0833 | 0 |  |
| 11 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;InvalidationBox_shield | InvalidationBox | (0,0)-(0,0) | 0,0,390,90 | -566,-403,390,90 | -0.2948,-0.3731,0.2031,0.0833 | 0 |  |
| 12 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_107 | CanvasPanel | (0,0)-(0,0) | 0,0,0,0 | -566,-403,0,0 | -0.2948,-0.3731,0.0,0.0 | 0 |  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;shield_Bar | ProgressBar | (0,0)-(0,0) | 0,0,390,90 | -566,-403,390,90 | -0.2948,-0.3731,0.2031,0.0833 | 0 |  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;shield_net_Bar | ProgressBar | (0,0)-(0,0) | 0,0,390,90 | -566,-403,390,90 | -0.2948,-0.3731,0.2031,0.0833 | 0 |  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;shield_edge | Image | (0,0)-(0,0) | 0,0,390,90 | -566,-403,390,90 | -0.2948,-0.3731,0.2031,0.0833 | 0 |  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_shield_curent | CanvasPanel | (0,0)-(0,0) | 0,28,380,20 | -566,-375,380,20 | -0.2948,-0.3472,0.1979,0.0185 | 0 |  |
| 14 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HorizontalBox_shield_text | HorizontalBox | (0,0)-(0,0) | 0,0,380,20 | -566,-375,380,20 | -0.2948,-0.3472,0.1979,0.0185 | 0 |  |
| 15 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_shield_current | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -566,-375,0,0 | -0.2948,-0.3472,0.0,0.0 | 0 | 0 |
| 15 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_359 | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -566,-375,0,0 | -0.2948,-0.3472,0.0,0.0 | 0 | / |
| 15 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_shield_max | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -566,-375,0,0 | -0.2948,-0.3472,0.0,0.0 | 0 | 0 |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel-shield_angle | CanvasPanel | (0,0)-(0,0) | -80,-64,80,80 | -646,-467,80,80 | -0.3365,-0.4324,0.0417,0.0741 | 0 |  |
| 14 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Image_shield_angle | Image | (0,0)-(0,0) | 0,8,70,100 | -646,-459,70,100 | -0.3365,-0.425,0.0365,0.0926 | 0 |  |
| 14 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HorizontalBox_576 | HorizontalBox | (0,0)-(0,0) | -12,-35,35,15 | -658,-502,35,15 | -0.3427,-0.4648,0.0182,0.0139 | 0 |  |
| 15 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text-shield_angle | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -658,-502,0,0 | -0.3427,-0.4648,0.0,0.0 | 0 | 240 |
| 15 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text-shield_angle2 | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -658,-502,0,0 | -0.3427,-0.4648,0.0,0.0 | 0 | ° |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel-time | CanvasPanel | (0,0)-(0,0) | -140,-64,80,80 | -706,-467,80,80 | -0.3677,-0.4324,0.0417,0.0741 | 0 |  |
| 14 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Image_time | Image | (0,0)-(0,0) | 0,-4,70,70 | -706,-471,70,70 | -0.3677,-0.4361,0.0365,0.0648 | 0 |  |
| 14 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Image_time_anim | Image | (0,0)-(0,0) | 0,-4,70,70 | -706,-471,70,70 | -0.3677,-0.4361,0.0365,0.0648 | 0 |  |
| 14 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HorizontalBox_time_box | HorizontalBox | (0,0)-(0,0) | -20,-35,50,15 | -726,-502,50,15 | -0.3781,-0.4648,0.026,0.0139 | 0 |  |
| 15 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text-time | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -726,-502,0,0 | -0.3781,-0.4648,0.0,0.0 | 0 | 12 |
| 15 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text-time_2 | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -726,-502,0,0 | -0.3781,-0.4648,0.0,0.0 | 0 | K |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel-pack | CanvasPanel | (0,0)-(0,0) | -204,-64,80,80 | -770,-467,80,80 | -0.401,-0.4324,0.0417,0.0741 | 0 |  |
| 14 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Image_pack | Image | (0,0)-(0,0) | 0,8,70,100 | -770,-459,70,100 | -0.401,-0.425,0.0365,0.0926 | 0 |  |
| 14 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HorizontalBox_4 | HorizontalBox | (0,0)-(0,0) | -20,-35,35,15 | -790,-502,35,15 | -0.4115,-0.4648,0.0182,0.0139 | 0 |  |
| 15 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text-pack_current | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -790,-502,0,0 | -0.4115,-0.4648,0.0,0.0 | 0 | 11 |
| 15 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text-pack2 | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -790,-502,0,0 | -0.4115,-0.4648,0.0,0.0 | 0 | / |
| 15 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text-pack_max | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -790,-502,0,0 | -0.4115,-0.4648,0.0,0.0 | 0 | 50 |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel-shield_angle_1 | CanvasPanel | (0,0)-(0,0) | -20,-64,80,80 | -586,-467,80,80 | -0.3052,-0.4324,0.0417,0.0741 | 0 |  |
| 14 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Image_shield_angle_1 | Image | (0,0)-(0,0) | 0,8,70,100 | -586,-459,70,100 | -0.3052,-0.425,0.0365,0.0926 | 0 |  |
| 14 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HorizontalBox_2 | HorizontalBox | (0,0)-(0,0) | -12,-35,35,15 | -598,-502,35,15 | -0.3115,-0.4648,0.0182,0.0139 | 0 |  |
| 15 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text-Armor_DEF_cover | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -598,-502,0,0 | -0.3115,-0.4648,0.0,0.0 | 0 | 240 |
| 15 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text-shield_angle2_1 | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -598,-502,0,0 | -0.3115,-0.4648,0.0,0.0 | 0 | % |
| 10 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel-stamina | CanvasPanel | (0,0)-(0,0) | -200,101.464,390,52 | -566,-178.5,390,52 | -0.2948,-0.1653,0.2031,0.0481 | 0 |  |
| 11 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;InvalidationBox_stamina | InvalidationBox | (0,0)-(0,0) | 0,0,390,52 | -566,-178.5,390,52 | -0.2948,-0.1653,0.2031,0.0481 | 0 |  |
| 12 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel | CanvasPanel | (0,0)-(0,0) | 0,0,0,0 | -566,-178.5,0,0 | -0.2948,-0.1653,0.0,0.0 | 0 |  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;stamina_Bar | ProgressBar | (0,0)-(0,0) | 0,0,390,52 | -566,-178.5,390,52 | -0.2948,-0.1653,0.2031,0.0481 | 0 |  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;stamina_edge | Image | (0,0)-(0,0) | 0,0,390,52 | -566,-178.5,390,52 | -0.2948,-0.1653,0.2031,0.0481 | 0 |  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_shield_curent_1 | CanvasPanel | (0,0)-(0,0) | 0,15,390,20 | -566,-163.5,390,20 | -0.2948,-0.1514,0.2031,0.0185 | 0 |  |
| 14 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HorizontalBox | HorizontalBox | (0,0)-(0,0) | 0,0,390,20 | -566,-163.5,390,20 | -0.2948,-0.1514,0.2031,0.0185 | 0 |  |
| 15 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_stamian_current | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -566,-163.5,0,0 | -0.2948,-0.1514,0.0,0.0 | 0 | 0 |
| 15 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -566,-163.5,0,0 | -0.2948,-0.1514,0.0,0.0 | 0 | / |
| 15 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_stamain_max | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -566,-163.5,0,0 | -0.2948,-0.1514,0.0,0.0 | 0 | 0 |
| 10 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel-HP | CanvasPanel | (0,0)-(0,0) | -200,-28,390,130 | -566,-308,390,130 | -0.2948,-0.2852,0.2031,0.1204 | 0 |  |
| 11 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;InvalidationBox_HP | InvalidationBox | (0,0)-(0,0) | 0,0,390,130 | -566,-308,390,130 | -0.2948,-0.2852,0.2031,0.1204 | 0 |  |
| 12 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_1 | CanvasPanel | (0,0)-(0,0) | 0,0,0,0 | -566,-308,0,0 | -0.2948,-0.2852,0.0,0.0 | 0 |  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HP_Bar | ProgressBar | (0,0)-(0,0) | 0,0,390,130 | -566,-308,390,130 | -0.2948,-0.2852,0.2031,0.1204 | 0 |  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HP_edge | Image | (0,0)-(0,0) | 0,0,390,130 | -566,-308,390,130 | -0.2948,-0.2852,0.2031,0.1204 | 0 |  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_HP_curent | CanvasPanel | (0,0)-(0,0) | 0,42,380,20 | -566,-266,380,20 | -0.2948,-0.2463,0.1979,0.0185 | 0 |  |
| 14 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HorizontalBox_1 | HorizontalBox | (0,0)-(0,0) | 0,0,380,20 | -566,-266,380,20 | -0.2948,-0.2463,0.1979,0.0185 | 0 |  |
| 15 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_HP_1 | Border | (0,0)-(0,0) | 0,0,0,0 | -566,-266,0,0 | -0.2948,-0.2463,0.0,0.0 | 0 |  |
| 15 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_HP_current | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -566,-266,0,0 | -0.2948,-0.2463,0.0,0.0 | 0 | 0 |
| 15 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_1 | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -566,-266,0,0 | -0.2948,-0.2463,0.0,0.0 | 0 | / |
| 15 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_HP_max | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -566,-266,0,0 | -0.2948,-0.2463,0.0,0.0 | 0 | 0 |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_armor_curent | CanvasPanel | (0,0)-(0,0) | 0,25,380,20 | -566,-283,380,20 | -0.2948,-0.262,0.1979,0.0185 | 0 |  |
| 14 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HorizontalBox_armor_text | HorizontalBox | (0,0)-(0,0) | 0,0,380,20 | -566,-283,380,20 | -0.2948,-0.262,0.1979,0.0185 | 0 |  |
| 15 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_HP | Border | (0,0)-(0,0) | 0,0,0,0 | -566,-283,0,0 | -0.2948,-0.262,0.0,0.0 | 0 |  |
| 15 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_armor_current | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -566,-283,0,0 | -0.2948,-0.262,0.0,0.0 | 0 | 0 |
| 15 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_2 | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -566,-283,0,0 | -0.2948,-0.262,0.0,0.0 | 0 | / |
| 15 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_armor_max | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -566,-283,0,0 | -0.2948,-0.262,0.0,0.0 | 0 | 0 |
| 10 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel-armor | CanvasPanel | (0,0)-(0,0) | -193,-17,375,32.5 | -559,-297,375,32.5 | -0.2911,-0.275,0.1953,0.0301 | 0 |  |
| 11 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;InvalidationBox_Armor | InvalidationBox | (0,0)-(0,0) | 0,5,375,32.5 | -559,-292,375,32.5 | -0.2911,-0.2704,0.1953,0.0301 | 0 |  |
| 12 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_armor | CanvasPanel | (0,0)-(0,0) | 0,0,0,0 | -559,-292,0,0 | -0.2911,-0.2704,0.0,0.0 | 0 |  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Armor_Bar | ProgressBar | (0,0)-(0,0) | 0,0,375,32.5 | -559,-292,375,32.5 | -0.2911,-0.2704,0.1953,0.0301 | 0 |  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Armor_start | Border | (0,0)-(0,0) | -186,0,2.5,32.5 | -745,-292,2.5,32.5 | -0.388,-0.2704,0.0013,0.0301 | 0 |  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Armor_End | Border | (0,0)-(0,0) | 186,0,2.5,32.5 | -373,-292,2.5,32.5 | -0.1943,-0.2704,0.0013,0.0301 | 0 |  |
| 10 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel-resistence | CanvasPanel | (0,0)-(0,0) | 245,-37,80,180 | -121,-317,80,180 | -0.063,-0.2935,0.0417,0.1667 | 0 |  |
| 11 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;InvalidationBox_resistence | InvalidationBox | (0,0)-(0,0) | 0,0,80,180 | -121,-317,80,180 | -0.063,-0.2935,0.0417,0.1667 | 0 |  |
| 12 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_274 | CanvasPanel | (0,0)-(0,0) | 0,0,0,0 | -121,-317,0,0 | -0.063,-0.2935,0.0,0.0 | 0 |  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Image_resistence_back | Image | (0,0)-(0,0) | -40,2,17,175 | -161,-315,17,175 | -0.0839,-0.2917,0.0089,0.162 | 0 |  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;resistence_bar | ProgressBar | (0,0)-(0,0) | -18,5,46,168 | -139,-312,46,168 | -0.0724,-0.2889,0.024,0.1556 | 0 |  |
| 10 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border-betwen_shieldHP | Border | (0,0)-(0,0) | -1.31982,-29,395.36,2 | -367.3,-309,395.4,2 | -0.1913,-0.2861,0.2059,0.0019 | 0 |  |
| 10 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border-betwen_shieldHP_1 | Border | (0,0)-(0,0) | 208.464,-29,15.5,2 | -157.5,-309,15.5,2 | -0.082,-0.2861,0.0081,0.0019 | 0 |  |
| 10 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel-ammo | CanvasPanel | (0,0)-(0,0) | -400,-200.631,192,350.631 | -766,-480.6,192,350.6 | -0.399,-0.445,0.1,0.3247 | 0 |  |
| 11 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_ammo_current | TextBlock | (0,0)-(0,0) | 20,-36,0,70 | -746,-516.6,0,70 | -0.3885,-0.4784,0.0,0.0648 | 0 |  |
| 11 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_ammo_pack | TextBlock | (0,0)-(0,0) | 26,76,115,52 | -740,-404.6,115,52 | -0.3854,-0.3747,0.0599,0.0481 | 0 |  |
| 11 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border-betwen_ammo | Border | (0,0)-(0,0) | 36,56,90,6 | -730,-424.6,90,6 | -0.3802,-0.3932,0.0469,0.0056 | 0 |  |
| 11 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_ammo_auto | TextBlock | (0,0)-(0,0) | 8,140,60.7993,14.7251 | -758,-340.6,60.8,14.7 | -0.3948,-0.3154,0.0317,0.0136 | 0 | Auto |
| 11 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Image_bullet | Image | (0,0)-(0,0) | 12,-96,50,50 | -754,-576.6,50,50 | -0.3927,-0.5339,0.026,0.0463 | 0 |  |
| 8 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;RetainerBox_R_phas_count_timer | RetainerBox | (0,0)-(0,0) | -435,-280,800,400 | -831,-670,800,400 | -0.4328,-0.6204,0.4167,0.3704 | 0 |  |
| 9 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel-R2 | CanvasPanel | (0,0)-(0,0) | 0,0,0,0 | -831,-670,0,0 | -0.4328,-0.6204,0.0,0.0 | 0 |  |
| 10 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;resistence_reset_delay | Image | (0,0)-(0,0) | 257,-111,26,26 | -574,-781,26,26 | -0.299,-0.7231,0.0135,0.0241 | 0 |  |
| 10 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;shield_reset_delay | Image | (0,0)-(0,0) | 156,-100,40,40 | -675,-770,40,40 | -0.3516,-0.713,0.0208,0.037 | 0 |  |
| 10 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;stamina_reset_delay | Image | (0,0)-(0,0) | 145,117,26,26 | -686,-553,26,26 | -0.3573,-0.512,0.0135,0.0241 | 0 |  |
| 10 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_bandage | CanvasPanel | (0,0)-(0,0) | 242,95,90,90 | -589,-575,90,90 | -0.3068,-0.5324,0.0469,0.0833 | 0 |  |
| 11 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;bandage_delay | Image | (0,0)-(0,0) | 0,0,90,90 | -589,-575,90,90 | -0.3068,-0.5324,0.0469,0.0833 | 0 |  |
| 11 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Image_bondage | Image | (0,0)-(0,0) | 0,0,80,80 | -589,-575,80,80 | -0.3068,-0.5324,0.0417,0.0741 | 0 |  |
| 11 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;bandage_count | TextBlock | (0,0)-(0,0) | 24,-44,20,20 | -565,-619,20,20 | -0.2943,-0.5731,0.0104,0.0185 | 0 | 10 |
| 7 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;RetainerBox_R_phas_keyboard | RetainerBox | (0,0)-(0,0) | -200,-680,320,360 | -596,-1070,320,360 | -0.3104,-0.9907,0.1667,0.3333 | 0 |  |
| 8 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_keyboard_main | CanvasPanel | (0,0)-(0,0) | 0,0,0,0 | -596,-1070,0,0 | -0.3104,-0.9907,0.0,0.0 | 0 |  |
| 9 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_keyboard | CanvasPanel | (0,0)-(0,0) | -210,0,130,360 | -806,-1070,130,360 | -0.4198,-0.9907,0.0677,0.3333 | 0 |  |
| 10 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_keyboard_trans | CanvasPanel | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 |  |
| 11 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;VerticalBox_keyboard | VerticalBox | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 |  |
| 12 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HorizontalBox_weapon_switch | HorizontalBox | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 |  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_kb_name_weapon_switch | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 | 切武器 :  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_kb_key_weapon_switch | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 |  |
| 12 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HorizontalBox_weapon_hold | HorizontalBox | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 |  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_kb_name_weapon_hold | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 | 收武器 :  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_kb_key_weapon_hold | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 |  |
| 12 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HorizontalBox_view | HorizontalBox | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 |  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_kb_name_view | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 | 切视角 :  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_kb_key_view | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 |  |
| 12 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_175 | Border | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 |  |
| 12 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HorizontalBox_melee | HorizontalBox | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 |  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_kb_name_melee | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 | 近战 :  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_kb_key_melee | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 |  |
| 12 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HorizontalBox_skill | HorizontalBox | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 |  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_kb_name_skill | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 | 技能 :  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_kb_key_skill | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 |  |
| 12 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HorizontalBox_Uskill | HorizontalBox | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 |  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_kb_name_Uskill | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 | 必杀 :  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_kb_key_Uskill | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 |  |
| 12 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border | Border | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 |  |
| 12 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HorizontalBox_flashlight | HorizontalBox | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 |  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_kb_name_flashlight | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 | 手电 :  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_kb_key_flashlight | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 |  |
| 12 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HorizontalBox_bandage | HorizontalBox | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 |  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_kb_name_bandage | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 | 绷带 :  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_kb_key_bandage | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 |  |
| 12 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HorizontalBox_food | HorizontalBox | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 |  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_kb_name_food | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 | 食物 :  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_kb_key_food | TextBlock | (0,0)-(0,0) | 0,0,0,0 | -806,-1070,0,0 | -0.4198,-0.9907,0.0,0.0 | 0 |  |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_UI_L_main | CanvasPanel | (0,0)-(0,0) | 332,-393,668.983,780.352 | 332,-393,669,780.4 | 0.1729,-0.3639,0.3484,0.7225 | 0 |  |
| 7 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;RetainerBox_L_main | RetainerBox | (0,0)-(0,0) | 348.22,-365.28,722.179,831.803 | 680.2,-758.3,722.2,831.8 | 0.3543,-0.7021,0.3761,0.7702 | 0 |  |
| 8 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_L1 | CanvasPanel | (0,0)-(0,0) | 0,0,0,0 | 680.2,-758.3,0,0 | 0.3543,-0.7021,0.0,0.0 | 0 |  |
| 9 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_L | CanvasPanel | (0,0)-(0,0) | 250,-276,486,452 | 930.2,-1034.3,486,452 | 0.4845,-0.9577,0.2531,0.4185 | 0 |  |
| 10 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;InvalidationBox_EXP | InvalidationBox | (0,0)-(0,0) | 196,-201.014,307.552,404.436 | 1126.2,-1235.3,307.6,404.4 | 0.5866,-1.1438,0.1602,0.3745 | 0 |  |
| 11 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_1158 | CanvasPanel | (0,0)-(0,0) | 0,0,0,0 | 1126.2,-1235.3,0,0 | 0.5866,-1.1438,0.0,0.0 | 0 |  |
| 12 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;EXP_Bar | ProgressBar | (0,0)-(0,0) | 12,2,180,250 | 1138.2,-1233.3,180,250 | 0.5928,-1.1419,0.0938,0.2315 | 0 |  |
| 12 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;EXP_edge | Image | (0,0)-(0,0) | 12,2,180,250 | 1138.2,-1233.3,180,250 | 0.5928,-1.1419,0.0938,0.2315 | 0 |  |
| 12 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_EXP_text | TextBlock | (0,0)-(0,0) | 204,292,67.6667,0 | 1330.2,-943.3,67.7,0 | 0.6928,-0.8734,0.0352,0.0 | 0 | 01% |
| 10 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;InvalidationBox_point_skill | InvalidationBox | (0,0)-(0,0) | 300,-125.307,50,50 | 1230.2,-1159.6,50,50 | 0.6407,-1.0737,0.026,0.0463 | 0 |  |
| 11 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_154 | CanvasPanel | (0,0)-(0,0) | 0,0,0,0 | 1230.2,-1159.6,0,0 | 0.6407,-1.0737,0.0,0.0 | 0 |  |
| 12 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Image_point_skill_FX | Image | (0,0)-(0,0) | 0,0,50,50 | 1230.2,-1159.6,50,50 | 0.6407,-1.0737,0.026,0.0463 | 0 |  |
| 12 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Image_point_skill | Image | (0,0)-(0,0) | 0,0,50,50 | 1230.2,-1159.6,50,50 | 0.6407,-1.0737,0.026,0.0463 | 0 |  |
| 12 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_point_skill | TextBlock | (0,0)-(0,0) | 1,-7,30,21 | 1231.2,-1166.6,30,21 | 0.6413,-1.0802,0.0156,0.0194 | 0 | 9 |
| 10 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;InvalidationBox_point_state | InvalidationBox | (0,0)-(0,0) | 300,-195.307,50,50 | 1230.2,-1229.6,50,50 | 0.6407,-1.1385,0.026,0.0463 | 0 |  |
| 11 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_484 | CanvasPanel | (0,0)-(0,0) | 0,0,0,0 | 1230.2,-1229.6,0,0 | 0.6407,-1.1385,0.0,0.0 | 0 |  |
| 12 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Image_point_state_FX | Image | (0,0)-(0,0) | 0,0,50,50 | 1230.2,-1229.6,50,50 | 0.6407,-1.1385,0.026,0.0463 | 0 |  |
| 12 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Image_point_state | Image | (0,0)-(0,0) | 0,0,50,50 | 1230.2,-1229.6,50,50 | 0.6407,-1.1385,0.026,0.0463 | 0 |  |
| 12 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_point_state | TextBlock | (0,0)-(0,0) | 1,-7,30,21 | 1231.2,-1236.6,30,21 | 0.6413,-1.145,0.0156,0.0194 | 0 | 9 |
| 10 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_1272 | CanvasPanel | (0,0)-(0,0) | 40,-426.614,305.262,427.644 | 970.2,-1460.9,305.3,427.6 | 0.5053,-1.3527,0.159,0.396 | 0 |  |
| 11 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Image_player_profile | Image | (0,0)-(0,0) | -12,-24,230,230 | 958.2,-1484.9,230,230 | 0.4991,-1.3749,0.1198,0.213 | 0 |  |
| 11 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_650 | CanvasPanel | (0,0)-(0,0) | 70,354,240,46 | 1040.2,-1106.9,240,46 | 0.5418,-1.0249,0.125,0.0426 | 0 |  |
| 12 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;HorizontalBox_158 | HorizontalBox | (0,0)-(0,0) | 0,0,0,0 | 1040.2,-1106.9,0,0 | 0.5418,-1.0249,0.0,0.0 | 0 |  |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_player_name | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 1040.2,-1106.9,0,0 | 0.5418,-1.0249,0.0,0.0 | 0 | AYA |
| 13 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;VerticalBox_471 | VerticalBox | (0,0)-(0,0) | 0,0,0,0 | 1040.2,-1106.9,0,0 | 0.5418,-1.0249,0.0,0.0 | 0 |  |
| 14 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_player_name_2 | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 1040.2,-1106.9,0,0 | 0.5418,-1.0249,0.0,0.0 | 0 | kazami |
| 14 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;TextBlock_player_LV | TextBlock | (0,0)-(0,0) | 0,0,0,0 | 1040.2,-1106.9,0,0 | 0.5418,-1.0249,0.0,0.0 | 0 | LV.70 |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_compass | CanvasPanel | (0,0)-(0,0) | 0,25,500,50 | 0,25,500,50 | 0.0,0.0231,0.2604,0.0463 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_Background | Border | (0,0)-(0,0) | 0,0,0,0 | 0,25,0,0 | 0.0,0.0231,0.0,0.0 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_Compas | Border | (0,0)-(0,0) | 0,0,0,0 | 0,25,0,0 | 0.0,0.0231,0.0,0.0 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_mark | Border | (0,0)-(0,0) | 0,30,8,8 | 0,55,8,8 | 0.0,0.0509,0.0042,0.0074 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_buff | CanvasPanel | (0,0)-(0,0) | -600,75,600,315 | -600,75,600,315 | -0.3125,0.0694,0.3125,0.2917 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;RetainerBox_buff | RetainerBox | (0,0)-(0,0) | 0,0,0,0 | -600,75,0,0 | -0.3125,0.0694,0.0,0.0 | 0 |  |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_buff_inside | CanvasPanel | (0,0)-(0,0) | 0,0,0,0 | -600,75,0,0 | -0.3125,0.0694,0.0,0.0 | 0 |  |
| 7 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;InvalidationBox_buff | InvalidationBox | (0,0)-(0,0) | 0,0,70.5,0 | -600,75,70.5,0 | -0.3125,0.0694,0.0367,0.0 | 0 |  |
| 8 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;ScrollBox_buff | ScrollBox | (0,0)-(0,0) | 0,0,0,0 | -600,75,0,0 | -0.3125,0.0694,0.0,0.0 | 0 |  |
| 9 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;WrapBox_buff | WrapBox | (0,0)-(0,0) | 0,0,0,0 | -600,75,0,0 | -0.3125,0.0694,0.0,0.0 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_quest_main | CanvasPanel | (0,0)-(0,0) | 0,288,310,330 | 0,288,310,330 | 0.0,0.2667,0.1615,0.3056 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasQS_main_QS_UI | CanvasPanel | (0,0)-(0,0) | 0,0,0,0 | 0,288,0,0 | 0.0,0.2667,0.0,0.0 | 0 |  |
| 6 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasQS_main | CanvasPanel | (0,0)-(0,0) | 0,0,310,310 | 0,288,310,310 | 0.0,0.2667,0.1615,0.287 | 0 |  |
| 7 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_QS_01 | Border | (0,0)-(0,0) | 24,8,20,20 | 24,296,20,20 | 0.0125,0.2741,0.0104,0.0185 | 0 |  |
| 7 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_QS_name_01 | TextBlock | (0,0)-(0,0) | 52,8,256,25 | 52,296,256,25 | 0.0271,0.2741,0.1333,0.0231 | 0 |  |
| 7 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_QS_simple_01 | TextBlock | (0,0)-(0,0) | 52,36,250,50 | 52,324,250,50 | 0.0271,0.3,0.1302,0.0463 | 0 |  |
| 7 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_QS_02 | Border | (0,0)-(0,0) | 24,112,20,20 | 24,400,20,20 | 0.0125,0.3704,0.0104,0.0185 | 0 |  |
| 7 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_QS_name_02 | TextBlock | (0,0)-(0,0) | 52,112,256,25 | 52,400,256,25 | 0.0271,0.3704,0.1333,0.0231 | 0 |  |
| 7 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_QS_simple_02 | TextBlock | (0,0)-(0,0) | 52,140,250,50 | 52,428,250,50 | 0.0271,0.3963,0.1302,0.0463 | 0 |  |
| 7 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Border_QS_03 | Border | (0,0)-(0,0) | 24,220,20,20 | 24,508,20,20 | 0.0125,0.4704,0.0104,0.0185 | 0 |  |
| 7 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_QS_name_03 | TextBlock | (0,0)-(0,0) | 52,220,256,25 | 52,508,256,25 | 0.0271,0.4704,0.1333,0.0231 | 0 |  |
| 7 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;Text_QS_simple_03 | TextBlock | (0,0)-(0,0) | 52,248,250,50 | 52,536,250,50 | 0.0271,0.4963,0.1302,0.0463 | 0 |  |
| 4 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;CanvasPanel_mini_map | CanvasPanel | (0,0)-(0,0) | 32,32,230,230 | 32,32,230,230 | 0.0167,0.0296,0.1198,0.213 | 0 |  |
| 5 | &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;UI_MINI_map_main | UI_MINI_map_main_C | (0,0)-(0,0) | 0,0,230,230 | 32,32,230,230 | 0.0167,0.0296,0.1198,0.213 | 0 |  |

## W_crosshair_type

> 这是 **Actor 蓝图**（3D HUD，使用 Plane/HoloVfx 组件），不是 UMG Widget，因此没有 2D 布局数据。

## W_overall_UI

| depth | widget | class | anchor | offset(l,t,w,h) | rect@1920x1080 | norm(x,y,w,h) | z | 显示文本 |
| ---: | --- | --- | --- | --- | --- | --- | ---: | --- |
| 0 | CanvasPanel_0 | CanvasPanel |  | 0,0,0,0 | 0,0,0,0 | 0.0,0.0,0.0,0.0 | 0 |  |
| 1 | &nbsp;&nbsp;CanvasPanel_achi | CanvasPanel | (0,0)-(0,0) | -256,100,250,80 | -256,100,250,80 | -0.1333,0.0926,0.1302,0.0741 | 0 |  |
| 2 | &nbsp;&nbsp;&nbsp;&nbsp;BackgroundBlur_achi | BackgroundBlur | (0,0)-(0,0) | 0,0,0,0 | -256,100,0,0 | -0.1333,0.0926,0.0,0.0 | 0 |  |
| 2 | &nbsp;&nbsp;&nbsp;&nbsp;Border_achi_BG_01 | Border | (0,0)-(0,0) | 0,0,0,0 | -256,100,0,0 | -0.1333,0.0926,0.0,0.0 | 0 |  |
| 2 | &nbsp;&nbsp;&nbsp;&nbsp;Border_achi_icon | Border | (0,0)-(0,0) | 12,24,32,32 | -244,124,32,32 | -0.1271,0.1148,0.0167,0.0296 | 0 |  |
| 2 | &nbsp;&nbsp;&nbsp;&nbsp;Border_achi_block | Border | (0,0)-(0,0) | 0,0,3,80 | -256,100,3,80 | -0.1333,0.0926,0.0016,0.0741 | 0 |  |
| 2 | &nbsp;&nbsp;&nbsp;&nbsp;TextBlock_achi_get | TextBlock | (0,0)-(0,0) | 12,6,60,15 | -244,106,60,15 | -0.1271,0.0981,0.0312,0.0139 | 0 | 解锁成就: |
| 2 | &nbsp;&nbsp;&nbsp;&nbsp;TextBlock_achi_name | TextBlock | (0,0)-(0,0) | 52,12,190,22 | -204,112,190,22 | -0.1062,0.1037,0.099,0.0204 | 0 |  |
| 2 | &nbsp;&nbsp;&nbsp;&nbsp;TextBlock_achi_unlock_info | TextBlock | (0,0)-(0,0) | 52,36,190,35 | -204,136,190,35 | -0.1062,0.1259,0.099,0.0324 | 0 |  |

