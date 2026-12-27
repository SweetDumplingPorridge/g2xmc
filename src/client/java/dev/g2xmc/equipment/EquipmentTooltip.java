package dev.g2xmc.equipment;

import java.util.List;
import java.util.Locale;

import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.ItemDefinitions;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Client-only, read-only tooltip for formal equipment. */
public final class EquipmentTooltip {
	private static final String[] CUSTOM_SLOTS = {
			"gloves", "belt", "paint", "back", "charm", "weapon", "knife", "generator"
	};

	private EquipmentTooltip() {
	}

	public static void append(ItemStack stack, List<Component> lines) {
		if (stack == null || stack.isEmpty() || stack.getCount() != 1) {
			return;
		}
		int itemId = G2Items.catalogueId(stack.getItem());
		if (itemId <= 0) {
			// The four /g2 kit pieces use fixed points instead of catalogue rolls.
			if (stack.is(G2Items.FIELD_JACKET) || stack.is(G2Items.FIELD_PANTS)
					|| stack.is(G2Items.FIELD_BOOTS) || stack.is(G2Items.LUCKY_CHARM)) {
				var points = stack.get(G2Components.STAT_POINTS);
				if (points != null) points.forEach((key, value) -> appendPoint(lines, key, value));
			}
			return;
		}
		ItemDefinitions.Entry definition = GameplayData.items().get(itemId);
		if (definition == null || !"equipment".equals(definition.section())) {
			return;
		}

		Component slot = slotName(definition);
		if (slot != null) {
			lines.add(Component.translatable("tooltip.g2xmc.gear.slot", slot));
		}

		Integer mappedSet = GearBonuses.membership().get(itemId);
		int setId = mappedSet != null ? mappedSet
				: EquipmentSet.of(stack).map(EquipmentSet::id).orElse(0);
		if (setId > 0) {
			lines.add(Component.translatable("tooltip.g2xmc.gear.set", setId));
		}

		GearRolls.State state = stack.get(G2Components.GEAR_ROLL);
		int upgrades = state == null ? 0 : state.upgradeParts().size();
		lines.add(Component.translatable("tooltip.g2xmc.gear.upgrade", upgrades));

		// Use the same per-piece totals as WornGear, including attribute upgrades.
		GearFactory.attributes(stack).forEach((key, value) -> appendPoint(lines, key, value));
		for (var entry : new java.util.TreeMap<>(GearFactory.raw(stack)).entrySet()) {
			int channel = entry.getKey();
			Component name = Component.translatable("tooltip.g2xmc.gear.channel." + channel);
			lines.add(Component.translatable("tooltip.g2xmc.gear.affix", name,
					affixValue(channel, entry.getValue())));
		}

		appendArmorWear(stack, lines);
	}

	private static void appendPoint(List<Component> lines, String key, double value) {
		if (value == 0) return;
		var name = Component.translatable("growth.g2xmc.stat." + key.toLowerCase(Locale.ROOT) + ".name");
		lines.add(Component.translatable("tooltip.g2xmc.gear.attribute", name, signed(value))
				.withColor(value > 0 ? 0x80E5AE : 0xFF827A));
	}

	private static Component slotName(ItemDefinitions.Entry definition) {
		int custom = GearSlots.custom(definition);
		if (custom >= 0 && custom < CUSTOM_SLOTS.length) {
			return Component.translatable("menu.g2xmc.gear.slot." + CUSTOM_SLOTS[custom]);
		}
		EquipmentSlot vanilla = GearSlots.vanilla(definition);
		if (vanilla == null) {
			return null;
		}
		String key = switch (vanilla) {
			case HEAD -> "head";
			case CHEST -> "chest";
			case LEGS -> "legs";
			case FEET -> "feet";
			default -> null;
		};
		return key == null ? null : Component.translatable("menu.g2xmc.gear.slot." + key);
	}

	private static Component affixValue(int channel, double value) {
		if (isSlots(channel)) {
			return Component.translatable("tooltip.g2xmc.gear.value.slots", signed(value));
		}
		if (isFlat(channel)) {
			return Component.translatable("tooltip.g2xmc.gear.value.flat", signed(value));
		}
		if (isSeconds(channel)) {
			return Component.translatable("tooltip.g2xmc.gear.value.seconds", signed(value));
		}
		if (channel == 18) {
			return Component.translatable("tooltip.g2xmc.gear.value.degrees", signed(2.0 * value));
		}
		return Component.translatable("tooltip.g2xmc.gear.value.percent", signed(value * 100.0));
	}

	private static boolean isFlat(int channel) {
		return switch (channel) {
			case 15, 19, 22, 35, 40 -> true;
			default -> false;
		};
	}

	private static boolean isSlots(int channel) {
		return channel == 49;
	}

	private static boolean isSeconds(int channel) {
		return channel == 17 || channel == 24 || channel == 32 || channel == 37;
	}

	private static void appendArmorWear(ItemStack stack, List<Component> lines) {
		double capacity = ArmorPlates.capacityFor(stack);
		if (!(capacity > 0.0) || !Double.isFinite(capacity)) {
			return;
		}
		if (!(capacity > 0.0)) {
			return;
		}
		double remaining = ArmorPlates.current(stack, capacity);
		double loss = capacity - remaining;
		double percent = Math.max(0.0, Math.min(100.0, loss / capacity * 100.0));
		lines.add(Component.translatable("tooltip.g2xmc.gear.wear",
				number(loss), number(capacity), number(percent)));
	}

	private static String signed(double value) {
		if (Math.abs(value) < 0.005) {
			return "0";
		}
		return (value > 0.0 ? "+" : "") + number(value);
	}

	private static String number(double value) {
		String text = String.format(Locale.ROOT, "%.2f", value);
		if (text.endsWith("0")) {
			text = text.substring(0, text.length() - 1);
		}
		if (text.endsWith("0")) {
			text = text.substring(0, text.length() - 1);
		}
		if (text.endsWith(".")) {
			text = text.substring(0, text.length() - 1);
		}
		return text.equals("-0") ? "0" : text;
	}
}
