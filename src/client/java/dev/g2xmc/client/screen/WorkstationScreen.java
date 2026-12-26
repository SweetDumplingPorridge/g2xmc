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

import static dev.g2xmc.client.screen.StationArt.*;

/** A selection only previews a quote. Confirmation always uses its original server revision. */
public final class WorkstationScreen extends AbstractContainerScreen<WorkstationMenu> {
	private static final String[] GROUPS = {"MARKET", "STORAGE", "RESET", "RESEARCH", "ARMOR", "DAILY"};
	private int lastPageTick = -100, lastApplyTick = -100;
	private int selected = -1, revision = -1;
	private final java.util.List<dev.g2xmc.data.AttachmentRules.Entry> parts =
			java.util.List.copyOf(dev.g2xmc.data.AttachmentRules.entries());

	public WorkstationScreen(WorkstationMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
	}

	private int span() { return Math.min(width - 12, 576); }
	private int high() { return Math.min(height - 14, 324); }
	private int left() { return (width - span()) / 2; }
	private int top() { return (height - high()) / 2; }
	private boolean fitsPanel() { return width >= 312 && height >= 218; }
	private boolean tasks() { return menu.stationKind() == WorkstationMenu.BOARD; }
	private boolean lab() { return menu.stationKind() == WorkstationMenu.WEAPON; }
	private int listWidth() { return tasks() ? span() / 3 : span() * 3 / 5; }
	private int cols() { return tasks() ? 1 : lab() ? (span() >= 470 ? 4 : 3) : 2; }
	private int cellW() { return listWidth() / cols(); }
	private int cellH() { return (high() - 66) / (tasks() ? 7 : lab() ? (20 + cols() - 1) / cols() : 10); }
	private int listX() { return left() + span() - listWidth(); }
	private int entryX(int i) { return listX() + i % cols() * cellW(); }
	private int entryY(int i) { return top() + 34 + i / cols() * cellH(); }
	private int navY() { return top() + high() - 20; }
	private ItemStack stack(int i) {
		return i >= 0 && i < WorkstationMenu.PAGE_SIZE ? menu.getSlot(i).getItem() : ItemStack.EMPTY;
	}
	private boolean inside(double x, double y, int i) {
		return over(x, y, entryX(i), entryY(i), cellW() - 2, cellH() - 1);
	}
	private int detailWidth() { return span() - listWidth() - 7; }
	private boolean confirm(double x, double y) {
		return over(x, y, left() + 7, navY() - 28, detailWidth() - 14, 21);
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
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
		backdrop(g, width, height);
		if (!fitsPanel()) {
			g.text(font, Component.translatable("menu.g2xmc.workstation.small"), 4, height / 2, INK, false);
			return;
		}
		if (revision != menu.quoteRevision()) {
			selected = -1;
			revision = menu.quoteRevision();
		}
		int x = left(), y = top(), w = detailWidth();
		int kind = menu.stationKind();
		title(g, font, kind < 0 || kind >= GROUPS.length ? "..." : GROUPS[kind] + "   /   0" + (kind + 1),
				this.title.getString(), x, y, w);
		Component status = statusMessage();
		if (status != null) label(g, font, status.getString(), listX(), y + 10, listWidth(), GOLD);
		else if (lab()) label(g, font, "武器改造    /    部件研发", listX(), y + 10, listWidth(), GOLD);
		int hover = -1, first = -1;
		for (int i = 0; i < WorkstationMenu.PAGE_SIZE; i++) {
			if (stack(i).isEmpty()) continue;
			if (first < 0) first = i;
			int u = entryX(i), v = entryY(i), cw = cellW() - 2, ch = cellH() - 1;
			if (inside(mx, my, i)) hover = i;
			boolean focus = i == selected || i == hover;
			String caption = stack(i).getHoverName().getString();
			int row = menu.page() * WorkstationMenu.PAGE_SIZE + i - menu.partsStart();
			boolean part = lab() && row >= 0 && row < parts.size();
			int progress = menu.taskProgress(i);
			int base = tasks() ? (progress == 100 ? 0xFF483724 : progress < 0 ? LINE : 0xFF34232B) : PANEL;
			panel(g, u, v, cw, ch, focus ? GOLD : base);
			g.fill(u, v, u + 2, v + ch, focus ? INK : tasks() || part ? GOLD : LINE);
			int color = focus ? BLACK : INK;
			if (tasks()) {
				int end = caption.indexOf(" · ");
				if (end >= 0) caption = caption.substring(caption.indexOf('：') + 1, end);
				if (progress >= 0) {
					g.fill(u + 3, v + ch - 2, u + cw, v + ch - 1, LINE);
					g.fill(u + 3, v + ch - 2, u + 3 + (cw - 3) * Math.min(progress, 100) / 100, v + ch - 1,
							focus ? BLACK : progress > 100 ? MUTED : GOLD);
				}
			}
			if (part) {
				var entry = parts.get(row);
				caption = entry.displayName();
				if (ch >= 26) label(g, font, entry.techPrice() + " RP", u + 5, v + ch - 12, cw - 8, focus ? BLACK : GOLD);
			}
			label(g, font, caption, u + 5, v + (part && ch >= 26 ? 4 : (ch - 8) / 2), cw - 8, color);
		}
		int preview = selected >= 0 ? selected : hover >= 0 ? hover : first;
		panel(g, x, y + 34, w, high() - 61, tasks() ? 0xFF271A20 : PANEL);
		g.fill(x + 6, y + 31, x + w / 2, y + 35, GOLD);
		if (preview >= 0) {
			String full = stack(preview).getHoverName().getString();
			String[] sections = full.split(" · 奖励 ", 2);
			int progress = menu.taskProgress(preview);
			boolean daily = progress >= 0;
			label(g, font, daily ? "任务目标" : lab() ? "部件详情" : "操作详情", x + 8, y + 43, w - 16, GOLD);
			if (daily && w >= 172) {
				int fx = x + w - 36;
				panel(g, fx, y + 39, 26, 23, BLACK);
				g.fill(fx + 6, y + 39, fx + 20, y + 48, MUTED);
				g.fill(fx + 15, y + 40, fx + 18, y + 47, BLACK);
				g.fill(fx + 4, y + 53, fx + 22, y + 61, LINE);
			}
			int yy = wrap(g, sections[0], x + 8, y + 64, w - 16, INK);
			if (daily && sections.length == 2) {
				yy = Math.max(yy, y + high() / 3);
				g.fill(x + 8, yy + 3, x + w - 8, yy + 5, LINE);
				g.fill(x + 8, yy + 3, x + 8 + (w - 16) * Math.min(100, progress) / 100, yy + 5, GOLD);
				wrap(g, "任务报酬  /  " + sections[1], x + 8, yy + 14, w - 16, 0xFFFF9C80);
			}
			boolean active = selected >= 0 && (!daily || progress == 100);
			String action = daily ? (progress > 100 ? "已领取" : progress == 100 ? "领取报酬" : "执行中")
					: tasks() ? "确认重掷" : lab() && menu.page() * 20 + preview >= menu.partsStart() ? "确认研发" : "确认操作";
			button(g, font, action, x + 7, navY() - 28, w - 14, 21, confirm(mx, my), active);
		} else label(g, font, Component.translatable("menu.g2xmc.workstation.empty").getString(), x + 8, y + 52, w - 16, MUTED);
		if (hover >= 0) g.setTooltipForNextFrame(stack(hover).getHoverName(), mx, my);
		if (menu.pages() > 1) {
			button(g, font, "<", listX(), navY(), 35, 18, over(mx, my, listX(), navY(), 35, 18), menu.page() > 0);
			button(g, font, ">", x + span() - 35, navY(), 35, 18, over(mx, my, x + span() - 35, navY(), 35, 18),
					menu.page() + 1 < menu.pages());
			g.text(font, (menu.page() + 1) + " / " + menu.pages(), listX() + listWidth() / 2 - 12, navY() + 5, INK, false);
		}
	}

	private int wrap(GuiGraphicsExtractor g, String text, int x, int y, int w, int color) {
		for (var line : font.split(Component.literal(text), w)) {
			if (y + 11 > navY() - 29) break;
			g.text(font, line, x, y, color, false);
			y += 11;
		}
		return y;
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

	@Override public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
		if (minecraft.options.keyInventory.matchesMouse(e)) { onClose(); return true; }
		if (!fitsPanel() || twice || e.button() != 0 || revision != menu.quoteRevision()) return true;
		double x = e.x(), y = e.y();
		if (over(x, y, listX(), navY(), 35, 18)) sendPage(menu.page() - 1);
		else if (over(x, y, left() + span() - 35, navY(), 35, 18)) sendPage(menu.page() + 1);
		else if (confirm(x, y) && selected >= 0) {
			int progress = menu.taskProgress(selected);
			if (progress < 0 || progress == 100) sendApply(selected);
			selected = -1;
		} else for (int i = 0; i < WorkstationMenu.PAGE_SIZE; i++) {
			if (inside(x, y, i) && !stack(i).isEmpty()) selected = i;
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
	@Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
		if (dy != 0) sendPage(menu.page() + (dy > 0 ? -1 : 1));
		return true;
	}
}
