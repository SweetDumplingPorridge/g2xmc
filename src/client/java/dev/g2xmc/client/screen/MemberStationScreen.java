package dev.g2xmc.client.screen;

import dev.g2xmc.world.camp.MemberStationMenu;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Roster and current outfit. Skin selection is outside the equipment system. */
public final class MemberStationScreen extends TalentScreen implements MenuAccess<MemberStationMenu> {
	private static final Tab[] STATION_TABS = { Tab.CHARACTER };

	private final MemberStationMenu menu;

	public MemberStationScreen(MemberStationMenu menu, Inventory inventory, Component title) {
		super(title, Tab.CHARACTER);
		this.menu = menu;
	}

	int wardrobe(net.minecraft.client.gui.GuiGraphicsExtractor g, int x, int y, int width, int height, int mx, int my) {
		int w = width >= 380 ? 116 : 80;
		int x0 = x + width - w;
		StationArt.panel(g, x0, y, w, height, StationArt.PANEL);
		StationArt.label(g, font, "衣柜  /  " + GrowthUi.characterName(dev.g2xmc.client.ClientProfile.active()),
				x0 + 5, y + 6, w - 10, StationArt.GOLD);
		int size = Math.max(12, Math.min((w - 4) / 4, (height - 18) / 3));
		int bottom = y + height - size * 3;
		if (minecraft.player != null && bottom - y > 54) {
			net.minecraft.client.gui.screens.inventory.InventoryScreen.extractEntityInInventoryFollowsMouse(
					g, x0 + 3, y + 18, x0 + w - 3, bottom - 3,
					Math.min(65, (bottom - y - 24) / 2), .0625f, mx, my, minecraft.player);
		}
		for (int i = 0; i < 12; i++) {
			int u = x0 + w / 2 - size * 2 + i % 4 * size, v = bottom + i / 4 * size;
			var stack = menu.getSlot(i).getItem();
			int offset = (size - 16) / 2;
			StationArt.cell(g, u + offset, v + offset, stack.isEmpty() ? StationArt.LINE : StationArt.GOLD);
			if (!stack.isEmpty()) {
				g.item(stack, u + offset, v + offset);
				if (StationArt.over(mx, my, u, v, size, size)) g.setTooltipForNextFrame(font, stack, mx, my);
			}
		}
		return w + 3;
	}

	void dispatch(String id, int action) {
		if (minecraft.gameMode != null && minecraft.player != null && minecraft.player.containerMenu == menu)
			minecraft.gameMode.handleInventoryButtonClick(menu.containerId, MemberStationMenu.button(id, action));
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
