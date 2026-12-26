package dev.g2xmc.block;

import dev.g2xmc.event.G2Events;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

public final class CommissionDayGameTest {
	@GameTest(maxTicks = 60)
	public void onlineTickGrantsEachObservedNewDayOnce(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		helper.assertFalse(dev.g2xmc.command.G2Permissions.admin(player.createCommandSourceStack()),
				"the daily fixture must be an ordinary player");
		PlayerProfile profile = Profiles.get(player);
		profile.tech = 0L;
		int talent = Math.max(0, Math.min(3,
				profile.current().talentLevel(CommissionBoard.DAILY_TECH_TALENT)));
		long perDay = CommissionBoard.BASE_DAILY_TECH
				+ CommissionBoard.TALENT_DAILY_TECH * talent;
		CommissionBoard.State state = CommissionBoard.state(player);
		long today = Math.floorDiv(player.level().getOverworldClockTime(),
				CommissionBoard.TICKS_PER_DAY);

		state.day = today - 1L;
		state.dailyTechDay = today - 1L;
		G2Events.tickCommissions(helper.getLevel().getServer());
		helper.assertTrue(profile.tech == perDay,
				"online tick must pay the new day once while connected");
		G2Events.tickCommissions(helper.getLevel().getServer());
		helper.assertTrue(profile.tech == perDay,
				"later ticks on the same day must deduplicate");

		state.day = today - 1L;
		state.dailyTechDay = today - 1L;
		G2Events.tickCommissions(helper.getLevel().getServer());
		helper.assertTrue(profile.tech == perDay * 2L,
				"a later observed day must pay again without relogging");
		G2Events.tickCommissions(helper.getLevel().getServer());
		helper.assertTrue(profile.tech == perDay * 2L,
				"the same day must still deduplicate for an ordinary player");
		helper.succeed();
	}
}
