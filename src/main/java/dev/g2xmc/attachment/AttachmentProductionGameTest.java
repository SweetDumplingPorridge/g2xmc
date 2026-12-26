package dev.g2xmc.attachment;

import static dev.g2xmc.attachment.AttachmentInstall.Outcome.INSTALLED;
import static dev.g2xmc.attachment.AttachmentInstall.Outcome.REMOVED;
import static dev.g2xmc.attachment.AttachmentMarket.Outcome.INSUFFICIENT_FUNDS;
import static dev.g2xmc.attachment.AttachmentMarket.Outcome.NO_SPACE;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import dev.g2xmc.attachment.AttachmentNetwork.InstallPayload;
import dev.g2xmc.attachment.AttachmentNetwork.RemovePayload;
import dev.g2xmc.attachment.AttachmentNetwork.Reply;
import dev.g2xmc.attachment.AttachmentNetwork.WeaponSource;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.data.AttachmentRules;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.net.RequestBudget;
import dev.g2xmc.player.Economy;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * Production acceptance for the eight-slot attachment path on loadout-owned
 * {@link GunState} instances: install and removal on real server players,
 * exact part conservation and name-component preservation, decoded market
 * acquisition, persistence round trips, default-open non-admin gameplay with
 * an explicit off switch, admin-only samples, and forged source rejection.
 */
public final class AttachmentProductionGameTest {
	private static final String GUN = "light_pistol";

	private record Compatible(String weaponId, AttachmentMarket.Offer offer) {
	}

	private static List<AttachmentMarket.Offer> offersForAllSlots(GameTestHelper helper) {
		List<AttachmentMarket.Offer> picked = new ArrayList<>();
		for (AttachmentSlot slot : AttachmentSlot.values()) {
			AttachmentMarket.Offer found = null;
			for (AttachmentMarket.Offer offer : AttachmentMarket.offers()) {
				if (offer.slot() == slot) {
					found = offer;
					break;
				}
			}
			helper.assertTrue(found != null, "market must offer a part for " + slot);
			if (found != null) {
				picked.add(found);
			}
		}
		return picked;
	}

	private static Compatible compatible(GameTestHelper helper, AttachmentSlot slot) {
		for (AttachmentRules.Entry entry : AttachmentRules.entries()) {
			if (entry.slot() != slot) {
				continue;
			}
			AttachmentMarket.Offer offer = AttachmentMarket.offer("attach:" + entry.attachId());
			if (offer == null) {
				continue;
			}
			for (String weaponId : entry.weapons()) {
				if (GameplayData.weapon(weaponId) != null) {
					return new Compatible(weaponId, offer);
				}
			}
		}
		helper.assertTrue(false, "no compatible gun and part for " + slot);
		return null;
	}

	private static int countMatching(ServerPlayer player, ItemStack sample) {
		int total = 0;
		for (int slot = 0; slot < net.minecraft.world.entity.player.Inventory.INVENTORY_SIZE; slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (!stack.isEmpty() && ItemStack.isSameItemSameComponents(stack, sample)) {
				total += stack.getCount();
			}
		}
		return total;
	}

	private static int countMounted(GunState gun, ItemStack sample) {
		NonNullList<ItemStack> parts = NonNullList.withSize(AttachmentSlot.values().length, ItemStack.EMPTY);
		java.util.Collections.copy(parts, gun.parts());
		int total = 0;
		for (ItemStack stack : parts) {
			if (!stack.isEmpty() && ItemStack.isSameItemSameComponents(stack, sample)) {
				total += stack.getCount();
			}
		}
		return total;
	}

	private static void fillBag(ServerPlayer player) {
		ItemStack filler = new ItemStack(Items.STONE, 64);
		for (int slot = 0; slot < net.minecraft.world.entity.player.Inventory.INVENTORY_SIZE; slot++) {
			player.getInventory().setItem(slot, filler.copy());
		}
	}

	private static ServerPlayer prepare(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		RequestBudget.clear(player.getUUID());
		return player;
	}

	private static GunState equip(ServerPlayer player, String model) {
		PlayerProfile profile = Profiles.get(player);
		profile.loadout = profile.loadout.equip(WeaponLoadout.MAIN_FIRST, GunState.create(model));
		return profile.loadout.get(WeaponLoadout.MAIN_FIRST);
	}

