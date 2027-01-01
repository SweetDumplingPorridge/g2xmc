package dev.g2xmc.client.screen;

import dev.g2xmc.world.camp.CampMenu;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.lwjgl.glfw.GLFW;

/** Public camp facility purchase screen. All purchases are server-owned. */
public final class CampScreen extends AbstractContainerScreen<CampMenu> {
	private static final int PANEL_W = 288;
	private static final int PANEL_H = 194;
	private static final int ROW_X = 8, ROW_Y = 44, ROW_H = 23, ROW_GAP = 3;
	private int catalogWidth() { return Math.min(440, width - 12); }
	private int catalogX() { return (width - catalogWidth()) / 2; }
	private int rowWidth() { return (catalogWidth() - 2 * ROW_X - 6) / 2; }
	private int rowX(int i) { return catalogX() + ROW_X + i / 5 * (rowWidth() + 6); }

	private static final int INK = 0xFFF4EFE5;
	private static final int SUB = 0xFFBAC4C4;
	private static final int AMBER = 0xFFFFB856;
	private static final int MINT = 0xFF85D6A2;
	private static final int FACE = 0xF5151B20;
	private static final int BUTTON = 0xFF20282D;
	private static final int TRACK = 0xFF384349;
	private static final int DISABLED = 0xFF6E777B;

	private boolean travel;
	private int destination = -1, revision;
	private int seenReply;
	private boolean pending;
	private int pendingSince;
	private long nextRequest = 1L;
	private int confirmingFacility = -1;
	private long confirmingFee;

	public CampScreen(CampMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		this.seenReply = menu.replySerial();
	}

	private int panelX() {
		return (width - PANEL_W) / 2;
	}

	private int panelY() {
		return (height - PANEL_H) / 2;
	}

	private boolean fitsPanel() {
		return width >= PANEL_W + 8 && height >= PANEL_H + 8;
	}

	private int rowY(int index) {
		return panelY() + ROW_Y + index % 5 * (ROW_H + ROW_GAP);
	}

	private int rowAt(double mouseX, double mouseY) {
		if (!fitsPanel()) {
			return -1;
		}
		for (int i = 0; i < CampMenu.FACILITY_COUNT; i++) {
			int x = rowX(i);
			int y = rowY(i);
			if (mouseX >= x && mouseX < x + rowWidth()
					&& mouseY >= y && mouseY < y + ROW_H) {
				return i;
			}
		}
		return -1;
	}

	private boolean buyable(int index) {
		return menu.contextValid() && menu.available(index) && !menu.owned(index);
	}

	private String priceLabel(int index) {
		if (menu.owned(index)) {
			return "已授权";
		}
		if (!menu.available(index)) {
			return "暂未开放";
		}
		if (menu.firstFree(index)) {
			return "首次免费";
		}
		return menu.price(index) + " 信用点";
	}

