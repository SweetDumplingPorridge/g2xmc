package dev.g2xmc.skill;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import com.mojang.serialization.Codec;

import dev.g2xmc.G2xmc;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.EffectiveStats;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.stats.StatMath;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.level.ServerPlayer;

public final class SkillTimers {
	public static final double MIN_COOLDOWN_MULTIPLIER = 0.2;
	private static final double MAX_COOLDOWN_MULTIPLIER = 1.0;
	private static final double REISEN_REDUCTION_SECONDS_PER_POINT = 0.1;

	public static final AttachmentType<State> ATTACHMENT = AttachmentRegistry
			.<State>builder()
			.persistent(State.CODEC)
			.copyOnDeath()
			.initializer(State::new)
			.buildAndRegister(G2xmc.id("skill_timers"));

	private SkillTimers() {
	}

	public static void init() {
	}

	public static void begin(ServerPlayer player, String id, int ticks) {
		Objects.requireNonNull(player, "player");
		Objects.requireNonNull(id, "id");
		State state = state(player);
		Map<String, Long> cooldowns = state.character(characterId(player));
		if (ticks <= 0) {
			if (cooldowns.remove(id) != null) {
				player.setAttached(ATTACHMENT, state);
			}
			return;
		}
		cooldowns.put(id, saturatedAdd(gameTime(player), ticks));
		player.setAttached(ATTACHMENT, state);
	}

	public static long remaining(ServerPlayer player, String id) {
		Objects.requireNonNull(player, "player");
		Objects.requireNonNull(id, "id");
		Map<String, Long> cooldowns = state(player).existingCharacter(characterId(player));
		if (cooldowns == null) {
			return 0L;
		}
		Long deadline = cooldowns.get(id);
		if (deadline == null) {
			return 0L;
		}
		long now = gameTime(player);
		return deadline <= now ? 0L : deadline - now;
	}

	public static void reduce(ServerPlayer player, String id, int ticks) {
		Objects.requireNonNull(player, "player");
		Objects.requireNonNull(id, "id");
		if (ticks <= 0) {
			return;
		}
		State state = state(player);
		Map<String, Long> cooldowns = state.existingCharacter(characterId(player));
		if (cooldowns == null) {
			return;
		}
		Long deadline = cooldowns.get(id);
		if (deadline == null) {
			return;
		}
		long now = gameTime(player);
		if (deadline <= now) {
			cooldowns.remove(id);
			player.setAttached(ATTACHMENT, state);
			return;
		}
		long left = deadline - now;
		long next = left - ticks;
		if (next <= 0L) {
			cooldowns.remove(id);
		} else {
			cooldowns.put(id, saturatedAdd(now, next));
		}
		player.setAttached(ATTACHMENT, state);
	}

	public static Map<String, Integer> remainingCooldowns(ServerPlayer player) {
		Objects.requireNonNull(player, "player");
		Map<String, Integer> out = new LinkedHashMap<>();
		Map<String, Long> cooldowns = state(player).existingCharacter(characterId(player));
		if (cooldowns == null) {
			return out;
		}
		long now = gameTime(player);
		for (Map.Entry<String, Long> entry : cooldowns.entrySet()) {
			if (!SkillExecutor.supports(entry.getKey())) continue;
			Long deadline = entry.getValue();
			if (deadline == null || deadline <= now) {
				continue;
			}
			long left = deadline - now;
			out.put(entry.getKey(),
					left > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) left);
		}
		return out;
	}

	public static int duration(ServerPlayer player, String id, int baseTicks) {
		if (baseTicks <= 0) {
			return 0;
		}
		Objects.requireNonNull(player, "player");
		Objects.requireNonNull(id, "id");
		PlayerProfile profile = Profiles.get(player);
		CharacterState state = profile.current();
		if (!isUltimate(id)) {
			int scaled = SkillChannels.of(player).cooldownTicks(baseTicks);
			if ("res".equals(profile.active)) {
				long reduced = (long) scaled - reisenFlatTicks(player, state);
				scaled = (int) Math.max(1L, Math.min(Integer.MAX_VALUE, reduced));
			}
			return scaled;
		}
		return SkillChannels.of(player).ultimateCooldownTicks(baseTicks);
	}

	static int ultimateTicks(int baseTicks, double totalReduction) {
		if (baseTicks <= 0) {
			return 0;
		}
		double reduction = Double.isFinite(totalReduction) ? totalReduction : 0.0;
		double multiplier = Math.max(MIN_COOLDOWN_MULTIPLIER,
				Math.min(MAX_COOLDOWN_MULTIPLIER, 1.0 + reduction));
		long rounded = Math.round(baseTicks * multiplier);
		return (int) Math.max(1L, Math.min(Integer.MAX_VALUE, rounded));
	}

	private static long reisenFlatTicks(ServerPlayer player, CharacterState state) {
		Map<String, Integer> stats = EffectiveStats.of(player, state);
		int intPoints = StatMath.clampStat(stats.getOrDefault("int", 0));
		int dexPoints = StatMath.clampStat(stats.getOrDefault("dex", 0));
		double seconds = REISEN_REDUCTION_SECONDS_PER_POINT * (intPoints + dexPoints);
		return Math.round(seconds * CooldownClock.TICKS_PER_SECOND);
	}

	private static boolean isUltimate(String id) {
		return id.endsWith("_ultimate");
	}

	private static State state(ServerPlayer player) {
		return player.getAttachedOrCreate(ATTACHMENT, State::new);
	}

	private static String characterId(ServerPlayer player) {
		return Profiles.get(player).active;
	}

	private static long gameTime(ServerPlayer player) {
		return player.level().getGameTime();
	}

	private static long saturatedAdd(long now, long ticks) {
		if (ticks > 0L && now > Long.MAX_VALUE - ticks) {
			return Long.MAX_VALUE;
		}
		return now + ticks;
	}

	public static final class State {
		private static final Codec<Map<String, Map<String, Long>>> RAW = Codec.unboundedMap(
				Codec.STRING, Codec.unboundedMap(Codec.STRING, Codec.LONG));
		public static final Codec<State> CODEC = RAW.xmap(State::fromMap, State::asMap);

		private final Map<String, Map<String, Long>> deadlines = new LinkedHashMap<>();

		public State() {
		}

		private static State fromMap(Map<String, Map<String, Long>> source) {
			State state = new State();
			if (source == null) {
				return state;
			}
			for (Map.Entry<String, Map<String, Long>> entry : source.entrySet()) {
				String character = entry.getKey();
				Map<String, Long> cooldowns = entry.getValue();
				if (character == null || cooldowns == null) {
					continue;
				}
				state.deadlines.put(character, new LinkedHashMap<>(cooldowns));
			}
			return state;
		}

		private Map<String, Map<String, Long>> asMap() {
			Map<String, Map<String, Long>> out = new LinkedHashMap<>();
			for (Map.Entry<String, Map<String, Long>> entry : deadlines.entrySet()) {
				if (!entry.getValue().isEmpty()) {
					out.put(entry.getKey(), new LinkedHashMap<>(entry.getValue()));
				}
			}
			return out;
		}

		private Map<String, Long> character(String character) {
			return deadlines.computeIfAbsent(character, key -> new LinkedHashMap<>());
		}

		private Map<String, Long> existingCharacter(String character) {
			return deadlines.get(character);
		}
	}
}
