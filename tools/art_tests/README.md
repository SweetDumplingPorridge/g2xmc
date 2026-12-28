# 美术工具的干净交接

此分支从主分支建立，只迁移独立的图标前处理与后处理脚本，另附 HUD 数值投影与合成测试。不包含图标模型、批处理运行器、参考图、原作文本或 HUD 原始导出。其他旧分支的工具尚未迁移；本分支不修改旧 PR 或其历史。

## HUD 测量

使用美术组**已有的本地** `hud_layout.json`。不需要重新提取游戏数据、读取 LocRes 或上传输入。仓库根目录下的 `out/` 已被 Git 忽略；下面的输出必须是新文件，工具不会覆盖已存在的文件。

```text
python tools/gameplay/decoded/hud_geometry.py out/hud_layout.json out/hud_geometry.json
```

输出按输入组顺序保留深度和数字字段，不保留组名、控件名、标签、本地化键、文本或推算屏幕坐标。UMG 槽位偏移是相对父级的；拉伸锚点下的 R/B 并非宽高。实际尺寸、视角切换与屏幕位置，以实机对照为准。

可独立记录的设计测量（原作 1.0.52、1920×1080 设计画布）：四组白色读数父级内水平偏移差为 0 / 64 / 124 / 184，双弧名义直径为 180 / 140。390×90 是整个护盾框槽位矩形，不是末端厚角的尺寸。

## 独立图标处理

使用 Pillow 和自行绘制或有权使用的本地图像。前处理从平涂背景截取轮廓，输出参考底板及轮廓图；后处理从有平涂背景的候选生成 16×16。它们不是生图模型，也不保证风格验收。示例将生成物留在被忽略的 `out/`：

```text
python -m pip install Pillow
python tools/icons/prep_reference.py out/local_input.png --out-plate out/guide.png --out-sprite16 out/guide16.png
python tools/icons/postprocess.py out/local_candidate.png out/candidate16.png --colours 16
python -m unittest discover -s tools/art_tests -v
```

测试全用合成几何和图形，不读取游戏、模型文件或仓库外的参考数据。缺少 Pillow 时只跑 HUD 测试。
