package dev.g2xmc.combat;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.mojang.serialization.JsonOps;

import dev.g2xmc.attachment.AttachmentSlot;
import dev.g2xmc.attachment.Attachments;
import dev.g2xmc.attachment.WeaponAttachments;
import dev.g2xmc.character.CharacterSwitch;
import dev.g2xmc.equipment.GearFactory;
import dev.g2xmc.equipment.GearSlots;
import dev.g2xmc.player.BackpackStorage;
import dev.g2xmc.player.EmergencySlot;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Progression;
import dev.g2xmc.progression.LevelCurve;
import dev.g2xmc.registry.G2Items;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.world.camp.CampPurchases;
import dev.g2xmc.world.camp.CampSavedData;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Server-authoritative checks for exclusive sidearms after the armory migration. */
public final class ExclusiveSidearmsGameTest {
	private static ServerPlayer freshPlayer(GameTestHelper helper, String character) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		PlayerProfile profile = Profiles.get(player);
		profile.active = character;
		profile.loadout = WeaponLoadout.empty();
		return player;
	}

	private static void fillInventory(ServerPlayer player) {
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			player.getInventory().setItem(i, new ItemStack(Items.STONE, 1));
		}
	}

	private static WeaponAttachments testAttachments() {
		return WeaponAttachments.EMPTY
				.with(AttachmentSlot.MUZZLE, Attachments.SUPPRESSOR.id())
				.with(AttachmentSlot.OPTIC, Attachments.SCOPE.id());
	}

	private static int countModel(WeaponLoadout loadout, String model) {
		int total = 0;
		for (GunState gun : loadout.armory().guns()) {
			if (!gun.isEmpty() && model.equals(gun.model())) {
				total++;
			}
		}
		return total;
	}

	private static GunState findById(WeaponLoadout loadout, UUID id) {
		for (GunState gun : loadout.armory().guns()) {
			if (!gun.isEmpty() && gun.id().equals(id)) {
				return gun;
			}
		}
		return GunState.EMPTY;
	}

	private static void assertExclusive(PlayerProfile profile, GameTestHelper helper, String model,
			WeaponAttachments attachments, String label) {
		GunState gun = profile.loadout.get(WeaponLoadout.SIDEARM);
		helper.assertTrue(!gun.isEmpty(), label + ": sidearm must not be empty");
		helper.assertTrue(model.equals(gun.model()),
				label + ": expected " + model + ", got " + gun.model());
		helper.assertTrue(gun.origin() == GunState.Origin.EXCLUSIVE,
				label + ": origin must be EXCLUSIVE");
		helper.assertTrue(gun.attachments().equals(attachments), label + ": attachments changed");
		helper.assertTrue(profile.loadout.slotOf(gun.id()) == WeaponLoadout.SIDEARM,
				label + ": gun must be referenced by the sidearm slot");
	}

	private static void assertNoDuplicateSlotIds(GameTestHelper helper, WeaponLoadout loadout, String label) {
		Set<UUID> ids = new HashSet<>();
		for (int slot = 0; slot < WeaponLoadout.MELEE; slot++) {
			GunState gun = loadout.get(slot);
			if (!gun.isEmpty()) {
				helper.assertTrue(ids.add(gun.id()),
						label + ": the same gun instance occupies slot " + slot + " twice");
			}
		}
	}

	@GameTest(maxTicks = 60)
	public void exclusiveSidearmsAreGrantedLockedAndPreservedAcrossSwitches(GameTestHelper helper) {
		ServerPlayer player = freshPlayer(helper, "aya");
		helper.assertTrue(CharacterSwitch.normalizeSidearm(player) == CharacterSwitch.NormalizeResult.GRANTED,
				"aya's first normalization must grant the camera");
		PlayerProfile profile = Profiles.get(player);
		assertExclusive(profile, helper, ExclusiveSidearms.CAMERA, WeaponAttachments.EMPTY, "fresh camera");
		UUID cameraId = profile.loadout.get(WeaponLoadout.SIDEARM).id();
		helper.assertTrue(countModel(profile.loadout, ExclusiveSidearms.CAMERA) == 1,
				"the camera must exist once");

		helper.assertTrue(CharacterSwitch.normalizeSidearm(player)
						== CharacterSwitch.NormalizeResult.NOTHING_TO_DO,
				"a second normalization must not grant a duplicate");
		assertExclusive(profile, helper, ExclusiveSidearms.CAMERA, WeaponAttachments.EMPTY,
				"normalized camera");

		WeaponAttachments cameraAttachments = testAttachments();
		GunState styled = profile.loadout.get(WeaponLoadout.SIDEARM).copy();
		styled.setAttachments(cameraAttachments);
		profile.loadout = profile.loadout.with(WeaponLoadout.SIDEARM, styled);
		assertExclusive(profile, helper, ExclusiveSidearms.CAMERA, cameraAttachments, "styled camera");

		helper.assertTrue(CharacterSwitch.switchTo(player, "ten", false) == CharacterSwitch.Result.SWITCHED,
				"switching to ten must succeed");
		assertExclusive(profile, helper, ExclusiveSidearms.REVOLVE, WeaponAttachments.EMPTY, "fresh revolve");
		UUID revolveId = profile.loadout.get(WeaponLoadout.SIDEARM).id();
		helper.assertTrue(countModel(profile.loadout, ExclusiveSidearms.CAMERA) == 1
						&& countModel(profile.loadout, ExclusiveSidearms.REVOLVE) == 1,
				"each exclusive gun must exist once after switching to ten");
		helper.assertTrue(profile.loadout.slotOf(cameraId) == -1,
				"the camera must leave the sidearm slot while ten is active");
		GunState stowed = findById(profile.loadout, cameraId);
		helper.assertTrue(!stowed.isEmpty() && stowed.attachments().equals(cameraAttachments),
				"the stowed camera must keep its attachments");
		assertNoDuplicateSlotIds(helper, profile.loadout, "after switching to ten");

		helper.assertTrue(CharacterSwitch.switchTo(player, "aya", false) == CharacterSwitch.Result.SWITCHED,
				"switching back to aya must succeed");
		helper.assertTrue(profile.loadout.get(WeaponLoadout.SIDEARM).id().equals(cameraId),
				"aya must receive the same camera instance back");
		assertExclusive(profile, helper, ExclusiveSidearms.CAMERA, cameraAttachments, "restored camera");
		helper.assertTrue(profile.loadout.slotOf(revolveId) == -1,
				"ten's revolve must be stowed while aya is active");
		helper.assertTrue(countModel(profile.loadout, ExclusiveSidearms.CAMERA) == 1
						&& countModel(profile.loadout, ExclusiveSidearms.REVOLVE) == 1,
				"neither exclusive gun may be duplicated");

		helper.assertTrue(CharacterSwitch.switchTo(player, "ten", false) == CharacterSwitch.Result.SWITCHED,
				"switching to ten again must succeed");
		helper.assertTrue(profile.loadout.get(WeaponLoadout.SIDEARM).id().equals(revolveId),
				"ten must receive the same revolve instance back");
		assertExclusive(profile, helper, ExclusiveSidearms.REVOLVE, WeaponAttachments.EMPTY,
				"restored revolve");
		assertNoDuplicateSlotIds(helper, profile.loadout, "after switching to ten again");
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void switchCycleGrantsSingleLightPistolAndKeepsAttachments(GameTestHelper helper) {
		ServerPlayer player = freshPlayer(helper, "aya");
		helper.assertTrue(CharacterSwitch.normalizeSidearm(player) == CharacterSwitch.NormalizeResult.GRANTED,
				"aya must receive the camera before the switch cycle");
		PlayerProfile profile = Profiles.get(player);
		UUID cameraId = profile.loadout.get(WeaponLoadout.SIDEARM).id();

		GunState main = GunState.create("ar", GunState.Origin.SEARCH);
		main.setMagazine(7);
		profile.loadout = profile.loadout.with(WeaponLoadout.MAIN_FIRST, main);
		UUID mainId = main.id();

		helper.assertTrue(CharacterSwitch.switchTo(player, "mmj", false) == CharacterSwitch.Result.SWITCHED,
				"switching to mmj must succeed");
		GunState pistol = profile.loadout.get(WeaponLoadout.SIDEARM);
		helper.assertTrue(!pistol.isEmpty() && "light_pistol".equals(pistol.model()),
				"mmj must receive a light pistol");
		UUID pistolId = pistol.id();
		helper.assertTrue(countModel(profile.loadout, "light_pistol") == 1,
				"only one light pistol may be granted");
		helper.assertTrue(profile.loadout.slotOf(mainId) == -1 && !findById(profile.loadout, mainId).isEmpty()
						&& !profile.loadout.occupied(WeaponLoadout.MAIN_FIRST),
				"Aya's main gun must stay in the armory while another character is active");

		WeaponAttachments pistolAttachments = testAttachments();
		GunState styled = pistol.copy();
		styled.setAttachments(pistolAttachments);
		profile.loadout = profile.loadout.with(WeaponLoadout.SIDEARM, styled);
		assertNoDuplicateSlotIds(helper, profile.loadout, "after mmj switch");

		helper.assertTrue(CharacterSwitch.switchTo(player, "ten", false) == CharacterSwitch.Result.SWITCHED,
				"switching to ten must succeed");
		helper.assertTrue("revolve".equals(profile.loadout.get(WeaponLoadout.SIDEARM).model()),
				"ten must receive the revolve");
		helper.assertTrue(countModel(profile.loadout, "light_pistol") == 1
						&& countModel(profile.loadout, ExclusiveSidearms.CAMERA) == 1,
				"ten's switch must not duplicate other guns");
		helper.assertTrue(profile.loadout.slotOf(mainId) == -1 && !findById(profile.loadout, mainId).isEmpty()
						&& !profile.loadout.occupied(WeaponLoadout.MAIN_FIRST),
				"Aya's main gun must stay in the armory while another character is active");

		helper.assertTrue(CharacterSwitch.switchTo(player, "nue", false) == CharacterSwitch.Result.SWITCHED,
				"switching to nue must succeed");
		GunState nueSidearm = profile.loadout.get(WeaponLoadout.SIDEARM);
		helper.assertTrue(!nueSidearm.isEmpty() && "light_pistol".equals(nueSidearm.model())
						&& nueSidearm.id().equals(pistolId),
				"nue must re-equip the existing light pistol");
		helper.assertTrue(nueSidearm.attachments().equals(pistolAttachments),
				"the re-equipped pistol must keep its attachments");
		helper.assertTrue(countModel(profile.loadout, "light_pistol") == 1,
				"switching to nue must not grant a second light pistol");

		helper.assertTrue(CharacterSwitch.switchTo(player, "aya", false) == CharacterSwitch.Result.SWITCHED,
				"switching back to aya must succeed");
		helper.assertTrue(profile.loadout.get(WeaponLoadout.SIDEARM).id().equals(cameraId),
				"aya must receive the same camera back");
		assertExclusive(profile, helper, ExclusiveSidearms.CAMERA, WeaponAttachments.EMPTY,
				"camera after full cycle");
		helper.assertTrue(countModel(profile.loadout, "light_pistol") == 1
						&& countModel(profile.loadout, ExclusiveSidearms.REVOLVE) == 1,
				"the full cycle must keep one of each gun");

		helper.assertTrue(CharacterSwitch.switchTo(player, "mmj", false) == CharacterSwitch.Result.SWITCHED,
				"the repeated cycle must succeed");
		helper.assertTrue(profile.loadout.get(WeaponLoadout.SIDEARM).id().equals(pistolId),
				"mmj must re-equip the same light pistol on repeat");
		helper.assertTrue(profile.loadout.get(WeaponLoadout.SIDEARM).attachments().equals(pistolAttachments),
				"pistol attachments must survive another switch");
		helper.assertTrue(CharacterSwitch.switchTo(player, "nue", false) == CharacterSwitch.Result.SWITCHED,
				"switching to nue again must succeed");
		helper.assertTrue(profile.loadout.get(WeaponLoadout.SIDEARM).id().equals(pistolId),
				"nue must keep the same light pistol");
		helper.assertTrue(CharacterSwitch.switchTo(player, "aya", false) == CharacterSwitch.Result.SWITCHED,
				"switching to aya again must succeed");
		helper.assertTrue(profile.loadout.get(WeaponLoadout.SIDEARM).id().equals(cameraId),
				"aya must keep the same camera");
		helper.assertTrue(countModel(profile.loadout, "light_pistol") == 1
						&& countModel(profile.loadout, ExclusiveSidearms.CAMERA) == 1
						&& countModel(profile.loadout, ExclusiveSidearms.REVOLVE) == 1,
				"repeated switches must not duplicate any gun");
		helper.assertTrue(profile.loadout.get(WeaponLoadout.MAIN_FIRST).id().equals(mainId),
				"repeated switches must not change the main weapon");
		assertNoDuplicateSlotIds(helper, profile.loadout, "after repeated switches");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void normalSidearmAndMainWeaponRoundTripWithFullInventory(GameTestHelper helper) {
		ServerPlayer player = freshPlayer(helper, "mmj");
		PlayerProfile profile = Profiles.get(player);
		GunState ar = GunState.create("ar", GunState.Origin.SEARCH);
		ar.setMagazine(7);
		WeaponReserve.set(ar, 11);
		helper.assertTrue(WeaponSlots.assign(player, 0, ar),
				"debug assign must accept the AR in slot 0");
		UUID arId = ar.id();

		GunState pistol = GunState.create("light_pistol", GunState.Origin.PISTOL);
		pistol.setMagazine(5);
		WeaponReserve.set(pistol, 17);
		WeaponAttachments attachments = testAttachments();
		pistol.setAttachments(attachments);
		helper.assertTrue(WeaponSlots.assign(player, WeaponLoadout.SIDEARM, pistol),
				"mmj must be able to equip a light pistol");
		UUID pistolId = pistol.id();
		helper.assertTrue(WeaponSlots.assignMelee(player, new ItemStack(Items.IRON_SWORD)),
				"the melee slot must still accept an item stack");

		fillInventory(player);
		helper.assertTrue(player.getInventory().getFreeSlot() < 0, "the inventory must be full");
		helper.assertTrue(profile.loadout.occupied(WeaponLoadout.MELEE),
				"occupied must include the melee slot");
		helper.assertTrue(profile.loadout.melee().is(Items.IRON_SWORD),
				"the melee slot must keep its item stack");

		helper.assertTrue(CharacterSwitch.switchTo(player, "aya", false) == CharacterSwitch.Result.SWITCHED,
				"switching to aya must not require inventory space");
		helper.assertTrue("aya".equals(profile.active), "the character must switch");
		helper.assertTrue(ExclusiveSidearms.CAMERA.equals(profile.loadout.get(WeaponLoadout.SIDEARM).model()),
				"aya must receive the camera");
		helper.assertTrue(!profile.loadout.occupied(WeaponLoadout.MAIN_FIRST)
						&& profile.loadout.slotOf(arId) == -1 && !findById(profile.loadout, arId).isEmpty(),
				"the AR must stay in the armory, not in Aya's hands");
		helper.assertTrue(profile.loadout.melee().isEmpty(), "Aya must start with a separate melee slot");
		for (int i = 0; i <= net.minecraft.world.entity.player.Inventory.SLOT_OFFHAND; i++) {
			helper.assertTrue(player.getInventory().getItem(i).isEmpty(), "Aya must not inherit slot " + i);
		}
		var reserve = profile.loadout.reserveFor("ar");
		helper.assertTrue(reserve.count(reserve.active()) == 18, "the AR must return seven rounds exactly once");
		helper.assertTrue(countModel(profile.loadout, "light_pistol") == 1,
				"the returned pistol must stay in the armory once");
		GunState stowed = findById(profile.loadout, pistolId);
		helper.assertTrue(!stowed.isEmpty() && stowed.attachments().equals(attachments),
				"the returned pistol must keep its attachments");
		helper.assertTrue(profile.loadout.slotOf(pistolId) == -1,
				"the returned pistol must leave the sidearm slot");


		helper.assertTrue(CharacterSwitch.switchTo(player, "mmj", false) == CharacterSwitch.Result.SWITCHED,
				"switching back to mmj must succeed");
		GunState restored = profile.loadout.get(WeaponLoadout.SIDEARM);
		helper.assertTrue(!restored.isEmpty() && restored.id().equals(pistolId),
				"mmj must re-equip the same pistol instance");
		helper.assertTrue(restored.attachments().equals(attachments),
				"the pistol's attachments must persist");
		helper.assertTrue(profile.loadout.get(WeaponLoadout.MAIN_FIRST).id().equals(arId),
				"the main AR must stay untouched");
		helper.assertTrue(player.getInventory().getFreeSlot() < 0,
				"the switch must not consume inventory room");
		helper.assertTrue(profile.loadout.melee().is(Items.IRON_SWORD)
						&& profile.loadout.occupied(WeaponLoadout.MELEE),
				"the melee item must survive the round trip");
		helper.assertTrue(countModel(profile.loadout, "light_pistol") == 1
						&& countModel(profile.loadout, ExclusiveSidearms.CAMERA) == 1,
				"no gun may be duplicated");
		assertNoDuplicateSlotIds(helper, profile.loadout, "after returning to mmj");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void restoredMainSlotHasPriorityOverAutoPistol(GameTestHelper helper) {
		var player = freshPlayer(helper, "mmj");
		var profile = Profiles.get(player);
		var pistol = GunState.create("light_pistol", GunState.Origin.PISTOL);
		helper.assertTrue(WeaponSlots.assign(player, 0, pistol), "a light pistol can occupy a main slot");
		helper.assertTrue(CharacterSwitch.switchTo(player, "nue", false) == CharacterSwitch.Result.SWITCHED
						&& profile.loadout.slotOf(pistol.id()) == WeaponLoadout.SIDEARM,
				"Nue may use the same gun in her sidearm slot");
		var optic = testAttachments();
		profile.loadout.get(WeaponLoadout.SIDEARM).setAttachments(optic);
		helper.assertTrue(CharacterSwitch.switchTo(player, "mmj", false) == CharacterSwitch.Result.SWITCHED
						&& profile.loadout.slotOf(pistol.id()) == 0 && !profile.loadout.occupied(WeaponLoadout.SIDEARM)
						&& profile.loadout.get(0).attachments().equals(optic)
						&& countModel(profile.loadout, "light_pistol") == 1,
				"restore the same pistol, including Nue's changes, without moving it or creating a duplicate");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void separatePacksAndSharedProgressSurviveSaveAndRestore(GameTestHelper helper) {
		ServerPlayer player = freshPlayer(helper, "mmj");
		var profile = Profiles.get(player);
		Progression.setLevel(profile, 5, true);
		profile.current().stats.put("vit", 1);
		profile.current().statePoints--;
		var inv = player.getInventory();
		var helmet = new ItemStack(Items.DIAMOND_HELMET);
		helmet.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("防具 07"));
		helmet.enchant(player.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
				.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.UNBREAKING), 2);
		inv.setSelectedSlot(4);
		inv.setItem(4, new ItemStack(Items.APPLE, 3));
		inv.setItem(14, new ItemStack(Items.BREAD, 12));
		inv.setItem(39, helmet.copy());
		inv.setItem(40, new ItemStack(Items.SHIELD));
		player.getEnderChestInventory().setItem(0, new ItemStack(Items.DIAMOND, 9));
		var bag = GearFactory.create(422, 1L);
		helper.assertTrue(GearSlots.replace(player, GearSlots.BACK, bag.copy()), "bag");
		inv.setItem(12, new ItemStack(Items.IRON_INGOT, 4));
		helper.assertTrue(BackpackStorage.store(player, 12).changed(), "extended bag contents");
		var bandages = new ItemStack(G2Items.catalogueItem(EmergencySlot.BANDAGE_GLOBAL_ID), 2);
		inv.setItem(2, bandages.copy());
		helper.assertTrue(EmergencySlot.swap(player, 2), "bandages");
		long version = EmergencySlot.version(player);
		helper.assertTrue(CharacterSwitch.switchTo(player, "nue", false) == CharacterSwitch.Result.SWITCHED, "switch to Nue");
		helper.assertTrue(inv.isEmpty() && BackpackStorage.of(player).isEmpty()
						&& GearSlots.get(player).stack(GearSlots.BACK).isEmpty()
						&& EmergencySlot.get(player).isEmpty() && EmergencySlot.version(player) > version,
				"Nue must not inherit any of Momiji's possessions");
		helper.assertTrue(player.getEnderChestInventory().getItem(0).getCount() == 9, "ender chest is shared");
		inv.setItem(14, new ItemStack(Items.GOLD_INGOT, 8));
		Progression.awardExp(player, LevelCurve.expToNext(5) + 23);
		for (var state : profile.characters.values()) {
			helper.assertTrue(state.level == 6 && Math.abs(state.exp - 23) < 0.001, "one shared experience bar");
		}
		var json = player.registryAccess().createSerializationContext(JsonOps.INSTANCE);
		var stored = dev.g2xmc.player.CharacterState.CODEC.encodeStart(json, profile.of("mmj")).getOrThrow();
		helper.assertTrue(stored.getAsJsonObject().has("stowed"), "only inactive characters serialize their bag");
		var ops = player.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
		var encoded = PlayerProfile.CODEC.encodeStart(ops, profile).getOrThrow();
		Profiles.set(player, PlayerProfile.CODEC.parse(ops, encoded).getOrThrow());
		helper.assertTrue(CharacterSwitch.switchTo(player, "mmj", false) == CharacterSwitch.Result.SWITCHED, "return to Momiji");
		helper.assertTrue(inv.getSelectedSlot() == 4 && inv.getItem(4).getCount() == 3
						&& ItemStack.matches(inv.getItem(14), new ItemStack(Items.BREAD, 12))
						&& ItemStack.matches(inv.getItem(39), helmet) && inv.getItem(40).is(Items.SHIELD),
				"inventory, hotbar, selected index, named enchanted armor and offhand must round-trip");
		helper.assertTrue(ItemStack.matches(GearSlots.get(player).stack(GearSlots.BACK), bag)
						&& ItemStack.matches(BackpackStorage.of(player).stack(0), new ItemStack(Items.IRON_INGOT, 4))
						&& ItemStack.matches(EmergencySlot.get(player), bandages), "extended gear and treatment");
		var restored = Profiles.get(player);
		helper.assertTrue(restored.current().stat("vit") == 1 && restored.of("nue").stat("vit") == 0
						&& restored.current().statePoints + 1 == restored.of("nue").statePoints,
				"each build spends its own budget");
		helper.assertTrue(CharacterSwitch.switchTo(player, "nue", false) == CharacterSwitch.Result.SWITCHED
						&& ItemStack.matches(inv.getItem(14), new ItemStack(Items.GOLD_INGOT, 8)), "Nue gets her own stack back");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void switchValidationsDoNotGrantOrMoveGuns(GameTestHelper helper) {
		ServerPlayer player = freshPlayer(helper, "aya");
		helper.assertTrue(CharacterSwitch.normalizeSidearm(player) == CharacterSwitch.NormalizeResult.GRANTED,
				"aya must receive the camera before validation checks");
		PlayerProfile profile = Profiles.get(player);
		UUID cameraId = profile.loadout.get(WeaponLoadout.SIDEARM).id();
		profile.of("mmj").skillPoints = 5;

		helper.assertTrue(CharacterSwitch.switchTo(player, "not_a_character", false)
						== CharacterSwitch.Result.UNKNOWN_CHARACTER,
				"an unknown target must be refused");
		helper.assertTrue("aya".equals(profile.active), "an unknown target must not switch");
		helper.assertTrue(CharacterSwitch.switchTo(player, "aya", false)
						== CharacterSwitch.Result.ALREADY_ACTIVE,
				"the active character must be refused");
		helper.assertTrue(countModel(profile.loadout, "light_pistol") == 0,
				"failed validations must not grant a light pistol");

		CombatState.set(player.getUUID(), true);
		try {
			helper.assertTrue(CharacterSwitch.switchTo(player, "mmj", false)
							== CharacterSwitch.Result.IN_COMBAT,
					"an in-combat switch must be refused without permission");
			helper.assertTrue("aya".equals(profile.active), "the character must not change");
			helper.assertTrue(profile.loadout.get(WeaponLoadout.SIDEARM).id().equals(cameraId),
					"the camera must stay equipped after refusal");
			helper.assertTrue(countModel(profile.loadout, "light_pistol") == 0,
					"an in-combat refusal must not grant a light pistol");
			helper.assertTrue(profile.of("mmj").skillPoints == 5,
					"a refused switch must not touch points");

			helper.assertTrue(CharacterSwitch.switchTo(player, "mmj", true)
							== CharacterSwitch.Result.SWITCHED,
					"the admin path may switch in combat");
			helper.assertTrue(profile.loadout.get(WeaponLoadout.SIDEARM).model().equals("light_pistol"),
					"the successful switch must equip the light pistol");
			helper.assertTrue(countModel(profile.loadout, "light_pistol") == 1,
					"the successful switch must grant exactly one light pistol");
		} finally {
			CombatState.set(player.getUUID(), false);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void joinNormalizationRepairsExclusiveButDoesNotGrantSwitchPistol(GameTestHelper helper) {
		ServerPlayer aya = freshPlayer(helper, "aya");
		fillInventory(aya);
		helper.assertTrue(CharacterSwitch.normalizeSidearm(aya) == CharacterSwitch.NormalizeResult.GRANTED,
				"aya's login repair must grant the camera even with a full inventory");
		PlayerProfile ayaProfile = Profiles.get(aya);
		assertExclusive(ayaProfile, helper, ExclusiveSidearms.CAMERA, WeaponAttachments.EMPTY,
				"login-repaired camera");
		helper.assertTrue(countModel(ayaProfile.loadout, ExclusiveSidearms.CAMERA) == 1,
				"the login repair must create one camera");
		helper.assertTrue(CharacterSwitch.normalizeSidearm(aya)
						== CharacterSwitch.NormalizeResult.NOTHING_TO_DO,
				"a repeated login repair must be a no-op");

		ServerPlayer mmj = freshPlayer(helper, "mmj");
		helper.assertTrue(CharacterSwitch.normalizeSidearm(mmj)
						== CharacterSwitch.NormalizeResult.NOTHING_TO_DO,
				"a normal character's login must not invent a sidearm");
		PlayerProfile mmjProfile = Profiles.get(mmj);
		helper.assertTrue(mmjProfile.loadout.get(WeaponLoadout.SIDEARM).isEmpty(),
				"a normal character's sidearm must stay empty on login");
		helper.assertTrue(countModel(mmjProfile.loadout, "light_pistol") == 0,
				"login repair must not grant the switch-only light pistol");

		ServerPlayer ten = freshPlayer(helper, "ten");
		helper.assertTrue(CharacterSwitch.normalizeSidearm(ten) == CharacterSwitch.NormalizeResult.GRANTED,
				"ten's login repair must grant the revolve");
		assertExclusive(Profiles.get(ten), helper, ExclusiveSidearms.REVOLVE, WeaponAttachments.EMPTY,
				"login-repaired revolve");
		helper.assertTrue(countModel(Profiles.get(ten).loadout, ExclusiveSidearms.REVOLVE) == 1,
				"ten's login repair must create one revolve");

		ServerPlayer staleTen = freshPlayer(helper, "ten");
		PlayerProfile staleProfile = Profiles.get(staleTen);
		staleProfile.loadout = staleProfile.loadout.with(WeaponLoadout.SIDEARM,
				GunState.create("light_pistol", GunState.Origin.PISTOL));
		helper.assertTrue(CharacterSwitch.normalizeSidearm(staleTen)
						== CharacterSwitch.NormalizeResult.RETURNED,
				"a stale normal sidearm must be returned on load");
		helper.assertTrue(ExclusiveSidearms.REVOLVE.equals(
						staleProfile.loadout.get(WeaponLoadout.SIDEARM).model()),
				"ten must receive the revolve after repair");
		helper.assertTrue(countModel(staleProfile.loadout, "light_pistol") == 1,
				"the returned pistol must remain in the armory");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void exclusiveSidearmRulesStayBoundToOwnerAndSlot(GameTestHelper helper) {
		ServerPlayer aya = freshPlayer(helper, "aya");
		helper.assertTrue(CharacterSwitch.normalizeSidearm(aya) == CharacterSwitch.NormalizeResult.GRANTED,
				"aya must receive the camera");
		PlayerProfile ayaProfile = Profiles.get(aya);
		GunState camera = ayaProfile.loadout.get(WeaponLoadout.SIDEARM);
		UUID cameraId = camera.id();

		List<String> ayaSidearms = List.of(ExclusiveSidearms.CAMERA);
		List<String> tenSidearms = List.of(ExclusiveSidearms.REVOLVE);
		List<String> normalSidearms = List.of("light_pistol", "pistol_heavy");
		GunState revolve = GunState.create(ExclusiveSidearms.REVOLVE, GunState.Origin.EXCLUSIVE);
		helper.assertTrue(WeaponSlots.refusal(0, camera.copy(), ayaSidearms) != null,
				"an exclusive gun may not enter a main slot");
		helper.assertTrue(WeaponSlots.refusal(WeaponLoadout.SIDEARM, camera.copy(), ayaSidearms) == null,
				"the owner may carry the camera in the sidearm slot");
		helper.assertTrue(WeaponSlots.refusal(WeaponLoadout.SIDEARM, camera.copy(), normalSidearms) != null,
				"a normal character may not carry the camera");
		helper.assertTrue(WeaponSlots.refusal(WeaponLoadout.SIDEARM, revolve.copy(), ayaSidearms) != null,
				"aya may not carry ten's revolve");
		helper.assertTrue(WeaponSlots.refusal(WeaponLoadout.SIDEARM, revolve.copy(), tenSidearms) == null,
				"ten may carry the revolve");

		helper.assertFalse(WeaponSlots.assign(aya, WeaponLoadout.SIDEARM, revolve.copy()),
				"a locked sidearm must not be replaced");
		helper.assertFalse(WeaponSlots.assign(aya, 0, camera.copy()),
				"an exclusive sidearm must not move to a main slot");
		helper.assertTrue(ayaProfile.loadout.get(WeaponLoadout.SIDEARM).id().equals(cameraId),
				"the camera must stay in slot 2");

		ServerPlayer ten = freshPlayer(helper, "ten");
		helper.assertFalse(WeaponSlots.assign(ten, WeaponLoadout.SIDEARM, camera.copy()),
				"ten must not equip aya's camera");
		helper.assertFalse(WeaponSlots.assign(ten, 0, revolve.copy()),
				"an exclusive gun must stay in the sidearm slot");
		ServerPlayer normal = freshPlayer(helper, "mmj");
		helper.assertFalse(WeaponSlots.assign(normal, WeaponLoadout.SIDEARM, camera.copy()),
				"a normal character must not equip the camera");
		helper.assertFalse(WeaponSlots.assign(normal, WeaponLoadout.SIDEARM, revolve.copy()),
				"a normal character must not equip the revolve");
		helper.assertFalse(WeaponSlots.assign(normal, 0, camera.copy()),
				"a normal character must not equip the camera in a main slot");
		for (int slot = 0; slot < WeaponLoadout.MELEE; slot++) {
			helper.assertTrue(Profiles.get(normal).loadout.get(slot).isEmpty(),
					"a refused assignment must leave slot " + slot + " empty");
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void armoryLoadoutKeepsSameModelGunsIndependentAndMeleeAsItem(GameTestHelper helper) {
		ServerPlayer player = freshPlayer(helper, "mmj");
		PlayerProfile profile = Profiles.get(player);
		helper.assertTrue(profile.loadout.get(0).isEmpty(), "fresh slot 0 must be empty");
		helper.assertTrue(profile.loadout.get(WeaponLoadout.MELEE).isEmpty(),
				"get on the melee slot must return an empty GunState");
		helper.assertTrue(!profile.loadout.occupied(0)
						&& !profile.loadout.occupied(WeaponLoadout.MELEE),
				"a fresh loadout must be empty");

		WeaponAttachments attA = WeaponAttachments.EMPTY
				.with(AttachmentSlot.MUZZLE, Attachments.SUPPRESSOR.id());
		WeaponAttachments attB = WeaponAttachments.EMPTY
				.with(AttachmentSlot.OPTIC, Attachments.SCOPE.id());
		GunState a = GunState.create("light_pistol", GunState.Origin.PISTOL);
		a.setAttachments(attA);
		GunState b = GunState.create("light_pistol", GunState.Origin.PISTOL);
		b.setAttachments(attB);
		helper.assertFalse(a.id().equals(b.id()), "same-model guns must have distinct instance ids");

		WeaponLoadout loadout = WeaponLoadout.empty().with(0, a).with(1, b);
		helper.assertTrue(loadout.slotOf(a.id()) == 0, "slotOf must resolve the first gun");
		helper.assertTrue(loadout.slotOf(b.id()) == 1, "slotOf must resolve the second gun");
		helper.assertTrue(loadout.slotOf(UUID.randomUUID()) == -1, "an unknown id must resolve to -1");
		helper.assertTrue(loadout.get(0).attachments().equals(attA), "A must keep its attachments");
		helper.assertTrue(loadout.get(1).attachments().equals(attB), "B must keep its attachments");
		helper.assertTrue(loadout.occupied(0) && loadout.occupied(1),
				"occupied must include gun references");
		helper.assertTrue(countModel(loadout, "light_pistol") == 2,
				"the armory must keep both same-model guns");
		assertNoDuplicateSlotIds(helper, loadout, "A/B fixture");

		WeaponLoadout withMelee = loadout.withMelee(new ItemStack(Items.IRON_SWORD));
		helper.assertTrue(withMelee.occupied(WeaponLoadout.MELEE),
				"occupied must include the melee slot");
		helper.assertTrue(withMelee.melee().is(Items.IRON_SWORD),
				"the melee slot must remain an ItemStack");
		helper.assertTrue(withMelee.get(WeaponLoadout.MELEE).isEmpty(),
				"get on the melee slot must still be empty GunState");
		helper.assertTrue(withMelee.get(0).attachments().equals(attA),
				"withMelee must not disturb guns");

		profile.loadout = withMelee;
		var ops = JsonOps.INSTANCE;
		var encoded = PlayerProfile.CODEC.encodeStart(ops, profile).getOrThrow();
		PlayerProfile reloaded = PlayerProfile.CODEC.parse(ops, encoded).getOrThrow();
		helper.assertTrue(reloaded.loadout.get(0).id().equals(a.id()), "A id must round-trip");
		helper.assertTrue(reloaded.loadout.get(1).id().equals(b.id()), "B id must round-trip");
		helper.assertTrue(reloaded.loadout.get(0).attachments().equals(attA),
				"A attachments must round-trip independently");
		helper.assertTrue(reloaded.loadout.get(1).attachments().equals(attB),
				"B attachments must round-trip independently");
		helper.assertTrue(reloaded.loadout.slotOf(a.id()) == 0
						&& reloaded.loadout.slotOf(b.id()) == 1,
				"reloaded references must point at the same slots");
		helper.assertTrue(reloaded.loadout.melee().is(Items.IRON_SWORD),
				"the melee item stack must round-trip");
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void switchCycleKeepsPreferredPistolIdsAndAttachmentsAcrossReload(GameTestHelper helper) {
		ServerPlayer player = freshPlayer(helper, "aya");
		helper.assertTrue(CharacterSwitch.normalizeSidearm(player) == CharacterSwitch.NormalizeResult.GRANTED,
				"aya must receive the camera");
		PlayerProfile profile = Profiles.get(player);
		WeaponAttachments cameraAttachments = testAttachments();
		GunState styledCamera = profile.loadout.get(WeaponLoadout.SIDEARM).copy();
		styledCamera.setAttachments(cameraAttachments);
		profile.loadout = profile.loadout.with(WeaponLoadout.SIDEARM, styledCamera);
		UUID cameraId = styledCamera.id();

		WeaponAttachments mainAttachments = WeaponAttachments.EMPTY
				.with(AttachmentSlot.MUZZLE, Attachments.SUPPRESSOR.id());
		GunState main = GunState.create("ar", GunState.Origin.SEARCH);
		main.setAttachments(mainAttachments);
		profile.loadout = profile.loadout.with(WeaponLoadout.MAIN_FIRST, main);
		UUID mainId = main.id();

		helper.assertTrue(CharacterSwitch.switchTo(player, "mmj", false) == CharacterSwitch.Result.SWITCHED,
				"switching to mmj must succeed");
		GunState firstPistol = profile.loadout.get(WeaponLoadout.SIDEARM);
		helper.assertTrue(!firstPistol.isEmpty() && "light_pistol".equals(firstPistol.model()),
				"mmj must receive a light pistol");
		UUID firstPistolId = firstPistol.id();
		WeaponAttachments firstAttachments = WeaponAttachments.EMPTY
				.with(AttachmentSlot.OPTIC, Attachments.SCOPE.id());
		GunState styledFirst = firstPistol.copy();
		styledFirst.setAttachments(firstAttachments);
		profile.loadout = profile.loadout.with(WeaponLoadout.SIDEARM, styledFirst);

		WeaponAttachments secondAttachments = WeaponAttachments.EMPTY
				.with(AttachmentSlot.MUZZLE, Attachments.SUPPRESSOR.id());
		GunState secondPistol = GunState.create("light_pistol", GunState.Origin.SEARCH);
		secondPistol.setAttachments(secondAttachments);
		profile.loadout.armory().add(secondPistol);
		UUID secondPistolId = secondPistol.id();

		CampSavedData data = CampPurchases.data(helper.getLevel().getServer());
		var pos = player.blockPosition();
		var camp = data.registerCamp(helper.getLevel().dimension(), pos.getX(), pos.getY(), pos.getZ());
		data.authorize(camp.campId(), Facility.WEAPON_VAULT);
		helper.assertTrue(ArmoryService.equip(player, secondPistolId, WeaponLoadout.SIDEARM).isEmpty(),
				"the second light pistol must equip as the current sidearm");
		helper.assertTrue(profile.loadout.get(WeaponLoadout.SIDEARM).id().equals(secondPistolId),
				"the second pistol must be the current sidearm");

		helper.assertTrue(CharacterSwitch.switchTo(player, "ten", false) == CharacterSwitch.Result.SWITCHED,
				"switching to ten must succeed");
		helper.assertTrue(ExclusiveSidearms.REVOLVE.equals(
						profile.loadout.get(WeaponLoadout.SIDEARM).model()),
				"ten must carry the locked revolve");
		GunState parkedCamera = findById(profile.loadout, cameraId);
		helper.assertTrue(!parkedCamera.isEmpty() && parkedCamera.attachments().equals(cameraAttachments),
				"the camera must keep its id and attachments while parked");
		GunState parkedSecond = findById(profile.loadout, secondPistolId);
		helper.assertTrue(!parkedSecond.isEmpty() && parkedSecond.attachments().equals(secondAttachments),
				"the last-used pistol must keep its id and attachments while parked");

		helper.assertTrue(CharacterSwitch.switchTo(player, "mmj", false) == CharacterSwitch.Result.SWITCHED,
				"switching back to mmj must succeed");
		GunState restored = profile.loadout.get(WeaponLoadout.SIDEARM);
		helper.assertTrue(restored.id().equals(secondPistolId)
						&& restored.attachments().equals(secondAttachments),
				"mmj must restore the last-used pistol instance with its attachments");
		GunState keptFirst = findById(profile.loadout, firstPistolId);
		helper.assertTrue(!keptFirst.isEmpty() && keptFirst.attachments().equals(firstAttachments),
				"the other same-model pistol must keep its own id and attachments");
		helper.assertTrue(countModel(profile.loadout, "light_pistol") == 2,
				"no light pistol may be duplicated or lost");

		helper.assertTrue(CharacterSwitch.switchTo(player, "aya", false) == CharacterSwitch.Result.SWITCHED,
				"switching back to aya must succeed");
		GunState restoredCamera = profile.loadout.get(WeaponLoadout.SIDEARM);
		helper.assertTrue(restoredCamera.id().equals(cameraId)
						&& restoredCamera.attachments().equals(cameraAttachments),
				"aya must restore the same camera instance with its attachments");
		helper.assertTrue(profile.loadout.get(WeaponLoadout.MAIN_FIRST).id().equals(mainId)
						&& profile.loadout.get(WeaponLoadout.MAIN_FIRST).attachments().equals(mainAttachments),
				"the main weapon must keep its id and attachments across switches");
		helper.assertTrue(countModel(profile.loadout, ExclusiveSidearms.CAMERA) == 1
						&& countModel(profile.loadout, ExclusiveSidearms.REVOLVE) == 1,
				"exclusive guns must keep one instance each");
		assertNoDuplicateSlotIds(helper, profile.loadout, "after character switches");

		var encoded = PlayerProfile.CODEC.encodeStart(JsonOps.INSTANCE, profile).getOrThrow();
		PlayerProfile reloaded = PlayerProfile.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();
		helper.assertTrue(reloaded.loadout.get(WeaponLoadout.SIDEARM).id().equals(cameraId),
				"the equipped camera id must survive a save round trip");
		helper.assertTrue(reloaded.loadout.get(WeaponLoadout.SIDEARM).attachments().equals(cameraAttachments),
				"the equipped camera attachments must survive a save round trip");
		helper.assertTrue(reloaded.loadout.armory().preferredLightPistol() != null
						&& reloaded.loadout.armory().preferredLightPistol().equals(secondPistolId),
				"the last-used pistol preference must survive a save round trip");
		helper.assertTrue(reloaded.loadout.armory().find(firstPistolId).attachments().equals(firstAttachments),
				"the first pistol must keep independent attachments on reload");
		helper.assertTrue(reloaded.loadout.armory().find(secondPistolId).attachments().equals(secondAttachments),
				"the second pistol must keep independent attachments on reload");
		helper.assertTrue(reloaded.loadout.armory().find(cameraId).attachments().equals(cameraAttachments),
				"the parked camera must keep attachments on reload");
		helper.assertTrue(reloaded.loadout.armory().find(mainId).attachments().equals(mainAttachments),
				"the main gun must keep attachments on reload");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void normalCharacterLoginStowsIllegalNormalSidearm(GameTestHelper helper) {
		ServerPlayer player = freshPlayer(helper, "mmj");
		PlayerProfile profile = Profiles.get(player);
		WeaponAttachments attachments = testAttachments();
		GunState rifle = GunState.create("ar", GunState.Origin.SEARCH);
		rifle.setAttachments(attachments);
		profile.loadout = profile.loadout.with(WeaponLoadout.SIDEARM, rifle);
		UUID rifleId = rifle.id();

		helper.assertTrue(CharacterSwitch.normalizeSidearm(player) == CharacterSwitch.NormalizeResult.STOWED,
				"an incompatible normal sidearm must be stowed on login");
		helper.assertTrue(profile.loadout.get(WeaponLoadout.SIDEARM).isEmpty(),
				"the incompatible normal sidearm must leave the sidearm slot");
		GunState stowed = findById(profile.loadout, rifleId);
		helper.assertTrue(!stowed.isEmpty() && stowed.attachments().equals(attachments),
				"the stowed rifle must keep its id and attachments");
		helper.assertTrue(countModel(profile.loadout, "light_pistol") == 0,
				"login repair must not grant the switch-only light pistol");
		helper.succeed();
	}
}
