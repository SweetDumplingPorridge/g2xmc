package dev.g2xmc.gametest;

import dev.g2xmc.attachment.Attachment;
import dev.g2xmc.attachment.AttachmentItems;
import dev.g2xmc.attachment.Attachments;
import dev.g2xmc.combat.Armory;
import dev.g2xmc.combat.ArmoryService;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.combat.WeaponReserve;
import dev.g2xmc.data.AttachmentRules;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.world.camp.CampPurchases;
import dev.g2xmc.world.camp.CampSavedData;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Armory service: gift, exchange, legal slots, dupes and full-reserve stowing. */
public final class ArmoryServiceGameTest {
	static ServerPlayer prepared(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		PlayerProfile profile = Profiles.get(player);
		profile.loadout = WeaponLoadout.empty();
		profile.tech = 0;
		profile.scrap = 0;
		CampSavedData data = CampPurchases.data(helper.getLevel().getServer());
		var pos = player.blockPosition();
		var camp = data.registerCamp(helper.getLevel().dimension(), pos.getX(), pos.getY(), pos.getZ());
		data.authorize(camp.campId(), Facility.WEAPON_VAULT);
		return player;
	}

	@GameTest(maxTicks = 40)
	public void firstOpenGrantsStarterSmgOnce(GameTestHelper helper) {
		ServerPlayer player = prepared(helper);
		helper.assertTrue(ArmoryService.open(player).isEmpty(), "open should succeed");
		PlayerProfile profile = Profiles.get(player);
		helper.assertTrue(profile.loadout.armory().claimed(), "claimed flag must be recorded");
		var guns = profile.loadout.armory().guns();
		helper.assertTrue(guns.size() == 1, "first open must grant exactly one gun");
		GunState starter = guns.get(0);
		helper.assertTrue(ArmoryService.STARTER_MODEL.equals(starter.model())
						&& starter.origin() == GunState.Origin.STARTER,
				"starter must be the SMG with STARTER origin");
		helper.assertTrue(starter.magazine() == 0, "armory guns start unloaded");
		helper.assertTrue(WeaponReserve.of(starter) == ArmoryService.starterAmmo(),
				"starter ammo must be granted once");
		helper.assertTrue(profile.loadout.armory().pendingAmmo() == 0,
				"starter ammo is claimed into the reserve");
		helper.assertTrue(ArmoryService.open(player).isEmpty(), "second open must be idempotent");
		helper.assertTrue(profile.loadout.armory().guns().size() == 1, "no second gift");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void searchAndExchangeRequireDuplicatesAndKeepOne(GameTestHelper helper) {
		ServerPlayer player = prepared(helper);
		PlayerProfile profile = Profiles.get(player);
		helper.assertTrue(ArmoryService.search(player, "ar").isEmpty(), "search accepted");
		helper.assertTrue(ArmoryService.search(player, "ar").isEmpty(), "second search accepted");
		var guns = profile.loadout.armory().guns();
		helper.assertTrue(guns.size() == 2, "both search guns stored");
		helper.assertTrue(guns.stream().allMatch(g -> g.origin() == GunState.Origin.SEARCH),
				"search origin");
		GunState first = guns.get(0);
		GunState second = guns.get(1);
		helper.assertTrue(ArmoryService.exchange(player, first.id(), 100).isEmpty(),
				"one duplicate may be exchanged");
		helper.assertTrue(profile.tech == 100L, "research points credited");
		helper.assertFalse(ArmoryService.exchange(player, second.id(), 100).isEmpty(),
				"last same-model gun must be kept");
		helper.assertTrue(profile.loadout.armory().find(second.id()) != null
						&& !profile.loadout.armory().find(second.id()).isEmpty(),
				"kept gun remains in armory");
		helper.assertFalse(ArmoryService.exchange(player, second.id(), 99).isEmpty(),
				"stale quote must be refused");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void twinMainGunsNeedTheTalentAndRespecStowsTheSecond(GameTestHelper helper) {
		var player = prepared(helper);
		var profile = Profiles.get(player);
		var a = GunState.create("ar", GunState.Origin.SEARCH);
		var b = GunState.create("ar", GunState.Origin.SEARCH);
		profile.loadout.armory().add(a);
		profile.loadout.armory().add(b);
		helper.assertTrue(ArmoryService.equip(player, a.id(), 0).isEmpty(), "first rifle");
		helper.assertFalse(ArmoryService.equip(player, b.id(), 1).isEmpty(), "duplicate requires twins");
		profile.current().talents.put("special_098", 1);
		helper.assertTrue(ArmoryService.equip(player, b.id(), 1).isEmpty(), "twins permits two rifles");
		profile.loadout.get(1).setMagazine(4);
		profile.current().talents.remove("special_098");
		dev.g2xmc.player.Progression.publish(player);
		var stored = profile.loadout.armory().find(b.id());
		helper.assertTrue(profile.loadout.get(0).id().equals(a.id()) && profile.loadout.get(1).isEmpty()
				&& !stored.isEmpty() && stored.magazine() == 0 && WeaponReserve.of(stored) == 4, "safe refund");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void storeUnloadsMagazineAndCapsFullReserve(GameTestHelper helper) {
		ServerPlayer player = prepared(helper);
		PlayerProfile profile = Profiles.get(player);
		GunState gun = GunState.create("ar", GunState.Origin.SEARCH);
		gun.setMagazine(7);
		WeaponReserve.set(gun, 18);
		profile.loadout = profile.loadout.equip(0, gun);
		long techBefore = profile.tech;
		long scrapBefore = profile.scrap;
		helper.assertTrue(ArmoryService.store(player, gun.id()).isEmpty(), "store accepted");
		GunState stowed = profile.loadout.armory().find(gun.id());
		helper.assertTrue(stowed.magazine() == 0 && WeaponReserve.of(stowed) == 25,
				"storing moves magazine rounds into reserve without loss");
		helper.assertTrue(profile.tech == techBefore && profile.scrap == scrapBefore,
				"storing must not touch points");
		helper.assertTrue(ArmoryService.equip(player, gun.id(), 1).isEmpty(), "equip main slot");
		helper.assertTrue(profile.loadout.slotOf(gun.id()) == 1, "gun referenced by slot 1");
		helper.assertFalse(ArmoryService.equip(player, gun.id(), WeaponLoadout.SIDEARM).isEmpty(),
				"rifle is not a legal sidearm");

		GunState full = GunState.create("ar", GunState.Origin.SEARCH);
		full.setMagazine(10);
		WeaponReserve.set(full, WeaponReserve.capacity(full.definition(), full));
		profile.loadout = profile.loadout.equip(1, full);
		helper.assertTrue(ArmoryService.store(player, full.id()).isEmpty(), "full-reserve store accepted");
		GunState fullStored = profile.loadout.armory().find(full.id());
		helper.assertTrue(fullStored.magazine() == 0
						&& WeaponReserve.of(fullStored) == WeaponReserve.capacity(fullStored.definition(), fullStored) + 10,
				"existing rounds survive a capacity drop, with no room for purchases");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void exchangePartAcceptsOnlySearchMarkedItemsAndChecksHeadroom(GameTestHelper helper) {
		ServerPlayer player = prepared(helper);
		PlayerProfile profile = Profiles.get(player);
		AttachmentRules.Entry chosen = null;
		Attachment definition = null;
		ItemStack part = ItemStack.EMPTY;
		for (AttachmentRules.Entry entry : AttachmentRules.entries()) {
			if (entry.techPrice() <= 0) continue;
			Attachment candidate = Attachments.byId(Attachments.original(entry.attachId()));
			if (candidate == null) continue;
			ItemStack stack = AttachmentItems.stackOf(candidate);
			if (stack.isEmpty()) continue;
			chosen = entry;
			definition = candidate;
			part = stack;
			break;
		}
		helper.assertTrue(chosen != null && definition != null, "an exchangeable attachment must exist");
		long value = ArmoryService.partExchangeValue(definition, ArmoryService.partExchangePercent());
		helper.assertTrue(value > 0, "test attachment needs a positive value");

		CompoundTag tag = new CompoundTag();
		tag.putBoolean(ArmoryService.SEARCH_MARKER, true);
		part.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		player.getInventory().setItem(0, part);
		helper.assertTrue(ArmoryService.exchangePart(player, 0, ArmoryService.partExchangePercent()).isEmpty(),
				"search-marked part must exchange");
		helper.assertTrue(profile.tech == value, "research points credited from part");
		helper.assertTrue(player.getInventory().getItem(0).isEmpty(), "one part consumed");

		ItemStack unmarked = AttachmentItems.stackOf(definition);
		player.getInventory().setItem(0, unmarked);
		helper.assertFalse(ArmoryService.exchangePart(player, 0, ArmoryService.partExchangePercent()).isEmpty(),
				"unmarked part must not exchange");
		helper.assertTrue(!unmarked.isEmpty(), "refused exchange must not consume the part");

		part = AttachmentItems.stackOf(definition);
		part.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		player.getInventory().setItem(0, part);
		profile.tech = Long.MAX_VALUE;
		helper.assertFalse(ArmoryService.exchangePart(player, 0, ArmoryService.partExchangePercent()).isEmpty(),
				"full balance must refuse before consuming");
		helper.assertTrue(!part.isEmpty(), "full-balance refusal keeps the part");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void pendingStarterAmmoWaitsForRoomAndSurvivesCodec(GameTestHelper helper) {
		ServerPlayer player = prepared(helper);
		PlayerProfile profile = Profiles.get(player);
		GunState existing = GunState.create(ArmoryService.STARTER_MODEL, GunState.Origin.SEARCH);
		profile.loadout = profile.loadout.equip(0, existing);
		int capacity = WeaponReserve.capacity(player, existing.definition());
		existing.setMagazine(10);
		WeaponReserve.set(existing, capacity);

		helper.assertTrue(ArmoryService.open(player).isEmpty(), "first open accepted");
		helper.assertTrue(profile.loadout.armory().guns().size() == 2,
				"starter smg is added beside the existing one");
		helper.assertTrue(profile.loadout.armory().pendingAmmo() == ArmoryService.starterAmmo(),
				"no room with a full shared reserve plus a loaded magazine");
		helper.assertTrue(WeaponReserve.of(existing) == capacity && existing.magazine() == 10,
				"full reserve and loaded magazine stay untouched");

		WeaponReserve.set(existing, capacity - 20);
		helper.assertTrue(ArmoryService.open(player).isEmpty(), "reopen accepted");
		helper.assertTrue(profile.loadout.armory().pendingAmmo() == ArmoryService.starterAmmo() - 10,
				"only the room above reserve plus loaded magazine is claimed");
		helper.assertTrue(WeaponReserve.of(existing) == capacity - 10,
				"shared same-model reserve receives the claimed rounds");

		JsonElement encoded = Armory.CODEC.encodeStart(JsonOps.INSTANCE,
				profile.loadout.armory()).getOrThrow();
		Armory decoded = Armory.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();
		helper.assertTrue(decoded.pendingAmmo() == ArmoryService.starterAmmo() - 10,
				"pending ammo must persist through the armory codec");
		helper.assertTrue(decoded.guns().size() == 2, "codec keeps both guns");

		int claimedEarlier = ArmoryService.starterAmmo() - profile.loadout.armory().pendingAmmo();
		existing.setMagazine(0);
		WeaponReserve.set(existing, 0);
		helper.assertTrue(ArmoryService.open(player).isEmpty(), "reopen with room accepted");
		helper.assertTrue(profile.loadout.armory().pendingAmmo() == 0,
				"remaining pending ammo claimed once");
		helper.assertTrue(WeaponReserve.of(existing) == ArmoryService.starterAmmo() - claimedEarlier,
				"remaining starter rounds enter the shared reserve");
		helper.assertTrue(ArmoryService.open(player).isEmpty(), "later open accepted");
		helper.assertTrue(WeaponReserve.of(existing) == ArmoryService.starterAmmo() - claimedEarlier
						&& profile.loadout.armory().pendingAmmo() == 0,
				"reopening never duplicates starter ammo");
		helper.succeed();
	}
}
