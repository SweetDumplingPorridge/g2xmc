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
	private static final String[] GROUPS = {"MARKET", "STORAGE", "RESET", "RESEARCH", "ARMOR", "INDUCTION"};
	private int lastPageTick = -100, lastApplyTick = -100;
	private int selected = -1, revision = -1;
	private final DailyBoardView daily;
	private final java.util.List<dev.g2xmc.data.AttachmentRules.Entry> parts = dev.g2xmc.data.AttachmentRules.entries();

	public WorkstationScreen(WorkstationMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		daily = new DailyBoardView(menu);
	}

	private int span() { return Math.min(width - 12, 576); }
	private int high() { return Math.min(height - 14, 324); }
	private int left() { return (width - span()) / 2; }
	private int top() { return (height - high()) / 2; }
	private boolean fitsPanel() { return width >= 312 && height >= 218; }
	private boolean storage() { return menu.stationKind() == WorkstationMenu.WAREHOUSE; }
	private boolean market() { return menu.stationKind() == WorkstationMenu.MARKET; }
	private boolean armor() { return menu.stationKind() == WorkstationMenu.ARMOR; }
	private boolean tasks() { return menu.stationKind() == WorkstationMenu.BOARD; }
	private boolean lab() { return menu.stationKind() == WorkstationMenu.WEAPON; }
	private int listWidth() { return tasks() ? span() / 3 : span() * 3 / 5; }
	private int cols() { return tasks() || armor() || menu.stationKind() == WorkstationMenu.RESPEC ? 1 : lab() ? (span() >= 470 ? 4 : 3) : 2; }
	private int cellW() { return listWidth() / cols(); }
	private int cellH() { return (high() - 66) / (tasks() ? 5 : armor() ? 7 : menu.stationKind() == WorkstationMenu.RESPEC ? 4 : lab() ? (20 + cols() - 1) / cols() : 10); }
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
		if (tasks() && menu.dailyLimit() > 0) {
			daily.draw(g, font, left(), top(), span(), high(), mx, my,
					menu.responseCode() == WorkstationMenu.RESPONSE_OK ? null : statusMessage());
			return;
		}
		int x = left(), y = top(), w = detailWidth();
		int kind = menu.stationKind();
		title(g, font, kind < 0 || kind >= GROUPS.length ? "..." : GROUPS[kind] + "   /   0" + (kind + 1),
				this.title.getString(), x, y, w);
		Component status = statusMessage();
		if (status != null) label(g, font, status.getString(), listX(), y + 10, listWidth(), GOLD);
		else if (lab()) label(g, font, "部件研发    /    科研点  " + menu.balance(true), listX(), y + 10, listWidth(), GOLD);
		else if (storage()) label(g, font, "共享仓库   /   随身背包", listX(), y + 10, listWidth(), GOLD);
		else if (!tasks()) label(g, font, "信用点  " + menu.balance(false) + "     科研点  " + menu.balance(true),
				listX(), y + 10, listWidth(), GOLD);
		if (storage()) {
			drawStorage(g, mx, my);
			return;
		}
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
			panel(g, u, v, cw, ch, i == selected ? GOLD : i == hover ? 0xFF755428 : base);
			g.fill(u, v, u + 2, v + ch, focus ? INK : tasks() || part ? GOLD : LINE);
			int color = i == selected ? BLACK : INK;
			if (tasks()) {
				int end = caption.indexOf(" · ");
				if (end >= 0) caption = caption.substring(caption.indexOf('：') + 1, end);
				if (progress >= 0) {
					g.fill(u + 3, v + ch - 2, u + cw, v + ch - 1, LINE);
					g.fill(u + 3, v + ch - 2, u + 3 + (cw - 3) * Math.min(progress, 100) / 100, v + ch - 1,
							i == selected ? BLACK : progress > 100 ? MUTED : GOLD);
				}
			}
			if (lab() && !part && caption.contains(" · ")) caption = caption.substring(0, caption.indexOf(" · "));
			if (part) {
				var entry = parts.get(row);
				caption = entry.displayName();
				if (ch >= 26) label(g, font, entry.techPrice() + " RP", u + 5, v + ch - 12, cw - 8, i == selected ? BLACK : GOLD);
			}
			int pad = 5;
			if (!part && ch >= 17 && cw >= 74) {
				g.item(stack(i), u + 5, v + (ch - 16) / 2);
				pad += 20;
			}
			label(g, font, caption, u + pad, v + (part && ch >= 26 ? 4 : (ch - 8) / 2), cw - pad - 3, color);
		}
		int preview = selected >= 0 ? selected : hover >= 0 ? hover : first;
		panel(g, x, y + 34, w, high() - 61, tasks() ? 0xFF271A20 : PANEL);
		g.fill(x + 6, y + 31, x + w / 2, y + 35, GOLD);
		if (preview >= 0) {
			String full = stack(preview).getHoverName().getString();
			String[] sections = full.split(" · 奖励 ", 2);
			int progress = menu.taskProgress(preview);
			boolean daily = tasks();
			label(g, font, daily ? "任务目标" : lab() ? "部件详情" : "操作详情", x + 8, y + 43, w - 16, GOLD);
			if (!daily) g.item(stack(preview), x + w - 24, y + 39);
			if (daily && w >= 172) {
				int fx = x + w - 36;
				panel(g, fx, y + 39, 26, 23, BLACK);
				g.fill(fx + 6, y + 39, fx + 20, y + 48, MUTED);
				g.fill(fx + 15, y + 40, fx + 18, y + 47, BLACK);
				g.fill(fx + 4, y + 53, fx + 22, y + 61, LINE);
			}
			int part = menu.page() * WorkstationMenu.PAGE_SIZE + preview - menu.partsStart();
			int yy = y + 64;
			if (lab() && part >= 0 && part < parts.size()) {
				var entry = parts.get(part);
				String models = entry.weapons().stream().map(id -> Component.translatable("item.g2xmc." + id).getString())
						.collect(java.util.stream.Collectors.joining(" / "));
				yy = wrap(g, entry.displayName(), x + 8, yy, w - 16, INK);
				yy = wrap(g, models + "   ·   " + entry.techPrice() + " RP", x + 8, yy + 3, w - 16, GOLD);
				wrap(g, entry.description(), x + 8, yy + 4, w - 16, INK);
			} else yy = wrap(g, sections[0], x + 8, yy, w - 16, INK);
			if (daily && sections.length == 2) {
				yy = Math.max(yy, y + high() / 3);
				g.fill(x + 8, yy + 3, x + w - 8, yy + 5, LINE);
				g.fill(x + 8, yy + 3, x + 8 + (w - 16) * Math.clamp(progress, 0, 100) / 100, yy + 5, GOLD);
				wrap(g, "任务报酬  /  " + sections[1], x + 8, yy + 14, w - 16, 0xFFFF9C80);
			}
			if (armor()) {
				var worn = menu.getSlot(WorkstationMenu.PAGE_SIZE).getItem();
				if (!worn.isEmpty()) {
					int v = navY() - 53;
					g.item(worn, x + 7, v);
					button(g, font, "卸下护甲", x + 26, v, w - 33, 17, over(mx, my, x + 26, v, w - 33, 17), true);
				}
			}
			boolean active = selected >= 0 && (!daily || progress < 0 || progress == 100);
			String action = daily ? (progress < 0 ? "接取引导" : progress == 100 ? "领取报酬" : "执行中")
					: lab() && menu.page() * 20 + preview >= menu.partsStart() ? "确认研发" : "确认操作";
			button(g, font, action, x + 7, navY() - 28, w - 14, 21, confirm(mx, my), active);
		} else label(g, font, tasks() ? "引导已完成，暂无委托" : Component.translatable("menu.g2xmc.workstation.empty").getString(), x + 8, y + 52, w - 16, MUTED);
		if (hover >= 0) g.setTooltipForNextFrame(font, stack(hover), mx, my);
		if (menu.pages() > 1) {
			if (market()) button(g, font, menu.page() == menu.pages() - 1 ? "返回首页" : "前往出售",
					x + 7, navY(), w - 14, 18, over(mx, my, x + 7, navY(), w - 14, 18), true);
			button(g, font, "<", listX(), navY(), 35, 18, over(mx, my, listX(), navY(), 35, 18), menu.page() > 0);
			button(g, font, ">", x + span() - 35, navY(), 35, 18, over(mx, my, x + span() - 35, navY(), 35, 18),
					menu.page() + 1 < menu.pages());
			g.text(font, (menu.page() + 1) + " / " + menu.pages(), listX() + listWidth() / 2 - 12, navY() + 5, INK, false);
		}
	}

	private int wrap(GuiGraphicsExtractor g, String text, int x, int y, int w, int color) {
		for (var line : font.split(Component.literal(text), w)) {
			if (y + 11 > navY() - (armor() ? 56 : 29)) break;
			g.text(font, line, x, y, color, false);
			y += 11;
		}
		return y;
	}

	private int gridSize() { return Math.min((span() - 26) / 14, (high() - 99) / 4); }
	private int cellX(int i) {
		int start = left() + (span() - 14 * gridSize() - 12) / 2;
		return start + (i < 20 ? i % 5 : 5 + (i - 20) % 9) * gridSize() + (i < 20 ? 0 : 12);
	}
	private int cellY(int i) {
		return top() + 37 + (i < 20 ? i / 5 : (i - 20) / 9) * gridSize();
	}
	private int slotOf(int i) {
		if (i < 20) return i;
		int index = i - 20;
		return WorkstationMenu.PAGE_SIZE + (index + 9) % 36; // hotbar last
	}
	private ItemStack sample(int i) { return menu.getSlot(slotOf(i)).getItem(); }

	private void drawStorage(GuiGraphicsExtractor g, int mx, int my) {
		int size = gridSize(), hover = -1;
		for (int i = 0; i < 56; i++) {
			int u = cellX(i), v = cellY(i);
			boolean focus = over(mx, my, u, v, size, size);
			if (focus) hover = i;
			panel(g, u, v, size - 1, size - 1, i == selected ? GOLD : focus ? MUTED : i < 20 ? 0xFF2C3641 : PANEL);
			var s = sample(i);
			boolean blank = i < 20 && s.is(net.minecraft.world.item.Items.STRUCTURE_VOID);
			if (blank || s.isEmpty()) {
				g.fill(u + size / 2 - 2, v + size / 2, u + size / 2 + 2, v + size / 2 + 1, LINE);
				continue;
			}
			int dx = u + (size - 16) / 2, dy = v + (size - 16) / 2;
			g.item(s, dx, dy);
			g.itemDecorations(font, s, dx, dy);
		}
		int at = selected >= 0 ? selected : hover;
		String hint = at < 0 || sample(at).isEmpty() ? "左侧取出，右侧存入。滚轮切换仓库页。"
				: (at >= 20 ? "存入  " : "") + sample(at).getHoverName().getString();
		label(g, font, hint, left() + 4, navY() - 21, span() - detailWidth() - 16, INK);
		button(g, font, selected >= 20 ? "存入仓库" : "确认操作",
				left() + span() - detailWidth(), navY() - 28, detailWidth() - 4, 21,
				over(mx, my, left() + span() - detailWidth(), navY() - 28, detailWidth() - 4, 21), selected >= 0);
		button(g, font, "<", left(), navY(), 35, 18, over(mx, my, left(), navY(), 35, 18), menu.page() > 0);
		button(g, font, ">", left() + span() - 35, navY(), 35, 18,
				over(mx, my, left() + span() - 35, navY(), 35, 18), menu.page() + 1 < menu.pages());
		label(g, font, (menu.page() + 1) + "  /  " + menu.pages() + "     信用点  " + menu.balance(false),
				left() + 50, navY() + 5, span() - 100, MUTED);
		if (hover >= 0 && !sample(hover).isEmpty()) g.setTooltipForNextFrame(font, sample(hover), mx, my);
	}

	private void storeClick(double x, double y) {
		if (over(x, y, left(), navY(), 35, 18)) sendPage(menu.page() - 1);
		else if (over(x, y, left() + span() - 35, navY(), 35, 18)) sendPage(menu.page() + 1);
		else if (over(x, y, left() + span() - detailWidth(), navY() - 28, detailWidth() - 4, 21)) {
			if (selected >= 20) submit(menu.depositRequest(slotOf(selected) - WorkstationMenu.PAGE_SIZE));
			else if (selected >= 0) sendApply(selected);
			selected = -1;
		} else for (int i = 0; i < 56; i++) {
			if (over(x, y, cellX(i), cellY(i), gridSize(), gridSize())) selected = sample(i).isEmpty() ? -1 : i;
		}
	}

	private void submit(WorkstationNetwork.Payload request) {
		if (request != null && minecraft.player != null && minecraft.player.containerMenu == menu
				&& ClientPlayNetworking.canSend(WorkstationNetwork.Payload.TYPE)
				&& minecraft.player.tickCount - lastApplyTick >= 5) {
			lastApplyTick = minecraft.player.tickCount;
			ClientPlayNetworking.send(request);
		}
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
		if (fitsPanel() && !stack(slot).isEmpty()) submit(menu.applyRequest(slot));
	}

	@Override public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
		if (minecraft.options.keyInventory.matchesMouse(e)) { onClose(); return true; }
		if (!fitsPanel() || twice || e.button() != 0 || revision != menu.quoteRevision()) return true;
		double x = e.x(), y = e.y();
		if (tasks() && menu.dailyLimit() > 0) {
			int choice = daily.click(x, y);
			if (choice >= 0) sendApply(choice);
			return true;
		}
		if (storage()) { storeClick(x, y); return true; }
		if (armor() && over(x, y, left() + 26, navY() - 53, detailWidth() - 33, 17)) {
			submit(menu.unequipRequest());
			return true;
		}
		if (market() && menu.pages() > 1 && over(x, y, left() + 7, navY(), detailWidth() - 14, 18))
			sendPage(menu.page() == menu.pages() - 1 ? 0 : menu.pages() - 1);
		else if (over(x, y, listX(), navY(), 35, 18)) sendPage(menu.page() - 1);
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
