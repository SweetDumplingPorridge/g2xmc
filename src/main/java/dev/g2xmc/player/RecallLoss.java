package dev.g2xmc.player;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.RecallRules;
import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.equipment.GearBonus;
import dev.g2xmc.equipment.GearChannelMath;
import dev.g2xmc.talent.TalentActions;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;

/** Only a successful recall calls this. Actual deaths still use vanilla inventory hooks. */
public final class RecallLoss {
	private static final TagKey<Item> UNIQUE = TagKey.create(Registries.ITEM, G2xmc.id("unique_items"));

	private RecallLoss() {}

	public static boolean unique(ItemStack stack) {
		var data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
		return stack.is(UNIQUE) || data != null && data.copyTag().getBooleanOr("g2xmc:unique", false);
	}

	public static double rate(ServerPlayer player) {
		if (player.level().getGameRules().get(GameRules.KEEP_INVENTORY)) return 0;
		return RecallRules.lossRate(ServerConfig.current().combat().downed().itemLossRate(),
				GearBonus.value(player, GearChannelMath.DEATH_PENALTY));
	}

	public static int apply(ServerPlayer player, ServerLevel origin, BlockPos pos, double rate) {
		if (rate <= 0 || origin.getGameRules().get(GameRules.KEEP_INVENTORY)) return 0;
		int protectedSlots = TalentActions.rank(player, 47);
		Predicate<ItemStack> drop = stack -> {
			if (stack.isEmpty() || unique(stack) || player.getRandom().nextDouble() >= rate) return false;
			var entity = new ItemEntity(origin, pos.getX() + .5, pos.getY() + .25, pos.getZ() + .5, stack);
			entity.setDefaultPickUpDelay();
			return origin.addFreshEntity(entity);
		};
		int lost = 0;
		var inventory = player.getInventory();
		// 36..39 mirror worn armour. Offhand is ordinary carried inventory.
		for (int i = 0; i <= Inventory.INVENTORY_SIZE; i++) {
			int slot = i == Inventory.INVENTORY_SIZE ? Inventory.SLOT_OFFHAND : i;
			if (RecallRules.protectedSlot(slot, protectedSlots)) continue;
			if (drop.test(inventory.getItem(slot))) {
				inventory.setItem(slot, ItemStack.EMPTY);
				lost++;
			}
		}
		lost += BackpackStorage.dropForRecall(player, drop);
		if (EmergencySlot.dropForRecall(player, drop)) lost++;
		if (lost > 0) {
			inventory.setChanged();
			player.inventoryMenu.broadcastChanges();
		}
		return lost;
	}
}
