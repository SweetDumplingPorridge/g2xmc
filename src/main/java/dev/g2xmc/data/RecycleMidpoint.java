package dev.g2xmc.data;

import java.util.Objects;

/**
 * Read-only candidate midpoint for a formal recycle row (D150).
 *
 * <p>Equipment rows use original quality enum -> raw bullet base -> raw
 * rate * 1.05, mirroring the source alignment check against catalogue midpoints
 * (D144). Non-equipment rows return the direct raw {@code price_bullet}. This
 * returns an unrounded double verification candidate only: it is not formal
 * integer recycle output, not a rounding rule and is not wired to the machine.
 */
public final class RecycleMidpoint {
	public static final double EQUIPMENT_CANDIDATE_FACTOR = 1.05;

	private RecycleMidpoint() {
	}

	public static double candidate(FormalRecycleTable.Entry entry) {
		return candidate(entry, FormalPriceBases.current());
	}

	public static double candidate(FormalRecycleTable.Entry entry, FormalPriceBases bases) {
		Objects.requireNonNull(entry, "entry");
		Objects.requireNonNull(bases, "bases");
		if (!entry.section().equals("equipment")) {
			return entry.raw();
		}
		FormalPriceBases.Tier tier = bases.tier(entry.qualityEnum());
		if (tier == null) {
			throw new IllegalStateException(
					"no price base for equipment recycle quality enum " + entry.qualityEnum());
		}
		return tier.bulletBase() * entry.raw() * EQUIPMENT_CANDIDATE_FACTOR;
	}
}
