package dev.g2xmc.player;

import java.util.Set;

import dev.g2xmc.character.CharacterSwitch;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.combat.Downed;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.net.GrowthActionPayload;
import dev.g2xmc.net.ProfileSync;
import dev.g2xmc.skill.SkillProgression;
import dev.g2xmc.skill.Skills;
import net.minecraft.server.level.ServerPlayer;

/**
 * Server-authoritative growth transactions for the K screen.
 *
 * <p>Every request repeats the client-side checks: the player is alive, not a
 * spectator and not downed, combat is inactive, the profile snapshot version and
 * active character match what the screen rendered, and the point/skill rules
 * allow the change. Character switches reuse {@link CharacterSwitch} and skill
 * unlocks reuse {@link SkillProgression}, including its existing billing and
 * publish; those paths already publish exactly once.
 */
public final class GrowthActions {
	private static final Set<String> STAT_KEYS = Set.of("str", "vit", "dex", "agi", "int", "pow");

	public enum Result {
		APPLIED,
		STALE_VERSION,
		IN_COMBAT,
		UNAVAILABLE,
		INVALID_ACTION,
		INVALID_TARGET,
		NOT_OWNER,
		NO_POINTS,
		LIMIT_REACHED,
		ALREADY_ACTIVE,
		NO_SPACE
	}

	private GrowthActions() {
	}

	public static Result handle(ServerPlayer player, GrowthActionPayload payload) {
		if (player == null || payload == null || !payload.hasValidFormat()) {
			return Result.INVALID_ACTION;
		}
		if (!player.isAlive() || player.isSpectator() || Downed.isDowned(player)) {
			return Result.UNAVAILABLE;
		}
		if (CombatState.isActive(player.getUUID())) {
			return Result.IN_COMBAT;
		}
		PlayerProfile profile = Profiles.get(player);
		if (payload.version() != ProfileSync.version(player)
				|| !profile.active.equals(payload.active())) {
			// The request was built from an older view; send the current snapshot so
			// the screen can rebuild its points, limits and version.
			ProfileSync.send(player);
			return Result.STALE_VERSION;
		}
		return switch (payload.action()) {
			case GrowthActionPayload.CHARACTER -> switchCharacter(player, payload.target());
			case GrowthActionPayload.STAT -> spendStat(player, profile, payload.target());
			case GrowthActionPayload.SKILL -> unlockSkill(player, payload.target());
			default -> Result.INVALID_ACTION;
		};
	}

	private static Result switchCharacter(ServerPlayer player, String target) {
		if (!MemberSwitchDebug.enabled(player)
				&& !dev.g2xmc.world.camp.MemberStationMenu.validSession(player)) {
			return Result.UNAVAILABLE;
		}
		CharacterSwitch.Result result = CharacterSwitch.switchTo(player, target, false);
		return switch (result) {
			case SWITCHED -> Result.APPLIED;
			case UNKNOWN_CHARACTER -> Result.INVALID_TARGET;
			case ALREADY_ACTIVE -> Result.ALREADY_ACTIVE;
			case IN_COMBAT -> Result.IN_COMBAT;
			case SIDEARM_NO_SPACE -> Result.NO_SPACE;
		};
	}

	private static Result spendStat(ServerPlayer player, PlayerProfile profile, String target) {
		if (!STAT_KEYS.contains(target)) {
			return Result.INVALID_TARGET;
		}
		CharacterState state = profile.current();
		if (state.statePoints <= 0) {
			return Result.NO_POINTS;
		}
		if (state.stat(target) >= GameplayData.statCaps().perStat()) {
			return Result.LIMIT_REACHED;
		}
		state.statePoints -= 1;
		state.stats.merge(target, 1, Integer::sum);
		Progression.publish(player);
		return Result.APPLIED;
	}

	private static Result unlockSkill(ServerPlayer player, String target) {
		if (Skills.of(target) == null) {
			return Result.INVALID_TARGET;
		}
		SkillProgression.Result result = SkillProgression.unlock(player, target);
		return switch (result) {
			case UNLOCKED -> Result.APPLIED;
			case UNKNOWN_SKILL -> Result.INVALID_TARGET;
			case NOT_OWNER -> Result.NOT_OWNER;
			case ALREADY_UNLOCKED, MAX_LEVEL -> Result.LIMIT_REACHED;
			case NO_POINTS -> Result.NO_POINTS;
		};
	}
}
