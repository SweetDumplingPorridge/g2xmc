package dev.g2xmc.world.camp;

import java.util.Objects;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.g2xmc.G2xmc;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * World-level state for the one guaranteed starter camp.
 *
 * <p>Kept separate from {@link CampSavedData}: the starter terminal is placed
 * unactivated and must not register a camp or consume a facility entitlement.
 */
public final class StarterCampData extends SavedData {
	public record Plan(ResourceKey<Level> dimension, int x, int y, int z, int candidate) {
		public Plan {
			Objects.requireNonNull(dimension, "dimension");
		}
	}

	private static final Codec<ResourceKey<Level>> DIMENSION_CODEC =
			ResourceKey.codec(Registries.DIMENSION);

	private static final Codec<StarterCampData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.BOOL.optionalFieldOf("has_plan", false)
					.forGetter(d -> d.plan != null),
			DIMENSION_CODEC.optionalFieldOf("dimension", Level.OVERWORLD)
					.forGetter(d -> d.plan == null ? Level.OVERWORLD : d.plan.dimension()),
			Codec.INT.optionalFieldOf("x", 0)
					.forGetter(d -> d.plan == null ? 0 : d.plan.x()),
			Codec.INT.optionalFieldOf("y", 0)
					.forGetter(d -> d.plan == null ? 0 : d.plan.y()),
			Codec.INT.optionalFieldOf("z", 0)
					.forGetter(d -> d.plan == null ? 0 : d.plan.z()),
			Codec.INT.optionalFieldOf("candidate", 0)
					.forGetter(d -> d.plan == null ? 0 : d.plan.candidate()),
			Codec.BOOL.optionalFieldOf("placed", false)
					.forGetter(d -> d.placed)
	).apply(i, StarterCampData::fromCodec));

	public static final SavedDataType<StarterCampData> TYPE = new SavedDataType<>(
			G2xmc.id("starter_camp"), StarterCampData::new, CODEC, null);

	private Plan plan;
	private boolean placed;

	public StarterCampData() {
	}

	private static StarterCampData fromCodec(boolean hasPlan, ResourceKey<Level> dimension,
			int x, int y, int z, int candidate, boolean placed) {
		StarterCampData data = new StarterCampData();
		if (hasPlan) {
			data.plan = new Plan(dimension, x, y, z, candidate);
			data.placed = placed;
		}
		return data;
	}

	Plan plan() {
		return plan;
	}

	boolean placed() {
		return placed;
	}

	void setPlan(ResourceKey<Level> dimension, int x, int y, int z, int candidate) {
		Plan next = new Plan(dimension, x, y, z, candidate);
		if (!next.equals(plan)) {
			plan = next;
			setDirty();
		}
	}

	void markPlaced(ResourceKey<Level> dimension, int x, int y, int z, int candidate) {
		plan = new Plan(dimension, x, y, z, candidate);
		placed = true;
		setDirty();
	}

	public StarterCampData roundTrip() {
		var ops = NbtOps.INSTANCE;
		var encoded = CODEC.encodeStart(ops, this).getOrThrow();
		return CODEC.parse(ops, encoded).getOrThrow();
	}
}
