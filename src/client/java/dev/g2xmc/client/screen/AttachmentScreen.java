package dev.g2xmc.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import dev.g2xmc.attachment.Attachment;
import dev.g2xmc.attachment.AttachmentInstall;
import dev.g2xmc.attachment.AttachmentItems;
import dev.g2xmc.attachment.AttachmentNetwork;
import dev.g2xmc.attachment.AttachmentNetwork.WeaponSource;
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
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/** Eight-slot attachment field kit over the synchronized inventory and server-authoritative loadout. */
public final class AttachmentScreen extends Screen {
	private static final int INK = 0xFFF3F2EA, GOLD = 0xFFFFCA43, COOL = 0xFF83DFD8;
	private static final int DARK = 0xFF16171D, PANEL = 0xFF292A30, LINE = 0xFF616168;
	private static final int PANEL_W = 320, PANEL_H = 224;
	private static final int SLOT_W = 75, SLOT_H = 24, SLOT_STEP_X = 77, SLOT_STEP_Y = 26;
	private static final int SLOT_X0 = 6, SLOT_Y0 = 66;
	private static final int PAGE_SIZE = 12;
	private static final int CAND_X0 = 6, CAND_Y0 = 136, CAND_STEP = 22, CAND_COLS = 6;
	private static final int SOURCE_Y = 24, SOURCE_W = 94, SOURCE_H = 18;
	private static final int TARGET_Y = 44, TARGET_H = 18;
	private static final int ACTION_X = 144, ACTION_W = 170;
	private static final int INSTALL_Y = 148, REMOVE_Y = 168, SAMPLE_Y = 188, ACTION_H = 18;
	private static final AttachmentSession SESSION = new AttachmentSession();
	private final Player owner;
	private final Object level;
	private final AttachmentSelection confirm = new AttachmentSelection();
	private final ItemStack[] originals = new ItemStack[Inventory.INVENTORY_SIZE];
	private final ItemStack[] copies = new ItemStack[Inventory.INVENTORY_SIZE];
	private final List<Integer> candidates = new ArrayList<>();
	private WeaponSource source = WeaponSource.INVENTORY;
	private int hand = -1;
	private int loadoutSlot;
	private int page;
	private int chosen = -1;
	private int armedKind;
	private AttachmentSlot slot = AttachmentSlot.MUZZLE;
	private boolean stale;

	private AttachmentScreen(Player player) {
		super(Component.translatable("g2xmc.kit.title"));
		owner = player;
		level = player.level();
		int first = ClientCombat.firstWeapon();
		if (first >= 0 && first < WeaponSource.LOADOUT.slotCount()) {
			source = WeaponSource.LOADOUT;
			loadoutSlot = first;
		}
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
		page = 0;
		clearChoice();
		resetArm();
		candidates.clear();
		for (int i = 0; i < copies.length; i++) {
			Attachment part = AttachmentItems.of(copies[i]);
			if (part != null && part.slot() == slot) candidates.add(i);
		}
	}

	private void switchSource(WeaponSource next) {
		if (source == next) return;
		source = next;
		if (next == WeaponSource.LOADOUT) {
			if (loadoutSlot < 0 || loadoutSlot >= next.slotCount()) loadoutSlot = 0;
			if (ClientCombat.name(loadoutSlot).isEmpty()) {
				int first = ClientCombat.firstWeapon();
				if (first >= 0 && first < next.slotCount()) loadoutSlot = first;
			}
		}
		clearChoice();
		resetArm();
	}

