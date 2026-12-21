package dev.g2xmc.gametest;

import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;

import dev.g2xmc.player.Economy;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.world.camp.CampPurchases;
import dev.g2xmc.world.camp.CampSavedData;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import dev.g2xmc.world.camp.FacilityAuthorization.FeeKind;
import dev.g2xmc.world.camp.FacilityGift;
import dev.g2xmc.world.camp.FacilitySettlement;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * Restart and failure-injection coverage for camp purchases.
 *
 * <p>Each case builds its own ledger, injects a failure through the public
 * {@link CampPurchases#buy} seam, and then reloads through the save codec. Recovery is
 * driven twice to prove that a completed settlement is not replayed into a second
 * charge, authorization or gift.
 */
public final class CampRecoveryGameTest {
	private enum Failure {
		PAYMENT,
		AUTHORIZATION,
		GIFT_BEFORE,
		GIFT_AFTER
	}

	@GameTest(maxTicks = 60)
	public void aGiftFailureBeforeDropIsRecoveredOnceAcrossReload(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		MinecraftServer server = level.getServer();
		int x = 88;
		int y = 64;
		int z = 88;
		clearGifts(level, x, y, z);
		try {
			ServerPlayer player = payer(helper, 100);
			CampSavedData data = new CampSavedData();
			CampSavedData.Camp camp = data.registerCamp(level.dimension(), x, y, z);
			UUID settlement = UUID.randomUUID();
			helper.assertTrue(FacilityGift.isGiftDue(server, camp, Facility.AMMO_RECYCLING_STATION),
					"precondition: a free first purchase owes the ammo press");
			helper.assertTrue(data.claimed().isEmpty(),
					"precondition: the world first-free entitlement is unused");

			expectFailure(() -> CampPurchases.buy(server, data, player, settlement,
					camp.campId(), Facility.AMMO_RECYCLING_STATION, failing(Failure.GIFT_BEFORE)),
					"a failure before the gift step should escape the purchase");

			CampSavedData.Receipt stopped = data.receipt(settlement).orElseThrow();
			helper.assertTrue(stopped.authorized() && stopped.giftDue(),
					"the free authorization landed before the gift failure");
			helper.assertFalse(stopped.giftDone() || stopped.complete(),
					"the gift step and completion must still be pending");
			helper.assertTrue(data.claimed().contains(Facility.AMMO_RECYCLING_STATION),
					"the first-free entitlement was consumed exactly with authorization");
			helper.assertTrue(balance(player) == 100, "a first-free purchase charges nothing");
			helper.assertTrue(giftCount(level, x, y, z) == 0,
					"no gift entity exists before recovery");

			CampSavedData reloaded = data.roundTrip();
			int completed = CampPurchases.recoverFor(server, reloaded,
					player.getUUID(), player);
			helper.assertTrue(completed == 1,
					"recovery must finish the interrupted purchase, got " + completed);
			CampSavedData.Receipt done = reloaded.receipt(settlement).orElseThrow();
			helper.assertTrue(done.authorized() && done.giftDone() && done.complete(),
					"recovery must complete authorization, gift and receipt");
			helper.assertTrue(reloaded.authorized(camp.campId())
							.contains(Facility.AMMO_RECYCLING_STATION),
					"the camp owns the purchased facility after recovery");
			helper.assertTrue(balance(player) == 100,
					"recovery must not charge a free purchase");
			helper.assertTrue(giftCount(level, x, y, z) == 1,
					"recovery must drop exactly one ammo press");

			CampSavedData saved = reloaded.roundTrip();
			int replay = CampPurchases.recoverFor(server, saved, player.getUUID(), player);
			helper.assertTrue(replay == 0,
					"a second pass after the completed receipt was loaded does nothing, got " + replay);
			CampPurchases.Result retried = CampPurchases.buy(server, saved, player,
					settlement, camp.campId(), Facility.AMMO_RECYCLING_STATION, null);
			helper.assertTrue(retried instanceof CampPurchases.Bought,
					"reusing the settled id returns the original purchase, got " + retried);
			helper.assertTrue(balance(player) == 100,
					"the settled-id replay must not charge");
			helper.assertTrue(giftCount(level, x, y, z) == 1,
					"the settled-id replay must not drop a second gift");
			helper.succeed();
		} finally {
			clearGifts(level, x, y, z);
		}
	}

	@GameTest(maxTicks = 60)
	public void aGiftFailureAfterDropDoesNotDuplicateTheGift(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		MinecraftServer server = level.getServer();
		int x = 96;
		int y = 64;
		int z = 96;
		clearGifts(level, x, y, z);
		try {
			ServerPlayer player = payer(helper, 100);
			CampSavedData data = new CampSavedData();
			CampSavedData.Camp camp = data.registerCamp(level.dimension(), x, y, z);
			UUID settlement = UUID.randomUUID();
			helper.assertTrue(FacilityGift.isGiftDue(server, camp, Facility.AMMO_RECYCLING_STATION),
					"precondition: a free first purchase owes the ammo press");

			expectFailure(() -> CampPurchases.buy(server, data, player, settlement,
					camp.campId(), Facility.AMMO_RECYCLING_STATION, failing(Failure.GIFT_AFTER)),
					"a failure after the gift step should escape the purchase");

			CampSavedData.Receipt stopped = data.receipt(settlement).orElseThrow();
			helper.assertTrue(stopped.authorized() && stopped.giftDone(),
					"authorization and the gift flag landed");
			helper.assertFalse(stopped.complete(),
					"the failure after the gift must leave completion pending");
			helper.assertTrue(balance(player) == 100,
					"a first-free purchase charges nothing");
			helper.assertTrue(giftCount(level, x, y, z) == 1,
					"the failed attempt already dropped one gift");

			CampSavedData reloaded = data.roundTrip();
			int completed = CampPurchases.recoverFor(server, reloaded,
					player.getUUID(), player);
			helper.assertTrue(completed == 1,
					"recovery must finish the post-gift failure, got " + completed);
			CampSavedData.Receipt done = reloaded.receipt(settlement).orElseThrow();
			helper.assertTrue(done.authorized() && done.giftDone() && done.complete(),
					"recovery completes the original receipt");
			helper.assertTrue(balance(player) == 100,
					"recovery must not charge");
			helper.assertTrue(giftCount(level, x, y, z) == 1,
					"recovery must not duplicate a gift whose flag already landed");

			CampSavedData saved = reloaded.roundTrip();
			helper.assertTrue(CampPurchases.recoverFor(server, saved,
					player.getUUID(), player) == 0,
					"a completed loaded receipt has nothing left to recover");
			helper.assertTrue(CampPurchases.buy(server, saved, player, settlement,
					camp.campId(), Facility.AMMO_RECYCLING_STATION, null)
					instanceof CampPurchases.Bought,
					"the same settled id is a replay, not a new purchase");
			helper.assertTrue(balance(player) == 100,
					"the replay must not charge");
			helper.assertTrue(giftCount(level, x, y, z) == 1,
					"the replay must not drop a second gift");
			// Only the spawned item persisted. Both the profile and the world lost the markers.
			Profiles.get(player).campGifts.clear();
			var entityOnly = data.roundTrip();
			entityOnly.putReceipt(new CampSavedData.Receipt(settlement, entityOnly.worldId(), camp.campId(),
					stopped.facility(), player.getUUID(), stopped.kind(), 0L, true, true, true, false, false));
			helper.assertTrue(CampPurchases.recoverFor(server, entityOnly, player.getUUID(), player) == 1
					&& giftCount(level, x, y, z) == 1 && entityOnly.receipt(settlement).orElseThrow().giftDone(),
					"a loaded gift entity repairs both missing markers without spawning a duplicate");
			// World lost the gift marker, player collected the drop before the crash.
			clearGifts(level, x, y, z);
			var rollback = data.roundTrip();
			rollback.putReceipt(new CampSavedData.Receipt(settlement, rollback.worldId(), camp.campId(),
					stopped.facility(), player.getUUID(), stopped.kind(), 0L, true, true, true, false, false));
			helper.assertTrue(CampPurchases.recoverFor(server, rollback, player.getUUID(), player) == 1
					&& giftCount(level, x, y, z) == 0 && rollback.receipt(settlement).orElseThrow().giftDone(),
					"losing the world gift flag must not reissue a collected gift");
			helper.succeed();
		} finally {
			clearGifts(level, x, y, z);
		}
	}

	@GameTest(maxTicks = 60)
	public void aLostWorldReceiptIsRebuiltWithoutChargingTwice(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		MinecraftServer server = level.getServer();
		ServerPlayer player = payer(helper, 100);
		CampSavedData data = new CampSavedData();
		data.claim(Facility.WEAPON_VAULT);
		CampSavedData.Camp camp = data.registerCamp(level.dimension(), 104, 64, 104);
		UUID settlement = UUID.randomUUID();
		long fee = CampPurchases.STANDARD_FEE;

		expectFailure(() -> CampPurchases.buy(server, data, player, settlement,
				camp.campId(), Facility.WEAPON_VAULT, failing(Failure.AUTHORIZATION)),
				"a failure before authorization should escape the purchase");

		helper.assertTrue(balance(player) == 100 - fee,
				"precondition: the charge landed before the failure");
		CampSavedData.Receipt stopped = data.receipt(settlement).orElseThrow();
		helper.assertTrue(stopped.paid() && !stopped.authorized() && !stopped.complete(),
				"precondition: paid, not authorized, not complete");
		PlayerProfile profile = Profiles.get(player);
		helper.assertTrue(profile.hasSettled(settlement),
				"precondition: the player save records the charge");
		helper.assertTrue(profile.pending.stream()
						.anyMatch(p -> p.settlementId().equals(settlement)),
				"precondition: the player save records what the charge bought");
		helper.assertTrue(data.forgetReceipt(settlement),
				"precondition: the world receipt write is lost");

		CampSavedData reloaded = data.roundTrip();
		helper.assertTrue(reloaded.receipt(settlement).isEmpty(),
				"precondition: the reloaded world has no receipt");
		CampSavedData rollback = reloaded.roundTrip();
		int completed = CampPurchases.recoverFor(server, reloaded,
				player.getUUID(), player);
		helper.assertTrue(completed == 1,
				"the pending charge must rebuild and finish the receipt, got " + completed);
		CampSavedData.Receipt rebuilt = reloaded.receipt(settlement).orElseThrow();
		helper.assertTrue(rebuilt.paid() && rebuilt.authorized() && rebuilt.complete(),
				"the rebuilt receipt carries every landed step");
		helper.assertTrue(rebuilt.facility() == Facility.WEAPON_VAULT
						&& rebuilt.fee() == fee,
				"the rebuilt receipt keeps the original purchase content");
		helper.assertTrue(reloaded.authorized(camp.campId())
						.contains(Facility.WEAPON_VAULT),
				"the rebuilt authorization grants the facility");
		helper.assertTrue(balance(player) == 100 - fee,
				"rebuilding must not charge again");
		helper.assertTrue(profile.pending.stream()
						.anyMatch(p -> p.settlementId().equals(settlement)),
				"the pending intent survives until a loaded receipt confirms it");

		CampSavedData saved = reloaded.roundTrip();
		int second = CampPurchases.recoverFor(server, saved,
				player.getUUID(), player);
		helper.assertTrue(second == 0,
				"the loaded complete receipt confirms the purchase without work, got " + second);
		helper.assertTrue(balance(player) == 100 - fee,
				"confirmation must not charge again, got " + balance(player));
		helper.assertTrue(profile.pending.stream()
						.noneMatch(p -> p.settlementId().equals(settlement)),
				"a receipt complete in the loaded save clears the pending intent");
		helper.assertTrue(CampPurchases.buy(server, saved, player, settlement,
				camp.campId(), Facility.WEAPON_VAULT, null)
				instanceof CampPurchases.Bought,
				"replaying the settled id returns the original receipt");
		helper.assertTrue(balance(player) == 100 - fee,
				"the post-recovery replay must not charge");
		helper.assertTrue(CampPurchases.recoverFor(server, rollback, player.getUUID(), player) == 1
						&& rollback.authorized(camp.campId()).contains(Facility.WEAPON_VAULT)
						&& balance(player) == 100 - fee,
				"even after confirmation a world rollback recovers from payment history");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void anUnpaidIntentReservesBalanceAcrossReload(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		MinecraftServer server = level.getServer();
		ServerPlayer player = payer(helper, 50);
		CampSavedData data = new CampSavedData();
		data.claim(Facility.WEAPON_VAULT);
		data.claim(Facility.AMMO_RECYCLING_STATION);
		CampSavedData.Camp first = data.registerCamp(level.dimension(), 112, 64, 112);
		CampSavedData.Camp second = data.registerCamp(level.dimension(), 120, 64, 120);
		UUID settlement = UUID.randomUUID();
		long fee = CampPurchases.STANDARD_FEE;

		expectFailure(() -> CampPurchases.buy(server, data, player, settlement,
				first.campId(), Facility.WEAPON_VAULT, failing(Failure.PAYMENT)),
				"a failure before payment should leave the intent durable");

		PlayerProfile profile = Profiles.get(player);
		helper.assertTrue(balance(player) == 50,
				"precondition: the failed payment did not debit");
		CampSavedData.Receipt stopped = data.receipt(settlement).orElseThrow();
		helper.assertTrue(!stopped.paid() && !stopped.authorized() && !stopped.complete(),
				"precondition: all effects are still pending");
		helper.assertTrue(CampPurchases.spokenFor(data, profile, player.getUUID()) == fee,
				"the unpaid paid intent must reserve its full fee");

		CampSavedData reloaded = data.roundTrip();
		helper.assertTrue(CampPurchases.spokenFor(reloaded, profile,
				player.getUUID()) == fee,
				"the reservation is derived from durable intents and survives reload");
		UUID blocked = UUID.randomUUID();
		CampPurchases.Result refused = CampPurchases.buy(server, reloaded, player,
				blocked, second.campId(), Facility.AMMO_RECYCLING_STATION, null);
		helper.assertTrue(refused instanceof CampPurchases.Refused,
				"balance 50 minus reserved 40 cannot cover another 40, got " + refused);
		helper.assertTrue(balance(player) == 50,
				"a refused purchase leaves the balance untouched");
		helper.assertTrue(reloaded.receipt(blocked).isEmpty(),
				"a refused purchase records no intent");

		int completed = CampPurchases.recoverFor(server, reloaded,
				player.getUUID(), player);
		helper.assertTrue(completed == 1,
				"recovery charges and authorizes the reserved intent once, got " + completed);
		helper.assertTrue(balance(player) == 10,
				"recovery takes the reserved fee exactly once, got " + balance(player));
		helper.assertTrue(profile.hasSettled(settlement),
				"the recovered charge is recorded in the player save");
		CampSavedData.Receipt done = reloaded.receipt(settlement).orElseThrow();
		helper.assertTrue(done.paid() && done.authorized() && done.complete(),
				"the recovered receipt is finished");
		helper.assertTrue(reloaded.authorized(first.campId())
						.contains(Facility.WEAPON_VAULT),
				"the recovered authorization lands on the first camp");
		helper.assertTrue(CampPurchases.spokenFor(reloaded, profile,
				player.getUUID()) == 0,
				"a charged intent no longer reserves balance");

		CampSavedData saved = reloaded.roundTrip();
		int replay = CampPurchases.recoverFor(server, saved,
				player.getUUID(), player);
		helper.assertTrue(replay == 0,
				"a second pass after reload has nothing to charge, got " + replay);
		helper.assertTrue(balance(player) == 10,
				"the second pass must not charge again, got " + balance(player));
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void aCampInAnotherDimensionIsRejectedWithoutSideEffects(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		MinecraftServer server = level.getServer();
		ServerPlayer player = payer(helper, 100);
		CampSavedData data = new CampSavedData();
		data.claim(Facility.WEAPON_VAULT);
		ResourceKey<Level> otherDimension =
				level.dimension().equals(Level.NETHER) ? Level.END : Level.NETHER;
		CampSavedData.Camp remote = data.registerCamp(otherDimension, 128, 64, 128);
		UUID settlement = UUID.randomUUID();

		CampPurchases.Result rejected = CampPurchases.buy(server, data, player,
				settlement, remote.campId(), Facility.WEAPON_VAULT, null);
		helper.assertTrue(rejected instanceof CampPurchases.Rejected,
				"a remote-dimension camp must be rejected, got " + rejected);
		helper.assertTrue(((CampPurchases.Rejected) rejected).reason()
						== CampPurchases.Rejection.CAMP_IN_OTHER_DIMENSION,
				"the rejection must name the dimension mismatch");
		helper.assertTrue(balance(player) == 100,
				"a rejected cross-dimension purchase must not charge");
		helper.assertTrue(data.receipt(settlement).isEmpty(),
				"a rejected purchase must not create an intent");
		helper.assertTrue(data.authorized(remote.campId()).isEmpty(),
				"a rejected purchase must not authorize the remote camp");
		helper.assertTrue(CampPurchases.spokenFor(data, Profiles.get(player),
				player.getUUID()) == 0,
				"a rejected purchase must not reserve balance");

		CampSavedData reloaded = data.roundTrip();
		helper.assertTrue(reloaded.camp(remote.campId()).orElseThrow()
						.dimension().equals(otherDimension),
				"the remote camp keeps its dimension across reload");
		CampPurchases.Result afterReload = CampPurchases.buy(server, reloaded, player,
				settlement, remote.campId(), Facility.WEAPON_VAULT, null);
		helper.assertTrue(afterReload instanceof CampPurchases.Rejected rejectedAgain
						&& rejectedAgain.reason()
						== CampPurchases.Rejection.CAMP_IN_OTHER_DIMENSION,
				"the same dimension rule applies after reload, got " + afterReload);
		helper.assertTrue(balance(player) == 100,
				"the reloaded rejection still must not charge");

		CampSavedData.Camp local = reloaded.registerCamp(level.dimension(),
				136, 64, 136);
		UUID localSettlement = UUID.randomUUID();
		CampPurchases.Result bought = CampPurchases.buy(server, reloaded, player,
				localSettlement, local.campId(), Facility.WEAPON_VAULT, null);
		helper.assertTrue(bought instanceof CampPurchases.Bought,
				"the same ledger still permits a camp in the player's dimension, got " + bought);
		helper.assertTrue(balance(player) == 100 - CampPurchases.STANDARD_FEE,
				"the valid local purchase charges the standard fee once");
		helper.assertTrue(reloaded.authorized(local.campId())
						.contains(Facility.WEAPON_VAULT),
				"the valid local purchase authorizes only its own camp");
		helper.assertTrue(reloaded.authorized(remote.campId()).isEmpty(),
				"the remote camp remains unauthorized");
		helper.succeed();
	}

	private static ServerPlayer payer(GameTestHelper helper, long credits) {
		return SliceGameTest.campPayer(helper, credits);
	}

	private static long balance(ServerPlayer player) {
		return Economy.get(Profiles.get(player), CampPurchases.CURRENCY);
	}

	private static void expectFailure(Runnable call, String what) {
		try {
			call.run();
		} catch (IllegalStateException expected) {
			if (!expected.getMessage().startsWith("camp recovery test:")) throw expected;
			return;
		}
		throw new AssertionError(what);
	}

	private static UnaryOperator<FacilitySettlement.Effects> failing(Failure point) {
		return inner -> new FacilitySettlement.Effects() {
			@Override
			public boolean paymentApplied(FacilitySettlement.Record record) {
				return inner.paymentApplied(record);
			}

			@Override
			public void applyPayment(FacilitySettlement.Record record) {
				if (point == Failure.PAYMENT) {
					throw new IllegalStateException("camp recovery test: failure before payment");
				}
				inner.applyPayment(record);
			}

			@Override
			public boolean authorizationApplied(UUID settlementId) {
				return inner.authorizationApplied(settlementId);
			}

			@Override
			public void applyAuthorization(FacilitySettlement.Record record) {
				if (point == Failure.AUTHORIZATION) {
					throw new IllegalStateException("camp recovery test: failure before authorization");
				}
				inner.applyAuthorization(record);
			}

			@Override
			public boolean giftApplied(UUID settlementId) {
				return inner.giftApplied(settlementId);
			}

			@Override
			public void applyGift(FacilitySettlement.Record record) {
				if (point == Failure.GIFT_BEFORE) {
					throw new IllegalStateException("camp recovery test: failure before gift");
				}
				inner.applyGift(record);
				if (point == Failure.GIFT_AFTER) {
					throw new IllegalStateException("camp recovery test: failure after gift");
				}
			}
		};
	}

	private static List<ItemEntity> gifts(ServerLevel level, int x, int y, int z) {
		AABB box = new AABB(x - 2.0, y - 1.0, z - 2.0, x + 3.0, y + 4.0, z + 3.0);
		return level.getEntitiesOfClass(ItemEntity.class, box,
				entity -> !entity.isRemoved()
						&& entity.getItem().is(G2Blocks.AMMO_PRESS_ITEM));
	}

	private static int giftCount(ServerLevel level, int x, int y, int z) {
		return gifts(level, x, y, z).size();
	}

	private static void clearGifts(ServerLevel level, int x, int y, int z) {
		for (ItemEntity gift : gifts(level, x, y, z)) {
			gift.discard();
		}
	}
}
