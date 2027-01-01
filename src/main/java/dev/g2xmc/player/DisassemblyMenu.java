package dev.g2xmc.player;

import java.util.UUID;

import dev.g2xmc.G2xmc;
import dev.g2xmc.block.DisassemblyMachineBlockEntity;
import dev.g2xmc.block.TradeMenu;
import dev.g2xmc.combat.ActionGate;
import dev.g2xmc.combat.CombatState;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Read-only server-owned workstation menu for the machine's built-in container
 * (D130; D123 first slice).
 *
 * <p>The first 36 slots mirror the machine and the next 36 mirror the pack.
 * Cursor mutations stay disabled. Explicit transfers preserve the entire stack.
 * A dismantling request
 * is a C2S intent resolved on the server and every request carries a
 * menu/session/sequence tuple so the D122 ledger (including machine-pending
 * entries) can make retries idempotent. The machine processes the first slot in
 * hopper order with a positive recycle amount, ignoring the selected slot; the
 * client uses a dummy container whose contents are synchronised by vanilla.
 */
public final class DisassemblyMenu extends AbstractContainerMenu {
	public static final int SLOTS = DisassemblyMachineBlockEntity.SLOTS;
	public static final ExtendedMenuType<DisassemblyMenu, Long> TYPE =
			new ExtendedMenuType<>((id, inventory, token) -> new DisassemblyMenu(id, inventory, token, null, null),
					ByteBufCodecs.LONG);
	private final Inventory inventory;
	private final ServerPlayer owner;
	private final DisassemblyMachineBlockEntity machine;
	private final Level openedLevel;
	private final long token;
	private final DataSlot response = addDataSlot(DataSlot.standalone());
	private long sentRequest;
	private long acceptedRequest;

	public static void init() {
		Registry.register(BuiltInRegistries.MENU, G2xmc.id("disassembly_machine"), TYPE);
	}

