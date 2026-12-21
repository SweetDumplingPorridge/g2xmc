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
 * The six decoded G2 equipment quality tiers (D114 first slice).
 *
 * <p>The component is data on the item stack, so an equipped/moved/saved item
 * keeps its quality through vanilla persistence and item-stack sync. A stack
 * without the component has no quality, which is the pre-existing behaviour:
 * none of the current stats, prices, affixes or drops read it yet.
 *
 * <p>The wire codes are the decoded 0-based quality values
 * ({@code LV_1_bad} .. {@code LV_6_forget}); unknown ids/codes are rejected by
 * both codecs, while an absent component is legal and stays absent.
 */
public enum EquipmentQuality {
	BAD("bad", "劣质", 0, 0xCCCCCC),
	NORMAL("normal", "普通", 1, 0x0ECC0F),
	GOOD("good", "优良", 2, 0x0841CC),
	VERY_GOOD("very_good", "精良", 3, 0xCC1A7D),
	EPIC("epic", "史诗", 4, 0xCC6108),
	FORGET("forget", "遗物", 5, 0xCC0909);

	public static final Codec<EquipmentQuality> CODEC = Codec.STRING.comapFlatMap(
			EquipmentQuality::decode,
			EquipmentQuality::id);
	public static final StreamCodec<ByteBuf, EquipmentQuality> STREAM_CODEC =
			ByteBufCodecs.<EquipmentQuality>idMapper(EquipmentQuality::byCodeOrThrow, EquipmentQuality::code);

	private final String id;
	private final String display;
	private final int code;
	private final int color;

	EquipmentQuality(String id, String display, int code, int color) {
		this.id = id;
		this.display = display;
		this.code = code;
		this.color = color;
	}

	public String id() {
		return id;
	}

	public String display() {
		return display;
	}

	public String translationKey() {
		return "tooltip.g2xmc.gear.quality." + id;
	}

	/** The decoded 0-based quality value / wire code. */
	public int code() {
		return code;
	}

	/** The decoded {@code STR_EQ_LV_color} RGB color (opaque, 0xRRGGBB). */
	public int color() {
		return color;
	}

	public static EquipmentQuality byId(String id) {
		for (EquipmentQuality quality : values()) {
			if (quality.id.equals(id)) {
				return quality;
			}
		}
		return null;
	}

	public static EquipmentQuality byCode(int code) {
		for (EquipmentQuality quality : values()) {
			if (quality.code == code) {
				return quality;
			}
		}
		return null;
	}

	private static EquipmentQuality byCodeOrThrow(int code) {
		EquipmentQuality quality = byCode(code);
		if (quality == null) {
			throw new DecoderException("unknown equipment quality code " + code);
		}
		return quality;
	}

	private static DataResult<EquipmentQuality> decode(String id) {
		EquipmentQuality quality = byId(id);
		return quality == null
				? DataResult.error(() -> "unknown equipment quality: " + id)
				: DataResult.success(quality);
	}

	/** The quality on this stack, or empty for an item that never had the component. */
	public static Optional<EquipmentQuality> of(ItemStack stack) {
		return Optional.ofNullable(stack.get(G2Components.QUALITY));
	}

	/** Writes this quality onto the stack (overwrites any previous value). */
	public void setOn(ItemStack stack) {
		stack.set(G2Components.QUALITY, this);
	}
}
