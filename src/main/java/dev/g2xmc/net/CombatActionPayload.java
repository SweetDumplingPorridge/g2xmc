package dev.g2xmc.net;

import dev.g2xmc.G2xmc;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client -> server combat intents.
 *
 * <p>Every action is resolved server-side: the client only names the verb and
 * the slot plus a bounded shoulder offset. It cannot set the combat flag, invent a weapon, or bypass the
 * fire-rate gate.
 *
 * @param action one of {@link #TOGGLE}, {@link #FIRE}, {@link #RELOAD},
 *               {@link #SELECT}, {@link #AIM}, {@link #MELEE}, {@link #CYCLE},
 *               {@link #HOLSTER}, {@link #MEDICINE}, {@link #FOOD}, {@link #SHOULDER}
 * @param slot   weapon slot for slot-scoped actions; ignored otherwise
 */
public record CombatActionPayload(int action, int slot, int shoulder) implements CustomPacketPayload {
	public CombatActionPayload(int action, int slot) {
		this(action, slot, 0);
	}

	public CombatActionPayload {
		if (action != FIRE && action != SHOULDER) shoulder = 0;
		else if (shoulder < -127 || shoulder > 127) throw new IllegalArgumentException("Invalid shoulder");
	}

	public static final int TOGGLE = 0;
	public static final int FIRE = 1;
	public static final int RELOAD = 2;
	public static final int SELECT = 4;
	/** Raise or drop the sights; {@code slot} carries 1 = raise, 0 = drop. */
	public static final int AIM = 5;
	/** Quick melee. Slot 0 is a tap, 1 repeats while held. Neither chooses the combo phase. */
	public static final int MELEE = 6;
	/** Cycle to the next occupied slot. */
	public static final int CYCLE = 7;
	/** Put every weapon away, or draw the first one again. */
	public static final int HOLSTER = 8;
	/** Use the player's emergency slot. No inventory index is accepted. */
	public static final int MEDICINE = 9;
	/** Eat the first eligible food in 0..35. No inventory index is accepted. */
	public static final int FOOD = 10;
	public static final int VAULT = 11;
	public static final int SEARCH = 12;
	public static final int SHOULDER = 13;

	public RequestBudget.Channel channel() {
		return switch (action) {
			case FIRE -> RequestBudget.Channel.FIRE;
			case MELEE -> RequestBudget.Channel.MELEE;
			case SHOULDER -> RequestBudget.Channel.SHOULDER;
			default -> RequestBudget.Channel.CONTROL;
		};
	}

	public static final CustomPacketPayload.Type<CombatActionPayload> TYPE = new CustomPacketPayload.Type<>(
			G2xmc.id("combat_action"));

	public static final StreamCodec<RegistryFriendlyByteBuf, CombatActionPayload> CODEC = CustomPacketPayload.codec(
			(payload, buffer) -> {
				buffer.writeVarInt(payload.action());
				buffer.writeVarInt(payload.slot());
				if (payload.action() == FIRE || payload.action() == SHOULDER) buffer.writeByte(payload.shoulder() + 127);
			},
			buffer -> {
				int action = buffer.readVarInt();
				return new CombatActionPayload(action, buffer.readVarInt(), action == FIRE || action == SHOULDER ? buffer.readUnsignedByte() - 127 : 0);
			});

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
