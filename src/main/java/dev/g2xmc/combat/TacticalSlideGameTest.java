package dev.g2xmc.combat;

import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.skill.MmjKit;
import dev.g2xmc.skill.TenKit;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.Vec3;

public final class TacticalSlideGameTest {
	private static final double EPS = 1.0E-6;

	@GameTest(maxTicks = 60)
	public void slidePassesOneBlockHighTunnel(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = arenaPlayer(helper, "mmj", Blocks.STONE, 15);
		helper.setBlock(2, 3, 3, Blocks.STONE);
		helper.setBlock(2, 3, 4, Blocks.STONE);
		BlockPos origin = helper.absolutePos(new BlockPos(0, 0, 0));
		ServerLevelData clock = (ServerLevelData) level.getLevelData();
		long saved = clock.getGameTime();
		try {
			BlockPos inside = helper.absolutePos(new BlockPos(2, 2, 3));
			Vec3 underCeiling = new Vec3(inside.getX() + 0.5, inside.getY(), inside.getZ() + 0.5);
			helper.assertFalse(level.noCollision(player,
					player.getDimensions(Pose.STANDING).makeBoundingBox(underCeiling)),
					"standing must not fit in a one-block gap");
			helper.assertTrue(level.noCollision(player,
					player.getDimensions(Pose.SWIMMING).makeBoundingBox(underCeiling)),
					"slide pose must fit in a one-block gap");
			WeaponSlots.setCombat(player, true);
			CombatResources.refillFresh(player);
			player.setSprinting(true);
			player.setLastClientInput(new Input(true, false, false, false, false, false, false));
			helper.assertTrue(CombatRoll.act(player, true), "slide must start");
			helper.assertTrue(SlideState.sliding(player), "slide must be active");
			helper.assertTrue(player.getPose() == Pose.SWIMMING, "slide must lower the pose");
			helper.assertTrue(player.getEyeHeight() < 1.0, "slide must lower the eye height");
			helper.assertTrue(player.getBoundingBox().getYsize() < 1.0,
					"low pose must shrink the hitbox before entering the tunnel");

			int ticks = SlideMotion.actionTicks(player, true);
			boolean insideTunnel = false;
			for (int i = 1; i < ticks; i++) {
				clock.setGameTime(saved + i);
				Vec3 step = slideStep(player, level);
				player.setOnGround(true);
				CombatRoll.tick(player);
				double relZ = player.getZ() - origin.getZ();
				helper.assertTrue(step.lengthSqr() > 1.0E-6,
						"slide curve must advance on active tick " + i);
				if (relZ > 3.3 && relZ < 4.6) {
					insideTunnel = true;
					helper.assertTrue(level.getBlockState(BlockPos.containing(player.getX(),
							player.getY() + 1.5, player.getZ())).is(Blocks.STONE),
							"player must be inside the one-block tunnel");
				}
			}
			clock.setGameTime(saved + ticks);
			Vec3 last = slideStep(player, level);
			helper.assertTrue(last.lengthSqr() > 1.0E-6, "last curve tick must still move");
			double finalZ = player.getZ() - origin.getZ();
			helper.assertTrue(finalZ > 5.4, "slide must clear both ceiling blocks, was " + finalZ);
			player.setOnGround(true);
			CombatRoll.tick(player);
			helper.assertTrue(insideTunnel, "slide must pass under the tunnel ceiling");
			helper.assertFalse(SlideState.sliding(player), "slide must finish at its duration");
			helper.assertTrue(player.getPose() == Pose.STANDING, "cleared tunnel must restore standing");
			helper.assertTrue(player.getBoundingBox().getYsize() > 1.5, "standing hitbox must return");
			helper.assertFalse(CombatRoll.isProtected(player), "slide protection must end with the slide");
			helper.assertTrue(CombatRoll.protectionRemaining(player) == 0,
					"slide protection must not be extended while moving through the tunnel");
		} finally {
			clock.setGameTime(saved);
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void slideEndingUnderLowCeilingStaysProneWithoutNewProtection(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = arenaPlayer(helper, "mmj", Blocks.STONE, 4);
		helper.setBlock(2, 3, 2, Blocks.STONE);
		ServerLevelData clock = (ServerLevelData) level.getLevelData();
		long saved = clock.getGameTime();
		try {
			WeaponSlots.setCombat(player, true);
			CombatResources.refillFresh(player);
			player.setSprinting(true);
			player.setLastClientInput(new Input(true, false, false, false, false, false, false));
			helper.assertTrue(CombatRoll.act(player, true), "slide under the low ceiling must start");
			helper.assertTrue(SlideState.sliding(player), "slide must be active");
			int protect = ServerConfig.current().combat().roll().slideInvulnerableTicks();
			clock.setGameTime(saved + protect - 1);
			CombatRoll.tick(player);
			helper.assertTrue(SlideState.sliding(player), "low ceiling must not stop the slide early");
			helper.assertTrue(CombatRoll.isProtected(player), "last protected tick must remain protected");
			helper.assertTrue(CombatRoll.protectionRemaining(player) == 1,
					"last protected tick must have one tick left, was " + CombatRoll.protectionRemaining(player));

			clock.setGameTime(saved + protect);
			CombatRoll.tick(player);
			helper.assertTrue(SlideState.sliding(player), "slide must still be running after protection ends");
			helper.assertFalse(CombatRoll.isProtected(player),
					"protection must expire on schedule under a low ceiling");
			helper.assertTrue(CombatRoll.protectionRemaining(player) == 0, "expired protection must report zero");
			helper.assertTrue(player.getPose() == Pose.SWIMMING, "low ceiling must keep the low pose");

			clock.setGameTime(saved + SlideMotion.SLIDE_TICKS);
			CombatRoll.tick(player);
			helper.assertFalse(SlideState.sliding(player), "slide duration must end under the ceiling");
			helper.assertTrue(SlideState.prone(player), "finishing under a low ceiling must stay prone");
			helper.assertTrue(SlideState.busy(player), "prone recovery must block another action");
			helper.assertTrue(player.getPose() == Pose.SWIMMING, "prone must keep the low hitbox");
			helper.assertTrue(player.getEyeHeight() < 1.0, "prone must keep the low eye height");
			helper.assertTrue(player.getBoundingBox().getYsize() < 1.0, "prone must keep the shrunken hitbox");
			helper.assertFalse(CombatRoll.isProtected(player), "prone recovery must not renew protection");
			helper.assertTrue(CombatRoll.protectionRemaining(player) == 0, "prone recovery must not add protection");

			clock.setGameTime(saved + SlideMotion.SLIDE_TICKS + 40);
			CombatRoll.tick(player);
			helper.assertTrue(SlideState.prone(player), "prone must hold while the ceiling remains");
			helper.assertTrue(SlideState.busy(player), "prone must stay busy while the ceiling remains");
			helper.assertTrue(CombatRoll.protectionRemaining(player) == 0, "prone must never renew protection");
			helper.assertTrue(player.getPose() == Pose.SWIMMING, "prone must keep the low pose until headroom");
		} finally {
			clock.setGameTime(saved);
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void iceCliffSlideProtectionExpiresOnSchedule(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = arenaPlayer(helper, "mmj", Blocks.ICE, 2);
		for (int x = 1; x <= 4; x++) {
			for (int z = 3; z <= 4; z++) {
				for (int y = 1; y <= 4; y++) {
					helper.setBlock(x, y, z, Blocks.AIR);
				}
			}
		}
		ServerLevelData clock = (ServerLevelData) level.getLevelData();
		long saved = clock.getGameTime();
		try {
			WeaponSlots.setCombat(player, true);
			CombatResources.refillFresh(player);
			player.setSprinting(true);
			player.setLastClientInput(new Input(true, false, false, false, false, false, false));
			helper.assertTrue(CombatRoll.act(player, true), "ice slide must start");
			helper.assertTrue(SlideMotion.onIce(player), "start must be on ice");
			int protect = ServerConfig.current().combat().roll().slideInvulnerableTicks();
			helper.assertTrue(CombatRoll.protectionRemaining(player) == protect,
					"slide must start with the configured protection window, was "
							+ CombatRoll.protectionRemaining(player));

			clock.setGameTime(saved + 1);
			CombatRoll.tick(player);
			helper.assertTrue(SlideState.sliding(player), "grounded ice tick must keep the slide");
			helper.assertTrue(CombatRoll.protectionRemaining(player) == protect - 1,
					"grounded ice tick must count down protection, was " + CombatRoll.protectionRemaining(player));

			clock.setGameTime(saved + 2);
			// With the longer, slower slide the first step is still on the ice.
			slideStep(player, level);
			slideStep(player, level);
			player.setOnGround(false);
			double speedBefore = Math.hypot(player.getDeltaMovement().x, player.getDeltaMovement().z);
			CombatRoll.tick(player);
			helper.assertTrue(SlideState.sliding(player), "leaving the ice edge must keep the slide state");
			helper.assertTrue(Math.abs(Math.hypot(player.getDeltaMovement().x, player.getDeltaMovement().z)
					- speedBefore) < EPS, "airborne cliff slide must not add speed");

			clock.setGameTime(saved + protect - 1);
			CombatRoll.tick(player);
			helper.assertTrue(SlideState.sliding(player),
					"slide must still be airborne at the last protected tick");
			helper.assertTrue(CombatRoll.isProtected(player),
					"last protected tick over the cliff must stay protected");
			helper.assertTrue(CombatRoll.protectionRemaining(player) == 1,
					"last protected tick must have one tick left, was " + CombatRoll.protectionRemaining(player));

			clock.setGameTime(saved + protect);
			CombatRoll.tick(player);
			helper.assertTrue(SlideState.sliding(player), "slide must stay active until landing");
			helper.assertFalse(CombatRoll.isProtected(player), "cliff fall must not extend protection");
			helper.assertTrue(CombatRoll.protectionRemaining(player) == 0, "expired cliff protection must report zero");

			helper.setBlock(2, 1, 4, Blocks.STONE);
			BlockPos landing = helper.absolutePos(new BlockPos(2, 1, 4));
			player.setPos(landing.getX() + 0.5, landing.getY() + 1.0, landing.getZ() + 0.5);
			clock.setGameTime(saved + protect + 1);
			CombatRoll.tick(player);
			helper.assertFalse(SlideState.sliding(player), "landing off the cliff must end the slide");
			helper.assertTrue(Math.hypot(player.getDeltaMovement().x, player.getDeltaMovement().z) < EPS,
					"landing must stop the horizontal slide");
			helper.assertTrue(player.getPose() == Pose.STANDING, "landing must restore standing");
			helper.assertFalse(CombatRoll.isProtected(player), "landing must not renew protection");
			helper.assertTrue(CombatRoll.protectionRemaining(player) == 0, "landing must not add protection");
		} finally {
			clock.setGameTime(saved);
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void slideCurveSlowsAndAyaExtendsTheDistance(GameTestHelper helper) {
		ServerPlayer player = arenaPlayer(helper, "mmj", Blocks.STONE, 14);
		WeaponSlots.setCombat(player, true);
		try {
			double mmjDistance = measureSlide(helper, player, "mmj");
			double ayaDistance = measureSlide(helper, player, "aya");
			helper.assertTrue(mmjDistance > ServerConfig.current().combat().roll().slideSpeed(),
					"slide must travel farther than one first-tick impulse, was " + mmjDistance);
			helper.assertTrue(ayaDistance > mmjDistance,
					"aya must extend the slide distance, was " + ayaDistance + " vs " + mmjDistance);
			double ratio = ayaDistance / mmjDistance;
			helper.assertTrue(Math.abs(ratio - 43.0 / 37.0) < 0.01,
					"aya slide distance must be about 16% longer, ratio was " + ratio);
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	private static double measureSlide(GameTestHelper helper, ServerPlayer player, String id) {
		ServerLevel level = helper.getLevel();
		ServerLevelData clock = (ServerLevelData) level.getLevelData();
		BlockPos corner = helper.absolutePos(new BlockPos(2, 2, 2));
		long saved = clock.getGameTime();
		try {
			Profiles.get(player).active = id;
			CombatRoll.clear(player.getUUID());
			CombatResources.refillFresh(player);
			player.setPos(corner.getX() + 0.5, corner.getY(), corner.getZ() + 0.5);
			player.setYRot(0.0f);
			player.setYHeadRot(0.0f);
			player.setXRot(0.0f);
			player.setOnGround(true);
			player.setDeltaMovement(Vec3.ZERO);
			player.setSprinting(true);
			player.setLastClientInput(new Input(true, false, false, false, false, false, false));
			helper.assertTrue(CombatRoll.act(player, true), "slide must start for " + id);
			int ticks = SlideMotion.actionTicks(player, true);
			double distance = 0.0;
			for (int i = 1; i < ticks; i++) {
				clock.setGameTime(saved + i);
				distance += slideStep(player, level).length();
				player.setOnGround(true);
				CombatRoll.tick(player);
			}
			clock.setGameTime(saved + ticks);
			distance += slideStep(player, level).length();
			player.setOnGround(true);
			CombatRoll.tick(player);
			helper.assertFalse(SlideState.sliding(player), "slide must finish for " + id);
			return distance;
		} finally {
			clock.setGameTime(saved);
			player.setSprinting(false);
		}
	}

	private static ServerPlayer arenaPlayer(GameTestHelper helper, String id, Block floor, int floorZ) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.setOnGround(true);
		player.getInventory().clearContent();
		Profiles.get(player).active = id;
		Profiles.get(player).loadout = WeaponLoadout.empty();
		for (int x = 1; x <= 4; x++) {
			for (int z = 1; z <= floorZ; z++) {
				helper.setBlock(x, 1, z, floor);
				for (int y = 2; y <= 4; y++) {
					helper.setBlock(x, y, z, Blocks.AIR);
				}
			}
		}
		BlockPos corner = helper.absolutePos(new BlockPos(2, 2, 2));
		player.setPos(corner.getX() + 0.5, corner.getY(), corner.getZ() + 0.5);
		player.setYRot(0.0f);
		player.setYHeadRot(0.0f);
		player.setXRot(0.0f);
		player.setOnGround(true);
		player.setDeltaMovement(Vec3.ZERO);
		return player;
	}

	private static Vec3 slideStep(ServerPlayer player, ServerLevel level) {
		Vec3 motion = player.getDeltaMovement();
		Vec3 step = new Vec3(motion.x, 0.0, motion.z);
		var box = player.getBoundingBox();
		Vec3 clipped = Entity.collideBoundingBox(player, step, box, level,
				level.getEntityCollisions(player, box.expandTowards(step)));
		player.setPos(player.getX() + clipped.x, player.getY(), player.getZ() + clipped.z);
		return clipped;
	}

	private static void cleanup(ServerPlayer player) {
		QuickMelee.clear(player.getUUID());
		CombatRoll.clear(player.getUUID());
		WeaponSlots.setCombat(player, false);
		CombatResources.clear(player.getUUID());
		MmjKit.clear(player);
		TenKit.clear(player);
		Profiles.set(player, new PlayerProfile());
		player.discard();
	}
}
