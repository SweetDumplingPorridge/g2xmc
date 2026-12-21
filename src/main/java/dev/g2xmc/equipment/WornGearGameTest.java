package dev.g2xmc.equipment;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import dev.g2xmc.stats.StatChannel;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * WP4 authoritative worn-slot aggregation and net-zero checks.
 *
 * <p>Uses the fixed GearFactory.create contract. No assertion depends on
 * hard-coded item affix values.
 */
public final class WornGearGameTest {
	private static final long SEED = 0x5EEDL;
	private static final double EPSILON = 1e-9;

	private record Piece(int globalId, ItemStack stack) {
	}

	private static Piece piece(int globalId, long seed) {
		return new Piece(globalId, GearFactory.create(globalId, seed));
	}

	private static void clear(ServerPlayer player) {
		for (EquipmentSlot slot : new EquipmentSlot[] {
				EquipmentSlot.MAINHAND,
				EquipmentSlot.OFFHAND,
				EquipmentSlot.HEAD,
				EquipmentSlot.CHEST,
				EquipmentSlot.LEGS,
				EquipmentSlot.FEET,
		}) {
			player.setItemSlot(slot, ItemStack.EMPTY);
		}
		player.setAttached(GearSlots.ATTACHMENT, GearSlots.empty());
	}

	private static void put(GameTestHelper helper, ServerPlayer player, int slot, Piece piece) {
		helper.assertTrue(GearSlots.replace(player, slot, piece.stack()),
				"fixture must install catalogue item " + piece.globalId()
						+ " into custom gear slot " + slot);
	}

	private static void assertEmpty(GameTestHelper helper, Map<?, Double> actual, String label) {
		helper.assertTrue(actual.isEmpty(), label + " must be empty, got " + actual);
	}

	private static void assertAllEmpty(GameTestHelper helper, ServerPlayer player, String label) {
		assertEmpty(helper, WornGear.raw(player), label + " raw");
		assertEmpty(helper, WornGear.stats(player), label + " stats");
		assertEmpty(helper, WornGear.attributes(player), label + " attributes");
	}

	private static void assertClose(GameTestHelper helper, Map<?, Double> expected,
			Map<?, Double> actual, String label) {
		helper.assertTrue(expected.keySet().equals(actual.keySet()),
				label + ": keys must match; expected " + expected.keySet()
						+ ", got " + actual.keySet());
		for (Map.Entry<?, Double> entry : expected.entrySet()) {
			Double actualValue = actual.get(entry.getKey());
			if (actualValue == null) {
				helper.fail(label + ": missing key " + entry.getKey());
				return;
			}
			double difference = Math.abs(entry.getValue() - actualValue);
			helper.assertTrue(Double.isFinite(difference) && difference <= EPSILON,
					label + ": key " + entry.getKey() + " expected " + entry.getValue()
							+ ", got " + actualValue);
		}
	}

	private static void putRaw(Map<Integer, Double> out, Map<Integer, Double> addition) {
		for (Map.Entry<Integer, Double> entry : addition.entrySet()) {
			double sum = out.getOrDefault(entry.getKey(), 0.0) + entry.getValue();
			if (sum == 0.0) {
				out.remove(entry.getKey());
			} else {
				out.put(entry.getKey(), sum);
			}
		}
	}

	private static Map<Integer, Double> sumRaw(List<Piece> pieces) {
		TreeMap<Integer, Double> out = new TreeMap<>();
		for (Piece piece : pieces) {
			putRaw(out, GearFactory.raw(piece.stack()));
		}
		return out;
	}

	private static Map<Integer, Double> expectedRaw(List<Piece> pieces) {
		Map<Integer, Double> out = sumRaw(pieces);
		List<Integer> bonusIds = new ArrayList<>();
		for (Piece piece : pieces) {
			bonusIds.add(piece.globalId());
		}
		putRaw(out, GearBonuses.active(bonusIds));
		return out;
	}

	private static Map<String, Double> expectedAttributes(List<Piece> pieces) {
		TreeMap<String, Double> out = new TreeMap<>();
		for (Piece piece : pieces) {
			for (Map.Entry<String, Double> entry : GearFactory.attributes(piece.stack()).entrySet()) {
				double sum = out.getOrDefault(entry.getKey(), 0.0) + entry.getValue();
				if (sum == 0.0) {
					out.remove(entry.getKey());
				} else {
					out.put(entry.getKey(), sum);
				}
			}
		}
		return out;
	}

	private static Map<StatChannel, Double> expectedStats(Map<Integer, Double> raw) {
		EnumMap<StatChannel, Double> out = new EnumMap<>(StatChannel.class);
		for (Map.Entry<StatChannel, Double> entry : GearChannels.mapped(raw).entrySet()) {
			if (entry.getValue() != 0.0) {
				out.put(entry.getKey(), entry.getValue());
			}
		}
		return out;
	}

