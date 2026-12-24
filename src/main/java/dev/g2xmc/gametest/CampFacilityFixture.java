package dev.g2xmc.gametest;

import java.util.UUID;

import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.world.camp.CampPurchases;
import dev.g2xmc.world.camp.CampSavedData;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import dev.g2xmc.world.camp.FacilityBindings;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Isolated active camp with an authorized facility bound to a placed station block. */
public final class CampFacilityFixture implements AutoCloseable {
	private final ServerLevel level;
	private final MinecraftServer server;
	private final CampSavedData original;
	private final BlockPos terminal;
	private final BlockState previousTerminal;
	private final BlockPos station;
	private final BlockState previousStation;

	private CampFacilityFixture(ServerLevel level, MinecraftServer server, CampSavedData original,
			BlockPos terminal, BlockState previousTerminal, BlockPos station,
			BlockState previousStation) {
		this.level = level;
		this.server = server;
		this.original = original;
		this.terminal = terminal;
		this.previousTerminal = previousTerminal;
		this.station = station;
		this.previousStation = previousStation;
	}

	public static CampFacilityFixture press(GameTestHelper helper) {
		return bind(helper, new BlockPos(2, 2, 4), new BlockPos(2, 2, 2), G2Blocks.AMMO_PRESS,
				Facility.AMMO_RECYCLING_STATION);
	}

	public static CampFacilityFixture bind(GameTestHelper helper, BlockPos terminalRelative,
			BlockPos stationRelative, Block stationBlock, Facility facility) {
		if (stationBlock == null || facility == null) {
			throw new IllegalArgumentException("station block and facility are required");
		}
		ServerLevel level = helper.getLevel();
		MinecraftServer server = level.getServer();
		BlockPos terminal = helper.absolutePos(terminalRelative);
		BlockPos station = helper.absolutePos(stationRelative);
		BlockState previousTerminal = level.getBlockState(terminal);
		BlockState previousStation = level.getBlockState(station);
		CampSavedData original = CampPurchases.data(server);
		CampSavedData ledger = new CampSavedData();
		server.getDataStorage().set(CampSavedData.TYPE, ledger);
		try {
			helper.setBlock(terminalRelative, G2Blocks.CAMP_TERMINAL);
			helper.setBlock(stationRelative, stationBlock);
			UUID campId = FacilityBindings.activate(level, terminal);
			if (campId == null) {
				throw new AssertionError("camp terminal did not activate");
			}
			ledger.authorize(campId, facility);
			if (!FacilityBindings.bind(level, station, facility)) {
				throw new AssertionError("authorized camp did not bind the station");
			}
			if (!FacilityBindings.valid(level, station, facility)) {
				throw new AssertionError("bound station is not valid");
			}
			return new CampFacilityFixture(level, server, original, terminal, previousTerminal,
					station, previousStation);
		} catch (RuntimeException | Error failure) {
			restore(level, terminal, previousTerminal, station, previousStation);
			server.getDataStorage().set(CampSavedData.TYPE, original);
			throw failure;
		}
	}

	@Override
	public void close() {
		try {
			restore(level, terminal, previousTerminal, station, previousStation);
		} finally {
			server.getDataStorage().set(CampSavedData.TYPE, original);
		}
	}

	private static void restore(ServerLevel level, BlockPos terminal, BlockState previousTerminal,
			BlockPos station, BlockState previousStation) {
		level.setBlockAndUpdate(station, previousStation);
		level.setBlockAndUpdate(terminal, previousTerminal);
	}
}
