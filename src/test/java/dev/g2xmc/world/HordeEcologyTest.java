package dev.g2xmc.world;

import com.mojang.serialization.JsonOps;
import dev.g2xmc.world.HordeMotion.Pack;
import java.util.Random;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HordeEcologyTest {
	@Test
	void aDayOfActivityStaysInsideTheWindow() {
		for (int width : new int[]{13, 32}) {
			var cells = new java.util.LinkedHashMap<HordeMigration.Tile, HordeCell>();
			for (int x = 0; x < width; x++) for (int z = 0; z < width; z++) {
				cells.put(new HordeMigration.Tile(x, z), HordeCell.FRESH);
			}
			var center = new HordeMigration.Tile(width / 2, width / 2);
			var rng = new Random(39501);
			int mobile = 0, split = 0, active = 0;
			long[] costs = new long[1200];
			for (int second = 0; second < costs.length; second++) {
				long start = System.nanoTime();
				var step = new HordeMigration(cells, rng, second * 20L);
				step.advance();
				if (second % 32 == 0) step.gather();
				int i = 0;
				for (var key : cells.keySet()) {
					if (i++ % 7 != second % 7) continue;
					step.localStep(key, key.equals(center), false);
					step.recruit(key);
				}
				costs[second] = System.nanoTime() - start;
				for (var cell : cells.values()) {
					if (cell.pack().mass() > 0) mobile++;
					if (cell.pack().hold() > 0) split++;
					if (cell.total() >= 16) active++;
				}
			}
			java.util.Arrays.sort(costs);
			assertEquals(width * width, cells.size());
			assertTrue(mobile > 0 && split > 0 && active > 0);
			System.out.printf("HordeMigration cells=%d updates=%d p50=%dns p95=%dns mobile=%d branches=%d active=%d%n",
					cells.size(), costs.length, costs[600], costs[1140], mobile, split, active);
		}
	}

	@Test
	void massStaysInAClosedWindowEvenWithCollisionsAndBranches() {
		var random = new Random(4036);
		var cells = new java.util.LinkedHashMap<HordeMigration.Tile, HordeCell>();
		for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) {
			var p = new HordeMigration.Tile(x, z);
			cells.put(p, HordeCell.FRESH.stock(24, Pack.start(random.nextInt(118) + 1, random.nextInt(3600), 0), 0));
		}
		int sum = cells.values().stream().mapToInt(HordeCell::total).sum();
		for (long now = 0; now <= 4800; now += 20) {
			var step = new HordeMigration(cells, random, now);
			step.advance();
			if (now % 640 == 0) step.gather();
			assertEquals(sum, cells.values().stream().mapToInt(HordeCell::total).sum());
			assertTrue(cells.values().stream().allMatch(c -> c.residents() >= 0 && c.pack().mass() >= 0));
			assertEquals(169, cells.size());
		}
	}

	@Test
	void aConvoyMovesOnceAndStopsAtTheUnloadedEdge() {
		var lead = new HordeMigration.Tile(1, 0);
		var tail = new HordeMigration.Tile(0, 0);
		var next = new HordeMigration.Tile(2, 0);
		var cells = new java.util.LinkedHashMap<HordeMigration.Tile, HordeCell>();
		var course = Pack.start(32, 0, 0);
		cells.put(tail, HordeCell.FRESH.stock(8, course.withMass(8), 0));
		cells.put(lead, HordeCell.FRESH.stock(8, course, 0));
		cells.put(next, HordeCell.FRESH);
		new HordeMigration(cells, new Random(42), 160).advance();
		assertEquals(8, cells.get(lead).pack().mass());
		assertEquals(32, cells.get(next).pack().mass());
		assertEquals(0, cells.get(tail).pack().mass());
		new HordeMigration(cells, new Random(42), 320).advance();
		assertEquals(40, cells.get(next).pack().mass());
		assertEquals(3, cells.size());
	}

	@Test
	void sourcesSinksAndCooldownRespectLocalGaps() {
		var center = new HordeMigration.Tile(0, 0);
		var right = new HordeMigration.Tile(1, 0);
		var far = new HordeMigration.Tile(2, 0);
		var cells = new java.util.HashMap<HordeMigration.Tile, HordeCell>();
		cells.put(center, HordeCell.FRESH);
		var step = new HordeMigration(cells, new Random(51), 200);
		step.localStep(center, true, false);
		assertEquals(28, cells.get(center).total());
		step.localStep(center, false, true);
		assertEquals(20, cells.get(center).total());
		step.localStep(center, false, false);
		assertEquals(21, cells.get(center).total());
		cells.put(right, HordeCell.FRESH.lose(24, 200));
		cells.put(far, HordeCell.FRESH.stock(80, Pack.NONE, 200));
		step.cleared(center);
		assertEquals(80, cells.get(far).total(), "cannot cross an empty cell");
		cells.put(right, HordeCell.FRESH.stock(44, Pack.NONE, 200));
		step.cleared(center);
		assertEquals(21, cells.get(center).total(), "cooldown");
		new HordeMigration(cells, new Random(51), 241).cleared(center);
		assertTrue(cells.get(center).total() > 21);
		assertEquals(145, cells.values().stream().mapToInt(HordeCell::total).sum());
	}

	@Test
	void repeatedClearingIsBoundedAndDoesNotReturnToTheStart() {
		var origin = new HordeMigration.Tile(0, 0);
		var cells = new java.util.HashMap<HordeMigration.Tile, HordeCell>();
		for (int i = 0; i < 10; i++) cells.put(new HordeMigration.Tile(i, 0), HordeCell.FRESH.stock(40 * i, Pack.NONE, 0));
		cells.put(origin, new HordeCell(0, Pack.NONE, HordePressure.State.QUIET, 0, 0, 6));
		new HordeMigration(cells, new Random(2), 80).cleared(origin);
		assertTrue(cells.get(origin).total() > 0);
		assertEquals(280, cells.get(new HordeMigration.Tile(7, 0)).total());
		assertEquals(1800, cells.values().stream().mapToInt(HordeCell::total).sum());
		assertEquals(6, cells.get(origin).streak());
	}

	@Test
	void denseCellsChargeFasterCampDecaysFasterAndPatrolsCanBeDisabled() {
		var sparse = new HordePressure();
		var dense = new HordePressure();
		for (int i = 0; i < 4; i++) {
			sparse.hear(1, 1, 16, 5, false);
			dense.hear(1, 1, 16, 55, false);
		}
		assertTrue(dense.total() > sparse.total());
		var sheltered = new HordePressure(dense.state());
		dense.hear(101, 1, 16, 55, false);
		sheltered.hear(101, 1, 16, 55, true);
		assertTrue(sheltered.total() < dense.total());
		assertTrue(PatrolSpawner.rate(75, 40) > PatrolSpawner.rate(75, 24));
		assertEquals(0, PatrolSpawner.rate(0, 40));
		assertEquals(0, PatrolSpawner.rate(75, 0));
		var c = dev.g2xmc.config.ServerConfig.parse("""
				{"noise":{"dayPatrolSeconds":0,"nightPatrolSeconds":4900,"stormTicks":0}}
				""").noise();
		assertEquals(0, c.dayPatrolSeconds());
		assertEquals(3600, c.nightPatrolSeconds());
		assertEquals(0, c.stormTicks());
	}

	@Test
	void everyHeadingKeepsTheWholeGroupTogetherAndCompensatesSpeed() {
		for (int a = 0; a < 3600; a++) {
			var lead = Pack.start(30, a, 0);
			var tail = lead.withMass(5);
			int x = 0, z = 0;
			double r = Math.toRadians(a * .1);
			for (int step = 0; step < 150; step++) {
				assertEquals(lead.direction(), tail.direction());
				assertEquals(lead.due(), tail.due());
				x += lead.direction().x();
				z += lead.direction().z();
				lead = lead.advance();
				tail = tail.advance();
				assertTrue(Math.abs(x * Math.sin(r) + z * Math.cos(r)) <= .708);
			}
			assertEquals(Math.hypot(x, z), (lead.due() - Pack.start(1, a, 0).due()) /
					(1024.0 * HordeMotion.PERIOD), .72);
		}
	}

	@Test
	void collisionKeepsDominantCourseAndSplittingConservesMass() {
		var dominant = Pack.start(75, 3500, 100);
		var merged = dominant.merge(Pack.start(30, 400, 100));
		assertEquals(105, merged.mass());
		assertEquals(dominant.withMass(105), merged);
		var branch = merged.branch(new Random(7));
		assertTrue(branch.mass() >= 26 && branch.mass() <= 34);
		assertEquals(900, Math.min(Math.abs(branch.angle() - merged.angle()),
				3600 - Math.abs(branch.angle() - merged.angle())));
		assertEquals(3, branch.hold());
		assertEquals(0, branch.advance().advance().advance().hold());
		assertEquals(Pack.NONE, merged.withMass(0));
	}

	@Test
	void lazyExpiryAndSaveRoundTripIncludeHearingAndCourse() {
		var cell = HordeCell.FRESH.stock(9, Pack.start(23, 713, 40), 42)
				.hearing(new HordePressure.State(1.25, 40, 920, .35, 35), 42);
		var json = HordeCell.CODEC.encodeStart(JsonOps.INSTANCE, cell).getOrThrow();
		assertEquals(cell, HordeCell.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
		assertEquals(cell, cell.at(42 + HordeCell.TTL - 1));
		assertEquals(HordeCell.FRESH, cell.at(42 + HordeCell.TTL));
		assertEquals(31, cell.lose(1, 43).total());
		assertEquals(0, cell.lose(40, 43).total());
		assertEquals(24, HordeCell.FRESH.total());
	}

	@Test
	void borderSoundIsContinuousBoundedAndOnlyNewSoundCanTrip() {
		assertEquals(1, HordePressure.weight(16, 7, 0, 0));
		assertEquals(1, HordePressure.weight(16, 7, 1, 0));
		assertEquals(.5, HordePressure.weight(24, 7, 0, 0));
		assertEquals(0, HordePressure.weight(49, 0, 0, 0));
		var h = new HordePressure();
		assertFalse(h.hear(1, 4, 4.8, 24, false));
		assertTrue(h.hear(1, 1, 4.8, 24, false));
		assertFalse(h.hear(1000, 1, 4.8, 24, false));
		assertFalse(h.hear(1001, 100, 4.8, 0, false));
		assertFalse(h.hear(1001, 1, 4.8, 0, false));
	}

	@Test
	void onlyRepeatedSoundsBuildToleranceAndShelterAndDarknessStack() {
		var h = new HordePressure();
		for (int i = 0; i < 30; i++) h.hear(10, 1, 16, 24, false);
		double burst = h.state().adaptation();
		for (int i = 1; i <= 20; i++) h.hear(10 + i * 20L, 1, 16, 24, false);
		assertTrue(h.state().adaptation() > burst);
		var dark = new HordePressure();
		for (int second = 1; second < 15; second++) {
			dark.expose(20L * second, 1, false);
			dark.hear(20L * second + 1, 1, 16, 24, false);
		}
		assertTrue(dark.state().adaptation() > 0, "sustained noise still contributes under cover");
		var covered = new HordePressure(h.state());
		h.expose(430, 1, false);
		covered.expose(430, 2, false);
		assertTrue(covered.state().adaptation() < h.state().adaptation());
		assertTrue(HordePressure.threshold(16, h.state(), 430, true, false)
				> HordePressure.threshold(16, h.state(), 430, false, false));
		for (int i = 0; i < 300; i++) covered.expose(450 + 20L * i, 3, false);
		assertTrue(HordePressure.threshold(16, covered.state(), 6450, false, false) >= 8);
	}
}
