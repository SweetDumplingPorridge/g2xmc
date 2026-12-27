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
	private record Terminal(ResourceKey<Level> dimension, int x, int y, int z) {
		private Terminal {
			Objects.requireNonNull(dimension, "dimension");
		}
	}

	private static final Codec<ResourceKey<Level>> DIMENSION_CODEC =
			ResourceKey.codec(Registries.DIMENSION);

	private static final Codec<Terminal> TERMINAL_CODEC = RecordCodecBuilder.create(i -> i.group(
			DIMENSION_CODEC.fieldOf("dimension").forGetter(Terminal::dimension),
			Codec.INT.fieldOf("x").forGetter(Terminal::x),
			Codec.INT.fieldOf("y").forGetter(Terminal::y),
			Codec.INT.fieldOf("z").forGetter(Terminal::z)
	).apply(i, Terminal::new));

	private static final Codec<SignalCompassData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.list(TERMINAL_CODEC).optionalFieldOf("terminals", List.of())
					.forGetter(SignalCompassData::entries)
	).apply(i, SignalCompassData::new));

	public static final SavedDataType<SignalCompassData> TYPE = new SavedDataType<>(
			G2xmc.id("signal_compass_terminals"), SignalCompassData::new, CODEC, null);

	private final Set<Terminal> terminals = new LinkedHashSet<>();
	final CampSearch search = new CampSearch();

	public SignalCompassData() {
	}

	private SignalCompassData(List<Terminal> terminals) {
		this.terminals.addAll(terminals);
	}

	public static SignalCompassData data(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	public void track(ResourceKey<Level> dimension, BlockPos pos, boolean present) {
		if (dimension == null || pos == null) {
			return;
		}
		Terminal terminal = new Terminal(dimension, pos.getX(), pos.getY(), pos.getZ());
		boolean changed = present ? terminals.add(terminal) : terminals.remove(terminal);
		if (changed) {
			setDirty();
		}
	}

	public List<BlockPos> terminalPositions(ResourceKey<Level> dimension) {
		List<BlockPos> out = new ArrayList<>();
		for (Terminal terminal : terminals) {
			if (terminal.dimension().equals(dimension)) {
				out.add(new BlockPos(terminal.x(), terminal.y(), terminal.z()));
			}
		}
		return out;
	}

	private List<Terminal> entries() {
		return new ArrayList<>(terminals);
	}

	public SignalCompassData roundTrip() {
		var ops = NbtOps.INSTANCE;
		var encoded = CODEC.encodeStart(ops, this).getOrThrow();
		return CODEC.parse(ops, encoded).getOrThrow();
	}
}
