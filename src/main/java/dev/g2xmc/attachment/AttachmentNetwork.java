package dev.g2xmc.attachment;

import java.util.Locale;
import java.util.Objects;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.net.CombatSyncPayload;
import dev.g2xmc.net.RequestBudget;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Client -&gt; server install / remove intents for weapon attachments (S4-4b-1).
 *
 * <p>This is the network face of {@link AttachmentInstall}. It exists because the
 * S4-4a API takes {@code ItemStack} arguments, and a packet must never be trusted
 * with a stack: a client that could name the gun, the part or the component value
 * could mount a part it does not own, mount it on somebody else's gun, or write an
 * attachment id this build would otherwise refuse. The packets therefore carry
 * <b>positions only</b> — a weapon source (combat weapon slot or inventory), a
 * slot number in that source, the inventory slot the part sits in, and the target
 * {@link AttachmentSlot} — and the server resolves every {@code ItemStack} itself
 * from its own inventory and its own profile before calling
 * {@link AttachmentInstall}. Nothing a client sends is ever installed as sent.
 *
 * <h2>Refusal order (cheapest and least informative first)</h2>
 *
 * <ol>
 *   <li><b>Entry gate</b> — {@link #clientEntryAllowed}: the opt-in system
 *       property <em>and</em> the {@code commands/gamemaster} permission. There is
 *       no player-facing entry until the install UI, the acquisition route and the
 *       live test pass are decided, so a normal player's packet is refused before
 *       it costs a registry lookup, a budget token or a reply.</li>
 *   <li><b>Shape</b> — {@link InstallPayload#valid()}: an unknown weapon source, a
 *       slot outside the source, an attachment-slot ordinal this build does not
 *       model, or a gun slot equal to the part slot. Refused without spending a
 *       budget token, so a broken client cannot eat the operator's quota.</li>
 *   <li><b>Budget</b> — {@link RequestBudget.Channel#ATTACHMENT}: one shared
 *       token bucket per player, refilled every {@link RequestBudget#WINDOW_TICKS}
 *       ticks and cleared on disconnect / server stop by the existing hooks.</li>
 *   <li><b>The API itself</b> — {@link AttachmentInstall} re-checks the resolved
 *       stacks (is a gun, is a known part, fits that slot, slot free, room in the
 *       bag) and is the only place that mutates a stack.</li>
 * </ol>
 *
 * <h2>What the client gets back</h2>
 *
 * <p>One {@link Reply} per request that got past both the gate and the shape
 * check, delivered over the existing overlay channel
 * ({@link ServerPlayer#sendOverlayMessage}) — no new S2C payload, so no new
 * decode surface on the client and no UI in this slice (D93). {@code DENIED},
 * {@code THROTTLED} and {@code MALFORMED} are silent on purpose: answering them
 * would let a flooded or unprivileged client make the server emit packets, which
 * is exactly what the budget exists to prevent.
 *
 * <h2>What is deliberately not here</h2>
 *
 * <p>No screen, no keybind, no recipes/loot/shop, no ordinary-player route: the
 * only two entry points are this opt-in packet path and the debug-gated
 * {@code /g2 attachment} command from S4-4a. The client-side mirror of a mounted
 * part (HUD icon, tooltip line) is deferred with the UI; the gun's component is
 * still synced with the item stack itself wherever the stack travels.
 */
public final class AttachmentNetwork {
	/**
	 * Opt-in for the C2S entry, matching the {@code combatBackpack} pattern: off
	 * unless an operator sets it explicitly, so shipping this build does not open a
	 * player-facing install path by accident.
	 */
	public static final String ENTRY_PROPERTY = "g2xmc.attachments";

	private AttachmentNetwork() {
	}

	/** Registers both channels and their receivers (called from {@code G2xmc}). */
	public static void init() {
		AttachmentAccess.init();
		PayloadTypeRegistry.serverboundPlay().register(InstallPayload.TYPE, InstallPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(RemovePayload.TYPE, RemovePayload.CODEC);
		// Global receivers, not per-connection ones: an unregistered channel makes
		// Fabric drop the packet with a log line per packet, which a refused client
		// could turn into a log flood. The gate below is the single refusal point and
		// it runs before any state is read.
		ServerPlayNetworking.registerGlobalReceiver(InstallPayload.TYPE, (payload, context) ->
				context.server().execute(() -> requestInstall(context.player(), payload)));
		ServerPlayNetworking.registerGlobalReceiver(RemovePayload.TYPE, (payload, context) ->
				context.server().execute(() -> requestRemove(context.player(), payload)));
	}

	// ---- gate -------------------------------------------------------------

	/**
	 * True when this server has the C2S entry switched on at all. Fail-closed:
	 * only an explicit {@code true} counts, so a typo or a missing property means
	 * "off" rather than "on".
	 */
	public static boolean entryEnabled() {
		return "true".equalsIgnoreCase(System.getProperty(ENTRY_PROPERTY, "false"));
	}

	/**
	 * The gate the receiver applies first: opt-in flag <em>and</em> the
	 * {@code commands/gamemaster} permission, the same bar the debug commands use.
	 * The predicate runs on the server against the server's own permission set, so
	 * a modified client cannot talk past it.
	 */
	public static boolean clientEntryAllowed(ServerPlayer player) {
		return player != null && entryEnabled()
				&& player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
	}

	// ---- entry points -----------------------------------------------------

	/**
	 * The install intent as the receiver sees it: gate, then the work.
	 *
	 * @return what the server did or why it refused
	 */
	public static Reply requestInstall(ServerPlayer player, InstallPayload payload) {
		Objects.requireNonNull(payload, "payload");
		if (!clientEntryAllowed(player)) {
			return Reply.DENIED;
		}
		return applyInstall(player, payload);
	}

	/** The remove intent as the receiver sees it: gate, then the work. */
	public static Reply requestRemove(ServerPlayer player, RemovePayload payload) {
		Objects.requireNonNull(payload, "payload");
		if (!clientEntryAllowed(player)) {
			return Reply.DENIED;
		}
		return applyRemove(player, payload);
	}

	/**
	 * Shape, budget, resolve, install, reply — everything after the gate.
	 *
	 * <p>Package-private on purpose: a GameTest player is never an operator, so the
	 * suite drives this layer directly to prove the resolution and budget rules,
	 * and drives {@link #requestInstall} to prove the gate refuses. The single line
	 * that connects them is covered by reverse-verification (removing the gate makes
	 * the ordinary-player test install instead of refusing).
	 */
	static Reply applyInstall(ServerPlayer player, InstallPayload payload) {
		if (!payload.valid()) {
			return Reply.MALFORMED;
		}
		AttachmentSlot target = payload.targetSlot();
		if (target == null || !consumeBudget(player)) {
			// `targetSlot()` is guaranteed non-null by valid(); the null arm keeps the
			// compiler honest without a cast.
			return target == null ? Reply.MALFORMED : Reply.THROTTLED;
		}
		ItemStack gun = weaponAt(player, payload.weaponSource(), payload.weaponSlot());
		ItemStack part = player.getInventory().getItem(payload.partSlot());
		AttachmentInstall.Result result = AttachmentInstall.install(player, gun, part, target);
		return finish(player, payload.weaponSource(), payload.weaponSlot(), gun, result);
	}

	/** The remove half of {@link #applyInstall}. */
	static Reply applyRemove(ServerPlayer player, RemovePayload payload) {
		if (!payload.valid()) {
			return Reply.MALFORMED;
		}
		AttachmentSlot target = payload.targetSlot();
		if (target == null || !consumeBudget(player)) {
			return target == null ? Reply.MALFORMED : Reply.THROTTLED;
		}
		ItemStack gun = weaponAt(player, payload.weaponSource(), payload.weaponSlot());
		AttachmentInstall.Result result = AttachmentInstall.remove(player, gun, target);
		return finish(player, payload.weaponSource(), payload.weaponSlot(), gun, result);
	}

	private static boolean consumeBudget(ServerPlayer player) {
		return RequestBudget.tryConsume(player.getUUID(), player.level().getGameTime(),
				RequestBudget.Channel.ATTACHMENT);
	}

	// ---- server-side resolution -------------------------------------------

	/**
	 * The gun the client named, read from the server's own state: the combat weapon
	 * slot (the loadout lives in the player profile, not in the inventory) or a
	 * main-inventory slot (hotbar + 27). An empty or forged position resolves to
	 * {@link ItemStack#EMPTY}, which {@link AttachmentInstall} then refuses as
	 * {@link Reply#NOT_A_GUN}.
	 *
	 * <p>A loadout slot is <b>copied</b> on the way out. {@link WeaponLoadout} is an
	 * immutable record, so writing through the element it happens to hold would work
	 * only by accident of how the record was built; resolving a detached copy and
	 * committing it in {@link #finish} keeps the single write point explicit (and is
	 * what makes the write-back guarded by a test). An inventory stack is returned
	 * as-is because the container already owns the live instance.
	 */
	static ItemStack weaponAt(ServerPlayer player, int sourceCode, int slot) {
		WeaponSource source = WeaponSource.byCode(sourceCode);
		if (source == null) {
			return ItemStack.EMPTY;
		}
		return switch (source) {
			case LOADOUT -> Profiles.get(player).loadout.get(slot).copy();
			case INVENTORY -> player.getInventory().getItem(slot);
		};
	}

	/**
	 * Persists a change made on a resolved stack, then tells the client.
	 *
	 * <p>The loadout is immutable, so a combat weapon slot is written back
	 * explicitly (and the combat snapshot re-sent, because the client's HUD renders
	 * from it); an inventory stack was mutated in place, so the container sync is
	 * what makes the new component and the decremented part visible. Both happen
	 * only after {@link AttachmentInstall.Result#changed()}, so a refusal cannot
	 * produce a packet.
	 */
	private static Reply finish(ServerPlayer player, int sourceCode, int slot, ItemStack gun,
			AttachmentInstall.Result result) {
		Reply reply = Reply.of(result.outcome());
		if (reply.changed()) {
			if (WeaponSource.byCode(sourceCode) == WeaponSource.LOADOUT) {
				PlayerProfile profile = Profiles.get(player);
				profile.loadout = profile.loadout.with(slot, gun);
				// The HUD renders from the combat snapshot, so the client has to see
				// the new component; the write-back above is what makes it durable.
				CombatSyncPayload.send(player);
			}
			// The part always lives in the inventory: an install consumed one, a
			// remove put one back. Vanilla's own sync after /give and friends.
			player.containerMenu.broadcastChanges();
		}
		report(player, reply);
		return reply;
	}

	/** The one reply a client can observe; see the class comment for the silent cases. */
	private static void report(ServerPlayer player, Reply reply) {
		if (reply.reported()) {
			player.sendOverlayMessage(reply.message());
		}
	}

	// ---- vocabulary -------------------------------------------------------

	/**
	 * Where the client thinks the gun is.
	 *
	 * <p>Two sources because the mod keeps guns in two places on purpose: the
	 * combat loadout (fired without occupying a hand, D67) and the ordinary
	 * inventory. The wire carries the {@link #code() code}, and an unknown code is
	 * a malformed intent, not a fallback.
	 */
	public enum WeaponSource {
		/** One of the four combat weapon slots, held by the player profile. */
		LOADOUT(0, WeaponLoadout.SIZE),
		/** Hotbar or main inventory (armour and offhand are not addressable). */
		INVENTORY(1, Inventory.INVENTORY_SIZE);

		private final int code;
		private final int slotCount;

		WeaponSource(int code, int slotCount) {
			this.code = code;
			this.slotCount = slotCount;
		}

		/** The value written on the wire. */
		public int code() {
			return code;
		}

		/** How many slots this source has; the intent must name one of them. */
		public int slotCount() {
			return slotCount;
		}

		/** The source for a wire code, or {@code null} when this build does not know it. */
		public static WeaponSource byCode(int code) {
			for (WeaponSource source : values()) {
				if (source.code == code) {
					return source;
				}
			}
			return null;
		}
	}

	/**
	 * What the server did, in one bounded vocabulary.
	 *
	 * <p>The first two are the successes, the next three can only come from the
	 * network layer, and the rest mirror {@link AttachmentInstall.Outcome} one to
	 * one. Keeping them in one enum means the overlay text, the tests and the
	 * future screen all name the same thing, and a reprojected outcome is a compile
	 * error rather than a silent "failed".
	 */
	public enum Reply {
		INSTALLED,
		REMOVED,
		/** Gate closed: not opted in, or not an operator. */
		DENIED,
		/** Budget spent: dropped without a reply packet. */
		THROTTLED,
		/** Unknown source/slot/attachment ordinal, or gun slot == part slot. */
		MALFORMED,
		NOT_A_GUN,
		EMPTY_ATTACHMENT,
		UNKNOWN_ATTACHMENT,
		WRONG_SLOT,
		/**
		 * The resolved part carries components of its own (a name, enchantments,
		 * {@code custom_data}, …). Only the part's id is stored on the gun and
		 * unmounting rebuilds a default stack, so installing this one would hand it
		 * back altered; {@link AttachmentInstall} refuses it and keeps the stack as
		 * it is (D92 revision 1). Reported, because the player has to know why the
		 * part did not go on.
		 */
		MODIFIED_ATTACHMENT,
		SLOT_OCCUPIED,
		NO_ATTACHMENT,
		INVENTORY_FULL,
		INCOMPATIBLE_GUN;

		/** True for the two outcomes that mutated a stack. */
		public boolean changed() {
			return this == INSTALLED || this == REMOVED;
		}

		/** True for the outcomes a client may be told about; the silent three are false. */
		public boolean reported() {
			return this != DENIED && this != THROTTLED && this != MALFORMED;
		}

		/** The overlay text for this reply, shared by both languages. */
		public Component message() {
			return Component.translatable("g2xmc.attachment." + name().toLowerCase(Locale.ROOT));
		}

		/** The reply for an API outcome; exhaustive so a new outcome must be mapped. */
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

	/**
	 * {@code g2xmc:attachment_install_v1}: four small integers, nothing else.
	 *
	 * <p>There is no {@code ItemStack}, no attachment id and no component value on
	 * the wire, so this packet cannot describe an item the server does not already
	 * have. The break-down of the four fields is in {@link #valid()}; every one of
	 * them is re-checked against the server's own state before a stack is touched.
	 */
	public record InstallPayload(int weaponSource, int weaponSlot, int partSlot, int attachmentSlot)
			implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<InstallPayload> TYPE =
				new CustomPacketPayload.Type<>(G2xmc.id("attachment_install_v1"));

		/**
		 * Four raw bytes. Fixed size on purpose: no length prefix, no collection and
		 * no string means there is nothing for {@code PacketBounds} to bound — a
		 * hostile value can only be an out-of-range byte, which {@link #valid()}
		 * rejects before anything is read.
		 */
		public static final StreamCodec<RegistryFriendlyByteBuf, InstallPayload> CODEC =
				CustomPacketPayload.codec((payload, buffer) -> {
					buffer.writeByte(payload.weaponSource());
					buffer.writeByte(payload.weaponSlot());
					buffer.writeByte(payload.partSlot());
					buffer.writeByte(payload.attachmentSlot());
				}, buffer -> new InstallPayload(buffer.readUnsignedByte(), buffer.readUnsignedByte(),
						buffer.readUnsignedByte(), buffer.readUnsignedByte()));

		/**
		 * Cheap shape check, run before the budget token so a malformed intent costs
		 * nothing: a known weapon source, a weapon slot inside that source, a part
		 * slot inside the main inventory, a different slot than the gun's (a stack
		 * cannot be both), and an attachment slot this build models.
		 */
		public boolean valid() {
			WeaponSource source = WeaponSource.byCode(weaponSource);
			return source != null
					&& weaponSlot >= 0 && weaponSlot < source.slotCount()
					&& partSlot >= 0 && partSlot < Inventory.INVENTORY_SIZE
					&& !(source == WeaponSource.INVENTORY && partSlot == weaponSlot)
					&& targetSlot() != null;
		}

		/** The modelled slot the client asked for, or {@code null} for an unknown code. */
		public AttachmentSlot targetSlot() {
			return AttachmentSlot.byCode(attachmentSlot);
		}

		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** {@code g2xmc:attachment_remove_v1}: the gun position and the slot to clear. */
	public record RemovePayload(int weaponSource, int weaponSlot, int attachmentSlot)
			implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<RemovePayload> TYPE =
				new CustomPacketPayload.Type<>(G2xmc.id("attachment_remove_v1"));

		/** Three raw bytes; see {@link InstallPayload#CODEC}. */
		public static final StreamCodec<RegistryFriendlyByteBuf, RemovePayload> CODEC =
				CustomPacketPayload.codec((payload, buffer) -> {
					buffer.writeByte(payload.weaponSource());
					buffer.writeByte(payload.weaponSlot());
					buffer.writeByte(payload.attachmentSlot());
				}, buffer -> new RemovePayload(buffer.readUnsignedByte(), buffer.readUnsignedByte(),
						buffer.readUnsignedByte()));

		/** Same checks as {@link InstallPayload#valid()} without the part slot. */
		public boolean valid() {
			WeaponSource source = WeaponSource.byCode(weaponSource);
			return source != null
					&& weaponSlot >= 0 && weaponSlot < source.slotCount()
					&& targetSlot() != null;
		}

		/** The modelled slot the client asked for, or {@code null} for an unknown code. */
		public AttachmentSlot targetSlot() {
			return AttachmentSlot.byCode(attachmentSlot);
		}

		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}
}
