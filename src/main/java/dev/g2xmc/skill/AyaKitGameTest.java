package dev.g2xmc.skill;

import dev.g2xmc.combat.ActionGate;
import dev.g2xmc.combat.CombatResources;
import dev.g2xmc.combat.CombatRoll;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.combat.WeaponReserve;
import dev.g2xmc.combat.WeaponSwap;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.Vec3;

public final class AyaKitGameTest {

	private static void prepareAya(ServerPlayer player) {
		Profiles.set(player, new PlayerProfile());
		Profiles.get(player).active = "aya";
		AyaKit.clear(player);
		CombatResources.clear(player.getUUID());
		CombatResources.refillFresh(player);
	}

	private static void boostStamina(ServerPlayer player) {
		PlayerProfile profile = Profiles.get(player);
		profile.active = "aya";
		profile.current().stats.put("vit", 600);
		player.getFoodData().setFoodLevel(20);
		CombatResources.clear(player.getUUID());
		CombatResources.refillFresh(player);
	}

	private static void reset(ServerPlayer player) {
		AyaKit.clear(player);
		CombatRoll.clear(player.getUUID());
		CombatState.set(player.getUUID(), false);
		Profiles.set(player, new PlayerProfile());
		CombatResources.clear(player.getUUID());
		player.discard();
	}

	private static Vec3 feet(GameTestHelper helper, int x, int y, int z) {
		BlockPos pos = helper.absolutePos(new BlockPos(x, y + 15, z));
		return new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
	}

	private static void place(ServerPlayer player, Vec3 position) {
		player.setGameMode(GameType.SURVIVAL);
		player.getAbilities().invulnerable = false;
		player.setInvulnerable(false);
		player.invulnerableTime = 0;
		new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket().handle(player.connection);
		player.teleportTo(position.x, position.y, position.z);
		player.setYRot(0.0f);
		player.setYHeadRot(0.0f);
		player.setXRot(0.0f);
	}

	private static LivingEntity freshTarget(GameTestHelper helper, int x, int y, int z, float maxHealth) {
		LivingEntity target = helper.spawn(EntityTypes.COW, x, y + 15, z);
		target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(maxHealth);
		target.setHealth(target.getMaxHealth());
		return target;
	}

	private static void setGameTime(GameTestHelper helper, long time) {
		((ServerLevelData) helper.getLevel().getLevelData()).setGameTime(time);
	}

	private static long gameTime(GameTestHelper helper) {
		return helper.getLevel().getLevelData().getGameTime();
	}

	private static void assertClose(GameTestHelper helper, double actual, double expected, String label) {
		helper.assertTrue(Math.abs(actual - expected) < 1.0E-4,
				label + ": expected " + expected + ", got " + actual);
	}

