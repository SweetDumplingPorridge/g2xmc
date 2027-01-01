package dev.g2xmc.world.camp;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import dev.g2xmc.G2xmc;
import dev.g2xmc.block.CampTerminalBlock;
import dev.g2xmc.net.RequestBudget;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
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
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Server-authoritative camp terminal purchase menu.
 *
 * <p>Any player near an active terminal may open it. The server checks the menu session,
 * increasing sequence and current price tier. A stale free offer cannot silently become a
 * paid purchase, and a paid request must carry the exact amount the menu quoted to the
 * player. Any unavailable facility is refused on
 * the server as well as in the screen.
 * <p>Minecraft adaptation: the original UI rules do not define a numeric interaction
 * radius, so this menu uses an explicit 8-block server-side limit.
 */
public final class CampMenu extends AbstractContainerMenu {
	public static final int SUCCESS = 1;
	public static final int ALREADY = 2;
	public static final int INSUFFICIENT = 3;
	public static final int STALE = 4;
	public static final int PENDING = 5;
	public static final int REJECTED = 6;
	public static final int FAILED = 7;
	public static final int UNAVAILABLE = 8;
	public static final double MAX_DISTANCE = 8.0;
	public static final int FACILITY_COUNT = Facility.values().length;
	public static final int TRAVEL_SUCCESS = 20;
	public static final int TRAVEL_UNAVAILABLE = 21;
	public static final int TRAVEL_STALE = 22;
	public static final int TRAVEL_REFUSED = 23;
	public static final int TRAVEL_BLOCKED = 24;
	public static final int MAX_TRAVEL_CANDIDATES = CampTravel.MAX_CANDIDATES;

	private static final Facility[] FACILITIES = Facility.values();
	public static final int SPAWN_SET = 9;
	public static final int SPAWN_BLOCKED = 10;
	public static final int SET_SPAWN = 901;
	private static final int TRAVEL_BUTTON_BASE = 1000;
	private static final int TRAVEL_REVISION_MASK = 0xFF;

	public static final ExtendedMenuType<CampMenu, Long> TYPE = new ExtendedMenuType<>(
			(id, inventory, token) -> new CampMenu(id, inventory, token, null, null, null, null),
			ByteBufCodecs.LONG);

	private final Inventory inventory;
	private final ServerPlayer owner;
	private final BlockPos terminalPos;
	private final BlockPos beaconPos;
	private final UUID campId;
	private final ResourceKey<Level> openedDimension;
	private final long session;
	private final DataSlot state = addDataSlot(DataSlot.standalone());
	// Each network DataSlot is a signed short. Keep the three license masks independent.
	private final DataSlot licensed = addDataSlot(DataSlot.standalone());
	private final DataSlot free = addDataSlot(DataSlot.standalone());
	private final DataSlot offered = addDataSlot(DataSlot.standalone());
	private final DataSlot response = addDataSlot(DataSlot.standalone());
	private final DataSlot replySerial = addDataSlot(DataSlot.standalone());
	// ClientboundContainerSetDataPacket sends signed shorts on 26.2.
	private final DataSlot feeLow = addDataSlot(DataSlot.standalone());
	private final DataSlot feeHigh = addDataSlot(DataSlot.standalone());
	private final DataSlot travelRevision = addDataSlot(DataSlot.standalone());
	private final DataSlot travelCount = addDataSlot(DataSlot.standalone());
	private final DataSlot travelResponse = addDataSlot(DataSlot.standalone());
	private final DataSlot travelSerial = addDataSlot(DataSlot.standalone());
	private final DataSlot[] travelIdLow = new DataSlot[MAX_TRAVEL_CANDIDATES];
	private final DataSlot[] travelIdHigh = new DataSlot[MAX_TRAVEL_CANDIDATES];
	private final DataSlot[] bearing = new DataSlot[MAX_TRAVEL_CANDIDATES];
	private final DataSlot[] travelDistance = new DataSlot[MAX_TRAVEL_CANDIDATES];
	private List<UUID> travelTargets = List.of();
	private long acceptedRequest;
	private int travelRevisionValue;

