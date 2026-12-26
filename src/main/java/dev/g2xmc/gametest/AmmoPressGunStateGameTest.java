package dev.g2xmc.gametest;

import dev.g2xmc.block.AmmoPressBlock;
import dev.g2xmc.combat.AmmoKind;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.combat.WeaponReserve;
import dev.g2xmc.data.AmmoPressRules;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Ammo press interactions on carried GunState instances. */
public final class AmmoPressGunStateGameTest {
	private static void click(GameTestHelper helper, ServerPlayer player, ItemStack main, ItemStack offhand) {
		player.setItemSlot(EquipmentSlot.MAINHAND, main);
		player.setItemSlot(EquipmentSlot.OFFHAND, offhand);
		BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
		player.setPos(pos.getX() + 1.5, pos.getY(), pos.getZ() + 0.5);
		try (var fixture = CampFacilityFixture.press(helper)) {
			G2Blocks.AMMO_PRESS.defaultBlockState().useItemOn(main, helper.getLevel(), player,
					InteractionHand.MAIN_HAND, hit);
			if (player.containerMenu instanceof dev.g2xmc.block.AmmoMenu menu) {
				int slot = AmmoPressBlock.targetSlot(player);
				menu.clickMenuButton(player, slot * 4);
				player.closeContainer();
			}
		}
	}

	@GameTest(maxTicks = 40)
	public void unlimitedSidearmDoesNotConsumeMaterial(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		var profile = Profiles.get(p);
		profile.scrap = 100;
		profile.loadout = dev.g2xmc.combat.WeaponLoadout.empty().with(2, GunState.create("light_pistol"));
		var gun = profile.loadout.get(2);
		click(helper, p, ItemStack.EMPTY, ItemStack.EMPTY);
		helper.assertFalse(AmmoPressBlock.press(p, gun, gun.definition()), "direct press must check sidearm status");
		helper.assertFalse(AmmoPressBlock.cast(p, gun, false), "unlimited sidearm cannot cast reserve");
		helper.assertTrue(profile.scrap == 100 && WeaponReserve.of(gun) == 0, "no spend or hidden reserve");
		helper.succeed();
	}

