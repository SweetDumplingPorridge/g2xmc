package dev.g2xmc.workstation;

import dev.g2xmc.block.TanukiShop;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;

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
}
