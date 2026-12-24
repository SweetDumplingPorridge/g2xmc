package dev.g2xmc.client.screen;

import dev.g2xmc.world.camp.MemberStationMenu;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Station screen: shows only character selection and switch confirmation. */
public final class MemberStationScreen extends TalentScreen implements MenuAccess<MemberStationMenu> {
	private static final Tab[] STATION_TABS = { Tab.CHARACTER };

	private final MemberStationMenu menu;

	public MemberStationScreen(MemberStationMenu menu, Inventory inventory, Component title) {
		super(title, Tab.CHARACTER);
		this.menu = menu;
	}

	public static void register() {
		MenuScreens.register(MemberStationMenu.TYPE, MemberStationScreen::new);
	}

	@Override
	protected Tab[] tabs() {
		return STATION_TABS;
	}

	@Override
	public MemberStationMenu getMenu() {
		return menu;
	}

	@Override
	public void onClose() {
		if (this.minecraft != null && this.minecraft.player != null
				&& this.minecraft.player.containerMenu == menu) {
			this.minecraft.player.closeContainer();
		}
		super.onClose();
	}
}
