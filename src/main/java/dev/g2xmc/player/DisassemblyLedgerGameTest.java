package dev.g2xmc.player;

import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** D122: two-phase disassembly ledger, recovery after restart, replay idempotency, isolation. */
public final class DisassemblyLedgerGameTest {
	private static final Disassembly.Rule RULE = new Disassembly.Rule(G2Items.JUNK_VALUABLE, 5L);

	@GameTest(maxTicks = 60)
	public void prepareSurvivesRestartAndCommitIsIdempotentPerPlayer(GameTestHelper helper) {
		ServerPlayer first = helper.makeMockServerPlayerInLevel();
		ServerPlayer second = helper.makeMockServerPlayerInLevel();
		first.getInventory().clearContent();
		second.getInventory().clearContent();
		Profiles.setLedger(first, new DisassemblyLedger());
		Profiles.setLedger(second, new DisassemblyLedger());
		Profiles.get(first).scrap = 0;
		Profiles.get(second).scrap = 0;
		try {
			first.getInventory().setItem(0, new ItemStack(G2Items.JUNK_VALUABLE, 1));
			Disassembly.Result prepared = Disassembly.prepare(first, "req-interrupt", 0, 1, RULE);
			helper.assertTrue(prepared.status() == Disassembly.Status.PREPARED
							&& prepared.consumed() == 1 && prepared.scrap() == 5L,
					"prepare must record the intent without applying effects, got " + prepared);
			helper.assertTrue(first.getInventory().getItem(0).getCount() == 1
							&& Profiles.get(first).scrap == 0,
					"prepare must not consume the item or credit scrap");
			helper.assertTrue(Profiles.ledger(first).pending("req-interrupt") != null,
					"prepare must persist a pending entry in the player ledger");

			// Simulate a restart between intent and effects via the ledger codec.
			Tag saved = DisassemblyLedger.CODEC.encodeStart(NbtOps.INSTANCE,
					Profiles.ledger(first)).getOrThrow();
			DisassemblyLedger reloaded = DisassemblyLedger.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
			helper.assertTrue(reloaded.pending("req-interrupt") != null
							&& reloaded.completed("req-interrupt") == null,
					"the pending intent must survive the persistent codec");
			Profiles.setLedger(first, reloaded);

			int recovered = Disassembly.recover(first);
			helper.assertTrue(recovered == 1, "recover must commit exactly one pending request, was " + recovered);
			helper.assertTrue(first.getInventory().getItem(0).isEmpty()
							&& Profiles.get(first).scrap == 5L,
					"recovery must apply the pending effects once (item gone, scrap 5)");
			helper.assertTrue(Profiles.ledger(first).pending("req-interrupt") == null
							&& Profiles.ledger(first).completed("req-interrupt") != null,
					"recovery must move the request from pending to completed");
			helper.assertTrue(Disassembly.recover(first) == 0,
					"a second recovery must find nothing pending and apply nothing");

			Disassembly.Result replay = Disassembly.dismantleOnce(first, "req-interrupt", 0, 1, RULE);
			helper.assertTrue(replay.status() == Disassembly.Status.REPLAYED
							&& replay.consumed() == 1 && replay.scrap() == 5L,
					"a duplicate request must return the original receipt, got " + replay);
			helper.assertTrue(Profiles.get(first).scrap == 5L
							&& first.getInventory().getItem(0).isEmpty(),
					"a duplicate request must not double-credit or consume anything");

			first.getInventory().setItem(0, new ItemStack(G2Items.JUNK_VALUABLE, 1));
			Disassembly.Result applied = Disassembly.dismantleOnce(first, "req-2", 0, 1, RULE);
			helper.assertTrue(applied.status() == Disassembly.Status.DISMANTLED
							&& applied.consumed() == 1 && applied.scrap() == 5L,
					"a new request must apply once, got " + applied);
			Disassembly.Result duplicate = Disassembly.dismantleOnce(first, "req-2", 0, 1, RULE);
			helper.assertTrue(duplicate.status() == Disassembly.Status.REPLAYED
							&& duplicate.scrap() == 5L,
					"repeating a completed request must replay without another effect, got " + duplicate);
			helper.assertTrue(Profiles.get(first).scrap == 10L,
					"two distinct requests must credit exactly ten scrap, was " + Profiles.get(first).scrap);

			// Per-player ledgers are independent: the same request id on another player
			// is a fresh request, not a replay of the first player's receipt.
			second.getInventory().setItem(0, new ItemStack(G2Items.JUNK_VALUABLE, 1));
			Disassembly.Result independent = Disassembly.dismantleOnce(second, "req-interrupt", 0, 1, RULE);
			helper.assertTrue(independent.status() == Disassembly.Status.DISMANTLED,
					"a second player's ledger must be independent, got " + independent);
			helper.assertTrue(Profiles.get(first).scrap == 10L && Profiles.get(second).scrap == 5L,
					"each player must keep their own balance: "
							+ Profiles.get(first).scrap + " / " + Profiles.get(second).scrap);

			// Overflow re-check at prepare rejects without recording a pending intent.
			Profiles.get(first).scrap = Long.MAX_VALUE - 1L;
			first.getInventory().setItem(0, new ItemStack(G2Items.JUNK_VALUABLE, 1));
			Disassembly.Result full = Disassembly.prepare(first, "req-full", 0, 1, RULE);
			helper.assertTrue(full.status() == Disassembly.Status.BALANCE_FULL
							&& Profiles.ledger(first).pending("req-full") == null
							&& first.getInventory().getItem(0).getCount() == 1
							&& Profiles.get(first).scrap == Long.MAX_VALUE - 1L,
					"balance capacity must reject before recording pending, got " + full);
			helper.succeed();
		} finally {
			Profiles.setLedger(first, new DisassemblyLedger());
			Profiles.setLedger(second, new DisassemblyLedger());
			first.getInventory().clearContent();
			second.getInventory().clearContent();
		}
	}
}
