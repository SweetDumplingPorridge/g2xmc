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
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A shared area in an isolated vertical slice. No wall-clock or random patrol rolls. */
public final class NoiseRaidGameTest {
	/** The opt-in, two-JVM acceptance harness uses a fixed test chunk. */
	public static void restart(ServerLevel level, boolean reload) {
		var chunk = level.getChunk(0, 0);
		var sample = new HordeCell(7, HordeMotion.Pack.start(13, 227, 10),
				new HordePressure.State(2.25, 3, 905, .25, 3), 4, 2, 3);
		if (reload) {
			if (!sample.equals(chunk.getAttached(HordeField.CELL))) throw new AssertionError("chunk state lost at restart");
			var storm = level.getAttached(HordeStorm.STATE);
			if (storm == null || !storm.warning() || storm.called() || storm.end() != 3600) {
				throw new AssertionError("warning clock lost at restart");
			}
		} else {
			if (chunk.getAttached(HordeField.CELL) != null) throw new AssertionError("expected fresh world");
			chunk.setAttached(HordeField.CELL, sample);
			HordeStorm.begin(level, 0, true);
		}
	}

	/** Other GameTests use the same level at different heights. Restore the column data too. */
	public static void checkOneDeath(GameTestHelper h, BlockPos pos, Runnable strike) {
		var restore = isolate(h.getLevel(), pos);
		try {
			int before = HordeField.potential(h.getLevel(), pos);
			strike.run();
			h.assertTrue(HordeField.potential(h.getLevel(), pos) == before-1, "one death debits the cell once");
		} finally {
			restore.run();
		}
	}

	private static Runnable isolate(ServerLevel level, BlockPos center) {
		var saved = new java.util.HashMap<net.minecraft.world.level.chunk.LevelChunk, HordeCell>();
		for (int x = -4; x <= 4; x++) {
			for (int z = -4; z <= 4; z++) {
				var chunk = level.getChunkSource().getChunkNow((center.getX() >> 4) + x, (center.getZ() >> 4) + z);
				if (chunk != null) saved.put(chunk, chunk.removeAttached(HordeField.CELL));
			}
		}
		return () -> saved.forEach((chunk, cell) -> {
			chunk.removeAttached(HordeField.CELL);
			if (cell != null) chunk.setAttached(HordeField.CELL, cell);
		});
	}

