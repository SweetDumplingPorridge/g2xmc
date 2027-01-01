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

/** 私人军械库：页签筛选当前页条目，选择枪械后配置槽位与配件，底部确认存枪或兑换。 */
public final class ArmoryScreen extends AbstractContainerScreen<ArmoryMenu> {
	private static final int PANEL_W = 308;
	private static final int PANEL_H = 232;
	private static final int ROWS = ArmorySnapshot.PAGE_SIZE;
	private static final int TAB_X = 8;
	private static final int TAB_Y = 32;
	private static final int TAB_W = 56;
	private static final int TAB_H = 16;
	private static final int TAB_STEP = 59;
	private static final int BODY_Y = 54;
	private static final int BODY_H = 134;
	private static final int LIST_X = 8;
	private static final int LIST_W = 148;
	private static final int ROW_H = 27;
	private static final int ROW_BOX_H = 26;
	private static final int NAV_Y = BODY_Y + ROWS * ROW_H + 1;
	private static final int NAV_W = 20;
	private static final int DETAIL_X = 160;
	private static final int DETAIL_Y = BODY_Y;
	private static final int DETAIL_W = 140;
	private static final int DETAIL_H = BODY_H;
	private static final int EQUIP_Y = DETAIL_Y + 52;
	private static final int FIT_Y = DETAIL_Y + 106;
	private static final int STATUS_Y = 191;
	private static final int BUTTON_Y = 203;
	private static final int STORE_W = 54;
	private static final int EXCHANGE_W = 90;
	private static final int EXCHANGE_X = PANEL_W - 8 - EXCHANGE_W;
	private static final int STORE_X = EXCHANGE_X - 4 - STORE_W;

	private enum Tab { CONFIG, VAULT, EXCHANGE }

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
	private Tab tab = Tab.CONFIG;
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
		return width >= PANEL_W + 12 && height >= PANEL_H + 8;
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

	private List<ArmorySnapshot.Row> visibleRows() {
		List<ArmorySnapshot.Row> all = rows();
		if (tab == Tab.VAULT) {
			return all;
		}
		List<ArmorySnapshot.Row> out = new ArrayList<>(all.size());
		for (ArmorySnapshot.Row row : all) {
			if (row == null) {
				continue;
			}
			if (tab == Tab.CONFIG ? !isPart(row) : row.price() > 0) {
				out.add(row);
			}
		}
		return out;
	}

