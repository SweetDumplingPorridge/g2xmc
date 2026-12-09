package dev.g2xmc.world.camp;

import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/**
 * The workstation item a free first purchase drops beside the terminal.
 *
 * <p>Only a free purchase ever reaches here, and only when the terminal had no matching
 * workstation in range (design §2). This class is deliberately small: the drop itself is
 * one item entity, and whether it was dropped is recorded by the settlement receipt, not
 * here, so a restart can tell "not yet generated" from "already dropped".
 *
 * <p>There is one workstation block in the mod so far (the ammo press), so the vault and
 * the expedition station currently have no item. That is reported as {@code empty} and
 * the effect throws {@code Unavailable} rather than silently recording a gift that never
 * happened.
 */
public final class FacilityGift {
	private FacilityGift() {
	}

	/** The unbound workstation stack for a facility, or {@code ItemStack.EMPTY}. */
	public static ItemStack workstationFor(Facility facility) {
		return switch (facility) {
			case AMMO_RECYCLING_STATION -> new ItemStack(G2Blocks.AMMO_PRESS_ITEM);
			// No item exists yet for these two; the art/content slice adds them.
			case WEAPON_VAULT, EXPEDITION_MEMBER_STATION -> ItemStack.EMPTY;
		};
	}

	/**
	 * Drops the stack one block beside the terminal, at the camp's own position.
	 *
	 * <p>Beside rather than inside: a full block there would replace whatever occupies
	 * the camp position, and an item entity is also what the design describes ("在这台
	 * 通讯台旁掉一个").
	 */
	public static void dropBeside(MinecraftServer server, CampSavedData.Camp camp, ItemStack stack) {
		ServerLevel level = server.getLevel(camp.dimension());
		if (level == null) {
			throw new dev.g2xmc.world.camp.FacilitySettlement.Effects.Unavailable(
					"camp dimension not loaded: " + camp.dimension().identifier());
		}
		BlockPos pos = new BlockPos(camp.x(), camp.y(), camp.z());
		ItemEntity entity = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, stack);
		entity.setDefaultPickUpDelay();
		level.addFreshEntity(entity);
	}
}
