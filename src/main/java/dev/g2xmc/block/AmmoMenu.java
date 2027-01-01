package dev.g2xmc.block;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.*;
import dev.g2xmc.data.AmmoPressRules;
import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.player.Economy;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import dev.g2xmc.world.camp.FacilityBindings;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;

/** No inventory mirror: the three cards quote server-owned virtual guns. */
public final class AmmoMenu extends AbstractContainerMenu {
	public static final ExtendedMenuType<AmmoMenu, Long> TYPE =
			new ExtendedMenuType<>((id, inventory, token) -> new AmmoMenu(id, null, null), ByteBufCodecs.LONG);
	private static final int FIELDS = 10;
	private final DataSlot[] data = new DataSlot[3 * FIELDS + 5];
	private final ServerPlayer owner;
	private final ServerLevel level;
	private final BlockPos pos;
	private final GunState[] guns = new GunState[3];
	private final java.util.List<String> models = GameplayData.weapons().keySet().stream().sorted().toList();

	public static void init() {
		Registry.register(BuiltInRegistries.MENU, G2xmc.id("ammo_press"), TYPE);
	}

	public static boolean open(ServerPlayer player, BlockPos pos) {
		boolean opened = player.openMenu(new ExtendedMenuProvider<Long>() {
			public Component getDisplayName() { return Component.translatable("block.g2xmc.ammo_press"); }
			public AbstractContainerMenu createMenu(int id, Inventory inventory, Player viewer) {
				return viewer == player ? new AmmoMenu(id, player, pos.immutable()) : null;
			}
			public Long getScreenOpeningData(ServerPlayer viewer) { return 0L; }
		}).isPresent();
		if (opened) dev.g2xmc.workstation.Induction.visit(player, dev.g2xmc.workstation.Induction.Visit.AMMO);
		return opened;
	}

	private AmmoMenu(int id, ServerPlayer owner, BlockPos pos) {
		super(TYPE, id);
		this.owner = owner;
		this.level = owner == null ? null : (ServerLevel) owner.level();
		this.pos = pos;
		for (int i = 0; i < data.length; i++) data[i] = addDataSlot(DataSlot.standalone());
		if (owner != null) {
			for (int i = 0; i < 3; i++) guns[i] = Profiles.get(owner).loadout.get(i);
			refresh();
		}
	}

	private void refresh() {
		var profile = Profiles.get(owner);
		for (int i = 0; i < 4; i++) data[30 + i].set((int) (profile.scrap >>> (16 * i)) & 65535);
		data[34].set(profile.pressLevel);
		for (int i = 0; i < 3; i++) {
			var gun = guns[i];
			if (gun == null || gun.isEmpty()) continue;
			var def = gun.definition();
			int base = i * FIELDS;
			boolean free = WeaponReserve.unlimited(def, i, gun);
			int capacity = Math.max(0, WeaponReserve.capacity(owner, def, gun) - gun.loadedForModel(true));
			int room = Math.max(0, capacity - WeaponReserve.of(gun));
			var kind = WeaponReserve.active(gun);
			int mag = AttachmentEffects.resolve(owner, gun).magazineCapacity(owner, def.mc().magazine(), gun);
			data[base].set(models.indexOf(gun.model()) + 1);
			data[base + 1].set(gun.magazine());
			data[base + 2].set(free ? -1 : WeaponReserve.of(gun));
			data[base + 3].set(capacity);
			data[base + 4].set(kind.ordinal());
			data[base + 5].set(mag);
			for (int action = 0; action < 3; action++) {
				int amount = action == 0 ? GameplayData.economyRules().press().rounds()
						: action == 1 ? Math.min(mag, room) : room;
				int price = free || amount == 0 || amount > room ? 0
						: action == 0 && kind == AmmoKind.DEF ? GameplayData.economyRules().press().scrapCost()
						: AmmoPressRules.cost(def.id(), kind, amount, profile.pressLevel);
				data[base + 6 + action].set(price);
			}
		}
	}

	public int value(int i, int field) { return data[i * FIELDS + field].get(); }
	public String model(int i) {
		int n = value(i, 0);
		return n <= 0 || n > models.size() ? "" : models.get(n - 1);
	}
	public int upgrade() { return data[34].get(); }
	public long balance() {
		long sum = 0;
		for (int i = 0; i < 4; i++) sum |= (data[30 + i].get() & 0xffffL) << (16 * i);
		return sum;
	}
	public boolean enabled(int i, int action) {
		if (model(i).isEmpty() || value(i, 2) < 0) return false;
		if (action == 3) return value(i, 2) > 0;
		int price = value(i, 6 + action);
		return price > 0 && price <= balance();
	}

	@Override public boolean stillValid(Player player) {
		return player == owner && owner.level() == level && owner.isAlive()
				&& pos.closerToCenterThan(owner.position(), 8) && level.getBlockState(pos).is(G2Blocks.AMMO_PRESS)
				&& ActionGate.canAct(owner) && !CombatState.isActive(owner.getUUID());
	}
	@Override public void clicked(int slot, int button, ContainerInput input, Player player) {}
	@Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }

	@Override public boolean clickMenuButton(Player player, int button) {
		if (button == TradeMenu.OPEN && owner != null && stillValid(player) && owner.containerMenu == this
				&& FacilityBindings.bind(level, pos, Facility.AMMO_RECYCLING_STATION))
			return TradeMenu.open(owner, pos, TradeMenu.Kind.PRESS);
		if (button < 0 || button >= 12 || !stillValid(player) || owner.containerMenu != this
				|| !FacilityBindings.bind(level, pos, Facility.AMMO_RECYCLING_STATION)) return false;
		int i = button / 4, action = button % 4;
		var gun = guns[i];
		var profile = Profiles.get(owner);
		if (profile.loadout.get(i) != gun || !enabled(i, action)) return false;
		int price = action == 3 ? 0 : value(i, 6 + action);
		int oldReserve = value(i, 2), oldKind = value(i, 4);
		refresh();
		if (!enabled(i, action) || oldReserve != value(i, 2) || oldKind != value(i, 4)
				|| action != 3 && price != value(i, 6 + action)) return false;
		boolean changed;
		if (action == 3) changed = WeaponReserve.unload(owner, gun).changed();
		else if (action == 0 && WeaponReserve.active(gun) == AmmoKind.DEF) {
			changed = AmmoPressBlock.press(owner, gun, gun.definition());
		} else {
			int room = value(i, 3) - value(i, 2);
			int count = action == 0 ? GameplayData.economyRules().press().rounds()
					: action == 1 ? Math.min(room, value(i, 5)) : room;
			changed = Economy.spend(profile, EconomyRules.Currency.SCRAP, price);
			if (changed && WeaponReserve.add(owner, gun, gun.definition(), count) != count)
				throw new IllegalStateException("ammo quote did not fit");
		}
		refresh();
		if (changed) dev.g2xmc.net.CombatSyncPayload.send(owner);
		return changed;
	}
}
