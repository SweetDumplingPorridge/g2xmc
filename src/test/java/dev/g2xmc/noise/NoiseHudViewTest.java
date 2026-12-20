package dev.g2xmc.noise;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import dev.g2xmc.net.NoiseHudPayload;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class NoiseHudViewTest {
	@AfterEach
	void reset() {
		NoiseHudView.clear();
	}

	private static NoiseHudPayload payload(int count) {
		return new NoiseHudPayload(List.of(
				new NoiseHudPayload.Entry(NoiseKind.FIRE, 1.0, 70.0, 2.0, 11.2,
						Optional.of(new UUID(1L, 2L)),
						Identifier.fromNamespaceAndPath("minecraft", "overworld"),
						count, 100L)));
	}

	@Test
	void stoppedSendsKeepTheCacheUntilTheLocalGraceExpires() {
		NoiseHudView.apply(payload(1), 100L);
		assertTrue(NoiseHudView.active(), "a received snapshot must become visible");
		assertEquals(1, NoiseHudView.entries().size());

		assertFalse(NoiseHudView.tick(100L + NoiseHudView.TTL_TICKS),
				"the snapshot must survive up to the grace boundary");
		assertTrue(NoiseHudView.active(), "stopping sends must not clear immediately");

		assertTrue(NoiseHudView.tick(100L + NoiseHudView.TTL_TICKS + 1),
				"the expired snapshot must be dropped");
		assertFalse(NoiseHudView.active(), "an expired cache must not stay visible");
		assertTrue(NoiseHudView.entries().isEmpty());
	}

	@Test
	void anEmptySnapshotIsAValueAndReplacesThePreviousWindow() {
		NoiseHudView.apply(payload(4), 10L);
		assertEquals(1, NoiseHudView.entries().size());

		NoiseHudView.apply(new NoiseHudPayload(List.of()), 20L);
		assertTrue(NoiseHudView.active(), "an empty snapshot is still a received snapshot");
		assertTrue(NoiseHudView.entries().isEmpty(),
				"an empty window must clear the previous entries");
	}

	@Test
	void visibleEntriesMatchCurrentDimensionInSnapshotOrder() {
		var overworld = Identifier.fromNamespaceAndPath("minecraft", "overworld");
		var nether = Identifier.fromNamespaceAndPath("minecraft", "the_nether");
		var end = Identifier.fromNamespaceAndPath("minecraft", "the_end");
		var first = payload(1).entries().getFirst();
		var second = new NoiseHudPayload.Entry(NoiseKind.FIRE, 10, 70, 20, 11.2,
				Optional.empty(), nether, 2L, 100L);
		var third = payload(3).entries().getFirst();
		var latest = List.of(first, second, third);
		NoiseHudView.apply(new NoiseHudPayload(latest), 100L);

		assertEquals(List.of(first, third), NoiseHudView.entriesForDimension(overworld));
		assertEquals(List.of(second), NoiseHudView.entriesForDimension(nether));
		assertTrue(NoiseHudView.entriesForDimension(end).isEmpty());
		assertTrue(NoiseHudView.active());
		assertEquals(latest, NoiseHudView.entries());
	}

	@Test
	void clearDropsTheSnapshotAndClockRegressionDoesNotKeepStaleEntries() {
		NoiseHudView.apply(payload(2), 50L);
		NoiseHudView.clear();
		assertFalse(NoiseHudView.active());
		assertFalse(NoiseHudView.tick(0L), "clearing an empty cache is a no-op");

		NoiseHudView.apply(payload(3), 50L);
		assertTrue(NoiseHudView.tick(49L), "a backwards clock must drop a stale snapshot");
		assertFalse(NoiseHudView.active());
	}
}
