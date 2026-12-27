package dev.g2xmc.skill;

import dev.g2xmc.combat.CombatResources;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.block.Blocks;

public final class YukKitGameTest {

	private static void prepare(ServerPlayer player) {
		Profiles.set(player, new PlayerProfile());
		Profiles.get(player).active = "yuk";
		CombatResources.refill(player, true);
		YukKit.clear(player);
	}

	private static void faceZ(ServerPlayer player, double x, double y, double z) {
		player.setPos(x, y, z);
		player.setYRot(0.0f);
		player.setYHeadRot(0.0f);
		player.setXRot(0.0f);
	}

	private static void stopVanillaRegen(ServerPlayer player) {
		player.getFoodData().setFoodLevel(0);
		player.getFoodData().setSaturation(0.0f);
	}

	@GameTest(maxTicks = 40)
	public void laserCostUsesTheCharacterStaminaModifiers(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		try {
			prepare(player);
			var state = Profiles.get(player).current();
			state.stats.clear();
			double before = CombatResources.stamina(player);
			helper.assertTrue(YukKit.cast(player, false), "base charge");
			double base = before - CombatResources.stamina(player);
			YukKit.clear(player);
			state.level = 100;
			state.stats.put("str", 40);
			CombatResources.refill(player, true);
			before = CombatResources.stamina(player);
			helper.assertTrue(YukKit.cast(player, false), "charge with strength");
			double reduced = before - CombatResources.stamina(player);
			helper.assertTrue(reduced > 0 && reduced < base, "strength reduces the actual stamina taken by Q");
		} finally {
			YukKit.clear(player);
			CombatResources.clear(player.getUUID());
			player.discard();
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void laserPulsesPierceFrontAndReleaseStops(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		prepare(player);
		Zombie sentinel = helper.spawn(EntityTypes.ZOMBIE, 4, 2, 5);
		faceZ(player, sentinel.getX(), sentinel.getY(), sentinel.getZ() - 2.0);
		double initial = sentinel.getHealth();
		double staminaBefore = CombatResources.stamina(player);

		helper.assertTrue(YukKit.cast(player, false), "Q must start");
		helper.assertTrue(YukKit.laser(player), "Q must be active");
		helper.assertTrue(YukKit.restricted(player), "Q must root while charging");
		helper.assertTrue(sentinel.getHealth() == initial, "no damage on Q press");
		sentinel.discard();
		double x = player.getX();
		player.setPos(x + .2, player.getY(), player.getZ());
		YukKit.tick(player);
		helper.assertTrue(Math.abs(player.getX() - x) < .001, "server must prevent walking during Q");
		helper.runAfterDelay(11, () -> {
			// Spawn the three targets at the actual pulse. The void template has no
			// floor or roof to shield idle zombies from falling or daytime fire.
			Zombie near = helper.spawn(EntityTypes.ZOMBIE, 4, 2, 5);
			Zombie far = helper.spawn(EntityTypes.ZOMBIE, 4, 2, 7);
			Zombie behind = helper.spawn(EntityTypes.ZOMBIE, 4, 2, 1);
			double nearBefore = near.getHealth();
			double farBefore = far.getHealth();
			double behindBefore = behind.getHealth();
			helper.assertTrue(YukKit.charging(player), "Q must be charging until first pulse");
			YukKit.tick(player);
			helper.assertTrue(near.getHealth() < nearBefore, "Q beam must hit the front enemy");
			helper.assertTrue(far.getHealth() < farBefore, "Q beam must pierce a second enemy in line");
			helper.assertTrue(behind.getHealth() == behindBefore, "Q beam must not hit behind");
			helper.assertTrue(CombatResources.stamina(player) < staminaBefore, "Q must spend stamina");

			helper.assertFalse(YukKit.cast(player, false), "repeat must not toggle an active beam");
			helper.assertTrue(YukKit.laser(player), "repeat must preserve the channel");
			helper.assertTrue(YukKit.releaseLaser(player), "release must be accepted");
			helper.assertFalse(YukKit.laser(player), "release must terminate the beam");
			helper.assertFalse(YukKit.releaseLaser(player), "duplicate release cannot extend recovery");

			near.discard();
			far.discard();
			behind.discard();
			helper.assertTrue(YukKit.restricted(player), "Q recovery must lock other actions");
			helper.assertFalse(YukKit.cast(player, true), "recovery cannot be skipped with G");
			helper.runAfterDelay(9, () -> {
				YukKit.tick(player);
				helper.assertFalse(YukKit.restricted(player), "recovery must finish");
				YukKit.clear(player);
				helper.succeed();
			});
		});
	}

	@GameTest(maxTicks = 80)
	public void laserEndsWhenStaminaCannotPayThePulse(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		prepare(player);
		double full = CombatResources.stamina(player);
		helper.assertTrue(CombatResources.spendStamina(player, full), "drain setup must succeed");
		helper.assertFalse(YukKit.cast(player, false), "Q must be refused with no stamina");
		helper.assertFalse(YukKit.laser(player), "a refused Q must not stay active");

		CombatResources.refill(player, true);
		helper.assertTrue(YukKit.cast(player, false), "Q must start with stamina");
		helper.assertTrue(YukKit.laser(player), "Q must be active");
		double remaining = CombatResources.stamina(player);
		helper.assertTrue(CombatResources.spendStamina(player, remaining), "second drain must succeed");

		helper.runAfterDelay(11, () -> {
			YukKit.tick(player);
			helper.runAfterDelay(5, () -> {
				YukKit.tick(player);
				helper.assertFalse(YukKit.laser(player), "Q must end when the pulse cost cannot be paid");
				YukKit.clear(player);
				helper.succeed();
			});
		});
	}

	@GameTest(maxTicks = 260)
	public void ultimateGrantsInvulnerabilityAndPiercingShot(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		prepare(player);
		Zombie near = helper.spawn(EntityTypes.ZOMBIE, 4, 2, 5);
		Zombie far = helper.spawn(EntityTypes.ZOMBIE, 4, 2, 7);
		Zombie behind = helper.spawn(EntityTypes.ZOMBIE, 4, 2, 1);
		faceZ(player, near.getX(), near.getY(), near.getZ() - 2.0);

		helper.assertFalse(YukKit.fire(player), "G shot must fail outside G");
		helper.assertTrue(YukKit.cast(player, true), "G must start");
		helper.assertTrue(YukKit.shooting(player), "G must be active");
		helper.assertTrue(YukKit.invulnerable(player), "G must report invulnerability");
		helper.assertTrue(YukKit.restricted(player), "G must restrict other actions");
		helper.assertFalse(YukKit.cast(player, true), "G must not restart while active");
		helper.assertFalse(YukKit.cast(player, false), "Q must not start during G");
		helper.assertFalse(YukKit.laser(player), "Q must not be active during G");

		double nearBefore = near.getHealth();
		double farBefore = far.getHealth();
		double behindBefore = behind.getHealth();
		helper.assertTrue(YukKit.fire(player), "G shot must execute");
		helper.assertTrue(near.getHealth() < nearBefore, "G shot must hit the front enemy");
		helper.assertTrue(far.getHealth() < farBefore, "G shot must pierce");
		helper.assertTrue(behind.getHealth() == behindBefore, "G shot must not hit behind");

		near.discard();
		far.discard();
		behind.discard();
		helper.runAfterDelay(205, () -> {
			YukKit.tick(player);
			helper.assertFalse(YukKit.shooting(player), "G must end after its 10 second duration");
			helper.assertFalse(YukKit.invulnerable(player), "G invulnerability must end with G");
			YukKit.clear(player);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void laserBlocksOnlyFrontalDamage(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		prepare(player);
		Zombie attacker = helper.spawn(EntityTypes.ZOMBIE, 4, 2, 5);
		faceZ(player, attacker.getX(), attacker.getY(), attacker.getZ() - 2.0);
		helper.assertTrue(YukKit.cast(player, false), "Q must start");
		ServerLevel level = helper.getLevel();

		DamageSource front = level.damageSources().mobAttack(attacker);
		helper.assertTrue(YukKit.blocks(player, front), "front hit must be blocked during Q");
		attacker.setPos(player.getX(), player.getY(), player.getZ() - 2.0);
		DamageSource back = level.damageSources().mobAttack(attacker);
		helper.assertFalse(YukKit.blocks(player, back), "hit from behind must not be blocked");

		helper.assertTrue(YukKit.releaseLaser(player), "Q release must cancel the charge");
		attacker.setPos(player.getX(), player.getY(), player.getZ() + 2.0);
		DamageSource frontAgain = level.damageSources().mobAttack(attacker);
		helper.assertFalse(YukKit.blocks(player, frontAgain), "inactive Q must not block damage");

		attacker.discard();
		YukKit.clear(player);
		helper.succeed();
	}

	@GameTest(maxTicks = 140)
	public void stillStanceBuildsBonusesAndOutdoorRegen(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		prepare(player);
		stopVanillaRegen(player);
		BlockPos platform = new BlockPos(4, 20, 4);
		helper.setBlock(platform, Blocks.STONE);
		BlockPos abs = helper.absolutePos(platform);
		faceZ(player, abs.getX() + 0.5, abs.getY() + 1.0, abs.getZ() + 0.5);
		player.setHealth(10.0f);
		helper.assertTrue(CombatResources.spendStamina(player, 20.0), "stamina setup must succeed");
		double staminaBefore = CombatResources.stamina(player);
		long originalClock = helper.getLevel().getDefaultClockTime();
		helper.setTime(6000L);

		YukKit.tick(player);
		helper.assertFalse(YukKit.braced(player), "stance must start unbraced");
		helper.assertTrue(YukKit.staminaRegenBonus(player) == 0.0, "daytime has no night stamina bonus");

		helper.runAfterDelay(25, () -> {
			YukKit.tick(player);
			helper.assertTrue(YukKit.braced(player), "one second still must brace");
			helper.assertTrue(Math.abs(YukKit.rangeBonus(player) - 0.10) < 1.0E-9, "braced range +10%");
			helper.assertTrue(Math.abs(YukKit.recoilReduction(player) - 0.10) < 1.0E-9, "braced recoil -10%");
			helper.assertTrue(Math.abs(YukKit.reloadBonus(player) - 0.20) < 1.0E-9, "braced reload +20%");
			helper.assertTrue(YukKit.stillBonus(player) == 0.0, "no per-second stack at one second");
			helper.assertTrue(player.getHealth() > 10.0f, "outdoor still must heal");
			helper.assertTrue(CombatResources.stamina(player) > staminaBefore,
					"outdoor still must restore stamina");
			helper.setTime(18000L);
			helper.assertTrue(Math.abs(YukKit.staminaRegenBonus(player) - 0.25) < 1.0E-9,
					"night outdoor stamina bonus must be +25%");
			helper.setTime(6000L);
			helper.runAfterDelay(25, () -> {
				YukKit.tick(player);
				helper.assertTrue(YukKit.stillBonus(player) >= 0.02 - 1.0E-9,
						"per-second stacking bonus must grow");
				player.setPos(player.getX() + 0.5, player.getY(), player.getZ());
				YukKit.tick(player);
				helper.assertFalse(YukKit.braced(player), "moving must clear the stance");
				helper.assertTrue(YukKit.stillBonus(player) == 0.0, "moving must clear stacking");
				helper.assertTrue(YukKit.rangeBonus(player) == 0.0, "moving must clear range bonus");
				helper.setTime(originalClock);
				YukKit.clear(player);
				helper.succeed();
			});
		});
	}

	@GameTest(maxTicks = 80)
	public void indoorStillDoesNotRegenOrGetNightBonus(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		prepare(player);
		stopVanillaRegen(player);
		BlockPos platform = new BlockPos(4, 20, 4);
		BlockPos roof = new BlockPos(4, 24, 4);
		helper.setBlock(platform, Blocks.STONE);
		helper.setBlock(roof, Blocks.STONE);
		BlockPos abs = helper.absolutePos(platform);
		faceZ(player, abs.getX() + 0.5, abs.getY() + 1.0, abs.getZ() + 0.5);
		player.setHealth(10.0f);
		long originalClock = helper.getLevel().getDefaultClockTime();
		helper.setTime(18000L);
		helper.assertTrue(YukKit.staminaRegenBonus(player) == 0.0, "night bonus requires open sky");
		helper.setTime(originalClock);

		YukKit.tick(player);
		helper.runAfterDelay(25, () -> {
			YukKit.tick(player);
			helper.assertTrue(YukKit.braced(player), "still stance must work indoors");
			helper.assertTrue(player.getHealth() == 10.0f, "outdoor-only regen must not fire indoors");
			YukKit.clear(player);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void stillHurtRetaliatesWithinTwoBlocksWithCooldown(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		prepare(player);
		Zombie near = helper.spawn(EntityTypes.ZOMBIE, 4, 2, 5);
		Zombie far = helper.spawn(EntityTypes.ZOMBIE, 4, 2, 7);
		faceZ(player, near.getX(), near.getY(), near.getZ() - 1.5);
		YukKit.tick(player);
		double nearBefore = near.getHealth();
		double farBefore = far.getHealth();

		YukKit.onHurt(player);
		helper.assertTrue(near.getHealth() < nearBefore, "still hurt must retaliate within 2m");
		helper.assertTrue(far.getHealth() == farBefore, "retaliation must stay within 2m");
		double afterFirst = near.getHealth();
		YukKit.onHurt(player);
		helper.assertTrue(near.getHealth() == afterFirst,
				"retaliation must respect the 0.5 second cooldown");

		near.discard();
		far.discard();
		YukKit.clear(player);
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void clearAndCharacterSwitchDropTransientState(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		prepare(player);
		helper.assertTrue(YukKit.cast(player, false), "Q must start");
		helper.assertTrue(YukKit.laser(player), "Q must be active");
		Profiles.get(player).active = "aya";
		YukKit.tick(player);
		helper.assertFalse(YukKit.laser(player), "switching character must drop Q");
		helper.assertFalse(YukKit.cast(player, false), "non-yuk must not cast Q through YukKit");
		helper.assertFalse(YukKit.cast(player, true), "non-yuk must not cast G through YukKit");

		Profiles.get(player).active = "yuk";
		YukKit.tick(player);
		helper.assertTrue(YukKit.cast(player, true), "G must start on yuk");
		helper.assertTrue(YukKit.shooting(player), "G must be active");
		helper.assertTrue(YukKit.invulnerable(player), "G must report invulnerability");
		YukKit.clear(player);
		helper.assertFalse(YukKit.shooting(player), "clear must remove G");
		helper.assertFalse(YukKit.invulnerable(player), "clear must remove invulnerability");
		helper.assertFalse(YukKit.restricted(player), "clear must remove G restriction");
		helper.assertFalse(YukKit.braced(player), "clear must remove stance");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void immortalStopsBackpackAndDoesNotLetCommandsMutateWeapons(GameTestHelper helper) {
		var player = dev.g2xmc.gametest.MockConnection.survival(helper);
		prepare(player);
		try {
			dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
			dev.g2xmc.combat.CombatBackpack.open(player);
			helper.assertTrue(dev.g2xmc.combat.CombatBackpack.isOpen(player), "precondition: backpack open");
			helper.assertTrue(YukKit.cast(player, true), "G must start");
			helper.assertFalse(dev.g2xmc.combat.CombatBackpack.isOpen(player), "G closes backpack");
			helper.assertFalse(dev.g2xmc.combat.WeaponSlots.aim(player, true), "no aiming during G");
			helper.assertFalse(dev.g2xmc.combat.WeaponSlots.holster(player), "no holstering during G");
			helper.assertFalse(dev.g2xmc.combat.WeaponSlots.select(player, 1), "no switching during G");
			helper.assertFalse(dev.g2xmc.combat.WeaponSlots.assign(player, 1,
					dev.g2xmc.combat.GunState.create("light_pistol")), "no swapping guns");
			dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
			helper.assertFalse(YukKit.shooting(player), "manual exit remains available and ends G");
		} finally {
			dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
			YukKit.clear(player);
		}
		helper.succeed();
	}
}
