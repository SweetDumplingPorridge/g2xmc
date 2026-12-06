# G2XMC 最近几轮提交审查：弹药经济、目录与图标工具

审查范围：[83e70c0…246af2b](https://github.com/SweetDumplingPorridge/g2xmc/compare/83e70c0b8155eae3ecc05e81c2cea72fadc8d361...246af2b792ae0e2c6d5c3f1a71665ec18ad993d3)（不含基线）。重点：5affd15 弹药经济、0623468 目录与精英/Boss 掉落、86acfab 原图导出、cc2ef47 目录导入、6801b0d 导出修复，以及审查时新落地的 246af2b（#7）。并行走读游戏侧与数据工具侧，再按最新提交复核。正在另行处理的 CI / GameTest 隔离不在本报告范围内。

## P1：铸造与退弹的单位不一致，使材料在往返后增加

[经济配置](https://github.com/SweetDumplingPorridge/g2xmc/blob/246af2b792ae0e2c6d5c3f1a71665ec18ad993d3/src/main/resources/data/g2xmc/gameplay/economy.json#L30-L34)把 3 点材料换成 6 发；[铸造台](https://github.com/SweetDumplingPorridge/g2xmc/blob/246af2b792ae0e2c6d5c3f1a71665ec18ad993d3/src/main/java/dev/g2xmc/block/AmmoPressBlock.java#L162-L179)按配置扣款并把产物存入备弹；[退弹计算](https://github.com/SweetDumplingPorridge/g2xmc/blob/246af2b792ae0e2c6d5c3f1a71665ec18ad993d3/src/main/java/dev/g2xmc/combat/WeaponReserve.java#L76-L102)和[入账逻辑](https://github.com/SweetDumplingPorridge/g2xmc/blob/246af2b792ae0e2c6d5c3f1a71665ec18ad993d3/src/main/java/dev/g2xmc/combat/WeaponReserve.java#L114-L126)却把扣掉损耗后的发数直接当成材料点数。仅看一组可完整存入的 6 发，退回 `6 - max(1, floor(6 × 1%)) = 5` 点，相比铸造支出净增 2 点，且退弹清零使得同样的初始备弹条件可以恢复。玩家绑定经济本身不能阻止此循环。

建议先保留现有铸造比和损耗的设计意图，明确“发数转材料点数”的比例、舍入及按哪种单位计算损耗，再统一手动/自动退弹，不靠调整单个损耗参数碰巧解决。回归：在默认配置下，先铸造再退弹，材料余额不得超过起始值；覆盖满额、临近容量截断、残余 1 发，以及手动/换枪自动两条入口。

## P2：只剩 1 发备弹时，手持与战斗槽退弹结果不同

[退弹实现](https://github.com/SweetDumplingPorridge/g2xmc/blob/246af2b792ae0e2c6d5c3f1a71665ec18ad993d3/src/main/java/dev/g2xmc/combat/WeaponReserve.java#L114-L126)会把 1 发清空，但最低损耗为 1，返还 0。[手持与战斗槽分支](https://github.com/SweetDumplingPorridge/g2xmc/blob/246af2b792ae0e2c6d5c3f1a71665ec18ad993d3/src/main/java/dev/g2xmc/block/AmmoPressBlock.java#L85-L114)均用返还是否大于零判断成功；手持对象已被改动，却返回失败；战斗槽改的是副本，因提前返回而没有写回，最后一发仍在。

建议把“清掉了几发”和“返还多少材料”分开表示，并以备弹是否变化决定写回、同步和交互结果。测试两种入口各用 0/1/2 发，分别断言备弹、余额、交互成功与否以及槽位同步。可独立于 P1 修复。

## P2：目录导入按标签顺序猜测 XLSX 关系 ID，并误解相对路径

[工作表元数据读取](https://github.com/SweetDumplingPorridge/g2xmc/blob/246af2b792ae0e2c6d5c3f1a71665ec18ad993d3/tools/gameplay/import_workbook.py#L49-L57)没有使用每个标签的实际 `r:id`；[工作表定位](https://github.com/SweetDumplingPorridge/g2xmc/blob/246af2b792ae0e2c6d5c3f1a71665ec18ad993d3/tools/gameplay/import_workbook.py#L97-L109)按位置拼 `rId1`、`rId2` 等，只剥掉目标开头的斜杠。对于目标为 `worksheets/sheet1.xml` 的工作簿，正确的包内路径是 `xl/worksheets/sheet1.xml`，现有逻辑会漏表；若标签位置和关系 ID 顺序不一致，又可能以错误的名称加载另一张表。#7 解决输入可得性和按物品 ID 关联，但未更改这里的工作表定位。没有证据表明仓库当前工作簿已损坏。

建议按真实 `r:id` 找内部关系，相对目标从 `xl/workbook.xml` 所在目录解析，绝对包内目标从根解析，对缺失或错误关系直接报错。回归：用两个有不同单元格内容的合成工作表，设置不连续且顺序颠倒的关系 ID，再分别测试相对目标与绝对包内目标。

## P3：原图解包失败会遗留临时目录

[创建临时目录、解包与进入 try](https://github.com/SweetDumplingPorridge/g2xmc/blob/246af2b792ae0e2c6d5c3f1a71665ec18ad993d3/tools/gameplay/decode_item_icons.py#L263-L276)的顺序意味着解包错误发生在清理保护区之外；[清理](https://github.com/SweetDumplingPorridge/g2xmc/blob/246af2b792ae0e2c6d5c3f1a71665ec18ad993d3/tools/gameplay/decode_item_icons.py#L331-L335)不会运行。如果解包工具先写入部分文件再失败，多次失败会积累残留。#8 保存了用户输出目录内容，但不覆盖这个失败路径。

建议将解包也纳入持有临时目录的生命周期（例如 `TemporaryDirectory`），保持 `--skip-png` 的用户目录不清理。回归：用写一个临时占位文件后抛错的假解包器，断言失败向外报告、临时目录被移除、既有输出不受影响。

## 验证范围

本 PR 只有审查报告。对标出的分支、配置和算术做了静态追踪；没有在 Minecraft、Gradle 或原始 Pak 上重跑。建议优先修 P1/P2 的战斗行为，再分别处理 XLSX 兼容性与解包清理。原图仍只用于参考，不建议由此报告导入原版图片或混入现有 CI。
