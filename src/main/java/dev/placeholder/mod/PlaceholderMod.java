package dev.placeholder.mod;

import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Common (logical client and server) entrypoint.
 *
 * <p>This class intentionally contains no gameplay logic. It exists so that the
 * build, the entrypoint wiring and the test harness can be verified before the
 * mod design plan is available.
 */
public final class PlaceholderMod implements ModInitializer {
	public static final String MOD_ID = "placeholder_mod";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		LOGGER.info("[{}] common initializer executed", MOD_ID);
	}

	/**
	 * Builds a namespaced identifier owned by this mod.
	 */
	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
