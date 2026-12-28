package dev.g2xmc.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import dev.g2xmc.equipment.ShieldRules;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.g2xmc.hearing.HearingController;
import dev.g2xmc.hearing.HearingPriority;
import dev.g2xmc.noise.NoiseBus;
import dev.g2xmc.noise.NoiseKind;
import dev.g2xmc.noise.WeightedNoiseModel;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;

/**
 * The server-owned configuration for the hearing state machine, the noise
 * model and the combat downed/session/roll/aim/swap/eating/backpack/resources/
 * damage/melee/recoil/danger-zone parameters (S6-2, {@code DECISIONS D101};
 * combat module, {@code DECISIONS D103}; combat roll, {@code DECISIONS D104};
 * combat aim/swap, {@code DECISIONS D105}; combat eating/backpack,
 * {@code DECISIONS D106}; combat resources, {@code DECISIONS D107}; combat damage,
 * {@code DECISIONS D108}; combat melee/recoil, {@code DECISIONS D109}; combat
 * danger zone, {@code DECISIONS D110}; downed floor/slow and hunger scaling,
 * {@code DECISIONS D111}).
 *
 * <p><b>One server-side entry.</b> The file lives at
 * {@code config/g2xmc-server.json} under the game directory, and
 * {@code -Dg2xmc.config=<path>} overrides that path (used by tests and by an
 * operator who keeps the file elsewhere). It is only read on the logical server
 * at {@link ServerLifecycleEvents#SERVER_STARTING}, and nothing here is reachable
 * from a client: there is no network packet, no command and no client entry
 * point for it. This class covers the {@code hearing}, {@code noise} and
 * {@code combat} ({@code downed}/{@code session}/{@code roll}/{@code aim}/
 * {@code swap}/{@code eating}/{@code backpack}/{@code resources}/{@code damage}/
 * {@code melee}/{@code recoil}/{@code dangerZone}) modules; the remaining combat
 * parameters (such as {@code SPRINT_COST_PER_SECOND}) are intentionally not
 * migrated yet.
 *
 * <p><b>Missing and illegal values.</b> A missing file, missing module or
 * missing key silently means "use the default", so an empty or partial file
 * cannot change behaviour by accident. A value with the wrong type is logged
 * and falls back to its default; a numeric value out of its declared range is
 * logged and clamped into range. Two cross-field rules are enforced after
 * parsing: {@code loudness.suspicious <= loudness.searching}, and
 * {@code noise.maxRadius} is capped at
 * {@link WeightedNoiseModel#MAX_RADIUS} (128 blocks), the hard safety ceiling.
 *
 * <p><b>Default compatibility.</b> {@link #DEFAULTS} reproduces the numbers the
 * mod shipped with before S6-2 (including the D94 noise weights and 8
 * blocks-per-loudness / 128 ceiling). {@link Noise#model()} returns the exact
 * {@link WeightedNoiseModel#DEFAULT} instance when the parsed noise section is
 * equal to the defaults, so existing identity and arithmetic tests stay
 * bit-identical.
 */
public final class ServerConfig {
	/** System property that overrides the config file path. */
	public static final String CONFIG_PROPERTY = "g2xmc.config";

	/** Config file name under Fabric's config directory. */
	public static final String CONFIG_FILE = "g2xmc-server.json";

	private static final Logger LOGGER = LoggerFactory.getLogger("g2xmc");

	/** The shipped defaults; also what {@link #reset()} restores. */
	public static final ServerConfig DEFAULTS = new ServerConfig(Hearing.DEFAULTS, Noise.DEFAULTS,
			Combat.DEFAULTS, 40, Map.of());

	private static volatile ServerConfig current = DEFAULTS;

	private final Hearing hearing;
	private final Noise noise;
	private final Combat combat;

	private final int initialCampFee;
	private final Map<Integer, ShieldRules.Rule> generators;

	public Map<Integer, ShieldRules.Rule> generators() {
		return generators;
	}

	/** Consulted only when the logical server creates the world's camp ledger. */
	public int initialCampFee() {
		return initialCampFee;
	}

	private ServerConfig(Hearing hearing, Noise noise, Combat combat, int initialCampFee,
			Map<Integer, ShieldRules.Rule> generators) {
		this.generators = Map.copyOf(generators);
		this.initialCampFee = initialCampFee;
		this.hearing = Objects.requireNonNull(hearing, "hearing config");
		this.noise = Objects.requireNonNull(noise, "noise config");
		this.combat = Objects.requireNonNull(combat, "combat config");
	}

	/** The current server configuration. */
	public static ServerConfig current() {
		return current;
	}

	public Hearing hearing() {
		return hearing;
	}

	public Noise noise() {
		return noise;
	}

	public Combat combat() {
		return combat;
	}

	/**
	 * Registers the logical-server startup hook that loads the config and installs
	 * the derived noise model and hearing state machine.
	 */
	public static void init() {
		ServerLifecycleEvents.SERVER_STARTING.register(server -> loadAndApply());
	}

	/**
	 * Resolves the config path: {@code -Dg2xmc.config=<path>} when set, otherwise
	 * {@code <config dir>/g2xmc-server.json}.
	 */
	public static Path configuredPath() {
		String override = System.getProperty(CONFIG_PROPERTY);
		if (override != null && !override.isBlank()) {
			return Path.of(override.trim());
		}
		return FabricLoader.getInstance().getConfigDir().resolve(CONFIG_FILE);
	}

	/** Loads the configured file and installs the result on the server. */
	public static ServerConfig loadAndApply() {
		Path path = configuredPath();
		ServerConfig loaded = load(path);
		apply(loaded);
		return loaded;
	}

	/**
	 * Loads a config file. A missing file or an unreadable/malformed file is not
	 * fatal: it is logged and the defaults are returned.
	 */
	public static ServerConfig load(Path path) {
		Objects.requireNonNull(path, "config path");
		if (!Files.isRegularFile(path)) {
			LOGGER.info("[g2xmc] server config {} was not found; using defaults", path);
			return DEFAULTS;
		}
		try {
			return parse(Files.readString(path, StandardCharsets.UTF_8));
		} catch (IOException | RuntimeException failure) {
			LOGGER.warn("[g2xmc] cannot read server config {}: {}; using defaults", path,
					failure.getMessage());
			return DEFAULTS;
		}
	}

	/**
	 * Parses a JSON config string. Missing keys use defaults; invalid values log a
	 * warning and fall back or clamp as documented on the class.
	 */
	public static ServerConfig parse(String json) {
		if (json == null || json.isBlank()) {
			LOGGER.info("[g2xmc] server config is empty; using defaults");
			return DEFAULTS;
		}
		try {
			JsonElement parsed = JsonParser.parseString(json);
			if (parsed == null || !parsed.isJsonObject()) {
				LOGGER.warn("[g2xmc] server config root must be a JSON object; using defaults");
				return DEFAULTS;
			}
			return fromJson(parsed.getAsJsonObject());
		} catch (RuntimeException failure) {
			LOGGER.warn("[g2xmc] server config is not valid JSON: {}; using defaults",
					failure.getMessage());
			return DEFAULTS;
		}
	}

