package dev.g2xmc.player;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.g2xmc.registry.G2Components;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * Per-item disassembly recycle amount (D129 first slice).
 *
 * <p>Stored on the item stack as data. A missing component means zero (skip,
 * no deduction); a component with amount 0 is also skipped. Tests stamp this
 * component on fixture stacks so test values stay separate from any future
 * decoded item-definition table; no production item is stamped by this slice.
 */
public record RecycleAmount(long amount) {
	public static final Codec<RecycleAmount> CODEC = Codec.LONG.comapFlatMap(
			RecycleAmount::decode,
			RecycleAmount::amount);
	public static final StreamCodec<io.netty.buffer.ByteBuf, RecycleAmount> STREAM_CODEC =
			ByteBufCodecs.VAR_LONG.map(RecycleAmount::fromWire, RecycleAmount::amount);

	public RecycleAmount {
		if (amount < 0) {
			throw new IllegalArgumentException("recycle amount must be >= 0, was " + amount);
		}
	}

	private static DataResult<RecycleAmount> decode(Long value) {
		if (value == null || value < 0) {
			return DataResult.error(() -> "recycle amount must be >= 0, was " + value);
		}
		return DataResult.success(new RecycleAmount(value));
	}

	private static RecycleAmount fromWire(Long value) {
		if (value == null || value < 0) {
			throw new DecoderException("invalid recycle amount " + value);
		}
		return new RecycleAmount(value);
	}

	/** The configured amount on this stack, or zero when absent. */
	public static long of(ItemStack stack) {
		RecycleAmount amount = stack == null || stack.isEmpty()
				? null : stack.get(G2Components.RECYCLE_AMOUNT);
		return amount == null ? 0L : amount.amount();
	}

	public void setOn(ItemStack stack) {
		stack.set(G2Components.RECYCLE_AMOUNT, this);
	}
}
