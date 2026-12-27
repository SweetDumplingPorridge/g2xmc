package dev.g2xmc.loot;

import java.util.List;

import dev.g2xmc.block.AmmoPressBlock;
import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.player.RecycleAmount;
import dev.g2xmc.entity.G2Entities;
import dev.g2xmc.entity.NecromorphMob;
import dev.g2xmc.entity.Necromorphs;
import dev.g2xmc.entity.Variant;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Items;
import dev.g2xmc.world.NecromorphSpawner;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** D59: every necromorph body type drops scavenged ammo and pays battle_006 tech. */
public final class NecromorphBodyLootGameTest {

	@GameTest(maxTicks = 80)
	public void catalogueSalvageCreditsExactValueAndCannotConsumeGear(GameTestHelper h) {
		var p = h.makeMockServerPlayerInLevel();
		var profile = Profiles.get(p);
		for (var def : GameplayData.items().entries().values()) {
			var stack = new ItemStack(G2Items.catalogueItem(def.globalId()));
			boolean eligible = def.section().equals("misc") && def.bullet() > 0;
			h.assertTrue(AmmoPressBlock.isRecyclable(stack) == eligible, "press eligibility " + def.id());
			if (eligible) h.assertTrue(RecycleAmount.of(stack) == (long)def.bullet(), "salvage value " + def.id());
		}
		var scrap = new ItemStack(G2Items.catalogueItem(787), 3);
		long before = profile.scrap;
		h.assertTrue(AmmoPressBlock.recycle(p, scrap) && scrap.isEmpty() && profile.scrap == before + 225,
				"three copper key sets should pay 3 x 75");
		h.assertFalse(AmmoPressBlock.recycle(p, scrap), "duplicate recycle");
		var gear = new ItemStack(G2Items.catalogueItem(1));
		h.assertTrue(!AmmoPressBlock.recycle(p, gear) && gear.getCount() == 1, "gear must stay in hand");
		var heavy = new ItemStack(G2Items.catalogueItem(771), 2);
		profile.scrap = Long.MAX_VALUE - 899;
		h.assertTrue(!AmmoPressBlock.recycle(p, heavy) && heavy.getCount() == 2 && profile.scrap == Long.MAX_VALUE - 899,
				"reject the entire stack if one point short");
		profile.scrap--;
		h.assertTrue(AmmoPressBlock.recycle(p, heavy) && heavy.isEmpty() && profile.scrap == Long.MAX_VALUE,
				"two knight helmets should pay 900");
		h.succeed();
	}

