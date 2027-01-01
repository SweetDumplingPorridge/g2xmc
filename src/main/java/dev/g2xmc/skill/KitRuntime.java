package dev.g2xmc.skill;

import dev.g2xmc.combat.CombatState;
import dev.g2xmc.net.MotionCuePayload;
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
		syncView(player);
	}

	// Read the actual ability phases so releasing a guard, a windup interruption or
	// an extended ultimate changes the view on the same tick as the gameplay state.
	static String scene(ServerPlayer player) {
		if (!CombatState.isActive(player.getUUID()) || !player.isAlive() || player.isSpectator()) {
			return MotionCuePayload.CAST_END;
		}
		String character = Profiles.get(player).active;
		if (MmjKit.charging(player)) return MotionCuePayload.CLEAVE;
		if ("mmj".equals(character) && MmjKit.guarding(player)) return MotionCuePayload.GUARD;
		if ("aya".equals(character) && AyaKit.spinning(player)) return MotionCuePayload.WIND;
		if ("aya".equals(character) && AyaKit.photographing(player)) return MotionCuePayload.PHOTO_POSE;
		if ("ten".equals(character) && TenKit.intro(player)) return MotionCuePayload.TEN_INTRO;
		if ("ten".equals(character) && TenKit.openSky(player)) return MotionCuePayload.TEN_SWEEP;
		if ("ten".equals(character) && TenKit.finishing(player)) return MotionCuePayload.TEN_FINISH;
		if ("ten".equals(character) && TenKit.ultimateActive(player)) return MotionCuePayload.TEN_BOOST;
		if ("yuk".equals(character)) {
			if (YukKit.shooting(player)) return MotionCuePayload.EXO;
			if (YukKit.charging(player)) return MotionCuePayload.CHARGE;
			if (YukKit.laser(player)) return MotionCuePayload.BEAM;
			if (YukKit.rooted(player)) return MotionCuePayload.RECOVER;
		}
		if ("res".equals(character) && ResKit.showingCast(player)) {
			return ResKit.rocketPose(player) ? MotionCuePayload.RES_ROCKET : MotionCuePayload.RES_ESCAPE;
		}
		boolean showing = switch (character) {
			case "aya" -> AyaKit.showingSkill(player);
			case "mmj" -> MmjKit.invulnerable(player);
			case "nue" -> NueKit.hidden(player) || NueKit.abyssActive(player);
			default -> false;
		};
		return showing ? MotionCuePayload.CAST : MotionCuePayload.CAST_END;
	}

	static void syncView(ServerPlayer player) {
		String scene = scene(player);
		int duration = switch (scene) {
			case MotionCuePayload.CLEAVE -> MmjKit.duration(player);
			case MotionCuePayload.RES_ESCAPE -> ResKit.castDuration(false);
			case MotionCuePayload.RES_ROCKET -> ResKit.castDuration(true);
			case MotionCuePayload.TEN_INTRO -> TenKit.introTicks();
			case MotionCuePayload.TEN_FINISH -> TenKit.finishTicks();
			case MotionCuePayload.TEN_BOOST -> Math.clamp(TenKit.ultimateRemainingTicks(player), 1, 72000);
			case MotionCuePayload.EXO -> YukKit.remainingTicks(player);
			case MotionCuePayload.CHARGE -> YukKit.phaseTicks(true);
			case MotionCuePayload.RECOVER -> YukKit.phaseTicks(false);
			default -> 0;
		};
		MotionCuePayload.skill(player, scene, duration, MotionCuePayload.WIND.equals(scene) ? AyaKit.dashYaw(player) : 0);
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
			case "yuk" -> YukKit.rooted(player);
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
		MotionCuePayload.skill(player, MotionCuePayload.CAST_END, 0, 0);
	}
}
