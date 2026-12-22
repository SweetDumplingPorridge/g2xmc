package dev.g2xmc.combat;

import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Independent regression tests for magazine accounting.
 *
 * <p>Slot 1 is a main weapon slot, so its reserve is finite; slot 2 is the
 * sidearm and would reload from the unlimited reserve, which would not exercise
 * these rules.
 */
public final class WeaponAmmoGameTest {
	private static final String GUN = "light_pistol";
	private static final int SLOT = 1;

	@GameTest(maxTicks = 60)
	public void networkReloadRequiresDrawnWeapon(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getAbilities().instabuild = false;
		Profiles.get(player).active = "mmj";
		ItemStack gun = new ItemStack(G2Items.LIGHT_PISTOL);
		gun.set(G2Components.MAGAZINE, 0);
		WeaponReserve.set(gun, 2);
		helper.assertTrue(WeaponSlots.assign(player, SLOT, gun), "assign fixture");
		var request = new dev.g2xmc.net.CombatActionPayload(dev.g2xmc.net.CombatActionPayload.RELOAD, SLOT);
		CombatNetwork.handle(player, request);
		helper.assertTrue(WeaponReserve.of(Profiles.get(player).loadout.get(SLOT)) == 2, "outside combat");
		WeaponSlots.setCombat(player, true);
		try {
			WeaponSwap.equip(player, SLOT);
			WeaponSlots.holster(player);
			CombatNetwork.handle(player, request);
			helper.assertTrue(WeaponReserve.of(Profiles.get(player).loadout.get(SLOT)) == 2, "holstered");
			WeaponSwap.equip(player, SLOT);
			CombatNetwork.handle(player, request);
			helper.assertTrue(WeaponReserve.of(Profiles.get(player).loadout.get(SLOT)) == 0, "drawn");
		} finally {
			WeaponSlots.setCombat(player, false);
		}
		helper.succeed();
	}

	/** A finite reserve that cannot cover the deficit loads what it has. */
	@GameTest(maxTicks = 60)
	public void partialReloadDrawsWhatTheReserveHas(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		player.getAbilities().instabuild = false;
		Profiles.get(player).active = "mmj";

		WeaponDefinition def = GameplayData.weapon(GUN);
		int base = def.mc().magazine();
		helper.assertTrue(base >= 8, "the light pistol magazine must hold at least 8 rounds, got " + base);

		ItemStack gun = new ItemStack(G2Items.LIGHT_PISTOL);
		gun.set(G2Components.MAGAZINE, base - 8);
		WeaponReserve.set(gun, 2);
		helper.assertTrue(WeaponSlots.assign(player, SLOT, gun), "assign() rejected a valid gun");
		helper.assertTrue(WeaponSlots.reload(player, SLOT),
				"two rounds in reserve must load, even though eight are missing");

		ItemStack reloaded = Profiles.get(player).loadout.get(SLOT);
		helper.assertTrue(reloaded.getOrDefault(G2Components.MAGAZINE, -1) == base - 6,
				"the magazine must receive exactly the two affordable rounds, got "
						+ reloaded.getOrDefault(G2Components.MAGAZINE, -1));
		helper.assertTrue(WeaponReserve.of(reloaded) == 0,
				"the reserve must be emptied by the partial reload, got " + WeaponReserve.of(reloaded));
		helper.succeed();
	}

	/** Removing a capacity bonus clamps the magazine; the surplus returns to reserve. */
	@GameTest(maxTicks = 60)
	public void overCapacityMagazineIsClampedAndReturnedToReserve(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		player.getAbilities().instabuild = false;
		Profiles.get(player).active = "mmj";

		WeaponDefinition def = GameplayData.weapon(GUN);
		int base = def.mc().magazine();

		// Loaded with the +8 magazine from attach:22, then the part is gone.
		ItemStack gun = new ItemStack(G2Items.LIGHT_PISTOL);
		gun.set(G2Components.MAGAZINE, base + 8);
		WeaponReserve.set(gun, 0);
		helper.assertTrue(WeaponSlots.assign(player, SLOT, gun), "assign() rejected a valid gun");
		helper.assertFalse(WeaponSlots.reload(player, SLOT),
				"a clamped, full magazine must not start a reload");

		ItemStack clamped = Profiles.get(player).loadout.get(SLOT);
		helper.assertTrue(clamped.getOrDefault(G2Components.MAGAZINE, -1) == base,
				"the magazine must be clamped to the current capacity, got "
						+ clamped.getOrDefault(G2Components.MAGAZINE, -1));
		helper.assertTrue(WeaponReserve.of(clamped) == 8,
				"the eight surplus rounds must return to the reserve, got " + WeaponReserve.of(clamped));
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void yukReserveScalesWithLevelWithoutMintingRounds(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		var profile = Profiles.get(player);
		profile.active = "yuk";
		profile.current().level = 10;
		var gun = new ItemStack(G2Items.LIGHT_PISTOL);
		WeaponReserve.set(gun, 7);
		var def = GameplayData.weapon(GUN);
		int base = WeaponReserve.capacity(def, gun);
		helper.assertTrue(WeaponReserve.capacity(player, def, gun) == Math.round(base * 1.10),
				"Yuk gains one percent reserve capacity per level");
		profile.active = "mmj";
		helper.assertTrue(WeaponReserve.capacity(player, def, gun) == base && WeaponReserve.of(gun) == 7,
				"switching must restore base capacity and preserve actual rounds");
		helper.succeed();
	}
}
