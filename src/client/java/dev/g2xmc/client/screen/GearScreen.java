package dev.g2xmc.client.screen;

import dev.g2xmc.equipment.GearMenu;
import dev.g2xmc.client.InventoryEmergencySlotClient;
import dev.g2xmc.client.SignalCompassClient;
import dev.g2xmc.net.InventoryEmergencySlotPayload;
import net.minecraft.client.gui.screens.recipebook.CraftingRecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** 12-slot equipment menu screen. Vanilla slot interaction stays enabled. */
public final class GearScreen extends AbstractContainerScreen<GearMenu> implements RecipeUpdateListener {
	private final CraftingRecipeBookComponent book;
	private final ExtraGrid extension;
	static String slotName(int index) {
		return Component.translatable(KEY + "slot." + SLOT_KEYS[index]).getString();
	}
	private int snapshotRetry;
	private boolean aidHeld;
	private boolean draggingAid;
	private static final String KEY = "menu.g2xmc.gear.";
	private static final String[] SLOT_KEYS = {
			"gloves",
			"belt",
			"weapon",
			"knife",
			"head",
			"feet",
			"generator",
			"chest",
			"back",
			"paint",
			"legs",
			"charm"
	};

	public GearScreen(GearMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, GearMenu.PANEL_W, GearMenu.PANEL_H);
		extension = new ExtraGrid(menu.extra);
		book = menu.field() ? null : new CraftingRecipeBookComponent(menu);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor g, int mx, int my) {
		// The heading and inventory captions are drawn by the dossier, before slot tooltips.
	}

	private boolean field() { return menu.field(); }
	private boolean recipes() { return book != null && book.isVisible(); }

	@Override protected void init() {
		super.init();
		if (book != null) {
			// Use the vanilla compact recipe book as a modal, even on wide displays.
			book.init(width, height, minecraft, true);
			addWidget(book);
			InventoryEmergencySlotClient.requestSnapshot();
			snapshotRetry = 20;
		}
	}

	@Override protected void containerTick() {
		super.containerTick();
		if (book != null) {
			book.tick();
			if (!InventoryEmergencySlotClient.known() && --snapshotRetry <= 0) {
				InventoryEmergencySlotClient.requestSnapshot();
				snapshotRetry = 20;
			}
		}
	}

	@Override public void recipesUpdated() { if (book != null) book.recipesUpdated(); }
	@Override public void fillGhostRecipe(RecipeDisplay display) { if (book != null) book.fillGhostRecipe(display); }
	@Override protected void slotClicked(Slot slot, int index, int button, ContainerInput op) {
		super.slotClicked(slot, index, button, op);
		if (book != null) book.slotClicked(slot);
	}
	@Override protected void extractSlots(GuiGraphicsExtractor g, int mx, int my) {
		super.extractSlots(g, mx, my);
		if (book != null) book.extractGhostRecipe(g, false);
	}
	@Override public boolean keyPressed(KeyEvent event) {
		return recipes() && book.keyPressed(event) || super.keyPressed(event);
	}
	@Override public boolean charTyped(CharacterEvent event) {
		return recipes() && book.charTyped(event) || super.charTyped(event);
	}

	private boolean aidAt(double x, double y) {
		return !field() && StationArt.over(x, y, leftPos + 273, topPos + 173, 18, 18);
	}

	@Override public boolean mouseReleased(MouseButtonEvent event) {
		if (aidHeld) {
			aidHeld = false;
			if (aidAt(event.x(), event.y())) InventoryEmergencySlotClient.sendSwap(event.hasShiftDown()
					? InventoryEmergencySlotPayload.QUICK_MOVE : InventoryEmergencySlotPayload.CURSOR);
			else if (draggingAid && menu.getCarried().isEmpty()) {
				for (int i = GearMenu.PLAYER_START; i < GearMenu.PLAYER_END; i++) {
					var s = menu.getSlot(i);
					if (StationArt.over(event.x(), event.y(), leftPos + s.x, topPos + s.y, 16, 16))
						InventoryEmergencySlotClient.sendSwap(s.getContainerSlot());
				}
			}
			return true;
		}
		return super.mouseReleased(event);
	}
	@Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		return aidHeld || (recipes() ? book.mouseDragged(event, dx, dy) : super.mouseDragged(event, dx, dy));
	}

	private void layoutPack() {
		leftPos = (width - imageWidth) / 2;
		topPos = (height - imageHeight) / 2;
		if (menu.extra.extent() == 0 || width >= imageWidth + 194) {
			if (menu.extra.extent() != 0) leftPos = Math.min(leftPos, width - imageWidth - 192);
			extension.fit(leftPos + imageWidth + 96, topPos + 28, 184, 170);
		} else {
			int room = Math.min(138, height - imageHeight - 4);
			topPos = Math.max(1, (height - imageHeight - room - 2) / 2);
			extension.fit(width / 2, topPos + imageHeight + 2, 184, room);
		}
	}

	@Override public boolean mouseScrolled(double mx, double my, double dx, double dy) {
		return !recipes() && extension.scroll(mx, my, dy) || super.mouseScrolled(mx, my, dx, dy);
	}

	private void moveButton(int button) {
		if (minecraft.gameMode != null && menu.getCarried().isEmpty())
			minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
		if (recipes()) {
			if (!book.mouseClicked(event, twice) && !StationArt.over(event.x(), event.y(),
					(width - 147) / 2, (height - 166) / 2, 147, 166)) book.toggleVisibility();
			return true;
		}
		if (event.button() == 0 && aidAt(event.x(), event.y())) {
			aidHeld = true;
			draggingAid = !InventoryEmergencySlotClient.stack().isEmpty();
			return true;
		}
		if (event.button() == 0 && book != null && StationArt.over(event.x(), event.y(),
				leftPos + 196, topPos + 171, 28, 17)) {
			if (menu.getCarried().isEmpty()) book.toggleVisibility();
			return true;
		}
		if (event.button() == 0 && menu.getCarried().isEmpty()
				&& StationArt.over(event.x(), event.y(), leftPos + 116, topPos + 4, 97, 17)) {
			if (!twice) SignalCompassClient.request(true);
			return true;
		}
		if (event.button() == 0 && menu.proceeds() > 0
				&& StationArt.over(event.x(), event.y(), leftPos + 116, topPos + 4, 97, 17)) {
			if (!twice && minecraft.gameMode != null) {
				minecraft.gameMode.handleInventoryButtonClick(menu.containerId,
						menu.armed() ? GearMenu.SALVAGE : GearMenu.PREVIEW);
			}
			return true;
		}
		if (extension.click(event, id -> { if (!twice) moveButton(id); })) return true;
		if (event.button() == 0 && event.hasControlDown() && menu.extra.capacity() > 0) {
			for (int i = GearMenu.PLAYER_START; i < GearMenu.PLAYER_END; i++) {
				var source = menu.getSlot(i);
				if (StationArt.over(event.x(), event.y(), leftPos + source.x, topPos + source.y, 16, 16)) {
					if (!twice) moveButton(dev.g2xmc.equipment.PackExtension.STORE + source.getContainerSlot());
					return true;
				}
			}
		}
		return super.mouseClicked(event, twice);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
		layoutPack();
		int x = leftPos, y = topPos;
		StationArt.backdrop(g, width, height);
		StationArt.panel(g, x, y, imageWidth, imageHeight, 0xEF151517);
		g.fill(x + 3, y + 4, x + 113, y + 21, StationArt.GOLD);
		StationArt.label(g, font, title.getString(), x + 11, y + 9, 99, StationArt.BLACK);
		if (recipes()) {
			g.nextStratum();
			book.extractRenderState(g, mx, my, delta);
			book.extractTooltip(g, mx, my, null);
			return;
		}
		if (menu.proceeds() > 0) {
			StationArt.button(g, font, (menu.armed() ? "确认销毁 +" : "手工拆解 +") + menu.proceeds(),
					x + 116, y + 4, 97, 17, StationArt.over(mx, my, x + 116, y + 4, 97, 17), menu.armed());
		} else StationArt.button(g, font, "扫描  " + SignalCompassClient.target(), x + 116, y + 4, 97, 17,
				StationArt.over(mx, my, x + 116, y + 4, 97, 17), menu.getCarried().isEmpty());
		StationArt.label(g, font, menu.extra.extent() == 0 ? "扩容  +0" : "Ctrl 存入  +" + menu.extra.capacity(),
				x + 222, y + 9, 82, StationArt.GOLD);
		g.fill(x + 114, y + 27, x + 115, y + 202, StationArt.LINE);
		if (minecraft.player != null) {
			var p = minecraft.player;
			net.minecraft.client.gui.screens.inventory.InventoryScreen.extractEntityInInventoryFollowsMouse(
					g, x + 25, y + 49, x + 89, y + 152, 48, .0625f, mx, my, p);
			StationArt.label(g, font, GrowthUi.characterName(dev.g2xmc.client.ClientProfile.active()),
					x + 9, y + 187, 68, StationArt.INK);
			StationArt.label(g, font, "LV." + menu.characterLevel(),
					x + 76, y + 187, 36, StationArt.GOLD);
			StationArt.label(g, font, p.getName().getString(), x + 123, y + 34, 88, StationArt.INK);
			String hp = "HP " + (int)Math.ceil(p.getHealth()) + "/" + (int)Math.ceil(p.getMaxHealth());
			g.text(font, hp, x + 299 - font.width(hp), y + 34, StationArt.INK, false);
			g.fill(x + 123, y + 47, x + 299, y + 51, StationArt.LINE);
			g.fill(x + 123, y + 47, x + 123 + (int) (176 * Math.clamp(p.getHealth() / p.getMaxHealth(), 0f, 1f)),
					y + 51, 0xFFB83823);
		}
		int focus = -1, used = 0, equipped = 0;
		for (int i = 0; i < menu.slots.size(); i++) {
			var slot = menu.getSlot(i);
			if (!slot.isActive()) continue;
			boolean gear = i < GearMenu.GEAR_SLOTS;
			boolean over = StationArt.over(mx, my, x + slot.x - 1, y + slot.y - 1, 18, 18);
			if (gear && over) focus = i;
			if (slot.hasItem()) { if (gear) equipped++; else if (i < GearMenu.PLAYER_END) used++; }
			int accent = slot.hasItem() ? (gear ? 0xFFE06754 : 0xFF699774) : StationArt.LINE;
			StationArt.cell(g, x + slot.x, y + slot.y, over ? StationArt.INK : accent);
		}
		String hint = focus >= 0 ? slotName(focus)
				: "Shift + 点击换装";
		StationArt.label(g, font, hint, x + 9, y + 199, 102, focus < 0 ? StationArt.MUTED : StationArt.GOLD);
		if (field()) {
			StationArt.label(g, font, "装备  " + equipped + " / 12", x + 123, y + 163, 84, StationArt.GOLD);
			StationArt.label(g, font, "背包  " + used + " / 36", x + 221, y + 163, 83, StationArt.INK);
		} else {
			g.fill(x + 123, y + 154, x + 300, y + 155, StationArt.LINE);
			g.text(font, ">", x + 162, y + 175, StationArt.GOLD, false);
			StationArt.button(g, font, "配方", x + 196, y + 171, 28, 17,
					StationArt.over(mx, my, x + 196, y + 171, 28, 17), menu.getCarried().isEmpty());
			g.text(font, "副手", x + 233, y + 161, StationArt.MUTED, false);
			g.text(font, "应急", x + 273, y + 161, 0xff72dfc2, false);
			StationArt.cell(g, x + 274, y + 174, aidAt(mx, my) ? StationArt.INK : 0xff56bf92);
			var aid = InventoryEmergencySlotClient.stack();
			if (InventoryEmergencySlotClient.known() && !aid.isEmpty()) {
				g.item(aid, x + 274, y + 174);
				g.itemDecorations(font, aid, x + 274, y + 174);
				if (aidAt(mx, my)) g.setTooltipForNextFrame(font, aid, mx, my);
			}
		}
		extension.draw(g, font, mx, my);
		super.extractRenderState(g, mx, my, delta);
	}
}
