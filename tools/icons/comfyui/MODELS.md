# 权重与版本锁定

不进 git 的文件在此登记。**不要**把权重提交到仓库。

## 主路径：pixy（现行）

| 项 | 值 |
| --- | --- |
| 仓库 | `harryfrz/pixy`，revision `998569306844…` |
| 许可 | **MIT**（含代码与权重；随附 CLIP 编码器保留其自身 MIT 声明） |
| 规模 | 约 40M 参数 |
| 权重 | `pytorch/model.safetensors`，159.7 MB |
| SHA-256 | `c9f2758d0f80423621ff4484ccf284d3a1c366a940913001dc93bbab1f8c79f8` |
| 落位 | `D:\G2AI\pixy\`（`pytorch/` + `config.json` + `meta.json`） |
| 文本编码器 | `openai/clip-vit-base-patch32`（MIT，首次运行由 transformers 拉取） |
| 版本标记 | `step8000`（见 `meta.json`） |
| 输出 | 原生 16×16，调色板受限（≤32 色 + 透明） |
| 训练数据 | `Angais/pixel-art-atlas-1.4m`（CC0；其卡片注明 CC0 不覆盖 Krea 2 社区许可，商用前需自行核对） |

下载源：`https://hf-mirror.com/harryfrz/pixy/resolve/main/…`
（直连 huggingface.co 在本机超时；镜像文件以 SHA-256 校验一致）

运行环境：ComfyUI 便携包自带的 Python 3.13.14 + torch 2.14.1+cu130 + transformers 5.21.0。
`HF_ENDPOINT=https://hf-mirror.com` 必须设置，否则 CLIP 下载超时。

## 对照路径：SDXL + LoRA（保留，不作主路径）

| 项 | 值 |
| --- | --- |
| ComfyUI | `v0.47.0`，包 SHA-256 `8ab3f3f2…ed8153`（2010.3 MiB） |
| 解压位置 | `D:\G2AI\ComfyUI_windows_portable` |
| SDXL Base | `sd_xl_base_1.0.safetensors`，6616.7 MB，SHA-256 `31e35c80…f7e5b`，OpenRAIL++-M |
| 像素 LoRA | `pixel-art-sdxl-lora.safetensors`，177.3 MB，SHA-256 `acbae146…3c297` |
| 平涂/贴纸 LoRA | `sdxl-sticker-sheet-lora.safetensors`，29.0 MB，SHA-256 `4fea3ae9…7f470b`，MIT |
| 结论 | 在 16×16 目标上不可用：768 下等效约 384 格细节，无法降采样；512 下 8 GB 显存换页严重（单件 130–310 s） |

## 网络说明

- `huggingface.co` 直连超时，统一走 `hf-mirror.com`。
- 大文件用 8 线程 Range 分块（单连接会被限速到接近 0）。
- 代理端口随 iKuuu 客户端重启变化（见过 12000 / 12001），脚本不绑定代理。
