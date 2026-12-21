package dev.g2xmc.equipment;

import net.minecraft.server.level.ServerPlayer;

/** Unscaled decoded bonuses for consumers outside the StatChannel conversions. */
public final class GearBonus {
	private GearBonus() {
	}

	public static double value(ServerPlayer player, int channel) {
		return player == null ? 0.0 : WornGear.raw(player).getOrDefault(channel, 0.0);
	}
}
