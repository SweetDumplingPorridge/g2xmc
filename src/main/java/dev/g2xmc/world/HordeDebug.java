package dev.g2xmc.world;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.g2xmc.command.G2Permissions;
import dev.g2xmc.noise.NoiseBus;
import dev.g2xmc.noise.NoiseEvent;
import dev.g2xmc.noise.NoiseKind;
import dev.g2xmc.world.HordeMotion.Pack;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Operator-only field experiments. Mutations always refer to the executing player's loaded column. */
public final class HordeDebug {
	private HordeDebug() {}

	public static LiteralArgumentBuilder<CommandSourceStack> command() {
		var root = Commands.literal("horde").requires(G2Permissions::debug);
		for (String action : new String[]{"status", "start", "reset", "split", "patrol", "howl", "echo"}) {
			root.then(Commands.literal(action).executes(ctx -> run(ctx.getSource(), action, 0)));
		}
		root.then(Commands.literal("stock").then(Commands.argument("count", IntegerArgumentType.integer(0, 256))
				.executes(ctx -> run(ctx.getSource(), "stock", IntegerArgumentType.getInteger(ctx, "count")))));
		root.then(Commands.literal("noise").then(Commands.argument("shots", IntegerArgumentType.integer(1, 32))
				.executes(ctx -> run(ctx.getSource(), "noise", IntegerArgumentType.getInteger(ctx, "shots")))));
		root.then(Commands.literal("move").then(Commands.argument("degrees", DoubleArgumentType.doubleArg(0, 359.9))
				.executes(ctx -> run(ctx.getSource(), "move", (int) Math.round(10 * DoubleArgumentType.getDouble(ctx, "degrees"))))));
		return root;
	}

	private static int fail(CommandSourceStack source, String reason) {
		source.sendFailure(Component.literal(reason));
		return 0;
	}

	private static int run(CommandSourceStack source, String action, int value) {
		var player = source.getPlayer();
		if (player == null) return fail(source, "请以玩家身份执行");
		var level = player.level();
		BlockPos pos = player.blockPosition();
		long now = level.getGameTime();
		var tile = HordeField.tile(pos);
		var chunk = HordeField.loaded(level, tile);
		if (chunk == null) return fail(source, "所在区块尚未加载");
		var cell = HordeField.read(chunk, now);
		switch (action) {
			case "howl", "echo" -> {
				NoiseHordes.preview(player, action.equals("echo"));
				return 1;
			}
			case "start" -> {
				if (!NoiseHordes.force(level, pos, false)) return fail(source, "未出潮，请检查营地保护、禁刷、活体上限及 15～23 格内的落点");
			}
			case "patrol" -> {
				if (!PatrolSpawner.tryDebug(level, player)) return fail(source, "巡逻未入场，请检查存量、刷怪规则及 24～36 格外的露天落点");
			}
			case "noise" -> {
				if (!NoiseHordes.vulnerable(player) || !NoiseHordes.enabled(level) || NoiseHordes.inCamp(level, pos)) {
					return fail(source, "请在营地外、允许刷怪的生存模式模拟枪声");
				}
				for (int i = 0; i < value; i++) NoiseBus.emit(level, NoiseEvent.ofPlayer(player, NoiseKind.FIRE, 1));
			}
			case "reset" -> NoiseHordes.reset(level, pos);
			case "stock" -> chunk.setAttached(HordeField.CELL, cell.stock(value, Pack.NONE, now));
			case "move" -> {
				if (cell.total() == 0) return fail(source, "本区块没有可移动的尸群");
				chunk.setAttached(HordeField.CELL, cell.stock(0, Pack.start(cell.total(), value, now), now));
			}
			case "split" -> {
				if (cell.total() <= 64) return fail(source, "存量须大于 64，可先用 /g2 horde stock 100");
				var pack = cell.pack().mass() == 0 ? Pack.start(cell.total(), 0, now) : cell.pack().withMass(cell.total());
				var next = tile.offset(pack.direction());
				var adjacent = HordeField.loaded(level, next);
				if (adjacent == null) return fail(source, "迁移方向的相邻区块尚未加载");
				var target = HordeField.read(adjacent, now);
				var branch = pack.branch(new java.util.Random(level.getRandom().nextLong()));
				var forward = pack.advance(now).withMass(pack.mass() - branch.mass());
				chunk.setAttached(HordeField.CELL, cell.stock(0, branch, now));
				adjacent.setAttached(HordeField.CELL, target.stock(target.residents(), target.pack().merge(forward), now));
				source.sendSuccess(() -> Component.literal("主群 " + forward.mass() + " → 区块 " + next.x() + "," + next.z()
						+ " · 分支 " + branch.mass() + " 留在原区块"), false);
			}
			case "status" -> { }
			default -> throw new IllegalArgumentException(action);
		}
		source.sendSuccess(() -> Component.literal(HordeField.describe(level, pos)), false);
		return 1;
	}
}
