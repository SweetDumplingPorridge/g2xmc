package dev.g2xmc.net;

import dev.g2xmc.G2xmc;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client -> server combat intents.
 *
 * <p>Every action is resolved server-side: the client only names the verb and
 * the slot. It cannot set the combat flag, invent a weapon, or bypass the
 * fire-rate gate.
 *
 * @param action one of {@link #TOGGLE}, {@link #FIRE}, {@link #RELOAD},
 *               {@link #ASSIGN_HELD}, {@link #SELECT}
 * @param slot   weapon slot for slot-scoped actions; ignored otherwise
 */
public record CombatActionPayload(int action, int slot) implements CustomPacketPayload {
	public static final int TOGGLE = 0;
	public static final int FIRE = 1;
	public static final int RELOAD = 2;
	public static final int ASSIGN_HELD = 3;
	public static final int SELECT = 4;

	public static final CustomPacketPayload.Type<CombatActionPayload> TYPE = new CustomPacketPayload.Type<>(
			G2xmc.id("combat_action"));

	public static final StreamCodec<RegistryFriendlyByteBuf, CombatActionPayload> CODEC = CustomPacketPayload.codec(
			(payload, buffer) -> {
				buffer.writeVarInt(payload.action());
				buffer.writeVarInt(payload.slot());
			},
			buffer -> new CombatActionPayload(buffer.readVarInt(), buffer.readVarInt()));

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
