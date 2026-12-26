package dev.g2xmc.gametest;

import dev.g2xmc.attachment.AttachmentItems;
import dev.g2xmc.attachment.AttachmentMarket;
import dev.g2xmc.attachment.Attachments;
import dev.g2xmc.attachment.WeaponAttachments;
import dev.g2xmc.character.CharacterSwitch;
import dev.g2xmc.combat.ArmoryService;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.combat.WeaponReserve;
import dev.g2xmc.net.ArmoryAction;
import dev.g2xmc.net.ArmorySnapshot;
import dev.g2xmc.net.RequestBudget;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.world.camp.ArmoryMenu;
import dev.g2xmc.world.camp.CampPurchases;
import dev.g2xmc.world.camp.CampSavedData;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import dev.g2xmc.world.camp.FacilityBindings;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public final class ArmoryMenuGameTest {
	private static long count(ServerPlayer player, String model) {
		return Profiles.get(player).loadout.armory().guns().stream().filter(g -> model.equals(g.model())).count();
	}

	private static BlockPos placeVault(GameTestHelper helper, CampSavedData data, Facility authorized) {
		var station = new BlockPos(2, 1, 1);
		helper.setBlock(station, G2Blocks.WEAPON_VAULT);
		helper.setBlock(1, 1, 1, G2Blocks.CAMP_TERMINAL);
		var pos = helper.absolutePos(station);
		var camp = FacilityBindings.activate(helper.getLevel(), pos.offset(-1, 0, 0));
		if (authorized != null) {
			data.authorize(camp, authorized);
		}
		return pos;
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
				RequestBudget.clear(a.getUUID());
				for (int i = 0; i < 4; i++) {
					helper.assertTrue(RequestBudget.tryConsume(a.getUUID(), a.level().getGameTime(),
							RequestBudget.Channel.CAMP), "budget precondition " + i);
				}
				helper.assertFalse(ArmoryMenu.handleRequest(a, equip),
						"an over-budget armory click must be dropped");
				helper.assertTrue(Profiles.get(a).loadout.slotOf(smg.id()) < 0,
						"a throttled request must not equip the gun");
				RequestBudget.clear(a.getUUID());
				helper.assertTrue(ArmoryMenu.handleRequest(a, equip), "take out granted gun");
				RequestBudget.clear(a.getUUID());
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
					AttachmentMarket.Offer partOffer = AttachmentMarket.offers().stream()
							.filter(offer -> offer.price() >= 10).findFirst().orElseThrow();
					var partDefinition = Attachments.byId(partOffer.itemId());
					helper.assertTrue(partDefinition != null, "fixture offer must have a definition");
					ItemStack part = AttachmentItems.stackOf(partDefinition);
					helper.assertTrue(!part.isEmpty(), "fixture part must have an item");
					CompoundTag partTag = new CompoundTag();
					partTag.putBoolean(ArmoryService.SEARCH_MARKER, true);
					part.set(DataComponents.CUSTOM_DATA, CustomData.of(partTag));
					int partPayout = ArmoryService.partPrice(part);
					helper.assertTrue(partPayout > 0, "fixture part must have a payout");
					a.getInventory().setItem(0, part);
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
					long beforePart = Profiles.get(a).tech;
					MockConnection.drainOutbound(a);
					var partAction = new ArmoryAction(menu.containerId, menu.version(),
							new String(ArmoryAction.PART), ArmorySnapshot.ZERO_ID, 0);
					helper.assertTrue(menu.accept(a, partAction), "exchange the found part");
					helper.assertTrue(a.getInventory().getItem(0).isEmpty(), "one part is consumed");
					helper.assertTrue(Profiles.get(a).tech == beforePart + partPayout,
							"part exchange pays the quoted amount");
					helper.assertTrue(MockConnection.drainOutbound(a).stream()
							.anyMatch(packet -> packet instanceof ClientboundContainerSetSlotPacket slot
									&& slot.getContainerId() == 0 && slot.getSlot() == net.minecraft.world.inventory.InventoryMenu.USE_ROW_SLOT_START && slot.getItem().isEmpty()),
							"the consumed part must reach the client inventory");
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

	@GameTest(maxTicks = 40)
	public void unpermissionedCampRefusesVaultOpenAndStarterGrant(GameTestHelper helper) {
		var level = helper.getLevel();
		var server = level.getServer();
		var original = CampPurchases.data(server);
		var data = new CampSavedData();
		var player = MockConnection.named(helper, "VaultNoAuth");
		try {
			server.getDataStorage().set(CampSavedData.TYPE, data);
			var pos = placeVault(helper, data, Facility.AMMO_RECYCLING_STATION);
			var camp = FacilityBindings.campAt(level, pos.offset(-1, 0, 0));
			player.setPos(pos.getX() + 1.5, pos.getY(), pos.getZ() + 0.5);
			helper.assertFalse(FacilityBindings.bind(level, pos, Facility.WEAPON_VAULT),
					"a camp without the vault authorization cannot bind it");
			helper.assertTrue(data.bindStation(camp, Facility.WEAPON_VAULT, level.dimension(),
							pos.getX(), pos.getY(), pos.getZ()),
					"fixture: seed a binding for the unauthorized channel");
			helper.assertFalse(FacilityBindings.valid(level, pos, Facility.WEAPON_VAULT),
					"an unauthorized binding must stay invalid");
			helper.assertFalse(ArmoryMenu.open(player, pos),
					"an unauthorized vault must refuse to open");
			helper.assertTrue(!ArmoryService.open(player).isEmpty(),
					"the service re-checks the camp authorization");
			helper.assertTrue(count(player, "smg") == 0,
					"a refused open must not grant a starter");
			helper.assertFalse(Profiles.get(player).loadout.armory().claimed(),
					"a refused open must not consume the claim");
		} finally {
			player.closeContainer();
			player.disconnect();
			server.getPlayerList().remove(player);
			server.getDataStorage().set(CampSavedData.TYPE, original);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void outOfRangeVaultRefusesOpenAndStarterGrant(GameTestHelper helper) {
		var level = helper.getLevel();
		var server = level.getServer();
		var original = CampPurchases.data(server);
		var data = new CampSavedData();
		var player = MockConnection.named(helper, "ArmoryRange");
		try {
			server.getDataStorage().set(CampSavedData.TYPE, data);
			var pos = placeVault(helper, data, Facility.WEAPON_VAULT);
			helper.assertTrue(FacilityBindings.bind(level, pos, Facility.WEAPON_VAULT), "fixture vault binds");
			player.setPos(pos.getX() + 9.5, pos.getY(), pos.getZ() + 0.5);
			helper.assertFalse(ArmoryMenu.open(player, pos),
					"a player nine blocks away is outside the vault menu's reach");
			helper.assertTrue(count(player, "smg") == 0
							&& !Profiles.get(player).loadout.armory().claimed(),
					"a distant open must not grant or claim");
			player.setPos(pos.getX() + 33.5, pos.getY(), pos.getZ() + 0.5);
			helper.assertTrue(!ArmoryService.open(player).isEmpty(),
					"the service refuses beyond its own range");
			helper.assertTrue(count(player, "smg") == 0,
					"a denied service open must not grant");
			player.setPos(pos.getX() + 1.5, pos.getY(), pos.getZ() + 0.5);
			helper.assertTrue(ArmoryMenu.open(player, pos) && count(player, "smg") == 1,
					"the same vault grants once the player returns");
		} finally {
			player.closeContainer();
			player.disconnect();
			server.getPlayerList().remove(player);
			server.getDataStorage().set(CampSavedData.TYPE, original);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void respawnKeepsStarterOnceWithAttachmentsAndAmmo(GameTestHelper helper) {
		var level = helper.getLevel();
		var server = level.getServer();
		var original = CampPurchases.data(server);
		var data = new CampSavedData();
		ServerPlayer active = MockConnection.named(helper, "ArmoryRespawn");
		try {
			server.getDataStorage().set(CampSavedData.TYPE, data);
			var pos = placeVault(helper, data, Facility.WEAPON_VAULT);
			helper.assertTrue(FacilityBindings.bind(level, pos, Facility.WEAPON_VAULT), "fixture vault binds");
			active.setPos(pos.getX() + 1.5, pos.getY(), pos.getZ() + 0.5);
			helper.assertTrue(ArmoryMenu.open(active, pos), "fixture: first valid open");
			var guns = Profiles.get(active).loadout.armory().guns().stream().filter(g -> g.model().equals("smg")).toList();
			helper.assertTrue(guns.size() == 1 && "smg".equals(guns.get(0).model()),
					"fixture: one starter smg");
			GunState smg = guns.get(0);
			var offer = AttachmentMarket.offers().get(0);
			var attachments = WeaponAttachments.EMPTY.with(offer.slot(), offer.itemId());
			smg.setAttachments(attachments);
			helper.assertTrue(ArmoryService.equip(active, smg.id(), WeaponLoadout.MAIN_FIRST).isEmpty(),
					"carry the starter smg");
			smg.setMagazine(5);
			helper.assertTrue(Profiles.get(active).loadout.armory().pendingAmmo() == 0,
					"starter ammo was claimed on the first open");
			active.closeContainer();

			ServerPlayer old = active;
			new ServerboundPlayerLoadedPacket().handle(old.connection);
			old.kill(level);
			helper.assertFalse(old.isAlive(), "precondition: the connected player died");
			new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN)
					.handle(old.connection);
			ServerPlayer reborn = old.connection.player;
			active = reborn;
			helper.assertTrue(reborn != null && reborn != old && reborn.isAlive(),
					"a real death respawn must produce a live replacement");
			var profile = Profiles.get(reborn);
			var armory = profile.loadout.armory();
			helper.assertTrue(count(reborn, "smg") == 1 && armory.claimed(),
					"respawn must neither re-grant nor lose the claim");
			GunState survivor = armory.find(smg.id());
			helper.assertTrue(survivor.id().equals(smg.id())
							&& survivor.origin() == GunState.Origin.STARTER
							&& attachments.equals(survivor.attachments()),
					"the same starter and its attachment survive respawn");
			helper.assertTrue(profile.loadout.slotOf(survivor.id()) == WeaponLoadout.MAIN_FIRST
							&& survivor.magazine() == 5
							&& WeaponReserve.of(survivor) == ArmoryService.starterAmmo(),
					"equipped slot, magazine and reserve survive respawn");

			reborn.setPos(pos.getX() + 1.5, pos.getY(), pos.getZ() + 0.5);
			helper.assertTrue(ArmoryMenu.open(reborn, pos), "reopen after respawn");
			var reopened = Profiles.get(reborn).loadout.armory();
			helper.assertTrue(count(reborn, "smg") == 1
							&& reopened.find(smg.id()).id().equals(smg.id())
							&& WeaponReserve.of(reopened.find(smg.id())) == ArmoryService.starterAmmo(),
					"reopening after respawn grants nothing and keeps the rounds");
		} finally {
			if (active != null) {
				active.closeContainer();
				active.disconnect();
				server.getPlayerList().remove(active);
			}
			server.getDataStorage().set(CampSavedData.TYPE, original);
		}
		helper.succeed();
	}
}
