package dev.g2xmc.skill;

import dev.g2xmc.combat.CombatState;
import dev.g2xmc.player.Profiles;
import net.minecraft.server.level.ServerPlayer;

/** Dispatch only the current character, and clear the outgoing kit before switching. */
public final class KitRuntime {
	private KitRuntime() {}

	public static void tick(ServerPlayer player) {
		if (!player.isAlive()) return;
		if (player.isSpectator()) {
			if (CombatState.isActive(player.getUUID())) clear(player);
			return;
		}
		dev.g2xmc.character.CharacterPassives.tick(player);
		SkillChannels.tick(player);
		switch (Profiles.get(player).active) {
			case "aya" -> AyaKit.tick(player);
			case "mmj" -> MmjKit.tick(player);
			case "nue" -> NueKit.tick(player);
			case "res" -> ResKit.tick(player);
			case "ten" -> TenKit.tick(player);
			case "yuk" -> YukKit.tick(player);
		}
	}

	public static boolean invulnerable(ServerPlayer player, net.minecraft.world.damagesource.DamageSource source) {
		return invulnerable(player) || (KitTools.is(player, "yuk") && YukKit.blocks(player, source));
	}

	public static boolean invulnerable(ServerPlayer player) {
		if (!CombatState.isActive(player.getUUID())) return false;
		return switch (Profiles.get(player).active) {
			case "aya" -> AyaKit.invulnerable(player);
			case "mmj" -> MmjKit.invulnerable(player);
			case "nue" -> NueKit.invulnerable(player);
			case "res" -> dev.g2xmc.combat.CombatResources.isStunned(player) || ResKit.invulnerable(player);
			case "ten" -> TenKit.invulnerable(player);
			case "yuk" -> YukKit.invulnerable(player);
			default -> false;
		};
	}

	public static boolean actionLocked(ServerPlayer player) {
		if (player == null || !CombatState.isActive(player.getUUID())) return false;
		return switch (Profiles.get(player).active) {
			case "aya" -> AyaKit.actionLocked(player);
			default -> false;
		};
	}

	public static void clear(ServerPlayer player) {
		dev.g2xmc.combat.CombatRoll.clearFreeStrike(player.getUUID());
		switch (Profiles.get(player).active) {
			case "aya" -> AyaKit.clear(player);
			case "mmj" -> MmjKit.clear(player);
			case "nue" -> NueKit.clear(player);
			case "res" -> ResKit.clear(player);
			case "ten" -> TenKit.clear(player);
			case "yuk" -> YukKit.clear(player);
		}
		SkillChannels.clear(player);
	}
}
