package dev.g2xmc.data;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Immutable, read-only catalogue of weapon and skill definitions.
 *
 * <p>The tables live in {@code data/g2xmc/gameplay/*.json} and are read from the
 * classpath, so the mod jar is self-contained and no external directory (or UE
 * tooling) is needed at runtime. Loading is lazy and idempotent: it happens on
 * the first access, which may be triggered by {@code G2Items}' static fields
 * before {@code ModInitializer} runs. {@link #init()} exists so the entrypoint can
 * fail fast with a clear error during startup.
 *
 * <p>Only JDK + Gson (already on Minecraft's compile classpath) are used, and
 * no Minecraft class is referenced here, which keeps the whole catalogue
 * unit-testable without a game bootstrap.
 */
public final class GameplayData {
	private static final String WEAPONS_RESOURCE = "/data/g2xmc/gameplay/weapons.json";
	private static final String SKILLS_RESOURCE = "/data/g2xmc/gameplay/skills.json";
	private static final String CHARACTERS_RESOURCE = "/data/g2xmc/gameplay/characters.json";
	private static final String TALENTS_RESOURCE = "/data/g2xmc/gameplay/talents.json";
	private static final String STATS_RESOURCE = "/data/g2xmc/gameplay/stats.json";
	private static final String ARMOR_RESOURCE = "/data/g2xmc/gameplay/armor.json";
	private static final String ECONOMY_RESOURCE = "/data/g2xmc/gameplay/economy.json";
	private static final String CATALOGUE_RESOURCE = "/data/g2xmc/gameplay/catalogue.json";

	private static final Map<String, WeaponDefinition> WEAPONS = loadWeapons();
	private static final Map<Integer, Integer> ERGONOMICS = loadHandling();
	private static final RangeModel RANGE_MODEL = loadRangeModel();
	private static final Map<String, SkillDefinition> SKILLS = loadSkills();
	private static final Map<String, CharacterDefinition> CHARACTERS = loadCharacters();
	private static final Map<String, TalentDefinition> TALENTS = loadTalents();
	private static final Map<String, StatDefinition> STATS = loadStats();
	private static final StatRules STAT_RULES = loadStatRules();
	private static final ArmorRules ARMOR_RULES = loadArmorRules();
	private static final Catalogue CATALOGUE = loadCatalogue();
	private static final ItemDefinitions ITEMS = ItemDefinitions.parse(read("/data/g2xmc/gameplay/items.json"));
	private static final EconomyRules ECONOMY_RULES = loadEconomyRules();

	/** Minecraft-only choices where the source has no hunger or integer-tick equivalent. */
	public record FoodPolicy(int nutrition, float saturation, boolean alwaysEdible, int minimumCooldownTicks) {
		public FoodPolicy {
			if (nutrition < 0 || nutrition > 20 || !Float.isFinite(saturation) || saturation < 0
					|| saturation > 20 || minimumCooldownTicks < 0 || minimumCooldownTicks > 1) {
				throw new IllegalArgumentException("S08 food adaptation out of range");
			}
		}
	}

	public record RangeModel(double effectiveScale, double farFalloffMin) {
		public RangeModel {
			if (!Double.isFinite(effectiveScale) || effectiveScale <= 0.0 || effectiveScale > 1.0) {
				throw new IllegalArgumentException("range_model.effective_scale out of range");
			}
			if (!Double.isFinite(farFalloffMin) || farFalloffMin < 0.0 || farFalloffMin >= 1.0) {
				throw new IllegalArgumentException("range_model.far_falloff_min out of range");
			}
		}

		public double effectiveRange(double baseRange) {
			return Math.max(0.0, baseRange) * effectiveScale;
		}

		public double falloffScale(double distance, double baseRange) {
			if (!Double.isFinite(distance) || distance < 0.0 || baseRange <= 0.0) {
				return 0.0;
			}
			double effective = effectiveRange(baseRange);
			if (distance <= effective) {
				return 1.0;
			}
			if (distance >= baseRange) return farFalloffMin;
			double t = (distance - effective) / (baseRange - effective);
			return 1.0 - t * (1.0 - farFalloffMin);
		}
	}

	private static final Map<String, Double> SKILL_SETTINGS = loadSkillSettings();

	public static double skillSetting(String key, double fallback) {
		return SKILL_SETTINGS.getOrDefault(key, fallback);
	}

	private static Map<String, Double> loadSkillSettings() {
		JsonObject root = read(SKILLS_RESOURCE);
		Map<String, Double> settings = new java.util.HashMap<>();
		for (var entry : root.getAsJsonObject("mc_adaptation").entrySet()) {
			double value = entry.getValue().getAsDouble();
			if (!Double.isFinite(value) || ((entry.getKey().equals("damageScale")
					|| entry.getKey().equals("staminaScale")) && value <= 0)) {
				throw new IllegalStateException("Bad skill setting " + entry.getKey());
			}
			settings.put(entry.getKey(), value);
		}
		for (String key : List.of("damageScale", "staminaScale")) {
			if (settings.getOrDefault(key, 0.0) <= 0) throw new IllegalStateException("Invalid " + key);
		}
		return Map.copyOf(settings);
	}

	private static final FoodPolicy FOOD_POLICY = loadFoodPolicy();

	private static FoodPolicy loadFoodPolicy() {
		String context = "s08_adaptation";
		JsonObject root = read("/data/g2xmc/gameplay/s08_adaptation.json");
		requireSchema(root, context, 1);
		JsonObject policy = obj(root, "mc_adaptation", context);
		return new FoodPolicy(new java.math.BigDecimal(number(policy, "nutrition", context).toString()).intValueExact(),
				number(policy, "saturation", context).floatValue(), bool(policy, "always_edible", context),
				new java.math.BigDecimal(number(policy, "minimum_cooldown_ticks", context).toString()).intValueExact());
	}

	public static FoodPolicy foodPolicy() {
		return FOOD_POLICY;
	}

	private GameplayData() {
	}

	/** Forces class initialisation so a broken table fails during mod startup. */
	public static void init() {
		CharacterActions.current();
		AmmoPressRules.init();
		if (WEAPONS.isEmpty() || SKILLS.isEmpty()) {
			throw new IllegalStateException("gameplay definition tables are empty");
		}
	}

	public static WeaponDefinition weapon(String id) {
		return WEAPONS.get(id);
	}

	public static Map<String, WeaponDefinition> weapons() {
		return WEAPONS;
	}

	public static RangeModel rangeModel() {
		return RANGE_MODEL;
	}

	public static SkillDefinition skill(String id) {
		return SKILLS.get(id);
	}

	public static Map<String, SkillDefinition> skills() {
		return SKILLS;
	}

	/** Skill ids in their declared order, for a given character. */
	public static List<String> skillsOf(String characterId) {
		CharacterDefinition character = CHARACTERS.get(characterId);
		return character == null ? List.of() : character.skills();
	}

	public static CharacterDefinition character(String id) {
		return CHARACTERS.get(id);
	}

	public static Map<String, CharacterDefinition> characters() {
		return CHARACTERS;
	}

	public static TalentDefinition talent(String id) {
		return TALENTS.get(id);
	}

	public static Map<String, TalentDefinition> talents() {
		return TALENTS;
	}

	public static StatDefinition stat(String id) {
		return STATS.get(id);
	}

	public static Map<String, StatDefinition> stats() {
		return STATS;
	}

	public static StatRules statRules() {
		return STAT_RULES;
	}

	public static StatRules.Caps statCaps() {
		return STAT_RULES.caps();
	}

	/** MC -> G2 armour conversion parameters ({@code armor.json}). */
	public static ArmorRules armorRules() {
		return ARMOR_RULES;
	}

	/** Currency conversion, press, reserve and refund parameters ({@code economy.json}). */
	public static EconomyRules economyRules() {
		return ECONOMY_RULES;
	}

	/** The item catalogue (666 decoded equipment rows + 75 suits). */
	public static Catalogue catalogue() {
		return CATALOGUE;
	}

	public static ItemDefinitions items() {
		return ITEMS;
	}

	private static Catalogue loadCatalogue() {
		JsonObject root = read(CATALOGUE_RESOURCE);
		requireSchema(root, "catalogue.json", 1);
		Catalogue catalogue = Catalogue.parse(root);
		if (catalogue.items().isEmpty()) {
			throw new IllegalStateException("catalogue.json has no items");
		}
		return catalogue;
	}

	/**
	 * Loads {@code economy.json}.
	 *
	 * <p>Every value here is authored (the original economy tables are not decoded),
	 * so the loader's job is to reject a broken table loudly rather than to derive
	 * anything: a currency the profile cannot store, a press that pays out for free
	 * or a negative refund loss would each be a silent economy exploit.
	 */
	private static EconomyRules loadEconomyRules() {
		JsonObject root = read(ECONOMY_RESOURCE);
		requireSchema(root, "economy.json", 1);
		JsonArray rows = array(root, "currencies", "economy.json");
		Map<EconomyRules.Currency, EconomyRules.CurrencyRule> currencies = new LinkedHashMap<>();
		for (JsonElement element : rows) {
			JsonObject row = element.getAsJsonObject();
			String id = string(row, "id", "economy.json");
			EconomyRules.Currency currency = EconomyRules.Currency.byId(id);
			if (currency == null) {
				throw new IllegalStateException("economy.json declares unknown currency '" + id + "'");
			}
			long perItem = integer(row, "points_per_item", id);
			if (perItem <= 0) {
				throw new IllegalStateException("currency " + id + " grants a non-positive amount per item");
			}
			List<String> legacy = new java.util.ArrayList<>();
			for (JsonElement item : array(row, "legacy_items", id)) {
				legacy.add(item.getAsString());
			}
			if (currencies.put(currency, new EconomyRules.CurrencyRule(currency, legacy, perItem)) != null) {
				throw new IllegalStateException("economy.json declares currency " + id + " twice");
			}
		}
		for (EconomyRules.Currency currency : EconomyRules.Currency.values()) {
			if (!currencies.containsKey(currency)) {
				throw new IllegalStateException("economy.json has no row for currency " + currency.id());
			}
		}

		JsonObject press = obj(root, "press", "economy.json");
		int scrapCost = integer(press, "scrap_cost", "press");
		int rounds = integer(press, "rounds", "press");
		if (scrapCost <= 0 || rounds <= 0) {
			throw new IllegalStateException("economy.json press must charge and pay a positive amount");
		}

		JsonObject recycle = obj(root, "recycle", "economy.json");
		long scrapPerItem = integer(recycle, "scrap_per_item", "recycle");
		if (scrapPerItem <= 0) {
			throw new IllegalStateException("economy.json recycle must grant a positive amount");
		}
		EconomyRules.Recycle recycleRule = new EconomyRules.Recycle(
				string(recycle, "item", "recycle"), scrapPerItem);

		JsonObject reserve = obj(root, "reserve", "economy.json");
		int magazines = integer(reserve, "magazines", "reserve");
		if (magazines <= 0) {
			throw new IllegalStateException("economy.json reserve.magazines must be positive");
		}
		Set<String> infinite = new java.util.LinkedHashSet<>();
		for (JsonElement weapon : array(reserve, "infinite_weapons", "reserve")) {
			String weaponId = weapon.getAsString();
			if (!WEAPONS.containsKey(weaponId)) {
				throw new IllegalStateException("economy.json lists unknown infinite-reserve weapon "
						+ weaponId);
			}
			infinite.add(weaponId);
		}

		JsonObject unload = obj(root, "unload", "economy.json");
		double loss = number(unload, "loss_percent", "unload").doubleValue();
		int minimumLoss = integer(unload, "minimum_loss", "unload");
		if (loss < 0.0 || loss >= 100.0) {
			throw new IllegalStateException("economy.json unload.loss_percent must be in [0, 100)");
		}
		if (minimumLoss < 0) {
			throw new IllegalStateException("economy.json unload.minimum_loss must not be negative");
		}

		JsonObject loot = obj(root, "loot", "economy.json");
		String section = string(loot, "salvage_section", "loot");
		if (!section.equals("misc")) throw new IllegalStateException("only miscellaneous salvage may drop as ammo");
		var salvage = ITEMS.entries().values().stream()
				.filter(def -> def.section().equals(section) && def.bullet() > 0)
				.map(ItemDefinitions.Entry::globalId).toList();
		EconomyRules.Loot parsedLoot = new EconomyRules.Loot(salvage,
				lootTier(loot, "small"), lootTier(loot, "elite"), lootTier(loot, "boss"));

		return new EconomyRules(currencies, new EconomyRules.Press(scrapCost, rounds), recycleRule,
				new EconomyRules.Reserve(magazines, infinite),
				new EconomyRules.Unload(loss, minimumLoss),
				parsedLoot);
	}

	/** Reads one loot tier, validating that its chance and count range make sense. */
	private static EconomyRules.LootTier lootTier(JsonObject loot, String tier) {
		JsonObject row = obj(loot, tier, "loot");
		double chance = number(row, "chance", "loot." + tier).doubleValue();
		int countMin = integer(row, "count_min", "loot." + tier);
		int countMax = integer(row, "count_max", "loot." + tier);
		if (chance < 0.0 || chance > 1.0) {
			throw new IllegalStateException("economy.json loot." + tier + ".chance must be in [0, 1]");
		}
		if (countMin < 0 || countMax < countMin) {
			throw new IllegalStateException("economy.json loot." + tier + " count range is invalid");
		}
		return new EconomyRules.LootTier(chance, countMin, countMax);
	}

	private static ArmorRules loadArmorRules() {
		JsonObject root = read(ARMOR_RESOURCE);
		requireSchema(root, "armor.json", 1);
		JsonObject coverage = obj(root, "coverage", "coverage");
		JsonObject efficiency = obj(root, "efficiency", "efficiency");
		JsonObject toughness = obj(efficiency, "toughness_per_point", "efficiency");
		JsonObject capacity = obj(root, "capacity", "capacity");
		JsonObject dodge = obj(root, "dodge", "dodge");
		return new ArmorRules(
				number(coverage, "armor_points_full", "coverage").doubleValue(),
				number(coverage, "max", "coverage").doubleValue(),
				number(toughness, "ranged", "toughness_per_point").doubleValue(),
				number(toughness, "melee", "toughness_per_point").doubleValue(),
				number(toughness, "magic", "toughness_per_point").doubleValue(),
				number(efficiency, "specialty_bonus", "efficiency").doubleValue(),
				number(capacity, "per_armor_point", "capacity").doubleValue(),
				number(capacity, "minimum", "capacity").doubleValue(),
				number(dodge, "arc_degrees", "dodge").doubleValue());
	}

	private static Map<String, StatDefinition> loadStats() {
		JsonObject root = read(STATS_RESOURCE);
		requireSchema(root, "stats.json", 1);
		JsonArray rows = array(root, "stats", "stats.json");
		Map<String, StatDefinition> out = new LinkedHashMap<>();
		for (JsonElement element : rows) {
			JsonObject row = element.getAsJsonObject();
			String id = string(row, "id", "stat");
			List<StatDefinition.Gain> gains = new java.util.ArrayList<>();
			for (JsonElement gainElement : array(row, "gains", id)) {
				JsonObject gainRow = gainElement.getAsJsonObject();
				// StatChannel.of throws on an unknown name: a typo fails at startup.
				gains.add(new StatDefinition.Gain(
						dev.g2xmc.stats.StatChannel.of(string(gainRow, "channel", id)),
						number(gainRow, "per_point", id).doubleValue()));
			}
			StatDefinition def = new StatDefinition(id, string(row, "display", id), List.copyOf(gains));
			if (out.putIfAbsent(id, def) != null) {
				throw new IllegalStateException("duplicate stat id in " + STATS_RESOURCE + ": " + id);
			}
		}
		for (String required : new String[] { "str", "vit", "dex", "agi", "int", "pow" }) {
			if (!out.containsKey(required)) {
				throw new IllegalStateException(STATS_RESOURCE + " is missing stat '" + required + "'");
			}
		}
		return Collections.unmodifiableMap(out);
	}

	private static StatRules loadStatRules() {
		JsonObject root = read(STATS_RESOURCE);
		JsonObject budget = obj(root, "budget", "budget");
		JsonObject caps = obj(root, "caps", "caps");
		JsonObject targets = obj(root, "graduation_targets", "graduation_targets");
		JsonObject baseline = obj(root, "baseline", "baseline");

		StatRules.Budget budgetRule = new StatRules.Budget(
				integer(budget, "level_points", "budget"),
				integer(budget, "equipment_points_max", "budget"),
				integer(budget, "graduation_points", "budget"));
		// The whole balance model hangs off this identity; a data edit that breaks it
		// would silently move every graduation number.
		if (budgetRule.levelPoints() + budgetRule.equipmentPointsMax() != budgetRule.graduationPoints()) {
			throw new IllegalStateException("stats.json budget does not add up: "
					+ budgetRule.levelPoints() + " + " + budgetRule.equipmentPointsMax()
					+ " != " + budgetRule.graduationPoints());
		}

		return new StatRules(
				budgetRule,
				new StatRules.Caps(
						integer(caps, "per_stat", "caps"),
						number(caps, "armor", "caps").doubleValue(),
						number(caps, "dodge_chance", "caps").doubleValue(),
						number(caps, "crit_chance", "caps").doubleValue()),
				new StatRules.GraduationTargets(
						number(targets, "max_health", "targets").doubleValue(),
						number(targets, "armor", "targets").doubleValue(),
						number(targets, "melee_damage_multiplier", "targets").doubleValue(),
						number(targets, "gun_damage_multiplier", "targets").doubleValue(),
						number(targets, "skill_damage_multiplier", "targets").doubleValue(),
						number(targets, "reload_time_multiplier", "targets").doubleValue(),
						number(targets, "movement_speed_bonus", "targets").doubleValue(),
						number(targets, "noise_multiplier", "targets").doubleValue(),
						number(targets, "dodge_chance", "targets").doubleValue(),
						number(targets, "crit_chance", "targets").doubleValue()),
				new StatRules.Baseline(
						number(baseline, "max_health", "baseline").doubleValue(),
						number(baseline, "armor", "baseline").doubleValue(),
						number(baseline, "melee_damage", "baseline").doubleValue(),
						number(baseline, "movement_speed", "baseline").doubleValue(),
						number(baseline, "stamina", "baseline").doubleValue(),
						number(baseline, "shield", "baseline").doubleValue(),
						number(baseline, "crit_damage_multiplier", "baseline").doubleValue()));
	}

	private static Map<String, TalentDefinition> loadTalents() {
		JsonObject root = read(TALENTS_RESOURCE);
		requireSchema(root, "talents.json", 2);
		JsonArray rows = array(root, "talents", "talents.json");
		Map<String, TalentDefinition> out = new LinkedHashMap<>();
		for (JsonElement element : rows) {
			JsonObject row = element.getAsJsonObject();
			String id = string(row, "id", "talent");

			List<TalentDefinition.Effect> effects = new java.util.ArrayList<>();
			for (JsonElement effectElement : arrayOrEmpty(row, "effects", id)) {
				JsonObject effectRow = effectElement.getAsJsonObject();
				effects.add(new TalentDefinition.Effect(
						string(effectRow, "key", id),
						string(effectRow, "stat", id),
						string(effectRow, "unit", id),
						number(effectRow, "per_level", id).doubleValue()));
			}

			TalentDefinition.Prerequisite prerequisite = null;
			JsonElement prereqElement = row.get("prerequisite");
			if (prereqElement != null && prereqElement.isJsonObject()) {
				JsonObject prereqRow = prereqElement.getAsJsonObject();
				prerequisite = new TalentDefinition.Prerequisite(
						string(prereqRow, "talent", id),
						integer(prereqRow, "level", id));
			}

			TalentDefinition def = new TalentDefinition(
					id,
					integer(row, "number", id),
					string(row, "name", id),
					string(row, "description", id),
					string(row, "category", id),
					integer(row, "layer", id),
					integer(row, "max_level", id),
					integer(row, "cost_per_level", id),
					prerequisite,
					bool(row, "script_driven", id),
					List.copyOf(effects));
			if (out.putIfAbsent(id, def) != null) {
				throw new IllegalStateException("duplicate talent id in " + TALENTS_RESOURCE + ": " + id);
			}
		}

		// Two-pass check: a prerequisite must reference a defined talent, otherwise
		// the tree would silently gate a node behind something that cannot be bought.
		for (TalentDefinition def : out.values()) {
			if (def.prerequisite() != null && !out.containsKey(def.prerequisite().talentId())) {
				throw new IllegalStateException("talent " + def.id() + " requires unknown talent "
						+ def.prerequisite().talentId());
			}
		}
		if (out.isEmpty()) {
			throw new IllegalStateException(TALENTS_RESOURCE + " has no talents");
		}
		return Collections.unmodifiableMap(out);
	}

	public static int attachmentErgonomics(int id) {
		return ERGONOMICS.getOrDefault(id, 0);
	}

	static int boundedInteger(JsonObject row, String key, String context, int min, int max) {
		integer(row, key, context);
		int value;
		try {
			value = row.get(key).getAsBigDecimal().intValueExact();
		} catch (ArithmeticException invalid) {
			throw new IllegalStateException(context + " invalid " + key, invalid);
		}
		if (value < min || value > max) throw new IllegalStateException(context + " invalid " + key);
		return value;
	}

	private static Map<Integer, Integer> loadHandling() {
		var out = new LinkedHashMap<Integer, Integer>();
		for (var item : array(read(WEAPONS_RESOURCE), "attachment_ergonomics", "weapons.json")) {
			var row = item.getAsJsonObject();
			String part = string(row, "part", "attachment_ergonomics");
			int delta = boundedInteger(row, "delta", part, -100, 100);
			for (var element : array(row, "ids", part)) {
				int id = element.getAsBigDecimal().intValueExact();
				if (id <= 0 || out.putIfAbsent(id, delta) != null) throw new IllegalStateException("invalid mount " + id);
			}
		}
		return Map.copyOf(out);
	}

	private static Map<String, WeaponDefinition> loadWeapons() {
		JsonObject root = read(WEAPONS_RESOURCE);
		requireSchema(root, "weapons.json", 1);
		JsonArray rows = array(root, "weapons", "weapons.json");
		Map<String, WeaponDefinition> out = new LinkedHashMap<>();
		for (JsonElement element : rows) {
			JsonObject row = element.getAsJsonObject();
			String id = string(row, "id", "weapon");
			JsonObject source = obj(row, "original", id);
			JsonObject mc = obj(row, "mc", id);
			WeaponDefinition def = new WeaponDefinition(
					id,
					integer(row, "source_row", id),
					string(row, "blueprint", id),
					new WeaponDefinition.Mc(
							number(mc, "damage", id).floatValue(),
							number(mc, "range", id).doubleValue(),
							integer(mc, "magazine", id),
							integer(mc, "reload_ticks", id),
							integer(mc, "fire_rate_ticks", id),
							integer(mc, "empty_magazine_cooldown_ticks", id),
							number(mc, "spread_degrees", id).doubleValue(),
							number(mc, "spread_ads_degrees", id).doubleValue(),
							number(mc, "noise", id).doubleValue(),
							string(mc, "ammo_type", id),
							number(mc, "armour_pierce", id).doubleValue(),
							bool(mc, "automatic", id),
							number(mc, "recoil_vertical", id).doubleValue(),
							number(mc, "recoil_horizontal", id).doubleValue(),
							integer(mc, "recoil_recovery_ticks", id),
							boundedInteger(mc, "ergonomics", id, 0, 100)),
					new WeaponDefinition.Original(
							number(source, "gun_damage", id).doubleValue(),
							number(source, "shooting_delay", id).doubleValue(),
							number(source, "shooting_spread", id).doubleValue(),
							number(source, "shooting_range", id).doubleValue(),
							number(source, "reload_time", id).doubleValue(),
							integer(source, "ammo_max", id)));
			validate(id, def);
			if (out.putIfAbsent(id, def) != null) {
				throw new IllegalStateException("duplicate weapon id in " + WEAPONS_RESOURCE + ": " + id);
			}
		}
		if (!out.containsKey("light_pistol")) {
			throw new IllegalStateException(WEAPONS_RESOURCE + " is missing the light_pistol anchor");
		}
		return Collections.unmodifiableMap(out);
	}

	private static RangeModel loadRangeModel() {
		JsonObject root = read(WEAPONS_RESOURCE);
		JsonObject model = obj(root, "range_model", "weapons.json");
		return new RangeModel(
				number(model, "effective_scale", "range_model").doubleValue(),
				number(model, "far_falloff_min", "range_model").doubleValue());
	}

	private static void validate(String id, WeaponDefinition def) {
		WeaponDefinition.Mc mc = def.mc();
		if (mc.damage() <= 0 || mc.range() <= 0 || mc.magazine() <= 0 || mc.fireRateTicks() <= 0
				|| mc.reloadTicks() < 0 || mc.emptyMagazineCooldownTicks() < 0) {
			throw new IllegalStateException("weapon " + id + " has a non-positive runtime value");
		}
		if (mc.spreadDegrees() < 0 || mc.armourPierce() < 0 || mc.armourPierce() > 1) {
			throw new IllegalStateException("weapon " + id + " has an out-of-range spread/pierce value");
		}
		// Aiming can only tighten the cone, never widen it.
		if (mc.spreadAdsDegrees() < 0 || mc.spreadAdsDegrees() > mc.spreadDegrees()) {
			throw new IllegalStateException("weapon " + id + " has an aimed spread outside [0, hip spread]");
		}
		if (mc.recoilVertical() < 0 || mc.recoilHorizontal() < 0 || mc.recoilRecoveryTicks() <= 0) {
			throw new IllegalStateException("weapon " + id + " has an invalid recoil definition");
		}
		if (mc.noise() < 0) {
			throw new IllegalStateException("weapon " + id + " has negative noise");
		}
	}

	private static Map<String, SkillDefinition> loadSkills() {
		JsonObject root = read(SKILLS_RESOURCE);
		requireSchema(root, "skills.json", 2);
		JsonArray rows = array(root, "skills", "skills.json");
		Map<String, SkillDefinition> out = new LinkedHashMap<>();
		for (JsonElement element : rows) {
			JsonObject row = element.getAsJsonObject();
			String id = string(row, "id", "skill");
			SkillDefinition def = new SkillDefinition(
					id,
					string(row, "name", id),
					string(row, "description", id),
					string(row, "owner", id),
					integer(row, "cooldown_ticks", id),
					integer(row, "cost", id),
					number(row, "power", id).doubleValue(),
					integer(row, "max_level", id),
					number(row, "gain_per_level", id).doubleValue(),
					integer(row, "unlock_level", id),
					integer(row, "skill_point_cost", id),
					string(row, "source_asset", id));
			if (def.cooldownTicks() < 0) {
				throw new IllegalStateException("skill " + id + " has a negative cooldown");
			}
			int tiers = id.endsWith("_ultimate") ? 3 : 1;
			if (def.maxLevel() != tiers) {
				throw new IllegalStateException("skill " + id + " requires " + tiers + " tiers");
			}
			if (def.skillPointCost() <= 0) {
				throw new IllegalStateException("skill " + id + " has a non-positive skill point cost");
			}
			if (out.putIfAbsent(id, def) != null) {
				throw new IllegalStateException("duplicate skill id in " + SKILLS_RESOURCE + ": " + id);
			}
		}
		return Collections.unmodifiableMap(out);
	}

	private static Map<String, CharacterDefinition> loadCharacters() {
		JsonObject root = read(CHARACTERS_RESOURCE);
		requireSchema(root, "characters.json", 2);
		JsonArray rows = array(root, "characters", "characters.json");
		Map<String, CharacterDefinition> out = new LinkedHashMap<>();
		for (JsonElement element : rows) {
			JsonObject row = element.getAsJsonObject();
			String id = string(row, "id", "character");

			List<String> skills = new java.util.ArrayList<>();
			for (JsonElement skill : arrayOrEmpty(row, "skills", id)) {
				skills.add(skill.getAsString());
			}
			// Cross-check against skills.json: a character may only list skills that
			// exist and are owned by it, which is what the old skills.json check did.
			for (String skillId : skills) {
				SkillDefinition def = SKILLS.get(skillId);
				if (def == null) {
					throw new IllegalStateException("character " + id + " references unknown skill " + skillId);
				}
				if (!def.owner().equals(id)) {
					throw new IllegalStateException("skill " + skillId + " is owned by " + def.owner()
							+ ", not " + id);
				}
			}
			if (skills.size() != 2) {
				throw new IllegalStateException("character " + id
						+ " must declare exactly 2 skills, got " + skills.size());
			}
			if (new java.util.HashSet<>(skills).size() != skills.size()) {
				throw new IllegalStateException("character " + id + " declares a duplicate skill");
			}

			List<String> assets = new java.util.ArrayList<>();
			JsonElement assetElement = row.get("source_assets");
			if (assetElement != null && assetElement.isJsonArray()) {
				for (JsonElement asset : assetElement.getAsJsonArray()) {
					assets.add(asset.getAsString());
				}
			}

			// The sidearm list is mandatory: a character without one could never fill
			// the fixed sidearm slot, and a silent empty list would look like "any gun".
			List<String> sidearm = new java.util.ArrayList<>();
			for (JsonElement weapon : array(row, "sidearm", id)) {
				String weaponId = weapon.getAsString();
				if (!WEAPONS.containsKey(weaponId)) {
					throw new IllegalStateException("character " + id
							+ " declares unknown sidearm weapon " + weaponId);
				}
				sidearm.add(weaponId);
			}

			CharacterDefinition def = new CharacterDefinition(
					id,
					string(row, "display", id),
					string(row, "passive", id),
					List.copyOf(skills),
					List.copyOf(sidearm),
					List.copyOf(assets),
					skillDamage(id, obj(row, "skill_damage", id)));
			if (out.putIfAbsent(id, def) != null) {
				throw new IllegalStateException("duplicate character id in " + CHARACTERS_RESOURCE + ": " + id);
			}
		}
		Set<String> referenced = new java.util.HashSet<>();
		for (CharacterDefinition def : out.values()) {
			for (String skillId : def.skills()) {
				if (!referenced.add(skillId)) {
					throw new IllegalStateException("skill " + skillId + " is listed by more than one character");
				}
			}
		}
		if (referenced.size() != SKILLS.size() || !referenced.containsAll(SKILLS.keySet())) {
			throw new IllegalStateException("skills.json and characters.json skill ownership do not match");
		}
		if (out.isEmpty()) {
			throw new IllegalStateException(CHARACTERS_RESOURCE + " has no characters");
		}
		return Collections.unmodifiableMap(out);
	}

	private static CharacterDefinition.SkillDamage skillDamage(String id, JsonObject row) {
		List<String> stats = new java.util.ArrayList<>();
		for (JsonElement stat : arrayOrEmpty(row, "stats", id)) {
			stats.add(stat.getAsString());
		}
		double perPoint = number(row, "per_point", id).doubleValue();
		double base = number(row, "base", id).doubleValue();
		if (perPoint == 0.0 && base == 0.0) {
			throw new IllegalStateException("character " + id + " has an empty skill damage formula");
		}
		boolean generic = row.has("generic") && row.get("generic").getAsBoolean();
		return new CharacterDefinition.SkillDamage(base, perPoint, List.copyOf(stats), generic);
	}

	static JsonObject read(String resource) {
		try (InputStream in = GameplayData.class.getResourceAsStream(resource)) {
			if (in == null) {
				throw new IllegalStateException("missing gameplay definition resource: " + resource);
			}
			try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
				return JsonParser.parseReader(reader).getAsJsonObject();
			}
		} catch (IOException e) {
			throw new IllegalStateException("could not read " + resource, e);
		}
	}

	private static void requireSchema(JsonObject root, String name, int expected) {
		if (integer(root, "schema", name) != expected) {
			throw new IllegalStateException(name + " has an unsupported schema version");
		}
	}

	private static JsonObject obj(JsonObject parent, String key, String context) {
		JsonElement value = parent.get(key);
		if (value == null || !value.isJsonObject()) {
			throw new IllegalStateException(context + ": missing object '" + key + "'");
		}
		return value.getAsJsonObject();
	}

	private static JsonArray array(JsonObject parent, String key, String context) {
		JsonElement value = parent.get(key);
		if (value == null || !value.isJsonArray() || value.getAsJsonArray().isEmpty()) {
			throw new IllegalStateException(context + ": missing/empty array '" + key + "'");
		}
		return value.getAsJsonArray();
	}

	/**
	 * Like {@link #array} but tolerates a missing or empty array.
	 *
	 * <p>Used for fields that are legitimately empty: a character without skills
	 * yet (nue/res/ten/yuk) must be describable, and an empty skill list is not a
	 * data error the way an empty weapon table would be.
	 */
	private static JsonArray arrayOrEmpty(JsonObject parent, String key, String context) {
		JsonElement value = parent.get(key);
		if (value == null || value.isJsonNull()) {
			return new JsonArray();
		}
		if (!value.isJsonArray()) {
			throw new IllegalStateException(context + ": '" + key + "' must be an array");
		}
		return value.getAsJsonArray();
	}

	private static String string(JsonObject parent, String key, String context) {
		JsonElement value = parent.get(key);
		if (value == null || value.isJsonNull()) {
			throw new IllegalStateException(context + ": missing string '" + key + "'");
		}
		return value.getAsString();
	}

	private static int integer(JsonObject parent, String key, String context) {
		JsonElement value = parent.get(key);
		if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
			throw new IllegalStateException(context + ": missing integer '" + key + "'");
		}
		return value.getAsInt();
	}

	private static Number number(JsonObject parent, String key, String context) {
		JsonElement value = parent.get(key);
		if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
			throw new IllegalStateException(context + ": missing number '" + key + "'");
		}
		return value.getAsNumber();
	}

	private static boolean bool(JsonObject parent, String key, String context) {
		JsonElement value = parent.get(key);
		if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) {
			throw new IllegalStateException(context + ": missing boolean '" + key + "'");
		}
		return value.getAsBoolean();
	}
}
