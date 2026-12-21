package dev.g2xmc.block;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.g2xmc.G2xmc;
import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.data.WorkstationRules;
import dev.g2xmc.entity.NecromorphMob;
import dev.g2xmc.entity.Necromorphs;
import dev.g2xmc.player.Economy;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.player.Progression;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.zombie.Zombie;

/**
 * Server-authoritative daily commission board state and transactions.
 *
 * <p>MC adaptation from the owner-authorized plan: three distinct kinds are rolled
 * per world day from the six implemented kinds. Gameplay events report only actual
 * outcomes: kills report target/elite through {@link #onKill}, while other systems
 * report the obtained credit or handled item amount through
 * {@link #progress(ServerPlayer, Kind, int)}. No event rewards credits or items.
 */
public final class CommissionBoard {
	public static final int ENTRIES = 3;
	public static final int REROLL_INDEX = ENTRIES;
	public static final long REROLL_COST = WorkstationRules.COMMISSION.rerollCost();
	public static final long TICKS_PER_DAY = 24_000L;
	public static final long BASE_DAILY_TECH = WorkstationRules.COMMISSION.baseDailyTech();
	public static final long TALENT_DAILY_TECH = 100L;
	public static final String DAILY_TECH_TALENT = "support_035";

	public enum Kind {
		KILL_ENEMY("从侵染怪获得信用点"),
		KILL_TARGET("击杀指定侵染怪"),
		ELITE("击杀精英侵染怪"),
		LOOT_CREDITS("从补给点搜刮信用点"),
		DISASSEMBLE("拆解物品"),
		SELL("超市出售物品");

		private final String display;

		Kind(String display) {
			this.display = display;
		}

		public String display() {
			return display;
		}

		static Kind byName(String name) {
			if (name != null) {
				for (Kind kind : values()) {
					if (kind.name().equals(name)) {
						return kind;
					}
				}
			}
			return KILL_ENEMY;
		}
	}

	public enum Target {
		ZOMBIE("僵尸"),
		SKELETON("骷髅"),
		SPIDER("蜘蛛"),
		CREEPER("苦力怕"),
		ENDERMAN("末影人");

		private final String display;

		Target(String display) {
			this.display = display;
		}

		public String display() {
			return display;
		}

		static Target byName(String name) {
			if (name != null) {
				for (Target target : values()) {
					if (target.name().equals(name)) {
						return target;
					}
				}
			}
			return null;
		}

		static Target roll(long seed) {
			return values()[(int) Math.floorMod(seed, (long) values().length)];
		}
	}

	private enum Difficulty {
		SIMPLE(WorkstationRules.COMMISSION.simple().required(),
				WorkstationRules.COMMISSION.simple().credits(),
				WorkstationRules.COMMISSION.simple().tech(),
				WorkstationRules.COMMISSION.simple().exp()),
		NORMAL(WorkstationRules.COMMISSION.normal().required(),
				WorkstationRules.COMMISSION.normal().credits(),
				WorkstationRules.COMMISSION.normal().tech(),
				WorkstationRules.COMMISSION.normal().exp()),
		HARD(WorkstationRules.COMMISSION.hard().required(),
				WorkstationRules.COMMISSION.hard().credits(),
				WorkstationRules.COMMISSION.hard().tech(),
				WorkstationRules.COMMISSION.hard().exp());

		private final int required;
		private final long credits;
		private final long tech;
		private final double exp;

		Difficulty(int required, long credits, long tech, double exp) {
			this.required = required;
			this.credits = credits;
			this.tech = tech;
			this.exp = exp;
		}
	}