	private CampMenu(int menuId, Inventory inventory, long session, ServerPlayer owner,
			BlockPos terminalPos, UUID campId, BlockPos beacon) {
		super(TYPE, menuId);
		this.inventory = inventory;
		this.owner = owner;
		this.terminalPos = terminalPos;
		this.beaconPos = beacon;
		this.campId = campId;
		this.openedDimension = owner == null ? null : owner.level().dimension();
		this.session = session;
		for (int i = 0; i < MAX_TRAVEL_CANDIDATES; i++) {
			travelIdLow[i] = addDataSlot(DataSlot.standalone());
			travelIdHigh[i] = addDataSlot(DataSlot.standalone());
			bearing[i] = addDataSlot(DataSlot.standalone());
			travelDistance[i] = addDataSlot(DataSlot.standalone());
		}
		if (owner != null) {
			refreshState();
		}
	}

	public static void init() {
		Registry.register(BuiltInRegistries.MENU, G2xmc.id("camp_terminal"), TYPE);
		PayloadTypeRegistry.serverboundPlay().register(Payload.TYPE, Payload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Payload.TYPE, (payload, context) ->
				context.server().execute(() -> {
					ServerPlayer player = context.player();
					if (!payload.valid()
							|| !(player.containerMenu instanceof CampMenu menu)
							|| menu.containerId != payload.menuId()) {
						return;
					}
					if (!RequestBudget.tryConsume(player.getUUID(), player.level().getGameTime(),
							RequestBudget.Channel.CAMP)) {
						return;
					}
					menu.accept(player, payload);
				}));
	}

	private static long newSession() {
		long token = UUID.randomUUID().getMostSignificantBits() & Long.MAX_VALUE;
		return token == 0L ? 1L : token;
	}

	public static boolean openFor(ServerPlayer player, BlockPos pos, UUID campId) {
		return open(player, pos, campId, null);
	}

	public static boolean openBeacon(ServerPlayer player, BlockPos beacon) {
		if (!beaconValid(player, beacon)) return false;
		CampSavedData.Camp nearest = null;
		double best = MAX_DISTANCE * MAX_DISTANCE;
		for (var camp : CampPurchases.data(player.level().getServer()).camps()) {
			if (!camp.active() || !camp.dimension().equals(player.level().dimension())
					|| !CampPurchases.data(player.level().getServer()).authorized(camp.campId()).contains(Facility.BEACON)) continue;
			BlockPos terminal = new BlockPos(camp.x(), camp.y(), camp.z());
			double distance = beacon.distSqr(terminal);
			if (distance <= best && locationAllowed(player, terminal, camp.campId())
					&& (nearest == null || distance < best || camp.campId().compareTo(nearest.campId()) < 0)) {
				nearest = camp;
				best = distance;
			}
		}
		return nearest != null && open(player, new BlockPos(nearest.x(), nearest.y(), nearest.z()),
				nearest.campId(), beacon.immutable());
	}

	private static boolean beaconValid(ServerPlayer player, BlockPos beacon) {
		return beacon.closerToCenterThan(player.position(), MAX_DISTANCE)
				&& player.level().getBlockState(beacon).is(G2Blocks.TRAVEL_BEACON);
	}

	private static boolean open(ServerPlayer player, BlockPos pos, UUID campId, BlockPos beacon) {
		if (campId == null || !locationAllowed(player, pos, campId)) {
			return false;
		}
		BlockPos terminal = pos.immutable();
		long token = newSession();
		boolean opened = player.openMenu(new ExtendedMenuProvider<Long>() {
			@Override
			public Component getDisplayName() {
				return Component.literal(beacon == null ? "营地通讯台" : "战术投送信标");
			}

			@Override
			public AbstractContainerMenu createMenu(int id, Inventory inventory, Player viewer) {
				if (viewer != player || inventory != player.getInventory()) {
					return null;
				}
				return new CampMenu(id, inventory, token, player, terminal, campId, beacon);
			}

			@Override
			public Long getScreenOpeningData(ServerPlayer viewer) {
				return token;
			}
		}).isPresent();
		if (opened) {
			if (dev.g2xmc.skill.SkillProgression.grantCampVisit(player)) {
				dev.g2xmc.player.Progression.publish(player);
			}
		}
		return opened;
	}

