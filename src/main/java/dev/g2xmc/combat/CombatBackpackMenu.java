package dev.g2xmc.combat;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import dev.g2xmc.G2xmc;
import dev.g2xmc.net.CombatPickupReceiptPayload;
import dev.g2xmc.player.EmergencySlot;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import dev.g2xmc.equipment.GearMenu;
import dev.g2xmc.equipment.PackExtension;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Server-owned read-only view of the same 36 slots, not a second inventory. */
public final class CombatBackpackMenu extends AbstractContainerMenu {
	public static final ExtendedMenuType<CombatBackpackMenu, Long> TYPE =
			new ExtendedMenuType<>((id, inventory, token) -> new CombatBackpackMenu(id, inventory, token, null),
					ByteBufCodecs.LONG);
	private static final AtomicLong NEXT_TOKEN = new AtomicLong(1);

	/** The emergency cell is one extra read-only slot after the 36 inventory slots. */
	public static final int EMERGENCY_SLOT = Inventory.INVENTORY_SIZE;

	/** Result of one server-checked swap; ordinal + 1 is the data-slot value. */
	public enum EmergencySwap {
		SWAPPED,
		STALE,
		INVALID_SLOT,
		BUSY,
		NOT_ELIGIBLE,
		UNAVAILABLE
	}

	public final PackExtension extra;
	private final net.minecraft.world.SimpleContainer worn = new net.minecraft.world.SimpleContainer(GearMenu.GEAR_SLOTS);
	private final Inventory inventory;
	private final ServerPlayer owner;
	private final Level openedLevel;
	private final long token;
	private final DataSlot response = addDataSlot(DataSlot.standalone());
	private final DataSlot pickupResponse = addDataSlot(DataSlot.standalone());
	private final DataSlot emergencyResponse = addDataSlot(DataSlot.standalone());
	private final DataSlot emergencyVersionLow = addDataSlot(DataSlot.standalone());
	private final DataSlot emergencyVersionMidLow = addDataSlot(DataSlot.standalone());
	private final DataSlot emergencyVersionMidHigh = addDataSlot(DataSlot.standalone());
	private final DataSlot emergencyVersionHigh = addDataSlot(DataSlot.standalone());
	private final DataSlot emergencyRemaining = addDataSlot(DataSlot.standalone());
	private final DataSlot emergencyTotal = addDataSlot(DataSlot.standalone());
	private final DataSlot emergencyCooldown = addDataSlot(DataSlot.standalone());
	private final DataSlot emergencyBusy = addDataSlot(DataSlot.standalone());
	private long sentRequest;
	private long acceptedRequest;

	public static void init() {
		Registry.register(BuiltInRegistries.MENU, G2xmc.id("combat_backpack"), TYPE);
	}

