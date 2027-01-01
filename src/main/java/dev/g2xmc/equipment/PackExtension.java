package dev.g2xmc.equipment;

import java.util.function.Consumer;

import dev.g2xmc.combat.ActionGate;
import dev.g2xmc.combat.CombatEating;
import dev.g2xmc.player.BackpackStorage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Both inventory screens use the same attachment. The display slots never own real items. */
public final class PackExtension {
	public static final int TAKE = 100, STORE = 160, EQUIP = 200;
	public static final int SIZE = BackpackStorage.MAX_SLOTS;
	private final SimpleContainer view = new SimpleContainer(SIZE);
	private final DataSlot capacity = DataSlot.standalone();
	private final ServerPlayer owner;
	private BackpackStorage previous;

	public PackExtension(ServerPlayer owner, Consumer<Slot> slots, Consumer<DataSlot> data) {
		this.owner = owner;
		for (int i = 0; i < SIZE; i++) slots.accept(display(view, i));
		data.accept(capacity);
		refresh();
	}

	public static Slot display(SimpleContainer container, int index) {
		return new Slot(container, index, -1000, -1000) {
			@Override public boolean isActive() { return false; }
			@Override public boolean mayPlace(ItemStack item) { return false; }
			@Override public boolean mayPickup(Player player) { return false; }
		};
	}

	public void refresh() {
		if (owner == null) return;
		capacity.set(BackpackStorage.capacity(owner));
		var current = owner.getAttached(BackpackStorage.ATTACHMENT);
		if (previous == current) return;
		previous = current;
		for (int i = 0; i < SIZE; i++) view.setItem(i, current == null ? ItemStack.EMPTY : current.stack(i));
	}

	public ItemStack stack(int i) { return view.getItem(i); }
	public int capacity() { return capacity.get(); }
	public int extent() {
		for (int i = SIZE - 1; i >= capacity(); i--) if (!stack(i).isEmpty()) return i + 1;
		return capacity();
	}

	/** Called only for the player's current menu with an empty cursor. Never trust the displayed capacity. */
	public boolean click(int id) {
		if (owner == null || owner.isUsingItem() || CombatEating.isEating(owner)
				|| !ActionGate.canActWhileNotStunned(owner)) return false;
		var storage = BackpackStorage.of(owner);
		var inventory = owner.getInventory();
		int usable = BackpackStorage.capacity(owner);
		BackpackStorage next;
		if (id >= STORE && id < STORE + Inventory.INVENTORY_SIZE) {
			next = storage.deposit(inventory, usable, id - STORE).storage();
		} else if (id >= EQUIP && id < EQUIP + usable) {
			int index = id - EQUIP;
			var source = new SimpleContainer(1);
			source.setItem(0, storage.stack(index));
			if (!GearMenu.equip(owner, new Slot(source, 0, 0, 0))) return false;
			next = storage.withSwap(index, source.getItem(0));
		} else if (id >= TAKE && id < TAKE + SIZE) {
			next = storage.withdraw(inventory, id - TAKE).storage();
		} else return false;
		if (next == null) return false;
		owner.setAttached(BackpackStorage.ATTACHMENT, next);
		refresh();
		return true;
	}
}