	private static boolean locationAllowed(ServerPlayer player, BlockPos pos, UUID campId) {
		if (!dev.g2xmc.combat.ActionGate.canAct(player)
				|| dev.g2xmc.combat.CombatState.isActive(player.getUUID())) return false;
		MinecraftServer server = player.level().getServer();
		if (server == null) {
			return false;
		}
		Level level = player.level();
		if (!(level instanceof ServerLevel serverLevel)) {
			return false;
		}
		if (!level.getBlockState(pos).is(G2Blocks.CAMP_TERMINAL)) {
			return false;
		}
		UUID activeCamp = FacilityBindings.campAt(serverLevel, pos);
		if (activeCamp == null || !activeCamp.equals(campId)) {
			return false;
		}
		CampSavedData data = CampPurchases.data(server);
		CampSavedData.Camp camp = data.camp(campId).orElse(null);
		if (camp == null || !camp.active()
				|| !camp.dimension().equals(level.dimension())
				|| camp.x() != pos.getX() || camp.y() != pos.getY() || camp.z() != pos.getZ()) {
			return false;
		}
		double dx = player.getX() - (pos.getX() + 0.5);
		double dy = player.getY() - (pos.getY() + 0.5);
		double dz = player.getZ() - (pos.getZ() + 0.5);
		return dx * dx + dy * dy + dz * dz <= MAX_DISTANCE * MAX_DISTANCE;
	}

	private void refreshState() {
		if (owner == null || terminalPos == null || campId == null) {
			return;
		}
		MinecraftServer server = owner.level().getServer();
		if (server == null) {
			state.set(0);
			refreshTravel(null, false);
			return;
		}
		boolean allowed = locationAllowed(owner, terminalPos, campId);
		int bits = allowed ? 1 : 0;
		if (beaconPos != null) bits |= 1 << 10;
		CampSavedData data = CampPurchases.data(server);
		feeLow.set((short) data.standardFee());
		feeHigh.set((short) (data.standardFee() >>> 16));
		Set<Facility> owned = data.authorized(campId);
		Set<Facility> claimed = data.claimed();
		int ownedMask = 0, freeMask = 0, offerMask = 0;
		for (int i = 0; i < FACILITIES.length; i++) {
			if (owned.contains(FACILITIES[i])) ownedMask |= 1 << i;
			if (!claimed.contains(FACILITIES[i])) freeMask |= 1 << i;
			if (CampPurchases.isAvailable(owner, FACILITIES[i])) offerMask |= 1 << i;
		}
		licensed.set(ownedMask);
		free.set(freeMask);
		offered.set(offerMask);
		state.set(bits);
		refreshTravel(server, allowed);
	}

	private void refreshTravel(MinecraftServer server, boolean allowed) {
		List<CampTravel.Candidate> candidates = List.of();
		if (allowed && server != null && owner.level() instanceof ServerLevel level) {
			candidates = CampTravel.candidates(level, campId, terminalPos);
		}
		List<UUID> ids = new ArrayList<>(candidates.size());
		for (CampTravel.Candidate candidate : candidates) {
			ids.add(candidate.campId());
		}
		if (!ids.equals(travelTargets)) {
			travelTargets = List.copyOf(ids);
			travelRevisionValue = (travelRevisionValue + 1) & TRAVEL_REVISION_MASK;
			if (travelRevisionValue == 0) {
				travelRevisionValue = 1;
			}
			travelRevision.set(travelRevisionValue);
		}
		travelCount.set(candidates.size());
		for (int i = 0; i < MAX_TRAVEL_CANDIDATES; i++) {
			if (i < candidates.size()) {
				CampTravel.Candidate candidate = candidates.get(i);
				int shortId = (int) (candidate.campId().getMostSignificantBits() >>> 32);
				travelIdLow[i].set(shortId & 0xFFFF);
				travelIdHigh[i].set((shortId >>> 16) & 0xFFFF);
				bearing[i].set(candidate.bearing());
				travelDistance[i].set(Math.min(Short.MAX_VALUE, candidate.distance()));
			} else {
				travelIdLow[i].set(0);
				travelIdHigh[i].set(0);
				travelDistance[i].set(0);
			}
		}
	}

	private void publish(int code) {
		response.set(code);
		replySerial.set(replySerial.get() + 1);
		refreshState();
		broadcastChanges();
	}

