package dev.g2xmc.client.screen;

import dev.g2xmc.block.AmmoMenu;
import dev.g2xmc.combat.AmmoKind;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import static dev.g2xmc.client.screen.StationArt.*;

public final class AmmoScreen extends AbstractContainerScreen<AmmoMenu> {
	private static final String[] SLOT = {"主武器", "副武器", "备用武器"};
	private static final String[] ACTION = {"补充一批", "补充单弹匣", "补充至上限", "退弹"};
	public AmmoScreen(AmmoMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

	private int col() { return Math.min(174, (width - 12) / 3); }
	private int start() { return (width - col() * 3) / 2; }
	private int top() { return (height - 214) / 2; }

	@Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float tick) {
		backdrop(g, width, height);
		int span = col(), w = span - 6, y = top();
		int end = start() + span * 3 - 3;
		workshopTabs(g, font, start() + 3, y, span * 3 - 6, false, mx, my);
		for (int i = 0; i < 3; i++) {
			int x = start() + i * span + 3;
			boolean empty = menu.model(i).isEmpty(), infinite = menu.value(i, 2) < 0;
			panel(g, x, y + 24, w, 155, PANEL);
			g.fill(x, y + 24, x + 2, y + 45, empty ? LINE : GOLD);
			label(g, font, "0" + (i + 1) + "   " + SLOT[i], x + 7, y + 30, w - 12, MUTED);
			label(g, font, empty ? "未装备" : Component.translatable("item.g2xmc." + menu.model(i)).getString(),
					x + 7, y + 48, w - 31, INK);
			if (empty) continue;
			g.item(dev.g2xmc.client.CombatHands.model(menu.model(i)), x + w - 22, y + 42);
			int kind = menu.value(i, 4);
			String ammo = kind == 0 ? "标准弹" : AmmoKind.values()[kind].id().toUpperCase(java.util.Locale.ROOT);
			label(g, font, ammo + "   " + menu.value(i, 1) + " / " + (infinite ? "∞" : menu.value(i, 2)),
					x + 7, y + 63, w - 10, INK);
			g.fill(x + 6, y + 78, x + w - 6, y + 80, LINE);
			g.fill(x + 6, y + 78, x + 6 + (infinite ? w - 12 : (w - 12) * menu.value(i, 2) / Math.max(1, menu.value(i, 3))), y + 80, GOLD);
			if (infinite) {
				for (int n = 0; n < 8; n++) {
					int bx = x + w / 2 - 30 + n * 8;
					g.fill(bx, y + 106, bx + 5, y + 121, MUTED);
					g.fill(bx + 1, y + 103, bx + 4, y + 106, MUTED);
					g.fill(bx, y + 122, bx + 5, y + 124, GOLD);
				}
				label(g, font, "无限备弹", x + w / 2 - 20, y + 139, w - 8, GOLD);
				continue;
			}
			for (int a = 0; a < 4; a++) {
				int ay = y + 88 + 22 * a;
				int cost = a == 3 ? 0 : menu.value(i, 6 + a);
				String text = ACTION[a] + (cost <= 0 ? "" : "  -" + cost);
				button(g, font, text, x + 4, ay, w - 8, 19, over(mx, my, x + 4, ay, w - 8, 19), menu.enabled(i, a));
			}
		}
		title(g, font, "SUPPLY  /  LV." + menu.upgrade(), "弹药工坊", start() + 3, y + 190, span + 10);
		String balance = "弹药原料    " + String.format(java.util.Locale.ROOT, "%,d", menu.balance());
		g.text(font, balance, end - font.width(balance), y + 201, INK, false);
	}

	@Override public boolean keyPressed(KeyEvent e) {
		if (e.key() == GLFW.GLFW_KEY_D && minecraft.gameMode != null) {
			minecraft.gameMode.handleInventoryButtonClick(menu.containerId, dev.g2xmc.block.TradeMenu.OPEN);
			return true;
		}
		return super.keyPressed(e);
	}

	@Override public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
		if (e.button() != 0 || twice || minecraft.gameMode == null) return true;
		if (over(e.x(), e.y(), start() + col() * 3 / 2, top(), col() * 3 / 2 - 3, 20)) {
			minecraft.gameMode.handleInventoryButtonClick(menu.containerId, dev.g2xmc.block.TradeMenu.OPEN);
			return true;
		}
		for (int i = 0; i < 3; i++) for (int a = 0; a < 4; a++) {
			if (menu.enabled(i, a) && over(e.x(), e.y(), start() + i * col() + 7, top() + 88 + 22 * a, col() - 14, 19)) {
				minecraft.gameMode.handleInventoryButtonClick(menu.containerId, i * 4 + a);
				return true;
			}
		}
		return true;
	}
}
