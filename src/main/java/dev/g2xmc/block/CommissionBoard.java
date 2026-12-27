package dev.g2xmc.block;

import java.util.ArrayList;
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
 * <p>MC adaptation from the owner-authorized plan: three to six commissions are
 * rolled per world day from the six implemented kinds, with at most two of any
 * kind. The base three rows are UI indices 0..2, reroll remains index 3, and
 * talent-added rows are UI indices 4..6. Gameplay events report only actual
 * outcomes: kills report target/elite through {@link #onKill}, while other
 * systems report the obtained credit or handled item amount through
 * {@link #progress(ServerPlayer, Kind, int)}. No event rewards credits or items.
 */
public final class CommissionBoard {
	public static final int ENTRIES = 3;
	public static final int REROLL_INDEX = ENTRIES;
	public static final int MAX_TASKS = ENTRIES + 3;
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
	 * per world day. Paid rerolls never grant it again. Existing same-day rows,
	 * including legacy three-row saves, are extended without discarding progress.
	 */
	public static void onDaily(ServerPlayer player) {
		if (player == null) return;
		ensureDay(rawState(player), player, currentDay(player));
		payDailyResearch(player);
	}

	/** The induction board offers no daily missions. Research is an independent daily benefit. */
	public static void payDailyResearch(ServerPlayer player) {
		if (player == null) {
			return;
		}
		dev.g2xmc.player.CreditSpendReward.tryPending(player);
		State state = rawState(player);
		long today = currentDay(player);
		grantDailyTech(state, player, today);
	}

	public static int size(ServerPlayer player) {
		if (player == null) {
			return 0;
		}
		return state(player).entries.size() + 1;
	}

	/** Snapshot for the board's bars and actions. -1 for reroll, 101 once claimed. */
	public static int displayProgress(ServerPlayer player, int index) {
		if (player == null) return -1;
		var entries = state(player).entries;
		int task = entryIndexFor(index, entries.size());
		if (task < 0) return -1;
		var entry = entries.get(task);
		return entry.claimed() ? 101 : Math.clamp(entry.progress() * 100L / Math.max(1, entry.required()), 0, 100);
	}

	public static Component label(ServerPlayer player, int index) {
		if (player == null) {
			return Component.literal("委托板");
		}
		State state = state(player);
		int entryIndex = entryIndexFor(index, state.entries.size());
		if (entryIndex >= 0) {
			Entry entry = state.entries.get(entryIndex);
			String what = entry.kind() == Kind.KILL_TARGET
					? entry.kind().display() + "·" + entry.targetDisplay()
					: entry.kind().display();
			String status = entry.claimed() ? "已领取"
					: entry.progress() >= entry.required() ? "可领取" : "进行中";
			return Component.literal("每日委托 " + (entryIndex + 1) + "："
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
			if (allClaimed(state)) {
				return false;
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
		if (index < 0) {
			return false;
		}
		ensureDay(state, player, today);
		int entryIndex = entryIndexFor(index, state.entries.size());
		if (entryIndex < 0) {
			return false;
		}
		Entry entry = state.entries.get(entryIndex);
		if (entry.claimed() || entry.progress() < entry.required()) {
			return false;
		}
		PlayerProfile profile = Profiles.get(player);
		if (entry.creditReward() > Long.MAX_VALUE - profile.credits
				|| entry.techReward() > Long.MAX_VALUE - profile.tech) {
			return false;
		}
		state.entries.set(entryIndex, entry.claim());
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
		if (rawState(player).entries.isEmpty()) return;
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
		if (!rawState(player).entries.isEmpty()) recordKill(state(player), target, elite);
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
		ensureDay(state, player, today);
		return state;
	}

	private static State rawState(ServerPlayer player) {
		return player.getAttachedOrCreate(ATTACHMENT, State::new);
	}

	private static boolean ensureDay(State state, ServerPlayer player, long today) {
		if (state.day != today) {
			state.day = today;
			state.revision = 0L;
			state.entries = freshEntries(player, today, state.revision, taskTarget(player));
			return true;
		}
		extendForLevel(state, player, today, state.revision, safeTalentLevel(player));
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
		int safeLevel = safeTalentLevel(player);
		long reward = BASE_DAILY_TECH + TALENT_DAILY_TECH * safeLevel;
		if (profile.tech > Long.MAX_VALUE - reward) return;
		Economy.add(profile, EconomyRules.Currency.TECH, reward);
		state.dailyTechDay = today;
	}

	static int taskTargetForLevel(int level) {
		return ENTRIES + Math.max(0, Math.min(3, level));
	}

	private static int taskTarget(ServerPlayer player) {
		return taskTargetForLevel(safeTalentLevel(player));
	}

	private static int safeTalentLevel(ServerPlayer player) {
		int level = Profiles.get(player).current().talentLevel(DAILY_TECH_TALENT);
		return Math.max(0, Math.min(3, level));
	}

	private static int entryIndexFor(int index, int entries) {
		if (index >= 0 && index < ENTRIES && index < entries) {
			return index;
		}
		if (index <= REROLL_INDEX || index > MAX_TASKS) return -1;
		int extra = index - (REROLL_INDEX + 1);
		if (extra >= 0 && ENTRIES + extra < entries) {
			return ENTRIES + extra;
		}
		return -1;
	}

	private static boolean allClaimed(State state) {
		if (state.entries.isEmpty()) {
			return true;
		}
		for (Entry entry : state.entries) {
			if (!entry.claimed()) {
				return false;
			}
		}
		return true;
	}

	static void extendForLevel(State state, ServerPlayer player, long day, long revision, int level) {
		extendTo(state, player, day, revision, taskTargetForLevel(level));
	}

	private static void extendTo(State state, ServerPlayer player, long day, long revision, int target) {
		if (state.entries.size() >= target) {
			return;
		}
		int[] counts = new int[Kind.values().length];
		for (Entry entry : state.entries) {
			counts[entry.kind().ordinal()]++;
		}
		long rollSeed = seed(player, day, revision);
		Random random = new Random(rollSeed ^ 0xD1B54A32D192ED03L);
		List<Entry> next = new ArrayList<>(state.entries);
		while (next.size() < target) {
			int index = next.size();
			Kind kind = chooseKind(counts, random);
			counts[kind.ordinal()]++;
			next.add(entry(kind, index, rollSeed));
		}
		state.entries = next;
	}

	private static List<Entry> freshEntries(ServerPlayer player, long day, long revision, int target) {
		int[] counts = new int[Kind.values().length];
		long rollSeed = seed(player, day, revision);
		Random random = new Random(rollSeed);
		List<Entry> entries = new ArrayList<>(target);
		for (int i = 0; i < target; i++) {
			Kind kind = chooseKind(counts, random);
			counts[kind.ordinal()]++;
			entries.add(entry(kind, i, rollSeed));
		}
		return entries;
	}

	private static Kind chooseKind(int[] counts, Random random) {
		List<Kind> fresh = new ArrayList<>();
		List<Kind> available = new ArrayList<>();
		for (Kind kind : Kind.values()) {
			int used = counts[kind.ordinal()];
			if (used < 2) {
				available.add(kind);
				if (used == 0) {
					fresh.add(kind);
				}
			}
		}
		List<Kind> choices = fresh.isEmpty() ? available : fresh;
		return choices.get(random.nextInt(choices.size()));
	}

	private static Entry entry(Kind kind, int index, long rollSeed) {
		Difficulty[] difficulties = Difficulty.values();
		Difficulty difficulty = difficulties[index % difficulties.length];
		String target = kind == Kind.KILL_TARGET
				? Target.roll(rollSeed + 0x9E3779B97F4A7C15L * (long) (index + 1)).name()
				: "";
		return new Entry(kind, target, difficulty.required, 0,
				difficulty.credits, difficulty.tech, difficulty.exp, false);
	}

	private static void rollInto(State state, ServerPlayer player, long day, long revision) {
		int target = Math.max(taskTarget(player),
				Math.min(MAX_TASKS, state.entries.size()));
		long rollSeed = seed(player, day, revision);
		int[] counts = new int[Kind.values().length];
		Entry[] preserved = new Entry[target];
		for (int i = 0; i < target && i < state.entries.size(); i++) {
			Entry old = state.entries.get(i);
			if (old.claimed()) {
				preserved[i] = old;
				counts[old.kind().ordinal()]++;
			}
		}
		Random random = new Random(rollSeed ^ 0xA5A3564E27F8862BL);
		List<Entry> next = new ArrayList<>(target);
		for (int i = 0; i < target; i++) {
			if (preserved[i] != null) {
				next.add(preserved[i]);
				continue;
			}
			Kind kind = chooseKind(counts, random);
			counts[kind.ordinal()]++;
			next.add(entry(kind, i, rollSeed));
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
