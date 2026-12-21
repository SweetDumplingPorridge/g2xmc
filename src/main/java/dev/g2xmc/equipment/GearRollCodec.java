package dev.g2xmc.equipment;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Persistence and network codecs for {@link GearRolls.State}.
 *
 * <p>The decoded state is restricted to 0..16 affix points, 0..2 upgrade
 * parts, channels 1..55, range indexes 0..3, finite affix values, upgrade part
 * ids 1440..1515 and a bounded non-negative reroll count. Invalid input is
 * returned as a {@link DataResult} error before any record is constructed;
 * the stream codec is the standard codec-backed bridge from
 * {@link ByteBufCodecs#fromCodec(Codec)}.
 */
public final class GearRollCodec {
	public static final int MAX_POINTS = 16;
	public static final int MAX_UPGRADES = 2;
	public static final int MAX_RANGE_INDEX = 3;
	/** Storage/network safety ceiling, not a gameplay rule. */
	public static final int MAX_REROLLS = 1_000_000;

	private record RawPoint(int channel, int rangeIndex, double value) {
	}

	private record RawState(List<RawPoint> points, List<Integer> upgradeParts, int rerolls) {
	}

	private static final Codec<RawPoint> RAW_POINT_CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.INT.fieldOf("channel").forGetter(RawPoint::channel),
			Codec.INT.fieldOf("range_index").forGetter(RawPoint::rangeIndex),
			Codec.DOUBLE.fieldOf("value").forGetter(RawPoint::value)
	).apply(instance, RawPoint::new));

	private static final Codec<RawState> RAW_STATE_CODEC = RecordCodecBuilder.create(instance -> instance.group(
			RAW_POINT_CODEC.listOf().fieldOf("points").forGetter(RawState::points),
			Codec.INT.listOf().fieldOf("upgrade_parts").forGetter(RawState::upgradeParts),
			Codec.INT.fieldOf("rerolls").forGetter(RawState::rerolls)
	).apply(instance, RawState::new));

	public static final Codec<GearRolls.State> CODEC =
			RAW_STATE_CODEC.comapFlatMap(GearRollCodec::decodeState, GearRollCodec::encodeState);

	public static final StreamCodec<ByteBuf, GearRolls.State> STREAM_CODEC =
			ByteBufCodecs.fromCodec(CODEC);

	private GearRollCodec() {
	}

	private static DataResult<GearRolls.State> decodeState(RawState raw) {
		if (raw == null) {
			return DataResult.error(() -> "gear roll state is missing");
		}

		List<RawPoint> rawPoints = raw.points();
		if (rawPoints.size() > MAX_POINTS) {
			String message = "gear roll state has " + rawPoints.size()
					+ " points, maximum is " + MAX_POINTS;
			return DataResult.error(() -> message);
		}

		List<GearRolls.Point> points = new ArrayList<>(rawPoints.size());
		for (int index = 0; index < rawPoints.size(); index++) {
			RawPoint rawPoint = rawPoints.get(index);
			int channel = rawPoint.channel();
			if (channel < GearRolls.MIN_CHANNEL || channel > GearRolls.MAX_CHANNEL) {
				String message = "gear roll point " + index + " channel must be in ["
						+ GearRolls.MIN_CHANNEL + ", " + GearRolls.MAX_CHANNEL
						+ "], was " + channel;
				return DataResult.error(() -> message);
			}

			int rangeIndex = rawPoint.rangeIndex();
			if (rangeIndex < 0 || rangeIndex > MAX_RANGE_INDEX) {
				String message = "gear roll point " + index + " range index must be in [0, "
						+ MAX_RANGE_INDEX + "], was " + rangeIndex;
				return DataResult.error(() -> message);
			}

			double value = rawPoint.value();
			if (!Double.isFinite(value)) {
				String message = "gear roll point " + index + " value must be finite, was " + value;
				return DataResult.error(() -> message);
			}

			points.add(new GearRolls.Point(channel, rangeIndex, value));
		}

		List<Integer> rawUpgrades = raw.upgradeParts();
		if (rawUpgrades.size() > MAX_UPGRADES) {
			String message = "gear roll state has " + rawUpgrades.size()
					+ " upgrade parts, maximum is " + MAX_UPGRADES;
			return DataResult.error(() -> message);
		}

		List<Integer> upgrades = new ArrayList<>(rawUpgrades.size());
		for (int index = 0; index < rawUpgrades.size(); index++) {
			Integer partId = rawUpgrades.get(index);
			if (partId == null || partId < GearRolls.MIN_PART_ID || partId > GearRolls.MAX_PART_ID) {
				String message = "gear roll upgrade part " + index + " must be in ["
						+ GearRolls.MIN_PART_ID + ", " + GearRolls.MAX_PART_ID
						+ "], was " + partId;
				return DataResult.error(() -> message);
			}
			upgrades.add(partId);
		}

		int rerolls = raw.rerolls();
		if (rerolls < 0 || rerolls > MAX_REROLLS) {
			String message = "gear roll reroll count must be in [0, " + MAX_REROLLS
					+ "], was " + rerolls;
			return DataResult.error(() -> message);
		}

		return DataResult.success(new GearRolls.State(points, upgrades, rerolls));
	}

	private static RawState encodeState(GearRolls.State state) {
		List<RawPoint> points = new ArrayList<>(state.points().size());
		for (GearRolls.Point point : state.points()) {
			points.add(new RawPoint(point.channel(), point.rangeIndex(), point.value()));
		}
		return new RawState(List.copyOf(points), state.upgradeParts(), state.rerolls());
	}
}
