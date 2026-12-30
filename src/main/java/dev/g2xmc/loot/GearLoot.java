package dev.g2xmc.loot;

import dev.g2xmc.talent.TalentActions;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.g2xmc.G2xmc;
import dev.g2xmc.data.FormalQualityWeights;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.ItemDefinitions;
import dev.g2xmc.equipment.EquipmentQuality;
import dev.g2xmc.equipment.GearFactory;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.player.RewardBonuses;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/**
 * WP4 B5: formal quality loot runtime.
 *
 * <p>Enemy cohorts keep their decoded joint (drop rate, min count, max count)
 * rows from {@code loot_policy.json}: one row is chosen uniformly first, then
 * its own rate and count range are rolled. Chest uses the configurable single
 * row. Quality is drawn from {@link FormalQualityWeights} restricted to the
 * player's unlocked level gates and renormalised over those weights. Items are
 * drawn uniformly from the 666 formal equipment rows of the chosen quality.
 * No pity or guaranteed equipment rule is added, and D171 is not applied here.
 */
public final class GearLoot {
	private static final String RESOURCE = "data/g2xmc/gameplay/loot_policy.json";
	private static final String CHEST_TABLE_PATH = "chests/field_site";
	private static final String CHEST_COHORT = "chest";
	private static final int EQUIPMENT_TOTAL = 666;

	private record DropRow(double rate, int min, int max) {
	}

	private record Gate(EquipmentQuality quality, int minPlayerLevel) {
	}

	private record Policy(Map<String, List<DropRow>> cohorts, List<Gate> gates,
			Map<EquipmentQuality, List<Integer>> equipmentByQuality) {
	}

	private static final Policy POLICY = loadPolicy();
	private static boolean initialized;

	private GearLoot() {
	}

	/** Registers the field-site chest append hook; safe to call more than once. */
	public static synchronized void init() {
		if (initialized) {
			return;
		}
		LootTableEvents.MODIFY_DROPS.register((holder, context, drops) -> {
			boolean target = holder.unwrapKey()
					.map(key -> key.identifier())
					.filter(id -> id.equals(G2xmc.id(CHEST_TABLE_PATH)))
					.isPresent();
			if (!target) {
				return;
			}
			Entity entity = context.getOptionalParameter(LootContextParams.THIS_ENTITY);
			ServerPlayer player = entity instanceof ServerPlayer p ? p : null;
			int playerLevel = player == null ? 0 : Profiles.get(player).current().level;
			double multiplier = player == null ? 1.0 : RewardBonuses.multiplier(player, 46);
			drops.addAll(roll(CHEST_COHORT, playerLevel, context.getRandom().nextLong(),
					multiplier));
		});
		initialized = true;
	}

	/** A daily receipt fixes the item and all component rolls independently of later character changes. */
	public static ItemStack dailyReward(EquipmentQuality quality, long seed) {
		var ids = POLICY.equipmentByQuality().get(quality);
		var random = new java.util.Random(seed);
		int start = random.nextInt(ids.size());
		for (int offset = 0; offset < ids.size(); offset++) {
			var stack = GearFactory.create(ids.get((start + offset) % ids.size()), random.nextLong());
			if (!stack.isEmpty() && !dev.g2xmc.player.RecallLoss.unique(stack)) {
				quality.setOn(stack);
				return stack;
			}
		}
		return ItemStack.EMPTY;
	}

	public static List<ItemStack> roll(String cohort, int playerLevel, long seed) {
		return roll(cohort, playerLevel, seed, 1.0);
	}

	/**
	 * Deterministic roll with an explicit reward multiplier. The decoded rate is
	 * multiplied and capped at 1; decoded count bounds stay unchanged.
	 */
	public static List<ItemStack> roll(String cohort, int playerLevel, long seed,
			double dropRateMultiplier) {
		return roll(cohort, playerLevel, seed, dropRateMultiplier, 0);
	}

