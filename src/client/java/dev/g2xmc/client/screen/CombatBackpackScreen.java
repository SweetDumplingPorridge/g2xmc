package dev.g2xmc.client.screen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import dev.g2xmc.client.ClientCombat;
import dev.g2xmc.client.ClientProfile;
import dev.g2xmc.combat.CombatBackpackMenu;
import dev.g2xmc.combat.CombatBackpackNetwork;
import dev.g2xmc.combat.CombatEating;
import dev.g2xmc.combat.CombatManualPickup;
import net.minecraft.world.entity.item.ItemEntity;
import dev.g2xmc.net.CombatEatProgressPayload;
import dev.g2xmc.net.CombatPickupReceiptPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import org.lwjgl.glfw.GLFW;

/**
 * Read-only field inventory. Vanilla owns screen lifetime, slot and menu data
 * sync. Actions sent here are server-bound eating and nearby pickup intents.
 */
public final class CombatBackpackScreen extends AbstractContainerScreen<CombatBackpackMenu> {
	private static final String KEY = "menu.g2xmc.combat_backpack.";
	private static final int COLD = 0xFF8BCFC2;
	private static final int WARNING = 0xFFFF9983;
	private static final int PICKUP_FEEDBACK_TICKS = 60;
	private final ExtraGrid extension;
	private int selected = -1;
	private int lastRequestTick = -100;
	private int lastPickupFeedbackTick = -100;
	private int pickupFeedbackCode;
	private CombatBackpackNetwork.PickupPayload pendingPickup;
	private boolean emergencyArmed;
	private boolean emergencyHeld;
	private int lastEmergencyTick = -100;
	private int lastEmergencyFeedbackTick = -100;
	private boolean showResponse;
	private boolean confirmHeld;
	// Keep a small in-flight window: two clicks can precede the first server reply.
	// Rejected requests need not have progress packets, so never wait on this map.
	private final LinkedHashMap<UUID, Integer> requests = new LinkedHashMap<>();
	private CombatEatProgressPayload progress;
	private List<ItemEntity> nearby = List.of();
	private int nearbyTick = -1;
	private int lastPickupTick = -100;
	private boolean nearbyExpanded = true;

	/** Full-screen three-column layout, 320×240 through 854×480. */
	private record Layout(int width, int height, int margin, int gap, int barH,
			int contentY, int contentH, int leftW, int centerW, int rightW, int pitch) {
		private static final int MIN_WIDTH = 320;
		private static final int MIN_HEIGHT = 240;

		static Layout fit(int width, int height) {
			int margin = width < 520 ? 6 : 8;
			int gap = width < 520 ? 4 : 6;
			int barH = 28;
			int contentY = margin + barH + gap;
			int contentH = height - margin - contentY;
			int leftW;
			int rightW;
			if (width >= 620) {
				leftW = 150;
				rightW = 172;
			} else if (width >= 520) {
				leftW = 112;
				rightW = 132;
			} else {
				leftW = 62;
				rightW = 72;
			}
			int contentW = width - 2 * margin - 2 * gap;
			int centerW = contentW - leftW - rightW;
			int pitch = Math.min(26, Math.min(centerW / 9, (contentH - 112) / 4));
			pitch = Math.max(16, pitch);
			return new Layout(width, height, margin, gap, barH, contentY, contentH,
					leftW, centerW, rightW, pitch);
		}

		boolean fits() {
			return width >= MIN_WIDTH && height >= MIN_HEIGHT;
		}

		boolean compact() {
			return width < 520;
		}

		int barX() { return margin; }
		int barY() { return margin; }
		int barW() { return width - 2 * margin; }
		int leftX() { return margin; }
		int centerX() { return leftX() + leftW + gap; }
		int rightX() { return centerX() + centerW + gap; }
		int gridX() { return centerX() + (centerW - 9 * pitch) / 2; }
		int gridY() { return contentY + 22; }
		int gridBottom() { return gridY() + 4 * pitch; }
		int cellX(int slot) { return gridX() + slot % 9 * pitch; }
		int cellY(int slot) { return gridY() + ((slot / 9 + 3) % 4) * pitch; }
		int itemX(int slot) { return cellX(slot) + (pitch - 16) / 2; }
		int itemY(int slot) { return cellY(slot) + (pitch - 16) / 2; }
		int slotAt(double mx, double my) {
			for (int slot = 0; slot < 36; slot++) {
				double dx = mx - cellX(slot);
				double dy = my - cellY(slot);
				if (dx >= 0 && dx < pitch && dy >= 0 && dy < pitch) {
					return slot;
				}
			}
			return -1;
		}
		int actionX() { return centerX() + 8; }
		int actionY() { return gridBottom() + 14; }
		int actionW() { return centerW - 16; }
		boolean actionAt(double mx, double my) {
			return mx >= actionX() && mx < actionX() + actionW()
					&& my >= actionY() && my < actionY() + 18;
		}
		int panelPad() { return compact() ? 5 : 8; }
		int infoNameY() { return contentY + 31; }
		int metricStartY() { return contentY + 43; }
		int metricRowHeight() { return compact() ? 16 : 19; }
		boolean shortPanel() { return contentH < 228; }
		int emergencyTitleY() { return metricStartY() + (shortPanel() ? 0 : 3 * metricRowHeight()) + 4; }
		int columns() { return compact() ? 3 : leftW < 144 ? 4 : 6; }
		int wornX(int i) { return leftX() + (leftW() - 20 * columns()) / 2 + 2 + 20 * (i % columns()); }
		int wornY(int i) { return emergencyCellY() + 32 + 20 * (i / columns()); }
		int emergencyCellX() { return leftX() + panelPad(); }
		int emergencyCellY() { return emergencyTitleY() + 12; }
		boolean emergencyAt(double mx, double my) {
			int ex = emergencyCellX(), ey = emergencyCellY();
			return mx >= ex && mx < ex + 16 && my >= ey && my < ey + 16;
		}
	}

