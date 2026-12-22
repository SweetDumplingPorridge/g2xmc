package dev.g2xmc.character;

import java.util.Map;

import dev.g2xmc.combat.CombatState;
import dev.g2xmc.combat.ExclusiveSidearms;
import dev.g2xmc.combat.GunItem;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.data.CharacterDefinition;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.SkillDefinition;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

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
		/**
		 * The shared weapon rack holds a sidearm the target character may not carry,
		 * and there was no room in the inventory to hand it back. Nothing was moved
		 * and nothing was refunded.
		 */
		SIDEARM_NO_SPACE
	}

	/** Outcome of {@link #normalizeSidearm}. */
	public enum NormalizeResult {
		NOTHING_TO_DO,
		RETURNED,
		/** An exclusive sidearm was taken off the rack into its persistent slot. */
		STOWED,
		/** An exclusive sidearm was granted or restored into the sidearm slot. */
		GRANTED,
		/** Illegal for the active character, but the inventory could not take it. */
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
	 * spent one point regardless of the declared cost). A save written before the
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
			if (recorded != null && recorded > 0) {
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
	 * <p>The weapon rack is account-shared but the sidearm whitelist is per
	 * character (plan v5 §4.7), so a switch can turn a legal loadout into an
	 * illegal one — aya may carry the camera, ten may carry the revolver, and those
	 * sets do not overlap. The rack is re-validated here with the same rule the
	 * assign path uses: if the equipped sidearm is not allowed for the target, it
	 * goes back to the inventory (components and magazine intact). If the inventory
	 * has no room it is <em>not</em> dropped: the switch is refused and the player
	 * is told why, which keeps items and points exactly where they were.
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
		// Validation before any state change: a refused switch must not refund
		// points or recompute stats (the refund below clears the target's skills).
		// Exclusive sidearms are parked in their owner's persistent slot (never
		// dropped or put in the inventory); another character's gun is returned
		// whole, and a full inventory refuses the switch atomically.
		ExclusiveSidearms.Plan sidearmPlan = ExclusiveSidearms.plan(
				ExclusiveSidearms.state(player),
				profile.loadout.get(WeaponLoadout.SIDEARM),
				targetId);
		if (!ExclusiveSidearms.apply(player, profile, sidearmPlan, true)) {
			return Result.SIDEARM_NO_SPACE;
		}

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
	 * Makes a loaded weapon rack legal again and supplies the active character's
	 * locked sidearm.
	 *
	 * <p>A stale exclusive sidearm is parked under its owner in the persistent
	 * attachment (never returned to the inventory); an incompatible normal gun is
	 * returned whole. On first join or load, Aya/Ten with an empty slot receive
	 * their parked gun back or a fresh one if none was parked yet. This runs at
	 * join and lazily on a refused shot (see {@code WeaponSlots}).
	 *
	 * <p>Quiet on failure: {@code NO_SPACE} is reported by the caller, because the
	 * fire path calls this repeatedly and must not spam chat.
	 *
	 * @return {@code RETURNED} when an incompatible player gun moved to the
	 *         inventory, {@code STOWED} when an exclusive gun was parked or
	 *         replaced, {@code GRANTED} when the exclusive sidearm was granted or
	 *         restored, {@code NO_SPACE} when a gun is illegal but had nowhere to
	 *         go (nothing changed), {@code NOTHING_TO_DO} otherwise
	 */
	public static NormalizeResult normalizeSidearm(ServerPlayer player) {
		PlayerProfile profile = Profiles.get(player);
		ExclusiveSidearms.State beforeState = ExclusiveSidearms.state(player);
		ItemStack beforeSidearm = profile.loadout.get(WeaponLoadout.SIDEARM);
		ExclusiveSidearms.Plan plan = ExclusiveSidearms.plan(beforeState, beforeSidearm, profile.active);
		if (!plan.returnsToInventory() && !plan.changed(beforeState, beforeSidearm)) {
			return NormalizeResult.NOTHING_TO_DO;
		}
		if (!ExclusiveSidearms.apply(player, profile, plan, true)) {
			return NormalizeResult.NO_SPACE;
		}
		dev.g2xmc.net.CombatSyncPayload.send(player);
		if (plan.returnsToInventory()) {
			return NormalizeResult.RETURNED;
		}
		String beforeOwner = ExclusiveSidearms.ownerOf(beforeSidearm);
		if (beforeOwner != null && !beforeOwner.equals(ExclusiveSidearms.ownerOf(plan.sidearm()))) {
			return NormalizeResult.STOWED;
		}
		return NormalizeResult.GRANTED;
	}

	/**
	 * True when {@code stack} is empty or a sidearm the given character may carry.
	 */
	public static boolean sidearmCompatible(String characterId, ItemStack stack) {
		if (stack.isEmpty()) {
			return true;
		}
		if (!(stack.getItem() instanceof GunItem gun)) {
			// The sidearm slot only accepts guns (WeaponSlots.refusalReason), so a
			// non-gun here is already illegal and must be moved out too.
			return false;
		}
		CharacterDefinition def = GameplayData.character(characterId);
		return def != null && def.sidearm().contains(gun.definition().id());
	}


}