	@GameTest(maxTicks = 40)
	public void openRoadNeedsStaminaAndDamagesEachSegmentOnce(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		long originalTime = gameTime(helper);
		try {
			prepareAya(player);
			PlayerProfile profile = Profiles.get(player);
			profile.current().stats.put("dex", 10);
			profile.current().stats.put("agi", 20);
			assertClose(helper, AyaKit.windOriginalDamage(player),
					450.0 + 7.5 * 30.0, "Q damage formula 450 + 7.5*(DEX+AGI)");

			for (int z = 1; z <= 8; z++) helper.setBlock(new BlockPos(4, 16, z), Blocks.STONE);
			place(player, feet(helper, 4, 2, 4));
			CombatResources.spendStamina(player, CombatResources.stamina(player) - 29.0);
			helper.assertTrue(CombatResources.stamina(player) < 30.0,
					"precondition: base stamina below Q cost");
			double lowStamina = CombatResources.stamina(player);
			Vec3 beforePosition = player.position();
			helper.assertFalse(AyaKit.cast(player, false), "low stamina Q must be refused");
			assertClose(helper, CombatResources.stamina(player), lowStamina, "refused Q must not spend stamina");
			helper.assertFalse(AyaKit.invulnerable(player), "refused Q must not grant invulnerability");
			helper.assertTrue(player.position().distanceToSqr(beforePosition) < 1.0E-9,
					"refused Q must not move the player");

			boostStamina(player);
			helper.assertTrue(CombatResources.stamina(player) >= 30.0,
					"precondition: boosted stamina must cover Q");
			for (int z = 1; z <= 8; z++) helper.setBlock(new BlockPos(4, 16, z), Blocks.STONE);
			place(player, feet(helper, 4, 2, 4));
			CombatState.set(player.getUUID(), true);
			Vec3 origin = player.position();
			LivingEntity enemy = freshTarget(helper, 5, 2, 5, 100.0f);
			double beforeCast = CombatResources.stamina(player);
			long start = gameTime(helper);
			helper.assertTrue(AyaKit.cast(player, false), "Q with enough stamina must cast");
			helper.assertTrue(Math.abs(beforeCast - CombatResources.stamina(player) - 30.0) < 1e-4,
					"Q must spend 300 stamina");
			helper.assertTrue(AyaKit.actionLocked(player), "Q windup must lock actions");
			helper.assertFalse(ActionGate.canAct(player), "Q windup must refuse actions");
			helper.assertFalse(ActionGate.canFire(player), "Q windup must refuse firing");
			helper.assertTrue(AyaKit.invulnerable(player), "Q must be invulnerable through windup");
			helper.assertTrue(player.position().distanceToSqr(origin) < 1.0E-9,
					"Q windup must not teleport backward instantly");

			for (int i = 1; i <= 15; i++) {
				setGameTime(helper, start + i);
				AyaKit.tick(player);
				if (i == 3) helper.assertTrue(player.getY() > origin.y + .25, "retreat rises before the ring");
				if (i == 7) assertClose(helper, player.getY(), origin.y, "retreat lands at the ring");
			}
			helper.assertTrue(player.getZ() < origin.z - 1.0,
					"Q windup must hop backward, z=" + player.getZ());
			helper.assertTrue(AyaKit.actionLocked(player), "Q windup must remain locked");
			helper.assertTrue(AyaKit.invulnerable(player), "Q must be invulnerable through windup");

			setGameTime(helper, start + 16);
			AyaKit.tick(player);
			helper.assertTrue(Math.abs(player.getZ() - (origin.z - 2.0)) < 0.05,
					"Q windup must finish two blocks behind, z=" + player.getZ());
			helper.assertTrue(Math.abs(player.getY() - origin.y) < 0.05,
					"Q windup hop must return to the ground");
			helper.assertFalse(AyaKit.actionLocked(player), "Q dash must release the action lock");
			helper.assertTrue(ActionGate.canAct(player), "Q dash must allow the action gate");

			setGameTime(helper, start + 17);
			AyaKit.tick(player);
			float afterSegment1 = enemy.getHealth();
			helper.assertTrue(afterSegment1 < 100.0f,
					"first dash segment must damage the front enemy, hp=" + afterSegment1);
			helper.assertTrue(enemy.getDeltaMovement().z > 0.3,
					"Q must knock the hit enemy along the dash direction");
			AyaKit.tick(player);
			helper.assertTrue(enemy.getHealth() == afterSegment1,
					"same-segment repeat tick must not damage twice");

			setGameTime(helper, start + 18);
			AyaKit.tick(player);
			helper.assertTrue(enemy.getHealth() < afterSegment1 || enemy.isDeadOrDying(),
					"second segment must damage the same enemy again");
			helper.assertTrue(player.getZ() > origin.z,
					"Q must lunge forward after retreat, z=" + player.getZ());

			for (int i = 19; i <= 22; i++) {
				setGameTime(helper, start + i);
				AyaKit.tick(player);
			}
			setGameTime(helper, start + 23);
			AyaKit.tick(player);
			helper.assertTrue(AyaKit.actionLocked(player), "Q recovery must lock actions");
			helper.assertFalse(ActionGate.canReload(player), "Q recovery must refuse reloading");
			helper.assertTrue(AyaKit.invulnerable(player), "Q must stay invulnerable through recovery");
			for (int i = 24; i <= 28; i++) {
				setGameTime(helper, start + i);
				AyaKit.tick(player);
			}
			helper.assertFalse(AyaKit.actionLocked(player), "Q recovery must release actions");
			helper.assertTrue(AyaKit.invulnerable(player), "Q must cover its final recovery tick");
			setGameTime(helper, start + 29);
			AyaKit.tick(player);
			helper.assertFalse(AyaKit.invulnerable(player),
					"Q invulnerability must end after windup, dash and recovery");
		} finally {
			setGameTime(helper, originalTime);
			reset(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void openRoadStopsAtWall(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		long originalTime = gameTime(helper);
		try {
			prepareAya(player);
			boostStamina(player);
			for (int z = 1; z <= 8; z++) helper.setBlock(new BlockPos(4, 16, z), Blocks.STONE);
			place(player, feet(helper, 4, 2, 4));
			for (int dx = -1; dx <= 1; dx++) {
				for (int dy = 0; dy <= 2; dy++) {
					helper.setBlock(new BlockPos(4 + dx, 17 + dy, 6), Blocks.STONE);
				}
			}
			BlockPos wall = helper.absolutePos(new BlockPos(4, 17, 6));
			Vec3 origin = player.position();
			long start = gameTime(helper);
			helper.assertTrue(AyaKit.cast(player, false), "Q against wall fixture must cast");
			for (int i = 1; i <= 24; i++) {
				setGameTime(helper, start + i);
				AyaKit.tick(player);
			}
			helper.assertTrue(player.getZ() > origin.z, "Q must still advance toward the wall");
			helper.assertTrue(player.getZ() < wall.getZ(),
					"Q must stop before the wall, z=" + player.getZ() + " wall=" + wall.getZ());
			helper.assertTrue(helper.getLevel().getBlockState(player.blockPosition()).isAir(),
					"Q must not leave the player inside the wall");
		} finally {
			setGameTime(helper, originalTime);
			reset(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void openRoadStopsAtLedge(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		long originalTime = gameTime(helper);
		try {
			prepareAya(player);
			boostStamina(player);
			for (int x = 2; x <= 6; x++) {
				for (int z = 0; z <= 6; z++) {
					helper.setBlock(new BlockPos(x, 19, z), Blocks.STONE);
				}
			}
			place(player, feet(helper, 4, 5, 3));
			Vec3 origin = player.position();
			int edgeZ = helper.absolutePos(new BlockPos(4, 19, 6)).getZ() + 1;
			long start = gameTime(helper);
			helper.assertTrue(AyaKit.cast(player, false), "Q on ledge fixture must cast");
			for (int i = 1; i <= 24; i++) {
				setGameTime(helper, start + i);
				AyaKit.tick(player);
			}
			helper.assertTrue(player.getZ() > origin.z, "Q must lunge on the platform");
			helper.assertTrue(Math.abs(player.getY() - origin.y) < 0.05,
					"Q must not fall off the ledge, y=" + player.getY());
			helper.assertTrue(player.getZ() <= edgeZ + 0.7,
					"Q must stop at the ledge, z=" + player.getZ() + " edge=" + edgeZ);
			helper.assertFalse(helper.getLevel().noCollision(player,
							player.getBoundingBox().move(0.0, -0.25, 0.0)),
					"ledge dash must remain over a supported block");
		} finally {
			setGameTime(helper, originalTime);
			reset(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void openRoadAirCastSkipsWindupResetsFallDistanceAndRollsOnLanding(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		long originalTime = gameTime(helper);
		try {
			prepareAya(player);
			boostStamina(player);
			CombatState.set(player.getUUID(), true);
			place(player, feet(helper, 4, 3, 4));
			player.fallDistance = 5.0f;
			long start = gameTime(helper);
			helper.assertTrue(AyaKit.cast(player, false), "air Q must cast immediately");
			helper.assertTrue(player.fallDistance == 0.0f,
					"air Q must reset fall distance, got " + player.fallDistance);
			helper.assertFalse(AyaKit.actionLocked(player), "air Q must skip the windup lock");
			helper.assertTrue(ActionGate.canAct(player), "air Q must skip the windup gate");
			helper.assertTrue(AyaKit.invulnerable(player), "air Q must keep its skill invulnerability");
			for (int x = 2; x <= 6; x++) {
				for (int z = 1; z <= 7; z++) {
					helper.setBlock(new BlockPos(x, 17, z), Blocks.STONE);
				}
			}
			setGameTime(helper, start + 1);
			AyaKit.tick(player);
			helper.assertTrue(CombatRoll.isProtected(player),
					"air Q landing must start the free forward roll");
			helper.assertFalse(AyaKit.actionLocked(player),
					"landing must not leave the dash or recovery lock behind");
		} finally {
			setGameTime(helper, originalTime);
			reset(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void cameraRespectsTimingFrontAndLineOfSight(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		long originalTime = gameTime(helper);
		try {
			prepareAya(player);
			for (int z = 1; z <= 8; z++) helper.setBlock(new BlockPos(4, 16, z), Blocks.STONE);
			place(player, feet(helper, 4, 2, 4));
			LivingEntity open = freshTarget(helper, 6, 2, 8, 100.0f);
			LivingEntity covered = freshTarget(helper, 4, 2, 8, 100.0f);
			LivingEntity behind = freshTarget(helper, 4, 2, 2, 100.0f);
			for (int dy = 0; dy <= 2; dy++) {
				helper.setBlock(new BlockPos(4, 17 + dy, 6), Blocks.STONE);
			}
			long t = gameTime(helper);
			helper.assertTrue(AyaKit.camera(player), "first camera photo must fire");
			float afterFirst = open.getHealth();
			helper.assertTrue(afterFirst < 100.0f,
					"camera must damage an enemy in the front view");
			helper.assertTrue(covered.getHealth() == 100.0f,
					"solid cover must protect the covered enemy");
			helper.assertTrue(behind.getHealth() == 100.0f,
					"an enemy behind the player is outside the camera view");

			helper.assertFalse(AyaKit.camera(player), "same-tick second camera packet must be refused");
			helper.assertTrue(open.getHealth() == afterFirst, "refused photo must not damage");
			setGameTime(helper, t + 1);
			helper.assertFalse(AyaKit.camera(player), "one tick later must still be refused");
			setGameTime(helper, t + 2);
			helper.assertFalse(AyaKit.camera(player), "two ticks later must still be refused");
			setGameTime(helper, t + 3);
			helper.assertTrue(AyaKit.camera(player), "a photo 3 ticks later must fire");
			helper.assertTrue(open.getHealth() < afterFirst, "second valid photo must damage again");

			setGameTime(helper, t + 6);
			open.setHealth(1.0f);
			long techBefore = Profiles.get(player).tech;
			helper.assertTrue(AyaKit.camera(player), "kill photo must fire");
			helper.assertTrue(Profiles.get(player).tech == techBefore + 1,
					"normal camera kill must award one research point");
		} finally {
			setGameTime(helper, originalTime);
			reset(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void doubleExposureChargesTwoFramesOnlyOnAnAcceptedShot(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		long original = gameTime(helper);
		try {
			prepareAya(player);
			place(player, feet(helper, 4, 2, 4));
			var target = freshTarget(helper, 4, 2, 8, 100.0f);
			var profile = Profiles.get(player);
			var camera = GunState.create("camera", GunState.Origin.EXCLUSIVE);
			camera.setMagazine(3);
			int slot = WeaponLoadout.SIDEARM;
			profile.loadout = profile.loadout.with(slot, camera);
			var gun = profile.loadout.get(slot);
			profile.current().talents.put("special_109", 1);
			helper.assertTrue(dev.g2xmc.combat.WeaponActions.shoot(helper.getLevel(), player, gun, gun.definition(), true, slot)
					&& gun.magazine() == 1, "first exposure costs two");
			float after = target.getHealth();
			helper.assertTrue(after < 100, "camera damage");
			helper.assertFalse(dev.g2xmc.combat.WeaponActions.shoot(helper.getLevel(), player, gun, gun.definition(), true, slot),
					"same-tick shutter gate");
			helper.assertTrue(gun.magazine() == 1, "refused shot cannot spend film");
			setGameTime(helper, original + 3);
			helper.assertTrue(dev.g2xmc.combat.WeaponActions.shoot(helper.getLevel(), player, gun, gun.definition(), true, slot)
					&& gun.magazine() == 0, "last exposure costs one");
			assertClose(helper, 100 - after, (after - target.getHealth()) * 1.6, "damage matches film spent");
			profile.current().talents.clear();
			float q = KitTools.damage(player, 100, false);
			float passive = KitTools.passiveDamage(player, 100);
			profile.current().talents.put("special_111", 1);
			assertClose(helper, KitTools.damage(player, 100, false), q * .7, "cooldown trade applies to Q");
			assertClose(helper, KitTools.passiveDamage(player, 100), passive, "passive damage unaffected");
		} finally {
			setGameTime(helper, original);
			reset(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void cameraConeAndStrictRangeBoundaries(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		long originalTime = gameTime(helper);
		try {
			prepareAya(player);
			for (int z = 1; z <= 8; z++) helper.setBlock(new BlockPos(4, 16, z), Blocks.STONE);
			place(player, feet(helper, 4, 2, 3));
			assertClose(helper, AyaKit.cameraMinCos(), Math.cos(Math.toRadians(36.0)),
					"the camera half-angle must be the base 60 degrees * 0.60");
			Vec3 origin = player.position();
			LivingEntity inside = freshTarget(helper, 4, 2, 6, 100.0f);
			LivingEntity edgeInside = freshTarget(helper, 4, 2, 6, 100.0f);
			LivingEntity outsideCone = freshTarget(helper, 4, 2, 6, 100.0f);
			LivingEntity outsideRange = freshTarget(helper, 4, 2, 6, 100.0f);
			inside.setPos(origin.x + 2.0, origin.y, origin.z + 4.0);
			edgeInside.setPos(origin.x, origin.y, origin.z + 12.0);
			outsideCone.setPos(origin.x + 4.0, origin.y, origin.z + 4.0);
			outsideRange.setPos(origin.x, origin.y, origin.z + 14.0);
			helper.assertTrue(AyaKit.camera(player), "camera photo must fire");
			helper.assertTrue(inside.getHealth() < 100.0f,
					"a target inside the scaled cone and effective range must take damage");
			helper.assertTrue(edgeInside.getHealth() < 100.0f,
					"a target at 12 blocks must stay inside the 13.5-block effective range");
			helper.assertTrue(outsideCone.getHealth() == 100.0f,
					"a target outside the 36-degree half-angle must take no damage");
			helper.assertTrue(outsideRange.getHealth() == 100.0f,
					"a target past the camera effective range must take no damage");
		} finally {
			setGameTime(helper, originalTime);
			reset(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void ultimateChargesThenPhotographsAndRewardsResearch(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		long originalTime = gameTime(helper);
		try {
			prepareAya(player);
			PlayerProfile profile = Profiles.get(player);
			profile.current().stats.put("dex", 10);
			profile.current().stats.put("agi", 20);
			assertClose(helper, AyaKit.cameraOriginalDamage(player, 3),
					400.0 + 4.0 * 30.0, "rank III camera damage adds 4*(DEX+AGI)");
			assertClose(helper, AyaKit.cameraOriginalDamage(player, 2),
					400.0, "rank II camera damage keeps base 400");
			helper.assertTrue(AyaKit.ultimateDurationTicks(1) == 80
					&& AyaKit.ultimateDurationTicks(2) == 120
					&& AyaKit.ultimateDurationTicks(3) == 160,
					"ultimate duration tiers must be 80/120/160");
			helper.assertTrue(AyaKit.killCooldownReductionTicks(2, true, 3) == 0,
					"ultimate kills must not reduce cooldown");
			helper.assertTrue(AyaKit.killCooldownReductionTicks(2, false, 1) == 0,
					"rank I normal camera kills must not reduce cooldown");
			helper.assertTrue(AyaKit.killCooldownReductionTicks(2, false, 2) == 400,
					"rank II normal camera kills reduce 10s each");

			for (int z = 1; z <= 8; z++) helper.setBlock(new BlockPos(4, 16, z), Blocks.STONE);
			place(player, feet(helper, 4, 2, 4));
			LivingEntity cow = freshTarget(helper, 4, 2, 8, 100.0f);
			long start = gameTime(helper);
			helper.assertTrue(AyaKit.cast(player, true), "G cast must start");
			helper.assertTrue(AyaKit.photographing(player),
					"G must report photographing for the whole cast window");
			helper.assertTrue(AyaKit.invulnerable(player), "G must grant invulnerability");
			helper.assertFalse(AyaKit.cast(player, true), "recasting active G must be refused");
			helper.assertFalse(AyaKit.camera(player), "photo during charge must be refused");
			setGameTime(helper, start + 29);
			helper.assertFalse(AyaKit.camera(player), "photo at charge tick 29 must be refused");

			setGameTime(helper, start + 30);
			float before = cow.getHealth();
			helper.assertTrue(AyaKit.camera(player), "G photo after 30-tick charge must fire");
			helper.assertTrue(cow.getHealth() < before, "G photo must damage the front enemy");
			helper.assertFalse(AyaKit.camera(player), "same-tick second G photo must be refused");
			setGameTime(helper, start + 31);
			helper.assertFalse(AyaKit.camera(player), "G photo 1 tick later must be refused");
			setGameTime(helper, start + 32);
			helper.assertFalse(AyaKit.camera(player), "G photo 2 ticks later must be refused");
			setGameTime(helper, start + 33);
			helper.assertTrue(AyaKit.camera(player), "G photo at least 3 ticks apart must fire");

			setGameTime(helper, start + 36);
			long techBeforeKill = Profiles.get(player).tech;
			cow.setHealth(1.0f);
			helper.assertTrue(AyaKit.camera(player), "ultimate kill photo must fire");
			helper.assertTrue(Profiles.get(player).tech == techBeforeKill + 1,
					"ultimate camera kill must still award research");

			int duration = AyaKit.ultimateDurationTicks(KitTools.rank(player));
			setGameTime(helper, start + 30 + duration);
			AyaKit.tick(player);
			helper.assertFalse(AyaKit.photographing(player),
					"G must end at charge + duration");
			helper.assertFalse(AyaKit.invulnerable(player),
					"G invulnerability must end with the cast");
		} finally {
			setGameTime(helper, originalTime);
			reset(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 20)
	public void rollReloadsWithinMagazineReserveAndCap(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			prepareAya(player);
			PlayerProfile profile = Profiles.get(player);

			GunState pistol = GunState.create("light_pistol");
			pistol.setMagazine(10);
			WeaponReserve.set(pistol, 20);
			profile.loadout = profile.loadout.with(WeaponLoadout.MAIN_FIRST, pistol);
			WeaponSwap.equip(player, WeaponLoadout.MAIN_FIRST);
			AyaKit.onRoll(player);
			GunState after = Profiles.get(player).loadout.get(WeaponLoadout.MAIN_FIRST);
			helper.assertTrue(after.magazine() == 11,
					"10% of 12 rounds floors to one, got " + after.magazine());
			helper.assertTrue(WeaponReserve.of(after) == 19,
					"roll refill must draw from reserve, left " + WeaponReserve.of(after));

			GunState emptyReserve = GunState.create("light_pistol");
			emptyReserve.setMagazine(11);
			WeaponReserve.set(emptyReserve, 0);
			profile.loadout = profile.loadout.with(WeaponLoadout.MAIN_FIRST, emptyReserve);
			AyaKit.onRoll(player);
			after = Profiles.get(player).loadout.get(WeaponLoadout.MAIN_FIRST);
			helper.assertTrue(after.magazine() == 11
							&& WeaponReserve.of(after) == 0,
					"roll refill must not exceed an empty reserve");

			GunState fullMag = GunState.create("light_pistol");
			fullMag.setMagazine(12);
			WeaponReserve.set(fullMag, 20);
			profile.loadout = profile.loadout.with(WeaponLoadout.MAIN_FIRST, fullMag);
			AyaKit.onRoll(player);
			after = Profiles.get(player).loadout.get(WeaponLoadout.MAIN_FIRST);
			helper.assertTrue(after.magazine() == 12
							&& WeaponReserve.of(after) == 20,
					"full magazine must not draw reserve");

			GunState lmg = GunState.create("lmg");
			lmg.setMagazine(0);
			WeaponReserve.set(lmg, 200);
			profile.loadout = profile.loadout.with(WeaponLoadout.MAIN_FIRST, lmg);
			AyaKit.onRoll(player);
			after = Profiles.get(player).loadout.get(WeaponLoadout.MAIN_FIRST);
			helper.assertTrue(after.magazine() == 5,
					"50-round magazine 10% is capped at five, got " + after.magazine());
			helper.assertTrue(WeaponReserve.of(after) == 195,
					"cap test must withdraw exactly five, left " + WeaponReserve.of(after));

			GunState camera = GunState.create("camera", GunState.Origin.EXCLUSIVE);
			camera.setMagazine(4);
			WeaponReserve.set(camera, 0);
			profile.loadout = profile.loadout.with(WeaponLoadout.SIDEARM, camera);
			WeaponSwap.equip(player, WeaponLoadout.SIDEARM);
			AyaKit.onRoll(player);
			after = Profiles.get(player).loadout.get(WeaponLoadout.SIDEARM);
			helper.assertTrue(after.magazine() == 5,
					"camera sidearm must refill one round from its unlimited reserve");
			helper.assertTrue(WeaponReserve.of(after) == 0,
					"unlimited sidearm refill must not write a reserve counter");

			Profiles.get(player).active = "res";
			GunState otherGun = GunState.create("light_pistol");
			otherGun.setMagazine(10);
			WeaponReserve.set(otherGun, 20);
			profile.loadout = profile.loadout.with(WeaponLoadout.MAIN_FIRST, otherGun);
			WeaponSwap.equip(player, WeaponLoadout.MAIN_FIRST);
			AyaKit.onRoll(player);
			after = Profiles.get(player).loadout.get(WeaponLoadout.MAIN_FIRST);
			helper.assertTrue(after.magazine() == 10
							&& WeaponReserve.of(after) == 20,
					"non-aya player must not receive the roll refill");
		} finally {
			reset(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void breakPassiveSeparatesTimersAndExposesPassiveHooks(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ServerPlayer other = helper.makeMockServerPlayerInLevel();
		long originalTime = gameTime(helper);
		try {
			prepareAya(player);
			Profiles.get(other).active = "res";
			for (int z = 1; z <= 8; z++) helper.setBlock(new BlockPos(4, 16, z), Blocks.STONE);
			place(player, feet(helper, 4, 2, 4));

			assertClose(helper, AyaKit.dodge(player, 0.10), 0.15, "aya dodge +5%");
			assertClose(helper, AyaKit.fallDamage(player, 10.0f), 6.0, "aya fall damage -40%");
			assertClose(helper, AyaKit.painDelay(player, 0.50), 0.30, "aya pain delay -20%");
			helper.assertTrue(AyaKit.slideTicks(player, 37) == 43, "aya uses the longer slide montage");
			assertClose(helper, AyaKit.jumpClimbCost(player, 10.0), 25.0,
					"aya jump climb costs 25 stamina");
			assertClose(helper, AyaKit.meleeReach(player, 3.0), 4.5, "aya melee reach");
			assertClose(helper, AyaKit.meleeDamage(player, 10.0), 7.5, "aya melee damage");
			assertClose(helper, AyaKit.meleeCooldown(player, 10.0), 10.0, "aya melee medium speed");
			assertClose(helper, AyaKit.meleeKnockback(player, 1.0), 1.75, "aya strong knockback");

			assertClose(helper, AyaKit.dodge(other, 0.10), 0.10, "non-aya dodge unchanged");
			assertClose(helper, AyaKit.fallDamage(other, 10.0f), 10.0, "non-aya fall damage unchanged");
			assertClose(helper, AyaKit.painDelay(other, 0.50), 0.50, "non-aya pain delay unchanged");
			helper.assertTrue(AyaKit.slideTicks(other, 12) == 12, "non-aya slide distance unchanged");
			assertClose(helper, AyaKit.jumpClimbCost(other, 10.0), 10.0,
					"non-aya jump climb unchanged");
			assertClose(helper, AyaKit.meleeReach(other, 3.0), 3.0, "non-aya melee reach unchanged");
			assertClose(helper, AyaKit.meleeDamage(other, 10.0), 10.0, "non-aya melee damage unchanged");
			assertClose(helper, AyaKit.meleeKnockback(other, 1.0), 1.0,
					"non-aya melee knockback unchanged");
			assertClose(helper, AyaKit.staminaRegen(other, 10.0), 10.0,
					"non-aya stamina regen unchanged");

			var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
			double base = speed.getBaseValue();
			AyaKit.clear(player);
			Profiles.get(player).active = "mmj";
			dev.g2xmc.character.Characters.applyPassive(player);
			double clean = speed.getValue();
			Profiles.get(player).active = "aya";
			dev.g2xmc.character.Characters.applyPassive(player);
			AyaKit.tick(player);
			assertClose(helper, speed.getValue() - clean, base * 0.025,
					"aya tick must add +2.5% base movement speed");
			AyaKit.tick(player);
			assertClose(helper, speed.getValue() - clean, base * 0.025,
					"aya tick must not stack its movement speed twice");

			player.invulnerableTime = 42;
			long start = gameTime(helper);
			setGameTime(helper, start);
			helper.assertTrue(AyaKit.cast(player, true), "G must start for timer test");
			helper.assertTrue(AyaKit.invulnerable(player), "G must grant active invulnerability");
			AyaKit.onBreak(player);
			helper.assertTrue(AyaKit.invulnerable(player), "break must grant passive invulnerability");
			helper.assertTrue(player.invulnerableTime == 42,
					"kit must not change vanilla invulnerability time");
			assertClose(helper, speed.getValue() - clean, base * (1.025 * 1.30 - 1.0),
					"break must add +30% movement speed");

			setGameTime(helper, start + 31);
			AyaKit.tick(player);
			helper.assertTrue(AyaKit.invulnerable(player),
					"active G invulnerability must outlive the passive break window");
			assertClose(helper, speed.getValue() - clean, base * 0.025,
					"break speed bonus must expire after 30 ticks");

			setGameTime(helper, start + 40);
			AyaKit.onBreak(player);
			int duration = AyaKit.ultimateDurationTicks(KitTools.rank(player));
			setGameTime(helper, start + 30 + duration + 1);
			AyaKit.tick(player);
			helper.assertFalse(AyaKit.invulnerable(player),
					"both active and passive invulnerability windows must expire separately");

			setGameTime(helper, start + 1800);
			AyaKit.onBreak(player);
			helper.assertTrue(AyaKit.invulnerable(player),
					"break passive must be ready again after the 90s cooldown");
			AyaKit.clear(player);
			helper.assertFalse(AyaKit.invulnerable(player),
					"clear must remove the kit's own invulnerability");
			helper.assertTrue(player.invulnerableTime == 42,
					"clear must not remove external invulnerability");
			assertClose(helper, speed.getValue(), clean * 1.025,
					"clear must remove kit movement speed modifiers");
		} finally {
			setGameTime(helper, originalTime);
			reset(player);
			reset(other);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 20)
	public void nightOpenAirStaminaRegenOnlyWhenExposed(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		long originalClock = helper.getLevel().getDefaultClockTime();
		try {
			prepareAya(player);
			for (int z = 1; z <= 8; z++) helper.setBlock(new BlockPos(4, 16, z), Blocks.STONE);
			place(player, feet(helper, 4, 2, 4));
			helper.setTime(18000L);
			assertClose(helper, AyaKit.staminaRegen(player, 10.0), 12.5,
					"night open-air stamina regen must be +25%");
			helper.setBlock(new BlockPos(4, 19, 4), Blocks.STONE);
			assertClose(helper, AyaKit.staminaRegen(player, 10.0), 10.0,
					"a roof must block the open-air regen bonus");
			helper.setBlock(new BlockPos(4, 19, 4), Blocks.AIR);
			helper.setTime(6000L);
			assertClose(helper, AyaKit.staminaRegen(player, 10.0), 10.0,
					"daytime must keep the base stamina regen");
		} finally {
			helper.setTime(originalClock);
			reset(player);
		}
		helper.succeed();
	}
}
