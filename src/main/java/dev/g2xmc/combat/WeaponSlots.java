package dev.g2xmc.combat;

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
 * <p>This is where "武器模块独立于物品栏" is enforced: the three weapon slots live
 * in the player profile ({@link WeaponLoadout}) and are fired directly, so the
 * active weapon does not need to occupy a hand or a hotbar slot.
 *
 * <p>All state changes happen here on the logical server. The client only sends
 * "toggle combat", "fire slot N", "reload slot N", "assign held item to slot N".
 */
public final class WeaponSlots {
	public static final int SIZE = WeaponLoadout.SIZE;

	private WeaponSlots() {
	}

	/** Turns combat mode on/off and tells the client the new state. */
	public static boolean toggleCombat(ServerPlayer player) {
		boolean active = CombatState.toggle(player.getUUID());
		if (active) {
			// Snapshot hunger before any pool is computed, then fill the bars.
			CombatSession.enter(player);
			CombatResources.refill(player);
			G2Armor.refill(player);
		} else {
			CombatSession.exit(player);
			FireRateGate.clear(player.getUUID());
			// Leaving combat while downed is a death: the downed state only exists
			// inside combat mode (plan v5 §1).
			if (Downed.isDowned(player)) {
				Downed.kill(player);
			}
		}
		CombatSyncPayload.send(player);
		player.sendOverlayMessage(Component.literal(active ? "进入战斗模式" : "退出战斗模式"));
		return active;
	}

	public static void setCombat(ServerPlayer player, boolean active) {
		boolean changed = CombatState.set(player.getUUID(), active) != active;
		if (active) {
			CombatSession.enter(player);
			CombatResources.refill(player);
			G2Armor.refill(player);
		} else {
			CombatSession.exit(player);
			FireRateGate.clear(player.getUUID());
			if (Downed.isDowned(player)) {
				Downed.kill(player);
			}
		}
		CombatSyncPayload.send(player);
		if (changed) {
			player.sendOverlayMessage(Component.literal(active ? "进入战斗模式" : "退出战斗模式"));
		}
	}

	public static WeaponLoadout loadout(ServerPlayer player) {
		return Profiles.get(player).loadout;
	}

	/**
	 * Moves the held item into a weapon slot and the slot's previous contents back
	 * to the inventory, so assigning is an exchange rather than a way to duplicate
	 * or delete an item.
	 *
	 * @return {@code true} when something changed
	 */
	public static boolean assignHeld(ServerPlayer player, int slot) {
		PlayerProfile profile = Profiles.get(player);
		ItemStack held = player.getMainHandItem();
		ItemStack previous = profile.loadout.get(slot);
		if (held.isEmpty() && previous.isEmpty()) {
			return false;
		}
		profile.loadout = profile.loadout.with(slot, held.copy());
		player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, previous.copy());
		CombatSyncPayload.send(player);
		return true;
	}

	/** Equips a gun from the inventory into a slot, without requiring it in hand. */
	public static boolean assign(ServerPlayer player, int slot, ItemStack stack) {
		PlayerProfile profile = Profiles.get(player);
		if (stack.isEmpty()) {
			return false;
		}
		profile.loadout = profile.loadout.with(slot, stack.copy());
		CombatSyncPayload.send(player);
		return true;
	}

	/** Fires the weapon in a slot. Requires combat mode and a gun in that slot. */
	public static boolean fire(ServerPlayer player, int slot) {
		if (!CombatState.isActive(player.getUUID())) {
			player.sendOverlayMessage(Component.literal("不在战斗模式"));
			return false;
		}
		WeaponLoadout loadout = loadout(player);
		ItemStack stack = loadout.get(slot);
		if (!(stack.getItem() instanceof GunItem gun)) {
			return false;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return false;
		}
		int cooldown = gun.definition().mc().fireRateTicks();
		if (!FireRateGate.tryFire(player.getUUID(), level.getGameTime(), slot, cooldown)) {
			return false;
		}
		boolean fired = WeaponActions.shoot(level, player, stack, gun.definition(), true);
		if (fired) {
			// Persist the decremented magazine back into the slot.
			Profiles.get(player).loadout = loadout.with(slot, stack);
			CombatSyncPayload.send(player);
		}
		return fired;
	}

	/** Reloads the weapon in a slot from the inventory. */
	public static boolean reload(ServerPlayer player, int slot) {
		WeaponLoadout loadout = loadout(player);
		ItemStack stack = loadout.get(slot);
		if (!(stack.getItem() instanceof GunItem gun) || !(player.level() instanceof ServerLevel level)) {
			return false;
		}
		boolean reloaded = WeaponActions.reload(level, player, stack, gun.definition());
		if (reloaded) {
			Profiles.get(player).loadout = loadout.with(slot, stack);
			CombatSyncPayload.send(player);
		}
		return reloaded;
	}

	/** Pulls every gun out of the hotbar/inventory into empty slots (used by /g2 kit). */
	public static int fillFromInventory(ServerPlayer player) {
		PlayerProfile profile = Profiles.get(player);
		WeaponLoadout loadout = profile.loadout;
		Inventory inventory = player.getInventory();
		int assigned = 0;
		for (int slot = 0; slot < SIZE; slot++) {
			if (!loadout.get(slot).isEmpty()) {
				continue;
			}
			for (int i = 0; i < inventory.getContainerSize(); i++) {
				ItemStack candidate = inventory.getItem(i);
				if (candidate.getItem() instanceof GunItem && !containsSameGun(loadout, candidate)) {
					loadout = loadout.with(slot, candidate.copy());
					inventory.removeItem(i, candidate.getCount());
					assigned++;
					break;
				}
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
