package dev.g2xmc.player;

import dev.g2xmc.block.DisassemblyMachineBlockEntity;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

/** D123/D130: machine-container menu, ledger-backed idempotency, overflow, slot order. */
public final class DisassemblyMenuGameTest {
	private static DisassemblyMachineBlockEntity placeMachine(GameTestHelper helper, BlockPos relative) {
		helper.setBlock(relative, G2Blocks.DISASSEMBLY_MACHINE);
		DisassemblyMachineBlockEntity machine =
				helper.getBlockEntity(relative, DisassemblyMachineBlockEntity.class);
		if (machine == null) {
			throw new IllegalStateException("disassembly machine block entity was not created");
		}
		return machine;
	}

	private static ItemStack marked(net.minecraft.world.item.Item item, int count, long recycle) {
		ItemStack stack = new ItemStack(item, count);
		new RecycleAmount(recycle).setOn(stack);
		return stack;
	}

	@GameTest(maxTicks = 60)
	public void newMenuTokenDoesNotReplayAnOldReceipt(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Profiles.setLedger(player, new DisassemblyLedger());
		Profiles.get(player).scrap = 0;
		DisassemblyMachineBlockEntity machine = placeMachine(helper, new BlockPos(2, 2, 2));
		try {
			machine.setItem(0, marked(G2Items.JUNK_VALUABLE, 1, 5));
			helper.assertTrue(DisassemblyMenu.openFor(player, machine), "first menu must open");
			DisassemblyMenu first = (DisassemblyMenu) player.containerMenu;
			var firstRequest = first.disassembleRequest(0);
			helper.assertTrue(first.accept(player, firstRequest), "first request must dismantle once");
			helper.assertTrue(Profiles.get(player).scrap == 5L,
					"first request must credit five scrap, was " + Profiles.get(player).scrap);
			helper.assertTrue(Profiles.ledger(player).completed(first.requestId(firstRequest.request())) != null,
					"the first receipt must stay in the persisted ledger");
			helper.assertTrue(machine.getItem(0).isEmpty(),
					"the machine container item must be consumed by the request");
			long oldToken = first.token();

			machine.setItem(0, marked(G2Items.JUNK_VALUABLE, 1, 5));
			helper.assertTrue(DisassemblyMenu.openFor(player, machine),
					"a new menu must open after the old one");
			DisassemblyMenu second = (DisassemblyMenu) player.containerMenu;
			helper.assertTrue(second.token() != oldToken,
					"a new menu must get a fresh token that cannot reuse an old request key");
			var secondRequest = second.disassembleRequest(0);
			helper.assertTrue(second.accept(player, secondRequest),
					"request 1 under a fresh menu token must be a real dismantle, not REPLAYED");
			helper.assertTrue(Profiles.get(player).scrap == 10L,
					"the new menu request must credit five more scrap, was " + Profiles.get(player).scrap);
			player.closeContainer();
			helper.succeed();
		} finally {
			Profiles.setLedger(player, new DisassemblyLedger());
		}
	}

