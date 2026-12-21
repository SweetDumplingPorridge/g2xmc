package dev.g2xmc.skill;

import dev.g2xmc.character.Characters;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.minecraft.server.level.ServerPlayer;

/**
 * Skill point spending. An active action unlocks once; an ultimate upgrades
 * through three tiers. Every purchased level costs the action's declared skill
 * points, and the paid ledger accumulates the total so refunds return exactly
 * what was spent.
 */
public final class SkillProgression {
	public static final int ACTIVE_MAX_LEVEL = 1;
	public static final int ULTIMATE_MAX_LEVEL = 3;

	public enum Result {
		UNLOCKED,
		UNKNOWN_SKILL,
		NOT_OWNER,
		ALREADY_UNLOCKED,
		MAX_LEVEL,
		NO_POINTS
	}

	// Previous actions were all single purchases at one point before the paid ledger.
	private static final java.util.Set<String> RETIRED = java.util.Set.of(
			"wind_dash", "wind_blade", "aya_hammer", "iron_wall", "shield_bash",
			"mc_nue_step", "mc_nue_burst", "mc_res_bolt", "mc_res_barrier",
			"mc_ten_quickdraw", "mc_ten_keystone", "mc_yuk_snowfall", "mc_yuk_veil");

	/** Join migration leaves unknown actions and newer or quarantined saves untouched. */
	public static void refundRetired(PlayerProfile profile) {
		if (profile.foreign() || profile.quarantined()) {
			return;
		}
		for (var state : profile.characters.values()) {
			for (String id : RETIRED) {
				if (state.skillLevel(id) > 0) {
					int refund = Math.max(1, state.paid.getOrDefault(id, 0));
					state.skillPoints = Math.addExact(state.skillPoints, refund);
					state.skills.remove(id);
					state.paid.remove(id);
				}
			}
		}
	}

	private SkillProgression() {
	}

	/** Highest purchasable level for an action id. */
	public static int maxLevel(String skillId) {
		var definition = Skills.definition(skillId);
		return definition == null ? 0 : definition.maxLevel();
	}

	/** Point cost of one level, never below one. */
	public static int levelCost(String skillId) {
		var definition = Skills.definition(skillId);
		return definition == null ? 1 : Math.max(1, definition.skillPointCost());
	}

	public static boolean isUnlocked(ServerPlayer player, String skillId) {
		return level(player, skillId) > 0;
	}

	public static int level(ServerPlayer player, String skillId) {
		var profile = Profiles.get(player);
		var def = Skills.of(skillId);
		if (def == null || !def.owner().equals(profile.active)) {
			return 0;
		}
		return Math.clamp(profile.current().skillLevel(skillId), 0, maxLevel(skillId));
	}

	public static Result unlock(ServerPlayer player, String skillId) {
		Skills.Def def = Skills.of(skillId);
		if (def == null) {
			return Result.UNKNOWN_SKILL;
		}
		PlayerProfile profile = Profiles.get(player);
		Characters.Def character = Characters.of(profile.active);
		if (!character.id().equals(def.owner()) || !character.skills().contains(skillId)) {
			return Result.NOT_OWNER;
		}
		var state = profile.current();
		int level = level(player, skillId);
		int maxLevel = maxLevel(skillId);
		if (level >= maxLevel) {
			return maxLevel == ACTIVE_MAX_LEVEL ? Result.ALREADY_UNLOCKED : Result.MAX_LEVEL;
		}
		// The declared cost is what is charged for every level, and the ledger
		// records the running total that CharacterSwitch#spentSkillPoints and
		// RespecStation refund.
		int cost = levelCost(skillId);
		if (state.skillPoints < cost) {
			return Result.NO_POINTS;
		}
		int previous = level == 0 ? 0 : state.paid.getOrDefault(skillId, 0);
		if (previous <= 0) {
			previous = level * cost;
		}
		int total = Math.addExact(previous, cost);
		state.skillPoints -= cost;
		state.skills.put(skillId, level + 1);
		state.paid.put(skillId, total);
		// Spending a skill point changes what the talent screen displays; publish
		// here so both client snapshots stay in step without waiting for a relog.
		dev.g2xmc.player.Progression.publish(player);
		return Result.UNLOCKED;
	}
}
