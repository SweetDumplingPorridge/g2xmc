package dev.g2xmc.attachment;

import dev.g2xmc.gametest.MockConnection;
import java.util.Optional;
import java.util.UUID;

import dev.g2xmc.combat.AttachmentEffects;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.combat.WeaponReserve;
import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.net.RequestBudget;
import dev.g2xmc.player.Economy;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Ammunition conservation and paid-delivery tests for loadout guns and attachments. */
public final class AttachmentConservationGameTest {
	private static final int SLOT = 1;

	private record MagazineFixture(GunState gun, AttachmentMarket.Offer offer, Attachment definition) {
	}

	private static int capacityWith(ServerPlayer player, WeaponDefinition weapon, WeaponAttachments attachments) {
		return AttachmentEffects.resolve(weapon.id(), attachments)
				.magazineCapacity(player, weapon.mc().magazine());
	}

	private static MagazineFixture magazineFixture(ServerPlayer player) {
		PlayerProfile profile = Profiles.get(player);
		for (WeaponDefinition weapon : GameplayData.weapons().values()) {
			if (WeaponReserve.unlimited(weapon, SLOT)) {
				continue;
			}
			GunState probe = GunState.create(weapon.id());
			int base = capacityWith(player, weapon, WeaponAttachments.EMPTY);
			for (AttachmentMarket.Offer offer : AttachmentMarket.offers()) {
				if (offer.slot() != AttachmentSlot.MAG
						|| offer.currency() != EconomyRules.Currency.TECH) {
					continue;
				}
				Attachment definition = Attachments.byId(offer.itemId());
				if (definition == null || !AttachmentCompatibility.allows(probe, definition)
						|| AttachmentItems.item(definition) == null) {
					continue;
				}
				int expanded = capacityWith(player, weapon,
						WeaponAttachments.EMPTY.with(AttachmentSlot.MAG, definition.id()));
				if (expanded > base) {
					profile.loadout = profile.loadout.with(SLOT, GunState.create(weapon.id()));
					return new MagazineFixture(profile.loadout.get(SLOT), offer, definition);
				}
			}
		}
		return null;
	}

