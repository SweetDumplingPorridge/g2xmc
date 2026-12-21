package dev.g2xmc.equipment;

import java.util.Objects;

import dev.g2xmc.combat.G2Armor;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

public final class ArmorPlateGameTest {
	private static final int ARMOR_ID = 302;

	@GameTest(maxTicks = 40)
	public void onlyRealChestSlotUsesChannels19And20And21(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		ItemStack formal = formal(helper, ARMOR_ID);
		double flat = GearFactory.fixed(ARMOR_ID, 19);
		double percent = Math.max(0.0, GearFactory.fixed(ARMOR_ID, 20));
		double expectedCapacity = flat * (1.0 + percent) * 0.1;
		double expectedCoverage = Math.max(0.0,
				Math.min(1.0, GearFactory.fixed(ARMOR_ID, 21)));

		helper.assertTrue(flat > 0.0, "formal 302 must define original channel 19");
		assertNear(helper, expectedCapacity, ArmorPlates.capacityFor(formal),
				"capacity must come from channels 19/20 and the 0.1 MC scale");

		player.setItemSlot(EquipmentSlot.HEAD, formal(helper, ARMOR_ID));
		player.getInventory().setItem(0, formal(helper, ARMOR_ID));
		player.setItemSlot(EquipmentSlot.OFFHAND, formal(helper, ARMOR_ID));
		helper.assertFalse(ArmorPlates.hasWorn(player),
				"head, inventory and offhand must not count as worn chest armour");
		assertNear(helper, 0.0, ArmorPlates.coverageBonus(player),
				"non-chest pieces must not contribute channel 21");

		player.setItemSlot(EquipmentSlot.CHEST, formal);
		helper.assertTrue(ArmorPlates.hasWorn(player),
				"a formal chest stack must be the single active piece");
		assertNear(helper, expectedCapacity, G2Armor.capacity(player),
				"a worn chest piece must expose its channel 19/20 capacity");
		assertNear(helper, expectedCoverage, ArmorPlates.coverageBonus(player),
				"the chest piece must expose clamped channel 21 coverage");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void chestDamageSurvivesUnequipLoginRespawnAndSerialization(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.setItemSlot(EquipmentSlot.CHEST, formal(helper, ARMOR_ID));
		double full = G2Armor.capacity(player);
		helper.assertTrue(G2Armor.coverage(player) > 0.0, "formal chest alone must provide coverage");
		helper.assertTrue(full > 0.0, "formal chest piece must have positive capacity");

		double requested = full * 0.4;
		assertNear(helper, requested, G2Armor.consume(player, requested),
				"the single chest piece must pay the spend");
		ItemStack worn = player.getItemBySlot(EquipmentSlot.CHEST);
		ArmorPlateState damaged = worn.get(G2Components.ARMOR_PLATE);
		helper.assertTrue(damaged != null && damaged.damaged(),
				"the chest stack must persist a damaged component");
		double left = full - requested;
		assertNear(helper, left, damaged.remaining(), "remaining capacity must be preserved");

		ItemStack carried = worn.copy();
		player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
		helper.assertFalse(ArmorPlates.hasWorn(player),
				"removing the chest piece must remove the active ledger");
		player.setItemSlot(EquipmentSlot.CHEST, carried);
		assertNear(helper, left, G2Armor.capacity(player),
				"re-equipping the same stack must not restore it");

		G2Armor.refill(player, true);
		G2Armor.refillFresh(player);
		G2Armor.refill(player, false);
		G2Armor.tick(player);
		G2Armor.clearForExit(player);
		assertNear(helper, left, G2Armor.capacity(player),
				"login, respawn, re-entry, tick and exit must not refill a stored plate");

		var ops = helper.getLevel().registryAccess()
				.createSerializationContext(NbtOps.INSTANCE);
		ItemStack current = player.getItemBySlot(EquipmentSlot.CHEST);
		Tag saved = ItemStack.CODEC.encodeStart(ops, current).getOrThrow();
		ItemStack loaded = ItemStack.CODEC.parse(ops, saved).getOrThrow();
		helper.assertTrue(
				Objects.equals(current.get(G2Components.ARMOR_PLATE),
						loaded.get(G2Components.ARMOR_PLATE)),
				"capacity and damage must survive item persistence");

		player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
		player.setItemSlot(EquipmentSlot.CHEST, loaded);
		G2Armor.refillFresh(player);
		assertNear(helper, left, G2Armor.capacity(player),
				"a logged-in or respawned loaded stack must keep its damage");

		RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(
				Unpooled.buffer(), helper.getLevel().registryAccess());
		ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, current);
		ItemStack synced = ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer);
		helper.assertTrue(
				Objects.equals(current.get(G2Components.ARMOR_PLATE),
						synced.get(G2Components.ARMOR_PLATE)),
				"capacity and damage must survive network synchronization");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void consumeIsSinglePieceAndClampsAtZero(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		ItemStack chest = formal(helper, ARMOR_ID);
		double capacity = ArmorPlates.capacityFor(chest);
		player.setItemSlot(EquipmentSlot.CHEST, chest);
		player.setItemSlot(EquipmentSlot.HEAD, formal(helper, ARMOR_ID));
		player.getInventory().setItem(0, formal(helper, ARMOR_ID));

		double requested = capacity * 2.0;
		assertNear(helper, capacity, G2Armor.consume(player, requested),
				"a single chest piece can only spend its own remaining capacity");
		ArmorPlateState state = player.getItemBySlot(EquipmentSlot.CHEST)
				.get(G2Components.ARMOR_PLATE);
		helper.assertTrue(state != null && state.remaining() == 0.0,
				"the chest component must persist at zero remaining");
		helper.assertFalse(player.getItemBySlot(EquipmentSlot.HEAD)
				.has(G2Components.ARMOR_PLATE),
				"the head stack must never be charged");
		helper.assertFalse(player.getInventory().getItem(0)
				.has(G2Components.ARMOR_PLATE),
				"the inventory stack must never be charged");

		G2Armor.tick(player);
		G2Armor.refillFresh(player);
		assertNear(helper, 0.0, G2Armor.capacity(player),
				"an exhausted chest plate must stay exhausted until repaired");
		helper.assertTrue(G2Armor.repair(player),
				"the worn exhausted chest piece must be repairable");
		helper.assertFalse(player.getItemBySlot(EquipmentSlot.CHEST)
				.has(G2Components.ARMOR_PLATE),
				"repair must restore the absent-is-full state");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void repairOnlyTouchesWornChest(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		double capacity = ArmorPlates.capacityFor(formal(helper, ARMOR_ID));
		double low = capacity * 0.25;
		player.setItemSlot(EquipmentSlot.CHEST, damaged(helper, ARMOR_ID, low));
		ItemStack bagged = damaged(helper, ARMOR_ID, low);
		ItemStack head = damaged(helper, ARMOR_ID, low);
		player.getInventory().setItem(0, bagged);
		player.setItemSlot(EquipmentSlot.HEAD, head);

		helper.assertTrue(G2Armor.repair(player),
				"the worn damaged chest piece must be repaired");
		helper.assertFalse(player.getItemBySlot(EquipmentSlot.CHEST)
				.has(G2Components.ARMOR_PLATE),
				"the repaired chest piece must return to full");
		assertNear(helper, low, player.getInventory().getItem(0)
				.get(G2Components.ARMOR_PLATE).remaining(),
				"an inventory stack must not be repaired");
		assertNear(helper, low, player.getItemBySlot(EquipmentSlot.HEAD)
				.get(G2Components.ARMOR_PLATE).remaining(),
				"a head stack must not be repaired");

		helper.assertFalse(G2Armor.repair(player),
				"repair must return false when only unequipped or non-chest damaged stacks remain");
		helper.succeed();
	}

	private static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		for (EquipmentSlot slot : new EquipmentSlot[] {
				EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
				EquipmentSlot.FEET, EquipmentSlot.OFFHAND}) {
			player.setItemSlot(slot, ItemStack.EMPTY);
		}
		return player;
	}