	private Component statusText() {
		if (!menu.contextValid()) {
			return Component.literal("不可购买：请靠近已激活的通讯台");
		}
		if (confirmingFacility >= 0) {
			return Component.literal("再次点击确认支付 " + confirmingFee + " 信用点");
		}
		return switch (menu.responseCode()) {
			case CampMenu.SPAWN_SET -> Component.literal("已将此营地设为重生点");
			case CampMenu.SPAWN_BLOCKED -> Component.literal("通讯台周围没有安全落脚处");
			case CampMenu.SUCCESS -> Component.literal("购买成功");
			case CampMenu.ALREADY -> Component.literal("该设施已经授权");
			case CampMenu.INSUFFICIENT -> Component.literal("信用点不足");
			case CampMenu.STALE -> Component.literal("报价已变化，请重新确认当前价格");
			case CampMenu.PENDING -> Component.literal("结算处理中，请稍后重试");
			case CampMenu.REJECTED -> Component.literal("请求无效或已重放");
			case CampMenu.FAILED -> Component.literal("服务端结算失败，请检查日志");
			case CampMenu.UNAVAILABLE -> Component.literal("该设施暂未开放");
			default -> Component.literal("选择设施购买，最终报价由服务端结算");
		};
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		int reply = menu.replySerial();
		if (reply != seenReply) {
			seenReply = reply;
			pending = false;
			confirmingFacility = -1;
		}
		if (pending && minecraft.player != null
				&& minecraft.player.tickCount - pendingSince > 40) {
			pending = false;
		}
		if (confirmingFacility >= 0 && (!buyable(confirmingFacility)
				|| menu.firstFree(confirmingFacility)
				|| menu.price(confirmingFacility) != confirmingFee)) {
			confirmingFacility = -1;
		}

		int px = panelX();
		int py = panelY();
		StationArt.backdrop(g, width, height);
		if (!fitsPanel()) {
			g.text(font, Component.literal("窗口过小"), 4, height / 2, INK, false);
			return;
		}

		if (menu.travelOnly()) {
			StationArt.button(g, font, "战术投送信标    /    DISPATCH", px, py - 22, PANEL_W, 19, false, true);
			drawTravel(g, px, py, mouseX, mouseY);
			return;
		}
		for (int n = 0; n < 2; n++) {
			int x = px + n * 145;
			StationArt.button(g, font, n == 0 ? "设施授权  [A]" : "快速旅行  [D]", x, py - 22,
					143, 19, StationArt.over(mouseX, mouseY, x, py - 22, 143, 19), travel == (n == 1));
		}
		if (travel) {
			drawTravel(g, px, py, mouseX, mouseY);
			return;
		}
		px = catalogX();
		StationArt.panel(g, px, py, catalogWidth(), PANEL_H, FACE);
		g.fill(px, py, px + 3, py + 14, AMBER);
		g.fill(px + 10, py + 19, px + catalogWidth() - 10, py + 20, TRACK);
		g.text(font, title, px + 10, py + 6, INK, false);
		StationArt.button(g, font, "设为重生点", px + catalogWidth() - 98, py + 2, 88, 18,
				StationArt.over(mouseX, mouseY, px + catalogWidth() - 98, py + 2, 88, 18), menu.responseCode() == CampMenu.SPAWN_SET);
		g.text(font, Component.literal("设施许可    /    同类首次免费，其他营地单独授权"),
				px + 10, py + 25, SUB, false);

		int hover = rowAt(mouseX, mouseY);
		for (int i = 0; i < CampMenu.FACILITY_COUNT; i++) {
			int x = rowX(i);
			int y = rowY(i);
			boolean enabled = buyable(i);
			boolean confirming = confirmingFacility == i;
			int border = confirming ? AMBER : (enabled && hover == i ? INK : TRACK);
			g.fill(x, y, x + rowWidth(), y + ROW_H, border);
			g.fill(x + 1, y + 1, x + rowWidth() - 1, y + ROW_H - 1,
					enabled ? BUTTON : FACE);

			String name = menu.facilityName(i);
			String price = priceLabel(i);
			int nameColor = enabled ? INK : DISABLED;
			int priceColor = menu.owned(i) ? MINT
					: !menu.available(i) ? DISABLED
					: confirming || enabled ? AMBER : DISABLED;
			int costWidth = Math.min(rowWidth() / 2, font.width(price));
			g.fill(x + 2, y + 3, x + 4, y + ROW_H - 3, priceColor);
			StationArt.label(g, font, name, x + 8, y + 7, rowWidth() - 18 - costWidth, nameColor);
			StationArt.label(g, font, price, x + rowWidth() - 6 - costWidth, y + 7, costWidth, priceColor);
		}

		Component status = statusText();
		int statusColor = confirmingFacility >= 0 ? AMBER : SUB;
		StationArt.label(g, font, status.getString(), px + ROW_X, py + 176, catalogWidth() - 16, statusColor);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (minecraft.options.keyInventory.matchesMouse(event)) {
			onClose();
			return true;
		}
		if (!fitsPanel() || event.button() != 0) {
			return true;
		}
		int x = panelX(), y = panelY();
		if (StationArt.over(event.x(), event.y(), x, y - 22, PANEL_W, 19)) {
			travel = menu.travelOnly() || event.x() >= x + 145;
			confirmingFacility = -1;
			return true;
		}
		if (menu.travelOnly() || travel) {
			for (int i = 0; i < menu.travelCandidateCount(); i++) {
				if (StationArt.over(event.x(), event.y(), x, y + i * 18, 150, 17)) {
					destination = i;
					revision = menu.travelRevision();
				}
			}
			if (!doubleClick && minecraft.gameMode != null && destination >= 0 && revision == menu.travelRevision()
					&& StationArt.over(event.x(), event.y(), x + 166, y + 122, 107, 20)) {
				minecraft.gameMode.handleInventoryButtonClick(menu.containerId, menu.travelButtonId(destination));
				destination = -1;
			}
			return true;
		}
		if (StationArt.over(event.x(), event.y(), catalogX() + catalogWidth() - 98, y + 2, 88, 18)) {
			confirmingFacility = -1;
			if (!doubleClick && !pending && minecraft.gameMode != null) {
				minecraft.gameMode.handleInventoryButtonClick(menu.containerId, CampMenu.SET_SPAWN);
			}
			return true;
		}
		int row = rowAt(event.x(), event.y());
		if (row < 0) {
			confirmingFacility = -1;
			return true;
		}
		if (!doubleClick && !pending) {
			clickRow(row);
		}
		return true;
	}

