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
 * Equipment set membership on an item stack (D118 first slice).
 *
 * <p>The decoded original data has 75 set definitions but no item-to-set
 * assignment (every {@code item_suit_type} is -1), so the four-anchor mapping
 * here (three field armour pieces plus {@code lucky_charm}) is our own test
 * mapping for set 1; it is not claimed as decoded original data. Only those
 * four items carry this component, and a stack without it keeps the old
 * non-set behaviour.
 */
public record EquipmentSet(int id) {
	public static final int FIELD_ID = 1;
	public static final int MIN_ID = 1;
	public static final int MAX_ID = 75;
	public static final EquipmentSet FIELD = new EquipmentSet(FIELD_ID);

	public static final Codec<EquipmentSet> CODEC = Codec.INT.comapFlatMap(
			EquipmentSet::decode,
			EquipmentSet::id);
	public static final StreamCodec<ByteBuf, EquipmentSet> STREAM_CODEC =
			ByteBufCodecs.VAR_INT.map(EquipmentSet::fromWire, EquipmentSet::id);

	public EquipmentSet {
		if (id < MIN_ID || id > MAX_ID) {
			throw new IllegalArgumentException(
					"equipment set id must be in [" + MIN_ID + ", " + MAX_ID + "], was " + id);
		}
	}

	private static DataResult<EquipmentSet> decode(Integer id) {
		if (id == null || id < MIN_ID || id > MAX_ID) {
			return DataResult.error(() -> "equipment set id out of range: " + id);
		}
		return DataResult.success(new EquipmentSet(id));
	}

	private static EquipmentSet fromWire(Integer id) {
		if (id == null || id < MIN_ID || id > MAX_ID) {
			throw new DecoderException("invalid equipment set id " + id);
		}
		return new EquipmentSet(id);
	}

	public static Optional<EquipmentSet> of(ItemStack stack) {
		return Optional.ofNullable(stack.get(G2Components.EQUIPMENT_SET));
	}

	public void setOn(ItemStack stack) {
		stack.set(G2Components.EQUIPMENT_SET, this);
	}
}