	private void selectLoadout(int next) {
		if (loadoutSlot == next) return;
		loadoutSlot = next;
		clearChoice();
		resetArm();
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

	private static int pageCount(int total) {
		int bounded = Math.max(0, total);
		return Math.max(1, (bounded + PAGE_SIZE - 1) / PAGE_SIZE);
	}

	private static int clampPage(int requested, int total) {
		int last = pageCount(total) - 1;
		if (requested < 0) return 0;
		return Math.min(requested, last);
	}

	private void goPage(int next, int total) {
		int clamped = clampPage(next, total);
		if (clamped == page) return;
		page = clamped;
		clearChoice();
		resetArm();
	}

	private void clearChoice() {
		chosen = -1;
	}

	private void resetArm() {
		armedKind = 0;
		confirm.changed();
	}

	private int weaponSlot() {
		return source == WeaponSource.LOADOUT ? loadoutSlot : hand;
	}

	private boolean targetReady() {
		if (source == WeaponSource.LOADOUT) {
			return loadoutSlot >= 0 && loadoutSlot < source.slotCount();
		}
		return hand >= 0 && hand < copies.length && AttachmentInstall.isGun(copies[hand]);
	}

	private ItemStack gun() {
		return hand >= 0 && hand < copies.length ? copies[hand] : ItemStack.EMPTY;
	}

	private Optional<Identifier> mountedId(AttachmentSlot target) {
		if (source != WeaponSource.INVENTORY) return Optional.empty();
		ItemStack gun = gun();
		if (!AttachmentInstall.isGun(gun)) return Optional.empty();
		return WeaponAttachments.of(gun).get(target);
	}

	private boolean occupied(AttachmentSlot target) {
		return mountedId(target).isPresent();
	}

	private boolean occupied() {
		return source == WeaponSource.INVENTORY && occupied(slot);
	}

	private ItemStack mountedStack(AttachmentSlot target) {
		Optional<Identifier> id = mountedId(target);
		if (id.isEmpty()) return ItemStack.EMPTY;
		Attachment definition = Attachments.byId(id.get());
		return definition == null ? ItemStack.EMPTY : AttachmentItems.stackOf(definition);
	}

	private String mountedLabel(AttachmentSlot target) {
		if (source == WeaponSource.LOADOUT) return tr("loadoutUnknown");
		Optional<Identifier> id = mountedId(target);
		if (id.isEmpty()) return tr("empty");
		Attachment definition = Attachments.byId(id.get());
		if (definition != null) {
			ItemStack item = AttachmentItems.stackOf(definition);
			if (!item.isEmpty()) return item.getHoverName().getString();
		}
		return tr("occupiedSlot");
	}

	private Attachment sampleDefinition() {
		if (minecraft.player == null || !minecraft.player.permissions().hasPermission(
				net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)) return null;
		if (slot == AttachmentSlot.MUZZLE) return Attachments.SUPPRESSOR;
		if (slot == AttachmentSlot.OPTIC) return Attachments.SCOPE;
		return null;
	}

	private boolean stocked() {
		Attachment definition = sampleDefinition();
		if (definition == null) return false;
		ItemStack one = AttachmentItems.stackOf(definition);
		if (one.isEmpty()) return false;
		for (int index : candidates) {
			if (ItemStack.isSameItemSameComponents(copies[index], one)) return true;
		}
		return false;
	}

	private boolean canChoose() {
		return current() && !occupied();
	}

	private boolean canInstall() {
		if (!current() || !targetReady() || chosen < 0 || chosen >= copies.length
				|| !candidates.contains(chosen) || copies[chosen].isEmpty()) return false;
		if (source == WeaponSource.INVENTORY && occupied()) return false;
		return ClientPlayNetworking.canSend(AttachmentNetwork.InstallPayload.TYPE);
	}

	private boolean canRemove() {
		if (!current() || !targetReady()) return false;
		if (source == WeaponSource.INVENTORY && !occupied()) return false;
		return ClientPlayNetworking.canSend(AttachmentNetwork.RemovePayload.TYPE);
	}

	private boolean canSample() {
		return current() && sampleDefinition() != null
				&& ClientPlayNetworking.canSend(AttachmentSample.TYPE) && !stocked();
	}

	private boolean armed(int kind) {
		return confirm.armed() && armedKind == kind;
	}

	private void submit(int kind) {
		// Confirming one button must never confirm a different operation.
		if (armedKind != kind) {
			armedKind = kind;
			confirm.changed();
		}
		boolean eligible = switch (kind) {
			case 1 -> canInstall();
			case 2 -> canRemove();
			case 3 -> canSample();
			default -> false;
		};
		if (!confirm.confirm(eligible, unchanged())) return;
		if (kind == 3) {
			ClientPlayNetworking.send(new AttachmentSample(slot.code()));
			return;
		}
		int sourceCode = source.code();
		int weaponSlot = weaponSlot();
		if (kind == 2) {
			ClientPlayNetworking.send(new AttachmentNetwork.RemovePayload(sourceCode, weaponSlot, slot.code()));
		} else {
			ClientPlayNetworking.send(
					new AttachmentNetwork.InstallPayload(sourceCode, weaponSlot, chosen, slot.code()));
		}
	}

	private static String tr(String id) {
		return Component.translatable("g2xmc.kit." + id).getString();
	}

	private static Component slotName(AttachmentSlot target) {
		return Component.translatable("g2xmc.kit.slot." + target.key());
	}

	private static Component loadoutName(int index) {
		return Component.translatable("g2xmc.kit.loadout." + index);
	}

	private void label(GuiGraphicsExtractor g, String value, int x, int y, int room, int color) {
		String shown = font.width(value) <= room ? value
				: font.plainSubstrByWidth(value, Math.max(0, room - font.width("…"))) + "…";
		g.text(font, shown, x, y, color, false);
	}

	private void tab(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean selected, String text) {
		g.fill(x, y, x + w, y + h, selected ? GOLD : LINE);
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, selected ? 0xFF463726 : PANEL);
		label(g, text, x + 4, y + 5, w - 8, selected ? GOLD : INK);
	}

