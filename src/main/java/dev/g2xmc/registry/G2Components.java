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

	/** Quality tier of a loot item, 0..5. */
	public static final DataComponentType<Integer> QUALITY = Registry.register(
			net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_TYPE,
			G2xmc.id("quality"),
			DataComponentType.<Integer>builder()
					.persistent(Codec.INT)
					.networkSynchronized(ByteBufCodecs.VAR_INT)
					.build());

	private G2Components() {
	}

	public static void init() {
		// Force class initialisation so the registry entries above are created.
	}
}
