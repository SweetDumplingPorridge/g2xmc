package dev.g2xmc.workstation;

import dev.g2xmc.client.screen.WorkstationScreen;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.gui.screens.MenuScreens;

/** Client screen registration kept out of common code. */
public final class WorkstationClient implements ClientModInitializer {
	private static boolean initialized;

	@Override
	public void onInitializeClient() {
		init();
	}

	/**
	 * Idempotent so the client entrypoint may call it directly without a second
	 * menu-screen registration when the mod entrypoint list also names this
	 * initializer.
	 */
	public static void init() {
		if (initialized) {
			return;
		}
		initialized = true;
		MenuScreens.register(WorkstationMenu.TYPE, WorkstationScreen::new);
	}
}
