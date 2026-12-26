package dev.g2xmc.skill;

import dev.g2xmc.character.Characters;
import dev.g2xmc.data.SkillDefinition;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.minecraft.server.level.ServerPlayer;

/**
 * Skill point spending. An active action unlocks once; an ultimate upgrades
 * through three paid talent thresholds after a camp visit. Only debug purchases
 * before that visit use the paid ledger. Automatic unlocks always record zero.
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
		NO_POINTS,
		CAMP_AUTO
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

	public static int automaticLevel(dev.g2xmc.talent.TalentAllocation points, SkillDefinition def) {
		if (def == null) {
			return 0;
		}
		if (def.maxLevel() == ACTIVE_MAX_LEVEL) return ACTIVE_MAX_LEVEL;
		int rank = 0;
		while (rank < def.maxLevel() && points.progress(rank + 1) >= tierPoints(rank + 1)) rank++;
		return rank;
	}

	public static int tierPoints(int rank) {
		return 3 * rank * dev.g2xmc.talent.TalentAllocation.ROW_CAP;
	}

	public static void syncCampSkills(PlayerProfile profile) {
		if (profile == null || !profile.campVisited) {
			return;
		}
		for (String characterId : Characters.ids()) {
			CharacterState state = profile.of(characterId);
			var points = new dev.g2xmc.talent.TalentAllocation(state.talents);
			for (String skillId : Characters.of(characterId).skills()) {
				SkillDefinition def = Skills.definition(skillId);
				int level = automaticLevel(points, def);
				if (level > 0) {
					state.skills.put(skillId, level);
					state.paid.put(skillId, 0);
				} else {
					state.skills.remove(skillId);
					state.paid.remove(skillId);
				}
			}
		}
	}

	public static boolean grantCampVisit(ServerPlayer player) {
		PlayerProfile profile = Profiles.get(player);
		if (profile.campVisited) {
			return false;
		}
		profile.campVisited = true;
		syncCampSkills(profile);
		return true;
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
		if (profile.campVisited) {
			return Result.CAMP_AUTO;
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
