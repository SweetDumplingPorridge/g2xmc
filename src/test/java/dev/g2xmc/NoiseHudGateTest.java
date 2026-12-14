package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import dev.g2xmc.net.NoiseHudPayload;
import dev.g2xmc.net.NoiseHudPayload.Entry;
import dev.g2xmc.noise.NoiseBus;
import dev.g2xmc.noise.NoiseEvent;
import dev.g2xmc.noise.NoiseHud;
import dev.g2xmc.noise.NoiseKind;
import dev.g2xmc.noise.NoiseSnapshot;
import net.minecraft.resources.Identifier;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.phys.Vec3;

/**
 * The two halves of the noise snapshot that need no world (S5-3, D97): the gate's
 * truth table and the window the server builds from the bus.
 *
 * <p>The gate is asserted as a predicate of {@code (optedIn, permissions)} because
 * that is exactly what decides a packet, and because a GameTest player can never
 * hold an operator permission set — the suite proves the live wiring separately
 * ({@code NoiseHudGameTest}) and the truth table proves the rule. Each of the four
 * combinations is asserted separately: a gate that only checked the property would
 * pass "operator gets it" and "no property, no packet" and still hand a debug
 * stream to every ordinary player.
 *
 * <p>The window is asserted against a hand-built history, so truncation, ordering
 * and field fidelity are provable without emitting into a level: the bus already
 * has its own GameTests for what it remembers (D96), and this file is about what
 * the packet keeps.
 */
class NoiseHudGateTest {
	private static final UUID SOURCE = UUID.fromString("00000000-0000-0000-0000-0000000000d1");
	private String previousProperty;

	@AfterEach
	void restore() {
		NoiseBus.clear();
		if (previousProperty == null) {
			System.clearProperty(NoiseHud.ENTRY_PROPERTY);
		} else {
			System.setProperty(NoiseHud.ENTRY_PROPERTY, previousProperty);
		}
	}

	private void snapshotProperty() {
		previousProperty = System.getProperty(NoiseHud.ENTRY_PROPERTY);
	}

	// ---- the gate ---------------------------------------------------------

	@Test
	void anOptedInGamemasterIsTheOnlySourceThatPassesTheGate() {
		assertTrue(NoiseHud.sendAllowed(true, LevelBasedPermissionSet.GAMEMASTER),
				"the opt-in property plus commands/gamemaster must pass");
		assertTrue(NoiseHud.sendAllowed(true, LevelBasedPermissionSet.ADMIN),
				"an admin holds the gamemaster permission too");
	}

	@Test
	void thePropertyAloneIsNotEnough() {
		assertFalse(NoiseHud.sendAllowed(true, LevelBasedPermissionSet.ALL),
				"an ordinary player's permission set must not pass the gate");
		assertFalse(NoiseHud.sendAllowed(true, PermissionSet.NO_PERMISSIONS),
				"no permissions must not pass the gate");
		assertFalse(NoiseHud.sendAllowed(true, null),
				"missing permissions are 'no', never 'allow'");
	}

	@Test
	void theGamemasterPermissionAloneIsNotEnough() {
		assertFalse(NoiseHud.sendAllowed(false, LevelBasedPermissionSet.GAMEMASTER),
				"without the opt-in property even an operator gets nothing");
		assertFalse(NoiseHud.sendAllowed(false, LevelBasedPermissionSet.ALL));
	}

	@Test
	void thePropertyIsOffUntilItSaysTrue() {
		snapshotProperty();
		for (String value : List.of("", "false", "False", "yes", "1", " maybe")) {
			System.setProperty(NoiseHud.ENTRY_PROPERTY, value);
			assertFalse(NoiseHud.hudEnabled(),
					"only an explicit true may enable the snapshot, \"" + value + "\" must not");
		}
		System.setProperty(NoiseHud.ENTRY_PROPERTY, "true");
		assertTrue(NoiseHud.hudEnabled());
		System.setProperty(NoiseHud.ENTRY_PROPERTY, "TRUE");
		assertTrue(NoiseHud.hudEnabled(), "the value is case-insensitive");
	}

	@Test
	void anUnsetPropertyMeansOff() {
		snapshotProperty();
		System.clearProperty(NoiseHud.ENTRY_PROPERTY);
		assertFalse(NoiseHud.hudEnabled(),
				"an unset flag must mean off, not on: fail-closed");
	}

	// ---- the window -------------------------------------------------------

	private static NoiseBus.HistoryEntry historyEntry(long sequence, NoiseKind kind, Vec3 position,
			double radius, Optional<UUID> source, Identifier dimension, long gameTime) {
		NoiseEvent event = new NoiseEvent(kind, position, dimension, source, 1.0,
				NoiseEvent.MAX_MULTIPLIER);
		return new NoiseBus.HistoryEntry(sequence, gameTime, new NoiseSnapshot(event, 1.0, radius));
	}

