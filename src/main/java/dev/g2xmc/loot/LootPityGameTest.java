package dev.g2xmc.loot;

import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;

/** D126: per-player persistent pity counters, codec restart, hit reset and isolation. */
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
}
