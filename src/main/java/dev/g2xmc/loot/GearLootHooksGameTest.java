package dev.g2xmc.loot;

import java.util.ArrayList;
import java.util.List;

import dev.g2xmc.G2xmc;
import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.ItemDefinitions;
import dev.g2xmc.entity.Variant;
import dev.g2xmc.equipment.EquipmentQuality;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import dev.g2xmc.world.NecromorphSpawner;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * WP4 B5 runtime hooks: real credited/uncredited necromorph deaths through
 * G2Events and a real field_site chest filled through the production
 * LootTableEvents.MODIFY_DROPS hook registered by GearLoot.init().
 */
public final class GearLootHooksGameTest {
	private static final long KILL_SEED = 0x4B494C4CL;
	private static final long CHEST_SEED_BASE = 0x51A7E000L;
	private static final int CHEST_SEED_COUNT = 48;

	/**
	 * Two identical boss kills with the same reset seed must both flow through
	 * G2Events -> GearLoot.onDeath and spawn the same formal equipment.
	 */
	@GameTest(maxTicks = 160)
	public void realCreditedBossKillDropsDeterministicGearThroughG2Events(GameTestHelper helper) {
		ServerPlayer killer = helper.makeMockServerPlayerInLevel();
		ServerLevel level = helper.getLevel();
		BlockPos center = helper.absolutePos(new BlockPos(4, 2, 4));
		AABB area = AABB.ofSize(Vec3.atCenterOf(center), 14.0, 10.0, 14.0);
		try {
			Mob first = NecromorphSpawner.spawn(level, center, Variant.MELEE, false, true);
			Mob second = NecromorphSpawner.spawn(level, center.offset(2, 0, 2), Variant.MELEE,
					false, true);
			helper.assertTrue(first != null && second != null,
					"the two boss necromorph fixtures must spawn");
			helper.assertTrue(NecromorphLoot.tierOf(first) == EconomyRules.Tier.BOSS
							&& NecromorphLoot.tierOf(second) == EconomyRules.Tier.BOSS,
					"boss fixtures must map to the big (guaranteed) enemy loot cohort");

			// Zombie spawn finalization may roll a baby or add equipment. Both change
			// XP orb counts and therefore the level RNG before AFTER_DEATH runs.
			for (Mob boss : List.of(first, second)) {
				boss.setBaby(false);
				for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) {
					if (!boss.getItemBySlot(slot).isEmpty()) boss.setItemSlot(slot, ItemStack.EMPTY);
				}
				boss.getRandom().setSeed(KILL_SEED);
			}
			resetKiller(killer);
			List<ItemEntity> beforeFirst = level.getEntitiesOfClass(ItemEntity.class, area);
			level.getRandom().setSeed(KILL_SEED);
			helper.assertTrue(first.hurtServer(level, level.damageSources().playerAttack(killer),
							1000.0f), "the credited real boss death hurt call must succeed");
			List<ItemStack> firstGear = addedEquipment(level, area, beforeFirst);
			helper.assertTrue(firstGear.size() >= 1 && firstGear.size() <= 18,
					"credited boss death must drop 1..18 gear stacks, got " + firstGear.size());
			for (ItemStack stack : firstGear) {
				assertRealEquipment(helper, stack, 50, "credited boss kill");
			}

			resetKiller(killer);
			List<ItemEntity> beforeSecond = level.getEntitiesOfClass(ItemEntity.class, area);
			level.getRandom().setSeed(KILL_SEED);
			helper.assertTrue(second.hurtServer(level, level.damageSources().playerAttack(killer),
							1000.0f), "the repeated credited real boss death hurt call must succeed");
			List<ItemStack> secondGear = addedEquipment(level, area, beforeSecond);
			helper.assertTrue(sameStacks(firstGear, secondGear),
					"the same fixed seed must reproduce gear through G2Events: first="
							+ firstGear.size() + " second=" + secondGear.size());
			for (ItemStack stack : secondGear) {
				assertRealEquipment(helper, stack, 50, "repeated credited boss kill");
			}
		} finally {
			Profiles.set(killer, new PlayerProfile());
			Profiles.setS08FoodTalent(killer, new S08FoodTalent());
		}
		helper.succeed();
	}

	/**
	 * A real boss death with no player kill credit must skip the G2Events
	 * GearLoot.onDeath branch entirely.
	 */
	@GameTest(maxTicks = 80)
	public void realUncreditedBossKillDoesNotDropGearThroughG2Events(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos center = helper.absolutePos(new BlockPos(4, 2, 4));
		AABB area = AABB.ofSize(Vec3.atCenterOf(center), 14.0, 10.0, 14.0);
		Mob victim = NecromorphSpawner.spawn(level, center, Variant.MELEE, false, true);
		helper.assertTrue(victim != null, "the uncredited boss fixture must spawn");
		helper.assertTrue(victim.getKillCredit() == null,
				"a fresh boss must start without player kill credit");
		List<ItemEntity> before = level.getEntitiesOfClass(ItemEntity.class, area);
		helper.assertTrue(victim.hurtServer(level, level.damageSources().generic(), 1000.0f),
				"the uncredited real boss death hurt call must succeed");
		helper.assertTrue(victim.getKillCredit() == null,
				"generic environmental damage must not assign player kill credit");
		List<ItemStack> gear = addedEquipment(level, area, before);
		helper.assertTrue(gear.isEmpty(),
				"an uncredited death must not run the G2Events GearLoot.onDeath hook, got "
						+ gear.size() + " gear stacks");
		helper.succeed();
	}

	/**
	 * Generates a real field_site chest, then opens it repeatedly with fixed
	 * seeds through RandomizableContainerBlockEntity.unpackLootTable. Vanilla
	 * pool items prove the chest table ran; formal equipment from the
	 * MODIFY_DROPS hook proves GearLoot production registration participated.
	 * Level 50 accepts all gates and level 0 must only produce BAD quality.
	 */
	@GameTest(maxTicks = 200)
	public void fieldSiteChestRollsVanillaAndGearThroughProductionHook(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		BlockPos center = helper.absolutePos(new BlockPos(8, 2, 8));
		RandomizableContainerBlockEntity container = placeFieldSiteChest(level, center);
		helper.assertTrue(container != null,
				"arena assembly must place a real g2xmc:chests/field_site chest");
		var lootTable = container.getLootTable();
		helper.assertTrue(lootTable != null,
				"the field_site chest must carry its loot table before opening");
		try {
			Profiles.set(player, new PlayerProfile());
			Profiles.get(player).current().level = 50;
			int gearRuns = 0;
			int upgraded = 0;
			for (int index = 0; index < CHEST_SEED_COUNT; index++) {
				long seed = CHEST_SEED_BASE + index;

				clear(container);
				container.setLootTable(lootTable);
				container.setLootTableSeed(seed);
				container.unpackLootTable(player);
				List<ItemStack> first = contents(container);
				helper.assertTrue(hasNonEquipment(first),
						"field_site vanilla pool must still roll its non-gear items for seed "
								+ seed);
				List<ItemStack> firstGear = gearStacks(first);
				helper.assertTrue(firstGear.size() <= 2,
						"chest gear must stay within item_count_max=2 for seed " + seed
								+ ", got " + firstGear.size());
				for (ItemStack stack : firstGear) {
					EquipmentQuality quality = assertRealEquipment(helper, stack, 50,
							"level-50 field_site chest seed " + seed);
					if (quality != EquipmentQuality.BAD) {
						upgraded++;
					}
				}

				clear(container);
				container.setLootTable(lootTable);
				container.setLootTableSeed(seed);
				container.unpackLootTable(player);
				helper.assertTrue(sameStacks(first, contents(container)),
						"the same fixed chest seed must reproduce identical contents for seed "
								+ seed);
				if (!firstGear.isEmpty()) {
					gearRuns++;
				}
			}
			helper.assertTrue(gearRuns > 0,
					"fixed chest seeds must exercise the 50% gear drop at least once");
			helper.assertTrue(upgraded > 0,
					"the level-50 player context must unlock a quality above BAD through the hook");

			Profiles.get(player).current().level = 0;
			int zeroGear = 0;
			for (int index = 0; index < CHEST_SEED_COUNT; index++) {
				long seed = CHEST_SEED_BASE + index;
				clear(container);
				container.setLootTable(lootTable);
				container.setLootTableSeed(seed);
				container.unpackLootTable(player);
				for (ItemStack stack : gearStacks(contents(container))) {
					EquipmentQuality quality = assertRealEquipment(helper, stack, 0,
							"level-0 field_site chest seed " + seed);
					helper.assertTrue(quality == EquipmentQuality.BAD,
							"a level-0 chest context must only emit BAD quality, got " + quality);
					zeroGear++;
				}
			}
			helper.assertTrue(zeroGear > 0,
					"fixed chest seeds must exercise the gear drop for the level-0 context too");
		} finally {
			Profiles.set(player, new PlayerProfile());
			Profiles.setS08FoodTalent(player, new S08FoodTalent());
		}
		helper.succeed();
	}

	private static void resetKiller(ServerPlayer killer) {
		Profiles.set(killer, new PlayerProfile());
		Profiles.setS08FoodTalent(killer, new S08FoodTalent());
		Profiles.get(killer).current().level = 50;
	}

	private static RandomizableContainerBlockEntity placeFieldSiteChest(ServerLevel level,
			BlockPos center) {
		Registry<StructureTemplatePool> pools = level.registryAccess()
				.lookupOrThrow(Registries.TEMPLATE_POOL);
		Holder<StructureTemplatePool> start = pools.get(G2xmc.id("field_sites/arena/start"))
				.orElse(null);
		if (start == null || !JigsawPlacement.generateJigsaw(level, start,
				G2xmc.id("field_sites/arena/root"), 2, center, false)) {
			return null;
		}
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-8, -2, -8),
				center.offset(8, 4, 8))) {
			if (level.getBlockState(pos).getBlock() != Blocks.CHEST) {
				continue;
			}
			if (level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity container) {
				var table = container.getLootTable();
				if (table != null
						&& "g2xmc:chests/field_site".equals(table.identifier().toString())) {
					return container;
				}
			}
		}
		return null;
	}

	private static void clear(RandomizableContainerBlockEntity container) {
		for (int slot = 0; slot < container.getContainerSize(); slot++) {
			container.setItem(slot, ItemStack.EMPTY);
		}
	}

	private static List<ItemStack> contents(RandomizableContainerBlockEntity container) {
		List<ItemStack> out = new ArrayList<>();
		for (int slot = 0; slot < container.getContainerSize(); slot++) {
			ItemStack stack = container.getItem(slot);
			if (!stack.isEmpty()) {
				out.add(stack.copy());
			}
		}
		return out;
	}

	private static List<ItemStack> addedEquipment(ServerLevel level, AABB area,
			List<ItemEntity> before) {
		List<ItemStack> out = new ArrayList<>();
		for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, area)) {
			if (before.contains(item)) {
				continue;
			}
			ItemStack stack = item.getItem();
			if (equipmentId(stack) > 0) {
				out.add(stack.copy());
			}
		}
		return out;
	}

	private static List<ItemStack> gearStacks(List<ItemStack> stacks) {
		List<ItemStack> out = new ArrayList<>();
		for (ItemStack stack : stacks) {
			if (equipmentId(stack) > 0) {
				out.add(stack);
			}
		}
		return out;
	}

	private static boolean hasNonEquipment(List<ItemStack> stacks) {
		for (ItemStack stack : stacks) {
			if (!stack.isEmpty() && equipmentId(stack) == 0) {
				return true;
			}
		}
		return false;
	}

	private static int equipmentId(ItemStack stack) {
		if (stack.isEmpty()) {
			return 0;
		}
		int globalId = G2Items.catalogueId(stack.getItem());
		return globalId >= 1 && globalId <= 666 ? globalId : 0;
	}

	private static boolean sameStacks(List<ItemStack> first, List<ItemStack> second) {
		if (first.size() != second.size()) {
			return false;
		}
		boolean[] used = new boolean[second.size()];
		for (ItemStack left : first) {
			boolean matched = false;
			for (int index = 0; index < second.size(); index++) {
				if (!used[index]
						&& ItemStack.matches(left, second.get(index))) {
					used[index] = true;
					matched = true;
					break;
				}
			}
			if (!matched) {
				return false;
			}
		}
		return true;
	}

	private static EquipmentQuality assertRealEquipment(GameTestHelper helper, ItemStack stack,
			int playerLevel, String context) {
		helper.assertFalse(stack.isEmpty(), context + " must not be empty");
		helper.assertTrue(stack.getCount() == 1, context + " must be a single equipment item");
		int globalId = G2Items.catalogueId(stack.getItem());
		helper.assertTrue(globalId >= 1 && globalId <= 666,
				context + " must be a formal catalogue item, got global id " + globalId);
		Item expectedItem = G2Items.catalogueItem(globalId);
		helper.assertTrue(expectedItem != null && stack.is(expectedItem),
				context + " must use the registered item for global id " + globalId);
		ItemDefinitions.Entry definition = GameplayData.items().get(globalId);
		helper.assertTrue(definition != null && "equipment".equals(definition.section()),
				context + " global id " + globalId + " must be equipment");
		EquipmentQuality expected = EquipmentQuality.byCode(definition.quality() - 1);
		EquipmentQuality actual = EquipmentQuality.of(stack).orElse(null);
		helper.assertTrue(expected != null && actual == expected,
				context + " quality component must match item tier "
						+ definition.quality() + ", got " + actual);
		helper.assertTrue(stack.get(G2Components.QUALITY) == expected,
				context + " must carry the equipment quality component");
		helper.assertTrue(actual != null && isUnlocked(playerLevel, actual),
				context + " quality " + actual + " must be unlocked at level " + playerLevel);
		return actual;
	}

	private static boolean isUnlocked(int playerLevel, EquipmentQuality quality) {
		return switch (quality) {
			case BAD -> playerLevel >= 0;
			case NORMAL -> playerLevel >= 5;
			case GOOD -> playerLevel >= 10;
			case VERY_GOOD -> playerLevel >= 20;
			case EPIC -> playerLevel >= 35;
			case FORGET -> playerLevel >= 50;
		};
	}
}