	public void acceptProgress(CombatEatProgressPayload update) {
		if (minecraft.player == null || minecraft.player.containerMenu != menu
				|| !update.isValid() || requests.getOrDefault(update.requestId(), -1) != update.slot()) return;
		if (progress != null && !progress.requestId().equals(update.requestId())) return;
		switch (update.state()) {
			case CombatEatProgressPayload.ACTIVE -> {
				if (update.total() > 0) progress = update;
			}
			case CombatEatProgressPayload.FINISHED, CombatEatProgressPayload.CANCELLED -> {
				requests.remove(update.requestId());
				progress = null;
			}
		}
	}

	/** Only the newest request in this menu may publish a pickup verdict. */
	public void acceptPickupReceipt(CombatPickupReceiptPayload receipt) {
		if (minecraft.player == null || minecraft.player.containerMenu != menu || pendingPickup == null
				|| !receipt.matches(pendingPickup.menuId(), pendingPickup.session(), pendingPickup.request())) return;
		pendingPickup = null;
		pickupFeedbackCode = receipt.outcomeCode();
		lastPickupFeedbackTick = minecraft.player.tickCount;
	}

	/** One server intent; the client never moves the stack itself. */
	private void swapEmergency(int inventoryIndex) {
		if (minecraft.player == null || minecraft.player.containerMenu != menu
				|| eatingSlot() >= 0 || menu.emergencyBusy()
				|| inventoryIndex < 0 || inventoryIndex > 35) {
			return;
		}
		int now = minecraft.player.tickCount;
		if (now - lastEmergencyTick < 5
				|| !ClientPlayNetworking.canSend(CombatBackpackNetwork.EmergencyPayload.TYPE)) {
			return;
		}
		var request = menu.emergencyRequest(inventoryIndex);
		if (request != null) {
			lastEmergencyTick = now;
			lastEmergencyFeedbackTick = now;
			ClientPlayNetworking.send(request);
		}
	}

	private int eatingSlot() {
		return progress == null ? -1 : progress.slot();
	}

	public CombatBackpackScreen(CombatBackpackMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		extension = new ExtraGrid(menu.extra);
	}

	private static Component text(String id) {
		return Component.translatable(KEY + id);
	}

	private static Component tf(String id, String fallback) {
		return Component.translatableWithFallback(KEY + id, fallback);
	}

	private static boolean food(ItemStack stack) {
		return !stack.isEmpty() && stack.has(DataComponents.FOOD) && stack.has(DataComponents.CONSUMABLE);
	}

	private ItemStack stack(int slot) {
		return slot < 0 || slot >= 36 ? ItemStack.EMPTY : menu.getSlot(slot).getItem();
	}

