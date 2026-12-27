package dev.g2xmc.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;

/** Only navigation runs on click. Even the harmless examples go into the input box first. */
final class G2Help {
	private G2Help() {}

	static LiteralArgumentBuilder<CommandSourceStack> command() {
		return Commands.literal("help").executes(ctx -> index(ctx.getSource()))
				.then(Commands.literal("level").executes(ctx -> level(ctx.getSource())))
				.then(Commands.literal("skill").executes(ctx -> skill(ctx.getSource())))
				.then(Commands.literal("loot").executes(ctx -> loot(ctx.getSource())))
				.then(Commands.literal("combat").executes(ctx -> combat(ctx.getSource())))
				.then(Commands.literal("gear").requires(G2Permissions::admin).executes(ctx -> gear(ctx.getSource())))
				.then(Commands.literal("camp").requires(G2Permissions::admin).executes(ctx -> camp(ctx.getSource())))
				.then(Commands.literal("debug").requires(G2Permissions::debug).executes(ctx -> debug(ctx.getSource())));
	}

	static int index(CommandSourceStack source) {
		note(source, "G2  ·  点击分类查看用法，点击示例填入命令");
		page(source, "level", "等级与属性");
		page(source, "skill", "角色、技能与冷却");
		page(source, "loot", "战利品与装备掉落");
		page(source, "combat", "战斗与翻越");
		if (G2Permissions.admin(source)) {
			page(source, "gear", "补给、武器和配件");
			page(source, "camp", "营地和设施");
			if (G2Permissions.debug(source)) page(source, "debug", "世界、噪音和测试开关");
			else debugHint(source);
		}
		return 1;
	}

	private static int level(CommandSourceStack source) {
		example(source, "info", "当前角色、等级、点数与经济");
		if (G2Permissions.debug(source)) {
			example(source, "level set 90", "1–100 级，降级免费重置分配");
			example(source, "level add 1", "增加等级，按新等级结算点数");
			example(source, "state add vit", "花 1 属性点加到指定属性");
			note(source, "属性可选 str / vit / dex / agi / int / pow");
		}
		if (G2Permissions.admin(source)) {
			example(source, "talent list battle", "列出该类天赋和 ID");
			example(source, "talent spend battle_004", "消耗点数学习指定天赋");
		}
		debugHint(source);
		return 1;
	}

	private static int skill(CommandSourceStack source) {
		note(source, "首次打开营地终端解锁 Q。G 按前 3、6、9 层投入 30、60、90 点升档。");
		example(source, "skill list", "查看本角色技能 ID 和等级");
		example(source, "skill aya_active", "按 ID 释放已解锁的技能");
		if (G2Permissions.debug(source)) {
			example(source, "cooldown clear", "清当前角色 Q 和 G 的冷却");
			example(source, "cooldown clear q", "仅清 Q，改成 g 仅清 G");
		}
		if (G2Permissions.admin(source)) {
			example(source, "character set mmj", "切换角色，Tab 查看角色 ID");
			example(source, "skill unlock mmj_active", "到访营地前花点解锁");
		}
		debugHint(source);
		return 1;
	}

	private static int loot(CommandSourceStack source) {
		note(source, "击杀尸变体或打开野外补给箱有机会获得装备。");
		example(source, "info", "当前角色等级影响可掉落的品质");
		if (G2Permissions.debug(source)) {
			example(source, "loot roll big 3", "按大型敌人表抽 3 次");
			example(source, "loot roll normal 10", "普通敌人表");
			example(source, "loot roll small 10", "小型敌人表");
			example(source, "loot roll chest 5", "只抽野外箱的装备部分");
			note(source, "每次命令抽 1–100 次，默认 1 次。可能空抽或多件。");
			note(source, "掉在脚下，不发枪械、经验或货币。");
		}
		debugHint(source);
		return 1;
	}

	private static int combat(CommandSourceStack source) {
		note(source, "翻越  ·  左 Ctrl＋W 贴近障碍，点空格。也可按左 Alt。最高 1.5 格。");
		note(source, "战斗  ·  4 手电筒，E 搜刮箱桶，I 背包 → 更换装备。");
		example(source, "combat", "切换战斗，也可追加 on 或 off");
		example(source, "combat select 0", "选择武器槽 0–3");
		example(source, "combat cycle", "轮换武器");
		example(source, "combat fire 0", "指定槽开火");
		example(source, "combat reload 0", "指定槽换弹");
		example(source, "combat aim", "切换瞄准");
		example(source, "combat roll", "翻滚，疾跑时滑铲");
		example(source, "combat melee", "近战攻击");
		return 1;
	}

