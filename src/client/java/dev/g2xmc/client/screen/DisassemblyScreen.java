package dev.g2xmc.client.screen;

import java.util.Locale;

import dev.g2xmc.player.Disassembly;
import dev.g2xmc.player.DisassemblyLayout;
import dev.g2xmc.player.DisassemblyMenu;
import dev.g2xmc.player.DisassemblyNetwork;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/** Read-only machine-container workstation screen (D123/D130/D131). */
public final class DisassemblyScreen extends AbstractContainerScreen<DisassemblyMenu> {
	private static final int PANEL_W = DisassemblyLayout.PANEL_W;
	private static final int PANEL_H = DisassemblyLayout.PANEL_H;
	private static final int INK = 0xFFF4EFE5;
	private static final int SUB = 0xFFBAC4C4;
	private static final int AMBER = 0xFFFFB856;
	private static final int FACE = 0xF5151B20;
	private static final int TRACK = 0xFF384349;
	private int lastRequestTick = -100;

	public DisassemblyScreen(DisassemblyMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
	}

	private int panelX() { return (width - PANEL_W) / 2; }
	private int panelY() { return (height - PANEL_H) / 2; }
	private int slotX(int i) { return panelX() + 16 + i % 9 * 20; }
	private int slotY(int i) { return panelY() + (i < 9 ? 120 : 52 + (i - 9) / 9 * 20); }
	private int actionX() { return panelX() + 16; }
	private int actionY() { return panelY() + 28; }
	private int actionW() { return PANEL_W - 32; }
	private int actionH() { return 18; }
	private boolean fitsPanel() { return DisassemblyLayout.fitsPanel(width, height); }

	private int slotAt(double mx, double my) {
		for (int i = 0; i < DisassemblyMenu.SLOTS; i++) {
			int sx = slotX(i), sy = slotY(i);
			if (mx >= sx && mx < sx + 19 && my >= sy && my < sy + 19) return i;
		}
		return -1;
	}

	private boolean actionAt(double mx, double my) {
		return mx >= actionX() && mx < actionX() + actionW()
				&& my >= actionY() && my < actionY() + actionH();
	}

	private ItemStack stack(int i) {
		return i < 0 || i >= DisassemblyMenu.SLOTS ? ItemStack.EMPTY : menu.getSlot(i).getItem();
	}

	private String clip(Component label, int available) {
		String value = label.getString();
		return font.width(value) <= available ? value : font.plainSubstrByWidth(value, Math.max(0, available - font.width("…"))) + "…";
	}

	private Component statusMessage() {
		int code = menu.responseCode();
		if (code <= 0) return null;
		Disassembly.Status[] values = Disassembly.Status.values();
		if (code > values.length) return Component.translatable("menu.g2xmc.disassembly.status.unavailable");
		return Component.translatable("menu.g2xmc.disassembly.status."
				+ values[code - 1].name().toLowerCase(Locale.ROOT));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		int px = panelX(), py = panelY();
		g.fill(0, 0, width, height, 0x8E060B10);
		if (!fitsPanel()) {
			g.text(font, clip(Component.translatable("menu.g2xmc.disassembly.small"), width - 8),
					4, height / 2, INK, false);
			return;
		}
		g.fill(px, py, px + PANEL_W, py + PANEL_H, FACE);
		g.fill(px, py, px + 3, py + 14, AMBER);
		g.fill(px + 8, py + 17, px + PANEL_W - 8, py + 18, TRACK);
		g.text(font, clip(title, PANEL_W - 18), px + 9, py + 6, INK, false);
		int hover = slotAt(mouseX, mouseY);
		for (int i = 0; i < DisassemblyMenu.SLOTS; i++) {
			int sx = slotX(i), sy = slotY(i);
			int border = i == hover ? INK : TRACK;
			g.fill(sx, sy, sx + 19, sy + 19, border);
			g.fill(sx + 1, sy + 1, sx + 18, sy + 18, 0xFF20282D);
			ItemStack item = stack(i);
			if (!item.isEmpty()) {
				g.item(item, sx + 1, sy + 1);
				g.itemDecorations(font, item, sx + 1, sy + 1);
			}
		}
		boolean hoverAction = actionAt(mouseX, mouseY);
		g.fill(actionX(), actionY(), actionX() + actionW(), actionY() + actionH(),
				hoverAction ? INK : AMBER);
		Component action = Component.translatable("menu.g2xmc.disassembly.action");
		g.text(font, clip(action, actionW() - 4),
				actionX() + (actionW() - font.width(action)) / 2, actionY() + 5, FACE, false);
		Component status = statusMessage();
		if (status != null) {
			g.text(font, clip(status, PANEL_W - 32), actionX(), panelY() + 148, SUB, false);
		}
		if (hover >= 0 && !stack(hover).isEmpty()) {
			g.setTooltipForNextFrame(font, stack(hover), mouseX, mouseY);
		}
	}

	private void send() {
		if (!fitsPanel()) return;
		if (minecraft.player == null || minecraft.player.containerMenu != menu) return;
		int now = minecraft.player.tickCount;
		if (now - lastRequestTick < 5 || !ClientPlayNetworking.canSend(DisassemblyNetwork.Payload.TYPE)) return;
		// The server processes the first recyclable machine slot; the request's
		// slot field is a valid index it ignores, not a player selection.
		DisassemblyNetwork.Payload request = menu.disassembleRequest(0);
		if (request != null) {
			lastRequestTick = now;
			ClientPlayNetworking.send(request);
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (minecraft.options.keyInventory.matchesMouse(event)) {
			onClose();
			return true;
		}
		if (!fitsPanel() || event.button() != 0) return true;
		if (actionAt(event.x(), event.y()) && !doubleClick) {
			send();
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == GLFW.GLFW_KEY_ESCAPE || minecraft.options.keyInventory.matches(event)) {
			onClose();
			return true;
		}
		if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
			send();
			return true;
		}
		return true;
	}

	@Override public boolean keyReleased(KeyEvent event) { return true; }
	@Override public boolean mouseReleased(MouseButtonEvent event) { return true; }
	@Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) { return true; }
	@Override public boolean mouseScrolled(double x, double y, double dx, double dy) { return true; }
}