	private static int countOf(ServerPlayer player, Item item) {
		int total = 0;
		for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (stack.is(item)) {
				total += stack.getCount();
			}
		}
		return total;
	}

	@GameTest(maxTicks = 60)
	public void detachingMagazinePreservesRounds(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		MagazineFixture fixture = magazineFixture(player);
		helper.assertTrue(fixture != null, "a compatible magazine with a positive capacity bonus is required");
		GunState gun = fixture.gun();
		WeaponDefinition weapon = gun.definition();
		Item part = AttachmentItems.item(fixture.definition());
		int base = capacityWith(player, weapon, WeaponAttachments.EMPTY);

		AttachmentInstall.Result installed = AttachmentInstall.install(player, gun, new ItemStack(part));
		helper.assertTrue(installed.outcome() == AttachmentInstall.Outcome.INSTALLED,
				"magazine install must succeed, got " + installed.outcome());
		int expanded = capacityWith(player, weapon, WeaponAttachments.of(gun));
		int overflow = expanded - base;
		helper.assertTrue(overflow > 0, "the fixture must actually increase magazine capacity");
		helper.assertTrue(WeaponReserve.capacity(player, weapon, gun) >= 3,
				"precondition: the reserve must hold the initial three rounds");

		WeaponReserve.set(gun, 3);
		gun.setMagazine(expanded);
		AttachmentInstall.Result removed = AttachmentInstall.remove(player, gun, AttachmentSlot.MAG);
		helper.assertTrue(removed.outcome() == AttachmentInstall.Outcome.REMOVED,
				"magazine removal must succeed, got " + removed.outcome());
		helper.assertTrue(gun.magazine() == base,
				"loaded rounds must fit the base magazine, got " + gun.magazine() + "/" + base);
		helper.assertTrue(WeaponReserve.of(gun) == 3 + overflow,
				"displaced rounds must move to the reserve without loss, expected "
						+ (3 + overflow) + ", got " + WeaponReserve.of(gun));
		helper.assertTrue(WeaponAttachments.of(gun).get(AttachmentSlot.MAG).isEmpty(),
				"the magazine slot must be empty after removal");
		helper.assertTrue(countOf(player, part) == 1,
				"the removed magazine must be returned exactly once, bag has " + countOf(player, part));
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void detachingNamedMagazinePreservesRoundsAndComponents(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		MagazineFixture fixture = magazineFixture(player);
		helper.assertTrue(fixture != null, "a compatible magazine with a positive capacity bonus is required");
		GunState gun = fixture.gun();
		WeaponDefinition weapon = gun.definition();
		Item part = AttachmentItems.item(fixture.definition());
		int base = capacityWith(player, weapon, WeaponAttachments.EMPTY);
		ItemStack named = new ItemStack(part);
		named.set(DataComponents.CUSTOM_NAME, Component.literal("Trophy magazine"));
		ItemStack original = named.copy();

		AttachmentInstall.Result installed = AttachmentInstall.install(player, gun, named);
		helper.assertTrue(installed.outcome() == AttachmentInstall.Outcome.INSTALLED,
				"named magazine install must succeed, got " + installed.outcome());
		helper.assertTrue(named.isEmpty(), "install must consume exactly one part");
		int expanded = capacityWith(player, weapon, WeaponAttachments.of(gun));
		int overflow = expanded - base;
		helper.assertTrue(overflow > 0, "the fixture must actually increase magazine capacity");
		helper.assertTrue(WeaponReserve.capacity(player, weapon, gun) >= 3 + overflow,
				"precondition: the reserve must have room for the displaced rounds");
		WeaponReserve.set(gun, 3);
		gun.setMagazine(expanded);

		AttachmentInstall.Result removed = AttachmentInstall.remove(player, gun, AttachmentSlot.MAG);
		helper.assertTrue(removed.outcome() == AttachmentInstall.Outcome.REMOVED,
				"named magazine removal must succeed, got " + removed.outcome());
		helper.assertTrue(gun.magazine() == base,
				"loaded rounds must fit the base magazine, got " + gun.magazine() + "/" + base);
		helper.assertTrue(WeaponReserve.of(gun) == 3 + overflow,
				"displaced rounds must move to the reserve without loss, expected "
						+ (3 + overflow) + ", got " + WeaponReserve.of(gun));
		helper.assertTrue(countOf(player, part) == 1,
				"the removed magazine must be returned exactly once, bag has " + countOf(player, part));
		int returnedSlot = -1;
		for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (!stack.isEmpty() && stack.is(part)) {
				returnedSlot = slot;
				break;
			}
		}
		helper.assertTrue(returnedSlot >= 0, "the removed named magazine must be in the bag");
		helper.assertTrue(ItemStack.isSameItemSameComponents(original,
						player.getInventory().getItem(returnedSlot)),
				"the removed magazine must keep its custom name");
		helper.assertTrue(player.getInventory().getItem(returnedSlot).getCount() == 1,
				"the removed magazine must be a single item");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void fullReserveRefusesMagazineRemovalWithoutChangingAmmo(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		MagazineFixture fixture = magazineFixture(player);
		helper.assertTrue(fixture != null, "a compatible magazine with a positive capacity bonus is required");
		GunState gun = fixture.gun();
		WeaponDefinition weapon = gun.definition();
		Item part = AttachmentItems.item(fixture.definition());
		int base = capacityWith(player, weapon, WeaponAttachments.EMPTY);

		AttachmentInstall.Result installed = AttachmentInstall.install(player, gun, new ItemStack(part));
		helper.assertTrue(installed.outcome() == AttachmentInstall.Outcome.INSTALLED,
				"magazine install must succeed, got " + installed.outcome());
		int expanded = capacityWith(player, weapon, WeaponAttachments.of(gun));
		helper.assertTrue(expanded > base, "the fixture must actually increase magazine capacity");
		int reserveCapacity = WeaponReserve.capacity(player, weapon, gun);
		WeaponReserve.set(gun, reserveCapacity);
		gun.setMagazine(expanded);

		AttachmentInstall.Result removed = AttachmentInstall.remove(player, gun, AttachmentSlot.MAG);
		helper.assertTrue(removed.outcome() == AttachmentInstall.Outcome.INVENTORY_FULL,
				"a full reserve must refuse removal, got " + removed.outcome());
		helper.assertTrue(gun.magazine() == expanded,
				"refusal must keep every loaded round");
		helper.assertTrue(WeaponReserve.of(gun) == reserveCapacity,
				"refusal must keep every reserve round");
		helper.assertTrue(WeaponAttachments.of(gun).get(AttachmentSlot.MAG).isPresent(),
				"refusal must leave the magazine mounted");
		helper.assertTrue(countOf(player, part) == 0,
				"a refused removal must not create a magazine item");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void onePaymentDeliversOneItemAndSecondPurchaseNeedsPayment(GameTestHelper helper) {
		ServerPlayer player = MockConnection.survival(helper);
		try {
			player.getInventory().clearContent();
			AttachmentMarket.Offer offer = AttachmentMarket.offers().stream()
					.filter(candidate -> candidate.price() > 0)
					.findFirst().orElse(null);
			helper.assertTrue(offer != null, "a paid attachment offer is required");
			Item item = AttachmentItems.item(Attachments.byId(offer.itemId()));
			helper.assertTrue(item != null, "the offer must resolve to a registered item");

			var profile = Profiles.get(player);
			profile.tech = offer.price();
			long before = Economy.get(profile, EconomyRules.Currency.TECH);
			helper.assertFalse(player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER),
					"an ordinary survival player must not need gamemaster permission");
			AttachmentMarket.Result first = AttachmentMarket.purchase(player, offer.rowId());
			helper.assertTrue(first.purchased() && first.delivered(),
					"the paid purchase must report one completed delivery, got " + first.outcome());
			helper.assertTrue(first.charged() == offer.price(),
					"the purchase must charge the listed price, charged " + first.charged());
			helper.assertTrue(Economy.get(profile, EconomyRules.Currency.TECH) == before - offer.price(),
					"the first purchase must charge exactly once");
			helper.assertTrue(countOf(player, item) == 1,
					"the first purchase must insert exactly one item, has " + countOf(player, item));

			AttachmentMarket.Result second = AttachmentMarket.purchase(player, offer.rowId());
			helper.assertTrue(second.outcome() == AttachmentMarket.Outcome.INSUFFICIENT_FUNDS,
					"a second claim without funds must fail, got " + second.outcome());
			helper.assertTrue(!second.delivered() && second.charged() == 0,
					"a refused second claim must not deliver or charge");
			helper.assertTrue(Economy.get(profile, EconomyRules.Currency.TECH) == before - offer.price()
							&& countOf(player, item) == 1,
					"a refused second claim must not add another item");
		} finally {
			player.disconnect();
			helper.getLevel().getServer().getPlayerList().remove(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void forgedWeaponSourceAndClosedGateAreRefusedWithoutChanges(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		RequestBudget.clear(player.getUUID());
		MagazineFixture fixture = magazineFixture(player);
		helper.assertTrue(fixture != null, "a compatible magazine with a positive capacity bonus is required");
		GunState gun = fixture.gun();
		Item part = AttachmentItems.item(fixture.definition());
		player.getInventory().setItem(9, new ItemStack(part));

		String previous = System.getProperty(AttachmentNetwork.ENTRY_PROPERTY);
		try {
			System.clearProperty(AttachmentNetwork.ENTRY_PROPERTY);
			helper.assertTrue(AttachmentNetwork.entryEnabled(),
					"attachment installs must be open by default");
			UUID gunId = gun.id();

			AttachmentNetwork.Reply unknownSource = AttachmentNetwork.requestInstall(player,
					new AttachmentNetwork.InstallPayload(9, SLOT, gunId, 9, AttachmentSlot.MAG.code()));
			helper.assertTrue(unknownSource == AttachmentNetwork.Reply.MALFORMED,
					"an unknown weapon source must be rejected, got " + unknownSource);

			AttachmentNetwork.Reply wrongSlot = AttachmentNetwork.requestInstall(player,
					new AttachmentNetwork.InstallPayload(AttachmentNetwork.WeaponSource.LOADOUT.code(),
							0, gunId, 9, AttachmentSlot.MAG.code()));
			helper.assertTrue(wrongSlot == AttachmentNetwork.Reply.NOT_A_GUN,
					"a gun id that is not in the named slot must be rejected, got " + wrongSlot);

			AttachmentNetwork.Reply unknownGun = AttachmentNetwork.requestInstall(player,
					new AttachmentNetwork.InstallPayload(AttachmentNetwork.WeaponSource.LOADOUT.code(),
							SLOT, UUID.randomUUID(), 9, AttachmentSlot.MAG.code()));
			helper.assertTrue(unknownGun == AttachmentNetwork.Reply.NOT_A_GUN,
					"a gun id the player does not own must be rejected, got " + unknownGun);

			AttachmentNetwork.Reply forgedRemove = AttachmentNetwork.requestRemove(player,
					new AttachmentNetwork.RemovePayload(AttachmentNetwork.WeaponSource.LOADOUT.code(),
							SLOT, UUID.randomUUID(), AttachmentSlot.MAG.code()));
			helper.assertTrue(forgedRemove == AttachmentNetwork.Reply.NOT_A_GUN,
					"unmounting from a forged gun id must be rejected, got " + forgedRemove);

			helper.assertTrue(gun.magazine() == 0 && WeaponReserve.of(gun) == 0
							&& WeaponAttachments.of(gun).isEmpty(),
					"forged requests must leave the carried gun unchanged");
			helper.assertTrue(countOf(player, part) == 1,
					"forged requests must not consume the part, bag has " + countOf(player, part));

			System.setProperty(AttachmentNetwork.ENTRY_PROPERTY, "false");
			helper.assertFalse(AttachmentNetwork.entryEnabled(),
					"the explicit false property must close attachment installs");
			AttachmentNetwork.Reply disabled = AttachmentNetwork.requestInstall(player,
					new AttachmentNetwork.InstallPayload(AttachmentNetwork.WeaponSource.LOADOUT.code(),
							SLOT, gunId, 9, AttachmentSlot.MAG.code()));
			helper.assertTrue(disabled == AttachmentNetwork.Reply.DENIED,
					"the explicit false property must deny installs, got " + disabled);
			helper.assertTrue(WeaponAttachments.of(gun).isEmpty()
							&& countOf(player, part) == 1,
					"a denied install must not change the gun or the part");
		} finally {
			if (previous == null) {
				System.clearProperty(AttachmentNetwork.ENTRY_PROPERTY);
			} else {
				System.setProperty(AttachmentNetwork.ENTRY_PROPERTY, previous);
			}
		}
		helper.succeed();
	}
}
