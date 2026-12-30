package dev.g2xmc.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import dev.g2xmc.attachment.Attachment;
import dev.g2xmc.attachment.AttachmentCompatibility;
import dev.g2xmc.attachment.AttachmentGunsPayload;
import dev.g2xmc.attachment.AttachmentItems;
import dev.g2xmc.attachment.AttachmentNetwork;
import dev.g2xmc.attachment.AttachmentNetwork.WeaponSource;
import dev.g2xmc.attachment.AttachmentSample;
import dev.g2xmc.attachment.AttachmentSelection;
import dev.g2xmc.attachment.AttachmentSession;
import dev.g2xmc.attachment.AttachmentSlot;
import dev.g2xmc.attachment.Attachments;
import dev.g2xmc.client.ClientAttachments;
import dev.g2xmc.client.ClientCombat;
import dev.g2xmc.client.ClientProfile;
import dev.g2xmc.combat.HandheldAim;
import dev.g2xmc.data.AttachmentRules;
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

/** Gun attachment config panel for equipped weapon slots. */
public final class AttachmentScreen extends Screen {
	private static final int PANEL_W = 320, PANEL_H = 240;
	private static final int CONTENT_W = PANEL_W - 16;
	private static final int EXIT_X = 234, EXIT_Y = 6, EXIT_W = 78, EXIT_H = 18;
	private static final int TAB_Y = 30, TAB_W = 99, TAB_H = 22, TAB_STEP = 102;
	private static final int LEFT_X = 8, LEFT_W = 124;
	private static final int CARD_Y = 56, CARD_H = 34;
	private static final int MOUNT_HEADER_Y = 92;
	private static final int SLOT_Y0 = 102, SLOT_W = 60, SLOT_H = 20, SLOT_STEP_X = 62, SLOT_STEP_Y = 22;
	private static final int RIGHT_X = 136, RIGHT_W = 176;
	private static final int LIST_HEADER_Y = 54, LIST_Y0 = 70;
	private static final int CAND_W = 56, CAND_H = 20, CAND_STEP_X = 58, CAND_STEP_Y = 22, CAND_COLS = 3, CAND_ROWS = 4;
	private static final int PAGE_SIZE = 12;
	private static final int PAGE_Y = 54, PAGE_W = 20, PAGE_H = 14;
	private static final int PREV_X = RIGHT_X + 96, NEXT_X = RIGHT_X + 152;
	private static final int DETAIL_Y = 160, DETAIL_H = 30;
	private static final int SELECT_Y = 194, HINT_Y = 204;
	private static final int BUTTON_Y = 216, BUTTON_H = 20, BUTTON_W = 96, BUTTON_STEP = 104;
	private static final AttachmentSession SESSION = new AttachmentSession();
	private final Player owner;
	private final Object level;
	private final AttachmentSelection confirm = new AttachmentSelection();
	private final ItemStack[] originals = new ItemStack[Inventory.INVENTORY_SIZE];
	private final ItemStack[] copies = new ItemStack[Inventory.INVENTORY_SIZE];
	private final List<Integer> candidates = new ArrayList<>();
	private List<AttachmentGunsPayload.Slot> views = List.of();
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
		loadoutSlot = initialSlot();
		snapshot();
	}

	private static boolean gunSlot(int index) {
		return index >= 0 && index < AttachmentGunsPayload.SLOT_COUNT;
	}

	private static int initialSlot() {
		int active = ClientCombat.activeSlot();
		if (gunSlot(active) && !ClientAttachments.known()) {
			return active;
		}
		AttachmentGunsPayload.Slot activeView = ClientAttachments.slot(active);
		if (activeView != null && activeView.present()) {
			return active;
		}
		List<AttachmentGunsPayload.Slot> known = ClientAttachments.slots();
		for (int i = 0; i < known.size(); i++) {
			if (known.get(i).present()) {
				return i;
			}
		}
		return gunSlot(active) ? active : 0;
	}

	public static void reset() {
		SESSION.clear();
		ClientAttachments.reset();
	}

	public static void tickAccess(Minecraft client) {
		ClientAttachments.ensureInit();
		SESSION.tick(client.getConnection(), client.player, client.level);
	}

	public static void access(Minecraft client, Player player, Object source, boolean allowed) {
		if (client.player != player || client.getConnection() != source) {
			return;
		}
		ClientAttachments.ensureInit();
		SESSION.receive(source, client.getConnection(), player, client.level, allowed);
		if (!allowed && client.gui.screen() instanceof AttachmentScreen screen) {
			screen.onClose();
		}
	}

	private static boolean eligible(Minecraft client) {
		return SESSION.allows(client.getConnection(), client.player, client.level) && client.player != null
				&& client.player.isAlive() && !client.player.isSpectator() && !ClientCombat.isActive()
				&& ClientPlayNetworking.canSend(AttachmentNetwork.InstallPayload.TYPE)
				&& ClientPlayNetworking.canSend(AttachmentNetwork.RemovePayload.TYPE);
	}

	public static void open(Minecraft client) {
		ClientAttachments.ensureInit();
		if (client.gui.screen() == null && eligible(client)) {
			client.gui.setScreen(new AttachmentScreen(client.player));
		}
	}

	private boolean current() {
		return eligible(minecraft) && owner == minecraft.player && level == owner.level();
	}

	private void snapshot() {
		for (int i = 0; i < copies.length; i++) {
			ItemStack live = owner.getInventory().getItem(i);
			originals[i] = live;
			copies[i] = live.copy();
		}
		views = ClientAttachments.slots();
		select(slot);
	}

	private void select(AttachmentSlot next) {
		slot = next;
		page = 0;
		clearChoice();
		resetArm();
		refreshCandidates();
	}

	private void selectLoadout(int next) {
		if (!gunSlot(next) || loadoutSlot == next) {
			return;
		}
		loadoutSlot = next;
		page = 0;
		clearChoice();
		resetArm();
		refreshCandidates();
	}

	private void refreshCandidates() {
		candidates.clear();
		if (!targetReady()) {
			page = 0;
			if (chosen >= 0) {
				clearChoice();
				resetArm();
			}
			return;
		}
		for (int i = 0; i < copies.length; i++) {
			Attachment part = AttachmentItems.of(copies[i]);
			if (part != null && part.slot() == slot && compatible(part)) {
				candidates.add(i);
			}
		}
		page = clampPage(page, candidates.size());
		if (chosen >= 0 && !candidates.contains(chosen)) {
			clearChoice();
			resetArm();
		}
	}

	private boolean compatible(Attachment part) {
		AttachmentGunsPayload.Slot view = view();
		if (part == null || view == null || !view.present()) {
			return false;
		}
		String model = view.model();
		var number = Attachments.originalNumber(part.id());
		if (number.isPresent()) {
			return AttachmentRules.entries().stream().anyMatch(row ->
					row.attachId() == number.getAsInt() && row.slot() == part.slot()
							&& row.weapons().contains(model));
		}
		return AttachmentCompatibility.slotsFor(model).contains(part.slot());
	}

	private boolean unchanged() {
		if (!views.equals(ClientAttachments.slots())) {
			return false;
		}
		for (int i = 0; i < copies.length; i++) {
			ItemStack live = owner.getInventory().getItem(i);
			if (live != originals[i] || live.getCount() != copies[i].getCount()
					|| !ItemStack.isSameItemSameComponents(live, copies[i])) {
				return false;
			}
		}
		return true;
	}

	private static int pageCount(int total) {
		int bounded = Math.max(0, total);
		return Math.max(1, (bounded + PAGE_SIZE - 1) / PAGE_SIZE);
	}

	private static int clampPage(int requested, int total) {
		int last = pageCount(total) - 1;
		if (requested < 0) {
			return 0;
		}
		return Math.min(requested, last);
	}

	private void goPage(int next, int total) {
		int clamped = clampPage(next, total);
		if (clamped == page) {
			return;
		}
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

	private AttachmentGunsPayload.Slot view() {
		return loadoutSlot >= 0 && loadoutSlot < views.size() ? views.get(loadoutSlot) : null;
	}

	private boolean targetReady() {
		AttachmentGunsPayload.Slot view = view();
		return view != null && view.present();
	}

	private String gunName() {
		String name = ClientCombat.name(loadoutSlot);
		AttachmentGunsPayload.Slot view = view();
		if (name.isEmpty() && view != null && view.present()) {
			return view.model();
		}
		return name;
	}

	private Optional<Identifier> mountedId(AttachmentSlot target) {
		AttachmentGunsPayload.Slot view = view();
		if (view == null || !view.present()) {
			return Optional.empty();
		}
		return view.attachments().get(target);
	}

	private boolean occupied(AttachmentSlot target) {
		return mountedId(target).isPresent();
	}

	private boolean occupied() {
		return occupied(slot);
	}

	private ItemStack mountedStack(AttachmentSlot target) {
		Optional<Identifier> id = mountedId(target);
		if (id.isEmpty()) {
			return ItemStack.EMPTY;
		}
		Attachment definition = Attachments.byId(id.get());
		return definition == null ? ItemStack.EMPTY : AttachmentItems.stackOf(definition);
	}

	private String mountedLabel(AttachmentSlot target) {
		AttachmentGunsPayload.Slot view = view();
		if (view == null) {
			return tr("loadoutUnknown");
		}
		Optional<Identifier> id = mountedId(target);
		if (id.isEmpty()) {
			return tr("empty");
		}
		Attachment definition = Attachments.byId(id.get());
		if (definition != null) {
			ItemStack item = AttachmentItems.stackOf(definition);
			if (!item.isEmpty()) {
				return item.getHoverName().getString();
			}
		}
		return tr("occupiedSlot");
	}

	private Attachment sampleDefinition() {
		if (minecraft.player == null || !minecraft.player.permissions().hasPermission(
				net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)) return null;
		if (slot == AttachmentSlot.MUZZLE) {
			return Attachments.SUPPRESSOR;
		}
		if (slot == AttachmentSlot.OPTIC) {
			return Attachments.SCOPE;
		}
		return null;
	}

	private boolean stocked() {
		Attachment definition = sampleDefinition();
		if (definition == null) {
			return false;
		}
		ItemStack one = AttachmentItems.stackOf(definition);
		if (one.isEmpty()) {
			return false;
		}
		for (int index = 0; index < copies.length; index++) {
			if (ItemStack.isSameItemSameComponents(copies[index], one)) {
				return true;
			}
		}
		return false;
	}

	private boolean canChoose() {
		return current() && targetReady() && !occupied();
	}

	private boolean canInstall() {
		if (!current() || !targetReady() || chosen < 0 || chosen >= copies.length
				|| !candidates.contains(chosen) || copies[chosen].isEmpty() || occupied()) {
			return false;
		}
		return ClientPlayNetworking.canSend(AttachmentNetwork.InstallPayload.TYPE);
	}

	private boolean canRemove() {
		if (!current() || !targetReady() || !occupied()) {
			return false;
		}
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
		if (!confirm.confirm(eligible, unchanged())) {
			return;
		}
		if (kind == 3) {
			ClientPlayNetworking.send(new AttachmentSample(slot.code()));
			return;
		}
		AttachmentGunsPayload.Slot view = view();
		if (view == null || !view.present()) {
			return;
		}
		UUID gunId = view.id();
		int sourceCode = WeaponSource.LOADOUT.code();
		if (kind == 2) {
			ClientPlayNetworking.send(
					new AttachmentNetwork.RemovePayload(sourceCode, loadoutSlot, gunId, slot.code()));
		} else {
			ClientPlayNetworking.send(
					new AttachmentNetwork.InstallPayload(sourceCode, loadoutSlot, gunId, chosen, slot.code()));
		}
	}

	private static String tr(String id) {
		return Component.translatable("g2xmc.kit." + id).getString();
	}

	private static String tr(String id, String fallback) {
		return Component.translatableWithFallback("g2xmc.kit." + id, fallback).getString();
	}

	private static Component slotName(AttachmentSlot target) {
		return Component.translatable("g2xmc.kit.slot." + target.key());
	}

	private static Component slotShort(AttachmentSlot target) {
		return Component.translatableWithFallback("g2xmc.kit.short." + target.key(), switch (target) {
			case LASER -> "激光";
			case GRIP -> "握把";
			case KNIFE -> "近战";
			case BUTT -> "枪托";
			case MAG -> "弹匣";
			case OPTIC -> "瞄具";
			case MUZZLE -> "枪口";
			case TRIPOD -> "脚架";
		});
	}

	private static Component loadoutName(int index) {
		return Component.translatable("g2xmc.kit.loadout." + index);
	}

	private int mountedCount() {
		AttachmentGunsPayload.Slot view = view();
		if (view == null || !view.present()) {
			return 0;
		}
		int count = 0;
		for (AttachmentSlot target : AttachmentSlot.values()) {
			if (view.attachments().get(target).isPresent()) {
				count++;
			}
		}
		return count;
	}

	private AttachmentSlot slotAt(int x, int y) {
		AttachmentSlot[] slots = AttachmentSlot.values();
		for (int i = 0; i < slots.length; i++) {
			int bx = LEFT_X + i % 2 * SLOT_STEP_X;
			int by = SLOT_Y0 + i / 2 * SLOT_STEP_Y;
			if (x >= bx && x < bx + SLOT_W && y >= by && y < by + SLOT_H) {
				return slots[i];
			}
		}
		return null;
	}

	private int loadoutSlotAt(int x, int y) {
		if (y < TAB_Y || y >= TAB_Y + TAB_H) {
			return -1;
		}
		for (int i = 0; i < AttachmentGunsPayload.SLOT_COUNT; i++) {
			int bx = LEFT_X + i * TAB_STEP;
			if (x >= bx && x < bx + TAB_W) {
				return i;
			}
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
		if (!current()) {
			return;
		}
		StationArt.backdrop(g, width, height);
		if (width < PANEL_W || height < PANEL_H) {
			StationArt.label(g, font, tr("small"), 4, 6, width - 8, StationArt.INK);
			return;
		}
		int px = (width - PANEL_W) / 2;
		int py = (height - PANEL_H) / 2;
		int mx = mouseX - px;
		int my = mouseY - py;
		StationArt.panel(g, px, py, PANEL_W, PANEL_H, StationArt.PANEL);
		drawHeader(g, px, py, mouseX, mouseY);
		if (confirm.waiting()) {
			StationArt.label(g, font, tr("wait"), px + LEFT_X, py + 60, CONTENT_W, StationArt.GOLD);
			return;
		}
		drawLoadoutTabs(g, px, py, mx, my);
		drawWeaponCard(g, px, py);
		ItemStack tip = drawMountedGrid(g, px, py, mx, my);
		if (tip.isEmpty()) {
			tip = drawCandidates(g, px, py, mx, my);
		}
		drawSelection(g, px, py);
		drawActions(g, px, py, mx, my);
		if (!tip.isEmpty()) {
			g.setTooltipForNextFrame(font, tip, mouseX, mouseY);
		}
	}

	private void drawHeader(GuiGraphicsExtractor g, int px, int py, int mouseX, int mouseY) {
		StationArt.title(g, font, "WEAPON CONFIG", tr("title"), px + LEFT_X, py + 4, 216);
		StationArt.button(g, font, tr("exit"), px + EXIT_X, py + EXIT_Y, EXIT_W, EXIT_H,
				inRect(mouseX, mouseY, px + EXIT_X, py + EXIT_Y, EXIT_W, EXIT_H), true);
	}

	private void drawLoadoutTabs(GuiGraphicsExtractor g, int px, int py, int mx, int my) {
		for (int i = 0; i < AttachmentGunsPayload.SLOT_COUNT; i++) {
			int bx = px + LEFT_X + i * TAB_STEP;
			int by = py + TAB_Y;
			boolean selected = loadoutSlot == i;
			boolean hover = inRect(mx, my, LEFT_X + i * TAB_STEP, TAB_Y, TAB_W, TAB_H);
			StationArt.panel(g, bx, by, TAB_W, TAB_H,
					selected ? StationArt.GOLD : hover ? StationArt.LINE : StationArt.PANEL);
			StationArt.label(g, font, loadoutName(i).getString(), bx + 4, by + 3, TAB_W - 8,
					selected ? StationArt.BLACK : StationArt.INK);
			AttachmentGunsPayload.Slot tabView = i < views.size() ? views.get(i) : null;
			boolean present = tabView != null && tabView.present();
			String name;
			if (tabView == null) {
				name = tr("loadoutUnknown");
			} else if (!present) {
				name = tr("empty");
			} else {
				name = ClientCombat.name(i);
				if (name.isEmpty()) {
					name = tabView.model();
				}
			}
			StationArt.label(g, font, name, bx + 4, by + 12, TAB_W - 8,
					selected ? StationArt.BLACK : present ? StationArt.INK : StationArt.MUTED);
		}
	}

	private void drawWeaponCard(GuiGraphicsExtractor g, int px, int py) {
		int x = px + LEFT_X;
		int y = py + CARD_Y;
		StationArt.panel(g, x, y, LEFT_W, CARD_H, StationArt.BLACK);
		StationArt.label(g, font, tr("weapon", "当前武器"), x + 6, y + 4, LEFT_W - 12, StationArt.MUTED);
		AttachmentGunsPayload.Slot cardView = view();
		boolean present = cardView != null && cardView.present();
		String name = present ? gunName() : cardView == null ? tr("loadoutUnknown") : tr("empty");
		StationArt.label(g, font, name, x + 6, y + 13, LEFT_W - 12, present ? StationArt.INK : StationArt.MUTED);
		String sub = loadoutName(loadoutSlot).getString() + " " + mountedCount() + "/8";
		StationArt.label(g, font, sub, x + 6, y + 22, LEFT_W - 12, StationArt.GOLD);
	}

	private ItemStack drawMountedGrid(GuiGraphicsExtractor g, int px, int py, int mx, int my) {
		StationArt.label(g, font, tr("mounted", "已装配件"), px + LEFT_X, py + MOUNT_HEADER_Y, LEFT_W, StationArt.INK);
		AttachmentSlot[] slots = AttachmentSlot.values();
		ItemStack tip = ItemStack.EMPTY;
		for (int i = 0; i < slots.length; i++) {
			AttachmentSlot target = slots[i];
			int localX = LEFT_X + i % 2 * SLOT_STEP_X;
			int localY = SLOT_Y0 + i / 2 * SLOT_STEP_Y;
			int bx = px + localX;
			int by = py + localY;
			boolean selected = target == slot;
			boolean hover = inRect(mx, my, localX, localY, SLOT_W, SLOT_H);
			StationArt.cell(g, bx + 2, by + 2, selected ? StationArt.GOLD : hover ? StationArt.INK : StationArt.LINE);
			ItemStack mounted = mountedStack(target);
			if (!mounted.isEmpty()) {
				g.item(mounted, bx + 2, by + 2);
			}
			StationArt.label(g, font, slotShort(target).getString(), bx + 21, by + 3, SLOT_W - 23,
					selected ? StationArt.GOLD : StationArt.INK);
			StationArt.label(g, font, mountedLabel(target), bx + 21, by + 12, SLOT_W - 23,
					occupied(target) ? (selected ? StationArt.GOLD : StationArt.INK) : StationArt.MUTED);
			if (hover) {
				tip = mounted;
			}
		}
		return tip;
	}

	private ItemStack drawCandidates(GuiGraphicsExtractor g, int px, int py, int mx, int my) {
		List<Integer> list = candidates;
		int shownPage = clampPage(page, list.size());
		int pages = pageCount(list.size());
		int start = shownPage * PAGE_SIZE;
		StationArt.label(g, font, tr("bag") + " " + list.size(), px + RIGHT_X,
				py + LIST_HEADER_Y + 1, 92, StationArt.INK);
		boolean prev = shownPage > 0;
		StationArt.button(g, font, "<", px + PREV_X, py + PAGE_Y, PAGE_W, PAGE_H,
				inRect(mx, my, PREV_X, PAGE_Y, PAGE_W, PAGE_H), prev);
		StationArt.label(g, font, (shownPage + 1) + "/" + pages, px + RIGHT_X + 118,
				py + LIST_HEADER_Y + 1, 32, StationArt.INK);
		boolean next = shownPage + 1 < pages;
		StationArt.button(g, font, ">", px + NEXT_X, py + PAGE_Y, PAGE_W, PAGE_H,
				inRect(mx, my, NEXT_X, PAGE_Y, PAGE_W, PAGE_H), next);

		boolean choose = canChoose();
		ItemStack tip = ItemStack.EMPTY;
		for (int i = 0; i < PAGE_SIZE; i++) {
			int col = i % CAND_COLS;
			int row = i / CAND_COLS;
			int localX = RIGHT_X + col * CAND_STEP_X;
			int localY = LIST_Y0 + row * CAND_STEP_Y;
			int cx = px + localX;
			int cy = py + localY;
			int index = start + i;
			int pos = index < list.size() ? list.get(index) : -1;
			boolean hover = inRect(mx, my, localX, localY, CAND_W, CAND_H);
			int accent = pos >= 0 && pos == chosen ? StationArt.GOLD
					: hover && choose ? StationArt.INK : StationArt.LINE;
			StationArt.cell(g, cx + 2, cy + 2, accent);
			if (pos >= 0) {
				ItemStack stack = copies[pos];
				g.item(stack, cx + 2, cy + 2);
				g.itemDecorations(font, stack, cx + 2, cy + 2);
				StationArt.label(g, font, stack.getHoverName().getString(), cx + 20, cy + 6, CAND_W - 22,
						pos == chosen ? StationArt.GOLD : choose ? StationArt.INK : StationArt.MUTED);
				if (hover) {
					tip = stack;
				}
			}
		}
		drawCandidateDetail(g, px, py);
		return tip;
	}

	private void drawCandidateDetail(GuiGraphicsExtractor g, int px, int py) {
		int dx = px + RIGHT_X;
		int dy = py + DETAIL_Y;
		StationArt.panel(g, dx, dy, RIGHT_W, DETAIL_H, StationArt.BLACK);
		AttachmentGunsPayload.Slot slotView = view();
		boolean chosenValid = chosen >= 0 && chosen < copies.length && candidates.contains(chosen)
				&& !copies[chosen].isEmpty();
		String first;
		if (slotView == null) {
			first = tr("loadoutUnknown");
		} else if (!slotView.present()) {
			first = tr("empty");
		} else if (occupied()) {
			first = tr("occupied");
		} else if (chosenValid) {
			first = copies[chosen].getHoverName().getString();
		} else {
			first = candidates.isEmpty() ? tr("noMatch", "背包无适配配件") : tr("choose");
		}
		StationArt.label(g, font, first, dx + 5, dy + 5, RIGHT_W - 10,
				chosenValid ? StationArt.GOLD : StationArt.MUTED);
		String second = occupied() || !chosenValid
				? slotName(slot).getString()
				: slotName(slot).getString() + " · " + tr("install");
		if (slotView != null && slotView.present() && dev.g2xmc.data.GameplayData.weapon(slotView.model()) != null) {
			var parts = slotView.attachments();
			boolean nue = "nue".equals(ClientProfile.active());
			var option = chosenValid ? AttachmentItems.of(copies[chosen]) : null;
			var after = occupied() ? parts.without(slot) : option == null ? parts : parts.with(slot, option.id());
			second = slotName(slot).getString() + "  工效 " + HandheldAim.ergonomics(slotView.model(), parts, nue);
			if (after != parts) second += " → " + HandheldAim.ergonomics(slotView.model(), after, nue);
		}
		StationArt.label(g, font, second, dx + 5, dy + 16, RIGHT_W - 10,
				occupied() || !targetReady() ? StationArt.MUTED : StationArt.INK);
	}

	private void drawSelection(GuiGraphicsExtractor g, int px, int py) {
		boolean chosenValid = chosen >= 0 && chosen < copies.length && candidates.contains(chosen)
				&& !copies[chosen].isEmpty();
		String choice = occupied() ? tr("occupied")
				: chosenValid ? copies[chosen].getHoverName().getString() : tr("none", "未选择");
		String line = tr("selection", "当前选择") + ": " + slotName(slot).getString() + " → " + choice;
		StationArt.label(g, font, line, px + LEFT_X, py + SELECT_Y, CONTENT_W,
				occupied() ? StationArt.MUTED : chosenValid ? StationArt.GOLD : StationArt.INK);
		String hint = armedKind != 0 ? tr("confirm")
				: confirm.unconfirmed() ? tr("silent")
				: stale ? tr("changed")
				: tr("loadoutHint");
		StationArt.label(g, font, hint, px + LEFT_X, py + HINT_Y, CONTENT_W,
				armedKind != 0 ? StationArt.GOLD : StationArt.MUTED);
	}

	private void drawActions(GuiGraphicsExtractor g, int px, int py, int mx, int my) {
		boolean install = canInstall();
		StationArt.button(g, font, tr(armed(1) ? "confirm" : "install"), px + LEFT_X, py + BUTTON_Y,
				BUTTON_W, BUTTON_H, inRect(mx, my, LEFT_X, BUTTON_Y, BUTTON_W, BUTTON_H), install);
		boolean remove = canRemove();
		StationArt.button(g, font, tr(armed(2) ? "confirm" : "remove"), px + LEFT_X + BUTTON_STEP,
				py + BUTTON_Y, BUTTON_W, BUTTON_H,
				inRect(mx, my, LEFT_X + BUTTON_STEP, BUTTON_Y, BUTTON_W, BUTTON_H), remove);

		Attachment sample = sampleDefinition();
		if (sample != null && ClientPlayNetworking.canSend(AttachmentSample.TYPE)) {
			boolean have = stocked();
			StationArt.button(g, font, tr(have ? "stocked" : armed(3) ? "confirmSupply" : "supply"),
					px + LEFT_X + BUTTON_STEP * 2, py + BUTTON_Y, BUTTON_W, BUTTON_H,
					inRect(mx, my, LEFT_X + BUTTON_STEP * 2, BUTTON_Y, BUTTON_W, BUTTON_H), canSample());
		}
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
		if (!current() || width < PANEL_W || height < PANEL_H
				|| event.button() != 0 || doubleClick) {
			return true;
		}
		int x = (int) (event.x() - (width - PANEL_W) / 2.0);
		int y = (int) (event.y() - (height - PANEL_H) / 2.0);
		if (inRect(x, y, EXIT_X, EXIT_Y, EXIT_W, EXIT_H)) {
			onClose();
			return true;
		}
		if (confirm.waiting()) {
			return true;
		}
		if (!unchanged()) {
			snapshot();
			stale = true;
			return true;
		}
		stale = false;

		int pickedLoadout = loadoutSlotAt(x, y);
		if (pickedLoadout >= 0) {
			selectLoadout(pickedLoadout);
			return true;
		}
		AttachmentSlot picked = slotAt(x, y);
		if (picked != null) {
			select(picked);
			return true;
		}

		int shownPage = clampPage(page, candidates.size());
		if (inRect(x, y, PREV_X, PAGE_Y, PAGE_W, PAGE_H)) {
			goPage(shownPage - 1, candidates.size());
			return true;
		}
		if (inRect(x, y, NEXT_X, PAGE_Y, PAGE_W, PAGE_H)) {
			goPage(shownPage + 1, candidates.size());
			return true;
		}
		if (inRect(x, y, RIGHT_X, LIST_Y0, CAND_STEP_X * CAND_COLS, CAND_STEP_Y * CAND_ROWS)) {
			if (!canChoose()) {
				return true;
			}
			int col = (x - RIGHT_X) / CAND_STEP_X;
			int row = (y - LIST_Y0) / CAND_STEP_Y;
			if (col < 0 || col >= CAND_COLS || row < 0 || row >= CAND_ROWS) {
				return true;
			}
			int cell = row * CAND_COLS + col;
			int index = shownPage * PAGE_SIZE + cell;
			if (index < candidates.size()) {
				chosen = candidates.get(index);
			} else {
				clearChoice();
			}
			resetArm();
			return true;
		}
		if (inRect(x, y, LEFT_X, BUTTON_Y, BUTTON_W, BUTTON_H)) {
			submit(1);
			return true;
		}
		if (inRect(x, y, LEFT_X + BUTTON_STEP, BUTTON_Y, BUTTON_W, BUTTON_H)) {
			submit(2);
			return true;
		}
		if (inRect(x, y, LEFT_X + BUTTON_STEP * 2, BUTTON_Y, BUTTON_W, BUTTON_H)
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
		if (!current() || confirm.waiting() || width < PANEL_W || height < PANEL_H || dy == 0) {
			return true;
		}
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
		if (minecraft != null && minecraft.gui.screen() == this) {
			minecraft.gui.setScreen(null);
		}
	}
}