	private DisassemblyMenu(int id, Inventory inventory, long token, ServerPlayer owner,
			DisassemblyMachineBlockEntity machine) {
		super(TYPE, id);
		this.inventory = inventory;
		this.owner = owner;
		this.machine = machine;
		this.openedLevel = owner == null ? null : owner.level();
		this.token = token;
		Container slots = machine != null ? machine : new SimpleContainer(SLOTS);
		for (int i = 0; i < SLOTS; i++) {
			int x = 16 + i % 9 * 20;
			int y = i < 9 ? 120 : 52 + (i - 9) / 9 * 20;
			addSlot(new Slot(slots, i, x, y) {
				@Override public boolean mayPlace(ItemStack stack) { return false; }
				@Override public boolean mayPickup(Player player) { return false; }
			});
		}
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			addSlot(new Slot(inventory, i, 0, 0) {
				@Override public boolean mayPlace(ItemStack stack) { return false; }
				@Override public boolean mayPickup(Player player) { return false; }
			});
		}
	}

	/** Move one selected stack to an empty slot. A full destination leaves the source untouched. */
	@Override public boolean clickMenuButton(Player player, int button) {
		if (owner == null || !stillValid(player) || !getCarried().isEmpty()) return false;
		if (button == TradeMenu.OPEN || button == TradeMenu.STORED)
			return TradeMenu.open(owner, machine.getBlockPos(), button == TradeMenu.OPEN ? TradeMenu.Kind.PACK : TradeMenu.Kind.MACHINE);
		if (button < 0 || button >= SLOTS + Inventory.INVENTORY_SIZE) return false;
		boolean deposit = button >= SLOTS;
		Container source = deposit ? inventory : machine;
		Container target = deposit ? machine : inventory;
		int from = deposit ? button - SLOTS : button;
		var stack = source.getItem(from);
		if (stack.isEmpty() || deposit && RecycleAmount.of(stack) <= 0
				|| stack.getCount() > target.getMaxStackSize() || stack.getCount() > stack.getMaxStackSize()) return false;
		int capacity = deposit ? SLOTS : Inventory.INVENTORY_SIZE;
		for (int i = 0; i < capacity; i++) {
			if (!target.getItem(i).isEmpty() || !target.canPlaceItem(i, stack)) continue;
			var moved = source.removeItem(from, stack.getCount());
			if (moved.isEmpty()) return false;
			target.setItem(i, moved);
			source.setChanged();
			target.setChanged();
			response.set(0);
			return true;
		}
		return false;
	}

	private static long newToken() {
		// A fresh positive long per menu, not a process-local counter: a server
		// restart must not reuse token=1 and collide with a persistent ledger receipt.
		long token = UUID.randomUUID().getMostSignificantBits() & Long.MAX_VALUE;
		return token == 0L ? 1L : token;
	}

	static DisassemblyMenu forServer(int menuId, ServerPlayer player, DisassemblyMachineBlockEntity machine) {
		return new DisassemblyMenu(menuId, player.getInventory(), newToken(), player, machine);
	}

	private static boolean eligible(ServerPlayer player) {
		return player != null && ActionGate.canAct(player)
				&& !CombatState.isActive(player.getUUID());
	}

	public static boolean openFor(ServerPlayer player, DisassemblyMachineBlockEntity machine) {
		if (machine == null || !eligible(player)) {
			return false;
		}
		return player.openMenu(new ExtendedMenuProvider<Long>() {
			private DisassemblyMenu menu;

			@Override public Component getDisplayName() {
				return Component.translatable("menu.g2xmc.disassembly");
			}

			@Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player viewer) {
				if (viewer != player || inventory != player.getInventory()) {
					return null;
				}
				menu = forServer(id, player, machine);
				return menu;
			}

			@Override public Long getScreenOpeningData(ServerPlayer viewer) {
				return menu == null ? 0L : menu.token;
			}
		}).isPresent();
	}

	@Override
	public boolean stillValid(Player player) {
		if (owner == null) {
			return player.getInventory() == inventory;
		}
		return player == owner && owner.containerMenu == this && owner.level() == openedLevel
				&& eligible(owner)
				&& machine != null && machine.stillValid(owner) && machine.canOperate(owner)
				&& owner.level().getBlockEntity(machine.getBlockPos()) == machine;
	}

	@Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }

	@Override public void clicked(int slot, int button, ContainerInput input, Player player) {
		// Read-only view of the machine container: no transfer or mutation here.
	}
	@Override public void removed(Player player) {
		super.removed(player);
	}

	public dev.g2xmc.player.DisassemblyNetwork.Payload disassembleRequest(int slot) {
		if (slot < 0 || slot >= SLOTS || token <= 0) {
			return null;
		}
		return new dev.g2xmc.player.DisassemblyNetwork.Payload(containerId, slot, token, ++sentRequest);
	}

	boolean accept(ServerPlayer player, dev.g2xmc.player.DisassemblyNetwork.Payload request) {
		if (request == null || !request.valid() || !stillValid(player) || machine == null
				|| request.menuId() != containerId || request.session() != token
				|| request.slot() < 0 || request.slot() >= SLOTS
				|| request.request() <= 0 || request.request() < acceptedRequest) {
			return false;
		}
		acceptedRequest = Math.max(acceptedRequest, request.request());
		String requestId = "menu:" + token + ":" + request.request();
		Disassembly.Result result = Disassembly.dismantleOnceMachine(
				player, requestId, machine.getBlockPos());
		response.set(result.status().ordinal() + 1);
		player.containerMenu.broadcastChanges();
		return result.status() == Disassembly.Status.DISMANTLED
				|| result.status() == Disassembly.Status.REPLAYED;
	}

	public int responseCode() {
		return response.get();
	}

	/** Stable menu token, exposed for tests that simulate a reconnect/replay. */
	long token() {
		return token;
	}

	String requestId(long request) {
		return "menu:" + token + ":" + request;
	}

	static UUID requestKey(long token, long request) {
		return new UUID(token, request);
	}
}
