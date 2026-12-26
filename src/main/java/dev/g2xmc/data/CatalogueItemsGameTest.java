package dev.g2xmc.data;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import dev.g2xmc.G2xmc;
import dev.g2xmc.equipment.EquipmentQuality;
import dev.g2xmc.equipment.EquipmentSet;
import dev.g2xmc.player.RecycleAmount;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** WP2: 1516 registered catalogue item shells, components, formal recycle rows and S08 food shells. */
public final class CatalogueItemsGameTest {
	@GameTest(maxTicks = 40)
	public void allCatalogueItemsAreRegisteredWithExpectedComponents(GameTestHelper helper) {
		ItemDefinitions items = GameplayData.items();
		helper.assertTrue(items != null, "GameplayData.items() must load items.json");
		helper.assertTrue(items.entries().size() == G2Items.CATALOGUE_ITEM_COUNT,
				"items.json must contain 1516 rows, got " + items.entries().size());
		helper.assertTrue(G2Items.CATALOGUE_ITEM_COUNT == 1516,
				"catalogue item count contract must stay 1516");

		Map<String, Integer> sections = new HashMap<>();
		Set<Integer> globalIds = new HashSet<>();
		Set<String> itemIds = new HashSet<>();
		int attachedRecycle = 0;
		for (Map.Entry<Integer, ItemDefinitions.Entry> row : items.entries().entrySet()) {
			int key = row.getKey();
			ItemDefinitions.Entry def = row.getValue();
			helper.assertTrue(def != null && def.globalId() == key,
					"items.json entry key " + key + " must match global id of " + def);
			helper.assertTrue(globalIds.add(key), "duplicate global id " + key);
			helper.assertTrue(Objects.equals(def, items.get(key)),
					"items.json get(" + key + ") must return the entries() row");
			helper.assertTrue(def.id() != null && !def.id().isBlank(),
					"catalogue item " + key + " must have a non-blank id");
			helper.assertTrue(itemIds.add(def.id()), "duplicate catalogue item id " + def.id());
			helper.assertTrue(def.section() != null && FormalRecycleTable.SECTIONS.contains(def.section()),
					"catalogue item " + key + " has unknown section " + def.section());
			helper.assertTrue(def.quality() >= 1 && def.quality() <= 6,
					"catalogue item " + key + " quality must be 1..6, got " + def.quality());
			sections.merge(def.section(), 1, Integer::sum);

			Item item = G2Items.catalogueItem(key);
			helper.assertTrue(item != null, "catalogue item " + key + " must be registered");
			Identifier expectedKey = G2xmc.id(def.id());
			helper.assertTrue(expectedKey.equals(BuiltInRegistries.ITEM.getKey(item)),
					"catalogue item " + key + " must be registered under " + expectedKey
							+ ", got " + BuiltInRegistries.ITEM.getKey(item));
			helper.assertTrue(BuiltInRegistries.ITEM.getValue(expectedKey) == item,
					"registry lookup for " + expectedKey + " must return the same item");
			helper.assertTrue(G2Items.catalogueId(item) == key,
					"reverse lookup for " + def.id() + " must return " + key + ", got "
							+ G2Items.catalogueId(item));

			ItemStack stack = new ItemStack(item);
			EquipmentQuality quality = EquipmentQuality.byCode(def.quality() - 1);
			helper.assertTrue(quality != null && stack.get(G2Components.QUALITY) == quality,
					"catalogue item " + key + " must carry quality " + def.quality()
							+ " (code " + (def.quality() - 1) + "), got "
							+ stack.get(G2Components.QUALITY));
			boolean equipment = "equipment".equals(def.section());
			int expectedStack = equipment ? 1 : 64;
			helper.assertTrue(stack.getMaxStackSize() == expectedStack,
					"catalogue item " + key + " max stack size must be " + expectedStack
							+ ", got " + stack.getMaxStackSize());

			EquipmentSet expectedSet = null;
			if (def.suitId() > 0) {
				helper.assertTrue(equipment,
						"non-equipment item " + key + " must not carry suit " + def.suitId());
				helper.assertTrue(def.suitId() <= EquipmentSet.MAX_ID,
						"catalogue item " + key + " suit id out of range: " + def.suitId());
				expectedSet = new EquipmentSet(def.suitId());
			}
			helper.assertTrue(Objects.equals(stack.get(G2Components.EQUIPMENT_SET), expectedSet),
					"catalogue item " + key + " equipment set must be " + expectedSet
							+ ", got " + stack.get(G2Components.EQUIPMENT_SET));

			FormalRecycleTable.Entry recycle = FormalRecycleTable.current()
					.entry(def.section() + ":" + key);
			RecycleAmount expectedRecycle = null;
			if (recycle != null) {
				helper.assertTrue(recycle.globalId() == key && recycle.section().equals(def.section()),
						"recycle entry " + recycle.key() + " must reference " + def.section() + ":" + key);
				long amount = RecyclePricing.defaultAmount(recycle);
				helper.assertTrue(amount >= 0,
						"recycle entry " + recycle.key() + " must not be negative");
				if (amount != 0) {
					expectedRecycle = new RecycleAmount(amount);
					attachedRecycle++;
				}
			}
			helper.assertTrue(Objects.equals(stack.get(G2Components.RECYCLE_AMOUNT), expectedRecycle),
					"catalogue item " + key + " recycle component must be " + expectedRecycle
							+ ", got " + stack.get(G2Components.RECYCLE_AMOUNT));
			helper.assertTrue(RecycleAmount.of(stack) == (expectedRecycle == null ? 0L : expectedRecycle.amount()),
					"catalogue item " + key + " recycle amount accessor mismatch");
		}

		helper.assertTrue(globalIds.size() == 1516 && itemIds.size() == 1516,
				"all 1516 catalogue global ids and item ids must be unique");
		helper.assertTrue(sections.getOrDefault("equipment", 0) == 666
						&& sections.getOrDefault("use", 0) == 105
						&& sections.getOrDefault("misc", 0) == 669
						&& sections.getOrDefault("upgrade_mods", 0) == 76,
				"items.json section counts must be 666/105/669/76, got " + sections);
		helper.assertTrue(attachedRecycle == 515,
				"formal recycle components must be attached to 515 catalogue items, got " + attachedRecycle);

		helper.assertTrue(G2Items.catalogueItem(0) == null
						&& G2Items.catalogueItem(-1) == null
						&& G2Items.catalogueItem(9999) == null,
				"unknown catalogue global ids must resolve to null");
		helper.assertTrue(G2Items.catalogueId(null) == 0,
				"null item must have catalogue id 0");
		helper.assertTrue(G2Items.catalogueId(G2Items.AMMO_SCRAP) == 0
						&& G2Items.catalogueId(G2Items.AMMO_LIGHT) == 0,
				"non-catalogue items must have catalogue id 0");
		for (String weaponId : GameplayData.weapons().keySet()) {
			Identifier gunId = G2xmc.id(weaponId);
			helper.assertTrue(BuiltInRegistries.ITEM.get(gunId).isEmpty()
							&& !BuiltInRegistries.ITEM.containsKey(gunId),
					"gun " + weaponId + " must not be obtainable as a vanilla item");
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void formalRecycleSamples144AndZeroControl395MatchItemComponents(GameTestHelper helper) {
		FormalRecycleTable table = FormalRecycleTable.current();
		helper.assertTrue(table.size() == 515,
				"formal recycle table must contain 515 positive rows, got " + table.size());

		FormalRecycleTable.Entry equipment144 = table.entry("equipment:144");
		helper.assertTrue(equipment144 != null && equipment144.globalId() == 144
						&& "equipment".equals(equipment144.section()),
				"equipment:144 must be present in the formal recycle table, got " + equipment144);
		ItemDefinitions.Entry def144 = GameplayData.items().get(144);
		helper.assertTrue(def144 != null && "equipment".equals(def144.section())
						&& def144.id().equals(equipment144.catalogueId()),
				"item 144 must be equipment and match recycle catalogue id "
						+ equipment144.catalogueId() + ", got " + def144);
		Item item144 = G2Items.catalogueItem(144);
		helper.assertTrue(item144 != null && G2Items.catalogueId(item144) == 144,
				"item 144 must be registered with reverse lookup 144");
		long amount144 = RecyclePricing.defaultAmount(equipment144);
		helper.assertTrue(amount144 > 0, "equipment:144 default recycle amount must be positive");
		ItemStack stack144 = new ItemStack(item144);
		helper.assertTrue(stack144.getMaxStackSize() == 1, "item 144 must not stack");
		helper.assertTrue(Objects.equals(stack144.get(G2Components.RECYCLE_AMOUNT),
						new RecycleAmount(amount144)),
				"item 144 must carry recycle amount " + amount144 + ", got "
						+ stack144.get(G2Components.RECYCLE_AMOUNT));
		helper.assertTrue(RecycleAmount.of(stack144) == amount144,
				"item 144 recycle accessor must return " + amount144);
		EquipmentQuality quality144 = EquipmentQuality.byCode(def144.quality() - 1);
		helper.assertTrue(quality144 != null
						&& stack144.get(G2Components.QUALITY) == quality144,
				"item 144 quality must map from tier " + def144.quality());

		helper.assertTrue(table.entry("equipment:395") == null,
				"equipment:395 must be absent from the formal recycle table");
		ItemDefinitions.Entry def395 = GameplayData.items().get(395);
		helper.assertTrue(def395 != null && "equipment".equals(def395.section()),
				"item 395 must still be defined as an equipment row, got " + def395);
		Item item395 = G2Items.catalogueItem(395);
		helper.assertTrue(item395 != null && item395 != item144
						&& G2Items.catalogueId(item395) == 395,
				"item 395 must be registered with reverse lookup 395");
		ItemStack stack395 = new ItemStack(item395);
		helper.assertTrue(stack395.getMaxStackSize() == 1, "item 395 must not stack");
		helper.assertTrue(stack395.get(G2Components.RECYCLE_AMOUNT) == null
						&& RecycleAmount.of(stack395) == 0L,
				"zero-control item 395 must not carry RECYCLE_AMOUNT");
		EquipmentQuality quality395 = EquipmentQuality.byCode(def395.quality() - 1);
		helper.assertTrue(quality395 != null && stack395.get(G2Components.QUALITY) == quality395,
				"item 395 quality must map from tier " + def395.quality());

		int attached = 0;
		for (FormalRecycleTable.Entry recycle : table.entries()) {
			ItemDefinitions.Entry def = GameplayData.items().get(recycle.globalId());
			helper.assertTrue(def != null && def.section().equals(recycle.section()),
					"recycle entry " + recycle.key() + " must reference a matching catalogue item");
			if ("equipment".equals(recycle.section())) {
				helper.assertTrue(def.id().equals(recycle.catalogueId()),
						"recycle entry " + recycle.key() + " catalogue id must match " + def.id());
			}
			long amount = RecyclePricing.defaultAmount(recycle);
			helper.assertTrue(amount >= 0, "recycle entry " + recycle.key() + " must not be negative");
			if (amount == 0) {
				continue;
			}
			Item item = G2Items.catalogueItem(recycle.globalId());
			helper.assertTrue(item != null, "recycle entry " + recycle.key() + " must have an item");
			RecycleAmount component = new ItemStack(item).get(G2Components.RECYCLE_AMOUNT);
			helper.assertTrue(component != null && component.amount() == amount,
					"item for " + recycle.key() + " must carry recycle amount " + amount
							+ ", got " + component);
			attached++;
		}
		helper.assertTrue(attached == 515,
				"all 515 formal recycle rows must be stamped onto items, got " + attached);
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void s08FoodShellsCoverElevenIdsAndExclude667Control(GameTestHelper helper) {
		FormalS08FoodTable foods = FormalS08FoodTable.current();
		helper.assertTrue(foods.size() == 11
						&& foods.globalIds().equals(FormalS08FoodTable.EXPECTED_GLOBAL_IDS),
				"S08 food table must keep its 11 original ids, got " + foods.globalIds());
		helper.assertFalse(foods.contains(667), "S08 food table must exclude 667");

		int shells = 0;
		for (int globalId : foods.globalIds()) {
			ItemDefinitions.Entry def = GameplayData.items().get(globalId);
			helper.assertTrue(def != null && def.globalId() == globalId
							&& "use".equals(def.section()),
					"S08 food " + globalId + " must exist as a use item row, got " + def);
			Item item = G2Items.catalogueItem(globalId);
			helper.assertTrue(item instanceof dev.g2xmc.loot.S08FoodItem,
					"S08 food " + globalId + " must be registered and usable");
			helper.assertTrue(BuiltInRegistries.ITEM.getValue(G2xmc.id(def.id())) == item,
					"S08 registry identity mismatch for " + globalId);
			helper.assertTrue(G2Items.catalogueId(item) == globalId,
					"S08 food " + globalId + " reverse lookup mismatch");
			ItemStack stack = new ItemStack(item);
			helper.assertTrue(stack.getMaxStackSize() == 64,
					"S08 food " + globalId + " must stack to 64, got " + stack.getMaxStackSize());
			helper.assertTrue(stack.get(G2Components.RECYCLE_AMOUNT) == null
							&& RecycleAmount.of(stack) == 0L,
					"S08 food " + globalId + " is a use row and must have no recycle component");
			helper.assertTrue(stack.get(G2Components.EQUIPMENT_SET) == null,
					"S08 food " + globalId + " must not carry an equipment set");
			EquipmentQuality quality = EquipmentQuality.byCode(def.quality() - 1);
			helper.assertTrue(quality != null && stack.get(G2Components.QUALITY) == quality,
					"S08 food " + globalId + " quality must map from tier " + def.quality());
			shells++;
		}
		helper.assertTrue(shells == 11,
				"all 11 S08 food ids must be registered as item shells, got " + shells);

		ItemDefinitions.Entry excluded = GameplayData.items().get(667);
		helper.assertTrue(excluded != null && "use".equals(excluded.section()),
				"667 must remain an ordinary use catalogue row, got " + excluded);
		Item excludedItem = G2Items.catalogueItem(667);
		helper.assertTrue(excludedItem != null && !(excludedItem instanceof dev.g2xmc.loot.S08FoodItem)
				&& G2Items.catalogueId(excludedItem) == 667,
				"667 must be registered but excluded from S08 food selection");
		helper.assertTrue(new ItemStack(excludedItem).getMaxStackSize() == 64,
				"667 must stack to 64");
		helper.succeed();
	}
}
