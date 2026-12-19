package dev.g2xmc.loot;

import java.util.List;
import java.util.function.Predicate;

import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/** D126/D132/D133: per-player persistent pity counters, table orchestration and kill-drop wiring. */
public final class LootPityGameTest {
	@GameTest(maxTicks = 40)
	public void pityCountsPersistPerPlayerAndResetOnHit(GameTestHelper helper) {
		ServerPlayer first = helper.makeMockServerPlayerInLevel();
		ServerPlayer second = helper.makeMockServerPlayerInLevel();
		try {
			Profiles.setPity(first, new LootPity());
			Profiles.setPity(second, new LootPity());
			LootPity one = Profiles.pity(first);

			helper.assertTrue(one.misses("test_fixture") == 0 && !one.guaranteeDue("test_fixture", 1),
					"a fresh player must start with no misses and no due guarantee");
			helper.assertTrue(one.recordMiss("test_fixture") == 1
							&& one.recordMiss("test_fixture") == 2,
					"misses must increment consecutively");
			helper.assertTrue(one.guaranteeDue("test_fixture", 2)
							&& !one.guaranteeDue("test_fixture", 3),
					"the caller's threshold must be checked against the stored count");
			helper.assertTrue(one.recordMiss("other_fixture") == 1
							&& one.misses("test_fixture") == 2,
					"counters for different tables must stay independent");

			Tag saved = LootPity.CODEC.encodeStart(NbtOps.INSTANCE, one).getOrThrow();
			LootPity reloaded = LootPity.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
			helper.assertTrue(reloaded.misses("test_fixture") == 2
							&& reloaded.misses("other_fixture") == 1
							&& reloaded.guaranteeDue("test_fixture", 2),
					"counts must survive the persistent codec round-trip");
			Profiles.setPity(first, reloaded);
			helper.assertTrue(Profiles.pity(first).misses("test_fixture") == 2,
					"the reloaded attachment must remain active on the player");
			helper.assertTrue(Profiles.pity(second).misses("test_fixture") == 0,
					"another player must not see the first player's pity count");
			Profiles.pity(second).recordMiss("test_fixture");
			helper.assertTrue(Profiles.pity(first).misses("test_fixture") == 2,
					"incrementing another player's counter must not change this player's count");

			helper.assertTrue(Profiles.pity(first).recordHit("test_fixture"),
					"recording a hit must clear an existing counter");
			helper.assertTrue(Profiles.pity(first).misses("test_fixture") == 0
							&& !Profiles.pity(first).guaranteeDue("test_fixture", 1),
					"a hit must reset the tracked table's counter");
			helper.assertTrue(Profiles.pity(first).misses("other_fixture") == 1,
					"clearing one table must not clear another table");
			helper.assertFalse(Profiles.pity(first).recordHit("test_fixture"),
					"recording a hit with no counter must not report a reset");
			helper.assertTrue(Profiles.pity(first).reset("other_fixture") == 1
							&& Profiles.pity(first).tableIds().isEmpty(),
					"an explicit reset must clear the counter and remove the table");

			boolean rejectedZeroThreshold = false;
			try {
				LootPity.guaranteeDue(0, 0);
			} catch (IllegalArgumentException expectedFailure) {
				rejectedZeroThreshold = true;
			}
			helper.assertTrue(rejectedZeroThreshold, "a zero pity threshold must be rejected");
			boolean rejectedNegativeMisses = false;
			try {
				LootPity.guaranteeDue(-1, 1);
			} catch (IllegalArgumentException expectedFailure) {
				rejectedNegativeMisses = true;
			}
			helper.assertTrue(rejectedNegativeMisses, "negative misses must be rejected");
			boolean rejectedBlank = false;
			try {
				one.misses(" ");
			} catch (IllegalArgumentException expectedFailure) {
				rejectedBlank = true;
			}
			helper.assertTrue(rejectedBlank, "a blank table id must be rejected");
		} finally {
			Profiles.setPity(first, new LootPity());
			Profiles.setPity(second, new LootPity());
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void pityRollUsesCallerGuaranteedTableAfterThresholdAndResets(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			Profiles.setPity(player, new LootPity());
			LootPity pity = Profiles.pity(player);
			SeededLootTable.Table normal = new SeededLootTable.Table("test_normal_fixture",
					List.of(new SeededLootTable.Entry(G2Items.JUNK_VALUABLE, 1, 1, 1)));
			SeededLootTable.Table guaranteed = new SeededLootTable.Table("test_guaranteed_fixture",
					List.of(new SeededLootTable.Entry(G2Items.AMMO_RECYCLABLE, 1, 2, 2)));
			PityLoot.Rule rule = new PityLoot.Rule("test_pity_fixture", 2, guaranteed);
			Predicate<List<ItemStack>> rareHit = stacks -> stacks.stream()
					.anyMatch(stack -> stack.is(G2Items.AMMO_RECYCLABLE));

			PityLoot.Result first = PityLoot.roll(normal, 101L, 1, pity, rule, rareHit);
			helper.assertFalse(first.guaranteed(),
					"the first roll is below threshold and must not use the guaranteed table");
			helper.assertTrue(first.missesAfter() == 1 && first.stacks().size() == 1
							&& first.stacks().get(0).is(G2Items.JUNK_VALUABLE)
							&& first.stacks().get(0).getCount() == 1,
					"a normal miss must return the normal stack and report one miss");
			helper.assertTrue(pity.misses("test_pity_fixture") == 1,
					"a miss must increment the caller's tracked counter");

			Tag saved = LootPity.CODEC.encodeStart(NbtOps.INSTANCE, pity).getOrThrow();
			LootPity reloaded = LootPity.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
			Profiles.setPity(player, reloaded);

			PityLoot.Result second = PityLoot.roll(normal, 102L, 1, Profiles.pity(player), rule, rareHit);
			helper.assertFalse(second.guaranteed(),
					"the second miss must still use the normal table before the threshold is due");
			helper.assertTrue(second.missesAfter() == 2
							&& Profiles.pity(player).misses("test_pity_fixture") == 2,
					"the reloaded counter must reach the caller's threshold after the second miss");
			helper.assertTrue(Profiles.pity(player).guaranteeDue("test_pity_fixture", 2),
					"reaching the caller's threshold must make the guarantee due");

			PityLoot.Result third = PityLoot.roll(normal, 103L, 1, Profiles.pity(player), rule, rareHit);
			helper.assertTrue(third.guaranteed(),
					"the threshold must roll the guaranteed table on the next request");
			helper.assertTrue(third.missesAfter() == 0 && third.stacks().size() == 1
							&& third.stacks().get(0).is(G2Items.AMMO_RECYCLABLE)
							&& third.stacks().get(0).getCount() == 2,
					"the guaranteed table must be rolled once with its configured count");
			helper.assertTrue(third.stacks().stream().noneMatch(stack -> stack.is(G2Items.JUNK_VALUABLE)),
					"a guaranteed roll must not also roll the normal table");
			helper.assertTrue(Profiles.pity(player).misses("test_pity_fixture") == 0
							&& !Profiles.pity(player).guaranteeDue("test_pity_fixture", 2),
					"the guaranteed roll must clear the tracked counter");

			PityLoot.Result fourth = PityLoot.roll(normal, 104L, 1, Profiles.pity(player), rule, rareHit);
			helper.assertTrue(!fourth.guaranteed() && fourth.missesAfter() == 1
							&& fourth.stacks().get(0).is(G2Items.JUNK_VALUABLE),
					"after a guarantee the normal table must be rolled again and start a new miss count");

			Profiles.pity(player).reset("test_pity_fixture");
			Profiles.pity(player).recordMiss("test_pity_fixture");
			SeededLootTable.Table hitNormal = new SeededLootTable.Table("test_hit_fixture",
					List.of(new SeededLootTable.Entry(G2Items.AMMO_RECYCLABLE, 1, 1, 1)));
			PityLoot.Result hit = PityLoot.roll(hitNormal, 105L, 1, Profiles.pity(player), rule, rareHit);
			helper.assertTrue(!hit.guaranteed() && hit.missesAfter() == 0
							&& hit.stacks().get(0).is(G2Items.AMMO_RECYCLABLE),
					"a caller-defined hit must keep the normal roll and report no misses");
			helper.assertTrue(Profiles.pity(player).misses("test_pity_fixture") == 0,
					"a caller-defined hit must clear the existing miss count");

			boolean rejectedZeroThreshold = false;
			try {
				new PityLoot.Rule("test_pity_fixture", 0, guaranteed);
			} catch (IllegalArgumentException expectedFailure) {
				rejectedZeroThreshold = true;
			}
			helper.assertTrue(rejectedZeroThreshold, "a zero threshold rule must be rejected");
			boolean rejectedBlankId = false;
			try {
				new PityLoot.Rule(" ", 1, guaranteed);
			} catch (IllegalArgumentException expectedFailure) {
				rejectedBlankId = true;
			}
			helper.assertTrue(rejectedBlankId, "a blank rule table id must be rejected");
		} finally {
			Profiles.setPity(player, new LootPity());
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void necromorphKillDoesNotWriteSelfInventedPityCounters(GameTestHelper helper) {
		ServerPlayer killer = helper.makeMockServerPlayerInLevel();
		ServerLevel level = helper.getLevel();
		try {
			Profiles.setPity(killer, new LootPity());
			ItemEntity victim = new ItemEntity(level, 0.0, 100.0, 0.0,
					new ItemStack(G2Items.JUNK_VALUABLE));

			// Default kill with an empty attachment must neither create nor clear a counter.
			level.getRandom().setSeed(0L);
			helper.assertTrue(NecromorphLoot.onDeath(level, victim, killer) == 0,
					"the fixed miss seed must produce no drop");
			helper.assertTrue(Profiles.pity(killer).tableIds().isEmpty(),
					"a default credited miss must not create a new pity counter");
			level.getRandom().setSeed(4192L);
			helper.assertTrue(NecromorphLoot.onDeath(level, victim, killer) >= 1,
					"the fixed hit seed must produce a drop");
			helper.assertTrue(Profiles.pity(killer).tableIds().isEmpty(),
					"a default credited drop must not create or clear a pity counter");

			LootPity pity = new LootPity();
			pity.recordMiss("necromorph_loot");
			pity.recordMiss("necromorph_loot");
			pity.recordMiss("necromorph_loot");
			pity.recordMiss("other_fixture");
			Profiles.setPity(killer, pity);

			// Fixed seed 0: nextDouble 0.731 >= 0.09 small-tier chance -> no drop.
			level.getRandom().setSeed(0L);
			int missed = NecromorphLoot.onDeath(level, victim, killer);
			helper.assertTrue(missed == 0,
					"the fixed miss seed must produce no drop, got " + missed);
			helper.assertTrue(Profiles.pity(killer).misses("necromorph_loot") == 3
							&& Profiles.pity(killer).misses("other_fixture") == 1
							&& Profiles.pity(killer).tableIds().size() == 2,
					"a credited kill with no drop must not write a self-invented necromorph_loot counter");

			// Fixed seed 4192: nextDouble 0.0893 < 0.09 -> a drop.
			level.getRandom().setSeed(4192L);
			int dropped = NecromorphLoot.onDeath(level, victim, killer);
			helper.assertTrue(dropped >= 1,
					"the fixed hit seed must produce a drop, got " + dropped);
			helper.assertTrue(Profiles.pity(killer).misses("necromorph_loot") == 3
							&& Profiles.pity(killer).misses("other_fixture") == 1
							&& Profiles.pity(killer).tableIds().size() == 2,
					"a credited kill with a drop must not clear a self-invented necromorph_loot counter");

			level.getRandom().setSeed(0L);
			NecromorphLoot.onDeath(level, victim, null);
			helper.assertTrue(Profiles.pity(killer).misses("necromorph_loot") == 3
							&& Profiles.pity(killer).misses("other_fixture") == 1,
					"a kill without a credited player must not change any player's counter");
		} finally {
			Profiles.setPity(killer, new LootPity());
		}
		helper.succeed();
	}
}
