package dev.g2xmc.gametest;

import dev.g2xmc.G2xmc;
import dev.g2xmc.net.SignalCompassPayload;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.world.camp.CampPurchases;
import dev.g2xmc.world.camp.CampSavedData;
import dev.g2xmc.world.camp.FieldScan;
import dev.g2xmc.world.camp.SignalCompassState;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import dev.g2xmc.world.camp.SignalCompassTargets;
import dev.g2xmc.world.camp.SignalCompassState.Mode;

public final class SignalCompassGameTest {
	@GameTest(maxTicks = 40)
	public void scannerReplacesCompassItem(GameTestHelper h) {
		h.assertFalse(BuiltInRegistries.ITEM.containsKey(G2xmc.id("signal_compass")), "no inventory compass");
		var p = MockConnection.named(h, "scanner-default");
		p.getInventory().clearContent();
		FieldScan.sync(p);
		h.assertTrue(p.getInventory().isEmpty(), "join or dimension sync must not grant anything");
		var initial = lastPayload(p);
		h.assertTrue(initial != null && initial.mode() == Mode.UNEXPLORED && initial.readyAt() == 0
				&& initial.dimension().equals(h.getLevel().dimension().identifier()), "ready for first camp");
		h.succeed();
	}

	@GameTest(maxTicks = 60)
	public void backpackSwitchKeepsSharedCooldown(GameTestHelper h) {
		var p = MockConnection.named(h, "scanner-modes");
		h.assertFalse(FieldScan.cycle(p), "no menu");
		h.assertTrue(FieldScan.scan(p), "first scan");
		long end = FieldScan.state(p).readyAt();
		h.assertTrue(end == p.level().getGameTime() + 600, "30s cooldown");
		h.assertTrue(dev.g2xmc.equipment.GearMenu.openFor(p), "open bag");
		for (Mode mode : new Mode[]{ Mode.ACTIVE, Mode.MARKER, Mode.UNEXPLORED }) {
			h.assertTrue(FieldScan.cycle(p), "cycle");
			var packet = lastPayload(p);
			h.assertTrue(packet != null && packet.mode() == mode && packet.readyAt() == end, "mode " + mode);
		}
		p.closeContainer();
		h.assertFalse(FieldScan.scan(p), "no second pulse by toggling");
		h.succeed();
	}

	@GameTest(maxTicks = 60)
	public void markerSearchOnlyHighlightsVerifiedTargetsInRange(GameTestHelper h) {
		var level = h.getLevel();
		var pos = new BlockPos(1, 1, 1);
		h.setBlock(pos, G2Blocks.MARKER);
		var eye = (dev.g2xmc.block.MarkerBlockEntity) level.getBlockEntity(h.absolutePos(pos));
		var target = eye.getBlockPos();
		var state = new SignalCompassState(Mode.MARKER, 610);
		h.assertTrue(target.equals(SignalCompassTargets.marker(level, target)), "nearest active eye");
		var registry = dev.g2xmc.world.camp.SignalCompassData.data(level.getServer());
		var restored = registry.roundTrip();
		h.assertTrue(restored.markerPositions(level.dimension()).contains(target)
				&& !restored.markerPositions(net.minecraft.world.level.Level.NETHER).contains(target),
				"marker is saved only in its own dimension");
		var mid = net.minecraft.world.phys.Vec3.atCenterOf(target);
		var near = FieldScan.result(level, state, mid.x + 32, mid.y, mid.z, target, false, false);
		var far = FieldScan.result(level, state, mid.x + 32, mid.y + .1, mid.z, target, false, false);
		h.assertTrue(target.equals(near.highlight()) && near.started() == 10 && SignalCompassState.GLOW == 100, "5s glow");
		h.assertTrue(far.highlight() == null && far.hasTarget(), "far target sends only bearing");
		eye.setActivated(false);
		h.assertFalse(registry.roundTrip().markerPositions(level.dimension()).contains(target), "deactivation persists");
		h.assertFalse(target.equals(SignalCompassTargets.marker(level, target)), "inactive");
		eye.setActivated(true);
		h.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR);
		h.assertFalse(target.equals(SignalCompassTargets.marker(level, target)), "removed");
		h.succeed();
	}

	@GameTest(maxTicks = 60)
	public void targetResolutionFindsNearestActiveAndInactiveTerminals(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		MinecraftServer server = level.getServer();
		BlockPos home = helper.absolutePos(new BlockPos(2, 1, 2));
		BlockPos active = helper.absolutePos(new BlockPos(3, 1, 2));
		BlockPos inactive = helper.absolutePos(new BlockPos(2, 1, 3));
		helper.setBlock(new BlockPos(3, 1, 2), G2Blocks.CAMP_TERMINAL);
		helper.setBlock(new BlockPos(2, 1, 3), G2Blocks.CAMP_TERMINAL);

		CampSavedData original = CampPurchases.data(server);
		try {
			CampSavedData data = new CampSavedData();
			data.registerCamp(level.dimension(), active.getX(), active.getY(), active.getZ());
			CampSavedData.Camp inactiveCamp = data.registerCamp(level.dimension(),
					inactive.getX(), inactive.getY(), inactive.getZ());
			data.setCampActive(inactiveCamp.campId(), false);
			server.getDataStorage().set(CampSavedData.TYPE, data);

			BlockPos nearestActive = SignalCompassTargets.resolve(level, home, false);
			helper.assertTrue(active.equals(nearestActive),
					"expected nearest active camp " + active + ", got " + nearestActive);
			BlockPos nearestInactive = SignalCompassTargets.resolve(level, home, true);
			helper.assertTrue(inactive.equals(nearestInactive),
					"expected nearest inactive camp " + inactive + ", got " + nearestInactive);
		} finally {
			server.getDataStorage().set(CampSavedData.TYPE, original);
		}
		helper.succeed();
	}

	private static SignalCompassPayload lastPayload(ServerPlayer player) {
		SignalCompassPayload found = null;
		for (Object message : MockConnection.drainOutbound(player)) {
			if (message instanceof ClientboundCustomPayloadPacket packet
					&& packet.payload() instanceof SignalCompassPayload payload) {
				found = payload;
			}
		}
		return found;
	}

}
