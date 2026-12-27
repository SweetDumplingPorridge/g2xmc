package dev.g2xmc.world;

import dev.g2xmc.G2xmc;
import dev.g2xmc.world.HordeMigration.Tile;
import dev.g2xmc.world.camp.CampPurchases;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;

/** Persistence belongs to chunks. The level only keeps a bounded schedule, never chunk tickets. */
public final class HordeField {
	static final int BUDGET = 1024;
	private static final int RADIUS = 6;
	static final AttachmentType<HordeCell> CELL = AttachmentRegistry.createPersistent(G2xmc.id("horde_cell"), HordeCell.CODEC);
	private static final AttachmentType<HordeField> FIELD = AttachmentRegistry.create(G2xmc.id("horde_schedule"));
	private final Random random;
	private final Map<Tile, Long> due = new HashMap<>();

	private HordeField(ServerLevel level) {
		random = new Random(level.getRandom().nextLong());
	}

	static void init() {
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (level.getGameTime() % 20 != 0) return;
			if (level.players().isEmpty()) {
				level.removeAttached(FIELD);
				return;
			}
			field(level).update(level);
		});
	}

	private static HordeField field(ServerLevel level) {
		return level.getAttachedOrCreate(FIELD, () -> new HordeField(level));
	}

	static Tile tile(BlockPos pos) {
		return new Tile(pos.getX() >> 4, pos.getZ() >> 4);
	}

	static LevelChunk loaded(ServerLevel level, Tile p) {
		return level.getChunkSource().getChunkNow(p.x(), p.z());
	}

	static HordeCell read(LevelChunk chunk, long now) {
		var saved = chunk == null ? null : chunk.getAttached(CELL);
		return saved == null ? HordeCell.FRESH : saved.at(now);
	}

	/** Read-only operator probe. In particular this never renews the visited timestamp. */
	public static String describe(ServerLevel level, BlockPos pos) {
		var key = tile(pos);
		var chunk = loaded(level, key);
		if (chunk == null) return "区块未加载";
		long now = level.getGameTime();
		var cell = read(chunk, now);
		var p = new HordePressure(cell.pressure());
		boolean camp = nearCamp(level, pos);
		p.decay(now, camp);
		var config = dev.g2xmc.config.ServerConfig.current().noise();
		double base = HordePressure.threshold(config, PatrolSpawner.isPatrolNight(level) || HordeStorm.active(level),
				PatrolSpawner.tier(level, pos));
		double t = HordePressure.threshold(base, cell.pressure(), now, level.isRainingAt(pos), camp);
		String course = cell.pack().mass() == 0 ? "" : " · " + cell.pack().mass() + " 迁移中 " + cell.pack().angle() / 10.0 + "°";
		return String.format(java.util.Locale.ROOT, "区块 %d,%d · 尸潮 %d%s · 噪声 %.2f · 阈值 %.2f · 冷却 %.1f 秒",
				key.x(), key.z(), cell.total(), course, p.total(), t, Math.max(0, cell.pressure().until() - now) / 20.0);
	}

	static int potential(ServerLevel level, BlockPos pos) {
		return read(loaded(level, tile(pos)), level.getGameTime()).total();
	}

	// Only called on AFTER_DEATH. Despawn, dimension transfer and chunk unload spend nothing.
	public static void death(ServerLevel level, BlockPos pos) {
		long now = level.getGameTime();
		var origin = tile(pos);
		var chunk = loaded(level, origin);
		if (chunk == null) return;
		var cell = read(chunk, now).lose(1, now);
		chunk.setAttached(CELL, cell);
		if (now - cell.pulled() < 40) return;
		int radius = now - cell.pulled() <= 200 ? Math.min(1 + cell.streak(), HordeMigration.MAX_CHAIN) : 1;
		Map<Tile, HordeCell> pool = new HashMap<>();
		for (int x = -radius; x <= radius; x++) {
			int side = radius - Math.abs(x);
			for (int z = -side; z <= side; z++) {
				var p = new Tile(origin.x() + x, origin.z() + z);
				var neighbour = loaded(level, p);
				if (neighbour != null) pool.put(p, read(neighbour, now));
			}
		}
		new HordeMigration(pool, field(level).random, now).cleared(origin);
		pool.forEach((p, updated) -> {
			var target = loaded(level, p);
			if (target != null && updated != read(target, now)) target.setAttached(CELL, updated);
		});
	}

	/** One bounded window shared by nearby players, nearest rings first, including the loaded fringe. */
	private Map<Tile, LevelChunk> window(ServerLevel level) {
		Map<Tile, LevelChunk> chunks = new LinkedHashMap<>();
		for (int r = 0; r <= RADIUS; r++) {
			for (var player : level.players()) {
				if (player.isSpectator()) continue;
				var center = tile(player.blockPosition());
				for (int i = -r; i <= r; i++) {
					for (int k = -r; k <= r; k += Math.abs(i) == r ? 1 : 2 * r) {
						var p = new Tile(center.x() + i, center.z() + k);
						if (chunks.containsKey(p)) continue;
						var chunk = loaded(level, p);
						if (chunk != null) chunks.put(p, chunk);
						if (chunks.size() == BUDGET) return chunks;
					}
				}
			}
		}
		return chunks;
	}

	private void update(ServerLevel level) {
		long now = level.getGameTime();
		var chunks = window(level);
		due.keySet().retainAll(chunks.keySet());
		Map<Tile, HordeCell> cells = new LinkedHashMap<>();
		chunks.forEach((p, chunk) -> cells.put(p, read(chunk, now)));
		Set<Tile> camps = new HashSet<>(), markers = new HashSet<>();
		for (var camp : CampPurchases.data(level.getServer()).camps()) {
			if (camp.active() && camp.dimension().equals(level.dimension())) camps.add(new Tile(camp.x() >> 4, camp.z() >> 4));
		}
		for (var marker : MarkerRegistry.snapshot(level)) markers.add(tile(marker));
		var migration = new HordeMigration(cells, random, now);
		migration.advance();
		if (now % (4 * HordeMotion.PERIOD) == 0) migration.gather();
		for (Tile p : chunks.keySet()) {
			if (due.computeIfAbsent(p, key -> now + random.nextInt(160)) > now) continue;
			due.put(p, now + 100 + 20 * random.nextInt(6));
			migration.localStep(p, markers.contains(p), camps.contains(p));
			if (!camps.contains(p)) migration.recruit(p);
		}
		expose(level, cells, now);
		chunks.forEach((p, chunk) -> {
			var saved = chunk.getAttached(CELL);
			var cell = cells.get(p);
			if (cell == HordeCell.FRESH) {
				if (saved != null) chunk.removeAttached(CELL);
			} else if (cell != saved || now - cell.visited() >= HordeCell.TTL / 4) {
				// Replacing an immutable attachment marks the owning chunk dirty automatically.
				chunk.setAttached(CELL, cell.stock(cell.residents(), cell.pack(), now));
			}
		});
	}

	private static void expose(ServerLevel level, Map<Tile, HordeCell> cells, long now) {
		Map<Tile, Integer> dangers = new HashMap<>();
		Set<Tile> sheltered = new HashSet<>();
		for (var player : level.players()) {
			if (!NoiseHordes.vulnerable(player)) continue;
			var pos = player.blockPosition();
			var p = tile(pos);
			if (!cells.containsKey(p)) continue;
			int risk = (level.getMaxLocalRawBrightness(pos) <= 4 ? 1 : 0) + (NoiseHordes.enclosed(level, pos) ? 1 : 0)
					+ (PatrolSpawner.tier(level, pos) > 0 ? 1 : 0);
			dangers.merge(p, risk, Math::max);
			if (nearCamp(level, pos)) sheltered.add(p);
		}
		dangers.forEach((p, risk) -> {
			var cell = cells.get(p);
			if (risk == 0 && !sheltered.contains(p)) return;
			var hearing = new HordePressure(cell.pressure());
			hearing.expose(now, risk, sheltered.contains(p));
			cells.put(p, cell.hearing(hearing.state(), now));
		});
	}

	static boolean nearCamp(ServerLevel level, BlockPos pos) {
		return CampPurchases.data(level.getServer()).nearActiveCamp(level.dimension(), pos, 48);
	}
}