	private ArmorySnapshot.Row selectedRow() {
		if (selectedKey == null) {
			return null;
		}
		for (ArmorySnapshot.Row row : visibleRows()) {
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

	private static ItemStack partStack(ArmorySnapshot.Row row) {
		if (!isPart(row)) {
			return dev.g2xmc.client.CombatHands.model(row.model());
		}
		Identifier id = parseAttachmentId(row.model());
		if (id == null) {
			return ItemStack.EMPTY;
		}
		Item item = BuiltInRegistries.ITEM.getValue(id);
		return item == null || item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
	}

	private static String ui(String key, String fallback) {
		return Component.translatableWithFallback(key, fallback).getString();
	}

	private static String tabLabel(Tab value) {
		return switch (value) {
			case CONFIG -> ui("screen.g2xmc.armory.tab.config", "配置");
			case VAULT -> ui("screen.g2xmc.armory.tab.vault", "枪库");
			case EXCHANGE -> ui("screen.g2xmc.armory.tab.exchange", "兑换");
		};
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

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		StationArt.backdrop(g, width, height);
		if (!fitsPanel()) {
			StationArt.label(g, font, "窗口过小，请调低界面缩放", 4, height / 2, Math.max(0, width - 8), StationArt.INK);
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
		int mx = mouseX - px;
		int my = mouseY - py;

		StationArt.panel(g, px, py, PANEL_W, PANEL_H, StationArt.PANEL);
		String heading = title == null ? "" : title.getString();
		if (heading.isEmpty()) {
			heading = ui("screen.g2xmc.armory.title", "军械库");
		}
		StationArt.title(g, font, "ARMORY", heading, px + 10, py + 5, 150);
		String tech = "科研点 " + (snapshot == null ? 0L : snapshot.tech());
		StationArt.label(g, font, tech, px + PANEL_W - 8 - font.width(tech), py + 10, 120, StationArt.GOLD);
		g.fill(px + 8, py + 50, px + PANEL_W - 8, py + 51, StationArt.LINE);

		Tab[] tabs = Tab.values();
		for (int i = 0; i < tabs.length; i++) {
			int tx = TAB_X + i * TAB_STEP;
			boolean active = tab == tabs[i];
			boolean hover = inRect(mx, my, tx, TAB_Y, TAB_W, TAB_H);
			StationArt.button(g, font, tabLabel(tabs[i]), px + tx, py + TAB_Y, TAB_W, TAB_H, active || hover, true);
		}

		if (snapshot == null) {
			String wait = "正在读取军械库数据…";
			StationArt.label(g, font, wait, px + (PANEL_W - font.width(wait)) / 2, py + 100,
					PANEL_W - 16, StationArt.MUTED);
			return;
		}

		List<ArmorySnapshot.Row> visible = visibleRows();
		for (int i = 0; i < ROWS && i < visible.size(); i++) {
			ArmorySnapshot.Row row = visible.get(i);
			int rx = LIST_X;
			int ry = BODY_Y + i * ROW_H;
			boolean selected = rowKey(row).equals(selectedKey);
			boolean hover = inRect(mx, my, rx, ry, LIST_W, ROW_BOX_H);
			StationArt.panel(g, px + rx, py + ry, LIST_W, ROW_BOX_H,
					selected ? StationArt.LINE : StationArt.BLACK);
			if (selected) {
				g.fill(px + rx, py + ry + 3, px + rx + 2, py + ry + ROW_BOX_H - 3, StationArt.GOLD);
			}
			StationArt.cell(g, px + rx + 3, py + ry + 5,
					"EXCLUSIVE".equals(row.origin()) || "SEARCH".equals(row.origin())
							? StationArt.GOLD : isPart(row) ? StationArt.MUTED : StationArt.INK);
			ItemStack icon = partStack(row);
			if (!icon.isEmpty()) {
				g.item(icon, px + rx + 3, py + ry + 5);
			}
			StationArt.label(g, font, displayName(row), px + rx + 23, py + ry + 4, LIST_W - 27,
					selected || hover ? StationArt.GOLD : StationArt.INK);
			String sub = slotLabel(row) + " · " + originLabel(row.origin())
					+ (row.price() > 0 ? " · 可兑换" : "");
			StationArt.label(g, font, sub, px + rx + 23, py + ry + 14, LIST_W - 27, StationArt.MUTED);
		}
		if (rows().isEmpty()) {
			String empty = "军械库为空";
			StationArt.label(g, font, empty, px + LIST_X + (LIST_W - font.width(empty)) / 2, py + 82,
					LIST_W, StationArt.MUTED);
		} else if (visible.isEmpty()) {
			String empty = tab == Tab.EXCHANGE
					? ui("screen.g2xmc.armory.empty.exchange", "本页无可兑换条目，可翻页或切换枪库")
					: ui("screen.g2xmc.armory.empty.config", "本页无枪械，可翻页或切换枪库");
			List<String> lines = wrap(empty, LIST_W - 8, 2);
			for (int i = 0; i < lines.size(); i++) {
				StationArt.label(g, font, lines.get(i), px + LIST_X + 4, py + BODY_Y + 46 + i * 11,
						LIST_W - 8, StationArt.MUTED);
			}
		}

		boolean prevHover = inRect(mx, my, LIST_X, NAV_Y, NAV_W, TAB_H);
		boolean nextHover = inRect(mx, my, LIST_X + LIST_W - NAV_W, NAV_Y, NAV_W, TAB_H);
		StationArt.button(g, font, "<", px + LIST_X, py + NAV_Y, NAV_W, TAB_H, prevHover, page > 0);
		StationArt.button(g, font, ">", px + LIST_X + LIST_W - NAV_W, py + NAV_Y, NAV_W, TAB_H,
				nextHover, page + 1 < pages);
		String counter = (page + 1) + "/" + pages;
		StationArt.label(g, font, counter, px + LIST_X + (LIST_W - font.width(counter)) / 2,
				py + NAV_Y + 4, LIST_W - 2 * NAV_W - 4, StationArt.INK);

		ArmorySnapshot.Row selected = selectedRow();
		drawDetail(g, px, py, selected, mx, my);
		drawBottom(g, px, py, selected, mx, my);

		String feedback = snapshot.message() != null && !snapshot.message().isEmpty()
				? snapshot.message()
				: localHint;
		if (feedback.startsWith("g2xmc.attachment.")) {
			feedback = Component.translatable(feedback).getString();
		}
		int feedbackColor = snapshot.message() != null && !snapshot.message().isEmpty() ? StationArt.GOLD
				: !localHint.isEmpty() ? StationArt.INK : StationArt.MUTED;
		String shown = feedback.isEmpty()
				? "选择条目后操作；双击确认兑换，Esc 关闭"
				: feedback;
		StationArt.label(g, font, shown, px + 8, py + STATUS_Y, PANEL_W - 16, feedbackColor);
	}

	private void drawDetail(GuiGraphicsExtractor g, int px, int py, ArmorySnapshot.Row row, int mx, int my) {
		int tx = px + DETAIL_X + 6;
		int maxW = DETAIL_W - 12;
		StationArt.panel(g, px + DETAIL_X, py + DETAIL_Y, DETAIL_W, DETAIL_H, StationArt.BLACK);

		if (row == null) {
			List<String> lines = wrap("请从左侧选择一个枪械或配件", maxW, 3);
			for (int i = 0; i < lines.size(); i++) {
				StationArt.label(g, font, lines.get(i), tx, py + DETAIL_Y + 10 + i * 11, maxW, StationArt.MUTED);
			}
			return;
		}

		StationArt.label(g, font, displayName(row), tx, py + DETAIL_Y + 5, maxW, StationArt.GOLD);
		StationArt.label(g, font, "来源: " + originLabel(row.origin()) + " · " + slotLabel(row),
				tx, py + DETAIL_Y + 17, maxW, StationArt.MUTED);
		if (isPart(row)) {
			StationArt.label(g, font, "位置: 背包格 " + row.slot(), tx, py + DETAIL_Y + 28, maxW, StationArt.MUTED);
			String price = row.price() > 0 ? "兑换价: " + row.price() + " 科研点" : "暂不可兑换";
			StationArt.label(g, font, price, tx, py + DETAIL_Y + 39, maxW,
					row.price() > 0 ? StationArt.GOLD : StationArt.MUTED);
			List<String> notes = wrap("仅搜索获得且带来源标记的配件可兑换；每次消耗 1 件。", maxW, 4);
			for (int i = 0; i < notes.size(); i++) {
				StationArt.label(g, font, notes.get(i), tx, py + DETAIL_Y + 56 + i * 11, maxW, StationArt.MUTED);
			}
			return;
		}

		StationArt.label(g, font, "弹匣 " + row.magazine() + " / 备弹 " + row.reserve(),
				tx, py + DETAIL_Y + 28, maxW, StationArt.INK);
		String exchange = row.price() > 0 ? "兑换价: " + row.price() + " 科研点" : "不可兑换";
		StationArt.label(g, font, exchange, tx, py + DETAIL_Y + 39, maxW,
				row.price() > 0 ? StationArt.GOLD : StationArt.MUTED);

		for (int slot = 0; slot < 3; slot++) {
			int bx = DETAIL_X + 4 + slot * 44;
			boolean hover = inRect(mx, my, bx, EQUIP_Y, 42, 16);
			StationArt.button(g, font, equipLabel(slot), px + bx, py + EQUIP_Y, 42, 16, hover, true);
			if (row.slot() == slot) {
				g.fill(px + bx, py + EQUIP_Y + 16, px + bx + 42, py + EQUIP_Y + 18, StationArt.GOLD);
			}
		}

		String handling = "人机工效  " + row.ergonomics();
		if (!row.parts().isEmpty()) {
			partIndex = Math.clamp(partIndex, 0, row.parts().size() - 1);
			int after = row.parts().get(partIndex).ergonomics();
			handling += " → " + after;
		}
		StationArt.label(g, font, handling, tx, py + DETAIL_Y + 72, maxW, StationArt.GOLD);
		if (row.parts().isEmpty()) {
			StationArt.label(g, font, "无可装卸配件", tx, py + DETAIL_Y + 86, maxW, StationArt.MUTED);
			return;
		}
		var part = row.parts().get(partIndex);
		String source = part.installed() ? "已安装" : "背包 " + (part.slot() + 1);
		String counter = (partIndex + 1) + "/" + row.parts().size();
		StationArt.label(g, font, part.label(), tx, py + DETAIL_Y + 83, maxW, StationArt.INK);
		StationArt.label(g, font, source + "  " + counter, tx, py + DETAIL_Y + 93, maxW, StationArt.MUTED);
		boolean prevHover = inRect(mx, my, DETAIL_X + 6, FIT_Y, 18, 16);
		boolean fitHover = inRect(mx, my, DETAIL_X + 26, FIT_Y, 88, 16);
		boolean nextHover = inRect(mx, my, DETAIL_X + 116, FIT_Y, 18, 16);
		StationArt.button(g, font, "<", px + DETAIL_X + 6, py + FIT_Y, 18, 16, prevHover, true);
		StationArt.button(g, font, part.installed() ? "卸下配件" : "安装配件",
				px + DETAIL_X + 26, py + FIT_Y, 88, 16, fitHover, true);
		StationArt.button(g, font, ">", px + DETAIL_X + 116, py + FIT_Y, 18, 16, nextHover, true);
	}

	private void drawBottom(GuiGraphicsExtractor g, int px, int py, ArmorySnapshot.Row row, int mx, int my) {
		boolean storeHover = inRect(mx, my, STORE_X, BUTTON_Y, STORE_W, 18);
		boolean storeEnabled = row != null && !isPart(row) && row.slot() >= 0;
		StationArt.button(g, font, "存枪", px + STORE_X, py + BUTTON_Y, STORE_W, 18, storeHover, storeEnabled);

		boolean exchangeHover = inRect(mx, my, EXCHANGE_X, BUTTON_Y, EXCHANGE_W, 18);
		boolean armed = row != null && rowKey(row).equals(armedExchangeKey);
		boolean exchangeEnabled = row != null && row.price() > 0;
		String label = armed ? "确认兑换" : row != null && row.price() > 0 ? "兑换 " + row.price() : "兑换";
		StationArt.button(g, font, label, px + EXCHANGE_X, py + BUTTON_Y, EXCHANGE_W, 18,
				armed || exchangeHover, exchangeEnabled);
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

		Tab[] tabs = Tab.values();
		for (int i = 0; i < tabs.length; i++) {
			if (inRect(x, y, TAB_X + i * TAB_STEP, TAB_Y, TAB_W, TAB_H)) {
				setTab(tabs[i]);
				return true;
			}
		}
		if (inRect(x, y, LIST_X, NAV_Y, NAV_W, TAB_H)) {
			turnPage(page - 1);
			return true;
		}
		if (inRect(x, y, LIST_X + LIST_W - NAV_W, NAV_Y, NAV_W, TAB_H)) {
			turnPage(page + 1);
			return true;
		}
		if (inRect(x, y, LIST_X, BODY_Y, LIST_W, ROWS * ROW_H)) {
			int cell = (y - BODY_Y) / ROW_H;
			if ((y - BODY_Y) % ROW_H < ROW_BOX_H) {
				int index = cell;
				List<ArmorySnapshot.Row> visible = visibleRows();
				if (index >= 0 && index < visible.size()) {
					ArmorySnapshot.Row row = visible.get(index);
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
		if (!isPart(selected) && !selected.parts().isEmpty()
				&& inRect(x, y, DETAIL_X + 6, FIT_Y, 128, 16)) {
			int count = selected.parts().size();
			armedExchangeKey = null;
			if (inRect(x, y, DETAIL_X + 6, FIT_Y, 18, 16)) {
				partIndex = Math.floorMod(partIndex - 1, count);
			} else if (inRect(x, y, DETAIL_X + 116, FIT_Y, 18, 16)) {
				partIndex = (partIndex + 1) % count;
			} else if (inRect(x, y, DETAIL_X + 26, FIT_Y, 88, 16)) {
				send(ArmoryAction.FIT, selected.id(), Math.max(0, Math.min(partIndex, count - 1)));
			}
			return true;
		}
		if (!isPart(selected)) {
			for (int slot = 0; slot < 3; slot++) {
				if (inRect(x, y, DETAIL_X + 4 + slot * 44, EQUIP_Y, 42, 16)) {
					clickEquip(selected, slot);
					return true;
				}
			}
		}
		if (inRect(x, y, STORE_X, BUTTON_Y, STORE_W, 18)) {
			if (!isPart(selected)) {
				clickStore(selected);
			}
			return true;
		}
		if (inRect(x, y, EXCHANGE_X, BUTTON_Y, EXCHANGE_W, 18)) {
			clickExchange(selected);
			return true;
		}
		return true;
	}

	private void setTab(Tab target) {
		if (tab == target) {
			return;
		}
		tab = target;
		armedExchangeKey = null;
		localHint = "";
		if (selectedKey != null && selectedRow() == null) {
			selectedKey = null;
			partIndex = 0;
		}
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
