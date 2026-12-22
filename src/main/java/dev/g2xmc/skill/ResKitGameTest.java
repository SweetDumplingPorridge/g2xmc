package dev.g2xmc.skill;

import dev.g2xmc.combat.CombatResources;
import dev.g2xmc.entity.Necromorphs;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class ResKitGameTest {

	private static Vec3 feet(GameTestHelper helper, int x, int y, int z) {
		BlockPos pos = helper.absolutePos(new BlockPos(x, y, z));
		return new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
	}

	private static void place(ServerPlayer player, Vec3 position) {
		player.setGameMode(GameType.SURVIVAL);
		player.getAbilities().invulnerable = false;
		player.setInvulnerable(false);
		player.invulnerableTime = 0;
		new ServerboundPlayerLoadedPacket().handle(player.connection);
		player.teleportTo(position.x, position.y, position.z);
		player.setYRot(0.0F);
		player.setYHeadRot(0.0F);
		player.setXRot(0.0F);
	}

	private static void prepareRes(ServerPlayer player) {
		PlayerProfile profile = Profiles.get(player);
		profile.active = "res";
		CharacterState state = profile.current();
		state.stats.put("vit", 282);
		state.stats.put("str", 282);
		state.stats.put("int", 100);
		state.stats.put("dex", 100);
	}

	private static void resetPlayer(ServerPlayer player) {
		ResKit.clear(player);
		ResKit.forget(player);
		Profiles.set(player, new PlayerProfile());
	}

	private static LivingEntity durableTarget(GameTestHelper helper, int x, int y, int z) {
		LivingEntity target = helper.spawn(EntityTypes.COW, x, y, z);
		target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100000.0);
		target.setHealth(100000.0F);
		return target;
	}

	@GameTest(maxTicks = 80)
	public void resQRollsBackAndStunsAggroTarget(GameTestHelper helper) {
		ServerPlayer player = dev.g2xmc.gametest.MockConnection.survival(helper);
		var difficulty = helper.getLevel().getDifficulty();
		try {
			helper.getLevel().getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
			player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
			player.getAbilities().invulnerable = false;
			player.setInvulnerable(false);
			new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket().handle(player.connection);
			prepareRes(player);
			place(player, feet(helper, 4, 2, 5));
			CombatResources.refillFresh(player);
			double staminaBefore = CombatResources.stamina(player);
			int qCooldown = ResKit.cooldownTicks(player, false);

			Mob aggro = helper.spawn(EntityTypes.ZOMBIE, 4, 2, 7);
			aggro.setTarget(player);
			Mob bystander = helper.spawn(EntityTypes.ZOMBIE, 3, 2, 6);
			bystander.setTarget(null);

			Vec3 start = player.position();
			helper.assertTrue(ResKit.cast(player, false), "res Q must cast");
			helper.assertTrue(CombatResources.stamina(player) < staminaBefore,
					"Q must spend stamina, before " + staminaBefore
							+ " after " + CombatResources.stamina(player));
			helper.assertTrue(player.getZ() < start.z - 0.5,
					"Q must roll backwards, z " + player.getZ());
			helper.assertTrue(aggro.getTarget() == null, "Q must drop the aggro target");
			helper.assertTrue(bystander.getTarget() == null, "Q must leave a non-aggro target cleared");

			var aggroBlind = aggro.getEffect(MobEffects.BLINDNESS);
			var bystanderBlind = bystander.getEffect(MobEffects.BLINDNESS);
			helper.assertTrue(aggroBlind != null && aggroBlind.getDuration() >= 59,
					"an aggro target must be stunned 2s + 1s");
			helper.assertTrue(bystanderBlind != null && bystanderBlind.getDuration() >= 39
							&& bystanderBlind.getDuration() < 60,
					"a non-aggro target must be stunned 2s, got "
							+ (bystanderBlind == null ? -1 : bystanderBlind.getDuration()));
			helper.assertTrue(qCooldown > 0 && qCooldown < 1200,
					"INT+DEX must shorten the Q cooldown, got " + qCooldown);
		} finally {
			helper.getLevel().getServer().setDifficulty(difficulty, true);
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void resQRefusesWithoutStamina(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			prepareRes(player);
			place(player, feet(helper, 4, 2, 5));
			CombatResources.refillFresh(player);
			player.getFoodData().setFoodLevel(0);
			CombatResources.refill(player, false);
			helper.assertTrue(CombatResources.stamina(player) < 1.0E-9,
					"stamina fixture must be empty, was " + CombatResources.stamina(player));

			Vec3 before = player.position();
			helper.assertFalse(ResKit.cast(player, false), "Q without stamina must be refused");
			helper.assertTrue(player.position().distanceToSqr(before) < 1.0E-6,
					"a refused Q must not move the player");
		} finally {
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void resQSparesBosses(GameTestHelper helper) {
		ServerPlayer player = dev.g2xmc.gametest.MockConnection.survival(helper);
		var difficulty = helper.getLevel().getDifficulty();
		try {
			helper.getLevel().getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
			player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
			player.getAbilities().invulnerable = false;
			player.setInvulnerable(false);
			new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket().handle(player.connection);
			prepareRes(player);
			place(player, feet(helper, 4, 2, 5));
			CombatResources.refillFresh(player);

			Mob boss = helper.spawn(EntityTypes.ZOMBIE, 4, 2, 7);
			Necromorphs.makeBoss(boss);
			boss.setTarget(player);

			helper.assertTrue(ResKit.cast(player, false), "Q cast failed");
			helper.assertTrue(boss.getEffect(MobEffects.BLINDNESS) == null,
					"a boss must be immune to the flash stun");
			helper.assertTrue(boss.getTarget() == player, "a boss must keep its target");
		} finally {
			helper.getLevel().getServer().setDifficulty(difficulty, true);
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void resRocketDetonatesAtImpactAndRankThreeDoubleFires(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			prepareRes(player);
			place(player, feet(helper, 4, 2, 1));
			helper.setBlock(new BlockPos(4, 2, 7), Blocks.STONE);
			helper.setBlock(new BlockPos(4, 3, 7), Blocks.STONE);

			LivingEntity first = durableTarget(helper, 4, 2, 5);
			float firstBefore = first.getHealth();
			helper.assertTrue(ResKit.cast(player, true, 1), "rank I rocket must cast");
			float firstDealt = firstBefore - first.getHealth();
			helper.assertTrue(firstDealt > 0.0F, "rank I rocket must hit, dealt " + firstDealt);
			first.discard();

			LivingEntity second = durableTarget(helper, 4, 2, 5);
			float secondBefore = second.getHealth();
			helper.assertTrue(ResKit.cast(player, true, 3), "rank III rocket must cast");
			float secondDealt = secondBefore - second.getHealth();
			helper.assertTrue(secondDealt > firstDealt * 1.5F,
					"rank III must double-fire with the stat bonus: "
							+ secondDealt + " vs " + firstDealt);
			helper.assertTrue(ResKit.rocketRange(2) > ResKit.rocketRange(1),
					"rank II must extend the range");
			helper.assertTrue(ResKit.rocketCount(3) == 2, "rank III must fire two rockets");
		} finally {
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void resRocketSelfDamageIsCappedAtRankTwo(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			prepareRes(player);
			place(player, feet(helper, 4, 2, 4));
			player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0);
			player.setHealth(100.0F);
			helper.setBlock(new BlockPos(4, 2, 6), Blocks.STONE);
			helper.setBlock(new BlockPos(4, 3, 6), Blocks.STONE);

			float before = player.getHealth();
			helper.assertTrue(ResKit.cast(player, true, 2), "rank II rocket must cast");
			float lost = before - player.getHealth();
			helper.assertTrue(lost > 0.0F, "a point-blank rocket must hurt the caster");
			helper.assertTrue(lost <= 0.5001F,
					"rank II self damage must be capped at 50 G2 units (0.5 HP), lost " + lost);
		} finally {
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void resSmokeCancelsOneHitAndCoversAllies(GameTestHelper helper) {
		var player = dev.g2xmc.gametest.MockConnection.named(helper, "res-owner");
		var ally = dev.g2xmc.gametest.MockConnection.named(helper, "res-friend");
		var enemy = dev.g2xmc.gametest.MockConnection.named(helper, "res-enemy");
		var board = helper.getLevel().getServer().getScoreboard();
		var team = board.addPlayerTeam("res-smoke");
		board.addPlayerToTeam(player.getScoreboardName(), team);
		board.addPlayerToTeam(ally.getScoreboardName(), team);
		try {
			prepareRes(player);
			place(player, feet(helper, 4, 2, 4));
			place(ally, feet(helper, 4, 2, 5));
			place(enemy, feet(helper, 4, 2, 5));

			helper.assertFalse(ResKit.inSmoke(player), "no smoke yet");
			helper.assertTrue(ResKit.smoke(player), "the first hit must trigger smoke");
			helper.assertTrue(ResKit.inSmoke(player),
					"the cloud is a spatial query that includes its owner");
			helper.assertFalse(ResKit.inSmoke(enemy), "the other side cannot inherit smoke dodge");
			helper.assertTrue(ResKit.inSmoke(ally), "an ally inside the cloud must be covered");
			helper.assertFalse(ResKit.smoke(player), "smoke must stay on cooldown");

			ResKit.clear(player);
			helper.assertFalse(ResKit.inSmoke(player), "clear must drop the cloud");
			helper.assertFalse(ResKit.inSmoke(ally), "clear must drop ally coverage too");
			helper.assertFalse(ResKit.smoke(player), "clear must keep the smoke cooldown");

			ResKit.forget(player);
			helper.assertTrue(ResKit.smoke(player), "forget must allow a fresh world to smoke again");
		} finally {
			board.removePlayerTeam(team);
			resetPlayer(enemy);
			resetPlayer(ally);
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 140)
	public void resSmokeExpiresAfterFiveSeconds(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		prepareRes(player);
		place(player, feet(helper, 4, 2, 4));
		helper.assertTrue(ResKit.smoke(player), "smoke must trigger");
		helper.runAfterDelay(101, () -> {
			ResKit.tick(player);
			helper.assertFalse(ResKit.inSmoke(player), "smoke must expire after 100 ticks");
			resetPlayer(player);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void resKitRefusesOtherCharacters(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			Profiles.get(player).active = "aya";
			CombatResources.refillFresh(player);
			double stamina = CombatResources.stamina(player);
			helper.assertFalse(ResKit.cast(player, false), "Q must be res-only");
			helper.assertFalse(ResKit.cast(player, true, 1), "G must be res-only");
			helper.assertFalse(ResKit.smoke(player), "smoke must be res-only");
			helper.assertTrue(Math.abs(CombatResources.stamina(player) - stamina) < 1.0E-9,
					"a refused kit must not spend stamina");
		} finally {
			resetPlayer(player);
		}
		helper.succeed();
	}
}
