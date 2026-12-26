# G2 单机测试命令

在启动器的 **JVM 参数** 中加入 `-Dg2xmc.debugCommands=true`，重启游戏，在允许命令的世界测试。独立服务器将开关放在服务器 JVM 参数中。只有具备 `/give` 同级权限的管理员才能使用调试功能。关掉此开关后，管理员仍可用普通管理命令。

按 `/`，输入 `g2 help` 并回车。`/g2` 也打开目录。点击蓝色分类名浏览，点击命令示例会填入聊天框，可改数字再提交。按 Tab 补全已注册的名称。战斗内 `T` 使用应急治疗品，若把战斗动作也绑定到命令键，战斗动作优先。

## 常用实测

| 想看什么 | 操作 | 检查方法 |
| --- | --- | --- |
| 主动与必杀 | 打开一次营地终端，依次执行 `/g2 level set 29`、`/g2 level set 30`、`/g2 level set 60`、`/g2 level set 90` | 每次查看 `/g2 skill list`。Q 已解锁，G 从未解锁依次变为 1、2、3 档 |
| 再次释放 | `/g2 cooldown clear q` 或 `/g2 cooldown clear g`，同时清用 `/g2 cooldown clear` | 仅当前角色。已经开始的动作、持续效果、被动、翻滚、装填和资源要求不变 |
| 批量装备 | `/g2 loot roll big 3` | 查看脚下掉落实物和聊天框里的各品质件数。抽取次数和装备件数不同 |
| 实际击杀 | `/g2 spawn` | X 正方向 2 格处生成一只近战尸变体，击杀它走正常奖励流程 |
| 翻越 | 进入战斗，左 Ctrl＋W 贴住前方单块，点空格 | 站到一格高方块顶部。面向 1.5 格高的窄栅栏会翻到另一侧 |

## 复测加点与扬升

先在 K 页给两个角色分配不同的属性与天赋，切回后逐一核对。再对其中一个执行 `/g2 level set 5` 降级，应有 4 属性点与 6 天赋点。只需重测技能时优先用清冷却命令，以免重置分配。

100 级角色的经验条用于扬升。首次填满后保留 100 级，点数上限仍为 42 属性、101 天赋。后续扬升经验成本继续增长。魔界之石可付费重算所选类别，能修复可用点数异常。

## 全部命令

以下各行都带 `/g2` 前缀。尖括号要换成实值，方括号表示可省略。

### 玩家自助

| 命令 | 用途 |
| --- | --- |
| `/g2 help [level\|skill\|loot\|combat]` | 查看目录或相应分类。管理员另有 `gear`、`camp` 和启用调试后的 `debug` 页 |
| `/g2 info` | 查看当前角色、等级、本级经验、点数、货币和扬升 |
| `/g2 skill list`、`/g2 skill <id>` | 列出技能或按 ID 尝试施放，如 `aya_active` |
| `/g2 combat [on\|off]` | 切换或指定战斗状态 |
| `/g2 combat select <0–3>`、`/g2 combat cycle` | 选槽或轮换武器，前两格为主武器，2 是副武器，3 是近战 |
| `/g2 combat fire <槽>`、`/g2 combat reload <槽>` | 开火、换弹 |
| `/g2 combat aim`、`/g2 combat roll`、`/g2 combat melee` | 切换瞄准、翻滚或疾跑滑铲、近战 |

### 管理员

| 命令 | 用途 |
| --- | --- |
| `/g2 kit`、`/g2 gear open` | 发放测试武器、装备和物资，打开装备页 |
| `/g2 combat assign <0–2> <枪型>` | 创建并分配测试枪，例如 `/g2 combat assign 0 smg`。保留专属副武器限制 |
| `/g2 character set <id>` | `aya / mmj / nue / res / ten / yuk`，允许在战斗中切换 |
| `/g2 skill unlock <id>` | 到访营地前可花点测试解锁。正常流程按营地和角色等级自动解锁 |
| `/g2 talent list <类别>`、`/g2 talent spend <id>` | 列出或购买天赋。类别为 `battle / support / survival / special` |
| `/g2 camp list`、`/g2 camp register` | 查短 ID 与授权，在当前位置登记营地。登记不等于首次到访 |
| `/g2 camp buy <短ID> <设施>` | 通过 Tab 选营地、设施，购买会实际扣费 |

### 管理员并启用调试

| 命令 | 用途 |
| --- | --- |
| `/g2 level set <1–100>`、`/g2 level add <1–100>` | 精确升降级并清本级经验，或增加指定等级。设置本身不触发扬升。降级免费重置当前角色的属性、天赋和已购技能，按目标等级重算，重新应用营地解锁。其他角色不变 |
| `/g2 state add <属性>` | 花费当前角色的 1 点可用属性点，可选 `str / vit / dex / agi / int / pow` |
| `/g2 cooldown clear [q\|g]` | 清主动、必杀或两者的冷却 |
| `/g2 loot roll <表> [1–100]` | `small / normal / big / chest`，省略次数时抽 1 次。按当前角色等级和掉率加成抽装备，可能空抽或多件。仅抽装备，不发枪、经验或货币，不占用开箱奖励 |
| `/g2 debug anywhereSwitch <true\|false>` | 开关本次会话的战斗外 K 页切人 |
| `/g2 spawn`、`/g2 locate` | 生成尸变体，定位附近 200 区块内的神印结构 |
| `/g2 marker` | **会改地形**，在当前位置生成神印结构 |
| `/g2 convert` | **可能杀死友方**，对附近 6 格内的一只非尸变体生物造成高额伤害 |
| `/g2 noise [history]` | 最近一次噪音或 32 条历史 |
| `/g2 attachment install <部位>`、`/g2 attachment remove <部位>` | 从副手装配或卸下。部位如 `muzzle`，其余按 Tab 查看 |
| `/g2 combat backpack <open\|close>`、`/g2 combat eat <0–35>` | 测试战斗背包和吃指定索引的食物 |
