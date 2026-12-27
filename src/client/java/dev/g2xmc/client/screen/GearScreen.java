package dev.g2xmc.client.screen;

import dev.g2xmc.equipment.GearMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** 12-slot equipment menu screen. Vanilla slot interaction stays enabled. */
public final class GearScreen extends AbstractContainerScreen<GearMenu> {
	private static final String KEY = "menu.g2xmc.gear.";
	private static final String[] SLOT_KEYS = {
			"gloves",
			"belt",
			"weapon",
			"knife",
			"head",
			"feet",
			"generator",
			"chest",
			"back",
			"paint",
			"legs",
			"charm"
	};

	public GearScreen(GearMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, GearMenu.PANEL_W, GearMenu.PANEL_H);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor g, int mx, int my) {
		// The heading and inventory captions are drawn by the dossier, before slot tooltips.
	}

	private boolean field() { return dev.g2xmc.client.ClientCombat.isActive(); }

	private boolean tabAt(double x, double y) {
		return StationArt.over(x, y, leftPos + 216, topPos + 4, 88, 17);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
		if (event.button() == 0 && menu.proceeds() > 0
				&& StationArt.over(event.x(), event.y(), leftPos + 116, topPos + 4, 97, 17)) {
			if (!twice && minecraft.gameMode != null) {
				minecraft.gameMode.handleInventoryButtonClick(menu.containerId,
						menu.armed() ? GearMenu.SALVAGE : GearMenu.PREVIEW);
			}
			return true;
		}
		if (event.button() == 0 && tabAt(event.x(), event.y())) {
			if (minecraft.gameMode != null && menu.getCarried().isEmpty()) {
				if (field()) {
					onClose();
					CombatBackpackInput.open(minecraft);
				} else minecraft.gameMode.handleInventoryButtonClick(menu.containerId, GearMenu.OPEN_STORAGE);
			}
			return true;
		}
		return super.mouseClicked(event, twice);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
		int x = leftPos, y = topPos;
		StationArt.backdrop(g, width, height);
		StationArt.panel(g, x, y, imageWidth, imageHeight, 0xEF151517);
		g.fill(x + 3, y + 4, x + 113, y + 21, StationArt.GOLD);
		StationArt.label(g, font, title.getString(), x + 11, y + 9, 99, StationArt.BLACK);
		if (menu.proceeds() > 0) {
			StationArt.button(g, font, (menu.armed() ? "确认销毁 +" : "手工拆解 +") + menu.proceeds(),
					x + 116, y + 4, 97, 17, StationArt.over(mx, my, x + 116, y + 4, 97, 17), menu.armed());
		} else StationArt.label(g, font, "01  /  LOADOUT", x + 122, y + 9, 90, StationArt.MUTED);
		StationArt.button(g, font, Component.translatable(field() ? "menu.g2xmc.combat_backpack" :
				"menu.g2xmc.extra").getString(), x + 216, y + 4, 88, 17, tabAt(mx, my), true);
		g.fill(x + 114, y + 27, x + 115, y + 202, StationArt.LINE);
		if (minecraft.player != null) {
			var p = minecraft.player;
			net.minecraft.client.gui.screens.inventory.InventoryScreen.extractEntityInInventoryFollowsMouse(
					g, x + 25, y + 49, x + 89, y + 152, 48, .0625f, mx, my, p);
			StationArt.label(g, font, GrowthUi.characterName(dev.g2xmc.client.ClientProfile.active()),
					x + 9, y + 187, 68, StationArt.INK);
			StationArt.label(g, font, "LV." + menu.characterLevel(),
					x + 76, y + 187, 36, StationArt.GOLD);
			StationArt.label(g, font, p.getName().getString(), x + 123, y + 34, 88, StationArt.INK);
			String hp = "HP " + (int)Math.ceil(p.getHealth()) + "/" + (int)Math.ceil(p.getMaxHealth());
			g.text(font, hp, x + 299 - font.width(hp), y + 34, StationArt.INK, false);
			g.fill(x + 123, y + 47, x + 299, y + 51, StationArt.LINE);
			g.fill(x + 123, y + 47, x + 123 + (int) (176 * Math.clamp(p.getHealth() / p.getMaxHealth(), 0f, 1f)),
					y + 51, 0xFFB83823);
		}
		int focus = -1, used = 0, equipped = 0;
		for (int i = 0; i < menu.slots.size(); i++) {
			var slot = menu.getSlot(i);
			boolean gear = i < GearMenu.GEAR_SLOTS;
			boolean over = StationArt.over(mx, my, x + slot.x - 1, y + slot.y - 1, 18, 18);
			if (gear && over) focus = i;
			if (slot.hasItem()) { if (gear) equipped++; else used++; }
			int accent = slot.hasItem() ? (gear ? 0xFFE06754 : 0xFF699774) : StationArt.LINE;
			StationArt.cell(g, x + slot.x, y + slot.y, over ? StationArt.INK : accent);
		}
		StationArt.label(g, font, "GEAR   " + equipped + " / 12", x + 123, y + 157, 84, StationArt.GOLD);
		StationArt.label(g, font, "PACK   " + used + " / 36", x + 221, y + 157, 83, StationArt.INK);
		g.fill(x + 123, y + 172, x + 300, y + 173, StationArt.LINE);
		String hint = Component.translatable(KEY + (focus >= 0 ? "slot." + SLOT_KEYS[focus] : "hint")).getString();
		StationArt.label(g, font, hint, x + 123, y + 186, 177, focus < 0 ? StationArt.MUTED : StationArt.GOLD);
		super.extractRenderState(g, mx, my, delta);
	}
}
