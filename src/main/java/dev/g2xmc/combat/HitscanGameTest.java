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
}
