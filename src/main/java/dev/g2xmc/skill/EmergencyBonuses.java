package dev.g2xmc.skill;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.CombatSession;
import dev.g2xmc.combat.Downed;
import dev.g2xmc.equipment.GearBonus;
import dev.g2xmc.equipment.GearChannelMath;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.talent.TalentModifiers;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.level.ServerPlayer;

/**
 * Server-authoritative shared bonuses for emergency treatment (D188).
 *
 * <p>One player-scoped cooldown and use counter serve every medical item,
 * whether used from the hand or the emergency slot. Healing is not applied
 * here: {@link #multiplier(ServerPlayer)} is applied once by the treatment
 * settlement, instant healing to the current heal and regeneration to this
 * use's total effect amount only.
 *
 * <p>Gear channel 25 already contains both affixes and suit bonuses through
 * {@link GearBonus}; channel 24 does the same. Talent 123 enters once through
 * its decoded {@code S15_bandge_Heal_gain%} effect, and talent 26 contributes
 * the relative 50/40 = 1.25 factor.
 */
public final class EmergencyBonuses {
	/** MC adaptation base cooldown, in ticks; 160 ticks is 8 seconds. */
	public static final int BASE_DELAY_TICKS = 160;
	/** Paid uses required before the next use is free (talent 15). */
	public static final int FREE_USES = 3;
	/** Fixed cooldown after a successful talent-87 downed self-rescue. */
	public static final int SELF_RESCUE_COOLDOWN_TICKS = 5 * 60 * 20;
	/** Relative factor adapting talent 26's 40% -> 50% bandage heal. */
	public static final double REFINED_BANDAGE_MULTIPLIER = 1.25;

	public static final String FREE_USE_TALENT = "special_015";
	public static final String REFINED_BANDAGE_TALENT = "special_026";
	public static final String SELF_RESCUE_TALENT = "special_087";

	public static final String HEAL_GAIN_KEY = "S15_bandge_Heal_gain%";
	public static final String COOLDOWN_GAIN_KEY = "S15_bandge_CD_gain";

	private static final long NO_COOLDOWN = 0L;

	/** Persistent per-player cooldown expiry and paid-use streak. */
	static record State(long readyAt, int paidUses) {
		static final State EMPTY = new State(NO_COOLDOWN, 0);

