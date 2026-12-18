package dev.g2xmc.equipment;

import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

import dev.g2xmc.registry.G2Components;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * One VIT affix for the D115 first slice. The component is persisted and
 * network-synchronised on the item stack; {@code EffectiveStats} merges its
 * points into the same VIT channel used by base equipment points, so equip and
 * unequip go through the existing {@code StatRecompute} path exactly once.
 *
 * <p>Only the fixed {@code /g2 kit} test source writes it; drops, prices,
 * affix rolls and the other stat channels are not implemented yet.
 */
public record EquipmentAffix(int vitality) {
	public static final int MIN_VITALITY = 1;
	public static final int MAX_VITALITY = 16;

	public static final Codec<EquipmentAffix> CODEC = Codec.INT.comapFlatMap(
			EquipmentAffix::decode,
			EquipmentAffix::vitality);
	public static final StreamCodec<ByteBuf, EquipmentAffix> STREAM_CODEC =
			ByteBufCodecs.VAR_INT.map(EquipmentAffix::fromWire, EquipmentAffix::vitality);

	public EquipmentAffix {
		if (vitality < MIN_VITALITY || vitality > MAX_VITALITY) {
			throw new IllegalArgumentException(
					"VIT affix must be in [" + MIN_VITALITY + ", " + MAX_VITALITY + "], was " + vitality);
		}
	}

	private static DataResult<EquipmentAffix> decode(Integer vitality) {
		if (vitality == null || vitality < MIN_VITALITY || vitality > MAX_VITALITY) {
			return DataResult.error(() -> "VIT affix out of range: " + vitality);
		}
		return DataResult.success(new EquipmentAffix(vitality));
	}

	private static EquipmentAffix fromWire(Integer vitality) {
		if (vitality == null || vitality < MIN_VITALITY || vitality > MAX_VITALITY) {
			throw new DecoderException("invalid VIT affix value " + vitality);
		}
		return new EquipmentAffix(vitality);
	}

	/** The VIT affix on this stack, or empty when the stack has none. */
	public static Optional<EquipmentAffix> of(ItemStack stack) {
		return Optional.ofNullable(stack.get(G2Components.AFFIX));
	}

	/** Writes this affix onto the stack. */
	public void setOn(ItemStack stack) {
		stack.set(G2Components.AFFIX, this);
	}

	public String display() {
		return "VIT +" + vitality;
	}
}
