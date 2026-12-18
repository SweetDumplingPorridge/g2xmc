package dev.g2xmc.player;

import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

/** D123: real server menu, ledger-backed idempotent request, overflow guard, read-only slots. */
public final class DisassemblyMenuGameTest {
	@GameTest(maxTicks = 60)
	public void menuRequestUsesLedgerAndReplaysWithoutDoubleCredit(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		Profiles.setLedger(player, new DisassemblyLedger());
		Profiles.get(player).scrap = 0;
		try {
			player.getInventory().setItem(0, new ItemStack(G2Items.JUNK_VALUABLE, 1));
			helper.assertTrue(DisassemblyMenu.openFor(player), "the workstation menu must open");
			DisassemblyMenu menu = (DisassemblyMenu) player.containerMenu;
			helper.assertTrue(menu.getSlot(0).getItem().is(G2Items.JUNK_VALUABLE),
					"the read-only menu slot must expose the real inventory stack");
			menu.clicked(0, 0, ContainerInput.PICKUP, player);
			helper.assertTrue(menu.getCarried().isEmpty()
							&& player.getInventory().getItem(0).getCount() == 1,
					"menu clicks must not move items");

			var request = menu.disassembleRequest(0);
			helper.assertTrue(request != null && request.valid(), "menu must build a valid request");
			helper.assertTrue(menu.accept(player, request), "a valid first request must dismantle");
			helper.assertTrue(player.getInventory().getItem(0).isEmpty()
							&& Profiles.get(player).scrap == 5L,
					"one junk item must become exactly five scrap");
			int dismantledCode = Disassembly.Status.DISMANTLED.ordinal() + 1;
			helper.assertTrue(menu.responseCode() == dismantledCode,
					"response must report DISMANTLED, got " + menu.responseCode());
			helper.assertTrue(menu.accept(player, request), "a replayed request must return the receipt");
			int replayedCode = Disassembly.Status.REPLAYED.ordinal() + 1;
			helper.assertTrue(menu.responseCode() == replayedCode,
					"a replay must report REPLAYED, got " + menu.responseCode());
			helper.assertTrue(Profiles.get(player).scrap == 5L,
					"a repeated request must not credit twice, was " + Profiles.get(player).scrap);

			// Overflow guard: MAX-1 rejects with item and balance unchanged; MAX-5 succeeds.
			player.getInventory().setItem(0, new ItemStack(G2Items.JUNK_VALUABLE, 1));
			Profiles.get(player).scrap = Long.MAX_VALUE - 1L;
			var fullRequest = menu.disassembleRequest(0);
			helper.assertFalse(menu.accept(player, fullRequest),
					"a balance unable to hold 5 must reject the menu request");
			helper.assertTrue(menu.responseCode() == Disassembly.Status.BALANCE_FULL.ordinal() + 1,
					"response must report BALANCE_FULL, got " + menu.responseCode());
			helper.assertTrue(player.getInventory().getItem(0).getCount() == 1
							&& Profiles.get(player).scrap == Long.MAX_VALUE - 1L,
					"the refused overflow request must not consume or change balance");

			Profiles.get(player).scrap = Long.MAX_VALUE - 5L;
			var exactRequest = menu.disassembleRequest(0);
			helper.assertTrue(menu.accept(player, exactRequest),
					"MAX-5 must accept a 5-scrap dismantle");
			helper.assertTrue(player.getInventory().getItem(0).isEmpty()
							&& Profiles.get(player).scrap == Long.MAX_VALUE,
					"MAX-5 must deduct the item and credit exactly 5 to MAX");

			player.closeContainer();
			helper.succeed();
		} finally {
			Profiles.setLedger(player, new DisassemblyLedger());
			player.getInventory().clearContent();
		}
	}
}
