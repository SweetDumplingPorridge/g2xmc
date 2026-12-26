package dev.g2xmc.player;

import java.util.List;

import dev.g2xmc.block.DisassemblyMachineBlockEntity;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** D123/D130/D139: machine-container menu, ledger-backed idempotency, overflow, hopper and removal edges. */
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
		DisassemblyMachineBlockEntity machine = placeMachine(helper, new BlockPos(2, 2, 2));
		ServerPlayer player = DisassemblyMachineGameTest.operator(helper, machine);
		Profiles.setLedger(player, new DisassemblyLedger());
		Profiles.get(player).scrap = 0;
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
			DisassemblyMachineGameTest.releaseOperator(player);
		}
	}

	@GameTest(maxTicks = 60)
	public void explicitTransferPreservesStacksAndRequiresSpace(GameTestHelper helper) {
		var machine = placeMachine(helper, new BlockPos(3, 2, 3));
		var player = DisassemblyMachineGameTest.operator(helper, machine);
		try {
			var pack = player.getInventory();
			pack.clearContent();
			var stack = marked(G2Items.JUNK_VALUABLE, 3, 7);
			stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("tagged"));
			pack.setItem(13, stack.copy());
			helper.assertTrue(DisassemblyMenu.openFor(player, machine), "machine must open");
			var menu = (DisassemblyMenu) player.containerMenu;
			int deposit = DisassemblyMenu.SLOTS + 13;
			helper.assertTrue(menu.clickMenuButton(player, deposit) && pack.getItem(13).isEmpty()
					&& ItemStack.matches(machine.getItem(0), stack), "pack to machine preserves components and counts");
			helper.assertFalse(menu.clickMenuButton(player, deposit), "empty source cannot replay");
			for (int i = 0; i < 36; i++) pack.setItem(i, new ItemStack(net.minecraft.world.item.Items.DIRT));
			helper.assertFalse(menu.clickMenuButton(player, 0), "cannot withdraw to a full pack");
			helper.assertFalse(menu.clickMenuButton(player, deposit), "do not deposit unmarked items");
			pack.setItem(13, ItemStack.EMPTY);
			helper.assertTrue(menu.clickMenuButton(player, 0) && machine.getItem(0).isEmpty()
					&& ItemStack.matches(pack.getItem(13), stack), "return the original stack");
			player.closeContainer();
			helper.assertFalse(menu.clickMenuButton(player, deposit), "stale menus cannot transfer");
			helper.succeed();
		} finally {
			DisassemblyMachineGameTest.releaseOperator(player);
		}
	}

	@GameTest(maxTicks = 60)
	public void menuRequestUsesLedgerAndReplaysWithoutDoubleCredit(GameTestHelper helper) {
		DisassemblyMachineBlockEntity machine = placeMachine(helper, new BlockPos(3, 2, 3));
		ServerPlayer player = DisassemblyMachineGameTest.operator(helper, machine);
		Profiles.setLedger(player, new DisassemblyLedger());
		Profiles.get(player).scrap = 0;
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
			DisassemblyMachineGameTest.releaseOperator(player);
		}
	}

	@GameTest(maxTicks = 60)
	public void machineRequestUsesFirstRecyclableInOrderAndRecoversPending(GameTestHelper helper) {
		DisassemblyMachineBlockEntity machine = placeMachine(helper, new BlockPos(4, 2, 4));
		ServerPlayer player = DisassemblyMachineGameTest.operator(helper, machine);
		Profiles.setLedger(player, new DisassemblyLedger());
		Profiles.get(player).scrap = 0;
		try {
			machine.setItem(0, marked(G2Items.JUNK_VALUABLE, 2, 0));
			machine.setItem(1, marked(G2Items.AMMO_RECYCLABLE, 1, 7));
			machine.setItem(DisassemblyMachineBlockEntity.SLOTS - 1, marked(G2Items.JUNK_VALUABLE, 1, 9));
			helper.assertTrue(DisassemblyMenu.openFor(player, machine), "machine menu must open");
			DisassemblyMenu menu = (DisassemblyMenu) player.containerMenu;
			var request = menu.disassembleRequest(0);
			helper.assertTrue(menu.accept(player, request),
					"a request selecting a zero-recycle slot must still process the first recyclable slot");
			helper.assertTrue(machine.getItem(0).getCount() == 2 && RecycleAmount.of(machine.getItem(0)) == 0,
					"the zero-recycle front slot must stay untouched");
			int lastSlot = DisassemblyMachineBlockEntity.SLOTS - 1;
			helper.assertTrue(machine.getItem(1).isEmpty() && machine.getItem(lastSlot).getCount() == 1
							&& Profiles.get(player).scrap == 7L,
					"the first positive slot must be consumed for its configured seven scrap");
			helper.assertTrue(menu.accept(player, request), "replaying the request must return the receipt");
			helper.assertTrue(Profiles.get(player).scrap == 7L, "replay must not credit twice");

			// Machine-source pending survives the ledger codec and is recovered on login.
			var prepared = Disassembly.prepareMachine(player, "req-machine-codec", machine.getBlockPos());
			helper.assertTrue(prepared.status() == Disassembly.Status.PREPARED
							&& prepared.consumed() == 1 && prepared.scrap() == 9L,
					"prepareMachine must record the first positive slot without applying, got " + prepared);
			helper.assertTrue(machine.getItem(lastSlot).getCount() == 1 && Profiles.get(player).scrap == 7L,
					"prepareMachine must not consume or credit");
			Tag saved = DisassemblyLedger.CODEC.encodeStart(NbtOps.INSTANCE,
					Profiles.ledger(player)).getOrThrow();
			DisassemblyLedger reloaded = DisassemblyLedger.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
			Profiles.setLedger(player, reloaded);
			helper.assertTrue(Disassembly.recover(player) == 1,
					"recover must commit the machine pending once");
			helper.assertTrue(machine.getItem(lastSlot).isEmpty() && Profiles.get(player).scrap == 16L,
					"machine recovery must consume the item and credit nine more scrap");
			helper.assertTrue(Disassembly.recover(player) == 0,
					"a second recovery must not double-credit");
			player.closeContainer();
			helper.succeed();
		} finally {
			DisassemblyMachineGameTest.releaseOperator(player);
		}
	}

	@GameTest(maxTicks = 60)
	public void machineMenuReportsEmptyAndNoRecycleWithoutLedgerEntry(GameTestHelper helper) {
		DisassemblyMachineBlockEntity machine = placeMachine(helper, new BlockPos(5, 2, 5));
		ServerPlayer player = DisassemblyMachineGameTest.operator(helper, machine);
		Profiles.setLedger(player, new DisassemblyLedger());
		Profiles.get(player).scrap = 0;
		try {
			helper.assertTrue(DisassemblyMenu.openFor(player, machine), "empty machine menu must open");
			DisassemblyMenu menu = (DisassemblyMenu) player.containerMenu;
			var emptyRequest = menu.disassembleRequest(0);
			helper.assertFalse(menu.accept(player, emptyRequest),
					"an empty machine must refuse the request");
			helper.assertTrue(menu.responseCode() == Disassembly.Status.EMPTY.ordinal() + 1,
					"an empty machine must report EMPTY, got " + menu.responseCode());
			helper.assertTrue(Profiles.ledger(player).pending("menu:" + menu.token() + ":"
							+ emptyRequest.request()) == null
							&& Profiles.ledger(player).completed("menu:" + menu.token() + ":"
									+ emptyRequest.request()) == null,
					"an empty machine request must not create a ledger entry");

			machine.setItem(0, marked(G2Items.JUNK_VALUABLE, 2, 0));
			var noRecycleRequest = menu.disassembleRequest(0);
			helper.assertFalse(menu.accept(player, noRecycleRequest),
					"a machine holding only zero-recycle items must refuse the request");
			helper.assertTrue(menu.responseCode() == Disassembly.Status.NO_RECYCLE.ordinal() + 1,
					"zero-recycle items must report NO_RECYCLE, got " + menu.responseCode());
			helper.assertTrue(machine.getItem(0).getCount() == 2 && Profiles.get(player).scrap == 0L,
					"a refused no-recycle request must not consume or credit");
			player.closeContainer();
			helper.succeed();
		} finally {
			DisassemblyMachineGameTest.releaseOperator(player);
		}
	}

	@GameTest(maxTicks = 60)
	public void machinePendingClearsOnChangeAndSurvivesBalanceFullRetry(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Profiles.setLedger(player, new DisassemblyLedger());
		Profiles.get(player).scrap = 0;
		DisassemblyMachineBlockEntity machine = placeMachine(helper, new BlockPos(6, 2, 6));
		try {
			machine.setItem(0, marked(G2Items.JUNK_VALUABLE, 1, 5));
			var prepared = Disassembly.prepareMachine(player, "req-change", machine.getBlockPos());
			helper.assertTrue(prepared.status() == Disassembly.Status.PREPARED,
					"prepareMachine must record pending, got " + prepared);
			machine.setItem(0, marked(G2Items.JUNK_VALUABLE, 1, 4));
			var changed = Disassembly.commit(player, "req-change");
			helper.assertTrue(changed.status() == Disassembly.Status.INVALID_INPUT,
					"a changed recycle amount must invalidate pending, got " + changed);
			helper.assertTrue(Profiles.ledger(player).pending("req-change") == null,
					"invalidated machine pending must be removed");
			helper.assertTrue(machine.getItem(0).getCount() == 1
							&& RecycleAmount.of(machine.getItem(0)) == 4
							&& Profiles.get(player).scrap == 0L,
					"invalidated pending must not consume or credit");

			machine.setItem(0, ItemStack.EMPTY);
			machine.setItem(1, marked(G2Items.JUNK_VALUABLE, 1, 5));
			var preparedFull = Disassembly.prepareMachine(player, "req-overflow", machine.getBlockPos());
			helper.assertTrue(preparedFull.status() == Disassembly.Status.PREPARED,
					"prepareMachine must record the next positive slot, got " + preparedFull);
			Profiles.get(player).scrap = Long.MAX_VALUE - 1L;
			var full = Disassembly.commit(player, "req-overflow");
			helper.assertTrue(full.status() == Disassembly.Status.BALANCE_FULL,
					"a balance unable to hold 5 must reject commit, got " + full);
			helper.assertTrue(Profiles.ledger(player).pending("req-overflow") != null
							&& machine.getItem(1).getCount() == 1
							&& Profiles.get(player).scrap == Long.MAX_VALUE - 1L,
					"balance-full commit must keep pending, item and balance");
			Profiles.get(player).scrap = 0L;
			var retried = Disassembly.commit(player, "req-overflow");
			helper.assertTrue(retried.status() == Disassembly.Status.DISMANTLED
							&& retried.scrap() == 5L,
					"retrying after capacity returns must commit once, got " + retried);
			helper.assertTrue(machine.getItem(1).isEmpty() && Profiles.get(player).scrap == 5L
							&& Profiles.ledger(player).pending("req-overflow") == null
							&& Profiles.ledger(player).completed("req-overflow") != null,
					"retry must consume, credit 5 and move pending to completed");
			player.closeContainer();
			helper.succeed();
		} finally {
			Profiles.setLedger(player, new DisassemblyLedger());
		}
	}

	@GameTest(maxTicks = 60)
	public void hopperInsertedStackProcessesThroughMachineMenuAndLedger(GameTestHelper helper) {
		BlockPos machineRel = new BlockPos(2, 2, 2);
		BlockPos hopperRel = new BlockPos(2, 3, 2);
		DisassemblyMachineBlockEntity machine = placeMachine(helper, machineRel);
		helper.setBlock(hopperRel, Blocks.HOPPER);
		HopperBlockEntity hopper = helper.getBlockEntity(hopperRel, HopperBlockEntity.class);
		helper.assertTrue(hopper != null, "the fixture hopper must have a block entity");
		hopper.setItem(0, marked(G2Items.JUNK_VALUABLE, 1, 9));
		ServerPlayer player = DisassemblyMachineGameTest.operator(helper, machine);
		Profiles.setLedger(player, new DisassemblyLedger());
		Profiles.get(player).scrap = 0;
		try {
			BlockPos hopperAbs = helper.absolutePos(hopperRel);
			BlockState hopperState = helper.getLevel().getBlockState(hopperAbs);
			HopperBlockEntity.pushItemsTick(helper.getLevel(), hopperAbs, hopperState, hopper);
			helper.assertTrue(hopper.getItem(0).isEmpty(), "the hopper must push into the machine");
			helper.assertTrue(machine.getItem(0).getCount() == 1
							&& RecycleAmount.of(machine.getItem(0)) == 9L,
					"the hopper-inserted stack must keep its recycle amount in the machine");

			helper.assertTrue(DisassemblyMenu.openFor(player, machine), "machine menu must open");
			DisassemblyMenu menu = (DisassemblyMenu) player.containerMenu;
			var request = menu.disassembleRequest(0);
			helper.assertTrue(request != null && request.valid(), "menu must build a valid request");
			helper.assertTrue(menu.accept(player, request),
					"the production menu must process a hopper-inserted stack");
			helper.assertTrue(menu.responseCode() == Disassembly.Status.DISMANTLED.ordinal() + 1,
					"hopper-fed request must report DISMANTLED, got " + menu.responseCode());
			helper.assertTrue(machine.getItem(0).isEmpty() && Profiles.get(player).scrap == 9L,
					"the hopper-inserted item must be consumed and credited exactly once");
			helper.assertTrue(Profiles.ledger(player).pending("menu:" + menu.token() + ":"
							+ request.request()) == null
							&& Profiles.ledger(player).completed("menu:" + menu.token() + ":"
									+ request.request()) != null,
					"the hopper-fed request must complete through the machine ledger");

			helper.assertTrue(menu.accept(player, request), "replaying the request returns the receipt");
			helper.assertTrue(menu.responseCode() == Disassembly.Status.REPLAYED.ordinal() + 1
							&& Profiles.get(player).scrap == 9L,
					"a replay must not credit the hopper-fed item twice");
			player.closeContainer();
			helper.succeed();
		} finally {
			player.closeContainer();
			DisassemblyMachineGameTest.releaseOperator(player);
		}
	}

	@GameTest(maxTicks = 60)
	public void destroyedMachineClearsPendingWithoutSwallowingDroppedStack(GameTestHelper helper) {
		BlockPos machineRel = new BlockPos(3, 2, 2);
		DisassemblyMachineBlockEntity machine = placeMachine(helper, machineRel);
		machine.setItem(0, marked(G2Items.JUNK_VALUABLE, 1, 9));
		ServerPlayer player = DisassemblyMachineGameTest.operator(helper, machine);
		Profiles.setLedger(player, new DisassemblyLedger());
		Profiles.get(player).scrap = 0;
		try {
			helper.assertTrue(DisassemblyMenu.openFor(player, machine), "machine menu must open");
			DisassemblyMenu menu = (DisassemblyMenu) player.containerMenu;
			var prepared = Disassembly.prepareMachine(player, "req-removed", machine.getBlockPos());
			helper.assertTrue(prepared.status() == Disassembly.Status.PREPARED,
					"prepareMachine must record pending before destruction, got " + prepared);
			helper.assertTrue(Profiles.ledger(player).pending("req-removed") != null,
					"the pending entry must exist before destruction");

			BlockPos machineAbs = helper.absolutePos(machineRel);
			helper.destroyBlock(machineRel);
			helper.assertTrue(helper.getLevel().getBlockState(machineAbs).isAir(),
					"destroying the machine must remove the block");
			List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
					new AABB(machineAbs).inflate(2.0),
					item -> item.isAlive() && item.getItem().is(G2Items.JUNK_VALUABLE));
			helper.assertTrue(drops.stream().anyMatch(item -> item.getItem().getCount() == 1
							&& RecycleAmount.of(item.getItem()) == 9L),
					"destroying the machine must drop its pending input without loss");

			var request = menu.disassembleRequest(0);
			helper.assertFalse(menu.accept(player, request),
					"a destroyed machine's menu must not accept the request");
			var committed = Disassembly.commit(player, "req-removed");
			helper.assertTrue(committed.status() == Disassembly.Status.INVALID_INPUT,
					"a missing machine must invalidate pending, got " + committed);
			helper.assertTrue(Profiles.ledger(player).pending("req-removed") == null
							&& Profiles.ledger(player).completed("req-removed") == null
							&& Profiles.get(player).scrap == 0L,
					"a missing machine must clear pending without consuming or crediting");
			helper.assertTrue(drops.stream().anyMatch(item -> item.isAlive()
							&& item.getItem().is(G2Items.JUNK_VALUABLE)
							&& item.getItem().getCount() == 1
							&& RecycleAmount.of(item.getItem()) == 9L),
					"clearing pending for a missing machine must not swallow the dropped stack");
			player.closeContainer();
			helper.succeed();
		} finally {
			player.closeContainer();
			DisassemblyMachineGameTest.releaseOperator(player);
		}
	}
}
