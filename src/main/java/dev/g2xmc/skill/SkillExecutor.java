package dev.g2xmc.skill;

import java.util.Map;

import dev.g2xmc.character.Characters;
import dev.g2xmc.combat.ActionGate;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.net.SkillCooldownPayload;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class SkillExecutor {
	public static final String SPECIAL_FEAST_TALENT_ID = "special_003";

	private SkillExecutor() {
	}

	/**
	 * 1% of a skill's base cooldown, rounded to the nearest tick, default minimum 1.
	 * Pure arithmetic so the rounding and minimum can be unit-tested.
	 */
	public static int specialFeastCooldownReduction(int baseCooldownTicks) {
		if (baseCooldownTicks <= 0) {
			return 0;
		}
		long rounded = (baseCooldownTicks + 50L) / 100L;
		return (int) Math.max(dev.g2xmc.data.GameplayData.foodPolicy().minimumCooldownTicks(), rounded);
	}

	/**
	 * Remaining cooldown after one food reduction, capped at the remaining time
	 * and never below zero. An already-expired cooldown stays at zero.
	 */
	public static long specialFeastShortenedRemaining(long remainingTicks, int baseCooldownTicks) {
		if (remainingTicks <= 0) {
			return 0;
		}
		long reduction = specialFeastCooldownReduction(baseCooldownTicks);
		if (reduction <= 0) {
			return remainingTicks;
		}
		return Math.max(0L, remainingTicks - reduction);
	}

	public static void onSpecialFoodConsumed(ServerPlayer player) {
		var profile = Profiles.get(player);
		if (profile.current().talentLevel(SPECIAL_FEAST_TALENT_ID) <= 0) return;
		for (String id : Characters.of(profile.active).skills()) {
			reduce(player, id, specialFeastCooldownReduction(Skills.of(id).cooldownTicks()));
		}
	}

	public static void reduce(ServerPlayer player, String id, int ticks) {
		if (ticks <= 0 || remaining(player, id) <= 0) return;
		SkillTimers.reduce(player, id, ticks);
		sync(player, id);
	}

	public static boolean supports(String effect) {
		return switch (effect) {
			case "aya_active", "aya_ultimate" -> true;
			case "mmj_active", "mmj_ultimate" -> true;
			case "nue_active", "nue_ultimate" -> true;
			case "res_active", "res_ultimate" -> true;
			case "ten_active", "ten_ultimate" -> true;
			case "yuk_active", "yuk_ultimate" -> true;
			default -> false;
		};
	}

	public static void releaseBeam(ServerPlayer player) {
		if (YukKit.releaseLaser(player)) KitRuntime.syncView(player);
	}

	public static boolean cast(ServerPlayer player, String id) {
		if (!ActionGate.canActWhileNotStunned(player) || !CombatState.isActive(player.getUUID())
				|| dev.g2xmc.combat.EmergencyTreatment.busy(player) || dev.g2xmc.combat.CombatEating.isEating(player)
				|| !supports(id) || YukKit.restricted(player)) return false;
		var def = Skills.of(id);
		String character = Profiles.get(player).active;
		if (def == null || !character.equals(def.owner()) || !Characters.of(character).skills().contains(id)) {
			player.sendSystemMessage(Component.literal("当前角色无法使用该技能"));
			return false;
		}
		if (!SkillProgression.isUnlocked(player, id)) {
			String requirement = !Profiles.get(player).campVisited ? "首次访问营地后解锁主动技能"
					: "在前 3 层累计投入 " + SkillProgression.tierPoints(1) + " 点解锁必杀技";
			player.sendSystemMessage(Component.literal("技能未解锁：" + def.name() + "（" + requirement + "）"));
			return false;
		}
		boolean release = id.equals("mmj_active") && MmjKit.guarding(player);
		long left = remaining(player, id);
		if (left > 0 && !release) {
			player.sendSystemMessage(Component.literal("冷却中：" + CooldownClock.ofTicks(left).remainingSeconds() + "s"));
			return false;
		}
		boolean ultimate = id.endsWith("_ultimate");
		if ((id.equals("aya_active") || id.equals("res_active")) && !mayTravel(player.isPassenger(), player.isSleeping())) {
			return false;
		}
		boolean ok = switch (character) {
			case "aya" -> AyaKit.cast(player, ultimate);
			case "mmj" -> MmjKit.cast(player, ultimate);
			case "nue" -> NueKit.cast(player, ultimate);
			case "res" -> ResKit.cast(player, ultimate);
			case "ten" -> TenKit.cast(player, ultimate);
			case "yuk" -> YukKit.cast(player, ultimate);
			default -> false;
		};
		if (!ok) return false;
		KitRuntime.syncView(player);
		if (release) return true;
		SkillTimers.begin(player, id, SkillTimers.duration(player, id, def.cooldownTicks()));
		if (ultimate) {
			SkillChannels.onUltimate(player);
			// Aya opens the spell card at the end of her charge, not on the G key down.
			if (!"aya".equals(character)) dev.g2xmc.combat.WeaponSounds.Skill.ULTRA.play(player);
		}
		sync(player, id);
		return true;
	}

	public static Map<String, Integer> remainingCooldowns(ServerPlayer player) {
		return SkillTimers.remainingCooldowns(player);
	}

	private static void sync(ServerPlayer player, String id) {
		int ticks = CooldownClock.ofTicks(remaining(player, id)).remainingTicks();
		ServerPlayNetworking.send(player, new SkillCooldownPayload(id, ticks));
	}

	public static void syncCooldowns(ServerPlayer player) {
		for (String id : Characters.of(Profiles.get(player).active).skills()) sync(player, id);
	}

	public static long remaining(ServerPlayer player, String skillId) {
		return SkillTimers.remaining(player, skillId);
	}

	public static boolean mayTravel(boolean riding, boolean sleeping) {
		return !riding && !sleeping;
	}
}