	public void accept(ServerPlayer player, Payload request) {
		if (beaconPos != null || !request.valid() || request.menuId() != containerId || request.session() != session || !stillValid(player)) {
			return;
		}
		if (request.request() <= acceptedRequest) {
			publish(REJECTED);
			return;
		}
		acceptedRequest = request.request();
		refreshState();
		int index = request.facility();
		Facility facility = FACILITIES[index];
		if (!available(index)) {
			publish(UNAVAILABLE);
			return;
		}
		if (request.free() != firstFree(index)) {
			publish(STALE);
			return;
		}
		long expectedFee = request.free() ? 0L : price(index);
		if (request.fee() != expectedFee) {
			publish(STALE);
			return;
		}
		UUID settlementId = UUID.randomUUID();
		try {
			publish(translate(CampPurchases.buy(player.level().getServer(), player, settlementId, campId, facility)));
		} catch (FacilitySettlement.Effects.Unavailable unavailable) {
			G2xmc.LOGGER.warn("camp settlement {} awaiting recovery", settlementId, unavailable);
			publish(PENDING);
		}
	}

	private static int translate(CampPurchases.Result result) {
		if (result instanceof CampPurchases.Bought) {
			return SUCCESS;
		}
		if (result instanceof CampPurchases.Refused refused) {
			return switch (refused.reason()) {
				case ALREADY_AUTHORIZED -> ALREADY;
				case INSUFFICIENT_BALANCE -> INSUFFICIENT;
				case STALE_QUOTE -> STALE;
				case INVALID_STANDARD_FEE -> FAILED;
			};
		}
		if (result instanceof CampPurchases.Deferred) {
			return PENDING;
		}
		if (result instanceof CampPurchases.Rejected rejected
				&& rejected.reason() == CampPurchases.Rejection.FACILITY_UNAVAILABLE) {
			return UNAVAILABLE;
		}
		return REJECTED;
	}

	@Override
	public boolean stillValid(Player player) {
		if (owner == null) {
			return player.getInventory() == inventory;
		}
		return player == owner && owner.isAlive()
				&& owner.containerMenu == this
				&& openedDimension != null
				&& owner.level().dimension().equals(openedDimension)
				&& terminalPos != null
				&& (beaconPos == null || beaconValid(owner, beaconPos))
				&& campId != null
				&& locationAllowed(owner, terminalPos, campId);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int slot) {
		return ItemStack.EMPTY;
	}

	@Override
	public void clicked(int slot, int button, ContainerInput input, Player player) {
	}

	public boolean contextValid() {
		return (state.get() & 1) != 0;
	}

	public boolean owned(int facility) {
		return facility >= 0 && facility < FACILITIES.length
				&& (licensed.get() & (1 << facility)) != 0;
	}

	public boolean firstFree(int facility) {
		return facility >= 0 && facility < FACILITIES.length
				&& (free.get() & (1 << facility)) != 0;
	}

	public boolean available(int facility) {
		return facility >= 0 && facility < FACILITIES.length
				&& (offered.get() & (1 << facility)) != 0;
	}

	public long price(int facility) {
		return firstFree(facility) ? 0L : ((long) feeHigh.get() << 16) | (feeLow.get() & 0xFFFFL);
	}

	public String facilityName(int facility) {
		return CampTerminalBlock.facilityName(FACILITIES[facility]);
	}

	public int responseCode() {
		return response.get();
	}

	public int replySerial() {
		return replySerial.get();
	}

	public Payload buyRequest(int facility, long request) {
		if (session <= 0 || facility < 0 || facility >= FACILITIES.length || request <= 0) {
			return null;
		}
		boolean free = firstFree(facility);
		return new Payload(containerId, facility, session, request, free, free ? 0L : price(facility));
	}

	public boolean travelOnly() { return (state.get() & (1 << 10)) != 0; }

	public int travelRevision() {
		return travelRevision.get() & TRAVEL_REVISION_MASK;
	}

	public int travelCandidateCount() {
		return Math.max(0, Math.min(MAX_TRAVEL_CANDIDATES, travelCount.get()));
	}

	public String travelCandidateId(int index) {
		if (index < 0 || index >= travelCandidateCount()) {
			return "";
		}
		int value = ((travelIdHigh[index].get() & 0xFFFF) << 16)
				| (travelIdLow[index].get() & 0xFFFF);
		return String.format("%08x", value);
	}

	public int travelBearing(int index) {
		return index >= 0 && index < travelCandidateCount() ? bearing[index].get() : 0;
	}

