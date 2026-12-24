package dev.g2xmc.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.G2xmc;
import dev.g2xmc.attachment.Attachments;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.net.ArmoryAction;
import dev.g2xmc.net.ArmorySnapshot;
import dev.g2xmc.world.camp.ArmoryMenu;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

/** 私人军械库：翻页选枪、携带/归库、双击确认兑换与配件管理指引。 */
public final class ArmoryScreen extends AbstractContainerScreen<ArmoryMenu> {
	private static final int PANEL_W = 300;
	private static final int PANEL_H = 206;
	private static final int ROWS = ArmorySnapshot.PAGE_SIZE;
	private static final int ROW_H = 30;
	private static final int LIST_X = 8;
	private static final int LIST_Y = 24;
	private static final int LIST_W = 168;
	private static final int DETAIL_X = 182;
	private static final int DETAIL_Y = 24;
	private static final int DETAIL_W = 110;
	private static final int DETAIL_H = 112;
	private static final int NAV_Y = 148;
	private static final int EQUIP_Y = 140;
	private static final int ACTION_Y = 160;
	private static final int STATUS_Y = 188;

	private static final int INK = 0xFFF4EFE5;
	private static final int SUB = 0xFFBAC4C4;
	private static final int AMBER = 0xFFFFB856;
	private static final int MINT = 0xFF85D6A2;
	private static final int FACE = 0xF5151B20;
	private static final int BUTTON = 0xFF20282D;
	private static final int TRACK = 0xFF384349;
	private static final int DISABLED = 0xFF6E777B;
	private static final int DANGER = 0xFFFF8C7A;
	private static final int PANEL = 0xFF1B2228;

	private static final UUID ZERO_ID = new UUID(0L, 0L);
	private static final Map<String, String> GUN_FALLBACK = Map.of(
			"light_pistol", "轻型手枪",
			"pistol_heavy", "重型手枪",
			"shotgun", "霰弹枪",
			"smg", "冲锋枪",
			"ar", "突击步枪",
			"rf", "步枪",
			"lmg", "轻机枪",
			"camera", "相机",
			"revolve", "左轮手枪");

	private ArmorySnapshot snapshot;
	private int page;
	private String selectedKey;
	private String armedExchangeKey;
	private int armedExchangeAt;
	private String localHint = "";
	private int partIndex;

	public ArmoryScreen(ArmoryMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
	}

	public static void register() {
		MenuScreens.register(ArmoryMenu.TYPE, ArmoryScreen::new);
		ClientPlayNetworking.registerGlobalReceiver(ArmorySnapshot.TYPE, (payload, context) ->
				context.client().execute(() -> {
					if (context.client().gui.screen() instanceof ArmoryScreen screen) {
						screen.accept(payload);
					}
				}));
	}

