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

	@GameTest(maxTicks = 80)
	public void shotgunTransfersOneShellPerStepAndCanFireBetweenSteps(GameTestHelper helper) {
		var p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		Profiles.get(p).active = "res";
		var gun = GunState.create("shotgun");
		gun.setMagazine(0);
		WeaponReserve.set(gun, 5);
		helper.assertTrue(WeaponSlots.assign(p, SLOT, gun), "assign shotgun");
		WeaponSlots.setCombat(p, true);
		try {
			WeaponSwap.equip(p, SLOT);
			var loaded = WeaponSlots.loadout(p).get(SLOT);
			var mc = loaded.definition().mc();
			int step = WeaponActions.reloadTicks(p, mc, AttachmentEffects.resolve(p, loaded.model(), loaded.attachments()));
			helper.assertTrue(WeaponSwap.beginReload(p, SLOT), "start tube reload");
			for (int i = 1; i < step + mc.emptyMagazineCooldownTicks(); i++) WeaponSwap.tick(p);
			helper.assertTrue(loaded.magazine() == 0 && WeaponReserve.of(loaded) == 5, "empty action precedes transfer");
			WeaponSwap.tick(p);
			helper.assertTrue(loaded.magazine() == 1 && WeaponReserve.of(loaded) == 4, "one shell at a time");
			for (int i = 0; i < step; i++) WeaponSwap.tick(p);
			helper.assertTrue(loaded.magazine() == 2 && WeaponReserve.of(loaded) == 3, "no second empty surcharge");
			helper.assertTrue(WeaponSlots.fire(p, SLOT), "interrupt reload by firing");
			for (int i = 0; i < step * 5; i++) WeaponSwap.tick(p);
			helper.assertTrue(loaded.magazine() == 1 && WeaponReserve.of(loaded) == 3, "no stale shell after shot");
			helper.assertTrue(WeaponSwap.beginReload(p, SLOT), "resume");
			for (int i = 0; i < step * 5; i++) WeaponSwap.tick(p);
			helper.assertTrue(loaded.magazine() == 4 && WeaponReserve.of(loaded) == 0
					&& WeaponSwap.canFire(p, SLOT), "stop when reserve runs out");
		} finally {
			WeaponSlots.setCombat(p, false);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void tacticalReloadKeepsOneRoundButShotgunDoesNot(GameTestHelper helper) {
		for (var model : java.util.List.of("light_pistol", "pistol_heavy", "smg", "ar", "rf", "lmg", "shotgun")) {
			var player = helper.makeMockServerPlayerInLevel();
			try {
				player.getAbilities().instabuild = false;
				Profiles.get(player).active = "mmj";
				GunState gun = GunState.create(model);
				int base = gun.definition().mc().magazine();
				int expected = model.equals("shotgun") ? base : base + 1;
				gun.setMagazine(1);
				WeaponReserve.set(gun, base + 3);
				helper.assertTrue(WeaponSlots.assign(player, SLOT, gun), "assign " + model);
				helper.assertTrue(WeaponSlots.reload(player, SLOT), "reload " + model);
				var loaded = Profiles.get(player).loadout.get(SLOT);
				helper.assertTrue(loaded.magazine() == expected, "tactical capacity " + model);
				int reserve = model.equals("pistol_heavy") ? base + 3 : base + 4 - expected;
				helper.assertTrue(WeaponReserve.of(loaded) == reserve, "tactical reserve " + model);
				helper.assertFalse(WeaponSlots.reload(player, SLOT), "no second chambered round");
				helper.assertTrue(WeaponActions.normalizeMagazine(player, loaded, loaded.definition())
						&& loaded.magazine() == expected, "chamber survives normalization");
			} finally {
				player.discard();
			}
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void emptyReloadTakesLongerAndDoesNotCreateAChamberedRound(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		try {
			player.getAbilities().instabuild = false;
			Profiles.get(player).active = "mmj";
			var gun = GunState.create(GUN);
			int base = gun.definition().mc().magazine();
			WeaponReserve.set(gun, base + 2);
			helper.assertTrue(WeaponSlots.assign(player, SLOT, gun), "assign");
			WeaponSlots.setCombat(player, true);
			WeaponSwap.equip(player, SLOT);
			var loaded = Profiles.get(player).loadout.get(SLOT);
			int empty = reloadDuration(player);
			helper.assertTrue(loaded.magazine() == base && WeaponReserve.of(loaded) == 2, "empty reload");
			loaded.setMagazine(base - 1);
			int partial = reloadDuration(player);
			helper.assertTrue(empty > partial && loaded.magazine() == base + 1 && WeaponReserve.of(loaded) == 0,
					"empty must take longer, tactical must use the chamber");
		} finally {
			WeaponSlots.setCombat(player, false);
			player.discard();
		}
		helper.succeed();
	}

	private static int reloadDuration(ServerPlayer player) {
		WeaponSwap.beginReload(player, SLOT);
		int ticks = 0;
		while (!WeaponSwap.canFire(player, SLOT) && ticks < 200) {
			WeaponSwap.tick(player);
			ticks++;
		}
		return ticks;
	}

	@GameTest(maxTicks = 60)
	public void networkReloadRequiresDrawnWeapon(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getAbilities().instabuild = false;
		Profiles.get(player).active = "mmj";
		GunState gun = GunState.create(GUN);
		gun.setMagazine(0);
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
			var selected = Profiles.get(player).loadout.get(SLOT);
			int delay = WeaponActions.reloadTicks(player, selected.definition().mc(),
					AttachmentEffects.resolve(player, selected.model(), selected.attachments()))
					+ selected.definition().mc().emptyMagazineCooldownTicks();
			helper.assertTrue(delay > 1 && WeaponReserve.of(selected) == 2, "no instant transfer");
			WeaponSwap.tick(player);
			WeaponSwap.equip(player, SLOT);
			for (int tick = 0; tick < delay; tick++) WeaponSwap.tick(player);
			helper.assertTrue(WeaponReserve.of(selected) == 2 && selected.magazine() == 0, "stale draw cannot reload");
			CombatNetwork.handle(player, request);
			for (int tick = 1; tick < delay; tick++) {
				WeaponSwap.tick(player);
				CombatNetwork.handle(player, request);
				helper.assertTrue(!WeaponSwap.canFire(player, SLOT) && selected.magazine() == 0, "wait for full reload");
			}
			WeaponSwap.tick(player);
			helper.assertTrue(WeaponReserve.of(selected) == 0 && selected.magazine() == 2, "drawn");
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

		GunState gun = GunState.create(GUN);
		gun.setMagazine(base - 8);
		WeaponReserve.set(gun, 2);
		helper.assertTrue(WeaponSlots.assign(player, SLOT, gun), "assign() rejected a valid gun");
		helper.assertTrue(WeaponSlots.reload(player, SLOT),
				"two rounds in reserve must load, even though eight are missing");

		GunState reloaded = Profiles.get(player).loadout.get(SLOT);
		helper.assertTrue(reloaded.magazine() == base - 6,
				"the magazine must receive exactly the two affordable rounds, got "
						+ reloaded.magazine());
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
		GunState gun = GunState.create(GUN);
		gun.setMagazine(base + 8);
		WeaponReserve.set(gun, 0);
		helper.assertTrue(WeaponSlots.assign(player, SLOT, gun), "assign() rejected a valid gun");
		helper.assertFalse(WeaponSlots.reload(player, SLOT),
				"a clamped, full magazine must not start a reload");

		GunState clamped = Profiles.get(player).loadout.get(SLOT);
		helper.assertTrue(clamped.magazine() == base,
				"the magazine must be clamped to the current capacity, got "
						+ clamped.magazine());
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
		GunState gun = GunState.create(GUN);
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

	@GameTest
	public void higherTalentsRequireAnActiveRankAndRespectCooldowns(GameTestHelper helper) {
		var p = helper.makeMockServerPlayerInLevel();
		var levels = Profiles.get(p).current().talents;
		helper.assertTrue(GunTalents.rounds(p, 2) == 1, "baseline single round");
		levels.put("special_109", 1);
		levels.put("special_014", 1);
		levels.put("support_036", 3);
		levels.put("survival_068", 2);
		levels.put("survival_055", 2);
		helper.assertTrue(GunTalents.rounds(p, 2) == 2 && GunTalents.rounds(p, 1) == 1, "last bullet is never doubled");
		helper.assertTrue(dev.g2xmc.player.BackpackStorage.capacity(p) == 4, "extra 9 need a bag, extra 4 do not");
		dev.g2xmc.talent.TalentActions.ate(p);
		dev.g2xmc.talent.TalentActions.ate(p);
		helper.assertTrue(dev.g2xmc.skill.SkillTimers.remaining(p, "field_meal") == 480, "meal duration stacks");
		helper.assertTrue(dev.g2xmc.talent.TalentActions.intercept(p, DamageKind.RANGED), "initial reactive block");
		dev.g2xmc.skill.SkillTimers.reduce(p, "reactive", 20);
		helper.assertFalse(dev.g2xmc.talent.TalentActions.intercept(p, DamageKind.RANGED), "reactive cooldown");
		helper.succeed();
	}
}