	private void drawTravel(GuiGraphicsExtractor g, int x, int y, int mx, int my) {
		if (revision != menu.travelRevision()) destination = -1;
		int count = menu.travelCandidateCount(), cx = x + 220, cy = y + 58;
		StationArt.panel(g, x + 153, y, 135, 147, FACE);
		for (int r = 16; r <= 48; r += 16) {
			for (int angle = 0; angle < 360; angle += 4) {
				int u = cx + (int) Math.round(r * Math.cos(Math.toRadians(angle)));
				int v = cy + (int) Math.round(r * Math.sin(Math.toRadians(angle)));
				g.fill(u, v, u + 1, v + 1, TRACK);
			}
		}
		g.fill(cx - 50, cy, cx + 51, cy + 1, TRACK);
		g.fill(cx, cy - 50, cx + 1, cy + 51, TRACK);
		g.fill(cx - 1, cy - 1, cx + 2, cy + 2, INK);
		g.text(font, "N", cx - 2, y + 1, SUB, false);
		int far = Math.max(1, menu.travelCandidateDistance(count - 1));
		for (int i = 0; i < count; i++) {
			int ry = y + i * 18;
			boolean selected = destination == i, hover = StationArt.over(mx, my, x, ry, 150, 17);
			StationArt.panel(g, x, ry, 150, 17, selected ? AMBER : hover ? TRACK : BUTTON);
			int distance = menu.travelCandidateDistance(i);
			StationArt.label(g, font, "CAMP  " + menu.travelCandidateId(i) + "   " + distance + "m",
					x + 5, ry + 4, 140, selected ? FACE : INK);
			double angle = Math.toRadians(menu.travelBearing(i)), r = 7 + 40.0 * distance / far;
			int px = cx + (int) Math.round(r * Math.cos(angle)), py = cy + (int) Math.round(r * Math.sin(angle));
			int size = selected ? 4 : 2;
			for (int n = 0; n <= size; n++) g.fill(px - n, py + n - 2, px + n + 1, py + n - 1, selected ? AMBER : MINT);
		}
		if (count == 0) g.text(font, "暂无其他已激活的营地", x + 7, y + 56, SUB, false);
		StationArt.button(g, font, "出击   /   DEPLOY", x + 166, y + 122, 107, 20,
				StationArt.over(mx, my, x + 166, y + 122, 107, 20), destination >= 0);
		String status = switch (menu.travelResponseCode()) {
			case CampMenu.TRAVEL_BLOCKED -> "目标营地没有安全落脚点";
			case CampMenu.TRAVEL_UNAVAILABLE, CampMenu.TRAVEL_STALE -> "目标已变更，请重新选择";
			case CampMenu.TRAVEL_REFUSED -> "当前无法出击";
			default -> "战术投送    /    选择同维度内已激活的营地";
		};
		StationArt.label(g, font, status, x + 4, y + 154, 280, SUB);
	}

	private void clickRow(int facility) {
		if (pending || minecraft.player == null || minecraft.player.containerMenu != menu
				|| !buyable(facility)) {
			confirmingFacility = -1;
			return;
		}
		if (menu.firstFree(facility)) {
			confirmingFacility = -1;
			send(facility);
			return;
		}
		long fee = menu.price(facility);
		if (confirmingFacility == facility && confirmingFee == fee) {
			confirmingFacility = -1;
			send(facility);
		} else {
			confirmingFacility = facility;
			confirmingFee = fee;
		}
	}

	private void send(int facility) {
		if (!buyable(facility) || pending || minecraft.player == null
				|| minecraft.player.containerMenu != menu) {
			return;
		}
		if (!ClientPlayNetworking.canSend(CampMenu.Payload.TYPE)) {
			return;
		}
		CampMenu.Payload request = menu.buyRequest(facility, nextRequest);
		if (request == null) {
			return;
		}
		ClientPlayNetworking.send(request);
		nextRequest++;
		pending = true;
		pendingSince = minecraft.player.tickCount;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == GLFW.GLFW_KEY_A || event.key() == GLFW.GLFW_KEY_D) {
			travel = menu.travelOnly() || event.key() == GLFW.GLFW_KEY_D;
			confirmingFacility = -1;
			return true;
		}
		if (event.key() == GLFW.GLFW_KEY_ESCAPE
				|| minecraft.options.keyInventory.matches(event)) {
			onClose();
			return true;
		}
		return true;
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double dx, double dy) {
		return true;
	}
}
