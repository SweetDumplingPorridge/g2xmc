package dev.g2xmc.net;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import dev.g2xmc.G2xmc;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.TalentDefinition;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Server -> client mirror of the talent tree: available points plus the level of
 * every node the client is allowed to see.
 *
 * <p>Only spent levels are sent (the catalogue itself is loaded on both sides),
 * so the payload stays small as the tree grows. The client renders and greys out
 * from this snapshot; every click is re-validated server-side.
 */
public record TalentSyncPayload(int points, List<Entry> levels) implements CustomPacketPayload {
	public record Entry(String id, int level) {
	}

	public static final CustomPacketPayload.Type<TalentSyncPayload> TYPE = new CustomPacketPayload.Type<>(
			G2xmc.id("talent_sync"));

	public static final StreamCodec<RegistryFriendlyByteBuf, TalentSyncPayload> CODEC = CustomPacketPayload.codec(
			(payload, buffer) -> {
				buffer.writeVarInt(payload.points());
				buffer.writeVarInt(payload.levels().size());
				for (Entry entry : payload.levels()) {
					buffer.writeUtf(entry.id());
					buffer.writeVarInt(entry.level());
				}
			},
			buffer -> {
				int points = buffer.readVarInt();
				int size = buffer.readVarInt();
				List<Entry> levels = new ArrayList<>(size);
				for (int i = 0; i < size; i++) {
					levels.add(new Entry(buffer.readUtf(), buffer.readVarInt()));
				}
				return new TalentSyncPayload(points, levels);
			});

	public static TalentSyncPayload of(ServerPlayer player) {
		PlayerProfile profile = Profiles.get(player);
		CharacterState state = profile.current();
		List<Entry> levels = new ArrayList<>();
		for (Map.Entry<String, Integer> entry : state.talents.entrySet()) {
			Integer level = entry.getValue();
			if (level == null || level <= 0 || GameplayData.talent(entry.getKey()) == null) {
				continue;
			}
			levels.add(new Entry(entry.getKey(), level));
		}
		return new TalentSyncPayload(state.skillPoints, levels);
	}

	public static void send(ServerPlayer player) {
		ServerPlayNetworking.send(player, of(player));
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
