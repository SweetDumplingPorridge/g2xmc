package dev.g2xmc.net;

import java.util.List;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.DangerZones;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Server -> client snapshot of the pending danger zones.
 *
 * <p>Sent whenever the set changes (a zone is announced or resolves). The client
 * keys nothing and stores nothing durable: it draws the zones in the payload, so
 * a dropped packet self-heals on the next change and a stale client cannot keep
 * a phantom zone on screen after the server resolved it.
 */
public record DangerZonePayload(List<Entry> zones) implements CustomPacketPayload {
	/**
	 * Upper bound on zones in one packet (SEC-04).
	 *
	 * <p>A marker summons at most a handful of zones at once, so 128 is far above
	 * any legitimate snapshot while still refusing an unbounded allocation.
	 */
	private static final int MAX_ZONES = 128;

	/** One zone: centre, radius and how long is left, in ticks. */
	public record Entry(double x, double y, double z, double radius, int remainingTicks) {
	}

	public static final CustomPacketPayload.Type<DangerZonePayload> TYPE = new CustomPacketPayload.Type<>(
			G2xmc.id("danger_zones"));

	public static final StreamCodec<RegistryFriendlyByteBuf, DangerZonePayload> CODEC = CustomPacketPayload.codec(
			(payload, buffer) -> {
				buffer.writeVarInt(payload.zones().size());
				for (Entry entry : payload.zones()) {
					buffer.writeDouble(entry.x());
					buffer.writeDouble(entry.y());
					buffer.writeDouble(entry.z());
					buffer.writeDouble(entry.radius());
					buffer.writeVarInt(entry.remainingTicks());
				}
			},
			buffer -> {
				// SEC-04: a zone list comes from the server, but a malformed or hostile
				// packet must not size an allocation arbitrarily.
				int size = PacketBounds.count(buffer, MAX_ZONES, "danger zone");
				List<Entry> entries = new java.util.ArrayList<>(size);
				for (int i = 0; i < size; i++) {
					entries.add(new Entry(buffer.readDouble(), buffer.readDouble(), buffer.readDouble(),
							buffer.readDouble(), buffer.readVarInt()));
				}
				return new DangerZonePayload(entries);
			});

	/** Builds the payload from the authoritative zone list. */
	public static DangerZonePayload of(List<DangerZones.Zone> zones) {
		List<Entry> entries = new java.util.ArrayList<>(zones.size());
		for (DangerZones.Zone zone : zones) {
			entries.add(new Entry(zone.center().x, zone.center().y, zone.center().z, zone.radius(),
					zone.ticksRemaining()));
		}
		return new DangerZonePayload(entries);
	}

	public static void broadcast(ServerLevel level, List<DangerZones.Zone> zones) {
		DangerZonePayload payload = of(zones);
		for (ServerPlayer player : level.players()) {
			ServerPlayNetworking.send(player, payload);
		}
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
