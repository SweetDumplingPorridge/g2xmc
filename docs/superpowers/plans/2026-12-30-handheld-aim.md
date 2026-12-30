# 手持武器转向、枪口出射和浮动准星实施计划

> **给执行者**　使用 `executing-plans` 逐项落实，用下列复选框跟踪结果。本文件只确定下一批方案。Beta 3 保持即时指向和 D226 的掩体检查。

**目标**　转动鼠标时视角立即响应。小淡点表示视线中心，亮准星跟着枪口走。玩家提前扣扳机，子弹就按当时的朝向飞。对准近处敌人并停稳后，两点重合。枪口顶到墙时，亮准星跟着墙面上的遮挡点走。

**结构**　服务端保存玩家当前手持武器的方向，客户端用同一套几何计算预测，模型和 HUD 读取同一帧结果。准星表示无散布射线与场景的第一个交点。命中、弹药、暴击和友伤仍由服务端结算。

**环境**　Minecraft Java 26.2，Fabric，Java 25，20 个逻辑刻每秒。沿用原版渲染接口，不加依赖。不得启动玩家的真实安装。以下 Java 路径相对于 `src/main/java/dev/g2xmc/`，客户端相对于 `src/client/java/dev/g2xmc/`，资源相对于 `src/main/resources/data/g2xmc/`，JUnit 相对于 `src/test/java/dev/g2xmc/`。

## 适用边界

| 操作 | 下批计划 |
| --- | --- |
| 玩家普通枪械、双左轮、倒地副武器 | 受转速限制。双左轮各自向同一目标收敛，按下一发手别显示落点 |
| 普通照相机与普通双重曝光 | 用镜头中心和实际光轴算取景锥、遮挡、闪光和距离。保留照片群伤、角度与硬射程 |
| 主动、必杀、临时武器、AI 的普通攻击和技能 | 保留原路径。文的高速摄影、天子的开天与必杀、幽香的魔炮与外骨骼优先于所持武器判断 |
| 手动近战、自动挥剑、藤蔓、普通 MC 操作 | 不参与武器转向。保持现有目标限制和 D227 友伤规则 |

## 九种武器的手感

