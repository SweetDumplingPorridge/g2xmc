package dev.g2xmc.net;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

import dev.g2xmc.character.Characters;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.skill.SkillProgression;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/** Pushes the client-visible slice of the profile. */
public final class ProfileSync {
	private static final long FNV_OFFSET = 0xcbf29ce484222325L;
	private static final long FNV_PRIME = 0x100000001b3L;

	private ProfileSync() {
	}

	public static void send(ServerPlayer player) {
		PlayerProfile profile = Profiles.get(player);
		CharacterState state = profile.current();
		Map<String, Integer> stats = new LinkedHashMap<>();
		for (String id : GameplayData.stats().keySet()) {
			stats.put(id, state.stat(id));
		}
		Map<String, Integer> unlocked = new LinkedHashMap<>();
		for (String id : Characters.of(profile.active).skills()) {
			int level = SkillProgression.level(player, id);
			if (level > 0) {
				unlocked.put(id, level);
			}
		}
		ServerPlayNetworking.send(player, new ProfileSyncPayload(profile.active, state.statePoints,
				state.skillPoints, Map.copyOf(stats), Map.copyOf(unlocked), version(player)));
	}

	/**
	 * Stable fingerprint of the progression state used for optimistic checks.
	 *
	 * <p>Includes the active character, every character's level, points, stats,
	 * skills, talents and payment ledger, plus ascension. Map entries are sorted so
	 * the same state always hashes to the same value across JVM runs.
	 */
	public static long version(ServerPlayer player) {
		return version(Profiles.get(player));
	}

	static long version(PlayerProfile profile) {
		long hash = FNV_OFFSET;
		hash = hashString(hash, profile.active);
		hash = hashLong(hash, profile.ascension);
		for (String id : new TreeMap<>(profile.characters).keySet()) {
			CharacterState state = profile.characters.get(id);
			hash = hashString(hash, id);
			hash = hashLong(hash, state.level);
			hash = hashLong(hash, Double.doubleToLongBits(state.exp));
			hash = hashLong(hash, state.skillPoints);
			hash = hashLong(hash, state.statePoints);
			hash = hashMap(hash, state.stats);
			hash = hashMap(hash, state.skills);
			hash = hashMap(hash, state.talents);
			hash = hashMap(hash, state.paid);
		}
		return hash;
	}

	private static long hashMap(long hash, Map<String, Integer> values) {
		Map<String, Integer> sorted = new TreeMap<>(values);
		hash = hashLong(hash, sorted.size());
		for (Map.Entry<String, Integer> entry : sorted.entrySet()) {
			hash = hashString(hash, entry.getKey());
			hash = hashLong(hash, entry.getValue() == null ? 0 : entry.getValue());
		}
		return hash;
	}

	private static long hashString(long hash, String value) {
		hash = hashLong(hash, value.length());
		for (int i = 0; i < value.length(); i++) {
			hash = (hash ^ value.charAt(i)) * FNV_PRIME;
		}
		return hash;
	}

	private static long hashLong(long hash, long value) {
		for (int i = 0; i < 8; i++) {
			hash = (hash ^ (value & 0xff)) * FNV_PRIME;
			value >>>= 8;
		}
		return hash;
	}
}
