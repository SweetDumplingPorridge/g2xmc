package dev.g2xmc.skill;

import dev.g2xmc.character.Characters;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.minecraft.server.level.ServerPlayer;

/**
 * Skill point spending. Skills start locked; one point unlocks a character's
 * skill permanently for that character.
 */
public final class SkillProgression {
	public enum Result {
		UNLOCKED,
		UNKNOWN_SKILL,
		NOT_OWNER,
		ALREADY_UNLOCKED,
		NO_POINTS
	}

	private SkillProgression() {
	}

	public static boolean isUnlocked(ServerPlayer player, String skillId) {
		return Profiles.get(player).current().skillLevel(skillId) > 0;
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
		CharacterStateView state = new CharacterStateView(profile);
		if (state.skillLevel(skillId) > 0) {
			return Result.ALREADY_UNLOCKED;
		}
		// The declared cost is what is charged, and it is what the ledger records.
		// The old code always spent one point while the refund path read the table,
		// so a skill costing more than one point would have paid back more than it
		// cost (see CharacterSwitch#spentSkillPoints).
		int cost = Math.max(1, dev.g2xmc.data.GameplayData.skill(skillId).skillPointCost());
		if (state.skillPoints() < cost) {
			return Result.NO_POINTS;
		}
		state.spendPoints(cost);
		state.unlock(skillId);
		state.recordPaid(skillId, cost);
		// Unlocking spends a skill point, which the talent screen also displays.
		// Publishing here keeps both snapshots in step instead of leaving the screen
		// one point ahead until the next relog.
		dev.g2xmc.player.Progression.publish(player);
		return Result.UNLOCKED;
	}

	/** Thin alias so the command layer and tests do not touch profile internals. */
	private record CharacterStateView(PlayerProfile profile) {
		int skillLevel(String id) {
			return profile.current().skillLevel(id);
		}

		int skillPoints() {
			return profile.current().skillPoints;
		}

		void spendPoints(int amount) {
			profile.current().skillPoints -= amount;
		}

		void unlock(String id) {
			profile.current().skills.put(id, 1);
		}

		void recordPaid(String id, int amount) {
			profile.current().paid.put(id, amount);
		}
	}
}