	private String clip(Component label, int available) {
		String value = label.getString();
		return font.width(value) <= available ? value
				: font.plainSubstrByWidth(value, Math.max(0, available - font.width("…"))) + "…";
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		// Vanilla owns menu sync; every slot is drawn once from the synced stack.
		Layout p = Layout.fit(width, height);
		StationArt.backdrop(g, width, height);
		if (!p.fits()) {
			StationArt.label(g, font, text("small").getString(), 4, height / 2, width - 8, StationArt.INK);
			return;
		}
		int active = eatingSlot();
		int focus = active >= 0 ? active : selected;
		int occupied = 0;
		for (int i = 0; i < 36; i++) {
			if (!stack(i).isEmpty()) occupied++;
		}
		refreshNearby();
		int hover = p.slotAt(mouseX, mouseY);
		if (p.compact() && nearbyExpanded && nearbyRowAt(p, mouseX, mouseY) >= 0) {
			hover = -1;
		}
		drawTopBar(g, p);
		drawStatus(g, p);
		drawEmergency(g, p, mouseX, mouseY);
		StationArt.panel(g, p.centerX(), p.contentY(), p.centerW(), p.contentH(), StationArt.PANEL);
		drawGrid(g, p, focus, hover, occupied);
		drawAction(g, p, focus, active >= 0, p.actionAt(mouseX, mouseY));
		int top = p.actionY() + 36;
		extension.fit(p.centerX() + p.centerW()/2, top, p.centerW() - 4, p.contentY() + p.contentH() - top);
		extension.draw(g, font, mouseX, mouseY);
		drawWorn(g, p, mouseX, mouseY);
		drawNearby(g, p, mouseX, mouseY);
		if (!stack(hover).isEmpty()) {
			g.setTooltipForNextFrame(font, stack(hover), mouseX, mouseY);
		}
	}

	private void refreshNearby() {
		if (minecraft.player == null || minecraft.level == null) {
			nearby = List.of();
			nearbyTick = -1;
			return;
		}
		if (nearbyTick == minecraft.player.tickCount) return;
		nearbyTick = minecraft.player.tickCount;
		double maxSq = CombatManualPickup.NEARBY_RADIUS * CombatManualPickup.NEARBY_RADIUS;
		List<ItemEntity> found = new ArrayList<>(minecraft.level.getEntitiesOfClass(ItemEntity.class,
				minecraft.player.getBoundingBox().inflate(CombatManualPickup.NEARBY_RADIUS),
				item -> item.isAlive() && !item.isRemoved() && !item.getItem().isEmpty()));
		found.removeIf(item -> minecraft.player.distanceToSqr(item) > maxSq);
		found.sort(Comparator.comparingDouble(item -> minecraft.player.distanceToSqr(item)));
		nearby = List.copyOf(found.subList(0, Math.min(5, found.size())));
	}

	private boolean compactLayout(Layout p) {
		return p.compact();
	}

	private boolean compactToggleAt(Layout p, double mx, double my) {
		if (!p.compact()) return false;
		int x = p.rightX() + 4, y = p.contentY() + 3, w = p.rightW() - 8;
		return mx >= x && mx < x + w && my >= y && my < y + 16;
	}

	private int nearbyRowHeight(Layout p) {
		return p.compact() ? 18 : 20;
	}

	private int nearbyMaxRows(Layout p, boolean status) {
		int top = p.contentY() + 22;
		int bottom = p.contentY() + p.contentH() - 6 - (status ? 11 : 0);
		return Math.max(0, Math.min(5, (bottom - top) / nearbyRowHeight(p)));
	}

	private int nearbyVisibleRows(Layout p) {
		return Math.min(nearby.size(), nearbyMaxRows(p, compactPickupStatus() != null));
	}

	private int nearbyRowAt(Layout p, double mx, double my) {
		if (p.compact() && !nearbyExpanded) return -1;
		int x = p.rightX() + 4, w = p.rightW() - 8, y = p.contentY() + 22;
		if (mx < x || mx >= x + w || my < y) return -1;
		int row = (int) ((my - y) / nearbyRowHeight(p));
		return row >= 0 && row < nearbyVisibleRows(p) ? row : -1;
	}

	private boolean compactPanelAt(Layout p, double mx, double my) {
		if (!p.compact() || !nearbyExpanded) return false;
		int x = p.rightX() + 4, w = p.rightW() - 8, y = p.contentY() + 22;
		int height = nearbyVisibleRows(p) * nearbyRowHeight(p)
				+ (compactPickupStatus() != null ? 11 : 0);
		return mx >= x && mx < x + w && my >= y && my < y + height;
	}

