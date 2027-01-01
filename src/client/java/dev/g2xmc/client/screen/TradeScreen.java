package dev.g2xmc.client.screen;

import dev.g2xmc.block.AmmoPressBlock;
import dev.g2xmc.block.TradeMenu;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;
import static dev.g2xmc.client.screen.StationArt.*;

/** Keep the cart local. Only an explicit confirmation sends the quantity vector. */
public final class TradeScreen extends AbstractContainerScreen<TradeMenu> {
	private final byte[] counts = new byte[TradeMenu.SIZE];
	private int revision, scroll, waiting, focus = -1;

	public TradeScreen(TradeMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
	}

	private int span() { return Math.min(460, width - 8); }
	private int x() { return (width - span()) / 2; }
	private int y() { return (height - 214) / 2; }
	private int step() { return Math.min(26, (span() - 125) / 9); }
	private int grid() { return step() * 9 + 10; }
	private boolean sale() { return menu.kind() == TradeMenu.Kind.SALE; }
	private int slot(int i) { return menu.kind() == TradeMenu.Kind.MACHINE ? i : (i + 9) % TradeMenu.SIZE; }
	private ItemStack item(int i) { return menu.getSlot(i).getItem(); }
	private int count(int i) { return Byte.toUnsignedInt(counts[i]); }
	private int left(int i) { return x() + 6 + (step() - 16) / 2 + i % 9 * step(); }
	private int top(int i) { return y() + 40 + i / 9 * step() + (i >= 27 ? 5 : 0); }

	private int hovered(double mx, double my) {
		for (int i = 0; i < TradeMenu.SIZE; i++)
			if (over(mx, my, left(i) - 1, top(i) - 1, 18, 18)) return slot(i);
		return -1;
	}

	private void clear() {
		Arrays.fill(counts, (byte) 0);
		scroll = 0;
		focus = -1;
	}

	private int selected() {
		int lines = 0;
		for (byte n : counts) if (n != 0) lines++;
		return lines;
	}

	private long total() {
		long sum = 0;
		for (int i = 0; i < counts.length; i++) {
			int amount = count(i);
			if (amount == 0) continue;
			if (menu.unit(i) > (Long.MAX_VALUE - sum) / amount) return -1;
			sum += menu.unit(i) * amount;
		}
		return sum;
	}

	private void select(int i, int n) {
		if (i < 0 || menu.unit(i) <= 0) return;
		counts[i] = (byte) Math.clamp(n, 0, item(i).getCount());
		focus = i;
		scroll = Math.min(scroll, Math.max(0, selected() - 7));
	}

	private String status() {
		if (waiting > 0) return "正在结算…";
		if (menu.receipt() == -1) return "物品或报价已变动，请重新选择";
		if (menu.receipt() == -2) return "余额超限，未成交";
		if (menu.receipt() > 0) return "已到账  +" + menu.receipt();
		return "确认前可随时取消";
	}

