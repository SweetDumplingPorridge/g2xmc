package dev.g2xmc.workstation;

import dev.g2xmc.attachment.AttachmentMarket;
import dev.g2xmc.attachment.AttachmentNetwork;
import dev.g2xmc.block.CommissionBoard;
import dev.g2xmc.block.PersonalStorage;
import dev.g2xmc.block.RespecStation;
import dev.g2xmc.block.TanukiShop;

import dev.g2xmc.equipment.GearWorkbenchActions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

/** Routes the shared workstation menu to the six independent modules. */
public final class WorkstationActions {
	private WorkstationActions() {
	}

	public static int kind(BlockState state) {
		if (state != null && state.getBlock() instanceof WorkstationBlock block) {
			return block.kind().id();
		}
		return -1;
	}

	public static int size(ServerPlayer player, int kind) {
		WorkstationKind workbench = WorkstationKind.byId(kind);
		if (player == null || workbench == null) {
			return 0;
		}
		return switch (workbench) {
			// One-off main-hand sale used to be the last row. The separate cart owns sales now.
			case MARKET -> TanukiShop.sellSlot(player);
			case WAREHOUSE -> PersonalStorage.size(player);
			case RESPEC -> RespecStation.size(player);
			case WEAPON -> GearWorkbenchActions.size(player)
					+ (AttachmentNetwork.clientEntryAllowed(player) ? AttachmentMarket.offers().size() : 0);
			case ARMOR -> ArmorStationActions.size(player);
			case BOARD -> Induction.complete(player) ? CommissionBoard.size(player) : Induction.size(player);
		};
	}

	public static Component label(ServerPlayer player, int kind, int index) {
		WorkstationKind workbench = WorkstationKind.byId(kind);
		if (player == null || workbench == null) {
			return Component.empty();
		}
		return switch (workbench) {
			case MARKET -> index < TanukiShop.sellSlot(player) ? TanukiShop.label(player, index) : Component.empty();
			case WAREHOUSE -> PersonalStorage.label(player, index);
			case RESPEC -> RespecStation.label(player, index);
			case WEAPON -> {
				int row = index - GearWorkbenchActions.size(player);
				if (row < 0) yield GearWorkbenchActions.label(player, workbench.id(), index);
				if (!AttachmentNetwork.clientEntryAllowed(player)) yield Component.empty();
				var offers = AttachmentMarket.offers();
				if (row >= offers.size()) yield Component.empty();
				var offer = offers.get(row);
				yield Component.translatable("menu.g2xmc.workstation.purchase_part",
						offer.name(), offer.slot().key(), offer.price());
			}
			case ARMOR -> ArmorStationActions.label(player, index);
			case BOARD -> Induction.complete(player) ? CommissionBoard.label(player, index) : Induction.label(player, index);
		};
	}

	public static boolean apply(ServerPlayer player, int kind, int index) {
		if (player == null) {
			return false;
		}
		WorkstationKind workbench = WorkstationKind.byId(kind);
		if (workbench == null) {
			return false;
		}
		return switch (workbench) {
			case MARKET -> index < TanukiShop.sellSlot(player) && TanukiShop.apply(player, index);
			case WAREHOUSE -> PersonalStorage.apply(player, index);
			case RESPEC -> RespecStation.apply(player, index);
			case WEAPON -> {
				int row = index - GearWorkbenchActions.size(player);
				if (row < 0) yield GearWorkbenchActions.apply(player, workbench.id(), index);
				if (!AttachmentNetwork.clientEntryAllowed(player)) yield false;
				var offers = AttachmentMarket.offers();
				// Delivery and rollback both belong to the market.
				yield row < offers.size() && AttachmentMarket.purchase(player, offers.get(row).attachId()).delivered();
			}
			case ARMOR -> ArmorStationActions.apply(player, index);
			case BOARD -> Induction.complete(player) ? CommissionBoard.select(player, index) : Induction.apply(player, index);
		};
	}
}
