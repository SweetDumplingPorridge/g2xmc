package dev.g2xmc.client.screen;

import java.util.ArrayList;
import java.util.List;

import dev.g2xmc.attachment.AttachmentInstall;
import dev.g2xmc.attachment.AttachmentItems;
import dev.g2xmc.attachment.AttachmentNetwork;
import dev.g2xmc.attachment.AttachmentSample;
import dev.g2xmc.attachment.AttachmentSelection;
import dev.g2xmc.attachment.AttachmentSession;
import dev.g2xmc.attachment.AttachmentSlot;
import dev.g2xmc.attachment.Attachments;
import dev.g2xmc.attachment.WeaponAttachments;
import dev.g2xmc.client.ClientCombat;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Field kit for the synchronized inventory hand only, never a speculative loadout mirror. */
public final class AttachmentScreen extends Screen {
	private static final int INK = 0xFFF3F2EA, GOLD = 0xFFFFCA43, COOL = 0xFF83DFD8;
	private static final int DARK = 0xFF16171D, PANEL = 0xFF292A30, LINE = 0xFF616168;
	private static final int PAGE = 12;
	private static final AttachmentSession SESSION = new AttachmentSession();
	private final Player owner;
	private final Object level;
	private final AttachmentSelection confirm = new AttachmentSelection();
	private final ItemStack[] originals = new ItemStack[Inventory.INVENTORY_SIZE];
	private final ItemStack[] copies = new ItemStack[Inventory.INVENTORY_SIZE];
	private final List<Integer> candidates = new ArrayList<>();
	private int hand, page, chosen = -1;
	private AttachmentSlot slot = AttachmentSlot.MUZZLE;
	private boolean stale;
	private boolean sampleAction;

	private AttachmentScreen(Player player) {
		super(Component.translatable("g2xmc.kit.title"));
		owner = player;
		level = player.level();
		snapshot();
	}

	public static void reset() {
		SESSION.clear();
	}

	public static void tickAccess(Minecraft client) {
		SESSION.tick(client.getConnection(), client.player, client.level);
	}

	public static void access(Minecraft client, Player player, Object source, boolean allowed) {
		if (client.player != player || client.getConnection() != source) return;
		SESSION.receive(source, client.getConnection(), player, client.level, allowed);
		if (!allowed && client.gui.screen() instanceof AttachmentScreen screen) screen.onClose();
	}

	private static boolean eligible(Minecraft client) {
		return SESSION.allows(client.getConnection(), client.player, client.level) && client.player != null
				&& client.player.isAlive() && !client.player.isSpectator() && !ClientCombat.isActive()
				&& ClientPlayNetworking.canSend(AttachmentNetwork.InstallPayload.TYPE)
				&& ClientPlayNetworking.canSend(AttachmentNetwork.RemovePayload.TYPE);
	}

	public static void open(Minecraft client) {
		if (client.gui.screen() == null && eligible(client)) {
			client.gui.setScreen(new AttachmentScreen(client.player));
		}
	}

	private boolean current() {
		return eligible(minecraft) && owner == minecraft.player && level == owner.level();
	}

	private void snapshot() {
		hand = -1;
		for (int i = 0; i < copies.length; i++) {
			ItemStack live = owner.getInventory().getItem(i);
			originals[i] = live;
			copies[i] = live.copy();
			if (live == owner.getMainHandItem() && AttachmentInstall.isGun(live)) hand = i;
		}
		select(slot);
	}

	private void select(AttachmentSlot next) {
		slot = next;
		confirm.changed();
		chosen = -1;
		page = 0;
		candidates.clear();
		for (int i = 0; i < copies.length; i++) {
			var part = AttachmentItems.of(copies[i]);
			if (part != null && part.slot() == slot) candidates.add(i);
		}
	}

	// Compare identity as well as value. An equal replacement is still a new selection.
	private boolean unchanged() {
		if (hand >= 0 && originals[hand] != owner.getMainHandItem()) return false;
		if (hand < 0 && AttachmentInstall.isGun(owner.getMainHandItem())) return false;
		for (int i = 0; i < copies.length; i++) {
			ItemStack live = owner.getInventory().getItem(i);
			if (live != originals[i] || live.getCount() != copies[i].getCount()
					|| !ItemStack.isSameItemSameComponents(live, copies[i])) return false;
		}
		return true;
	}