	@Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float tick) {
		if (revision != menu.revision()) {
			clear();
			revision = menu.revision();
			waiting = 0;
		}
		int x = x(), y = y(), w = span(), split = x + grid() + 5, right = w - grid() - 5;
		backdrop(g, width, height);
		String action = sale() ? "出售" : "回收";
		String currency = sale() ? "信用点" : "弹药原料";
		String from = switch (menu.kind()) {
			case SALE -> "狸猫市场   /   出售背包物品";
			case PRESS -> "弹药工坊   /   回收物品";
			case PACK -> "拆解机   /   随身背包";
			case MACHINE -> "拆解机   /   机内物品";
		};
		if (menu.kind() == TradeMenu.Kind.PRESS) {
			workshopTabs(g, font, x, y, grid() - 48, true, mx, my);
			button(g, font, "机内", x + grid() - 45, y, 45, 20, over(mx,my,x+grid()-45,y,45,20), waiting == 0);
		} else title(g, font, sale() ? "MARKET    /    SELL" : "WORKSHOP    /    RECYCLE", from, x, y, grid());
		label(g, font, currency, split, y, right, MUTED);
		label(g, font, Long.toString(menu.balance()), split, y + 12, right, INK);
		panel(g, x, y + 29, grid(), 150, PANEL);
		int hover = hovered(mx, my);
		for (int r = 0; r < counts.length; r++) {
			int i = slot(r), u = left(r), v = top(r);
			ItemStack stack = item(i);
			boolean marked = count(i) > 0;
			cell(g, u, v, hover == i ? INK : marked ? GOLD : LINE);
			if (stack.isEmpty()) continue;
			g.item(stack, u, v);
			g.itemDecorations(font, stack, u, v);
			if (menu.unit(i) <= 0) g.fill(u, v, u + 16, v + 16, 0xB7141418);
			if (marked) g.fill(u - 1, v - 1, u + 5, v + 3, GOLD);
		}
		int index = hover < 0 || item(hover).isEmpty() ? focus : hover;
		if (index >= 0 && !item(index).isEmpty()) {
			String price = menu.unit(index) > 0 ? "单价  " + menu.unit(index) + "     已选  " + count(index) : "此处不可" + action;
			label(g, font, price, x + 7, y + 151, grid() - 12, GOLD);
		}
		label(g, font, "左键整组   右键一件   滚轮增减", x + 7, y + 165, grid() - 12, MUTED);

		panel(g, split, y + 29, right, 150, BLACK);
		int lines = selected(), units = 0;
		for (int i = 0; i < counts.length; i++) units += count(i);
		label(g, font, "清单   /   " + units + " 件", split + 6, y + 37, right - 10, INK);
		if (lines == 0) label(g, font, "点击左侧物品", split + 6, y + 57, right - 10, MUTED);
		int row = -scroll;
		for (int r = 0; r < counts.length; r++) {
			int i = slot(r), n = count(i);
			if (n == 0 || row++ < 0) continue;
			if (row > 7) break;
			int v = y + 40 + row * 13;
			String amount = "×" + n + "   " + (menu.unit(i) > Long.MAX_VALUE / n ? "超限" : n * menu.unit(i));
			int max = right - font.width(amount) - 16;
			label(g, font, item(i).getHoverName().getString(), split + 6, v, max, i == index ? GOLD : INK);
			label(g, font, amount, split + 8 + Math.max(max, 0), v, right - 10, GOLD);
		}
		if (lines > 7) {
			int bar = split + right - 3;
			g.fill(bar, y + 52 + scroll * 90 / lines, bar + 2, y + 52 + (scroll + 7) * 90 / lines, GOLD);
		}
		g.fill(split + 6, y + 147, split + right - 6, y + 148, LINE);
		long sum = total();
		label(g, font, "合计  " + (sum < 0 ? "超限" : "+" + sum), split + 6, y + 152, right - 10, GOLD);
		label(g, font, status(), split + 6, y + 165, right - 10, menu.receipt() < 0 ? 0xFFFF9082 : MUTED);
		int v = y + 186;
		button(g, font, "返回", x, v, 42, 21, over(mx,my,x,v,42,21), true);
		button(g, font, "选普通回收品", x + 46, v, grid() - 92, 21, over(mx,my,x + 46,v,grid() - 92,21), waiting == 0);
		button(g, font, "清空", split - 47, v, 42, 21, over(mx,my,split - 47,v,42,21), units > 0);
		button(g, font, "确认" + action, split, v, right, 21, over(mx,my,split,v,right,21), waiting == 0 && sum > 0);
		if (hover >= 0 && !item(hover).isEmpty()) g.setTooltipForNextFrame(font, item(hover), mx, my);
	}

	@Override protected void containerTick() { if (waiting > 0) waiting--; }

	@Override public boolean keyPressed(KeyEvent e) {
		if (menu.kind() == TradeMenu.Kind.PRESS && waiting == 0 && e.key() == GLFW.GLFW_KEY_A && minecraft.gameMode != null) {
			minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0);
			return true;
		}
		return super.keyPressed(e);
	}

	@Override public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
		if (waiting > 0 || revision != menu.revision() || revision == 0) return true;
		double mx = e.x(), my = e.y();
		int i = hovered(mx, my), x = x(), y = y() + 186, split = x + grid() + 5;
		if (i >= 0) {
			if (e.button() == 0) select(i, count(i) == item(i).getCount() ? 0 : item(i).getCount());
			if (e.button() == 1) select(i, count(i) + (e.hasShiftDown() ? -1 : 1));
			return true;
		}
		if (e.button() != 0 || twice) return true;
		if (menu.kind() == TradeMenu.Kind.PRESS && minecraft.gameMode != null) {
			if (over(mx,my,x,y(),(grid()-48)/2,20)) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0);
			if (over(mx,my,x+grid()-45,y(),45,20)) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, TradeMenu.STORED);
		}
		if (over(mx,my,x,y,42,21) && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0);
		if (over(mx,my,split - 47,y,42,21)) clear();
		if (over(mx,my,x + 46,y,grid() - 92,21)) {
			for (int j = 0; j < counts.length; j++) {
				var stack = item(j);
				if (!stack.has(DataComponents.CUSTOM_NAME) && !stack.isEnchanted() && AmmoPressBlock.isRecyclable(stack))
					select(j, stack.getCount());
			}
		}
		if (over(mx,my,split,y,span() - grid() - 5,21) && total() > 0 && ClientPlayNetworking.canSend(TradeMenu.Order.TYPE)) {
			ClientPlayNetworking.send(menu.order(counts));
			waiting = 60;
		}
		return true;
	}

	@Override public boolean mouseScrolled(double mx, double my, double dx, double dy) {
		if (waiting > 0 || revision != menu.revision()) return true;
		int i = hovered(mx, my);
		if (i >= 0) select(i, count(i) + (int) Math.signum(dy));
		else if (mx >= x() + grid()) scroll = Math.clamp(scroll - (int) Math.signum(dy), 0, Math.max(0, selected() - 7));
		return true;
	}

	@Override public boolean mouseReleased(MouseButtonEvent event) { return true; }
	@Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) { return true; }
}
