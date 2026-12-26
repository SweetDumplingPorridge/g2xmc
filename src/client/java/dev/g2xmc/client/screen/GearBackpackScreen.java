package dev.g2xmc.client.screen;

import dev.g2xmc.equipment.GearBackpackMenu;
import dev.g2xmc.player.BackpackStorage;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** 54-slot storage page. Left-click storage takes; right-click inventory stores. */
public final class GearBackpackScreen extends AbstractContainerScreen<GearBackpackMenu> {
	private static final int INK = 0xFFF4EFE5;
	private static final int SUB = 0xFFBAC4C4;
	private static final int AMBER = 0xFFFFB856;
	private static final int WARNING = 0xFFFF9983;
	private static final int FACE = 0xF5151B20;
	private static final int TRACK = 0xFF384349;
	private static final int INNER = 0xFF20282D;

	public GearBackpackScreen(GearBackpackMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, GearBackpackMenu.PANEL_W, GearBackpackMenu.PANEL_H);
	}

	private int panelX() {
		return (width - GearBackpackMenu.PANEL_W) / 2;
	}

	private int panelY() {
		return (height - GearBackpackMenu.PANEL_H) / 2;
	}

	private void frame(GuiGraphicsExtractor g, int x, int y) {
		StationArt.cell(g, x, y, TRACK);
	}

	private void drawPanel(GuiGraphicsExtractor g) {
		int px = panelX();
		int py = panelY();
		StationArt.backdrop(g, width, height);
		if (px > 96) {
			StationArt.title(g, font, "02  /  STORAGE", "扩展背包", px - 90, py + 6, 86);
			g.text(font, "容量   " + menu.capacity(), px - 84, py + 43, AMBER, false);
			g.text(font, "左键   取回", px - 84, py + 68, INK, false);
			g.text(font, "右键   存入", px - 84, py + 83, INK, false);
		}
		g.fill(px, py, px + GearBackpackMenu.PANEL_W, py + GearBackpackMenu.PANEL_H, FACE);
		g.fill(px, py, px + 3, py + 14, AMBER);
		g.fill(px + 8, py + 16, px + GearBackpackMenu.PANEL_W - 8, py + 17, TRACK);

		for (int i = 0; i < GearBackpackMenu.STORAGE_SLOTS; i++) {
			frame(g,
					px + GearBackpackMenu.STORAGE_X + i % 9 * GearBackpackMenu.SLOT,
					py + GearBackpackMenu.STORAGE_Y + i / 9 * GearBackpackMenu.SLOT);
			if (i >= menu.capacity()) {
				int x = px + GearBackpackMenu.STORAGE_X + i % 9 * GearBackpackMenu.SLOT;
				int y = py + GearBackpackMenu.STORAGE_Y + i / 9 * GearBackpackMenu.SLOT;
				g.fill(x, y, x + 16, y + 16, 0xFF48312C);
			}
		}
		for (int i = 0; i < GearBackpackMenu.MAIN_SLOTS; i++) {
			frame(g,
					px + GearBackpackMenu.INV_X + i % 9 * GearBackpackMenu.SLOT,
					py + GearBackpackMenu.INV_Y + i / 9 * GearBackpackMenu.SLOT);
		}
		for (int i = 0; i < 9; i++) {
			frame(g, px + GearBackpackMenu.INV_X + i * GearBackpackMenu.SLOT,
					py + GearBackpackMenu.HOTBAR_Y);
		}
	}

	private String clip(Component label, int available) {
		String value = label.getString();
		return font.width(value) <= available ? value
				: font.plainSubstrByWidth(value, Math.max(0, available));
	}

	private static int storageSlotAt(int localX, int localY) {
		int x0 = localX - GearBackpackMenu.STORAGE_X;
		int y0 = localY - GearBackpackMenu.STORAGE_Y;
		if (x0 < 0 || x0 >= 9 * GearBackpackMenu.SLOT
				|| y0 < 0 || y0 >= 6 * GearBackpackMenu.SLOT) {
			return -1;
		}
		return y0 / GearBackpackMenu.SLOT * 9 + x0 / GearBackpackMenu.SLOT;
	}

	private static int playerSlotAt(int localX, int localY) {
		int x0 = localX - GearBackpackMenu.INV_X;
		if (x0 < 0 || x0 >= 9 * GearBackpackMenu.SLOT) {
			return -1;
		}
		int col = x0 / GearBackpackMenu.SLOT;
		int mainY = localY - GearBackpackMenu.INV_Y;
		if (mainY >= 0 && mainY < 3 * GearBackpackMenu.SLOT) {
			return GearBackpackMenu.PLAYER_START + mainY / GearBackpackMenu.SLOT * 9 + col;
		}
		int hotY = localY - GearBackpackMenu.HOTBAR_Y;
		if (hotY >= 0 && hotY < GearBackpackMenu.SLOT) {
			return GearBackpackMenu.MAIN_END + col;
		}
		return -1;
	}

	private void move(int slot) {
		if (minecraft.gameMode != null && menu.getCarried().isEmpty()) {
			minecraft.gameMode.handleInventoryButtonClick(menu.containerId, slot);
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int lx = (int) event.x() - panelX();
		int ly = (int) event.y() - panelY();
		int storage = storageSlotAt(lx, ly);
		if (storage >= 0) {
			if (event.button() == 0 && !doubleClick) {
				move(storage);
			}
			return true;
		}
		int player = playerSlotAt(lx, ly);
		if (event.button() == 1 && player >= 0) {
			move(player);
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	private void drawHeader(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		int px = panelX();
		int py = panelY();
		String title = Component.translatable("menu.g2xmc.extra").getString() + " " + menu.capacity();
		g.text(font, title, px + 8, py + 5, INK, false);
		int lx = mouseX - px;
		int ly = mouseY - py;
		Component outcome = outcomeText();
		Component status;
		int color;
		if (outcome != null) {
			status = outcome;
			color = WARNING;
		} else {
			status = Component.literal(
					storageSlotAt(lx, ly) >= 0
							? Component.translatable("menu.g2xmc.extra.take").getString()
							: playerSlotAt(lx, ly) >= 0
									? Component.translatable("menu.g2xmc.extra.store").getString()
									: "");
			color = SUB;
		}
		int available = GearBackpackMenu.PANEL_W - 16 - font.width(title) - 6;
		String clipped = clip(status, available);
		g.text(font, clipped, px + GearBackpackMenu.PANEL_W - 8 - font.width(clipped), py + 5, color, false);
	}

	private Component outcomeText() {
		int code = menu.outcomeCode();
		BackpackStorage.Outcome[] outcomes = BackpackStorage.Outcome.values();
		if (code <= 0 || code > outcomes.length) {
			return null;
		}
		return switch (outcomes[code - 1]) {
			case NO_CAPACITY -> Component.translatable("menu.g2xmc.gear_backpack.no_capacity");
			case NO_ROOM -> Component.translatable("menu.g2xmc.gear_backpack.no_room");
			case INVENTORY_FULL -> Component.translatable("menu.g2xmc.combat_backpack.pickup.inventory_full");
			case LOCKED_IN_COMBAT -> Component.translatable("menu.g2xmc.gear_backpack.combat");
			case EMPTY_SOURCE, EMPTY_STORAGE -> Component.translatable("menu.g2xmc.gear_backpack.empty");
			case INVALID_SLOT, INVALID_SOURCE, NO_PLAYER -> Component.translatable("menu.g2xmc.gear_backpack.invalid");
			case STORED, WITHDRAWN -> null;
		};
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		drawPanel(g);
		drawHeader(g, mouseX, mouseY);
		super.extractRenderState(g, mouseX, mouseY, delta);
	}
}
