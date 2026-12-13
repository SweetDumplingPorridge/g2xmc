package dev.g2xmc.noise;

import java.util.Objects;

/**
 * The read-only result of resolving one {@link NoiseEvent} against a
 * {@link NoiseModel}: the event as emitted, plus the loudness and radius the
 * model produced.
 *
 * <p>This is what the consumers read. {@code /g2 noise} prints it, the AI
 * targeting in {@link NoiseBus} loops over the mobs inside {@link #radius()}, and
 * a test asserts on it instead of on a bare number — which is why an event and
 * its result travel together: "the radius went down" says nothing unless the
 * kind, the base loudness and the source it went down for are in the same value.
 *
 * @param event    the event as the emitter produced it, untouched
 * @param loudness the model's final loudness
 * @param radius   the model's final radius, in blocks
 */
public record NoiseSnapshot(NoiseEvent event, double loudness, double radius) {
	public NoiseSnapshot {
		Objects.requireNonNull(event, "a snapshot needs the event it resolved");
		if (!Double.isFinite(loudness) || loudness < 0.0) {
			throw new IllegalArgumentException("a noise model produced loudness " + loudness
					+ "; a model must return a finite, non-negative number (see NoiseModel)");
		}
		if (!Double.isFinite(radius) || radius < 0.0) {
			throw new IllegalArgumentException("a noise model produced radius " + radius
					+ "; a model must return a finite, non-negative number (see NoiseModel)");
		}
	}

	/** Shorthand for {@code event().kind()}: the field consumers switch on. */
	public NoiseKind kind() {
		return event.kind();
	}
}
