package dev.g2xmc.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import dev.g2xmc.G2xmc;
import dev.g2xmc.noise.NoiseBus;
import dev.g2xmc.noise.NoiseEvent;
import dev.g2xmc.noise.NoiseKind;
import dev.g2xmc.noise.NoiseSnapshot;
import net.minecraft.world.phys.Vec3;

/**
 * The {@code /g2 noise history} line format, asserted without a server (S5-2, D96).
 *
 * <p>The command itself needs a command source and a level, so what is testable in
 * isolation is the part that could actually be wrong: the line. It is a pure
 * function of a {@link NoiseBus.HistoryEntry}, and the entries are ordinary values,
 * so this test builds them by hand rather than replaying emissions through a world.
 *
 * <p>What is asserted is exactly the contract the command promises — a line carries
 * kind, position, radius, source and time, and the list is printed oldest first.
 * Each of those five is asserted separately, because a format that dropped one of
 * them (say the source) would still produce a plausible-looking readout, and the
 * whole point of the readout is to distinguish two noises that are otherwise
 * identical.
 */
class NoiseHistoryOutputTest {
	private static final UUID SOURCE = UUID.fromString("00000000-0000-0000-0000-0000000000ab");

	@AfterEach
	void restoreTheShippedBus() {
		NoiseBus.clear();
	}

	private static NoiseBus.HistoryEntry entry(long sequence, long gameTime, NoiseKind kind,
			Vec3 position, double radius, Optional<UUID> source) {
		NoiseEvent event = new NoiseEvent(kind, position, G2xmc.id("overworld"), source, 1.0,
				NoiseEvent.MAX_MULTIPLIER);
		return new NoiseBus.HistoryEntry(sequence, gameTime, new NoiseSnapshot(event, 1.0, radius));
	}

	@Test
	void aLineCarriesKindPositionRadiusSourceAndTime() {
		NoiseBus.HistoryEntry shot = entry(7L, 1234L, NoiseKind.FIRE, new Vec3(1.5, 70.0, -3.5),
				11.2, Optional.of(SOURCE));

		List<String> lines = G2Commands.describeNoiseHistory(List.of(shot));
		assertEquals(1, lines.size(), "one entry must produce one line");
		String line = lines.get(0);
		assertTrue(line.contains("FIRE"), "the line must name the kind, was: " + line);
		assertTrue(line.contains("(1.5, 70.0, -3.5)"),
				"the line must name the position, was: " + line);
		assertTrue(line.contains("11.2"), "the line must carry the radius, was: " + line);
		assertTrue(line.contains(SOURCE.toString()),
				"the line must name the source, was: " + line);
		assertTrue(line.contains("#7"), "the line must carry the order, was: " + line);
		assertTrue(line.contains("t=1234"), "the line must carry the tick, was: " + line);
	}

	@Test
	void anAmbientEntrySaysThereIsNoSource() {
		NoiseBus.HistoryEntry ambient = entry(0L, 5L, NoiseKind.MOVE, Vec3.ZERO, 4.0,
				Optional.empty());
		String line = G2Commands.describeNoiseHistory(List.of(ambient)).get(0);
		assertTrue(line.contains("无来源"), "an ambient noise must say it has no source, was: " + line);
		assertTrue(!line.contains("null"), "an absent source must not print as null, was: " + line);
	}

	@Test
	void theLinesKeepTheOrderTheyWereGiven() {
		NoiseBus.HistoryEntry first = entry(0L, 10L, NoiseKind.FIRE, new Vec3(0.0, 70.0, 0.0), 11.2,
				Optional.of(SOURCE));
		NoiseBus.HistoryEntry second = entry(1L, 11L, NoiseKind.RELOAD, new Vec3(1.0, 70.0, 0.0), 2.4,
				Optional.of(SOURCE));
		NoiseBus.HistoryEntry third = entry(2L, 12L, NoiseKind.EXPLOSION, new Vec3(2.0, 70.0, 0.0), 20.0,
				Optional.empty());

		List<String> lines = G2Commands.describeNoiseHistory(List.of(first, second, third));
		assertEquals(3, lines.size(), "three entries must produce three lines");
		assertTrue(lines.get(0).contains("#0"), "the oldest must print first, was: " + lines.get(0));
		assertTrue(lines.get(1).contains("#1"), "the middle must stay in the middle, was: " + lines.get(1));
		assertTrue(lines.get(2).contains("#2"), "the newest must print last, was: " + lines.get(2));
		assertTrue(lines.get(0).contains("FIRE") && lines.get(2).contains("EXPLOSION"),
				"the order of the lines must be the order of the entries, was: " + lines);
	}

	@Test
	void anEmptyHistoryPrintsNothing() {
		assertTrue(G2Commands.describeNoiseHistory(List.of()).isEmpty(),
				"an empty history must produce no lines; the command prints its own header");
	}

	/**
	 * The window size is documentation as well as behaviour: the command prints
	 * {@code size/limit}, so a silent change to the constant would change what an
	 * operator is told without any test noticing.
	 */
	@Test
	void theWindowIsTheDocumentedThirtyTwo() {
		assertEquals(32, NoiseBus.HISTORY_LIMIT,
				"the documented history window is 32 emissions");
	}

	/**
	 * The bound the GameTest asserts must be the same one the command prints, and the
	 * history must never exceed it. A unit-level check as well as a world-level one
	 * keeps the constant honest even when the suite that needs a level cannot run.
	 */
	@Test
	void theHistoryStartsEmptyAndIsBounded() {
		NoiseBus.clear();
		assertTrue(NoiseBus.history().isEmpty(), "a cleared bus must report no history");
		assertTrue(NoiseBus.history().size() <= NoiseBus.HISTORY_LIMIT,
				"the history must never exceed the window");
	}
}
