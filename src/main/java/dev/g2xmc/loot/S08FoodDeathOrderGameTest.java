package dev.g2xmc.loot;

import java.util.List;

import dev.g2xmc.data.FormalS08FoodTable;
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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** D153: S08 death-order preview checks drop before counting and next kill clears. */
public final class S08FoodDeathOrderGameTest {
	@GameTest(maxTicks = 40)
	public void s08DeathOrderChecksDropBeforeCountingAndNextKillClears(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			Profiles.set(player, new PlayerProfile());
			Profiles.setS08FoodTalent(player, new S08FoodTalent());
			PlayerProfile profile = Profiles.get(player);
			profile.current().talents.put(S08FoodService.TALENT_ID, 3);

			for (int kill = 1; kill < 10; kill++) {
				S08FoodDrop.Result early = S08FoodService.previewEnemyDeath(player, 11L);
				helper.assertFalse(early.selected(),
						"an unarmed kill must not drop S08 food, failed at " + kill);
				helper.assertTrue(Profiles.s08FoodTalent(player).cacheValue() == kill
								&& !S08FoodService.foodDropDue(player),
						"pre-armed kills must count up without becoming due at " + kill);
			}
			S08FoodDrop.Result thresholdKill = S08FoodService.previewEnemyDeath(player, 11L);
			helper.assertFalse(thresholdKill.selected(),
					"the threshold kill itself must not drop: original checks drop before counting");
			helper.assertTrue(Profiles.s08FoodTalent(player).cacheValue() == 1
							&& S08FoodService.foodDropDue(player),
					"the threshold kill must arm the next kill after checking drop");
			S08FoodDrop.Result nextKill = S08FoodService.previewEnemyDeath(player, 11L);
			helper.assertTrue(nextKill.selected()
							&& FormalS08FoodTable.current().contains(nextKill.foodGlobalId()),
					"the kill after arming must return one formal S08 food candidate");
			helper.assertTrue(Profiles.s08FoodTalent(player).cacheValue() == 2
							&& !Profiles.s08FoodTalent(player).readyForFoodDrop()
							&& !S08FoodService.foodDropDue(player),
					"the dropping kill must clear readiness and restart cache at 2");
			S08FoodDrop.Result afterDrop = S08FoodService.previewEnemyDeath(player, 11L);
			helper.assertFalse(afterDrop.selected(),
					"the next preview kill after a drop must not select another food");
			helper.assertTrue(Profiles.s08FoodTalent(player).cacheValue() == 3
							&& !S08FoodService.foodDropDue(player),
					"the next preview kill must continue counting to cache 3, got "
							+ Profiles.s08FoodTalent(player).cacheValue());

			profile.current().talents.put(S08FoodService.TALENT_ID, 0);
			for (int kill = 0; kill < 3; kill++) {
				helper.assertFalse(S08FoodService.previewEnemyDeath(player, 3L).selected(),
						"a character without survival_008 must never drop");
			}
			helper.assertTrue(Profiles.s08FoodTalent(player).cacheValue() == 3
							&& !Profiles.s08FoodTalent(player).readyForFoodDrop()
							&& !S08FoodService.talentOn(player),
					"inactive talent preview deaths must leave the existing cache untouched");
		} finally {
			Profiles.set(player, new PlayerProfile());
			Profiles.setS08FoodTalent(player, new S08FoodTalent());
		}
		helper.succeed();
	}

	/**
	 * Real necromorph deaths through the server death hook: the threshold kill
	 * only arms, the next kill drops exactly one of the 11 catalogue foods, an
	 * unattributed kill drops nothing, and another player's state stays isolated.
	 */
	@GameTest(maxTicks = 120)
	public void realNecromorphDeathDropsS08OnlyAfterThresholdAndCredit(GameTestHelper helper) {
		ServerPlayer killer = helper.makeMockServerPlayerInLevel();
		ServerPlayer other = helper.makeMockServerPlayerInLevel();
		ServerLevel level = helper.getLevel();
		BlockPos center = helper.absolutePos(new BlockPos(3, 2, 3));
		AABB area = AABB.ofSize(Vec3.atCenterOf(center), 12.0, 8.0, 12.0);
		try {
			Profiles.set(killer, new PlayerProfile());
			Profiles.set(other, new PlayerProfile());
			Profiles.setS08FoodTalent(killer, new S08FoodTalent());
			Profiles.setS08FoodTalent(other, new S08FoodTalent());
			Profiles.get(killer).current().talents.put(S08FoodService.TALENT_ID, 3);
			Profiles.get(other).current().talents.put(S08FoodService.TALENT_ID, 3);

			for (int kill = 1; kill < 10; kill++) {
				int before = s08FoodDrops(level, area).size();
				helper.assertTrue(killNecromorph(level, center, kill - 1, killer),
						"the real death hurt call must succeed at kill " + kill);
				helper.assertTrue(s08FoodDrops(level, area).size() == before,
						"pre-armed real kills must not drop S08 food, failed at " + kill);
				helper.assertTrue(Profiles.s08FoodTalent(killer).cacheValue() == kill
								&& !Profiles.s08FoodTalent(killer).readyForFoodDrop()
								&& !S08FoodService.foodDropDue(killer),
						"pre-armed real kills must count without arming at " + kill);
				helper.assertTrue(Profiles.s08FoodTalent(other).cacheValue() == 0
								&& !Profiles.s08FoodTalent(other).readyForFoodDrop(),
						"another player's S08 state must stay isolated at " + kill);
			}

			int beforeThreshold = s08FoodDrops(level, area).size();
			helper.assertTrue(killNecromorph(level, center, 9, killer),
					"the threshold real death hurt call must succeed");
			helper.assertTrue(s08FoodDrops(level, area).size() == beforeThreshold,
					"the threshold real death must not drop S08 food before counting");
			helper.assertTrue(Profiles.s08FoodTalent(killer).cacheValue() == 1
							&& Profiles.s08FoodTalent(killer).readyForFoodDrop()
							&& S08FoodService.foodDropDue(killer),
					"the threshold real death must arm the next kill");

			int beforeDrop = s08FoodDrops(level, area).size();
			helper.assertTrue(killNecromorph(level, center, 10, killer),
					"the armed real death hurt call must succeed");
			List<ItemEntity> drops = s08FoodDrops(level, area);
			helper.assertTrue(drops.size() == beforeDrop + 1,
					"the armed real death must drop exactly one S08 food, got " + drops.size());
			ItemStack dropped = drops.get(drops.size() - 1).getItem();
			int droppedFoodId = s08FoodIdOf(dropped);
			helper.assertTrue(dropped.getCount() == 1 && droppedFoodId > 0
							&& FormalS08FoodTable.current().contains(droppedFoodId),
					"the S08 food drop must be one item from the formal 11-entry table");
			helper.assertTrue(Profiles.s08FoodTalent(killer).cacheValue() == 2
							&& !Profiles.s08FoodTalent(killer).readyForFoodDrop()
							&& !S08FoodService.foodDropDue(killer),
					"the dropping real kill must clear readiness and restart cache at 2");

			Profiles.setS08FoodTalent(other, S08FoodTalent.restored(1));
			int beforeOther = s08FoodDrops(level, area).size();
			helper.assertTrue(killNecromorph(level, center, 11, killer),
					"the post-drop real death hurt call must succeed");
			helper.assertTrue(s08FoodDrops(level, area).size() == beforeOther
							&& Profiles.s08FoodTalent(other).cacheValue() == 1
							&& Profiles.s08FoodTalent(other).readyForFoodDrop(),
					"another player's armed S08 state must stay isolated from this killer's death");

			int killerCacheBefore = Profiles.s08FoodTalent(killer).cacheValue();
			int beforeUnattributed = s08FoodDrops(level, area).size();
			helper.assertTrue(killNecromorph(level, center, 12, null),
					"the unattributed real death hurt call must succeed");
			helper.assertTrue(s08FoodDrops(level, area).size() == beforeUnattributed
							&& Profiles.s08FoodTalent(killer).cacheValue() == killerCacheBefore
							&& Profiles.s08FoodTalent(other).cacheValue() == 1
							&& Profiles.s08FoodTalent(other).readyForFoodDrop(),
					"a necromorph death without player credit must not drop or touch S08 state");
		} finally {
			Profiles.set(killer, new PlayerProfile());
			Profiles.set(other, new PlayerProfile());
			Profiles.setS08FoodTalent(killer, new S08FoodTalent());
			Profiles.setS08FoodTalent(other, new S08FoodTalent());
		}
		helper.succeed();
	}

	/** Unlearned real kill leaves S08 inactive and keeps the original ammo loot path. */
	@GameTest(maxTicks = 60)
	public void unlearnedRealKillKeepsOriginalAmmoLootAndNeverTouchesS08(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ServerLevel level = helper.getLevel();
		BlockPos pos = helper.absolutePos(new BlockPos(3, 2, 3));
		AABB area = AABB.ofSize(Vec3.atCenterOf(pos), 12.0, 8.0, 12.0);
		try {
			Profiles.set(player, new PlayerProfile());
			Profiles.setS08FoodTalent(player, new S08FoodTalent());
			helper.assertFalse(S08FoodService.talentOn(player),
					"the fixture character must not have survival_008");

			int beforeFood = s08FoodDrops(level, area).size();
			helper.assertTrue(killNecromorph(level, pos, 0, player),
					"the unlearned real death hurt call must succeed");
			helper.assertTrue(s08FoodDrops(level, area).size() == beforeFood
							&& Profiles.s08FoodTalent(player).cacheValue() == 0
							&& !Profiles.s08FoodTalent(player).readyForFoodDrop(),
					"an unlearned real kill must not drop or mutate S08 state");

			ItemEntity victim = new ItemEntity(level, pos.getX(), pos.getY() + 1.0, pos.getZ(),
					new ItemStack(G2Items.JUNK_VALUABLE));
			int beforeItems = level.getEntitiesOfClass(ItemEntity.class, area).size();
			level.getRandom().setSeed(0L);
			int missed = NecromorphLoot.onDeath(level, victim, player);
			helper.assertTrue(missed == 0
							&& level.getEntitiesOfClass(ItemEntity.class, area).size() == beforeItems,
					"the original fixed miss seed must still produce no ammo drop");
			level.getRandom().setSeed(4192L);
			int dropped = NecromorphLoot.onDeath(level, victim, player);
			List<ItemEntity> after = level.getEntitiesOfClass(ItemEntity.class, area);
			helper.assertTrue(dropped >= 1 && after.size() == beforeItems + 1
							&& after.stream().noneMatch(item -> item.getItem().is(G2Items.AMMO_RECYCLABLE))
							&& after.stream().anyMatch(item -> dev.g2xmc.block.AmmoPressBlock.isRecyclable(item.getItem())),
					"the original fixed hit seed must still drop scavenged ammo");
			helper.assertTrue(s08FoodDrops(level, area).size() == beforeFood
							&& Profiles.s08FoodTalent(player).cacheValue() == 0
							&& !Profiles.s08FoodTalent(player).readyForFoodDrop(),
					"unlearned original ammo kills must leave S08 inactive and untouched");
		} finally {
			Profiles.set(player, new PlayerProfile());
			Profiles.setS08FoodTalent(player, new S08FoodTalent());
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void freshCharacterDropsOnFirstConvertedBodyKill(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer killer = helper.makeMockServerPlayerInLevel();
		Profiles.get(killer).current().talents.put(S08FoodService.TALENT_ID, 3);
		BlockPos center = helper.absolutePos(new BlockPos(2, 2, 2));
		AABB area = AABB.ofSize(Vec3.atCenterOf(center), 6, 6, 6);
		Mob victim = NecromorphSpawner.spawnBody(level, center,
				dev.g2xmc.entity.G2Entities.NECROMORPH_SKELETON, Variant.RANGED, false, false);
		helper.assertTrue(victim != null && S08FoodService.foodDropDue(killer),
				"fresh character must be ready before its first actual kill");
		List<ItemEntity> before = s08FoodDrops(level, area);
		victim.hurtServer(level, level.damageSources().playerAttack(killer), 1000.0f);
		List<ItemEntity> added = s08FoodDrops(level, area).stream().filter(item -> !before.contains(item)).toList();
		helper.assertTrue(added.size() == 1 && added.getFirst().getItem().getItem() instanceof S08FoodItem
				&& added.getFirst().getItem().getCount() == 1,
				"a converted skeleton kill must spawn one usable food");
		helper.assertTrue(!S08FoodService.foodDropDue(killer) && Profiles.s08FoodTalent(killer).cacheValue() == 2,
				"the first credited death must advance the ready slot exactly once");
		added.getFirst().discard();
		helper.succeed();
	}

	private static boolean killNecromorph(ServerLevel level, BlockPos center, int index,
			ServerPlayer killer) {
		BlockPos pos = center.offset((index % 3) * 2, 0, ((index / 3) % 3) * 2);
		Mob mob = NecromorphSpawner.spawn(level, pos, Variant.MELEE, false, false);
		if (mob == null) {
			return false;
		}
		if (killer == null) {
			return mob.hurtServer(level, level.damageSources().generic(), 1000.0f);
		}
		return mob.hurtServer(level, level.damageSources().playerAttack(killer), 1000.0f);
	}

	private static List<ItemEntity> s08FoodDrops(ServerLevel level, AABB area) {
		return level.getEntitiesOfClass(ItemEntity.class, area,
				item -> s08FoodIdOf(item.getItem()) > 0);
	}

	private static int s08FoodIdOf(ItemStack stack) {
		if (stack.isEmpty()) {
			return 0;
		}
		for (int id : FormalS08FoodTable.current().globalIds()) {
			Item item = G2Items.catalogueItem(id);
			if (item != null && stack.is(item)) {
				return id;
			}
		}
		return 0;
	}
}
