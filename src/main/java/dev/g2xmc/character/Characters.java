package dev.g2xmc.character;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.g2xmc.G2xmc;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Playable characters of the slice. Two of the six original characters are
 * implemented; adding the rest only needs another entry here plus skill data.
 */
public final class Characters {
	public record Def(String id, String display, String passive, List<String> skills) {
	}

	private static final Map<String, Def> ALL = new LinkedHashMap<>();

	static {
		// Skill groups come from skills.json so the catalogue and the character
		// definition cannot drift apart (see GameplayData.loadCharacterSkills).
		ALL.put("aya", new Def("aya", "射命丸文", "swift_wind", GameplayData.skillsOf("aya")));
		ALL.put("mmj", new Def("mmj", "犬走椛", "stone_guard", GameplayData.skillsOf("mmj")));
	}

	private Characters() {
	}

	public static Set<String> ids() {
		return ALL.keySet();
	}

	public static Def of(String id) {
		return ALL.getOrDefault(id, ALL.get("aya"));
	}

	public static boolean exists(String id) {
		return ALL.containsKey(id);
	}

	/** Applies the active character's passive, replacing any previous one. */
	public static void applyPassive(ServerPlayer player) {
		PlayerProfile profile = Profiles.get(player);
		String active = profile.active;

		remove(player, Attributes.MOVEMENT_SPEED, "passive/swift_wind");
		remove(player, Attributes.MAX_HEALTH, "passive/stone_guard_health");
		remove(player, Attributes.ARMOR, "passive/stone_guard_armor");

		if ("aya".equals(active)) {
			add(player, Attributes.MOVEMENT_SPEED, "passive/swift_wind", 0.10,
					AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		} else if ("mmj".equals(active)) {
			add(player, Attributes.MAX_HEALTH, "passive/stone_guard_health", 4.0,
					AttributeModifier.Operation.ADD_VALUE);
			add(player, Attributes.ARMOR, "passive/stone_guard_armor", 2.0,
					AttributeModifier.Operation.ADD_VALUE);
		}

		// Keep health sane after the max-health change.
		if (player.getHealth() > player.getMaxHealth()) {
			player.setHealth(player.getMaxHealth());
		}
	}

	/** Applies the six-stat bonuses earned through state points. */
	public static void applyStats(ServerPlayer player) {
		PlayerProfile profile = Profiles.get(player);
		var state = profile.current();

		remove(player, Attributes.MAX_HEALTH, "stat/vit");
		remove(player, Attributes.ATTACK_DAMAGE, "stat/str");
		remove(player, Attributes.MOVEMENT_SPEED, "stat/agi");

		add(player, Attributes.MAX_HEALTH, "stat/vit", state.stat("vit") * 2.0,
				AttributeModifier.Operation.ADD_VALUE);
		add(player, Attributes.ATTACK_DAMAGE, "stat/str", state.stat("str") * 0.5,
				AttributeModifier.Operation.ADD_VALUE);
		add(player, Attributes.MOVEMENT_SPEED, "stat/agi", state.stat("agi") * 0.005,
				AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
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
