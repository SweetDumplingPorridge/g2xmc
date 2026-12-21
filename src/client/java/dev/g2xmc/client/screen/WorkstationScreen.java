package dev.g2xmc.client.screen;

import dev.g2xmc.workstation.WorkstationMenu;
import dev.g2xmc.workstation.WorkstationNetwork;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/** Paginated workstation list; labels arrive only through server-synced slot names. */
public final class WorkstationScreen extends AbstractContainerScreen<WorkstationMenu> {
	private static final int PANEL_W = 320;
	private static final int PANEL_H = 210;
	private static final int ENTRY_W = 150;
	private static final int ENTRY_H = 12;
	private static final int INK = 0xFFF4EFE5;
	private static final int SUB = 0xFFBAC4C4;
	private static final int AMBER = 0xFFFFB856;
	private static final int FACE = 0xF5151B20;
	private static final int TRACK = 0xFF384349;
	private static final int DISABLED = 0xFF6B7578;
	private int lastPageTick = -100;
	private int lastApplyTick = -100;

	public WorkstationScreen(WorkstationMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
	}

	private int panelX() { return (width - PANEL_W) / 2; }
	private int panelY() { return (height - PANEL_H) / 2; }
	private int entryX(int slot) { return panelX() + 10 + slot % 2 * 155; }
	private int entryY(int slot) { return panelY() + 28 + slot / 2 * 14; }
	private int prevX() { return panelX() + 10; }
	private int nextX() { return panelX() + PANEL_W - 10 - 88; }
	private int navY() { return panelY() + 180; }
	private boolean fitsPanel() { return width >= PANEL_W && height >= PANEL_H; }

	private ItemStack stack(int slot) {
		return slot < 0 || slot >= WorkstationMenu.PAGE_SIZE
				? ItemStack.EMPTY : menu.getSlot(slot).getItem();
	}

	private int entryAt(double mx, double my) {
		for (int i = 0; i < WorkstationMenu.PAGE_SIZE; i++) {
			int x = entryX(i);
			int y = entryY(i);
			if (mx >= x && mx < x + ENTRY_W && my >= y && my < y + ENTRY_H
					&& !stack(i).isEmpty()) {
				return i;
			}
		}
		return -1;
	}

	private int pageButtonAt(double mx, double my) {
		if (my < navY() || my >= navY() + 18) {
			return 0;
		}
		if (mx >= prevX() && mx < prevX() + 88) {
			return -1;
		}
		if (mx >= nextX() && mx < nextX() + 88) {
			return 1;
		}
		return 0;
	}

	private String clip(Component label, int available) {
		String value = label.getString();
		return font.width(value) <= available ? value
				: font.plainSubstrByWidth(value, Math.max(0, available));
	}

	private void drawButton(GuiGraphicsExtractor g, int x, int y, int w,
			Component label, boolean enabled, boolean hovered) {
		int background = !enabled ? TRACK : hovered ? INK : AMBER;
		int foreground = !enabled ? DISABLED : FACE;
		g.fill(x, y, x + w, y + 18, background);
		String text = clip(label, w - 6);
		g.text(font, text, x + (w - font.width(text)) / 2, y + 5, foreground, false);
	}

