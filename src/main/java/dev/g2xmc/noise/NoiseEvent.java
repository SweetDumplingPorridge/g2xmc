package dev.g2xmc.noise;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import dev.g2xmc.equipment.GearAwareness;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * One noise the game produced, <b>before</b> any model has been applied.
 *
 * <p>This is the input of the noise framework (S5, {@code DECISIONS D94}) and the
 * only thing a call site builds: the shot, the reload and the explosion do not
 * compute a radius and do not know what a radius is. They state four facts —
 * what kind of noise, where, who caused it, and how loud they consider it — and
 * {@link NoiseBus} hands the event to the installed {@link NoiseModel} to resolve
 * the final loudness and radius. Swapping the model therefore changes every
 * emitter at once, and a test can assert the facts (kind, base value, source)
 * separately from the result.
 *
 * <p><b>Base loudness and multiplier stay apart.</b> {@link #baseLoudness()} is
 * what the emitter asked for, {@link #multiplier()} is the combined attachment and worn gear
 * factor (exactly {@code 1.0} when there is none). Keeping them separate is what
 * lets S4's suppressor be visible to the model — and to the debug readout —
 * instead of being pre-multiplied into the loudness at the call site, which
 * would make "the suppressor did something" unassertable and would silently
 * delete the event if a future attachment multiplied by zero.
 *
 * <p><b>Illegal values are refused, not clamped.</b> Every field is validated in
 * the canonical constructor, so a bad call site fails at the emitter (a
 * programmer error) rather than quietly producing a zero-radius event that
 * nobody can explain. The one defence that must not be author-side is the radius
 * ceiling: a legal but absurd loudness is bounded by the model, not by the
 * caller — see {@link WeightedNoiseModel#MAX_RADIUS}.
 *
 * @param kind         what produced the noise
 * @param position     where it happened, in the level's coordinates
 * @param dimension    the level it happened in, as an id, so one snapshot can
 *                     describe any dimension without holding a level
 * @param source       the player or entity that caused it; empty for ambient noise
 * @param baseLoudness the emitter's own loudness, {@code >= 0}, before any model
 * @param multiplier   factor on the loudness from attachments and gear, in
 *                     {@code (0, 1]}; exactly {@code 1.0} without one
 */
public record NoiseEvent(NoiseKind kind, Vec3 position, Identifier dimension, Optional<UUID> source,
		double baseLoudness, double multiplier) {
	/**
	 * Loudness a real explosion is authored at, before any model.
	 *
	 * <p>An authored anchor, like the S4 attachment numbers: the decoded original
	 * tables carry no noise column. {@code 1.0} with the model's explosion weight
	 * puts a 20-block radius on the map, i.e. farther than any unsuppressed shot
	 * (11.2 blocks) but short enough that a blast does not reach across the whole
	 * patrol region. Shared by both explosion emitters so the two cannot drift.
	 */
	public static final double EXPLOSION_BASE_LOUDNESS = 1.0;

	/** A factor may quieten a noise or leave it alone, never amplify it (D89). */
	public static final double MAX_MULTIPLIER = 1.0;

	public NoiseEvent {
		Objects.requireNonNull(kind, "a noise event needs a kind");
		Objects.requireNonNull(position, "a noise event needs a position");
		Objects.requireNonNull(dimension, "a noise event needs a dimension");
		Objects.requireNonNull(source, "source is empty, not null, when nothing caused the noise");
		if (!isFinite(position)) {
			throw new IllegalArgumentException("noise position must be finite, was " + position);
		}
		if (!Double.isFinite(baseLoudness) || baseLoudness < 0.0) {
			throw new IllegalArgumentException("noise base loudness must be finite and >= 0, was "
					+ baseLoudness);
		}
		if (!(multiplier > 0.0 && multiplier <= MAX_MULTIPLIER)) {
			throw new IllegalArgumentException("noise multiplier must be in (0, " + MAX_MULTIPLIER
					+ "], was " + multiplier + ": a factor of 0 would delete the event instead of"
					+ " quietening it, and one above 1 would let an attachment amplify a noise");
		}
	}

	/**
	 * The canonical builder: the only place a level is turned into an event.
	 *
	 * @param source who caused the noise; {@link Optional#empty()} for ambient noise
	 */
	public static NoiseEvent of(ServerLevel level, NoiseKind kind, Vec3 position, Optional<UUID> source,
			double baseLoudness, double multiplier) {
		Objects.requireNonNull(level, "a noise event needs the level it happened in");
		return new NoiseEvent(kind, position, level.dimension().identifier(), source, baseLoudness, multiplier);
	}

	/** An event caused by a player, scaled by that player's attachment and equipped gear. */
	public static NoiseEvent ofPlayer(Player player, NoiseKind kind, double baseLoudness, double multiplier) {
		Objects.requireNonNull(player, "a player noise event needs its player");
		return new NoiseEvent(kind, player.position(), player.level().dimension().identifier(),
				Optional.of(player.getUUID()), baseLoudness,
				GearAwareness.noiseMultiplier(player, kind, multiplier));
	}

	/** An event caused by a player with no attachment factor (the S5 baseline). */
	public static NoiseEvent ofPlayer(Player player, NoiseKind kind, double baseLoudness) {
		return ofPlayer(player, kind, baseLoudness, MAX_MULTIPLIER);
	}

	/** The same event with a different attachment factor; used by emitters that resolve it late. */
	public NoiseEvent withMultiplier(double factor) {
		return new NoiseEvent(kind, position, dimension, source, baseLoudness, factor);
	}

	private static boolean isFinite(Vec3 position) {
		return Double.isFinite(position.x) && Double.isFinite(position.y) && Double.isFinite(position.z);
	}
}