	private static int countRounds(ServerPlayer player, Item item) {
		int total = 0;
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			ItemStack stack = player.getInventory().getItem(i);
			if (!stack.isEmpty() && stack.is(item)) {
				total += stack.getCount();
			}
		}
		return total;
	}

	@GameTest(maxTicks = 40)
	public void ammoPressTargetsSelectedCarriedGunForOrdinaryPlayer(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		PlayerProfile profile = Profiles.get(player);
		profile.scrap = 9;
		profile.loadout = dev.g2xmc.combat.WeaponLoadout.empty();
		profile.loadout = profile.loadout
				.with(0, GunState.create("light_pistol"))
				.with(1, GunState.create("ar"));
		AmmoPressBlock.clearTarget(player);

		player.setShiftKeyDown(false);
		click(helper, player, new ItemStack(Items.PAPER), ItemStack.EMPTY);
		helper.assertTrue(AmmoPressBlock.targetSlot(player) == 1,
				"single paper must cycle the selected carried slot to slot 1");

		click(helper, player, ItemStack.EMPTY, ItemStack.EMPTY);
		int batch = GameplayData.economyRules().press().rounds();
		helper.assertTrue(WeaponReserve.of(profile.loadout.get(1)) == batch,
				"the selected slot 1 must receive the pressed batch");
		helper.assertTrue(WeaponReserve.of(profile.loadout.get(0)) == 0,
				"the unselected slot must stay untouched");
		helper.assertTrue(profile.scrap == 9 - GameplayData.economyRules().press().scrapCost(),
				"the ordinary press must charge scrap points");

		click(helper, player, new ItemStack(Items.PAPER), ItemStack.EMPTY);
		helper.assertTrue(AmmoPressBlock.targetSlot(player) == 0,
				"cycling again must wrap back to slot 0");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void ammoPressUnloadsSelectedGunWithSneak(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		PlayerProfile profile = Profiles.get(player);
		profile.scrap = 0;
		GunState gun = GunState.create("light_pistol");
		WeaponReserve.set(gun, 100);
		profile.loadout = profile.loadout.with(0, gun);
		AmmoPressBlock.clearTarget(player);

		player.setShiftKeyDown(true);
		try {
			click(helper, player, ItemStack.EMPTY, ItemStack.EMPTY);
		} finally {
			player.setShiftKeyDown(false);
		}
		helper.assertTrue(profile.scrap == 49,
				"sneaking must unload 100 rounds into 49 material, was " + profile.scrap);
		helper.assertTrue(WeaponReserve.of(profile.loadout.get(0)) == 0,
				"the selected gun reserve must be emptied");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void ammoPressUpgradeIsOpenToOrdinaryPlayers(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		PlayerProfile profile = Profiles.get(player);
		profile.tech = (long) AmmoPressRules.CAP * AmmoPressRules.TECH;
		profile.pressLevel = 0;
		ItemStack paper = new ItemStack(Items.PAPER);
		for (int i = 0; i < AmmoPressRules.CAP; i++) {
			click(helper, player, paper.copy(), paper.copy());
		}
		helper.assertTrue(profile.pressLevel == AmmoPressRules.CAP && profile.tech == 0,
				"an ordinary player must be able to buy every press level");
		click(helper, player, paper.copy(), paper.copy());
		helper.assertTrue(profile.pressLevel == AmmoPressRules.CAP && profile.tech == 0,
				"a full press must refuse further upgrades");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void ammoPressKeepsAmmoSwitchAndPhysicalRounds(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		player.setShiftKeyDown(false);
		PlayerProfile profile = Profiles.get(player);
		GunState gun = GunState.create("ar");
		gun.setMagazine(0);
		helper.assertTrue(WeaponReserve.select(gun, AmmoKind.AP), "AP compatible");
		profile.loadout = profile.loadout.with(0, gun);
		AmmoPressBlock.clearTarget(player);

		click(helper, player, ItemStack.EMPTY, new ItemStack(Items.PAPER));
		GunState switched = profile.loadout.get(0);
		helper.assertFalse(WeaponReserve.active(switched) == AmmoKind.AP,
				"offhand paper must cycle the active ammo kind");

		helper.assertTrue(WeaponReserve.select(switched, AmmoKind.AP), "AP still compatible");
		profile.loadout = profile.loadout.with(0, switched);
		click(helper, player, ItemStack.EMPTY, new ItemStack(G2Items.ROUNDS.get(AmmoKind.AP), 2));
		GunState loaded = profile.loadout.get(0);
		helper.assertTrue(WeaponReserve.active(loaded) == AmmoKind.AP && WeaponReserve.of(loaded) == 1,
				"a matching physical round must add exactly one round");
		helper.assertTrue(player.getOffhandItem().getCount() == 1,
				"the inserted round must be consumed from the offhand stack");

		click(helper, player, ItemStack.EMPTY, new ItemStack(G2Items.ROUNDS.get(AmmoKind.DEF), 1));
		GunState mismatched = profile.loadout.get(0);
		helper.assertTrue(WeaponReserve.of(mismatched) == 1 && player.getOffhandItem().getCount() == 1,
				"a mismatched round must not be added or consumed");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void ammoPressCastsLooseRoundsAndMaterialForOrdinaryPlayer(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		player.setShiftKeyDown(false);
		PlayerProfile profile = Profiles.get(player);
		GunState gun = GunState.create("ar");
		gun.setMagazine(0);
		helper.assertTrue(WeaponReserve.select(gun, AmmoKind.AP), "AP compatible");
		profile.loadout = profile.loadout.with(0, gun);
		AmmoPressBlock.clearTarget(player);

		int batch = GameplayData.economyRules().press().rounds();
		int cost = AmmoPressRules.cost("ar", AmmoKind.AP, batch, profile.pressLevel);
		profile.scrap = cost;
		click(helper, player, ItemStack.EMPTY, new ItemStack(Items.STICK));
		helper.assertTrue(profile.scrap == 0, "loose casting must charge the conversion cost");
		helper.assertTrue(countRounds(player, G2Items.ROUNDS.get(AmmoKind.AP)) == batch,
				"a stick must produce physical loose rounds");

		profile.scrap = cost;
		click(helper, player, ItemStack.EMPTY, new ItemStack(G2Items.AMMO_SCRAP));
		GunState cast = profile.loadout.get(0);
		helper.assertTrue(profile.scrap == 0 && WeaponReserve.of(cast) == batch,
				"ammo material must cast into the selected gun reserve");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void ammoPressRecyclesAndRefusesCombat(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		player.setShiftKeyDown(false);
		PlayerProfile profile = Profiles.get(player);
		profile.scrap = 0;
		ItemStack scavenged = new ItemStack(G2Items.AMMO_RECYCLABLE, 3);
		click(helper, player, scavenged, ItemStack.EMPTY);
		long perItem = GameplayData.economyRules().recycle().scrapPerItem();
		helper.assertTrue(profile.scrap == 3 * perItem && scavenged.isEmpty(),
				"the press must still recycle scavenged ammo for ordinary players");

		profile.loadout = profile.loadout.with(0, GunState.create("light_pistol"));
		AmmoPressBlock.clearTarget(player);
		profile.scrap = 3;
		CombatState.set(player.getUUID(), true);
		try {
			click(helper, player, ItemStack.EMPTY, ItemStack.EMPTY);
		} finally {
			CombatState.set(player.getUUID(), false);
		}
		helper.assertTrue(profile.scrap == 3
						&& WeaponReserve.of(profile.loadout.get(0)) == 0,
				"the press must be refused while in combat mode without spending anything");
		helper.succeed();
	}
}
