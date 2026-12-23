package dev.g2xmc.equipment;

import dev.g2xmc.G2xmc;
import dev.g2xmc.player.BackpackStorage;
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
 * Out-of-combat 54-slot storage page. Storage slots are a read-only mirror;
 * every move is a server-verified store/take intent.
 */
public final class GearBackpackMenu extends AbstractContainerMenu {
	public static final int STORAGE_SLOTS = BackpackStorage.MAX_SLOTS;
	public static final int PLAYER_START = STORAGE_SLOTS;
	public static final int MAIN_SLOTS = 27;
	public static final int MAIN_END = PLAYER_START + MAIN_SLOTS;
	public static final int PLAYER_END = MAIN_END + 9;

	public static final int PANEL_W = 176;
	public static final int PANEL_H = 222;
	public static final int SLOT = 18;
	public static final int STORAGE_X = 8;
	public static final int STORAGE_Y = 18;
	public static final int INV_X = 8;
	public static final int INV_Y = 139;
	public static final int HOTBAR_Y = 197;

	public static final ExtendedMenuType<GearBackpackMenu, Long> TYPE =
			new ExtendedMenuType<>((id, inventory, token) -> new GearBackpackMenu(id, inventory, null),
					ByteBufCodecs.LONG);

	private final DataSlot capacity = DataSlot.standalone();
	private final DataSlot outcome = DataSlot.standalone();
	private final Inventory inventory;
	private final ServerPlayer owner;
	private final Level openedLevel;

	public static void init() {
		Registry.register(BuiltInRegistries.MENU, G2xmc.id("gear_backpack"), TYPE);
	}

	private GearBackpackMenu(int id, Inventory inventory, ServerPlayer owner) {
		super(TYPE, id);
		this.inventory = inventory;
		addDataSlot(capacity);
		addDataSlot(outcome);
		if (owner != null) capacity.set(BackpackStorage.capacity(owner));
		this.owner = owner;
		this.openedLevel = owner == null ? null : owner.level();

		Container storage = new StorageContainer(owner);
		for (int i = 0; i < STORAGE_SLOTS; i++) {
			addSlot(new DisplaySlot(storage, i,
					STORAGE_X + i % 9 * SLOT,
					STORAGE_Y + i / 9 * SLOT));
		}
		for (int i = 0; i < MAIN_SLOTS; i++) {
			addSlot(new DisplaySlot(inventory, i + 9, INV_X + i % 9 * SLOT, INV_Y + i / 9 * SLOT));
		}
		for (int i = 0; i < 9; i++) {
			addSlot(new DisplaySlot(inventory, i, INV_X + i * SLOT, HOTBAR_Y));
		}
	}

	public int capacity() {
		return capacity.get();
	}

	/** Zero after a successful transfer, otherwise {@link BackpackStorage.Outcome} ordinal + 1. */
	public int outcomeCode() {
		return outcome.get();
	}

	@Override
	public void broadcastChanges() {
		if (owner != null) capacity.set(BackpackStorage.capacity(owner));
		super.broadcastChanges();
	}

	private static boolean allowed(ServerPlayer player) {
		return player != null
				&& player.isAlive()
				&& !player.isSpectator()
				&& !CombatState.isActive(player.getUUID());
	}

	/** Out-of-combat server entry. */
	public static boolean openFor(ServerPlayer player) {
		if (player == null || player.level().isClientSide() || !allowed(player)) {
			return false;
		}
		return player.openMenu(new ExtendedMenuProvider<Long>() {
			@Override
			public Component getDisplayName() {
				return Component.translatable("menu.g2xmc.extra");
			}

			@Override
			public AbstractContainerMenu createMenu(int id, Inventory menuInventory, Player viewer) {
				if (viewer != player || menuInventory != player.getInventory()) {
					return null;
				}
				return new GearBackpackMenu(id, menuInventory, player);
			}

			@Override
			public Long getScreenOpeningData(ServerPlayer viewer) {
				return 0L;
			}
		}).isPresent();
	}

	@Override
	public boolean stillValid(Player player) {
		if (owner == null) {
			return player.getInventory() == inventory;
		}
		return player == owner
				&& owner.containerMenu == this
				&& owner.level() == openedLevel
				&& allowed(owner);
	}

	@Override
	public void clicked(int slot, int button, ContainerInput input, Player player) {
		// Both grids are read-only. No drag, clone, hotbar swap or throw.
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		return ItemStack.EMPTY;
	}

	@Override
	public boolean clickMenuButton(Player player, int slot) {
		if (owner == null || !stillValid(player) || slot < 0 || slot >= PLAYER_END
				|| !getCarried().isEmpty()) {
			return false;
		}
		BackpackStorage.MoveResult result;
		if (slot < STORAGE_SLOTS) {
			result = BackpackStorage.take(owner, slot);
		} else {
			int source = slot < MAIN_END ? slot - PLAYER_START + 9 : slot - MAIN_END;
			result = BackpackStorage.store(owner, source);
		}
		if (result.changed()) {
			outcome.set(0);
			return true;
		}
		outcome.set(result.outcome().ordinal() + 1);
		return false;
	}

	/** Server side reads BackpackStorage directly; client side is a synced mirror. */
	private static final class StorageContainer extends SimpleContainer {
		private final ServerPlayer owner;

		StorageContainer(ServerPlayer owner) {
			super(STORAGE_SLOTS);
			this.owner = owner;
		}

		@Override
		public ItemStack getItem(int index) {
			if (index < 0 || index >= STORAGE_SLOTS) {
				return ItemStack.EMPTY;
			}
			if (owner == null) {
				return super.getItem(index);
			}
			return BackpackStorage.of(owner).stack(index);
		}

		@Override
		public void setItem(int index, ItemStack stack) {
			if (owner != null || index < 0 || index >= STORAGE_SLOTS) {
				return;
			}
			super.setItem(index, stack == null ? ItemStack.EMPTY : stack);
		}

		@Override
		public ItemStack removeItem(int index, int count) {
			return ItemStack.EMPTY;
		}

		@Override
		public ItemStack removeItemNoUpdate(int index) {
			return ItemStack.EMPTY;
		}

		@Override
		public boolean canPlaceItem(int index, ItemStack stack) {
			return false;
		}

		@Override
		public void setChanged() {
		}

		@Override
		public boolean isEmpty() {
			if (owner == null) {
				return super.isEmpty();
			}
			for (int i = 0; i < STORAGE_SLOTS; i++) {
				if (!getItem(i).isEmpty()) {
					return false;
				}
			}
			return true;
		}

		@Override
		public void clearContent() {
			if (owner == null) {
				super.clearContent();
			}
		}
	}

	private static final class DisplaySlot extends Slot {
		DisplaySlot(Container container, int index, int x, int y) {
			super(container, index, x, y);
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return false;
		}

		@Override
		public boolean mayPickup(Player player) {
			return false;
		}
	}
}
