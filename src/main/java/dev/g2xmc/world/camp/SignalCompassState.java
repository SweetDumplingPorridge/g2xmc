package dev.g2xmc.world.camp;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Persistent per-player signal compass state: the one-time first-join gift marker
 * and whether the compass tracks activated terminals or explores unactivated ones.
 */
public record SignalCompassState(boolean granted, boolean exploring) {
	public static final SignalCompassState DEFAULT = new SignalCompassState(false, false);

	public static final Codec<SignalCompassState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.BOOL.optionalFieldOf("granted", false).forGetter(SignalCompassState::granted),
			Codec.BOOL.optionalFieldOf("exploring", false).forGetter(SignalCompassState::exploring)
	).apply(instance, SignalCompassState::new));

	public SignalCompassState withGranted(boolean value) {
		return new SignalCompassState(value, exploring);
	}

	public SignalCompassState toggled() {
		return new SignalCompassState(granted, !exploring);
	}
}
