package dev.g2xmc.world.camp;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** The timer belongs to the player, not to the character, mode, dimension or world day. */
public record SignalCompassState(Mode mode, long readyAt) {
	public enum Mode {
		UNEXPLORED("未激活营地"), ACTIVE("已激活营地"), MARKER("活跃神印");
		public final String label;
		Mode(String label) { this.label = label; }
		public Mode next() { return values()[(ordinal() + 1) % values().length]; }
	}

	public static final int COOLDOWN = 600;
	public static final int GLOW = 100;
	public static final SignalCompassState DEFAULT = new SignalCompassState(Mode.UNEXPLORED, 0);
	public static final Codec<SignalCompassState> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.intRange(0, Mode.values().length - 1).optionalFieldOf("mode", 0).forGetter(s -> s.mode.ordinal()),
			Codec.LONG.optionalFieldOf("ready_at", 0L).forGetter(SignalCompassState::readyAt)
	).apply(i, (mode, time) -> new SignalCompassState(Mode.values()[mode], time)));

	public SignalCompassState nextMode() { return new SignalCompassState(mode.next(), readyAt); }
	public SignalCompassState start(long now) { return new SignalCompassState(mode, now + COOLDOWN); }
	public boolean ready(long now) { return now >= readyAt; }
}
