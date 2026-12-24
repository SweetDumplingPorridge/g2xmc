package dev.g2xmc.client.screen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import dev.g2xmc.combat.BackpackLayout;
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
	private static final int INK = 0xFFF4EFE5;
	private static final int SUB = 0xFFBAC4C4;
	private static final int AMBER = 0xFFFFB856;
	private static final int FACE = 0xF5151B20;
	private static final int TRACK = 0xFF384349;
	private static final int COLD = 0xFF8BCFC2;
	private static final int WARNING = 0xFFFF9983;
	private static final int COMPACT_TOGGLE_WIDTH = 78;
	private static final int COMPACT_TOGGLE_HEIGHT = 15;
	private static final int COMPACT_ROW_HEIGHT = BackpackLayout.COMPACT_ROW_HEIGHT;
	private static final int COMPACT_STATUS_HEIGHT = BackpackLayout.COMPACT_STATUS_HEIGHT;
	private static final int PICKUP_FEEDBACK_TICKS = 60;
	private static final int LEFT_PANEL_MIN_X = BackpackLayout.COMPACT_MIN_X;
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
	private boolean nearbyExpanded;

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
	}

	private static Component text(String id) {
		return Component.translatable(KEY + id);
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
		// Do not call the container's vanilla slot/tooltip renderer: all 36 slots
		// are drawn once, directly from the synced menu, with one hit-test layout.
		BackpackLayout p = BackpackLayout.fit(width, height);
		g.fill(0, 0, width, height, 0x8E060B10);
		if (!p.fits()) {
			g.text(font, clip(text("small"), width - 8), 4, height / 2, INK, false);
			return;
		}
		int x = p.x(), y = p.y(), right = x + p.width(), bottom = y + p.height();
		int active = eatingSlot();
		int focus = active >= 0 ? active : selected;
		int occupied = 0;
		for (int i = 0; i < 36; i++) {
			if (!stack(i).isEmpty()) occupied++;
		}
		refreshNearby();
		boolean compact = compactLayout(p);
		int toggleX = compact ? compactToggleX(p, occupied) : 0;
		int hover = p.slotAt(mouseX, mouseY);
		if (compact && nearbyExpanded && compactPanelAt(p, mouseX, mouseY)) {
			hover = -1;
		}

		// Cut corners and the stepped amber tab echo the field HUD.
		g.fill(x + 3, y, right, bottom - 3, FACE);
		g.fill(x, y + 3, x + 3, bottom - 3, FACE);
		g.fill(x, bottom - 3, right - 3, bottom, FACE);
		g.fill(x + 3, y, right, y + 1, INK);
		g.fill(x, bottom - 1, right - 3, bottom, SUB);
		g.fill(x, y + 3, x + 3, y + 17, AMBER);
		g.fill(x + 8, y + 18, right - 8, y + 19, TRACK);
		int titleWidth = compact ? Math.max(0, toggleX - (x + 9) - 4) : p.width() - 72;
		g.text(font, clip(title, titleWidth), x + 9, y + 6, INK, false);
		String count = occupied + " / 36";
		g.text(font, count, right - 9 - font.width(count), y + 6, AMBER, false);

		int split = p.cellY(0) - 3;
		g.fill(x + 8, split, x + 7 + 9 * p.pitch(), split + 1, SUB);
		for (int i = 0; i < 36; i++) {
			drawCell(g, p, i, i == focus, i == hover);
		}
		drawAction(g, p, focus, active >= 0, p.actionAt(mouseX, mouseY));
		drawNearby(g, p, mouseX, mouseY);
		drawEmergency(g, p, mouseX, mouseY);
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

	private boolean compactLayout(BackpackLayout p) {
		return p.compact();
	}

	private int compactToggleX(BackpackLayout p, int occupied) {
		int right = p.x() + p.width() - 8;
		String count = occupied + " / 36";
		return right - 9 - font.width(count) - 6 - COMPACT_TOGGLE_WIDTH;
	}

	private boolean compactToggleAt(BackpackLayout p, double mx, double my) {
		if (!compactLayout(p)) return false;
		int occupied = 0;
		for (int i = 0; i < 36; i++) {
			if (!stack(i).isEmpty()) occupied++;
		}
		int tx = compactToggleX(p, occupied), ty = p.y() + 2;
		return mx >= tx && mx < tx + COMPACT_TOGGLE_WIDTH
				&& my >= ty && my < ty + COMPACT_TOGGLE_HEIGHT;
	}

	private int compactListX(BackpackLayout p) {
		return p.compactListX();
	}

	private int compactListWidth(BackpackLayout p) {
		return p.compactListWidth();
	}

	private int compactListY(BackpackLayout p) {
		return p.compactListY();
	}

	private int compactRows(BackpackLayout p) {
		boolean reserveStatus = nearbyExpanded && !nearby.isEmpty() && compactPickupStatus() != null;
		return p.compactRows(nearby.size(), reserveStatus, p.side() && progress != null);
	}

	private boolean compactPanelAt(BackpackLayout p, double mx, double my) {
		if (!compactLayout(p) || !nearbyExpanded) return false;
		int rows = compactRows(p);
		if (rows <= 0) return false;
		int height = rows * COMPACT_ROW_HEIGHT
				+ (compactPickupStatus() != null ? COMPACT_STATUS_HEIGHT : 0);
		int nx = compactListX(p), nw = compactListWidth(p), ny = compactListY(p);
		return mx >= nx && mx < nx + nw && my >= ny && my < ny + height;
	}

	private Component pickupStatusText() {
		int code = pickupFeedbackCode;
		CombatManualPickup.Outcome[] outcomes = CombatManualPickup.Outcome.values();
		if (code <= 0 || code > outcomes.length) return null;
		String key = "pickup." + outcomes[code - 1].name().toLowerCase(Locale.ROOT);
		return text(key);
	}

	private int pickupStatusColor() {
		return pickupFeedbackCode == CombatManualPickup.Outcome.INVENTORY_FULL.ordinal() + 1
				? WARNING : SUB;
	}

	private Component compactPickupStatus() {
		if (minecraft.player == null
				|| minecraft.player.tickCount - lastPickupFeedbackTick > PICKUP_FEEDBACK_TICKS) {
			return null;
		}
		return pickupStatusText();
	}

	private int nearbyX(BackpackLayout p) { return p.x() - LEFT_PANEL_MIN_X; }
	private int nearbyY(BackpackLayout p) { return p.y() + 4; }
	private int nearbyRowAt(BackpackLayout p, double mx, double my) {
		if (compactLayout(p)) {
			if (!nearbyExpanded) return -1;
			int nx = compactListX(p), nw = compactListWidth(p), ny = compactListY(p);
			if (mx < nx || mx >= nx + nw || my < ny) return -1;
			int row = (int) ((my - ny) / COMPACT_ROW_HEIGHT);
			return row >= 0 && row < compactRows(p) ? row : -1;
		}
		int nx = nearbyX(p), ny = nearbyY(p) + 20;
		if (mx < nx || mx >= nx + 108 || my < ny) return -1;
		int row = (int) ((my - ny) / 20);
		return row >= 0 && row < nearby.size() ? row : -1;
	}

	private void drawNearby(GuiGraphicsExtractor g, BackpackLayout p, int mouseX, int mouseY) {
		if (!p.fits()) return;
		refreshNearby();
		if (!compactLayout(p)) {
			int nx = nearbyX(p), ny = nearbyY(p), nw = 108;
			int rows = Math.max(1, nearby.size());
			g.fill(nx, ny, nx + nw, ny + 22 + rows * 20, FACE);
			g.fill(nx, ny, nx + 3, ny + 12, AMBER);
			g.text(font, clip(text("nearby"), nw - 12), nx + 6, ny + 4, INK, false);
			int hover = nearbyRowAt(p, mouseX, mouseY);
			for (int i = 0; i < nearby.size(); i++) {
				ItemStack drop = nearby.get(i).getItem();
				int ry = ny + 20 + i * 20;
				g.fill(nx + 2, ry, nx + nw - 2, ry + 18, i == hover ? 0xFF2A3238 : 0xFF20282D);
				g.item(drop, nx + 4, ry + 1);
				String label = drop.getHoverName().getString() + " ×" + drop.getCount();
				g.text(font, clip(Component.literal(label), nw - 28), nx + 24, ry + 5, i == hover ? INK : SUB, false);
			}
			Component pickup = pickupStatusText();
			if (pickup != null) {
				g.text(font, clip(pickup, nw - 8), nx + 4, ny + 22 + rows * 20,
						pickupStatusColor(), false);
			}
			if (hover >= 0 && hover < nearby.size()) {
				g.setTooltipForNextFrame(font, nearby.get(hover).getItem(), mouseX, mouseY);
			}
			return;
		}
		int occupied = 0;
		for (int i = 0; i < 36; i++) {
			if (!stack(i).isEmpty()) occupied++;
		}
		int tx = compactToggleX(p, occupied), ty = p.y() + 2;
		boolean toggleHover = mouseX >= tx && mouseX < tx + COMPACT_TOGGLE_WIDTH
				&& mouseY >= ty && mouseY < ty + COMPACT_TOGGLE_HEIGHT;
		g.fill(tx, ty, tx + COMPACT_TOGGLE_WIDTH, ty + COMPACT_TOGGLE_HEIGHT,
				toggleHover ? 0xFF2A3238 : TRACK);
		String toggleLabel = clip(Component.literal(text("nearby").getString() + " " + nearby.size()
				+ (nearbyExpanded ? " v" : " >")), COMPACT_TOGGLE_WIDTH - 6);
		g.text(font, toggleLabel, tx + 3, ty + 3, INK, false);
		if (!nearbyExpanded || nearby.isEmpty()) return;
		int nx = compactListX(p), nw = compactListWidth(p), ny = compactListY(p);
		int rows = compactRows(p);
		Component pickup = compactPickupStatus();
		int height = rows * COMPACT_ROW_HEIGHT + (pickup != null ? COMPACT_STATUS_HEIGHT : 0);
		g.fill(nx, ny, nx + nw, ny + height, FACE);
		g.fill(nx, ny, nx + 3, ny + 8, AMBER);
		int hover = nearbyRowAt(p, mouseX, mouseY);
		for (int i = 0; i < rows; i++) {
			ItemStack drop = nearby.get(i).getItem();
			int ry = ny + i * COMPACT_ROW_HEIGHT;
			g.fill(nx + 2, ry, nx + nw - 2, ry + COMPACT_ROW_HEIGHT - 1,
					i == hover ? 0xFF2A3238 : 0xFF20282D);
			g.item(drop, nx + 4, ry + 1);
			String label = drop.getHoverName().getString() + " ×" + drop.getCount();
			g.text(font, clip(Component.literal(label), nw - 28), nx + 24, ry + 5, i == hover ? INK : SUB, false);
		}
		if (pickup != null) {
			int sy = ny + rows * COMPACT_ROW_HEIGHT;
			g.fill(nx + 2, sy, nx + nw - 2, sy + COMPACT_STATUS_HEIGHT - 1, 0xFF20282D);
			g.text(font, clip(pickup, nw - 12), nx + 4, sy + 1, pickupStatusColor(), false);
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

	private void drawCell(GuiGraphicsExtractor g, BackpackLayout p, int index, boolean focus, boolean hover) {
		int x = p.cellX(index), y = p.cellY(index), size = p.pitch() - 1;
		ItemStack item = stack(index);
		int border = focus ? AMBER : hover ? INK : TRACK;
		g.fill(x, y, x + size, y + size, border);
		g.fill(x + 1, y + 1, x + size - 1, y + size - 1, focus ? 0xFF574129 : 0xFF20282D);
		if (!item.isEmpty()) {
			int inset = (size - 16) / 2;
			g.item(item, x + inset, y + inset);
			g.itemDecorations(font, item, x + inset, y + inset);
			if (food(item)) {
				g.fill(x, y, x + 4, y + 2, focus ? AMBER : COLD);
			}
		}
	}

	private void drawAction(GuiGraphicsExtractor g, BackpackLayout p, int focus, boolean eating, boolean hover) {
		ItemStack item = stack(focus);
		int ax = p.actionX(), ay = p.actionY(), right = p.x() + p.width() - 8;
		int left = p.side() ? ax : p.x() + 8;
		int available = p.side() ? right - left : ax - left - 4;
		int nameY = p.side() ? p.y() + 59 : ay - 13;
		if (p.side()) {
			g.fill(ax - 7, p.y() + 24, ax - 6, ay + 20, TRACK);
			g.fill(ax, p.y() + 27, ax + 24, p.y() + 51, TRACK);
			if (!item.isEmpty()) g.item(item, ax + 4, p.y() + 31);
			g.text(font, clip(text("source"), available - 30), ax + 30, p.y() + 29, SUB, false);
			g.text(font, focus < 0 ? "—" : "#" + focus, ax + 30, p.y() + 41, AMBER, false);
			g.text(font, clip(text("hint"), 9 * p.pitch()), p.x() + 8, p.y() + 21, SUB, false);
		}
		Component name = item.isEmpty() ? text("choose") : item.getHoverName();
		g.text(font, clip(name, p.side() ? available : available - 22), left, nameY, INK, false);

		boolean enabled = !eating && food(item);
		int button = eating ? TRACK : enabled ? (hover ? INK : AMBER) : TRACK;
		g.fill(ax, ay, right, ay + 19, button);
		String label = clip(text(eating ? "eating" : "eat"), right - ax - 4);
		g.text(font, label, ax + (right - ax - font.width(label)) / 2, ay + 6,
				enabled ? FACE : INK, false);

		int statusY = p.side() ? nameY + 13 : ay + 5;
		int barY = p.side() ? ay - 8 : ay + 21;
		if (eating && progress != null) {
			g.fill(left, barY, right, barY + 3, TRACK);
			int total = progress.total(), remaining = progress.remaining();
			int done = total - remaining;
			int pixels = (int) ((long) done * (right - left) / total);
			if (pixels > 0) g.fill(left, barY, left + pixels, barY + 3, AMBER);
			g.text(font, (100L * done / total) + "%", left, statusY, AMBER, false);
			return;
		}
		Component compactPickup = compactLayout(p) && (!nearbyExpanded || nearby.isEmpty())
				? compactPickupStatus() : null;
		if (compactPickup != null) {
			g.text(font, clip(compactPickup, available), left, statusY, pickupStatusColor(), false);
			return;
		}
		Component reason = refusal();
		Component hint = eating ? text("waiting") : reason != null ? reason
				: item.isEmpty() ? text("hint") : food(item) ? text("ready") : text("not_food");
		g.text(font, clip(hint, available), left, statusY, !eating && reason != null ? WARNING : SUB, false);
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


	private void drawEmergency(GuiGraphicsExtractor g, BackpackLayout p, int mouseX, int mouseY) {
		ItemStack stack = menu.emergencyStack();
		int ex = p.emergencyCellX(), ey = p.emergencyCellY(), size = BackpackLayout.EMERGENCY_CELL;
		boolean hover = p.emergencyAt(mouseX, mouseY);
		g.fill(ex, ey, ex + size, ey + size, emergencyArmed ? AMBER : hover ? INK : TRACK);
		g.fill(ex + 1, ey + 1, ex + size - 1, ey + size - 1,
				emergencyArmed ? 0xFF574129 : 0xFF20282D);
		if (!stack.isEmpty()) {
			g.item(stack, ex + 1, ey + 1);
			g.itemDecorations(font, stack, ex + 1, ey + 1);
		}
		boolean busy = menu.emergencyBusy();
		int remaining = menu.emergencyRemainingTicks();
		int total = busy ? menu.emergencyTotalTicks() : 0;
		if (busy && total > 0 && remaining > 0) {
			int done = Math.max(0, total - Math.min(remaining, total));
			int pixels = (int) ((long) done * (size - 2) / total);
			g.fill(ex + 1, ey + size - 2, ex + size - 1, ey + size, TRACK);
			if (pixels > 0) {
				g.fill(ex + 1, ey + size - 2, ex + 1 + pixels, ey + size, AMBER);
			}
		} else if (!busy && menu.emergencyCooldownTicks() > 0) {
			g.fill(ex + 1, ey + size - 2, ex + size - 1, ey + size, TRACK);
		}
		if (!p.side()) {
			// The compact band above the action button has no room for text.
			if (hover && !stack.isEmpty()) {
				g.setTooltipForNextFrame(font, stack, mouseX, mouseY);
			}
			return;
		}
		int tx = ex + 22, tr = p.emergencyTextRight();
		String title = stack.isEmpty()
				? Component.translatable("screen.g2xmc.emergency_slot").getString()
				: stack.getHoverName().getString()
						+ (stack.getCount() > 1 ? " ×" + stack.getCount() : "");
		g.text(font, clip(Component.literal(title), Math.max(0, tr - tx)), tx, ey, INK, false);
		Component reply = emergencyReply();
		Component status;
		int color = SUB;
		if (reply != null) {
			status = reply;
			color = menu.emergencyResponseCode() == CombatBackpackMenu.EmergencySwap.SWAPPED.ordinal() + 1
					? COLD : WARNING;
		} else if (busy) {
			status = text("emergency.busy");
			color = AMBER;
		} else if (menu.emergencyCooldownTicks() > 0) {
			status = Component.translatable(KEY + "emergency.cooldown",
					(menu.emergencyCooldownTicks() + 19) / 20);
		} else if (stack.isEmpty()) {
			status = text("emergency.empty");
		} else {
			status = text(emergencyArmed ? "emergency.armed" : "emergency.ready");
		}
		g.text(font, clip(status, Math.max(0, tr - tx)), tx, ey + 9, color, false);
		int closeX = tr + 8;
		g.text(font, clip(text(progress == null ? "close_only" : "close"), Math.max(0, p.x() + p.width() - 8 - closeX)),
				closeX, ey + 5, SUB, false);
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
		// The inventory binding may be a mouse button; keyPressed cannot see that.
		if (dev.g2xmc.client.CombatInput.backpackKey().matchesMouse(event)) {
			onClose();
			return true;
		}
		BackpackLayout p = BackpackLayout.fit(width, height);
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
		int slot = p.slotAt(event.x(), event.y());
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
		if (!BackpackLayout.fit(width, height).fits() || eatingSlot() >= 0) return true;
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
		return true;
	}
}
