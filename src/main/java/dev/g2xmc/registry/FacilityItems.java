package dev.g2xmc.registry;

import dev.g2xmc.G2xmc;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

/** Crafting materials shared by the camp facilities. */
public final class FacilityItems {
	public static final Item FACILITY_FRAME = register("facility_frame");
	public static final Item COMMUNICATION_CORE = register("communication_core");

	private FacilityItems() {
	}

	public static void init() {
		// Class initialisation registers both materials.
	}

	private static Item register(String name) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, G2xmc.id(name));
		return Registry.register(BuiltInRegistries.ITEM, G2xmc.id(name),
				new Item(new Item.Properties().setId(key)));
	}
}
