package dev.g2xmc.gametest;

import java.util.UUID;

import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.world.camp.CampPurchases;
import dev.g2xmc.world.camp.CampSavedData;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import dev.g2xmc.world.camp.FacilityBindings;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

public final class FacilityBindingsGameTest {

	@GameTest(maxTicks = 60)
	public void bindSelectsNearestAuthorizedCampAndIsIdempotent(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		MinecraftServer server = level.getServer();
		CampSavedData original = CampPurchases.data(server);
		CampSavedData data = new CampSavedData();
		try {
			server.getDataStorage().set(CampSavedData.TYPE, data);
			BlockPos relA = new BlockPos(2, 1, 2);
			BlockPos relB = new BlockPos(2, 1, 4);
			helper.setBlock(relA, G2Blocks.CAMP_TERMINAL);
			helper.setBlock(relB, G2Blocks.CAMP_TERMINAL);
			BlockPos terminalA = helper.absolutePos(relA);
			BlockPos terminalB = helper.absolutePos(relB);
			UUID idA = FacilityBindings.activate(level, terminalA);
			UUID idB = FacilityBindings.activate(level, terminalB);
			helper.assertTrue(idA != null && idB != null && !idA.equals(idB),
					"activating two terminals creates two camp ids");
			helper.assertTrue(idA.equals(FacilityBindings.activate(level, terminalA)),
					"activating the same terminal again returns the same camp id");
			helper.assertTrue(idA.equals(FacilityBindings.campAt(level, terminalA)),
					"campAt finds the camp registered at the terminal");
			helper.assertTrue(FacilityBindings.campAt(level, terminalA.offset(3, 0, 0)) == null,
					"campAt returns null for an empty position");

			Facility facility = Facility.WEAPON_VAULT;
			BlockPos stationNearA = terminalA.offset(1, 0, 0);
			helper.assertFalse(FacilityBindings.bind(level, stationNearA, facility),
					"an unauthorized camp cannot be bound");
			data.authorize(idA, facility);
			data.authorize(idB, facility);
			helper.assertTrue(FacilityBindings.bind(level, stationNearA, facility),
					"the nearest authorized active camp binds the station");
			CampSavedData.StationBinding first = data.binding(idA, facility).orElseThrow();
			helper.assertTrue(first.x() == stationNearA.getX()
							&& first.y() == stationNearA.getY()
							&& first.z() == stationNearA.getZ(),
					"the nearest camp owns the binding");
			helper.assertTrue(FacilityBindings.valid(level, stationNearA, facility),
					"a freshly bound station is valid");
			helper.assertFalse(FacilityBindings.valid(level, stationNearA,
							Facility.AMMO_RECYCLING_STATION),
					"validity is checked per facility channel");
			helper.assertTrue(FacilityBindings.bind(level, stationNearA, facility),
					"binding again verifies the existing binding");
			helper.assertTrue(data.bindings().size() == 1,
					"re-binding does not add a record");

			BlockPos stationNearB = terminalB.offset(1, 0, 0);
			helper.assertTrue(FacilityBindings.bind(level, stationNearB, facility),
					"the occupied channel skips to the next camp within radius");
			helper.assertTrue(data.binding(idB, facility).isPresent(),
					"the second station belongs to the other camp");
			helper.assertTrue(data.bindingAt(level.dimension(), stationNearB.getX(),
							stationNearB.getY(), stationNearB.getZ())
							.map(binding -> binding.campId().equals(idB)).orElse(false),
					"the second station record stores its camp id");

			data.authorize(idA, Facility.AMMO_RECYCLING_STATION);
			helper.assertFalse(FacilityBindings.bind(level, stationNearA,
							Facility.AMMO_RECYCLING_STATION),
					"one workstation position belongs to one channel only");

			helper.assertFalse(FacilityBindings.bind(level, terminalA.offset(20, 0, 0), facility),
					"a station outside the bind radius cannot bind");
			data.setCampActive(idA, false);
			helper.assertFalse(FacilityBindings.valid(level, stationNearA, facility),
					"deactivating the camp invalidates its binding");
			helper.assertTrue(idA.equals(FacilityBindings.activate(level, terminalA)),
					"reactivating the same terminal revives the same camp id");
			helper.assertTrue(FacilityBindings.valid(level, stationNearA, facility),
					"the revived camp keeps its binding");
			helper.succeed();
		} finally {
			server.getDataStorage().set(CampSavedData.TYPE, original);
		}
	}

