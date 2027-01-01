package dev.g2xmc.equipment;

import dev.g2xmc.G2xmc;
import java.util.List;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.RecipeBookType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;

import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ArmorSlot;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Server-authoritative 12-slot equipment menu in the original order.
 *
 * <p>Menu slots 4, 5, 7 and 10 are the player's real vanilla armour slots
 * (HEAD, FEET, CHEST, LEGS). The other eight slots read and write the
 * persistent {@link GearSlots} attachment through a validating adapter, so
 * closing or reopening the menu never duplicates or loses a stack.
 *
 * <p>Original menu art and any missing original interaction rules are absent;
 * this is a Minecraft-adapted menu.
 */
public final class GearMenu extends AbstractCraftingMenu {
	public static final int GEAR_SLOTS = 12;
	public static final int CUSTOM_SLOTS = GearSlots.SIZE;
	public static final int PLAYER_START = GEAR_SLOTS;
	public static final int MAIN_SLOTS = 27;
	public static final int MAIN_END = PLAYER_START + MAIN_SLOTS;
	public static final int PLAYER_END = MAIN_END + 9;
	public static final int OFFHAND = PLAYER_END, RESULT = OFFHAND + 1, GRID = RESULT + 1;

	public static final int PANEL_W = 312, PANEL_H = 212;
	public static final int SLOT = 20;
	public static final int INV_X = 123, INV_Y = 64, HOTBAR_Y = 132;

	// The slot numbers stay in their save/network order, independent of their silhouette anchors.
	private static final int[] X = {89, 89, 10, 10, 48, 48, 89, 10, 10, 27, 89, 69};
	private static final int[] Y = {77, 102, 52, 102, 31, 156, 52, 77, 127, 156, 127, 156};

	/**
	 * Menu order: gloves, belt, weapon, knife, HEAD, FEET, generator, CHEST,
	 * back, paint, LEGS, charm. -1 marks a vanilla armour slot.
	 */
	private static final int[] GEAR_MAP = {
			GearSlots.GLOVES,
			GearSlots.BELT,
			GearSlots.SPECIAL,
			GearSlots.KNIFE,
			-1,
			-1,
			GearSlots.GENERATOR,
			-1,
			GearSlots.BACK,
			GearSlots.PAINT,
			-1,
			GearSlots.CHARM
	};

	public static final ExtendedMenuType<GearMenu, Long> TYPE =
			new ExtendedMenuType<>((id, inventory, token) -> new GearMenu(id, inventory, null, token == 1),
					ByteBufCodecs.LONG);

	private final Inventory inventory;
	private final ServerPlayer owner;
	private final Level openedLevel;
	public final PackExtension extra;
	private final boolean field;
	private final net.minecraft.world.inventory.DataSlot rank = addDataSlot(net.minecraft.world.inventory.DataSlot.standalone());
	public int characterLevel() { return rank.get(); }

	public static ItemStack worn(ServerPlayer owner, int menuSlot) {
		return switch (menuSlot) {
			case 4 -> owner.getItemBySlot(EquipmentSlot.HEAD);
			case 5 -> owner.getItemBySlot(EquipmentSlot.FEET);
			case 7 -> owner.getItemBySlot(EquipmentSlot.CHEST);
			case 10 -> owner.getItemBySlot(EquipmentSlot.LEGS);
			default -> GearSlots.get(owner).stack(GEAR_MAP[menuSlot]);
		};
	}

	public static void init() {
		Registry.register(BuiltInRegistries.MENU, G2xmc.id("gear"), TYPE);
	}

	private GearMenu(int id, Inventory inventory, ServerPlayer owner, boolean field) {
		super(TYPE, id, 2, 2);
		if (owner != null) rank.set(dev.g2xmc.player.Profiles.get(owner).current().level);
		this.inventory = inventory;
		this.owner = owner;
		if (owner != null) salvage.set(dev.g2xmc.talent.TalentActions.rank(owner, 23));
		this.field = field;
		this.openedLevel = owner == null ? null : owner.level();

		Container custom = new GearContainer(owner);
		Player player = inventory.player;
		for (int menuSlot = 0; menuSlot < GEAR_SLOTS; menuSlot++) {
			addSlot(wearable(inventory, custom, menuSlot));
		}

		for (int i = 0; i < MAIN_SLOTS; i++) {
			addSlot(new Slot(inventory, i + 9,
					INV_X + i % 9 * SLOT,
					INV_Y + i / 9 * SLOT));
		}
		for (int i = 0; i < 9; i++) {
			addSlot(new Slot(inventory, i, INV_X + i * SLOT, HOTBAR_Y));
		}
		if (!field) {
			addSlot(new Slot(inventory, Inventory.SLOT_OFFHAND, 234, 174) {
				@Override public void setByPlayer(ItemStack next, ItemStack old) {
					player.onEquipItem(EquipmentSlot.OFFHAND, old, next);
					super.setByPlayer(next, old);
				}
			});
			addResultSlot(player, 173, 171);
			addCraftingGridSlots(123, 162);
		}
		extra = new PackExtension(owner, this::addSlot, this::addDataSlot);
	}