	private void drawTopBar(GuiGraphicsExtractor g, Layout p) {
		StationArt.panel(g, p.barX(), p.barY(), p.barW(), p.barH(), StationArt.PANEL);
		String tab = clip(tf("tab", "背包"), 80);
		int tabWidth = Math.max(36, font.width(tab) + 14);
		int tabX = p.barX() + p.barW() - tabWidth - 8;
		int tabY = p.barY() + (p.barH() - 16) / 2;
		StationArt.panel(g, tabX - 80, tabY, 76, 16, StationArt.LINE);
		StationArt.label(g, font, "Ctrl 存入 +" + menu.extra.capacity(), tabX - 73, tabY + 4, 65, StationArt.INK);
		g.fill(tabX, tabY, tabX + tabWidth, tabY + 16, StationArt.GOLD);
		StationArt.label(g, font, tab, tabX + (tabWidth - font.width(tab)) / 2, tabY + 4,
				tabWidth - 10, StationArt.BLACK);
		StationArt.title(g, font, "TACTICAL", title.getString(), p.barX() + 8, p.barY() + 2,
				Math.max(0, tabX - 177 - p.barX() - 8));
		StationArt.button(g, font, "扫描  " + dev.g2xmc.client.SignalCompassClient.target(),
				tabX - 170, tabY, 86, 16, false, true);
	}

	private void drawStatus(GuiGraphicsExtractor g, Layout p) {
		int pad = p.panelPad();
		StationArt.panel(g, p.leftX(), p.contentY(), p.leftW(), p.contentH(), StationArt.PANEL);
		StationArt.title(g, font, "STATUS", tf("character", "角色").getString(),
				p.leftX() + pad, p.contentY() + 4, p.leftW() - 2 * pad);
		StationArt.label(g, font, GrowthUi.characterName(ClientProfile.active()),
				p.leftX() + pad, p.infoNameY(), p.leftW() - 2 * pad, StationArt.GOLD);
		if (minecraft.player == null || p.shortPanel()) return;
		var player = minecraft.player;
		float health = player.getHealth();
		float maxHealth = Math.max(1f, player.getMaxHealth());
		int healthNow = (int) Math.ceil(health), healthMax = (int) Math.ceil(maxHealth);
		String healthText = p.compact() ? Integer.toString(healthNow) : healthNow + "/" + healthMax;
		drawMetric(g, p, 0, tf("health", "生命").getString(), healthText,
				health / maxHealth, StationArt.GOLD);
		float food = ClientCombat.food(player.getFoodData().getFoodLevel());
		int tenths = Math.round(food * 10);
		String foodText = tenths % 10 == 0 ? Integer.toString(tenths / 10) : tenths / 10 + "." + tenths % 10;
		if (!p.compact()) foodText += "/20";
		drawMetric(g, p, 1, tf("hunger", "饥饿").getString(), foodText, food / 20f, StationArt.INK);
		float stamina = ClientCombat.stamina(), staminaMax = ClientCombat.staminaMax();
		boolean known = !Float.isNaN(stamina) && !Float.isNaN(staminaMax) && staminaMax > 0;
		String staminaText = "—";
		float staminaFraction = 0f;
		if (known) {
			int now = (int) Math.ceil(stamina), max = (int) Math.ceil(staminaMax);
			staminaText = p.compact() ? Integer.toString(now) : now + "/" + max;
			staminaFraction = stamina / staminaMax;
		}
		drawMetric(g, p, 2, tf("stamina", "耐力").getString(), staminaText,
				staminaFraction, StationArt.MUTED);
	}

	private void drawMetric(GuiGraphicsExtractor g, Layout p, int row, String label, String value,
			float fraction, int color) {
		int x = p.leftX() + p.panelPad();
		int right = p.leftX() + p.leftW() - p.panelPad();
		int y = p.metricStartY() + row * p.metricRowHeight();
		int valueWidth = font.width(value);
		int labelWidth = Math.max(0, right - x - valueWidth - 2);
		if (labelWidth > 0) {
			StationArt.label(g, font, label, x, y, labelWidth, StationArt.MUTED);
		}
		if (valueWidth <= right - x) {
			StationArt.label(g, font, value, right - valueWidth, y, valueWidth + 1,
					value.equals("—") ? StationArt.MUTED : StationArt.INK);
		}
		int barY = y + 10;
		g.fill(x, barY, right, barY + 3, StationArt.LINE);
		int pixels = (int) Math.round(Math.max(0f, Math.min(1f, fraction)) * (right - x));
		if (pixels > 0) g.fill(x, barY, x + pixels, barY + 3, color);
	}

