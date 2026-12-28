package dev.g2xmc.combat;

import dev.g2xmc.equipment.GearMenu;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Shared combat boundary for player-owned container screens.
 *
 * <p>The client uses this to swallow the vanilla inventory key before vanilla
 * opens its screen. The server uses the same answer in
 * {@code handleContainerClick}, so a client that ignores the key guard still
 * cannot mutate a vanilla container while combat owns the hands.
 */
public final class CombatContainerPolicy {
	private CombatContainerPolicy() {
	}

	public static boolean fieldMenu(AbstractContainerMenu menu) {
		return menu instanceof CombatBackpackMenu || menu instanceof GearMenu
				|| menu instanceof ChestMenu;
	}

	public static boolean searchable(BlockState state) {
		return state.getBlock() instanceof ChestBlock || state.getBlock() instanceof BarrelBlock;
	}

	/** Re-pick on the server. Vanilla keeps its loot table, lid obstruction, lock and piglin checks. */
	public static void search(ServerPlayer player) {
		if (!CombatHandPolicy.isManagedPlayer(player) || !CombatState.isActive(player.getUUID())
				|| !ActionGate.canActWhileNotStunned(player) || player.containerMenu != player.inventoryMenu
				|| !player.inventoryMenu.getCarried().isEmpty()
				|| !(player.pick(player.blockInteractionRange(), 1, false) instanceof BlockHitResult hit)
				|| hit.getType() != HitResult.Type.BLOCK) return;
		var pos = hit.getBlockPos();
		var level = player.level();
		if (!level.hasChunkAt(pos) || !level.mayInteract(player, pos)
				|| !level.getWorldBorder().isWithinBounds(pos)) return;
		var state = level.getBlockState(pos);
		if (WeaponSwap.activeSlot(player) < 0 && CombatInteractionPolicy.fieldTarget(state)
				&& dev.g2xmc.block.CommissionSites.interact(player, hit)) return;
		if (searchable(state)) state.useWithoutItem(level, player, hit);
	}

	/** The generic inventory key stays reserved in both combat stances. */
	public static boolean refusesVanillaContainer(boolean managed, CombatHandPolicy.Stance stance) {
		return managed && stance != CombatHandPolicy.Stance.NORMAL;
	}

	/**
	 * Server menu-click boundary: normal or unmanaged play is untouched, and the
	 * server-owned combat backpack stays usable while combat is active.
	 */
	public static boolean allowsServerMenu(boolean managed, CombatHandPolicy.Stance stance,
			boolean fieldMenu) {
		return !refusesVanillaContainer(managed, stance) || fieldMenu;
	}
}
