package dev.g2xmc.net;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import dev.g2xmc.G2xmc;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ArmorySnapshot(int menuId, long version, int page, int pages, List<Row> rows, String message, long tech)
		implements CustomPacketPayload {
	public static final UUID ZERO_ID = new UUID(0L, 0L);
	public static final String PART_ORIGIN = "PART";
	public static final int PAGE_SIZE = 4;
	private static final int MAX_MODEL_CHARS = 64;
	private static final int MAX_ORIGIN_CHARS = 16;
	public static final int MAX_PARTS = 36 + 8;
	private static final int MAX_MESSAGE_CHARS = 512;

	public static final CustomPacketPayload.Type<ArmorySnapshot> TYPE =
			new CustomPacketPayload.Type<>(G2xmc.id("armory_snapshot_v2"));

	public static final StreamCodec<RegistryFriendlyByteBuf, ArmorySnapshot> CODEC = CustomPacketPayload.codec(
			(payload, buffer) -> {
				buffer.writeVarInt(payload.menuId());
				buffer.writeLong(payload.version());
				buffer.writeVarInt(payload.page());
				buffer.writeVarInt(payload.pages());
				buffer.writeVarInt(payload.rows().size());
				for (Row row : payload.rows()) {
					buffer.writeUUID(row.id());
					buffer.writeUtf(row.model(), MAX_MODEL_CHARS);
					buffer.writeUtf(row.origin(), MAX_ORIGIN_CHARS);
					buffer.writeVarInt(row.slot());
					buffer.writeVarInt(row.parts().size());
					for (Part part : row.parts()) {
						buffer.writeBoolean(part.installed());
						buffer.writeVarInt(part.slot());
						buffer.writeUtf(part.label(), 96);
						buffer.writeByte(part.ergonomics());
					}
					buffer.writeVarInt(row.magazine());
					buffer.writeVarInt(row.reserve());
					buffer.writeVarInt(row.price());
					buffer.writeByte(row.ergonomics());
				}
				buffer.writeUtf(payload.message(), MAX_MESSAGE_CHARS);
				buffer.writeLong(payload.tech());
			},
			buffer -> {
				int menuId = buffer.readVarInt();
				long version = buffer.readLong();
				int page = buffer.readVarInt();
				int pages = buffer.readVarInt();
				if (page < 0 || page >= pages) throw new DecoderException("invalid armory page");
				int size = PacketBounds.count(buffer, PAGE_SIZE, "armory rows");
				List<Row> rows = new ArrayList<>(size);
				for (int i = 0; i < size; i++) {
					UUID id = buffer.readUUID();
					String model = PacketBounds.string(buffer, MAX_MODEL_CHARS, "armory model");
					String origin = PacketBounds.string(buffer, MAX_ORIGIN_CHARS, "armory origin");
					int slot = buffer.readVarInt();
					int count = PacketBounds.count(buffer, MAX_PARTS, "armory parts");
					List<Part> parts = new ArrayList<>(count);
					for (int p = 0; p < count; p++) {
						parts.add(new Part(buffer.readBoolean(), buffer.readVarInt(),
								PacketBounds.string(buffer, 96, "armory attachment name"), readHandling(buffer)));
					}
					int magazine = buffer.readVarInt();
					int reserve = buffer.readVarInt();
					int price = buffer.readVarInt();
					if (magazine < 0 || reserve < 0 || price < 0) {
						throw new DecoderException(
								"g2xmc: armory_snapshot_v2 carries a negative ammo or price value");
					}
					rows.add(new Row(id, model, origin, slot, parts, magazine, reserve, price, readHandling(buffer)));
				}
				String message = PacketBounds.string(buffer, MAX_MESSAGE_CHARS, "armory message");
				long tech = buffer.readLong();
				return new ArmorySnapshot(menuId, version, page, pages, rows, message, tech);
			});

	private static int readHandling(RegistryFriendlyByteBuf buf) {
		int value = buf.readUnsignedByte();
		if (value > 100) throw new DecoderException("invalid handling");
		return value;
	}

	public ArmorySnapshot {
		rows = rows == null ? List.of() : List.copyOf(rows);
		message = message == null ? "" : message;
	}

	/** A server-quoted operation. Slot is a mount code for removal or an inventory index for installation. */
	public record Part(boolean installed, int slot, String label, int ergonomics) {}

	public record Row(UUID id, String model, String origin, int slot, List<Part> parts,
			int magazine, int reserve, int price, int ergonomics) {
		public Row {
			id = id == null ? ZERO_ID : id;
			model = model == null ? "" : model;
			origin = origin == null ? "" : origin;
			parts = List.copyOf(parts);
			magazine = Math.max(0, magazine);
			reserve = Math.max(0, reserve);
			price = Math.max(0, price);
		}
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
