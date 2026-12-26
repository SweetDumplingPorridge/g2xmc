package dev.g2xmc.noise;

import java.util.List;
import java.util.Optional;

import dev.g2xmc.ServerState;
import dev.g2xmc.gametest.MockConnection;
import dev.g2xmc.noise.NoiseHud.Outcome;
import dev.g2xmc.net.NoiseHudPayload;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.phys.Vec3;

/**
 * The noise snapshot on a real server player: who receives it, how often, and what
 * is on the wire (S5-3, {@code DECISIONS D97}).
 *
 * <p>The gate needs two conditions and a {@code GameTestHelper} player can only ever
 * satisfy zero of them — {@code makeMockServerPlayerInLevel} produces a player whose
 * permission set is the non-operator one, and the opt-in property is a JVM value this
 * test sets and restores itself. Both halves are therefore asserted twice:
 *
 * <ul>
 *   <li><b>through the production entry</b> ({@link NoiseHud#tick}) with a real
 *       player: a non-operator gets {@link Outcome#DENIED} whether or not the
 *       property is set, which is the only way to catch "the gate forgot the
 *       permission";</li>
 *   <li><b>one step below it</b> ({@link NoiseHud#refresh}) with an operator
 *       permission set: the gate opens, and the test asserts <em>that</em> — a mock
 *       connection cannot satisfy {@code canSend}, so the observable there is
 *       {@link Outcome#UNSUPPORTED} rather than a packet. The line that feeds live
 *       values in is covered by reverse verification (dropping either clause turns
 *       the {@code DENIED} above into {@code UNSUPPORTED}).</li>
 * </ul>
 *
 * <p>The wire assertions are made through {@link NoiseHud#deliver}, the layer after
 * the gate, because only a real connection can receive a custom payload. Frequency
 * and the change rule are driven with explicit ticks: a GameTest level's game time
 * does not advance, so a test that waited for the clock would never see a second
 * window.
 *
 * <p>What this cannot show: any rendering (the D112 client list is outside the
 * headless GameTest), a real client's decode of the payload, and the behaviour of
 * two players in one server. Those are {@code NOT RUN}.
 */
public final class NoiseHudGameTest {
	/** A tick late enough that the per-connection period is satisfied on first use. */
	private static final long FIRST_TICK = 1_000L;

	/** A fresh mock player with a clean window, and a clean bus. */
	private static ServerPlayer prepare(GameTestHelper helper) {
		NoiseBus.clear();
		NoiseHud.clearAll();
		return helper.makeMockServerPlayerInLevel();
	}

	private static void emit(ServerLevel level, int x, NoiseKind kind, double loudness) {
		NoiseBus.emit(level, new Vec3(x, 70.0, 0.0), kind, loudness);
	}

	/** Runs {@code body} with the opt-in property set, restoring the previous value. */
	private static void withProperty(String value, Runnable body) {
		String previous = System.getProperty(NoiseHud.ENTRY_PROPERTY);
		try {
			if (value == null) {
				System.clearProperty(NoiseHud.ENTRY_PROPERTY);
			} else {
				System.setProperty(NoiseHud.ENTRY_PROPERTY, value);
			}
			body.run();
		} finally {
			if (previous == null) {
				System.clearProperty(NoiseHud.ENTRY_PROPERTY);
			} else {
				System.setProperty(NoiseHud.ENTRY_PROPERTY, previous);
			}
		}
	}

	private static void expect(GameTestHelper helper, Outcome expected, Outcome actual, String what) {
		helper.assertTrue(actual == expected, what + ": expected " + expected + ", got " + actual);
	}

	// ---- the gate ---------------------------------------------------------

	/**
	 * A non-operator never receives a window, even when the server opted in.
	 *
	 * <p>The precondition matters: if the fixture player ever held
	 * {@code commands/gamemaster}, this test would be asserting nothing about the
	 * permission clause.
	 */
	@GameTest(maxTicks = 40)
	public void anOrdinaryPlayerIsRefusedEvenWhenTheServerOptedIn(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		emit(helper.getLevel(), 1, NoiseKind.FIRE, 1.0);
		helper.assertTrue(!player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER),
				"precondition: a mock player must not hold commands/gamemaster, holds "
						+ player.permissions());