	@Override public void broadcastChanges() {
		extra.refresh();
		super.broadcastChanges();
	}

	public boolean field() { return field; }

	private static Slot wearable(Inventory inventory, Container custom, int slot) {
		int x = X[slot], y = Y[slot];
		return switch (slot) {
			case 4 -> new ArmorSlot(inventory, inventory.player, EquipmentSlot.HEAD, 39, x, y, null);
			case 5 -> new ArmorSlot(inventory, inventory.player, EquipmentSlot.FEET, 36, x, y, null);
			case 7 -> new ArmorSlot(inventory, inventory.player, EquipmentSlot.CHEST, 38, x, y, null);
			case 10 -> new ArmorSlot(inventory, inventory.player, EquipmentSlot.LEGS, 37, x, y, null);
			default -> new GearSlot(custom, GEAR_MAP[slot], x, y);
		};
	}

	@Override public Slot getResultSlot() { return slots.get(RESULT); }
	@Override public List<Slot> getInputGridSlots() { return field ? List.of() : slots.subList(GRID, GRID + 4); }
	@Override public RecipeBookType getRecipeBookType() { return RecipeBookType.CRAFTING; }
	@Override protected Player owner() { return inventory.player; }

	@Override public PostPlaceAction handlePlacement(boolean max, boolean drop, RecipeHolder<?> recipe,
			ServerLevel level, Inventory pack) {
		if (field || pack != inventory || !stillValid(pack.player)) return PostPlaceAction.NOTHING;
		return super.handlePlacement(max, drop, recipe, level, pack);
	}

	@Override public void slotsChanged(Container changed) {
		if (owner == null || field || changed != craftSlots || !(owner.level() instanceof ServerLevel level)) return;
		// Vanilla CraftingMenu.slotChangedCraftingGrid hardcodes menu slot zero, our gloves.
		var input = craftSlots.asCraftInput();
		var recipe = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
		ItemStack output = ItemStack.EMPTY;
		if (recipe.isPresent() && resultSlots.setRecipeUsed(owner, recipe.get())) {
			var made = recipe.get().value().assemble(input);
			if (made.isItemEnabled(level.enabledFeatures())) output = made;
		}
		resultSlots.setItem(0, output);
	}

	@Override public boolean canTakeItemForPickAll(ItemStack carried, Slot target) {
		return target.container != resultSlots && super.canTakeItemForPickAll(carried, target);
	}

	@Override public void removed(Player player) {
		super.removed(player);
		resultSlots.clearContent();
		if (owner != null && !field) clearContainer(owner, craftSlots);
	}

	private static boolean allowed(ServerPlayer player) {
		return player != null
				&& player.isAlive()
				&& !player.isSpectator()
				&& !dev.g2xmc.combat.CombatState.isActive(player.getUUID());
	}

	/** Out-of-combat server entry. */
	public static boolean openFor(ServerPlayer player) {
		if (player == null || player.level().isClientSide() || !allowed(player)) {
			return false;
		}
		return open(player);
	}

	public static boolean openFromBag(ServerPlayer player) {
		return player.containerMenu instanceof dev.g2xmc.combat.CombatBackpackMenu bag
				&& bag.stillValid(player) && bag.getCarried().isEmpty()
				&& dev.g2xmc.combat.ActionGate.canActWhileNotStunned(player) && open(player);
	}

