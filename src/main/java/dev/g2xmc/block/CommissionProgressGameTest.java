package dev.g2xmc.block;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.ItemDefinitions;
import dev.g2xmc.player.Disassembly;
import dev.g2xmc.player.DisassemblyLedger;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.player.RecycleAmount;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;

/** Commission progress follows successful disassembly/sale effects exactly once. */
public final class CommissionProgressGameTest {
	private record Sample(int id, String section) {
	}

	private static void commission(ServerPlayer player, CommissionBoard.Kind kind, int required) {
		CommissionBoard.State state = CommissionBoard.state(player);
		List<CommissionBoard.Entry> entries = new ArrayList<>(CommissionBoard.ENTRIES);
		entries.add(CommissionBoardGameTest.fixture(kind, required, 0, 300L, 30L, 200.0, false));
		entries.add(CommissionBoardGameTest.fixture(CommissionBoard.Kind.HUNT, 5, 0,
				300L, 30L, 200.0, false));
		entries.add(CommissionBoardGameTest.fixture(CommissionBoard.Kind.HUNT, 5, 0,
				300L, 30L, 200.0, false));
		state.entries = entries;
	}

	private static int progress(ServerPlayer player, CommissionBoard.Kind kind) {
		for (CommissionBoard.Entry entry : CommissionBoard.state(player).entries) {
			if (entry.kind() == kind) {
				return entry.progress();
			}
		}
		return 0;
	}

	private static void clear(ServerPlayer player) {
		player.getInventory().clearContent();
		player.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
	}

	private static ItemStack marked(Item item, int count, long recycle) {
		ItemStack stack = new ItemStack(item, count);
		new RecycleAmount(recycle).setOn(stack);
		return stack;
	}

	private static Sample pricedSample() {
		for (ItemDefinitions.Entry entry : GameplayData.items().entries().values()) {
			if (!"equipment".equals(entry.section()) && entry.money() > 0.0
					&& G2Items.catalogueItem(entry.globalId()) != null) {
				return new Sample(entry.globalId(), entry.section());
			}
		}
		throw new IllegalStateException("formal table has no priced non-equipment sample");
	}

