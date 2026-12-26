package dev.g2xmc.workstation;

import dev.g2xmc.equipment.GearWorkbenchActions;
import dev.g2xmc.equipment.PlateRepair;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

public final class ArmorStationActionsGameTest {
	private static ServerPlayer admin(GameTestHelper helper, String name) {
		ServerPlayer player = WorkstationGameTest.connectedPlayer(helper, name);
		WorkstationGameTest.setAdmin(helper, player, true);
		return player;
	}

	@GameTest(maxTicks = 80)
	public void armorRowsKeepExistingActionsAndExposeRepairAndLevel(GameTestHelper helper) {
		ServerPlayer player = admin(helper, "armor-station-rows");
		try {
			int existing = GearWorkbenchActions.size(player);
			helper.assertTrue(
					WorkstationActions.size(player, WorkstationKind.WEAPON.id()) == existing + (dev.g2xmc.attachment.AttachmentNetwork.clientEntryAllowed(player)
							? dev.g2xmc.attachment.AttachmentMarket.offers().size() : 0),
					"the weapon bench must keep its existing rows");
			helper.assertTrue(
					WorkstationActions.size(player, WorkstationKind.ARMOR.id()) == existing + 2,
					"the armor bench must expose two additional rows");
			helper.assertTrue(
					ArmorStationActions.size(player) == existing + 2,
					"the armor transaction provider must agree with the router");

			for (int index = 0; index < existing; index++) {
				String expected = GearWorkbenchActions
						.label(player, WorkstationKind.ARMOR.id(), index).getString();
				String actual = ArmorStationActions.label(player, index).getString();
				helper.assertTrue(actual.equals(expected),
						"armor row " + index + " must stay delegated, expected '"
								+ expected + "', got '" + actual + "'");
			}

			long price = Math.max(0L, PlateRepair.configuredPriceCredits());
			String repairLabel = WorkstationActions
					.label(player, WorkstationKind.ARMOR.id(),
							ArmorStationActions.ROW_REPAIR).getString();
			helper.assertTrue(!repairLabel.isBlank()
							&& repairLabel.contains(Long.toString(price)),
					"the repair row must show the configured credit price, was '"
							+ repairLabel + "'");

			String levelLabel = WorkstationActions
					.label(player, WorkstationKind.ARMOR.id(),
							ArmorStationActions.ROW_BUY_LEVEL).getString();
			helper.assertFalse(levelLabel.isBlank(),
					"the level purchase row must render a label");
		} finally {
			WorkstationGameTest.release(helper, player);
		}
		helper.succeed();
	}


	@GameTest(maxTicks = 80)
	public void levelAndRepairUseSeparateLedgers(GameTestHelper helper) {
		ServerPlayer player = admin(helper, "armor-ledger");
		try {
			PlayerProfile profile = Profiles.get(player);
			var state = profile.current();
			state.level = 4;
			state.exp = 27.5;
			int points = state.statePoints;
			int skills = state.skillPoints;
			profile.tech = 100;
			profile.credits = PlateRepair.configuredPriceCredits();
			int kind = WorkstationKind.ARMOR.id();
			int repair = ArmorStationActions.ROW_REPAIR;
			int level = ArmorStationActions.ROW_BUY_LEVEL;
			helper.assertFalse(WorkstationActions.apply(player, kind, repair), "no armor");
			helper.assertTrue(WorkstationActions.apply(player, kind, level), "buy one level");
			helper.assertTrue(state.level == 5 && state.exp == 27.5 && state.statePoints == points + 2
					&& state.skillPoints == skills + 1 && profile.tech == 0, "normal level rewards exactly once");
			helper.assertFalse(WorkstationActions.apply(player, kind, level), "insufficient research");
			player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,
					dev.g2xmc.equipment.GearFactory.create(302, 17L));
			helper.assertTrue(dev.g2xmc.equipment.ArmorPlates.consume(player, 1.0) > 0, "damaged chest");
			helper.assertTrue(WorkstationActions.apply(player, kind, repair), "pay and restore");
			helper.assertTrue(profile.credits == 0 && profile.tech == 0, "no second charge");
			helper.assertFalse(WorkstationActions.apply(player, kind, repair), "already repaired");
			profile.tech = 100;
			WorkstationGameTest.setAdmin(helper, player, false);
			helper.assertTrue(WorkstationActions.apply(player, kind, level), "ordinary player purchase");
			helper.assertTrue(state.level == 6 && profile.tech == 0,
					"ordinary purchase applies and charges once");
		} finally {
			WorkstationGameTest.release(helper, player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void purchaseDeliversExactlyOnePartAndRechecksGate(GameTestHelper helper) {
		ServerPlayer player = admin(helper, "parts-shop");
		String flag = dev.g2xmc.attachment.AttachmentNetwork.ENTRY_PROPERTY;
		String previous = System.getProperty(flag);
		try {
			player.getInventory().clearContent();
			var profile = Profiles.get(player);
			var offer = dev.g2xmc.attachment.AttachmentMarket.offers().getFirst();
			int index = GearWorkbenchActions.size(player);
			int kind = WorkstationKind.WEAPON.id();
			profile.tech = offer.price();
			System.setProperty(flag, "true");
			helper.assertTrue(WorkstationActions.size(player, kind) == index + 100, "100 active rows");
			helper.assertTrue(WorkstationActions.apply(player, kind, index), "purchase");
			helper.assertTrue(profile.tech == 0, "charged once");
			System.setProperty(flag, "false");
			profile.tech = offer.price();
			helper.assertFalse(WorkstationActions.apply(player, kind, index), "disabled after displaying");
			helper.assertTrue(profile.tech == offer.price(), "rejected quote must cost nothing");
			int count = 0;
			for (int i = 0; i < net.minecraft.world.entity.player.Inventory.INVENTORY_SIZE; i++) {
				var stack = player.getInventory().getItem(i);
				if (stack.isEmpty()) continue;
				helper.assertTrue(dev.g2xmc.attachment.AttachmentItems.of(stack)
						== dev.g2xmc.attachment.Attachments.byId(offer.itemId()), "selected part");
				count += stack.getCount();
			}
			helper.assertTrue(count == 1, "only the market delivers the purchased item");
		} finally {
			if (previous == null) System.clearProperty(flag);
			else System.setProperty(flag, previous);
			WorkstationGameTest.release(helper, player);
		}
		helper.succeed();
	}
}