	@GameTest(maxTicks = 60)
	public void menuRequestUsesLedgerAndReplaysWithoutDoubleCredit(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Profiles.setLedger(player, new DisassemblyLedger());
		Profiles.get(player).scrap = 0;
		DisassemblyMachineBlockEntity machine = placeMachine(helper, new BlockPos(3, 2, 3));
		try {
			machine.setItem(0, marked(G2Items.JUNK_VALUABLE, 1, 5));
			helper.assertTrue(DisassemblyMenu.openFor(player, machine), "the workstation menu must open");
			DisassemblyMenu menu = (DisassemblyMenu) player.containerMenu;
			helper.assertTrue(menu.getSlot(0).getItem().is(G2Items.JUNK_VALUABLE),
					"the read-only menu slot must expose the machine container stack");
			menu.clicked(0, 0, ContainerInput.PICKUP, player);
			helper.assertTrue(menu.getCarried().isEmpty()
							&& machine.getItem(0).getCount() == 1,
					"menu clicks must not move machine items");

			var request = menu.disassembleRequest(0);
			helper.assertTrue(request != null && request.valid(), "menu must build a valid request");
			helper.assertTrue(menu.accept(player, request), "a valid first request must dismantle");
			helper.assertTrue(machine.getItem(0).isEmpty() && Profiles.get(player).scrap == 5L,
					"one marked machine item must become exactly five scrap");
			int dismantledCode = Disassembly.Status.DISMANTLED.ordinal() + 1;
			helper.assertTrue(menu.responseCode() == dismantledCode,
					"response must report DISMANTLED, got " + menu.responseCode());
			helper.assertTrue(menu.accept(player, request), "a replayed request must return the receipt");
			int replayedCode = Disassembly.Status.REPLAYED.ordinal() + 1;
			helper.assertTrue(menu.responseCode() == replayedCode,
					"a replay must report REPLAYED, got " + menu.responseCode());
			helper.assertTrue(Profiles.get(player).scrap == 5L,
					"a repeated request must not credit twice, was " + Profiles.get(player).scrap);

			machine.setItem(0, marked(G2Items.JUNK_VALUABLE, 1, 5));
			Profiles.get(player).scrap = Long.MAX_VALUE - 1L;
			var fullRequest = menu.disassembleRequest(0);
			helper.assertFalse(menu.accept(player, fullRequest),
					"a balance unable to hold 5 must reject the menu request");
			helper.assertTrue(menu.responseCode() == Disassembly.Status.BALANCE_FULL.ordinal() + 1,
					"response must report BALANCE_FULL, got " + menu.responseCode());
			helper.assertTrue(machine.getItem(0).getCount() == 1
							&& Profiles.get(player).scrap == Long.MAX_VALUE - 1L,
					"the refused overflow request must not consume or change balance");

			Profiles.get(player).scrap = Long.MAX_VALUE - 5L;
			var exactRequest = menu.disassembleRequest(0);
			helper.assertTrue(menu.accept(player, exactRequest),
					"MAX-5 must accept a 5-scrap dismantle");
			helper.assertTrue(machine.getItem(0).isEmpty()
							&& Profiles.get(player).scrap == Long.MAX_VALUE,
					"MAX-5 must deduct the item and credit exactly 5 to MAX");
			player.closeContainer();
			helper.succeed();
		} finally {
			Profiles.setLedger(player, new DisassemblyLedger());
		}
	}

	@GameTest(maxTicks = 60)
	public void machineRequestUsesFirstRecyclableInOrderAndRecoversPending(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Profiles.setLedger(player, new DisassemblyLedger());
		Profiles.get(player).scrap = 0;
		DisassemblyMachineBlockEntity machine = placeMachine(helper, new BlockPos(4, 2, 4));
		try {
			machine.setItem(0, marked(G2Items.JUNK_VALUABLE, 2, 0));
			machine.setItem(1, marked(G2Items.AMMO_RECYCLABLE, 1, 7));
			machine.setItem(2, marked(G2Items.JUNK_VALUABLE, 1, 9));
			helper.assertTrue(DisassemblyMenu.openFor(player, machine), "machine menu must open");
			DisassemblyMenu menu = (DisassemblyMenu) player.containerMenu;
			var request = menu.disassembleRequest(0);
			helper.assertTrue(menu.accept(player, request),
					"a request selecting a zero-recycle slot must still process the first recyclable slot");
			helper.assertTrue(machine.getItem(0).getCount() == 2 && RecycleAmount.of(machine.getItem(0)) == 0,
					"the zero-recycle front slot must stay untouched");
			helper.assertTrue(machine.getItem(1).isEmpty() && machine.getItem(2).getCount() == 1
							&& Profiles.get(player).scrap == 7L,
					"the first positive slot must be consumed for its configured seven scrap");
			helper.assertTrue(menu.accept(player, request), "replaying the request must return the receipt");
			helper.assertTrue(Profiles.get(player).scrap == 7L, "replay must not credit twice");

			// Machine-source pending survives the ledger codec and is recovered on login.
			var prepared = Disassembly.prepareMachine(player, "req-machine-codec", machine.getBlockPos());
			helper.assertTrue(prepared.status() == Disassembly.Status.PREPARED
							&& prepared.consumed() == 1 && prepared.scrap() == 9L,
					"prepareMachine must record the first positive slot without applying, got " + prepared);
			helper.assertTrue(machine.getItem(2).getCount() == 1 && Profiles.get(player).scrap == 7L,
					"prepareMachine must not consume or credit");
			Tag saved = DisassemblyLedger.CODEC.encodeStart(NbtOps.INSTANCE,
					Profiles.ledger(player)).getOrThrow();
			DisassemblyLedger reloaded = DisassemblyLedger.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
			Profiles.setLedger(player, reloaded);
			helper.assertTrue(Disassembly.recover(player) == 1,
					"recover must commit the machine pending once");
			helper.assertTrue(machine.getItem(2).isEmpty() && Profiles.get(player).scrap == 16L,
					"machine recovery must consume the item and credit nine more scrap");
			helper.assertTrue(Disassembly.recover(player) == 0,
					"a second recovery must not double-credit");
			player.closeContainer();
			helper.succeed();
		} finally {
			Profiles.setLedger(player, new DisassemblyLedger());
		}
	}
}
