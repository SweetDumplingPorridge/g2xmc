package dev.g2xmc.character;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.g2xmc.G2xmc;
import dev.g2xmc.data.CharacterDefinition;
import dev.g2xmc.data.CharacterActions;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Runtime roster. The decoded formula table stays separate from MC action adaptations. */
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
			var entry = CharacterActions.current().character(def.id());
			List<String> skills = entry.actions().stream().map(CharacterActions.Action::id).toList();
			out.put(def.id(), new Def(def.id(), def.display(), entry.passive().id(), skills));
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
	 * Passive attribute modifiers, driven by CharacterActions.
	 *
	 * <p>Legacy modifier ids are preserved so aya/mmj keep their previous
	 * attributes exactly. Adaptation passives use a channel-qualified id.
	 */
	public static void applyPassive(ServerPlayer player) {
		PlayerProfile profile = Profiles.get(player);
		CharacterActions actions = CharacterActions.current();

		for (CharacterActions.CharacterEntry entry : actions.characters()) {
			for (CharacterActions.PassiveEffect effect : entry.passive().effects()) {
				applyPassiveEffect(player, entry.passive(), effect, false);
			}
		}

		CharacterActions.CharacterEntry activeEntry = actions.character(profile.active);
		if (activeEntry != null) {
			for (CharacterActions.PassiveEffect effect : activeEntry.passive().effects()) {
				applyPassiveEffect(player, activeEntry.passive(), effect, true);
			}
		}

		if (player.getHealth() > player.getMaxHealth()) {
			player.setHealth(player.getMaxHealth());
		}
	}

	private static void applyPassiveEffect(ServerPlayer player, CharacterActions.Passive passive,
			CharacterActions.PassiveEffect effect, boolean apply) {
		String path = passivePath(passive, effect.channel());
		switch (effect.channel()) {
			case "movement_speed_percent" -> {
				if (apply) {
					add(player, Attributes.MOVEMENT_SPEED, path, effect.value(),
							AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
				} else {
					remove(player, Attributes.MOVEMENT_SPEED, path);
				}
			}
			case "max_health_flat" -> {
				if (apply) {
					add(player, Attributes.MAX_HEALTH, path, effect.value(),
							AttributeModifier.Operation.ADD_VALUE);
				} else {
					remove(player, Attributes.MAX_HEALTH, path);
				}
			}
			case "armor_flat" -> {
				if (apply) {
					add(player, Attributes.ARMOR, path, effect.value(),
							AttributeModifier.Operation.ADD_VALUE);
				} else {
					remove(player, Attributes.ARMOR, path);
				}
			}
			default -> throw new IllegalStateException("unknown passive channel " + effect.channel());
		}
	}

	private static String passivePath(CharacterActions.Passive passive, String channel) {
		return switch (passive.id() + "/" + channel) {
			case "swift_wind/movement_speed_percent" -> "passive/swift_wind";
			case "stone_guard/max_health_flat" -> "passive/stone_guard_health";
			case "stone_guard/armor_flat" -> "passive/stone_guard_armor";
			default -> "passive/" + passive.id() + "/" + channel;
		};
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

		remove(player, Attributes.MAX_HEALTH, "stat/vit");
		remove(player, Attributes.MAX_HEALTH, "talent/health");
		remove(player, Attributes.MAX_HEALTH, "gear/health");
		remove(player, Attributes.ARMOR, "stat/vit");
		remove(player, Attributes.ATTACK_DAMAGE, "stat/str");
		remove(player, Attributes.ATTACK_SPEED, "stat/dex");
		remove(player, Attributes.MOVEMENT_SPEED, "stat/agi");
		remove(player, Attributes.MOVEMENT_SPEED, "talent/movement_speed");
		remove(player, Attributes.MOVEMENT_SPEED, "set/movement_speed");
		remove(player, Attributes.ATTACK_DAMAGE, "talent/melee_damage");
		remove(player, Attributes.ATTACK_SPEED, "talent/attack_speed");

		double maxHealth = dev.g2xmc.stats.StatMath.channel(stats,
				dev.g2xmc.stats.StatChannel.MAX_HEALTH_FLAT)
				+ dev.g2xmc.talent.TalentModifiers.equippedValue(player, state, dev.g2xmc.stats.StatChannel.MAX_HEALTH_FLAT);
		add(player, Attributes.MAX_HEALTH, "talent/health",
				dev.g2xmc.talent.TalentModifiers.equippedValue(player, state, dev.g2xmc.stats.StatChannel.MAX_HEALTH_PERCENT),
				AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		add(player, Attributes.MAX_HEALTH, "gear/health",
				dev.g2xmc.equipment.GearChannelMath.healthMultiplier(
						dev.g2xmc.equipment.GearBonus.value(player,
								dev.g2xmc.equipment.GearChannelMath.HEALTH)) - 1.0,
				AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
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
				dev.g2xmc.talent.TalentModifiers.equippedValue(player, state,
						dev.g2xmc.stats.StatChannel.MOVEMENT_SPEED_PERCENT),
				AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		add(player, Attributes.ATTACK_DAMAGE, "talent/melee_damage",
				dev.g2xmc.talent.TalentModifiers.equippedValue(player, state,
						dev.g2xmc.stats.StatChannel.MELEE_DAMAGE_PERCENT),
				AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		add(player, Attributes.ATTACK_SPEED, "talent/attack_speed",
				dev.g2xmc.talent.TalentModifiers.equippedValue(player, state,
						dev.g2xmc.stats.StatChannel.ATTACK_SPEED_PERCENT),
				AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

		applyAimSpeed(player, dev.g2xmc.combat.AimState.isAiming(player));

		// Keep health inside the new maximum after a max-health change.
		if (player.getHealth() > player.getMaxHealth()) {
			player.setHealth(player.getMaxHealth());
		}
	}

	public static void applyAimSpeed(ServerPlayer player, boolean aiming) {
		remove(player, Attributes.MOVEMENT_SPEED, "talent/aim_speed");
		if (aiming) {
			add(player, Attributes.MOVEMENT_SPEED, "talent/aim_speed",
					dev.g2xmc.talent.TalentModifiers.effect(player, "s01_movement_speed_aim_gain%"),
					AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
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