		withProperty("true", () -> {
			expect(helper, Outcome.DENIED, NoiseHud.tick(player),
					"a normal player must be refused even with the property set");
		});
		helper.assertTrue(MockConnection.lastNoiseHud(player) == null,
				"an ordinary player must never receive the noise window");
		NoiseBus.clear();
		helper.succeed();
	}

	/** With the property unset, even an operator's permission set is refused. */
	@GameTest(maxTicks = 40)
	public void withoutThePropertyEvenAnOperatorGetsNothing(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		emit(helper.getLevel(), 1, NoiseKind.FIRE, 1.0);

		withProperty(null, () -> {
			expect(helper, Outcome.DENIED,
					NoiseHud.refresh(player, NoiseHud.hudEnabled(),
							LevelBasedPermissionSet.GAMEMASTER, FIRST_TICK),
					"an unset property must refuse an operator too");
		});
		helper.assertTrue(MockConnection.lastNoiseHud(player) == null,
				"a closed gate must write no packet");
		NoiseBus.clear();
		helper.succeed();
	}

	/**
	 * Property set plus an operator permission set gets past the gate.
	 *
	 * <p>The expected outcome is {@link Outcome#UNSUPPORTED} and not
	 * {@link Outcome#SENT}: a mock connection has no Fabric channel handshake, so
	 * {@code canSend} is false. Reaching {@code UNSUPPORTED} is exactly the proof
	 * that the gate let the player through, and it is asserted positively — an
	 * implementation that refused an operator would return {@code DENIED} here.
	 */
	@GameTest(maxTicks = 40)
	public void anOperatorWithThePropertyGetsPastTheGate(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		emit(helper.getLevel(), 1, NoiseKind.FIRE, 1.0);

		expect(helper, Outcome.UNSUPPORTED,
				NoiseHud.refresh(player, true, LevelBasedPermissionSet.GAMEMASTER, FIRST_TICK),
				"an opted-in operator must pass the gate");
		expect(helper, Outcome.UNSUPPORTED,
				NoiseHud.refresh(player, true, LevelBasedPermissionSet.OWNER, FIRST_TICK),
				"a higher permission level holds gamemaster as well");
		helper.assertTrue(MockConnection.lastNoiseHud(player) == null,
				"a mock connection cannot receive the payload, so nothing may be written");
		NoiseBus.clear();
		helper.succeed();
	}

	// ---- the wire ---------------------------------------------------------

	/**
	 * The window reaches the connection, is never resent inside the period, and is
	 * resent once when the window really changed.
	 */
	@GameTest(maxTicks = 40)
	public void theWindowReachesTheWireOncePerPeriodAndOnChange(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		ServerLevel level = helper.getLevel();

		// An empty window is a value, not an absence: the HUD has to know there is
		// nothing to draw rather than keep the previous eight records on screen.
		expect(helper, Outcome.SENT, NoiseHud.deliver(player, FIRST_TICK),
				"the first refresh must send, even when the bus is empty");
		NoiseHudPayload first = MockConnection.lastNoiseHud(player);
		helper.assertTrue(first != null, "the first window must actually reach the connection");
		helper.assertTrue(first.entries().isEmpty(), "an empty bus must send an empty window");

		expect(helper, Outcome.THROTTLED, NoiseHud.deliver(player, FIRST_TICK + 5),
				"a second refresh inside the period must not send");
		expect(helper, Outcome.THROTTLED, NoiseHud.deliver(player, FIRST_TICK + 19),
				"19 ticks after the last packet is still inside the period");
		helper.assertTrue(MockConnection.lastNoiseHud(player) == null,
				"a throttled refresh must write nothing");

		expect(helper, Outcome.UNCHANGED, NoiseHud.deliver(player, FIRST_TICK + 20),
				"an unchanged window must not be resent after the period");

		emit(level, 1, NoiseKind.FIRE, 1.0);
		emit(level, 2, NoiseKind.RELOAD, 0.5);
		emit(level, 3, NoiseKind.EXPLOSION, NoiseEvent.EXPLOSION_BASE_LOUDNESS);

		expect(helper, Outcome.THROTTLED, NoiseHud.deliver(player, FIRST_TICK + 21),
				"a change right after a check must still respect the period");
		expect(helper, Outcome.SENT, NoiseHud.deliver(player, FIRST_TICK + 40),
				"a changed window must be sent once the period has passed");

		NoiseHudPayload sent = MockConnection.lastNoiseHud(player);
		helper.assertTrue(sent != null, "the changed window must reach the connection");
		helper.assertTrue(sent.entries().size() == 3,
				"the packet must carry the three remembered emissions, carried "
						+ sent.entries().size());
		List<NoiseKind> kinds = sent.entries().stream().map(NoiseHudPayload.Entry::kind).toList();
		helper.assertTrue(kinds.equals(List.of(NoiseKind.FIRE, NoiseKind.RELOAD, NoiseKind.EXPLOSION)),
				"the window must be oldest first, was " + kinds);
		helper.assertTrue(sent.entries().get(0).position().equals(new Vec3(1.0, 70.0, 0.0))
						&& sent.entries().get(2).position().equals(new Vec3(3.0, 70.0, 0.0)),
				"each entry must carry its own position, got "
						+ sent.entries().get(0).position() + " and " + sent.entries().get(2).position());
		helper.assertTrue(sent.entries().get(0).radius() == 1.0 * 1.4 * 8.0,
				"the shot's resolved radius must be the model's, was "
						+ sent.entries().get(0).radius());
		helper.assertTrue(sent.entries().get(1).source().equals(Optional.empty())
						&& sent.entries().get(2).source().equals(Optional.empty()),
				"an ambient emission must travel with an empty source, not a null");
		helper.assertTrue(sent.latestSequence() == 2L,
				"the newest entry must be the third emission, was #" + sent.latestSequence());
		helper.assertTrue(NoiseBus.history().size() == 3,
				"reading the bus must not consume it, kept " + NoiseBus.history().size());
		NoiseBus.clear();
		NoiseHud.clearAll();
		helper.succeed();
	}

	/**
	 * The bus keeps 32 records; a packet carries at most
	 * {@link NoiseHudPayload#MAX_ENTRIES}. Asserted on the wire, so the ceiling is
	 * the one that reaches a client and not just the one a unit test can build.
	 */
	@GameTest(maxTicks = 40)
	public void aFullHistoryReachesTheWireAsTheNewestEight(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		ServerLevel level = helper.getLevel();
		int emitted = NoiseBus.HISTORY_LIMIT;
		for (int i = 0; i < emitted; i++) {
			emit(level, i, NoiseKind.FIRE, 1.0);
		}

		expect(helper, Outcome.SENT, NoiseHud.deliver(player, FIRST_TICK),
				"a full history must produce one packet");
		NoiseHudPayload sent = MockConnection.lastNoiseHud(player);
		helper.assertTrue(sent != null, "the window must reach the connection");
		helper.assertTrue(sent.entries().size() == NoiseHudPayload.MAX_ENTRIES,
				"the packet must stop at " + NoiseHudPayload.MAX_ENTRIES + ", carried "
						+ sent.entries().size());
		helper.assertTrue(sent.entries().get(0).sequence()
						== emitted - NoiseHudPayload.MAX_ENTRIES,
				"the oldest entries must be the ones dropped, the first was #"
						+ sent.entries().get(0).sequence());
		helper.assertTrue(sent.latestSequence() == emitted - 1L,
				"the newest emission must be in the packet, was #" + sent.latestSequence());
		NoiseBus.clear();
		NoiseHud.clearAll();
		helper.succeed();
	}

	// ---- lifecycle --------------------------------------------------------

	/**
	 * Forgetting a connection (disconnect, dimension change) makes the next refresh
	 * send a full window again instead of a "nothing changed" no-op.
	 */
	@GameTest(maxTicks = 40)
	public void forgettingAConnectionSendsTheSameWindowAgain(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		emit(helper.getLevel(), 1, NoiseKind.FIRE, 1.0);

		expect(helper, Outcome.SENT, NoiseHud.deliver(player, FIRST_TICK),
				"the fixture must send once");
		NoiseHudPayload first = MockConnection.lastNoiseHud(player);
		expect(helper, Outcome.THROTTLED, NoiseHud.deliver(player, FIRST_TICK + 1),
				"the fixture must be throttled right after sending");

		NoiseHud.forget(player);
		expect(helper, Outcome.SENT, NoiseHud.deliver(player, FIRST_TICK + 2),
				"a forgotten connection must be sent the window again");
		NoiseHudPayload second = MockConnection.lastNoiseHud(player);
		helper.assertTrue(second != null && second.equals(first),
				"the resent window must be the same value, was " + second);
		NoiseBus.clear();
		NoiseHud.clearAll();
		helper.succeed();
	}

	/**
	 * {@code clearAll()} drops every remembered window and reports how many, and
	 * {@code ServerState.reset} is wired to it — a {@code clearAll()} nobody calls
	 * would still leave the table alive in a new world.
	 */
	@GameTest(environment = "g2xmc:server_reset", maxTicks = 40)
	public void theServerResetDropsTheRememberedWindows(GameTestHelper helper) {
		ServerPlayer player = prepare(helper);
		emit(helper.getLevel(), 1, NoiseKind.FIRE, 1.0);

		expect(helper, Outcome.SENT, NoiseHud.deliver(player, FIRST_TICK),
				"the fixture must send once");
		expect(helper, Outcome.THROTTLED, NoiseHud.deliver(player, FIRST_TICK + 1),
				"precondition: the connection is remembered");
		helper.assertTrue(NoiseHud.clearAll() >= 1,
				"clearAll must report the connection it forgot");
		helper.assertTrue(NoiseHud.clearAll() == 0,
				"clearing an empty table must report nothing dropped");

		expect(helper, Outcome.SENT, NoiseHud.deliver(player, FIRST_TICK + 2),
				"a cleared table must not remember what the client was shown");
		expect(helper, Outcome.THROTTLED, NoiseHud.deliver(player, FIRST_TICK + 3),
				"precondition: the connection is remembered again");

		// The wiring under test: reset(), not clearAll().
		ServerState.reset(helper.getLevel().getServer());
		expect(helper, Outcome.SENT, NoiseHud.deliver(player, FIRST_TICK + 4),
				"ServerState.reset must drop the remembered windows");
		NoiseBus.clear();
		NoiseHud.clearAll();
		helper.succeed();
	}
}