	private AttachmentSlot slotAt(int x, int y) {
		AttachmentSlot[] slots = AttachmentSlot.values();
		for (int i = 0; i < slots.length; i++) {
			int bx = SLOT_X0 + i % 4 * SLOT_STEP_X;
			int by = SLOT_Y0 + i / 4 * SLOT_STEP_Y;
			if (x >= bx && x < bx + SLOT_W && y >= by && y < by + SLOT_H) return slots[i];
		}
		return null;
	}

	private int sourceTabAt(int x, int y) {
		if (y < SOURCE_Y || y >= SOURCE_Y + SOURCE_H) return -1;
		if (x >= 6 && x < 6 + SOURCE_W) return 0;
		if (x >= 102 && x < 102 + SOURCE_W) return 1;
		return -1;
	}

	private int loadoutSlotAt(int x, int y) {
		if (y < TARGET_Y || y >= TARGET_Y + TARGET_H) return -1;
		for (int i = 0; i < WeaponSource.LOADOUT.slotCount(); i++) {
			int bx = 6 + i * 77;
			if (x >= bx && x < bx + 75) return i;
		}
		return -1;
	}

	private static boolean inRect(int x, int y, int rx, int ry, int rw, int rh) {
		return x >= rx && x < rx + rw && y >= ry && y < ry + rh;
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

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		if (!current()) return;
		if (width < PANEL_W + 8 || height < PANEL_H + 8) {
			label(g, tr("small"), 4, 6, width - 8, INK);
			return;
		}
		int px = (width - PANEL_W) / 2;
		int py = (height - PANEL_H) / 2;
		if (confirm.waiting()) {
			g.fill(px, py, px + PANEL_W, py + PANEL_H, DARK);
			g.fill(px, py, px + PANEL_W, py + 1, INK);
			label(g, tr("title"), px + 9, py + 8, PANEL_W - 70, GOLD);
			label(g, tr("exit"), px + PANEL_W - 56, py + 8, 50, INK);
			label(g, tr("wait"), px + 7, py + 34, PANEL_W - 14, GOLD);
			return;
		}

		int mx = mouseX - px;
		int my = mouseY - py;
		List<Integer> candidates = this.candidates;
		int shownPage = clampPage(page, candidates.size());
		int pages = pageCount(candidates.size());
		int start = shownPage * PAGE_SIZE;
		ItemStack tip = ItemStack.EMPTY;

		g.fill(px, py, px + PANEL_W, py + PANEL_H, DARK);
		g.fill(px, py, px + PANEL_W, py + 1, INK);
		g.fill(px + 5, py + 4, px + 112, py + 20, GOLD);
		label(g, tr("title"), px + 9, py + 8, 98, DARK);
		for (int i = 119; i < 219; i += 7) {
			for (int j = 0; j < 6; j++) {
				g.fill(px + i - j, py + 9 + j, px + i - j + 4, py + 10 + j, LINE);
			}
		}
		label(g, tr("exit"), px + PANEL_W - 56, py + 8, 50, INK);

		tab(g, px + 6, py + SOURCE_Y, SOURCE_W, SOURCE_H, source == WeaponSource.LOADOUT,
				tr("source.loadout"));
		tab(g, px + 102, py + SOURCE_Y, SOURCE_W, SOURCE_H, source == WeaponSource.INVENTORY,
				tr("source.inventory"));
		String targetLabel;
		if (source == WeaponSource.LOADOUT) {
			String name = ClientCombat.name(loadoutSlot);
			targetLabel = loadoutName(loadoutSlot).getString() + " / " + (name.isEmpty() ? tr("empty") : name);
		} else {
			ItemStack gun = gun();
			targetLabel = AttachmentInstall.isGun(gun)
					? tr("hand") + " / " + gun.getHoverName().getString()
					: tr("noGun");
		}
		label(g, targetLabel, px + 200, py + SOURCE_Y + 5, 114, COOL);

		if (source == WeaponSource.LOADOUT) {
			for (int i = 0; i < WeaponSource.LOADOUT.slotCount(); i++) {
				int bx = px + 6 + i * 77;
				int by = py + TARGET_Y;
				boolean selected = loadoutSlot == i;
				g.fill(bx, by, bx + 75, by + TARGET_H, selected ? GOLD : LINE);
				g.fill(bx + 1, by + 1, bx + 74, by + TARGET_H - 1, selected ? 0xFF463726 : PANEL);
				label(g, loadoutName(i).getString(), bx + 3, by + 2, 69, selected ? GOLD : INK);
				String name = ClientCombat.name(i);
				label(g, name.isEmpty() ? tr("empty") : name, bx + 3, by + 10, 69,
						name.isEmpty() ? LINE : COOL);
			}
		} else {
			g.fill(px + 6, py + TARGET_Y, px + PANEL_W - 6, py + TARGET_Y + TARGET_H, PANEL);
			ItemStack gun = gun();
			if (AttachmentInstall.isGun(gun)) {
				g.item(gun, px + 10, py + TARGET_Y + 1);
				label(g, tr("hand") + " / " + gun.getHoverName().getString(),
						px + 28, py + TARGET_Y + 5, PANEL_W - 40, COOL);
			} else {
				label(g, tr("noGun"), px + 10, py + TARGET_Y + 5, PANEL_W - 20, INK);
			}
		}

		AttachmentSlot[] slots = AttachmentSlot.values();
		for (int i = 0; i < slots.length; i++) {
			AttachmentSlot target = slots[i];
			int bx = px + SLOT_X0 + i % 4 * SLOT_STEP_X;
			int by = py + SLOT_Y0 + i / 4 * SLOT_STEP_Y;
			boolean selected = target == slot;
			g.fill(bx, by, bx + SLOT_W, by + SLOT_H, selected ? GOLD : LINE);
			g.fill(bx + 1, by + 1, bx + SLOT_W - 1, by + SLOT_H - 1, selected ? 0xFF463726 : PANEL);
			ItemStack mounted = mountedStack(target);
			if (!mounted.isEmpty()) g.item(mounted, bx + 2, by + 4);
			label(g, slotName(target).getString(), bx + 20, by + 2, 53, selected ? GOLD : INK);
			label(g, mountedLabel(target), bx + 20, by + 12, 53,
					occupied(target) || source == WeaponSource.LOADOUT ? COOL : INK);
		}
		AttachmentSlot hoveredSlot = slotAt(mx, my);
		if (hoveredSlot != null) tip = mountedStack(hoveredSlot);

		label(g, tr("bag") + " / " + candidates.size(), px + 6, py + 121, 100, INK);
		boolean canPrev = shownPage > 0;
		boolean canNext = shownPage + 1 < pages;
		g.fill(px + 112, py + 118, px + 128, py + 130, canPrev ? LINE : PANEL);
		label(g, "<", px + 117, py + 121, 10, canPrev ? INK : LINE);
		label(g, (shownPage + 1) + "/" + pages, px + 132, py + 121, 40, INK);
		g.fill(px + 174, py + 118, px + 190, py + 130, canNext ? LINE : PANEL);
		label(g, ">", px + 179, py + 121, 10, canNext ? INK : LINE);

		for (int i = 0; i < PAGE_SIZE; i++) {
			int cx = px + CAND_X0 + i % CAND_COLS * CAND_STEP;
			int cy = py + CAND_Y0 + i / CAND_COLS * CAND_STEP;
			int index = start + i;
			int pos = index < candidates.size() ? candidates.get(index) : -1;
			boolean hover = inRect(mouseX, mouseY, cx, cy, 22, 22);
			g.fill(cx, cy, cx + 22, cy + 22, pos >= 0 && pos == chosen ? GOLD : hover ? INK : LINE);
			g.fill(cx + 1, cy + 1, cx + 21, cy + 21, PANEL);
			if (pos >= 0) {
				ItemStack stack = copies[pos];
				g.item(stack, cx + 3, cy + 3);
				g.itemDecorations(font, stack, cx + 3, cy + 3);
				if (hover) tip = stack;
			}
		}

		int rx = px + ACTION_X;
		String choice;
		if (source == WeaponSource.INVENTORY && occupied()) {
			choice = tr("occupied");
		} else if (chosen < 0 || !candidates.contains(chosen) || copies[chosen].isEmpty()) {
			choice = tr("choose");
		} else {
			choice = "#" + (chosen + 1) + " " + copies[chosen].getHoverName().getString();
		}
		label(g, choice, rx, py + 136, ACTION_W, COOL);
		boolean install = canInstall();
		g.fill(rx, py + INSTALL_Y, rx + ACTION_W, py + INSTALL_Y + ACTION_H, install ? GOLD : LINE);
		label(g, tr(armed(1) ? "confirm" : "install"), rx + 4, py + INSTALL_Y + 5, ACTION_W - 8,
				install ? DARK : INK);
		boolean remove = canRemove();
		g.fill(rx, py + REMOVE_Y, rx + ACTION_W, py + REMOVE_Y + ACTION_H, remove ? GOLD : LINE);
		label(g, tr(armed(2) ? "confirm" : "remove"), rx + 4, py + REMOVE_Y + 5, ACTION_W - 8,
				remove ? DARK : INK);

		Attachment sample = sampleDefinition();
		if (sample != null && ClientPlayNetworking.canSend(AttachmentSample.TYPE)) {
			boolean have = stocked();
			g.fill(rx, py + SAMPLE_Y, rx + ACTION_W, py + SAMPLE_Y + ACTION_H, have ? LINE : COOL);
			label(g, tr(have ? "stocked" : armed(3) ? "confirmSupply" : "supply"),
					rx + 4, py + SAMPLE_Y + 5, ACTION_W - 8, have ? INK : DARK);
		}

		String hint = confirm.waiting() ? tr("wait") : confirm.unconfirmed() ? tr("silent")
				: stale ? tr("changed")
				: source == WeaponSource.LOADOUT ? tr("loadoutHint")
				: ClientPlayNetworking.canSend(AttachmentSample.TYPE) ? tr("supplyHint") : tr("hint");
		label(g, hint, px + 7, py + 211, PANEL_W - 14, INK);
		if (!tip.isEmpty() && !confirm.waiting()) {
			g.setTooltipForNextFrame(font, tip, mouseX, mouseY);
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (minecraft == null || minecraft.player == null) return true;
		if (minecraft.options.keyInventory.matchesMouse(event)) {
			onClose();
			return true;
		}
		if (!current() || width < PANEL_W + 8 || height < PANEL_H + 8
				|| event.button() != 0 || doubleClick) return true;
		int x = (int) (event.x() - (width - PANEL_W) / 2.0);
		int y = (int) (event.y() - (height - PANEL_H) / 2.0);
		if (inRect(x, y, PANEL_W - 56, 2, 56, 18)) {
			onClose();
			return true;
		}
		if (confirm.waiting()) return true;
		if (!unchanged()) {
			snapshot();
			stale = true;
			return true;
		}
		stale = false;

		int tab = sourceTabAt(x, y);
		if (tab == 0) {
			switchSource(WeaponSource.LOADOUT);
			return true;
		}
		if (tab == 1) {
			switchSource(WeaponSource.INVENTORY);
			return true;
		}
		if (source == WeaponSource.LOADOUT) {
			int pickedLoadout = loadoutSlotAt(x, y);
			if (pickedLoadout >= 0) {
				selectLoadout(pickedLoadout);
				return true;
			}
		}
		AttachmentSlot picked = slotAt(x, y);
		if (picked != null) {
			select(picked);
			return true;
		}

		int shownPage = clampPage(page, candidates.size());
		if (inRect(x, y, 112, 118, 16, 12)) {
			goPage(shownPage - 1, candidates.size());
			return true;
		}
		if (inRect(x, y, 174, 118, 16, 12)) {
			goPage(shownPage + 1, candidates.size());
			return true;
		}
		if (inRect(x, y, CAND_X0, CAND_Y0, CAND_STEP * CAND_COLS, CAND_STEP * 2)) {
			if (!canChoose()) return true;
			int cell = (y - CAND_Y0) / CAND_STEP * CAND_COLS + (x - CAND_X0) / CAND_STEP;
			int index = shownPage * PAGE_SIZE + cell;
			if (index < candidates.size()) {
				chosen = candidates.get(index);
			} else {
				clearChoice();
			}
			resetArm();
			return true;
		}
		if (inRect(x, y, ACTION_X, INSTALL_Y, ACTION_W, ACTION_H)) {
			submit(1);
			return true;
		}
		if (inRect(x, y, ACTION_X, REMOVE_Y, ACTION_W, ACTION_H)) {
			submit(2);
			return true;
		}
		if (inRect(x, y, ACTION_X, SAMPLE_Y, ACTION_W, ACTION_H)
				&& sampleDefinition() != null
				&& ClientPlayNetworking.canSend(AttachmentSample.TYPE)) {
			submit(3);
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (minecraft != null && (event.key() == GLFW.GLFW_KEY_ESCAPE
				|| minecraft.options.keyInventory.matches(event))) {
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
		if (!current() || confirm.waiting() || dy == 0) return true;
		int shownPage = clampPage(page, candidates.size());
		goPage(shownPage + (dy > 0 ? -1 : 1), candidates.size());
		return true;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		if (minecraft != null && minecraft.gui.screen() == this) minecraft.gui.setScreen(null);
	}
}
