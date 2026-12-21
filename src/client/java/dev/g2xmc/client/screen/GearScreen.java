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
	private static final int INK = 0xFFF4EFE5;
	private static final int SUB = 0xFFBAC4C4;
	private static final int AMBER = 0xFFFFB856;
	private static final int FACE = 0xF5151B20;
	private static final int TRACK = 0xFF384349;
	private static final int INNER = 0xFF20282D;
	private static final int STATUS_Y = 60;
	private static final int BACKPACK_W = 48;
	private static final int BACKPACK_H = 14;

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
		super(menu, inventory, title);
	}

	private int panelX() {
		return (width - GearMenu.PANEL_W) / 2;
	}

	private int panelY() {
		return (height - GearMenu.PANEL_H) / 2;
	}

	private void frame(GuiGraphicsExtractor g, int x, int y) {
		g.fill(x - 1, y - 1, x + 17, y + 17, TRACK);
		g.fill(x, y, x + 16, y + 16, INNER);
	}

	private void drawPanel(GuiGraphicsExtractor g) {
		int px = panelX();
		int py = panelY();
		g.fill(0, 0, width, height, 0x8E060B10);
		g.fill(px, py, px + GearMenu.PANEL_W, py + GearMenu.PANEL_H, FACE);
		g.fill(px, py, px + 3, py + 14, AMBER);
		g.fill(px + 8, py + 17, px + GearMenu.PANEL_W - 8, py + 18, TRACK);

		for (int i = 0; i < GearMenu.GEAR_SLOTS; i++) {
			frame(g,
					px + GearMenu.GEAR_X + i % 6 * GearMenu.SLOT,
					py + GearMenu.GEAR_Y + i / 6 * GearMenu.SLOT);
		}
		for (int i = 0; i < GearMenu.MAIN_SLOTS; i++) {
			frame(g,
					px + GearMenu.INV_X + i % 9 * GearMenu.SLOT,
					py + GearMenu.INV_Y + i / 9 * GearMenu.SLOT);
		}
		for (int i = 0; i < 9; i++) {
			frame(g, px + GearMenu.INV_X + i * GearMenu.SLOT, py + GearMenu.HOTBAR_Y);
		}
		g.fill(px + 8, py + 57, px + GearMenu.PANEL_W - 8, py + 58, TRACK);
	}

	private String clip(Component label, int available) {
		String value = label.getString();
		return font.width(value) <= available
				? value
				: font.plainSubstrByWidth(value, Math.max(0, available));
	}

	private int gearSlotAt(int localX, int localY) {
		int gridW = 6 * GearMenu.SLOT;
		int gridH = 2 * GearMenu.SLOT;
		if (localX < GearMenu.GEAR_X || localX >= GearMenu.GEAR_X + gridW
				|| localY < GearMenu.GEAR_Y || localY >= GearMenu.GEAR_Y + gridH) {
			return -1;
		}
		int col = (localX - GearMenu.GEAR_X) / GearMenu.SLOT;
		int row = (localY - GearMenu.GEAR_Y) / GearMenu.SLOT;
		return row * 6 + col;
	}

	private int backpackX() {
		return panelX() + GearMenu.PANEL_W - 8 - BACKPACK_W;
	}

	private int backpackY() {
		return panelY() + STATUS_Y - 2;
	}

	private boolean backpackAt(double mouseX, double mouseY) {
		int x = backpackX();
		int y = backpackY();
		return mouseX >= x && mouseX < x + BACKPACK_W
				&& mouseY >= y && mouseY < y + BACKPACK_H;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == 0 && backpackAt(event.x(), event.y())) {
			if (minecraft.gameMode != null && menu.getCarried().isEmpty()) {
				minecraft.gameMode.handleInventoryButtonClick(menu.containerId, GearMenu.OPEN_STORAGE);
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		drawPanel(g);
		super.extractRenderState(g, mouseX, mouseY, delta);

		int slot = gearSlotAt(mouseX - panelX(), mouseY - panelY());
		String suffix = slot >= 0 ? "slot." + SLOT_KEYS[slot] : "hint";
		Component status = Component.translatable(KEY + suffix);
		g.text(font, clip(status, GearMenu.PANEL_W - 16 - BACKPACK_W - 6),
				panelX() + 8,
				panelY() + STATUS_Y,
				slot >= 0 ? INK : SUB,
				false);

		int bx = backpackX();
		int by = backpackY();
		g.fill(bx, by, bx + BACKPACK_W, by + BACKPACK_H,
				backpackAt(mouseX, mouseY) ? INK : AMBER);
		String label = Component.translatable("menu.g2xmc.extra").getString();
		g.text(font, label,
				bx + (BACKPACK_W - font.width(label)) / 2, by + 3, FACE, false);
	}
}
