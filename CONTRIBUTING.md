# Contributing

## 先读什么

1. `AGENTS.md` — 工程约束（版本固定、API 必须以 26.2 源码为准、客户端/服务端分离）。
2. `docs/PLAN.md` — 设计计划；计划未覆盖的系统不要自行添加。
3. `docs/ENVIRONMENT.md` — 已验证的版本组合与已知问题。
4. `PROGRESS.md` — 当前阶段、已知缺口、下一步。

## 环境

- JDK 25（`JAVA_HOME` 必须指向 25）
- 不要改 `gradle.properties` 里的版本，除非同时更新 `docs/ENVIRONMENT.md`

## 分支与提交

- 分支：`feat/<short-name>`、`fix/<short-name>`、`docs/<short-name>`
- 提交信息：祈使句，一行说清做了什么
  - `feat: add marker structure generation`
  - `fix: guard conversion against mobs without attack attribute`
- 一次提交只做一件事；不要混入格式化全文件。

## 合并前必须

```bash
./gradlew build          # 编译 + 单测
./gradlew runGameTest    # 涉及游戏行为时
```

- 新增机制必须有测试：纯逻辑放 `src/test/java`，需要世界的放 `gametest/`。
- 不允许为了过构建而删除/跳过/弱化已有测试。
- 不能验证的部分，在 PR 里明确写"未验证"，不要写成已验证。

## 文档义务

| 改动 | 必须同步 |
| --- | --- |
| 新玩法系统 | `docs/` 设计文档 + `PROGRESS.md` |
| 技术取舍 | `DECISIONS.md`（编号、理由、影响） |
| mod 标识/版本 | `gradle.properties`、`fabric.mod.json`、包名、README 一次改完 |
| 构建命令变化 | `README.md` |

## 代码风格

- 4 空格缩进（见 `.editorconfig`），不引入格式化器。
- 公共代码不 import `net.minecraft.client.*`。
- 渲染代码只放 `src/client/java`。
- 复制粘贴前先问：这段逻辑能否抽成纯函数并测试？
