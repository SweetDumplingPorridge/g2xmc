package dev.g2xmc.gametest;

import dev.g2xmc.G2xmc;
import dev.g2xmc.net.SignalCompassPayload;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.world.camp.CampPurchases;
import dev.g2xmc.world.camp.CampSavedData;
import dev.g2xmc.world.camp.SignalCompassItem;
import dev.g2xmc.world.camp.SignalCompassState;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public final class SignalCompassGameTest {
	@GameTest(maxTicks = 40)
	public void itemIsRegisteredAsSignalCompass(GameTestHelper helper) {
		helper.assertTrue(BuiltInRegistries.ITEM.getValue(G2xmc.id("signal_compass")) == SignalCompassItem.ITEM,
				"signal_compass item must be registered");
		helper.assertTrue(G2xmc.id("signal_compass").equals(BuiltInRegistries.ITEM.getKey(SignalCompassItem.ITEM)),
				"item key must be g2xmc:signal_compass");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void firstJoinGrantsOneCompassAndKeepsModeActive(GameTestHelper helper) {
		ServerPlayer player = MockConnection.named(helper, "signal-compass-join");
		helper.assertTrue(SignalCompassItem.hasCompass(player), "first join must grant a signal compass");
		helper.assertTrue(countCompass(player) == 1, "exactly one compass is granted, got " + countCompass(player));
		SignalCompassState state = SignalCompassItem.state(player);
		helper.assertTrue(state.granted(), "gift marker must persist");
		helper.assertFalse(state.exploring(), "default target mode must track activated terminals");

		player.getInventory().clearContent();
		SignalCompassItem.ensureJoined(player);
		helper.assertTrue(countCompass(player) == 0, "a granted player must not receive a second compass");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void sneakRightClickTogglesBetweenActivatedAndUnactivatedTracking(GameTestHelper helper) {
		ServerPlayer player = MockConnection.named(helper, "signal-compass-toggle");
		ServerLevel level = helper.getLevel();
		SignalCompassPayload joined = lastPayload(player);
		helper.assertTrue(joined != null && !joined.exploring(), "join must send an activated-mode snapshot");
		helper.assertTrue(level.dimension().identifier().equals(joined.dimension()),
				"join snapshot must carry the current dimension");

		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(SignalCompassItem.ITEM));
		player.setShiftKeyDown(true);
		InteractionResult first = SignalCompassItem.ITEM.use(player.level(), player, InteractionHand.MAIN_HAND);
		helper.assertTrue(first == InteractionResult.CONSUME, "sneak right click must consume the action");
		helper.assertTrue(SignalCompassItem.state(player).exploring(),
				"sneak right click must switch to exploring unactivated terminals");
		SignalCompassPayload exploring = lastPayload(player);
		helper.assertTrue(exploring != null && exploring.exploring(),
				"toggling must send the unactivated target snapshot");
		assertMatchesTarget(helper, level, player, exploring, true);

		InteractionResult second = SignalCompassItem.ITEM.use(player.level(), player, InteractionHand.MAIN_HAND);
		helper.assertTrue(second == InteractionResult.CONSUME, "a second sneak right click must consume the action");
		helper.assertFalse(SignalCompassItem.state(player).exploring(),
				"a second sneak right click must switch back to activated terminals");
		SignalCompassPayload restored = lastPayload(player);
		helper.assertTrue(restored != null && !restored.exploring(),
				"switching back must send the activated target snapshot");
		assertMatchesTarget(helper, level, player, restored, false);
		helper.succeed();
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

			BlockPos nearestActive = SignalCompassItem.target(level, home, false);
			helper.assertTrue(active.equals(nearestActive),
					"expected nearest active camp " + active + ", got " + nearestActive);
			BlockPos nearestInactive = SignalCompassItem.target(level, home, true);
			helper.assertTrue(inactive.equals(nearestInactive),
					"expected nearest inactive camp " + inactive + ", got " + nearestInactive);
		} finally {
			server.getDataStorage().set(CampSavedData.TYPE, original);
		}
		helper.succeed();
	}

	private static int countCompass(ServerPlayer player) {
		int count = 0;
		Inventory inventory = player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (stack.is(SignalCompassItem.ITEM)) {
				count += stack.getCount();
			}
		}
		return count;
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

	private static void assertMatchesTarget(GameTestHelper helper, ServerLevel level, ServerPlayer player,
			SignalCompassPayload payload, boolean exploring) {
		BlockPos expected = SignalCompassItem.target(level, player.blockPosition(), exploring);
		helper.assertTrue(payload.exploring() == exploring, "payload mode must be exploring=" + exploring);
		helper.assertTrue(level.dimension().identifier().equals(payload.dimension()),
				"payload dimension must match the player's level");
		if (expected == null) {
			helper.assertFalse(payload.hasTarget(), "no resolved target must be marked as absent");
		} else {
			helper.assertTrue(payload.hasTarget(), "resolved target must be marked present");
			helper.assertTrue(payload.x() == expected.getX() && payload.y() == expected.getY()
							&& payload.z() == expected.getZ(),
					"payload target must match resolved terminal " + expected + ", got "
							+ payload.x() + "," + payload.y() + "," + payload.z());
		}
	}
}
