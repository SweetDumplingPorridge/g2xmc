package dev.g2xmc.world.camp;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.G2xmc;
import dev.g2xmc.attachment.Attachment;
import dev.g2xmc.attachment.AttachmentNetwork;
import dev.g2xmc.attachment.AttachmentCompatibility;
import dev.g2xmc.attachment.Attachments;
import dev.g2xmc.attachment.AttachmentItems;
import dev.g2xmc.attachment.AttachmentSlot;
import dev.g2xmc.attachment.WeaponAttachments;
import dev.g2xmc.combat.AmmoReserve;
import dev.g2xmc.combat.ArmoryService;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.combat.ActionGate;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.loot.ArmoryFinds;
import dev.g2xmc.net.ArmoryAction;
import dev.g2xmc.net.ArmorySnapshot;
import dev.g2xmc.net.RequestBudget;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class ArmoryMenu extends AbstractContainerMenu {
	public static final double MAX_DISTANCE_SQ = 64.0D;

	public static final ExtendedMenuType<ArmoryMenu, Long> TYPE =
			new ExtendedMenuType<>((id, inventory, token) ->
					new ArmoryMenu(id, inventory, token, null, null), ByteBufCodecs.LONG);

	private final Inventory inventory;
	private final ServerPlayer owner;
	private final Level openedLevel;
	private final BlockPos pos;
	private final Map<UUID, Integer> gunPrices = new HashMap<>();
	private final Map<Integer, ItemStack> partSlots = new HashMap<>();
	private long version;
	private int page;
	private final Map<UUID, List<ArmorySnapshot.Part>> options = new HashMap<>();
	private final Map<Integer, ItemStack> inventoryParts = new HashMap<>();

	private ArmoryMenu(int id, Inventory inventory, long token, ServerPlayer owner, BlockPos pos) {
		super(TYPE, id);
		this.inventory = inventory;
		this.owner = owner;
		this.openedLevel = owner == null ? null : owner.level();
		this.pos = pos == null ? null : pos.immutable();
		this.version = token;
	}

	public static void init() {
		Registry.register(BuiltInRegistries.MENU, G2xmc.id("armory"), TYPE);
		PayloadTypeRegistry.serverboundPlay().register(ArmoryAction.TYPE, ArmoryAction.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ArmorySnapshot.TYPE, ArmorySnapshot.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ArmoryAction.TYPE, (payload, context) ->
				context.server().execute(() -> handleRequest(context.player(), payload)));
	}

	public static boolean handleRequest(ServerPlayer player, ArmoryAction request) {
		if (player == null || request == null || !request.valid()
				|| !(player.containerMenu instanceof ArmoryMenu menu)
				|| menu.containerId != request.menuId()) {
			return false;
		}
		if (!RequestBudget.tryConsume(player.getUUID(), player.level().getGameTime(),
				RequestBudget.Channel.CAMP)) {
			return false;
		}
		return menu.accept(player, request);
	}

	private static long newToken() {
		long value = UUID.randomUUID().getMostSignificantBits() & Long.MAX_VALUE;
		return value == 0L ? 1L : value;
	}

	public static boolean open(ServerPlayer player, BlockPos pos) {
		if (!usable(player, pos)) {
			if (player != null && !player.level().isClientSide()) {
				player.sendOverlayMessage(Component.literal("军械库尚未激活、绑定或距离过远"));
			}
			return false;
		}
		BlockPos vault = pos.immutable();
		long token = newToken();
		ArmoryMenu[] opened = new ArmoryMenu[1];
		boolean success = player.openMenu(new ExtendedMenuProvider<Long>() {
			@Override
			public Component getDisplayName() {
				return Component.literal("军械库");
			}

			@Override
			public AbstractContainerMenu createMenu(int id, Inventory menuInventory, Player viewer) {
				if (viewer != player || menuInventory != player.getInventory()) {
					return null;
				}
				opened[0] = new ArmoryMenu(id, menuInventory, token, player, vault);
				return opened[0];
			}

			@Override
			public Long getScreenOpeningData(ServerPlayer viewer) {
				return token;
			}
		}).isPresent();
		if (success && opened[0] != null && opened[0].stillValid(player)) {
			String message = ArmoryService.open(player);
			// This menu has no slots. Establish the vanilla inventory baseline before any trade.
			player.inventoryMenu.broadcastChanges();
			opened[0].sendSnapshot(message);
			return true;
		}
		return false;
	}

	private static boolean eligible(ServerPlayer player) {
		return player != null && ActionGate.canAct(player) && !CombatState.isActive(player.getUUID());
	}

	private static boolean usable(ServerPlayer player, BlockPos pos) {
		if (!eligible(player) || pos == null || !(player.level() instanceof ServerLevel level)) {
			return false;
		}
		if (player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) > MAX_DISTANCE_SQ) {
			return false;
		}
		if (!level.getBlockState(pos).is(G2Blocks.WEAPON_VAULT)) {
			return false;
		}
		return FacilityBindings.valid(level, pos, Facility.WEAPON_VAULT);
	}

	@Override
	public boolean stillValid(Player player) {
		if (owner == null) {
			return player.getInventory() == inventory;
		}
		return player == owner && owner.containerMenu == this
				&& owner.level() == openedLevel && pos != null && usable(owner, pos);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int slot) {
		return ItemStack.EMPTY;
	}

	@Override
	public void clicked(int slot, int button, ContainerInput input, Player player) {
	}

	public boolean accept(ServerPlayer player, ArmoryAction request) {
		if (request == null || player == null || !request.valid() || player != owner
				|| request.menuId() != containerId || !stillValid(player)) {
			return false;
		}
		if (request.version() != version) {
			sendSnapshot("库存已更新，请刷新");
			return false;
		}
		String result;
		switch (request.action()) {
			case ArmoryAction.FIT -> result = fit(player, request);
			case ArmoryAction.PAGE -> {
				page = request.slot();
				result = "";
			}
			case ArmoryAction.EQUIP ->
					result = ArmoryService.equip(player, request.id(), request.slot());
			case ArmoryAction.STORE ->
					result = ArmoryService.store(player, request.id());
			case ArmoryAction.EXCHANGE -> {
				Integer price = gunPrices.get(request.id());
				if (price == null || price != request.slot()) {
					sendSnapshot("该枪当前不可兑换");
					return false;
				}
				result = ArmoryService.exchange(player, request.id(), price);
			}
			case ArmoryAction.PART -> {
				ItemStack offered = partSlots.get(request.slot());
				if (offered == null || !ItemStack.matches(offered, inventory.getItem(request.slot()))) {
					sendSnapshot("该配件当前不可兑换");
					return false;
				}
				result = ArmoryService.exchangePart(player, request.slot(), ArmoryFinds.partPercent());
			}
			default -> {
				sendSnapshot("未知操作");
				return false;
			}
		}
		if (result == null) {
			result = "操作失败";
		}
		if (ArmoryAction.FIT.equals(request.action()) || ArmoryAction.PART.equals(request.action())) {
			player.inventoryMenu.broadcastChanges();
		}
		sendSnapshot(result);
		return result.isEmpty();
	}

	private void sendSnapshot(String message) {
		if (owner == null) {
			return;
		}
		version = (version + 1) & Long.MAX_VALUE;
		PlayerProfile profile = Profiles.get(owner);
		List<ArmorySnapshot.Row> rows = new ArrayList<>();
		gunPrices.clear();
		partSlots.clear();
		options.clear();
		inventoryParts.clear();
		List<GunState> guns = profile.loadout.armory().guns();
		List<Integer> offers = new ArrayList<>();
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			ItemStack stack = inventory.getItem(i);
			if (!stack.isEmpty() && AttachmentItems.of(stack) != null) {
				inventoryParts.put(i, stack.copy());
				if (ArmoryService.partPrice(stack) > 0) offers.add(i);
			}
		}
		int count = guns.size() + offers.size();
		int pages = Math.max(1, Math.ceilDiv(count, ArmorySnapshot.PAGE_SIZE));
		page = Math.min(page, pages - 1);
		int start = page * ArmorySnapshot.PAGE_SIZE;
		for (int index = start; index < Math.min(count, start + ArmorySnapshot.PAGE_SIZE); index++) {
			if (index >= guns.size()) {
				int slot = offers.get(index - guns.size());
				ItemStack stack = inventory.getItem(slot);
				Attachment attachment = AttachmentItems.of(stack);
				rows.add(new ArmorySnapshot.Row(ArmorySnapshot.ZERO_ID, attachment.id().toString(),
						ArmorySnapshot.PART_ORIGIN, slot, List.of(), 0, 0, ArmoryService.partPrice(stack), 0));
				partSlots.put(slot, stack.copy());
				continue;
			}
			GunState gun = guns.get(index);
			int price = ArmoryService.exchangePrice(owner, gun.id());
			if (price > 0) gunPrices.put(gun.id(), price);
			AmmoReserve reserve = gun.reserve();
			rows.add(new ArmorySnapshot.Row(gun.id(), gun.model(), gun.origin().name(),
					profile.loadout.slotOf(gun.id()), partOptions(gun), gun.magazine(),
					reserve.count(reserve.active()), price, handling(gun, WeaponAttachments.of(gun))));
		}
		ServerPlayNetworking.send(owner, new ArmorySnapshot(containerId, version, page, pages, rows,
				message == null ? "" : message, profile.tech));
	}

	private int handling(GunState gun, WeaponAttachments parts) {
		return dev.g2xmc.combat.HandheldAim.ergonomics(gun.model(), parts,
				dev.g2xmc.combat.ShootingPassives.ignoresSuppressorPenalties(owner));
	}

	private List<ArmorySnapshot.Part> partOptions(GunState gun) {
		var parts = new ArrayList<ArmorySnapshot.Part>();
		var mounted = WeaponAttachments.of(gun);
		for (var slot : AttachmentSlot.values()) {
			mounted.get(slot).ifPresent(id -> parts.add(new ArmorySnapshot.Part(true, slot.code(),
					label(AttachmentItems.stackOf(Attachments.byId(id))), handling(gun, mounted.without(slot)))));
		}
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			ItemStack part = inventoryParts.get(i);
			if (part == null) continue;
			Attachment def = AttachmentItems.of(part);
			if (mounted.get(def.slot()).isEmpty() && AttachmentCompatibility.allows(gun, def)) {
				parts.add(new ArmorySnapshot.Part(false, i, label(part), handling(gun, mounted.with(def.slot(), def.id()))));
			}
		}
		options.put(gun.id(), parts);
		return parts;
	}

	private static String label(ItemStack stack) {
		String name = stack.getHoverName().getString();
		return name.substring(0, Math.min(96, name.length()));
	}

	private String fit(ServerPlayer player, ArmoryAction request) {
		var quoted = options.get(request.id());
		if (quoted == null || request.slot() >= quoted.size()) return "配件列表已变化";
		GunState gun = Profiles.get(player).loadout.armory().find(request.id());
		if (gun.isEmpty()) return "枪械已变化";
		if (Profiles.get(player).loadout.onLoan(gun.id())) return "随行队员正在使用该枪，请先撤回";
		var action = quoted.get(request.slot());
		if (!action.installed() && !ItemStack.matches(inventory.getItem(action.slot()),
				inventoryParts.get(action.slot()))) return "配件已变化";
		var reply = AttachmentNetwork.fitInVault(player, gun, action.slot(), action.installed());
		return reply.changed() ? "" : reply.messageKey();
	}

	public long version() {
		return version;
	}
}
