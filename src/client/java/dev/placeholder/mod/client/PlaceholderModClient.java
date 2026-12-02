package dev.placeholder.mod.client;

import dev.placeholder.mod.PlaceholderMod;
import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Client-only entrypoint.
 *
 * <p>Everything that touches rendering, input, screens or other client classes
 * belongs in this source set ({@code src/client/java}), never in
 * {@code src/main/java}. Rendering must go through vanilla abstractions
 * (Blaze3D / GuiGraphics), never raw OpenGL calls, so that the experimental
 * Vulkan backend introduced in 26.2 keeps working.
 */
public final class PlaceholderModClient implements ClientModInitializer {
	private static final Logger LOGGER = LoggerFactory.getLogger(PlaceholderMod.MOD_ID + "/client");

	@Override
	public void onInitializeClient() {
		LOGGER.info("[{}] client initializer executed", PlaceholderMod.MOD_ID);
	}
}
