package dev.g2xmc.talent;

import com.mojang.serialization.Codec;
import dev.g2xmc.G2xmc;
import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.player.Economy;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.player.RecycleAmount;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** The original backpack's first row is inventory 9..17 in the Minecraft layout. */
public final class TalentInventory {
	private TalentInventory() {}

	private static final AttachmentType<List<ItemStack>> RETAINED = AttachmentRegistry.<List<ItemStack>>builder()
			.persistent(ItemStack.OPTIONAL_CODEC.listOf(0, 3)).copyOnDeath().buildAndRegister(G2xmc.id("retained_slots"));
	private static final AttachmentType<Map<String, Long>> SPENT = AttachmentRegistry.<Map<String, Long>>builder()
			.persistent(Codec.unboundedMap(Codec.STRING, Codec.LONG)).copyOnDeath().buildAndRegister(G2xmc.id("market_spend"));

	static void init() {}

	// Called only inside Inventory.dropAll after vanishing and keepInventory have been resolved.
	public static void protect(ServerPlayer player) {
		int slots = TalentActions.rank(player, 47);
		if (slots == 0 || player.getAttached(RETAINED) != null) return;
		var keep = new ArrayList<ItemStack>();
		for (int i = 0; i < slots; i++) {
			keep.add(player.getInventory().getItem(9 + i));
			player.getInventory().setItem(9 + i, ItemStack.EMPTY);
		}
		player.setAttached(RETAINED, List.copyOf(keep));
	}

	public static void restore(ServerPlayer player) {
		List<ItemStack> keep = player.removeAttached(RETAINED);
		if (keep == null) return;
		for (int i = 0; i < keep.size(); i++) {
			var stack = keep.get(i);
			if (stack.isEmpty()) continue;
			var inventory = player.getInventory();
			if (inventory.getItem(9 + i).isEmpty()) inventory.setItem(9 + i, stack);
			else if (!inventory.add(stack) && !stack.isEmpty()) player.drop(stack, false);
		}
	}

	// This is a repeatable character benefit, separate from the player's once-only spending milestone.
	public static void market(ServerPlayer player, long price) {
		if (price <= 0 || TalentActions.rank(player, 49) == 0) return;
		var profile = Profiles.get(player);
		var ledger = new HashMap<>(player.getAttachedOrCreate(SPENT, Map::of));
		long balance = Math.max(0, ledger.getOrDefault(profile.active, 0L));
		long spent = balance + Math.min(price, Long.MAX_VALUE - balance);
		long grants = Math.min(spent / 2000, (Long.MAX_VALUE - profile.tech) / 500);
		ledger.put(profile.active, spent - grants * 2000);
		player.setAttached(SPENT, Map.copyOf(ledger));
		if (grants > 0) Economy.add(profile, EconomyRules.Currency.TECH, grants * 500);
	}

	public static long salvage(ItemStack stack, int rank) {
		if (rank < 1 || rank > 3 || stack.isEmpty() || stack.getItem() instanceof dev.g2xmc.loot.S08FoodItem
				|| stack.has(net.minecraft.core.component.DataComponents.FOOD)) return 0;
		long per = RecycleAmount.of(stack);
		if (per <= 0 || per > Long.MAX_VALUE / stack.getCount()) return 0;
		long total = per * stack.getCount();
		int percent = rank * 15;
		return total / 100 * percent + total % 100 * percent / 100;
	}
}