	private static int gear(CommandSourceStack source) {
		example(source, "kit", "发测试补给，写入武器槽");
		example(source, "gear open", "打开装备页");
		example(source, "combat assign 0 smg", "槽 0–2 配枪，Tab 选枪型");
		if (G2Permissions.debug(source)) {
			example(source, "attachment install muzzle", "安装副手配件");
			example(source, "attachment remove muzzle", "拆指定部位的配件");
			example(source, "combat backpack open", "战斗背包，close 关闭");
			example(source, "combat eat 0", "吃背包 0–35 格的食物");
		}
		debugHint(source);
		return 1;
	}

	private static int camp(CommandSourceStack source) {
		example(source, "camp list", "查营地短 ID 和已授权设施");
		example(source, "camp register", "在当前位置登记营地");
		example(source, "camp buy ", "依次用 Tab 选短 ID 和设施，实际扣费");
		if (G2Permissions.debug(source)) {
			example(source, "debug anywhereSwitch true", "允许战斗外 K 页切人");
			example(source, "debug anywhereSwitch false", "恢复队员站限制");
		}
		debugHint(source);
		return 1;
	}

	private static int debug(CommandSourceStack source) {
		example(source, "spawn", "在 X 正方向 2 格生成近战尸变体");
		example(source, "spawn brute elite", "指定类型 melee / ranged / leaper / bomber / stalker / brute，末尾可加 elite");
		example(source, "locate", "查找最近的神印结构");
		example(source, "noise", "查看最近一次噪音");
		example(source, "horde status", "脚下区块的存量、航向、噪声与冷却");
		example(source, "horde start", "跳过噪声门槛，按正常落点和数量上限引来一波");
		example(source, "horde patrol", "立即尝试一批昼间或夜间巡逻");
		example(source, "horde noise 5", "模拟 1～32 发枪声，不消耗弹药");
		example(source, "horde reset", "清附近噪声、冷却和待到增援，保留活体与尸潮值");
		example(source, "horde stock 100", "将脚下区块的潜在敌人数设为 0～256，停止该列迁移");
		example(source, "horde move 22.5", "指定航向，东 0°，北 90°，西 180°，南 270°");
		example(source, "horde split", "存量大于 64 时立即分出一支，默认向东推进主群");
		example(source, "horde howl", "试听室外远吼，改用 horde echo 试听室内回声");
		example(source, "storm siren", "只试听预警，不改变天气");
		example(source, "storm strike", "立即引雷至脚下，可能受伤或着火，屋顶和营地会阻止");
		example(source, "storm warn", "主世界雷暴预警，三分钟后开始");
		example(source, "storm start", "跳过警报，立即进入雷暴");
		example(source, "storm status", "查看剩余时间和出潮情况");
		example(source, "storm stop", "取消警报或雷暴并放晴");
		example(source, "noise ecology", "查看脚下区块的尸潮、迁移、噪声、阈值与冷却");
		example(source, "noise history", "查看最近 32 条噪音");
		example(source, "marker", "南侧 16 格生成神印，会覆盖地形");
		example(source, "convert", "重击附近 6 格内的生物，可能杀死友方");
		page(source, "camp", "随时切换角色的测试开关");
		return 1;
	}

	private static void debugHint(CommandSourceStack source) {
		if (G2Permissions.admin(source) && !G2Permissions.debug(source)) {
			note(source, "调试已关闭。在单机或服务端 JVM 参数加入下行并重启");
			note(source, "-D" + G2Permissions.DEBUG_FLAG + "=true");
		}
	}

	private static void page(CommandSourceStack source, String page, String description) {
		String command = "g2 help " + page;
		line(source, command, description, new ClickEvent.RunCommand(command));
	}

	private static void example(CommandSourceStack source, String args, String description) {
		line(source, "g2 " + args, description, new ClickEvent.SuggestCommand("/g2 " + args));
	}

	private static void line(CommandSourceStack source, String command, String description, ClickEvent click) {
		source.sendSuccess(() -> Component.empty()
				.append(Component.literal("/" + command).withStyle(s -> s.withColor(ChatFormatting.AQUA).withClickEvent(click)))
				.append(Component.literal("  " + description).withStyle(ChatFormatting.GRAY)), false);
	}

	private static void note(CommandSourceStack source, String message) {
		source.sendSuccess(() -> Component.literal(message).withStyle(ChatFormatting.GOLD), false);
	}
}
