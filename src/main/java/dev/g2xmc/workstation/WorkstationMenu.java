package dev.g2xmc.workstation;

import java.util.UUID;

import dev.g2xmc.G2xmc;
import dev.g2xmc.attachment.Attachments;
import dev.g2xmc.attachment.AttachmentItems;
import dev.g2xmc.block.CommissionBoard;
import dev.g2xmc.block.TanukiShop;
import dev.g2xmc.block.TradeMenu;
import dev.g2xmc.block.PersonalStorage;

import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Server-owned paginated menu shared by the six workstation blocks.
 *
 * <p>The list is read-only: labels are written into read-only paper slots on the
 * server and the client only reads the synced item names. Every page and apply
 * request is re-validated here (owner identity, eligibility, dimension, distance,
 * block identity and kind) and carries a per-menu session token plus a strictly
 * increasing sequence number, so a copied, expired or replayed request is
 * dropped. The sequence number is only committed once every structural check has
 * passed, and each tick accepts at most {@link #MAX_REQUESTS_PER_TICK} requests,
 * so a forged or flooding client cannot burn a legitimate retry or buy extra
 * server work per packet.
 */
public final class WorkstationMenu extends AbstractContainerMenu {
	public static final int MARKET = 0;
	public static final int WAREHOUSE = 1;
	public static final int RESPEC = 2;
	public static final int WEAPON = 3;
	public static final int ARMOR = 4;
	public static final int BOARD = 5;

	public static final int PAGE_SIZE = 20;
	public static final int RESPONSE_NONE = 0;
	public static final int RESPONSE_OK = 1;
	public static final int RESPONSE_FAILED = 2;
	public static final int RESPONSE_REJECTED = 3;

	private static final double MAX_DISTANCE_SQ = 64.0D;
	private static final int APPLY_COOLDOWN_TICKS = 3;
	private static final int PAGE_COOLDOWN_TICKS = 1;
	private static final int MAX_REQUESTS_PER_TICK = 8;

	public static final ExtendedMenuType<WorkstationMenu, Long> TYPE =
			new ExtendedMenuType<>((id, inventory, token) ->
					new WorkstationMenu(id, inventory, token, null, -1, null, null),
					ByteBufCodecs.LONG);

	private final Inventory inventory;
	private final ServerPlayer owner;
	private final Level openedLevel;
	private final BlockPos pos;
	private final Block block;
	private final int kind;
	private final long token;
	private final SimpleContainer entries;
	private TanukiShop.Quote marketQuote;
	private final DataSlot pageSlot = addDataSlot(DataSlot.standalone());
	private final DataSlot pagesSlot = addDataSlot(DataSlot.standalone());
	private final DataSlot kindSlot = addDataSlot(DataSlot.standalone());
	private final DataSlot partsStart = addDataSlot(DataSlot.standalone());
	private final DataSlot responseSlot = addDataSlot(DataSlot.standalone());
	private final DataSlot quoteRevisionSlot = addDataSlot(DataSlot.standalone());
	private final SimpleContainerData tasks = new SimpleContainerData(CommissionBoard.MAX_OFFERS + 1);
	private final DataSlot heldRewards = addDataSlot(DataSlot.standalone());
	private final DataSlot dailyLimit = addDataSlot(DataSlot.standalone());
	private final DataSlot paidCount = addDataSlot(DataSlot.standalone());
	private long boardVersion;
	private final SimpleContainerData balances = new SimpleContainerData(8);
	private long sentRequest;
	private long acceptedRequest;
	private long lastApplyTick = -100;
	private long lastPageTick = -100;
	private long budgetTick = Long.MIN_VALUE;
	private int budgetUsed;

	public static void init() {
		Registry.register(BuiltInRegistries.MENU, G2xmc.id("workstation"), TYPE);
	}

	/** Package-private so the in-game tests can own a menu without a client. */
	WorkstationMenu(int id, Inventory inventory, long token, ServerPlayer owner,
			int kind, BlockPos pos, Block block) {
		super(TYPE, id);
		this.inventory = inventory;
		this.owner = owner;
		this.openedLevel = owner == null ? null : owner.level();
		this.pos = pos;
		this.block = block;
		this.kind = kind;
		addDataSlots(tasks);
		addDataSlots(balances);
		kindSlot.set(kind + 1);
		this.token = token;
		// The second part of the container is a read-only snapshot, never a source of items.
		this.entries = new SimpleContainer(PAGE_SIZE + Inventory.INVENTORY_SIZE);
		for (int i = 0; i < entries.getContainerSize(); i++) {
			int x = 10 + i % 2 * 155;
			int y = 28 + i / 2 * 14;
			addSlot(new Slot(entries, i, x, y) {
				@Override public boolean mayPlace(ItemStack stack) { return false; }
				@Override public boolean mayPickup(Player player) { return false; }
			});
		}
		if (owner == null) {
			pagesSlot.set(1);
		} else {
			refreshPage(0);
		}
	}

	private static long newToken() {
		long value = UUID.randomUUID().getMostSignificantBits() & Long.MAX_VALUE;
		return value == 0L ? 1L : value;
	}

	private static int pageCount(int count) {
		return count <= 0 ? 1 : 1 + (count - 1) / PAGE_SIZE;
	}

	private static String titleKey(int kind) {
		return switch (kind) {
			case MARKET -> "menu.g2xmc.workstation.kind.market";
			case WAREHOUSE -> "menu.g2xmc.workstation.kind.warehouse";
			case RESPEC -> "menu.g2xmc.workstation.kind.respec";
			case WEAPON -> "menu.g2xmc.workstation.kind.weapon";
			case ARMOR -> "menu.g2xmc.workstation.kind.armor";
			case BOARD -> "menu.g2xmc.workstation.kind.board";
			default -> "menu.g2xmc.workstation";
		};
	}

	private ItemStack entryStack(int index) {
		Component label = WorkstationActions.label(owner, kind, index);
		ItemStack stack = switch (kind) {
			case WAREHOUSE -> PersonalStorage.preview(owner, index);
			case MARKET -> TanukiShop.preview(owner, index);
			case BOARD -> new ItemStack(Items.WRITABLE_BOOK);
			case RESPEC -> new ItemStack(index == 0 ? Items.AMETHYST_SHARD : Items.END_CRYSTAL);
			case ARMOR -> new ItemStack(index == ArmorStationActions.ROW_REPAIR ? Items.IRON_CHESTPLATE
					: index == ArmorStationActions.ROW_BUY_LEVEL ? Items.EXPERIENCE_BOTTLE : Items.ANVIL);
			case WEAPON -> {
				if (index < partsStart.get()) yield new ItemStack(Items.SMITHING_TABLE);
				var part = dev.g2xmc.data.AttachmentRules.entries().get(index - partsStart.get());
				yield AttachmentItems.stackOf(Attachments.byId(Attachments.original(part.attachId())));
			}
			default -> ItemStack.EMPTY;
		};
		if (stack.isEmpty()) stack = new ItemStack(kind == WAREHOUSE ? Items.STRUCTURE_VOID : Items.PAPER);
		stack.set(DataComponents.CUSTOM_NAME,
				label == null ? Component.literal("#" + (index + 1)) : label);
		return stack;
	}

	public long balance(boolean tech) {
		long value = 0;
		for (int i = 0; i < 4; i++) value |= (balances.get(i + (tech ? 4 : 0)) & 65535L) << (16 * i);
		return value;
	}

	private void refreshPage(int requestedPage) {
		boolean daily = kind == BOARD && Induction.complete(owner);
		if (daily) {
			CommissionBoard.onOpen(owner);
			heldRewards.set(CommissionBoard.held(owner));
			dailyLimit.set(CommissionBoard.limit(owner));
			paidCount.set(CommissionBoard.paid(owner));
			boardVersion = CommissionBoard.version(owner);
		}
		var wallet = dev.g2xmc.player.Profiles.get(owner);
		for (int i = 0; i < 4; i++) {
			balances.set(i, (short) (wallet.credits >>> (16 * i)));
			balances.set(i + 4, (short) (wallet.tech >>> (16 * i)));
		}
		if (kind == WEAPON) partsStart.set(dev.g2xmc.equipment.GearWorkbenchActions.size(owner));
		marketQuote = kind == MARKET && owner != null ? TanukiShop.capture(owner) : null;
		int count = Math.max(0, WorkstationActions.size(owner, kind));
		int pages = pageCount(count);
		int page = Math.max(0, Math.min(requestedPage, pages - 1));
		for (int slot = 0; slot < PAGE_SIZE; slot++) {
			int index = page * PAGE_SIZE + slot;
			if (kind == BOARD && slot < tasks.getCount()) tasks.set(slot,
					daily ? CommissionBoard.displayProgress(owner, index) : Induction.displayProgress(owner, index));
			entries.setItem(slot, index < count ? entryStack(index) : ItemStack.EMPTY);
		}
		if (kind == WAREHOUSE) {
			for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
				entries.setItem(PAGE_SIZE + i, inventory.getItem(i).copy());
			}
		} else if (kind == ARMOR) {
			entries.setItem(PAGE_SIZE, owner.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).copy());
		}
		pageSlot.set(page);
		pagesSlot.set(pages);
		int revision = quoteRevisionSlot.get();
		quoteRevisionSlot.set(revision >= Short.MAX_VALUE ? 1 : revision + 1);
	}

	/** Shared block-use entry point: call from useWithoutItem and useItemOn. */
	public static InteractionResult use(Level level, BlockPos pos, Player player) {
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.PASS;
		}
		if (WorkstationActions.kind(level.getBlockState(pos)) < 0) {
			return InteractionResult.PASS;
		}
		if (!eligible(serverPlayer)) {
			serverPlayer.sendOverlayMessage(Component.translatable("menu.g2xmc.workstation.gated"));
			return InteractionResult.FAIL;
		}
		return openFor(serverPlayer, pos) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
	}

	private static boolean eligible(ServerPlayer player) {
		return player.isAlive() && !player.isSpectator()
				&& !dev.g2xmc.combat.CombatState.isActive(player.getUUID())
				&& !dev.g2xmc.combat.Downed.isDowned(player);
	}

	public static boolean licensed(ServerPlayer player, BlockPos pos, Block block) {
		return block instanceof WorkstationBlock station && dev.g2xmc.world.camp.FacilityBindings.permits(
				(net.minecraft.server.level.ServerLevel)player.level(), pos,
				dev.g2xmc.world.camp.FacilityAuthorization.Facility.valueOf(station.kind().name()));
	}

	public static boolean openFor(ServerPlayer player, BlockPos pos) {
		if (player == null || pos == null || !eligible(player)) {
			return false;
		}
		if (player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D,
				pos.getZ() + 0.5D) > MAX_DISTANCE_SQ) {
			return false;
		}
		BlockState state = player.level().getBlockState(pos);
		int kind = WorkstationActions.kind(state);
		if (kind < 0) {
			return false;
		}
		Block block = state.getBlock();
		if (!licensed(player, pos, block)) {
			player.sendOverlayMessage(Component.literal("请先在附近的通讯台购入该设施许可"));
			return false;
		}
		long token = newToken();
		boolean opened = player.openMenu(new ExtendedMenuProvider<Long>() {
			private WorkstationMenu menu;

			@Override public Component getDisplayName() {
				return Component.translatable(titleKey(kind));
			}

			@Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player viewer) {
				if (viewer != player || inventory != player.getInventory()) {
					return null;
				}
				menu = new WorkstationMenu(id, inventory, token, player, kind, pos, block);
				return menu;
			}

			@Override public Long getScreenOpeningData(ServerPlayer viewer) {
				return menu == null ? 0L : menu.token;
			}
		}).isPresent();
		if (opened && kind == WAREHOUSE) Induction.visit(player, Induction.Visit.STORAGE);
		if (opened && kind == BOARD && Induction.deliverKit(player)) dev.g2xmc.player.Progression.publish(player);
		return opened;
	}

	@Override
	public boolean stillValid(Player player) {
		if (owner == null) {
			return player.getInventory() == inventory;
		}
		if (player != owner || !eligible(owner) || owner.containerMenu != this || owner.level() != openedLevel
				|| pos == null || block == null || kind < 0) {
			return false;
		}
		if (owner.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D,
				pos.getZ() + 0.5D) > MAX_DISTANCE_SQ) {
			return false;
		}
		BlockState state = openedLevel.getBlockState(pos);
		return state.getBlock() == block && WorkstationActions.kind(state) == kind;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int slot) {
		return ItemStack.EMPTY;
	}

	@Override
	public void clicked(int slot, int button, ContainerInput input, Player player) {
		// Read-only list: all changes are server-side page or apply requests.
	}

	public int stationKind() { return kindSlot.get() - 1; }
	public int heldRewards() { return heldRewards.get(); }
	public int dailyLimit() { return dailyLimit.get(); }
	public int paidCount() { return paidCount.get(); }

	// The day, talent cap or a live objective can change while a board remains open.
	private boolean staleBoard() {
		if (owner == null || kind != BOARD) return false;
		if (dailyLimit() == 0) return Induction.complete(owner);
		return boardVersion != CommissionBoard.version(owner);
	}

	@Override
	public void broadcastChanges() {
		if (staleBoard()) {
			refreshPage(0);
			responseSlot.set(RESPONSE_NONE);
		}
		super.broadcastChanges();
	}
	public int taskProgress(int slot) {
		return stationKind() == BOARD && slot >= 0 && slot < tasks.getCount() ? tasks.get(slot) : -1;
	}

	public int partsStart() { return partsStart.get(); }

	public int page() {
		return pageSlot.get();
	}

	public int pages() {
		return Math.max(1, pagesSlot.get());
	}

	public int responseCode() {
		return responseSlot.get();
	}

	public int quoteRevision() {
		return quoteRevisionSlot.get();
	}

	private WorkstationNetwork.Payload request(int op, int value) {
		int revision = quoteRevisionSlot.get();
		if (token <= 0 || revision <= 0 || sentRequest == Long.MAX_VALUE) {
			return null;
		}
		return new WorkstationNetwork.Payload(containerId, op, value, token, ++sentRequest, revision);
	}

	public WorkstationNetwork.Payload pageRequest(int targetPage) {
		return targetPage < 0 ? null : request(WorkstationNetwork.PAGE, targetPage);
	}

	public WorkstationNetwork.Payload depositRequest(int slot) {
		return slot < 0 || slot >= Inventory.INVENTORY_SIZE ? null : request(WorkstationNetwork.DEPOSIT, slot);
	}

	public WorkstationNetwork.Payload unequipRequest() {
		return request(WorkstationNetwork.UNEQUIP, 0);
	}

	public WorkstationNetwork.Payload applyRequest(int slot) {
		return slot < 0 || slot >= PAGE_SIZE ? null : request(WorkstationNetwork.APPLY, slot);
	}

	/** Counts every packet, including the ones rejected below, per game tick. */
	private boolean consumeBudget(ServerPlayer player) {
		long tick = player.level().getGameTime();
		if (tick != budgetTick) {
			budgetTick = tick;
			budgetUsed = 0;
		}
		if (budgetUsed >= MAX_REQUESTS_PER_TICK) {
			return false;
		}
		budgetUsed++;
		return true;
	}

	boolean accept(ServerPlayer player, WorkstationNetwork.Payload request) {
		if (request == null || !request.valid() || player == null) {
			return false;
		}
		if (!consumeBudget(player)) {
			return false;
		}
		if (owner == null || player != owner || player.containerMenu != this
				|| request.menuId() != containerId || request.session() != token
				|| request.request() <= acceptedRequest) {
			return false;
		}
		// stillValid re-checks owner identity, eligibility, dimension, distance and
		// block/kind identity on every request, so a menu that closed, moved or was
		// replaced silently stops accepting traffic.
		if (!stillValid(player) || !licensed(owner, pos, block)) {
			return false;
		}

		long now = player.level().getGameTime();
		if (staleBoard()) {
			refreshPage(0);
			responseSlot.set(RESPONSE_REJECTED);
			broadcastChanges();
			return false;
		}
		int revision = quoteRevisionSlot.get();
		if (request.op() == WorkstationNetwork.PAGE) {
			if (now - lastPageTick < PAGE_COOLDOWN_TICKS) {
				return false;
			}
			if (request.quote() != 0 && request.quote() != revision) {
				responseSlot.set(RESPONSE_REJECTED);
				broadcastChanges();
				return false;
			}
			acceptedRequest = request.request();
			lastPageTick = now;
			responseSlot.set(RESPONSE_NONE);
			refreshPage(request.value());
			broadcastChanges();
			return true;
		}
		boolean deposit = request.op() == WorkstationNetwork.DEPOSIT && kind == WAREHOUSE;
		boolean unequip = request.op() == WorkstationNetwork.UNEQUIP && kind == ARMOR;
		if (!deposit && !unequip && request.op() != WorkstationNetwork.APPLY) {
			return false;
		}

		if (revision <= 0 || request.quote() != revision) {
			responseSlot.set(RESPONSE_REJECTED);
			broadcastChanges();
			return false;
		}

		int slot = request.value();
		int index = pageSlot.get() * PAGE_SIZE + slot;
		int count = Math.max(0, WorkstationActions.size(player, kind));
		boolean validSlot = deposit ? slot >= 0 && slot < Inventory.INVENTORY_SIZE
				: unequip ? slot == 0 : slot >= 0 && slot < PAGE_SIZE && index >= 0 && index < count;
		if (!validSlot) {
			// A malformed row does not burn the sequence number: the client can still
			// submit its next legitimate request with the number it planned to use.
			responseSlot.set(RESPONSE_REJECTED);
			refreshPage(pageSlot.get());
			broadcastChanges();
			return false;
		}
		if (now - lastApplyTick < APPLY_COOLDOWN_TICKS) {
			responseSlot.set(RESPONSE_REJECTED);
			broadcastChanges();
			return false;
		}
		acceptedRequest = request.request();
		lastApplyTick = now;

		boolean applied;
		if (deposit) {
			applied = ItemStack.matches(inventory.getItem(slot), entries.getItem(PAGE_SIZE + slot))
					&& PersonalStorage.deposit(player, slot);
		} else if (unequip) {
			applied = ItemStack.matches(player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST),
					entries.getItem(PAGE_SIZE)) && ArmorStationActions.unequip(player);
		} else if (kind == MARKET) {
			TanukiShop.Quote quote = marketQuote;
			applied = quote != null && quote.apply(player, index);
		} else {
			applied = WorkstationActions.apply(player, kind, index);
		}
		responseSlot.set(applied ? RESPONSE_OK : RESPONSE_FAILED);
		refreshPage(pageSlot.get());
		broadcastChanges();
		return applied;
	}

	@Override public boolean clickMenuButton(Player player, int button) {
		return button == TradeMenu.OPEN && owner != null && kind == MARKET && stillValid(player) && licensed(owner, pos, block)
				&& getCarried().isEmpty() && TradeMenu.open(owner, pos, TradeMenu.Kind.SALE);
	}
}
