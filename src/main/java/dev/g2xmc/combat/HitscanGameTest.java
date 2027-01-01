package dev.g2xmc.combat;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Independent regression tests for hitscan aim and range.
 *
 * <p>Both cases are aimed down +Z from the player's eye. The first pins that a
 * mob merely inside the broad-phase box does not absorb a shot that misses its
 * hitbox; the second pins that the broad phase's 1-block inflation cannot extend
 * the weapon's range.
 */
public final class HitscanGameTest {
	@GameTest(maxTicks = 40)
	public void bodyYawAndPrecisionAreIndependent(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		dev.g2xmc.player.Profiles.get(player).active = "mmj";
		Zombie target = helper.spawn(EntityTypes.ZOMBIE, 2, 2, 6);
		target.setNoAi(true);
		target.setYHeadRot(180);
		target.yBodyRot = 50;
		player.setPos(target.getX(), target.getY(), target.getZ() - 4);
		helper.assertTrue(dev.g2xmc.talent.TalentActions.backstab(player, target), "50 degrees behind body");
		target.yBodyRot = 70;
		helper.assertTrue(!dev.g2xmc.talent.TalentActions.backstab(player, target), "outside base rear arc");
		helper.assertTrue(CriticalHit.behindMob(target, player.position(), 1), "single flanker");
		target.yBodyRot = 100;
		helper.assertTrue(!CriticalHit.behindMob(target, player.position(), 1)
				&& CriticalHit.behindMob(target, player.position(), 2), "both flankers");
		helper.assertTrue(!CriticalHit.behindMob(target, target.position().add(0, 4, 0), 2), "overhead");
		player.setYRot(0);
		player.setXRot(0);
		player.setYHeadRot(0);
		target.getAttribute(Attributes.ARMOR).setBaseValue(0);
		target.yBodyRot = 180;
		for (boolean rear : new boolean[] { false, true }) {
			for (boolean head : new boolean[] { false, true }) {
				target.yBodyRot = rear ? 0 : 180;
				target.setHealth(20);
				player.setPos(target.getX(), target.getY() - (head ? 0 : .60), target.getZ() - 4);
				Hitscan.fire(player, 4, 20, 0, 1, 0, 0, AmmoKind.DEF, -1, 0);
				float expected = 4 * (rear ? 1.5f : 1) * (head ? 1.5f : 1);
				helper.assertTrue(Math.abs(target.getHealth() - (20 - expected)) < .01,
						"rear=" + rear + " head=" + head + " actual=" + (20 - target.getHealth()));
			}
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void offRayTargetIsNotHit(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		dev.g2xmc.player.Profiles.get(player).active = "mmj";
		player.getInventory().clearContent();
		Zombie onRay = helper.spawn(EntityTypes.ZOMBIE, 2, 2, 6);
		Zombie offRay = helper.spawn(EntityTypes.ZOMBIE, 3, 2, 4);
		// 0.9 blocks to the side: inside the old 1.0-wide broad phase, outside the
		// ray, and nearer to the eye than the on-ray target.
		offRay.setPos(onRay.getX() + 0.9, onRay.getY(), onRay.getZ() - 2.0);
		player.setPos(onRay.getX(), onRay.getY(), onRay.getZ() - 4.0);
		player.setYRot(0.0f);
		player.setYHeadRot(0.0f);
		player.setXRot(0.0f);

		Hitscan.fire(player, 3.0f, 32.0, 0.0, 0.0, 0.0);

		helper.assertTrue(onRay.getHealth() < onRay.getMaxHealth(),
				"the zombie on the ray must take the shot");
		helper.assertTrue(offRay.getLastDamageSource() == null,
				"a zombie 0.9 blocks off the ray must not be hit, got "
						+ offRay.getLastDamageSource());
		helper.assertTrue(offRay.getHealth() == offRay.getMaxHealth(),
				"the off-ray zombie must keep full health, got " + offRay.getHealth());
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void targetBeyondRangeIsNotHit(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		dev.g2xmc.player.Profiles.get(player).active = "mmj";
		player.getInventory().clearContent();
		Zombie far = helper.spawn(EntityTypes.ZOMBIE, 2, 2, 6);
		// 2.5 blocks away, hitbox near face at ~2.2: still inside the inflated
		// broad phase, past a 2.0-block shot.
		player.setPos(far.getX(), far.getY(), far.getZ() - 2.5);
		player.setYRot(0.0f);
		player.setYHeadRot(0.0f);
		player.setXRot(0.0f);

		Hitscan.fire(player, 3.0f, 2.0, 0.0, 0.0, 0.0);

		helper.assertTrue(far.getLastDamageSource() == null,
				"a target past the weapon's range must not be hit, got "
						+ far.getLastDamageSource());
		helper.assertTrue(far.getHealth() == far.getMaxHealth(),
				"the out-of-range zombie must keep full health, got " + far.getHealth());
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void solidCoverStopsTheRound(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		dev.g2xmc.player.Profiles.get(player).active = "mmj";
		Zombie behind = helper.spawn(EntityTypes.ZOMBIE, 2, 2, 6);
		player.setPos(behind.getX(), behind.getY(), behind.getZ() - 4.0);
		player.setYRot(0.0f);
		player.setYHeadRot(0.0f);
		player.setXRot(0.0f);
		helper.setBlock(2, 3, 4, Blocks.STONE);
		Hitscan.fire(player, 3.0f, 32.0, 0.0, 0.0, 0.0);
		helper.assertTrue(behind.getHealth() == behind.getMaxHealth(), "solid cover must stop a shot");
		helper.setBlock(2, 3, 4, Blocks.AIR);
		Hitscan.fire(player, 3.0f, 32.0, 0.0, 0.0, 0.0);
		helper.assertTrue(behind.getHealth() < behind.getMaxHealth(), "same ray now reaches the target");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void damageFallsOffAndPersistsPastBaseRange(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		dev.g2xmc.player.Profiles.get(player).active = "mmj";
		player.getInventory().clearContent();
		Zombie near = helper.spawn(EntityTypes.ZOMBIE, 2, 2, 3);
		Vec3 origin = near.position();
		Zombie mid = helper.spawn(EntityTypes.ZOMBIE, 2, 2, 3);
		Zombie far = helper.spawn(EntityTypes.ZOMBIE, 2, 2, 3);
		for (Zombie target : new Zombie[] {near, mid, far}) {
			target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0);
			target.setHealth(100.0f);
			target.setYRot(180.0f);
			target.setYHeadRot(180.0f);
		}
		near.setPos(origin.x, origin.y, origin.z);
		mid.setPos(origin.x, origin.y, origin.z + 3.55);
		far.setPos(origin.x, origin.y, origin.z + 4.5);
		player.setPos(origin.x, origin.y, origin.z - 1.55);
		player.setYRot(0.0f);
		player.setYHeadRot(0.0f);
		player.setXRot(0.0f);

		Hitscan.fireWithFalloff(player, 6.0f, 5.0, 0.0, 1.0, 0.0, 0.0, AmmoKind.DEF, 0.0, 0.0);
		float nearDealt = 100.0f - near.getHealth();
		near.discard();
		Hitscan.fireWithFalloff(player, 6.0f, 5.0, 0.0, 1.0, 0.0, 0.0, AmmoKind.DEF, 0.0, 0.0);
		float midDealt = 100.0f - mid.getHealth();
		mid.discard();
		Hitscan.fireWithFalloff(player, 6.0f, 5.0, 0.0, 1.0, 0.0, 0.0, AmmoKind.DEF, 0.0, 0.0);
		float farDealt = 100.0f - far.getHealth();

		helper.assertTrue(nearDealt > 0.0f, "a target inside effective range must take damage");
		helper.assertTrue(midDealt > 0.0f, "the falloff band must still deal reduced damage");
		helper.assertTrue(midDealt < nearDealt * 0.75f,
				"damage beyond effective range must be clearly lower: " + midDealt + " vs " + nearDealt);
		helper.assertTrue(farDealt > 0 && farDealt < nearDealt * 0.5f,
				"a target past base range must still take reduced damage, took " + farDealt);
		far.setHealth(100.0f);
		helper.setBlock(2, 3, 6, Blocks.STONE);
		Hitscan.fireWithFalloff(player, 6.0f, 5.0, 0.0, 1.0, 0.0, 0.0, AmmoKind.DEF, 0.0, 0.0);
		helper.assertTrue(far.getHealth() == 100 && helper.getBlockState(new net.minecraft.core.BlockPos(2, 3, 6)).is(Blocks.STONE),
				"cover still blocks a far shot and its chips must not destroy the block");
		helper.succeed();
	}

	@GameTest
	public void critDamageIsAppliedOnceAndTorsoCanBeExposed(GameTestHelper h) {
		var p = h.makeMockServerPlayerInLevel();
		var profile = dev.g2xmc.player.Profiles.get(p);
		profile.active = "mmj";
		profile.current().talents.put("battle_078", 3);
		var target = h.spawn(EntityTypes.ZOMBIE, 2, 2, 6);
		target.setNoAi(true);
		target.getAttribute(Attributes.ARMOR).setBaseValue(0);
		target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
		p.setYRot(0);
		p.setYHeadRot(0);
		p.setXRot(0);
		p.setPos(target.getX(), target.getY(), target.getZ()-4);
		for (boolean rear : new boolean[]{false, true}) {
			for (double extra : new double[]{-1, 1}) {
				target.setHealth(100);
				target.yBodyRot = rear ? 0 : 180;
				Hitscan.fire(p, 10, 24, 0, 1, 0, 0, AmmoKind.DEF, extra, 0);
				float expected = rear ? 23.85f : 15.9f;
				h.assertTrue(Math.abs(100-target.getHealth()-expected) < .01,
						"rank 78 at cap, got " + (100-target.getHealth()) + " expected " + expected);
			}
		}
		// Shoot flat through a gap below a lintel. The target's eyes are obscured.
		p.setPos(target.getX(), target.getY() + .77 - p.getEyeHeight(), target.getZ()-4);
		target.yBodyRot = 180;
		h.setBlock(new net.minecraft.core.BlockPos(2, 3, 5), Blocks.STONE);
		h.assertFalse(p.hasLineOfSight(target), "lintel must hide the eyes");
		target.setHealth(100);
		Hitscan.fire(p, 10, 24, 0, 1, 0, 0, AmmoKind.DEF, -1, 0);
		h.assertTrue(Math.abs(target.getHealth()-90) < .01, "exposed torso below lintel");
		Hitscan.fire(p, 10, 24, 0, 1, 0, 0, AmmoKind.DEF, 1, 0);
		h.assertTrue(Math.abs(target.getHealth()-74.1) < .01, "random crit on torso");
		h.succeed();
	}

	@GameTest
	public void firstBodyBlocksFollowingTargetsAtPointBlankAndFromAbove(GameTestHelper h) {
		var p = h.makeMockServerPlayerInLevel();
		dev.g2xmc.player.Profiles.get(p).active = "mmj";
		var front = h.spawn(EntityTypes.ZOMBIE, 2, 2, 4);
		var back = h.spawn(EntityTypes.ZOMBIE, 2, 2, 6);
		for (var zombie : java.util.List.of(front, back)) {
			zombie.setBaby(false);
			zombie.setNoAi(true);
			zombie.yBodyRot = 180;
			zombie.getAttribute(Attributes.ARMOR).setBaseValue(0);
		}
		p.setYRot(0);
		p.setXRot(0);
		p.setPos(front.getX(), front.getY(), front.getZ()-.05);
		Hitscan.fire(p, 4, 24, 0, 1, 0, 0, AmmoKind.DEF, -1, 0);
		h.assertTrue(front.getHealth()==14 && back.getHealth()==20, "inside nearest head");
		front.setHealth(20);
		p.setPos(front.getX(), front.getY()+.12, front.getZ()-2);
		h.setBlock(new net.minecraft.core.BlockPos(2, 2, 3), Blocks.STONE);
		Hitscan.fire(p, 4, 24, 0, 1, 0, 0, AmmoKind.DEF, -1, 0);
		h.assertTrue(front.getHealth()==14 && back.getHealth()==20, "head above block");
		front.setHealth(20);
		p.setPos(front.getX(), front.getY()+2, front.getZ()-2);
		p.setXRot(44);
		Hitscan.fire(p, 4, 24, 0, 1, 0, 0, AmmoKind.DEF, -1, 0);
		h.assertTrue(front.getHealth()==14 && back.getHealth()==20, "diagonal shot from above");
		h.succeed();
	}

	@GameTest
	public void compareFrontAndRearShotCountsAtFourBlocks(GameTestHelper h) {
		var p = h.makeMockServerPlayerInLevel();
		dev.g2xmc.player.Profiles.get(p).active = "mmj";
		p.setYRot(0);
		p.setXRot(0);
		for (var variant : dev.g2xmc.entity.Variant.values()) {
			for (String model : java.util.List.of("smg", "light_pistol")) {
				var mc = dev.g2xmc.data.GameplayData.weapon(model).mc();
				int[] costs = new int[4];
				for (int i=0; i<costs.length; i++) {
					var mob = dev.g2xmc.world.NecromorphSpawner.spawn(h.getLevel(),
							h.absolutePos(new net.minecraft.core.BlockPos(3, 3, 6)), variant,
							variant == dev.g2xmc.entity.Variant.BRUTE, false);
					h.assertTrue(mob!=null, "spawn " + variant);
					mob.setNoAi(true);
					mob.setBaby(false);
					for (var slot : net.minecraft.world.entity.EquipmentSlot.values())
						if (slot.isArmor()) mob.setItemSlot(slot, net.minecraft.world.item.ItemStack.EMPTY);
					double y = i%2==0 ? .23 : WeakPoints.shape(mob).exposed.y();
					p.setPos(mob.getX(), mob.getY()+y*mob.getBbHeight()-p.getEyeHeight(), mob.getZ()-4);
					while (mob.isAlive() && costs[i]<128) {
						mob.yBodyRot = i < 2 ? 180 : 0;
						Hitscan.fireWithFalloff(p, (float)mc.damage(), mc.range(), 0, 1, 0, mc.armourPierce(), AmmoKind.DEF, -1, 0);
						costs[i]++;
					}
					h.assertFalse(mob.isAlive(), "unresolved hit on " + variant + " lane " + i);
					mob.discard();
				}
				dev.g2xmc.G2xmc.LOGGER.info("FIELD 4m {} {} front body/head and rear body/head {}", variant, model,
						java.util.Arrays.toString(costs));
				h.assertTrue(costs[1] <= costs[0] && costs[2] <= costs[0] && costs[3] <= costs[2],
						"weak point and rear hits should not cost more ammunition");
			}
		}
		h.succeed();
	}

	@GameTest(maxTicks = 40)
	public void shouldersConvergeAtReticleWithoutFiringFromCover(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		dev.g2xmc.player.Profiles.get(p).active = "mmj";
		Zombie mob = helper.spawn(EntityTypes.ZOMBIE, 3, 2, 6);
		mob.setNoAi(true);
		var center = mob.position();
		p.setPos(center.x, center.y, center.z - 5);
		p.setYRot(0);
		p.setXRot(0);
		var wall = p.blockPosition().above().south();
		for (int side : new int[]{127, -127}) {
			for (int depth : new int[]{2, 5}) {
				mob.setPos(p.getX() + Math.copySign(.72, side), p.getY(), p.getZ() + depth);
				mob.setHealth(20);
				Hitscan.fireWithFalloff(p, 2, 10, 0, 1, 0, 0, AmmoKind.DEF, -1, 0, 0);
				helper.assertTrue(mob.getHealth() == 20, "eye ray should miss off-axis mob");
				Hitscan.fireWithFalloff(p, 2, 10, 0, 1, 0, 0, AmmoKind.DEF, -1, 0, side);
				helper.assertTrue(mob.getHealth() < 20, "reticle missed side " + side + " depth " + depth);
			}
			p.level().setBlockAndUpdate(wall, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
			mob.setHealth(20);
			Hitscan.fireWithFalloff(p, 2, 10, 0, 1, 0, 0, AmmoKind.DEF, -1, 0, side);
			helper.assertTrue(mob.getHealth() == 20, "camera must not shoot around a corner");
			p.level().setBlockAndUpdate(wall, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void turnBudgetIsSharedByFireAndShoulderAndDoesNotResetOnSwap(GameTestHelper h) {
		var p = h.makeMockServerPlayerInLevel();
		var profile = dev.g2xmc.player.Profiles.get(p);
		var rifle = GunState.create("rf");
		var other = GunState.create("smg");
		profile.loadout = profile.loadout.with(0, rifle).with(1, other);
		p.setPos(Vec3.atCenterOf(h.absolutePos(new net.minecraft.core.BlockPos(3, 4, 3))));
		p.setYRot(0);
		p.setXRot(0);
		CombatState.set(p.getUUID(), true);
		WeaponSwap.equip(p, 0);
		var initial = WeaponAimState.advanceOnce(p, rifle, 0, 0);
		p.setYRot(90);
		h.runAfterDelay(1, () -> {
			try {
				var shot = WeaponAimState.advanceOnce(p, rifle, 0, 127);
				double turn = Math.toDegrees(Math.acos(shot.forward().dot(initial.forward())));
				h.assertTrue(Math.abs(turn - 13.832) < .01, "rifle must only advance one tick: " + turn);
				WeaponAimState.shoulder(p, 0, -127);
				h.assertTrue(WeaponAimState.advanceOnce(p, rifle, 0, -127).forward().equals(shot.forward()), "repeat");
				WeaponSwap.equip(p, 1);
				h.assertTrue(WeaponAimState.advanceOnce(p, other, 1, 0).forward().equals(shot.forward()), "swap");
				WeaponAimState.clear(p);
				h.assertTrue(WeaponAimState.advanceOnce(p, other, 1, 0).forward().dot(p.getLookAngle()) > .9, "fresh life");
			} finally {
				WeaponAimState.clear(p);
				WeaponSwap.clear(p.getUUID());
				CombatState.clear(p.getUUID());
			}
			h.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void everyBarrelStopsAtCoverAndTracksBothShoulders(GameTestHelper h) {
		var p = h.makeMockServerPlayerInLevel();
		var target = h.spawn(EntityTypes.ZOMBIE, 3, 2, 6);
		target.setNoAi(true);
		p.setPos(target.getX(), target.getY(), target.getZ()-4);
		p.setYRot(0);
		p.setXRot(0);
		Vec3 eye = p.getEyePosition();
		var wall = p.blockPosition().above().south();
		for (String model : new String[]{"ar","smg","rf","shotgun","lmg","light_pistol","pistol_heavy","camera","revolve"}) {
			for (int side : new int[]{0,-127,127}) {
				target.setPos(p.getX() + .72*side/127, p.getY(), p.getZ()+4);
				Vec3 goal = Hitscan.aimPoint(p, side);
				var axes = HandheldAim.advance(null, eye, 0, false, model, goal, 0);
				for (boolean left : new boolean[]{true, false}) {
					var m = axes.muzzle(eye, 0, false, model, left);
					var preview = Hitscan.preview(p, m);
					h.assertTrue(preview.hit() && preview.point().distanceTo(goal) < .001, "steady " + model + side);
					var low = HandheldAim.advance(null, eye, 0, true, model, goal, 0).muzzle(eye, 0, true, model, left);
					h.assertTrue(Hitscan.preview(p, low).point().distanceTo(goal) < .001, "low " + model + side);
					var turn = HandheldAim.advance(axes, eye, 90, false, model, eye.add(-20,0,0),
							dev.g2xmc.data.GameplayData.weapon(model).mc().ergonomics());
					h.assertTrue(turn.right().x > -.94, "instant turn " + model);
					p.level().setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
					var blocked = Hitscan.preview(p, m);
					h.assertTrue(blocked.hit() && blocked.point().distanceTo(eye) < 1.2, "wall " + model);
					if (HandheldAim.barrel(model) > .7) h.assertTrue(blocked.blocked(), "inside barrel " + model);
					p.level().setBlockAndUpdate(wall, Blocks.AIR.defaultBlockState());
				}
			}
		}
		h.succeed();
	}

	@GameTest(maxTicks = 40)
	public void lowSlabCatchesBarrelBelowClearEyeAndPointBlankStillHits(GameTestHelper h) {
		var p = h.makeMockServerPlayerInLevel();
		var target = h.spawn(EntityTypes.ZOMBIE, 3, 2, 6);
		target.setNoAi(true);
		p.setPos(target.getX(), target.getY(), target.getZ()-4);
		p.setYRot(0);
		p.setXRot(0);
		Vec3 eye = p.getEyePosition();
		var wall = p.blockPosition().above().south();
		var axes = HandheldAim.advance(null, eye, 0, false, "rf", Hitscan.aimPoint(p, 0), 31);
		var m = axes.muzzle(eye, 0, false, "rf", false);
		for (var block : new net.minecraft.world.level.block.Block[]{Blocks.STONE_SLAB, Blocks.OAK_FENCE}) {
			if (block == Blocks.OAK_FENCE) {
				// Centre the offset barrel on the narrow fence post.
				Vec3 origin = eye.add(.24, 0, 0);
				m = new HandheldAim.Axes(new Vec3(0,0,1), new Vec3(0,0,1)).muzzle(origin, 0, false, "rf", false);
			}
			p.level().setBlockAndUpdate(wall, block.defaultBlockState());
			if (block == Blocks.STONE_SLAB) h.assertTrue(Hitscan.clear(p, eye, eye.add(0,0,3)), "eye sees over slab");
			h.assertTrue(Hitscan.preview(p, m).blocked(), "barrel cannot tunnel through " + block);
			Hitscan.fireWithFalloff(p, 2, 10, 0, 1, 0, 0, AmmoKind.DEF, -1, 0, 0, m);
			h.assertTrue(target.getHealth() == 20, "cover leaked");
		}
		p.level().setBlockAndUpdate(wall, Blocks.AIR.defaultBlockState());
		target.setPos(p.getX(), p.getY(), p.getZ()+.55);
		Hitscan.fireWithFalloff(p, 2, 10, 0, 1, 0, 0, AmmoKind.DEF, -1, 0, 0, m);
		h.assertTrue(target.getHealth() < 20, "point blank target behind muzzle");
		h.succeed();
	}

	@GameTest(maxTicks = 40)
	public void blockedLensCannotExposeTargetsEvenWithADoubleShot(GameTestHelper h) {
		var p = h.makeMockServerPlayerInLevel();
		dev.g2xmc.player.Profiles.get(p).active = "aya";
		var target = h.spawn(EntityTypes.ZOMBIE, 3, 2, 6);
		target.setNoAi(true);
		p.setPos(target.getX(), target.getY(), target.getZ()-3.65);
		p.setYRot(0);
		p.setXRot(0);
		var wall = p.blockPosition().above().south();
		Vec3 eye = p.getEyePosition();
		var axes = HandheldAim.advance(null, eye, 0, false, "camera", Hitscan.aimPoint(p, 0), 90);
		var lens = axes.muzzle(eye, 0, false, "camera", false);
		p.level().setBlockAndUpdate(wall, Blocks.STONE_SLAB.defaultBlockState());
		h.assertTrue(!Hitscan.clearLens(p, lens), "lens inside slab");
		h.assertTrue(dev.g2xmc.skill.AyaKit.camera(p, true, 0, lens), "accepted flash");
		h.assertTrue(target.getHealth() == 20, "flash bypassed wall");
		h.succeed();
	}

	@GameTest(maxTicks = 40)
	public void pairedRevolversAlternateOnlyWhenARealRoundLeaves(GameTestHelper h) {
		var one = h.makeMockServerPlayerInLevel();
		var two = h.makeMockServerPlayerInLevel();
		try {
			for (var player : new ServerPlayer[]{one,two}) {
				var profile = dev.g2xmc.player.Profiles.get(player);
				profile.active = "ten";
				profile.loadout = profile.loadout.with(2, GunState.create("revolve"));
				CombatState.set(player.getUUID(), true);
				WeaponSwap.equip(player, 2);
				player.setYRot(0);
				player.setXRot(0);
				profile.loadout.get(2).setMagazine(6);
				var left = WeaponAimState.advanceOnce(player, profile.loadout.get(2), 2, 0);
				h.assertTrue(left.pivot().x > player.getX(), "each player starts left");
			}
			var gun = WeaponSlots.loadout(one).get(2);
			h.assertTrue(WeaponSlots.fire(one, 2, 127) && gun.magazine() == 5, "accepted first shot");
			h.assertTrue(!WeaponSlots.fire(one, 2, -127) && gun.magazine() == 5, "cadence");
			gun.setMagazine(0);
			h.assertTrue(!WeaponActions.shoot((net.minecraft.server.level.ServerLevel)one.level(), one,
					gun, gun.definition(), false, 2, -127), "empty");
			h.assertTrue(WeaponAimState.advanceOnce(one,gun,2,-127).pivot().x < one.getX(), "still right");
			h.assertTrue(WeaponAimState.advanceOnce(two,WeaponSlots.loadout(two).get(2),2,-127).pivot().x > two.getX(),
					"other player did not fire");
		} finally {
			for (var player : new ServerPlayer[]{one,two}) {
				WeaponAimState.clear(player);
				WeaponSwap.clear(player.getUUID());
				CombatState.clear(player.getUUID());
				FireRateGate.clear(player.getUUID());
				Recoil.clear(player.getUUID());
			}
		}
		h.succeed();
	}

	@GameTest(maxTicks = 40)
	public void eachGunHitsTheNearTargetOnceThenCoverAbsorbsTheRound(GameTestHelper h) {
		var p = h.makeMockServerPlayerInLevel();
		var target = h.spawn(EntityTypes.ZOMBIE, 3, 2, 6);
		target.setNoAi(true);
		target.yBodyRot = 180;
		target.setYHeadRot(180);
		target.getAttribute(Attributes.ARMOR).setBaseValue(0);
		p.setPos(target.getX(), target.getY(), target.getZ()-4);
		p.setYRot(0);
		p.setXRot(0);
		Vec3 eye = p.getEyePosition();
		var wall = p.blockPosition().above().south();
		for (String model : new String[]{"ar","smg","rf","shotgun","lmg","light_pistol","pistol_heavy","revolve"}) {
			target.setHealth(20);
			var goal = target.position().add(0,1,0);
			var axes = HandheldAim.advance(null, eye, 0, false, model, goal, 100);
			var m = axes.muzzle(eye, 0, false, model, false);
			p.level().setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
			Hitscan.fireWithFalloff(p, 2, 10, 0, 1, 0, 0, AmmoKind.DEF, -1, 0, 0, m);
			h.assertTrue(target.getHealth() == 20, "covered " + model);
			p.level().setBlockAndUpdate(wall, Blocks.AIR.defaultBlockState());
			Hitscan.fireWithFalloff(p, 2, 10, 0, 1, 0, 0, AmmoKind.DEF, -1, 0, 0, m);
			h.assertTrue(Math.abs(target.getHealth()-18) < .01, "single torso hit " + model + " hp " + target.getHealth());
		}
		h.succeed();
	}

	@GameTest(maxTicks = 40)
	public void pivotInsideSideWallStopsBeforeTheBarrel(GameTestHelper h) {
		var p = h.makeMockServerPlayerInLevel();
		var pos = h.absolutePos(new net.minecraft.core.BlockPos(3, 2, 3));
		p.setPos(pos.getX()+.05, pos.getY(), pos.getZ()+.5);
		var axis = new Vec3(0,0,1);
		var muzzle = new HandheldAim.Axes(axis,axis).muzzle(p.getEyePosition(), 0, false, "ar", false);
		var wall = pos.west().above();
		p.level().setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
		h.assertTrue(Hitscan.clear(p, muzzle.eye(), muzzle.eye().add(0,0,2)), "unobstructed sight");
		var contact = Hitscan.preview(p, muzzle);
		h.assertTrue(contact.blocked() && Math.abs(contact.point().x - pos.getX()) < 1e-5,
				"the eye-to-grip segment must stop at the side wall");
		h.assertTrue(!Hitscan.clearLens(p, muzzle), "lens cannot cross the same wall");
		h.succeed();
	}

	@GameTest(maxTicks = 40)
	public void normalPhotoUsesTheLensAxisAndItsOwnRange(GameTestHelper h) {
		var p = h.makeMockServerPlayerInLevel();
		dev.g2xmc.player.Profiles.get(p).active = "aya";
		var pos = h.absolutePos(new net.minecraft.core.BlockPos(3, 52, 3));
		p.setPos(pos.getX()+.5, pos.getY(), pos.getZ()+.5);
		p.setYRot(90); // The player has already turned left of the shot.
		p.setXRot(0);
		var axis = new Vec3(0,0,1);
		var lens = new HandheldAim.Axes(axis,axis).muzzle(p.getEyePosition(), 90, false, "camera", false);
		double limit = dev.g2xmc.skill.AyaKit.cameraRange(false);
		double edge = Math.acos(dev.g2xmc.skill.AyaKit.cameraMinCos());
		var targets = new java.util.ArrayList<Zombie>();
		try {
			for (double[] sample : new double[][]{{0,limit-.1},{edge-.01,3},{edge+.01,3},{0,limit+.1},{-Math.PI/2,3}}) {
				var mob = h.spawn(EntityTypes.ZOMBIE, 3, 2, 4);
				targets.add(mob);
				mob.setNoAi(true);
				var at = lens.tip().add(Math.sin(sample[0])*sample[1], 0, Math.cos(sample[0])*sample[1]);
				mob.setPos(at.x, at.y-mob.getEyeHeight(), at.z);
			}
			h.assertTrue(dev.g2xmc.skill.AyaKit.camera(p, false, 0, lens), "accepted photo");
			for (int i=0; i<targets.size(); i++)
				h.assertTrue((targets.get(i).getHealth()<20) == (i<2), "lens sample " + i);
		} finally {
			for (var mob : targets) mob.discard();
		}
		h.succeed();
	}

	@GameTest(maxTicks = 40)
	public void everyFirstShotFollowsTheBarrelBeforeItSettles(GameTestHelper h) {
		var p = h.makeMockServerPlayerInLevel();
		dev.g2xmc.player.Profiles.get(p).active = "aya";
		var pos = h.absolutePos(new net.minecraft.core.BlockPos(3, 52, 3));
		p.setPos(pos.getX()+.5, pos.getY(), pos.getZ()+.5);
		p.setYRot(0);
		p.setXRot(0);
		Vec3 eye = p.getEyePosition();
		var centre = h.spawn(EntityTypes.ZOMBIE, 3, 2, 6);
		var path = h.spawn(EntityTypes.ZOMBIE, 3, 2, 4);
		try {
			centre.setNoAi(true);
			path.setNoAi(true);
			centre.setBaby(false);
			path.setBaby(false);
			centre.setPos(eye.x, eye.y-1, eye.z+5);
			var goal = new Vec3(eye.x, eye.y, centre.getBoundingBox().minZ);
			for (var model : new String[]{"light_pistol","pistol_heavy","smg","revolve","ar","shotgun","lmg","rf","camera"}) {
				int e = dev.g2xmc.data.GameplayData.weapon(model).mc().ergonomics();
				boolean left = model.equals("revolve");
				var settled = HandheldAim.advance(null, eye, 0, false, model, goal, e);
				var target = left ? settled.left() : settled.right();
				// A ninety-degree turn, measured at the actual grip for each model.
				var prior = new Vec3(target.z, 0, -target.x).normalize();
				var axes = HandheldAim.advance(new HandheldAim.Axes(prior, prior), eye, 0, false, model, goal, e);
				var first = axes.muzzle(eye, 0, false, model, left);
				double lag = Math.toDegrees(Math.acos(first.forward().dot(target)));
				h.assertTrue(Math.abs(lag - (90 - HandheldAim.degreesPerTick(e))) < 1e-5, "first angle " + model);
				var at = first.pivot().add(first.forward().scale(4));
				path.setPos(at.x, at.y - 1, at.z);
				path.setHealth(20);
				var preview = Hitscan.preview(p, first);
				var expect = path.getBoundingBox().clip(first.tip(), at).orElseThrow();
				h.assertTrue(preview.point().distanceTo(expect) < 1e-6, "path marker " + model);
				if (model.equals("camera")) {
					h.assertTrue(dev.g2xmc.skill.AyaKit.camera(p, false, 0, first), "normal shutter");
				} else {
					Hitscan.fireWithFalloff(p, 2, 10, 0, 1, 0, 0, AmmoKind.DEF, -1, 0, 0, first);
				}
				h.assertTrue(path.getHealth() < 20 && centre.getHealth() == 20, "early shot " + model);
				for (int i = 1; i < 20; i++) axes = HandheldAim.advance(axes, eye, 0, false, model, goal, e);
				var point = Hitscan.preview(p, axes.muzzle(eye, 0, false, model, left)).point();
				h.assertTrue(point.distanceTo(goal) < 1e-6, "settled " + model);
				dev.g2xmc.G2xmc.LOGGER.info("AIM turn {} E={} lag={} settled={} pathError={}", model, e,
						lag, point.distanceTo(goal), preview.point().distanceTo(expect));
			}
		} finally {
			centre.discard();
			path.discard();
		}
		h.succeed();
	}
}
