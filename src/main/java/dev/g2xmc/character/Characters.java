package dev.g2xmc.character;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.g2xmc.G2xmc;
import dev.g2xmc.data.CharacterDefinition;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Playable characters, read from {@code characters.json}.
 *
 * <p>All six original characters are defined in data. Only aya and mmj have
 * skill groups (the 3+2 re-layout is still a separate decision, D36); the
 * others are defined so switching, stats and the talent tree have a target, but
 * their passives are explicitly unset rather than invented.
 */
public final class Characters {
	/** Runtime view kept shape-compatible with the earlier hard-coded record. */
	public record Def(String id, String display, String passive, List<String> skills) {
	}

	private static final Map<String, Def> ALL = build();

	private Characters() {
	}

	private static Map<String, Def> build() {
		Map<String, Def> out = new LinkedHashMap<>();
		for (CharacterDefinition def : GameplayData.characters().values()) {
			out.put(def.id(), new Def(def.id(), def.display(), def.passive(), def.skills()));
		}
		return Collections.unmodifiableMap(out);
	}

	public static Set<String> ids() {
		return ALL.keySet();
	}

	/**
	 * Looks up a character definition.
	 *
	 * <p>An unknown id throws instead of falling back to {@code aya}: the old
	 * fallback silently turned a typo (or a save written by a newer version) into
	 * "you are playing aya", which hid the data error. {@link PlayerProfile}
	 * repairs {@code active} to a registered id, so this should never fire on a
	 * healthy profile; when it does, a loud failure is the correct outcome.
	 */
	public static Def of(String id) {
		Def def = ALL.get(id);
		if (def == null) {
			throw new IllegalArgumentException("unknown character id '" + id + "' (known: " + ALL.keySet() + ")");
		}
		return def;
	}

	public static boolean exists(String id) {
		return ALL.containsKey(id);
	}

	/** Decoded skill-damage formula of a character, or the documented fallback. */
	public static CharacterDefinition.SkillDamage skillDamage(String id) {
		CharacterDefinition def = GameplayData.character(id);
		return def == null ? null : def.skillDamage();
	}

	/** Skill damage for a level-appropriate set of stats; 0 when the id is unknown. */
	public static double skillDamage(String id, CharacterDefinition.StatLookup stats) {
		CharacterDefinition.SkillDamage formula = skillDamage(id);
		return formula == null ? 0.0 : formula.evaluate(stats);
	}

