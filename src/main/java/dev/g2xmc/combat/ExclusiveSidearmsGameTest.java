package dev.g2xmc.combat;

import dev.g2xmc.attachment.AttachmentSlot;
import dev.g2xmc.attachment.Attachments;
import dev.g2xmc.attachment.WeaponAttachments;
import dev.g2xmc.character.CharacterSwitch;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Physical locks for Aya's camera and Ten's revolve in sidearm slot 2. */
public final class ExclusiveSidearmsGameTest {
	private static ServerPlayer freshPlayer(GameTestHelper helper, String character) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		PlayerProfile profile = Profiles.get(player);
		profile.active = character;
		profile.loadout = WeaponLoadout.empty();
		ExclusiveSidearms.setState(player, ExclusiveSidearms.State.empty());
		return player;
	}

	private static void fillInventory(ServerPlayer player) {
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			player.getInventory().setItem(i, new ItemStack(G2Items.AMMO_LIGHT, 1));
		}
	}

	private static ItemStack findInInventory(ServerPlayer player, Item item) {
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack stack = player.getInventory().getItem(i);
			if (stack.is(item)) {
				return stack;
			}
		}
		return ItemStack.EMPTY;
	}

	private static int totalCount(ServerPlayer player, Item item) {
		int total = 0;
		PlayerProfile profile = Profiles.get(player);
		for (int slot = 0; slot < WeaponLoadout.SIZE; slot++) {
			ItemStack stack = profile.loadout.get(slot);
			if (stack.is(item)) {
				total += stack.getCount();
			}
		}
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack stack = player.getInventory().getItem(i);
			if (stack.is(item)) {
				total += stack.getCount();
			}
		}
		ExclusiveSidearms.State state = ExclusiveSidearms.state(player);
		if (state.aya().is(item)) {
			total += state.aya().getCount();
		}
		if (state.ten().is(item)) {
			total += state.ten().getCount();
		}
		return total;
	}

	private static int droppedCount(GameTestHelper helper, ServerPlayer player, Item item) {
		int total = 0;
		for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class,
				player.getBoundingBox().inflate(8.0))) {
			if (entity.getItem().is(item)) {
				total += entity.getItem().getCount();
			}
		}
		return total;
	}

	private static void assertPistol(ItemStack stack, GameTestHelper helper, int magazine, int reserve,
			WeaponAttachments attachments, String label) {
		helper.assertTrue(stack.is(G2Items.LIGHT_PISTOL), label + ": expected light_pistol");
		helper.assertTrue(stack.getOrDefault(G2Components.MAGAZINE, -1) == magazine,
				label + ": magazine " + stack.getOrDefault(G2Components.MAGAZINE, -1) + " != " + magazine);
		helper.assertTrue(WeaponReserve.of(stack) == reserve,
				label + ": reserve " + WeaponReserve.of(stack) + " != " + reserve);
		helper.assertTrue(WeaponAttachments.of(stack).equals(attachments),
				label + ": attachments changed");
	}

	private static WeaponAttachments testAttachments() {
		return WeaponAttachments.EMPTY
				.with(AttachmentSlot.MUZZLE, Attachments.SUPPRESSOR.id())
				.with(AttachmentSlot.OPTIC, Attachments.SCOPE.id());
	}

	@GameTest(maxTicks = 60)
	public void exclusiveSidearmsAreGrantedLockedAndPreservedAcrossSwitches(GameTestHelper helper) {
		ServerPlayer player = freshPlayer(helper, "aya");
		helper.assertTrue(CharacterSwitch.normalizeSidearm(player) == CharacterSwitch.NormalizeResult.GRANTED,
				"aya's first join must grant the camera");
		PlayerProfile profile = Profiles.get(player);
		ItemStack granted = profile.loadout.get(WeaponLoadout.SIDEARM);
		helper.assertTrue(granted.is(G2Items.CAMERA), "slot 2 must hold aya's camera");
		helper.assertTrue(granted.getOrDefault(G2Components.MAGAZINE, -1)
						== dev.g2xmc.data.GameplayData.weapon("camera").mc().magazine(),
				"a fresh camera must come with its default magazine");
		helper.assertTrue(CharacterSwitch.normalizeSidearm(player) == CharacterSwitch.NormalizeResult.NOTHING_TO_DO,
				"a second join/sync must not grant a duplicate");

		ItemStack camera = profile.loadout.get(WeaponLoadout.SIDEARM);
		camera.set(G2Components.MAGAZINE, 2);
		WeaponReserve.set(camera, 5);
		WeaponAttachments cameraAttachments = testAttachments();
		camera.set(G2Components.ATTACHMENTS, cameraAttachments);
		profile.loadout = profile.loadout.with(WeaponLoadout.SIDEARM, camera);

		helper.assertTrue(CharacterSwitch.switchTo(player, "ten", false) == CharacterSwitch.Result.SWITCHED,
				"switching to ten must succeed");
		ItemStack revolve = profile.loadout.get(WeaponLoadout.SIDEARM);
		helper.assertTrue(revolve.is(G2Items.REVOLVE), "ten must receive the revolve in slot 2");
		helper.assertTrue(revolve.getOrDefault(G2Components.MAGAZINE, -1)
						== dev.g2xmc.data.GameplayData.weapon("revolve").mc().magazine(),
				"a fresh revolve must come with its default magazine");
		helper.assertTrue(totalCount(player, G2Items.CAMERA) == 1,
				"the camera must be parked once, not duplicated or swallowed");
		helper.assertTrue(droppedCount(helper, player, G2Items.CAMERA) == 0,
				"the locked camera must never drop");
		ExclusiveSidearms.State state = ExclusiveSidearms.state(player);
		ItemStack parkedCamera = state.get("aya");
		helper.assertTrue(parkedCamera.is(G2Items.CAMERA), "aya's camera must be parked in the attachment");
		helper.assertTrue(parkedCamera.getOrDefault(G2Components.MAGAZINE, -1) == 2
						&& WeaponReserve.of(parkedCamera) == 5
						&& WeaponAttachments.of(parkedCamera).equals(cameraAttachments),
				"parking must keep the camera's magazine, reserve and attachments");

		revolve.set(G2Components.MAGAZINE, 4);
		profile.loadout = profile.loadout.with(WeaponLoadout.SIDEARM, revolve);

		helper.assertTrue(CharacterSwitch.switchTo(player, "aya", false) == CharacterSwitch.Result.SWITCHED,
				"switching back to aya must succeed");
		ItemStack restored = profile.loadout.get(WeaponLoadout.SIDEARM);
		helper.assertTrue(restored.is(G2Items.CAMERA), "aya must get the camera back");
		helper.assertTrue(restored.getOrDefault(G2Components.MAGAZINE, -1) == 2,
				"the camera's magazine must not refill for free");
		helper.assertTrue(WeaponReserve.of(restored) == 5, "the camera's reserve must round-trip");
		helper.assertTrue(WeaponAttachments.of(restored).equals(cameraAttachments),
				"the camera's attachments must round-trip");
		helper.assertTrue(totalCount(player, G2Items.CAMERA) == 1
						&& totalCount(player, G2Items.REVOLVE) == 1,
				"each exclusive sidearm must exist exactly once");
		helper.assertTrue(ExclusiveSidearms.state(player).get("ten")
						.getOrDefault(G2Components.MAGAZINE, -1) == 4,
				"ten's revolve must retain its state while parked");

		helper.assertTrue(CharacterSwitch.switchTo(player, "ten", false) == CharacterSwitch.Result.SWITCHED,
				"switching to ten again must succeed");
		helper.assertTrue(profile.loadout.get(WeaponLoadout.SIDEARM)
						.getOrDefault(G2Components.MAGAZINE, -1) == 4,
				"ten's revolve must be restored, not freshly refilled");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void switchingIntoExclusiveReturnsNormalGunWholeAndLeavesMainWeaponsAlone(GameTestHelper helper) {
		ServerPlayer player = freshPlayer(helper, "mmj");
		PlayerProfile profile = Profiles.get(player);
		ItemStack ar = new ItemStack(G2Items.AR);
		ar.set(G2Components.MAGAZINE, 7);
		WeaponReserve.set(ar, 11);
		helper.assertTrue(WeaponSlots.assign(player, 0, ar), "main slot must accept the AR");

		ItemStack pistol = new ItemStack(G2Items.LIGHT_PISTOL);
		pistol.set(G2Components.MAGAZINE, 5);
		WeaponReserve.set(pistol, 17);
		WeaponAttachments attachments = testAttachments();
		pistol.set(G2Components.ATTACHMENTS, attachments);
		helper.assertTrue(WeaponSlots.assign(player, WeaponLoadout.SIDEARM, pistol),
				"a normal character must be able to equip a selectable pistol");

		helper.assertTrue(CharacterSwitch.switchTo(player, "aya", false) == CharacterSwitch.Result.SWITCHED,
				"switching to aya must succeed with room in the inventory");
		helper.assertTrue(profile.loadout.get(WeaponLoadout.SIDEARM).is(G2Items.CAMERA),
				"aya must receive the camera");
		helper.assertTrue(WeaponLoadout.SIDEARM == 2, "the sidearm slot must stay slot 2");
		ItemStack returned = findInInventory(player, G2Items.LIGHT_PISTOL);
		helper.assertTrue(!returned.isEmpty(), "the normal gun must be returned to the inventory");
		assertPistol(returned, helper, 5, 17, attachments, "returned pistol");
		helper.assertTrue(profile.loadout.get(0).getOrDefault(G2Components.MAGAZINE, -1) == 7
						&& WeaponReserve.of(profile.loadout.get(0)) == 11,
				"the main weapon and its reserve must not change");

		helper.assertTrue(CharacterSwitch.switchTo(player, "mmj", false) == CharacterSwitch.Result.SWITCHED,
				"switching back to mmj must succeed");
		helper.assertTrue(profile.loadout.get(WeaponLoadout.SIDEARM).isEmpty(),
				"a normal character's slot 2 is empty after the locked camera is parked");
		ItemStack stillThere = findInInventory(player, G2Items.LIGHT_PISTOL);
		helper.assertTrue(!stillThere.isEmpty(), "switching back must not swallow the normal gun");
		assertPistol(stillThere, helper, 5, 17, attachments, "pistol after switching back");
		helper.assertTrue(profile.loadout.get(0).getOrDefault(G2Components.MAGAZINE, -1) == 7
						&& WeaponReserve.of(profile.loadout.get(0)) == 11,
				"switching back must not change the main weapon reserve");
		helper.assertTrue(totalCount(player, G2Items.LIGHT_PISTOL) == 1
						&& totalCount(player, G2Items.CAMERA) == 1,
				"no gun may be duplicated or swallowed");
		helper.assertTrue(droppedCount(helper, player, G2Items.CAMERA) == 0
						&& droppedCount(helper, player, G2Items.LIGHT_PISTOL) == 0,
				"nothing may be dropped");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void switchingIntoExclusiveRefusesAtomicallyWhenInventoryIsFull(GameTestHelper helper) {
		ServerPlayer player = freshPlayer(helper, "mmj");
		PlayerProfile profile = Profiles.get(player);
		profile.of("aya").skillPoints = 5;

		ItemStack ar = new ItemStack(G2Items.AR);
		ar.set(G2Components.MAGAZINE, 7);
		WeaponReserve.set(ar, 11);
		helper.assertTrue(WeaponSlots.assign(player, 0, ar), "main slot setup failed");

		ItemStack pistol = new ItemStack(G2Items.LIGHT_PISTOL);
		pistol.set(G2Components.MAGAZINE, 5);
		WeaponReserve.set(pistol, 17);
		WeaponAttachments attachments = WeaponAttachments.EMPTY
				.with(AttachmentSlot.MUZZLE, Attachments.SUPPRESSOR.id());
		pistol.set(G2Components.ATTACHMENTS, attachments);
		helper.assertTrue(WeaponSlots.assign(player, WeaponLoadout.SIDEARM, pistol), "sidearm setup failed");
		fillInventory(player);
		helper.assertTrue(player.getInventory().getFreeSlot() < 0, "the inventory must be full");

		CharacterSwitch.Result result = CharacterSwitch.switchTo(player, "aya", false);
		helper.assertTrue(result == CharacterSwitch.Result.SIDEARM_NO_SPACE,
				"a full inventory must refuse the switch atomically, got " + result);
		helper.assertTrue("mmj".equals(profile.active), "the character must not change");
		assertPistol(profile.loadout.get(WeaponLoadout.SIDEARM), helper, 5, 17, attachments,
				"refused switch sidearm");
		helper.assertTrue(profile.loadout.get(0).getOrDefault(G2Components.MAGAZINE, -1) == 7
						&& WeaponReserve.of(profile.loadout.get(0)) == 11,
				"a refused switch must leave the main weapon alone");
		helper.assertTrue(ExclusiveSidearms.state(player).aya().isEmpty()
						&& ExclusiveSidearms.state(player).ten().isEmpty(),
				"a refused switch must not create or park an exclusive sidearm");
		helper.assertTrue(totalCount(player, G2Items.CAMERA) == 0, "no camera may be granted on refusal");
		helper.assertTrue(profile.of("aya").skillPoints == 5,
				"a refused switch must not refund or spend points");

		player.getInventory().setItem(0, ItemStack.EMPTY);
		helper.assertTrue(player.getInventory().getFreeSlot() >= 0, "one slot must be free now");
		helper.assertTrue(CharacterSwitch.switchTo(player, "aya", false) == CharacterSwitch.Result.SWITCHED,
				"the switch must succeed once there is room");
		helper.assertTrue(profile.loadout.get(WeaponLoadout.SIDEARM).is(G2Items.CAMERA),
				"aya must receive the camera after the retry");
		ItemStack returned = findInInventory(player, G2Items.LIGHT_PISTOL);
		helper.assertTrue(!returned.isEmpty(), "the pistol must be returned on the successful retry");
		assertPistol(returned, helper, 5, 17, attachments, "returned pistol after retry");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void joinNormalizationGrantsWithoutInventorySpaceAndStaysAtomicWhenBlocked(GameTestHelper helper) {
		ServerPlayer aya = freshPlayer(helper, "aya");
		fillInventory(aya);
		helper.assertTrue(CharacterSwitch.normalizeSidearm(aya) == CharacterSwitch.NormalizeResult.GRANTED,
				"first join must grant the exclusive sidearm even with a full inventory");
		helper.assertTrue(Profiles.get(aya).loadout.get(WeaponLoadout.SIDEARM).is(G2Items.CAMERA),
				"aya's join camera must be in slot 2");
		helper.assertTrue(totalCount(aya, G2Items.CAMERA) == 1, "the join grant must exist once");

		ServerPlayer mmj = freshPlayer(helper, "mmj");
		fillInventory(mmj);
		helper.assertTrue(CharacterSwitch.normalizeSidearm(mmj) == CharacterSwitch.NormalizeResult.NOTHING_TO_DO,
				"a normal character's join must not invent a sidearm");
		helper.assertTrue(Profiles.get(mmj).loadout.get(WeaponLoadout.SIDEARM).isEmpty(),
				"a normal character's empty sidearm must stay empty");

		ServerPlayer blocked = freshPlayer(helper, "aya");
		Profiles.get(blocked).loadout = Profiles.get(blocked).loadout.with(WeaponLoadout.SIDEARM,
				new ItemStack(G2Items.LIGHT_PISTOL));
		fillInventory(blocked);
		helper.assertTrue(CharacterSwitch.normalizeSidearm(blocked) == CharacterSwitch.NormalizeResult.NO_SPACE,
				"an incompatible gun with a full inventory must be refused atomically");
		helper.assertTrue(Profiles.get(blocked).loadout.get(WeaponLoadout.SIDEARM).is(G2Items.LIGHT_PISTOL),
				"the blocked gun must remain untouched");
		helper.assertTrue(ExclusiveSidearms.state(blocked).aya().isEmpty(),
				"a blocked join must not grant or park the camera");

		blocked.getInventory().setItem(0, ItemStack.EMPTY);
		helper.assertTrue(CharacterSwitch.normalizeSidearm(blocked) == CharacterSwitch.NormalizeResult.RETURNED,
				"with room, the incompatible gun must be returned");
		helper.assertTrue(Profiles.get(blocked).loadout.get(WeaponLoadout.SIDEARM).is(G2Items.CAMERA),
				"aya must receive the camera once the gun is returned");
		helper.assertTrue(findInInventory(blocked, G2Items.LIGHT_PISTOL).is(G2Items.LIGHT_PISTOL),
				"the returned gun must be in the inventory");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void lockedSidearmCannotBeRemovedReplacedOrTakenByAnotherCharacter(GameTestHelper helper) {
		ServerPlayer aya = freshPlayer(helper, "aya");
		helper.assertTrue(CharacterSwitch.normalizeSidearm(aya) == CharacterSwitch.NormalizeResult.GRANTED,
				"grant failed");
		PlayerProfile profile = Profiles.get(aya);
		ItemStack original = profile.loadout.get(WeaponLoadout.SIDEARM);
		original.set(G2Components.MAGAZINE, 1);
		profile.loadout = profile.loadout.with(WeaponLoadout.SIDEARM, original);

		helper.assertFalse(WeaponSlots.assign(aya, WeaponLoadout.SIDEARM, new ItemStack(G2Items.CAMERA)),
				"a locked sidearm must not be replaced");
		aya.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(G2Items.LIGHT_PISTOL));
		helper.assertFalse(WeaponSlots.assignHeld(aya, WeaponLoadout.SIDEARM),
				"a locked sidearm must not be swapped into the hand");
		helper.assertTrue(profile.loadout.get(WeaponLoadout.SIDEARM).is(G2Items.CAMERA)
						&& profile.loadout.get(WeaponLoadout.SIDEARM)
								.getOrDefault(G2Components.MAGAZINE, -1) == 1,
				"the locked camera must stay on the rack with its magazine");
		helper.assertTrue(aya.getMainHandItem().is(G2Items.LIGHT_PISTOL),
				"the refused swap must not touch the held item");
		helper.assertFalse(WeaponSlots.assign(aya, 0, new ItemStack(G2Items.CAMERA)),
				"an exclusive sidearm must stay in slot 2");
		helper.assertFalse(WeaponSlots.assign(aya, WeaponLoadout.SIDEARM, new ItemStack(G2Items.REVOLVE)),
				"aya must not equip ten's revolve");
		helper.assertFalse(WeaponSlots.assign(aya, 0, new ItemStack(G2Items.REVOLVE)),
				"aya must not equip ten's revolve in a main slot");

		ServerPlayer ten = freshPlayer(helper, "ten");
		helper.assertFalse(WeaponSlots.assign(ten, WeaponLoadout.SIDEARM, new ItemStack(G2Items.CAMERA)),
				"ten must not equip aya's camera");
		helper.assertFalse(WeaponSlots.assign(ten, 0, new ItemStack(G2Items.REVOLVE)),
				"an exclusive gun must stay in the owner's slot 2");

		ServerPlayer normal = freshPlayer(helper, "mmj");
		helper.assertFalse(WeaponSlots.assign(normal, WeaponLoadout.SIDEARM, new ItemStack(G2Items.CAMERA)),
				"a normal character must not equip camera");
		helper.assertFalse(WeaponSlots.assign(normal, WeaponLoadout.SIDEARM, new ItemStack(G2Items.REVOLVE)),
				"a normal character must not equip revolve");
		helper.assertFalse(WeaponSlots.assign(normal, 0, new ItemStack(G2Items.CAMERA)),
				"a normal character must not equip camera in a main slot");
		helper.assertFalse(WeaponSlots.assign(normal, 0, new ItemStack(G2Items.REVOLVE)),
				"a normal character must not equip revolve in a main slot");
		normal.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(G2Items.CAMERA));
		helper.assertFalse(WeaponSlots.assignHeld(normal, WeaponLoadout.SIDEARM),
				"a normal character must not hold-equip camera");
		helper.assertFalse(WeaponSlots.assignHeld(normal, 0),
				"a normal character must not hold-equip camera in a main slot");
		for (int slot = 0; slot < WeaponLoadout.SIZE; slot++) {
			helper.assertTrue(Profiles.get(normal).loadout.get(slot).isEmpty(),
					"a refused normal assignment must leave slot " + slot + " empty");
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void switchingAwayFromExclusiveNeedsNoInventorySpaceAndNeverDropsTheGun(GameTestHelper helper) {
		ServerPlayer player = freshPlayer(helper, "aya");
		helper.assertTrue(CharacterSwitch.normalizeSidearm(player) == CharacterSwitch.NormalizeResult.GRANTED,
				"grant failed");
		fillInventory(player);
		helper.assertTrue(player.getInventory().getFreeSlot() < 0, "the inventory must be full");
		helper.assertTrue(CharacterSwitch.switchTo(player, "mmj", false) == CharacterSwitch.Result.SWITCHED,
				"parking the exclusive sidearm must not need inventory space");
		PlayerProfile profile = Profiles.get(player);
		helper.assertTrue(profile.loadout.get(WeaponLoadout.SIDEARM).isEmpty(),
				"the camera must leave the rack");
		helper.assertTrue(findInInventory(player, G2Items.CAMERA).isEmpty(),
				"the locked camera must never enter the inventory");
		helper.assertTrue(droppedCount(helper, player, G2Items.CAMERA) == 0,
				"the locked camera must never be dropped");
		helper.assertTrue(ExclusiveSidearms.state(player).get("aya").is(G2Items.CAMERA),
				"the camera must be parked in aya's persistent slot");
		helper.assertTrue(totalCount(player, G2Items.CAMERA) == 1, "the camera must exist exactly once");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void normalCharacterSwitchKeepsCompatiblePistolWhole(GameTestHelper helper) {
		ServerPlayer player = freshPlayer(helper, "mmj");
		PlayerProfile profile = Profiles.get(player);
		ItemStack pistol = new ItemStack(G2Items.LIGHT_PISTOL);
		pistol.set(G2Components.MAGAZINE, 5);
		WeaponReserve.set(pistol, 17);
		WeaponAttachments attachments = WeaponAttachments.EMPTY
				.with(AttachmentSlot.MUZZLE, Attachments.SUPPRESSOR.id());
		pistol.set(G2Components.ATTACHMENTS, attachments);
		helper.assertTrue(WeaponSlots.assign(player, WeaponLoadout.SIDEARM, pistol), "sidearm setup failed");
		helper.assertTrue(CharacterSwitch.switchTo(player, "res", false) == CharacterSwitch.Result.SWITCHED,
				"normal-to-normal switch must succeed");
		helper.assertTrue(profile.loadout.get(WeaponLoadout.SIDEARM).is(G2Items.LIGHT_PISTOL),
				"a compatible normal sidearm must stay equipped");
		assertPistol(profile.loadout.get(WeaponLoadout.SIDEARM), helper, 5, 17, attachments,
				"sidearm after normal switch");
		helper.assertTrue(ExclusiveSidearms.state(player).aya().isEmpty()
						&& ExclusiveSidearms.state(player).ten().isEmpty(),
				"normal switches must not create exclusive sidearms");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void exclusiveStateCodecPreservesComponentsAndEmptySlots(GameTestHelper helper) {
		ItemStack camera = new ItemStack(G2Items.CAMERA);
		camera.set(G2Components.MAGAZINE, 2);
		WeaponReserve.set(camera, 7);
		WeaponAttachments attachments = WeaponAttachments.EMPTY
				.with(AttachmentSlot.MUZZLE, Attachments.SUPPRESSOR.id());
		camera.set(G2Components.ATTACHMENTS, attachments);
		ExclusiveSidearms.State state = ExclusiveSidearms.State.empty().with("aya", camera);
		var ops = com.mojang.serialization.JsonOps.INSTANCE;
		var encoded = ExclusiveSidearms.State.CODEC.encodeStart(ops, state).getOrThrow();
		ExclusiveSidearms.State reloaded = ExclusiveSidearms.State.CODEC.parse(ops, encoded).getOrThrow();
		ItemStack restored = reloaded.get("aya");
		helper.assertTrue(restored.is(G2Items.CAMERA), "camera must round-trip");
		helper.assertTrue(restored.getOrDefault(G2Components.MAGAZINE, -1) == 2,
				"magazine must round-trip");
		helper.assertTrue(WeaponReserve.of(restored) == 7, "reserve must round-trip");
		helper.assertTrue(WeaponAttachments.of(restored).equals(attachments),
				"attachments must round-trip");
		helper.assertTrue(reloaded.get("ten").isEmpty(), "an empty slot must stay empty");
		var emptyJson = ExclusiveSidearms.State.CODEC.encodeStart(ops, ExclusiveSidearms.State.empty())
				.getOrThrow();
		ExclusiveSidearms.State emptyReloaded = ExclusiveSidearms.State.CODEC.parse(ops, emptyJson)
				.getOrThrow();
		helper.assertTrue(emptyReloaded.aya().isEmpty() && emptyReloaded.ten().isEmpty(),
				"an empty state must round-trip");
		helper.succeed();
	}
}
