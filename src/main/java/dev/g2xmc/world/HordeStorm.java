package dev.g2xmc.world;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.g2xmc.G2xmc;
import dev.g2xmc.command.G2Permissions;
import dev.g2xmc.config.ServerConfig;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Only the Overworld drives shared vanilla weather. All deadlines use elapsed game ticks. */
public final class HordeStorm {
	static final int WARNING = 3600;
	record State(boolean warning, long end, boolean called) {
		static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.BOOL.fieldOf("warning").forGetter(State::warning),
				Codec.LONG.fieldOf("end").forGetter(State::end),
				Codec.BOOL.fieldOf("called").forGetter(State::called)
		).apply(i, State::new));
	}

	static final AttachmentType<State> STATE = AttachmentRegistry.createPersistent(G2xmc.id("storm"), State.CODEC);
	static final AttachmentType<Map<UUID, Integer>> EXPOSED = AttachmentRegistry.create(G2xmc.id("storm_exposure"));
	private static final Holder<SoundEvent> SIREN = NoiseHordes.sound("storm_siren");

	private HordeStorm() {}

	static void init() {
		ServerTickEvents.END_LEVEL_TICK.register(level -> tick(level, level.getGameTime()));
	}

	static boolean active(ServerLevel level) {
		if (!Level.OVERWORLD.equals(level.dimension())) return false;
		var state = level.getAttached(STATE);
		return state == null ? level.isThundering() : !state.warning();
	}

	static void begin(ServerLevel level, long now, boolean warning) {
		if (!Level.OVERWORLD.equals(level.dimension())) return;
		int duration = ServerConfig.current().noise().stormTicks();
		if (duration == 0) return;
		duration = Math.max(200, duration);
		int ticks = warning ? WARNING : duration;
		level.getServer().setWeatherParameters(0, ticks + 40, true, !warning);
		level.removeAttached(EXPOSED);
		level.setAttached(STATE, new State(warning, now + ticks, false));
		if (warning) announce(level, WARNING);
	}

	private static void stop(ServerLevel level, boolean clear) {
		level.removeAttached(STATE);
		level.removeAttached(EXPOSED);
		if (clear) level.getServer().setWeatherParameters(1200, 0, false, false);
	}

	static void tick(ServerLevel level, long now) {
		if (!Level.OVERWORLD.equals(level.dimension())) return;
		var state = level.getAttached(STATE);
		if (ServerConfig.current().noise().stormTicks() == 0) {
			if (state != null) stop(level, false);
			return;
		}
		var weather = level.getWeatherData();
		if (state == null) {
			// Detect the vanilla flags before thunder strength has ramped up.
			if (weather.isRaining() && weather.isThundering()) begin(level, now, true);
			return;
		}
		if (!weather.isRaining() || (!state.warning && !weather.isThundering())) {
			stop(level, false); // sleeping or /weather clear
			return;
		}
		if (state.warning) {
			if (weather.isThundering()) {
				weather.setThundering(false);
				weather.setThunderTime(WARNING + 40);
			}
			if (now < state.end) {
				long remaining = state.end - now;
				if (remaining < WARNING && remaining % 20 == 0) announce(level, remaining);
				return;
			}
			begin(level, now, false);
			state = level.getAttached(STATE);
		}
		if (now >= state.end) {
			stop(level, true);
			return;
		}
		if ((state.end - now) % 20 != 0 && state.end - now != Math.max(200, ServerConfig.current().noise().stormTicks())) return;
		// Retry failed approaches only once per second. Never book a wave on a failed spawn.
		var previous = level.getAttached(EXPOSED);
		Map<UUID, Integer> exposed = new HashMap<>();
		boolean called = state.called;
		for (var player : level.players()) {
			if (!NoiseHordes.vulnerable(player)) continue;
			var pos = player.blockPosition();
			if (!level.hasChunkAt(pos) || NoiseHordes.inCamp(level, pos)) continue;
			if (!called && NoiseHordes.force(level, pos, true)) {
				level.setAttached(STATE, new State(false, state.end, true));
				called = true;
			}
			if (!outside(level, pos)) continue;
			int seconds = 1 + (previous == null ? 0 : previous.getOrDefault(player.getUUID(), 0));
			exposed.put(player.getUUID(), seconds);
			if (seconds % 5 == 0) strike(level, pos, seconds);
		}
		level.setAttached(EXPOSED, exposed);
	}

	static boolean outside(ServerLevel level, BlockPos feet) {
		return level.getHeight(Heightmap.Types.MOTION_BLOCKING, feet.getX(), feet.getZ()) <= feet.getY() + 1;
	}

	static int scatter(int seconds) {
		return Math.max(0, 16 - seconds / 2);
	}

	private static boolean strike(ServerLevel level, BlockPos pos, int seconds) {
		int radius = scatter(seconds);
		var rng = level.getRandom();
		var column = pos.offset(rng.nextInt(radius * 2 + 1) - radius, 0, rng.nextInt(radius * 2 + 1) - radius);
		if (!level.hasChunksAt(column.offset(-4, 0, -4), column.offset(4, 0, 4))) return false;
		var target = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column);
		if (!level.getWorldBorder().isWithinBounds(target) || NoiseHordes.inCamp(level, target)) return false;
		var bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.EVENT);
		if (bolt != null) {
			bolt.snapTo(Vec3.atBottomCenterOf(target));
			return level.addFreshEntity(bolt);
		}
		return false;
	}

	private static void announce(ServerLevel level, long remaining) {
		for (ServerPlayer player : level.players()) {
			if (player.isSpectator()) continue;
			player.sendOverlayMessage(Component.translatable("message.g2xmc.storm_alert", remaining / 20)
					.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
			if (remaining % 400 == 0 || remaining <= 600 && remaining % 200 == 0) {
				siren(player);
			}
		}
	}

	private static void siren(ServerPlayer player) {
		var pos = player.position();
		player.connection.send(new ClientboundSoundPacket(SIREN, SoundSource.WEATHER,
				pos.x, pos.y, pos.z, .8f, 1f, player.level().getRandom().nextLong()));
	}

	public static LiteralArgumentBuilder<CommandSourceStack> command() {
		var cmd = Commands.literal("storm").requires(G2Permissions::debug);
		for (String action : new String[]{"warn", "start", "stop", "status", "siren", "strike"}) {
			cmd.then(Commands.literal(action).executes(ctx -> run(ctx.getSource(), action)));
		}
		return cmd;
	}

	private static int run(CommandSourceStack source, String action) {
		var level = source.getLevel();
		if (!Level.OVERWORLD.equals(level.dimension())) {
			source.sendFailure(Component.literal("灾难性雷暴仅在主世界生效"));
			return 0;
		}
		if (action.equals("siren") || action.equals("strike")) {
			var player = source.getPlayer();
			if (player == null || player.level() != level) {
				source.sendFailure(Component.literal("请在主世界以玩家身份执行"));
				return 0;
			}
			if (action.equals("siren")) {
				siren(player);
				return 1;
			}
			var pos = player.blockPosition();
			if (!outside(level, pos) || NoiseHordes.inCamp(level, pos) || !strike(level, pos, 35)) {
				source.sendFailure(Component.literal("落雷已取消，请在营地外的露天空地测试"));
				return 0;
			}
			return 1;
		}
		if (action.equals("stop")) stop(level, true);
		if (action.equals("warn") || action.equals("start")) {
			if (ServerConfig.current().noise().stormTicks() == 0) {
				source.sendFailure(Component.literal("服务器已关闭灾难性雷暴"));
				return 0;
			}
			begin(level, level.getGameTime(), action.equals("warn"));
		}
		var state = level.getAttached(STATE);
		String report = state == null ? "无灾难性雷暴" : (state.warning ? "警报" : "雷暴") + "剩余 "
				+ Math.max(0, state.end - level.getGameTime() + 19) / 20 + " 秒 · " + (state.called ? "已出潮" : "尚未出潮");
		source.sendSuccess(() -> Component.literal(report), false);
		return 1;
	}
}
