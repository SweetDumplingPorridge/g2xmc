package dev.g2xmc.player;

import dev.g2xmc.block.DisassemblyMachineBlockEntity;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.registry.G2Items;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import java.util.List;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;

/** D129: machine container order, zero skip, non-metal positive, hopper insertion, overflow. */
public final class DisassemblyMachineContainerGameTest {
	private static DisassemblyMachineBlockEntity placeMachine(GameTestHelper helper, BlockPos relative) {
		helper.setBlock(relative, G2Blocks.DISASSEMBLY_MACHINE);
		DisassemblyMachineBlockEntity machine =
				helper.getBlockEntity(relative, DisassemblyMachineBlockEntity.class);
		if (machine == null) {
			throw new IllegalStateException("disassembly machine block entity was not created");
		}
		return machine;
	}

	private static ItemStack stack(net.minecraft.world.item.Item item, int count, long recycle) {
		ItemStack stack = new ItemStack(item, count);
		new RecycleAmount(recycle).setOn(stack);
		return stack;
	}

	@GameTest(maxTicks = 60)
	public void firstPositiveSlotWinsAndZeroSlotsAreUntouched(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Profiles.get(player).scrap = 0;
		DisassemblyMachineBlockEntity machine = placeMachine(helper, new BlockPos(2, 2, 2));
		ItemStack zero = stack(G2Items.JUNK_VALUABLE, 2, 0);
		ItemStack first = stack(G2Items.AMMO_RECYCLABLE, 1, 7);
		ItemStack nonMetal = stack(Items.APPLE, 1, 3);
		machine.setItem(0, zero);
		machine.setItem(1, first);
		machine.setItem(2, nonMetal);

		helper.assertFalse(machine.isEmpty(), "the machine must expose its container contents");
		helper.assertTrue(DisassemblyMachineBlockEntity.SLOTS == 36,
				"the workstation container reuses the 36-slot read-only screen");
		var processed = machine.processFirst(player);
		helper.assertTrue(processed.outcome() == DisassemblyMachineBlockEntity.Outcome.PROCESSED
						&& processed.slot() == 1 && processed.scrap() == 7L,
				"the first positive slot after a zero slot must be processed, got " + processed);
		helper.assertTrue(machine.getItem(0).getCount() == 2 && RecycleAmount.of(machine.getItem(0)) == 0,
				"a zero-recycle stack must not be consumed or changed");
		helper.assertTrue(machine.getItem(1).isEmpty(), "the processed slot must consume one item");
		helper.assertTrue(Profiles.get(player).scrap == 7L, "the configured recycle amount must be credited");

		var second = machine.processFirst(player);
		helper.assertTrue(second.outcome() == DisassemblyMachineBlockEntity.Outcome.PROCESSED
						&& second.slot() == 2 && second.scrap() == 3L,
				"a non-metal category with a positive amount must also be processed, got " + second);
		helper.assertTrue(Profiles.get(player).scrap == 10L,
				"both positive stacks must credit their configured amounts");

		var skipped = machine.processFirst(player);
		helper.assertTrue(skipped.outcome() == DisassemblyMachineBlockEntity.Outcome.NO_RECYCLE
						&& Profiles.get(player).scrap == 10L
						&& machine.getItem(0).getCount() == 2,
				"only zero-recycle stacks left must report NO_RECYCLE without consuming");
		machine.setItem(0, ItemStack.EMPTY);
		helper.assertTrue(machine.processFirst(player).outcome() == DisassemblyMachineBlockEntity.Outcome.EMPTY,
				"an empty container must report EMPTY");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void overflowRejectsWithoutConsumingMachineInput(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Profiles.get(player).scrap = Long.MAX_VALUE - 1L;
		DisassemblyMachineBlockEntity machine = placeMachine(helper, new BlockPos(3, 2, 3));
		machine.setItem(0, stack(G2Items.JUNK_VALUABLE, 1, 5));
		var refused = machine.processFirst(player);
		helper.assertTrue(refused.outcome() == DisassemblyMachineBlockEntity.Outcome.BALANCE_FULL,
				"a full balance must reject before consuming, got " + refused);
		helper.assertTrue(machine.getItem(0).getCount() == 1
						&& Profiles.get(player).scrap == Long.MAX_VALUE - 1L,
				"a refused overflow must leave the item and balance unchanged");
		Profiles.get(player).scrap = Long.MAX_VALUE - 5L;
		var exact = machine.processFirst(player);
		helper.assertTrue(exact.outcome() == DisassemblyMachineBlockEntity.Outcome.PROCESSED
						&& Profiles.get(player).scrap == Long.MAX_VALUE
						&& machine.getItem(0).isEmpty(),
				"an exact capacity boundary must process and credit once, got " + exact);
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void hopperInsertsIntoBuiltInContainerAndEntersSameProcessingOrder(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Profiles.get(player).scrap = 0;
		BlockPos machineRel = new BlockPos(2, 2, 2);
		BlockPos hopperRel = new BlockPos(2, 3, 2);
		DisassemblyMachineBlockEntity machine = placeMachine(helper, machineRel);
		helper.setBlock(hopperRel, Blocks.HOPPER);
		HopperBlockEntity hopper = helper.getBlockEntity(hopperRel, HopperBlockEntity.class);
		helper.assertTrue(hopper != null, "the fixture hopper must have a block entity");
		hopper.setItem(0, stack(G2Items.JUNK_VALUABLE, 1, 9));

		BlockPos hopperAbs = helper.absolutePos(hopperRel);
		BlockState hopperState = helper.getLevel().getBlockState(hopperAbs);
		HopperBlockEntity.pushItemsTick(helper.getLevel(), hopperAbs, hopperState, hopper);
		helper.assertTrue(hopper.getItem(0).isEmpty(),
				"the hopper must push its single item into the machine's built-in container");
		helper.assertTrue(machine.getItem(0).getCount() == 1 && RecycleAmount.of(machine.getItem(0)) == 9,
				"the inserted stack must be visible in the machine container with its data");

		var processed = machine.processFirst(player);
		helper.assertTrue(processed.outcome() == DisassemblyMachineBlockEntity.Outcome.PROCESSED
						&& processed.slot() == 0 && processed.scrap() == 9L,
				"the hopper-inserted stack must enter the same processing path, got " + processed);
		helper.assertTrue(machine.getItem(0).isEmpty() && Profiles.get(player).scrap == 9L,
				"processing must consume the hopper-inserted item");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void recycleAmountSurvivesPersistenceAndNetworkSync(GameTestHelper helper) {
		ItemStack tagged = stack(G2Items.JUNK_VALUABLE, 1, 7);
		var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		Tag saved = ItemStack.CODEC.encodeStart(ops, tagged).getOrThrow();
		ItemStack loaded = ItemStack.CODEC.parse(ops, saved).getOrThrow();
		helper.assertTrue(RecycleAmount.of(loaded) == 7L,
				"the recycle amount component must survive item persistence");
		RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(),
				helper.getLevel().registryAccess());
		ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, tagged);
		ItemStack synced = ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer);
		helper.assertTrue(RecycleAmount.of(synced) == 7L,
				"the recycle amount component must survive item network sync");
		helper.assertTrue(RecycleAmount.of(new ItemStack(G2Items.JUNK_VALUABLE)) == 0L,
				"an unmarked item must have zero recycle amount");
		boolean rejected = false;
		try {
			new RecycleAmount(-1);
		} catch (IllegalArgumentException expectedFailure) {
			rejected = true;
		}
		helper.assertTrue(rejected, "a negative recycle amount must be rejected");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void machineContainerSurvivesBlockEntitySaveAndLoad(GameTestHelper helper) {
		DisassemblyMachineBlockEntity machine = placeMachine(helper, new BlockPos(4, 2, 4));
		machine.setItem(0, stack(G2Items.JUNK_VALUABLE, 2, 9));
		machine.setItem(4, stack(G2Items.AMMO_RECYCLABLE, 1, 7));
		CompoundTag saved = machine.saveWithFullMetadata(helper.getLevel().registryAccess());
		DisassemblyMachineBlockEntity loaded = new DisassemblyMachineBlockEntity(
				machine.getBlockPos(), machine.getBlockState());
		loaded.loadWithComponents(TagValueInput.create(
				ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), saved));
		helper.assertTrue(loaded.getItem(0).getCount() == 2 && RecycleAmount.of(loaded.getItem(0)) == 9
						&& loaded.getItem(0).is(G2Items.JUNK_VALUABLE),
				"slot data and recycle amount must survive block entity save/load");
		helper.assertTrue(loaded.getItem(4).getCount() == 1 && RecycleAmount.of(loaded.getItem(4)) == 7
						&& loaded.getItem(4).is(G2Items.AMMO_RECYCLABLE),
				"other slots must survive block entity save/load");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void hopperCannotExtractFromMachineButBreakingDropsContents(GameTestHelper helper) {
		BlockPos machineRel = new BlockPos(2, 2, 2);
		BlockPos hopperRel = new BlockPos(2, 1, 2);
		DisassemblyMachineBlockEntity machine = placeMachine(helper, machineRel);
		ItemStack input = stack(G2Items.JUNK_VALUABLE, 1, 9);
		machine.setItem(0, input);
		helper.setBlock(hopperRel, Blocks.HOPPER);
		HopperBlockEntity hopper = helper.getBlockEntity(hopperRel, HopperBlockEntity.class);
		helper.assertTrue(hopper != null, "the fixture hopper must have a block entity");
		HopperBlockEntity.suckInItems(helper.getLevel(), hopper);
		helper.assertTrue(hopper.isEmpty() && machine.getItem(0).getCount() == 1,
				"external hopper extraction is not defined and must not pull machine contents");

		BlockPos machineAbs = helper.absolutePos(machineRel);
		helper.destroyBlock(machineRel);
		helper.assertTrue(helper.getLevel().getBlockState(machineAbs).isAir(),
				"breaking the machine removes the block");
		List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
				new AABB(machineAbs).inflate(2.0),
				item -> item.isAlive() && item.getItem().is(G2Items.JUNK_VALUABLE));
		helper.assertTrue(drops.stream().anyMatch(item -> item.getItem().getCount() == 1
						&& RecycleAmount.of(item.getItem()) == 9L),
				"breaking the machine must drop its built-in container contents without loss");
		helper.succeed();
	}
}
