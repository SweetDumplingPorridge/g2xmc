package dev.g2xmc.gametest;

import java.util.List;
import java.util.UUID;

import dev.g2xmc.attachment.AttachmentMarket;
import dev.g2xmc.attachment.WeaponAttachments;
import dev.g2xmc.combat.AmmoKind;
import dev.g2xmc.combat.AmmoReserve;
import dev.g2xmc.combat.ArmoryService;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.loot.ArmoryFinds;
import dev.g2xmc.player.Economy;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public final class ArmoryGameTest {
	private static List<GunState> guns(ServerPlayer player) {
		return Profiles.get(player).loadout.armory().guns();
	}

	private static GunState byId(ServerPlayer player, UUID id) {
		for (GunState gun : guns(player)) {
			if (gun.id().equals(id)) {
				return gun;
			}
		}
		return GunState.EMPTY;
	}

	@GameTest(maxTicks = 40)
	public void firstOpenGrantsOneEmptySmgWithStarterRounds(GameTestHelper helper) {
		ServerPlayer player = ArmoryServiceGameTest.prepared(helper);
		helper.assertTrue(guns(player).isEmpty(), "a fresh profile starts with an empty armory");
		helper.assertTrue(ArmoryService.open(player).isEmpty(), "first open succeeds");
		List<GunState> after = guns(player);
		helper.assertTrue(after.size() == 1, "first open grants exactly one gun, got " + after.size());
		GunState starter = after.get(0);
		helper.assertTrue("smg".equals(starter.model()) && starter.origin() == GunState.Origin.STARTER,
				"first open grants a STARTER smg");
		helper.assertTrue(starter.magazine() == 0, "an armory gun is stored empty-chambered");
		helper.assertTrue(starter.reserve().count(AmmoKind.DEF) == 35,
				"the starter smg carries 35 standard rounds, got " + starter.reserve());
		helper.assertTrue(Profiles.get(player).loadout.slotOf(starter.id()) < 0,
				"the first gun is not auto-equipped; the player chooses");
		helper.assertTrue(ArmoryService.open(player).isEmpty(), "opening again is a no-op success");
		helper.assertTrue(guns(player).size() == 1, "opening again grants no second gun");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void findingSameModelDoesNotConsumeFirstOpenAndPlayersStayIndependent(GameTestHelper helper) {
		ServerPlayer first = ArmoryServiceGameTest.prepared(helper);
		helper.assertTrue(ArmoryService.search(first, "smg").isEmpty(), "a found smg is stored");
		helper.assertTrue(guns(first).size() == 1 && guns(first).get(0).origin() == GunState.Origin.SEARCH,
				"the found gun has SEARCH origin");
		helper.assertTrue(ArmoryService.open(first).isEmpty(), "first open still succeeds");
		helper.assertTrue(guns(first).size() == 2,
				"finding the same model does not consume the starter grant");
		helper.assertTrue(guns(first).stream().filter(g -> g.origin() == GunState.Origin.STARTER).count() == 1,
				"one starter is added alongside the found gun");
		helper.assertTrue(!ArmoryService.search(first, "camera").isEmpty(),
				"exclusive guns are not searchable");
		helper.assertTrue(!ArmoryService.search(first, "missing").isEmpty(),
				"unknown models are refused");
		ServerPlayer second = ArmoryServiceGameTest.prepared(helper);
		helper.assertTrue(ArmoryService.open(second).isEmpty(), "a second player has its own first open");
		helper.assertTrue(guns(second).size() == 1, "the second player receives its own smg");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void equipMovesReferencesAndStoreReturnsFiniteMagazine(GameTestHelper helper) {
		ServerPlayer player = ArmoryServiceGameTest.prepared(helper);
		helper.assertTrue(ArmoryService.search(player, "smg").isEmpty(), "seed a search smg");
		GunState gun = guns(player).get(0);
		helper.assertTrue(ArmoryService.equip(player, gun.id(), 0).isEmpty(), "equip to main slot 0");
		helper.assertTrue(Profiles.get(player).loadout.slotOf(gun.id()) == 0,
				"the gun is referenced from slot 0");
		helper.assertTrue(!ArmoryService.equip(player, gun.id(), WeaponLoadout.MELEE).isEmpty(),
				"the melee slot rejects guns");
		helper.assertTrue(!ArmoryService.equip(player, gun.id(), WeaponLoadout.SIDEARM).isEmpty(),
				"aya's sidearm whitelist rejects the smg");
		helper.assertTrue(ArmoryService.equip(player, gun.id(), 1).isEmpty(), "moving to slot 1 succeeds");
		helper.assertTrue(Profiles.get(player).loadout.slotOf(gun.id()) == 1,
				"the reference moved to slot 1");
		helper.assertTrue(!Profiles.get(player).loadout.occupied(0), "the old slot is cleared");
		gun.setMagazine(5);
		gun.setReserve(AmmoReserve.EMPTY.withActive(AmmoKind.DEF));
		helper.assertTrue(ArmoryService.store(player, gun.id()).isEmpty(), "store returns the gun");
		helper.assertTrue(Profiles.get(player).loadout.slotOf(gun.id()) < 0,
				"the stored gun is no longer carried");
		helper.assertTrue(gun.magazine() == 0, "store empties the chamber");
		helper.assertTrue(gun.reserve().count(AmmoKind.DEF) == 5,
				"finite magazine rounds return to reserve");
		helper.assertTrue(guns(player).contains(gun), "store keeps the gun in the armory");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void exchangeKeepsOnePerModelAndRejectsEquippedOrAttachedGuns(GameTestHelper helper) {
		ServerPlayer player = ArmoryServiceGameTest.prepared(helper);
		helper.assertTrue(ArmoryService.search(player, "ar").isEmpty(), "seed first ar");
		helper.assertTrue(ArmoryService.search(player, "ar").isEmpty(), "seed second ar");
		UUID firstId = guns(player).get(0).id();
		UUID keptId = guns(player).get(1).id();
		helper.assertTrue(!ArmoryService.exchange(player, firstId, ArmoryFinds.gunPrice() + 1).isEmpty(),
				"a stale price quote must be refused");
		helper.assertTrue(Economy.get(Profiles.get(player), EconomyRules.Currency.TECH) == 0,
				"a refused quote must not pay");
		helper.assertTrue(ArmoryService.exchange(player, firstId, ArmoryFinds.gunPrice()).isEmpty(),
				"a duplicate search gun exchanges");
		helper.assertTrue(Economy.get(Profiles.get(player), EconomyRules.Currency.TECH) == ArmoryFinds.gunPrice(),
				"exchange credits the configured tech price");
		helper.assertTrue(byId(player, firstId).isEmpty() && !byId(player, keptId).isEmpty(),
				"only the exchanged gun is removed");
		helper.assertTrue(!ArmoryService.exchange(player, keptId, ArmoryFinds.gunPrice()).isEmpty(),
				"the last gun of a model must be kept");

		helper.assertTrue(ArmoryService.search(player, "smg").isEmpty(), "seed first smg");
		helper.assertTrue(ArmoryService.search(player, "smg").isEmpty(), "seed second smg");
		List<GunState> smgs = guns(player);
		UUID equippedId = smgs.get(smgs.size() - 2).id();
		UUID attachedId = smgs.get(smgs.size() - 1).id();
		helper.assertTrue(ArmoryService.equip(player, equippedId, 0).isEmpty(), "carry one smg");
		helper.assertTrue(!ArmoryService.exchange(player, equippedId, ArmoryFinds.gunPrice()).isEmpty(),
				"a carried gun cannot be exchanged");
		helper.assertTrue(ArmoryService.store(player, equippedId).isEmpty(), "store it back");

		AttachmentMarket.Offer offer = AttachmentMarket.offers().get(0);
		GunState attached = byId(player, attachedId);
		attached.setAttachments(WeaponAttachments.EMPTY.with(offer.slot(), offer.itemId()));
		helper.assertTrue(!ArmoryService.exchange(player, attachedId, ArmoryFinds.gunPrice()).isEmpty(),
				"a gun with an installed attachment cannot be exchanged");
		attached.setAttachments(WeaponAttachments.EMPTY);
		helper.assertTrue(ArmoryService.exchange(player, attachedId, ArmoryFinds.gunPrice()).isEmpty(),
				"removing the attachment makes the duplicate exchangeable");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void exchangePartOnlyAcceptsMarkedPartsAndPaysFloorPercent(GameTestHelper helper) {
		ServerPlayer player = ArmoryServiceGameTest.prepared(helper);
		player.getInventory().clearContent();
		AttachmentMarket.Offer offer = null;
		for (AttachmentMarket.Offer candidate : AttachmentMarket.offers()) {
			if (candidate.price() >= 10) {
				offer = candidate;
				break;
			}
		}
		helper.assertTrue(offer != null, "a priced attachment offer exists");
		Item item = dev.g2xmc.attachment.AttachmentItems.item(
				dev.g2xmc.attachment.Attachments.byId(offer.itemId()));
		helper.assertTrue(item != null, "the offer item must be registered");
		ItemStack marked = new ItemStack(item, 2);
		CompoundTag tag = new CompoundTag();
		tag.putBoolean("g2xmc_search", true);
		marked.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		player.getInventory().setItem(0, marked);
		player.getInventory().setItem(1, new ItemStack(item));
		PlayerProfile profile = Profiles.get(player);
		long before = profile.tech;
		helper.assertTrue(!ArmoryService.exchangePart(player, 1, ArmoryFinds.partPercent()).isEmpty(),
				"a market part without the search source cannot be exchanged");
		helper.assertTrue(profile.tech == before, "a refused part exchange pays nothing");
		int expected = (int) (offer.price() * ArmoryFinds.partPercent() / 100);
		helper.assertTrue(expected > 0, "the fixture offer must round to a positive payout");
		helper.assertTrue(ArmoryService.exchangePart(player, 0, ArmoryFinds.partPercent()).isEmpty(),
				"a marked found part exchanges");
		helper.assertTrue(profile.tech == before + expected,
				"payout is floor(price * percent / 100)");
		helper.assertTrue(player.getInventory().getItem(0).getCount() == 1,
				"only one part from the stack is consumed");
		helper.assertTrue(!ArmoryService.exchangePart(player, 0, 0).isEmpty(),
				"a zero percent is refused");
		helper.succeed();
	}

	@GameTest(maxTicks = 20)
	public void findsConfigDefaultsAreUsable(GameTestHelper helper) {
		ArmoryFinds.init();
		ArmoryFinds.init();
		helper.assertTrue(Math.abs(ArmoryFinds.config().fieldSiteProbability() - 0.05) < 1e-9,
				"field-site gun probability defaults to 5%");
		helper.assertTrue(ArmoryFinds.gunPrice() == 100, "gun exchange price defaults to 100");
		helper.assertTrue(ArmoryFinds.partPercent() == 10, "part exchange percent defaults to 10");
		List<String> models = ArmoryFinds.searchableModels();
		helper.assertTrue(models.contains("smg") && !models.contains("camera")
						&& !models.contains("revolve"),
				"searchable models are common guns only, got " + models);
		helper.succeed();
	}
}
