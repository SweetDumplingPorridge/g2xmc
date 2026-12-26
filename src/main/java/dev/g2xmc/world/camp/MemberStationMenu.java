package dev.g2xmc.world.camp;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.combat.Downed;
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
		return player.openMenu(new ExtendedMenuProvider<Long>() {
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