	private void drawGrid(GuiGraphicsExtractor g, Layout p, int focus, int hover, int occupied) {
		int pad = 8;
		int headerY = p.contentY() + 6;
		String count = occupied + " / 36";
		StationArt.label(g, font, tf("items", "物品格").getString(), p.centerX() + pad, headerY,
				Math.max(0, p.centerW() - 2 * pad - font.width(count) - 4), StationArt.MUTED);
		StationArt.label(g, font, count, p.centerX() + p.centerW() - pad - font.width(count),
				headerY, font.width(count) + 1, StationArt.GOLD);
		for (int i = 0; i < 36; i++) {
			drawCell(g, p, i, i == focus, i == hover);
		}
	}

	private Component pickupStatusText() {
		int code = pickupFeedbackCode;
		CombatManualPickup.Outcome[] outcomes = CombatManualPickup.Outcome.values();
		if (code <= 0 || code > outcomes.length) return null;
		String key = "pickup." + outcomes[code - 1].name().toLowerCase(Locale.ROOT);
		return text(key);
	}

	private int pickupStatusColor() {
		CombatManualPickup.Outcome[] outcomes = CombatManualPickup.Outcome.values();
		if (pickupFeedbackCode <= 0 || pickupFeedbackCode > outcomes.length) return StationArt.MUTED;
		CombatManualPickup.Outcome outcome = outcomes[pickupFeedbackCode - 1];
		return outcome == CombatManualPickup.Outcome.PICKED_UP || outcome == CombatManualPickup.Outcome.PARTIAL
				? COLD : WARNING;
	}

	private Component compactPickupStatus() {
		if (minecraft.player == null
				|| minecraft.player.tickCount - lastPickupFeedbackTick > PICKUP_FEEDBACK_TICKS) {
			return null;
		}
		return pickupStatusText();
	}

	private void drawNearby(GuiGraphicsExtractor g, Layout p, int mouseX, int mouseY) {
		if (!p.fits()) return;
		refreshNearby();
		StationArt.panel(g, p.rightX(), p.contentY(), p.rightW(), p.contentH(), StationArt.PANEL);
		int listX = p.rightX() + 4;
		int listW = p.rightW() - 8;
		int headerY = p.contentY() + 3;
		if (p.compact()) {
			boolean toggleHover = compactToggleAt(p, mouseX, mouseY);
			String toggleLabel = clip(Component.literal(text("nearby").getString() + " " + nearby.size()
					+ (nearbyExpanded ? " v" : " >")), listW - 6);
			StationArt.button(g, font, toggleLabel, listX, headerY, listW, 16, toggleHover, true);
			if (!nearbyExpanded) {
				Component pickup = compactPickupStatus();
				if (pickup != null) {
					StationArt.label(g, font, pickup.getString(), listX + 1, p.contentY() + 22,
							listW - 2, pickupStatusColor());
				}
				return;
			}
		} else {
			StationArt.label(g, font, text("nearby").getString(), listX + 2, p.contentY() + 6,
					listW - 4, StationArt.GOLD);
		}
		Component pickup = compactPickupStatus();
		int rows = nearbyVisibleRows(p);
		int listY = p.contentY() + 22;
		int rowH = nearbyRowHeight(p);
		int hover = nearbyRowAt(p, mouseX, mouseY);
		for (int i = 0; i < rows; i++) {
			ItemStack drop = nearby.get(i).getItem();
			int ry = listY + i * rowH;
			StationArt.panel(g, listX, ry, listW, rowH - 2,
					i == hover ? StationArt.LINE : StationArt.BLACK);
			g.item(drop, listX + 2, ry + 1);
			String label = drop.getHoverName().getString() + " ×" + drop.getCount();
			StationArt.label(g, font, label, listX + 20, ry + 5, listW - 22,
					i == hover ? StationArt.INK : StationArt.MUTED);
		}
		if (pickup != null) {
			int sy = listY + rows * rowH;
			StationArt.label(g, font, pickup.getString(), listX + 1, sy + 1, listW - 2, pickupStatusColor());
		}
		if (hover >= 0 && hover < rows) {
			g.setTooltipForNextFrame(font, nearby.get(hover).getItem(), mouseX, mouseY);
		}
	}

	private void pickup(UUID entityId) {
		if (minecraft.player == null || minecraft.player.containerMenu != menu) return;
		int now = minecraft.player.tickCount;
		if (now - lastPickupTick < 5 || !ClientPlayNetworking.canSend(CombatBackpackNetwork.PickupPayload.TYPE)) {
			return;
		}
		var request = menu.pickupRequest(entityId);
		if (request != null) {
			lastPickupTick = now;
			pendingPickup = request;
			pickupFeedbackCode = 0;
			lastPickupFeedbackTick = -100;
			ClientPlayNetworking.send(request);
		}
	}

