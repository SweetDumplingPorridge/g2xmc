package dev.g2xmc.world.camp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

class SignalCompassDataTest {
	private static final ResourceKey<Level> OVERWORLD = ResourceKey.create(Registries.DIMENSION,
			Identifier.withDefaultNamespace("overworld"));
	private static final ResourceKey<Level> NETHER = ResourceKey.create(Registries.DIMENSION,
			Identifier.withDefaultNamespace("the_nether"));

	@Test
	void trackedTerminalsSurviveRoundTripWithDimensionFilteringAndRemoval() {
		SignalCompassData data = new SignalCompassData();
		BlockPos overworld = new BlockPos(3, 64, -5);
		BlockPos nether = new BlockPos(9, 70, 2);
		data.track(OVERWORLD, overworld, true);
		data.track(OVERWORLD, overworld, true);
		data.track(NETHER, nether, true);

		SignalCompassData reloaded = data.roundTrip();
		assertEquals(List.of(overworld), reloaded.terminalPositions(OVERWORLD),
				"duplicate tracking must collapse and survive a save round trip");
		assertEquals(List.of(nether), reloaded.terminalPositions(NETHER));

		reloaded.track(OVERWORLD, overworld, false);
		assertTrue(reloaded.roundTrip().terminalPositions(OVERWORLD).isEmpty(),
				"removing a tracked terminal must persist");
	}
}