	private static ServerConfig fromJson(JsonObject root) {
		JsonObject hearing = objectSection(root, "hearing", "hearing");
		JsonObject loudness = objectSection(hearing, "loudness", "hearing.loudness");
		JsonObject repeat = objectSection(hearing, "repeat", "hearing.repeat");
		JsonObject search = objectSection(hearing, "search", "hearing.search");
		JsonObject returning = objectSection(hearing, "return", "hearing.return");
		JsonObject targetLoss = objectSection(hearing, "targetLoss", "hearing.targetLoss");
		JsonObject vision = objectSection(hearing, "vision", "hearing.vision");

		Hearing defaults = Hearing.DEFAULTS;
		double suspicious = readBoundedDouble(loudness, "suspicious", "hearing.loudness.suspicious",
				defaults.loudnessSuspicious(), 0.0, 10.0);
		double searching = readBoundedDouble(loudness, "searching", "hearing.loudness.searching",
				defaults.loudnessSearching(), 0.0, 10.0);
		if (suspicious > searching) {
			LOGGER.warn("[g2xmc] config hearing.loudness.suspicious ({}) must be <= "
							+ "hearing.loudness.searching ({}); clamping suspicious to {}",
					suspicious, searching, searching);
			suspicious = searching;
		}
		int repeatWindow = readBoundedInt(repeat, "windowTicks", "hearing.repeat.windowTicks",
				defaults.repeatWindowTicks(), 1, 1200);
		int repeatCount = readBoundedInt(repeat, "count", "hearing.repeat.count",
				defaults.repeatCount(), 2, 10);
		int searchWalk = readBoundedInt(search, "walkTicks", "hearing.search.walkTicks",
				defaults.searchWalkTicks(), 1, 1200);
		int searchDwell = readBoundedInt(search, "dwellTicks", "hearing.search.dwellTicks",
				defaults.searchDwellTicks(), 0, 1200);
		int returnTicks = readBoundedInt(returning, "ticks", "hearing.return.ticks",
				defaults.returnTicks(), 1, 1200);
		int targetLossTicks = readBoundedInt(targetLoss, "ticks", "hearing.targetLoss.ticks",
				defaults.targetLossTicks(), 0, 200);
		double visionRange = readBoundedDouble(vision, "range", "hearing.vision.range",
				defaults.visionRange(), 0.0, 64.0);
		double visionFov = readBoundedDouble(vision, "fovDegrees", "hearing.vision.fovDegrees",
				defaults.visionFovDegrees(), 0.0, 360.0);
		int visionConfirm = readBoundedInt(vision, "confirmTicks", "hearing.vision.confirmTicks",
				defaults.visionConfirmTicks(), 1, 200);
		HearingPriority priority = readPriority(hearing, "priority", "hearing.priority",
				defaults.priority());

		Hearing hearingConfig = new Hearing(suspicious, searching, repeatWindow, repeatCount,
				searchWalk, searchDwell, returnTicks, targetLossTicks, visionRange, visionFov,
				visionConfirm, priority);

		JsonObject noise = objectSection(root, "noise", "noise");
		Noise noiseDefaults = Noise.DEFAULTS;
		Map<NoiseKind, Double> weights = new EnumMap<>(NoiseKind.class);
		for (NoiseKind kind : NoiseKind.values()) {
			String key = noiseKey(kind);
			weights.put(kind, readPositiveDouble(noise, key, "noise." + key,
					noiseDefaults.weights().get(kind)));
		}
		double blocksPerLoudness = readPositiveDouble(noise, "blocksPerLoudness",
				"noise.blocksPerLoudness", noiseDefaults.blocksPerLoudness());
		double maxRadius = readPositiveDouble(noise, "maxRadius", "noise.maxRadius",
				noiseDefaults.maxRadius());
		if (maxRadius > WeightedNoiseModel.MAX_RADIUS) {
			LOGGER.warn("[g2xmc] config noise.maxRadius ({}) exceeds the hard ceiling {}; "
							+ "clamping to {}",
					maxRadius, WeightedNoiseModel.MAX_RADIUS, WeightedNoiseModel.MAX_RADIUS);
			maxRadius = WeightedNoiseModel.MAX_RADIUS;
		}
		Noise noiseConfig = new Noise(weights, blocksPerLoudness, maxRadius,
				readBoundedDouble(noise, "hordeThreshold", "noise.hordeThreshold", noiseDefaults.hordeThreshold(), 1, 128),
				readBoundedInt(noise, "hordeCooldownTicks", "noise.hordeCooldownTicks", noiseDefaults.hordeCooldownTicks(), 200, 7200),
				readBoundedInt(noise, "hordeCap", "noise.hordeCap", noiseDefaults.hordeCap(), 0, 36),
				readBoundedInt(noise, "dayPatrolSeconds", "noise.dayPatrolSeconds", noiseDefaults.dayPatrolSeconds(), 0, 3600),
				readBoundedInt(noise, "nightPatrolSeconds", "noise.nightPatrolSeconds", noiseDefaults.nightPatrolSeconds(), 0, 3600),
				readBoundedInt(noise, "stormTicks", "noise.stormTicks", noiseDefaults.stormTicks(), 0, 6000));

		JsonObject combat = objectSection(root, "combat", "combat");
		JsonObject downed = objectSection(combat, "downed", "combat.downed");
		JsonObject session = objectSection(combat, "session", "combat.session");
		JsonObject roll = objectSection(combat, "roll", "combat.roll");
		JsonObject aim = objectSection(combat, "aim", "combat.aim");
		JsonObject swap = objectSection(combat, "swap", "combat.swap");
		JsonObject eating = objectSection(combat, "eating", "combat.eating");
		JsonObject backpack = objectSection(combat, "backpack", "combat.backpack");
		JsonObject resources = objectSection(combat, "resources", "combat.resources");
		JsonObject damage = objectSection(combat, "damage", "combat.damage");
		JsonObject melee = objectSection(combat, "melee", "combat.melee");
		JsonObject recoil = objectSection(combat, "recoil", "combat.recoil");
		JsonObject dangerZone = objectSection(combat, "dangerZone", "combat.dangerZone");
		Combat combatDefaults = Combat.DEFAULTS;
		int timeoutTicks = readBoundedInt(downed, "timeoutTicks",
				"combat.downed.timeoutTicks", combatDefaults.downed().timeoutTicks(), 1, 1200);
		double reviveHealthFraction = readBoundedDouble(downed, "reviveHealthFraction",
				"combat.downed.reviveHealthFraction",
				combatDefaults.downed().reviveHealthFraction(), 0.0, 1.0);
		double allyRadius = readBoundedDouble(downed, "allyRadius", "combat.downed.allyRadius",
				combatDefaults.downed().allyRadius(), 0.0, 64.0);
		double floorHealth = readBoundedDouble(downed, "floorHealth", "combat.downed.floorHealth",
				combatDefaults.downed().floorHealth(), 0.1, 100.0);
		double slowAmount = readBoundedDouble(downed, "slowAmount", "combat.downed.slowAmount",
				combatDefaults.downed().slowAmount(), -1.0, 0.0);
		double itemLossRate = readBoundedDouble(downed, "itemLossRate", "combat.downed.itemLossRate",
				combatDefaults.downed().itemLossRate(), 0.0, 1.0);
		int reentryCooldownTicks = readBoundedInt(session, "reentryCooldownTicks",
				"combat.session.reentryCooldownTicks",
				combatDefaults.session().reentryCooldownTicks(), 0, 2400);
		int exitRegenWindowTicks = readBoundedInt(session, "exitRegenWindowTicks",
				"combat.session.exitRegenWindowTicks",
				combatDefaults.session().exitRegenWindowTicks(), 0, 1200);
		double minHungerFraction = readBoundedDouble(session, "minHungerFraction",
				"combat.session.minHungerFraction",
				combatDefaults.session().minHungerFraction(), 0.0, 1.0);
		double fullHunger = readBoundedDouble(session, "fullHunger", "combat.session.fullHunger",
				combatDefaults.session().fullHunger(), 1.0, 20.0);
		int rollInvulnerableTicks = readBoundedInt(roll, "invulnerableTicks",
				"combat.roll.invulnerableTicks",
				combatDefaults.roll().invulnerableTicks(), 0, 100);
		int slideInvulnerableTicks = readBoundedInt(roll, "slideInvulnerableTicks",
				"combat.roll.slideInvulnerableTicks",
				combatDefaults.roll().slideInvulnerableTicks(), 0, 100);
		double rollSpeed = readBoundedDouble(roll, "speed", "combat.roll.speed",
				combatDefaults.roll().speed(), 0.0, 4.0);
		double slideSpeed = readBoundedDouble(roll, "slideSpeed", "combat.roll.slideSpeed",
				combatDefaults.roll().slideSpeed(), 0.0, 4.0);
		int rollCooldownTicks = readBoundedInt(roll, "cooldownTicks",
				"combat.roll.cooldownTicks", combatDefaults.roll().cooldownTicks(), 1, 240);
		int rollTicks = readBoundedInt(roll, "rollTicks", "combat.roll.rollTicks",
				combatDefaults.roll().rollTicks(), 1, 100);
		int slideTicks = readBoundedInt(roll, "slideTicks", "combat.roll.slideTicks",
				combatDefaults.roll().slideTicks(), 1, 100);
		int aimRaiseTicks = readBoundedInt(aim, "raiseTicks", "combat.aim.raiseTicks",
				combatDefaults.aim().raiseTicks(), 1, 100);
		double aimStillSpeedSqr = readBoundedDouble(aim, "stillSpeedSqr",
				"combat.aim.stillSpeedSqr", combatDefaults.aim().stillSpeedSqr(), 0.0, 1.0);
		int swapBaseTicks = readBoundedInt(swap, "baseTicks", "combat.swap.baseTicks",
				combatDefaults.swap().baseTicks(), 1, 20);
		int eatingRequestTtlTicks = readBoundedInt(eating, "requestTtlTicks",
				"combat.eating.requestTtlTicks", combatDefaults.eating().requestTtlTicks(), 1, 1200);
		int backpackSessionTicks = readBoundedInt(backpack, "sessionTicks",
				"combat.backpack.sessionTicks", combatDefaults.backpack().sessionTicks(), 1, 2400);
		double baseStamina = readBoundedDouble(resources, "baseStamina",
				"combat.resources.baseStamina", combatDefaults.resources().baseStamina(), 1.0, 10000.0);
		double staminaRegenPerSecond = readBoundedDouble(resources, "staminaRegenPerSecond",
				"combat.resources.staminaRegenPerSecond",
				combatDefaults.resources().staminaRegenPerSecond(), 0.0, 1000.0);
		double baseStaminaDelaySeconds = readBoundedDouble(resources, "baseStaminaDelaySeconds",
				"combat.resources.baseStaminaDelaySeconds",
				combatDefaults.resources().baseStaminaDelaySeconds(), 0.0, 60.0);
		double rollCost = readBoundedDouble(resources, "rollCost",
				"combat.resources.rollCost", combatDefaults.resources().rollCost(), 0.0, 10000.0);
		double slideCost = readBoundedDouble(resources, "slideCost",
				"combat.resources.slideCost", combatDefaults.resources().slideCost(), 0.0, 10000.0);
		double shieldRegenPerSecond = readBoundedDouble(resources, "shieldRegenPerSecond",
				"combat.resources.shieldRegenPerSecond",
				combatDefaults.resources().shieldRegenPerSecond(), 0.0, 1000.0);
		double baseShieldDelaySeconds = readBoundedDouble(resources, "baseShieldDelaySeconds",
				"combat.resources.baseShieldDelaySeconds",
				combatDefaults.resources().baseShieldDelaySeconds(), 0.0, 60.0);
		double shieldArcDegrees = readBoundedDouble(resources, "shieldArcDegrees",
				"combat.resources.shieldArcDegrees",
				combatDefaults.resources().shieldArcDegrees(), 0.0, 360.0);
		double painCapFraction = readBoundedDouble(resources, "painCapFraction",
				"combat.resources.painCapFraction",
				combatDefaults.resources().painCapFraction(), 0.0, 10.0);
		double painDecayPerSecond = readBoundedDouble(resources, "painDecayPerSecond",
				"combat.resources.painDecayPerSecond",
				combatDefaults.resources().painDecayPerSecond(), 0.0, 1000.0);
		double painStunMovePenalty = readBoundedDouble(resources, "painStunMovePenalty",
				"combat.resources.painStunMovePenalty",
				combatDefaults.resources().painStunMovePenalty(), -1.0, 0.0);
		double painStunReleaseFraction = readBoundedDouble(resources, "painStunReleaseFraction",
				"combat.resources.painStunReleaseFraction",
				combatDefaults.resources().painStunReleaseFraction(), 0.0, 1.0);
		double painFraction = readBoundedDouble(damage, "painFraction",
				"combat.damage.painFraction", combatDefaults.damage().painFraction(), 0.0, 1.0);
		double critMultiplier = readBoundedDouble(damage, "critMultiplier",
				"combat.damage.critMultiplier", combatDefaults.damage().critMultiplier(), 1.0, 10.0);
		double weakPointHeight = readBoundedDouble(damage, "weakPointHeight",
				"combat.damage.weakPointHeight", combatDefaults.damage().weakPointHeight(), 0.0, 1.0);
		double backstabArcDegrees = readBoundedDouble(damage, "backstabArcDegrees",
				"combat.damage.backstabArcDegrees",
				combatDefaults.damage().backstabArcDegrees(), 0.0, 360.0);
		double mobRearArc = readBoundedDouble(damage, "mobRearArcDegrees",
				"combat.damage.mobRearArcDegrees", combatDefaults.damage().mobRearArcDegrees(), 0.0, 360.0);
		double backstabMultiplier = readBoundedDouble(damage, "backstabMultiplier",
				"combat.damage.backstabMultiplier",
				combatDefaults.damage().backstabMultiplier(), 1.0, 10.0);
		double meleeReach = readBoundedDouble(melee, "reach", "combat.melee.reach",
				combatDefaults.melee().reach(), 0.5, 10.0);
		double meleeMinFacing = readBoundedDouble(melee, "minFacing", "combat.melee.minFacing",
				combatDefaults.melee().minFacing(), -1.0, 1.0);
		double meleeStaminaCost = readBoundedDouble(melee, "staminaCost",
				"combat.melee.staminaCost", combatDefaults.melee().staminaCost(), 0.0, 1000.0);
		double recoilRecoveryPerTick = readBoundedDouble(recoil, "recoveryPerTick",
				"combat.recoil.recoveryPerTick",
				combatDefaults.recoil().recoveryPerTick(), 0.0, 1.0);
		int dangerZoneTelegraphTicks = readBoundedInt(dangerZone, "telegraphTicks",
				"combat.dangerZone.telegraphTicks",
				combatDefaults.dangerZone().telegraphTicks(), 1, 200);
		double dangerZoneDefaultRadius = readBoundedDouble(dangerZone, "defaultRadius",
				"combat.dangerZone.defaultRadius",
				combatDefaults.dangerZone().defaultRadius(), 0.5, 32.0);
		double dangerZoneDamage = readBoundedDouble(dangerZone, "damage",
				"combat.dangerZone.damage",
				combatDefaults.dangerZone().damage(), 0.0, 100.0);
		Combat combatConfig = new Combat(
				new Combat.Downed(timeoutTicks, reviveHealthFraction, allyRadius,
						floorHealth, slowAmount, itemLossRate),
				new Combat.Session(reentryCooldownTicks, exitRegenWindowTicks,
						minHungerFraction, fullHunger),
				new Combat.Roll(rollInvulnerableTicks, slideInvulnerableTicks, rollSpeed,
						slideSpeed, rollCooldownTicks, rollTicks, slideTicks),
				new Combat.Aim(aimRaiseTicks, aimStillSpeedSqr),
				new Combat.Swap(swapBaseTicks),
				new Combat.Eating(eatingRequestTtlTicks,
						readBoundedInt(eating, "medicalCooldownTicks", "combat.eating.medicalCooldownTicks", 160, 0, 12000),
						readBoundedInt(eating, "bandageUseTicks", "combat.eating.bandageUseTicks", 32, 1, 1200),
						readBoundedInt(eating, "bandageRegenTicks", "combat.eating.bandageRegenTicks", 100, 50, 12000)),
				new Combat.Backpack(backpackSessionTicks),
				new Combat.Resources(baseStamina, staminaRegenPerSecond, baseStaminaDelaySeconds,
						rollCost, slideCost, shieldRegenPerSecond, baseShieldDelaySeconds,
						shieldArcDegrees, painCapFraction, painDecayPerSecond,
						painStunMovePenalty, painStunReleaseFraction),
				new Combat.Damage(painFraction, critMultiplier, weakPointHeight,
						backstabArcDegrees, backstabMultiplier, mobRearArc),
				new Combat.Melee(meleeReach, meleeMinFacing, meleeStaminaCost),
				new Combat.Recoil(recoilRecoveryPerTick),
				new Combat.DangerZone(dangerZoneTelegraphTicks, dangerZoneDefaultRadius,
						dangerZoneDamage));
		JsonObject camp = objectSection(root, "camp", "camp");
		int fee = readBoundedInt(camp, "standardFee", "camp.standardFee",
				DEFAULTS.initialCampFee(), 1, Integer.MAX_VALUE);
		Map<Integer, ShieldRules.Rule> generators;
		try {
			generators = ShieldRules.parse(objectSection(combat, "generators", "combat.generators"));
		} catch (IllegalArgumentException | IllegalStateException invalid) {
			LOGGER.warn("[g2xmc] invalid combat.generators, using packaged generator settings", invalid);
			generators = Map.of();
		}
		return new ServerConfig(hearingConfig, noiseConfig, combatConfig, fee, generators);
	}

