# 资源生成脚本

这些脚本程序化生成占位美术，避免手绘 16×16 像素图。生成结果已提交，
脚本保留是为了可复现（改配色/尺寸后重跑）。

| 脚本 | 产出 |
| --- | --- |
| `gen_items.py` | 9 张物品图标 + 2 张方块贴图（`assets/g2xmc/textures/item|block`） |
| `gen_necro.py` | 尸变体皮肤与骨骼贴图（`textures/entity`） |
| `gen_icon.py` | 模组图标 `assets/g2xmc/icon.png`（128×128） |

用法：在仓库根目录执行 `python tools/assets/gen_items.py`。
仅依赖标准库（zlib/struct），不需要 Pillow。

> 26.2 起物品还需要 `assets/<ns>/items/<id>.json` 模型定义（指向 `models/item/<id>.json`），
> 只写 `models/item` 会让物品在游戏里显示为紫黑方块。
