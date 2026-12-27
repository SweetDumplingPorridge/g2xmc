package dev.g2xmc.gametest;

import dev.g2xmc.command.G2Permissions;
import dev.g2xmc.net.GrowthActionPayload;
import dev.g2xmc.net.ProfileSync;
import dev.g2xmc.player.GrowthActions;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.world.camp.CampPurchases;
import dev.g2xmc.world.camp.CampSavedData;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import dev.g2xmc.world.camp.FacilityBindings;
import dev.g2xmc.world.camp.MemberStationMenu;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public final class MemberStationGameTest {
	private static GrowthActionPayload request(ServerPlayer player, String target) {
		return new GrowthActionPayload(GrowthActionPayload.CHARACTER, target,
				Profiles.get(player).active, ProfileSync.version(player));
	}

	private static void assertSwitchRefused(GameTestHelper helper, ServerPlayer player,
			String target, String message) {
		String active = Profiles.get(player).active;
		GrowthActions.Result result = GrowthActions.handle(player, request(player, target));
		helper.assertTrue(result != GrowthActions.Result.APPLIED, message + ", got " + result);
		helper.assertTrue(active.equals(Profiles.get(player).active),
				message + " must not change the active character");
	}

	@GameTest(maxTicks = 80)
	public void memberStationRequiresActivationAuthorizationBindingAndRange(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		MinecraftServer server = level.getServer();
		CampSavedData original = CampPurchases.data(server);
		CampSavedData ledger = new CampSavedData();
		ServerPlayer player = MockConnection.named(helper, "MemberStationA");
		BlockPos terminalRelative = new BlockPos(2, 1, 2);
		BlockPos stationRelative = new BlockPos(3, 1, 2);
		BlockPos terminal = helper.absolutePos(terminalRelative);
		BlockPos station = helper.absolutePos(stationRelative);
		try {
			server.getDataStorage().set(CampSavedData.TYPE, ledger);
			helper.assertFalse(G2Permissions.admin(player.createCommandSourceStack()),
					"fixture must start without operator permission");
			helper.assertTrue("aya".equals(Profiles.get(player).active),
					"precondition: fresh player starts as aya");
			assertSwitchRefused(helper, player, "mmj",
					"ordinary K character switch is refused without a member station");

			helper.setBlock(terminalRelative, G2Blocks.CAMP_TERMINAL);
			helper.setBlock(stationRelative, G2Blocks.MEMBER_STATION);
			player.setPos(station.getX() + 0.5D, station.getY() + 1.0D, station.getZ() + 0.5D);
			helper.assertFalse(MemberStationMenu.open(player, station),
					"unactivated camp cannot open the member station");
			assertSwitchRefused(helper, player, "mmj",
					"normal K stays refused before the camp is activated");

			var campId = FacilityBindings.activate(level, terminal);
			helper.assertTrue(campId != null, "ordinary activation registers the camp");
			helper.assertFalse(FacilityBindings.bind(level, station, Facility.EXPEDITION_MEMBER_STATION),
					"member station cannot bind without camp authorization");
			helper.assertFalse(MemberStationMenu.open(player, station),
					"unauthorized camp cannot open the member station");
			assertSwitchRefused(helper, player, "mmj",
					"normal K stays refused without member station authorization");

			ledger.authorize(campId, Facility.EXPEDITION_MEMBER_STATION);
			helper.assertTrue(FacilityBindings.bind(level, station, Facility.EXPEDITION_MEMBER_STATION),
					"authorized camp binds the member station");
			assertSwitchRefused(helper, player, "mmj",
					"normal K stays refused until the member station menu is open");
			helper.assertTrue(MemberStationMenu.open(player, station),
					"authorized bound member station opens");
			helper.assertTrue(player.containerMenu instanceof MemberStationMenu,
					"player holds the member station menu");
			GrowthActions.Result switched = GrowthActions.handle(player, request(player, "mmj"));
			helper.assertTrue(switched == GrowthActions.Result.APPLIED,
					"member station allows character switching, got " + switched);
			helper.assertTrue("mmj".equals(Profiles.get(player).active),
					"active character becomes mmj");

			player.closeContainer();
			helper.assertTrue(MemberStationMenu.open(player, station),
					"member station reopens while still valid");
			player.setPos(station.getX() + 32.5D, station.getY() + 1.0D, station.getZ() + 0.5D);
			assertSwitchRefused(helper, player, "aya",
					"out-of-range member station session cannot switch characters");
			helper.assertFalse(MemberStationMenu.open(player, station),
					"out-of-range member station open is refused");

			player.setPos(station.getX() + 0.5D, station.getY() + 1.0D, station.getZ() + 0.5D);
			player.closeContainer();
			helper.assertTrue(MemberStationMenu.open(player, station),
					"member station reopens after returning");
			helper.destroyBlock(terminalRelative);
			assertSwitchRefused(helper, player, "aya",
					"demolished terminal rejects member station switching");
			helper.assertFalse(MemberStationMenu.open(player, station),
					"demolished terminal rejects reopening the member station");
			helper.assertTrue("mmj".equals(Profiles.get(player).active),
					"refused switches leave the active character unchanged");
		} finally {
			player.closeContainer();
			player.disconnect();
			server.getPlayerList().remove(player);
			server.getDataStorage().set(CampSavedData.TYPE, original);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void debugSwitchSurvivesDeopButNeverEnablesItself(GameTestHelper helper) {
		var player = MockConnection.named(helper, "SwitchDebug");
		var server = helper.getLevel().getServer();
		var players = server.getPlayerList();
		try {
			assertSwitchRefused(helper, player, "mmj", "closed by default");
			var commands = server.getCommands();
			commands.performPrefixedCommand(player.createCommandSourceStack(), "g2 debug anywhereSwitch true");
			assertSwitchRefused(helper, player, "mmj", "ordinary command blocked");
			players.op(player.nameAndId(), java.util.Optional.of(
					net.minecraft.server.permissions.LevelBasedPermissionSet.GAMEMASTER), java.util.Optional.empty());
			assertSwitchRefused(helper, player, "mmj", "op alone does not enable switching");
			commands.performPrefixedCommand(player.createCommandSourceStack(), "g2 debug anywhereSwitch true");
			players.deop(player.nameAndId());
			helper.assertFalse(G2Permissions.admin(player.createCommandSourceStack()), "privileges revoked");
			helper.assertTrue(GrowthActions.handle(player, request(player, "mmj")) == GrowthActions.Result.APPLIED,
					"explicit debug switch survives deop");
			players.op(player.nameAndId(), java.util.Optional.of(
					net.minecraft.server.permissions.LevelBasedPermissionSet.GAMEMASTER), java.util.Optional.empty());
			commands.performPrefixedCommand(player.createCommandSourceStack(), "g2 debug anywhereSwitch false");
			assertSwitchRefused(helper, player, "aya", "explicitly switched off");
		} finally {
			if (G2Permissions.admin(player.createCommandSourceStack())) players.deop(player.nameAndId());
			player.disconnect();
			players.remove(player);
		}
		helper.succeed();
	}
}
