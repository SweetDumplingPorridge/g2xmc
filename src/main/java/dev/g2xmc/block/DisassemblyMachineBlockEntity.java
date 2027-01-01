package dev.g2xmc.block;

import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.equipment.GearBonus;
import dev.g2xmc.player.Economy;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.player.RecycleAmount;
import dev.g2xmc.registry.G2Blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Built-in container and first-slice processing for the disassembly workstation
 * (D129).
 *
 * <p>The machine owns its input slots; hoppers may insert into them (external
 * hopper extraction is deliberately not defined in this slice and is refused
 * through the face API). Processing walks the slots in vanilla hopper order,
 * skips empty and zero-recycle stacks, and consumes one item from the first
 * stack whose data carries a positive recycle amount. The output is the
 * configured amount of scrap (ammo material) credited to the requesting
 * player; a balance that cannot hold the whole amount rejects without
 * consuming. The 36-slot container (D130) reuses the existing read-only screen;
 * fixture amounts remain authored values, not decoded pricing.
 */
public class DisassemblyMachineBlockEntity extends BlockEntity implements WorldlyContainer {
	/** 36 slots (authored first-slice size) so the existing 36-slot workstation screen can reuse it. */
	public static final int SLOTS = 36;
	/** Decoded "ammo material disassembly rate" raw channel. */
	public static final int RAW_RECYCLE_RATE_CHANNEL = 50;
	private static final int[] ALL_SLOTS = java.util.stream.IntStream.range(0, SLOTS).toArray();
	private final NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);

	public enum Outcome {
		EMPTY,
		NO_RECYCLE,
		BALANCE_FULL,
		PROCESSED,
		UNAVAILABLE
	}

	public record Result(Outcome outcome, int slot, long scrap) {
		public Result {
			if (outcome == null) {
				throw new IllegalArgumentException("outcome must not be null");
			}
		}
	}

	public DisassemblyMachineBlockEntity(BlockPos pos, BlockState state) {
		super(G2Blocks.DISASSEMBLY_MACHINE_BE, pos, state);
	}

	/**
	 * Applies raw channel 50 without inflating a fixed five-scrap fixture:
	 * only whole extra scrap is added and empty gear keeps the base amount.
	 */
	public static long scrapWithGear(ServerPlayer player, ItemStack stack, long base) {
		if (base <= 0 || stack.is(dev.g2xmc.registry.G2Items.AMMO_RECYCLABLE)) {
			return base;
		}
		// The talent text and equipment channel 50 both specify scrap recovery.
		double rate = GearBonus.value(player, RAW_RECYCLE_RATE_CHANNEL)
				+ dev.g2xmc.talent.TalentModifiers.effect(player, "S_20_make_bullet_rate%_gain%");
		if (rate < 0) return Math.max(1L, base - (long) Math.floor(-rate * base));
		if (!(rate > 0.0) || !Double.isFinite(rate)) {
			return base;
		}
		double extra = Math.floor(base * rate);
		if (!Double.isFinite(extra) || extra >= Long.MAX_VALUE - base) {
			return Long.MAX_VALUE;
		}
		return base + (long)extra;
	}

	/**
	 * Processes the first recyclable item in slot order. Zero-recycle stacks are
	 * left untouched; an overflow rejects before either side changes.
	 */
	public Result processFirst(ServerPlayer player) {
		if (player == null || !(level instanceof ServerLevel)) {
			return new Result(Outcome.UNAVAILABLE, -1, 0);
		}
		boolean any = false;
		for (int slot = 0; slot < SLOTS; slot++) {
			ItemStack stack = items.get(slot);
			if (stack.isEmpty()) {
				continue;
			}
			any = true;
			long base = RecycleAmount.of(stack);
			if (base <= 0) {
				continue;
			}
			long amount = scrapWithGear(player, stack, base);
			long balance = Economy.get(Profiles.get(player), EconomyRules.Currency.SCRAP);
			if (amount > Long.MAX_VALUE - balance) {
				return new Result(Outcome.BALANCE_FULL, slot, 0);
			}
			stack.shrink(1);
			if (stack.isEmpty()) {
				items.set(slot, ItemStack.EMPTY);
			}
			long balanceBefore = Profiles.get(player).scrap;
			long credited = Economy.add(Profiles.get(player), EconomyRules.Currency.SCRAP, amount) - balanceBefore;
			CommissionBoard.progress(player, CommissionBoard.Kind.DISASSEMBLE, credited);
			setChanged();
			return new Result(Outcome.PROCESSED, slot, amount);
		}
		return new Result(any ? Outcome.NO_RECYCLE : Outcome.EMPTY, -1, 0);
	}

	@Override
	public int getContainerSize() {
		return SLOTS;
	}

	@Override
	public boolean isEmpty() {
		for (ItemStack stack : items) {
			if (!stack.isEmpty()) {
				return false;
			}
		}
		return true;
	}

	@Override
	public ItemStack getItem(int slot) {
		return slot >= 0 && slot < SLOTS ? items.get(slot) : ItemStack.EMPTY;
	}

	@Override
	public ItemStack removeItem(int slot, int count) {
		if (slot < 0 || slot >= SLOTS || count <= 0) {
			return ItemStack.EMPTY;
		}
		ItemStack removed = items.get(slot).split(count);
		if (items.get(slot).isEmpty()) {
			items.set(slot, ItemStack.EMPTY);
		}
		if (!removed.isEmpty()) {
			setChanged();
		}
		return removed;
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		if (slot < 0 || slot >= SLOTS) {
			return ItemStack.EMPTY;
		}
		ItemStack removed = items.get(slot);
		items.set(slot, ItemStack.EMPTY);
		return removed;
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		if (slot < 0 || slot >= SLOTS) {
			return;
		}
		ItemStack stored = stack == null ? ItemStack.EMPTY : stack;
		if (stored.getCount() > getMaxStackSize()) {
			stored.setCount(getMaxStackSize());
		}
		items.set(slot, stored);
		setChanged();
	}

	@Override
	public int getMaxStackSize() {
		return 64;
	}

	@Override
	public boolean stillValid(Player player) {
		return Container.stillValidBlockEntity(this, player);
	}

	@Override
	public void setChanged() {
		super.setChanged();
	}

	@Override
	public void clearContent() {
		for (int i = 0; i < SLOTS; i++) {
			items.set(i, ItemStack.EMPTY);
		}
		setChanged();
	}

	@Override
	public int[] getSlotsForFace(Direction direction) {
		return ALL_SLOTS;
	}

	@Override
	public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction direction) {
		return slot >= 0 && slot < SLOTS && !stack.isEmpty();
	}

	@Override
	public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction direction) {
		// Only hopper insertion is defined for this slice; external extraction is
		// intentionally not exposed.
		return false;
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		ContainerHelper.saveAllItems(output, items, true);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		for (int i = 0; i < SLOTS; i++) {
			items.set(i, ItemStack.EMPTY);
		}
		ContainerHelper.loadAllItems(input, items);
	}

	/** A hopper may fill the buffer. Only a licensed workshop may process its contents. */
	public boolean canOperate(net.minecraft.server.level.ServerPlayer player) {
		return !getBlockState().is(G2Blocks.AMMO_PRESS)
				|| dev.g2xmc.world.camp.FacilityBindings.valid((net.minecraft.server.level.ServerLevel) player.level(),
						getBlockPos(), dev.g2xmc.world.camp.FacilityAuthorization.Facility.AMMO_RECYCLING_STATION);
	}
}
