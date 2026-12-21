package dev.g2xmc.equipment;

import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.ItemDefinitions;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Real-catalogue acceptance for the persistent single-chestplate plate fraction. */
public final class PlateWearRatioGameTest {
	private static final double EPSILON = 1e-9;
	private static final int SEED_LIMIT = 256;

	private record Fixture(int id, long seed, ItemStack stack, EquipmentSlot vanilla, int custom) {
	}

	private static Fixture chest(GameTestHelper helper) {
		for (int id = 1; id <= 666; id++) {
			ItemDefinitions.Entry definition = GameplayData.items().get(id);
			if (definition == null || GearSlots.vanilla(definition) != EquipmentSlot.CHEST) {
				continue;
			}
			ItemStack stack = GearFactory.create(id, 0L);
			if (!GearFactory.raw(stack).isEmpty()) {
				return new Fixture(id, 0L, stack, EquipmentSlot.CHEST, -1);
			}
		}
		helper.fail("catalogue has no valid G2 chestplate");
		return null;
	}

	private static Fixture affix(GameTestHelper helper, int channel) {
		for (int id = 1; id <= 666; id++) {
			ItemDefinitions.Entry definition = GameplayData.items().get(id);
			if (definition == null) {
				continue;
			}
			EquipmentSlot vanilla = GearSlots.vanilla(definition);
			int custom = GearSlots.custom(definition);
			if (vanilla == EquipmentSlot.CHEST || (vanilla == null && custom < 0)) {
				continue;
			}
			for (long seed = 0L; seed < SEED_LIMIT; seed++) {
				ItemStack stack = GearFactory.create(id, seed);
				if (GearFactory.raw(stack).getOrDefault(channel, 0.0) > 0.0) {
					return new Fixture(id, seed, stack, vanilla, custom);
				}
			}
		}
		helper.fail("catalogue has no valid equipment with positive channel " + channel
				+ " within " + SEED_LIMIT + " seeds");
		return null;
	}

	private static void clear(ServerPlayer player) {
		player.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
		player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
		player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
		player.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
		player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
		player.setAttached(GearSlots.ATTACHMENT, GearSlots.empty());
	}

	private static void wear(GameTestHelper helper, ServerPlayer player, Fixture fixture) {
		if (fixture.vanilla() != null) {
			player.setItemSlot(fixture.vanilla(), fixture.stack());
			return;
		}
		helper.assertTrue(GearSlots.replace(player, fixture.custom(), fixture.stack()),
				"failed to install catalogue item " + fixture.id() + " in custom slot "
						+ fixture.custom());
	}

	private static void remove(GameTestHelper helper, ServerPlayer player, Fixture fixture) {
		if (fixture.vanilla() != null) {
			player.setItemSlot(fixture.vanilla(), ItemStack.EMPTY);
			return;
		}
		helper.assertTrue(GearSlots.replace(player, fixture.custom(), ItemStack.EMPTY),
				"failed to clear custom slot " + fixture.custom());
	}

	private static void close(GameTestHelper helper, double actual, double expected, String label) {
		double delta = Math.abs(actual - expected);
		helper.assertTrue(Double.isFinite(delta) && delta <= EPSILON
						* Math.max(1.0, Math.max(Math.abs(actual), Math.abs(expected))),
				label + ": expected " + expected + ", got " + actual);
	}

	@GameTest(maxTicks = 100)
	public void chestgateAndChangingBonusesPreserveLostFraction(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			clear(player);
			Fixture chest = chest(helper);
			Fixture capacity = affix(helper, 20);
			Fixture coverage = affix(helper, 21);

			close(helper, ArmorPlates.maximum(player), 0.0, "bare maximum");
			close(helper, ArmorPlates.consume(player, 10.0), 0.0, "bare consume");

			wear(helper, player, chest);
			double base = ArmorPlates.maximum(player);
			helper.assertTrue(base > 0.0, "valid G2 chestplate must create a positive plate");
			close(helper, ArmorPlates.remaining(player), base, "fresh plate is full");

			double spent = ArmorPlates.consume(player, base * 0.25);
			close(helper, spent, base * 0.25, "quarter consume");
			close(helper, ArmorPlates.remaining(player), base * 0.75, "remaining after quarter");

			wear(helper, player, capacity);
			double boosted = ArmorPlates.maximum(player);
			helper.assertTrue(boosted > base, "positive channel 20 item must raise the maximum");
			close(helper, ArmorPlates.remaining(player), boosted * 0.75,
					"capacity bonus must keep the 25% loss fraction");

			remove(helper, player, capacity);
			close(helper, ArmorPlates.maximum(player), base, "removing bonus restores base maximum");
			close(helper, ArmorPlates.remaining(player), base * 0.75,
					"removing capacity bonus must keep the loss fraction");

			wear(helper, player, coverage);
			double rawCoverage = WornGear.raw(player)
					.getOrDefault(21, 0.0);
			helper.assertTrue(rawCoverage > 0.0, "fixture must provide positive channel 21");
			close(helper, ArmorPlates.coverageBonus(player), rawCoverage,
					"coverage bonus must match WornGear.raw channel 21");

			// Consumption replaces the physical stack with its damaged copy.
			ItemStack damaged = player.getItemBySlot(EquipmentSlot.CHEST).copy();
			remove(helper, player, coverage);
			remove(helper, player, chest);
			close(helper, ArmorPlates.maximum(player), 0.0, "no chest means no maximum");
			close(helper, ArmorPlates.remaining(player), 0.0, "no chest means no remaining");
			close(helper, ArmorPlates.coverageBonus(player), 0.0, "no chest means no coverage bonus");
			close(helper, ArmorPlates.consume(player, base), 0.0, "no chest means consume is a no-op");

			player.setItemSlot(EquipmentSlot.CHEST, damaged);
			close(helper, ArmorPlates.remaining(player), base * 0.75,
					"re-equipping must not repair the saved loss fraction");
		} finally {
			clear(player);
		}
		helper.succeed();
	}
}