	public record Entry(Kind kind, String target, int required, int progress, long creditReward,
			long techReward, double expReward, boolean claimed) {
		static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.STRING.fieldOf("kind").forGetter(entry -> entry.kind().name()),
				Codec.STRING.optionalFieldOf("target", "").forGetter(Entry::target),
				Codec.INT.fieldOf("required").forGetter(Entry::required),
				Codec.INT.fieldOf("progress").forGetter(Entry::progress),
				Codec.LONG.fieldOf("credits").forGetter(Entry::creditReward),
				Codec.LONG.fieldOf("tech").forGetter(Entry::techReward),
				Codec.DOUBLE.fieldOf("exp").forGetter(Entry::expReward),
				Codec.BOOL.fieldOf("claimed").forGetter(Entry::claimed)
		).apply(instance, Entry::fromCodec));

		public Entry(Kind kind, int required, int progress, long creditReward,
				long techReward, double expReward, boolean claimed) {
			this(kind, "", required, progress, creditReward, techReward, expReward, claimed);
		}

		private static Entry fromCodec(String kind, String target, int required, int progress,
				long credits, long tech, double exp, boolean claimed) {
			Kind safeKind = Kind.byName(kind);
			String safeTarget = "";
			if (safeKind == Kind.KILL_TARGET) {
				Target parsed = Target.byName(target);
				if (parsed != null) {
					safeTarget = parsed.name();
				}
			}
			int safeRequired = Math.max(1, required);
			int safeProgress = Math.max(0, Math.min(progress, safeRequired));
			return new Entry(safeKind, safeTarget, safeRequired, safeProgress,
					Math.max(0L, credits), Math.max(0L, tech), Math.max(0.0, exp), claimed);
		}

		public String targetDisplay() {
			if (kind != Kind.KILL_TARGET) {
				return "";
			}
			Target parsed = Target.byName(target);
			return parsed == null ? "任意" : parsed.display();
		}

		private Entry withProgress(int value) {
			return new Entry(kind, target, required, value, creditReward, techReward,
					expReward, claimed);
		}

		private Entry claim() {
			return new Entry(kind, target, required, progress, creditReward, techReward,
					expReward, true);
		}
	}

	public static final class State {
		long day = Long.MIN_VALUE;
		long revision;
		long dailyTechDay = Long.MIN_VALUE;
		List<Entry> entries = new ArrayList<>();

		static final Codec<State> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.LONG.optionalFieldOf("day", Long.MIN_VALUE).forGetter(state -> state.day),
				Codec.LONG.optionalFieldOf("revision", 0L).forGetter(state -> state.revision),
				Codec.LONG.optionalFieldOf("dailyTechDay", Long.MIN_VALUE)
						.forGetter(state -> state.dailyTechDay),
				Entry.CODEC.listOf().optionalFieldOf("entries", List.of())
						.forGetter(state -> List.copyOf(state.entries))
		).apply(instance, State::fromCodec));

		private static State fromCodec(long day, long revision, long dailyTechDay,
				List<Entry> entries) {
			State state = new State();
			state.day = day;
			state.revision = revision;
			state.dailyTechDay = dailyTechDay;
			state.entries = new ArrayList<>(entries);
			return state;
		}
	}

	public static final AttachmentType<State> ATTACHMENT = AttachmentRegistry
			.<State>builder()
			.persistent(State.CODEC)
			.copyOnDeath()
			.initializer(State::new)
			.buildAndRegister(G2xmc.id("commission_board"));

	private CommissionBoard() {
	}

	/**
	 * Must run during mod initialisation so the persistent attachment exists before
	 * player data is loaded.
	 */
	public static void init() {
	}

	/**
	 * Daily login/day-change entry point. It rolls the day once and grants the
	 * documented base daily tech plus support_035's 100/200/300 bonus exactly once
	 * per world day. Paid rerolls never grant it again.
	 */
	public static void onDaily(ServerPlayer player) {
		if (player != null) dev.g2xmc.player.CreditSpendReward.tryPending(player);
		if (player == null) {
			return;
		}
		State state = rawState(player);
		long today = currentDay(player);
		if (state.day != today) {
			state.day = today;
			state.revision = 0L;
			rollInto(state, player, today, state.revision);
		} else if (state.entries.size() != ENTRIES) {
			rollInto(state, player, today, state.revision);
		}
		grantDailyTech(state, player, today);
	}

	public static int size(ServerPlayer player) {
		if (player == null) {
			return 0;
		}
		state(player);
		return ENTRIES + 1;
	}

	public static Component label(ServerPlayer player, int index) {
		if (player == null) {
			return Component.literal("委托板");
		}
		State state = state(player);
		if (index >= 0 && index < ENTRIES && index < state.entries.size()) {
			Entry entry = state.entries.get(index);
			String what = entry.kind() == Kind.KILL_TARGET
					? entry.kind().display() + "·" + entry.targetDisplay()
					: entry.kind().display();
			String status = entry.claimed() ? "已领取"
					: entry.progress() >= entry.required() ? "可领取" : "进行中";
			return Component.literal("每日委托 " + (index + 1) + "："
					+ what + " " + entry.progress() + "/" + entry.required()
					+ " · 奖励 " + entry.creditReward() + " 信用点 + "
					+ entry.techReward() + " 科研点 + " + entry.expReward() + " 经验"
					+ " [" + status + "]");
		}
		if (index == REROLL_INDEX) {
			return Component.literal("立即重掷每日委托（" + REROLL_COST + " 信用点）");
		}
		return Component.literal("委托板");
	}

	public static boolean apply(ServerPlayer player, int index) {
		if (player == null) {
			return false;
		}
		State state = rawState(player);
		long today = currentDay(player);
		if (index == REROLL_INDEX) {
			if (ensureDay(state, player, today)) {
				return true;
			}
			PlayerProfile profile = Profiles.get(player);
			if (!Economy.spend(profile, EconomyRules.Currency.CREDITS, REROLL_COST)) {
				return false;
			}
			state.revision++;
			rollInto(state, player, today, state.revision);
			dev.g2xmc.player.CreditSpendReward.record(player, REROLL_COST);
			return true;
		}
		if (index < 0 || index >= ENTRIES) {
			return false;
		}
		ensureDay(state, player, today);
		if (index >= state.entries.size()) {
			return false;
		}
		Entry entry = state.entries.get(index);
		if (entry.claimed() || entry.progress() < entry.required()) {
			return false;
		}
		PlayerProfile profile = Profiles.get(player);
		if (entry.creditReward() > Long.MAX_VALUE - profile.credits
				|| entry.techReward() > Long.MAX_VALUE - profile.tech) {
			return false;
		}
		state.entries.set(index, entry.claim());
		Economy.add(profile, EconomyRules.Currency.CREDITS, entry.creditReward());
		Economy.add(profile, EconomyRules.Currency.TECH, entry.techReward());
		Progression.awardExp(player, entry.expReward());
		return true;
	}

	/**
	 * Reports actual gameplay amounts for KILL_ENEMY (credits obtained from
	 * necromorph kills), LOOT_CREDITS (credits obtained from field supply chests),
	 * DISASSEMBLE (successfully dismantled count) and SELL (successfully sold count).
	 * KILL_TARGET and ELITE are accepted only through {@link #onKill}.
	 */
	public static void progress(ServerPlayer player, Kind kind, int amount) {
		if (player == null || kind == null || amount <= 0) {
			return;
		}
		if (kind == Kind.KILL_TARGET || kind == Kind.ELITE) {
			return;
		}
		State state = state(player);
		for (int i = 0; i < state.entries.size(); i++) {
			Entry entry = state.entries.get(i);
			if (entry.claimed() || entry.kind() != kind || entry.progress() >= entry.required()) {
				continue;
			}
			int next = (int) Math.min((long) entry.required(), (long) entry.progress() + amount);
			state.entries.set(i, entry.withProgress(next));
		}
	}

	/**
	 * Reports one dead necromorph. Only KILL_TARGET and ELITE entries advance.
	 * ELITE excludes bosses and counts only the double-health elite variant.
	 */
	public static void onKill(ServerPlayer player, LivingEntity entity) {
		if (player == null || entity == null || !(entity instanceof NecromorphMob)) {
			return;
		}
		if (!(entity instanceof Mob mob)) {
			return;
		}
		String target = targetOf(entity);
		boolean elite = Necromorphs.isElite(mob) && !Necromorphs.isBoss(mob);
		if (target == null && !elite) {
			return;
		}
		recordKill(state(player), target, elite);
	}

	static void onKillEvent(ServerPlayer player, String target, boolean elite) {
		if (player == null) {
			return;
		}
		Target parsed = Target.byName(target);
		String safeTarget = parsed == null ? null : parsed.name();
		if (safeTarget == null && !elite) {
			return;
		}
		recordKill(state(player), safeTarget, elite);
	}

	private static void recordKill(State state, String target, boolean elite) {
		for (int i = 0; i < state.entries.size(); i++) {
			Entry entry = state.entries.get(i);
			if (entry.claimed() || entry.progress() >= entry.required()) {
				continue;
			}
			boolean anyTarget = entry.target().isEmpty() || Target.byName(entry.target()) == null;
			boolean targetHit = target != null && entry.kind() == Kind.KILL_TARGET
					&& (anyTarget || entry.target().equals(target));
			boolean eliteHit = elite && entry.kind() == Kind.ELITE;
			if (!targetHit && !eliteHit) {
				continue;
			}
			int next = (int) Math.min((long) entry.required(), (long) entry.progress() + 1L);
			state.entries.set(i, entry.withProgress(next));
		}
	}

	private static String targetOf(LivingEntity entity) {
		if (entity instanceof Zombie) {
			return Target.ZOMBIE.name();
		}
		if (entity instanceof Skeleton) {
			return Target.SKELETON.name();
		}
		if (entity instanceof Spider) {
			return Target.SPIDER.name();
		}
		if (entity instanceof Creeper) {
			return Target.CREEPER.name();
		}
		if (entity instanceof EnderMan) {
			return Target.ENDERMAN.name();
		}
		return null;
	}

	static State state(ServerPlayer player) {
		State state = rawState(player);
		long today = currentDay(player);
		if (state.day != today) {
			state.day = today;
			state.revision = 0L;
			rollInto(state, player, today, state.revision);
		} else if (state.entries.size() != ENTRIES) {
			rollInto(state, player, today, state.revision);
		}
		return state;
	}

	private static State rawState(ServerPlayer player) {
		return player.getAttachedOrCreate(ATTACHMENT, State::new);
	}

	private static boolean ensureDay(State state, ServerPlayer player, long today) {
		if (state.day != today) {
			state.day = today;
			state.revision = 0L;
			rollInto(state, player, today, state.revision);
			return true;
		}
		if (state.entries.size() != ENTRIES) {
			rollInto(state, player, today, state.revision);
			return true;
		}
		return false;
	}

	private static long currentDay(ServerPlayer player) {
		return Math.floorDiv(player.level().getOverworldClockTime(), TICKS_PER_DAY);
	}

	private static void grantDailyTech(State state, ServerPlayer player, long today) {
		if (state.dailyTechDay >= today) {
			return;
		}
		PlayerProfile profile = Profiles.get(player);
		int level = profile.current().talentLevel(DAILY_TECH_TALENT);
		int safeLevel = Math.max(0, Math.min(3, level));
		long reward = BASE_DAILY_TECH + TALENT_DAILY_TECH * safeLevel;
		if (profile.tech > Long.MAX_VALUE - reward) return;
		Economy.add(profile, EconomyRules.Currency.TECH, reward);
		state.dailyTechDay = today;
	}

	private static void rollInto(State state, ServerPlayer player, long day, long revision) {
		List<Kind> kinds = new ArrayList<>(List.of(Kind.values()));
		long rollSeed = seed(player, day, revision);
		Collections.shuffle(kinds, new Random(rollSeed));
		List<Entry> next = new ArrayList<>(ENTRIES);
		Difficulty[] difficulties = Difficulty.values();
		for (int i = 0; i < ENTRIES; i++) {
			Kind kind = kinds.get(i);
			String target = kind == Kind.KILL_TARGET
					? Target.roll(rollSeed + 0x9E3779B97F4A7C15L * (long) (i + 1)).name()
					: "";
			Difficulty difficulty = difficulties[i];
			next.add(new Entry(kind, target, difficulty.required, 0,
					difficulty.credits, difficulty.tech, difficulty.exp, false));
		}
		state.entries = next;
	}

	private static long seed(ServerPlayer player, long day, long revision) {
		long most = player.getUUID().getMostSignificantBits();
		long least = player.getUUID().getLeastSignificantBits();
		return most ^ Long.rotateLeft(least, 31)
				^ (day * 0x9E3779B97F4A7C15L)
				^ (revision * 0xC2B2AE3D27D4EB4FL);
	}
}
