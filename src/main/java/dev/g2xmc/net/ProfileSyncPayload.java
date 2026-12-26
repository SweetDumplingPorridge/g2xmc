package dev.g2xmc.net;

import java.util.LinkedHashMap;
import java.util.Map;

import dev.g2xmc.G2xmc;
import dev.g2xmc.data.GameplayData;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server -> client mirror of the read-only progression snapshot: active
 * character, free stat/skill points, six allocated stats, unlocked skills and
 * the optimistic version used by growth actions.
 */
public record ProfileSyncPayload(String active, int statePoints, int skillPoints,
		Map<String, Integer> stats, Map<String, Integer> unlockedSkills, long version)
		implements CustomPacketPayload {
	/** Upper bound on unlocked skill ids in one packet (SEC-04). */
	private static final int MAX_IDS = 64;
	/** Skill, stat and character ids are short slugs. */
	private static final int MAX_SKILL_ID_CHARS = 64;
	/** Six stats are defined today; leave room without allowing huge allocations. */
	private static final int MAX_STATS = 16;
	/** Ceiling for point counters read off the wire. */
	private static final int MAX_POINTS = 1_000_000;

	public static final CustomPacketPayload.Type<ProfileSyncPayload> TYPE = new CustomPacketPayload.Type<>(
			G2xmc.id("profile_sync"));

	public static final StreamCodec<RegistryFriendlyByteBuf, ProfileSyncPayload> CODEC = CustomPacketPayload.codec(
			(payload, buffer) -> {
				buffer.writeUtf(payload.active());
				buffer.writeVarInt(payload.statePoints());
				buffer.writeVarInt(payload.skillPoints());
				buffer.writeVarInt(payload.stats().size());
				for (Map.Entry<String, Integer> entry : payload.stats().entrySet()) {
					buffer.writeUtf(entry.getKey());
					buffer.writeVarInt(entry.getValue());
				}
				buffer.writeVarInt(payload.unlockedSkills().size());
				for (Map.Entry<String, Integer> entry : payload.unlockedSkills().entrySet()) {
					buffer.writeUtf(entry.getKey());
					buffer.writeVarInt(entry.getValue());
				}
				buffer.writeLong(payload.version());
			},
			buffer -> {
				// SEC-04: bounded string and bounded count. The character roster has
				// six entries; 64 leaves room without letting a peer size a list by
				// itself.
				String active = PacketBounds.string(buffer, MAX_SKILL_ID_CHARS, "active character");
				int statePoints = PacketBounds.count(buffer, MAX_POINTS, "state points");
				int skillPoints = PacketBounds.count(buffer, MAX_POINTS, "skill points");
				int statSize = PacketBounds.count(buffer, MAX_STATS, "stat");
				Map<String, Integer> stats = new LinkedHashMap<>(statSize);
				for (int i = 0; i < statSize; i++) {
					String id = PacketBounds.string(buffer, MAX_SKILL_ID_CHARS, "stat id");
					int value = PacketBounds.count(buffer, MAX_POINTS, "stat value");
					if (GameplayData.stat(id) == null || stats.put(id, value) != null) {
						throw new io.netty.handler.codec.DecoderException("Invalid stat " + id);
					}
				}
				int size = PacketBounds.count(buffer, MAX_IDS, "unlocked skill");
				Map<String, Integer> ids = new LinkedHashMap<>(size);
				for (int i = 0; i < size; i++) {
					String id = PacketBounds.string(buffer, MAX_SKILL_ID_CHARS, "skill id");
					int level = PacketBounds.count(buffer, dev.g2xmc.skill.SkillProgression.maxLevel(id), "skill level");
					if (level == 0 || ids.put(id, level) != null) {
						throw new io.netty.handler.codec.DecoderException("Invalid unlocked skill " + id);
					}
				}
				long version = buffer.readLong();
				return new ProfileSyncPayload(active, statePoints, skillPoints, stats, ids, version);
			});

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