	private static void expect(GameTestHelper helper, Reply expected, Reply actual, String what) {
		helper.assertTrue(actual == expected, what + ": expected " + expected + ", got " + actual);
	}

	private static void restoreProperty(String previous) {
		if (previous == null) {
			System.clearProperty(AttachmentNetwork.ENTRY_PROPERTY);
		} else {
			System.setProperty(AttachmentNetwork.ENTRY_PROPERTY, previous);
		}
	}

	private static ServerPlayer admin(GameTestHelper helper, String name) {
		var server = helper.getLevel().getServer();
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(
				new GameProfile(UUID.randomUUID(), name), false);
		ServerPlayer player = new ServerPlayer(server, helper.getLevel(),
				cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		server.getPlayerList().placeNewPlayer(connection, player, cookie);
		server.getPlayerList().op(player.nameAndId(),
				Optional.of(LevelBasedPermissionSet.GAMEMASTER), Optional.empty());
		return player;
	}

	private static void release(GameTestHelper helper, ServerPlayer player) {
		var playerList = helper.getLevel().getServer().getPlayerList();
		playerList.deop(player.nameAndId());
		player.closeContainer();
		player.disconnect();
		playerList.remove(player);
	}

	@GameTest(maxTicks = 80)
	public void allEightSlotsInstallRemoveConservePartsAndKeepComponents(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		PlayerProfile profile = Profiles.get(player);
		for (AttachmentSlot slot : AttachmentSlot.values()) {
			Compatible target = compatible(helper, slot);
			player.getInventory().clearContent();
			profile.loadout = WeaponLoadout.empty();
			GunState gun = GunState.create(target.weaponId());
			profile.loadout = profile.loadout.equip(WeaponLoadout.MAIN_FIRST, gun);
			GunState stored = profile.loadout.get(WeaponLoadout.MAIN_FIRST);

			Attachment definition = Attachments.byId(target.offer().itemId());
			ItemStack original = new ItemStack(AttachmentItems.item(definition), 2);
			original.set(DataComponents.CUSTOM_NAME, Component.literal("Production " + slot.key()));
			player.getInventory().setItem(0, original.copy());

			int before = countMatching(player, original) + countMounted(stored, original);
			AttachmentInstall.Result installed = AttachmentInstall.install(player, stored,
					player.getInventory().getItem(0), slot);
			helper.assertTrue(installed.outcome() == INSTALLED,
					"install must succeed for " + slot + ", got " + installed.outcome());
			helper.assertTrue(WeaponAttachments.of(stored).get(slot)
							.filter(definition.id()::equals).isPresent(),
					"slot " + slot + " must hold " + definition.id());
			helper.assertTrue(countMatching(player, original) == 1,
					"install must consume exactly one part from the bag for " + slot);
			helper.assertTrue(countMounted(stored, original) == 1,
					"install must store exactly one component part for " + slot);
			helper.assertTrue(countMatching(player, original) + countMounted(stored, original) == before,
					"install must conserve the total part count for " + slot);

			var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
			Tag saved = WeaponLoadout.CODEC.encodeStart(ops, profile.loadout).getOrThrow();
			profile.loadout = WeaponLoadout.CODEC.parse(ops, saved).getOrThrow();
			GunState loaded = profile.loadout.get(WeaponLoadout.MAIN_FIRST);
			helper.assertTrue(loaded.id().equals(stored.id()),
					"the gun instance must survive a save round trip for " + slot);
			helper.assertTrue(WeaponAttachments.of(loaded).get(slot)
							.filter(definition.id()::equals).isPresent(),
					"slot " + slot + " must survive a save round trip");
			helper.assertTrue(countMounted(loaded, original) == 1,
					"the stored component part must survive a save round trip for " + slot);

			AttachmentInstall.Result removed = AttachmentInstall.remove(player, loaded, slot);
			helper.assertTrue(removed.outcome() == REMOVED,
					"remove must succeed for " + slot + ", got " + removed.outcome());
			helper.assertTrue(WeaponAttachments.of(loaded).get(slot).isEmpty(),
					"remove must clear " + slot);
			helper.assertTrue(countMounted(loaded, original) == 0,
					"remove must clear the stored part component for " + slot);
			helper.assertTrue(countMatching(player, original) == original.getCount(),
					"remove must return every part to the bag for " + slot);
			helper.assertTrue(ItemStack.isSameItemSameComponents(original,
							player.getInventory().getItem(0)),
					"remove must preserve the exact part components for " + slot);
			helper.assertTrue(player.getInventory().getItem(0).getCount() == original.getCount(),
					"remove must restore the full stack count for " + slot);
			helper.assertTrue(countMatching(player, original) + countMounted(loaded, original) == before,
					"remove must conserve the total part count for " + slot);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void allEightMountedIdsSurviveOneSaveRoundTrip(GameTestHelper helper) {
		WeaponAttachments mounted = WeaponAttachments.EMPTY;
		for (AttachmentMarket.Offer offer : offersForAllSlots(helper)) {
			mounted = mounted.with(offer.slot(), offer.itemId());
		}

		GunState gun = GunState.create("smg");
		gun.setAttachments(mounted);
		WeaponLoadout loadout = WeaponLoadout.empty().with(WeaponLoadout.MAIN_FIRST, gun);

		var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		Tag saved = WeaponLoadout.CODEC.encodeStart(ops, loadout).getOrThrow();
		WeaponLoadout loaded = WeaponLoadout.CODEC.parse(ops, saved).getOrThrow();
		GunState reloaded = loaded.get(WeaponLoadout.MAIN_FIRST);

		helper.assertTrue(mounted.equals(WeaponAttachments.of(reloaded)),
				"all eight mounted ids must survive persistence, reloaded " + WeaponAttachments.of(reloaded));
		for (AttachmentSlot slot : AttachmentSlot.values()) {
			helper.assertTrue(WeaponAttachments.of(reloaded).get(slot).isPresent(),
					"slot " + slot + " must remain mounted after save round trip");
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void normalPlayerInstallsAndRemovesByLoadoutReferenceByDefault(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		player.getInventory().clearContent();
		GunState gun = equip(player, GUN);
		ItemStack named = new ItemStack(AttachmentItems.item(Attachments.SUPPRESSOR), 2);
		named.set(DataComponents.CUSTOM_NAME, Component.literal("Production muzzle"));
		player.getInventory().setItem(9, named.copy());

		String previous = System.getProperty(AttachmentNetwork.ENTRY_PROPERTY);
		try {
			System.clearProperty(AttachmentNetwork.ENTRY_PROPERTY);
			helper.assertTrue(AttachmentNetwork.entryEnabled(),
					"attachment gameplay must be enabled when no flag is set");
			helper.assertTrue(AttachmentNetwork.clientEntryAllowed(player),
					"a non-admin player must be allowed by default");

			InstallPayload install = new InstallPayload(WeaponSource.LOADOUT.code(),
					WeaponLoadout.MAIN_FIRST, gun.id(), 9, AttachmentSlot.MUZZLE.code());
			helper.assertTrue(install.valid(), "a loadout-referenced install intent must be valid");
			expect(helper, Reply.INSTALLED, AttachmentNetwork.requestInstall(player, install),
					"a default-open non-admin install must succeed");

			GunState stored = Profiles.get(player).loadout.get(WeaponLoadout.MAIN_FIRST);
			helper.assertTrue(WeaponAttachments.of(stored).get(AttachmentSlot.MUZZLE)
							.filter(Attachments.SUPPRESSOR.id()::equals).isPresent(),
					"the loadout gun must hold the installed suppressor");
			helper.assertTrue(countMounted(stored, named) == 1,
					"the mounted part must keep its custom name component");
			helper.assertTrue(countMatching(player, named) == 1,
					"install must consume exactly one named part");

			RemovePayload remove = new RemovePayload(WeaponSource.LOADOUT.code(),
					WeaponLoadout.MAIN_FIRST, gun.id(), AttachmentSlot.MUZZLE.code());
			expect(helper, Reply.REMOVED, AttachmentNetwork.requestRemove(player, remove),
					"a default-open non-admin remove must succeed");
			helper.assertTrue(WeaponAttachments.of(stored).get(AttachmentSlot.MUZZLE).isEmpty(),
					"remove must clear the muzzle slot");
			helper.assertTrue(countMatching(player, named) == named.getCount(),
					"remove must return every named part");
			helper.assertTrue(ItemStack.isSameItemSameComponents(named, player.getInventory().getItem(9)),
					"the returned part must keep its custom name component");
		} finally {
			restoreProperty(previous);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void explicitFalsePropertyClosesInstallAndRemove(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		player.getInventory().clearContent();
		GunState gun = equip(player, GUN);
		ItemStack part = new ItemStack(AttachmentItems.item(Attachments.SUPPRESSOR), 2);
		player.getInventory().setItem(9, part.copy());

		String previous = System.getProperty(AttachmentNetwork.ENTRY_PROPERTY);
		try {
			System.setProperty(AttachmentNetwork.ENTRY_PROPERTY, "false");
			helper.assertFalse(AttachmentNetwork.entryEnabled(),
					"the explicit false flag must close attachment gameplay");
			helper.assertFalse(AttachmentNetwork.clientEntryAllowed(player),
					"a non-admin must be refused when explicitly disabled");

			InstallPayload install = new InstallPayload(WeaponSource.LOADOUT.code(),
					WeaponLoadout.MAIN_FIRST, gun.id(), 9, AttachmentSlot.MUZZLE.code());
			expect(helper, Reply.DENIED, AttachmentNetwork.requestInstall(player, install),
					"the explicit false flag must refuse install");
			RemovePayload remove = new RemovePayload(WeaponSource.LOADOUT.code(),
					WeaponLoadout.MAIN_FIRST, gun.id(), AttachmentSlot.MUZZLE.code());
			expect(helper, Reply.DENIED, AttachmentNetwork.requestRemove(player, remove),
					"the explicit false flag must refuse removal");

			helper.assertTrue(WeaponAttachments.of(gun).isEmpty(),
					"a denied intent must leave the loadout gun bare");
			helper.assertTrue(countMatching(player, part) == part.getCount(),
					"a denied intent must conserve every part");
		} finally {
			restoreProperty(previous);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void sampleRequestsRemainAdminOnly(GameTestHelper helper) {
		String previous = System.getProperty(AttachmentNetwork.ENTRY_PROPERTY);
		try {
			System.clearProperty(AttachmentNetwork.ENTRY_PROPERTY);
			ServerPlayer normal = prepare(helper);
			normal.getInventory().clearContent();
			helper.assertTrue(AttachmentNetwork.clientEntryAllowed(normal),
					"ordinary install gameplay must be open by default");
			AttachmentSample.Result denied = new AttachmentSample(AttachmentSlot.MUZZLE.code()).request(normal);
			helper.assertTrue(denied == AttachmentSample.Result.DENIED,
					"a non-admin sample request must stay denied, got " + denied);
			ItemStack expected = AttachmentItems.stackOf(Attachments.SUPPRESSOR);
			helper.assertTrue(countMatching(normal, expected) == 0,
					"a denied sample request must grant nothing");

			ServerPlayer operator = admin(helper, "attachment-sample-admin");
			try {
				operator.getInventory().clearContent();
				RequestBudget.clear(operator.getUUID());
				AttachmentSample.Result granted =
						new AttachmentSample(AttachmentSlot.MUZZLE.code()).request(operator);
				helper.assertTrue(granted == AttachmentSample.Result.GRANTED,
						"an admin sample request must succeed, got " + granted);
				helper.assertTrue(countMatching(operator, expected) == 1,
						"the admin sample must grant exactly one part");
			} finally {
				release(helper, operator);
			}
		} finally {
			restoreProperty(previous);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void forgedSourcesAndGunReferencesAreRefusedAndConserveParts(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		player.getInventory().clearContent();
		GunState gun = equip(player, GUN);
		ItemStack part = new ItemStack(AttachmentItems.item(Attachments.SUPPRESSOR), 2);
		ItemStack original = part.copy();
		player.getInventory().setItem(9, part);
		player.getInventory().setItem(20, new ItemStack(Items.STONE, 3));

		String previous = System.getProperty(AttachmentNetwork.ENTRY_PROPERTY);
		try {
			System.clearProperty(AttachmentNetwork.ENTRY_PROPERTY);
			for (int source : new int[] { 1, 2, 255 }) {
				InstallPayload forged = new InstallPayload(source, WeaponLoadout.MAIN_FIRST,
						gun.id(), 9, AttachmentSlot.MUZZLE.code());
				helper.assertFalse(forged.valid(),
						"old or unknown weapon source " + source + " must not be accepted");
				expect(helper, Reply.MALFORMED, AttachmentNetwork.requestInstall(player, forged),
						"forged source " + source + " must be malformed");
			}
			RemovePayload forgedRemove = new RemovePayload(1, WeaponLoadout.MAIN_FIRST,
					gun.id(), AttachmentSlot.MUZZLE.code());
			helper.assertFalse(forgedRemove.valid(), "old source removal must not be accepted");
			expect(helper, Reply.MALFORMED, AttachmentNetwork.requestRemove(player, forgedRemove),
					"forged remove source must be malformed");

			RequestBudget.clear(player.getUUID());
			GunState armoryOnly = GunState.create(GUN);
			Profiles.get(player).loadout.armory().add(armoryOnly);
			var before = Profiles.get(player).loadout.armory().guns().stream().map(GunState::id).toList();
			InstallPayload unknown = new InstallPayload(WeaponSource.LOADOUT.code(),
					WeaponLoadout.MAIN_FIRST, UUID.randomUUID(), 9, AttachmentSlot.MUZZLE.code());
			helper.assertTrue(unknown.valid(),
					"the shape must be valid so the forged id is what the server refuses");
			expect(helper, Reply.NOT_A_GUN, AttachmentNetwork.requestInstall(player, unknown),
					"an unknown gun id must be refused");
			InstallPayload otherSlot = new InstallPayload(WeaponSource.LOADOUT.code(),
					WeaponLoadout.MAIN_FIRST + 1, gun.id(), 9, AttachmentSlot.MUZZLE.code());
			expect(helper, Reply.NOT_A_GUN, AttachmentNetwork.requestInstall(player, otherSlot),
					"a gun id claimed in another slot must be refused");
			InstallPayload inArmory = new InstallPayload(WeaponSource.LOADOUT.code(),
					WeaponLoadout.MAIN_FIRST, armoryOnly.id(), 9, AttachmentSlot.MUZZLE.code());
			expect(helper, Reply.NOT_A_GUN, AttachmentNetwork.requestInstall(player, inArmory),
					"an unequipped armory gun is not addressable by slot");
			RemovePayload wrongId = new RemovePayload(WeaponSource.LOADOUT.code(),
					WeaponLoadout.MAIN_FIRST, UUID.randomUUID(), AttachmentSlot.MUZZLE.code());
			expect(helper, Reply.NOT_A_GUN, AttachmentNetwork.requestRemove(player, wrongId),
					"a forged remove id must be refused");

			RequestBudget.clear(player.getUUID());
			InstallPayload emptyPart = new InstallPayload(WeaponSource.LOADOUT.code(),
					WeaponLoadout.MAIN_FIRST, gun.id(), 10, AttachmentSlot.MUZZLE.code());
			expect(helper, Reply.EMPTY_ATTACHMENT, AttachmentNetwork.requestInstall(player, emptyPart),
					"an empty part slot must be refused");
			RequestBudget.clear(player.getUUID());
			InstallPayload stonePart = new InstallPayload(WeaponSource.LOADOUT.code(),
					WeaponLoadout.MAIN_FIRST, gun.id(), 20, AttachmentSlot.MUZZLE.code());
			expect(helper, Reply.UNKNOWN_ATTACHMENT, AttachmentNetwork.requestInstall(player, stonePart),
					"a non-attachment stack must be refused");

			helper.assertTrue(WeaponAttachments.of(gun).isEmpty(),
					"forged intents must leave the gun bare");
			helper.assertTrue(countMounted(gun, original) == 0,
					"forged intents must mount no part");
			helper.assertTrue(countMatching(player, original) == original.getCount(),
					"forged intents must conserve every part");
			helper.assertTrue(ItemStack.isSameItemSameComponents(original,
							player.getInventory().getItem(9)),
					"forged intents must leave the part stack untouched");
			helper.assertTrue(player.getInventory().getItem(20).getCount() == 3,
					"forged intents must leave unrelated stacks untouched");
			helper.assertTrue(Profiles.get(player).loadout.armory().guns().stream().map(GunState::id).toList().equals(before) && before.contains(gun.id()) && before.contains(armoryOnly.id()),
					"forged intents must not mint guns");
		} finally {
			restoreProperty(previous);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void marketChargesOncePerPurchaseAndNotOnRefusal(GameTestHelper helper) {
		ServerPlayer player = admin(helper, "attachment-market-test");
		try {
			helper.assertTrue(player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER),
					"the market fixture must hold the gamemaster permission");
			player.getInventory().clearContent();

			List<AttachmentMarket.Offer> offers = offersForAllSlots(helper);
			PlayerProfile profile = Profiles.get(player);
			for (AttachmentMarket.Offer offer : offers) {
				Economy.add(profile, offer.currency(), offer.price() + 8L);
			}

			for (AttachmentMarket.Offer offer : offers) {
				ItemStack expected = AttachmentItems.stackOf(Attachments.byId(offer.itemId()));
				long before = Economy.get(profile, offer.currency());
				int countBefore = countMatching(player, expected);

				int free = player.getInventory().getFreeSlot();
				AttachmentMarket.Result result = AttachmentMarket.purchase(player, offer.attachId());
				helper.assertTrue(result.delivered() && free >= 0, "purchase must have a destination");
				ItemStack delivered = player.getInventory().getItem(free);
				helper.assertTrue(result.purchased(),
						"purchase must succeed for " + offer.key() + ", got " + result.outcome());
				helper.assertTrue(result.outcome() == AttachmentMarket.Outcome.PURCHASED,
						"purchase outcome must be PURCHASED for " + offer.key());
				helper.assertTrue(result.charged() == offer.price(),
						"purchase must charge exactly the offer price for " + offer.key());
				helper.assertTrue(Economy.get(profile, offer.currency()) == before - offer.price(),
						"purchase must debit the balance exactly once for " + offer.key());
				helper.assertTrue(countMatching(player, expected) == countBefore + 1,
						"purchase must deliver exactly one part for " + offer.key());
				helper.assertTrue(ItemStack.isSameItemSameComponents(expected, delivered),
						"delivered stack must match the offer item for " + offer.key());
				helper.assertTrue(delivered.getCount() == 1,
						"delivered stack must contain exactly one item for " + offer.key());
				helper.assertTrue(AttachmentInstall.hasDefaultComponents(delivered),
						"delivered part must be a default stack for " + offer.key());
			}

			fillBag(player);
			AttachmentMarket.Offer blocked = offers.getFirst();
			ItemStack blockedStack = AttachmentItems.stackOf(Attachments.byId(blocked.itemId()));
			long blockedBalance = Economy.get(profile, blocked.currency());
			int blockedCount = countMatching(player, blockedStack);
			AttachmentMarket.Result noSpace = AttachmentMarket.purchase(player, blocked.attachId());
			helper.assertTrue(noSpace.outcome() == NO_SPACE,
					"a full bag must refuse the purchase, got " + noSpace.outcome());
			helper.assertTrue(noSpace.charged() == 0 && !noSpace.purchased(),
					"a refused purchase must not report a charge");
			helper.assertTrue(Economy.get(profile, blocked.currency()) == blockedBalance,
					"a full bag must not debit the balance");
			helper.assertTrue(countMatching(player, blockedStack) == blockedCount,
					"a full bag must not deliver a part");

			AttachmentMarket.Offer paid = null;
			for (AttachmentMarket.Offer offer : offers) {
				if (offer.price() > 0) {
					paid = offer;
					break;
				}
			}
			if (paid != null) {
				player.getInventory().clearContent();
				Economy.spend(profile, paid.currency(), Economy.get(profile, paid.currency()));
				ItemStack paidStack = AttachmentItems.stackOf(Attachments.byId(paid.itemId()));
				long emptyBalance = Economy.get(profile, paid.currency());
				AttachmentMarket.Result poor = AttachmentMarket.purchase(player, paid.attachId());
				helper.assertTrue(poor.outcome() == INSUFFICIENT_FUNDS,
						"an empty balance must refuse the purchase, got " + poor.outcome());
				helper.assertTrue(poor.charged() == 0 && !poor.purchased(),
						"an insufficient-funds purchase must not report a charge");
				helper.assertTrue(Economy.get(profile, paid.currency()) == emptyBalance,
						"an insufficient-funds purchase must not change the balance");
				helper.assertTrue(countMatching(player, paidStack) == 0,
						"an insufficient-funds purchase must not deliver a part");
			}
			helper.succeed();
		} finally {
			release(helper, player);
		}
	}
}
