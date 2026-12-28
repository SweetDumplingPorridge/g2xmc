package dev.g2xmc.world.camp;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.combat.Downed;
import dev.g2xmc.combat.CompanionGun;
import dev.g2xmc.player.Profiles;
import net.minecraft.world.inventory.DataSlot;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class MemberStationMenu extends AbstractContainerMenu {
	public static final double MAX_DISTANCE_SQ = 64.0D;

	public static final ExtendedMenuType<MemberStationMenu, Long> TYPE =
			new ExtendedMenuType<>((id, inventory, token) ->
					new MemberStationMenu(id, inventory, null, null), ByteBufCodecs.LONG);

	private final Inventory inventory;
	private final ServerPlayer owner;
	private final ResourceKey<Level> openedDimension;
	private final BlockPos pos;

	private MemberStationMenu(int id, Inventory inventory, ServerPlayer owner, BlockPos pos) {
		super(TYPE, id);
		this.inventory = inventory;
		this.owner = owner;
		this.openedDimension = owner == null ? null : owner.level().dimension();
		this.pos = pos == null ? null : pos.immutable();
		var wardrobe = new net.minecraft.world.SimpleContainer(dev.g2xmc.equipment.GearMenu.GEAR_SLOTS);
		for (int i = 0; i < wardrobe.getContainerSize(); i++) {
			addSlot(new net.minecraft.world.inventory.Slot(wardrobe, i, 0, 0) {
				@Override public boolean mayPlace(ItemStack stack) { return false; }
				@Override public boolean mayPickup(Player player) { return false; }
			});
		}
		refreshWardrobe();
	}

	private static final java.util.List<String> ROSTER = dev.g2xmc.character.Characters.ids().stream().sorted().toList();
	private final DataSlot deployed = addDataSlot(DataSlot.standalone());
	private final CompanionGun.Offer[] offers = new CompanionGun.Offer[ROSTER.size()];
	private final DataSlot[] amounts = java.util.stream.IntStream.range(0, ROSTER.size() * 2)
			.mapToObj(i -> addDataSlot(DataSlot.standalone())).toArray(DataSlot[]::new);

	public int rounds(String id, int magazines) {
		int index = ROSTER.indexOf(id);
		return index < 0 || magazines == 0 ? 0 : amounts[index * 2 + (magazines == 3 ? 1 : 0)].get();
	}

	private String actor;

	public boolean occupied() { return deployed.get() != 0; }
	public boolean deployed(String id) { return occupied() && deployed.get() == ROSTER.indexOf(id) + 1; }

	/** 0 = unarmed, 1/3 = magazine allowance, 4 = targeted recall. */
	public static int button(String id, int action) {
		int index = ROSTER.indexOf(id);
		return index < 0 ? -1 : action * ROSTER.size() + index;
	}

	@Override public boolean clickMenuButton(Player player, int button) {
		if (player != owner || owner == null || owner.containerMenu != this || !isOpenFor(owner)
				|| button < 0 || button >= 5 * ROSTER.size()) return false;
		String id = ROSTER.get(button % ROSTER.size());
		int action = button / ROSTER.size();
		var unit = dev.g2xmc.entity.FieldCompanion.active(owner);
		if (action == 4) {
			if (unit == null || !id.equals(unit.character())) return false;
			dev.g2xmc.entity.FieldCompanion.recall(owner);
			owner.sendOverlayMessage(Component.literal("队员已撤回"));
		} else {
			if (unit != null || id.equals(Profiles.get(owner).active)) {
				owner.sendOverlayMessage(Component.literal(unit == null ? "不能派遣当前角色" : "请先撤回随行队员"));
				return false;
			}
			if (action != 0) {
				var quoted = offers[ROSTER.indexOf(id)];
				if (quoted == null || !quoted.equals(CompanionGun.preview(Profiles.get(owner), id))) {
					owner.sendOverlayMessage(Component.literal("主武器或备弹已变化，请重新选择"));
					actor = null;
					broadcastChanges();
					return false;
				}
			}
			if (!dev.g2xmc.entity.FieldCompanion.deploy(owner, id, action)) return false;
		}
		owner.closeContainer(); // invalidate the whole session, including any repeated clicks
		return true;
	}

	private void refreshWardrobe() {
		if (owner == null) return;
		var unit = dev.g2xmc.entity.FieldCompanion.active(owner);
		deployed.set(unit == null ? 0 : ROSTER.indexOf(unit.character()) + 1);
		String id = Profiles.get(owner).active;
		if (id.equals(actor)) return;
		actor = id;
		for (int i = 0; i < ROSTER.size(); i++) {
			var offer = CompanionGun.preview(Profiles.get(owner), ROSTER.get(i));
			offers[i] = offer;
			amounts[i * 2].set(offer == null ? 0 : offer.one());
			amounts[i * 2 + 1].set(offer == null ? 0 : offer.three());
		}
		for (int i = 0; i < slots.size(); i++) getSlot(i).set(dev.g2xmc.equipment.GearMenu.worn(owner, i).copy());
	}

	@Override
	public void broadcastChanges() {
		refreshWardrobe();
		super.broadcastChanges();
	}

	public static void init() {
		Registry.register(BuiltInRegistries.MENU, G2xmc.id("member_station"), TYPE);
	}

	public static boolean open(ServerPlayer player, BlockPos pos) {
		if (!usable(player, pos)) {
			if (player != null && !player.level().isClientSide()) {
				player.sendOverlayMessage(Component.literal("出征队员更换台尚未授权、绑定或距离过远"));
			}
			return false;
		}
		BlockPos station = pos.immutable();
		boolean opened = player.openMenu(new ExtendedMenuProvider<Long>() {
			@Override
			public Component getDisplayName() {
				return G2Blocks.MEMBER_STATION.getName();
			}

			@Override
			public AbstractContainerMenu createMenu(int id, Inventory menuInventory, Player viewer) {
				if (viewer != player || menuInventory != player.getInventory()) {
					return null;
				}
				return new MemberStationMenu(id, menuInventory, player, station);
			}

			@Override
			public Long getScreenOpeningData(ServerPlayer viewer) {
				return 0L;
			}
		}).isPresent();
		if (opened) dev.g2xmc.workstation.Induction.visit(player, dev.g2xmc.workstation.Induction.Visit.ROSTER);
		return opened;
	}

	public static boolean validSession(ServerPlayer player) {
		return player != null
				&& player.containerMenu instanceof MemberStationMenu menu
				&& menu.isOpenFor(player);
	}

	private static boolean eligible(ServerPlayer player) {
		return player != null && player.isAlive() && !player.isSpectator()
				&& !CombatState.isActive(player.getUUID())
				&& !Downed.isDowned(player);
	}

	private static boolean usable(ServerPlayer player, BlockPos pos) {
		if (!eligible(player) || pos == null || !(player.level() instanceof ServerLevel level)) {
			return false;
		}
		if (player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) > MAX_DISTANCE_SQ) {
			return false;
		}
		if (!level.getBlockState(pos).is(G2Blocks.MEMBER_STATION)) {
			return false;
		}
		return FacilityBindings.valid(level, pos, Facility.EXPEDITION_MEMBER_STATION);
	}

	private boolean isOpenFor(ServerPlayer player) {
		return player == owner
				&& openedDimension != null
				&& player.level().dimension().equals(openedDimension)
				&& pos != null
				&& usable(player, pos);
	}

	@Override
	public boolean stillValid(Player player) {
		if (owner == null) {
			return player.getInventory() == inventory;
		}
		return owner.containerMenu == this && isOpenFor(owner);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int slot) {
		return ItemStack.EMPTY;
	}

	@Override
	public void clicked(int slot, int button, ContainerInput input, Player player) {
	}
}