	private static List<NoiseBus.HistoryEntry> history(int count) {
		List<NoiseBus.HistoryEntry> entries = new ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			entries.add(historyEntry(i, i % 2 == 0 ? NoiseKind.FIRE : NoiseKind.RELOAD,
					new Vec3(i, 70.0, 0.0), 4.0 + i, i == 0 ? Optional.empty() : Optional.of(SOURCE),
					G2xmc.id("patrol"), 500L + i));
		}
		return entries;
	}

	@Test
	void anEmptyHistoryProducesAnEmptyWindow() {
		NoiseHudPayload payload = NoiseHudPayload.of(List.of());
		assertTrue(payload.entries().isEmpty(), "no emissions means no entries");
		assertEquals(-1L, payload.latestSequence(), "an empty window has no newest sequence");
	}

	@Test
	void theWindowKeepsTheNewestEntriesOfALongerHistory() {
		// The bus can hold 32; the packet carries 8. Truncation must be from the old
		// end, so the HUD shows what just happened.
		NoiseHudPayload payload = NoiseHudPayload.of(history(NoiseBus.HISTORY_LIMIT));
		assertEquals(NoiseHudPayload.MAX_ENTRIES, payload.entries().size(),
				"the packet must stop at its own ceiling, kept " + payload.entries().size());
		assertEquals(NoiseBus.HISTORY_LIMIT - NoiseHudPayload.MAX_ENTRIES,
				payload.entries().get(0).sequence(),
				"the oldest entries must be the ones dropped");
		assertEquals(NoiseBus.HISTORY_LIMIT - 1L, payload.latestSequence(),
				"the newest emission must survive");
		assertEquals(new Vec3(NoiseBus.HISTORY_LIMIT - NoiseHudPayload.MAX_ENTRIES, 70.0, 0.0),
				payload.entries().get(0).position(),
				"ordering must follow the history, not the loudest or the newest first");
	}

	@Test
	void theWindowIsNeverLongerThanTheCeiling() {
		for (int count : List.of(0, 1, NoiseHudPayload.MAX_ENTRIES, NoiseHudPayload.MAX_ENTRIES + 1,
				NoiseBus.HISTORY_LIMIT)) {
			assertTrue(NoiseHudPayload.of(history(count)).entries().size()
							<= NoiseHudPayload.MAX_ENTRIES,
					"a history of " + count + " must never produce a longer packet");
		}
	}

	@Test
	void everyFieldOfTheNewestEntrySurvivesTheCopy() {
		List<NoiseBus.HistoryEntry> entries = List.of(
				historyEntry(3L, NoiseKind.EXPLOSION, new Vec3(1.5, 64.0, -2.5), 20.0,
						Optional.of(SOURCE), G2xmc.id("patrol"), 777L));
		Entry entry = NoiseHudPayload.of(entries).entries().get(0);
		assertEquals(NoiseKind.EXPLOSION, entry.kind());
		assertEquals(new Vec3(1.5, 64.0, -2.5), entry.position());
		assertEquals(20.0, entry.radius());
		assertEquals(Optional.of(SOURCE), entry.source());
		assertEquals(G2xmc.id("patrol"), entry.dimension());
		assertEquals(3L, entry.sequence());
		assertEquals(777L, entry.gameTime());
	}

	@Test
	void aMissingSourceStaysEmptyInsteadOfBecomingNull() {
		Entry entry = NoiseHudPayload.of(history(1)).entries().get(0);
		assertTrue(entry.source().isEmpty(),
				"an ambient noise has no source, and the wire value says so explicitly");
	}

	@Test
	void theWindowIsAnImmutableCopyOfTheHistory() {
		NoiseHudPayload payload = NoiseHudPayload.of(history(1));
		assertThrows(UnsupportedOperationException.class, () -> payload.entries().clear(),
				"a consumer must not be able to write through the snapshot into the bus");
	}

	@Test
	void anEntryWithAnUnsendableDimensionIsDroppedRatherThanBreakingThePacket() {
		// A dimension id this long cannot be written inside MAX_DIMENSION_CHARS; the
		// packet must still go out with the entries it can describe.
		Identifier overlong = Identifier.fromNamespaceAndPath("g2xmc",
				"d".repeat(NoiseHudPayload.MAX_DIMENSION_CHARS));
		List<NoiseBus.HistoryEntry> entries = List.of(
				historyEntry(1L, NoiseKind.FIRE, Vec3.ZERO, 4.0, Optional.empty(), overlong, 10L),
				historyEntry(2L, NoiseKind.RELOAD, Vec3.ZERO, 2.4, Optional.empty(), G2xmc.id("patrol"), 11L));
		NoiseHudPayload payload = NoiseHudPayload.of(entries);
		assertEquals(1, payload.entries().size(), "only the describable entry may travel");
		assertEquals(2L, payload.latestSequence());
		assertEquals(G2xmc.id("patrol"), payload.entries().get(0).dimension());
	}

	// ---- the suite is registered ------------------------------------------

	@Test
	void theNoiseHudGameTestsAreRegisteredOrTheyNeverRun() throws Exception {
		String manifest = Files.readString(Path.of("src/main/resources/fabric.mod.json"),
				StandardCharsets.UTF_8);
		// A GameTest class that compiles but is not listed in fabric-gametest is never
		// executed, and `All N required tests passed` would quietly stay green.
		assertTrue(manifest.contains("\"dev.g2xmc.noise.NoiseHudGameTest\""),
				"the S5-3 GameTests must be registered in fabric.mod.json or they never run");
	}
}