	public int travelCandidateDistance(int index) {
		if (index < 0 || index >= travelCandidateCount()) {
			return 0;
		}
		return Math.max(0, travelDistance[index].get());
	}

	public int travelButtonId(int index) {
		if (index < 0 || index >= travelCandidateCount()) {
			return -1;
		}
		return TRAVEL_BUTTON_BASE + travelRevision() * MAX_TRAVEL_CANDIDATES + index;
	}

	public int travelResponseCode() {
		return travelResponse.get();
	}

	public int travelReplySerial() {
		return travelSerial.get();
	}

	public boolean canTravel() {
		return contextValid() && travelCandidateCount() > 0;
	}

	@Override
	public boolean clickMenuButton(Player player, int buttonId) {
		if (owner == null || !(player instanceof ServerPlayer serverPlayer) || serverPlayer != owner) {
			return false;
		}
		if (buttonId == SET_SPAWN) {
			if (beaconPos != null || serverPlayer.containerMenu != this || !stillValid(serverPlayer)
					|| !RequestBudget.tryConsume(serverPlayer.getUUID(), serverPlayer.level().getGameTime(),
							RequestBudget.Channel.CAMP)) return false;
			boolean changed = CampRecall.setSpawn(serverPlayer, terminalPos);
			publish(changed ? SPAWN_SET : SPAWN_BLOCKED);
			return changed;
		}
		if (buttonId < TRAVEL_BUTTON_BASE || serverPlayer.containerMenu != this
				|| buttonId >= TRAVEL_BUTTON_BASE + (TRAVEL_REVISION_MASK + 1) * MAX_TRAVEL_CANDIDATES) {
			return false;
		}
		int code = buttonId - TRAVEL_BUTTON_BASE;
		int index = code % MAX_TRAVEL_CANDIDATES;
		int revision = (code / MAX_TRAVEL_CANDIDATES) & TRAVEL_REVISION_MASK;
		if (!stillValid(serverPlayer)) {
			publishTravel(TRAVEL_REFUSED, false);
			return false;
		}
		if (revision != travelRevisionValue || index >= travelTargets.size()) {
			publishTravel(TRAVEL_STALE, false);
			return false;
		}
		if (!RequestBudget.tryConsume(serverPlayer.getUUID(), serverPlayer.level().getGameTime(),
				RequestBudget.Channel.CAMP)) {
			publishTravel(TRAVEL_REFUSED, false);
			return false;
		}
		CampTravel.Result result = CampTravel.travel(serverPlayer, campId, travelTargets.get(index));
		int response = switch (result) {
			case SUCCESS -> TRAVEL_SUCCESS;
			case UNAVAILABLE -> TRAVEL_UNAVAILABLE;
			case BLOCKED -> TRAVEL_BLOCKED;
			case REFUSED -> TRAVEL_REFUSED;
		};
		publishTravel(response, result == CampTravel.Result.SUCCESS);
		return result == CampTravel.Result.SUCCESS;
	}

	private void publishTravel(int code, boolean close) {
		travelResponse.set(code);
		travelSerial.set(travelSerial.get() + 1);
		if (!close) {
			refreshState();
		}
		broadcastChanges();
		if (close && owner != null) {
			owner.closeContainer();
		}
	}

	public record Payload(int menuId, int facility, long session, long request, boolean free, long fee)
			implements CustomPacketPayload {
		/** Backward-compatible source constructor; a paid request built this way has fee 0 and is refused as stale. */
		public Payload(int menuId, int facility, long session, long request, boolean free) {
			this(menuId, facility, session, request, free, 0L);
		}

		public static final Type<Payload> TYPE = new Type<>(G2xmc.id("camp_buy_v1"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC =
				CustomPacketPayload.codec((payload, buffer) -> {
					buffer.writeVarInt(payload.menuId());
					buffer.writeVarInt(payload.facility());
					buffer.writeLong(payload.session());
					buffer.writeLong(payload.request());
					buffer.writeBoolean(payload.free());
					buffer.writeLong(payload.fee());
				}, buffer -> new Payload(buffer.readVarInt(), buffer.readVarInt(),
						buffer.readLong(), buffer.readLong(), buffer.readBoolean(), buffer.readLong()));

		public boolean valid() {
			return menuId > 0 && facility >= 0 && facility < FACILITY_COUNT
					&& session > 0 && request > 0 && fee >= 0L;
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}
}