	@GameTest(maxTicks = 60)
	public void unbindReleasesChannelAndDemolitionDeactivates(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		MinecraftServer server = level.getServer();
		CampSavedData original = CampPurchases.data(server);
		CampSavedData data = new CampSavedData();
		try {
			server.getDataStorage().set(CampSavedData.TYPE, data);
			BlockPos relative = new BlockPos(2, 1, 2);
			helper.setBlock(relative, G2Blocks.CAMP_TERMINAL);
			BlockPos terminal = helper.absolutePos(relative);
			UUID campId = FacilityBindings.activate(level, terminal);
			data.authorize(campId, Facility.AMMO_RECYCLING_STATION);
			BlockPos station = terminal.offset(1, 0, 0);
			helper.assertTrue(FacilityBindings.bind(level, station,
					Facility.AMMO_RECYCLING_STATION), "the station binds");
			helper.assertTrue(FacilityBindings.valid(level, station,
					Facility.AMMO_RECYCLING_STATION), "the fresh binding is valid");

			CampSavedData reloaded = data.roundTrip();
			server.getDataStorage().set(CampSavedData.TYPE, reloaded);
			helper.assertTrue(reloaded.binding(campId, Facility.AMMO_RECYCLING_STATION).isPresent(),
					"the binding survives a save codec round trip");
			helper.assertTrue(FacilityBindings.valid(level, station,
					Facility.AMMO_RECYCLING_STATION), "the reloaded binding is valid");
			helper.assertTrue(FacilityBindings.bind(level, station,
					Facility.AMMO_RECYCLING_STATION), "re-binding verifies the loaded binding");
			helper.assertTrue(reloaded.bindings().size() == 1,
					"verification does not duplicate the record");

			FacilityBindings.unbind(level, station);
			helper.assertTrue(reloaded.binding(campId, Facility.AMMO_RECYCLING_STATION).isEmpty(),
					"unbind removes the camp channel binding");
			helper.assertTrue(reloaded.bindingAt(level.dimension(), station.getX(),
					station.getY(), station.getZ()).isEmpty(), "unbind clears the station position");
			helper.assertFalse(FacilityBindings.valid(level, station,
					Facility.AMMO_RECYCLING_STATION), "an unbound station is not valid");

			BlockPos otherStation = terminal.offset(0, 0, 1);
			helper.assertTrue(FacilityBindings.bind(level, otherStation,
					Facility.AMMO_RECYCLING_STATION), "unbind frees the channel and position");
			helper.assertTrue(FacilityBindings.valid(level, otherStation,
					Facility.AMMO_RECYCLING_STATION), "the replacement binding is valid");

			helper.destroyBlock(relative);
			helper.assertFalse(reloaded.camp(campId).orElseThrow().active(),
					"demolishing the terminal deactivates the camp");
			helper.assertFalse(FacilityBindings.valid(level, otherStation,
					Facility.AMMO_RECYCLING_STATION), "an inactive camp binding is not valid");
			helper.succeed();
		} finally {
			server.getDataStorage().set(CampSavedData.TYPE, original);
		}
	}