	private void drawCell(GuiGraphicsExtractor g, Layout p, int index, boolean focus, boolean hover) {
		int x = p.itemX(index), y = p.itemY(index);
		ItemStack item = stack(index);
		int accent = focus ? StationArt.GOLD : hover ? StationArt.INK
				: food(item) ? COLD : StationArt.LINE;
		if (focus) {
			g.fill(x - 1, y - 1, x + 17, y, StationArt.GOLD);
			g.fill(x - 1, y + 16, x + 17, y + 17, StationArt.GOLD);
			g.fill(x - 1, y, x, y + 16, StationArt.GOLD);
			g.fill(x + 16, y, x + 17, y + 16, StationArt.GOLD);
		}
		StationArt.cell(g, x, y, accent);
		if (!item.isEmpty()) {
			g.item(item, x, y);
			g.itemDecorations(font, item, x, y);
		}
	}

	private void drawAction(GuiGraphicsExtractor g, Layout p, int focus, boolean eating, boolean hover) {
		ItemStack item = stack(focus);
		int left = p.actionX(), width = p.actionW(), right = left + width;
		Component name = item.isEmpty() ? text("choose") : item.getHoverName();
		StationArt.label(g, font, name.getString(), left, p.gridBottom() + 3, width,
				item.isEmpty() ? StationArt.MUTED : StationArt.INK);
		boolean enabled = !eating && food(item);
		String label = clip(text(eating ? "eating" : "eat"), width - 4);
		StationArt.button(g, font, label, left, p.actionY(), width, 18, hover && enabled, enabled);
		int statusY = p.actionY() + 23;
		int closeY = p.contentY() + p.contentH() - 12;
		StationArt.label(g, font, text(progress == null ? "close_only" : "close").getString(),
				p.centerX() + 8, closeY, p.centerW() - 16, StationArt.MUTED);
		if (eating && progress != null) {
			int total = progress.total(), remaining = progress.remaining();
			int done = Math.max(0, total - remaining);
			int barY = p.actionY() + 19;
			g.fill(left, barY, right, barY + 3, StationArt.LINE);
			int pixels = (int) ((long) done * width / total);
			if (pixels > 0) g.fill(left, barY, left + pixels, barY + 3, StationArt.GOLD);
			StationArt.label(g, font, (100L * done / total) + "%", left, statusY, width, StationArt.GOLD);
			return;
		}
		Component reason = refusal();
		Component hint = eating ? text("waiting") : reason != null ? reason
				: item.isEmpty() ? text("hint") : food(item) ? text("ready") : text("not_food");
		StationArt.label(g, font, hint.getString(), left, statusY, width,
				!eating && reason != null ? WARNING : StationArt.MUTED);
	}

	/** Last server swap verdict, only while its short feedback window is open. */
	private Component emergencyReply() {
		if (minecraft.player == null
				|| minecraft.player.tickCount - lastEmergencyFeedbackTick > PICKUP_FEEDBACK_TICKS) {
			return null;
		}
		int code = menu.emergencyResponseCode();
		CombatBackpackMenu.EmergencySwap[] states = CombatBackpackMenu.EmergencySwap.values();
		if (code <= 0 || code > states.length) {
			return null;
		}
		return text("swap." + states[code - 1].name().toLowerCase(Locale.ROOT));
	}

	/**
	 * The treatment API exposes remaining ticks, not the total. The first observed
	 * remaining value is the total; the item's consume time is a stable fallback.
	 */


