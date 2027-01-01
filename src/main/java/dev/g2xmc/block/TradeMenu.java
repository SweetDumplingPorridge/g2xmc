package dev.g2xmc.block;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.ActionGate;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.data.EconomyRules.Currency;
import dev.g2xmc.net.RequestBudget;
import dev.g2xmc.player.DisassemblyMenu;
import dev.g2xmc.player.Economy;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.player.RecallLoss;
import dev.g2xmc.player.RecycleAmount;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.registry.G2Items;
import dev.g2xmc.workstation.WorkstationBlocks;
import dev.g2xmc.workstation.WorkstationMenu;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import dev.g2xmc.world.camp.FacilityBindings;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Read-only offer. Clicking or closing never moves anything, even with hopper-fed machines. */
public final class TradeMenu extends AbstractContainerMenu {
	public enum Kind { SALE, PRESS, PACK, MACHINE }
	private static final Kind[] KINDS = Kind.values();
	public static final int OPEN = 90, STORED = 91, SIZE = 36;
	public static final ExtendedMenuType<TradeMenu, Long> TYPE = new ExtendedMenuType<>(
			(id, inventory, token) -> new TradeMenu(id, token, null, null, null), ByteBufCodecs.LONG);

	public record Order(int window, long token, int revision, byte[] counts) implements CustomPacketPayload {
		public static final Type<Order> TYPE = new Type<>(G2xmc.id("trade_order"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Order> CODEC = CustomPacketPayload.codec(
				(p, b) -> b.writeInt(p.window).writeLong(p.token).writeInt(p.revision).writeByteArray(p.counts),
				b -> new Order(b.readInt(), b.readLong(), b.readInt(), b.readByteArray(SIZE)));
		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	public static void init() {
		Registry.register(BuiltInRegistries.MENU, G2xmc.id("trade"), TYPE);
		PayloadTypeRegistry.serverboundPlay().register(Order.TYPE, Order.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Order.TYPE, (order, ctx) -> {
			ServerPlayer p = ctx.player();
			if (p.containerMenu instanceof TradeMenu menu
					&& RequestBudget.tryConsume(p.getUUID(), p.level().getGameTime(), RequestBudget.Channel.TRADE))
				menu.confirm(p, order);
		});
	}

	public static boolean open(ServerPlayer player, BlockPos pos, Kind kind) {
		long token = java.util.UUID.randomUUID().getLeastSignificantBits();
		return player.openMenu(new ExtendedMenuProvider<Long>() {
			public Component getDisplayName() { return Component.literal(kind == Kind.SALE ? "出售" : "回收"); }
			public AbstractContainerMenu createMenu(int id, Inventory inventory, Player viewer) {
				if (viewer != player || inventory != player.getInventory()) return null;
				return new TradeMenu(id, token, player, pos.immutable(), kind);
			}
			public Long getScreenOpeningData(ServerPlayer viewer) { return token; }
		}).isPresent();
	}

	private final long token;
	private final ServerPlayer owner;
	private final ServerLevel level;
	private final BlockPos pos;
	private final DisassemblyMachineBlockEntity machine;
	private final SimpleContainer snapshot = new SimpleContainer(SIZE);
	// Menu properties use signed shorts on the wire. Keep prices and balances exact.
	private static final int BALANCE = SIZE * 4, RECEIPT = BALANCE + 4, MODE = RECEIPT + 4, REV = MODE + 1;
	private final SimpleContainerData data = new SimpleContainerData(REV + 1);
	private long day;

	TradeMenu(int id, long token, ServerPlayer owner, BlockPos pos, Kind kind) {
		super(TYPE, id);
		this.token = token;
		this.owner = owner;
		this.level = owner == null ? null : (ServerLevel) owner.level();
		this.pos = pos;
		this.machine = (kind == Kind.PACK || kind == Kind.MACHINE)
				&& level.getBlockEntity(pos) instanceof DisassemblyMachineBlockEntity block ? block : null;
		for (int i = 0; i < SIZE; i++) addSlot(new Slot(snapshot, i, 0, 0) {
			@Override public boolean mayPlace(ItemStack stack) { return false; }
			@Override public boolean mayPickup(Player player) { return false; }
		});
		addDataSlots(data);
		if (owner != null) {
			data.set(MODE, kind.ordinal());
			if (kind != Kind.MACHINE || machine != null) refresh(0);
		}
	}

	private Container source() { return kind() == Kind.MACHINE ? machine : owner.getInventory(); }
	private Currency currency() { return kind() == Kind.SALE ? Currency.CREDITS : Currency.SCRAP; }
	public Kind kind() { return KINDS[data.get(MODE)]; }
	public int revision() { return data.get(REV); }
	public long unit(int index) { return read(index * 4); }
	public long balance() { return read(BALANCE); }
	public long receipt() { return read(RECEIPT); }
	public Order order(byte[] counts) { return new Order(containerId, token, revision(), counts.clone()); }

	private long read(int offset) {
		long value = 0;
		for (int i = 3; i >= 0; i--) value = (value << 16) | (data.get(offset + i) & 65535L);
		return value;
	}

	private void write(int offset, long value) {
		for (int i = 0; i < 4; i++) data.set(offset + i, (short)(value >>> (16 * i)));
	}

	private long quote(ItemStack stack) {
		if (stack.isEmpty() || stack.getCount() > stack.getMaxStackSize() || RecallLoss.unique(stack)) return 0;
		return switch (kind()) {
			case SALE -> TanukiShop.sellValue(stack);
			case PRESS -> AmmoPressBlock.recycleUnit(owner, stack);
			case PACK, MACHINE -> DisassemblyMachineBlockEntity.scrapWithGear(owner, stack, RecycleAmount.of(stack));
		};
	}

	private void refresh(long receipt) {
		day = DailyShopRotation.day(level.getOverworldClockTime());
		for (int i = 0; i < SIZE; i++) {
			ItemStack stack = source().getItem(i).copy();
			snapshot.setItem(i, stack);
			write(i * 4, quote(stack));
		}
		write(BALANCE, Economy.get(Profiles.get(owner), currency()));
		write(RECEIPT, receipt);
		data.set(REV, revision() % 32767 + 1);
		broadcastChanges();
	}

	@Override public boolean stillValid(Player player) {
		if (owner == null) return true;
		if (player != owner || owner.containerMenu != this || owner.level() != level || !owner.isAlive()
				|| owner.isSpectator() || !pos.closerToCenterThan(owner.position(), 8)
				|| CombatState.isActive(owner.getUUID()) || !ActionGate.canAct(owner)) return false;
		return switch (kind()) {
			case SALE -> level.getBlockState(pos).is(WorkstationBlocks.MARKET);
			case PRESS -> level.getBlockState(pos).is(G2Blocks.AMMO_PRESS);
			case PACK, MACHINE -> machine != null && machine.stillValid(owner) && level.getBlockEntity(pos) == machine
					&& machine.canOperate(owner);
		};
	}

	@Override public void clicked(int slot, int button, ContainerInput input, Player player) {}
	@Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
	@Override public boolean clickMenuButton(Player player, int button) {
		if (owner == null || !stillValid(player) || player.containerMenu != this) return false;
		if (button == STORED && kind() == Kind.PRESS)
			return FacilityBindings.bind(level, pos, Facility.AMMO_RECYCLING_STATION)
					&& level.getBlockEntity(pos) instanceof DisassemblyMachineBlockEntity stored
					&& DisassemblyMenu.openFor(owner, stored);
		if (button != 0) return false;
		return switch (kind()) {
			case SALE -> WorkstationMenu.openFor(owner, pos);
			case PRESS -> AmmoMenu.open(owner, pos);
			case PACK, MACHINE -> DisassemblyMenu.openFor(owner, machine);
		};
	}

	/** Validate the entire cart against the live source before consuming the first item. */
	boolean confirm(ServerPlayer player, Order order) {
		if (owner == null || order.window != containerId || order.token != token || order.revision != revision()
				|| order.counts.length != SIZE || !stillValid(player)) return false;
		long result = settle(order.counts);
		refresh(result);
		return result > 0;
	}

	private long settle(byte[] counts) {
		if (kind() == Kind.PRESS && !FacilityBindings.bind(level, pos, Facility.AMMO_RECYCLING_STATION)) return -1;
		if (kind() == Kind.SALE && !WorkstationMenu.licensed(owner, pos, WorkstationBlocks.MARKET)) return -1;
		if (kind() == Kind.SALE && day != DailyShopRotation.day(level.getOverworldClockTime())) return -1;
		Container source = source();
		long total = 0, progress = 0;
		var profile = Profiles.get(owner);
		long room = Long.MAX_VALUE - Economy.get(profile, currency());
		for (int i = 0; i < SIZE; i++) {
			int n = Byte.toUnsignedInt(counts[i]);
			if (n == 0) continue;
			ItemStack stack = source.getItem(i);
			long price = unit(i);
			if (price <= 0 || n > stack.getCount() || !ItemStack.matches(stack, snapshot.getItem(i))
					|| price != quote(stack)) return -1;
			if (price > (room - total) / n) return -2;
			total += price * n;
			if (!stack.is(G2Items.AMMO_RECYCLABLE)) progress += price * n;
		}
		if (total == 0) return -1;
		for (int i = 0; i < SIZE; i++) {
			if (counts[i] != 0) source.removeItem(i, Byte.toUnsignedInt(counts[i]));
		}
		source.setChanged();
		Economy.add(profile, currency(), total);
		if (progress > 0) CommissionBoard.progress(owner, kind() == Kind.SALE
				? CommissionBoard.Kind.SELL : CommissionBoard.Kind.DISASSEMBLE, progress);
		return total;
	}
}
