package dev.g2xmc.registry;

import java.util.function.Function;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.GunItem;
import dev.g2xmc.data.GameplayData;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.equipment.ArmorMaterials;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.Rarity;

/** Every item shipped by the slice. */
public final class G2Items {
	/** The item is a carrier: every number comes from {@code weapons.json}. */
	public static final Item LIGHT_PISTOL = register("light_pistol",
			props -> new GunItem(props, "light_pistol"),
			new Item.Properties().stacksTo(1)
					.component(G2Components.MAGAZINE, GameplayData.weapon("light_pistol").mc().magazine()));

	public static final Item AMMO_LIGHT = register("ammo_light",
			Item::new, new Item.Properties().stacksTo(64));

	public static final Item AMMO_SCRAP = register("ammo_scrap",
			Item::new, new Item.Properties().stacksTo(64));

	public static final Item JUNK_VALUABLE = register("junk_valuable",
			Item::new, new Item.Properties().stacksTo(64));

	public static final Item TECH_DATA = register("tech_data",
			Item::new, new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));

	// ---- normal-level equipment set (vanilla armour slots) ----
	public static final Item FIELD_JACKET = register("field_jacket",
			Item::new, new Item.Properties().humanoidArmor(ArmorMaterials.IRON, ArmorType.CHESTPLATE));

	public static final Item FIELD_PANTS = register("field_pants",
			Item::new, new Item.Properties().humanoidArmor(ArmorMaterials.IRON, ArmorType.LEGGINGS));

	public static final Item FIELD_BOOTS = register("field_boots",
			Item::new, new Item.Properties().humanoidArmor(ArmorMaterials.IRON, ArmorType.BOOTS));

	/** Offhand charm: +2 max health, +1 armour. Demonstrates affix wiring. */
	public static final Item LUCKY_CHARM = register("lucky_charm",
			Item::new,
			new Item.Properties().stacksTo(1)
					.attributes(ItemAttributeModifiers.builder()
							.add(Attributes.MAX_HEALTH,
									new AttributeModifier(G2xmc.id("charm/health"), 2.0,
											AttributeModifier.Operation.ADD_VALUE),
									EquipmentSlotGroup.OFFHAND)
							.add(Attributes.ARMOR,
									new AttributeModifier(G2xmc.id("charm/armor"), 1.0,
											AttributeModifier.Operation.ADD_VALUE),
									EquipmentSlotGroup.OFFHAND)
							.build()));

	private G2Items() {
	}

	public static void init() {
		// Class initialisation registers all items.
	}

	private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, G2xmc.id(name));
		properties.setId(key);
		return Registry.register(net.minecraft.core.registries.BuiltInRegistries.ITEM, G2xmc.id(name), factory.apply(properties));
	}
}