	private void drawEmergency(GuiGraphicsExtractor g, Layout p, int mouseX, int mouseY) {
		int pad = p.panelPad();
		StationArt.label(g, font, Component.translatable("screen.g2xmc.emergency_slot").getString(),
				p.leftX() + pad, p.emergencyTitleY(), p.leftW() - 2 * pad, StationArt.INK);
		ItemStack stack = menu.emergencyStack();
		int ex = p.emergencyCellX(), ey = p.emergencyCellY();
		boolean hover = p.emergencyAt(mouseX, mouseY);
		StationArt.cell(g, ex, ey, emergencyArmed ? StationArt.GOLD : hover ? StationArt.INK : StationArt.LINE);
		if (!stack.isEmpty()) {
			g.item(stack, ex, ey);
			g.itemDecorations(font, stack, ex, ey);
		}
		boolean busy = menu.emergencyBusy();
		int remaining = menu.emergencyRemainingTicks();
		int total = busy ? menu.emergencyTotalTicks() : 0;
		if (busy && total > 0 && remaining > 0) {
			int done = Math.max(0, total - Math.min(remaining, total));
			int pixels = (int) ((long) done * 16 / total);
			g.fill(ex, ey + 14, ex + 16, ey + 16, StationArt.LINE);
			if (pixels > 0) g.fill(ex, ey + 14, ex + pixels, ey + 16, StationArt.GOLD);
		} else if (!busy && menu.emergencyCooldownTicks() > 0) {
			g.fill(ex, ey + 15, ex + 16, ey + 16, StationArt.LINE);
		}
		Component reply = emergencyReply();
		Component status;
		int color = StationArt.MUTED;
		if (reply != null) {
			status = reply;
			color = menu.emergencyResponseCode() == CombatBackpackMenu.EmergencySwap.SWAPPED.ordinal() + 1
					? COLD : WARNING;
		} else if (busy) {
			status = text("emergency.busy");
			color = StationArt.GOLD;
		} else if (menu.emergencyCooldownTicks() > 0) {
			status = Component.translatable(KEY + "emergency.cooldown",
					(menu.emergencyCooldownTicks() + 19) / 20);
		} else if (stack.isEmpty()) {
			status = text("emergency.empty");
		} else {
			status = text(emergencyArmed ? "emergency.armed" : "emergency.ready");
		}
		if (p.compact()) {
			StationArt.label(g, font, status.getString(), ex, ey + 20, p.leftW() - 2 * pad, color);
		} else {
			int tx = ex + 22, right = p.leftX() + p.leftW() - pad;
			String title = stack.isEmpty() ? Component.translatable("screen.g2xmc.emergency_slot").getString()
					: stack.getHoverName().getString()
							+ (stack.getCount() > 1 ? " ×" + stack.getCount() : "");
			StationArt.label(g, font, title, tx, ey, right - tx, StationArt.INK);
			StationArt.label(g, font, status.getString(), tx, ey + 9, right - tx, color);
		}
		if (hover && !stack.isEmpty()) {
			g.setTooltipForNextFrame(font, stack, mouseX, mouseY);
		}
	}

	private Component refusal() {
		int code = menu.responseCode();
		if (!showResponse || code <= 0) return null;
		CombatEating.Start[] states = CombatEating.Start.values();
		if (code > states.length) return text("unavailable");
		CombatEating.Start response = states[code - 1];
		return response == CombatEating.Start.STARTED ? null
				: text(response.name().toLowerCase(Locale.ROOT));
	}

