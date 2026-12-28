package dev.g2xmc.attachment;

import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.net.CombatSyncPayload;
import dev.g2xmc.net.RequestBudget;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Client -&gt; server install / remove intents for weapon attachments.
 *
 * <p>The intents carry the loadout slot, the gun instance id the client saw,
 * the inventory slot the part sits in and the target attachment slot. The
 * server re-resolves the gun from its own profile/armory state and refuses an
 * intent whose gun id is no longer referenced by that slot (stale request).
 */
public final class AttachmentNetwork {
	public static final String ENTRY_PROPERTY = "g2xmc.attachments";

	private AttachmentNetwork() {
	}

	/** Registers both channels and their receivers (called from {@code G2xmc}). */
	public static void init() {
		AttachmentAccess.init();
		PayloadTypeRegistry.serverboundPlay().register(InstallPayload.TYPE, InstallPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(RemovePayload.TYPE, RemovePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(
				AttachmentGunsPayload.TYPE, AttachmentGunsPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(InstallPayload.TYPE, (payload, context) ->
				context.server().execute(() -> requestInstall(context.player(), payload)));
		ServerPlayNetworking.registerGlobalReceiver(RemovePayload.TYPE, (payload, context) ->
				context.server().execute(() -> requestRemove(context.player(), payload)));
	}

	// ---- gate -------------------------------------------------------------

	/**
	 * True unless the server explicitly set {@link #ENTRY_PROPERTY} to
	 * {@code false}. Ordinary play is enabled by default.
	 */
	public static boolean entryEnabled() {
		return !"false".equalsIgnoreCase(System.getProperty(ENTRY_PROPERTY, "true"));
	}

	/**
	 * A connected player is allowed by default; the gate checks the server-side
	 * explicit opt-out only. All install/remove work is still validated below.
	 */
	public static boolean clientEntryAllowed(ServerPlayer player) {
		return player != null && entryEnabled();
	}


	// ---- entry points -----------------------------------------------------

	public static Reply requestInstall(ServerPlayer player, InstallPayload payload) {
		Objects.requireNonNull(payload, "payload");
		if (!AttachmentAccess.availableTo(player)) {
			return Reply.DENIED;
		}
		return applyInstall(player, payload);
	}

	public static Reply requestRemove(ServerPlayer player, RemovePayload payload) {
		Objects.requireNonNull(payload, "payload");
		if (!AttachmentAccess.availableTo(player)) {
			return Reply.DENIED;
		}
		return applyRemove(player, payload);
	}

	static Reply applyInstall(ServerPlayer player, InstallPayload payload) {
		if (!payload.valid()) {
			return Reply.MALFORMED;
		}
		AttachmentSlot target = payload.targetSlot();
		if (target == null || !consumeBudget(player)) {
			return target == null ? Reply.MALFORMED : Reply.THROTTLED;
		}
		GunState gun = resolveGun(player, payload.weaponSource(), payload.weaponSlot(), payload.gunId());
		ItemStack part = player.getInventory().getItem(payload.partSlot());
		AttachmentInstall.Result result = AttachmentInstall.install(player, gun, part, target);
		return finish(player, payload.weaponSlot(), gun, result);
	}

	static Reply applyRemove(ServerPlayer player, RemovePayload payload) {
		if (!payload.valid()) {
			return Reply.MALFORMED;
		}
		AttachmentSlot target = payload.targetSlot();
		if (target == null || !consumeBudget(player)) {
			return target == null ? Reply.MALFORMED : Reply.THROTTLED;
		}
		GunState gun = resolveGun(player, payload.weaponSource(), payload.weaponSlot(), payload.gunId());
		AttachmentInstall.Result result = AttachmentInstall.remove(player, gun, target);
		return finish(player, payload.weaponSlot(), gun, result);
	}

	/** Called only after the vault has validated its session and the offered stack. */
	public static Reply fitInVault(ServerPlayer player, GunState gun, int slot, boolean remove) {
		if (gun == null || dev.g2xmc.player.Profiles.get(player).loadout.onLoan(gun.id())) return Reply.DENIED;
		if (!AttachmentAccess.availableTo(player)) return Reply.DENIED;
		if (!consumeBudget(player)) return Reply.THROTTLED;
		var result = remove
				? AttachmentInstall.remove(player, gun, AttachmentSlot.byCode(slot))
				: AttachmentInstall.install(player, gun, player.getInventory().getItem(slot));
		return finish(player, gun.equippedSlot(), gun, result);
	}

	private static boolean consumeBudget(ServerPlayer player) {
		return RequestBudget.tryConsume(player.getUUID(), player.level().getGameTime(),
				RequestBudget.Channel.ATTACHMENT);
	}

	// ---- server-side resolution -------------------------------------------

	/**
	 * Resolves the gun the client named from the server's own loadout. The gun
	 * must still be the instance referenced by {@code slot}; otherwise the request
	 * is stale or forged and resolves to {@link GunState#EMPTY}.
	 */
	static GunState resolveGun(ServerPlayer player, int sourceCode, int slot, UUID gunId) {
		WeaponSource source = WeaponSource.byCode(sourceCode);
		if (source != WeaponSource.LOADOUT || gunId == null
				|| slot < 0 || slot >= source.slotCount()) {
			return GunState.EMPTY;
		}
		WeaponLoadout loadout = Profiles.get(player).loadout;
		if (loadout.slotOf(gunId) != slot) {
			return GunState.EMPTY;
		}
		GunState gun = loadout.get(slot);
		if (gun == null || gun.isEmpty() || !gunId.equals(gun.id())) {
			return GunState.EMPTY;
		}
		return gun;
	}

	private static Reply finish(ServerPlayer player, int slot, GunState gun,
			AttachmentInstall.Result result) {
		Reply reply = Reply.of(result.outcome());
		if (reply.changed()) {
			CombatSyncPayload.send(player);
			AttachmentGunsPayload.send(player);
			player.containerMenu.broadcastChanges();
		}
		report(player, reply);
		return reply;
	}

	private static void report(ServerPlayer player, Reply reply) {
		if (reply.reported()) {
			player.sendOverlayMessage(reply.message());
		}
	}

	// ---- vocabulary -------------------------------------------------------

	public enum WeaponSource {
		/** One of the carried gun slots, held by the player profile. */
		LOADOUT(0, AttachmentGunsPayload.SLOT_COUNT);

		private final int code;
		private final int slotCount;

		WeaponSource(int code, int slotCount) {
			this.code = code;
			this.slotCount = slotCount;
		}

		public int code() {
			return code;
		}

		public int slotCount() {
			return slotCount;
		}

		public static WeaponSource byCode(int code) {
			for (WeaponSource source : values()) {
				if (source.code == code) {
					return source;
				}
			}
			return null;
		}
	}

	public enum Reply {
		INSTALLED,
		REMOVED,
		DENIED,
		THROTTLED,
		MALFORMED,
		NOT_A_GUN,
		EMPTY_ATTACHMENT,
		UNKNOWN_ATTACHMENT,
		WRONG_SLOT,
		/** Legacy vocabulary; component-bearing parts are now stored intact. */
		MODIFIED_ATTACHMENT,
		SLOT_OCCUPIED,
		NO_ATTACHMENT,
		INVENTORY_FULL,
		INCOMPATIBLE_GUN;

		public boolean changed() {
			return this == INSTALLED || this == REMOVED;
		}

		public boolean reported() {
			return this != DENIED && this != THROTTLED && this != MALFORMED;
		}

		public String messageKey() {
			return "g2xmc.attachment." + name().toLowerCase(Locale.ROOT);
		}

		public Component message() {
			return Component.translatable(messageKey());
		}

		static Reply of(AttachmentInstall.Outcome outcome) {
			return switch (outcome) {
				case INSTALLED -> INSTALLED;
				case REMOVED -> REMOVED;
				case NOT_A_GUN -> NOT_A_GUN;
				case EMPTY_ATTACHMENT -> EMPTY_ATTACHMENT;
				case UNKNOWN_ATTACHMENT -> UNKNOWN_ATTACHMENT;
				case WRONG_SLOT -> WRONG_SLOT;
				case MODIFIED_ATTACHMENT -> MODIFIED_ATTACHMENT;
				case SLOT_OCCUPIED -> SLOT_OCCUPIED;
				case NO_ATTACHMENT -> NO_ATTACHMENT;
				case INVENTORY_FULL -> INVENTORY_FULL;
				case INCOMPATIBLE_GUN -> INCOMPATIBLE_GUN;
			};
		}
	}

	// ---- payloads ---------------------------------------------------------

	public record InstallPayload(int weaponSource, int weaponSlot, UUID gunId, int partSlot,
			int attachmentSlot) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<InstallPayload> TYPE =
				new CustomPacketPayload.Type<>(G2xmc.id("attachment_install_v1"));

		public static final StreamCodec<RegistryFriendlyByteBuf, InstallPayload> CODEC =
				CustomPacketPayload.codec((payload, buffer) -> {
					buffer.writeByte(payload.weaponSource());
					buffer.writeByte(payload.weaponSlot());
					writeUuid(buffer, payload.gunId());
					buffer.writeByte(payload.partSlot());
					buffer.writeByte(payload.attachmentSlot());
				}, buffer -> new InstallPayload(buffer.readUnsignedByte(), buffer.readUnsignedByte(),
						readUuid(buffer), buffer.readUnsignedByte(), buffer.readUnsignedByte()));

		public boolean valid() {
			WeaponSource source = WeaponSource.byCode(weaponSource);
			return source != null
					&& weaponSlot >= 0 && weaponSlot < source.slotCount()
					&& validId(gunId)
					&& partSlot >= 0 && partSlot < Inventory.INVENTORY_SIZE
					&& targetSlot() != null;
		}

		public AttachmentSlot targetSlot() {
			return AttachmentSlot.byCode(attachmentSlot);
		}

		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record RemovePayload(int weaponSource, int weaponSlot, UUID gunId, int attachmentSlot)
			implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<RemovePayload> TYPE =
				new CustomPacketPayload.Type<>(G2xmc.id("attachment_remove_v1"));

		public static final StreamCodec<RegistryFriendlyByteBuf, RemovePayload> CODEC =
				CustomPacketPayload.codec((payload, buffer) -> {
					buffer.writeByte(payload.weaponSource());
					buffer.writeByte(payload.weaponSlot());
					writeUuid(buffer, payload.gunId());
					buffer.writeByte(payload.attachmentSlot());
				}, buffer -> new RemovePayload(buffer.readUnsignedByte(), buffer.readUnsignedByte(),
						readUuid(buffer), buffer.readUnsignedByte()));

		public boolean valid() {
			WeaponSource source = WeaponSource.byCode(weaponSource);
			return source != null
					&& weaponSlot >= 0 && weaponSlot < source.slotCount()
					&& validId(gunId)
					&& targetSlot() != null;
		}

		public AttachmentSlot targetSlot() {
			return AttachmentSlot.byCode(attachmentSlot);
		}

		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	private static boolean validId(UUID id) {
		return id != null && (id.getMostSignificantBits() != 0L || id.getLeastSignificantBits() != 0L);
	}

	private static void writeUuid(RegistryFriendlyByteBuf buffer, UUID id) {
		if (id == null) {
			buffer.writeLong(0L);
			buffer.writeLong(0L);
			return;
		}
		buffer.writeLong(id.getMostSignificantBits());
		buffer.writeLong(id.getLeastSignificantBits());
	}

	private static UUID readUuid(RegistryFriendlyByteBuf buffer) {
		return new UUID(buffer.readLong(), buffer.readLong());
	}
}
