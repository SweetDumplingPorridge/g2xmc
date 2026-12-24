package dev.g2xmc.gametest;

import dev.g2xmc.character.CharacterSwitch;
import dev.g2xmc.combat.ArmoryService;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.combat.WeaponReserve;
import dev.g2xmc.net.ArmoryAction;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.world.camp.ArmoryMenu;
import dev.g2xmc.world.camp.CampPurchases;
import dev.g2xmc.world.camp.CampSavedData;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import dev.g2xmc.world.camp.FacilityBindings;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

public final class ArmoryMenuGameTest {
	private static long count(ServerPlayer player, String model) {
		return Profiles.get(player).loadout.armory().guns().stream().filter(g -> model.equals(g.model())).count();
	}

	@GameTest(maxTicks = 80)
	public void privateGunsAcrossTwoRealCampTerminals(GameTestHelper helper) {
		var level = helper.getLevel();
		var server = level.getServer();
		var original = CampPurchases.data(server);
		var data = new CampSavedData();
		var a = MockConnection.named(helper, "VaultA");
		var b = MockConnection.named(helper, "VaultB");
		try {
			server.getDataStorage().set(CampSavedData.TYPE, data);
			for (int z : new int[]{1, 4}) {
				var station = new BlockPos(2, 1, z);
				helper.setBlock(station, G2Blocks.WEAPON_VAULT);
				helper.setBlock(1, 1, z, G2Blocks.CAMP_TERMINAL);
				var pos = helper.absolutePos(station);
				var camp = FacilityBindings.activate(level, pos.offset(-1, 0, 0));
				a.setPos(pos.getX() + 1.5, pos.getY(), pos.getZ() + 0.5);
				b.setPos(a.getX(), a.getY(), a.getZ());
				helper.assertFalse(ArmoryMenu.open(a, pos), "no grant from unbound vault");
				helper.assertTrue(count(a, "smg") == (z == 1 ? 0 : 1), "rejected open changed ownership");
				data.authorize(camp, Facility.WEAPON_VAULT);
				helper.assertTrue(FacilityBindings.bind(level, pos, Facility.WEAPON_VAULT), "bind");
				helper.assertTrue(ArmoryMenu.open(a, pos), "open valid bound vault");
				var menu = (ArmoryMenu) a.containerMenu;
				var guns = Profiles.get(a).loadout.armory().guns();
				GunState smg = guns.stream().filter(g -> g.model().equals("smg")).findFirst().orElseThrow();
				helper.assertTrue(count(a, "smg") == 1 && smg.origin() == GunState.Origin.STARTER,
						"starter issued exactly once per player");
				helper.assertTrue(smg.magazine() == 0 && WeaponReserve.of(smg) == 35,
						"one starter magazine of reserve across camps");
				helper.assertTrue(count(b, "smg") == 0, "facility access must not share guns");
				var equip = new ArmoryAction(menu.containerId, menu.version(), ArmoryAction.EQUIP, smg.id(), 0);
				helper.assertFalse(menu.accept(b, equip), "another viewer cannot submit an action");
				helper.assertTrue(menu.accept(a, equip), "take out granted gun");
				helper.assertFalse(menu.accept(a, equip), "double click cannot replay");
				helper.assertTrue(menu.accept(a, new ArmoryAction(menu.containerId, menu.version(),
						ArmoryAction.STORE, smg.id(), 0)), "store gun");
				a.closeContainer();
				helper.assertFalse(menu.accept(a, equip), "closed session");
				if (z == 1) {
					CharacterSwitch.switchTo(a, "mmj", false);
					helper.assertTrue("light_pistol".equals(Profiles.get(a).loadout.get(WeaponLoadout.SIDEARM).model()),
							"switch equips free pistol away from vault");
					CharacterSwitch.switchTo(a, "aya", false);
					helper.assertTrue("camera".equals(Profiles.get(a).loadout.get(WeaponLoadout.SIDEARM).model())
							&& count(a, "light_pistol") == 1, "locked camera returns pistol to collection");
				} else {
					helper.assertTrue(ArmoryMenu.open(b, pos) && count(b, "smg") == 1, "second player gets own grant");
					b.closeContainer();
					helper.assertTrue(ArmoryService.search(a, "smg").isEmpty(), "add a spare");
					helper.assertTrue(ArmoryMenu.open(a, pos), "reopen to preview");
					menu = (ArmoryMenu) a.containerMenu;
					var spare = Profiles.get(a).loadout.armory().guns().stream()
							.filter(g -> g.origin() == GunState.Origin.SEARCH).findFirst().orElseThrow();
					long tech = Profiles.get(a).tech;
					int index = Profiles.get(a).loadout.armory().guns().indexOf(spare);
					var jump = new ArmoryAction(menu.containerId, menu.version(), ArmoryAction.PAGE,
							dev.g2xmc.net.ArmorySnapshot.ZERO_ID, index / dev.g2xmc.net.ArmorySnapshot.PAGE_SIZE);
					helper.assertTrue(menu.accept(a, jump), "visit the page containing the spare");
					var stale = new ArmoryAction(menu.containerId, menu.version(), ArmoryAction.EXCHANGE, spare.id(), 99);
					helper.assertFalse(menu.accept(a, stale), "mismatched displayed quote");
					helper.assertTrue(Profiles.get(a).tech == tech && count(a, "smg") == 2, "no stale payment");
					var sell = new ArmoryAction(menu.containerId, menu.version(), ArmoryAction.EXCHANGE, spare.id(), 100);
					helper.assertTrue(menu.accept(a, sell) && !menu.accept(a, sell), "exchange once");
					helper.assertTrue(Profiles.get(a).tech == tech + 100 && count(a, "smg") == 1,
							"one spare sold, starter preserved");
				}
			}
		} finally {
			for (ServerPlayer player : new ServerPlayer[]{a, b}) {
				player.closeContainer();
				player.disconnect();
				server.getPlayerList().remove(player);
			}
			server.getDataStorage().set(CampSavedData.TYPE, original);
		}
		helper.succeed();
	}
}