	private static JsonObject objectSection(JsonObject parent, String key, String path) {
		if (parent == null) {
			return new JsonObject();
		}
		JsonElement element = parent.get(key);
		if (element == null) {
			return new JsonObject();
		}
		if (!element.isJsonObject()) {
			LOGGER.warn("[g2xmc] config {} must be an object, got {}; using defaults for this section",
					path, element);
			return new JsonObject();
		}
		return element.getAsJsonObject();
	}

	private static Double readNumber(JsonObject object, String key, String path) {
		if (object == null) {
			return null;
		}
		JsonElement element = object.get(key);
		if (element == null) {
			return null;
		}
		if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
			LOGGER.warn("[g2xmc] config {} must be a number, got {}; using the default", path, element);
			return null;
		}
		double raw = element.getAsDouble();
		if (!Double.isFinite(raw)) {
			LOGGER.warn("[g2xmc] config {} must be a finite number, got {}; using the default",
					path, element);
			return null;
		}
		return raw;
	}

	private static double readBoundedDouble(JsonObject object, String key, String path, double fallback,
			double min, double max) {
		Double raw = readNumber(object, key, path);
		if (raw == null) {
			return fallback;
		}
		if (raw < min || raw > max) {
			double clamped = Math.max(min, Math.min(max, raw));
			LOGGER.warn("[g2xmc] config {} ({}) is outside [{}, {}]; clamped to {}", path, raw,
					min, max, clamped);
			return clamped;
		}
		return raw;
	}

	private static int readBoundedInt(JsonObject object, String key, String path, int fallback,
			int min, int max) {
		Double raw = readNumber(object, key, path);
		if (raw == null) {
			return fallback;
		}
		if (raw != Math.rint(raw)) {
			LOGGER.warn("[g2xmc] config {} must be an integer, got {}; using the default {}", path,
					raw, fallback);
			return fallback;
		}
		long value = raw.longValue();
		if (value < min || value > max) {
			long clamped = Math.max(min, Math.min(max, value));
			LOGGER.warn("[g2xmc] config {} ({}) is outside [{}, {}]; clamped to {}", path, value,
					min, max, clamped);
			return (int) clamped;
		}
		return (int) value;
	}

	private static double readPositiveDouble(JsonObject object, String key, String path,
			double fallback) {
		Double raw = readNumber(object, key, path);
		if (raw == null) {
			return fallback;
		}
		if (!(raw > 0.0) || !Double.isFinite(raw)) {
			LOGGER.warn("[g2xmc] config {} must be > 0, got {}; using the default {}", path, raw,
					fallback);
			return fallback;
		}
		return raw;
	}

	private static HearingPriority readPriority(JsonObject object, String key, String path,
			HearingPriority fallback) {
		if (object == null) {
			return fallback;
		}
		JsonElement element = object.get(key);
		if (element == null) {
			return fallback;
		}
		if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
			LOGGER.warn("[g2xmc] config {} must be a string (HEARING_FIRST or VISION_FIRST), got {}; "
							+ "using the default {}",
					path, element, fallback);
			return fallback;
		}
		String raw = element.getAsString().trim().toUpperCase(Locale.ROOT);
		try {
			return HearingPriority.valueOf(raw);
		} catch (IllegalArgumentException invalid) {
			LOGGER.warn("[g2xmc] config {} must be HEARING_FIRST or VISION_FIRST, got {}; using the "
							+ "default {}",
					path, element, fallback);
			return fallback;
		}
	}

	private static String noiseKey(NoiseKind kind) {
		return switch (kind) {
			case FIRE -> "fire";
			case RELOAD -> "reload";
			case MOVE -> "move";
			case BLOCK -> "block";
			case SKILL -> "skill";
			case HURT -> "hurt";
			case EXPLOSION -> "explosion";
		};
	}

	/**
	 * Installs {@code config} as the current server configuration: replaces the
	 * configured hearing state machine and installs the derived noise model.
	 *
	 * <p>Called at logical-server startup, from {@code ServerState.reset} (with
	 * {@link #DEFAULTS}) and by tests that need a non-default configuration.
	 */
	public static void apply(ServerConfig config) {
		Objects.requireNonNull(config, "server config");
		current = config;
		NoiseBus.setModel(config.noise().model());
		HearingController.reconfigure(config.hearing());
		Hearing h = config.hearing();
		Combat.Downed d = config.combat().downed();
		Combat.Session s = config.combat().session();
		Combat.Roll r = config.combat().roll();
		Combat.Aim a = config.combat().aim();
		Combat.Swap w = config.combat().swap();
		Combat.Eating e = config.combat().eating();
		Combat.Backpack p = config.combat().backpack();
		Combat.Resources res = config.combat().resources();
		Combat.Damage dmg = config.combat().damage();
		Combat.Melee mel = config.combat().melee();
		Combat.Recoil rec = config.combat().recoil();
		Combat.DangerZone dz = config.combat().dangerZone();
		LOGGER.info("[g2xmc] server config in force: priority={} loudness={}/{} repeat={}/{} "
						+ "walk={} dwell={} return={} targetLoss={} vision={}@{}deg/{}ticks "
						+ "noise.blocksPerLoudness={} noise.maxRadius={} "
						+ "combat.downed.timeoutTicks={} combat.downed.reviveHealthFraction={} "
						+ "combat.downed.allyRadius={} combat.downed.floorHealth={} "
						+ "combat.downed.slowAmount={} combat.downed.itemLossRate={} combat.session.reentryCooldownTicks={} "
						+ "combat.session.exitRegenWindowTicks={} "
						+ "combat.session.minHungerFraction={} combat.session.fullHunger={} "
						+ "combat.roll.invulnerableTicks={} combat.roll.slideInvulnerableTicks={} "
						+ "combat.roll.speed={} combat.roll.slideSpeed={} "
						+ "combat.roll.cooldownTicks={} combat.roll.rollTicks={} "
						+ "combat.roll.slideTicks={} combat.aim.raiseTicks={} "
						+ "combat.aim.stillSpeedSqr={} combat.swap.baseTicks={} "
						+ "combat.eating.requestTtlTicks={} combat.backpack.sessionTicks={} "
						+ "combat.resources.baseStamina={} combat.resources.staminaRegenPerSecond={} "
						+ "combat.resources.baseStaminaDelaySeconds={} combat.resources.rollCost={} "
						+ "combat.resources.slideCost={} combat.resources.shieldRegenPerSecond={} "
						+ "combat.resources.baseShieldDelaySeconds={} combat.resources.shieldArcDegrees={} "
						+ "combat.resources.painCapFraction={} combat.resources.painDecayPerSecond={} "
						+ "combat.resources.painStunMovePenalty={} "
						+ "combat.resources.painStunReleaseFraction={} "
						+ "combat.damage.painFraction={} combat.damage.critMultiplier={} "
						+ "combat.damage.weakPointHeight={} combat.damage.backstabArcDegrees={} combat.damage.mobRearArcDegrees={} "
						+ "combat.damage.backstabMultiplier={} combat.melee.reach={} "
						+ "combat.melee.minFacing={} combat.melee.staminaCost={} "
						+ "combat.recoil.recoveryPerTick={} "
						+ "combat.dangerZone.telegraphTicks={} combat.dangerZone.defaultRadius={} "
						+ "combat.dangerZone.damage={}",
				h.priority(), h.loudnessSuspicious(), h.loudnessSearching(), h.repeatCount(),
				h.repeatWindowTicks(), h.searchWalkTicks(), h.searchDwellTicks(), h.returnTicks(),
				h.targetLossTicks(), h.visionRange(), h.visionFovDegrees(), h.visionConfirmTicks(),
				config.noise().blocksPerLoudness(), config.noise().maxRadius(),
				d.timeoutTicks(), d.reviveHealthFraction(), d.allyRadius(),
				d.floorHealth(), d.slowAmount(), d.itemLossRate(),
				s.reentryCooldownTicks(), s.exitRegenWindowTicks(),
				s.minHungerFraction(), s.fullHunger(),
				r.invulnerableTicks(), r.slideInvulnerableTicks(), r.speed(), r.slideSpeed(),
				r.cooldownTicks(), r.rollTicks(), r.slideTicks(), a.raiseTicks(),
				a.stillSpeedSqr(), w.baseTicks(),
				e.requestTtlTicks(), p.sessionTicks(),
				res.baseStamina(), res.staminaRegenPerSecond(), res.baseStaminaDelaySeconds(),
				res.rollCost(), res.slideCost(), res.shieldRegenPerSecond(),
				res.baseShieldDelaySeconds(), res.shieldArcDegrees(), res.painCapFraction(),
				res.painDecayPerSecond(), res.painStunMovePenalty(),
				res.painStunReleaseFraction(),
				dmg.painFraction(), dmg.critMultiplier(), dmg.weakPointHeight(),
				dmg.backstabArcDegrees(), dmg.mobRearArcDegrees(), dmg.backstabMultiplier(),
				mel.reach(), mel.minFacing(), mel.staminaCost(), rec.recoveryPerTick(),
				dz.telegraphTicks(), dz.defaultRadius(), dz.damage());
	}

	/** Restores the shipped defaults; called from {@code ServerState.reset}. */
	public static void reset() {
		apply(DEFAULTS);
		LOGGER.info("[g2xmc] server config reset to defaults");
	}

	/**
	 * The combat module (D103–D111): downed state timings/floor/slow, combat-session
	 * windows and hunger scaling, roll/slide parameters, aim timings, swap draw
	 * time, eating/backpack session TTLs, stamina/shield/pain resource parameters,
	 * damage/critical parameters, melee reach/facing/cost, recoil recovery and
	 * danger-zone parameters. Existing public constants on {@code Downed}/
	 * {@code CombatSession}/{@code CombatRoll}/{@code AimState}/{@code WeaponSwap}/
	 * {@code CombatEating}/{@code CombatBackpack}/{@code CombatResources}/
	 * {@code DamagePipeline}/{@code CriticalHit}/{@code QuickMelee}/{@code Recoil}/
	 * {@code DangerZones} stay the single source of the defaults so the two cannot
	 * drift.
	 */
	public record Combat(Downed downed, Session session, Roll roll, Aim aim, Swap swap,
			Eating eating, Backpack backpack, Resources resources, Damage damage,
			Melee melee, Recoil recoil, DangerZone dangerZone) {
		public static final Combat DEFAULTS = new Combat(Downed.DEFAULTS, Session.DEFAULTS,
				Roll.DEFAULTS, Aim.DEFAULTS, Swap.DEFAULTS, Eating.DEFAULTS, Backpack.DEFAULTS,
				Resources.DEFAULTS, Damage.DEFAULTS, Melee.DEFAULTS, Recoil.DEFAULTS,
				DangerZone.DEFAULTS);

		public Combat {
			Objects.requireNonNull(downed, "combat.downed");
			Objects.requireNonNull(session, "combat.session");
			Objects.requireNonNull(roll, "combat.roll");
			Objects.requireNonNull(aim, "combat.aim");
			Objects.requireNonNull(swap, "combat.swap");
			Objects.requireNonNull(eating, "combat.eating");
			Objects.requireNonNull(backpack, "combat.backpack");
			Objects.requireNonNull(resources, "combat.resources");
			Objects.requireNonNull(damage, "combat.damage");
			Objects.requireNonNull(melee, "combat.melee");
			Objects.requireNonNull(recoil, "combat.recoil");
			Objects.requireNonNull(dangerZone, "combat.dangerZone");
		}

		/** The {@code combat.downed} sub-module. */
		public record Downed(int timeoutTicks, double reviveHealthFraction, double allyRadius,
				double floorHealth, double slowAmount, double itemLossRate) {
			public static final Downed DEFAULTS = new Downed(
					dev.g2xmc.combat.Downed.TIMEOUT_TICKS,
					dev.g2xmc.combat.Downed.REVIVE_HEALTH_FRACTION,
					dev.g2xmc.combat.Downed.ALLY_RADIUS,
					dev.g2xmc.combat.Downed.FLOOR_HEALTH,
					dev.g2xmc.combat.Downed.SLOW_AMOUNT, 0.50);

			public Downed {
				if (!Double.isFinite(itemLossRate) || itemLossRate < 0.0 || itemLossRate > 1.0) {
					throw new IllegalArgumentException("combat.downed.itemLossRate out of range [0, 1]");
				}
				if (timeoutTicks < 1 || timeoutTicks > 1200) {
					throw new IllegalArgumentException("combat.downed.timeoutTicks out of range [1, 1200]: "
							+ timeoutTicks);
				}
				if (!Double.isFinite(reviveHealthFraction) || reviveHealthFraction < 0.0
						|| reviveHealthFraction > 1.0) {
					throw new IllegalArgumentException(
							"combat.downed.reviveHealthFraction out of range [0, 1]: "
									+ reviveHealthFraction);
				}
				if (!Double.isFinite(allyRadius) || allyRadius < 0.0 || allyRadius > 64.0) {
					throw new IllegalArgumentException("combat.downed.allyRadius out of range [0, 64]: "
							+ allyRadius);
				}
				if (!Double.isFinite(floorHealth) || floorHealth < 0.1 || floorHealth > 100.0) {
					throw new IllegalArgumentException("combat.downed.floorHealth out of range [0.1, 100]: "
							+ floorHealth);
				}
				if (!Double.isFinite(slowAmount) || slowAmount < -1.0 || slowAmount > 0.0) {
					throw new IllegalArgumentException("combat.downed.slowAmount out of range [-1, 0]: "
							+ slowAmount);
				}
			}
		}

		/** The {@code combat.session} sub-module. */
		public record Session(int reentryCooldownTicks, int exitRegenWindowTicks,
				double minHungerFraction, double fullHunger) {
			public static final Session DEFAULTS = new Session(
					dev.g2xmc.combat.CombatSession.REENTRY_COOLDOWN_TICKS,
					dev.g2xmc.combat.CombatSession.EXIT_REGEN_WINDOW_TICKS,
					dev.g2xmc.combat.CombatSession.MIN_HUNGER_FRACTION,
					dev.g2xmc.combat.CombatSession.FULL_HUNGER);

			public Session {
				if (reentryCooldownTicks < 0 || reentryCooldownTicks > 2400) {
					throw new IllegalArgumentException(
							"combat.session.reentryCooldownTicks out of range [0, 2400]: "
									+ reentryCooldownTicks);
				}
				if (exitRegenWindowTicks < 0 || exitRegenWindowTicks > 1200) {
					throw new IllegalArgumentException(
							"combat.session.exitRegenWindowTicks out of range [0, 1200]: "
									+ exitRegenWindowTicks);
				}
				if (!Double.isFinite(minHungerFraction) || minHungerFraction < 0.0
						|| minHungerFraction > 1.0) {
					throw new IllegalArgumentException(
							"combat.session.minHungerFraction out of range [0, 1]: "
									+ minHungerFraction);
				}
				if (!Double.isFinite(fullHunger) || fullHunger < 1.0 || fullHunger > 20.0) {
					throw new IllegalArgumentException(
							"combat.session.fullHunger out of range [1, 20]: " + fullHunger);
				}
			}
		}

		/** The {@code combat.roll} sub-module (D104). */
		public record Roll(int invulnerableTicks, int slideInvulnerableTicks, double speed,
				double slideSpeed, int cooldownTicks, int rollTicks, int slideTicks) {
			public static final Roll DEFAULTS = new Roll(
					dev.g2xmc.combat.CombatRoll.ROLL_INVULNERABLE_TICKS,
					dev.g2xmc.combat.CombatRoll.SLIDE_INVULNERABLE_TICKS,
					dev.g2xmc.combat.CombatRoll.ROLL_SPEED,
					dev.g2xmc.combat.CombatRoll.SLIDE_SPEED,
					dev.g2xmc.combat.CombatRoll.COOLDOWN_TICKS,
					dev.g2xmc.combat.CombatRoll.ROLL_TICKS,
					dev.g2xmc.combat.CombatRoll.SLIDE_TICKS);

			public Roll {
				if (invulnerableTicks < 0 || invulnerableTicks > 100) {
					throw new IllegalArgumentException(
							"combat.roll.invulnerableTicks out of range [0, 100]: "
									+ invulnerableTicks);
				}
				if (slideInvulnerableTicks < 0 || slideInvulnerableTicks > 100) {
					throw new IllegalArgumentException(
							"combat.roll.slideInvulnerableTicks out of range [0, 100]: "
									+ slideInvulnerableTicks);
				}
				if (!Double.isFinite(speed) || speed < 0.0 || speed > 4.0) {
					throw new IllegalArgumentException("combat.roll.speed out of range [0, 4]: "
							+ speed);
				}
				if (!Double.isFinite(slideSpeed) || slideSpeed < 0.0 || slideSpeed > 4.0) {
					throw new IllegalArgumentException(
							"combat.roll.slideSpeed out of range [0, 4]: " + slideSpeed);
				}
				if (cooldownTicks < 1 || cooldownTicks > 240) {
					throw new IllegalArgumentException(
							"combat.roll.cooldownTicks out of range [1, 240]: " + cooldownTicks);
				}
				if (rollTicks < 1 || rollTicks > 100) {
					throw new IllegalArgumentException(
							"combat.roll.rollTicks out of range [1, 100]: " + rollTicks);
				}
				if (slideTicks < 1 || slideTicks > 100) {
					throw new IllegalArgumentException(
							"combat.roll.slideTicks out of range [1, 100]: " + slideTicks);
				}
			}
		}

		/** The {@code combat.aim} sub-module (D105). */
		public record Aim(int raiseTicks, double stillSpeedSqr) {
			public static final Aim DEFAULTS = new Aim(
					dev.g2xmc.combat.AimState.RAISE_TICKS,
					dev.g2xmc.combat.AimState.STILL_SPEED_SQR);

			public Aim {
				if (raiseTicks < 1 || raiseTicks > 100) {
					throw new IllegalArgumentException(
							"combat.aim.raiseTicks out of range [1, 100]: " + raiseTicks);
				}
				if (!Double.isFinite(stillSpeedSqr) || stillSpeedSqr < 0.0 || stillSpeedSqr > 1.0) {
					throw new IllegalArgumentException(
							"combat.aim.stillSpeedSqr out of range [0, 1]: " + stillSpeedSqr);
				}
			}
		}

		/** The {@code combat.swap} sub-module (D105). */
		public record Swap(int baseTicks) {
			public static final Swap DEFAULTS = new Swap(
					dev.g2xmc.combat.WeaponSwap.BASE_SWAP_TICKS);

			public Swap {
				if (baseTicks < 1 || baseTicks > 20) {
					throw new IllegalArgumentException(
							"combat.swap.baseTicks out of range [1, 20]: " + baseTicks);
				}
			}
		}

		/** The {@code combat.eating} sub-module (D106). */
		public record Eating(int requestTtlTicks, int medicalCooldownTicks, int bandageUseTicks, int bandageRegenTicks) {
			public static final Eating DEFAULTS = new Eating(
					dev.g2xmc.combat.CombatEating.REQUEST_TTL_TICKS, 160, 32, 100);

			public Eating {
				if (requestTtlTicks < 1 || requestTtlTicks > 1200) {
					throw new IllegalArgumentException(
							"combat.eating.requestTtlTicks out of range [1, 1200]: "
									+ requestTtlTicks);
				}
			}
		}

		/** The {@code combat.backpack} sub-module (D106). */
		public record Backpack(int sessionTicks) {
			public static final Backpack DEFAULTS = new Backpack(
					dev.g2xmc.combat.CombatBackpack.SESSION_TICKS);

			public Backpack {
				if (sessionTicks < 1 || sessionTicks > 2400) {
					throw new IllegalArgumentException(
							"combat.backpack.sessionTicks out of range [1, 2400]: " + sessionTicks);
				}
			}
		}

		/** The {@code combat.resources} sub-module (D107). */
		public record Resources(double baseStamina, double staminaRegenPerSecond,
				double baseStaminaDelaySeconds, double rollCost, double slideCost,
				double shieldRegenPerSecond, double baseShieldDelaySeconds,
				double shieldArcDegrees, double painCapFraction, double painDecayPerSecond,
				double painStunMovePenalty, double painStunReleaseFraction) {
			public static final Resources DEFAULTS = new Resources(
					dev.g2xmc.combat.CombatResources.BASE_STAMINA,
					dev.g2xmc.combat.CombatResources.STAMINA_REGEN_PER_SECOND,
					dev.g2xmc.combat.CombatResources.BASE_STAMINA_DELAY_SECONDS,
					dev.g2xmc.combat.CombatResources.ROLL_COST,
					dev.g2xmc.combat.CombatResources.SLIDE_COST,
					dev.g2xmc.combat.CombatResources.SHIELD_REGEN_PER_SECOND,
					dev.g2xmc.combat.CombatResources.BASE_SHIELD_DELAY_SECONDS,
					dev.g2xmc.combat.CombatResources.SHIELD_ARC_DEGREES,
					dev.g2xmc.combat.CombatResources.PAIN_CAP_FRACTION,
					dev.g2xmc.combat.CombatResources.PAIN_DECAY_PER_SECOND,
					dev.g2xmc.combat.CombatResources.PAIN_STUN_MOVE_PENALTY,
					dev.g2xmc.combat.CombatResources.PAIN_STUN_RELEASE_FRACTION);

			public Resources {
				checkRange("baseStamina", baseStamina, 1.0, 10000.0);
				checkRange("staminaRegenPerSecond", staminaRegenPerSecond, 0.0, 1000.0);
				checkRange("baseStaminaDelaySeconds", baseStaminaDelaySeconds, 0.0, 60.0);
				checkRange("rollCost", rollCost, 0.0, 10000.0);
				checkRange("slideCost", slideCost, 0.0, 10000.0);
				checkRange("shieldRegenPerSecond", shieldRegenPerSecond, 0.0, 1000.0);
				checkRange("baseShieldDelaySeconds", baseShieldDelaySeconds, 0.0, 60.0);
				checkRange("shieldArcDegrees", shieldArcDegrees, 0.0, 360.0);
				checkRange("painCapFraction", painCapFraction, 0.0, 10.0);
				checkRange("painDecayPerSecond", painDecayPerSecond, 0.0, 1000.0);
				checkRange("painStunMovePenalty", painStunMovePenalty, -1.0, 0.0);
				checkRange("painStunReleaseFraction", painStunReleaseFraction, 0.0, 1.0);
			}

			private static void checkRange(String key, double value, double min, double max) {
				if (!Double.isFinite(value) || value < min || value > max) {
					throw new IllegalArgumentException(
							"combat.resources." + key + " out of range [" + min + ", " + max
									+ "]: " + value);
				}
			}
		}

		/** The {@code combat.damage} sub-module (D108). */
		public record Damage(double painFraction, double critMultiplier,
				double weakPointHeight, double backstabArcDegrees,
				double backstabMultiplier, double mobRearArcDegrees) {
			public static final Damage DEFAULTS = new Damage(
					dev.g2xmc.combat.DamagePipeline.PAIN_FRACTION,
					dev.g2xmc.combat.CriticalHit.BASE_CRIT_MULTIPLIER,
					dev.g2xmc.combat.CriticalHit.WEAK_POINT_HEIGHT,
					dev.g2xmc.combat.CriticalHit.BASE_BACKSTAB_ARC_DEGREES,
					dev.g2xmc.combat.CriticalHit.BACKSTAB_MULTIPLIER, 120.0);

			public Damage {
				checkRange("painFraction", painFraction, 0.0, 1.0);
				checkRange("critMultiplier", critMultiplier, 1.0, 10.0);
				checkRange("weakPointHeight", weakPointHeight, 0.0, 1.0);
				checkRange("backstabArcDegrees", backstabArcDegrees, 0.0, 360.0);
				checkRange("backstabMultiplier", backstabMultiplier, 1.0, 10.0);
				checkRange("mobRearArcDegrees", mobRearArcDegrees, 0.0, 360.0);
			}

			private static void checkRange(String key, double value, double min, double max) {
				if (!Double.isFinite(value) || value < min || value > max) {
					throw new IllegalArgumentException(
							"combat.damage." + key + " out of range [" + min + ", " + max
									+ "]: " + value);
				}
			}
		}

		/** The {@code combat.melee} sub-module (D109). */
		public record Melee(double reach, double minFacing, double staminaCost) {
			public static final Melee DEFAULTS = new Melee(
					dev.g2xmc.combat.QuickMelee.REACH,
					dev.g2xmc.combat.QuickMelee.MIN_FACING,
					dev.g2xmc.combat.QuickMelee.STAMINA_COST);

			public Melee {
				checkRange("reach", reach, 0.5, 10.0);
				checkRange("minFacing", minFacing, -1.0, 1.0);
				checkRange("staminaCost", staminaCost, 0.0, 1000.0);
			}

			private static void checkRange(String key, double value, double min, double max) {
				if (!Double.isFinite(value) || value < min || value > max) {
					throw new IllegalArgumentException(
							"combat.melee." + key + " out of range [" + min + ", " + max
									+ "]: " + value);
				}
			}
		}

		/** The {@code combat.recoil} sub-module (D109). */
		public record Recoil(double recoveryPerTick) {
			public static final Recoil DEFAULTS = new Recoil(
					dev.g2xmc.combat.Recoil.RECOVERY_PER_TICK);

			public Recoil {
				if (!Double.isFinite(recoveryPerTick)
						|| recoveryPerTick < 0.0 || recoveryPerTick > 1.0) {
					throw new IllegalArgumentException(
							"combat.recoil.recoveryPerTick out of range [0, 1]: "
									+ recoveryPerTick);
				}
			}
		}

		/** The {@code combat.dangerZone} sub-module (D110). */
		public record DangerZone(int telegraphTicks, double defaultRadius, double damage) {
			public static final DangerZone DEFAULTS = new DangerZone(
					dev.g2xmc.combat.DangerZones.TELEGRAPH_TICKS,
					dev.g2xmc.combat.DangerZones.DEFAULT_RADIUS,
					dev.g2xmc.combat.DangerZones.STRIKE_DAMAGE);

			public DangerZone {
				if (telegraphTicks < 1 || telegraphTicks > 200) {
					throw new IllegalArgumentException(
							"combat.dangerZone.telegraphTicks out of range [1, 200]: "
									+ telegraphTicks);
				}
				if (!Double.isFinite(defaultRadius)
						|| defaultRadius < 0.5 || defaultRadius > 32.0) {
					throw new IllegalArgumentException(
							"combat.dangerZone.defaultRadius out of range [0.5, 32]: "
									+ defaultRadius);
				}
				if (!Double.isFinite(damage) || damage < 0.0 || damage > 100.0) {
					throw new IllegalArgumentException(
							"combat.dangerZone.damage out of range [0, 100]: " + damage);
				}
			}
		}
	}

	/** The hearing module. All values are already validated/clamped. */
	public record Hearing(double loudnessSuspicious, double loudnessSearching, int repeatWindowTicks,
			int repeatCount, int searchWalkTicks, int searchDwellTicks, int returnTicks,
			int targetLossTicks, double visionRange, double visionFovDegrees, int visionConfirmTicks,
			HearingPriority priority) {
		public static final Hearing DEFAULTS = new Hearing(0.25, 0.90, 60, 2, 160, 100, 160, 20,
				6.0, 70.0, 8, HearingPriority.HEARING_FIRST);

		public Hearing {
			Objects.requireNonNull(priority, "hearing priority");
			requireFinite(loudnessSuspicious, "hearing.loudness.suspicious");
			requireFinite(loudnessSearching, "hearing.loudness.searching");
			requireFinite(visionRange, "hearing.vision.range");
			requireFinite(visionFovDegrees, "hearing.vision.fovDegrees");
			if (loudnessSuspicious < 0.0 || loudnessSearching > 10.0
					|| loudnessSuspicious > loudnessSearching) {
				throw new IllegalArgumentException("hearing loudness must satisfy 0 <= suspicious <= "
						+ "searching <= 10, got " + loudnessSuspicious + " / " + loudnessSearching);
			}
			if (repeatWindowTicks < 1 || repeatWindowTicks > 1200) {
				throw new IllegalArgumentException("hearing repeat window out of range: " + repeatWindowTicks);
			}
			if (repeatCount < 2 || repeatCount > 10) {
				throw new IllegalArgumentException("hearing repeat count out of range: " + repeatCount);
			}
			if (searchWalkTicks < 1 || searchWalkTicks > 1200) {
				throw new IllegalArgumentException("hearing search walkTicks out of range: " + searchWalkTicks);
			}
			if (searchDwellTicks < 0 || searchDwellTicks > 1200) {
				throw new IllegalArgumentException("hearing search dwellTicks out of range: " + searchDwellTicks);
			}
			if (returnTicks < 1 || returnTicks > 1200) {
				throw new IllegalArgumentException("hearing return ticks out of range: " + returnTicks);
			}
			if (targetLossTicks < 0 || targetLossTicks > 200) {
				throw new IllegalArgumentException("hearing targetLoss ticks out of range: " + targetLossTicks);
			}
			if (visionRange < 0.0 || visionRange > 64.0) {
				throw new IllegalArgumentException("hearing vision range out of range: " + visionRange);
			}
			if (visionFovDegrees < 0.0 || visionFovDegrees > 360.0) {
				throw new IllegalArgumentException("hearing vision fov out of range: " + visionFovDegrees);
			}
			if (visionConfirmTicks < 1 || visionConfirmTicks > 200) {
				throw new IllegalArgumentException("hearing vision confirmTicks out of range: "
						+ visionConfirmTicks);
			}
		}

		private static void requireFinite(double value, String name) {
			if (!Double.isFinite(value)) {
				throw new IllegalArgumentException(name + " must be finite, was " + value);
			}
		}
	}

	/** The noise module: per-kind weights plus blocks-per-loudness and the radius ceiling. */
	public record Noise(Map<NoiseKind, Double> weights, double blocksPerLoudness, double maxRadius,
			double hordeThreshold, int hordeCooldownTicks, int hordeCap,
			int dayPatrolSeconds, int nightPatrolSeconds, int stormTicks) {
		public static final Noise DEFAULTS = new Noise(defaultWeights(),
				WeightedNoiseModel.BLOCKS_PER_LOUDNESS, WeightedNoiseModel.MAX_RADIUS, 16, 900, 18, 240, 75, 1200);

		public Noise {
			if (!Double.isFinite(hordeThreshold) || hordeThreshold < 1 || hordeThreshold > 128
					|| hordeCooldownTicks < 200 || hordeCooldownTicks > 7200 || hordeCap < 0 || hordeCap > 36
					|| dayPatrolSeconds < 0 || dayPatrolSeconds > 3600 || nightPatrolSeconds < 0 || nightPatrolSeconds > 3600
					|| stormTicks < 0 || stormTicks > 6000) {
				throw new IllegalArgumentException("invalid horde limits");
			}
			Objects.requireNonNull(weights, "noise weights");
			Map<NoiseKind, Double> copy = new EnumMap<>(NoiseKind.class);
			for (NoiseKind kind : NoiseKind.values()) {
				Double weight = weights.get(kind);
				if (weight == null || !Double.isFinite(weight) || weight <= 0.0) {
					throw new IllegalArgumentException("noise weight for " + kind + " must be finite "
							+ "and > 0, was " + weight);
				}
				copy.put(kind, weight);
			}
			weights = Map.copyOf(copy);
			if (!Double.isFinite(blocksPerLoudness) || blocksPerLoudness <= 0.0) {
				throw new IllegalArgumentException("noise blocksPerLoudness must be finite and > 0, was "
						+ blocksPerLoudness);
			}
			if (!Double.isFinite(maxRadius) || maxRadius <= 0.0
					|| maxRadius > WeightedNoiseModel.MAX_RADIUS) {
				throw new IllegalArgumentException("noise maxRadius must be finite, > 0 and <= "
						+ WeightedNoiseModel.MAX_RADIUS + ", was " + maxRadius);
			}
		}

		private static Map<NoiseKind, Double> defaultWeights() {
			EnumMap<NoiseKind, Double> weights = new EnumMap<>(NoiseKind.class);
			weights.put(NoiseKind.FIRE, 1.4);
			weights.put(NoiseKind.RELOAD, 0.6);
			weights.put(NoiseKind.MOVE, 0.5);
			weights.put(NoiseKind.BLOCK, 0.8);
			weights.put(NoiseKind.SKILL, 1.0);
			weights.put(NoiseKind.HURT, 0.7);
			weights.put(NoiseKind.EXPLOSION, 2.5);
			return weights;
		}

		/**
		 * Builds the model this section describes. Equal to the defaults returns the
		 * exact {@link WeightedNoiseModel#DEFAULT} instance so existing identity tests
		 * stay valid.
		 */
		public WeightedNoiseModel model() {
			if (this.equals(DEFAULTS)) {
				return WeightedNoiseModel.DEFAULT;
			}
			return new WeightedNoiseModel(weights, blocksPerLoudness, maxRadius);
		}
	}
}
