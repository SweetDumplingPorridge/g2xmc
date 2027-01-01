package dev.g2xmc.combat;

import java.util.List;

import dev.g2xmc.attachment.WeaponAttachments;
import dev.g2xmc.data.CharacterDefinition;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.net.CombatSyncPayload;
import dev.g2xmc.net.MotionCuePayload;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Server-authoritative combat-mode weapon module.
 *
 * <p>Weapon slots live in the player profile ({@link WeaponLoadout}). Slots 0–2
 * reference a {@link GunState} from the armory, slot 2 is the fixed sidearm and
 * slot 3 still holds the melee {@link ItemStack}. Firing and reloading run
 * directly against the referenced gun, so the active weapon never occupies a
 * hand or a hotbar slot.
 *
 * <p>All state changes happen here on the logical server. The client only sends
 * "toggle combat", "fire slot N", "reload slot N", "aim", "select slot N",
 * "cycle", "holster" and "melee".
 */
public final class WeaponSlots {
	public static final int SIZE = WeaponLoadout.SIZE;

	private WeaponSlots() {
	}

	/** Turns combat mode on/off and tells the client the new state. */
	public static boolean toggleCombat(ServerPlayer player) {
		boolean next = !CombatState.isActive(player.getUUID());
		setCombat(player, next);
		return CombatState.isActive(player.getUUID());
	}

	/**
	 * Turns combat mode on or off.
	 *
	 * <p>Repeating the current state is a no-op: before this check, a second
	 * "enter combat" request re-snapshotted hunger and refilled the shield, plate
	 * and stamina pools, which is a free heal a client could ask for at will.
	 *
	 * <p>Leaving goes through {@link CombatLifecycle#exit} — the single exit path
	 * shared with disconnect and respawn — so no exit can forget a table or an
	 * entity modifier.
	 */
	public static boolean setCombat(ServerPlayer player, boolean active) {
		boolean wasActive = CombatState.isActive(player.getUUID());
		if (wasActive == active) {
			// Still answer the client so a stale HUD can resynchronise.
			CombatSyncPayload.send(player);
			return true;
		}
		if (player.isPassenger()) {
			CombatSyncPayload.send(player);
			player.sendOverlayMessage(Component.literal("请先下坐骑"));
			return false;
		}
		// Owner ruling (D83): a downed player cannot leave combat manually. Refuse
		// before any state change so the downed timer/restrictions stay intact and
		// no death screen is produced. Disconnect/respawn use CombatLifecycle directly.
		if (!active && Downed.isDowned(player)) {
			CombatSyncPayload.send(player);
			player.sendOverlayMessage(Component.literal("倒地中无法退出战斗"));
			return false;
		}
		if (active) {
			CombatState.set(player.getUUID(), true);
			CombatSession.enter(player);
			CombatInteractionLock.enforceNoVanillaMenu(player);
			// fresh=false: a re-entry inside the cooldown keeps the consumed bars
			// (security audit SEC-02). See CombatResources#refill(player, boolean).
			CombatResources.refill(player, false);
			G2Armor.refill(player, false);
			// Equip plays the draw animation without delaying the first shot.
			int first = firstOccupied(loadout(player));
			if (first >= 0) {
				WeaponSwap.equip(player, first);
				WeaponAimState.tick(player);
			}
		} else {
			CombatLifecycle.exit(player, CombatLifecycle.Reason.MANUAL);
		}
		CombatSyncPayload.send(player);
		player.sendOverlayMessage(Component.literal(active ? "进入战斗模式" : "退出战斗模式"));
		return CombatState.isActive(player.getUUID()) == active;
	}

	public static WeaponLoadout loadout(ServerPlayer player) {
		return Profiles.get(player).loadout;
	}

	public static int firstOccupied(WeaponLoadout loadout) {
		for (int slot = 0; slot < SIZE; slot++) {
			if (loadout.occupied(slot)) {
				return slot;
			}
		}
		return -1;
	}