	private static ItemStack formal(GameTestHelper helper, int globalId) {
		var item = G2Items.catalogueItem(globalId);
		helper.assertTrue(item != null, "missing formal item " + globalId);
		return new ItemStack(item);
	}

	private static ItemStack damaged(GameTestHelper helper, int globalId, double remaining) {
		ItemStack stack = formal(helper, globalId);
		double capacity = ArmorPlates.capacityFor(stack);
		stack.set(G2Components.ARMOR_PLATE, new ArmorPlateState(capacity, remaining));
		return stack;
	}

	private static void assertNear(GameTestHelper helper, double expected, double actual,
			String message) {
		helper.assertTrue(Math.abs(expected - actual) < 1e-6,
				message + ", expected " + expected + ", got " + actual);
	}

	@GameTest(maxTicks = 40)
	public void everyCatalogueChestIdIn302To353IsFormal(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		for (int id = 302; id <= 353; id++) {
			var item = G2Items.catalogueItem(id);
			helper.assertTrue(item != null, "missing formal item " + id);
			player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(item));
			helper.assertTrue(ArmorPlates.hasWorn(player),
					"id " + id + " must map to the chest ledger");
			helper.assertTrue(ArmorPlates.capacityFor(new ItemStack(item)) > 0.0,
					"id " + id + " must carry original channel 19 capacity");
		}
		double before = G2Armor.capacity(player);
		helper.assertTrue(G2Armor.consume(player, Double.NaN) == 0.0
				&& G2Armor.capacity(player) == before, "non-finite consumption cannot poison a plate");
		helper.succeed();
	}
}
