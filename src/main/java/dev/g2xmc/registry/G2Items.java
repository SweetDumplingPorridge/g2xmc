package dev.g2xmc.registry;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

import dev.g2xmc.G2xmc;
import dev.g2xmc.attachment.Attachments;
import dev.g2xmc.combat.GunItem;
import dev.g2xmc.data.FormalRecycleTable;
import dev.g2xmc.data.FormalS08FoodTable;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.ItemDefinitions;
import dev.g2xmc.data.RecyclePricing;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.equipment.EquipmentQuality;
import dev.g2xmc.equipment.EquipmentSet;
import dev.g2xmc.player.RecycleAmount;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorMaterials;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.Rarity;

/**
 * Every item shipped by the mod.
 *
 * <p>All nine guns from {@code weapons.json} are registered from the definition
 * table, so adding a tenth gun is a JSON row plus an icon and a model file — no
 * item code. The light pistol keeps a named constant because commands, tests and
 * the HUD reference it directly.
 */
public final class G2Items {
	/** Expected number of rows in {@code items.json}. */
	public static final int CATALOGUE_ITEM_COUNT = 1516;
	private static final String EQUIPMENT_SECTION = "equipment";
	private static final int EQUIPMENT_STACK_SIZE = 1;
	private static final int DEFAULT_STACK_SIZE = 64;

	/** The item is a carrier: every number comes from {@code weapons.json}. */
	public static final Item LIGHT_PISTOL = gun("light_pistol");

	// The remaining eight original guns (P2). Registered from the same table.
	public static final Item PISTOL_HEAVY = gun("pistol_heavy");
	public static final Item SHOTGUN = gun("shotgun");
	public static final Item SMG = gun("smg");
	public static final Item AR = gun("ar");
	public static final Item RF = gun("rf");
	public static final Item LMG = gun("lmg");
	public static final Item CAMERA = gun("camera");
	public static final Item REVOLVE = gun("revolve");

	/** weaponId -> item, in definition order, for commands and the creative tab. */
	private static final Map<String, Item> GUNS = collectGuns();

	public static final Map<dev.g2xmc.combat.AmmoKind, Item> ROUNDS = registerRounds();

	private static Map<dev.g2xmc.combat.AmmoKind, Item> registerRounds() {
		var map = new java.util.EnumMap<dev.g2xmc.combat.AmmoKind, Item>(dev.g2xmc.combat.AmmoKind.class);
		for (var kind : dev.g2xmc.combat.AmmoKind.values()) {
			// ammo_light remains legacy currency. Tracers must never auto-convert on login.
			map.put(kind, register("round_" + kind.id(), Item::new, new Item.Properties().stacksTo(64)));
		}
		return Map.copyOf(map);
	}

	public static final Item AMMO_LIGHT = register("ammo_light",
			Item::new, new Item.Properties().stacksTo(64));

	public static final Item AMMO_SCRAP = register("ammo_scrap",
			Item::new, new Item.Properties().stacksTo(64));

	public static final Item JUNK_VALUABLE = register("junk_valuable",
			Item::new, new Item.Properties().stacksTo(64));