	@GameTest(maxTicks = 60)
	public void bindBreaksEqualDistanceTiesByCampId(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		MinecraftServer server = level.getServer();
		CampSavedData original = CampPurchases.data(server);
		CampSavedData data = new CampSavedData();
		try {
			server.getDataStorage().set(CampSavedData.TYPE, data);
			BlockPos relA = new BlockPos(2, 1, 2);
			BlockPos relB = new BlockPos(4, 1, 2);
			helper.setBlock(relA, G2Blocks.CAMP_TERMINAL);
			helper.setBlock(relB, G2Blocks.CAMP_TERMINAL);
			BlockPos terminalA = helper.absolutePos(relA);
			BlockPos terminalB = helper.absolutePos(relB);
			UUID idA = FacilityBindings.activate(level, terminalA);
			UUID idB = FacilityBindings.activate(level, terminalB);
			data.authorize(idA, Facility.WEAPON_VAULT);
			data.authorize(idB, Facility.WEAPON_VAULT);

			BlockPos equidistant = terminalA.offset(1, 0, 0);
			helper.assertTrue(FacilityBindings.bind(level, equidistant,
					Facility.WEAPON_VAULT), "an equidistant station still binds");
			UUID expected = idA.compareTo(idB) <= 0 ? idA : idB;
			UUID other = expected.equals(idA) ? idB : idA;
			helper.assertTrue(data.binding(expected, Facility.WEAPON_VAULT).isPresent(),
					"equal distance ties break by camp id");
			helper.assertTrue(data.binding(other, Facility.WEAPON_VAULT).isEmpty(),
					"only the winning camp receives the binding");
			helper.succeed();
		} finally {
			server.getDataStorage().set(CampSavedData.TYPE, original);
		}
	}

	@GameTest(maxTicks = 60)
	public void nearestFindsSameDimensionCampsByActiveState(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		MinecraftServer server = level.getServer();
		CampSavedData original = CampPurchases.data(server);
		CampSavedData data = new CampSavedData();
		try {
			server.getDataStorage().set(CampSavedData.TYPE, data);
			BlockPos relA = new BlockPos(2, 1, 2);
			BlockPos relB = new BlockPos(5, 1, 2);
			BlockPos relC = new BlockPos(2, 1, 5);
			helper.setBlock(relA, G2Blocks.CAMP_TERMINAL);
			helper.setBlock(relB, G2Blocks.CAMP_TERMINAL);
			helper.setBlock(relC, G2Blocks.CAMP_TERMINAL);
			BlockPos terminalA = helper.absolutePos(relA);
			BlockPos terminalB = helper.absolutePos(relB);
			BlockPos terminalC = helper.absolutePos(relC);
			UUID idA = FacilityBindings.activate(level, terminalA);
			UUID idB = FacilityBindings.activate(level, terminalB);
			UUID idC = FacilityBindings.activate(level, terminalC);
			data.setCampActive(idC, false);

			BlockPos query = terminalA.offset(1, 0, 0);
			ResourceKey<Level> otherDimension =
					level.dimension().equals(Level.NETHER) ? Level.END : Level.NETHER;
			data.registerCamp(otherDimension, query.getX(), query.getY(), query.getZ());

			helper.assertTrue(terminalA.equals(FacilityBindings.nearest(level, query, true)),
					"nearest active camp is chosen in this dimension only");
			helper.assertTrue(terminalC.equals(FacilityBindings.nearest(level, query, false)),
					"nearest inactive camp is returned for exploration");

			data.setCampActive(idA, false);
			helper.assertTrue(terminalB.equals(FacilityBindings.nearest(level, query, true)),
					"compass switches to the remaining active terminal");
			data.setCampActive(idB, false);
			helper.assertTrue(FacilityBindings.nearest(level, query, true) == null,
					"no active camp in this dimension returns null");
			helper.assertTrue(FacilityBindings.nearest(level, query, false) != null,
					"inactive camps still resolve after deactivation");
			helper.succeed();
		} finally {
			server.getDataStorage().set(CampSavedData.TYPE, original);
		}
	}
}
