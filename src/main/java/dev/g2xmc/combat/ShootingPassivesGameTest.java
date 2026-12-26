package dev.g2xmc.combat;

import dev.g2xmc.attachment.AttachmentSlot;
import dev.g2xmc.attachment.Attachments;
import dev.g2xmc.attachment.WeaponAttachments;
import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.equipment.GearAwareness;
import dev.g2xmc.player.EffectiveStats;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import dev.g2xmc.stats.StatChannel;
import dev.g2xmc.stats.StatMath;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Regression coverage for pass-shoot character passives. */
public final class ShootingPassivesGameTest {
	private static final double EPS = 1e-9;

	private static ServerPlayer fresh(GameTestHelper helper, String character) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		player.getAbilities().instabuild = false;
		Profiles.get(player).active = character;
		cleanup(player);
		return player;
	}

	private static void cleanup(ServerPlayer player) {
		if (CombatState.isActive(player.getUUID())) {
			WeaponSlots.setCombat(player, false);
		}
		CombatState.clear(player.getUUID());
		FireRateGate.clear(player.getUUID());
		WeaponSwap.clear(player.getUUID());
		AimState.clear(player);
		Recoil.clear(player.getUUID());
		dev.g2xmc.skill.AyaKit.clear(player);
		dev.g2xmc.skill.YukKit.clear(player);
		dev.g2xmc.skill.NueKit.clear(player);
		dev.g2xmc.skill.TenKit.clear(player);
	}

	private static GunState slot(ServerPlayer player, int slot) {
		return Profiles.get(player).loadout.get(slot);
	}

	@GameTest(maxTicks = 40)
	public void resPassivesScaleMagazineReloadAndSwap(GameTestHelper helper) {
		ServerPlayer player = fresh(helper, "aya");
		try {
			WeaponDefinition def = GameplayData.weapon("light_pistol");
			int baseMagazine = def.mc().magazine();
			int baselineMagazine = AttachmentEffects.NONE.magazineCapacity(player, baseMagazine);
			int baselineReload = WeaponActions.reloadTicks(player, def.mc(), AttachmentEffects.NONE);

			Profiles.get(player).active = "res";
			int expectedMagazine = Math.max(1,
					(int)Math.round(baselineMagazine * (1.0 + ShootingPassives.RES_SPEED_BONUS)));
			helper.assertTrue(AttachmentEffects.NONE.magazineCapacity(player, baseMagazine) == expectedMagazine,
					"res magazine capacity must be +15%, got "
							+ AttachmentEffects.NONE.magazineCapacity(player, baseMagazine));
			int resReload = WeaponActions.reloadTicks(player, def.mc(), AttachmentEffects.NONE);
			int expectedReload = baselineReload <= 0 ? 0
					: (int)Math.max(1, Math.round(baselineReload / (1.0 + ShootingPassives.RES_SPEED_BONUS)));
			helper.assertTrue(resReload == expectedReload,
					"res reload time must scale by +15% speed, expected " + expectedReload + ", got " + resReload);

			double swapPercent = StatMath.channel(
					EffectiveStats.of(player, Profiles.get(player).current()), StatChannel.SWAP_SPEED_PERCENT);
			int expectedSwap = WeaponSwap.swapTicks(swapPercent + ShootingPassives.RES_SPEED_BONUS,
					player.getCurrentItemAttackStrengthDelay(), false);
			helper.assertTrue(WeaponSwap.swapTicks(player, 0, 1) == expectedSwap,
					"res swap ticks must include +15% speed, expected " + expectedSwap);
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void resAimScalesSpreadAndRecoilAndTenCannotAds(GameTestHelper helper) {
		ServerPlayer player = fresh(helper, "res");
		try {
			WeaponSlots.setCombat(player, true);
			player.setDeltaMovement(1.0, 0.0, 0.0);
			helper.assertTrue(AimState.setAiming(player, 0, true), "res should start ADS");
			int raise = ServerConfig.current().combat().aim().raiseTicks();
			for (int i = 0; i < raise; i++) {
				AimState.tick(player);
			}
			WeaponDefinition.Mc mc = GameplayData.weapon("light_pistol").mc();
			double expectedSpread = AimState.spread(mc.spreadDegrees(),
					mc.spreadAdsDegrees() * ShootingPassives.RES_ADS_SCALE, 1.0, false);
			helper.assertTrue(Math.abs(AimState.spread(player, 0, mc) - expectedSpread) < EPS,
					"res ADS spread must be -15%, expected " + expectedSpread);
			helper.assertTrue(Math.abs(ShootingPassives.recoilScale(player, true) - 0.85) < EPS,
					"res ADS recoil must be -15%");
			helper.assertTrue(Math.abs(ShootingPassives.recoilScale(player, false) - 1.0) < EPS,
					"hip recoil must not be reduced by res");
			AimState.clear(player);

			Profiles.get(player).active = "ten";
			helper.assertFalse(AimState.setAiming(player, 0, true), "ten must never enter ADS");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void tenRevolverAutoRefillsAndRejectsManualReload(GameTestHelper helper) {
		ServerPlayer player = fresh(helper, "ten");
		try {
			WeaponDefinition def = GameplayData.weapon("revolve");
			GunState revolver = GunState.create("revolve");
			revolver.setMagazine(0);
			Profiles.get(player).loadout = Profiles.get(player).loadout.with(WeaponLoadout.SIDEARM, revolver);
			WeaponSlots.setCombat(player, true);
			helper.assertFalse(WeaponSlots.reload(player, WeaponLoadout.SIDEARM),
					"ten's revolve must not reload manually");
			helper.assertTrue(slot(player, WeaponLoadout.SIDEARM).magazine() == 0,
					"refused manual reload must not fill the magazine");

			int interval = ShootingPassives.tenRefillIntervalTicks(player);
			for (int i = 0; i < interval - 1; i++) {
				dev.g2xmc.skill.TenKit.tick(player);
			}
			helper.assertTrue(slot(player, WeaponLoadout.SIDEARM).magazine() == 0,
					"revolve must not refill before its interval");
			dev.g2xmc.skill.TenKit.tick(player);
			helper.assertTrue(slot(player, WeaponLoadout.SIDEARM).magazine() == 1,
					"revolve must gain one round on its interval");

			int capacity = AttachmentEffects.resolve(player, def.id(), WeaponAttachments.EMPTY)
					.magazineCapacity(player, def.mc().magazine());
			WeaponLoadout loadout = Profiles.get(player).loadout;
			GunState full = loadout.get(WeaponLoadout.SIDEARM).copy();
			full.setMagazine(capacity);
			Profiles.get(player).loadout = loadout.with(WeaponLoadout.SIDEARM, full);
			dev.g2xmc.skill.TenKit.clear(player);
			for (int i = 0; i < interval * 2; i++) {
				dev.g2xmc.skill.TenKit.tick(player);
			}
			helper.assertTrue(slot(player, WeaponLoadout.SIDEARM).magazine() == capacity,
					"auto refill must stop at magazine capacity");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void tenRightClickDrawsSidearmWithoutChangingMainAmmo(GameTestHelper helper) {
		ServerPlayer player = fresh(helper, "ten");
		try {
			WeaponDefinition def = GameplayData.weapon("light_pistol");
			GunState main = GunState.create("light_pistol");
			main.setMagazine(def.mc().magazine());
			WeaponReserve.set(main, 7);
			helper.assertTrue(WeaponSlots.assign(player, 0, main), "ten must carry a main gun");
			GunState revolver = GunState.create("revolve");
			revolver.setMagazine(GameplayData.weapon("revolve").mc().magazine());
			Profiles.get(player).loadout = Profiles.get(player).loadout.with(WeaponLoadout.SIDEARM, revolver);
			WeaponSlots.setCombat(player, true);
			WeaponSwap.equip(player, 0);
			int mainMagazine = slot(player, 0).magazine();
			int mainReserve = WeaponReserve.of(slot(player, 0));

			helper.assertTrue(WeaponSlots.aim(player, true), "ten right click must select the sidearm");
			helper.assertTrue(WeaponSwap.activeSlot(player) == WeaponLoadout.SIDEARM,
					"ten right click must make sidearm active");
			helper.assertFalse(AimState.isAiming(player, WeaponLoadout.SIDEARM),
					"ten sidearm must not enter ADS");
			helper.assertFalse(WeaponSlots.aim(player, true), "repeated right click on sidearm is a no-op");
			helper.assertFalse(WeaponSlots.fire(player, WeaponLoadout.SIDEARM), "must finish drawing first");
			for (int i = 0; i < 20 && WeaponSwap.remainingTicks(player) > 0; i++) WeaponSwap.tick(player);
			int rounds = slot(player, WeaponLoadout.SIDEARM).magazine();
			helper.assertTrue(WeaponSlots.fire(player, WeaponLoadout.SIDEARM), "revolver must fire after draw");
			helper.assertTrue(slot(player, WeaponLoadout.SIDEARM).magazine()
					== rounds - 1, "ordinary revolver shot consumes one bullet");
			player.setDeltaMovement(1.0, 0.0, 0.0);
			var mc = GameplayData.weapon("revolve").mc();
			helper.assertTrue(Math.abs(AimState.spread(player, WeaponLoadout.SIDEARM, mc)
					- mc.spreadDegrees() * 0.5) < EPS, "movement reduction applies without ADS");
			helper.assertTrue(WeaponSlots.select(player, 0), "select the main gun again");
			helper.assertTrue(WeaponSlots.aim(player, true), "right click switches back to sidearm");
			GunState mainAfter = slot(player, 0);
			helper.assertTrue(mainAfter.magazine() == mainMagazine
							&& WeaponReserve.of(mainAfter) == mainReserve,
					"switching repeatedly must not change the main gun's magazine or reserve");

			double expectedCrit = ShootingPassives.tenAlone(player) ? ShootingPassives.TEN_ALONE_CRIT_BONUS : 0.0;
			helper.assertTrue(Math.abs(ShootingPassives.critChanceBonus(player, false) - expectedCrit) < EPS,
					"ten alone crit bonus must match TenKit.alone");
			double baseCrit = StatMath.channel(EffectiveStats.of(player, Profiles.get(player).current()),
					StatChannel.GUN_CRIT_CHANCE_PERCENT);
			helper.assertTrue(Math.abs(CriticalHit.critChance(player, false)
					- Math.min(GameplayData.statCaps().critChance(), baseCrit + expectedCrit)) < EPS,
					"CriticalHit must include ten's alone crit bonus");
			helper.assertTrue(Math.abs(ShootingPassives.movementSpreadScale(player) - 0.5) < EPS,
					"ten must halve the movement spread penalty");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void nueCritDamageNoiseAndSuppressorHandling(GameTestHelper helper) {
		ServerPlayer player = fresh(helper, "nue");
		try {
			helper.assertTrue(Math.abs(ShootingPassives.critDamageBonus(player, WeaponAttachments.EMPTY) - 0.20) < EPS,
					"nue base crit damage bonus must be +20%");
			WeaponAttachments scoped = WeaponAttachments.EMPTY
					.with(AttachmentSlot.OPTIC, Attachments.SCOPE.id());
			helper.assertTrue(Math.abs(ShootingPassives.critDamageBonus(player, scoped) - 0.30) < EPS,
					"nue scope crit damage bonus must add +10%");
			helper.assertTrue(Math.abs(GearAwareness.noiseFactor(player) - 0.90) < EPS,
					"nue action noise must be -10%");
			helper.assertTrue(Math.abs(GearAwareness.visionFactor(player) - 0.60) < EPS,
					"nue concealment must be +40%");

			Identifier suppressor = Attachments.original(51);
			WeaponAttachments suppressed = WeaponAttachments.EMPTY.with(AttachmentSlot.MUZZLE, suppressor);
			AttachmentEffects nue = AttachmentEffects.resolve(player, "smg", suppressed);
			helper.assertTrue(nue.damageScale() == 1.0 && nue.rangeScale() == 1.0,
					"nue suppressor must keep damage and range unchanged, got damage "
							+ nue.damageScale() + " range " + nue.rangeScale());

			Profiles.get(player).active = "aya";
			AttachmentEffects baseline = AttachmentEffects.resolve(player, "smg", suppressed);
			helper.assertTrue(Math.abs(baseline.damageScale() - (1.0 - 0.05f)) < EPS
							&& Math.abs(baseline.rangeScale() - (1.0 - 0.10f)) < EPS,
					"other characters must still pay the suppressor penalties, got damage "
							+ baseline.damageScale() + " range " + baseline.rangeScale());
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void yukBracedBonusesCapAtThirtyPercent(GameTestHelper helper) {
		helper.assertTrue(Math.abs(ShootingPassives.yukRangeScale(false) - 1.0) < EPS
				&& Math.abs(ShootingPassives.yukRangeScale(true) - 1.10) < EPS,
				"yuk braced range bonus must be +10%");
		helper.assertTrue(Math.abs(ShootingPassives.yukRecoilScale(false) - 1.0) < EPS
				&& Math.abs(ShootingPassives.yukRecoilScale(true) - 0.90) < EPS,
				"yuk braced recoil reduction must be -10%");
		helper.assertTrue(Math.abs(ShootingPassives.yukFireRateScale(true, 0.30) - 1.30) < EPS
				&& Math.abs(ShootingPassives.yukFireRateScale(true, 0.80) - 1.30) < EPS,
				"yuk fire-rate stacking must cap at +30%");
		helper.assertTrue(Math.abs(ShootingPassives.yukReloadTimeScale(true, 0.30) - 1.0 / 1.50) < EPS,
				"yuk braced reload must be +20% plus capped still bonus");
		helper.assertTrue(Math.abs(ShootingPassives.yukReloadTimeScale(false, 0.30) - 1.0) < EPS,
				"unbraced reload gets no bonus");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void ayaCameraOrdinaryAttackEntryFiresSidearm(GameTestHelper helper) {
		ServerPlayer player = fresh(helper, "aya");
		try {
			WeaponDefinition def = GameplayData.weapon("camera");
			GunState camera = GunState.create("camera");
			camera.setMagazine(def.mc().magazine());
			WeaponReserve.set(camera, 0);
			Profiles.get(player).loadout = Profiles.get(player).loadout.with(WeaponLoadout.SIDEARM, camera);
			WeaponSlots.setCombat(player, true);
			WeaponSwap.equip(player, WeaponLoadout.SIDEARM);
			helper.assertTrue(WeaponSlots.fire(player, WeaponLoadout.SIDEARM),
					"aya camera ordinary attack must fire through the sidearm entry");
			helper.assertTrue(slot(player, WeaponLoadout.SIDEARM).magazine()
							== def.mc().magazine() - 1,
					"camera ordinary attack must consume exactly one round");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void replacementShotsRespectCadenceAndPreserveBothStacks(GameTestHelper helper) {
		for (String character : java.util.List.of("ten", "yuk")) {
			ServerPlayer player = fresh(helper, character);
			try {
				boolean ten = character.equals("ten");
				int active = ten ? WeaponLoadout.SIDEARM : 0;
				GunState main = GunState.create("ar");
				GunState sidearm = GunState.create(ten ? "revolve" : "light_pistol");
				main.setMagazine(0);
				WeaponReserve.set(main, 19);
				sidearm.setMagazine(0);
				Profiles.get(player).loadout = WeaponLoadout.empty().with(0, main.copy())
						.with(WeaponLoadout.SIDEARM, sidearm.copy());
				WeaponSlots.setCombat(player, true);
				WeaponSwap.equip(player, active);
				GunState mainBefore = slot(player, 0).copy();
				GunState sidearmBefore = slot(player, WeaponLoadout.SIDEARM).copy();
				helper.assertTrue(ten ? dev.g2xmc.skill.TenKit.cast(player, true)
						: dev.g2xmc.skill.YukKit.cast(player, true), "ultimate must start for " + character);
				helper.assertTrue(WeaponSlots.fire(player, active), "must fire on empty for " + character);
				helper.assertFalse(WeaponSlots.fire(player, active), "same tick must be denied for " + character);
				GunState mainAfter = slot(player, 0);
				GunState sidearmAfter = slot(player, WeaponLoadout.SIDEARM);
				helper.assertTrue(mainAfter.model().equals(mainBefore.model())
								&& mainAfter.magazine() == mainBefore.magazine()
								&& mainAfter.reserve().equals(mainBefore.reserve())
								&& mainAfter.attachments().equals(mainBefore.attachments())
								&& sidearmAfter.model().equals(sidearmBefore.model())
								&& sidearmAfter.magazine() == sidearmBefore.magazine()
								&& sidearmAfter.reserve().equals(sidearmBefore.reserve())
								&& sidearmAfter.attachments().equals(sidearmBefore.attachments()),
						"replacement shots must preserve both weapons for " + character);
			} finally {
				cleanup(player);
			}
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void nueFirstStrikeSurvivesAnImmuneTarget(GameTestHelper helper) {
		ServerPlayer player = fresh(helper, "nue");
		try {
			var target = helper.spawn(net.minecraft.world.entity.EntityTypes.ZOMBIE, 2, 2, 6);
			player.setPos(target.getX(), target.getY(), target.getZ() - 4.0);
			player.setYRot(0.0f);
			player.setYHeadRot(0.0f);
			player.setXRot(0.0f);
			helper.assertTrue(dev.g2xmc.skill.NueKit.cast(player, false), "Q must start");
			target.setInvulnerable(true);
			Hitscan.fire(player, 3.0f, 8.0, 0.0, 0.0, 0.0);
			helper.assertTrue(ShootingPassives.firstAttackCrit(player), "rejected damage cannot spend Q");
			target.setInvulnerable(false);
			Hitscan.fire(player, 3.0f, 8.0, 0.0, 0.0, 0.0);
			helper.assertTrue(target.getHealth() < target.getMaxHealth() && !ShootingPassives.firstAttackCrit(player),
					"the first landed shot must consume Q exactly once");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void forcedSwitchDropsAimAndDownedTenCanStillDrawTheRevolver(GameTestHelper helper) {
		ServerPlayer player = fresh(helper, "mmj");
		try {
			helper.assertTrue(WeaponSlots.assign(player, 0, GunState.create("light_pistol")), "main gun");
			WeaponSlots.setCombat(player, true);
			WeaponSwap.equip(player, 0);
			helper.assertTrue(WeaponSlots.aim(player, true) && AimState.isAiming(player), "raised sights");
			helper.assertTrue(dev.g2xmc.character.CharacterSwitch.switchTo(player, "ten", true)
					== dev.g2xmc.character.CharacterSwitch.Result.SWITCHED, "admin switch to Ten");
			helper.assertFalse(AimState.isAiming(player), "forced switch must drop the previous character's ADS");
			helper.assertTrue(WeaponSwap.activeSlot(player) == WeaponLoadout.SIDEARM,
					"Ten starts with her own sidearm selected");
			helper.assertTrue(WeaponSlots.assign(player, 0, GunState.create("ar")), "Ten's own main gun");
			WeaponSwap.equip(player, 0);
			helper.assertTrue(WeaponSwap.activeSlot(player) == 0, "main weapon stays selected");
			helper.assertTrue(Downed.enter(player), "downed");
			CombatNetwork.handle(player, new dev.g2xmc.net.CombatActionPayload(
					dev.g2xmc.net.CombatActionPayload.AIM, 1));
			helper.assertTrue(WeaponSwap.activeSlot(player) == WeaponLoadout.SIDEARM,
					"Ten's right click selects her sidearm even when downed");
			helper.assertFalse(AimState.isAiming(player), "no downed ADS");
		} finally {
			Downed.clear(player.getUUID());
			Downed.unrestrict(player);
			cleanup(player);
		}
		helper.succeed();
	}
}