	static List<ItemStack> roll(String cohort, int playerLevel, long seed,
			double dropRateMultiplier, int bonusMax) {
		if (cohort == null) {
			throw new IllegalArgumentException("loot cohort must not be null");
		}
		List<DropRow> rows = POLICY.cohorts().get(cohort);
		if (rows == null) {
			throw new IllegalArgumentException("unsupported loot cohort '" + cohort
					+ "' (expected small, normal, big or chest)");
		}
		if (playerLevel < 0) {
			throw new IllegalArgumentException("playerLevel must be >= 0, was " + playerLevel);
		}
		if (!Double.isFinite(dropRateMultiplier) || dropRateMultiplier < 0.0) {
			throw new IllegalArgumentException(
					"dropRateMultiplier must be finite and >= 0, was " + dropRateMultiplier);
		}

		RandomSource random = RandomSource.create(seed);
		DropRow row = rows.get(random.nextInt(rows.size()));
		double rate = Math.min(1.0, Math.max(0.0, row.rate() * dropRateMultiplier));
		if (random.nextDouble() >= rate) {
			return List.of();
		}
		int span = row.max() - row.min() + Math.clamp(bonusMax, 0, 3);
		int count = row.min() + (span == 0 ? 0 : random.nextInt(span + 1));
		if (count == 0) {
			return List.of();
		}

		FormalQualityWeights weights = FormalQualityWeights.current();
		List<FormalQualityWeights.Weight> candidates = new ArrayList<>(POLICY.gates().size());
		double totalWeight = 0.0;
		for (Gate gate : POLICY.gates()) {
			if (playerLevel < gate.minPlayerLevel()) {
				continue;
			}
			FormalQualityWeights.Weight weight = weights.weight(gate.quality());
			if (weight == null) {
				throw new IllegalStateException(
						"missing formal quality weight for " + gate.quality().id());
			}
			candidates.add(weight);
			totalWeight += weight.weight();
		}
		if (candidates.isEmpty() || !Double.isFinite(totalWeight) || totalWeight <= 0.0) {
			throw new IllegalStateException(
					"no unlocked quality weight for player level " + playerLevel);
		}

		List<ItemStack> out = new ArrayList<>(count);
		for (int index = 0; index < count; index++) {
			EquipmentQuality quality = drawQuality(random, candidates, totalWeight);
			List<Integer> ids = POLICY.equipmentByQuality().get(quality);
			if (ids == null || ids.isEmpty()) {
				throw new IllegalStateException(
						"no formal equipment for quality " + quality.id());
			}
			int globalId = ids.get(random.nextInt(ids.size()));
			long itemSeed = random.nextLong();
			ItemStack stack = GearFactory.create(globalId, itemSeed);
			if (stack == null || stack.isEmpty()) {
				throw new IllegalStateException(
						"GearFactory returned an empty stack for equipment " + globalId);
			}
			quality.setOn(stack);
			out.add(stack);
		}
		return List.copyOf(out);
	}

	/**
	 * Server-authoritative death hook for a caller-wired kill event. Spawns the
	 * rolled equipment with vanilla {@code spawnAtLocation}.
	 *
	 * @return number of equipment stacks spawned
	 */
	public static int onDeath(ServerLevel level, Entity victim, ServerPlayer killer) {
		return onDeath(level, victim, killer, false);
	}

	public static int extraDrops(ServerPlayer killer, String cohort) {
		if (killer == null || "small".equals(cohort) || CHEST_COHORT.equals(cohort)) return 0;
		int bonus = TalentActions.rank(killer, 120) + TalentActions.companionRank(killer, 120);
		for (ServerPlayer other : killer.level().players()) {
			if (bonus >= 3) break;
			if (TalentActions.ally(killer, other)) bonus += TalentActions.rank(other, 120);
		}
		return Math.min(bonus, 3);
	}

	public static int onDeath(ServerLevel level, Entity victim, ServerPlayer killer, boolean melee) {
		if (level == null || victim == null) {
			return 0;
		}
		String cohort = switch (NecromorphLoot.tierOf(victim)) {
			case BOSS -> "big";
			case ELITE -> "normal";
			case SMALL -> "small";
		};
		int playerLevel = killer == null ? 0 : Profiles.get(killer).current().level;
		double multiplier = killer == null ? 1.0
				: RewardBonuses.multiplier(killer, 46);
		if (melee) multiplier *= 1 + .5 * TalentActions.rank(killer, 72);
		List<ItemStack> drops = roll(cohort, playerLevel, level.getRandom().nextLong(),
				multiplier, extraDrops(killer, cohort));
		for (ItemStack stack : drops) {
			victim.spawnAtLocation(level, stack);
		}
		return drops.size();
	}

