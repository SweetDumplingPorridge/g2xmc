package dev.g2xmc.workstation;

import dev.g2xmc.block.CommissionBoard;
import dev.g2xmc.block.PersonalStorage;
import dev.g2xmc.equipment.GearWorkbenchActions;
import net.fabricmc.api.ModInitializer;

/** Common initialisation for the six routed workstations. */
public final class WorkstationBootstrap implements ModInitializer {
	private static boolean initialized;

	@Override
	public void onInitialize() {
		init();
	}

	/**
	 * Idempotent so the common entrypoint may call it directly without a second
	 * registration when the mod entrypoint list also names this initializer.
	 */
	public static void init() {
		if (initialized) {
			return;
		}
		initialized = true;
		// Persistent attachments must exist before player data is loaded.
		PersonalStorage.init();
		CommissionBoard.init();
		Induction.init();
		WorkstationMenu.init();
		WorkstationNetwork.init();
		WorkstationBlocks.init();
		GearWorkbenchActions.init();
	}
}
