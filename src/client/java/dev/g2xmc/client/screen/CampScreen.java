package dev.g2xmc.client.screen;

import dev.g2xmc.world.camp.CampMenu;
import dev.g2xmc.world.camp.CampPurchases;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.lwjgl.glfw.GLFW;

/** Administrator-only camp facility purchase screen. All purchases are server-owned. */
public final class CampScreen extends AbstractContainerScreen<CampMenu> {
	private static final int PANEL_W = 288;
	private static final int PANEL_H = 170;
	private static final int ROW_X = 14;
	private static final int ROW_Y = 44;
	private static final int ROW_H = 28;
	private static final int ROW_GAP = 6;
	private static final int ROW_W = PANEL_W - ROW_X * 2;

	private static final int INK = 0xFFF4EFE5;
	private static final int SUB = 0xFFBAC4C4;
	private static final int AMBER = 0xFFFFB856;
	private static final int MINT = 0xFF85D6A2;
	private static final int FACE = 0xF5151B20;
	private static final int BUTTON = 0xFF20282D;
	private static final int TRACK = 0xFF384349;
	private static final int DISABLED = 0xFF6E777B;

	private int seenReply;
	private boolean pending;
	private int pendingSince;
	private long nextRequest = 1L;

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
		return panelY() + ROW_Y + index * (ROW_H + ROW_GAP);
	}

	private int rowAt(double mouseX, double mouseY) {
		if (!fitsPanel()) {
			return -1;
		}
		int x = panelX() + ROW_X;
		for (int i = 0; i < CampMenu.FACILITY_COUNT; i++) {
			int y = rowY(i);
			if (mouseX >= x && mouseX < x + ROW_W
					&& mouseY >= y && mouseY < y + ROW_H) {
				return i;
			}
		}
		return -1;
	}

	private boolean buyable(int index) {
		return menu.contextValid() && !menu.owned(index);
	}

	private String priceLabel(int index) {
		if (menu.owned(index)) {
			return "已授权";
		}
		if (menu.firstFree(index)) {
			return "首次免费";
		}
		return CampPurchases.STANDARD_FEE + " 信用点";
	}

	private Component statusText() {
		if (!menu.contextValid()) {
			return Component.literal("不可购买：需管理员权限并靠近有效通讯台");
		}
		return switch (menu.responseCode()) {
			case CampMenu.SUCCESS -> Component.literal("购买成功");
			case CampMenu.ALREADY -> Component.literal("该设施已经授权");
			case CampMenu.INSUFFICIENT -> Component.literal("信用点不足");
			case CampMenu.STALE -> Component.literal("报价已变化，请重新确认当前价格");
			case CampMenu.PENDING -> Component.literal("结算处理中，请稍后重试");
			case CampMenu.REJECTED -> Component.literal("请求无效或已重放");
			case CampMenu.FAILED -> Component.literal("服务端结算失败，请检查日志");
			default -> Component.literal("选择设施购买，最终报价由服务端结算");
		};
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		int reply = menu.replySerial();
		if (reply != seenReply) {
			seenReply = reply;
			pending = false;
		}
		if (pending && minecraft.player != null
				&& minecraft.player.tickCount - pendingSince > 40) {
			pending = false;
		}

		int px = panelX();
		int py = panelY();
		g.fill(0, 0, width, height, 0x8E060B10);
		if (!fitsPanel()) {
			g.text(font, Component.literal("窗口过小"), 4, height / 2, INK, false);
			return;
		}

		g.fill(px, py, px + PANEL_W, py + PANEL_H, FACE);
		g.fill(px, py, px + 3, py + 14, AMBER);
		g.fill(px + 10, py + 19, px + PANEL_W - 10, py + 20, TRACK);
		g.text(font, title, px + 10, py + 6, INK, false);
		g.text(font, Component.literal("管理员专用设施购买"), px + 10, py + 25, SUB, false);

		int hover = rowAt(mouseX, mouseY);
		for (int i = 0; i < CampMenu.FACILITY_COUNT; i++) {
			int x = px + ROW_X;
			int y = rowY(i);
			boolean enabled = buyable(i);
			int border = enabled && hover == i ? INK : TRACK;
			g.fill(x, y, x + ROW_W, y + ROW_H, border);
			g.fill(x + 1, y + 1, x + ROW_W - 1, y + ROW_H - 1,
					enabled ? BUTTON : FACE);

			String name = menu.facilityName(i);
			String price = priceLabel(i);
			int nameColor = enabled ? INK : DISABLED;
			int priceColor = menu.owned(i) ? MINT : enabled ? AMBER : DISABLED;
			g.text(font, Component.literal(name), x + 8, y + 10, nameColor, false);
			g.text(font, Component.literal(price),
					x + ROW_W - 8 - font.width(price), y + 10, priceColor, false);
		}

		Component status = statusText();
		g.text(font, status, px + ROW_X, py + 151, SUB, false);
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
		int row = rowAt(event.x(), event.y());
		if (row >= 0 && !doubleClick && !pending) {
			send(row);
		}
		return true;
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