	/**
	 * Why a gun cannot go into {@code slot}, or {@code null} when it can.
	 *
	 * <p>Kept entity-free apart from the gun state so the rule is stated in one
	 * place and every entry point (debug assign, armory actions, commands) reports
	 * the same reason.
	 */
	public static String refusal(int slot, GunState gun, List<String> allowedSidearms) {
		if (slot < 0 || slot >= SIZE) {
			return "没有这个武器槽";
		}
		if (gun == null || gun.isEmpty()) {
			return null;
		}
		String weaponId = gun.model();
		if (ExclusiveSidearms.isExclusiveWeapon(weaponId)) {
			if (!allowedSidearms.contains(weaponId)) {
				return "该角色不能装备专属副武器";
			}
			if (slot != WeaponLoadout.SIDEARM) {
				return "专属副武器只能装备在副武器槽";
			}
		}
		return refusalReason(slot, true, weaponId, allowedSidearms);
	}

	/**
	 * Item-free form of the slot rules, so the slot rules are unit-testable
	 * without a game bootstrap.
	 *
	 * @param gun      whether the entry is a gun
	 * @param weaponId the weapon definition id, or empty for a non-gun
	 */
	public static String refusalReason(int slot, boolean gun, String weaponId, List<String> allowedSidearms) {
		if (slot < 0 || slot >= SIZE) {
			return "没有这个武器槽";
		}
		if (WeaponLoadout.isMain(slot)) {
			if (gun && ("camera".equals(weaponId) || "revolve".equals(weaponId))) return "专属副武器只能装备在副武器槽";
			return gun ? null : "主武器槽只能放枪械";
		}
		if (slot == WeaponLoadout.SIDEARM) {
			if (!gun) {
				return "副武器槽只能放枪械";
			}
			return allowedSidearms.contains(weaponId) ? null : "该角色的副武器不是该武器";
		}
		// melee
		return gun ? "近战槽只能放近战武器" : null;
	}

	/**
	 * Guards the sidearm slot against a rack that only a save could produce.
	 *
	 * @return {@code false} when the slot must not be used
	 */
	private static boolean sidearmAllowed(ServerPlayer player, int slot, GunState gun) {
		if (gun == null || gun.isEmpty()) {
			return false;
		}
		if (slot != WeaponLoadout.SIDEARM) {
			return ExclusiveSidearms.ownerOf(gun) == null;
		}
		CharacterDefinition def = GameplayData.character(Profiles.get(player).active);
		return def != null && def.sidearm().contains(gun.model());
	}

	/** The sidearm weapon ids this player's character may carry. */
	public static List<String> allowedSidearms(ServerPlayer player) {
		CharacterDefinition def = GameplayData.character(Profiles.get(player).active);
		return def == null ? List.of() : def.sidearm();
	}

	/**
	 * Debug entry: places a gun into a weapon slot.
	 *
	 * <p>Regular gameplay equips from the armory through the armory/storage
	 * actions; this method exists for debug commands and tests only. The loadout
	 * handles adding the instance, moving an already-carried reference and
	 * unloading displaced guns.
	 *
	 * @return {@code true} when the gun ended up in {@code slot}
	 */
	public static boolean assign(ServerPlayer player, int slot, GunState gun) {
		if (dev.g2xmc.skill.YukKit.restricted(player)) return false;
		if (gun == null || gun.isEmpty()) return false;
		if (slot < 0 || slot >= SIZE || slot == WeaponLoadout.MELEE) return false;
		PlayerProfile profile = Profiles.get(player);
		WeaponLoadout loadout = profile.loadout;
		GunState previous = loadout.get(slot);
		if (slot == WeaponLoadout.SIDEARM && ExclusiveSidearms.ownerOf(previous) != null) {
			player.sendOverlayMessage(Component.literal("专属副武器已锁定，不能卸下或替换"));
			return false;
		}
		String refusal = refusal(slot, gun, allowedSidearms(player));
		if (refusal != null) {
			player.sendOverlayMessage(Component.literal(refusal));
			return false;
		}
		WeaponLoadout next = loadout.equip(slot, gun);
		if (next == null || next.slotOf(gun.id()) != slot) {
			return false;
		}
		profile.loadout = next;
		CombatSyncPayload.send(player);
		return true;
	}

