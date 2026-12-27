package dev.g2xmc.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.g2xmc.world.HordeMotion.Pack;

/** Immutable chunk attachment. A missing or stale record is an undisturbed frontier. */
record HordeCell(int residents, Pack pack, HordePressure.State pressure, long visited, long pulled, int streak) {
	static final int BASE = 24;
	static final long TTL = 3 * 24000L;
	static final HordeCell FRESH = new HordeCell(BASE, Pack.NONE, HordePressure.State.QUIET, 0, -1000, 0);
	static final Codec<HordeCell> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.intRange(0, Integer.MAX_VALUE).fieldOf("stock").forGetter(HordeCell::residents),
			Pack.CODEC.optionalFieldOf("pack", Pack.NONE).forGetter(HordeCell::pack),
			HordePressure.State.CODEC.optionalFieldOf("sound", HordePressure.State.QUIET).forGetter(HordeCell::pressure),
			Codec.LONG.fieldOf("visited").forGetter(HordeCell::visited),
			Codec.LONG.optionalFieldOf("pulled", -1000L).forGetter(HordeCell::pulled),
			Codec.intRange(0, 6).optionalFieldOf("streak", 0).forGetter(HordeCell::streak)
	).apply(i, HordeCell::new));

	int total() {
		return residents + pack.mass();
	}

	HordeCell at(long now) {
		return now - visited >= TTL ? FRESH : this;
	}

	HordeCell stock(int local, Pack moving, long now) {
		return new HordeCell(local, moving, pressure, now, pulled, streak);
	}

	HordeCell hearing(HordePressure.State sound, long now) {
		return new HordeCell(residents, pack, sound, now, pulled, streak);
	}

	HordeCell lose(int count, long now) {
		return stock(Math.max(0, residents - count), pack.withMass(Math.min(pack.mass(), Math.max(0, total() - count))), now);
	}

	HordeCell cooldown(long now) {
		if (pulled == now) return this;
		return new HordeCell(residents, pack, pressure, now, now, now - pulled <= 200 ? Math.min(6, streak + 1) : 1);
	}
}