	public static final Item TECH_DATA = register("tech_data",
			Item::new, new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));

	// ---- S4 attachments (S4-4a) -------------------------------------------
	//
	// The id of the item is the id of the attachment definition, on purpose: the
	// definition table is the only place a part's numbers live, and
	// `dev.g2xmc.attachment.AttachmentItems` resolves a stack back through this
	// registry, so registering either one under a different id stops the part from
	// working instead of silently disagreeing. The item carries no effect; what it
	// does is read from the gun's `g2xmc:attachments` component (DECISIONS D89).
	//
	// Stackable so a player can carry spares; installing consumes exactly one.
	// Placeholder 16x16 art for now — the real pixel art is deferred to the art
	// group (see the PR's DEFERRED list).

	/** Muzzle part: lowers the noise a shot puts on the map, and nothing else. */
	public static final Item SUPPRESSOR = register(Attachments.SUPPRESSOR.id().getPath(),
			Item::new, new Item.Properties().stacksTo(16));

	/** Optic part: tightens the aimed cone, and nothing else. */
	public static final Item SCOPE = register(Attachments.SCOPE.id().getPath(),
			Item::new, new Item.Properties().stacksTo(16));

	/**
	 * Scavenged ammunition (弹药回收品), the necromorph drop.
	 *
	 * <p>The owner's economy is two-tier: enemies drop this, the ammo press
	 * recycles it into 弹药原料 (the {@code scrap} points currency), and the press
	 * turns material back into a weapon's reserve. It is therefore a carrier, not a
	 * currency: it can be traded or lost like any item, while the points cannot.
	 */
	static {
		for (var row : dev.g2xmc.data.AttachmentRules.entries())
			register(Attachments.original(row.attachId()).getPath(), Item::new, new Item.Properties().stacksTo(16));
	}

	public static final Item AMMO_RECYCLABLE = register("ammo_recyclable",
			Item::new, new Item.Properties().stacksTo(64));

	// ---- normal-level equipment set (vanilla armour slots) ----
	/** Points the worn armour at our own equipment asset instead of vanilla iron. */
	public static final ResourceKey<EquipmentAsset> FIELD_ASSET = ResourceKey.create(
			ResourceKey.createRegistryKey(Identifier.withDefaultNamespace("equipment_asset")),
			G2xmc.id("field"));

	/**
	 * The field set's armour material.
	 *
	 * <p>Keeps the equip slot / durability / sound of an iron material but grants
	 * <b>no defence</b>: defence comes only from VIT stat points, so a piece cannot
	 * double-dip (DECISIONS D46). The asset id stays ours so the redrawn layers are
	 * what the player sees (D44).
	 */
	public static final ArmorMaterial FIELD_MATERIAL = new ArmorMaterial(
			ArmorMaterials.IRON.durability(),
			zeroDefense(),
			ArmorMaterials.IRON.enchantmentValue(),
			ArmorMaterials.IRON.equipSound(),
			ArmorMaterials.IRON.toughness(),
			ArmorMaterials.IRON.knockbackResistance(),
			ArmorMaterials.IRON.repairIngredient(),
			FIELD_ASSET);

	private static java.util.Map<ArmorType, Integer> zeroDefense() {
		java.util.Map<ArmorType, Integer> out = new java.util.EnumMap<>(ArmorType.class);
		for (ArmorType type : ArmorType.values()) {
			out.put(type, 0);
		}
		return java.util.Map.copyOf(out);
	}

	public static final Item FIELD_JACKET = register("field_jacket",
			Item::new, armour(FIELD_MATERIAL, ArmorType.CHESTPLATE, "vit", 3, "str", 1));

	public static final Item FIELD_PANTS = register("field_pants",
			Item::new, armour(FIELD_MATERIAL, ArmorType.LEGGINGS, "agi", 3, "vit", 1));

	public static final Item FIELD_BOOTS = register("field_boots",
			Item::new, armour(FIELD_MATERIAL, ArmorType.BOOTS, "dex", 3, "agi", 1));

	/**
	 * Slot 12 charm: grants VIT points instead of a flat health/armour modifier.
	 *
	 * <p>4 VIT at the current per-point gains is roughly the old "+2 HP +1 armour",
	 * but it now flows through the same armour conversion as every other piece.
	 */
	public static final Item LUCKY_CHARM = register("lucky_charm",
			Item::new,
			new Item.Properties().stacksTo(1)
					.component(G2Components.STAT_POINTS, java.util.Map.of("vit", 4))
					.component(G2Components.EQUIPMENT_SET,
							dev.g2xmc.equipment.EquipmentSet.FIELD));

	private record CatalogueRegistration(Map<Integer, Item> byGlobalId, Map<Item, Integer> byItem) {
	}

	private static final CatalogueRegistration CATALOGUE = registerCatalogue();

	private G2Items() {
	}

	public static void init() {
		// Class initialisation registers all items.
	}

	/** Immutable view of every registered gun, keyed by weapon definition id. */
	public static Map<String, Item> guns() {
		return GUNS;
	}

	/** Resolves a weapon definition id to its item, or {@code null}. */
	public static Item gunItem(String weaponId) {
		return GUNS.get(weaponId);
	}

	/** Resolves a catalogue global id to its item, or {@code null}. */
	public static Item catalogueItem(int globalId) {
		return CATALOGUE.byGlobalId().get(globalId);
	}

	/** Reverse catalogue lookup; returns {@code 0} for unknown/non-catalogue items. */
	public static int catalogueId(Item item) {
		if (item == null) {
			return 0;
		}
		Integer globalId = CATALOGUE.byItem().get(item);
		return globalId == null ? 0 : globalId;
	}

	private static CatalogueRegistration registerCatalogue() {
		ItemDefinitions definitions = GameplayData.items();
		Map<Integer, Item> byGlobalId = new LinkedHashMap<>();
		Map<Item, Integer> byItem = new IdentityHashMap<>();
		int recoverable = 0;
		for (ItemDefinitions.Entry def : definitions.entries().values()) {
			int globalId = def.globalId();
			String itemId = def.id();
			if (BuiltInRegistries.ITEM.containsKey(G2xmc.id(itemId))) {
				throw new IllegalStateException("catalogue item id collision: " + itemId);
			}
			boolean equipment = EQUIPMENT_SECTION.equals(def.section());
			if (equipment && GameplayData.catalogue().item(itemId) == null) {
				throw new IllegalStateException("missing equipment catalogue row " + itemId);
			}
			// Decoded tiers are one-based. The component wire codes start at zero.
			Item.Properties properties = new Item.Properties()
					.stacksTo(equipment ? EQUIPMENT_STACK_SIZE : DEFAULT_STACK_SIZE)
					.component(G2Components.QUALITY, EquipmentQuality.byCode(def.quality() - 1));
			if (equipment) {
				var slot = dev.g2xmc.equipment.GearSlots.vanilla(def);
				if (slot != null) {
					properties.equippableUnswappable(slot);
				}
			}
			if (def.suitId() != 0) {
				properties.component(G2Components.EQUIPMENT_SET, new EquipmentSet(def.suitId()));
			}

			FormalRecycleTable.Entry recycle = FormalRecycleTable.current().entry(def.section() + ":" + globalId);
			if (recycle == null ? def.bullet() != 0 : recycle.raw() != def.bullet()
					|| (equipment && (!itemId.equals(recycle.catalogueId())
					|| !def.rarityEnum().equals(recycle.qualityEnum())))) {
				throw new IllegalStateException("inconsistent recycle source for " + itemId);
			}
			if (recycle != null) {
				long amount = RecyclePricing.defaultAmount(recycle);
				properties.component(G2Components.RECYCLE_AMOUNT, new RecycleAmount(amount));
				recoverable++;
			}

			Function<Item.Properties, Item> factory = dev.g2xmc.loot.BandageItem.ITEM_ID.equals(itemId)
					? dev.g2xmc.loot.BandageItem::new
					: FormalS08FoodTable.current().contains(globalId)
							? dev.g2xmc.loot.S08FoodItem::new : Item::new;
			Item item = register(itemId, factory, properties);
			byGlobalId.put(globalId, item);
			byItem.put(item, globalId);
		}
		if (recoverable != FormalRecycleTable.current().size()) {
			throw new IllegalStateException("orphan recycle rows in recycle_table.json");
		}
		for (FormalS08FoodTable.Entry food : FormalS08FoodTable.current().entries()) {
			ItemDefinitions.Entry def = definitions.get(food.globalId());
			if (def == null || !"use".equals(def.section()) || !food.name().equals(def.name())
					|| !food.kindEnum().equals(def.kindEnum()) || !food.rarityEnum().equals(def.rarityEnum())) {
				throw new IllegalStateException("inconsistent S08 food definition " + food.globalId());
			}
		}

		return new CatalogueRegistration(
				Collections.unmodifiableMap(byGlobalId),
				Collections.unmodifiableMap(new IdentityHashMap<>(byItem)));
	}

	private static Map<String, Item> collectGuns() {
		Map<String, Item> out = new LinkedHashMap<>();
		out.put("light_pistol", LIGHT_PISTOL);
		out.put("pistol_heavy", PISTOL_HEAVY);
		out.put("shotgun", SHOTGUN);
		out.put("smg", SMG);
		out.put("ar", AR);
		out.put("rf", RF);
		out.put("lmg", LMG);
		out.put("camera", CAMERA);
		out.put("revolve", REVOLVE);
		return Collections.unmodifiableMap(out);
	}

	/**
	 * Registers one gun item from the definition table.
	 *
	 * <p>The default magazine component is read from {@code weapons.json}, so the
	 * item and the definition cannot disagree about capacity.
	 */
	private static Item gun(String weaponId) {
		WeaponDefinition def = GameplayData.weapon(weaponId);
		if (def == null) {
			throw new IllegalStateException("weapons.json has no definition for '" + weaponId + "'");
		}
		return register(weaponId,
				props -> new GunItem(props, weaponId),
				new Item.Properties().stacksTo(1)
						.component(G2Components.MAGAZINE, def.mc().magazine()));
	}

	/**
	 * Armour properties plus the stat points the piece grants.
	 *
	 * @param stats stat id / points pairs, e.g. {@code "vit", 3, "str", 1}
	 */
	private static Item.Properties armour(ArmorMaterial material, ArmorType type, Object... stats) {
		java.util.Map<String, Integer> points = new java.util.LinkedHashMap<>();
		for (int i = 0; i + 1 < stats.length; i += 2) {
			points.put((String) stats[i], (Integer) stats[i + 1]);
		}
		return new Item.Properties()
				.humanoidArmor(material, type)
				.component(G2Components.STAT_POINTS, java.util.Map.copyOf(points))
				.component(G2Components.EQUIPMENT_SET,
						dev.g2xmc.equipment.EquipmentSet.FIELD);
	}

	private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, G2xmc.id(name));
		properties.setId(key);
		return Registry.register(net.minecraft.core.registries.BuiltInRegistries.ITEM, G2xmc.id(name), factory.apply(properties));
	}
}
