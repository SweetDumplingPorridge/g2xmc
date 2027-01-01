package dev.g2xmc.gametest;

import dev.g2xmc.player.Economy;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.world.camp.CampMenu;
import dev.g2xmc.world.camp.CampPurchases;
import dev.g2xmc.world.camp.CampSavedData;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import dev.g2xmc.world.camp.FacilityGift;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Ordinary-player camp activation, purchase permissions and paid-amount confirmation. */
public final class CampAccessGameTest {
	@GameTest(maxTicks = 80)
	public void ordinaryPlayerActivatesPurchasesMemberStationAndPaidAmountIsChecked(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		MinecraftServer server = level.getServer();
		ServerPlayer player = SliceGameTest.campPayer(helper, 100L);
		BlockPos relative = new BlockPos(2, 1, 2);
		BlockPos absolute = helper.absolutePos(relative);
		player.setPos(absolute.getX() + 0.5, absolute.getY() + 1, absolute.getZ() + 0.5);
		helper.setBlock(relative, G2Blocks.CAMP_TERMINAL);
		helper.assertFalse(dev.g2xmc.command.G2Permissions.admin(player.createCommandSourceStack()),
				"fixture must start without operator permission");

		CampSavedData original = CampPurchases.data(server);
		CampSavedData ledger = new CampSavedData();
		try {
			server.getDataStorage().set(CampSavedData.TYPE, ledger);
			helper.useBlock(relative, player);
			helper.assertTrue(ledger.camps().size() == 1, "ordinary activation registers one camp");
			var camp = dev.g2xmc.block.CampTerminalBlock.campAt(server, level, absolute).orElseThrow();
			helper.assertTrue(camp.active(), "ordinary right-click activates the camp");
			helper.assertTrue(player.containerMenu instanceof CampMenu, "ordinary player gets the menu");
			CampMenu menu = (CampMenu) player.containerMenu;
			helper.assertTrue(menu.contextValid(), "menu accepts the nearby active terminal");
			helper.assertTrue(menu.available(Facility.WEAPON_VAULT.ordinal()), "weapon vault is available");
			helper.assertTrue(menu.available(Facility.EXPEDITION_MEMBER_STATION.ordinal()),
					"member station is sold to ordinary players");

			CampMenu.Payload memberStation = menu.buyRequest(Facility.EXPEDITION_MEMBER_STATION.ordinal(), 1);
			helper.assertTrue(memberStation != null && memberStation.free() && memberStation.fee() == 0L,
					"first member-station purchase is quoted free");
			menu.accept(player, memberStation);
			helper.assertTrue(menu.responseCode() == CampMenu.SUCCESS
							&& menu.owned(Facility.EXPEDITION_MEMBER_STATION.ordinal()),
					"ordinary first member-station purchase succeeds, got " + menu.responseCode());
			helper.assertTrue(balance(player) == 100L, "first member-station purchase charges nothing");
			helper.assertTrue(FacilityGift.workstationFor(Facility.EXPEDITION_MEMBER_STATION)
							.is(G2Blocks.MEMBER_STATION_ITEM),
					"member-station gift is the member station item");

			CampMenu.Payload free = menu.buyRequest(Facility.WEAPON_VAULT.ordinal(), 2);
			helper.assertTrue(free != null && free.free() && free.fee() == 0L,
					"first vault purchase is quoted free");
			menu.accept(player, free);
			helper.assertTrue(menu.responseCode() == CampMenu.SUCCESS
							&& menu.owned(Facility.WEAPON_VAULT.ordinal()),
					"ordinary free first purchase succeeds");
			helper.assertTrue(balance(player) == 100L, "first purchase charges nothing");
			helper.assertTrue(FacilityGift.workstationFor(Facility.WEAPON_VAULT)
							.is(G2Blocks.WEAPON_VAULT_ITEM),
					"vault gift is the weapon vault item");

			CampMenu.Payload staleFree = menu.buyRequest(Facility.AMMO_RECYCLING_STATION.ordinal(), 3);
			helper.assertTrue(staleFree != null && staleFree.free(), "precondition: ammo station is first-free");
			ledger.claim(Facility.AMMO_RECYCLING_STATION);
			menu.accept(player, staleFree);
			helper.assertTrue(menu.responseCode() == CampMenu.STALE && balance(player) == 100L
							&& !menu.owned(Facility.AMMO_RECYCLING_STATION.ordinal()),
					"stale free quote refreshes instead of silently charging");

			CampMenu.Payload paid = menu.buyRequest(Facility.AMMO_RECYCLING_STATION.ordinal(), 4);
			helper.assertTrue(paid != null && !paid.free()
							&& paid.fee() == CampPurchases.STANDARD_FEE,
					"paid quote carries the shown amount");
			menu.accept(player, new CampMenu.Payload(paid.menuId(), paid.facility(), paid.session(),
					4, false, paid.fee() - 1));
			helper.assertTrue(menu.responseCode() == CampMenu.STALE && balance(player) == 100L
							&& !menu.owned(Facility.AMMO_RECYCLING_STATION.ordinal()),
					"paid purchase requires the exact confirmed amount");

			CampMenu.Payload confirmed = menu.buyRequest(Facility.AMMO_RECYCLING_STATION.ordinal(), 5);
			menu.accept(player, confirmed);
			helper.assertTrue(menu.responseCode() == CampMenu.SUCCESS
							&& balance(player) == 100L - CampPurchases.STANDARD_FEE
							&& menu.owned(Facility.AMMO_RECYCLING_STATION.ordinal()),
					"confirmed paid purchase succeeds once");
			menu.accept(player, confirmed);
			helper.assertTrue(balance(player) == 100L - CampPurchases.STANDARD_FEE
							&& menu.responseCode() == CampMenu.REJECTED,
					"replayed paid request is rejected");

			player.closeContainer();
			helper.useBlock(relative, player);
			var again = dev.g2xmc.block.CampTerminalBlock.campAt(server, level, absolute).orElseThrow();
			helper.assertTrue(again.campId().equals(camp.campId()) && ledger.camps().size() == 1,
					"re-opening is idempotent and keeps the same camp");
			player.closeContainer();
			BlockPos signal = relative.east();
			helper.setBlock(signal, G2Blocks.TRAVEL_BEACON);
			var market = relative.north();
			helper.setBlock(market, dev.g2xmc.workstation.WorkstationBlocks.MARKET);
			helper.assertFalse(dev.g2xmc.workstation.WorkstationMenu.openFor(player, helper.absolutePos(market)),
					"a station in an active camp must check its license");
			helper.assertFalse(CampMenu.openBeacon(player, helper.absolutePos(signal)), "a nearby beacon needs its own authorization");
			helper.useBlock(relative, player);
			var catalog = (CampMenu) player.containerMenu;
			for (int i = 3; i < 10; i++) {
				helper.assertTrue(catalog.available(i) && catalog.firstFree(i) && !catalog.owned(i)
						&& !catalog.travelOnly(), "independent license flags for " + i);
				catalog.accept(player, catalog.buyRequest(i, i + 1L));
				helper.assertTrue(catalog.owned(i) && catalog.responseCode() == CampMenu.SUCCESS
						&& !catalog.firstFree(i) && catalog.owned(1) && catalog.owned(2)
						&& !catalog.travelOnly(), "other licenses and terminal mode survive purchase " + i);
			}
			player.closeContainer();
			helper.assertTrue(dev.g2xmc.workstation.WorkstationMenu.openFor(player, helper.absolutePos(market)),
					"buying a license unlocks the actual station");
			player.closeContainer();
			helper.useBlock(signal, player);
			helper.assertTrue(player.containerMenu instanceof CampMenu beacon && beacon.travelOnly()
					&& beacon.stillValid(player), "standalone beacon opens travel only");
			var travel = (CampMenu) player.containerMenu;
			int reply = travel.replySerial();
			var forged = travel.buyRequest(Facility.WEAPON_VAULT.ordinal(), 1);
			if (forged != null) travel.accept(player, forged);
			helper.assertTrue(travel.replySerial() == reply, "beacon cannot buy facilities");
			helper.setBlock(signal, net.minecraft.world.level.block.Blocks.AIR);
			helper.assertFalse(travel.stillValid(player), "breaking beacon invalidates travel");
		} finally {
			player.closeContainer();
			server.getDataStorage().set(CampSavedData.TYPE, original);
		}
		helper.succeed();
	}

	private static long balance(ServerPlayer player) {
		return Economy.get(Profiles.get(player), CampPurchases.CURRENCY);
	}
}
