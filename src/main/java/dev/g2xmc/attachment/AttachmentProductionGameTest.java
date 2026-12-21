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

import dev.g2xmc.data.AttachmentRules;
import dev.g2xmc.player.Economy;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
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
 * Production acceptance for the current eight-slot attachment path: install and
 * removal on real server players, exact part conservation and component
 * preservation, decoded market acquisition, and persistence round trips.
 */
public final class AttachmentProductionGameTest {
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
				if (G2Items.guns().containsKey(weaponId)) {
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

	private static int countMounted(ItemStack gun, ItemStack sample) {
		NonNullList<ItemStack> parts = NonNullList.withSize(AttachmentSlot.values().length, ItemStack.EMPTY);
		gun.getOrDefault(G2Components.PARTS, ItemContainerContents.EMPTY).copyInto(parts);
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
		for (AttachmentSlot slot : AttachmentSlot.values()) {
			Compatible target = compatible(helper, slot);
			player.getInventory().clearContent();

			Attachment definition = Attachments.byId(target.offer().itemId());
			ItemStack gun = new ItemStack(G2Items.guns().get(target.weaponId()));
			ItemStack original = new ItemStack(AttachmentItems.item(definition), 2);
			original.set(DataComponents.CUSTOM_NAME, Component.literal("Production " + slot.key()));
			player.getInventory().setItem(0, original.copy());

			int before = countMatching(player, original) + countMounted(gun, original);
			AttachmentInstall.Result installed = AttachmentInstall.install(player, gun,
					player.getInventory().getItem(0), slot);
			helper.assertTrue(installed.outcome() == INSTALLED,
					"install must succeed for " + slot + ", got " + installed.outcome());
			helper.assertTrue(WeaponAttachments.of(gun).get(slot)
							.filter(definition.id()::equals).isPresent(),
					"slot " + slot + " must hold " + definition.id());
			helper.assertTrue(countMatching(player, original) == 1,
					"install must consume exactly one part from the bag for " + slot);
			helper.assertTrue(countMounted(gun, original) == 1,
					"install must store exactly one component part for " + slot);
			helper.assertTrue(countMatching(player, original) + countMounted(gun, original) == before,
					"install must conserve the total part count for " + slot);

			var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
			Tag saved = ItemStack.CODEC.encodeStart(ops, gun).getOrThrow();
			ItemStack loaded = ItemStack.CODEC.parse(ops, saved).getOrThrow();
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

		ItemStack gun = new ItemStack(G2Items.guns().values().iterator().next());
		gun.set(G2Components.ATTACHMENTS, mounted);
		var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		Tag saved = ItemStack.CODEC.encodeStart(ops, gun).getOrThrow();
		ItemStack loaded = ItemStack.CODEC.parse(ops, saved).getOrThrow();

		helper.assertTrue(mounted.equals(WeaponAttachments.of(loaded)),
				"all eight mounted ids must survive persistence, reloaded " + WeaponAttachments.of(loaded));
		for (AttachmentSlot slot : AttachmentSlot.values()) {
			helper.assertTrue(WeaponAttachments.of(loaded).get(slot).isPresent(),
					"slot " + slot + " must remain mounted after save round trip");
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
