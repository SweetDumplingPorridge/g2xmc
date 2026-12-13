package dev.g2xmc.registry;

import com.mojang.serialization.Codec;
import dev.g2xmc.G2xmc;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;

/** Data components owned by this mod. */
public final class G2Components {
	/** Rounds currently loaded in a gun's magazine. */
	public static final DataComponentType<Integer> MAGAZINE = Registry.register(
			net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_TYPE,
			G2xmc.id("magazine"),
			DataComponentType.<Integer>builder()
					.persistent(Codec.INT)
					.networkSynchronized(ByteBufCodecs.VAR_INT)
					.build());

	/**
	 * Rounds held in reserve for one gun.
	 *
	 * <p>Stored on the gun stack, not in the profile, so a reserve is per weapon
	 * instance: two identical guns (the dual-wield case) each keep their own
	 * reserve, exactly as PLAN.md section 8.5 requires. A stack without the
	 * component has an empty reserve, and the ammo press is what fills it.
	 */
	public static final DataComponentType<Integer> RESERVE = Registry.register(
			net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_TYPE,
			G2xmc.id("reserve"),
			DataComponentType.<Integer>builder()
					.persistent(Codec.INT)
					.networkSynchronized(ByteBufCodecs.VAR_INT)
					.build());

	// The quality data component used to be registered here but was never read or
	// written by any code path (review §2.3). It is removed until the loot/quality
	// system actually consumes it, so the registry does not advertise a component
	// that does nothing. See DECISIONS D38.

	/**
	 * Stat points granted by an equipped item (stat id -> points).
	 *
	 * <p>Equipment in this mod grants stat points instead of armour: the defensive
	 * part of those points converts to armour through VIT, so a piece cannot
	 * double-dip. See DECISIONS D46.
	 */
	public static final DataComponentType<java.util.Map<String, Integer>> STAT_POINTS = Registry.register(
			net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_TYPE,
			G2xmc.id("stat_points"),
			DataComponentType.<java.util.Map<String, Integer>>builder()
					.persistent(StatPointsCodec.CODEC)
					.networkSynchronized(StatPointsCodec.STREAM_CODEC)
					.build());

	/**
	 * Attachments mounted on one gun: at most one muzzle and one optic.
	 *
	 * <p>Stored on the gun stack (not in the profile) for the same reason as the
	 * magazine and the reserve: the rack keeps two identical guns apart, and a gun
	 * handed to another player carries its own attachments. An absent component
	 * means "no attachments", which resolves to the pre-S4 numbers — see
	 * {@link dev.g2xmc.attachment.WeaponAttachments#EMPTY} and DECISIONS D89.
	 */
	public static final DataComponentType<dev.g2xmc.attachment.WeaponAttachments> ATTACHMENTS = Registry.register(
			net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_TYPE,
			G2xmc.id("attachments"),
			DataComponentType.<dev.g2xmc.attachment.WeaponAttachments>builder()
					.persistent(dev.g2xmc.attachment.WeaponAttachments.CODEC)
					.networkSynchronized(dev.g2xmc.attachment.WeaponAttachments.STREAM_CODEC)
					.build());

	private G2Components() {
	}

	public static void init() {
		// Force class initialisation so the registry entries above are created.
	}
}
