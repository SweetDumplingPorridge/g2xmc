package dev.g2xmc.combat;

import java.util.List;

import dev.g2xmc.data.CharacterDefinition;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.net.CombatSyncPayload;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Server-authoritative combat-mode weapon module.
 *
 * <p>This is where "武器模块独立于物品栏" is enforced: the weapon slots live in the
 * player profile ({@link WeaponLoadout}) and are fired directly, so the active
 * weapon does not need to occupy a hand or a hotbar slot.
 *
 * <p>Slot semantics (plan v5 §4.7): slots 0–1 are main weapons (0–2 of them),
 * slot 2 is the fixed sidearm and slot 3 is melee. Each slot has its own
 * admission rule — a main slot takes any non-exclusive gun, the sidearm only takes the weapons
 * the character is allowed to carry, and the melee slot takes anything that is
 * not a gun.
 *
 * <p>All state changes happen here on the logical server. The client only sends
 * "toggle combat", "fire slot N", "reload slot N", "assign held item to slot N",
 * "aim", "select slot N", "cycle" and "melee".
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
			// Entering combat equips without a draw; see WeaponSwap#equip.
			int first = loadout(player).firstOccupied();
			if (first >= 0) {
				WeaponSwap.equip(player, first);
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

	/**
	 * Why a stack cannot go into {@code slot}, or {@code null} when it can.
	 *
	 * <p>Kept entity-free apart from the stack so the rule is stated in one place
	 * and every entry point (held item, inventory fill, commands) reports the same
	 * reason.
	 */
	public static String refusal(int slot, ItemStack stack, List<String> allowedSidearms) {
		if (slot < 0 || slot >= SIZE) {
			return "没有这个武器槽";
		}
		if (stack.isEmpty()) {
			return null;
		}
		boolean gun = stack.getItem() instanceof GunItem;
		String weaponId = gun ? ((GunItem) stack.getItem()).definition().id() : "";
		if (ExclusiveSidearms.isExclusiveWeapon(weaponId)) {
			if (!allowedSidearms.contains(weaponId)) {
				return "该角色不能装备专属副武器（" + stack.getHoverName().getString() + "）";
			}
			if (slot != WeaponLoadout.SIDEARM) {
				return "专属副武器只能装备在副武器槽";
			}
		}
		String reason = refusalReason(slot, gun, weaponId, allowedSidearms);
		if (reason != null && reason.startsWith("该角色的副武器")) {
			return reason + "（" + stack.getHoverName().getString() + "）";
		}
		return reason;
	}

	/**
	 * Item-free form of {@link #refusal(int, ItemStack, List)}, so the slot rules
	 * are unit-testable without a game bootstrap.
	 *
	 * @param gun     whether the stack is a gun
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
	 * <p>Assigning and switching already apply the whitelist, but the rack is
	 * persisted: a save written before the whitelist existed (or by a build whose
	 * character table differed) can hold a gun the active character may not carry,
	 * and nothing re-checked that on load. Rather than silently refusing forever,
	 * this hands the gun back the first time there is room ({@link
	 * dev.g2xmc.character.CharacterSwitch#normalizeSidearm}), so the rack converges
	 * without a relog.
	 *
	 * @return {@code false} when the slot must not be used
	 */
	private static boolean sidearmAllowed(ServerPlayer player, int slot, ItemStack stack) {
		if (slot != WeaponLoadout.SIDEARM) {
			return !ExclusiveSidearms.isExclusive(stack);
		}
		if (dev.g2xmc.character.CharacterSwitch.sidearmCompatible(Profiles.get(player).active, stack)) {
			return true;
		}
		dev.g2xmc.character.CharacterSwitch.normalizeSidearm(player);
		return false;
	}

	/** The sidearm weapon ids this player's character may carry. */
	public static List<String> allowedSidearms(ServerPlayer player) {
		CharacterDefinition def = GameplayData.character(Profiles.get(player).active);
		return def == null ? List.of() : def.sidearm();
	}

	/**
	 * Moves the held item into a weapon slot and the slot's previous contents back
	 * to the inventory, so assigning is an exchange rather than a way to duplicate
	 * or delete an item.
	 *
	 * <p>A gun leaving the rack is unloaded first (owner's ruling: 更换枪械时会自动
	 * 退弹): its reserve rounds turn back into ammo material at the 1% loss, and the
	 * gun that goes to the hand therefore carries no converted rounds.
	 *
	 * @return {@code true} when something changed
	 */
	public static boolean assignHeld(ServerPlayer player, int slot) {
		if (dev.g2xmc.skill.YukKit.restricted(player)) return false;
		PlayerProfile profile = Profiles.get(player);
		ItemStack held = player.getMainHandItem();
		ItemStack previous = profile.loadout.get(slot);
		if (ExclusiveSidearms.isExclusive(held) || (held.isEmpty() && previous.isEmpty())) {
			return false;
		}
		if (slot == WeaponLoadout.SIDEARM && ExclusiveSidearms.isExclusive(previous)) {
			player.sendOverlayMessage(Component.literal("专属副武器已锁定，不能卸下或替换"));
			return false;
		}
		String refusal = refusal(slot, held, allowedSidearms(player));
		if (refusal != null) {
			player.sendOverlayMessage(Component.literal(refusal));
			return false;
		}
		ItemStack incoming = held.copy();
		if (incoming.getItem() instanceof GunItem gun
				&& !WeaponActions.normalizeMagazine(player, incoming, gun.definition())) return false;
		if (previous.getItem() instanceof GunItem) {
			WeaponReserve.unload(player, previous);
		}
		profile.loadout = profile.loadout.with(slot, incoming);
		player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, previous.copy());
		CombatSyncPayload.send(player);
		return true;
	}

	/**
	 * Equips a stack from the inventory into a slot, applying the same admission rule.
	 *
	 * <p>If the slot already held something it is unloaded and handed back to the
	 * inventory (dropped only when the inventory is full): before this, a second
	 * assign silently deleted the previous weapon.
	 */
	public static boolean assign(ServerPlayer player, int slot, ItemStack stack) {
		if (dev.g2xmc.skill.YukKit.restricted(player)) return false;
		PlayerProfile profile = Profiles.get(player);
		if (stack.isEmpty() || ExclusiveSidearms.isExclusive(stack)) {
			return false;
		}
		ItemStack previous = profile.loadout.get(slot);
		if (slot == WeaponLoadout.SIDEARM && ExclusiveSidearms.isExclusive(previous)) {
			player.sendOverlayMessage(Component.literal("专属副武器已锁定，不能卸下或替换"));
			return false;
		}
		String refusal = refusal(slot, stack, allowedSidearms(player));
		if (refusal != null) {
			player.sendOverlayMessage(Component.literal(refusal));
			return false;
		}
		ItemStack incoming = stack.copy();
		if (incoming.getItem() instanceof GunItem gun
				&& !WeaponActions.normalizeMagazine(player, incoming, gun.definition())) return false;
		if (!previous.isEmpty()) {
			if (previous.getItem() instanceof GunItem) {
				WeaponReserve.unload(player, previous);
			}
			ItemStack returning = previous.copy();
			if (!player.getInventory().add(returning)) {
				player.drop(returning, false);
			}
		}
		profile.loadout = profile.loadout.with(slot, incoming);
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
		if (EmergencyTreatment.busy(player) || CombatEating.isEating(player)) return false;
		if (!CombatState.isActive(player.getUUID())) {
			player.sendOverlayMessage(Component.literal("不在战斗模式"));
			return false;
		}
		WeaponLoadout loadout = loadout(player);
		ItemStack stack = loadout.get(slot);
		if (!(stack.getItem() instanceof GunItem gun)) {
			return false;
		}
		if (!sidearmAllowed(player, slot, stack)) {
			return false;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return false;
		}
		long now = level.getGameTime();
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
		if (dev.g2xmc.skill.AyaKit.photographing(player)) return dev.g2xmc.skill.AyaKit.camera(player);
		String weaponId = gun.definition().id();
		var effects = AttachmentEffects.resolve(player, weaponId, dev.g2xmc.attachment.WeaponAttachments.of(stack));
		int cooldown = Math.max(1, (int)Math.round(gun.definition().mc().fireRateTicks() / effects.fireRateWithGear(player)));
		if (!FireRateGate.tryFire(player.getUUID(), now, slot, cooldown)) {
			return false;
		}
		// Replacement fire uses the selected weapon's cadence and recoil only.
		// Skip even magazine normalization so an overfull physical stack stays untouched.
		if (dev.g2xmc.skill.YukKit.shooting(player)) {
			if (!dev.g2xmc.skill.YukKit.fire(player)) return false;
			Recoil.apply(player, effects.recoil(gun.definition().mc()));
			return true;
		}
		boolean fired = WeaponActions.shoot(level, player, stack, gun.definition(), true, slot);
		if (fired) {
			// Persist the decremented magazine back into the slot.
			Profiles.get(player).loadout = loadout.with(slot, stack);
			CombatSyncPayload.send(player);
		}
		return fired;
	}

	/** Reloads the weapon in a slot from that weapon's own reserve. */
	public static boolean reload(ServerPlayer player, int slot) {
		if (dev.g2xmc.skill.TenKit.blocksReload(player, slot)
				|| dev.g2xmc.skill.YukKit.restricted(player)) return false;
		if (EmergencyTreatment.busy(player) || CombatEating.isEating(player)) return false;
		WeaponLoadout loadout = loadout(player);
		ItemStack stack = loadout.get(slot);
		if (!(stack.getItem() instanceof GunItem gun) || !(player.level() instanceof ServerLevel level)) {
			return false;
		}
		if (!sidearmAllowed(player, slot, stack)) {
			return false;
		}
		// The slot is passed down: the sidearm slot's reserve never depletes, and a
		// gun listed as unlimited in economy.json ignores its reserve entirely.
		boolean reloaded = WeaponActions.reload(level, player, stack, gun.definition(), slot);
		if (reloaded) {
			Profiles.get(player).loadout = loadout.with(slot, stack);
			CombatSyncPayload.send(player);
		}
		return reloaded;
	}

	/** Raises or drops the sights on the active slot. */
	public static boolean aim(ServerPlayer player, boolean aiming) {
		if (dev.g2xmc.skill.YukKit.restricted(player)) return false;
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
		if (aiming && !(loadout(player).get(slot).getItem() instanceof GunItem)) {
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
		if (slot < 0 || slot >= SIZE || loadout(player).get(slot).isEmpty()) {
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

	/**
	 * Pulls every gun out of the hotbar/inventory into empty slots (used by /g2 kit).
	 *
	 * <p>Main slots take the first distinct guns; the sidearm slot only takes the
	 * character's allowed sidearm, and the melee slot is left for the player
	 * because there is no "melee weapon" item in the mod yet.
	 */
	public static int fillFromInventory(ServerPlayer player) {
		if (dev.g2xmc.skill.YukKit.restricted(player)) return 0;
		PlayerProfile profile = Profiles.get(player);
		WeaponLoadout loadout = profile.loadout;
		Inventory inventory = player.getInventory();
		List<String> sidearms = allowedSidearms(player);
		int assigned = 0;
		for (int slot = 0; slot < SIZE; slot++) {
			if (slot == WeaponLoadout.MELEE || !loadout.get(slot).isEmpty()) {
				continue;
			}
			for (int i = 0; i < inventory.getContainerSize(); i++) {
				ItemStack candidate = inventory.getItem(i);
				if (!(candidate.getItem() instanceof GunItem)) {
					continue;
				}
				if (ExclusiveSidearms.isExclusive(candidate) || refusal(slot, candidate, sidearms) != null || containsSameGun(loadout, candidate)) {
					continue;
				}
				ItemStack incoming = candidate.copy();
				if (!WeaponActions.normalizeMagazine(player, incoming, ((GunItem) candidate.getItem()).definition())) continue;
				loadout = loadout.with(slot, incoming);
				inventory.removeItem(i, candidate.getCount());
				assigned++;
				break;
			}
		}
		profile.loadout = loadout;
		if (assigned > 0) {
			CombatSyncPayload.send(player);
		}
		return assigned;
	}

	private static boolean containsSameGun(WeaponLoadout loadout, ItemStack stack) {
		for (int i = 0; i < SIZE; i++) {
			if (loadout.get(i).getItem() == stack.getItem()) {
				return true;
			}
		}
		return false;
	}
}
