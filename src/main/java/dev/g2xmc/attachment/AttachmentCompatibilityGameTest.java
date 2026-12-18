package dev.g2xmc.attachment;

import static dev.g2xmc.attachment.AttachmentInstall.Outcome.INCOMPATIBLE_GUN;
import static dev.g2xmc.attachment.AttachmentInstall.Outcome.INSTALLED;
import static dev.g2xmc.attachment.AttachmentInstall.Outcome.REMOVED;

import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** D120: per-gun server whitelist, old parts still removable, illegal install consumes nothing. */
public final class AttachmentCompatibilityGameTest {
	private static ItemStack gun(String id) {
		return new ItemStack(G2Items.gunItem(id));
	}

	private static int countOf(ServerPlayer player, net.minecraft.world.item.Item item) {
		int total = 0;
		for (int slot = 0; slot < net.minecraft.world.entity.player.Inventory.INVENTORY_SIZE; slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (stack.is(item)) {
				total += stack.getCount();
			}
		}
		return total;
	}

	@GameTest(maxTicks = 60)
	public void whitelistRejectsIllegalGunsWithoutConsumingAndOldPartsStillUnmount(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();

		String[] guns = {"light_pistol", "pistol_heavy", "shotgun", "smg", "ar", "rf", "lmg",
				"camera", "revolve"};
		for (String id : guns) {
			boolean muzzleAllowed = !id.equals("pistol_heavy") && !id.equals("camera")
					&& !id.equals("revolve");
			boolean opticAllowed = !id.equals("camera") && !id.equals("revolve");
			checkPair(helper, player, id, G2Items.SUPPRESSOR, AttachmentSlot.MUZZLE, muzzleAllowed);
			checkPair(helper, player, id, G2Items.SCOPE, AttachmentSlot.OPTIC, opticAllowed);
		}

		// An old/illegal mounted part is removable: unmounting is not blocked by
		// the new install whitelist and returns the part to the player.
		ItemStack oldCamera = gun("camera");
		oldCamera.set(G2Components.ATTACHMENTS, WeaponAttachments.EMPTY
				.with(AttachmentSlot.MUZZLE, Attachments.SUPPRESSOR.id())
				.with(AttachmentSlot.OPTIC, Attachments.SCOPE.id()));
		player.getInventory().clearContent();
		AttachmentInstall.Result removed = AttachmentInstall.remove(player, oldCamera, AttachmentSlot.MUZZLE);
		helper.assertTrue(removed.outcome() == REMOVED,
				"an old illegal muzzle must still be removable, got " + removed);
		helper.assertTrue(WeaponAttachments.of(oldCamera).get(AttachmentSlot.MUZZLE).isEmpty(),
				"the old muzzle must be cleared after remove");
		helper.assertTrue(WeaponAttachments.of(oldCamera).get(AttachmentSlot.OPTIC).isPresent(),
				"removing one old slot must not touch the other mounted slot");
		helper.assertTrue(countOf(player, G2Items.SUPPRESSOR) == 1,
				"the removed old part must be returned to the player, count "
						+ countOf(player, G2Items.SUPPRESSOR));
		AttachmentInstall.Result removedOptic = AttachmentInstall.remove(player, oldCamera, AttachmentSlot.OPTIC);
		helper.assertTrue(removedOptic.outcome() == REMOVED,
				"an old illegal optic must still be removable, got " + removedOptic);
		helper.assertTrue(countOf(player, G2Items.SCOPE) == 1,
				"the removed optic must be returned to the player, count "
						+ countOf(player, G2Items.SCOPE));

		// The existing operator-gated sample supply remains the only source; a
		// plain mock player is not granted ordinary-player access.
		player.getInventory().clearContent();
		AttachmentSample.Result denied = new AttachmentSample(AttachmentSlot.MUZZLE.code()).request(player);
		helper.assertTrue(denied == AttachmentSample.Result.DENIED,
				"the ordinary-player source gate must stay closed, got " + denied);
		helper.assertTrue(countOf(player, G2Items.SUPPRESSOR) == 0,
				"a denied sample request must not grant a part");
		helper.succeed();
	}

	private static void checkPair(GameTestHelper helper, ServerPlayer player, String gunId,
			net.minecraft.world.item.Item partItem, AttachmentSlot slot, boolean allowed) {
		ItemStack gun = gun(gunId);
		ItemStack part = new ItemStack(partItem, 2);
		AttachmentInstall.Result result = AttachmentInstall.install(player, gun, part, slot);
		if (allowed) {
			helper.assertTrue(result.outcome() == INSTALLED,
					gunId + "/" + slot + " must be allowed, got " + result.outcome());
			helper.assertTrue(part.getCount() == 1,
					gunId + "/" + slot + " must consume exactly one part, left " + part.getCount());
			helper.assertTrue(WeaponAttachments.of(gun).get(slot).isPresent(),
					gunId + "/" + slot + " must mount the part");
		} else {
			helper.assertTrue(result.outcome() == INCOMPATIBLE_GUN,
					gunId + "/" + slot + " must be refused by the whitelist, got " + result.outcome());
			helper.assertTrue(part.getCount() == 2,
					"a refused install must not consume any part, left " + part.getCount());
			helper.assertTrue(WeaponAttachments.of(gun).isEmpty(),
					"a refused install must leave the gun without attachments");
			helper.assertTrue(gun.get(G2Components.ATTACHMENTS) == null
							|| WeaponAttachments.of(gun).isEmpty(),
					"a refused install must not write an attachments component");
		}
	}
}
