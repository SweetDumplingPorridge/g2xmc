package dev.g2xmc.net;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.HandheldAim;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** A direction correction, never an input. Only revolvers need the second axis. */
public record AimPayload(int actor, long tick, int sequence, int slot, UUID gun, String model, int ergonomics,
		HandheldAim.Axes axes, boolean nextLeft, Vec3 impact) implements CustomPacketPayload {
	public static final Type<AimPayload> TYPE = new Type<>(G2xmc.id("aim"));
	public static final StreamCodec<RegistryFriendlyByteBuf, AimPayload> CODEC = CustomPacketPayload.codec(
			(p, b) -> {
				b.writeVarInt(p.actor);
				b.writeLong(p.tick);
				b.writeVarInt(p.sequence);
				b.writeByte(p.slot);
				b.writeUUID(p.gun);
				b.writeUtf(p.model);
				b.writeByte(p.ergonomics);
				write(b, p.axes.right());
				if ("revolve".equals(p.model)) write(b, p.axes.left());
				b.writeBoolean(p.nextLeft);
				b.writeBoolean(p.shot());
				if (p.shot()) {
					b.writeDouble(p.impact.x);
					b.writeDouble(p.impact.y);
					b.writeDouble(p.impact.z);
				}
			}, b -> {
				int actor = b.readVarInt();
				long tick = b.readLong();
				int sequence = b.readVarInt();
				int slot = b.readUnsignedByte();
				var gun = b.readUUID();
				String model = b.readUtf(64);
				int e = b.readUnsignedByte();
				Vec3 right = read(b);
				var axes = new HandheldAim.Axes(right, "revolve".equals(model) ? read(b) : right);
				boolean left = b.readBoolean();
				var point = b.readBoolean() ? new Vec3(b.readDouble(), b.readDouble(), b.readDouble()) : null;
				return new AimPayload(actor, tick, sequence, slot, gun, model, e, axes, left, point);
			});

	public boolean shot() { return impact != null; }

	/** A gun can change and fire in one tick. Drop earlier updates including old gun IDs. */
	public boolean newerThan(AimPayload last) {
		return last == null || tick > last.tick || tick == last.tick && sequence > last.sequence;
	}

	private static void write(RegistryFriendlyByteBuf b, Vec3 v) {
		b.writeFloat((float) v.x);
		b.writeFloat((float) v.y);
		b.writeFloat((float) v.z);
	}

	private static Vec3 read(RegistryFriendlyByteBuf b) {
		return new Vec3(b.readFloat(), b.readFloat(), b.readFloat()).normalize();
	}

	@Override public Type<AimPayload> type() { return TYPE; }

	public void send(ServerPlayer viewer) {
		if (viewer.connection != null && ServerPlayNetworking.canSend(viewer, TYPE)) ServerPlayNetworking.send(viewer, this);
	}

	public void broadcast(ServerPlayer player) {
		if (player.connection == null) return;
		send(player);
		for (var viewer : PlayerLookup.tracking(player)) if (viewer != player) send(viewer);
	}
}