	void accept(ArmorySnapshot snapshot) {
		if (snapshot == null || snapshot.menuId() != menu.containerId) {
			return;
		}
		long oldVersion = this.snapshot == null ? Long.MIN_VALUE : this.snapshot.version();
		this.snapshot = snapshot;
		page = snapshot.page();
		if (oldVersion != snapshot.version()) {
			armedExchangeKey = null;
			if (snapshot.message() != null && !snapshot.message().isEmpty()) {
				localHint = "";
				partIndex = 0;
			}
		}
		if (selectedKey != null && selectedRow() == null) {
			selectedKey = null;
			partIndex = 0;
		}
		if (page >= pages()) {
			page = Math.max(0, pages() - 1);
		}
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

	private List<ArmorySnapshot.Row> rows() {
		if (snapshot == null || snapshot.rows() == null) {
			return List.of();
		}
		return snapshot.rows();
	}

	private int pages() {
		return snapshot == null ? 1 : snapshot.pages();
	}

	private ArmorySnapshot.Row selectedRow() {
		if (selectedKey == null) {
			return null;
		}
		for (ArmorySnapshot.Row row : rows()) {
			if (row != null && selectedKey.equals(rowKey(row))) {
				return row;
			}
		}
		return null;
	}

	private static boolean isPart(ArmorySnapshot.Row row) {
		return row != null && "PART".equals(row.origin());
	}

	private static String rowKey(ArmorySnapshot.Row row) {
		return isPart(row)
				? "P:" + row.slot() + ":" + String.valueOf(row.model())
				: "G:" + row.id();
	}

	private String displayName(ArmorySnapshot.Row row) {
		if (row == null) {
			return "";
		}
		String model = row.model();
		if (isPart(row)) {
			Identifier id = parseAttachmentId(model);
			if (id != null) {
				Item item = BuiltInRegistries.ITEM.getValue(id);
				if (item != null && item != Items.AIR) {
					return new ItemStack(item).getHoverName().getString();
				}
			}
			return model == null || model.isEmpty() ? "未知配件" : model;
		}
		if (model != null && GameplayData.weapon(model) != null) {
			String key = "item.g2xmc." + model;
			String translated = Component.translatable(key).getString();
			if (!key.equals(translated)) {
				return translated;
			}
			String fallback = GUN_FALLBACK.get(model);
			if (fallback != null) {
				return fallback;
			}
		}
		return model == null || model.isEmpty() ? "未知枪械" : model;
	}

	private static Identifier parseAttachmentId(String model) {
		if (model == null || model.isBlank()) {
			return null;
		}
		String trimmed = model.trim();
		Identifier parsed = Identifier.tryParse(trimmed);
		if (parsed != null) {
			return parsed;
		}
		if (trimmed.startsWith("attach:")) {
			try {
				int number = Integer.parseInt(trimmed.substring("attach:".length()));
				return number >= 0 ? Attachments.original(number) : null;
			} catch (NumberFormatException ignored) {
				return null;
			}
		}
		try {
			int number = Integer.parseInt(trimmed);
			return number >= 0 ? Attachments.original(number) : null;
		} catch (NumberFormatException ignored) {
			// Fall through to namespace-prefixed path.
		}
		return Identifier.tryParse(G2xmc.MOD_ID + ":" + trimmed);
	}

	private static String originLabel(String origin) {
		if (origin == null) {
			return "未知";
		}
		return switch (origin) {
			case "STARTER" -> "首枪";
			case "PISTOL" -> "补发";
			case "EXCLUSIVE" -> "专属";
			case "SEARCH" -> "搜索";
			case "DEBUG" -> "调试";
			case "PART" -> "配件";
			default -> origin;
		};
	}

	private static String slotLabel(ArmorySnapshot.Row row) {
		if (isPart(row)) {
			return "背包 " + row.slot();
		}
		return switch (row.slot()) {
			case 0 -> "主武器1";
			case 1 -> "主武器2";
			case 2 -> "副武器";
			default -> "在库";
		};
	}

	private static String equipLabel(int slot) {
		return switch (slot) {
			case 0 -> "主武器1";
			case 1 -> "主武器2";
			case 2 -> "副武器";
			default -> "";
		};
	}

	private static int originColor(ArmorySnapshot.Row row) {
		if (isPart(row)) {
			return MINT;
		}
		if ("EXCLUSIVE".equals(row.origin())) {
			return AMBER;
		}
		if ("SEARCH".equals(row.origin())) {
			return MINT;
		}
		return SUB;
	}

	private String clip(String value, int available) {
		if (value == null) {
			return "";
		}
		if (available <= 0) {
			return "";
		}
		if (font.width(value) <= available) {
			return value;
		}
		return font.plainSubstrByWidth(value, Math.max(0, available - font.width("…"))) + "…";
	}

	private List<String> wrap(String value, int maxWidth, int maxLines) {
		List<String> lines = new ArrayList<>();
		if (value == null || value.isEmpty() || maxLines <= 0 || maxWidth <= 0) {
			return lines;
		}
		String remaining = value;
		while (!remaining.isEmpty() && lines.size() < maxLines) {
			if (font.width(remaining) <= maxWidth) {
				lines.add(remaining);
				break;
			}
			String piece = font.plainSubstrByWidth(remaining, maxWidth);
			if (piece.isEmpty()) {
				break;
			}
			remaining = remaining.substring(piece.length());
			if (lines.size() == maxLines - 1 && !remaining.isEmpty()) {
				int room = Math.max(0, maxWidth - font.width("…"));
				piece = font.plainSubstrByWidth(piece, room) + "…";
			}
			lines.add(piece);
		}
		return lines;
	}

	private static boolean inRect(int x, int y, int rx, int ry, int rw, int rh) {
		return x >= rx && x < rx + rw && y >= ry && y < ry + rh;
	}

	private void drawButton(GuiGraphicsExtractor g, int x, int y, int w, int h, String label,
			boolean enabled, boolean hovered, boolean highlighted) {
		int background = !enabled ? TRACK : highlighted ? AMBER : hovered ? INK : BUTTON;
		int foreground = !enabled ? DISABLED : (highlighted || hovered) ? FACE : INK;
		g.fill(x, y, x + w, y + h, background);
		String text = clip(label, w - 6);
		g.text(font, text, x + Math.max(2, (w - font.width(text)) / 2), y + (h - 8) / 2 + 1, foreground, false);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		g.fill(0, 0, width, height, 0x8E060B10);
		if (!fitsPanel()) {
			g.text(font, clip("窗口过小，请调低界面缩放", width - 8), 4, height / 2, INK, false);
			return;
		}
		int pages = pages();
		if (page >= pages) {
			page = pages - 1;
		}
		if (page < 0) {
			page = 0;
		}

		int px = panelX();
		int py = panelY();
		g.fill(px, py, px + PANEL_W, py + PANEL_H, FACE);
		g.fill(px, py, px + 3, py + 14, AMBER);
		g.fill(px + 8, py + 18, px + PANEL_W - 8, py + 19, TRACK);
		g.text(font, clip(title.getString(), 170), px + 10, py + 6, INK, false);

		String tech = "科研点 " + (snapshot == null ? 0L : snapshot.tech());
		g.text(font, tech, px + PANEL_W - 8 - font.width(tech), py + 6, AMBER, false);

		if (snapshot == null) {
			String wait = "正在读取军械库数据…";
			g.text(font, wait, px + (PANEL_W - font.width(wait)) / 2, py + 100, SUB, false);
			return;
		}

		List<ArmorySnapshot.Row> rows = rows();
		if (rows.isEmpty()) {
			String empty = "军械库为空";
			g.text(font, empty, px + LIST_X + (LIST_W - font.width(empty)) / 2, py + 82, SUB, false);
		}
		for (int i = 0; i < ROWS; i++) {
			int index = i;
			if (index >= rows.size()) {
				continue;
			}
			ArmorySnapshot.Row row = rows.get(index);
			int rx = px + LIST_X;
			int ry = py + LIST_Y + i * ROW_H;
			boolean selected = rowKey(row).equals(selectedKey);
			boolean hover = row != null && inRect(mouseX, mouseY, rx, ry, LIST_W, ROW_H - 2);
			g.fill(rx, ry, rx + LIST_W, ry + ROW_H - 2, selected ? AMBER : hover ? INK : TRACK);
			g.fill(rx + 1, ry + 1, rx + LIST_W - 1, ry + ROW_H - 3, selected ? 0xFF2C3339 : BUTTON);

			String name = displayName(row);
			String tag = slotLabel(row);
			int tagWidth = font.width(tag);
			g.text(font, clip(name, LIST_W - 10 - tagWidth - 4), rx + 5, ry + 4, selected ? INK : SUB, false);
			g.text(font, tag, rx + LIST_W - 5 - tagWidth, ry + 4, originColor(row), false);
			String sub = isPart(row)
					? "配件 · " + (row.price() > 0 ? "兑换 " + row.price() + " 科研" : "无标价")
					: originLabel(row.origin()) + " · 弹匣 " + row.magazine() + " / 备弹 " + row.reserve();
			g.text(font, clip(sub, LIST_W - 10), rx + 5, ry + 15, SUB, false);
		}

		// Pagination.
		boolean prevHover = inRect(mouseX, mouseY, px + LIST_X, py + NAV_Y, 52, 16);
		boolean nextHover = inRect(mouseX, mouseY, px + 124, py + NAV_Y, 52, 16);
		drawButton(g, px + LIST_X, py + NAV_Y, 52, 16, "< 上一页", page > 0, prevHover, false);
		drawButton(g, px + 124, py + NAV_Y, 52, 16, "下一页 >", page + 1 < pages, nextHover, false);
		String counter = (page + 1) + "/" + pages;
		g.text(font, counter, px + LIST_X + (LIST_W - font.width(counter)) / 2, py + NAV_Y + 4, INK, false);

		ArmorySnapshot.Row selected = selectedRow();
		drawDetail(g, px, py, selected, mouseX - px, mouseY - py);
		drawActions(g, px, py, selected, mouseX - px, mouseY - py);

		String feedback = snapshot.message() != null && !snapshot.message().isEmpty()
				? snapshot.message()
				: localHint;
		if (feedback.startsWith("g2xmc.attachment.")) {
			feedback = Component.translatable(feedback).getString();
		}
		int feedbackColor = snapshot.message() != null && !snapshot.message().isEmpty() ? AMBER
				: !localHint.isEmpty() ? MINT : SUB;
		String shown = feedback.isEmpty()
				? "选择条目后操作；双击确认兑换，Esc 关闭"
				: feedback;
		g.text(font, clip(shown, PANEL_W - 16), px + 8, py + STATUS_Y, feedbackColor, false);
	}

	private void drawDetail(GuiGraphicsExtractor g, int px, int py, ArmorySnapshot.Row row, int mx, int my) {
		int dx = px + DETAIL_X;
		int dy = py + DETAIL_Y;
		g.fill(dx, dy, dx + DETAIL_W, dy + DETAIL_H, PANEL);
		g.fill(dx, dy, dx + DETAIL_W, dy + 1, TRACK);

		if (row == null) {
			List<String> lines = wrap("请从左侧选择一个枪械或配件", DETAIL_W - 12, 3);
			for (int i = 0; i < lines.size(); i++) {
				g.text(font, lines.get(i), dx + 6, dy + 10 + i * 11, SUB, false);
			}
			return;
		}

		String name = displayName(row);
		List<String> nameLines = wrap(name, DETAIL_W - 12, 2);
		int y = dy + 4;
		for (String line : nameLines) {
			g.text(font, line, dx + 6, y, INK, false);
			y += 10;
		}

		g.text(font, clip("来源: " + originLabel(row.origin()), DETAIL_W - 12), dx + 6, y + 2, AMBER, false);
		y += 12;
		g.text(font, clip("状态: " + slotLabel(row), DETAIL_W - 12), dx + 6, y + 2, SUB, false);
		y += 12;
		if (isPart(row)) {
			g.text(font, clip("位置: 背包格 " + row.slot(), DETAIL_W - 12), dx + 6, y + 2, SUB, false);
			y += 12;
			String price = row.price() > 0 ? "兑换价: " + row.price() + " 科研点" : "暂不可兑换";
			g.text(font, clip(price, DETAIL_W - 12), dx + 6, y + 2, row.price() > 0 ? MINT : DANGER, false);
			y += 14;
			List<String> notes = wrap("仅搜索获得且带来源标记的配件可兑换；每次消耗 1 件。", DETAIL_W - 12, 4);
			for (String line : notes) {
				g.text(font, line, dx + 6, y, SUB, false);
				y += 10;
			}
			return;
		}

		g.text(font, clip("弹匣 " + row.magazine() + " / 备弹 " + row.reserve(), DETAIL_W - 12),
				dx + 6, y + 2, SUB, false);
		y += 12;
		String exchange = row.price() > 0 ? "兑换价: " + row.price() + " 科研点" : "不可兑换";
		g.text(font, clip(exchange, DETAIL_W - 12), dx + 6, y + 2, row.price() > 0 ? MINT : SUB, false);
		y += 13;
		if (row.parts().isEmpty()) {
			g.text(font, "无可装卸配件", dx + 6, dy + 84, SUB, false);
			return;
		}
		partIndex = Math.min(partIndex, row.parts().size() - 1);
		var part = row.parts().get(partIndex);
		String source = part.installed() ? "已安装" : "背包 " + (part.slot() + 1);
		String counter = (partIndex + 1) + "/" + row.parts().size();
		g.text(font, clip(source + "  " + counter, DETAIL_W - 12), dx + 6, dy + 65, MINT, false);
		g.text(font, clip(part.label(), DETAIL_W - 12), dx + 6, dy + 77, INK, false);
		drawButton(g, dx + 4, dy + 91, 18, 16, "<", true, inRect(mx, my, DETAIL_X + 4, DETAIL_Y + 91, 18, 16), false);
		drawButton(g, dx + 25, dy + 91, 60, 16, part.installed() ? "卸下配件" : "安装配件",
				true, inRect(mx, my, DETAIL_X + 25, DETAIL_Y + 91, 60, 16), false);
		drawButton(g, dx + 88, dy + 91, 18, 16, ">", true, inRect(mx, my, DETAIL_X + 88, DETAIL_Y + 91, 18, 16), false);
	}

	private void drawActions(GuiGraphicsExtractor g, int px, int py, ArmorySnapshot.Row row, int mx, int my) {
		if (row == null) {
			return;
		}
		if (isPart(row)) {
			boolean armed = rowKey(row).equals(armedExchangeKey);
			boolean enabled = row.price() > 0;
			boolean hover = inRect(mx, my, DETAIL_X, ACTION_Y, DETAIL_W, 18);
			String label = armed ? "再次点击确认兑换" : (row.price() > 0 ? "兑换 " + row.price() + " 科研点" : "不可兑换");
			drawButton(g, px + DETAIL_X, py + ACTION_Y, DETAIL_W, 18, label,
					enabled, hover, armed);
			return;
		}

		for (int slot = 0; slot < 3; slot++) {
			int bx = px + DETAIL_X + slot * 36;
			int by = py + EQUIP_Y;
			boolean hover = inRect(mx, my, DETAIL_X + slot * 36, EQUIP_Y, 34, 16);
			boolean equipped = row.slot() == slot;
			drawButton(g, bx, by, 34, 16, slot == 0 ? "主1" : slot == 1 ? "主2" : "副",
					true, hover, equipped);
		}

		boolean storeEnabled = row.slot() >= 0;
		boolean storeHover = inRect(mx, my, DETAIL_X, ACTION_Y, 52, 18);
		drawButton(g, px + DETAIL_X, py + ACTION_Y, 52, 18, "存枪",
				storeEnabled, storeHover, false);

		boolean armed = rowKey(row).equals(armedExchangeKey);
		boolean exchangeEnabled = row.price() > 0;
		boolean exchangeHover = inRect(mx, my, DETAIL_X + 56, ACTION_Y, 54, 18);
		String exchangeLabel = armed ? "确认兑换" : (row.price() > 0 ? "兑换 " + row.price() : "兑换");
		drawButton(g, px + DETAIL_X + 56, py + ACTION_Y, 54, 18, exchangeLabel,
				exchangeEnabled, exchangeHover, armed);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (minecraft == null || minecraft.player == null) {
			return true;
		}
		if (minecraft.options.keyInventory.matchesMouse(event)) {
			onClose();
			return true;
		}
		if (!fitsPanel() || event.button() != 0 || snapshot == null) {
			return true;
		}
		int x = (int) (event.x() - panelX());
		int y = (int) (event.y() - panelY());

		if (inRect(x, y, LIST_X, NAV_Y, 52, 16)) {
			turnPage(page - 1);
			return true;
		}
		if (inRect(x, y, 124, NAV_Y, 52, 16)) {
			turnPage(page + 1);
			return true;
		}
		if (inRect(x, y, LIST_X, LIST_Y, LIST_W, ROWS * ROW_H)) {
			int cell = (y - LIST_Y) / ROW_H;
			if ((y - LIST_Y) % ROW_H < ROW_H - 2) {
				int index = cell;
				List<ArmorySnapshot.Row> rows = rows();
				if (index >= 0 && index < rows.size()) {
					ArmorySnapshot.Row row = rows.get(index);
					String key = rowKey(row);
					if (!key.equals(selectedKey)) {
						selectedKey = key;
						partIndex = 0;
						armedExchangeKey = null;
						localHint = "";
					}
				}
			}
			return true;
		}

		ArmorySnapshot.Row selected = selectedRow();
		if (selected == null) {
			return true;
		}
		if (!selected.parts().isEmpty() && inRect(x, y, DETAIL_X, DETAIL_Y + 91, DETAIL_W, 16)) {
			int count = selected.parts().size();
			armedExchangeKey = null;
			if (x < DETAIL_X + 24) partIndex = Math.floorMod(partIndex - 1, count);
			else if (x >= DETAIL_X + 86) partIndex = (partIndex + 1) % count;
			else send(ArmoryAction.FIT, selected.id(), partIndex);
			return true;
		}
		if (isPart(selected)) {
			if (inRect(x, y, DETAIL_X, ACTION_Y, DETAIL_W, 18)) {
				clickExchange(selected);
			}
			return true;
		}
		for (int slot = 0; slot < 3; slot++) {
			if (inRect(x, y, DETAIL_X + slot * 36, EQUIP_Y, 34, 16)) {
				clickEquip(selected, slot);
				return true;
			}
		}
		if (inRect(x, y, DETAIL_X, ACTION_Y, 52, 18)) {
			clickStore(selected);
			return true;
		}
		if (inRect(x, y, DETAIL_X + 56, ACTION_Y, 54, 18)) {
			clickExchange(selected);
			return true;
		}
		return true;
	}

	private void turnPage(int target) {
		int pages = pages();
		int clamped = Math.max(0, Math.min(target, pages - 1));
		if (clamped != page) {
			send(ArmoryAction.PAGE, ZERO_ID, clamped);
			selectedKey = null;
			partIndex = 0;
			armedExchangeKey = null;
			localHint = "";
		}
	}

	private void clickEquip(ArmorySnapshot.Row row, int slot) {
		if (!(row.slot() == slot)) {
			send("equip", row.id(), slot);
		}
		partIndex = 0;
		armedExchangeKey = null;
		localHint = "正在请求装备到" + equipLabel(slot) + "，请核对枪位";
	}

	private void clickStore(ArmorySnapshot.Row row) {
		if (row.slot() < 0) {
			localHint = "该枪已在库中";
			return;
		}
		send("store", row.id(), -1);
		armedExchangeKey = null;
		localHint = "已请求存枪";
	}

	private void clickExchange(ArmorySnapshot.Row row) {
		if (row.price() <= 0) {
			localHint = "该条目暂不可兑换";
			return;
		}
		String key = rowKey(row);
		int now = minecraft.player == null ? 0 : minecraft.player.tickCount;
		if (key.equals(armedExchangeKey) && now - armedExchangeAt <= 60) {
			armedExchangeKey = null;
			if (isPart(row)) {
				send("part", ZERO_ID, row.slot());
			} else {
				send("exchange", row.id(), row.price());
			}
			localHint = "";
		} else {
			armedExchangeKey = key;
			armedExchangeAt = now;
			localHint = "再次点击确认兑换";
		}
	}

	private void send(String action, UUID id, int slot) {
		if (snapshot == null || minecraft == null || minecraft.player == null
				|| minecraft.player.containerMenu != menu) {
			return;
		}
		if (!ClientPlayNetworking.canSend(ArmoryAction.TYPE)) {
			return;
		}
		ClientPlayNetworking.send(new ArmoryAction(menu.containerId, snapshot.version(), action, id, slot));
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = event.key();
		if (minecraft != null && (key == GLFW.GLFW_KEY_ESCAPE
				|| minecraft.options.keyInventory.matches(event))) {
			onClose();
			return true;
		}
		if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_PAGE_UP) {
			turnPage(page - 1);
			return true;
		}
		if (key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_PAGE_DOWN) {
			turnPage(page + 1);
			return true;
		}
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double dx, double dy) {
		if (dy != 0) {
			turnPage(page + (dy > 0 ? -1 : 1));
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
}
