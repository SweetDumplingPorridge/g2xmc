package dev.g2xmc.world;

import dev.g2xmc.world.HordeMotion.Pack;
import dev.g2xmc.world.HordeMotion.Step;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.random.RandomGenerator;

/** Single-threaded, bounded snapshot of loaded neighbours. No entity or terrain lookups. */
final class HordeMigration {
	static final int MAX_CHAIN = 6;
	private static final int GAP = 10;

	record Tile(int x, int z) {
		Tile offset(Step d) { return new Tile(x + d.x(), z + d.z()); }
	}

	private final Map<Tile, HordeCell> cells;
	private final RandomGenerator random;
	private final long now;

	HordeMigration(Map<Tile, HordeCell> cells, RandomGenerator random, long now) {
		this.cells = cells;
		this.random = random;
		this.now = now;
	}

	/** One higher neighbour, uniform reservoir sampling, never borrow from an empty gap. */
	private Tile pull(Tile target, Set<Tile> visited) {
		var local = cells.get(target);
		Tile source = null;
		int choices = 0;
		for (var d : HordeMotion.CARDINAL) {
			Tile p = target.offset(d);
			var neighbour = cells.get(p);
			if (neighbour == null || visited.contains(p) || now - neighbour.pulled() < 40) continue;
			if (neighbour.total() - local.total() > GAP && random.nextInt(++choices) == 0) source = p;
		}
		if (source == null) return null;
		var supply = cells.get(source);
		int difference = supply.total() - local.total();
		int count = Math.max(1, (int) ((long) difference * (1 + random.nextInt(50)) / 100));
		cells.put(source, supply.lose(count, now));
		cells.put(target, local.stock(local.residents() + count, local.pack(), now));
		return source;
	}

	void cleared(Tile target) {
		var local = cells.get(target);
		if (now - local.pulled() < 40) return;
		int length = now - local.pulled() <= 200 ? Math.min(MAX_CHAIN, 1 + local.streak()) : 1;
		Set<Tile> visited = new HashSet<>();
		for (int i = 0; i < length && target != null; i++) {
			visited.add(target);
			var from = pull(target, visited);
			cells.put(target, cells.get(target).cooldown(now));
			if (from == null) break;
			cells.put(from, cells.get(from).cooldown(now));
			if (random.nextInt(4) == 0) break;
			target = from;
		}
	}

	void localStep(Tile p, boolean marker, boolean camp) {
		HordeCell cell = cells.get(p);
		if (camp) {
			if (cell.total() > 0) cells.put(p, cell.lose(8, now));
			return;
		}
		if (marker && cell.total() < 120) {
			cell = cell.stock(cell.residents() + 4, cell.pack(), now);
		} else if (cell.total() < HordeCell.BASE) {
			for (var d : HordeMotion.CARDINAL) {
				if (!cells.containsKey(p.offset(d))) {
					cell = cell.stock(cell.residents() + 1, cell.pack(), now);
					break;
				}
			}
		}
		cells.put(p, cell);
		if (now - cell.pulled() >= 40) pull(p, Set.of());
	}

	/** Rare recruitment of a centre and its fringe. Each fragment inherits the same phase and clock. */
	void recruit(Tile p) {
		var cell = cells.get(p);
		if (cell.pack().mass() != 0 || cell.residents() < 20) return;
		if (cell.residents() < 36 && random.nextInt(100) != 0) return;
		var pack = Pack.start(cell.residents() * 2 / 3, random.nextInt(3600), now);
		cells.put(p, cell.stock(cell.residents() - pack.mass(), pack, now));
		for (Step d : HordeMotion.CARDINAL) {
			var tile = p.offset(d);
			var side = cells.get(tile);
			if (side == null || side.pack().mass() != 0 || side.residents() < 12) continue;
			int n = side.residents() / 3;
			cells.put(tile, side.stock(side.residents() - n, pack.withMass(n), now));
		}
	}

	/** Two passes so a pack cannot move twice or eat its own tail in one update. */
	void advance() {
		Map<Tile, Pack> arrivals = new HashMap<>();
		for (var entry : cells.entrySet()) {
			var cell = entry.getValue();
			var pack = cell.pack();
			if (pack.mass() == 0 || pack.due() > now * 1024) continue;
			var p = entry.getKey();
			var to = p.offset(pack.direction());
			if (!cells.containsKey(to)) continue;
			var next = pack.advance(now);
			Pack left = Pack.NONE;
			if (pack.mass() > 64 && pack.hold() == 0 && random.nextInt(32) < pack.mass() - 64) {
				left = next.branch(random);
				next = next.withMass(next.mass() - left.mass());
			}
			arrivals.merge(to, next, Pack::merge);
			entry.setValue(cell.stock(cell.residents(), left, now));
		}
		arrivals.forEach((p, incoming) -> {
			var cell = cells.get(p);
			cells.put(p, cell.stock(cell.residents(), cell.pack().merge(incoming), now));
		});
	}

	/** Small packs can join a larger neighbour. Don't bend an already coherent footprint. */
	void gather() {
		for (var entry : cells.entrySet()) {
			var cell = entry.getValue();
			var pack = cell.pack();
			if (pack.mass() == 0 || pack.mass() >= 32 || pack.hold() > 0) continue;
			Tile destination = null;
			int best = pack.mass();
			for (Step d : HordeMotion.CARDINAL) {
				var p = entry.getKey().offset(d);
				var near = cells.get(p);
				if (near == null || near.pack().mass() < 32 || near.pack().mass() <= best || near.pack().angle() == pack.angle()) continue;
				best = near.pack().mass();
				destination = p;
			}
			if (destination != null) {
				entry.setValue(cell.stock(cell.residents(), Pack.NONE, now));
				var target = cells.get(destination);
				cells.put(destination, target.stock(target.residents(), target.pack().merge(pack), now));
			}
		}
	}
}