	private void eat() {
		if (minecraft.player == null || minecraft.player.containerMenu != menu
				|| eatingSlot() >= 0 || !food(stack(selected))) return;
		emergencyArmed = false;
		// Only a click debounce. No local food use, progress timer or completion.
		int now = minecraft.player.tickCount;
		if (now - lastRequestTick < 5 || !ClientPlayNetworking.canSend(CombatBackpackNetwork.EatPayload.TYPE)) {
			return;
		}
		var request = menu.eatRequest(selected);
		if (request != null) {
			lastRequestTick = now;
			showResponse = true;
			if (requests.size() >= 16) requests.pollFirstEntry();
			requests.put(new UUID(request.session(), request.request()), selected);
			ClientPlayNetworking.send(request);
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		Layout header = Layout.fit(width, height);
		int tabX = header.barX() + header.barW() - Math.max(36, font.width(clip(tf("tab", "背包"), 80)) + 14) - 8;
		if (event.button() == 0 && header.fits() && StationArt.over(event.x(), event.y(), tabX - 170,
				header.barY() + (header.barH() - 16) / 2, 86, 16)) {
			if (!doubleClick) dev.g2xmc.client.SignalCompassClient.request(true);
			return true;
		}
		// The inventory binding may be a mouse button; keyPressed cannot see that.
		if (dev.g2xmc.client.CombatInput.backpackKey().matchesMouse(event)) {
			onClose();
			return true;
		}
		Layout p = Layout.fit(width, height);
		if (event.button() != 0 || !p.fits() || eatingSlot() >= 0) return true;
		// The emergency strip comes first: it is outside the 36-cell hit-test grid.
		if (p.emergencyAt(event.x(), event.y())) {
			emergencyArmed = !emergencyArmed;
			return true;
		}
		if (emergencyArmed) {
			// Armed: the next click only picks the partner slot, or disarms.
			emergencyArmed = false;
			int target = p.slotAt(event.x(), event.y());
			if (target >= 0) {
				swapEmergency(target);
			}
			return true;
		}
		refreshNearby();
		if (compactLayout(p)) {
			if (compactToggleAt(p, event.x(), event.y())) {
				nearbyExpanded = !nearbyExpanded;
				return true;
			}
			int row = nearbyRowAt(p, event.x(), event.y());
			if (row >= 0 && row < nearby.size() && !doubleClick) {
				pickup(nearby.get(row).getUUID());
				return true;
			}
			if (compactPanelAt(p, event.x(), event.y())) {
				return true;
			}
		} else {
			int row = nearbyRowAt(p, event.x(), event.y());
			if (row >= 0 && row < nearby.size() && !doubleClick) {
				pickup(nearby.get(row).getUUID());
				return true;
			}
		}
		if (extension.click(event, id -> {
			if (!doubleClick && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
		})) return true;
		for (int i = 0; i < dev.g2xmc.equipment.GearMenu.GEAR_SLOTS; i++) {
			if (!StationArt.over(event.x(), event.y(), p.wornX(i)-1, p.wornY(i)-1, 18, 18)) continue;
			if (!doubleClick && minecraft.gameMode != null && !menu.worn(i).isEmpty())
				minecraft.gameMode.handleInventoryButtonClick(menu.containerId, CombatBackpackMenu.REMOVE + i);
			return true;
		}
		int slot = p.slotAt(event.x(), event.y());
		if (slot >= 0 && event.hasControlDown() && menu.extra.capacity() > 0) {
			if (!doubleClick && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId,
					dev.g2xmc.equipment.PackExtension.STORE + slot);
			return true;
		}
		if (slot >= 0 && event.hasShiftDown()) {
			if (!doubleClick && minecraft.gameMode != null)
				minecraft.gameMode.handleInventoryButtonClick(menu.containerId, CombatBackpackMenu.WEAR + slot);
			return true;
		}
		if (slot >= 0) {
			selected = slot;
			showResponse = false;
		} else if (p.actionAt(event.x(), event.y()) && !doubleClick) {
			eat();
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == GLFW.GLFW_KEY_ESCAPE || dev.g2xmc.client.CombatInput.backpackKey().matches(event)) {
			onClose(); // LocalPlayer.closeContainer sends the vanilla close packet.
			return true;
		}
		if (!Layout.fit(width, height).fits() || eatingSlot() >= 0) return true;
		int index = selected < 0 ? 0 : (selected + 27) % 36;
		switch (event.key()) {
			case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
				if (!confirmHeld) eat();
				confirmHeld = true;
				return true;
			}
			case GLFW.GLFW_KEY_SPACE -> {
				if (!emergencyHeld) swapEmergency(selected);
				emergencyHeld = true;
				return true;
			}
			case GLFW.GLFW_KEY_LEFT -> index = (index + 35) % 36;
			case GLFW.GLFW_KEY_RIGHT -> index = (index + 1) % 36;
			case GLFW.GLFW_KEY_UP -> index = (index + 27) % 36;
			case GLFW.GLFW_KEY_DOWN -> index = (index + 9) % 36;
			default -> { return true; } // No vanilla hotbar swaps, drops or pick-block.
		}
		selected = (index + 9) % 36;
		showResponse = false;
		return true;
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		if (event.key() == GLFW.GLFW_KEY_SPACE) emergencyHeld = false;
		if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
			confirmHeld = false;
		}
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
		extension.scroll(x, y, dy);
		return true;
	}

	private void drawWorn(GuiGraphicsExtractor g, Layout p, int mx, int my) {
		for (int i = 0; i < dev.g2xmc.equipment.GearMenu.GEAR_SLOTS; i++) {
			int u = p.wornX(i), v = p.wornY(i);
			var item = menu.worn(i);
			boolean hover = StationArt.over(mx, my, u-1, v-1, 18, 18);
			StationArt.cell(g, u, v, hover ? StationArt.INK : item.isEmpty() ? StationArt.LINE : 0xFFE06754);
			if (!item.isEmpty()) {
				g.item(item, u, v);
				g.itemDecorations(font, item, u, v);
				if (hover) g.setTooltipForNextFrame(font, item, mx, my);
			} else if (hover) g.setTooltipForNextFrame(Component.literal(GearScreen.slotName(i)), mx, my);
		}
		int y = p.wornY(11) + 23;
		if (y + 9 <= p.contentY() + p.contentH())
			StationArt.label(g, font, p.compact() ? "点击卸下" : "点击卸下 · Shift 换装",
					p.leftX() + p.panelPad(), y, p.leftW() - 2*p.panelPad(), StationArt.MUTED);
	}
}
