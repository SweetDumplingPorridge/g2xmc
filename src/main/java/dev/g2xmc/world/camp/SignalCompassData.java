package dev.g2xmc.world.camp;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.g2xmc.G2xmc;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public final class SignalCompassData extends SavedData {
	private record Location(ResourceKey<Level> dimension, int x, int y, int z) {
		private Location {
			Objects.requireNonNull(dimension, "dimension");
		}
	}

	private static final Codec<ResourceKey<Level>> DIMENSION_CODEC =
			ResourceKey.codec(Registries.DIMENSION);

	private static final Codec<Location> TERMINAL_CODEC = RecordCodecBuilder.create(i -> i.group(
			DIMENSION_CODEC.fieldOf("dimension").forGetter(Location::dimension),
			Codec.INT.fieldOf("x").forGetter(Location::x),
			Codec.INT.fieldOf("y").forGetter(Location::y),
			Codec.INT.fieldOf("z").forGetter(Location::z)
	).apply(i, Location::new));

	private static final Codec<SignalCompassData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.list(TERMINAL_CODEC).optionalFieldOf("terminals", List.of())
					.forGetter(s -> List.copyOf(s.terminals)),
			Codec.list(TERMINAL_CODEC).optionalFieldOf("markers", List.of()).forGetter(s -> List.copyOf(s.markers))
	).apply(i, SignalCompassData::new));

	public static final SavedDataType<SignalCompassData> TYPE = new SavedDataType<>(
			G2xmc.id("signal_compass_terminals"), SignalCompassData::new, CODEC, null);

	private final Set<Location> terminals = new LinkedHashSet<>();
	private final Set<Location> markers = new LinkedHashSet<>();
	private final CampSearch search = new CampSearch();

	public BlockPos searchAnchor(net.minecraft.server.level.ServerLevel level, BlockPos origin) {
		return search.next(level, origin);
	}

	public SignalCompassData() {
	}

	private SignalCompassData(List<Location> terminals, List<Location> markers) {
		this.markers.addAll(markers);
		this.terminals.addAll(terminals);
	}

	public static SignalCompassData data(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	public void track(ResourceKey<Level> dimension, BlockPos pos, boolean present) {
		track(terminals, dimension, pos, present);
	}

	public void marker(ResourceKey<Level> dimension, BlockPos pos, boolean active) {
		track(markers, dimension, pos, active);
	}

	private void track(Set<Location> set, ResourceKey<Level> dimension, BlockPos pos, boolean present) {
		if (dimension == null || pos == null) return;
		var site = new Location(dimension, pos.getX(), pos.getY(), pos.getZ());
		if (present ? set.add(site) : set.remove(site)) setDirty();
	}

	public List<BlockPos> markerPositions(ResourceKey<Level> dimension) {
		return positions(markers, dimension);
	}

	public List<BlockPos> terminalPositions(ResourceKey<Level> dimension) {
		return positions(terminals, dimension);
	}

	private static List<BlockPos> positions(Set<Location> sites, ResourceKey<Level> dimension) {
		List<BlockPos> out = new ArrayList<>();
		for (Location terminal : sites) {
			if (terminal.dimension().equals(dimension)) {
				out.add(new BlockPos(terminal.x(), terminal.y(), terminal.z()));
			}
		}
		return out;
	}

	public SignalCompassData roundTrip() {
		var ops = NbtOps.INSTANCE;
		var encoded = CODEC.encodeStart(ops, this).getOrThrow();
		return CODEC.parse(ops, encoded).getOrThrow();
	}
}
