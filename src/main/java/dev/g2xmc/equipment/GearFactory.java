package dev.g2xmc.equipment;

import com.google.gson.Gson;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Immutable, classpath-backed equipment definitions shared by drops, menus and stat readers. */
public final class GearFactory {
	private record Channel(int id, String name, boolean positive, double[][] ranges) {}
	private record Part(int id, int kind, Map<String, Double> stats, Map<Integer, Double> gains) {}
	private record Definition(String stat, List<String> positive_stats, List<String> negative_stats,
			Map<Integer, Integer> required, Map<Integer, Integer> positive, Map<Integer, Integer> negative,
			Map<Integer, Double> fixed) {}
	private record Source(List<Channel> channels, List<Part> parts, Map<Integer, Definition> pools,
			Map<Integer, int[]> budgets, Map<Integer, int[]> statClasses) {}
	private record Adaptation(Map<String, Integer> classes, double[] weights, double growth, double maxBonus,
			double negativeChance, double primaryPoints, double secondaryPoints) {}
	private record ItemRule(Definition def, GearAffixes picker, int kind, int minStats, int maxStats) {}

	private static final Source DATA = load("gear_rules", Source.class);
	private static final Adaptation MC = load("gear_adaptation", Adaptation.class);
	private static final Map<Integer, ItemRule> RULES = loadRules();

	private GearFactory() {}

	private static <T> T load(String name, Class<T> type) {
		String file = "/data/g2xmc/gameplay/" + name + ".json";
		try (var stream = GearFactory.class.getResourceAsStream(file)) {
			if (stream == null) throw new IllegalStateException("Missing " + file);
			return new Gson().fromJson(new InputStreamReader(stream, StandardCharsets.UTF_8), type);
		} catch (IOException error) {
			throw new IllegalStateException("Cannot read " + file, error);
		}
	}

	private static Map<Integer, ItemRule> loadRules() {
		if (DATA.channels().size() != 55 || DATA.parts().size() != 76 || DATA.pools().size() != 666
				|| !(MC.negativeChance() >= 0 && MC.negativeChance() <= 1)
				|| !(MC.primaryPoints() > 0 && MC.secondaryPoints() >= 0)) {
			throw new IllegalStateException("Invalid gear definitions or adaptation");
		}
		List<GearRolls.Choice> channels = new ArrayList<>();
		for (Channel c : DATA.channels()) {
			if (c.id() != channels.size() + 1 || c.ranges().length != 4 || c.name().isBlank()) {
				throw new IllegalStateException("Bad gear channel " + c.id());
			}
			var bounds = Arrays.stream(c.ranges()).map(r -> new GearRolls.Range(r[0], r[1])).toList();
			channels.add(new GearRolls.Choice(c.id(), bounds));
		}
		for (int i = 0; i < DATA.parts().size(); i++) {
			Part part = DATA.parts().get(i);
			if (part.id() != GearRolls.MIN_PART_ID + i || part.kind() < 0 || part.kind() > 3
					|| (part.stats().isEmpty() && part.gains().isEmpty())) {
				throw new IllegalStateException("Bad gear upgrade " + part.id());
			}
		}
		var curve = new GearRolls.Rules(MC.weights(), MC.growth(), MC.maxBonus());
		Map<Integer, ItemRule> result = new HashMap<>();
		for (int id = 1; id <= 666; id++) {
			var item = GameplayData.items().get(id);
			var def = DATA.pools().get(id);
			int grade = Integer.parseInt(item.rarityEnum().substring("NewEnumerator".length()));
			int[] budget = DATA.budgets().get(grade);
			int[] stats = DATA.statClasses().get(grade);
			int kind = MC.classes().get(item.kindEnum());
			if (kind < 1 || kind > 3 || budget[0] < 1 || budget[1] > GearRollCodec.MAX_POINTS
					|| budget[2] > GearRollCodec.MAX_UPGRADES || stats[0] < 1 || stats[1] > 2 || stats[1] < stats[0]) {
				throw new IllegalStateException("Bad gear budget for " + id);
			}
			var source = new GearAffixes.Source(def.required(), def.positive(), def.negative(),
					List.copyOf(channels), budget[0], budget[1], budget[2]);
			result.put(id, new ItemRule(def, GearAffixes.decoded(source, curve, MC.negativeChance()),
					kind, stats[0], stats[1]));
		}
		return Map.copyOf(result);
	}

	public static void init() {
		// Resolve once at bootstrap rather than opening files on the first kill.
		GearBonuses.membership();
	}

	public static String name(int channel) {
		return DATA.channels().get(channel - 1).name();
	}

	public static double fixed(int id, int channel) {
		var rule = RULES.get(id);
		return rule == null ? 0 : rule.def().fixed().getOrDefault(channel, 0.0);
	}

	public static ItemStack create(int id, long seed) {
		var rule = RULES.get(id);
		if (rule == null) throw new IllegalArgumentException("Not equipment: " + id);
		var stack = new ItemStack(G2Items.catalogueItem(id));
		stack.set(G2Components.GEAR_ROLL, rule.picker().roll(seed));
		return stack;
	}

	private static ItemRule rule(ItemStack stack) {
		return stack.isEmpty() || stack.getCount() != 1 ? null : RULES.get(G2Items.catalogueId(stack.getItem()));
	}

