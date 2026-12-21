package dev.g2xmc.attachment;

import java.util.Optional;

import dev.g2xmc.combat.AttachmentEffects;
import dev.g2xmc.combat.GunItem;
import dev.g2xmc.combat.WeaponReserve;
import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.player.Economy;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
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

/** Ammunition conservation and paid-delivery tests for the admin-trial attachment path. */
public final class AttachmentConservationGameTest {
	private record MagazineFixture(ItemStack gun, AttachmentMarket.Offer offer, Attachment definition) {
	}

	private static MagazineFixture magazineFixture() {
		for (Item gunItem : G2Items.guns().values()) {
			ItemStack gun = new ItemStack(gunItem);
			if (!(gun.getItem() instanceof GunItem)) {
				continue;
			}
			WeaponDefinition weapon = ((GunItem) gun.getItem()).definition();
			for (AttachmentMarket.Offer offer : AttachmentMarket.offers()) {
				if (offer.slot() != AttachmentSlot.MAG
						|| offer.currency() != EconomyRules.Currency.TECH) {
					continue;
				}
				Attachment definition = Attachments.byId(offer.itemId());
				if (definition == null || !AttachmentCompatibility.allows(gun, definition)
						|| AttachmentItems.item(definition) == null) {
					continue;
				}
				int base = weapon.mc().magazine();
				int expanded = AttachmentEffects.resolve(weapon.id(),
						WeaponAttachments.EMPTY.with(AttachmentSlot.MAG, definition.id()))
						.magazineCapacity(base);
				if (expanded > base) {
					return new MagazineFixture(gun, offer, definition);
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
		MagazineFixture fixture = magazineFixture();
		helper.assertTrue(fixture != null, "a compatible magazine with a positive capacity bonus is required");
		ItemStack gun = fixture.gun();
		WeaponDefinition weapon = ((GunItem) gun.getItem()).definition();
		Item part = AttachmentItems.item(fixture.definition());
		int base = weapon.mc().magazine();

		AttachmentInstall.Result installed = AttachmentInstall.install(player, gun, new ItemStack(part));
		helper.assertTrue(installed.outcome() == AttachmentInstall.Outcome.INSTALLED,
				"magazine install must succeed, got " + installed.outcome());
		int expanded = AttachmentEffects.resolve(weapon.id(), WeaponAttachments.of(gun))
				.magazineCapacity(base);
		int overflow = expanded - base;
		helper.assertTrue(overflow > 0, "the fixture must actually increase magazine capacity");
		helper.assertTrue(WeaponReserve.capacity(weapon, gun) >= 3,
				"precondition: the reserve must hold the initial three rounds");

		WeaponReserve.set(gun, 3);
		gun.set(G2Components.MAGAZINE, expanded);
		AttachmentInstall.Result removed = AttachmentInstall.remove(player, gun, AttachmentSlot.MAG);
		helper.assertTrue(removed.outcome() == AttachmentInstall.Outcome.REMOVED,
				"magazine removal must succeed, got " + removed.outcome());
		helper.assertTrue(gun.getOrDefault(G2Components.MAGAZINE, -1) == base,
				"loaded rounds must fit the base magazine, got "
						+ gun.getOrDefault(G2Components.MAGAZINE, -1) + "/" + base);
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
		MagazineFixture fixture = magazineFixture();
		helper.assertTrue(fixture != null, "a compatible magazine with a positive capacity bonus is required");
		ItemStack gun = fixture.gun();
		WeaponDefinition weapon = ((GunItem) gun.getItem()).definition();
		Item part = AttachmentItems.item(fixture.definition());
		int base = weapon.mc().magazine();
		ItemStack named = new ItemStack(part);
		named.set(DataComponents.CUSTOM_NAME, Component.literal("Trophy magazine"));
		ItemStack original = named.copy();

		AttachmentInstall.Result installed = AttachmentInstall.install(player, gun, named);
		helper.assertTrue(installed.outcome() == AttachmentInstall.Outcome.INSTALLED,
				"named magazine install must succeed, got " + installed.outcome());
		helper.assertTrue(named.isEmpty(), "install must consume exactly one part");
		int expanded = AttachmentEffects.resolve(weapon.id(), WeaponAttachments.of(gun))
				.magazineCapacity(base);
		int overflow = expanded - base;
		helper.assertTrue(overflow > 0, "the fixture must actually increase magazine capacity");
		helper.assertTrue(WeaponReserve.capacity(weapon, gun) >= 3 + overflow,
				"precondition: the reserve must have room for the displaced rounds");
		WeaponReserve.set(gun, 3);
		gun.set(G2Components.MAGAZINE, expanded);

		AttachmentInstall.Result removed = AttachmentInstall.remove(player, gun, AttachmentSlot.MAG);
		helper.assertTrue(removed.outcome() == AttachmentInstall.Outcome.REMOVED,
				"named magazine removal must succeed, got " + removed.outcome());
		helper.assertTrue(gun.getOrDefault(G2Components.MAGAZINE, -1) == base,
				"loaded rounds must fit the base magazine, got "
						+ gun.getOrDefault(G2Components.MAGAZINE, -1) + "/" + base);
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
		MagazineFixture fixture = magazineFixture();
		helper.assertTrue(fixture != null, "a compatible magazine with a positive capacity bonus is required");
		ItemStack gun = fixture.gun();
		WeaponDefinition weapon = ((GunItem) gun.getItem()).definition();
		Item part = AttachmentItems.item(fixture.definition());
		int base = weapon.mc().magazine();

		AttachmentInstall.Result installed = AttachmentInstall.install(player, gun, new ItemStack(part));
		helper.assertTrue(installed.outcome() == AttachmentInstall.Outcome.INSTALLED,
				"magazine install must succeed, got " + installed.outcome());
		int expanded = AttachmentEffects.resolve(weapon.id(), WeaponAttachments.of(gun))
				.magazineCapacity(base);
		helper.assertTrue(expanded > base, "the fixture must actually increase magazine capacity");
		int reserveCapacity = WeaponReserve.capacity(weapon, gun);
		WeaponReserve.set(gun, reserveCapacity);
		gun.set(G2Components.MAGAZINE, expanded);

		AttachmentInstall.Result removed = AttachmentInstall.remove(player, gun, AttachmentSlot.MAG);
		helper.assertTrue(removed.outcome() == AttachmentInstall.Outcome.INVENTORY_FULL,
				"a full reserve must refuse removal, got " + removed.outcome());
		helper.assertTrue(gun.getOrDefault(G2Components.MAGAZINE, -1) == expanded,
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
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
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
		AttachmentMarket.Result denied = AttachmentMarket.purchase(player, offer.rowId());
		helper.assertTrue(denied.outcome() == AttachmentMarket.Outcome.NOT_ALLOWED,
				"a non-gamemaster must not purchase, got " + denied.outcome());
		helper.assertTrue(!denied.delivered() && denied.charged() == 0,
				"a denied purchase must not report delivery or charge");
		helper.assertTrue(Economy.get(profile, EconomyRules.Currency.TECH) == before
				&& countOf(player, item) == 0, "a denied purchase must change nothing");

		var playerList = helper.getLevel().getServer().getPlayerList();
		var identity = player.nameAndId();
		playerList.op(identity, Optional.of(LevelBasedPermissionSet.GAMEMASTER), Optional.empty());
		try {
			helper.assertTrue(player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER),
					"the fixture must hold the gamemaster permission");
			AttachmentMarket.Result first = AttachmentMarket.purchase(player, offer.rowId());
			helper.assertTrue(first.purchased() && first.delivered(),
					"the paid purchase must report one completed delivery, got " + first.outcome());
			helper.assertTrue(first.charged() == offer.price(),
					"the purchase must charge the listed price, charged " + first.charged());
			helper.assertTrue(Economy.get(profile, EconomyRules.Currency.TECH) == 0,
					"the first purchase must charge exactly once");
			helper.assertTrue(countOf(player, item) == 1,
					"the first purchase must insert exactly one item, has " + countOf(player, item));

			AttachmentMarket.Result second = AttachmentMarket.purchase(player, offer.rowId());
			helper.assertTrue(second.outcome() == AttachmentMarket.Outcome.INSUFFICIENT_FUNDS,
					"a second claim without funds must fail, got " + second.outcome());
			helper.assertTrue(!second.delivered() && second.charged() == 0,
					"a refused second claim must not deliver or charge");
			helper.assertTrue(Economy.get(profile, EconomyRules.Currency.TECH) == 0
					&& countOf(player, item) == 1,
					"a refused second claim must not add another item");
		} finally {
			playerList.deop(identity);
		}
		helper.succeed();
	}
}
