package dev.g2xmc.attachment;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.net.PacketBounds;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Read-only S2C snapshot of the attachment state of equipped gun slots.
 * Carries the gun instance id so an outdated screen request can be refused.
 */
public record AttachmentGunsPayload(List<Slot> slots) implements CustomPacketPayload {
	public static final int SLOT_COUNT = WeaponLoadout.SIDEARM + 1;
	public static final int MAX_MODEL_CHARS = 64;

	public static final Type<AttachmentGunsPayload> TYPE =
			new Type<>(G2xmc.id("attachment_guns_v1"));

	public record Slot(UUID id, String model, WeaponAttachments attachments) {
		public static final Slot EMPTY = new Slot(null, "", WeaponAttachments.EMPTY);

		public Slot {
			if (id == null) {
				model = "";
				attachments = WeaponAttachments.EMPTY;
			} else {
				if (model == null || model.isBlank() || model.length() > MAX_MODEL_CHARS) {
					throw new IllegalArgumentException("weapon model must be 1.." + MAX_MODEL_CHARS + " chars");
				}
				if (attachments == null) {
					throw new IllegalArgumentException("weapon attachments must not be null");
				}
			}
		}

		public boolean present() {
			return id != null;
		}
	}

	public AttachmentGunsPayload {
		if (slots == null || slots.size() != SLOT_COUNT) {
			throw new IllegalArgumentException("Expected exactly " + SLOT_COUNT + " gun slots");
		}
		slots = List.copyOf(slots);
	}

	public static final StreamCodec<RegistryFriendlyByteBuf, AttachmentGunsPayload> CODEC =
			CustomPacketPayload.codec((payload, buffer) -> {
				for (Slot slot : payload.slots()) {
					buffer.writeBoolean(slot.present());
					if (slot.present()) {
						buffer.writeLong(slot.id().getMostSignificantBits());
						buffer.writeLong(slot.id().getLeastSignificantBits());
						buffer.writeUtf(slot.model(), MAX_MODEL_CHARS);
						WeaponAttachments.STREAM_CODEC.encode(buffer, slot.attachments());
					}
				}
			}, buffer -> {
				List<Slot> slots = new ArrayList<>(SLOT_COUNT);
				for (int i = 0; i < SLOT_COUNT; i++) {
					if (!buffer.readBoolean()) {
						slots.add(Slot.EMPTY);
						continue;
					}
					UUID id = new UUID(buffer.readLong(), buffer.readLong());
					String model = PacketBounds.string(buffer, MAX_MODEL_CHARS, "weapon model");
					WeaponAttachments attachments = WeaponAttachments.STREAM_CODEC.decode(buffer);
					slots.add(new Slot(id, model, attachments));
				}
				return new AttachmentGunsPayload(slots);
			});

	public static AttachmentGunsPayload of(ServerPlayer player) {
		WeaponLoadout loadout = Profiles.get(player).loadout;
		List<Slot> slots = new ArrayList<>(SLOT_COUNT);
		for (int i = 0; i < SLOT_COUNT; i++) {
			GunState gun = loadout.get(i);
			if (gun == null || gun.isEmpty() || gun.id() == null) {
				slots.add(Slot.EMPTY);
			} else {
				slots.add(new Slot(gun.id(), gun.model(), WeaponAttachments.of(gun)));
			}
		}
		return new AttachmentGunsPayload(slots);
	}

	public static void send(ServerPlayer player) {
		if (player == null || !ServerPlayNetworking.canSend(player, TYPE)) {
			return;
		}
		ServerPlayNetworking.send(player, of(player));
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
