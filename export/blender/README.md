# 尸变体模型导出（Blender）

## 这里有什么

| 文件 | 内容 |
| --- | --- |
| `<mob>.json` | **权威数据**：部件层级、骨骼枢轴、旋转、立方体尺寸（单位 1/16 格） |
| `<mob>.obj` | 由 JSON 生成的网格，可直接拖进 Blender 看形体 |
| `blender_import.py` | Blender 脚本：一键生成**骨架 + 蒙皮网格** |
| `json_to_obj.py` | 离线 JSON → OBJ 转换器（改完 JSON 可重跑） |
| `textures/necromorph*.png` | 我们当前的异化皮肤，作为贴图参考 |

已包含：`zombie`、`skeleton`、`spider`、`creeper`、`enderman`、`player`。

## 为什么不能"直接从原版资源导出"

Minecraft 的生物模型**不是模型文件**，而是在代码里用 `LayerDefinition` / `CubeListBuilder`
现搭出来的（`HumanoidModel.createMesh()` 之类）。资源包里只有**贴图**，没有 `.json`/`.obj`/`.fbx`。

所以唯一忠实的来源是"运行时烘焙后的结果"。`<mob>.json` 就是这么来的：客户端把
`EntityModelSet.bakeLayer(...)` 的部件树 dump 出来，包含了真实的枢轴与立方体。

复现导出：

```bash
G2XMC_EXPORT=1 ./gradlew runClient   # 进任意世界后生成 run/client/g2xmc_export/*.json
```

## 怎么用

1. Blender 4.x → Scripting → Open → 选 `blender_import.py` → Run Script。
2. 场景里会出现集合 `g2xmc_models`，每个模型一套：
   - `<name>_rig`：骨架，一根骨对应一个部件，父子关系保留；
   - `<name>`：网格，每个部件一个顶点组（权重 1.0），已挂 Armature 修改器。
3. 骨骼名就是 Minecraft 的部件名（`head` / `body` / `right_arm` / `left_arm` /
   `right_leg` / `left_leg` / `hat` …）。**改名会导致部件对不上**。

坐标系：JSON 里是 Minecraft 模型空间（Y 向下）；脚本和 OBJ 已翻转成 Blender 的 Y 向上，
单位是 1/16 格（一个 8×8×8 的头 = 0.5×0.5×0.5）。

## 改造建议（针对"双臂变触须"）

- 保留 `head` / `body` / `legs` 骨骼与权重，只重做 `right_arm` / `left_arm` 的网格；
- 触须建议分 3–4 段，每段单独一根骨（`arm_r_01..03`），这样游戏里可以做真正的弯曲动画；
- 若新增骨骼，请一并给出"骨骼名 → 父骨骼"的列表，我们按同样结构写回 `LayerDefinition`。

## 贴图

OBJ 不带 UV（Minecraft 的立方体 UV 是运行时映射的）。两种做法：

1. 用原版 64×64 皮肤布局重新展 UV（最适合保持像素风）；
2. 或者按新模型重新画一张贴图，我们按你的 UV 输出。

当前 `textures/necromorph*.png` 是基于原版布局重上色的，可直接作为参考底图。
