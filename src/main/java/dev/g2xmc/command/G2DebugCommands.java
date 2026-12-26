package dev.g2xmc.command;

import java.util.EnumMap;
import java.util.List;
import java.util.StringJoiner;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.g2xmc.character.Characters;
import dev.g2xmc.equipment.EquipmentQuality;
import dev.g2xmc.loot.GearLoot;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.player.Progression;
import dev.g2xmc.player.RewardBonuses;
import dev.g2xmc.progression.LevelCurve;
import dev.g2xmc.skill.SkillExecutor;
import dev.g2xmc.skill.SkillTimers;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/** Self-only fixtures. The debug flag is checked by Brigadier in addition to operator permission. */
final class G2DebugCommands {
	private G2DebugCommands() {}

	static LiteralArgumentBuilder<CommandSourceStack> level() {
		var node = Commands.literal("level").requires(G2Permissions::debug);
		for (String mode : List.of("add", "set")) {
			node.then(Commands.literal(mode)
					.then(Commands.argument("amount", IntegerArgumentType.integer(1, LevelCurve.MAX_LEVEL))
							.executes(ctx -> {
								var player = ctx.getSource().getPlayerOrException();
								var profile = Profiles.get(player);
								var state = profile.current();
								int amount = IntegerArgumentType.getInteger(ctx, "amount");
								int previous = state.level;
								if (mode.equals("set")) {
									// Repeated threshold checks must not mint spendable points or trigger rebirth.
									state.level = amount;
									state.exp = 0;
								} else {
									state.level = Math.min(LevelCurve.MAX_LEVEL, previous + amount);
									state.skillPoints += state.level - previous;
								}
								Progression.publish(player);
								ctx.getSource().sendSuccess(() -> Component.literal(profile.active + " Lv." + previous
										+ " → " + state.level + (mode.equals("set") ? "，本级经验清零，点数不变" : "")
										+ (profile.campVisited ? "" : "。首次打开营地后自动解锁技能")), false);
								return 1;
							})));
		}
		return node;
	}

	static LiteralArgumentBuilder<CommandSourceStack> cooldown() {
		var clear = Commands.literal("clear").executes(ctx -> reset(ctx.getSource(), ""));
		for (String key : List.of("q", "g")) {
			clear.then(Commands.literal(key).executes(ctx -> reset(ctx.getSource(), key)));
		}
		return Commands.literal("cooldown").requires(G2Permissions::debug).then(clear);
	}

	private static int reset(CommandSourceStack source, String key) throws CommandSyntaxException {
		var player = source.getPlayerOrException();
		String character = Profiles.get(player).active;
		for (String id : Characters.of(character).skills()) {
			if (key.isEmpty() || id.endsWith(key.equals("g") ? "_ultimate" : "_active")) {
				SkillTimers.begin(player, id, 0);
			}
		}
		SkillExecutor.syncCooldowns(player);
		String keys = key.isEmpty() ? "Q / G" : key.toUpperCase(java.util.Locale.ROOT);
		source.sendSuccess(() -> Component.literal(character + " 的 " + keys + " 冷却已清除。持续中的动作和增益仍会生效。"), false);
		return 1;
	}

	static LiteralArgumentBuilder<CommandSourceStack> loot() {
		var roll = Commands.literal("roll");
		for (String table : List.of("small", "normal", "big", "chest")) {
			roll.then(Commands.literal(table)
					.executes(ctx -> drop(ctx.getSource(), table, 1))
					.then(Commands.argument("rolls", IntegerArgumentType.integer(1, 100))
							.executes(ctx -> drop(ctx.getSource(), table, IntegerArgumentType.getInteger(ctx, "rolls")))));
		}
		return Commands.literal("loot").requires(G2Permissions::debug).then(roll);
	}

	private static int drop(CommandSourceStack source, String table, int rolls) throws CommandSyntaxException {
		var player = source.getPlayerOrException();
		var level = player.level();
		int rank = Profiles.get(player).current().level;
		double bonus = RewardBonuses.multiplier(player, 46);
		var totals = new EnumMap<EquipmentQuality, Integer>(EquipmentQuality.class);
		// Only the equipment roll. No simulated kill, chest claim, XP, money or private armory write.
		for (int i = 0; i < rolls; i++) {
			for (var stack : GearLoot.roll(table, rank, level.getRandom().nextLong(), bonus)) {
				var quality = EquipmentQuality.of(stack).orElseThrow();
				if (player.spawnAtLocation(level, stack) != null) totals.merge(quality, 1, Integer::sum);
			}
		}
		int count = totals.values().stream().mapToInt(Integer::intValue).sum();
		var summary = new StringJoiner("  ");
		totals.forEach((quality, amount) -> summary.add(quality.display() + "×" + amount));
		source.sendSuccess(() -> Component.literal(table + " · Lv." + rank + " · 抽取 " + rolls + " 次，掉落 "
				+ count + " 件" + (totals.isEmpty() ? "。空抽符合掉率规则。" : "，已放在脚下。\n" + summary)), false);
		return 1;
	}
}
