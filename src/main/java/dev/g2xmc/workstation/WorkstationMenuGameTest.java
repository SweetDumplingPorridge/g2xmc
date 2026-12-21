package dev.g2xmc.workstation;

import dev.g2xmc.block.TanukiShop;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Server-gate regressions for the shared workstation menu: stale windows,
 * forged sessions, replayed and duplicate submissions.
 */
public final class WorkstationMenuGameTest {
	private static BlockPos place(GameTestHelper helper, ServerPlayer player,
			BlockPos relative, WorkstationKind kind) {
		BlockPos absolute = helper.absolutePos(relative);
		helper.setBlock(relative, blockFor(kind));
		player.setPos(absolute.getX() + 0.5D, absolute.getY() + 0.5D, absolute.getZ() + 0.5D);
		return absolute;
	}

	private static net.minecraft.world.level.block.Block blockFor(WorkstationKind kind) {
		return switch (kind) {
			case MARKET -> WorkstationBlocks.MARKET;
			case WAREHOUSE -> WorkstationBlocks.WAREHOUSE;
			case RESPEC -> WorkstationBlocks.RESPEC;
			case WEAPON -> WorkstationBlocks.WEAPON;
			case ARMOR -> WorkstationBlocks.ARMOR;
			case BOARD -> WorkstationBlocks.BOARD;
		};
	}

	private static WorkstationMenu own(ServerPlayer player, BlockPos pos, int id,
			long token, WorkstationKind kind) {
		WorkstationMenu menu = new WorkstationMenu(id, player.getInventory(), token, player,
				kind.id(), pos, player.level().getBlockState(pos).getBlock());
		player.containerMenu = menu;
		return menu;
	}

	private static int occupied(ServerPlayer player) {
		int slots = player.getInventory().getContainerSize();
		int count = 0;
		for (int i = 0; i < slots; i++) {
			if (!player.getInventory().getItem(i).isEmpty()) {
				count++;
			}
		}
		return count;
	}

