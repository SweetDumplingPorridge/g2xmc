package dev.g2xmc.net;

import java.util.Map;

import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.skill.SkillProgression;
import dev.g2xmc.character.Characters;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/** Pushes the client-visible slice of the profile. */
public final class ProfileSync {
	private ProfileSync() {
	}

	public static void send(ServerPlayer player) {
		PlayerProfile profile = Profiles.get(player);
		Map<String, Integer> unlocked = new java.util.LinkedHashMap<>();
		for (String id : Characters.of(profile.active).skills()) {
			int level = SkillProgression.level(player, id);
			if (level > 0) {
				unlocked.put(id, level);
			}
		}
		ServerPlayNetworking.send(player, new ProfileSyncPayload(profile.active, unlocked));
	}
}
