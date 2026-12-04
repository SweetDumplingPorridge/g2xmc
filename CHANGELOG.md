# Changelog

格式参考 [Keep a Changelog](https://keepachangelog.com/)，版本遵循 `0.MINOR.PATCH`。

## [0.1.0-slice] — 2026-12-04

首个可玩切片：能进世界、选角色、开枪、放技能、被尸变体追。

### Added

- 双角色：射命丸文（+10% 移速 / 疾风突进 / 风刃）、犬走椛（+4 HP +2 护甲 / 铁壁 / 盾击）
- 每角色独立存档（`PlayerProfile` + `CharacterState`，Attachment + Codec，死亡不掉）
- 等级曲线 1–100、技能点/属性点、满级归返 + 扬升
- 轻型手枪：12 发弹匣、6t 射速、30t 换弹、32 格 hitscan、噪音
- 装备：野战外套/长裤/靴、幸运护符；弹药原料/值钱杂物/技术资料
- 尸变体：5 个身体类型（僵尸/骷髅/蜘蛛/苦力怕/末影人），保留来源 AI
- 死亡转化：神印半径内或死于尸变体之手
- 神印结构：主世界/下界/末地生成，刷怪笼、精英守卫、战利品箱
- 神印召唤：成功 20–60 分钟，失败 1 分钟；同神印上限 8
- 夜间/雷暴巡逻队，按区域等级 0–3 出兵
- 精英体型缩放 + 首领 BossBar
- 命令：`/g2 character|info|level|state|skill|kit|spawn|marker|convert|noise`
- 单测 12 项、GameTest 8 项、GitHub Actions 构建与 GameTest 工作流
- Blender 导出：`export/blender/`（6 套骨骼/网格 JSON + OBJ + 导入脚本）

### Added (post-slice)

- 弹药铸造机：右键消耗 3 份弹药原料产出 6 发轻型弹药
- 开枪/换弹的动作栏反馈
- HUD：右下角弹药计数、左下角技能冷却倒计时（服务端下发冷却包）
- 技能点消费：技能默认锁定，`/g2 skill unlock <id>` 花 1 点解锁，新角色初始 2 点
- 神印改为真正的 worldgen structure（自定义 `StructureType` + 程序化片段），
  三个维度各自的结构与 structure_set，取代区块加载放置
- 尸变体刷怪笼方块：玩家 16 格内每 10–20 秒产出 1 只，本地上限 6
- 自然神印首次被靠近时生成 1 近战精英 + 1 远程精英守卫
- `/g2 locate`：按结构标签查找最近神印，便于抽查生成质量
- 修复：26.2 物品模型定义 `assets/g2xmc/items/*.json` 缺失导致所有物品显示紫黑方块

### Known issues

- 畸变肢体未实现，尸变体暂以异化皮肤区分（待外部模型）
- 神印结构用区块加载放置，不参与 `/locate structure`
- 苦力怕变体爆炸仍破坏方块
