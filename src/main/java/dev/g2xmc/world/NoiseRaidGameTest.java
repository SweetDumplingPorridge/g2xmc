package dev.g2xmc.world;

import com.mojang.authlib.GameProfile;
import dev.g2xmc.entity.NecromorphMob;
import dev.g2xmc.hearing.AlertState;
import dev.g2xmc.hearing.HearingController;
import dev.g2xmc.noise.NoiseBus;
import dev.g2xmc.noise.NoiseEvent;
import dev.g2xmc.noise.NoiseKind;
import dev.g2xmc.world.camp.CampPurchases;
import dev.g2xmc.world.camp.CampSavedData;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A shared area in an isolated vertical slice. No wall-clock or random patrol rolls. */
public final class NoiseRaidGameTest {
	private static ServerPlayer join(ServerLevel level, BlockPos pos, String name) {
		var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
		var player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
		var connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
		player.setGameMode(GameType.SURVIVAL);
		player.setPos(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
		return player;
	}

	private static List<Mob> around(ServerLevel level, BlockPos pos) {
		return level.getEntitiesOfClass(Mob.class, AABB.ofSize(Vec3.atCenterOf(pos), 80, 16, 80),
				mob -> mob instanceof NecromorphMob);
	}

	private static void fire(ServerPlayer player, int count, double factor) {
		for (int i = 0; i < count; i++) {
			NoiseBus.emit((ServerLevel) player.level(), NoiseEvent.ofPlayer(player, NoiseKind.FIRE, 1, factor));
		}
	}

	@GameTest(maxTicks = 80)
	public void campAndSafetyRulesApplyBeforeArrivals(GameTestHelper helper) {
		var level = helper.getLevel();
		var server = level.getServer();
		var original = CampPurchases.data(server);
		var camps = new CampSavedData();
		var pos = helper.absolutePos(new BlockPos(2, 1, 2)).atY(240);
		var existing = level.removeAttached(NoiseHordes.AREAS);
		boolean spawn = level.getGameRules().get(GameRules.SPAWN_MOBS);
		var difficulty = level.getDifficulty();
		var player = join(level, pos, "silent-camp");
		try {
			server.setDifficulty(Difficulty.NORMAL, true);
			level.getGameRules().set(GameRules.SPAWN_MOBS, true, server);
			server.getDataStorage().set(CampSavedData.TYPE, camps);
			var camp = camps.registerCamp(level.dimension(), pos.getX(), pos.getY(), pos.getZ());
			fire(player, 20, 1);
			helper.assertTrue(level.getAttached(NoiseHordes.AREAS) == null, "active camps do not charge hordes");
			helper.assertTrue(!NoiseHordes.safeArrival(level, pos.east(16), true), "no spawning inside camp");
			camps.setCampActive(camp.campId(), false);
			helper.assertTrue(NoiseHordes.safeArrival(level, pos.east(16), true), "inactive camp has no protection");
			helper.assertTrue(!NoiseHordes.safeArrival(level, pos.east(7), true), "not next to a player");
			player.setGameMode(GameType.SPECTATOR);
			helper.assertTrue(!NoiseHordes.vulnerable(player), "spectators never attract patrols");
			player.setGameMode(GameType.SURVIVAL);
			server.setDifficulty(Difficulty.PEACEFUL, true);
			fire(player, 20, 1);
			helper.assertTrue(level.getAttached(NoiseHordes.AREAS) == null, "peaceful has no horde");
			server.setDifficulty(Difficulty.NORMAL, true);
			fire(player, 20, 1);
			helper.assertTrue(level.getAttached(NoiseHordes.AREAS) != null, "ordinary survival noise registered");
			NoiseHordes.tick(level);
			helper.assertTrue(around(level, pos).isEmpty(), "nowhere to stand in midair");
		} finally {
			player.disconnect();
			server.getPlayerList().remove(player);
			level.removeAttached(NoiseHordes.AREAS);
			if (existing != null) level.setAttached(NoiseHordes.AREAS, existing);
			level.getGameRules().set(GameRules.SPAWN_MOBS, spawn, server);
			server.setDifficulty(difficulty, true);
			server.getDataStorage().set(CampSavedData.TYPE, original);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void twoShootersOneAlarmWithDelayedReinforcements(GameTestHelper helper) {
		var level = helper.getLevel();
		var server = level.getServer();
		long clock = level.getDefaultClockTime();
		var difficulty = level.getDifficulty();
		var rules = level.getGameRules();
		boolean spawn = rules.get(GameRules.SPAWN_MOBS);
		var saved = level.removeAttached(NoiseHordes.AREAS);
		var pos = helper.absolutePos(new BlockPos(2, 1, 2)).atY(265);
		var floor = BlockPos.betweenClosed(pos.offset(-27, -1, -27), pos.offset(27, -1, 27));
		var roof = BlockPos.betweenClosed(pos.offset(-2, 4, -2), pos.offset(2, 4, 2));
		var one = join(level, pos, "noise-one");
		var two = join(level, pos.east(2), "noise-two");
		try {
			server.setDifficulty(Difficulty.NORMAL, true);
			helper.setTime(18000L);
			rules.set(GameRules.SPAWN_MOBS, false, server);
			fire(one, 10, 1);
			helper.assertTrue(level.getAttached(NoiseHordes.AREAS) == null, "mob spawning disabled");
			rules.set(GameRules.SPAWN_MOBS, true, server);
			one.setGameMode(GameType.CREATIVE);
			fire(one, 10, 1);
			one.setGameMode(GameType.SURVIVAL);
			NoiseBus.emit(level, one.position(), NoiseKind.EXPLOSION, 16);
			NoiseBus.emit(level, NoiseEvent.ofPlayer(one, NoiseKind.HURT, 20));
			helper.assertTrue(level.getAttached(NoiseHordes.AREAS) == null, "no creative, ambient or damage feedback");
			for (var tile : floor) level.setBlock(tile, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
			helper.assertTrue(!NoiseHordes.enclosed(level, pos), "open sky uses outdoor howl");
			for (var tile : roof) level.setBlock(tile, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
			helper.assertTrue(NoiseHordes.enclosed(level, pos), "roof uses reflected howl");
			fire(one, 6, .5);
			fire(two, 1, 1);
			NoiseHordes.tick(level);
			helper.assertTrue(around(level, pos).isEmpty(), "six suppressed shots plus one ordinary stay below five");
			fire(two, 1, 1);
			var clue = two.position();
			two.setPos(clue.x + 3, clue.y, clue.z);
			long now = level.getGameTime();
			NoiseHordes.tick(level, now);
			var first = around(level, pos);
			helper.assertTrue(first.size() == 5, "shared fire should attract first five, got " + first.size());
			for (Mob mob : first) {
				var state = HearingController.state(mob);
				helper.assertTrue(state != null && state.state() == AlertState.SEARCHING
						&& clue.equals(state.navigationPoint()) && mob.getTargetUnchecked() == null,
						"search the last sound, not the shooter");
				helper.assertTrue(mob.distanceTo(one) >= 9 && mob.distanceTo(two) >= 9, "no point-blank arrivals");
			}
			helper.assertTrue(NoiseHordes.available(level, pos, 5) == 0, "live cap includes earlier groups");
			NoiseHordes.tick(level, now + 39);
			helper.assertTrue(around(level, pos).size() == 5, "do not stack the two groups");
			NoiseHordes.tick(level, now + 40);
			helper.assertTrue(around(level, pos).size() == 10, "reinforcements after two seconds");
			fire(one, 32, 1);
			NoiseHordes.tick(level, now + 41);
			helper.assertTrue(around(level, pos).size() == 10, "fight cannot chain another horde");
		} finally {
			for (var mob : around(level, pos)) mob.discard();
			for (var player : List.of(one, two)) {
				player.disconnect();
				server.getPlayerList().remove(player);
			}
			for (var tile : roof) level.setBlock(tile, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
			for (var tile : floor) level.setBlock(tile, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
			helper.setTime(clock);
			rules.set(GameRules.SPAWN_MOBS, spawn, server);
			server.setDifficulty(difficulty, true);
			level.removeAttached(NoiseHordes.AREAS);
			if (saved != null) level.setAttached(NoiseHordes.AREAS, saved);
		}
		helper.succeed();
	}
}