	/**
	 * Places a melee stack into the melee slot, returning the previous melee item
	 * to the inventory (or dropping it only when the inventory is full).
	 *
	 * @return {@code true} when the slot changed
	 */
	public static boolean assignMelee(ServerPlayer player, ItemStack stack) {
		if (dev.g2xmc.skill.YukKit.restricted(player)) return false;
		if (stack == null || stack.isEmpty()) return false;
		String refusal = refusalReason(WeaponLoadout.MELEE, false, "", allowedSidearms(player));
		if (refusal != null) {
			player.sendOverlayMessage(Component.literal(refusal));
			return false;
		}
		PlayerProfile profile = Profiles.get(player);
		ItemStack previous = profile.loadout.melee();
		profile.loadout = profile.loadout.withMelee(stack.copy());
		if (!previous.isEmpty()) {
			ItemStack returning = previous.copy();
			if (!player.getInventory().add(returning)) {
				player.drop(returning, false);
			}
		}
		CombatSyncPayload.send(player);
		return true;
	}

	/**
	 * Fires the weapon in a slot.
	 *
	 * <p>Guards, in order: combat mode, the slot is the active one and its draw is
	 * finished (plan v5 §4.7), the slot holds a gun, the player is not downed with
	 * a main weapon (a downed player may only use the sidearm), the fire-rate gate,
	 * and finally the shot itself.
	 */
	public static boolean fire(ServerPlayer player, int slot) {
		return fire(player, slot, 0);
	}

	static boolean fire(ServerPlayer player, int slot, int shoulder) {
		if (EmergencyTreatment.busy(player) || CombatEating.isEating(player)) return false;
		if (ActionGate.actionsLocked(player)) return false;
		if (!CombatState.isActive(player.getUUID())) {
			player.sendOverlayMessage(Component.literal("不在战斗模式"));
			return false;
		}
		WeaponLoadout loadout = loadout(player);
		GunState gun = loadout.get(slot);
		if (gun == null || gun.isEmpty()) {
			return false;
		}
		if (!sidearmAllowed(player, slot, gun)) {
			ArmoryService.normalize(player, Profiles.get(player).active, false);
			CombatSyncPayload.send(player);
			return false;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return false;
		}
		WeaponDefinition def = gun.definition();
		if (def == null) {
			return false;
		}
		long now = level.getGameTime();
		WeaponSwap.interruptShells(player, slot, gun);
		if (!WeaponSwap.canFire(player, slot)) {
			if (WeaponSwap.activeSlot(player) != slot) {
				player.sendOverlayMessage(Component.literal("该武器槽未选中"));
			} else {
				player.sendOverlayMessage(Component.literal(
						"切枪中 (" + WeaponSwap.remainingTicks(player) + " tick)"));
			}
			return false;
		}
		if (Downed.isDowned(player) && WeaponLoadout.isMain(slot)) {
			player.sendOverlayMessage(Component.literal("倒地中只能用副武器"));
			return false;
		}
		if (CombatResources.isStunned(player)) return false;
		if (dev.g2xmc.skill.AyaKit.photographing(player)) {
			// High-speed photography bypasses ordinary weapon fire and its animation cue.
			if (!dev.g2xmc.skill.AyaKit.camera(player, false, shoulder)) return false;
			MotionCuePayload.send(player, MotionCuePayload.HIGH_SPEED_PHOTO, 5);
			return true;
		}
		String weaponId = def.id();
		var effects = AttachmentEffects.resolve(player, weaponId, WeaponAttachments.of(gun));
		int cooldown = Math.max(1, (int)Math.round(def.mc().fireRateTicks() / effects.fireRateWithGear(player)));
		if (!FireRateGate.tryFire(player.getUUID(), now, slot, cooldown)) {
			return false;
		}
		// Replacement fire uses the selected weapon's cadence and recoil only.
		if (dev.g2xmc.skill.YukKit.shooting(player)) {
			if (!dev.g2xmc.skill.YukKit.fire(player, shoulder)) return false;
			Recoil.apply(player, effects.recoil(def.mc()));
			MotionCuePayload.send(player, MotionCuePayload.FIRE, cooldown);
			return true;
		}
		boolean fired = WeaponActions.shoot(level, player, gun, def, true, slot, shoulder);
		if (fired) {
			CombatSyncPayload.send(player);
			MotionCuePayload.send(player, MotionCuePayload.FIRE, cooldown);
		}
		return fired;
	}

	/** Reloads the weapon in a slot from that weapon's own reserve. */
	public static boolean reload(ServerPlayer player, int slot) {
		return reload(player, slot, false);
	}