		static final Codec<State> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.LONG.optionalFieldOf("ready_at", NO_COOLDOWN).forGetter(State::readyAt),
				Codec.INT.optionalFieldOf("paid_uses", 0).forGetter(State::paidUses)
		).apply(instance, State::new));

		State {
			readyAt = Math.max(0L, readyAt);
			paidUses = Math.max(0, Math.min(FREE_USES, paidUses));
		}
	}

	private static final AttachmentType<State> ATTACHMENT = AttachmentRegistry
			.<State>builder()
			.persistent(State.CODEC)
			.copyOnDeath()
			.initializer(() -> State.EMPTY)
			.buildAndRegister(G2xmc.id("emergency_bonuses"));

	private EmergencyBonuses() {
	}

	/** Registers the persistent attachment before the registry freezes. */
	public static void init() {
		net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player, level, hand) -> {
			if (player instanceof ServerPlayer server && dev.g2xmc.player.EmergencySlot.eligible(player.getItemInHand(hand))
					&& (!mayUse(server) || dev.g2xmc.combat.EmergencyTreatment.busy(server)
							|| dev.g2xmc.combat.CombatEating.isEating(server))) {
				return net.minecraft.world.InteractionResult.FAIL;
			}
			return net.minecraft.world.InteractionResult.PASS;
		});
	}

	static State state(ServerPlayer player) {
		return player.getAttachedOrCreate(ATTACHMENT, () -> State.EMPTY);
	}

	/** Remaining shared medical cooldown in ticks; never negative. */
	public static int cooldown(ServerPlayer player) {
		if (player == null) {
			return 0;
		}
		long remaining = state(player).readyAt() - player.level().getGameTime();
		if (remaining <= 0L) {
			return 0;
		}
		return (int) Math.min(Integer.MAX_VALUE, remaining);
	}

	/**
	 * Only checks the shared cooldown and the downed self-rescue condition.
	 * Death, combat state and concurrent treatment sessions stay the caller's
	 * responsibility.
	 */
	public static boolean mayUse(ServerPlayer player) {
		if (player == null || cooldown(player) > 0) {
			return false;
		}
		if (Downed.isDowned(player)) {
			return hasTalent(player, SELF_RESCUE_TALENT);
		}
		return true;
	}

	/**
	 * Whether the next normal use is free after three paid uses (talent 15).
	 * Downed self-rescue always consumes a real item, so it is never free.
	 */
	public static boolean free(ServerPlayer player) {
		if (player == null || Downed.isDowned(player)) {
			return false;
		}
		if (!hasTalent(player, FREE_USE_TALENT)) {
			return false;
		}
		return state(player).paidUses() >= FREE_USES;
	}

	/**
	 * Records one successful treatment. The caller has already validated the
	 * request and applied the item effect. A downed completion uses the fixed
	 * five-minute cooldown, stands the player up, and always treats the item as
	 * consumed; the caller must pass {@code free=false} in that case.
	 */
	public static void complete(ServerPlayer player, boolean free) {
		if (player == null) {
			return;
		}
		boolean downed = Downed.isDowned(player);
		if (downed && !hasTalent(player, SELF_RESCUE_TALENT)) {
			return;
		}
		State current = state(player);
		int paidUses = nextPaidUses(player, current.paidUses(), free, downed);
		long now = player.level().getGameTime();
		long readyAt = now + (downed ? SELF_RESCUE_COOLDOWN_TICKS : delay(player));
		if (downed) {
			reviveFromDowned(player);
		}
		player.setAttached(ATTACHMENT, new State(readyAt, paidUses));
	}

	/** Total shared cooldown in ticks applied after a normal successful use. */
	public static int delay(ServerPlayer player) {
		if (player == null) {
			return BASE_DELAY_TICKS;
		}
		double gearSeconds = GearBonus.value(player, GearChannelMath.BANDAGE_COOLDOWN);
		double talentSeconds = TalentModifiers.effect(player, COOLDOWN_GAIN_KEY);
		return delayTicks(dev.g2xmc.config.ServerConfig.current().combat().eating().medicalCooldownTicks(), gearSeconds, talentSeconds);
	}

	/**
	 * Applies channel 24 raw seconds and talent 22 raw seconds to a base delay,
	 * with the total clamped at zero.
	 */
	static int delayTicks(int baseTicks, double gearSeconds, double talentSeconds) {
		if (baseTicks <= 0) {
			return 0;
		}
		int withGear = GearChannelMath.bandageCooldownTicks(
				baseTicks, finiteOrZero(gearSeconds));
		long withTalent = (long) withGear
				+ Math.round(finiteOrZero(talentSeconds) * 20.0);
		return (int) Math.max(0L, Math.min(Integer.MAX_VALUE, withTalent));
	}

	/**
	 * Healing multiplier for the whole medical category. Order: talent 123's
	 * decoded bandage-heal gain, talent 26's relative refinement, then gear
	 * channel 25 (affixes and suits) through the existing incoming-healing
	 * conversion. Each source is applied once.
	 */
	public static double multiplier(ServerPlayer player) {
		if (player == null) {
			return 1.0;
		}
		double talentGain = finiteOrZero(TalentModifiers.effect(player, HEAL_GAIN_KEY));
		double refined = hasTalent(player, REFINED_BANDAGE_TALENT)
				? REFINED_BANDAGE_MULTIPLIER
				: 1.0;
		double base = Math.max(0.0, 1.0 + talentGain) * refined;
		double gearRaw = GearBonus.value(player, GearChannelMath.HEALING_RECEIVED);
		return GearChannelMath.incomingHealing(base, finiteOrZero(gearRaw));
	}

	private static int nextPaidUses(ServerPlayer player, int current, boolean free,
			boolean downed) {
		if (!hasTalent(player, FREE_USE_TALENT)) {
			return 0;
		}
		if (!downed && free) {
			return 0;
		}
		return Math.min(FREE_USES, current + 1);
	}

	private static void reviveFromDowned(ServerPlayer player) {
		float before = player.getHealth();
		if (!Downed.revive(player, player)) {
			return;
		}
		float restored = Math.max(before, player.getHealth());
		if (restored > player.getHealth()) {
			player.setHealth(Math.min(player.getMaxHealth(), restored));
			CombatSession.acceptHealth(player);
		}
	}

	private static boolean hasTalent(ServerPlayer player, String id) {
		return Profiles.get(player).current().talentLevel(id) > 0;
	}

	private static double finiteOrZero(double value) {
		return Double.isFinite(value) ? value : 0.0;
	}
}
