package dev.g2xmc.skill;

import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;

/**
 * WP6 skill regression: dash collision and protected-target filtering.
 *
 * <p>Pins the server-authoritative behaviour of the real {@link SkillExecutor}:
 * <ul>
 *   <li>wind_dash must not tunnel through a one-block solid wall, and must keep
 *       its six-block reach when nothing is in the way;</li>
 *   <li>wind_blade and shield_bash must neither damage nor knock back a player
 *       that is on the caster's team or when server PvP is disabled, and must
 *       spare allied mobs, while an enemy still takes damage and knockback.</li>
 * </ul>
 *
 * <p>wind_blade stops after three hits, so every method here places at most
 * three in-cone targets; a skipped protected target therefore cannot be hidden
 * by the hit cap.
 */
public final class SkillTargetingGameTest {
	private static final String TEAM = "g2_wp6_skill_team";
	private static final float EPSILON = 1.0E-6F;

	private static void unlock(GameTestHelper helper, ServerPlayer player, String characterId, String skillId) {
		PlayerProfile profile = Profiles.get(player);
		profile.active = characterId;
		profile.current().skillPoints = 100;
		SkillProgression.Result result = SkillProgression.unlock(player, skillId);
		helper.assertTrue(result == SkillProgression.Result.UNLOCKED,
				"unlock " + skillId + " for " + characterId + " must succeed, got " + result);
	}

	private static void resetPlayer(ServerPlayer player) {
		Profiles.set(player, new PlayerProfile());
		player.discard();
	}

	private static Vec3 feet(GameTestHelper helper, int x, int y, int z) {
		BlockPos pos = helper.absolutePos(new BlockPos(x, y, z));
		return new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
	}

	/** The mock's login coordinates are outside the test and may be unloaded or obstructed. */
	public static void faceOpenLane(GameTestHelper helper, ServerPlayer player) {
		Vec3 start = feet(helper, 4, 2, 1);
		player.teleportTo(start.x, start.y, start.z);
		player.setYRot(0.0F);
		player.setXRot(0.0F);
	}

	private static void place(ServerPlayer player, Vec3 position) {
		player.setGameMode(GameType.SURVIVAL);
		player.getAbilities().invulnerable = false;
		player.setInvulnerable(false);
		player.invulnerableTime = 0;
		new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket().handle(player.connection);
		player.teleportTo(position.x, position.y, position.z);
		player.setYRot(0.0F);
		player.setXRot(0.0F);
	}

	private static void joinTeam(GameTestHelper helper, LivingEntity entity) {
		MinecraftServer server = helper.getLevel().getServer();
		var scoreboard = server.getScoreboard();
		var team = scoreboard.getPlayerTeam(TEAM);
		if (team == null) {
			team = scoreboard.addPlayerTeam(TEAM);
		}
		scoreboard.addPlayerToTeam(entity.getScoreboardName(), team);
		helper.assertTrue(team.equals(entity.getTeam()),
				entity.getScoreboardName() + " must be on team " + TEAM);
	}

	private static void leaveTeam(GameTestHelper helper) {
		var scoreboard = helper.getLevel().getServer().getScoreboard();
		var team = scoreboard.getPlayerTeam(TEAM);
		if (team != null) {
			scoreboard.removePlayerTeam(team);
		}
	}

