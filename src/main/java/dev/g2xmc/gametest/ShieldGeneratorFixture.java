package dev.g2xmc.gametest;

import dev.g2xmc.equipment.GearFactory;
import dev.g2xmc.equipment.GearSlots;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Real catalogue item 296 fixture; never fabricates gear components. */
public final class ShieldGeneratorFixture {
	public static final int REAL_GENERATOR_ID = 296;
	public static final long SEED = 0x5EED_0296L;

	private ShieldGeneratorFixture() {
	}

	public static void equipReal296(GameTestHelper helper, ServerPlayer player) {
		ItemStack stack = GearFactory.create(REAL_GENERATOR_ID, SEED);
		helper.assertTrue(GearSlots.accepts(GearSlots.GENERATOR, stack),
				"real item 296 must be accepted in gear slot 7");
		helper.assertTrue(GearSlots.replace(player, GearSlots.GENERATOR, stack),
				"real item 296 must install into gear slot 7");
	}

	public static void removeGenerator(ServerPlayer player) {
		GearSlots.replace(player, GearSlots.GENERATOR, ItemStack.EMPTY);
	}

	public static void clear(GameTestHelper helper, ServerPlayer player) {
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
}