	private static EquipmentQuality drawQuality(RandomSource random,
			List<FormalQualityWeights.Weight> candidates, double totalWeight) {
		double ticket = random.nextDouble() * totalWeight;
		for (FormalQualityWeights.Weight weight : candidates) {
			ticket -= weight.weight();
			if (ticket < 0.0) {
				return weight.quality();
			}
		}
		return candidates.get(candidates.size() - 1).quality();
	}

	private static Policy loadPolicy() {
		InputStream stream = GearLoot.class.getClassLoader().getResourceAsStream(RESOURCE);
		if (stream == null) {
			throw new IllegalStateException("missing loot policy resource " + RESOURCE);
		}
		try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
			JsonElement parsed = JsonParser.parseReader(reader);
			if (!parsed.isJsonObject()) {
				throw new IllegalStateException("loot policy must be a JSON object");
			}
			JsonObject root = parsed.getAsJsonObject();
			int schema = requiredInt(root, "schema", "loot policy");
			if (schema != 1) {
				throw new IllegalStateException("unsupported loot policy schema " + schema);
			}

			JsonObject enemy = requiredObject(root, "enemy", "loot policy");
			JsonObject enemyCohorts = requiredObject(enemy, "cohorts", "loot policy enemy");
			Map<String, List<DropRow>> cohorts = new LinkedHashMap<>();
			for (String cohort : List.of("small", "normal", "big")) {
				JsonObject cohortJson = requiredObject(enemyCohorts, cohort, "loot policy enemy");
				cohorts.put(cohort, parseSamples(cohortJson, cohort));
			}
			cohorts.put(CHEST_COHORT, parseChest(requiredObject(root, "chest", "loot policy")));

			List<Gate> gates = parseGates(root);
			Map<EquipmentQuality, List<Integer>> equipmentByQuality = parseEquipment(root);
			return new Policy(Collections.unmodifiableMap(cohorts), List.copyOf(gates),
					Collections.unmodifiableMap(equipmentByQuality));
		} catch (IOException failure) {
			throw new IllegalStateException(
					"cannot read loot policy resource " + RESOURCE, failure);
		}
	}

	private static List<DropRow> parseSamples(JsonObject cohortJson, String cohort) {
		JsonArray samples = requiredArray(cohortJson, "samples", "enemy cohort " + cohort);
		if (samples.size() == 0) {
			throw new IllegalStateException(
					"enemy cohort " + cohort + " samples must not be empty");
		}
		List<DropRow> rows = new ArrayList<>(samples.size());
		for (int index = 0; index < samples.size(); index++) {
			String label = "enemy cohort " + cohort + " sample " + index;
			JsonElement element = samples.get(index);
			if (!element.isJsonArray()) {
				throw new IllegalStateException(label + " must be an array");
			}
			JsonArray triple = element.getAsJsonArray();
			if (triple.size() != 3) {
				throw new IllegalStateException(
						label + " must contain [rate, min, max]");
			}
			double rate = requiredDoubleElement(triple.get(0), label + " rate");
			if (rate < 0.0 || rate > 1.0) {
				throw new IllegalStateException(
						label + " rate must be within 0..1, was " + rate);
			}
			int min = requiredIntElement(triple.get(1), label + " min");
			int max = requiredIntElement(triple.get(2), label + " max");
			if (min < 0) {
				throw new IllegalStateException(label + " min must be >= 0, was " + min);
			}
			if (max < min) {
				throw new IllegalStateException(
						label + " max " + max + " must be >= min " + min);
			}
			rows.add(new DropRow(rate, min, max));
		}
		return List.copyOf(rows);
	}

	private static List<DropRow> parseChest(JsonObject chest) {
		double rate = requiredDouble(chest, "drop_rate", "loot policy chest");
		if (rate < 0.0 || rate > 1.0) {
			throw new IllegalStateException(
					"loot policy chest drop_rate must be within 0..1, was " + rate);
		}
		int min = requiredInt(chest, "item_count_min", "loot policy chest");
		int max = requiredInt(chest, "item_count_max", "loot policy chest");
		if (min < 0) {
			throw new IllegalStateException(
					"loot policy chest item_count_min must be >= 0, was " + min);
		}
		if (max < min) {
			throw new IllegalStateException(
					"loot policy chest item_count_max " + max + " must be >= min " + min);
		}
		return List.of(new DropRow(rate, min, max));
	}

	private static List<Gate> parseGates(JsonObject root) {
		JsonObject levelGates = requiredObject(root, "level_gates", "loot policy");
		JsonObject adaptation = requiredObject(levelGates, "mc_adaptation_default", "loot policy");
		JsonArray array = requiredArray(adaptation, "gates", "loot policy level gates");
		if (array.size() != EquipmentQuality.values().length) {
			throw new IllegalStateException("loot policy gates must declare six qualities, got "
					+ array.size());
		}
		Map<EquipmentQuality, Gate> byQuality = new EnumMap<>(EquipmentQuality.class);
		for (int index = 0; index < array.size(); index++) {
			String label = "loot policy gate " + index;
			JsonElement element = array.get(index);
			if (!element.isJsonObject()) {
				throw new IllegalStateException(label + " must be an object");
			}
			JsonObject row = element.getAsJsonObject();
			String qualityId = requiredString(row, "quality", label);
			EquipmentQuality quality = EquipmentQuality.byId(qualityId);
			if (quality == null) {
				throw new IllegalStateException(label + " has unknown quality " + qualityId);
			}
			int code = requiredInt(row, "code", label);
			if (code != quality.code()) {
				throw new IllegalStateException(label + " code " + code
						+ " does not match " + quality.id() + " (" + quality.code() + ")");
			}
			int minPlayerLevel = requiredInt(row, "min_player_level", label);
			if (minPlayerLevel < 0) {
				throw new IllegalStateException(
						label + " min_player_level must be >= 0, was " + minPlayerLevel);
			}
			if (byQuality.put(quality, new Gate(quality, minPlayerLevel)) != null) {
				throw new IllegalStateException(label + " duplicates quality " + quality.id());
			}
		}
		List<Gate> ordered = new ArrayList<>(EquipmentQuality.values().length);
		for (EquipmentQuality quality : EquipmentQuality.values()) {
			Gate gate = byQuality.get(quality);
			if (gate == null) {
				throw new IllegalStateException(
						"loot policy gates are missing quality " + quality.id());
			}
			ordered.add(gate);
		}
		return List.copyOf(ordered);
	}

	private static Map<EquipmentQuality, List<Integer>> parseEquipment(JsonObject root) {
		JsonObject equipment = requiredObject(root, "equipment_quality", "loot policy");
		int total = requiredInt(equipment, "total", "loot policy equipment_quality");
		if (total != EQUIPMENT_TOTAL) {
			throw new IllegalStateException("loot policy equipment_quality total must be "
					+ EQUIPMENT_TOTAL + ", was " + total);
		}
		JsonArray counts = requiredArray(equipment, "registered_counts", "loot policy equipment_quality");
		Map<EquipmentQuality, Integer> expected = new EnumMap<>(EquipmentQuality.class);
		int sum = 0;
		for (int index = 0; index < counts.size(); index++) {
			String label = "loot policy equipment_quality count " + index;
			JsonElement element = counts.get(index);
			if (!element.isJsonObject()) {
				throw new IllegalStateException(label + " must be an object");
			}
			JsonObject row = element.getAsJsonObject();
			String qualityId = requiredString(row, "quality", label);
			EquipmentQuality quality = EquipmentQuality.byId(qualityId);
			if (quality == null) {
				throw new IllegalStateException(label + " has unknown quality " + qualityId);
			}
			int code = requiredInt(row, "code", label);
			if (code != quality.code()) {
				throw new IllegalStateException(label + " code " + code
						+ " does not match " + quality.id() + " (" + quality.code() + ")");
			}
			int count = requiredInt(row, "count", label);
			if (count <= 0) {
				throw new IllegalStateException(label + " count must be > 0, was " + count);
			}
			if (expected.put(quality, count) != null) {
				throw new IllegalStateException(label + " duplicates quality " + quality.id());
			}
			sum += count;
		}
		if (expected.size() != EquipmentQuality.values().length || sum != total) {
			throw new IllegalStateException(
					"loot policy equipment_quality counts must cover six tiers summing to "
							+ total + ", got " + expected.size() + " tiers and sum " + sum);
		}

		Map<EquipmentQuality, List<Integer>> buckets = new EnumMap<>(EquipmentQuality.class);
		for (EquipmentQuality quality : EquipmentQuality.values()) {
			buckets.put(quality, new ArrayList<>());
		}
		ItemDefinitions definitions = GameplayData.items();
		for (int globalId = 1; globalId <= EQUIPMENT_TOTAL; globalId++) {
			ItemDefinitions.Entry definition = definitions.get(globalId);
			if (definition == null || !"equipment".equals(definition.section())) {
				throw new IllegalStateException(
						"catalogue global id " + globalId + " is not formal equipment");
			}
			EquipmentQuality quality = EquipmentQuality.byCode(definition.quality() - 1);
			if (quality == null) {
				throw new IllegalStateException(
						"equipment " + globalId + " has invalid quality tier "
								+ definition.quality());
			}
			buckets.get(quality).add(globalId);
		}
		Map<EquipmentQuality, List<Integer>> frozen = new EnumMap<>(EquipmentQuality.class);
		for (EquipmentQuality quality : EquipmentQuality.values()) {
			List<Integer> ids = buckets.get(quality);
			int want = expected.get(quality);
			if (ids.size() != want) {
				throw new IllegalStateException("equipment bucket " + quality.id() + " has "
						+ ids.size() + " items, loot policy expects " + want);
			}
			frozen.put(quality, List.copyOf(ids));
		}
		return frozen;
	}

	private static JsonObject requiredObject(JsonObject parent, String key, String owner) {
		JsonElement value = parent.get(key);
		if (value == null || value.isJsonNull() || !value.isJsonObject()) {
			throw new IllegalStateException(owner + " is missing object " + key);
		}
		return value.getAsJsonObject();
	}

	private static JsonArray requiredArray(JsonObject parent, String key, String owner) {
		JsonElement value = parent.get(key);
		if (value == null || value.isJsonNull() || !value.isJsonArray()) {
			throw new IllegalStateException(owner + " is missing array " + key);
		}
		return value.getAsJsonArray();
	}

	private static String requiredString(JsonObject row, String key, String owner) {
		JsonElement value = row.get(key);
		if (value == null || value.isJsonNull() || !value.isJsonPrimitive()
				|| !value.getAsJsonPrimitive().isString()) {
			throw new IllegalStateException(owner + " is missing string " + key);
		}
		return value.getAsString();
	}

	private static int requiredInt(JsonObject row, String key, String owner) {
		return requiredIntElement(row.get(key), owner + " " + key);
	}

	private static int requiredIntElement(JsonElement value, String label) {
		if (value == null || value.isJsonNull() || !value.isJsonPrimitive()
				|| !value.getAsJsonPrimitive().isNumber()) {
			throw new IllegalStateException(label + " must be an integer");
		}
		try {
			return value.getAsJsonPrimitive().getAsBigDecimal().intValueExact();
		} catch (ArithmeticException | NumberFormatException failure) {
			throw new IllegalStateException(label + " must be an integer", failure);
		}
	}

	private static double requiredDouble(JsonObject row, String key, String owner) {
		return requiredDoubleElement(row.get(key), owner + " " + key);
	}

	private static double requiredDoubleElement(JsonElement value, String label) {
		if (value == null || value.isJsonNull() || !value.isJsonPrimitive()
				|| !value.getAsJsonPrimitive().isNumber()) {
			throw new IllegalStateException(label + " must be a number");
		}
		double result;
		try {
			result = value.getAsDouble();
		} catch (NumberFormatException failure) {
			throw new IllegalStateException(label + " must be a number", failure);
		}
		if (!Double.isFinite(result)) {
			throw new IllegalStateException(label + " must be finite");
		}
		return result;
	}
}
