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
 * workstation in range (design §2, decided by {@link #isGiftDue}). This class does not
 * decide eligibility; it only knows what item a facility's gift is and how to drop it.
 *
 * <p>Whether the drop happened is recorded by the settlement receipt, not here, so a
 * restart can tell "not yet generated" from "already dropped".
 *
 * <p>The vault and the ammo station have workstation items; the expedition station has no
 * service yet, so {@link #isGiftDue} is always false for it and a purchase records
 * <em>no gift obligation at all</em> — not "an obligation that was recorded as given"
 * (PR #32 review, NOTE-5). It never throws, because a permanent failure would hold the
 * settlement key forever.
 */
public final class FacilityGift {
	private FacilityGift() {
	}

	/** The unbound workstation stack for a facility, or {@code ItemStack.EMPTY}. */
	public static ItemStack workstationFor(Facility facility) {
		return switch (facility) {
			case AMMO_RECYCLING_STATION -> new ItemStack(G2Blocks.AMMO_PRESS_ITEM);
			case WEAPON_VAULT -> new ItemStack(G2Blocks.WEAPON_VAULT_ITEM);
			case EXPEDITION_MEMBER_STATION -> ItemStack.EMPTY;
		};
	}

	/** Radius the design uses for "is there already a workstation here". */
	public static final int SEARCH_RADIUS = FacilityBindings.BIND_RADIUS;

	/**
	 * Whether a free first purchase should drop the workstation.
	 *
	 * <p>Design §2: the gift is decided <b>once</b>, at the free first purchase, by
	 * looking for an existing workstation of the same kind within the terminal's radius.
	 * A pre-placed but unbound workstation counts. If one is there, nothing is dropped
	 * and no "owed later" claim is kept; a paid purchase never receives one.
	 *
	 * <p>This is computed here rather than accepted from the caller for two reasons: it
	 * is a fact about the world, not an opinion of the UI, and a caller passing
	 * {@code true} would otherwise be handing itself a free workbench.
	 */
	public static boolean isGiftDue(MinecraftServer server, CampSavedData.Camp camp, Facility facility) {
		ServerLevel level = server.getLevel(camp.dimension());
		if (level == null) {
			// Unknown world state: do not promise a gift we cannot check for.
			return false;
		}
		ItemStack workstation = workstationFor(facility);
		if (workstation.isEmpty()) {
			// No item exists yet, so no obligation is ever created — the receipt says "no
			// gift due", not "a gift that was given".
			return false;
		}
		BlockPos centre = new BlockPos(camp.x(), camp.y(), camp.z());
		var box = net.minecraft.world.phys.AABB.ofSize(
				net.minecraft.world.phys.Vec3.atCenterOf(centre), SEARCH_RADIUS * 2, SEARCH_RADIUS * 2,
				SEARCH_RADIUS * 2);
		for (BlockPos pos : BlockPos.betweenClosed(
				net.minecraft.core.BlockPos.containing(box.minX, box.minY, box.minZ),
				net.minecraft.core.BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
			if (pos.distSqr(centre) <= SEARCH_RADIUS * SEARCH_RADIUS
					&& isSameWorkstation(level.getBlockState(pos), facility)) {
				return false;
			}
		}
		return true;
	}

	private static boolean isSameWorkstation(net.minecraft.world.level.block.state.BlockState state,
			Facility facility) {
		if (state.isAir()) {
			return false;
		}
		return switch (facility) {
			case AMMO_RECYCLING_STATION -> state.is(G2Blocks.AMMO_PRESS);
			case WEAPON_VAULT -> state.is(G2Blocks.WEAPON_VAULT);
			// The expedition station has no service or block yet.
			case EXPEDITION_MEMBER_STATION -> false;
		};
	}

	/**
	 * Drops the stack one block beside the terminal, at the camp's own position.
	 *
	 * <p>Beside rather than inside: a full block there would replace whatever occupies
	 * the camp position, and an item entity is also what the design describes ("在这台
	 * 通讯台旁掉一个").
	 */
	public static void dropBeside(MinecraftServer server, CampSavedData.Camp camp, ItemStack stack, java.util.UUID giftId) {
		ServerLevel level = server.getLevel(camp.dimension());
		if (level == null) {
			throw new dev.g2xmc.world.camp.FacilitySettlement.Effects.Unavailable(
					"camp dimension not loaded: " + camp.dimension().identifier());
		}
		BlockPos pos = new BlockPos(camp.x(), camp.y(), camp.z());
		ItemEntity entity = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, stack);
		// Entity persistence and SavedData can reach disk in either order.
		if (level.getEntity(giftId) instanceof ItemEntity prior && prior.getItem().is(stack.getItem())) {
			return;
		}
		entity.setUUID(giftId);
		entity.setDefaultPickUpDelay();
		if (!level.addFreshEntity(entity)) {
			throw new FacilitySettlement.Effects.Unavailable("camp gift spawn rejected: " + giftId);
		}
	}
}