	@GameTest(maxTicks = 60)
	public void onlyCorrectWornSlotsContributeAndClearingReturnsNetZero(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			clear(player);
			assertAllEmpty(helper, player, "fresh player");

			// Correct kind, wrong actual slot: must all be ignored.
			player.setItemSlot(EquipmentSlot.MAINHAND, GearFactory.create(112, SEED));
			player.setItemSlot(EquipmentSlot.LEGS, GearFactory.create(112, SEED + 1));
			player.setItemSlot(EquipmentSlot.CHEST, GearFactory.create(77, SEED + 2));
			player.setItemSlot(EquipmentSlot.HEAD, GearFactory.create(302, SEED + 3));
			player.setItemSlot(EquipmentSlot.OFFHAND, GearFactory.create(296, SEED + 4));
			player.setItemSlot(EquipmentSlot.FEET, GearFactory.create(296, SEED + 5));
			assertAllEmpty(helper, player, "wrong slots");

			clear(player);

			List<Piece> all = new ArrayList<>();
			for (int id : new int[]{1, 53, 168, 112, 253, 354, 296, 302, 422, 468, 587, 598}) {
				Piece piece = piece(id, SEED + id);
				var def = dev.g2xmc.data.GameplayData.items().get(id);
				var slot = GearSlots.vanilla(def);
				if (slot == null) put(helper, player, GearSlots.custom(def), piece);
				else player.setItemSlot(slot, piece.stack());
				all.add(piece);
			}
			Map<Integer, Double> raw = expectedRaw(all);

			helper.assertFalse(raw.isEmpty(), "valid equipment must produce non-zero raw channels");
			assertClose(helper, raw, WornGear.raw(player), "all twelve slots raw");
			assertClose(helper, expectedStats(raw), WornGear.stats(player), "all twelve slots stats");
			assertClose(helper, expectedAttributes(all), WornGear.attributes(player),
					"all twelve slots attributes");

			clear(player);
			assertAllEmpty(helper, player, "after clearing all twelve slots");
		} finally {
			clear(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void formalSetOneGrantsItsRealBonuses(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			clear(player);

			Piece head = piece(77, SEED + 30);
			Piece coat = piece(255, SEED + 31);
			Piece special = piece(173, SEED + 32);

			put(helper, player, GearSlots.BELT, head);
			player.setItemSlot(EquipmentSlot.HEAD, coat.stack());
			put(helper, player, GearSlots.SPECIAL, special);

			List<Piece> setOne = List.of(head, coat, special);
			helper.assertFalse(GearBonuses.active(List.of(77, 255, 173)).isEmpty(),
					"the three-item fixture must unlock a formal set-1 tier if it is not excluded");

			assertClose(helper, expectedRaw(setOne), WornGear.raw(player),
					"set 1 must contribute the original three-piece gains through WornGear");
			assertClose(helper, expectedStats(expectedRaw(setOne)), WornGear.stats(player),
					"set 1 stats must include formal set-1 gains");
			assertClose(helper, expectedAttributes(setOne), WornGear.attributes(player),
					"set 1 item attributes");

			clear(player);
			assertAllEmpty(helper, player, "after clearing set-1 fixture");
		} finally {
			clear(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void activeNonSetOneBonusIsAggregatedAndClearsToZero(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			clear(player);

			Piece gloves = piece(15, SEED + 40);
			Piece belt = piece(129, SEED + 41);
			Piece special = piece(369, SEED + 42);

			put(helper, player, GearSlots.GLOVES, gloves);
			put(helper, player, GearSlots.KNIFE, belt);
			player.setItemSlot(EquipmentSlot.FEET, special.stack());

			List<Piece> pieces = List.of(gloves, belt, special);
			List<Integer> ids = List.of(15, 129, 369);
			helper.assertFalse(GearBonuses.active(ids).isEmpty(),
					"the three-piece set-2 fixture must produce formal set gains");

			Map<Integer, Double> raw = expectedRaw(pieces);
			assertClose(helper, raw, WornGear.raw(player), "non-set-1 bonus raw");
			assertClose(helper, expectedStats(raw), WornGear.stats(player),
					"non-set-1 bonus mapped stats");
			assertClose(helper, expectedAttributes(pieces), WornGear.attributes(player),
					"non-set-1 bonus attributes");

			clear(player);
			assertAllEmpty(helper, player, "after clearing non-set-1 fixture");
		} finally {
			clear(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void sameStackRerollInvalidatesOnlyTheWearersCache(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		var other = helper.makeMockServerPlayerInLevel();
		clear(player);
		clear(other);
		var original = WornGear.raw(other);
		player.setItemSlot(EquipmentSlot.HEAD, GearFactory.create(265, 17));
		var first = WornGear.raw(player);
		helper.assertTrue(first == WornGear.raw(player), "unchanged gear should reuse its projection");
		var hood = player.getItemBySlot(EquipmentSlot.HEAD);
		helper.assertTrue(GearFactory.reroll(hood, GearRolls.Mode.VALUES, 12345), "reroll must succeed");
		helper.assertTrue(!first.equals(WornGear.raw(player)) && GearFactory.raw(hood).equals(WornGear.raw(player)),
				"mutating the worn stack in place must immediately invalidate its cached rolls");
		helper.assertTrue(original == WornGear.raw(other) && original.isEmpty(),
				"one player's reroll must not invalidate or populate another player's projection");
		clear(player);
		assertAllEmpty(helper, player, "after clearing cached hood");
		helper.succeed();
	}
}
