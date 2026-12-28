package dev.g2xmc.character;

import java.util.Map;

import dev.g2xmc.combat.ArmoryService;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.combat.ExclusiveSidearms;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.data.CharacterDefinition;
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
		IN_COMBAT,
		BUSY,
		/**
		 * Kept for caller compatibility. Guns now return to the armory rather
		 * than the inventory, so a switch no longer fails for inventory space.
		 */
		SIDEARM_NO_SPACE
	}

	/** Outcome of {@link #normalizeSidearm}. */
	public enum NormalizeResult {
		NOTHING_TO_DO,
		/** An incompatible normal gun was moved back to the armory. */
		RETURNED,
		/** An exclusive sidearm was stowed back into the armory. */
		STOWED,
		/** An exclusive sidearm was granted or restored into the sidearm slot. */
		GRANTED,
		/** Kept for caller compatibility; the armory needs no inventory space. */
		NO_SPACE
	}

	private CharacterSwitch() {
	}

	/**
	 * Points originally spent to reach the recorded skill levels.
	 *
	 * <p>Reads the per-skill ledger ({@link CharacterState#paid}) rather than the
	 * definition table: the old implementation refunded
	 * {@code max(1, skillPointCost)} from the <em>current</em> data, so a retune
	 * would pay back a different amount than was spent, and any skill whose
	 * declared cost exceeded 1 would have minted points on every switch (unlock
	 * spent one point regardless of the declared cost). Zero marks an automatic unlock. A save written before the
	 * ledger existed has no entry for a skill, which falls back to the table value
	 * — the historical behaviour, so old saves refund exactly what they used to.
	 */
	public static int spentSkillPoints(Map<String, Integer> skills, Map<String, Integer> paid) {
		int total = 0;
		for (Map.Entry<String, Integer> entry : skills.entrySet()) {
			int level = entry.getValue() == null ? 0 : entry.getValue();
			if (level <= 0) {
				continue;
			}
			Integer recorded = paid.get(entry.getKey());
			if (recorded != null && recorded >= 0) {
				total += recorded;
				continue;
			}
			SkillDefinition def = dev.g2xmc.skill.Skills.definition(entry.getKey());
			// Without a ledger, refund only tiers that could actually be purchased.
			total += def == null ? 0 : Math.min(level, def.maxLevel()) * Math.max(1, def.skillPointCost());
		}
		return total;
	}

	/**
	 * Switches the active character.
	 *
	 * <p>All validation happens before any state change. Once the target is
	 * valid, {@link ArmoryService#normalize} stows/regrants/equips the personal
	 * guns for the target, then this method performs the skill refund and
	 * character-state swap. A refused switch never reaches normalization.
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

		if ((player.containerMenu != player.inventoryMenu
				&& !(player.containerMenu instanceof dev.g2xmc.world.camp.MemberStationMenu))
				|| !player.containerMenu.getCarried().isEmpty() || !player.inventoryMenu.getCraftSlots().isEmpty()) {
			return Result.BUSY;
		}
		dev.g2xmc.entity.FieldCompanion.recall(player);
		dev.g2xmc.player.CharacterInventory.switchTo(player, profile, targetId);

		// Refund the target character's spent skill points before switching, so a
		// player who switches away and back does not lose them. Levels are reset
		// because the design treats skill levels as belonging to an active build.
		CharacterState target = profile.of(targetId);
		int refund = spentSkillPoints(Map.copyOf(target.skills), Map.copyOf(target.paid));
		if (refund > 0) {
			target.skillPoints += refund;
		}
		if (!target.skills.isEmpty() || !target.paid.isEmpty()) {
			target.skills.clear();
			// The ledger must be cleared with the levels it describes: keeping it
			// would let a later unlock of the same skill refund the old price too.
			target.paid.clear();
		}

		dev.g2xmc.skill.KitRuntime.clear(player);
		// An administrative in-combat switch must not carry the old aiming modifier.
		dev.g2xmc.combat.AimState.clear(player);
		profile.active = targetId;
		profile.ensureDefaults();
		dev.g2xmc.workstation.Induction.deliverKit(player);

		Characters.applyPassive(player);
		dev.g2xmc.skill.SkillExecutor.syncCooldowns(player);
		// Progression publish: normalises the target's talent save (layer-11 auto
		// node), applies attributes and refreshes both snapshots in one step.
		dev.g2xmc.player.Progression.publish(player);
		dev.g2xmc.net.CombatSyncPayload.send(player);

		player.sendOverlayMessage(Component.literal("切换角色：" + Characters.of(targetId).display()
				+ (refund > 0 ? "（退回技能点 " + refund + "）" : "")));
		return Result.SWITCHED;
	}

	/**
	 * Login/load repair for the active character's sidearm.
	 *
	 * <p>The armory owns every gun instance now. This delegates to
	 * {@link ArmoryService#normalize} with {@code switched=false}, which repairs
	 * exclusive sidearms without triggering the switch-only light-pistol grant.
	 * The return value is derived from the before/after sidearm for callers that
	 * still report a result; no inventory space is ever required.
	 */
	public static NormalizeResult normalizeSidearm(ServerPlayer player) {
		PlayerProfile profile = Profiles.get(player);
		GunState before = profile.loadout.get(WeaponLoadout.SIDEARM);
		ArmoryService.normalize(player, profile.active, false);
		GunState after = Profiles.get(player).loadout.get(WeaponLoadout.SIDEARM);
		NormalizeResult result = classify(before, after);
		if (result != NormalizeResult.NOTHING_TO_DO) {
			dev.g2xmc.net.CombatSyncPayload.send(player);
		}
		return result;
	}

	private static NormalizeResult classify(GunState before, GunState after) {
		boolean beforeEmpty = before == null || before.isEmpty();
		boolean afterEmpty = after == null || after.isEmpty();
		if (beforeEmpty && afterEmpty) {
			return NormalizeResult.NOTHING_TO_DO;
		}
		if (!beforeEmpty && !afterEmpty && before.id().equals(after.id())) {
			return NormalizeResult.NOTHING_TO_DO;
		}
		if (beforeEmpty) {
			return NormalizeResult.GRANTED;
		}
		if (afterEmpty || ExclusiveSidearms.isExclusive(before)) {
			return NormalizeResult.STOWED;
		}
		return NormalizeResult.RETURNED;
	}

	/**
	 * True when {@code gun} is empty or a sidearm the given character may carry.
	 * Non-gun items no longer enter this check: the melee slot remains a plain
	 * {@code ItemStack} and is handled by {@code WeaponSlots}.
	 */
	public static boolean sidearmCompatible(String characterId, GunState gun) {
		if (gun == null || gun.isEmpty()) {
			return true;
		}
		CharacterDefinition def = GameplayData.character(characterId);
		return def != null && gun.definition() != null && def.sidearm().contains(gun.model());
	}
}
