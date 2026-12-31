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
public record AimPayload(int actor, long tick, int slot, UUID gun, String model, int ergonomics,
		HandheldAim.Axes axes, boolean nextLeft, boolean shot) implements CustomPacketPayload {
	public static final Type<AimPayload> TYPE = new Type<>(G2xmc.id("aim"));
	public static final StreamCodec<RegistryFriendlyByteBuf, AimPayload> CODEC = CustomPacketPayload.codec(
			(p, b) -> {
				b.writeVarInt(p.actor);
				b.writeLong(p.tick);
				b.writeByte(p.slot);
				b.writeUUID(p.gun);
				b.writeUtf(p.model);
				b.writeByte(p.ergonomics);
				write(b, p.axes.right());
				if ("revolve".equals(p.model)) write(b, p.axes.left());
				b.writeBoolean(p.nextLeft);
				b.writeBoolean(p.shot);
			}, b -> {
				int actor = b.readVarInt();
				long tick = b.readLong();
				int slot = b.readUnsignedByte();
				var gun = b.readUUID();
				String model = b.readUtf(64);
				int e = b.readUnsignedByte();
				Vec3 right = read(b);
				var axes = new HandheldAim.Axes(right, "revolve".equals(model) ? read(b) : right);
				return new AimPayload(actor, tick, slot, gun, model, e, axes, b.readBoolean(), b.readBoolean());
			});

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