	private static boolean open(ServerPlayer player) {
		boolean field = dev.g2xmc.combat.CombatState.isActive(player.getUUID());
		return player.openMenu(new ExtendedMenuProvider<Long>() {
			@Override
			public Component getDisplayName() {
				return Component.translatable("menu.g2xmc.gear");
			}

			@Override
			public AbstractContainerMenu createMenu(int id, Inventory menuInventory, Player viewer) {
				if (viewer != player || menuInventory != player.getInventory()) {
					return null;
				}
				return new GearMenu(id, menuInventory, player, field);
			}

			@Override
			public Long getScreenOpeningData(ServerPlayer viewer) {
				return field ? 1L : 0L;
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
				&& (field ? dev.g2xmc.combat.CombatState.isActive(owner.getUUID())
						&& dev.g2xmc.combat.ActionGate.canActWhileNotStunned(owner) : allowed(owner));
	}

	public static final int OPEN_STORAGE = 0;
	public static final int PREVIEW = 1;
	public static final int SALVAGE = 2;
	private final net.minecraft.world.inventory.DataSlot salvage = addDataSlot(net.minecraft.world.inventory.DataSlot.standalone());
	private ItemStack preview = ItemStack.EMPTY;
	private long deadline;

	public boolean armed() { return salvage.get() < 0; }

	public long proceeds() {
		return dev.g2xmc.talent.TalentInventory.salvage(getCarried(), Math.abs(salvage.get()));
	}

	private void cancelSale() {
		preview = ItemStack.EMPTY;
		salvage.set(Math.abs(salvage.get()));
	}

	private boolean salvage(int buttonId) {
		int level = dev.g2xmc.talent.TalentActions.rank(owner, 23);
		long now = owner.level().getGameTime();
		boolean confirmed = armed() && ItemStack.matches(preview, getCarried()) && now <= deadline;
		cancelSale();
		salvage.set(level);
		long amount = proceeds();
		var profile = dev.g2xmc.player.Profiles.get(owner);
		if (amount <= 0 || profile.quarantined() || profile.scrap > Long.MAX_VALUE - amount) return false;
		if (buttonId == PREVIEW) {
			preview = getCarried().copy();
			deadline = now + 100;
			salvage.set(-level);
			return true;
		}
		if (!confirmed) return false;
		setCarried(ItemStack.EMPTY);
		dev.g2xmc.player.Economy.add(profile, dev.g2xmc.data.EconomyRules.Currency.SCRAP, amount);
		dev.g2xmc.player.Progression.publish(owner);
		broadcastChanges();
		return true;
	}

	@Override
	public boolean clickMenuButton(Player player, int buttonId) {
		if (owner == null || !stillValid(player)) return false;
		if (buttonId >= PackExtension.TAKE) return getCarried().isEmpty() && extra.click(buttonId);
		if (buttonId == PREVIEW || buttonId == SALVAGE) return salvage(buttonId);
		return buttonId == OPEN_STORAGE
				&& getCarried().isEmpty() && GearBackpackMenu.openFor(owner);
	}

	@Override
	public void clicked(int slot, int button, ContainerInput input, Player player) {
		if (player instanceof ServerPlayer server && !stillValid(server)) {
			return;
		}
		if (slot >= 0 && slot < slots.size() && !slots.get(slot).isActive()) return;
		if (owner != null) cancelSale();
		super.clicked(slot, button, input, player);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		if (!stillValid(player) || index < 0 || index >= slots.size()) {
			return ItemStack.EMPTY;
		}
		Slot slot = slots.get(index);
		ItemStack stack = slot.getItem();
		if (!slot.mayPickup(player) || stack.isEmpty()) {
			return ItemStack.EMPTY;
		}
		ItemStack original = stack.copy();

		if (index >= PLAYER_START && index < PLAYER_END && exchange(slot, player, i -> slots.get(i))) {
			// QUICK_MOVE repeats while the same item id remains at the source. A replacement
			// of the same type with another roll must never immediately swap back.
			return ItemStack.EMPTY;
		}
		if (index < GEAR_SLOTS || index >= PLAYER_END) {
			if (!moveItemStackTo(stack, PLAYER_START, PLAYER_END, true)) {
				return ItemStack.EMPTY;
			}
			if (index == RESULT) slot.onQuickCraft(stack, original);
		} else {
			if (!moveItemStackTo(stack, 0, GEAR_SLOTS, false)) {
				if (index < MAIN_END) {
					if (!moveItemStackTo(stack, MAIN_END, PLAYER_END, false)) {
						return ItemStack.EMPTY;
					}
				} else if (!moveItemStackTo(stack, PLAYER_START, MAIN_END, false)) {
					return ItemStack.EMPTY;
				}
			}
		}

		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		slot.onTake(player, stack);
		if (index == RESULT) player.drop(stack, false);
		return original;
	}

	private static boolean exchange(Slot source, Player player, java.util.function.IntFunction<Slot> targets) {
		var item = source.getItem();
		if (item.getCount() != 1 || !source.mayPickup(player)) return false;
		for (int i = 0; i < GEAR_SLOTS; i++) {
			var dest = targets.apply(i);
			if (!dest.isActive() || !dest.mayPlace(item)) continue;
			var old = dest.getItem();
			if (!dest.mayPickup(player) || !old.isEmpty() && !source.mayPlace(old)) return true;
			dest.setByPlayer(item, old);
			source.setByPlayer(old, item);
			return true;
		}
		return false;
	}

	public static boolean equipFromFieldPack(ServerPlayer player, int index) {
		if (!(player.containerMenu instanceof dev.g2xmc.combat.CombatBackpackMenu menu)
				|| !menu.stillValid(player) || !menu.getCarried().isEmpty()
				|| !dev.g2xmc.combat.ActionGate.canActWhileNotStunned(player)
				|| player.isUsingItem() || index < 0 || index >= Inventory.INVENTORY_SIZE) return false;
		return equip(player, new Slot(player.getInventory(), index, 0, 0));
	}

	static boolean equip(ServerPlayer player, Slot source) {
		var custom = new GearContainer(player);
		return exchange(source, player, i -> wearable(player.getInventory(), custom, i));
	}

	public static boolean unequipFromFieldPack(ServerPlayer player, int index) {
		if (!(player.containerMenu instanceof dev.g2xmc.combat.CombatBackpackMenu menu)
				|| !menu.stillValid(player) || !menu.getCarried().isEmpty() || player.isUsingItem()
				|| dev.g2xmc.combat.CombatEating.isEating(player)
				|| !dev.g2xmc.combat.ActionGate.canActWhileNotStunned(player)
				|| index < 0 || index >= GEAR_SLOTS) return false;
		var inventory = player.getInventory();
		int free = inventory.getFreeSlot();
		var source = wearable(inventory, new GearContainer(player), index);
		if (free < 0 || !source.mayPickup(player) || !source.hasItem()) return false;
		var old = source.getItem();
		source.setByPlayer(ItemStack.EMPTY, old);
		inventory.setItem(free, old);
		return true;
	}

	/** Server side uses GearSlots directly; client side is a synced display mirror. */
	private static final class GearContainer extends SimpleContainer {
		private final ServerPlayer owner;

		GearContainer(ServerPlayer owner) {
			super(CUSTOM_SLOTS);
			this.owner = owner;
		}

		@Override
		public ItemStack getItem(int index) {
			if (index < 0 || index >= CUSTOM_SLOTS) {
				return ItemStack.EMPTY;
			}
			if (owner == null) {
				return super.getItem(index);
			}
			return GearSlots.get(owner).stack(index);
		}

		@Override
		public void setItem(int index, ItemStack stack) {
			if (index < 0 || index >= CUSTOM_SLOTS) {
				return;
			}
			ItemStack value = stack == null ? ItemStack.EMPTY : stack;
			if (owner == null) {
				super.setItem(index, value);
				return;
			}
			if (!GearSlots.replace(owner, index, value)) {
				throw new IllegalArgumentException("Incompatible equipment for gear slot " + index);
			}
		}

		@Override
		public ItemStack removeItem(int index, int count) {
			if (index < 0 || index >= CUSTOM_SLOTS || count <= 0) {
				return ItemStack.EMPTY;
			}
			if (owner == null) {
				return super.removeItem(index, count);
			}
			ItemStack current = getItem(index);
			if (current.isEmpty()) {
				return ItemStack.EMPTY;
			}
			int taken = Math.min(count, current.getCount());
			ItemStack removed = current.copy();
			removed.setCount(taken);
			ItemStack remainder = current.copy();
			remainder.setCount(current.getCount() - taken);
			if (remainder.isEmpty()) {
				remainder = ItemStack.EMPTY;
			}
			if (!GearSlots.replace(owner, index, remainder)) {
				return ItemStack.EMPTY;
			}
			return removed;
		}

		@Override
		public ItemStack removeItemNoUpdate(int index) {
			if (index < 0 || index >= CUSTOM_SLOTS) {
				return ItemStack.EMPTY;
			}
			if (owner == null) {
				return super.removeItemNoUpdate(index);
			}
			ItemStack current = getItem(index);
			if (current.isEmpty()) {
				return ItemStack.EMPTY;
			}
			if (!GearSlots.replace(owner, index, ItemStack.EMPTY)) {
				return ItemStack.EMPTY;
			}
			return current;
		}

		@Override
		public boolean canPlaceItem(int index, ItemStack stack) {
			return index >= 0 && index < CUSTOM_SLOTS
					&& stack != null
					&& !stack.isEmpty()
					&& stack.getCount() == 1
					&& GearSlots.accepts(index, stack);
		}

		@Override
		public int getMaxStackSize() {
			return 1;
		}

		@Override
		public boolean isEmpty() {
			if (owner == null) {
				return super.isEmpty();
			}
			GearSlots current = GearSlots.get(owner);
			for (int i = 0; i < CUSTOM_SLOTS; i++) {
				if (!current.stack(i).isEmpty()) {
					return false;
				}
			}
			return true;
		}

		@Override
		public void clearContent() {
			if (owner == null) {
				super.clearContent();
				return;
			}
			for (int i = 0; i < CUSTOM_SLOTS; i++) {
				GearSlots.replace(owner, i, ItemStack.EMPTY);
			}
		}
	}

	private static final class GearSlot extends Slot {
		private final int gearSlot;

		GearSlot(Container container, int gearSlot, int x, int y) {
			super(container, gearSlot, x, y);
			this.gearSlot = gearSlot;
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return stack != null
					&& !stack.isEmpty()
					&& stack.getCount() == 1
					&& GearSlots.accepts(gearSlot, stack);
		}

		@Override
		public int getMaxStackSize() {
			return 1;
		}
	}
}