	@GameTest(maxTicks = 60)
	public void inventoryDisassemblyCountsActualScrapExactlyOnce(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			clear(player);
			Profiles.setLedger(player, new DisassemblyLedger());
			Disassembly.Rule rule = new Disassembly.Rule(G2Items.JUNK_VALUABLE, 5L);
			commission(player, CommissionBoard.Kind.DISASSEMBLE, 20000);
			player.getInventory().setItem(0, new ItemStack(G2Items.JUNK_VALUABLE, 2));
			Profiles.get(player).scrap = 0L;

			Disassembly.Result zero = Disassembly.dismantle(player, 0, 1,
					new Disassembly.Rule(G2Items.JUNK_VALUABLE, 0L));
			helper.assertTrue(zero.status() == Disassembly.Status.ZERO_OUTPUT,
					"zero-output rule must fail, got " + zero);
			helper.assertTrue(progress(player, CommissionBoard.Kind.DISASSEMBLE) == 0,
					"a failed zero-output dismantle must not count toward the commission");

			Profiles.get(player).scrap = Long.MAX_VALUE;
			Disassembly.Result full = Disassembly.dismantle(player, 0, 1, rule);
			helper.assertTrue(full.status() == Disassembly.Status.BALANCE_FULL,
					"full balance must reject, got " + full);
			helper.assertTrue(progress(player, CommissionBoard.Kind.DISASSEMBLE) == 0,
					"a full-balance dismantle must not count toward the commission");
			helper.assertTrue(player.getInventory().getItem(0).getCount() == 2,
					"a failed dismantle must keep its input");

			Profiles.get(player).scrap = 0L;
			Disassembly.Result applied = Disassembly.dismantle(player, 0, 2, rule);
			helper.assertTrue(applied.applied() && applied.consumed() == 2,
					"two-item dismantle must succeed, got " + applied);
			helper.assertTrue(progress(player, CommissionBoard.Kind.DISASSEMBLE) == Profiles.get(player).scrap,
					"commission must advance by the actual two-item payout, got "
							+ progress(player, CommissionBoard.Kind.DISASSEMBLE));

			commission(player, CommissionBoard.Kind.DISASSEMBLE, 20000);
			player.getInventory().setItem(1, new ItemStack(G2Items.JUNK_VALUABLE, 2));
			Disassembly.Result prepared = Disassembly.prepare(player, "commission-1", 1, 1, rule);
			helper.assertTrue(prepared.status() == Disassembly.Status.PREPARED,
					"prepare must not apply, got " + prepared);
			helper.assertTrue(progress(player, CommissionBoard.Kind.DISASSEMBLE) == 0,
					"prepare without consumption must not count");

			Profiles.get(player).scrap = Long.MAX_VALUE;
			Disassembly.Result blocked = Disassembly.commit(player, "commission-1");
			helper.assertTrue(blocked.status() == Disassembly.Status.BALANCE_FULL,
					"commit must recheck balance, got " + blocked);
			helper.assertTrue(progress(player, CommissionBoard.Kind.DISASSEMBLE) == 0,
					"a refused commit must not count");

			Profiles.get(player).scrap = 100L;
			Disassembly.Result committed = Disassembly.commit(player, "commission-1");
			helper.assertTrue(committed.applied() && committed.consumed() == 1,
					"commit must consume once, got " + committed);
			helper.assertTrue(progress(player, CommissionBoard.Kind.DISASSEMBLE) == Profiles.get(player).scrap - 100,
					"commit must count exactly the consumed amount");

			Disassembly.Result replay = Disassembly.dismantleOnce(player, "commission-1", 1, 1, rule);
			helper.assertTrue(replay.status() == Disassembly.Status.REPLAYED,
					"duplicate request must replay, got " + replay);
			helper.assertTrue(progress(player, CommissionBoard.Kind.DISASSEMBLE) == Profiles.get(player).scrap - 100,
					"a replayed request must not count again");

			Disassembly.Result next = Disassembly.dismantleOnce(player, "commission-2", 1, 1, rule);
			helper.assertTrue(next.applied(),
					"a fresh request must consume the remaining item, got " + next);
			helper.assertTrue(progress(player, CommissionBoard.Kind.DISASSEMBLE) == Profiles.get(player).scrap - 100,
					"the fresh request must add one, got "
							+ progress(player, CommissionBoard.Kind.DISASSEMBLE));
			helper.succeed();
		} finally {
			Profiles.setLedger(player, new DisassemblyLedger());
			clear(player);
		}
	}

	@GameTest(maxTicks = 60)
	public void machineProcessingAndHopperPathCountOnlyPlayerConsumptionOnce(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			clear(player);
			Profiles.setLedger(player, new DisassemblyLedger());
			commission(player, CommissionBoard.Kind.DISASSEMBLE, 20000);
			Profiles.get(player).scrap = 0L;

			BlockPos machineRel = new BlockPos(2, 2, 2);
			BlockPos hopperRel = new BlockPos(2, 3, 2);
			helper.setBlock(machineRel, G2Blocks.DISASSEMBLY_MACHINE);
			DisassemblyMachineBlockEntity machine =
					helper.getBlockEntity(machineRel, DisassemblyMachineBlockEntity.class);
			helper.assertTrue(machine != null, "disassembly machine block entity must exist");
			helper.setBlock(hopperRel, Blocks.HOPPER);
			HopperBlockEntity hopper = helper.getBlockEntity(hopperRel, HopperBlockEntity.class);
			helper.assertTrue(hopper != null, "fixture hopper must exist");
			hopper.setItem(0, marked(G2Items.JUNK_VALUABLE, 1, 7));
			BlockPos hopperAbs = helper.absolutePos(hopperRel);
			HopperBlockEntity.pushItemsTick(helper.getLevel(), hopperAbs,
					helper.getLevel().getBlockState(hopperAbs), hopper);
			helper.assertTrue(hopper.isEmpty() && machine.getItem(0).getCount() == 1,
					"hopper must only insert the marked item into the machine");
			helper.assertTrue(progress(player, CommissionBoard.Kind.DISASSEMBLE) == 0,
					"a playerless hopper insertion must not count as a player disassembly");

			DisassemblyMachineBlockEntity.Result noPlayer = machine.processFirst(null);
			helper.assertTrue(noPlayer.outcome() == DisassemblyMachineBlockEntity.Outcome.UNAVAILABLE,
					"processing without a player must be unavailable, got " + noPlayer);
			helper.assertTrue(progress(player, CommissionBoard.Kind.DISASSEMBLE) == 0
							&& machine.getItem(0).getCount() == 1,
					"a playerless attempt must not count or consume the machine input");

			Profiles.get(player).scrap = Long.MAX_VALUE;
			DisassemblyMachineBlockEntity.Result full = machine.processFirst(player);
			helper.assertTrue(full.outcome() == DisassemblyMachineBlockEntity.Outcome.BALANCE_FULL,
					"full balance must reject machine processing, got " + full);
			helper.assertTrue(progress(player, CommissionBoard.Kind.DISASSEMBLE) == 0
							&& machine.getItem(0).getCount() == 1,
					"a full-balance machine failure must not count or consume");

			Profiles.get(player).scrap = 0L;
			DisassemblyMachineBlockEntity.Result processed = machine.processFirst(player);
			helper.assertTrue(processed.outcome() == DisassemblyMachineBlockEntity.Outcome.PROCESSED
							&& processed.scrap() == 7L && machine.isEmpty(),
					"the hopper-inserted item must process once, got " + processed);
			helper.assertTrue(progress(player, CommissionBoard.Kind.DISASSEMBLE) == 7,
					"one processed machine item must count as one");

			commission(player, CommissionBoard.Kind.DISASSEMBLE, 20000);
			machine.setItem(0, marked(G2Items.JUNK_VALUABLE, 1, 7));
			Profiles.get(player).scrap = 0L;
			Disassembly.Result once = Disassembly.dismantleOnceMachine(
					player, "machine-commission-1", machine.getBlockPos());
			helper.assertTrue(once.applied() && once.consumed() == 1 && machine.isEmpty(),
					"machine ledger path must consume one item, got " + once);
			helper.assertTrue(progress(player, CommissionBoard.Kind.DISASSEMBLE) == 7,
					"machine ledger path must count one");

			Disassembly.Result replay = Disassembly.dismantleOnceMachine(
					player, "machine-commission-1", machine.getBlockPos());
			helper.assertTrue(replay.status() == Disassembly.Status.REPLAYED,
					"replayed machine request must not consume again, got " + replay);
			helper.assertTrue(progress(player, CommissionBoard.Kind.DISASSEMBLE) == 7,
					"a replayed machine request must not count again");

			machine.setItem(0, marked(G2Items.JUNK_VALUABLE, 1, 7));
			Profiles.get(player).scrap = Long.MAX_VALUE;
			Disassembly.Result machineFull = Disassembly.dismantleOnceMachine(
					player, "machine-commission-full", machine.getBlockPos());
			helper.assertTrue(machineFull.status() == Disassembly.Status.BALANCE_FULL,
					"full balance must reject the machine ledger path, got " + machineFull);
			helper.assertTrue(progress(player, CommissionBoard.Kind.DISASSEMBLE) == 7
							&& machine.getItem(0).getCount() == 1,
					"a refused machine ledger request must not count or consume");
			helper.succeed();
		} finally {
			Profiles.setLedger(player, new DisassemblyLedger());
			clear(player);
		}
	}

	@GameTest(maxTicks = 60)
	public void tanukiSingleAndBulkSalesCountActualItemsOnlyOnSuccess(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Sample sample = pricedSample();
		Item item = G2Items.catalogueItem(sample.id());
		TanukiShop.configure(new TanukiShop.Rules(1, 4.0, 0.7, 1L,
				Set.of(sample.section()), List.of(sample.id())));
		try {
			clear(player);
			commission(player, CommissionBoard.Kind.SELL, 20000);
			player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STONE, 1));
			Profiles.get(player).credits = 10L;
			helper.assertFalse(TanukiShop.apply(player, TanukiShop.sellSlot(player)),
					"non-formal item must not sell");
			helper.assertTrue(progress(player, CommissionBoard.Kind.SELL) == 0,
					"a rejected single sale must not count");

			player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(item, 2));
			Profiles.get(player).credits = Long.MAX_VALUE;
			helper.assertFalse(TanukiShop.apply(player, TanukiShop.sellSlot(player)),
					"overflowing single sale must fail");
			helper.assertTrue(progress(player, CommissionBoard.Kind.SELL) == 0
							&& player.getMainHandItem().getCount() == 2,
					"a failed single sale must not count or consume");

			Profiles.get(player).credits = 0L;
			helper.assertTrue(TanukiShop.apply(player, TanukiShop.sellSlot(player)),
					"formal single sale must succeed");
			helper.assertTrue(player.getMainHandItem().getCount() == 1,
					"single sale must consume exactly one item");
			helper.assertTrue(progress(player, CommissionBoard.Kind.SELL) == Profiles.get(player).credits,
					"single sale must count the single sale proceeds");

			clear(player);
			commission(player, CommissionBoard.Kind.SELL, 20000);
			player.getInventory().setItem(0, new ItemStack(item, 2));
			player.getInventory().setItem(1, new ItemStack(item, 3));
			Profiles.get(player).credits = 0L;
			helper.assertTrue(TanukiShop.sellAll(player, "all"),
					"bulk sale must succeed");
			helper.assertTrue(player.getInventory().getItem(0).isEmpty()
							&& player.getInventory().getItem(1).isEmpty(),
					"bulk sale must remove every sold item");
			helper.assertTrue(progress(player, CommissionBoard.Kind.SELL) == Profiles.get(player).credits,
					"bulk sale must count the total proceeds of five items, got "
							+ progress(player, CommissionBoard.Kind.SELL));

			commission(player, CommissionBoard.Kind.SELL, 20000);
			player.getInventory().setItem(0, new ItemStack(item, 1));
			Profiles.get(player).credits = Long.MAX_VALUE;
			helper.assertFalse(TanukiShop.sellAll(player, "all"),
					"overflowing bulk sale must fail");
			helper.assertTrue(progress(player, CommissionBoard.Kind.SELL) == 0
							&& player.getInventory().getItem(0).getCount() == 1,
					"a failed bulk sale must not count or consume");
			helper.succeed();
		} finally {
			TanukiShop.configure(TanukiShop.DEFAULTS);
			clear(player);
		}
	}
}
