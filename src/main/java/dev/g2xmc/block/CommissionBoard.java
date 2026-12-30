package dev.g2xmc.block;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Optional;
import dev.g2xmc.block.CommissionSites.Site;
import dev.g2xmc.block.CommissionSites.Visit;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.g2xmc.G2xmc;
import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.data.WorkstationRules;
import dev.g2xmc.data.WorkstationRules.Job;
import dev.g2xmc.data.WorkstationRules.Reward;
import dev.g2xmc.entity.Variant;
import dev.g2xmc.equipment.EquipmentQuality;
import dev.g2xmc.loot.GearLoot;
import dev.g2xmc.net.DailyTracker;
import net.minecraft.world.item.ItemStack;
import dev.g2xmc.entity.NecromorphMob;
import dev.g2xmc.entity.G2Entities;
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
		HUNT("中大型尸变体", "清剿刃臂、骨弓、囊爆、重装或闪袭，队员击杀也计入。"),
		DISASSEMBLE("弹药原料", "拆解回收品或装备，按实际入账的原料累计。"),
		SELL("信用点", "在狸猫市场出售物品，按实际入账的信用点累计。"),
		SURVEY("确认物资", "清除箱旁 8 格内的尸变体，保持安全 2 秒后空手潜行右键。"),
		ANOMALY("异常源", "击毁标出的侵染巢刷怪笼。"),
		MARK("资源标记", "空手潜行右键箱子、单垛和堆叠草垛，各一次。");

		private final String display;
		private final String brief;
		Kind(String display, String brief) { this.display = display; this.brief = brief; }
		public String display() { return display; }
		static Kind of(int id) {
			return switch (id / 100) {
				case 41 -> SURVEY;
				case 42 -> ANOMALY;
				case 44 -> MARK;
				case 45 -> HUNT;
				case 48 -> DISASSEMBLE;
				case 49 -> SELL;
				default -> throw new IllegalArgumentException("Unknown daily " + id);
			};
		}
	}

	private static final Codec<Long> AMOUNT = Codec.LONG.validate(n -> n >= 0
			? com.mojang.serialization.DataResult.success(n) : com.mojang.serialization.DataResult.error(() -> "Negative payout"));
	private static final Codec<Reward> PAY = RecordCodecBuilder.create(i -> i.group(
			Codec.intRange(0, Integer.MAX_VALUE).fieldOf("exp").forGetter(Reward::exp),
			AMOUNT.fieldOf("credits").forGetter(Reward::credits),
			AMOUNT.fieldOf("tech").forGetter(Reward::tech),
			AMOUNT.fieldOf("scrap").forGetter(Reward::scrap),
			Codec.intRange(1, 4).fieldOf("item").forGetter(Reward::item),
			Codec.intRange(1, 3).fieldOf("count").forGetter(Reward::count)
	).apply(i, Reward::new));

	public record Entry(int id, long instance, int stars, int required, int progress, Reward pay,
			boolean claimed, boolean accepted, Optional<Visit> visit) {
		static final Codec<Entry> CODEC = RecordCodecBuilder.<Entry>create(i -> i.group(
				Codec.INT.fieldOf("id").forGetter(Entry::id),
				Codec.LONG.fieldOf("instance").forGetter(Entry::instance),
				Codec.intRange(1, 3).fieldOf("stars").forGetter(Entry::stars),
				Codec.intRange(1, Integer.MAX_VALUE).fieldOf("required").forGetter(Entry::required),
				Codec.INT.fieldOf("progress").forGetter(Entry::progress),
				PAY.fieldOf("pay").forGetter(Entry::pay),
				Codec.BOOL.fieldOf("claimed").forGetter(Entry::claimed),
				Codec.BOOL.fieldOf("accepted").forGetter(Entry::accepted),
				Visit.CODEC.optionalFieldOf("visit").forGetter(Entry::visit)
		).apply(i, Entry::new)).validate(e -> WorkstationRules.COMMISSION.jobs().containsKey(e.id)
				&& e.progress >= 0 && e.progress <= e.required && (e.accepted || (!e.claimed && e.progress == 0))
				? com.mojang.serialization.DataResult.success(e)
				: com.mojang.serialization.DataResult.error(() -> "Invalid daily " + e.id));

		public Kind kind() { return Kind.of(id); }
		public long creditReward() { return pay.credits(); }
		public long techReward() { return pay.tech(); }
		public int expReward() { return pay.exp(); }
		EquipmentQuality quality() {
			return switch (pay.item()) {
				case 1 -> EquipmentQuality.GOOD;
				case 2 -> EquipmentQuality.VERY_GOOD;
				case 3 -> EquipmentQuality.EPIC;
				case 4 -> EquipmentQuality.FORGET;
				default -> throw new IllegalArgumentException("Unknown reward pool " + pay.item());
			};
		}
		boolean active() { return accepted && !claimed; }
		String title() { return WorkstationRules.COMMISSION.jobs().get(id).name(); }
		Entry select(boolean take) { return new Entry(id, instance, stars, required, 0, pay, false, take, visit.map(v -> new Visit(v.site(), 0, v.blocked()))); }
		Entry withProgress(int value) { return new Entry(id, instance, stars, required, value, pay, claimed, accepted, visit); }
		Entry visit(Visit v) { return new Entry(id, instance, stars, required, progress, pay, claimed, accepted, Optional.of(v)); }
		Entry claim() { return new Entry(id, instance, stars, required, progress, pay, true, true, visit); }
	}

	static Entry offer(Job job, long seed, int stars) {
		return new Entry(job.id(), seed, stars, job.required(), 0, job.reward(stars), false, false, Optional.empty());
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
		final List<ItemStack> pending = new ArrayList<>();
		final List<Site> known = new ArrayList<>();
		final java.util.Map<Long, Integer> safeTicks = new java.util.HashMap<>();
		boolean hasSites;
		boolean newSites;
		DailyTracker lastTracker;

		static final Codec<State> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.LONG.optionalFieldOf("day", Long.MIN_VALUE).forGetter(state -> state.day),
				Codec.LONG.optionalFieldOf("revision", 0L).forGetter(state -> state.revision),
				Codec.LONG.optionalFieldOf("dailyTechDay", Long.MIN_VALUE)
						.forGetter(state -> state.dailyTechDay),
				Codec.intRange(0, 3).fieldOf("techRank").forGetter(state -> state.techRank),
				Codec.intRange(ENTRIES, MAX_TASKS).fieldOf("limit").forGetter(state -> state.limit),
				Codec.BOOL.fieldOf("announced").forGetter(state -> state.announced),
				Entry.CODEC.listOf(0, MAX_OFFERS).optionalFieldOf("entries", List.of())
						.forGetter(state -> List.copyOf(state.entries)),
				ItemStack.CODEC.listOf(0, 108).optionalFieldOf("pending", List.of())
						.forGetter(state -> List.copyOf(state.pending)),
				Site.CODEC.listOf(0, CommissionSites.HISTORY).optionalFieldOf("sites", List.of())
						.forGetter(state -> List.copyOf(state.known))
		).apply(instance, State::fromCodec));

		private static State fromCodec(long day, long revision, long dailyTechDay,
				int techRank, int limit, boolean announced, List<Entry> entries, List<ItemStack> pending, List<Site> sites) {
			State state = new State();
			state.day = day;
			state.revision = revision;
			state.dailyTechDay = dailyTechDay;
			state.techRank = techRank;
			state.limit = limit;
			state.announced = announced;
			state.dirty = true;
			state.entries = new ArrayList<>(entries);
			state.pending.addAll(pending);
			state.known.addAll(sites);
			state.hasSites = entries.stream().anyMatch(e -> e.visit.isPresent());
			state.newSites = !sites.isEmpty();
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
		CommissionSites.init();
	}

	/** Daily research is independent of induction. Do not create offers until the board unlocks. */
	public static void onDaily(ServerPlayer player) {
		if (player == null || Profiles.get(player).quarantined()) return;
		dev.g2xmc.player.CreditSpendReward.tryPending(player);
		State state = rawState(player);
		deliver(player, state);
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
		State state = rawState(player);
		CommissionSites.discover(player, state);
		ensureDay(state, player, currentDay(player));
		if (state.hasSites) CommissionSites.refresh(player, state);
		if (state.newSites) {
			int before = state.entries.size();
			fill(state, state.entries, state.limit, player, seed(player, state.day, state.revision));
			if (state.entries.size() != before) changed(state);
			state.newSites = false;
		}
		deliver(player, state);
		if (!state.announced) {
			state.announced = true;
			player.sendSystemMessage(Component.literal("今日委托 · 候选 " + state.entries.size() + " 条，可完成 " + state.limit
					+ " 条，已接进度跨日保留。完成自动发奖，第三条额外获得 " + BONUS + " 科研点。"));
		}
	}

	public static int held(ServerPlayer player) { return rawState(player).pending.size(); }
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
		return Math.max(REROLL_INDEX, state(player).entries.size()) + 1;
	}

	public static int units(ServerPlayer player, int index) {
		var board = state(player);
		int task = entryIndexFor(index, board.entries.size());
		return task < 0 ? 0 : board.entries.get(task).progress;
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
		String what = e.kind().display();
		String rank = List.of("低", "中", "高").get(e.stars - 1);
		String brief = e.active() && e.progress == e.required ? "待结算，检查余额、今日名额和背包空间。" : e.kind().brief;
		if (e.visit.isPresent() && e.progress < e.required) {
			var visit = e.visit.get();
			if (visit.blocked()) brief = "原地点已失效。探索新地点可保留进度，也可免费放弃。";
			else brief = CommissionSites.description(player, visit, e.kind()) + " · " + brief;
		}
		return Component.literal("每日委托 " + e.id + "：" + e.title() + "\n" + rank + "难度 · 等级 "
				+ WorkstationRules.COMMISSION.jobs().get(e.id).level() + "\n"
				+ what + "  " + e.progress + "/" + e.required + "\n" + brief + "\n" + rewards(e));
	}

	private static String rewards(Entry e) {
		var parts = new ArrayList<String>();
		if (e.creditReward() > 0) parts.add(e.creditReward() + " 信用点");
		if (e.techReward() > 0) parts.add(e.techReward() + " 科研点");
		if (e.expReward() > 0) parts.add(e.expReward() + " 经验");
		if (e.pay.scrap() > 0) parts.add(e.pay.scrap() + " 原料");
		parts.add(e.quality().display() + "装备 ×" + e.pay.count());
		return String.join("   ", parts);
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
		if (!e.accepted && e.visit.isPresent()) {
			var v = e.visit.get();
			if (v.blocked() || !CommissionSites.available(player.level(), v.site(), e.kind(), 0)) {
				CommissionSites.refresh(player, state);
				return false;
			}
		}
		state.safeTicks.remove(e.instance);
		if (e.visit.filter(Visit::blocked).isPresent()) state.entries.remove(task);
		else state.entries.set(task, e.select(!e.accepted));
		changed(state);
		return true;
	}

	static void changed(State state) {
		state.hasSites = state.entries.stream().anyMatch(e -> e.visit.isPresent());
		state.version++;
		state.dirty = true;
	}

	/** Run after the triggering transaction so sale, drop and disassembly accounting
	 * see only their own proceeds. Coalesce progress and settlement into a single HUD update. */
	public static void flush(ServerPlayer player) {
		State state = player.getAttached(ATTACHMENT);
		if (state == null || Profiles.get(player).quarantined()) return;
		CommissionSites.tick(player, state);
		boolean retry = player.tickCount % 20 == 0;
		if (retry && !state.pending.isEmpty()) deliver(player, state);
		if (!state.dirty && !retry) return;
		if (!state.dirty && (state.entries.isEmpty() || paid(state) >= state.limit
				|| state.entries.stream().noneMatch(e -> e.active() && e.progress >= e.required))) return;
		ensureDay(state, player, currentDay(player));
		for (int i = 0; i < state.entries.size(); i++) {
			Entry e = state.entries.get(i);
			if (e.active() && e.progress >= e.required) apply(player, row(i));
		}
		if (!state.dirty) return;
		state.dirty = false;
		sendTracker(player, state);
	}

	public static void sync(ServerPlayer player) {
		State state = rawState(player);
		if (!state.entries.isEmpty()) {
			ensureDay(state, player, currentDay(player));
			state.dirty = true;
			state.lastTracker = null;
		}
	}

	private static void sendTracker(ServerPlayer player, State state) {
		var lines = state.entries.stream().filter(Entry::active).map(e -> {
			var target = e.visit.filter(v -> !v.blocked() && e.progress < e.required).map(Visit::next);
			String amount = e.visit.filter(Visit::blocked).isPresent() ? "地点已失效" :
					e.progress == e.required ? "待结算" : e.progress + "/" + e.required;
			return new DailyTracker.Line(e.title() + "  " + amount, target);
		}).toList();
		var tracker = new DailyTracker(state.limit, paid(state), lines);
		if (!tracker.equals(state.lastTracker)) {
			DailyTracker.send(player, state.limit, tracker.paid(), lines);
			state.lastTracker = tracker;
		}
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
		if (entry.pay.scrap() > Long.MAX_VALUE - profile.scrap
				|| !Double.isFinite(profile.current().exp + entry.expReward())
				|| state.pending.size() + entry.pay.count() > 108) return false;
		var goods = new ArrayList<ItemStack>();
		for (int i = 0; i < entry.pay.count(); i++) {
			var stack = GearLoot.dailyReward(entry.quality(), entry.instance + i * 0x9E3779B97F4A7C15L);
			if (stack.isEmpty()) return false;
			goods.add(stack);
		}
		// Seal before awarding experience. Level-up callbacks can synchronously revisit the board.
		state.entries.set(entryIndex, entry.claim());
		state.pending.addAll(goods);
		Economy.add(profile, EconomyRules.Currency.SCRAP, entry.pay.scrap());
		Economy.add(profile, EconomyRules.Currency.CREDITS, entry.creditReward());
		changed(state);
		Economy.add(profile, EconomyRules.Currency.TECH, entry.techReward() + bonus);
		deliver(player, state);
		Progression.awardExp(player, entry.expReward());
		player.sendSystemMessage(Component.literal("委托完成 · " + entry.title() + "   " + rewards(entry)
				+ (bonus == 0 ? "" : "   今日第三条 +" + bonus + " 科研点")
				+ (state.pending.isEmpty() ? "" : "   背包已满，暂存 " + state.pending.size() + " 件")));
		return true;
	}

	private static void deliver(ServerPlayer player, State state) {
		// Each rolled equipment stack is unique. Creative Inventory.add can silently void overflow.
		while (!state.pending.isEmpty()) {
			int slot = player.getInventory().getFreeSlot();
			if (slot < 0) break;
			player.getInventory().setItem(slot, state.pending.getFirst());
			state.pending.removeFirst();
			state.version++;
		}
	}

	/** Only call from committed trade receipts. Kills and field actions use their own verified events. */
	public static void progress(ServerPlayer player, Kind kind, long credited) {
		if (kind == Kind.SELL || kind == Kind.DISASSEMBLE) recordProgress(player, kind, credited);
	}

	public static void onKill(ServerPlayer player, LivingEntity entity) {
		if (!(entity instanceof NecromorphMob) || !(entity instanceof Mob mob) || mob.isAlive()) return;
		var type = mob.getType();
		if (type == G2Entities.NECROMORPH) onKillEvent(player, Variant.MELEE);
		else if (type == G2Entities.NECROMORPH_SKELETON) onKillEvent(player, Variant.RANGED);
		else if (type == G2Entities.NECROMORPH_CREEPER) onKillEvent(player, Variant.BOMBER);
		else if (type == G2Entities.NECROMORPH_SPIDER) onKillEvent(player, Variant.LEAPER);
		else if (type == G2Entities.NECROMORPH_ENDERMAN) onKillEvent(player, Variant.STALKER);
		else if (type == G2Entities.NECROMORPH_BRUTE) onKillEvent(player, Variant.BRUTE);
	}

	static void onKillEvent(ServerPlayer player, Variant variant) {
		if (variant != null && WorkstationRules.COMMISSION.hunt().contains(variant)) recordProgress(player, Kind.HUNT, 1);
	}

	private static void recordProgress(ServerPlayer player, Kind kind, long amount) {
		if (player == null || amount <= 0 || Profiles.get(player).quarantined()) return;
		State state = player.getAttached(ATTACHMENT);
		if (state == null || state.entries.isEmpty()) return;
		ensureDay(state, player, currentDay(player));
		for (int i = 0; i < state.entries.size(); i++) {
			Entry e = state.entries.get(i);
			if (!e.active() || e.kind() != kind || e.progress >= e.required) continue;
			state.entries.set(i, e.withProgress(Job.advance(e.progress, e.required, amount)));
			changed(state);
		}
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
			fill(state, state.entries, state.limit, player, seed(player, today, 0));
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
		fill(state, state.entries, state.limit, player, seed(player, day, revision) ^ 0xD1B54A32D192ED03L);
		changed(state);
	}

	private static List<Entry> replacement(State state, ServerPlayer player) {
		Random random = new Random(seed(player, state.day, state.revision + 1));
		for (int attempt = 0; attempt < 8; attempt++) {
			var next = new ArrayList<>(state.entries);
			next.replaceAll(e -> e.accepted ? e : null);
			fill(state, next, state.limit, player, random.nextLong());
			if (next.stream().anyMatch(n -> state.entries.stream().noneMatch(e -> same(e, n)))) return next;
		}
		return null;
	}

	private static boolean same(Entry a, Entry b) {
		return a.id == b.id && a.visit.map(v -> v.site().origin()).equals(b.visit.map(v -> v.site().origin()));
	}

	private static void fill(State state, List<Entry> entries, int limit, ServerPlayer player, long seed) {
		int level = Profiles.get(player).current().level;
		int count = Math.max(MAX_TASKS, limit + 2);
		Random random = new Random(seed);
		var pool = new ArrayList<Entry>();
		for (var job : WorkstationRules.COMMISSION.jobs().values()) {
			if (level < job.level()) continue;
			if (job.id() >= 4500) {
				pool.add(offer(job, random.nextLong(), job.stars()));
				continue;
			}
			// MC has no fixed G2 region rating. Use the same level bands as the trade and hunt contracts.
			int tier = Math.max(job.stars(), level >= 30 ? 3 : level >= 15 ? 2 : 1);
			for (var site : CommissionSites.candidates(player, state, Kind.of(job.id()))) {
				pool.add(offer(job, random.nextLong(), tier).visit(new Visit(site, 0, false)));
			}
		}
		pool.removeIf(e -> entries.stream().anyMatch(other -> other != null && same(e, other)));
		java.util.Collections.shuffle(pool, random);
		var kinds = java.util.EnumSet.noneOf(Kind.class);
		for (Entry e : entries) if (e != null) kinds.add(e.kind());
		for (int i = 0; i < count && !pool.isEmpty(); i++) {
			if (i < entries.size() && entries.get(i) != null) continue;
			var selected = pool.stream().filter(e -> !kinds.contains(e.kind())).findFirst().orElseGet(() ->
					pool.stream().filter(e -> entries.stream().noneMatch(old -> old != null && old.id == e.id))
							.findFirst().orElse(pool.getFirst()));
			pool.remove(selected);
			kinds.add(selected.kind());
			if (i == entries.size()) entries.add(selected);
			else entries.set(i, selected);
		}
		entries.removeIf(java.util.Objects::isNull);
	}

	private static long seed(ServerPlayer player, long day, long revision) {
		long most = player.getUUID().getMostSignificantBits();
		long least = player.getUUID().getLeastSignificantBits();
		return most ^ Long.rotateLeft(least, 31)
				^ (day * 0x9E3779B97F4A7C15L)
				^ (revision * 0xC2B2AE3D27D4EB4FL);
	}
}
