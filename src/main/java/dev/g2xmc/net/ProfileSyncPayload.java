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
	/** Upper bound on unlocked skill ids in one packet (SEC-04). */
	private static final int MAX_IDS = 64;
	/** Skill and character ids are short slugs. */
	private static final int MAX_SKILL_ID_CHARS = 64;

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
				// SEC-04: bounded string and bounded count. The character roster has
				// six entries; 64 leaves room without letting a peer size a list by
				// itself.
				String active = PacketBounds.string(buffer, MAX_SKILL_ID_CHARS, "active character");
				int size = PacketBounds.count(buffer, MAX_IDS, "unlocked skill");
				List<String> ids = new java.util.ArrayList<>(size);
				for (int i = 0; i < size; i++) {
					ids.add(PacketBounds.string(buffer, MAX_SKILL_ID_CHARS, "skill id"));
				}
				return new ProfileSyncPayload(active, ids);
			});

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