	private static LivingEntity freshTargetCow(GameTestHelper helper, int x, int y, int z) {
		LivingEntity cow = helper.spawn(EntityTypes.COW, x, y, z);
		cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40.0);
		cow.setHealth(cow.getMaxHealth());
		return cow;
	}

	private static void assertUntouched(GameTestHelper helper, LivingEntity target, String label,
			float healthBefore, Vec3 deltaBefore) {
		helper.assertTrue(target.getHealth() == healthBefore,
				label + " must keep its health, was " + healthBefore + " now " + target.getHealth());
		helper.assertTrue(target.getDeltaMovement().subtract(deltaBefore).length() < EPSILON,
				label + " must not be knocked back, delta changed by "
						+ target.getDeltaMovement().subtract(deltaBefore));
	}

	private static void assertEnemyHit(GameTestHelper helper, LivingEntity target, String label,
			float expectedDamage, float healthBefore, Vec3 deltaBefore) {
		float dealt = healthBefore - target.getHealth();
		helper.assertTrue(Math.abs(dealt - expectedDamage) < 0.01F,
				label + " must take " + expectedDamage + ", took " + dealt);
		helper.assertTrue(target.getDeltaMovement().z - deltaBefore.z > 0.3,
				label + " must be knocked back along +Z, delta z was "
						+ (target.getDeltaMovement().z - deltaBefore.z));
	}

	private static void assertEnemyHurt(GameTestHelper helper, LivingEntity target, String label,
			float healthBefore, Vec3 deltaBefore) {
		float dealt = healthBefore - target.getHealth();
		helper.assertTrue(dealt > 1.0F, label + " must be damaged, took " + dealt);
		helper.assertTrue(target.getDeltaMovement().z - deltaBefore.z > 0.3,
				label + " must be knocked back along +Z, delta z was "
						+ (target.getDeltaMovement().z - deltaBefore.z));
	}

	@GameTest(maxTicks = 60)
	public void windDashStopsAtOneBlockSolidWall(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			unlock(helper, player, "aya", "wind_dash");
			Vec3 start = feet(helper, 4, 2, 4);
			place(player, start);
			for (int dx = -1; dx <= 1; dx++) {
				for (int dy = 0; dy <= 2; dy++) {
					helper.setBlock(new BlockPos(4 + dx, 2 + dy, 6), Blocks.STONE);
				}
			}
			BlockPos wall = helper.absolutePos(new BlockPos(4, 2, 6));
			helper.assertTrue(SkillExecutor.cast(player, "wind_dash"), "wind_dash cast failed");
			helper.assertTrue(player.getZ() > start.z + 0.1,
					"wind_dash must still move toward the wall, z " + player.getZ());
			helper.assertTrue(player.getZ() < wall.getZ(),
					"wind_dash crossed the wall: player z " + player.getZ()
							+ " wall min z " + wall.getZ());
			helper.assertTrue(helper.getLevel().getBlockState(player.blockPosition()).isAir(),
					"wind_dash left the player inside the wall at " + player.blockPosition());
		} finally {
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void windDashKeepsSixBlockReachWithoutWall(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			unlock(helper, player, "aya", "wind_dash");
			Vec3 start = feet(helper, 4, 2, 1);
			place(player, start);
			helper.assertTrue(SkillExecutor.cast(player, "wind_dash"), "wind_dash cast failed");
			double dz = player.getZ() - start.z;
			helper.assertTrue(Math.abs(player.getX() - start.x) < 0.05,
					"open-ground dash must stay on the view axis, dx " + (player.getX() - start.x));
			helper.assertTrue(Math.abs(player.getY() - start.y) < 0.05,
					"level dash must not change height, dy " + (player.getY() - start.y));
			helper.assertTrue(Math.abs(dz - 6.0) < 0.01,
					"open-ground wind_dash must keep its 6-block reach, dz " + dz);
		} finally {
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void windBladeSparesTeammateAndAllyWhileEnemyStillTakesDamage(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ServerPlayer teammate = helper.makeMockServerPlayerInLevel();
		try {
			unlock(helper, player, "aya", "wind_blade");
			place(player, feet(helper, 4, 2, 4));
			place(teammate, feet(helper, 3, 2, 6));
			joinTeam(helper, player);
			joinTeam(helper, teammate);
			LivingEntity allyCow = freshTargetCow(helper, 5, 2, 6);
			joinTeam(helper, allyCow);
			LivingEntity enemyCow = freshTargetCow(helper, 4, 2, 6);

			float teammateHealth = teammate.getHealth();
			Vec3 teammateDelta = teammate.getDeltaMovement();
			float allyHealth = allyCow.getHealth();
			Vec3 allyDelta = allyCow.getDeltaMovement();
			float enemyHealth = enemyCow.getHealth();
			Vec3 enemyDelta = enemyCow.getDeltaMovement();

			helper.assertTrue(SkillExecutor.cast(player, "wind_blade"), "wind_blade cast failed");
			assertUntouched(helper, teammate, "same-team player", teammateHealth, teammateDelta);
			assertUntouched(helper, allyCow, "same-team ally mob", allyHealth, allyDelta);
			assertEnemyHit(helper, enemyCow, "enemy mob", SkillChannels.of(player).damage(8.0F), enemyHealth, enemyDelta);
		} finally {
			leaveTeam(helper);
			resetPlayer(player);
			resetPlayer(teammate);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void windBladeSparesPlayerWhenPvpDisabled(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ServerPlayer target = helper.makeMockServerPlayerInLevel();
		MinecraftServer server = helper.getLevel().getServer();
		boolean pvp = helper.getLevel().isPvpAllowed();
		try {
			unlock(helper, player, "aya", "wind_blade");
			place(player, feet(helper, 4, 2, 4));
			place(target, feet(helper, 4, 2, 6));
			LivingEntity enemyCow = freshTargetCow(helper, 5, 2, 6);
			helper.getLevel().getGameRules().set(GameRules.PVP, false, server);

			float targetHealth = target.getHealth();
			Vec3 targetDelta = target.getDeltaMovement();
			float cowHealth = enemyCow.getHealth();
			Vec3 cowDelta = enemyCow.getDeltaMovement();

			helper.assertTrue(SkillExecutor.cast(player, "wind_blade"), "wind_blade cast failed");
			assertUntouched(helper, target, "PvP-disabled player", targetHealth, targetDelta);
			assertEnemyHit(helper, enemyCow, "enemy mob", SkillChannels.of(player).damage(8.0F), cowHealth, cowDelta);
		} finally {
			helper.getLevel().getGameRules().set(GameRules.PVP, pvp, server);
			resetPlayer(player);
			resetPlayer(target);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void windBladeHurtsUnrelatedPlayerWhenPvpEnabled(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ServerPlayer target = helper.makeMockServerPlayerInLevel();
		MinecraftServer server = helper.getLevel().getServer();
		boolean pvp = helper.getLevel().isPvpAllowed();
		try {
			unlock(helper, player, "aya", "wind_blade");
			place(player, feet(helper, 4, 2, 4));
			place(target, feet(helper, 4, 2, 6));
			helper.getLevel().getGameRules().set(GameRules.PVP, true, server);
			helper.assertTrue(player.canHarmPlayer(target) && target.canHarmPlayer(player)
							&& !player.isAlliedTo(target) && player.hasLineOfSight(target)
							&& !target.isInvulnerableTo(helper.getLevel(), player.damageSources().playerAttack(player)),
					"PvP fixture must allow ordinary attacks");
			float targetHealth = target.getHealth();
			Vec3 targetDelta = target.getDeltaMovement();

			helper.assertTrue(SkillExecutor.cast(player, "wind_blade"), "wind_blade cast failed");
			assertEnemyHurt(helper, target, "PvP-enabled unrelated player", targetHealth, targetDelta);
		} finally {
			helper.getLevel().getGameRules().set(GameRules.PVP, pvp, server);
			resetPlayer(player);
			resetPlayer(target);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void shieldBashSparesTeammateAndAllyWhileEnemyStillTakesDamage(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ServerPlayer teammate = helper.makeMockServerPlayerInLevel();
		try {
			unlock(helper, player, "mmj", "shield_bash");
			place(player, feet(helper, 4, 2, 4));
			place(teammate, feet(helper, 3, 2, 6));
			joinTeam(helper, player);
			joinTeam(helper, teammate);
			LivingEntity allyCow = freshTargetCow(helper, 4, 2, 6);
			joinTeam(helper, allyCow);
			LivingEntity enemyCow = freshTargetCow(helper, 5, 2, 6);

			float teammateHealth = teammate.getHealth();
			Vec3 teammateDelta = teammate.getDeltaMovement();
			float allyHealth = allyCow.getHealth();
			Vec3 allyDelta = allyCow.getDeltaMovement();
			float enemyHealth = enemyCow.getHealth();
			Vec3 enemyDelta = enemyCow.getDeltaMovement();

			helper.assertTrue(SkillExecutor.cast(player, "shield_bash"), "shield_bash cast failed");
			assertUntouched(helper, teammate, "same-team player", teammateHealth, teammateDelta);
			assertUntouched(helper, allyCow, "same-team ally mob", allyHealth, allyDelta);
			assertEnemyHit(helper, enemyCow, "enemy mob", SkillChannels.of(player).damage(6.0F), enemyHealth, enemyDelta);
		} finally {
			leaveTeam(helper);
			resetPlayer(player);
			resetPlayer(teammate);
		}
		helper.succeed();
	}
}
