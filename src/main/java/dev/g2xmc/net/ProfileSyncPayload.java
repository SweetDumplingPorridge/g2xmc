package dev.g2xmc.net;

import java.util.List;

import dev.g2xmc.G2xmc;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server -> client mirror of the bits the HUD needs: active character and which
 * of its skills are unlocked. Attachments are not synced by themselves, so
 * without this the HUD would always show the default character.
 */
public record ProfileSyncPayload(String active, List<String> unlockedSkills) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ProfileSyncPayload> TYPE = new CustomPacketPayload.Type<>(
			G2xmc.id("profile_sync"));

	public static final StreamCodec<RegistryFriendlyByteBuf, ProfileSyncPayload> CODEC = CustomPacketPayload.codec(
			(payload, buffer) -> {
				buffer.writeUtf(payload.active());
				buffer.writeVarInt(payload.unlockedSkills().size());
				for (String id : payload.unlockedSkills()) {
					buffer.writeUtf(id);
				}
			},
			buffer -> {
				String active = buffer.readUtf();
				int size = buffer.readVarInt();
				List<String> ids = new java.util.ArrayList<>(size);
				for (int i = 0; i < size; i++) {
					ids.add(buffer.readUtf());
				}
				return new ProfileSyncPayload(active, ids);
			});

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