	private static int command(ServerPlayer player, String args) {
		var op = player.createCommandSourceStack().withPermission(net.minecraft.server.permissions.LevelBasedPermissionSet.GAMEMASTER);
		try {
			return op.getServer().getCommands().getDispatcher().execute("g2 " + args, op);
		} catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
			throw new AssertionError(args, e);
		}
	}

	@GameTest(maxTicks = 80)
	public void hordeCommandsDriveTheRealField(GameTestHelper h) {
		var level = h.getLevel();
		var server = level.getServer();
		var pos = h.absolutePos(new BlockPos(2, 1, 2)).atY(210);
		var player = join(level, pos, "horde-debug");
		var restore = isolate(level, pos);
		var raids = level.removeAttached(NoiseHordes.AREAS);
		var difficulty = level.getDifficulty();
		boolean spawn = level.getGameRules().get(GameRules.SPAWN_MOBS);
		var platform = BlockPos.betweenClosed(pos.offset(-27, -1, -27), pos.offset(27, -1, 27));
		try {
			server.setDifficulty(Difficulty.NORMAL, true);
			level.getGameRules().set(GameRules.SPAWN_MOBS, true, server);
			var here = HordeField.loaded(level, HordeField.tile(pos));
			var east = HordeField.loaded(level, HordeField.tile(pos.east(16)));
			h.assertTrue(command(player, "horde status") == 1 && here.getAttached(HordeField.CELL) == null,
					"read-only status on an untouched column");
			h.assertTrue(command(player, "horde noise 1") == 1 && here.getAttached(HordeField.CELL).pressure().noise() > 0,
					"test shots enter normal hearing");
			h.assertTrue(command(player, "horde stock 100") == 1 && command(player, "horde move 22.5") == 1,
					"configure a heading");
			var group = here.getAttached(HordeField.CELL).pack();
			h.assertTrue(group.mass() == 100 && group.angle() == 225, "angle in tenths, not a four-way direction");
			h.assertTrue(command(player, "horde split") == 1, "split into a loaded neighbour");
			var side = here.getAttached(HordeField.CELL).pack();
			h.assertTrue(side.hold() == 3 && side.mass() + east.getAttached(HordeField.CELL).pack().mass() == 100,
					"preserve mass on a real two-column split");
			h.assertTrue(command(player, "horde reset") == 1 && here.getAttached(HordeField.CELL).pressure().noise() == 0,
					"clear sound without losing population");
			h.assertTrue(here.getAttached(HordeField.CELL).pack().equals(side), "keep branch on reset");
			for (var tile : platform) level.setBlock(tile, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
			h.assertTrue(command(player, "horde start") == 1 && !around(level, pos).isEmpty(), "real first wave");
			h.assertTrue(command(player, "horde reset") == 1 && level.getAttached(NoiseHordes.AREAS) == null,
					"no pending reinforcement after reset");
			h.assertTrue(!around(level, pos).isEmpty(), "reset cannot delete living enemies");
			h.assertTrue(command(player, "horde howl") == 1 && command(player, "horde echo") == 1
					&& command(player, "storm siren") == 1, "preview each sound");
			server.setDifficulty(Difficulty.PEACEFUL, true);
			h.assertTrue(command(player, "horde start") == 0, "respect peaceful mode");
		} finally {
			for (var mob : around(level, pos)) mob.discard();
			for (var tile : platform) level.setBlock(tile, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
			player.disconnect();
			server.getPlayerList().remove(player);
			level.removeAttached(NoiseHordes.AREAS);
			if (raids != null) level.setAttached(NoiseHordes.AREAS, raids);
			restore.run();
			level.getGameRules().set(GameRules.SPAWN_MOBS, spawn, server);
			server.setDifficulty(difficulty, true);
		}
		h.succeed();
	}

	@GameTest(maxTicks = 80)
	public void crossingABorderCannotBankTwoWaves(GameTestHelper h) {
		var level = h.getLevel();
		var server = level.getServer();
		var difficulty = level.getDifficulty();
		boolean spawn = level.getGameRules().get(GameRules.SPAWN_MOBS);
		long clock = level.getDefaultClockTime();
		var base = h.absolutePos(new BlockPos(2, 1, 2)).atY(230);
		var pos = new BlockPos(base.getX() & ~15, base.getY(), base.getZ());
		var old = level.removeAttached(NoiseHordes.AREAS);
		var restore = isolate(level, pos);
		var player = join(level, pos, "border-check");
		try {
			server.setDifficulty(Difficulty.NORMAL, true);
			level.getGameRules().set(GameRules.SPAWN_MOBS, true, server);
			h.setTime(18000);
			var east = HordeField.loaded(level, HordeField.tile(pos));
			var west = HordeField.loaded(level, HordeField.tile(pos.west()));
			h.assertTrue(east != null && west != null, "both sides already loaded");
			fire(player, 1, 1);
			long now = level.getGameTime();
			double near = HordeField.read(east, now).pressure().noise();
			double other = HordeField.read(west, now).pressure().noise();
			h.assertTrue(other > near * .99 && other < near, "falloff continuous across seam");
			for (int i = 0; i < 20; i++) {
				player.setPos(pos.getX() + (i % 2 == 0 ? -.5 : .5), pos.getY(), pos.getZ() + .5);
				fire(player, 1, 1);
			}
			h.assertTrue(level.getAttached(NoiseHordes.AREAS).size() == 1, "both chunks share one response");
			h.assertTrue(HordeField.read(east, now).pressure().until() > now
					&& HordeField.read(west, now).pressure().until() > now, "both sides cooling down");
		} finally {
			player.disconnect();
			server.getPlayerList().remove(player);
			level.removeAttached(NoiseHordes.AREAS);
			if (old != null) level.setAttached(NoiseHordes.AREAS, old);
			h.setTime(clock);
			level.getGameRules().set(GameRules.SPAWN_MOBS, spawn, server);
			server.setDifficulty(difficulty, true);
			restore.run();
		}
		h.succeed();
	}

	@GameTest(maxTicks = 80)
	public void onlyTrueNecromorphDeathSpendsStock(GameTestHelper h) {
		var level = h.getLevel();
		var pos = h.absolutePos(new BlockPos(1, 1, 1)).atY(224);
		var restore = isolate(level, pos);
		try {
			var first = NecromorphSpawner.spawn(level, pos, dev.g2xmc.entity.Variant.MELEE, false, false);
			h.assertTrue(first instanceof NecromorphMob, "first body");
			first.discard();
			h.assertTrue(HordeField.potential(level, pos) == 24, "discard does not spend stock");
			var second = NecromorphSpawner.spawn(level, pos, dev.g2xmc.entity.Variant.MELEE, false, false);
			h.assertTrue(second instanceof NecromorphMob, "second body");
			second.kill(level);
			h.assertTrue(HordeField.potential(level, pos) == 23, "environmental death counted exactly once");
			second.discard();
			h.assertTrue(HordeField.potential(level, pos) == 23, "corpse removal cannot double charge");
			var chunk = HordeField.loaded(level, HordeField.tile(pos));
			var saved = chunk.removeAttached(HordeField.CELL);
			var ops = net.minecraft.nbt.NbtOps.INSTANCE;
			chunk.setAttached(HordeField.CELL, HordeCell.CODEC.parse(ops,
					HordeCell.CODEC.encodeStart(ops, saved).getOrThrow()).getOrThrow());
			h.assertTrue(HordeField.potential(level, pos) == 23, "chunk NBT attachment round trip");
			int before = level.getChunkSource().getLoadedChunksCount();
			h.assertTrue(HordeField.loaded(level, new HordeMigration.Tile(1700011, -1700012)) == null,
					"field lookup may not generate distant terrain");
			h.assertTrue(level.getChunkSource().getLoadedChunksCount() == before, "no chunk load for far lookup");
		} finally {
			restore.run();
		}
		h.succeed();
	}

	@GameTest(maxTicks = 80)
	public void thunderWaitsForTheAlarmAndRetriesUntilRealArrival(GameTestHelper h) {
		var level = h.getLevel();
		var server = level.getServer();
		var weather = level.getWeatherData();
		boolean rain = weather.isRaining(), thunder = weather.isThundering();
		int clear = weather.getClearWeatherTime(), wet = weather.getRainTime(), storm = weather.getThunderTime();
		var state = level.removeAttached(HordeStorm.STATE);
		var exposed = level.removeAttached(HordeStorm.EXPOSED);
		var raids = level.removeAttached(NoiseHordes.AREAS);
		var pos = h.absolutePos(new BlockPos(2, 1, 2)).atY(292);
		var restore = isolate(level, pos);
		var platform = BlockPos.betweenClosed(pos.offset(-26, -1, -26), pos.offset(26, -1, 26));
		var player = join(level, pos, "weather-check");
		boolean spawn = level.getGameRules().get(GameRules.SPAWN_MOBS);
		var difficulty = level.getDifficulty();
		try {
			server.setDifficulty(Difficulty.NORMAL, true);
			level.getGameRules().set(GameRules.SPAWN_MOBS, true, server);
			server.setWeatherParameters(0, 12000, true, true);
			long t = level.getGameTime();
			HordeStorm.tick(level, t);
			h.assertTrue(!weather.isThundering() && level.getAttached(HordeStorm.STATE).warning(), "natural warning");
			for (var dimension : List.of(net.minecraft.world.level.Level.NETHER, net.minecraft.world.level.Level.END)) {
				var other = server.getLevel(dimension);
				if (other == null) continue;
				HordeStorm.begin(other, t, false);
				h.assertTrue(other.getAttached(HordeStorm.STATE) == null && !HordeStorm.active(other), "Overworld only");
			}
			HordeStorm.tick(level, t + 3599);
			h.assertTrue(!HordeStorm.active(level), "a full three minutes of warning");
			HordeStorm.tick(level, t + 3600);
			h.assertTrue(HordeStorm.active(level) && weather.isThundering(), "disaster begins");
			h.assertTrue(!level.getAttached(HordeStorm.STATE).called(), "no fake success on empty sky");
			for (var tile : platform) level.setBlock(tile, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
			HordeStorm.tick(level, t + 3620);
			h.assertTrue(HordeStorm.scatter(5) > HordeStorm.scatter(20) && HordeStorm.scatter(35) == 0,
					"targeting narrows with consecutive time outside");
			var active = level.getAttached(HordeStorm.STATE);
			h.assertTrue(active.called() && !around(level, pos).isEmpty(), "forced silent wave");
			h.assertTrue(HordeField.potential(level, pos) == 24, "triggering a wave does not spend potential");
			int count = around(level, pos).size();
			h.assertTrue(level.getAttached(HordeStorm.EXPOSED).containsKey(player.getUUID()), "tracking outdoors");
			level.setBlock(pos.above(4), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
			HordeStorm.tick(level, t + 3640);
			h.assertTrue(!level.getAttached(HordeStorm.EXPOSED).containsKey(player.getUUID()), "roof cancels tracking");
			h.assertTrue(command(player, "storm strike") == 0, "manual lightning respects roof too");
			h.assertTrue(count == around(level, pos).size(), "one disaster cannot book a second wave");
			var ops = net.minecraft.nbt.NbtOps.INSTANCE;
			var reloaded = HordeStorm.State.CODEC.parse(ops, HordeStorm.State.CODEC.encodeStart(ops, active).getOrThrow()).getOrThrow();
			level.setAttached(HordeStorm.STATE, reloaded);
			HordeStorm.tick(level, active.end());
			h.assertTrue(level.getAttached(HordeStorm.STATE) == null && !weather.isThundering(), "ends after reload");
		} finally {
			for (var mob : around(level, pos)) mob.discard();
			player.disconnect();
			server.getPlayerList().remove(player);
			for (var tile : platform) level.setBlock(tile, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
			level.setBlock(pos.above(4), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
			level.getGameRules().set(GameRules.SPAWN_MOBS, spawn, server);
			server.setDifficulty(difficulty, true);
			level.removeAttached(HordeStorm.STATE);
			level.removeAttached(HordeStorm.EXPOSED);
			level.removeAttached(NoiseHordes.AREAS);
			if (state != null) level.setAttached(HordeStorm.STATE, state);
			if (exposed != null) level.setAttached(HordeStorm.EXPOSED, exposed);
			if (raids != null) level.setAttached(NoiseHordes.AREAS, raids);
			weather.setRaining(rain);
			weather.setThundering(thunder);
			weather.setClearWeatherTime(clear);
			weather.setRainTime(wet);
			weather.setThunderTime(storm);
			restore.run();
		}
		h.succeed();
	}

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
		var restore = isolate(level, pos);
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
			restore.run();
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void twoShootersOneAlarmWithDelayedReinforcements(GameTestHelper helper) {
		var level = helper.getLevel();
		var pos = helper.absolutePos(new BlockPos(2, 1, 2)).atY(265);
		// GameTestInfo waits only for the tiny structure. A random 23-block approach
		// can leave it: a stone floor alone does not make entities there queryable.
		var area = ChunkPos.rangeClosed(ChunkPos.containing(pos.offset(-27, 0, -27)),
				ChunkPos.containing(pos.offset(27, 0, 27))).toList();
		var forced = area.stream().filter(c -> level.setChunkForced(c.x(), c.z(), true)).toList();
		helper.startSequence().thenWaitUntil(() -> helper.assertTrue(
				area.stream().allMatch(level::areEntitiesActuallyLoadedAndTicking), "raid grounds not entity-ticking"))
				.thenExecute(() -> {
					try {
						checkDelayedReinforcements(helper, pos);
					} finally {
						for (var c : forced) level.setChunkForced(c.x(), c.z(), false);
					}
				}).thenSucceed();
	}

	private static void checkDelayedReinforcements(GameTestHelper helper, BlockPos pos) {
		var level = helper.getLevel();
		var server = level.getServer();
		long clock = level.getDefaultClockTime();
		var difficulty = level.getDifficulty();
		var rules = level.getGameRules();
		boolean spawn = rules.get(GameRules.SPAWN_MOBS);
		var saved = level.removeAttached(NoiseHordes.AREAS);
		var restore = isolate(level, pos);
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
			restore.run();
		}
	}
}