	@Override
	public void tick() {
		if (!current()) {
			onClose();
			return;
		}
		confirm.tick();
		if (!unchanged()) {
			snapshot();
			stale = true;
		}
	}

	private ItemStack mounted(AttachmentSlot target) {
		if (hand < 0) return ItemStack.EMPTY;
		return WeaponAttachments.of(copies[hand]).get(target)
				.map(Attachments::byId).map(AttachmentItems::stackOf).orElse(ItemStack.EMPTY);
	}

	private boolean occupied() {
		return hand >= 0 && WeaponAttachments.of(copies[hand]).get(slot).isPresent();
	}

	private boolean stocked() {
		ItemStack one = AttachmentItems.stackOf(slot == AttachmentSlot.MUZZLE
				? Attachments.SUPPRESSOR : Attachments.SCOPE);
		for (int index : candidates) {
			if (ItemStack.isSameItemSameComponents(copies[index], one)) return true;
		}
		return false;
	}

	private void submit(boolean sample) {
		// Confirming one button must never confirm a different operation.
		if (sampleAction != sample) confirm.changed();
		sampleAction = sample;
		if (sample) {
			if (confirm.confirm(current() && ClientPlayNetworking.canSend(AttachmentSample.TYPE)
					&& !stocked(), unchanged())) {
				ClientPlayNetworking.send(new AttachmentSample(slot.code()));
			}
			return;
		}
		boolean remove = occupied();
		if (!confirm.confirm(current() && hand >= 0 && (remove || chosen >= 0), unchanged())) return;
		int source = AttachmentNetwork.WeaponSource.INVENTORY.code();
		if (remove) {
			ClientPlayNetworking.send(new AttachmentNetwork.RemovePayload(source, hand, slot.code()));
		} else {
			ClientPlayNetworking.send(new AttachmentNetwork.InstallPayload(source, hand, chosen, slot.code()));
		}
	}

	private static String tr(String id) {
		return Component.translatable("g2xmc.kit." + id).getString();
	}

	private void label(GuiGraphicsExtractor g, String value, int x, int y, int room, int color) {
		String shown = font.width(value) <= room ? value
				: font.plainSubstrByWidth(value, Math.max(0, room - font.width("…"))) + "…";
		g.text(font, shown, x, y, color, false);
	}

