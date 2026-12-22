package dev.g2xmc.gametest;

import io.netty.channel.embedded.EmbeddedChannel;

/**
 * Reaches the channel a mock GameTest player's connection writes to.
 *
 * <p>Why this is needed (review of a822c81): the previous test used a static
 * observer on {@code CombatSyncPayload}, which fires before
 * {@code ServerPlayNetworking.send}. Remove that last line and the assertion
 * still passes, so it proved "a payload was built", not "a packet was written".
 *
 * <p>{@code GameTestHelper.makeMockServerPlayerInLevel} builds a real
 * {@code Connection} over an {@code EmbeddedChannel} and registers the player
 * through {@code placeNewPlayer}, so outbound packets really are written to that
 * channel. This helper digs the channel out so a test can read them.
 */
public final class MockConnection {
	/** The no-argument 26.2 helper hard-codes creative even after setGameMode. */
	public static net.minecraft.server.level.ServerPlayer survival(net.minecraft.gametest.framework.GameTestHelper helper) {
		var player = (net.minecraft.server.level.ServerPlayer) helper.makeMockServerPlayer(
				net.minecraft.world.level.GameType.SURVIVAL);
		var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(player.getGameProfile(), false);
		var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
		new io.netty.channel.embedded.EmbeddedChannel(connection);
		helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
		new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket().handle(player.connection);
		return player;
	}

	/** Distinct scoreboard names are required for team and PvP tests. */
	public static net.minecraft.server.level.ServerPlayer named(net.minecraft.gametest.framework.GameTestHelper helper,
			String name) {
		var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(
				new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), name), false);
		var level = helper.getLevel();
		var player = new net.minecraft.server.level.ServerPlayer(level.getServer(), level,
				cookie.gameProfile(), cookie.clientInformation());
		var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket().handle(player.connection);
		return player;
	}

	private MockConnection() {
	}

	/**
	 * The embedded channel behind a mock player, or {@code null} when the player
	 * has no connection.
	 */
	public static EmbeddedChannel channelOf(net.minecraft.server.level.ServerPlayer player) {
		if (player == null || player.connection == null) {
			return null;
		}
		try {
			// Both fields are private and not part of the API. Reflection is used
			// only to read them: the alternative was widening production access
			// purely so a test could look, which is worse.
			Object connection = readField(player.connection, "connection");
			if (connection == null) {
				return null;
			}
			Object channel = readField(connection, "channel");
			return channel instanceof EmbeddedChannel embedded ? embedded : null;
		} catch (ReflectiveOperationException | RuntimeException e) {
			return null;
		}
	}

	/** Reads a declared field, walking up the superclass chain. */
	private static Object readField(Object target, String name)
			throws ReflectiveOperationException {
		Class<?> type = target.getClass();
		while (type != null) {
			try {
				var field = type.getDeclaredField(name);
				field.setAccessible(true);
				return field.get(target);
			} catch (NoSuchFieldException e) {
				type = type.getSuperclass();
			}
		}
		return null;
	}

	/**
	 * The last combat sync this connection actually wrote, or {@code null}.
	 *
	 * <p>This reads what the pipeline produced — a
	 * {@code ClientboundCustomPayloadPacket} wrapping the mod's payload — so the
	 * assertion is about transmission, not about a payload having been built
	 * (review of a822c81).
	 */
	public static dev.g2xmc.net.CombatSyncPayload lastCombatSync(
			net.minecraft.server.level.ServerPlayer player) {
		dev.g2xmc.net.CombatSyncPayload found = null;
		for (Object message : drainOutbound(player)) {
			if (message instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket packet
					&& packet.payload() instanceof dev.g2xmc.net.CombatSyncPayload sync) {
				found = sync;
			}
		}
		return found;
	}

	/**
	 * The last combat-resource companion this connection actually wrote, or
	 * {@code null} when none was sent (an older server, or combat is off).
	 */
	public static dev.g2xmc.net.CombatResourcesPayload lastCombatResources(
			net.minecraft.server.level.ServerPlayer player) {
		dev.g2xmc.net.CombatResourcesPayload found = null;
		for (Object message : drainOutbound(player)) {
			if (message instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket packet
					&& packet.payload() instanceof dev.g2xmc.net.CombatResourcesPayload resources) {
				found = resources;
			}
		}
		return found;
	}

	/**
	 * The last noise-HUD window this connection actually wrote, or {@code null}
	 * (S5-3).
	 *
	 * <p>Same contract as {@link #lastCombatSync}: the assertion is about what the
	 * pipeline produced, so removing the {@code ServerPlayNetworking.send} line makes
	 * it null again. This is the only way to prove the read-only snapshot reaches a
	 * client, because the sender sits behind a gate no GameTest player can pass.
	 */
	public static dev.g2xmc.net.NoiseHudPayload lastNoiseHud(
			net.minecraft.server.level.ServerPlayer player) {
		dev.g2xmc.net.NoiseHudPayload found = null;
		for (Object message : drainOutbound(player)) {
			if (message instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket packet
					&& packet.payload() instanceof dev.g2xmc.net.NoiseHudPayload hud) {
				found = hud;
			}
		}
		return found;
	}

	/**
	 * Drains every outbound packet currently queued on the channel.
	 *
	 * @return the packets, oldest first; empty when there is no channel
	 */
	public static java.util.List<Object> drainOutbound(
			net.minecraft.server.level.ServerPlayer player) {
		java.util.List<Object> out = new java.util.ArrayList<>();
		EmbeddedChannel channel = channelOf(player);
		if (channel == null) {
			return out;
		}
		Object message;
		while ((message = channel.readOutbound()) != null) {
			out.add(message);
		}
		return out;
	}
}