	static boolean reload(ServerPlayer player, int slot, boolean singleShell) {
		if (dev.g2xmc.skill.TenKit.blocksReload(player, slot)
				|| dev.g2xmc.skill.YukKit.restricted(player)) return false;
		if (EmergencyTreatment.busy(player) || CombatEating.isEating(player)) return false;
		if (ActionGate.actionsLocked(player)) return false;
		WeaponLoadout loadout = loadout(player);
		GunState gun = loadout.get(slot);
		if (gun == null || gun.isEmpty() || !(player.level() instanceof ServerLevel level)) {
			return false;
		}
		if (!sidearmAllowed(player, slot, gun)) {
			ArmoryService.normalize(player, Profiles.get(player).active, false);
			CombatSyncPayload.send(player);
			return false;
		}
		WeaponDefinition def = gun.definition();
		if (def == null) {
			return false;
		}
		// The slot is passed down: the sidearm slot's reserve never depletes, and a
		// gun listed as unlimited in economy.json ignores its reserve entirely.
		boolean reloaded = WeaponActions.reload(level, player, gun, def, slot, singleShell);
		if (reloaded) {
			CombatSyncPayload.send(player);
		}
		return reloaded;
	}

	/** Raises or drops the sights on the active slot. */
	public static boolean aim(ServerPlayer player, boolean aiming) {
		// A release must still clear movement slowdown during a vault or cast.
		if (!aiming) {
			if (!AimState.isAiming(player)) return false;
			AimState.clear(player);
			CombatSyncPayload.send(player);
			return true;
		}
		if (dev.g2xmc.skill.YukKit.restricted(player)) return false;
		if (ActionGate.actionsLocked(player)) return false;
		if (!CombatState.isActive(player.getUUID())) {
			return false;
		}
		if (aiming && ShootingPassives.selectsSidearmOnAim(player)) {
			if (WeaponSwap.activeSlot(player) == WeaponLoadout.SIDEARM) {
				return false;
			}
			boolean changed = select(player, WeaponLoadout.SIDEARM);
			if (changed) {
				player.sendOverlayMessage(Component.literal("切换双左轮"));
			}
			return changed;
		}
		int slot = WeaponSwap.activeSlot(player);
		if (slot < 0) {
			return false;
		}
		if (aiming && loadout(player).get(slot).isEmpty()) {
			player.sendOverlayMessage(Component.literal("只有枪械能开镜"));
			return false;
		}
		boolean changed = AimState.setAiming(player, slot, aiming);
		if (changed) {
			CombatSyncPayload.send(player);
		}
		return changed;
	}

	/** Selects a slot, starting its swap. */
	public static boolean select(ServerPlayer player, int slot) {
		if (dev.g2xmc.skill.YukKit.restricted(player)) return false;
		if (!CombatState.isActive(player.getUUID())) {
			return false;
		}
		if (slot < 0 || slot >= SIZE || !loadout(player).occupied(slot)) {
			return false;
		}
		// The rule lives here, not in the callers, so the command path and the
		// packet path cannot disagree (issue #25 review). While downed only the
		// sidearm is reachable; reaching it is what makes the last stand possible.
		if (!ActionGate.canSelectSlot(player, slot)) {
			player.sendOverlayMessage(Component.literal("倒地中只能切换到副武器"));
			return false;
		}
		boolean changed = WeaponSwap.select(player, slot);
		if (changed) {
			CombatSyncPayload.send(player);
		}
		return changed;
	}

	/**
	 * Sheathes every weapon, or draws the first one again.
	 *
	 * <p>Sheathing is the only way back to using doors and levers in combat mode
	 * (PLAN §8.1, DECISIONS D67), so the mode transition is broadcast immediately:
	 * the client has to stop hiding the world's interactions on the same frame.
	 */
	public static boolean holster(ServerPlayer player) {
		if (dev.g2xmc.skill.YukKit.restricted(player)) return false;
		if (ActionGate.actionsLocked(player)) return false;
		if (!CombatState.isActive(player.getUUID())) {
			return false;
		}
		int before = WeaponSwap.activeSlot(player);
		int after = WeaponSwap.toggleHolster(player);
		// Only broadcast a stance change. A downed player drawing is refused, so
		// this would otherwise put a packet on the wire that says nothing new
		// (issue #24 final review, same reasoning as the CYCLE fix).
		if (after != before) {
			CombatSyncPayload.send(player);
		}
		return true;
	}
}