	private void drawSlot(GuiGraphicsExtractor g, int x, int y, AttachmentSlot target, String name) {
		boolean selected = slot == target;
		g.fill(x, y, x + 126, y + 28, selected ? GOLD : LINE);
		g.fill(x + 2, y + 1, x + 125, y + 27, selected ? 0xFF463726 : PANEL);
		ItemStack item = mounted(target);
		if (!item.isEmpty()) g.item(item, x + 5, y + 6);
		label(g, name, x + 25, y + 4, 97, selected ? GOLD : INK);
		label(g, item.isEmpty() ? tr("empty") : item.getHoverName().getString(),
				x + 25, y + 16, 97, item.isEmpty() ? INK : COOL);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
		if (!current()) return;
		if (width < 292 || height < 174) {
			label(g, tr("small"), 4, 6, width - 8, INK);
			return;
		}
		int x = (width - 284) / 2, y = (height - 160) / 2;
		// D93 uses the vanilla overlay for business replies. Keep its area
		// unobstructed after send; the waiting indicator is not a success claim.
		if (confirm.waiting()) {
			g.fill(x, y, x + 284, y + 20, DARK);
			label(g, tr("wait"), x + 7, y + 6, 270, GOLD);
			return;
		}
		g.fill(x, y, x + 284, y + 160, DARK);
		g.fill(x, y, x + 284, y + 1, INK);
		g.fill(x + 5, y + 4, x + 112, y + 20, GOLD);
		label(g, tr("title"), x + 9, y + 8, 98, DARK);
		for (int i = 119; i < 219; i += 7) {
			for (int j = 0; j < 6; j++) g.fill(x + i - j, y + 9 + j, x + i - j + 4, y + 10 + j, LINE);
		}
		label(g, tr("exit"), x + 227, y + 8, 54, INK);
		g.fill(x + 6, y + 25, x + 132, y + 55, PANEL);
		if (hand >= 0) g.item(copies[hand], x + 11, y + 32);
		label(g, tr("hand"), x + 31, y + 29, 99, COOL);
		label(g, hand < 0 ? tr("noGun") : copies[hand].getHoverName().getString(),
				x + 31, y + 41, 99, INK);
		drawSlot(g, x + 6, y + 60, AttachmentSlot.MUZZLE, tr("muzzle"));
		drawSlot(g, x + 6, y + 92, AttachmentSlot.OPTIC, tr("optic"));
		label(g, tr("bag") + " / " + candidates.size(), x + 141, y + 28, 136, INK);
		for (int i = 0; i < PAGE; i++) {
			int px = x + 141 + i % 6 * 23, py = y + 42 + i / 6 * 23;
			int index = i + page * PAGE;
			int pos = index < candidates.size() ? candidates.get(index) : -1;
			boolean hover = mx >= px && mx < px + 22 && my >= py && my < py + 22;
			g.fill(px, py, px + 22, py + 22, pos >= 0 && pos == chosen ? GOLD : hover ? INK : LINE);
			g.fill(px + 1, py + 1, px + 21, py + 21, PANEL);
			if (pos >= 0) {
				g.item(copies[pos], px + 3, py + 3);
				g.itemDecorations(font, copies[pos], px + 3, py + 3);
			}
		}
		label(g, "<    " + (page + 1) + "/" + Math.max(1, (candidates.size() + PAGE - 1) / PAGE)
				+ "    >", x + 142, y + 91, 135, INK);
		label(g, occupied() ? tr("occupied") : chosen < 0 ? tr("choose")
				: "#" + (chosen + 1) + " " + copies[chosen].getHoverName().getString(), x + 141, y + 106, 137, COOL);
		boolean supply = ClientPlayNetworking.canSend(AttachmentSample.TYPE);
		if (supply) {
			boolean have = stocked();
			g.fill(x + 6, y + 124, x + 132, y + 142, have ? LINE : COOL);
			label(g, tr(have ? "stocked" : sampleAction && confirm.armed() ? "confirmSupply" : "supply"),
					x + 10, y + 129, 118, have ? INK : DARK);
		}
		boolean canAct = hand >= 0 && (occupied() || chosen >= 0);
		g.fill(x + 141, y + 124, x + 278, y + 142, canAct ? GOLD : LINE);
		label(g, tr(!sampleAction && confirm.armed() ? "confirm" : occupied() ? "remove" : "install"),
				x + 146, y + 129, 127, canAct ? DARK : INK);
		label(g, tr(confirm.unconfirmed() ? "silent" : stale ? "changed" : supply ? "supplyHint" : "hint"), x + 7, y + 147, 270, INK);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (!current() || width < 292 || height < 174 || event.button() != 0 || doubleClick) return false;
		if (!unchanged()) {
			snapshot();
			stale = true;
			return true;
		}
		int x = (int) event.x() - (width - 284) / 2, y = (int) event.y() - (height - 160) / 2;
		if (!confirm.waiting() && x >= 227 && x < 284 && y >= 4 && y < 20) {
			onClose();
			return true;
		}
		if (confirm.waiting()) return true;
		stale = false;
		if (x >= 6 && x < 132 && y >= 60 && y < 88) select(AttachmentSlot.MUZZLE);
		if (x >= 6 && x < 132 && y >= 92 && y < 120) select(AttachmentSlot.OPTIC);
		if (x >= 141 && x < 279 && y >= 42 && y < 88 && !occupied()) {
			int index = page * PAGE + (y - 42) / 23 * 6 + (x - 141) / 23;
			confirm.changed();
			chosen = index < candidates.size() ? candidates.get(index) : -1;
		}
		if (x >= 141 && x < 226 && y >= 88 && y < 103) {
			int next = page + (x < 164 ? -1 : 1);
			if (next >= 0 && next * PAGE < candidates.size()) {
				page = next;
				chosen = -1;
				confirm.changed();
			}
		}
		if (y >= 124 && y < 142) {
			if (x >= 6 && x < 132 && ClientPlayNetworking.canSend(AttachmentSample.TYPE)) submit(true);
			if (x >= 141 && x < 278) submit(false);
		}
		return true;
	}

	@Override
	public boolean isPauseScreen() { return false; }

	@Override
	public void onClose() {
		if (minecraft.gui.screen() == this) minecraft.gui.setScreen(null);
	}
}
