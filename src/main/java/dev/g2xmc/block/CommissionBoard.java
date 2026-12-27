package dev.g2xmc.block;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.g2xmc.G2xmc;
import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.data.WorkstationRules;
import dev.g2xmc.entity.G2Entities;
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

/** Per-player board, shared by characters. Only the server can change an offer,
 * credit an outcome, or settle a completed job. See D213. */
public final class CommissionBoard {
	public static final int ENTRIES = 3;
	public static final int REROLL_INDEX = ENTRIES;
	public static final int MAX_TASKS = ENTRIES + 3;
	public static final int MAX_OFFERS = MAX_TASKS + 2;
	public static final int AVAILABLE = -2, LOCKED = -3, PAID = 101;
	public static final long BONUS = WorkstationRules.COMMISSION.completionTech();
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
		ENDERMAN("末影人"),
		BRUTE("重装");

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
			long techReward, double expReward, boolean claimed, boolean accepted) {
		static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.STRING.fieldOf("kind").forGetter(entry -> entry.kind().name()),
				Codec.STRING.optionalFieldOf("target", "").forGetter(Entry::target),
				Codec.INT.fieldOf("required").forGetter(Entry::required),
				Codec.INT.fieldOf("progress").forGetter(Entry::progress),
				Codec.LONG.fieldOf("credits").forGetter(Entry::creditReward),
				Codec.LONG.fieldOf("tech").forGetter(Entry::techReward),
				Codec.DOUBLE.fieldOf("exp").forGetter(Entry::expReward),
				Codec.BOOL.fieldOf("claimed").forGetter(Entry::claimed),
				Codec.BOOL.fieldOf("accepted").forGetter(Entry::accepted)
		).apply(instance, Entry::fromCodec));

		public Entry(Kind kind, int required, int progress, long creditReward,
				long techReward, double expReward, boolean claimed) {
			this(kind, "", required, progress, creditReward, techReward, expReward, claimed);
		}

		public Entry(Kind kind, String target, int required, int progress, long credits,
				long tech, double exp, boolean claimed) {
			this(kind, target, required, progress, credits, tech, exp, claimed, true);
		}

		private static Entry fromCodec(String kind, String target, int required, int progress,
				long credits, long tech, double exp, boolean claimed, boolean accepted) {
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
			return new Entry(safeKind, safeTarget, safeRequired, accepted || claimed ? safeProgress : 0,
					Math.max(0L, credits), Math.max(0L, tech), Math.max(0.0, exp), claimed, accepted || claimed);
		}

		public String targetDisplay() {
			if (kind != Kind.KILL_TARGET) {
				return "";
			}
			Target parsed = Target.byName(target);
			return parsed == null ? "任意" : parsed.display();
		}

		boolean active() { return accepted && !claimed; }

		private Entry select(boolean take) {
			return new Entry(kind, target, required, 0, creditReward, techReward, expReward, false, take);
		}

		String title() {
			return switch (kind) {
				case KILL_ENEMY -> "悬赏清剿";
				case LOOT_CREDITS -> "前线搜查";
				case KILL_TARGET -> "追猎·" + targetDisplay();
				case ELITE -> "精英阻击";
				case DISASSEMBLE -> "旧物回收";
				case SELL -> "市场周转";
			};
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
		int techRank;
		int limit = ENTRIES;
		boolean announced;
		// Derived, session-local flags. Re-evaluate pending payouts on join or rollover.
		boolean dirty;
		long version;
		List<Entry> entries = new ArrayList<>();

		static final Codec<State> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.LONG.optionalFieldOf("day", Long.MIN_VALUE).forGetter(state -> state.day),
				Codec.LONG.optionalFieldOf("revision", 0L).forGetter(state -> state.revision),
				Codec.LONG.optionalFieldOf("dailyTechDay", Long.MIN_VALUE)
						.forGetter(state -> state.dailyTechDay),
				Codec.intRange(0, 3).fieldOf("techRank").forGetter(state -> state.techRank),
				Codec.intRange(ENTRIES, MAX_TASKS).fieldOf("limit").forGetter(state -> state.limit),
				Codec.BOOL.fieldOf("announced").forGetter(state -> state.announced),
				Entry.CODEC.listOf(0, MAX_OFFERS).optionalFieldOf("entries", List.of())
						.forGetter(state -> List.copyOf(state.entries))
		).apply(instance, State::fromCodec));

		private static State fromCodec(long day, long revision, long dailyTechDay,
				int techRank, int limit, boolean announced, List<Entry> entries) {
			State state = new State();
			state.day = day;
			state.revision = revision;
			state.dailyTechDay = dailyTechDay;
			state.techRank = techRank;
			state.limit = limit;
			state.announced = announced;
			state.dirty = true;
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

	/** Daily research is independent of induction. Do not create offers until the board unlocks. */
	public static void onDaily(ServerPlayer player) {
		if (player == null || Profiles.get(player).quarantined()) return;
		dev.g2xmc.player.CreditSpendReward.tryPending(player);
		State state = rawState(player);
		long today = currentDay(player);
		grantDailyTech(state, player, today);
		if (!state.entries.isEmpty()) {
			ensureDay(state, player, today);
			if (state.entries.stream().anyMatch(e -> e.active() && e.progress >= e.required)) state.dirty = true;
		}
	}

	/** Learning a rank tops up only the unpaid difference for this world day. */
	public static void onBuildChanged(ServerPlayer player) {
		var state = player.getAttached(ATTACHMENT);
		if (state == null || Profiles.get(player).quarantined()) return;
		long today = currentDay(player);
		grantDailyTech(state, player, today);
		if (!state.entries.isEmpty()) ensureDay(state, player, today);
	}

	public static void onOpen(ServerPlayer player) {
		State state = state(player);
		if (!state.announced) {
			state.announced = true;
			player.sendSystemMessage(Component.literal("今日委托 · 可完成 " + state.limit
					+ " 条，已接进度跨日保留。完成自动发奖，第三条额外获得 " + BONUS + " 科研点。"));
		}
	}

	public static int limit(ServerPlayer player) { return state(player).limit; }
	public static long version(ServerPlayer player) { return state(player).version; }

	public static int paid(ServerPlayer player) { return paid(state(player)); }
	private static int paid(State state) {
		return (int) state.entries.stream().filter(Entry::claimed).count();
	}

	private static boolean hasRoom(State state) {
		return state.entries.stream().filter(Entry::accepted).count() < state.limit;
	}

	public static int size(ServerPlayer player) {
		if (player == null) {
			return 0;
		}
		return state(player).entries.size() + 1;
	}

	/** Progress 0..100 for accepted tasks. Negative values represent unaccepted offers. */
	public static int displayProgress(ServerPlayer player, int index) {
		if (player == null) return -1;
		State state = state(player);
		int task = entryIndexFor(index, state.entries.size());
		if (index == REROLL_INDEX) return hasRoom(state) ? AVAILABLE : LOCKED;
		if (task < 0) return -1;
		var entry = state.entries.get(task);
		if (!entry.accepted) return hasRoom(state) ? AVAILABLE : LOCKED;
		return entry.claimed ? PAID : Math.clamp(entry.progress * 100L / Math.max(1, entry.required), 0, 100);
	}

	public static Component label(ServerPlayer player, int index) {
		if (player == null) return Component.empty();
		if (index == REROLL_INDEX) return Component.literal("重掷未接委托  " + REROLL_COST + " 信用点");
		var entries = state(player).entries;
		int task = entryIndexFor(index, entries.size());
		if (task < 0) return Component.empty();
		Entry e = entries.get(task);
		String what = e.kind.display() + (e.kind == Kind.KILL_TARGET ? "·" + e.targetDisplay() : "");
		String brief = switch (e.kind) {
			case KILL_ENEMY -> "击杀尸变体，按实际到账的信用点累计。";
			case KILL_TARGET -> "只计指定类型的尸变体，普通生物不计。";
			case ELITE -> "神印附近会出现精英。首领不计入。";
			case LOOT_CREDITS -> "开启未搜刮的野外补给箱，按到账信用点累计。";
			case DISASSEMBLE -> "在拆解机回收物品，按成功拆解的件数累计。";
			case SELL -> "在狸猫市场出售物品，按实际成交件数累计。";
		};
		String rank = e.expReward >= Difficulty.HARD.exp ? "高" : e.expReward >= Difficulty.NORMAL.exp ? "中" : "低";
		return Component.literal("每日委托 " + (task + 1) + "：" + e.title() + "\n" + rank + "难度\n"
				+ what + "  " + e.progress + "/" + e.required + "\n" + brief + "\n"
				+ e.creditReward + " 信用点   " + e.techReward + " 科研点   " + (long) e.expReward + " 经验");
	}

	/** Only the menu submits choices. A payout cannot be requested by a client. */
	public static boolean select(ServerPlayer player, int index) {
		if (player == null || Profiles.get(player).quarantined()) return false;
		if (index == REROLL_INDEX) return apply(player, index);
		State state = state(player);
		int task = entryIndexFor(index, state.entries.size());
		if (task < 0) return false;
		Entry e = state.entries.get(task);
		if (e.claimed || e.progress >= e.required || (!e.accepted && !hasRoom(state))) return false;
		state.entries.set(task, e.select(!e.accepted));
		changed(state);
		return true;
	}

	private static void changed(State state) {
		state.version++;
		state.dirty = true;
	}

	/** Run after the triggering transaction so sale, drop and disassembly accounting
	 * see only their own proceeds. Coalesce progress and settlement into a single HUD update. */
	public static void flush(ServerPlayer player) {
		State state = player.getAttached(ATTACHMENT);
		if (state == null || !state.dirty || Profiles.get(player).quarantined()) return;
		ensureDay(state, player, currentDay(player));
		for (int i = 0; i < state.entries.size(); i++) {
			Entry e = state.entries.get(i);
			if (e.active() && e.progress >= e.required) apply(player, row(i));
		}
		state.dirty = false;
		sendTracker(player, state);
	}

	public static void sync(ServerPlayer player) {
		State state = rawState(player);
		if (!state.entries.isEmpty()) {
			ensureDay(state, player, currentDay(player));
			state.dirty = true;
		}
	}

	private static void sendTracker(ServerPlayer player, State state) {
		var lines = state.entries.stream().filter(Entry::active).map(e -> e.title() + "  " + e.progress
				+ "/" + e.required).toList();
		dev.g2xmc.net.DailyTracker.send(player, state.limit, paid(state), lines);
	}

	public static int row(int task) { return task < ENTRIES ? task : task + 1; }

	static boolean apply(ServerPlayer player, int index) {
		if (player == null) {
			return false;
		}
		State state = rawState(player);
		long today = currentDay(player);
		if (index == REROLL_INDEX) {
			if (ensureDay(state, player, today)) {
				return true;
			}
			if (!hasRoom(state) || state.entries.stream().allMatch(Entry::accepted)) {
				return false;
			}
			PlayerProfile profile = Profiles.get(player);
			if (profile.credits < REROLL_COST) {
				player.sendSystemMessage(Component.literal("重掷需要 " + REROLL_COST + " 信用点。"));
				return false;
			}
			// A fully populated low-level pool may have no other eligible offers.
			// Do not charge for a permutation of the same jobs.
			List<Entry> next = replacement(state, player);
			if (next == null) {
				player.sendSystemMessage(Component.literal("没有可替换的委托，未扣信用点。"));
				return false;
			}
			if (!Economy.spend(profile, EconomyRules.Currency.CREDITS, REROLL_COST)) return false;
			state.revision++;
			state.entries = next;
			changed(state);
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
		int done = paid(state);
		if (!entry.active() || done >= state.limit || entry.progress() < entry.required()) {
			return false;
		}
		PlayerProfile profile = Profiles.get(player);
		long bonus = done + 1 == ENTRIES ? BONUS : 0;
		if (entry.creditReward() > Long.MAX_VALUE - profile.credits
				|| entry.techReward() > Long.MAX_VALUE - profile.tech - bonus) {
			return false;
		}
		state.entries.set(entryIndex, entry.claim());
		Economy.add(profile, EconomyRules.Currency.CREDITS, entry.creditReward());
		changed(state);
		Economy.add(profile, EconomyRules.Currency.TECH, entry.techReward() + bonus);
		Progression.awardExp(player, entry.expReward());
		player.sendSystemMessage(Component.literal("委托完成 · " + entry.title() + "   +" + entry.creditReward()
				+ " 信用点   +" + entry.techReward() + " 科研点   +" + (long) entry.expReward() + " 经验"
				+ (bonus == 0 ? "" : "   今日第三条 +" + bonus + " 科研点")));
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
		if (paid(state) >= state.limit) return;
		for (int i = 0; i < state.entries.size(); i++) {
			Entry entry = state.entries.get(i);
			if (!entry.active() || entry.kind() != kind || entry.progress() >= entry.required()) {
				continue;
			}
			int next = (int) Math.min((long) entry.required(), (long) entry.progress() + amount);
			state.entries.set(i, entry.withProgress(next));
			changed(state);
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
		if (paid(state) >= state.limit) return;
		for (int i = 0; i < state.entries.size(); i++) {
			Entry entry = state.entries.get(i);
			if (!entry.active() || entry.progress() >= entry.required()) {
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
			changed(state);
		}
	}

	private static String targetOf(LivingEntity entity) {
		var type = entity.getType();
		if (type == G2Entities.NECROMORPH_BRUTE) return Target.BRUTE.name();
		if (type == G2Entities.NECROMORPH) return Target.ZOMBIE.name();
		if (type == G2Entities.NECROMORPH_SKELETON) return Target.SKELETON.name();
		if (type == G2Entities.NECROMORPH_SPIDER) return Target.SPIDER.name();
		if (type == G2Entities.NECROMORPH_CREEPER) return Target.CREEPER.name();
		if (type == G2Entities.NECROMORPH_ENDERMAN) return Target.ENDERMAN.name();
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
		int limit = taskTarget(player);
		if (state.day < today) {
			state.day = today;
			state.limit = limit;
			state.revision = 0L;
			state.announced = false;
			state.entries.removeIf(e -> !e.active());
			fill(state.entries, state.limit, player, seed(player, today, 0));
			changed(state);
			return true;
		}
		// No loss of already earned slots on a switch or respec, and no stacking across builds.
		if (state.limit < limit) extendForLevel(state, player, state.day, state.revision, limit - ENTRIES);
		return false;
	}

	public static long currentDay(ServerPlayer player) {
		return Math.floorDiv(player.level().getOverworldClockTime(), TICKS_PER_DAY);
	}

	private static void grantDailyTech(State state, ServerPlayer player, long today) {
		if (state.dailyTechDay > today) return;
		boolean fresh = state.dailyTechDay < today;
		int level = safeTalentLevel(player);
		int increase = level - (fresh ? 0 : state.techRank);
		if (!fresh && increase <= 0) return;
		long reward = (fresh ? BASE_DAILY_TECH : 0L) + TALENT_DAILY_TECH * increase;
		PlayerProfile profile = Profiles.get(player);
		if (profile.tech > Long.MAX_VALUE - reward) return;
		Economy.add(profile, EconomyRules.Currency.TECH, reward);
		state.dailyTechDay = today;
		state.techRank = level;
		state.version++;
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
		if (index < 0 || index == REROLL_INDEX) return -1;
		int task = index < REROLL_INDEX ? index : index - 1;
		return task < entries ? task : -1;
	}

	static void extendForLevel(State state, ServerPlayer player, long day, long revision, int level) {
		int limit = taskTargetForLevel(level);
		if (limit <= state.limit) return;
		state.limit = limit;
		// Grow the pool without changing any already quoted task or receipt.
		fill(state.entries, state.limit, player, seed(player, day, revision) ^ 0xD1B54A32D192ED03L);
		changed(state);
	}

	private static List<Entry> replacement(State state, ServerPlayer player) {
		var original = new java.util.HashSet<>(state.entries);
		Random random = new Random(seed(player, state.day, state.revision + 1));
		for (int attempt = 0; attempt < 8; attempt++) {
			var next = new ArrayList<>(state.entries);
			next.replaceAll(e -> e.accepted ? e : null);
			fill(next, state.limit, player, random.nextLong());
			if (!original.equals(new java.util.HashSet<>(next))) return next;
		}
		return null;
	}

	/** Original pool gates 4201/4301 and 480x/490x. No unavailable faction or boss jobs.
	 * Fill the remaining choice slots with a second, distinct quantity per kind. */
	private static void fill(List<Entry> entries, int limit, ServerPlayer player, long seed) {
		int level = Profiles.get(player).current().level;
		int count = Math.max(MAX_TASKS, limit + 2);
		while (entries.size() < count) entries.add(null);
		Random random = new Random(seed);
		for (int i = 0; i < entries.size(); i++) {
			if (entries.get(i) != null) continue;
			List<Kind> fresh = new ArrayList<>(), extra = new ArrayList<>();
			for (Kind kind : Kind.values()) {
				if ((kind == Kind.KILL_TARGET && level < 20) || (kind == Kind.ELITE && level < 30)) continue;
				long used = entries.stream().filter(e -> e != null && e.kind == kind).count();
				if (used == 0) fresh.add(kind);
				if (used == 1) extra.add(kind);
			}
			var choices = fresh.isEmpty() ? extra : fresh;
			Kind kind = choices.get(random.nextInt(choices.size()));
			Entry prior = entries.stream().filter(e -> e != null && e.kind == kind).findFirst().orElse(null);
			entries.set(i, offer(kind, prior, level, random));
		}
	}

	private static Entry offer(Kind kind, Entry prior, int level, Random random) {
		var rules = WorkstationRules.COMMISSION;
		Difficulty tier = switch (kind) {
			case KILL_TARGET -> Difficulty.NORMAL;
			case ELITE -> Difficulty.HARD;
			case LOOT_CREDITS, KILL_ENEMY -> Difficulty.SIMPLE;
			case SELL, DISASSEMBLE -> Difficulty.values()[random.nextInt(level >= 30 ? 3 : level >= 15 ? 2 : 1)];
		};
		int amount = switch (kind) {
			case ELITE -> rules.eliteKills();
			case KILL_TARGET -> rules.targetKills();
			case LOOT_CREDITS -> rules.lootCredits();
			case KILL_ENEMY -> rules.enemyCredits();
			default -> tier.required;
		};
		int factor = prior != null && prior.required == amount ? 2 : 1;
		String target = kind == Kind.KILL_TARGET ? Target.roll(random.nextLong()).name() : "";
		return new Entry(kind, target, (int) Math.min(Integer.MAX_VALUE, (long) amount * factor), 0,
				tier.credits * factor, tier.tech * factor, tier.exp * factor, false, false);
	}

	private static long seed(ServerPlayer player, long day, long revision) {
		long most = player.getUUID().getMostSignificantBits();
		long least = player.getUUID().getLeastSignificantBits();
		return most ^ Long.rotateLeft(least, 31)
				^ (day * 0x9E3779B97F4A7C15L)
				^ (revision * 0xC2B2AE3D27D4EB4FL);
	}
}
