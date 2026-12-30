package dev.g2xmc.skill;

import dev.g2xmc.combat.CombatResources;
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

/** Target filtering through Ten's pulse and Mmj's release, plus Aya's segmented travel. */
public final class SkillTargetingGameTest {
	private static final String TEAM = "g2_wp6_skill_team";
	private static final float EPSILON = 1.0E-6F;

	private static void unlock(GameTestHelper helper, ServerPlayer player, String characterId, String skillId) {
		PlayerProfile profile = Profiles.get(player);
		profile.active = characterId;
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		profile.current().skillPoints = 100;
		SkillProgression.Result result = SkillProgression.unlock(player, skillId);
		helper.assertTrue(result == SkillProgression.Result.UNLOCKED,
				"unlock " + skillId + " for " + characterId + " must succeed, got " + result);
	}

	private static void resetPlayer(ServerPlayer player) {
		KitRuntime.clear(player);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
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
			team.setAllowFriendlyFire(false);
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

	private static void runRoad(GameTestHelper helper, ServerPlayer player) {
		for (int z = 1; z <= 8; z++) {
			helper.setBlock(new BlockPos(4, 1, z), Blocks.STONE);
		}
		var data = (net.minecraft.world.level.storage.ServerLevelData) helper.getLevel().getLevelData();
		long start = data.getGameTime();
		double zBefore = player.getZ();
		// The fresh survival fixture enters combat with 5/20 saturation (25 stamina).
		// Isolate the collision checks from that independent resource gate.
		CombatResources.refillFresh(player);
		helper.assertTrue(CombatResources.stamina(player) >= 30.0, "insufficient fixture stamina");
		try {
			helper.assertTrue(SkillExecutor.cast(player, "aya_active"), "aya_active cast failed");
			for (int i = 1; i <= 16; i++) {
				data.setGameTime(start + i);
				AyaKit.tick(player);
			}
			helper.assertTrue(Math.abs(player.getZ() - zBefore + 2) < 0.01, "must first retreat two blocks");
			for (int i = 17; i <= 19; i++) {
				data.setGameTime(start + i);
				AyaKit.tick(player);
			}
		} finally {
			data.setGameTime(start);
		}
	}

	private static void assertEnemyHit(GameTestHelper helper, LivingEntity target, String label,
			float expectedDamage, float healthBefore, Vec3 deltaBefore) {
		float dealt = healthBefore - target.getHealth();
		helper.assertTrue(Math.abs(dealt - expectedDamage) < 0.01F,
				label + " must take " + expectedDamage + ", took " + dealt);
	}

	private static void assertEnemyHurt(GameTestHelper helper, LivingEntity target, String label,
			float healthBefore, Vec3 deltaBefore) {
		float dealt = healthBefore - target.getHealth();
		helper.assertTrue(dealt > 1.0F, label + " must be damaged, took " + dealt);
	}

	@GameTest(maxTicks = 60)
	public void ayaActiveRejectsLowStaminaBeforeRetreatOrCooldown(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			unlock(helper, player, "aya", "aya_active");
			place(player, feet(helper, 4, 2, 4));
			CombatResources.refillFresh(player);
			helper.assertTrue(CombatResources.spendStamina(player, CombatResources.stamina(player) - 29),
					"set up one unit below the 30 stamina cost");
			Vec3 start = player.position();
			helper.assertFalse(SkillExecutor.cast(player, "aya_active"), "low stamina must reject Q");
			helper.assertTrue(player.position().distanceToSqr(start) < 1e-8
					&& SkillExecutor.remaining(player, "aya_active") == 0
					&& Math.abs(CombatResources.stamina(player) - 29) < 1e-5, "failed cast was not atomic");
			CombatResources.refillFresh(player);
			helper.assertTrue(SkillExecutor.cast(player, "aya_active"), "same player must cast when refilled");
		} finally {
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void ayaActiveStopsAtOneBlockSolidWall(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			unlock(helper, player, "aya", "aya_active");
			Vec3 start = feet(helper, 4, 2, 4);
			place(player, start);
			for (int dx = -1; dx <= 1; dx++) {
				for (int dy = 0; dy <= 2; dy++) {
					helper.setBlock(new BlockPos(4 + dx, 2 + dy, 6), Blocks.STONE);
				}
			}
			BlockPos wall = helper.absolutePos(new BlockPos(4, 2, 6));
			runRoad(helper, player);
			helper.assertTrue(player.getZ() > start.z + 0.1,
					"aya_active must still move toward the wall, z " + player.getZ());
			helper.assertTrue(player.getZ() < wall.getZ(),
					"aya_active crossed the wall: player z " + player.getZ()
							+ " wall min z " + wall.getZ());
			helper.assertTrue(helper.getLevel().getBlockState(player.blockPosition()).isAir(),
					"aya_active left the player inside the wall at " + player.blockPosition());
		} finally {
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void ayaActiveTravelsThreeSegmentsWithoutWall(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			unlock(helper, player, "aya", "aya_active");
			Vec3 start = feet(helper, 4, 2, 3);
			place(player, start);
			runRoad(helper, player);
			double dz = player.getZ() - start.z;
			helper.assertTrue(Math.abs(player.getX() - start.x) < 0.05,
					"open-ground dash must stay on the view axis, dx " + (player.getX() - start.x));
			helper.assertTrue(Math.abs(player.getY() - start.y) < 0.05,
					"level dash must not change height, dy " + (player.getY() - start.y));
			helper.assertTrue(Math.abs(dz - 4.0) < 0.01,
					"open-ground aya_active must travel 6 blocks after a 2-block retreat, dz " + dz);
		} finally {
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void tenActiveSparesTeammateAndAllyWhileEnemyStillTakesDamage(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ServerPlayer teammate = helper.makeMockServerPlayerInLevel();
		try {
			unlock(helper, player, "ten", "ten_active");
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

			helper.assertTrue(SkillExecutor.cast(player, "ten_active"), "ten_active cast failed");
			assertUntouched(helper, teammate, "same-team player", teammateHealth, teammateDelta);
			assertUntouched(helper, allyCow, "same-team ally mob", allyHealth, allyDelta);
			assertEnemyHit(helper, enemyCow, "enemy mob", KitTools.damage(player, 150, false), enemyHealth, enemyDelta);
		} finally {
			leaveTeam(helper);
			resetPlayer(player);
			resetPlayer(teammate);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void tenActiveSparesPlayerWhenPvpDisabled(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ServerPlayer target = helper.makeMockServerPlayerInLevel();
		MinecraftServer server = helper.getLevel().getServer();
		boolean pvp = helper.getLevel().isPvpAllowed();
		try {
			unlock(helper, player, "ten", "ten_active");
			place(player, feet(helper, 4, 2, 4));
			place(target, feet(helper, 4, 2, 6));
			LivingEntity enemyCow = freshTargetCow(helper, 5, 2, 6);
			helper.getLevel().getGameRules().set(GameRules.PVP, false, server);

			float targetHealth = target.getHealth();
			Vec3 targetDelta = target.getDeltaMovement();
			float cowHealth = enemyCow.getHealth();
			Vec3 cowDelta = enemyCow.getDeltaMovement();

			helper.assertTrue(SkillExecutor.cast(player, "ten_active"), "ten_active cast failed");
			assertUntouched(helper, target, "PvP-disabled player", targetHealth, targetDelta);
			assertEnemyHit(helper, enemyCow, "enemy mob", KitTools.damage(player, 150, false), cowHealth, cowDelta);
		} finally {
			helper.getLevel().getGameRules().set(GameRules.PVP, pvp, server);
			resetPlayer(player);
			resetPlayer(target);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void tenActiveHurtsUnrelatedPlayerWhenPvpEnabled(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ServerPlayer target = helper.makeMockServerPlayerInLevel();
		MinecraftServer server = helper.getLevel().getServer();
		boolean pvp = helper.getLevel().isPvpAllowed();
		try {
			unlock(helper, player, "ten", "ten_active");
			place(player, feet(helper, 4, 2, 4));
			place(target, feet(helper, 4, 2, 6));
			helper.getLevel().getGameRules().set(GameRules.PVP, true, server);
			helper.assertTrue(player.canHarmPlayer(target) && target.canHarmPlayer(player)
							&& !player.isAlliedTo(target) && player.hasLineOfSight(target)
							&& !target.isInvulnerableTo(helper.getLevel(), player.damageSources().playerAttack(player)),
					"PvP fixture must allow ordinary attacks");
			float targetHealth = target.getHealth();
			Vec3 targetDelta = target.getDeltaMovement();

			helper.assertTrue(SkillExecutor.cast(player, "ten_active"), "ten_active cast failed");
			assertEnemyHurt(helper, target, "PvP-enabled unrelated player", targetHealth, targetDelta);
		} finally {
			helper.getLevel().getGameRules().set(GameRules.PVP, pvp, server);
			resetPlayer(player);
			resetPlayer(target);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void mmjReleaseSparesTeammateAndAllyWhileEnemyStillTakesDamage(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ServerPlayer teammate = helper.makeMockServerPlayerInLevel();
		try {
			unlock(helper, player, "mmj", "mmj_active");
			place(player, feet(helper, 4, 2, 4));
			place(teammate, feet(helper, 3, 2, 5));
			joinTeam(helper, player);
			joinTeam(helper, teammate);
			LivingEntity allyCow = freshTargetCow(helper, 4, 2, 5);
			joinTeam(helper, allyCow);
			LivingEntity enemyCow = freshTargetCow(helper, 5, 2, 5);

			float teammateHealth = teammate.getHealth();
			Vec3 teammateDelta = teammate.getDeltaMovement();
			float allyHealth = allyCow.getHealth();
			Vec3 allyDelta = allyCow.getDeltaMovement();
			float enemyHealth = enemyCow.getHealth();
			Vec3 enemyDelta = enemyCow.getDeltaMovement();

			helper.assertTrue(SkillExecutor.cast(player, "mmj_active"), "mmj_active cast failed");
			helper.assertTrue(MmjKit.guarding(player), "first press must guard");
			helper.assertTrue(SkillExecutor.cast(player, "mmj_active"), "release must ignore active cooldown");
			helper.assertFalse(MmjKit.guarding(player), "second press must release");
			assertUntouched(helper, teammate, "same-team player", teammateHealth, teammateDelta);
			assertUntouched(helper, allyCow, "same-team ally mob", allyHealth, allyDelta);
			assertEnemyHit(helper, enemyCow, "enemy mob", KitTools.damage(player, 1500, false), enemyHealth, enemyDelta);
		} finally {
			leaveTeam(helper);
			resetPlayer(player);
			resetPlayer(teammate);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void friendlyFireBulletsPerksAndSkillsRespectBothPvpSwitches(GameTestHelper h) {
		friendlyFire(h, false);
	}

	@GameTest(maxTicks = 60)
	public void friendlyFirePerksSurviveCombatMitigation(GameTestHelper h) {
		friendlyFire(h, true);
	}

	private static void friendlyFire(GameTestHelper h, boolean combat) {
		var level = h.getLevel();
		var server = level.getServer();
		var p = h.makeMockServerPlayerInLevel();
		var target = h.makeMockServerPlayerInLevel();
		boolean pvp = level.isPvpAllowed();
		try {
			unlock(h,p,"ten","ten_active");
			place(p,feet(h,4,2,3));
			place(target,feet(h,4,2,5).add(0,.5,0));
			joinTeam(h,p);
			joinTeam(h,target);
			var team = server.getScoreboard().getPlayerTeam(TEAM);
			var perk = dev.g2xmc.data.GameplayData.talents().values().stream()
					.filter(t -> t.number()==112).findFirst().orElseThrow();
			// A combat target goes through the G2 damage pipeline, which cancels vanilla damage
			// and applies the surviving loss itself. Hits must still trigger the attacker's perks.
			dev.g2xmc.combat.CombatState.set(target.getUUID(),combat);
			float hp = target.getHealth();
			for (boolean allowPvp : new boolean[]{false,true}) {
				level.getGameRules().set(GameRules.PVP,allowPvp,server);
				team.setAllowFriendlyFire(!allowPvp);
				dev.g2xmc.combat.Hitscan.fire(p,4,10,0,1,0,0,dev.g2xmc.combat.AmmoKind.FIRE,-1,0);
				h.assertTrue(!target.isOnFire() && target.getHealth()==hp && !KitTools.hit(p,target,1,
						dev.g2xmc.combat.DamageKind.MAGIC), "no damage or ignition through either veto");
			}
			team.setAllowFriendlyFire(true);
			h.assertTrue(p.canHarmPlayer(target), "both PvP switches allow the hit");
			dev.g2xmc.combat.Hitscan.fire(p,4,10,0,1,0,0,dev.g2xmc.combat.AmmoKind.AP,-1,0);
			float base = hp-target.getHealth();
			h.assertTrue(base>0, "enabled friendly fire");
			target.setHealth(hp);
			target.invulnerableTime = 0;
			Profiles.get(p).current().talents.put(perk.id(),3);
			dev.g2xmc.combat.Hitscan.fire(p,4,10,0,1,0,0,dev.g2xmc.combat.AmmoKind.AP,-1,0);
			// #112 adds 9% raw magic. Bare flesh has 1.25 magic efficiency only in combat.
			double magic = base*.09 / (combat ? 1.25 : 1);
			h.assertTrue(Math.abs(hp-target.getHealth()-base-magic)<.001,
					"include the special ammunition bonus, base "+base+" loss "+(hp-target.getHealth()));
			hp = target.getHealth();
			h.assertTrue(SkillExecutor.cast(p,"ten_active") && target.getHealth()<hp, "same-team skill hit");
		} finally {
			dev.g2xmc.combat.CombatState.clear(target.getUUID());
			level.getGameRules().set(GameRules.PVP,pvp,server);
			leaveTeam(h);
			resetPlayer(p);
			resetPlayer(target);
		}
		h.succeed();
	}
}
