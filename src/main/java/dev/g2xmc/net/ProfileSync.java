package dev.g2xmc.net;

import java.util.List;

import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.skill.Skills;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/** Pushes the client-visible slice of the profile. */
public final class ProfileSync {
	private ProfileSync() {
	}

	public static void send(ServerPlayer player) {
		PlayerProfile profile = Profiles.get(player);
		List<String> unlocked = Skills.all().keySet().stream()
				.filter(id -> profile.current().skillLevel(id) > 0)
				.toList();
		ServerPlayNetworking.send(player, new ProfileSyncPayload(profile.active, unlocked));
	}
}
