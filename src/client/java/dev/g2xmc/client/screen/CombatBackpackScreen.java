package dev.g2xmc.client.screen;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.UUID;

import dev.g2xmc.combat.CombatBackpackMenu;
import dev.g2xmc.combat.CombatBackpackNetwork;
import dev.g2xmc.combat.CombatEating;
import dev.g2xmc.net.CombatEatProgressPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/**
 * Read-only field inventory. Vanilla owns screen lifetime, slot and menu data
 * sync. The only action sent here is a server-bound eating intent.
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
	private int selected = -1;
	private int lastRequestTick = -100;
	private boolean showResponse;
	private boolean confirmHeld;
	// Keep a small in-flight window: two clicks can precede the first server reply.
	// Rejected requests need not have progress packets, so never wait on this map.
	private final LinkedHashMap<UUID, Integer> requests = new LinkedHashMap<>();
	private CombatEatProgressPayload progress;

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
		int hover = p.slotAt(mouseX, mouseY);
		int occupied = 0;
		for (int i = 0; i < 36; i++) {
			if (!stack(i).isEmpty()) occupied++;
		}

		// Cut corners and the stepped amber tab echo the field HUD.
		g.fill(x + 3, y, right, bottom - 3, FACE);
		g.fill(x, y + 3, x + 3, bottom - 3, FACE);
		g.fill(x, bottom - 3, right - 3, bottom, FACE);
		g.fill(x + 3, y, right, y + 1, INK);
		g.fill(x, bottom - 1, right - 3, bottom, SUB);
		g.fill(x, y + 3, x + 3, y + 17, AMBER);
		g.fill(x + 8, y + 18, right - 8, y + 19, TRACK);
		g.text(font, clip(title, p.width() - 72), x + 9, y + 6, INK, false);
		String count = occupied + " / 36";
		g.text(font, count, right - 9 - font.width(count), y + 6, AMBER, false);

		int split = p.cellY(0) - 3;
		g.fill(x + 8, split, x + 7 + 9 * p.pitch(), split + 1, SUB);
		for (int i = 0; i < 36; i++) {
			drawCell(g, p, i, i == focus, i == hover);
		}
		drawAction(g, p, focus, active >= 0, p.actionAt(mouseX, mouseY));
		if (!stack(hover).isEmpty()) {
			g.setTooltipForNextFrame(font, stack(hover), mouseX, mouseY);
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
			g.text(font, clip(text("close"), p.width() - 16), p.x() + 8,
					p.y() + p.height() - 14, SUB, false);
		}
		Component name = item.isEmpty() ? text("choose") : item.getHoverName();
		g.text(font, clip(name, available), left, nameY, INK, false);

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
		Component reason = refusal();
		Component hint = eating ? text("waiting") : reason != null ? reason
				: item.isEmpty() ? text("hint") : food(item) ? text("ready") : text("not_food");
		g.text(font, clip(hint, available), left, statusY, !eating && reason != null ? WARNING : SUB, false);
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
		if (minecraft.options.keyInventory.matchesMouse(event)) {
			onClose();
			return true;
		}
		BackpackLayout p = BackpackLayout.fit(width, height);
		if (event.button() != 0 || !p.fits() || eatingSlot() >= 0) return true;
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
		if (event.key() == GLFW.GLFW_KEY_ESCAPE || minecraft.options.keyInventory.matches(event)) {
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