	private Component statusMessage() {
		return switch (menu.responseCode()) {
			case WorkstationMenu.RESPONSE_OK ->
					Component.translatable("menu.g2xmc.workstation.status.ok");
			case WorkstationMenu.RESPONSE_FAILED ->
					Component.translatable("menu.g2xmc.workstation.status.failed");
			case WorkstationMenu.RESPONSE_REJECTED ->
					Component.translatable("menu.g2xmc.workstation.status.rejected");
			default -> null;
		};
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		g.fill(0, 0, width, height, 0x8E060B10);
		if (!fitsPanel()) {
			g.text(font, clip(Component.translatable("menu.g2xmc.workstation.small"), width - 8),
					4, height / 2, INK, false);
			return;
		}

		int px = panelX();
		int py = panelY();
		g.fill(px, py, px + PANEL_W, py + PANEL_H, FACE);
		g.fill(px, py, px + 3, py + 14, AMBER);
		g.fill(px + 8, py + 17, px + PANEL_W - 8, py + 18, TRACK);
		g.text(font, clip(title, PANEL_W - 24), px + 10, py + 7, INK, false);

		int hover = entryAt(mouseX, mouseY);
		boolean any = false;
		for (int i = 0; i < WorkstationMenu.PAGE_SIZE; i++) {
			ItemStack item = stack(i);
			if (item.isEmpty()) {
				continue;
			}
			any = true;
			int x = entryX(i);
			int y = entryY(i);
			g.fill(x, y, x + ENTRY_W, y + ENTRY_H, i == hover ? INK : TRACK);
			g.fill(x + 1, y + 1, x + ENTRY_W - 1, y + ENTRY_H - 1, 0xFF20282D);
			g.text(font, clip(item.getHoverName(), ENTRY_W - 8), x + 4, y + 2,
					i == hover ? INK : SUB, false);
		}
		if (!any) {
			Component empty = Component.translatable("menu.g2xmc.workstation.empty");
			String text = clip(empty, PANEL_W - 20);
			g.text(font, text, px + (PANEL_W - font.width(text)) / 2, py + 96, SUB, false);
		}

		Component status = statusMessage();
		if (status != null) {
			g.text(font, clip(status, PANEL_W - 20), px + 10, py + 168, SUB, false);
		}

		int page = menu.page();
		int pages = menu.pages();
		Component previous = Component.translatable("menu.g2xmc.workstation.prev");
		Component next = Component.translatable("menu.g2xmc.workstation.next");
		drawButton(g, prevX(), navY(), 88, previous, page > 0,
				mouseX >= prevX() && mouseX < prevX() + 88
						&& mouseY >= navY() && mouseY < navY() + 18);
		drawButton(g, nextX(), navY(), 88, next, page + 1 < pages,
				mouseX >= nextX() && mouseX < nextX() + 88
						&& mouseY >= navY() && mouseY < navY() + 18);
		Component counter = Component.translatable("menu.g2xmc.workstation.page",
				page + 1, pages);
		String counterText = counter.getString();
		g.text(font, counterText, px + (PANEL_W - font.width(counterText)) / 2,
				navY() + 5, INK, false);
	}

	private void sendPage(int target) {
		if (!fitsPanel() || minecraft.player == null || minecraft.player.containerMenu != menu) {
			return;
		}
		if (target < 0 || target >= menu.pages()
				|| !ClientPlayNetworking.canSend(WorkstationNetwork.Payload.TYPE)) {
			return;
		}
		int now = minecraft.player.tickCount;
		if (now - lastPageTick < 2) {
			return;
		}
		WorkstationNetwork.Payload request = menu.pageRequest(target);
		if (request != null) {
			lastPageTick = now;
			ClientPlayNetworking.send(request);
		}
	}

	private void sendApply(int slot) {
		if (!fitsPanel() || minecraft.player == null || minecraft.player.containerMenu != menu) {
			return;
		}
		if (slot < 0 || slot >= WorkstationMenu.PAGE_SIZE || stack(slot).isEmpty()
				|| !ClientPlayNetworking.canSend(WorkstationNetwork.Payload.TYPE)) {
			return;
		}
		int now = minecraft.player.tickCount;
		if (now - lastApplyTick < 5) {
			return;
		}
		WorkstationNetwork.Payload request = menu.applyRequest(slot);
		if (request != null) {
			lastApplyTick = now;
			ClientPlayNetworking.send(request);
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (minecraft.options.keyInventory.matchesMouse(event)) {
			onClose();
			return true;
		}
		if (!fitsPanel() || event.button() != 0 || doubleClick) {
			return true;
		}
		int nav = pageButtonAt(event.x(), event.y());
		if (nav == -1) {
			sendPage(menu.page() - 1);
		} else if (nav == 1) {
			sendPage(menu.page() + 1);
		} else {
			int slot = entryAt(event.x(), event.y());
			if (slot >= 0) {
				sendApply(slot);
			}
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = event.key();
		if (key == GLFW.GLFW_KEY_ESCAPE || minecraft.options.keyInventory.matches(event)) {
			onClose();
			return true;
		}
		if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_PAGE_UP) {
			sendPage(menu.page() - 1);
			return true;
		}
		if (key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_PAGE_DOWN) {
			sendPage(menu.page() + 1);
			return true;
		}
		return true;
	}

	@Override public boolean keyReleased(KeyEvent event) { return true; }
	@Override public boolean mouseReleased(MouseButtonEvent event) { return true; }
	@Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) { return true; }
	@Override public boolean mouseScrolled(double x, double y, double dx, double dy) { return true; }
}