[《绝地潜兵 2》战斗维基](https://helldivers.wiki.gg/wiki/Ergonomics)区分视线中心和表示枪口朝向的空心圆，举例用 65 的解放者、90 的防卫者对比 25～30 的低工效武器。[Radekin-36 的五档对照](https://www.youtube.com/watch?v=xNDBGRnv1po)能看到低工效时移动中的空心圆落后，镜头本身仍能自由转动。已检查约 0:05 的低档和 0:49 的高档画面。两段输入速度、镜头视野和转角缺少统一标尺，不能从画面像素直接推算每秒度数。

### 选枪与数值口径

2026-12-30 核对下表各武器页面的 Base Ergonomics 和 Handling 下的 Ergonomics。取后者为首版 MC 的 E，另列前者备查。现有 `gameplay/weapons.json` 导入的六个 G2 字段没有工效。参照枪由本项目按用途选定。右三列为 **MC 试调结果**，没有查到可核验的潜兵内部转速函数。表内时间指瞬间改变视线后，枪口中心第一次到目标方向 1° 以内的模拟耗时，不含输入、开镜、网络、换枪和后坐。

| 本项目 | 潜兵参照 | 基础 | 采用 E | 上限 °/秒 | 上限 °/刻 | 60° / 90° / 180° 毫秒 |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| 轻型手枪 `light_pistol` | [P-2 Peacemaker](https://helldivers.wiki.gg/wiki/P-2_Peacemaker) | 100 | 100 | 720.0 | 36.00 | 100 / 150 / 250 |
| 重型手枪 `pistol_heavy` | [P-113 Verdict](https://helldivers.wiki.gg/wiki/P-113_Verdict) | 100 | 100 | 720.0 | 36.00 | 100 / 150 / 250 |
| 冲锋枪 `smg` | [SMG-37 Defender](https://helldivers.wiki.gg/wiki/SMG-37_Defender) | 90 | 90 | 626.8 | 31.34 | 100 / 150 / 300 |
| 照相机 `camera` | 借用冲锋枪的跟随速度 | — | 90 | 626.8 | 31.34 | 100 / 150 / 300 |
| 双左轮 `revolve` | [P-4 Senator](https://helldivers.wiki.gg/wiki/P-4_Senator) | 75 | 75 | 509.1 | 25.46 | 150 / 200 / 400 |
| 突击步枪 `ar` | [AR-23 Liberator](https://helldivers.wiki.gg/wiki/AR-23_Liberator) | 65 | 65 | 443.2 | 22.16 | 200 / 250 / 450 |
| 霰弹枪 `shotgun` | [SG-8 Punisher](https://helldivers.wiki.gg/wiki/SG-8_Punisher) | 65 | 65 | 443.2 | 22.16 | 200 / 250 / 450 |
| 轻机枪 `lmg` | [M-105 Stalwart](https://helldivers.wiki.gg/wiki/M-105_Stalwart) | 40 | 35 | 292.4 | 14.62 | 300 / 400 / 700 |
| 狙击枪 `rf` | [R-40 Sightliner](https://helldivers.wiki.gg/wiki/R-40_Sightliner) | 40 | 31 | 276.6 | 13.83 | 350 / 450 / 750 |

- [视界者](https://helldivers.wiki.gg/zh/wiki/R-40_Sightliner)默认制退器和十倍镜分别扣 5、4，故取 31。轻机枪按可移动换弹的 M-105 对照，保留其默认 35。两者直接用面板值，不再扣一次潜兵配件。双左轮只取一把参议员的工效，交替开火不翻倍。
- 两把手枪的参考值都是 100。保留现有后坐力和射速差异。照相机在潜兵没有同类，暂按近距离快速取景借用 90。首版不开配件加成，不引入额外盔甲被动，无需追溯更改 G2 原始数据。

### 换算与校准

采用两条能单独调整的规则。大转角由角速度上限约束，视线移动较慢时也保留一点跟随误差。转动视角、枪口转向、开镜进度和射击散布分别处理。不要让这条规则改动鼠标灵敏度或压枪手感。

1. 把五档对照的 0、25、50、75、100 作为试调位置。暂设低端每秒半圈，中档每秒一圈，满工效每秒两圈，用 `ω = 180 × 2^(E/50)` 平滑连接。五档上限约为 180、255、360、509、720 度每秒。直接除以 20 得到每刻角度预算，保留小数。
2. 每刻视线与枪口的球面夹角为 θ。按 `r = 0.8 × (1 − E/100)²` 保留一部分误差。若 `θ × r ≤ 0.1°`，本次允许贴合。否则最多走 `θ × (1 − r)`。两种情况都要再受本刻角度预算限制。这样微调能收稳，快速反向不会过冲，满工效大甩枪仍然需要时间。停止输入后，1° 只是统计标尺，服务端继续收敛到零。
3. 例子取稳定持枪、视线瞬转 90°。视界者第一刻走 13.83°，第五刻还差约 20.84°，第九刻进入 1°，第十一刻贴合。轻型手枪前三刻依次走 36°、36°、18°。若视线每刻持续移动 5°，稳定跟随误差约为 `5r/(1−r)`，视界者约 3.08°，解放者约 0.54°。
4. 复核时使用站立、无增益、默认配件、第三人称瞄准的样本，关掉会加 30 工效的 [Peak Physique](https://helldivers.wiki.gg/wiki/Peak_Physique)。用校准过的水平视野与画面宽度把圆心相对位移换成夹角，记录同时刻的罗盘航向，跨 0° 时先消除 360° 跳变，再相加得到枪口的世界角。排除遮挡、开枪、肩切与切镜。分别记录 60°、90°、180° 和慢速横移，每档左右各五次。单独量中段恒速斜率及镜头停下后尾段相邻 50 ms 的误差比，按中位数更新上限和 r。若输入做不到瞬转，给模拟器重放相同的逐帧视线轨迹。不能拿整段转动时间倒推峰值。以进入 1° 的中位时间相差一刻以内为校准目标。没有可量化录像前保留试调标识。

## 第一批　纯计算与数据

- [ ] 在 JUnit 的 `combat/HandheldAimTest.java` 加下列核心用例，运行 `.\gradlew.bat --offline test --tests '*HandheldAimTest'`，先确认缺少转向计算。补充 `GameplayDataTest.java` 的九个 ID、缺字段、分数和越界用例。

```java
Vec3 origin = new Vec3(0,0,1), goal = new Vec3(1,0,0);
Vec3 dir = origin;
for (int i = 1; i <= 11; i++) {
    dir = HandheldAim.step(dir, goal, 31);
    if (i == 1) assertEquals(13.832, Math.toDegrees(Math.acos(origin.dot(dir))), .01);
    assertEquals(i >= 9, dir.dot(goal) >= Math.cos(Math.toRadians(1)));
}
assertEquals(goal, dir);
```

- [ ] 将采用的 E 写入 `gameplay/weapons.json` 每个 `mc.ergonomics`，更新 `data/WeaponDefinition.Mc`、`data/GameplayData.loadWeapons` 及其构造用例。读取时拒绝缺失、非整数或超出 0～100 的值。新建 `combat/HandheldAim.java`。输入是单位向量，调用处零距离沿用上一方向，按 E 预计算规则中的两个系数可避免重复取幂。

```java
public static Vec3 step(Vec3 from, Vec3 to, int e) {
    double dot = Math.clamp(from.dot(to), -1.0, 1.0);
    double angle = Math.toDegrees(Math.acos(dot));
    double cap = 9.0 * Math.pow(2.0, e / 50.0);
    double q = 1 - e / 100.0;
    double tail = angle * .8 * q * q;
    if (angle <= cap + 1e-9 && tail <= .1) return to;
    double step = Math.toRadians(Math.min(cap, angle - (tail <= .1 ? 0 : tail)));
    Vec3 tangent = to.subtract(from.scale(dot));
    if (tangent.dot(tangent) < 1e-12) {
        Vec3 axis = Math.abs(from.y)<.99 ? new Vec3(0,1,0) : new Vec3(1,0,0);
        tangent = axis.cross(from);
    }
    return from.scale(Math.cos(step)).add(tangent.normalize().scale(Math.sin(step))).normalize();
}
```

- [ ] 复测 0°、60°、180°、179° 跨到 −179°、近垂直与斜向。固定目标前误差应单调下降，反向共线时两端选择同一旋转方向。运行 `.\gradlew.bat --offline build`，通过后提交 `feat: rate limit handheld aim by ergonomics`。

## 第二批　每个服务端刻只转一次

- [ ] 在 `combat/HitscanGameTest.java` 记下 Beta 3 的即时命中基线。在新用例中按 0° 站稳、视线转 90° 后同刻连按开火、切肩和开镜。旧实现会直接对准新目标。目标行为是第一刻视线已到 90°、狙击枪只转 13.83°，同刻失败和成功的额外请求均不再推进。
- [ ] 在 `combat/HandheldAim.java` 的纯函数外，用 `combat/WeaponAimState.java` 保存玩家本次生命、维度、角色、枪 UUID、两手方向、下一发手别及上次推进的服务端刻。沿用 `event/G2Events.java` 的服务端刻和清理入口。只为实际手持且在战斗中的玩家更新，状态不写入枪库或存档。换枪沿用现有朝向，拔枪过程也转动，防止切枪直接对准。收枪期间保留最后方向。换人、重生、跨维度、断线、退出战斗和停服均清理，首次入战按当时视线建立初值。
- [ ] `client/CombatInput.afterMovement` 保留先同步原版视角再发 FIRE 的顺序。复用 `client/ShoulderCamera.shotSide()` 的有符号偏移，第一人称与狭窄回退为 0，肩距变化才补发，每刻最多一次。由 `net/CombatActionPayload.java` 承载意图，`combat/CombatNetwork.java` 校验动作、选中槽和范围，拒绝 −128。服务端从已同步的玩家视线和 `Hitscan.shoulderOffset` 重建参考射线。偏移仅改变参考点，不提供穿过墙的权利。客户端不上传坐标、射线、伤害、命中结果、工效或时间差。

```text
先处理当刻的有效 FIRE 或在刻末补跑，二者共用 advanceOnce
若已处理本刻，复用已有方向
从服务端视线求参考点 T
分别令每只正在使用的手的目标方向为 normalize(T − 该手支点)
每只手从前一刻方向调用 step 一次并保存结果
记录已处理刻，不补算漏掉的历史转角
```

- [ ] 双左轮各自向同一参考点收敛，切肩不切左右手。只在实际打出一发后切换手别。分别测持续按键、空仓、换弹、技能替换、两名持同型号枪的玩家交错射击和同刻重放。验证原有弹耗和射速门槛。每次行为改动运行 `.\gradlew.bat --offline build runGameTest`，通过后提交 `feat: advance player aim once per server tick`。

## 第三批　枪口、光轴与遮挡

- [ ] 在 `combat/HitscanGameTest.java` 增加枪口前一格墙、支点夹在墙内、贴脸实体、半砖、栅栏、左右肩、低姿倒地与换手。保留 `shouldersConvergeAtReticleWithoutFiringFromCover` 的稳态命中与防穿墙断言。先证明从眼睛出射的旧路径会绕过枪口旁的遮挡。
- [ ] 从 `client/CombatHands.java` 和 `mixin/client/CombatAvatarMixin.java` 的模型尺寸量取各枪握持支点 P 和枪管前伸长度 L，按方块单位写入共用武器参数，用站姿和倒地各校准一次。模型读这组偏移。朝向 F 取上一步的结果，得到枪口 M。取景时沿用 `combat/Hitscan.sight`、`trace` 和 `firstHit` 的最近交点，参考点过近时沿用 D226 的前向下限。任何相机位置都不充当出射点。

```text
M = P + L × F
先检查 眼睛 → P → M，忽略射手自身，按路径顺序取第一个遮挡
有遮挡就停在那里，不把枪口平移到遮挡后方
可出射时，预览从 M 沿 F 查首个命中或现有探测上限
实际开火从 M 沿应用一次散布后的 F 发射
```

- [ ] 在 `combat/WeaponSlots.fire`、`combat/WeaponActions.shoot`、`combat/Hitscan.java` 传递同一枪口快照。合法开火才扣弹和触发开火反馈，打墙仍耗弹，HUD 只预测。贴脸实体按原命中和友伤规则结算一次，墙后敌人不吃伤害。有效射程和衰减继续按角色到交点的距离计算，限制远端到原探测范围，保留实弹射程外衰减。物理交点供部位与背击判定使用。
- [ ] 在 `skill/AyaKit.camera` 将普通拍摄与双重曝光的锥心、光照、遮挡改为同一镜头与光轴，保留原锥角和射程硬截止。照相机贴墙时即使镜头已经伸入墙后也不能照到敌人。优先检查 `AyaKit.photographing`、`YukKit.shooting`、`TenKit.unlimited` 等技能状态，沿用已有技能方向，不修改 `combat/CompanionGun.java` 和 `skill/CompanionSkills.java` 的瞄准规则。技能期间保持普通手持朝向追踪，技能不消耗普通武器的转动预算。
- [ ] 对九种武器分别测无散布静止命中、未跟上时提前开火、掩体和伤害次数。另查必中技能、AI、相机边缘与超距、D227 真人友伤开关及玩家误击 AI。运行完整构建和 GameTest，提交 `feat: trace ordinary fire and photos from the unobstructed muzzle`。

## 第四批　两种视角共用浮动准星

- [ ] 在 `client/FieldClientTest.precision` 增加转身首刻、跟随中和稳定后三帧读数。保留当前两种武器与四种视角的八组稳态样本。保留当刻服务端 yaw 和扣弹断言，将当前“转 60° 当刻击中新目标”的测试扩展成检查三件事，服务端当刻已看到新视线、首发击中转动路径上的独立靶、收稳后第二发击中中心靶。路径靶和中心靶分开，固定散布为零。
- [ ] `client/MotionView.Frame` 持有同刻左右枪口快照和手别。服务端向持枪者同步装备变更、成功开火与必要的转向纠偏，携带刻、武器标识、方向、下次手别和本次实际交点。旧刻或旧枪回执不能覆盖新状态。用本地输入按同一函数预测，每个渲染帧只在前后两刻间插值，禁止额外推进。模型、准星和命中提示必须区分当前预测与上一枪确认点。
- [ ] `client/CombatHands.submit` 与 `mixin/client/CombatAvatarMixin.java` 让武器及持枪手臂指向同一个 F。第一人称的手模用其自身投影逆算到画面中的同一目标，开镜准具跟枪走，镜头自由转动。第三人称对旁观者使用服务端方向。保留动作硬直、开镜、换弹、后坐和左右交替。
- [ ] `client/hud/G2Hud.renderReticle` 画中心淡点和亮空心圆。其半径随散布或拍摄锥角改变。把无散布交点 H 投到实际摄像机画面，距离、遮挡提示和准星共用该交点。`drawHit` 按服务端已确认的交点短时显示。设 d 为 H 减摄像机位置，z 为 d 在摄像机前向的投影。

```text
f = 画面高 / (2 × tan(垂直视场角 / 2))
x = 画面宽 / 2 − dot(d, 摄像机左向) × f / z
y = 画面高 / 2 − dot(d, 摄像机上向) × f / z
```

- [ ] 宽高使用同一 GUI 坐标系，视场角转弧度，开镜使用当前帧真实视场角。z 太小或为负时禁止除法，不把背后交点镜像到正面。屏外用边缘方向提示，掩体命中加短横线。测试 30、60、144 FPS 的回放，稳定后无散布且无遮挡的中心误差不超过 2 个 GUI 像素。复查手性、视场变化、弱网、丢帧、贴墙回退和停服清理。实际新增 API 在本机 26.2 源码或 javap 核验后使用。
- [ ] 执行以下两轮，记录每枪首发和稳态的误差、工效档、录像来源、帧率、网络与未测项。同步手册、`DECISIONS.md` 的新编号和 D226 的变更关系，提交 `feat: show the predicted muzzle hit in both camera views`。不在本轮 Beta 3 变更中启用。

```powershell
.\gradlew.bat --offline build runGameTest
.\gradlew.bat --offline runSurvivalClient -PfieldTest
```