	@GameTest(maxTicks = 120)
	public void nonZombieBodyKillsDropRecyclableAmmoAndPayTech(GameTestHelper helper) {
		ServerPlayer killer = helper.makeMockServerPlayerInLevel();
		ServerLevel level = helper.getLevel();
		BlockPos center = helper.absolutePos(new BlockPos(4, 2, 4));
		AABB area = AABB.ofSize(Vec3.atCenterOf(center), 96.0, 48.0, 96.0);
		try {
			Profiles.set(killer, new PlayerProfile());
			Profiles.setS08FoodTalent(killer, new S08FoodTalent());
			Profiles.get(killer).current().talents.put(NecromorphLoot.TECH_TALENT, 2);
			helper.assertTrue(NecromorphLoot.techPerKill(killer) == 2,
					"the fixture must carry the battle_006 talent at level 2");

			List<EntityType<? extends Mob>> types = List.of(
					G2Entities.NECROMORPH_SKELETON,
					G2Entities.NECROMORPH_SPIDER,
					G2Entities.NECROMORPH_CREEPER,
					G2Entities.NECROMORPH_ENDERMAN,
					G2Entities.NECROMORPH_BRUTE);
			List<Variant> variants = List.of(
					Variant.RANGED,
					Variant.LEAPER,
					Variant.BOMBER,
					Variant.STALKER,
					Variant.BRUTE);
			long expectedTech = Profiles.get(killer).tech;

			for (int index = 0; index < types.size(); index++) {
				EntityType<? extends Mob> type = types.get(index);
				// Fabric's default structure is 8x8. The old fifth position (4,2,10)
				// could land in a neighbouring chunk outside the fixture's tracked area.
				BlockPos pos = helper.absolutePos(new BlockPos(2 + 2 * (index % 3), 2, 2 + 3 * (index / 3)));
				Mob victim = NecromorphSpawner.spawnBody(level, pos, type, variants.get(index),
						false, false);
				helper.assertTrue(victim != null && victim instanceof NecromorphMob,
						"the non-zombie necromorph fixture must spawn: " + type);
				helper.assertTrue(level.getEntity(victim.getId()) == victim,
						"loot fixture not tracked at " + pos + " for " + type);
				List<ItemEntity> before = level.getEntitiesOfClass(ItemEntity.class, area);

				// Other death handlers consume RNG. The boss loot tier has a guaranteed
				// roll, so exercise the event for each body without reseeding the world.
				helper.assertTrue(NecromorphLoot.tierOf(victim) == EconomyRules.Tier.SMALL, "ordinary body tier");
				victim.addTag(Necromorphs.TAG_BOSS);
				helper.assertTrue(NecromorphLoot.tierOf(victim) == EconomyRules.Tier.BOSS,
						"guaranteed loot fixture must use the boss row: " + type);
				helper.assertTrue(victim.hurtServer(level, level.damageSources().playerAttack(killer),
						1000.0f), "the credited non-zombie death hurt call must succeed: " + type);
				helper.assertFalse(victim.isAlive(), "credited attack did not kill " + type);

				List<ItemEntity> dropped = level.getEntitiesOfClass(ItemEntity.class, area).stream()
						.filter(item -> !before.contains(item))
						.filter(item -> AmmoPressBlock.isRecyclable(item.getItem()))
						.toList();
				helper.assertTrue(dropped.size() == 1,
						"a non-zombie kill must spawn one recyclable ammo stack: " + type
								+ ", got " + dropped.size());
				ItemStack stack = dropped.getFirst().getItem();
				helper.assertFalse(stack.is(G2Items.AMMO_RECYCLABLE), "admin sample leaked from " + type);
				helper.assertTrue(GameplayData.economyRules().loot().salvage().contains(G2Items.catalogueId(stack.getItem()))
						&& RecycleAmount.of(stack) > 0, "survival drop has no usable value");
				helper.assertTrue(stack.getCount() >= 6 && stack.getCount() <= 12,
						"the guaranteed recyclable count must stay in 6..12, was "
								+ stack.getCount() + " for " + type);

				expectedTech += 2L;
				helper.assertTrue(Profiles.get(killer).tech == expectedTech,
						"battle_006 level 2 must pay 2 tech per non-zombie kill: " + type
								+ ", expected " + expectedTech + ", got "
								+ Profiles.get(killer).tech);
			}
		} finally {
			Profiles.set(killer, new PlayerProfile());
			Profiles.setS08FoodTalent(killer, new S08FoodTalent());
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void nonZombieBodyUsesEliteAndBossLootTiers(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos pos = helper.absolutePos(new BlockPos(3, 2, 3));
		Mob spider = NecromorphSpawner.spawnBody(level, pos, G2Entities.NECROMORPH_SPIDER,
				Variant.MELEE, false, false);
		helper.assertTrue(spider != null && spider instanceof NecromorphMob,
				"the non-zombie fixture must spawn");
		helper.assertTrue(NecromorphLoot.tierOf(spider) == EconomyRules.Tier.SMALL,
				"an untagged non-zombie necromorph must use the small tier");
		spider.addTag(Necromorphs.TAG_ELITE);
		helper.assertTrue(NecromorphLoot.tierOf(spider) == EconomyRules.Tier.ELITE,
				"an elite-tagged non-zombie necromorph must use the elite tier");
		spider.addTag(Necromorphs.TAG_BOSS);
		helper.assertTrue(NecromorphLoot.tierOf(spider) == EconomyRules.Tier.BOSS,
				"a boss-tagged non-zombie necromorph must use the boss tier");
		helper.succeed();
	}
}