	private CombatBackpackMenu(int id, Inventory inventory, long token, ServerPlayer owner) {
		super(TYPE, id);
		this.inventory = inventory;
		this.owner = owner;
		this.openedLevel = owner == null ? null : owner.level();
		this.token = token;
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			int x = 16 + i % 9 * 20;
			int y = i < 9 ? 120 : 52 + (i - 9) / 9 * 20;
			addSlot(new Slot(inventory, i, x, y) {
				@Override public boolean mayPlace(ItemStack stack) { return false; }
				@Override public boolean mayPickup(Player player) { return false; }
			});
		}
		// Drawn by the custom screen, so the vanilla coordinates are unused.
		addSlot(new Slot(new EmergencyView(owner), 0, 0, 0) {
			@Override public boolean mayPlace(ItemStack stack) { return false; }
			@Override public boolean mayPickup(Player player) { return false; }
		});
		for (int i = 0; i < GearMenu.GEAR_SLOTS; i++) addSlot(PackExtension.display(worn, i));
		extra = new PackExtension(owner, this::addSlot, this::addDataSlot);
		updateWorn();
	}

	public ItemStack worn(int index) { return worn.getItem(index); }
	private void updateWorn() {
		if (owner == null) return;
		for (int i = 0; i < GearMenu.GEAR_SLOTS; i++) {
			var item = GearMenu.worn(owner, i);
			if (!ItemStack.matches(item, worn(i))) worn.setItem(i, item.copy());
		}
	}

	static CombatBackpackMenu forServer(int menuId, ServerPlayer player) {
		return new CombatBackpackMenu(menuId, player.getInventory(), NEXT_TOKEN.getAndIncrement(), player);
	}

	static boolean openFor(ServerPlayer player) {
		return player.openMenu(new ExtendedMenuProvider<Long>() {
			private CombatBackpackMenu menu;

			@Override public Component getDisplayName() {
				return Component.translatable("menu.g2xmc.combat_backpack");
			}

			@Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player viewer) {
				if (viewer != player || inventory != player.getInventory()) {
					return null;
				}
				menu = forServer(id, player);
				return menu;
			}

			@Override public Long getScreenOpeningData(ServerPlayer viewer) {
				// A rejected createMenu leaves no token; do not NPE the open path.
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
				&& ActionGate.canAct(owner) && CombatState.isActive(owner.getUUID());
	}

	@Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }

	@Override public void clicked(int slot, int button, ContainerInput input, Player player) {
		// This is a read-only view, not a second inventory or a vanilla click target.
	}

	public static final int EQUIP = 1, WEAR = 10, REMOVE = 50;

	@Override public boolean clickMenuButton(Player player, int id) {
		if (owner == null || !stillValid(player) || !getCarried().isEmpty() || CombatEating.isEating(owner)) return false;
		if (id >= PackExtension.TAKE) return extra.click(id);
		if (id >= REMOVE && id < REMOVE + GearMenu.GEAR_SLOTS) return GearMenu.unequipFromFieldPack(owner, id - REMOVE);
		if (id >= WEAR && id < WEAR + Inventory.INVENTORY_SIZE && owner != null && owner == player)
			return dev.g2xmc.equipment.GearMenu.equipFromFieldPack(owner, id - WEAR);
		return id == EQUIP && player == owner && owner != null && owner.containerMenu == this
				&& dev.g2xmc.equipment.GearMenu.openFromBag(owner);
	}

	@Override public void removed(Player player) {
		if (player == owner) {
			CombatEating.menuEnded(owner, this);
		}
		super.removed(player);
	}

	public CombatBackpackNetwork.EatPayload eatRequest(int slot) {
		if (slot < 0 || slot > CombatEating.MAX_SLOT || token <= 0) {
			return null;
		}
		return new CombatBackpackNetwork.EatPayload(containerId, slot, token, ++sentRequest);
	}

	boolean acceptEat(ServerPlayer player, CombatBackpackNetwork.EatPayload request) {
		if (!stillValid(player) || request.menuId() != containerId || request.session() != token
				|| request.request() <= acceptedRequest) {
			return false;
		}
		acceptedRequest = request.request();
		var result = CombatEating.startMenu(player, this, request.slot(), new UUID(token, request.request()));
		response.set(result.ordinal() + 1);
		return result == CombatEating.Start.STARTED;
	}

	public CombatBackpackNetwork.PickupPayload pickupRequest(UUID entityId) {
		if (entityId == null || token <= 0) {
			return null;
		}
		return new CombatBackpackNetwork.PickupPayload(containerId,
				entityId.getMostSignificantBits(), entityId.getLeastSignificantBits(),
				token, ++sentRequest);
	}

	boolean acceptPickup(ServerPlayer player, CombatBackpackNetwork.PickupPayload request) {
		if (request == null || !request.valid() || !stillValid(player)
				|| request.menuId() != containerId || request.session() != token
				|| request.request() <= 0 || request.request() <= acceptedRequest) {
			return false;
		}
		acceptedRequest = request.request();
		UUID entityId = new UUID(request.entityMost(), request.entityLeast());
		CombatManualPickup.Result result = CombatManualPickup.pick(player, entityId, 1);
		int outcomeCode = result.outcome().ordinal() + 1;
		pickupResponse.set(outcomeCode);
		player.containerMenu.broadcastChanges();
		CombatPickupReceiptPayload.send(player, new CombatPickupReceiptPayload(
				containerId, token, request.request(), outcomeCode));
		return result.outcome() == CombatManualPickup.Outcome.PICKED_UP
				|| result.outcome() == CombatManualPickup.Outcome.PARTIAL;
	}

	public int responseCode() { return response.get(); }

	public int pickupResponseCode() { return pickupResponse.get(); }

	/** Refreshes the mirrored stack plus the version/progress/gate data slots. */
	@Override
	public void broadcastChanges() {
		extra.refresh();
		updateWorn();
		if (owner != null) {
			long version = EmergencySlot.version(owner);
			emergencyVersionLow.set((int) version);
			// Vanilla container data is signed 16-bit on the wire.
			emergencyVersionMidLow.set((int) (version >>> 16));
			emergencyVersionMidHigh.set((int) (version >>> 32));
			emergencyVersionHigh.set((int) (version >>> 48));
			emergencyTotal.set(CombatEating.treatmentTotal(owner));
			emergencyRemaining.set(EmergencyTreatment.remaining(owner));
			emergencyCooldown.set(EmergencyTreatment.cooldown(owner));
			emergencyBusy.set(EmergencyTreatment.busy(owner) ? 1 : 0);
		}
		super.broadcastChanges();
	}

	public ItemStack emergencyStack() {
		return getSlot(EMERGENCY_SLOT).getItem();
	}

	/** Version the client last saw; a swap carries it so a stale view is refused. */
	public long emergencyVersion() {
		return ((long) emergencyVersionHigh.get() << 48) | ((emergencyVersionMidHigh.get() & 0xffffL) << 32)
				| ((emergencyVersionMidLow.get() & 0xffffL) << 16) | (emergencyVersionLow.get() & 0xffffL);
	}

	public int emergencyRemainingTicks() { return emergencyRemaining.get(); }

	public int emergencyTotalTicks() { return emergencyTotal.get(); }

	public int emergencyCooldownTicks() { return emergencyCooldown.get(); }

	public boolean emergencyBusy() { return emergencyBusy.get() != 0; }

	/** Ordinal + 1 of the last {@link EmergencySwap}; zero before the first request. */
	public int emergencyResponseCode() { return emergencyResponse.get(); }

	public CombatBackpackNetwork.EmergencyPayload emergencyRequest(int inventoryIndex) {
		if (inventoryIndex < 0 || inventoryIndex > CombatBackpack.MAX_SLOT || token <= 0) {
			return null;
		}
		return new CombatBackpackNetwork.EmergencyPayload(containerId, inventoryIndex, token,
				emergencyVersion(), ++sentRequest);
	}

	boolean acceptEmergency(ServerPlayer player, CombatBackpackNetwork.EmergencyPayload request) {
		if (request == null || !stillValid(player) || request.menuId() != containerId
				|| request.session() != token || request.request() <= 0
				|| request.request() <= acceptedRequest) {
			return false;
		}
		acceptedRequest = request.request();
		EmergencySwap result = swapEmergency(player, request.inventoryIndex(), request.version());
		emergencyResponse.set(result.ordinal() + 1);
		broadcastChanges();
		return result == EmergencySwap.SWAPPED;
	}

	private static EmergencySwap swapEmergency(ServerPlayer player, int inventoryIndex, long expectedVersion) {
		if (inventoryIndex < 0 || inventoryIndex > CombatBackpack.MAX_SLOT) {
			return EmergencySwap.INVALID_SLOT;
		}
		// One treatment at a time, and a swap must not cut an active food session short.
		if (player.isUsingItem() || EmergencyTreatment.busy(player) || CombatEating.isEating(player)) {
			return EmergencySwap.BUSY;
		}
		if (expectedVersion != EmergencySlot.version(player)) {
			return EmergencySwap.STALE;
		}
		ItemStack incoming = player.getInventory().getItem(inventoryIndex);
		if (EmergencySlot.get(player).isEmpty() && incoming.isEmpty()) {
			return EmergencySwap.UNAVAILABLE;
		}
		// EmergencySlot.swap repeats this check; doing it here keeps the response precise.
		if (!incoming.isEmpty() && !EmergencySlot.eligible(incoming)) {
			return EmergencySwap.NOT_ELIGIBLE;
		}
		return EmergencySlot.swap(player, inventoryIndex) ? EmergencySwap.SWAPPED : EmergencySwap.UNAVAILABLE;
	}

	/** Server reads the attachment; the client side is the synced mirror. */
	private static final class EmergencyView extends SimpleContainer {
		private final ServerPlayer owner;

		private EmergencyView(ServerPlayer owner) {
			super(1);
			this.owner = owner;
		}

		@Override
		public ItemStack getItem(int index) {
			return owner == null ? super.getItem(0) : EmergencySlot.get(owner);
		}

		@Override
		public void setItem(int index, ItemStack stack) {
			if (owner == null) {
				super.setItem(0, stack == null ? ItemStack.EMPTY : stack);
			}
		}

		@Override public ItemStack removeItem(int index, int count) { return ItemStack.EMPTY; }
		@Override public ItemStack removeItemNoUpdate(int index) { return ItemStack.EMPTY; }
		@Override public boolean canPlaceItem(int index, ItemStack stack) { return false; }
		@Override public void setChanged() { }

		@Override
		public boolean isEmpty() {
			return owner == null ? super.isEmpty() : EmergencySlot.get(owner).isEmpty();
		}

		@Override
		public void clearContent() {
			if (owner == null) {
				super.clearContent();
			}
		}
	}
}
