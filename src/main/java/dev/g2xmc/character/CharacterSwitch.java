package dev.g2xmc.character;

import java.util.Map;

import dev.g2xmc.combat.CombatState;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.SkillDefinition;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Server-authoritative character switching.
 *
 * <p>Implements the transaction in {@code 逻辑实现文档-v0.1.md} §5.1:
 * validate, remove the old passive, reset the target character's skill levels
 * <em>and refund the points already spent on them</em>, apply the new passive and
 * stats, then resync the client.
 *
 * <p>The refund matters: without it every switch silently burns skill points,
 * which is exactly the "换角色会亏点" failure the design calls out. Refunding is
 * computed from the recorded levels, not from a separate counter, so it stays
 * correct for saves written before this code existed.
 */
public final class CharacterSwitch {
	public enum Result {
		SWITCHED,
		UNKNOWN_CHARACTER,
		ALREADY_ACTIVE,
		IN_COMBAT
	}

	private CharacterSwitch() {
	}

	/** Points originally spent to reach the recorded skill levels. */
	public static int spentSkillPoints(Map<String, Integer> skills) {
		int total = 0;
		for (Map.Entry<String, Integer> entry : skills.entrySet()) {
			int level = entry.getValue() == null ? 0 : entry.getValue();
			if (level <= 0) {
				continue;
			}
			SkillDefinition def = GameplayData.skill(entry.getKey());
			// A skill costs its declared point cost once, at unlock; levels stay 1.
			total += def == null ? 0 : Math.max(1, def.skillPointCost());
		}
		return total;
	}

	/**
	 * Switches the active character.
	 *
	 * @param allowInCombat {@code false} for the normal path (design: 战斗中禁止切换);
	 *                      tests and admin commands may pass {@code true}
	 */
	public static Result switchTo(ServerPlayer player, String targetId, boolean allowInCombat) {
		if (!Characters.exists(targetId)) {
			return Result.UNKNOWN_CHARACTER;
		}
		PlayerProfile profile = Profiles.get(player);
		if (targetId.equals(profile.active)) {
			return Result.ALREADY_ACTIVE;
		}
		if (!allowInCombat && CombatState.isActive(player.getUUID())) {
			return Result.IN_COMBAT;
		}

		// Refund the target character's spent skill points before switching, so a
		// player who switches away and back does not lose them. Levels are reset
		// because the design treats skill levels as belonging to an active build.
		CharacterState target = profile.of(targetId);
		int refund = spentSkillPoints(Map.copyOf(target.skills));
		if (refund > 0) {
			target.skillPoints += refund;
			target.skills.clear();
		}

		profile.active = targetId;
		profile.ensureDefaults();

		Characters.applyPassive(player);
		Characters.applyStats(player);
		dev.g2xmc.net.ProfileSync.send(player);
		dev.g2xmc.net.CombatSyncPayload.send(player);
		// Talent levels are per character, so the screen must be refreshed too.
		dev.g2xmc.net.TalentSyncPayload.send(player);

		player.sendOverlayMessage(Component.literal("切换角色：" + Characters.of(targetId).display()
				+ (refund > 0 ? "（退回技能点 " + refund + "）" : "")));
		return Result.SWITCHED;
	}
}