	@GameTest(maxTicks = 40)
	public void forgedSessionAndForeignWindowAreRejected(GameTestHelper helper) {
		ServerPlayer player = WorkstationGameTest.connectedPlayer(helper, "menu-owner");
		try {
			WorkstationGameTest.setAdmin(helper, player, true);
			BlockPos pos = place(helper, player, new BlockPos(2, 2, 2), WorkstationKind.WAREHOUSE);
			WorkstationMenu menu = own(player, pos, 11, 0x5EEDL, WorkstationKind.WAREHOUSE);

			helper.assertFalse(menu.accept(player,
							new WorkstationNetwork.Payload(11, WorkstationNetwork.PAGE, 0, 0x5EEDL + 1L, 1L)),
					"a forged session token must be rejected");
			helper.assertFalse(menu.accept(player,
							new WorkstationNetwork.Payload(12, WorkstationNetwork.PAGE, 0, 0x5EEDL, 1L)),
					"a request addressed to another container id must be rejected");
			helper.assertFalse(menu.accept(player,
							new WorkstationNetwork.Payload(11, 99, 0, 0x5EEDL, 1L)),
					"an unknown op must be rejected");
			helper.assertTrue(menu.accept(player,
							new WorkstationNetwork.Payload(11, WorkstationNetwork.PAGE, 0, 0x5EEDL, 1L)),
					"the first well-formed page request must be accepted, so the rejections above "
							+ "did not consume its sequence number");
		} finally {
			WorkstationGameTest.release(helper, player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void reopeningAMenuKillsTheOldWindow(GameTestHelper helper) {
		ServerPlayer player = WorkstationGameTest.connectedPlayer(helper, "menu-owner");
		try {
			WorkstationGameTest.setAdmin(helper, player, true);
			BlockPos pos = place(helper, player, new BlockPos(3, 2, 3), WorkstationKind.MARKET);
			WorkstationMenu first = own(player, pos, 21, 1001L, WorkstationKind.MARKET);
			WorkstationNetwork.Payload stale = first.pageRequest(0);
			helper.assertTrue(stale != null, "the first window must produce a request");
			WorkstationMenu second = own(player, pos, 22, 1002L, WorkstationKind.MARKET);

			helper.assertFalse(second.accept(player, stale),
					"a request from the replaced window must be dropped");
			helper.assertFalse(second.accept(player,
							new WorkstationNetwork.Payload(22, WorkstationNetwork.PAGE, 0, 1001L,
									first.applyRequest(0) == null ? 1L : 2L)),
					"the old session token must not work on the new window");
			WorkstationNetwork.Payload fresh = second.pageRequest(0);
			helper.assertTrue(fresh != null && second.accept(player, fresh),
					"the new window must still accept its own request");
		} finally {
			WorkstationGameTest.release(helper, player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void duplicateApplyCannotBuyTwiceInOneTick(GameTestHelper helper) {
		ServerPlayer player = WorkstationGameTest.connectedPlayer(helper, "menu-owner");
		try {
			WorkstationGameTest.setAdmin(helper, player, true);
			player.getInventory().clearContent();
			PlayerProfile profile = Profiles.get(player);
			profile.credits = Long.MAX_VALUE;
			BlockPos pos = place(helper, player, new BlockPos(4, 2, 4), WorkstationKind.MARKET);
			WorkstationMenu menu = own(player, pos, 31, 2002L, WorkstationKind.MARKET);
			int before = occupied(player);

			WorkstationNetwork.Payload first = menu.applyRequest(0);
			helper.assertTrue(first != null && menu.accept(player, first),
					"an affordable purchase must be accepted, offers=" + TanukiShop.size(player));
			helper.assertTrue(occupied(player) == before + 1,
					"the purchase must place exactly one stack, moved from " + before + " to "
							+ occupied(player));
			long creditsAfter = profile.credits;
			int afterFirst = occupied(player);

			helper.assertFalse(menu.accept(player, first),
					"the exact same packet must be rejected as a replay");
			WorkstationNetwork.Payload second = menu.applyRequest(0);
			helper.assertFalse(second != null && menu.accept(player, second),
					"a second apply in the same tick must hit the cooldown");
			helper.assertTrue(occupied(player) == afterFirst,
					"a duplicate apply must not create a second stack");
			helper.assertTrue(profile.credits == creditsAfter,
					"a duplicate apply must not charge again");
		} finally {
			WorkstationGameTest.release(helper, player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void distantOrBrokenWorkstationStopsAccepting(GameTestHelper helper) {
		ServerPlayer player = WorkstationGameTest.connectedPlayer(helper, "menu-owner");
		try {
			WorkstationGameTest.setAdmin(helper, player, true);
			BlockPos relative = new BlockPos(5, 2, 5);
			BlockPos pos = place(helper, player, relative, WorkstationKind.RESPEC);
			WorkstationMenu menu = own(player, pos, 41, 3003L, WorkstationKind.RESPEC);

			player.setPos(pos.getX() + 40.0D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
			helper.assertFalse(menu.stillValid(player), "distance must close the gate");
			helper.assertFalse(menu.accept(player,
							new WorkstationNetwork.Payload(41, WorkstationNetwork.PAGE, 0, 3003L, 1L)),
					"a request from out of range must be dropped");

			player.setPos(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
			helper.setBlock(relative, Blocks.AIR);
			helper.assertFalse(menu.stillValid(player), "a removed block must close the gate");
			helper.assertFalse(menu.accept(player,
							new WorkstationNetwork.Payload(41, WorkstationNetwork.PAGE, 0, 3003L, 2L)),
					"a request after the block was removed must be dropped");
		} finally {
			WorkstationGameTest.release(helper, player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void ordinaryPlayerIsRefusedByBothBlockEntrypointsAndForcedMenu(
			GameTestHelper helper) {
		ServerPlayer player = WorkstationGameTest.connectedPlayer(helper, "menu-ordinary-entry");
		try {
			WorkstationGameTest.setAdmin(helper, player, false);
			player.getInventory().clearContent();
			BlockPos relative = new BlockPos(2, 2, 2);

			for (WorkstationKind kind : WorkstationKind.values()) {
				BlockPos pos = place(helper, player, relative, kind);
				WorkstationBlock station = (WorkstationBlock) blockFor(kind);
				BlockState state = station.defaultBlockState();
				BlockHitResult hit = new BlockHitResult(
						Vec3.atCenterOf(pos), Direction.UP, pos, false);

				InteractionResult emptyHand = station.useWithoutItem(
						state, helper.getLevel(), pos, player, hit);
				helper.assertTrue(emptyHand == InteractionResult.FAIL,
						kind + ": an ordinary empty-hand block use must be refused, got "
								+ emptyHand);
				helper.assertTrue(player.containerMenu == player.inventoryMenu,
						kind + ": a refused empty-hand use must not open a menu");

				InteractionResult itemInHand = station.useItemOn(
						new ItemStack(Items.STONE), state, helper.getLevel(), pos, player,
						InteractionHand.MAIN_HAND, hit);
				helper.assertTrue(itemInHand == InteractionResult.FAIL,
						kind + ": an ordinary held-item block use must be refused, got "
								+ itemInHand);
				helper.assertTrue(player.containerMenu == player.inventoryMenu,
						kind + ": a refused held-item use must not open a menu");
			}

			BlockPos pos = place(helper, player, relative, WorkstationKind.MARKET);
			PlayerProfile profile = Profiles.get(player);
			profile.credits = Long.MAX_VALUE;
			WorkstationMenu menu = own(player, pos, 61, 0x0A11L, WorkstationKind.MARKET);
			int beforeCount = occupied(player);
			long beforeCredits = profile.credits;
			WorkstationNetwork.Payload page = menu.pageRequest(1);
			WorkstationNetwork.Payload apply = menu.applyRequest(0);
			helper.assertTrue(page != null && apply != null,
					"a forced server menu fixture must produce fresh requests");

			helper.assertFalse(menu.accept(player, page),
					"an ordinary player must not page a server-owned workstation menu");
			helper.assertFalse(menu.accept(player, apply),
					"an ordinary player must not apply a server-owned workstation menu action");
			helper.assertTrue(menu.responseCode() == WorkstationMenu.RESPONSE_NONE,
					"ordinary-player rejection must not report a successful response");
			helper.assertTrue(occupied(player) == beforeCount,
					"ordinary-player requests must not add items");
			helper.assertTrue(profile.credits == beforeCredits,
					"ordinary-player requests must not charge or credit the player");
		} finally {
			WorkstationGameTest.release(helper, player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void eightBlockBoundaryAndRevokedAdminRejectFreshRequests(
			GameTestHelper helper) {
		ServerPlayer player = WorkstationGameTest.connectedPlayer(helper, "menu-reach-revoked");
		try {
			WorkstationGameTest.setAdmin(helper, player, true);
			BlockPos pos = place(helper, player, new BlockPos(3, 2, 3), WorkstationKind.MARKET);

			player.setPos(pos.getX() + 8.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
			helper.assertTrue(WorkstationMenu.openFor(player, pos),
					"exactly eight blocks from the block centre must be allowed");
			WorkstationMenu menu = (WorkstationMenu) player.containerMenu;
			helper.assertTrue(menu.stillValid(player),
					"the exact-eight-block menu must stay valid");

			player.setPos(pos.getX() + 8.5101D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
			helper.assertFalse(menu.stillValid(player),
					"more than eight blocks from the block centre must invalidate the menu");
			WorkstationNetwork.Payload farPage = menu.pageRequest(1);
			helper.assertTrue(farPage != null, "the out-of-range request must be created");
			helper.assertFalse(menu.accept(player, farPage),
					"a fresh request from beyond eight blocks must be rejected");

			player.setPos(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
			helper.assertTrue(menu.stillValid(player),
					"returning inside reach must leave the existing menu valid");
			player.getInventory().clearContent();
			PlayerProfile profile = Profiles.get(player);
			profile.credits = Long.MAX_VALUE;
			int beforeCount = occupied(player);
			long beforeCredits = profile.credits;

			WorkstationGameTest.setAdmin(helper, player, false);
			helper.assertFalse(menu.stillValid(player),
					"revoking gamemaster permission must invalidate the existing menu");
			WorkstationNetwork.Payload revokedApply = menu.applyRequest(0);
			helper.assertTrue(revokedApply != null,
					"the revoked-admin request must be created");
			helper.assertFalse(menu.accept(player, revokedApply),
					"a fresh apply request after admin revocation must be rejected");
			helper.assertTrue(menu.responseCode() == WorkstationMenu.RESPONSE_NONE,
					"a revoked-admin request must not report a successful response");
			helper.assertTrue(occupied(player) == beforeCount,
					"a revoked-admin request must not add items");
			helper.assertTrue(profile.credits == beforeCredits,
					"a revoked-admin request must not change credits");
		} finally {
			WorkstationGameTest.release(helper, player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void forgedOutOfRangeRowIsRejectedWithoutConsumingSequence(
			GameTestHelper helper) {
		ServerPlayer player = WorkstationGameTest.connectedPlayer(helper, "menu-forged-row");
		try {
			WorkstationGameTest.setAdmin(helper, player, true);
			player.getInventory().clearContent();
			PlayerProfile profile = Profiles.get(player);
			profile.credits = Long.MAX_VALUE;
			BlockPos pos = place(helper, player, new BlockPos(4, 2, 4), WorkstationKind.MARKET);
			WorkstationMenu menu = own(player, pos, 71, 5005L, WorkstationKind.MARKET);
			int beforeCount = occupied(player);
			long beforeCredits = profile.credits;

			WorkstationNetwork.Payload forged = new WorkstationNetwork.Payload(
				71, WorkstationNetwork.APPLY, WorkstationMenu.PAGE_SIZE, 5005L, 1L, menu.quoteRevision());
			helper.assertTrue(forged.valid(),
					"the fixture must pass syntax validation so the row bound is exercised");
			helper.assertFalse(menu.accept(player, forged),
					"a row outside the twenty menu slots must be rejected");
			helper.assertTrue(menu.responseCode() == WorkstationMenu.RESPONSE_REJECTED,
					"an out-of-range row must report RESPONSE_REJECTED");
			helper.assertTrue(occupied(player) == beforeCount,
					"a forged row must not add items");
			helper.assertTrue(profile.credits == beforeCredits,
					"a forged row must not change credits");

			WorkstationNetwork.Payload fresh = menu.applyRequest(0);
			helper.assertTrue(fresh != null && menu.accept(player, fresh),
					"a rejected malformed row must not consume the next legitimate request number");
			helper.assertTrue(menu.responseCode() == WorkstationMenu.RESPONSE_OK,
					"the legitimate purchase after a forged row must succeed");
			helper.assertTrue(occupied(player) == beforeCount + 1,
					"the legitimate purchase must add exactly one stack");
		} finally {
			WorkstationGameTest.release(helper, player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void staleQuoteClickIsRejectedAfterRefresh(GameTestHelper helper) {
		ServerPlayer player = WorkstationGameTest.connectedPlayer(helper, "quote1");
		try {
			WorkstationGameTest.setAdmin(helper, player, true);
			Profiles.get(player).credits = Long.MAX_VALUE;
			BlockPos pos = place(helper, player, new BlockPos(3, 2, 3), WorkstationKind.MARKET);
			WorkstationMenu menu = own(player, pos, 41, 4004L, WorkstationKind.MARKET);
			WorkstationNetwork.Payload oldClick = menu.applyRequest(0);
			helper.assertTrue(oldClick != null && oldClick.quote() > 0,
					"menu must expose the displayed quote");
			helper.assertTrue(menu.accept(player, menu.pageRequest(0)),
					"same-page refresh must rebuild the displayed quote");
			int before = occupied(player);
			WorkstationNetwork.Payload staleQuote = new WorkstationNetwork.Payload(
					menu.containerId, WorkstationNetwork.APPLY, 0, 4004L, 99L,
					oldClick.quote());
			helper.assertFalse(menu.accept(player, staleQuote),
					"a click bound to the pre-refresh quote must be rejected");
			helper.assertTrue(occupied(player) == before,
					"stale-quote rejection must not move an item");
			WorkstationNetwork.Payload fresh = menu.applyRequest(0);
			helper.assertTrue(fresh != null && fresh.quote() > oldClick.quote()
					&& menu.accept(player, fresh),
					"a click bound to the refreshed quote must still work");
		} finally {
			WorkstationGameTest.release(helper, player);
		}
		helper.succeed();
	}
}
