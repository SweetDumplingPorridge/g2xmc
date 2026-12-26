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

/** Two mirrored inventories. Explicit transfers do not share the destruction action. */
public final class DisassemblyScreen extends AbstractContainerScreen<DisassemblyMenu> {
	private static final int PANEL_W = DisassemblyLayout.PANEL_W;
	private static final int PANEL_H = DisassemblyLayout.PANEL_H;
	private static final int INK = 0xFFF4EFE5;
	private static final int SUB = 0xFFBAC4C4;
	private static final int AMBER = 0xFFFFB856;
	private static final int FACE = 0xF5151B20;
	private static final int TRACK = 0xFF384349;
	private int lastRequestTick = -100;
	private boolean showPack;

	private int packX() { return panelX() + (width >= 438 ? PANEL_W + 12 : 0); }
	private boolean packOnly() { return width < 438 && showPack; }
	private int packAt(double x, double y) {
		if (width < 438 && !showPack) return -1;
		for (int i = 0; i < 36; i++) {
			if (StationArt.over(x, y, packX() + 17 + i % 9 * 20,
					panelY() + 53 + i / 9 * 20 + (i >= 27 ? 8 : 0), 16, 16)) return (i + 9) % 36;
		}
		return -1;
	}

	public DisassemblyScreen(DisassemblyMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
	}

	private int panelX() { return (width - (width >= 438 ? PANEL_W * 2 + 12 : PANEL_W)) / 2; }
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
		StationArt.backdrop(g, width, height);
		if (!fitsPanel()) {
			g.text(font, clip(Component.translatable("menu.g2xmc.disassembly.small"), width - 8),
					4, height / 2, INK, false);
			return;
		}
		StationArt.panel(g, px, py, PANEL_W, PANEL_H, 0xFF301F21);
		if (py >= 30) {
			StationArt.title(g, font, "02  /  DISASSEMBLY", "物品拆解", px, py - 28, PANEL_W);
		}
		if (width < 438) {
			StationArt.button(g, font, showPack ? "返回拆解机" : "从背包放入", px, py + PANEL_H + 3, PANEL_W, 16,
					StationArt.over(mouseX, mouseY, px, py + PANEL_H + 3, PANEL_W, 16), true);
		}
		if (width >= 438 || showPack) {
			int rx = packX();
			StationArt.panel(g, rx, py, PANEL_W, PANEL_H, StationArt.PANEL);
			StationArt.title(g, font, "INVENTORY", "随身背包   /   点击放入可拆物", rx + 15, py + 10, PANEL_W - 20);
			for (int i = 0; i < 36; i++) {
				int x = rx + 17 + i % 9 * 20, y = py + 53 + i / 9 * 20 + (i >= 27 ? 8 : 0);
				var item = menu.getSlot(DisassemblyMenu.SLOTS + (i + 9) % 36).getItem();
				StationArt.cell(g, x, y, dev.g2xmc.player.RecycleAmount.of(item) > 0 ? AMBER : StationArt.LINE);
				if (item.isEmpty()) continue;
				g.item(item, x, y);
				g.itemDecorations(font, item, x, y);
				if (StationArt.over(mouseX, mouseY, x, y, 16, 16)) g.setTooltipForNextFrame(font, item, mouseX, mouseY);
			}
		}
		if (packOnly()) return;
		int next = -1;
		for (int i = 0; i < DisassemblyMenu.SLOTS; i++) {
			if (dev.g2xmc.player.RecycleAmount.of(stack(i)) > 0) { next = i; break; }
		}
		g.fill(px, py, px + 3, py + 14, AMBER);
		g.fill(px + 8, py + 17, px + PANEL_W - 8, py + 18, TRACK);
		g.text(font, clip(title, PANEL_W - 18), px + 9, py + 6, INK, false);
		int hover = slotAt(mouseX, mouseY);
		for (int i = 0; i < DisassemblyMenu.SLOTS; i++) {
			int sx = slotX(i), sy = slotY(i);
			int border = i == hover ? INK : i == next ? AMBER : 0xFF73474A;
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
				next < 0 ? SUB : hoverAction ? INK : 0xFFEBA094);
		Component action = Component.translatable("menu.g2xmc.disassembly.action");
		if (next >= 0) action = Component.literal("拆解 1 件   /   基础 +" + dev.g2xmc.player.RecycleAmount.of(stack(next)));
		g.text(font, clip(action, actionW() - 4),
				actionX() + (actionW() - font.width(action)) / 2, actionY() + 5, FACE, false);
		Component status = statusMessage();
		if (status == null) status = Component.literal("点击取回整组   /   金框为下一件");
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
		if (doubleClick) return true;
		if (width < 438 && StationArt.over(event.x(), event.y(), panelX(), panelY() + PANEL_H + 3, PANEL_W, 16)) {
			showPack = !showPack;
			return true;
		}
		int pack = packAt(event.x(), event.y());
		int index = pack >= 0 ? DisassemblyMenu.SLOTS + pack : packOnly() ? -1 : slotAt(event.x(), event.y());
		if (index >= 0 && minecraft.gameMode != null && menu.getSlot(index).hasItem()) {
			minecraft.gameMode.handleInventoryButtonClick(menu.containerId, index);
		} else if (!packOnly() && actionAt(event.x(), event.y())) send();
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