	private static boolean compatible(ItemRule rule, int partId) {
		if (partId < GearRolls.MIN_PART_ID || partId > GearRolls.MAX_PART_ID) return false;
		int kind = DATA.parts().get(partId - GearRolls.MIN_PART_ID).kind();
		return kind == 0 || kind == rule.kind();
	}

	private static GearRolls.State validated(ItemRule rule, ItemStack stack) {
		if (rule == null) return null;
		var state = stack.get(G2Components.GEAR_ROLL);
		if (state == null) return null;
		var pool = rule.picker().pool();
		if (state.points().size() < pool.minPoints() || state.points().size() > pool.maxPoints()
				|| state.upgradeParts().size() > pool.maxUpgrades()) return null;
		for (int part : state.upgradeParts()) if (!compatible(rule, part)) return null;
		// Generation puts distinct required picks first, then signed optional picks.
		// Validate against this item's own windows, not just the global absolute maximum.
		int required = Math.min(state.points().size(), rule.def().required().size());
		Set<Integer> seen = new HashSet<>();
		for (int i = 0; i < state.points().size(); i++) {
			var point = state.points().get(i);
			int id = point.channel();
			var channel = DATA.channels().get(id - 1);
			if (point.rangeIndex() >= channel.ranges().length) return null;
			double[] range = channel.ranges()[point.rangeIndex()];
			if (i < required) {
				if (!seen.add(id) || !matches(rule.def().required().get(id), point, range, false)) return null;
			} else if (!matches(rule.def().positive().get(id), point, range, false)
					&& !matches(rule.def().negative().get(id), point, range, true)) return null;
		}
		return state;
	}

	private static boolean matches(Integer tier, GearRolls.Point point, double[] range, boolean flipped) {
		if (tier == null || (tier != 0 && tier != point.rangeIndex())) return false;
		double value = flipped ? -point.value() : point.value();
		return value >= range[0] - 1e-8 && value <= range[1] + 1e-8;
	}

	public static boolean upgrade(ItemStack gear, int partId) {
		var rule = rule(gear);
		var state = validated(rule, gear);
		if (state == null || !compatible(rule, partId)) return false;
		var result = GearRolls.upgrade(state, rule.picker().pool(), partId, true);
		if (result.equals(state)) return false;
		gear.set(G2Components.GEAR_ROLL, result);
		return true;
	}

	public static boolean clear(ItemStack gear) {
		var state = validated(rule(gear), gear);
		if (state == null || state.upgradeParts().isEmpty()) return false;
		gear.set(G2Components.GEAR_ROLL, GearRolls.clearUpgrades(state));
		return true;
	}

	public static boolean reroll(ItemStack gear, GearRolls.Mode mode, long seed) {
		var rule = rule(gear);
		if (rule == null || mode == null) return false;
		var state = validated(rule, gear);
		// Static catalogue stacks (e.g. test supplies) can receive their first
		// roll from the workshop. Do not overwrite a corrupt roll.
		if (state == null && gear.has(G2Components.GEAR_ROLL)) return false;
		if (state != null && state.rerolls() >= GearRollCodec.MAX_REROLLS) return false;
		var next = state == null ? rule.picker().roll(seed) : rule.picker().reroll(state, mode, seed);
		gear.set(G2Components.GEAR_ROLL, next);
		return true;
	}

	public static Map<Integer, Double> raw(ItemStack stack) {
		var rule = rule(stack);
		if (rule == null) return Map.of();
		var gains = new TreeMap<>(rule.def().fixed());
		var state = validated(rule, stack);
		if (state != null) {
			for (var hit : GearRolls.merge(state, rule.picker().pool())) {
				gains.merge(hit.channel(), hit.value(), Double::sum);
			}
			for (int id : state.upgradeParts()) {
				DATA.parts().get(id - GearRolls.MIN_PART_ID).gains().forEach(
						(key, value) -> gains.merge(key, value, Double::sum));
			}
		}
		return Collections.unmodifiableMap(gains);
	}

	public static Map<String, Double> attributes(ItemStack stack) {
		var rule = rule(stack);
		var state = validated(rule, stack);
		if (state == null) return Map.of();
		var attributes = new TreeMap<String, Double>();
		attributes.put(rule.def().stat(), MC.primaryPoints());
		// MC adaptation: derive the secondary attribute from the ordered
		// channels, so a value-only reroll preserves attribute identities.
		long signature = 1;
		for (var p : state.points()) signature = 31 * signature + p.channel();
		Random random = new Random(signature);
		if (random.nextInt(rule.minStats(), rule.maxStats() + 1) == 2) {
			boolean penalty = random.nextDouble() < MC.negativeChance();
			var candidates = penalty ? rule.def().negative_stats() : rule.def().positive_stats();
			if (!candidates.isEmpty()) {
				String attribute = candidates.get(random.nextInt(candidates.size()));
				attributes.merge(attribute, penalty ? -MC.secondaryPoints() : MC.secondaryPoints(), Double::sum);
			}
		}
		for (int id : state.upgradeParts()) {
			DATA.parts().get(id - GearRolls.MIN_PART_ID).stats().forEach(
					(key, value) -> attributes.merge(key, value, Double::sum));
		}
		return Collections.unmodifiableMap(attributes);
	}
}
