package dev.g2xmc.gametest;

import java.util.Optional;

import dev.g2xmc.player.Economy;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.world.camp.CampMenu;
import dev.g2xmc.world.camp.CampPurchases;
import dev.g2xmc.world.camp.CampSavedData;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;

/**
 * End-to-end coverage for a non-default saved camp fee.
 *
 * <p>98305 is {@code 0x00017FFF}: the low signed short is 32767 and the high short is 1,
 * so a single DataSlot would truncate it. The ledger is loaded through the real NBT
 * codec, opened in the real menu, paid through the menu's server entry, and reloaded.
 */
public final class CampStandardFeeGameTest {
	private static final long FEE = 98_305L;

	@GameTest(maxTicks = 80)
	public void aNonDefaultFeeFlowsFromSaveThroughMenuPurchaseAndReload(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		MinecraftServer server = level.getServer();
		ServerPlayer player = SliceGameTest.campPayer(helper, 100_000L);
		Facility facility = Facility.WEAPON_VAULT;

		BlockPos relative = new BlockPos(2, 1, 2);
		BlockPos absolute = helper.absolutePos(relative);
		player.setPos(absolute.getX() + 0.5, absolute.getY() + 1, absolute.getZ() + 0.5);
		helper.setBlock(relative, G2Blocks.CAMP_TERMINAL);

		CompoundTag tag = new CompoundTag();
		tag.putLong("standard_fee", FEE);
		CampSavedData saved = CampSavedData.TYPE.codec()
				.parse(NbtOps.INSTANCE, tag).result().orElseThrow();
		saved.claim(facility);
		CampSavedData.Camp camp = saved.registerCamp(level.dimension(),
				absolute.getX(), absolute.getY(), absolute.getZ());
		CampSavedData ledger = saved.roundTrip();
		helper.assertTrue(ledger.standardFee() == FEE,
				"precondition: 98305 survives the save codec");

		var list = server.getPlayerList();
		list.op(player.nameAndId(), Optional.of(LevelBasedPermissionSet.GAMEMASTER), Optional.empty());
		// This synchronous test must restore the shared GameTest world's exact ledger.
		CampSavedData original = CampPurchases.data(server);
		try {
			server.getDataStorage().set(CampSavedData.TYPE, ledger);
			helper.assertTrue(CampMenu.openFor(player, absolute, camp.campId()),
					"the real menu opens against the loaded ledger");
			helper.assertTrue(player.containerMenu instanceof CampMenu,
					"the player owns the camp purchase menu");
			CampMenu menu = (CampMenu) player.containerMenu;
			helper.assertTrue(menu.price(facility.ordinal()) == FEE,
					"the menu shows the saved 98305 price, got " + menu.price(facility.ordinal()));
			helper.assertTrue(!menu.firstFree(facility.ordinal()),
					"precondition: this facility is a paid purchase");

			long before = balance(player);
			CampMenu.Payload request = menu.buyRequest(facility.ordinal(), 1);
			helper.assertTrue(request != null && !request.free(),
					"the menu builds a paid purchase request");
			menu.accept(player, request);

			helper.assertTrue(menu.responseCode() == CampMenu.SUCCESS,
					"the server accepts the 98305 purchase, got " + menu.responseCode());
			helper.assertTrue(balance(player) == before - FEE,
					"the player pays exactly 98305, balance is " + balance(player));
			helper.assertTrue(menu.owned(facility.ordinal()),
					"the purchase authorizes the facility");
			CampSavedData.Receipt receipt = ledger.receipts().stream()
					.filter(r -> r.campId().equals(camp.campId()))
					.findFirst().orElseThrow();
			helper.assertTrue(receipt.fee() == FEE && receipt.paid()
							&& receipt.authorized() && receipt.complete(),
					"the receipt records the 98305 fee and every completed step");

			CampSavedData reloaded = ledger.roundTrip();
			helper.assertTrue(reloaded.standardFee() == FEE,
					"the non-default fee survives reload");
			CampSavedData.Receipt restored = reloaded.receipt(receipt.settlementId()).orElseThrow();
			helper.assertTrue(restored.fee() == FEE && restored.complete(),
					"the 98305 receipt survives reload");
			helper.assertTrue(reloaded.authorized(camp.campId()).contains(facility),
					"the authorization survives reload");

			long after = balance(player);
			helper.assertTrue(CampPurchases.recoverFor(server, reloaded,
					player.getUUID(), player) == 0,
					"a loaded completed receipt needs no recovery");
			helper.assertTrue(balance(player) == after,
					"recovery must not charge the 98305 fee again");
		} finally {
			server.getDataStorage().set(CampSavedData.TYPE, original);
			player.closeContainer();
			list.deop(player.nameAndId());
		}
		helper.succeed();
	}

	private static long balance(ServerPlayer player) {
		return Economy.get(Profiles.get(player), CampPurchases.CURRENCY);
	}
}