	/**
	 * Passive attribute modifiers, keyed by the passive id in data.
	 *
	 * <p>Every known modifier id is removed first, then the active character's
	 * passive is applied, so switching is idempotent. Passives for characters
	 * without a decided design ({@code *_unset}) apply nothing.
	 */
	public static void applyPassive(ServerPlayer player) {
		PlayerProfile profile = Profiles.get(player);
		String active = profile.active;

		remove(player, Attributes.MOVEMENT_SPEED, "passive/swift_wind");
		remove(player, Attributes.MAX_HEALTH, "passive/stone_guard_health");
		remove(player, Attributes.ARMOR, "passive/stone_guard_armor");

		String passive = exists(active) ? of(active).passive() : "";
		switch (passive) {
			case "swift_wind" -> add(player, Attributes.MOVEMENT_SPEED, "passive/swift_wind", 0.10,
					AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
			case "stone_guard" -> {
				add(player, Attributes.MAX_HEALTH, "passive/stone_guard_health", 4.0,
						AttributeModifier.Operation.ADD_VALUE);
				add(player, Attributes.ARMOR, "passive/stone_guard_armor", 2.0,
						AttributeModifier.Operation.ADD_VALUE);
			}
			// *_unset: no passive decided yet; deliberately applies nothing.
			default -> { }
		}

		// Keep health sane after the max-health change.
		if (player.getHealth() > player.getMaxHealth()) {
			player.setHealth(player.getMaxHealth());
		}
	}

	/**
	 * Applies the six stats to the player.
	 *
	 * <p>Driven entirely by {@code stats.json}: each point feeds the channels listed
	 * there, the defensive part (VIT) converts to armour, and every value is
	 * re-applied from scratch so the result is idempotent.
	 *
	 * <p>Percentages are summed and applied once (design rule: add all modifiers
	 * then clamp), never multiplied together.
	 */
	public static void applyStats(ServerPlayer player) {
		PlayerProfile profile = Profiles.get(player);
		var state = profile.current();
		// Level points + points granted by whatever is equipped right now.
		var stats = dev.g2xmc.player.EffectiveStats.of(player, state);
		var talents = dev.g2xmc.talent.TalentModifiers.forCharacter(state);

		remove(player, Attributes.MAX_HEALTH, "stat/vit");
		remove(player, Attributes.ARMOR, "stat/vit");
		remove(player, Attributes.ATTACK_DAMAGE, "stat/str");
		remove(player, Attributes.ATTACK_SPEED, "stat/dex");
		remove(player, Attributes.MOVEMENT_SPEED, "stat/agi");
		remove(player, Attributes.MOVEMENT_SPEED, "talent/movement_speed");
		remove(player, Attributes.MOVEMENT_SPEED, "set/movement_speed");
		remove(player, Attributes.ATTACK_DAMAGE, "talent/melee_damage");

		double maxHealth = dev.g2xmc.stats.StatMath.channel(stats,
				dev.g2xmc.stats.StatChannel.MAX_HEALTH_FLAT);
		double armor = dev.g2xmc.stats.StatMath.clampArmor(dev.g2xmc.stats.StatMath.channel(stats,
				dev.g2xmc.stats.StatChannel.ARMOR_FLAT));
		double melee = dev.g2xmc.stats.StatMath.channel(stats,
				dev.g2xmc.stats.StatChannel.MELEE_DAMAGE_PERCENT);
		double attackSpeed = dev.g2xmc.stats.StatMath.channel(stats,
				dev.g2xmc.stats.StatChannel.ATTACK_SPEED_PERCENT);
		double moveSpeed = dev.g2xmc.stats.StatMath.channel(stats,
				dev.g2xmc.stats.StatChannel.MOVEMENT_SPEED_PERCENT);

		add(player, Attributes.MAX_HEALTH, "stat/vit", maxHealth,
				AttributeModifier.Operation.ADD_VALUE);
		add(player, Attributes.ARMOR, "stat/vit", armor,
				AttributeModifier.Operation.ADD_VALUE);
		add(player, Attributes.ATTACK_DAMAGE, "stat/str", melee,
				AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		add(player, Attributes.ATTACK_SPEED, "stat/dex", attackSpeed,
				AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		add(player, Attributes.MOVEMENT_SPEED, "stat/agi", moveSpeed,
				AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		add(player, Attributes.MOVEMENT_SPEED, "set/movement_speed",
				dev.g2xmc.equipment.EquipmentSetBonuses.movementSpeed(player),
				AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

		// Talent channels that map onto vanilla attributes (see TalentModifiers).
		add(player, Attributes.MOVEMENT_SPEED, "talent/movement_speed",
				talents.getOrDefault(dev.g2xmc.talent.TalentModifiers.Channel.MOVEMENT_SPEED, 0.0),
				AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		add(player, Attributes.ATTACK_DAMAGE, "talent/melee_damage",
				talents.getOrDefault(dev.g2xmc.talent.TalentModifiers.Channel.MELEE_DAMAGE, 0.0),
				AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

		// Keep health inside the new maximum after a max-health change.
		if (player.getHealth() > player.getMaxHealth()) {
			player.setHealth(player.getMaxHealth());
		}
	}

	private static void add(ServerPlayer player, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute,
			String path, double amount, AttributeModifier.Operation operation) {
		if (amount == 0) {
			return;
		}
		AttributeInstance instance = player.getAttribute(attribute);
		if (instance == null) {
			return;
		}
		instance.addOrUpdateTransientModifier(new AttributeModifier(G2xmc.id(path), amount, operation));
	}

	private static void remove(ServerPlayer player,
			net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, String path) {
		AttributeInstance instance = player.getAttribute(attribute);
		if (instance != null) {
			instance.removeModifier(Identifier.fromNamespaceAndPath(G2xmc.MOD_ID, path));
		}
	}
}
