package dev.g2xmc.client.screen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import dev.g2xmc.G2xmc;
import dev.g2xmc.character.Characters;
import dev.g2xmc.client.ClientCombat;
import dev.g2xmc.client.ClientProfile;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.TalentDefinition;
import dev.g2xmc.net.GrowthActionPayload;
import dev.g2xmc.net.TalentSpendPayload;
import dev.g2xmc.net.TalentSyncPayload;
import dev.g2xmc.talent.TalentRules;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.lwjgl.glfw.GLFW;

/**
 * K screen: stats, skills and the existing talent tree.
 *
 * <p>All mutations are requests to the server. The screen reads the published
 * profile snapshot and only sends the selected action, target, active character
 * and the snapshot version; the server validates and publishes a new snapshot.
 */
public class TalentScreen extends Screen implements GrowthUi.Host {
	// Table numbers are stable across locale and category ordering.
	private static final net.minecraft.world.item.Item[] SYMBOLS = {
			Items.COMPASS, Items.CLOCK, Items.BREAD, Items.IRON_SWORD, Items.TARGET, Items.AMETHYST_SHARD,
			Items.IRON_CHESTPLATE, Items.COOKED_BEEF, Items.DAYLIGHT_DETECTOR, Items.GOLDEN_APPLE, Items.SPYGLASS, Items.ARROW,
			Items.ENDER_EYE, Items.BOOK, Items.WHEAT, Items.CROSSBOW, Items.SPECTRAL_ARROW, Items.BONE,
			Items.FEATHER, Items.BELL, Items.LEATHER_BOOTS, Items.HONEY_BOTTLE, Items.GRINDSTONE, Items.TRIPWIRE_HOOK,
			Items.SMITHING_TABLE, Items.PAPER, Items.SUGAR, Items.GLOW_INK_SAC, Items.REPEATER, Items.BLAZE_ROD,
			Items.FIREWORK_ROCKET, Items.SLIME_BALL, Items.IRON_BARS, Items.EMERALD, Items.WRITABLE_BOOK, Items.CHEST,
			Items.SCULK_SENSOR, Items.DIAMOND_SWORD, Items.RABBIT, Items.IRON_AXE, Items.COBWEB, Items.NETHER_STAR,
			Items.SHIELD, Items.LEATHER, Items.CHAINMAIL_CHESTPLATE, Items.ANVIL, Items.ENDER_CHEST, Items.FERMENTED_SPIDER_EYE,
			Items.GOLD_INGOT, Items.GLISTERING_MELON_SLICE, Items.CRAFTING_TABLE, Items.BEETROOT, Items.BOW, Items.BUNDLE,
			Items.IRON_BLOCK, Items.WIND_CHARGE, Items.PRISMARINE_SHARD, Items.LILY_PAD, Items.BRUSH, Items.RAW_IRON,
			Items.RABBIT_FOOT, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.NETHERITE_SWORD, Items.FLETCHING_TABLE, Items.TRIDENT,
			Items.DIAMOND_CHESTPLATE, Items.COOKED_PORKCHOP, Items.PRISMARINE_CRYSTALS, Items.GOLDEN_CARROT, Items.QUARTZ, Items.DIAMOND,
			Items.NETHERITE_CHESTPLATE, Items.GUNPOWDER, Items.ENDER_PEARL, Items.GOLDEN_BOOTS, Items.MACE, Items.DIAMOND_AXE,
			Items.COPPER_INGOT, Items.SOUL_SAND, Items.WITHER_SKELETON_SKULL, Items.PISTON, Items.NETHERITE_SCRAP, Items.SCAFFOLDING,
			Items.GOLDEN_HELMET, Items.HEART_OF_THE_SEA, Items.TOTEM_OF_UNDYING, Items.NETHERITE_HELMET, Items.FIRE_CHARGE, Items.ELYTRA,
			Items.SHULKER_BOX, Items.GOLD_BLOCK, Items.STONE_PRESSURE_PLATE, Items.DISPENSER, Items.SUGAR_CANE, Items.IRON_PICKAXE,
			Items.DRAGON_BREATH, Items.FLOWERING_AZALEA, Items.GLASS_PANE, Items.EGG, Items.REDSTONE, Items.LODESTONE,
			Items.GOAT_HORN, Items.CACTUS, Items.PHANTOM_MEMBRANE, Items.EMERALD_BLOCK, Items.RECOVERY_COMPASS, Items.GOLDEN_APPLE,
			Items.TIPPED_ARROW, Items.MAGMA_CREAM, Items.DRIPSTONE_BLOCK, Items.END_CRYSTAL, Items.TNT, Items.SOUL_TORCH,
			Items.END_ROD, Items.HONEY_BLOCK, Items.DIAMOND_BOOTS, Items.IRON_NUGGET, Items.JACK_O_LANTERN, Items.TRAPPED_CHEST,
			Items.BEACON, Items.CONDUIT, Items.DRAGON_HEAD
	};
	private final ItemStack[] symbols = java.util.Arrays.stream(SYMBOLS).map(ItemStack::new).toArray(ItemStack[]::new);
	private final Map<String, List<TalentDefinition>> columns = new HashMap<>();

	private static final String[] CATEGORIES = { "special", "battle", "survival", "support" };
	private static final String[] CATEGORY_LABELS = {
			"talent.g2xmc.category.special",
			"talent.g2xmc.category.battle",
			"talent.g2xmc.category.survival",
			"talent.g2xmc.category.support"
	};
	private static final String[] TAB_KEYS = {
			"growth.g2xmc.tab.talents",
			"growth.g2xmc.tab.character",
			"growth.g2xmc.tab.stats",
			"growth.g2xmc.tab.skills"
	};

	private static final int COLOR_BG = GrowthUi.COLOR_BG;
	private static final int COLOR_PANEL = GrowthUi.COLOR_PANEL;
	private static final int COLOR_RAIL = GrowthUi.COLOR_RAIL;
	private static final int COLOR_GRID = GrowthUi.COLOR_GRID;
	private static final int COLOR_NODE_LOCKED = GrowthUi.COLOR_INNER;
	private static final int COLOR_TEXT = GrowthUi.COLOR_TEXT;
	private static final int COLOR_TEXT_DIM = GrowthUi.COLOR_DIM;
	private static final int COLOR_AMBER = GrowthUi.COLOR_AMBER;
	private static final int COLOR_CYAN = GrowthUi.COLOR_CYAN;
	private static final int COLOR_AUTO = COLOR_AMBER;
	private static final int COLOR_MAXED = COLOR_CYAN;
	private static final int COLOR_RED = GrowthUi.COLOR_RED;
	private static final int COLOR_HATCH = GrowthUi.COLOR_HATCH;
	private static final int MIN_WIDTH = 260;
	private static final int MIN_HEIGHT = 160;
	private static final int TIER_WIDTH = 42;
	private static final int LINE_HEIGHT = 11;
	private static final int[][] CATEGORY_MARKS = {
			{ 0b00100, 0b01010, 0b10101, 0b01010, 0b00100 },
			{ 0b00100, 0b01010, 0b10001, 0b00100, 0b01010 },
			{ 0b01010, 0b11111, 0b11111, 0b01110, 0b00100 },
			{ 0b00100, 0b00100, 0b11111, 0b00100, 0b00100 }
	};
	private static final String[] TIERS = { "I", "II", "III", "IV", "V", "VI", "VII",
			"VIII", "IX", "X", "XI" };

	protected enum Tab {
		TALENTS, CHARACTER, STATS, SKILLS
	}

	private static final Tab[] DEFAULT_TABS = { Tab.TALENTS, Tab.STATS, Tab.SKILLS };
	private static final Tab[] DEBUG_TABS = { Tab.TALENTS, Tab.CHARACTER, Tab.STATS, Tab.SKILLS };

	private final Map<String, Integer> levels = new HashMap<>();
	private int points;
	private Tab tab = Tab.TALENTS;
	private String confirmTarget;

	private final GrowthCharacterTab characterTab = new GrowthCharacterTab();
	private final GrowthStatTab statTab = new GrowthStatTab();
	private dev.g2xmc.talent.TalentAllocation allocation = new dev.g2xmc.talent.TalentAllocation(java.util.Map.of());
	private final GrowthSkillTab skillTab = new GrowthSkillTab();

	private final List<HitBox> boxes = new ArrayList<>();
	private final boolean[] categoryHasAuto = new boolean[CATEGORIES.length];
	private int boardLeft;
	private int columnWidth;
	private int rowHeight;
	private int headerTop;
	private int rowsTop;

	private record HitBox(String talentId, int x, int y, int w, int h) {
		boolean contains(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	private record ModalLayout(int x, int y, int w, int h, List<String> lines, List<String> blockedLines,
			int okX, int okY, int okW, int okH, int cancelX, int cancelY, int cancelW, int cancelH,
			boolean blocked) {
	}

	public TalentScreen() {
		this(Component.translatable("growth.g2xmc.title"), Tab.TALENTS);
	}

	protected TalentScreen(Component title, Tab initialTab) {
		super(title);
		this.tab = initialTab;
	}

	protected Tab[] tabs() {
		return dev.g2xmc.client.MemberSwitchDebug.enabled() ? DEBUG_TABS : DEFAULT_TABS;
	}

	private boolean tabVisible(Tab value) {
		for (Tab candidate : tabs()) {
			if (candidate == value) {
				return true;
			}
		}
		return false;
	}

	/** Applies a server snapshot; called on the client thread by the packet handler. */
	public void apply(TalentSyncPayload payload) {
		points = payload.points();
		levels.clear();
		for (TalentSyncPayload.Entry entry : payload.levels()) {
			levels.put(entry.id(), entry.level());
		}
		allocation = new dev.g2xmc.talent.TalentAllocation(levels);
		skillTab.allocation = allocation;
	}

	private int panelW() {
		return Math.max(1, Math.min(this.width - 8, 560));
	}

	private int panelH() {
		return Math.max(1, Math.min(this.height - 8, 340));
	}

	private int panelX() {
		return (this.width - panelW()) / 2;
	}

	private int panelY() {
		return (this.height - panelH()) / 2;
	}

	private boolean fits() {
		return this.width >= MIN_WIDTH && this.height >= MIN_HEIGHT;
	}

	private int contentX() {
		return panelX() + 4;
	}

	private int contentY() {
		return panelY() + 48;
	}

	private int contentW() {
		return panelW() - 8;
	}

	private int contentH() {
		return panelH() - 52;
	}

	private int tabBarX() {
		return panelX() + 4;
	}

	private int tabBarY() {
		return panelY() + 18;
	}

	private int tabBarW() {
		return Math.max(1, panelW() - 8);
	}

	private int tabWidth() {
		return Math.max(1, tabBarW() / tabs().length);
	}

	private int tabLeft(int index) {
		return tabBarX() + index * tabWidth();
	}

	private int tabRight(int index) {
		return index == tabs().length - 1 ? tabBarX() + tabBarW() : tabBarX() + (index + 1) * tabWidth() - 1;
	}

	private int tabAt(double mx, double my) {
		if (!fits()) {
			return -1;
		}
		int y = tabBarY();
		if (my < y || my >= y + 15) {
			return -1;
		}
		Tab[] visible = tabs();
		for (int i = 0; i < visible.length; i++) {
			if (mx >= tabLeft(i) && mx < tabRight(i)) {
				return i;
			}
		}
		return -1;
	}

	private static boolean inside(int x, int y, int w, int h, double mx, double my) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		StationArt.backdrop(graphics, width, height);
		if (!fits()) {
			String message = tr("growth.g2xmc.small");
			graphics.text(this.font, message, (this.width - this.font.width(message)) / 2,
					this.height / 2, COLOR_TEXT, true);
			return;
		}
		if (!tabVisible(tab)) {
			tab = tabs()[0];
		}
		if (confirmTarget != null
				&& (!Characters.exists(confirmTarget) || confirmTarget.equals(ClientProfile.active()))) {
			confirmTarget = null;
		}
		renderFrame(graphics, mouseX, mouseY);
		int cx = contentX();
		int cy = contentY();
		int cw = contentW();
		int ch = contentH();
		switch (tab) {
			case TALENTS -> renderTalent(graphics, cx, cy, cw, ch, mouseX, mouseY);
			case CHARACTER -> {
				int closet = this instanceof MemberStationScreen station
						? station.wardrobe(graphics, cx, cy, cw, ch, mouseX, mouseY) : 0;
				characterTab.render(graphics, this.font, cx, cy, cw - closet, ch, mouseX, mouseY,
						this instanceof MemberStationScreen members ? members : null);
			}
			case STATS -> statTab.render(graphics, this.font, cx, cy, cw, ch, mouseX, mouseY, this);
			case SKILLS -> skillTab.render(graphics, this.font, cx, cy, cw, ch, mouseX, mouseY);
		}
		if (confirmTarget != null) {
			renderConfirm(graphics, mouseX, mouseY);
		}
	}

	private void renderFrame(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		int px = panelX();
		int py = panelY();
		int pw = panelW();
		int ph = panelH();
		graphics.fill(px, py, px + pw, py + ph, COLOR_PANEL);
		graphics.fill(px, py, px + pw, py + 1, COLOR_RAIL);
		graphics.fill(px, py + ph - 1, px + pw, py + ph, COLOR_RAIL);
		graphics.fill(px, py, px + 1, py + ph, COLOR_RAIL);
		graphics.fill(px + pw - 1, py, px + pw, py + ph, COLOR_RAIL);
		graphics.fill(px + 4, py + 5, px + 6, py + 14, COLOR_AMBER);

		String title = this.title.getString();
		String close = tr("talent.g2xmc.close");
		int closeW = this.font.width(close);
		graphics.text(this.font, fit(title, pw - closeW - 28), px + 10, py + 5, COLOR_TEXT, true);
		graphics.text(this.font, close, px + pw - 8 - closeW, py + 5, COLOR_TEXT_DIM, true);

		int tabsY = tabBarY();
		Tab[] visible = tabs();
		for (int i = 0; i < visible.length; i++) {
			int left = tabLeft(i);
			int right = tabRight(i);
			Tab entry = visible[i];
			boolean selected = entry == tab;
			boolean hovered = mouseX >= left && mouseX < right && mouseY >= tabsY && mouseY < tabsY + 15;
			graphics.fill(left, tabsY, right, tabsY + 15, selected ? COLOR_AMBER : COLOR_GRID);
			if (selected) {
				graphics.fill(left, tabsY + 13, right, tabsY + 15, COLOR_AMBER);
			} else if (hovered) {
				graphics.fill(left, tabsY + 14, right, tabsY + 15, COLOR_TEXT_DIM);
			}
			String label = fit(tr(TAB_KEYS[entry.ordinal()]), Math.max(0, right - left - 4));
			graphics.text(this.font, label, left + (right - left - this.font.width(label)) / 2,
					tabsY + 4, selected ? StationArt.BLACK : COLOR_TEXT_DIM, false);
		}

		int infoY = py + 36;
		String left = infoLeft();
		String blocked = blockedReason();
		if (blocked == null) {
			graphics.text(this.font, fit(left, pw - 16), px + 8, infoY, COLOR_TEXT_DIM, false);
		} else {
			String leftFit = fit(left, Math.max(60, pw / 2 - 8));
			graphics.text(this.font, leftFit, px + 8, infoY, COLOR_TEXT_DIM, false);
			String rightFit = fit(blocked, Math.max(0, pw - 16 - this.font.width(leftFit) - 6));
			if (!rightFit.isEmpty()) {
				graphics.text(this.font, rightFit, px + pw - 8 - this.font.width(rightFit),
						infoY, COLOR_RED, false);
			}
		}
		graphics.fill(px + 4, py + 46, px + pw - 4, py + 47, COLOR_RAIL);
	}

	private String infoLeft() {
		return switch (tab) {
			case TALENTS -> tr("talent.g2xmc.footer", points);
			case CHARACTER -> tr("growth.g2xmc.character.current", GrowthUi.characterName(ClientProfile.active()));
			case STATS -> tr("growth.g2xmc.points.stat", ClientProfile.statePoints());
			case SKILLS -> tr("growth.g2xmc.skill.readonly");
		};
	}

	@Override
	public String blockedReason() {
		if (this.minecraft == null || this.minecraft.player == null) {
			return tr("growth.g2xmc.reason.unavailable");
		}
		if (ClientCombat.isActive()) {
			return tr("growth.g2xmc.reason.combat");
		}
		var player = this.minecraft.player;
		if (!player.isAlive() || player.isSpectator()) {
			return tr("growth.g2xmc.reason.unavailable");
		}
		var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null && speed.hasModifier(dev.g2xmc.combat.Downed.SLOW_ID)) {
			return tr("growth.g2xmc.reason.downed");
		}
		return null;
	}

	@Override
	public void sendGrowth(String action, String target) {
		ClientPlayNetworking.send(new GrowthActionPayload(action, target,
				ClientProfile.active(), ClientProfile.version()));
	}

	@Override
	public void requestSwitch(String targetId) {
		if (targetId == null || targetId.equals(ClientProfile.active()) || !Characters.exists(targetId)) {
			return;
		}
		confirmTarget = targetId;
	}

	private ModalLayout modalLayout() {
		int pw = panelW();
		int ph = panelH();
		int w = Math.max(140, Math.min(pw - 16, 260));
		int innerW = w - 12;
		List<String> body = new ArrayList<>();
		body.addAll(GrowthUi.wrap(this.font, tr("growth.g2xmc.confirm.line1"), innerW, 4));
		body.addAll(GrowthUi.wrap(this.font, tr("growth.g2xmc.confirm.line2"), innerW, 5));
		body.addAll(GrowthUi.wrap(this.font, tr("growth.g2xmc.confirm.line3"), innerW, 5));
		String reason = blockedReason();
		List<String> blockedLines = new ArrayList<>();
		if (reason != null) {
			blockedLines.addAll(GrowthUi.wrap(this.font, reason, innerW, 3));
		}
		int bodyStart = 29;
		int linesH = (body.size() + blockedLines.size()) * GrowthUi.LINE_HEIGHT;
		int buttonsY = bodyStart + linesH + 5;
		int h = buttonsY + 16 + 6;
		int x = panelX() + (pw - w) / 2;
		int y = panelY() + Math.max(4, (ph - h) / 2);
		int bw = Math.max(40, Math.min(78, (w - 18) / 2));
		int bh = 16;
		int cancelX = x + w - 6 - bw * 2 - 6;
		int okX = x + w - 6 - bw;
		int buttonY = y + buttonsY;
		return new ModalLayout(x, y, w, h, body, blockedLines,
				okX, buttonY, bw, bh, cancelX, buttonY, bw, bh, reason != null);
	}

	private void renderConfirm(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		if (confirmTarget == null) {
			return;
		}
		ModalLayout modal = modalLayout();
		graphics.fill(0, 0, this.width, this.height, 0x8E060B10);
		graphics.fill(modal.x(), modal.y(), modal.x() + modal.w(), modal.y() + modal.h(), COLOR_PANEL);
		graphics.fill(modal.x(), modal.y(), modal.x() + modal.w(), modal.y() + 1, COLOR_AMBER);
		graphics.fill(modal.x(), modal.y() + modal.h() - 1, modal.x() + modal.w(), modal.y() + modal.h(), COLOR_RAIL);
		graphics.fill(modal.x(), modal.y(), modal.x() + 1, modal.y() + modal.h(), COLOR_RAIL);
		graphics.fill(modal.x() + modal.w() - 1, modal.y(), modal.x() + modal.w(), modal.y() + modal.h(), COLOR_RAIL);

		graphics.text(this.font, fit(tr("growth.g2xmc.confirm.title"), modal.w() - 12),
				modal.x() + 6, modal.y() + 6, COLOR_TEXT, true);
		String targetLine = tr("growth.g2xmc.confirm.target", GrowthUi.characterName(confirmTarget));
		graphics.text(this.font, fit(targetLine, modal.w() - 12),
				modal.x() + 6, modal.y() + 17, COLOR_AMBER, false);
		int y = modal.y() + 29;
		for (String line : modal.lines()) {
			graphics.text(this.font, line, modal.x() + 6, y, COLOR_TEXT_DIM, false);
			y += GrowthUi.LINE_HEIGHT;
		}
		for (String line : modal.blockedLines()) {
			graphics.text(this.font, line, modal.x() + 6, y, COLOR_RED, false);
			y += GrowthUi.LINE_HEIGHT;
		}

		boolean hoverOk = inside(modal.okX(), modal.okY(), modal.okW(), modal.okH(), mouseX, mouseY);
		GrowthUi.button(graphics, this.font, tr("growth.g2xmc.confirm.ok"),
				modal.okX(), modal.okY(), modal.okW(), modal.okH(), 0, this.height,
				!modal.blocked(), hoverOk);

		boolean hoverCancel = inside(modal.cancelX(), modal.cancelY(), modal.cancelW(), modal.cancelH(),
				mouseX, mouseY);
		graphics.fill(modal.cancelX(), modal.cancelY(),
				modal.cancelX() + modal.cancelW(), modal.cancelY() + modal.cancelH(),
				hoverCancel ? COLOR_TEXT : COLOR_RAIL);
		graphics.fill(modal.cancelX() + 1, modal.cancelY() + 1,
				modal.cancelX() + modal.cancelW() - 1, modal.cancelY() + modal.cancelH() - 1, COLOR_GRID);
		String cancel = fit(tr("growth.g2xmc.confirm.cancel"), modal.cancelW() - 4);
		graphics.text(this.font, cancel,
				modal.cancelX() + (modal.cancelW() - this.font.width(cancel)) / 2,
				modal.cancelY() + 4, COLOR_TEXT, false);
	}

	private void handleConfirmClick(double mx, double my) {
		if (confirmTarget == null) {
			return;
		}
		ModalLayout modal = modalLayout();
		if (inside(modal.okX(), modal.okY(), modal.okW(), modal.okH(), mx, my)) {
			if (!modal.blocked()) {
				String target = confirmTarget;
				confirmTarget = null;
				sendGrowth("character", target);
			}
			return;
		}
		if (inside(modal.cancelX(), modal.cancelY(), modal.cancelW(), modal.cancelH(), mx, my)
				|| !inside(modal.x(), modal.y(), modal.w(), modal.h(), mx, my)) {
			confirmTarget = null;
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() != 0) {
			return super.mouseClicked(event, doubleClick);
		}
		if (!fits()) {
			return true;
		}
		if (confirmTarget != null) {
			handleConfirmClick(event.x(), event.y());
			return true;
		}
		int tabIndex = tabAt(event.x(), event.y());
		if (tabIndex >= 0) {
			Tab selected = tabs()[tabIndex];
			if (selected != tab) {
				tab = selected;
				characterTab.clearHits();
				statTab.clearHits();
			}
			return true;
		}
		if (!inside(contentX(), contentY(), contentW(), contentH(), event.x(), event.y())) {
			return true;
		}
		switch (tab) {
			case CHARACTER -> characterTab.click(event.x(), event.y(), this,
					contentX(), contentY(), contentW(), contentH());
			case STATS -> statTab.click(event.x(), event.y(), this,
					contentX(), contentY(), contentW(), contentH());
			case SKILLS -> { }
			case TALENTS -> clickTalent(event.x(), event.y());
		}
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double dx, double dy) {
		if (confirmTarget != null || !fits() || dy == 0) {
			return true;
		}
		if (!inside(contentX(), contentY(), contentW(), contentH(), x, y)) {
			return true;
		}
		switch (tab) {
			case CHARACTER -> characterTab.scroll(dy, contentH());
			case STATS -> statTab.scroll(dy, contentH());
			case SKILLS -> skillTab.scroll(dy, contentH());
			case TALENTS -> { }
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
			if (confirmTarget != null) {
				confirmTarget = null;
				return true;
			}
			onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	private void layoutTalent(int cx, int cy, int cw, int ch) {
		boxes.clear();
		int headerH = 14;
		int available = Math.max(1, ch - headerH);
		rowHeight = Math.min(25, Math.max(1, available / TalentRules.LAYERS));
		int boardWidth = Math.min(cw, TIER_WIDTH + CATEGORIES.length * 126);
		columnWidth = Math.max(1, (boardWidth - TIER_WIDTH) / CATEGORIES.length);
		int usedWidth = TIER_WIDTH + columnWidth * CATEGORIES.length;
		boardLeft = cx + Math.max(0, (cw - usedWidth) / 2);
		headerTop = cy;
		rowsTop = cy + headerH;
		int nodeSize = Math.max(1, Math.min(22, Math.min(rowHeight - 2, (columnWidth - 12) / 3)));
		int gap = Math.min(13, Math.max(1, (columnWidth - 3 * nodeSize - 4) / 2));
		int rowWidth = 3 * nodeSize + 2 * gap;
		for (int c = 0; c < CATEGORIES.length; c++) {
			int columnX = columnLeft(c);
			List<TalentDefinition> nodes = columns.computeIfAbsent(CATEGORIES[c], TalentScreen::nodesOf);
			categoryHasAuto[c] = false;
			for (TalentDefinition def : nodes) {
				if (TalentRules.isAutoLayer(def.layer())) {
					categoryHasAuto[c] = true;
				}
				int row = def.layer() - 1;
				int col = indexWithinLayer(nodes, def);
				int x = columnX + (columnWidth - rowWidth) / 2 + col * (nodeSize + gap);
				int y = rowsTop + row * rowHeight + (rowHeight - nodeSize) / 2;
				boxes.add(new HitBox(def.id(), x, y, nodeSize, nodeSize));
			}
		}
	}

	private void renderTalent(GuiGraphicsExtractor graphics, int cx, int cy, int cw, int ch,
			int mouseX, int mouseY) {
		layoutTalent(cx, cy, cw, ch);
		int right = columnLeft(CATEGORIES.length);
		int bottom = rowsTop + TalentRules.LAYERS * rowHeight;

		for (int c = 0; c < CATEGORIES.length; c++) {
			int x = columnLeft(c);
			int color = switch (c) { case 0 -> 0xFFD59CEA; case 1 -> 0xFFE98664; case 2 -> 0xFF8ACCEC; default -> COLOR_AMBER; };
			graphics.fill(x + 2, headerTop + 1, x + columnWidth - 2, headerTop + 13, COLOR_GRID);
			graphics.fill(x + 2, headerTop + 1, x + columnWidth - 2, headerTop + 3, color);
			int inset = 5;
			if (columnWidth >= 47) {
				drawCategoryMark(graphics, c, x + inset, headerTop + 4, color);
				inset += 8;
			}
			int spent = spentIn(CATEGORIES[c]);
			int remaining = Math.max(0, TalentRules.LAYER_11_POINTS - spent);
			String caption = tr(CATEGORY_LABELS[c]) + " " + (c == 0 ? Integer.toString(spent)
					: remaining == 0 ? "★" : (columnWidth >= 84 ? "专精差 " : "-") + remaining);
			graphics.text(this.font, fit(caption, Math.max(0, columnWidth - inset - 4)),
					x + inset, headerTop + 4, COLOR_TEXT, false);
		}

		for (int row = 0; row < TalentRules.LAYERS; row++) {
			int y = rowsTop + row * rowHeight;
			if (row % 2 == 0) {
				graphics.fill(boardLeft + TIER_WIDTH, y, right, y + rowHeight, COLOR_GRID);
			}
			if (row == TalentRules.LAYERS - 1) {
				for (int c = 0; c < CATEGORIES.length; c++) {
					if (!categoryHasAuto[c]) {
						continue;
					}
					int start = columnLeft(c) + 2;
					int end = columnLeft(c) + columnWidth - 2;
					for (int x = start; x + 2 < end; x += 5) {
						graphics.fill(x, y, x + 2, y + 1, COLOR_HATCH);
					}
				}
			}
			if (rowHeight >= 9) {
				String tier = TIERS[row];
				if (row < TalentRules.LAYERS - 1) {
					int paid = allocation.row(row + 1);
					tier = (row == 2 || row == 5 || row == 8)
							? allocation.through(row + 1) + "/" + ((row + 1) * 10) : tier + " " + paid;
					graphics.fill(boardLeft, y + rowHeight - 1, boardLeft + (TIER_WIDTH - 2) * paid / 10,
							y + rowHeight, COLOR_AMBER);
				}
				int x = boardLeft + (TIER_WIDTH - this.font.width(tier)) / 2;
				graphics.text(this.font, tier, x, y + (rowHeight - 8) / 2,
						row == TalentRules.LAYERS - 1 ? COLOR_AMBER : COLOR_TEXT_DIM, false);
			}
		}
		for (int c = 0; c < CATEGORIES.length; c++) {
			int x = columnLeft(c);
			graphics.fill(x, rowsTop, x + 1, bottom, COLOR_RAIL);
		}

		HitBox hovered = null;
		for (HitBox box : boxes) {
			TalentDefinition def = GameplayData.talent(box.talentId());
			if (def == null) {
				continue;
			}
			boolean focused = box.contains(mouseX, mouseY);
			renderNode(graphics, box, def, focused);
			if (focused) {
				hovered = box;
			}
		}
		if (hovered != null) {
			TalentDefinition def = GameplayData.talent(hovered.talentId());
			if (def != null) {
				renderTooltip(graphics, def, hovered);
			}
		}
	}

	private void clickTalent(double mx, double my) {
		if (blockedReason() != null) {
			return;
		}
		layoutTalent(contentX(), contentY(), contentW(), contentH());
		for (HitBox box : boxes) {
			if (!box.contains(mx, my)) {
				continue;
			}
			TalentDefinition def = GameplayData.talent(box.talentId());
			if (def == null) {
				return;
			}
			ClientPlayNetworking.send(new TalentSpendPayload(def.id()));
			return;
		}
	}

	private int columnLeft(int category) {
		return boardLeft + TIER_WIDTH + category * columnWidth;
	}

	private static List<TalentDefinition> nodesOf(String category) {
		List<TalentDefinition> out = new ArrayList<>();
		for (TalentDefinition def : GameplayData.talents().values()) {
			if (def.category().equals(category)) {
				out.add(def);
			}
		}
		out.sort(Comparator.comparingInt(TalentDefinition::number));
		return out;
	}

	private static int indexWithinLayer(List<TalentDefinition> nodes, TalentDefinition target) {
		int index = 0;
		for (TalentDefinition def : nodes) {
			if (def.layer() != target.layer()) {
				continue;
			}
			if (def.id().equals(target.id())) {
				return index;
			}
			index++;
		}
		return 0;
	}

	private int spentIn(String category) {
		int total = 0;
		for (Map.Entry<String, Integer> entry : levels.entrySet()) {
			TalentDefinition def = GameplayData.talent(entry.getKey());
			if (def == null || !def.category().equals(category)) {
				continue;
			}
			if (def.layer() >= TalentRules.LAYERS) {
				continue;
			}
			Integer level = entry.getValue();
			total += level == null ? 0 : level;
		}
		return total;
	}

	private int levelOf(String talentId) {
		Integer level = levels.get(talentId);
		return level == null ? 0 : level;
	}

	private TalentRules.Refusal refusalOf(TalentDefinition def) {
		TalentDefinition.Prerequisite prereq = def.prerequisite();
		boolean prerequisiteMet = prereq == null
				|| TalentRules.prerequisiteMet(prereq.talentId(), prereq.level(), this::levelOf);
		return allocation.refusal(def, levelOf(def.id()), points,
				spentIn(def.category()), prerequisiteMet);
	}

	private void renderNode(GuiGraphicsExtractor graphics, HitBox box, TalentDefinition def, boolean focused) {
		int level = levelOf(def.id());
		boolean automatic = TalentRules.isAutoLayer(def.layer());
		boolean canSpend = refusalOf(def) == TalentRules.Refusal.ALLOWED;
		boolean maxed = level >= def.maxLevel();
		int ink = automatic ? COLOR_AUTO : maxed ? COLOR_MAXED : canSpend ? COLOR_AMBER : COLOR_TEXT_DIM;
		int x = box.x();
		int y = box.y();
		int right = x + box.w();
		int bottom = y + box.h();
		graphics.fill(x, y, right, bottom, focused ? COLOR_RAIL : COLOR_NODE_LOCKED);
		graphics.fill(x + 1, y, right - 1, y + 1, focused ? COLOR_TEXT : ink);
		if (box.w() < 8) {
			return;
		}
		if (def.number() > 0 && def.number() <= symbols.length) {
			float scale = (box.w() - 4) / 16f;
			graphics.pose().pushMatrix();
			graphics.pose().translate(x + 2f, y + 1f);
			graphics.pose().scale(scale, scale);
			graphics.item(symbols[def.number() - 1], 0, 0);
			graphics.pose().popMatrix();
			if (level == 0 && !canSpend && !focused) graphics.fill(x, y, right, bottom, 0x9A080912);
		}
		int count = def.maxLevel();
		int pipWidth = Math.max(1, (box.w() - count - 1) / Math.max(1, count));
		for (int i = 0, px = x + 1; i < count && px + pipWidth < right; i++, px += pipWidth + 1) {
			graphics.fill(px, bottom - 2, px + pipWidth, bottom - 1, i < level ? ink : COLOR_RAIL);
		}
	}

	private static void drawCategoryMark(GuiGraphicsExtractor graphics, int category, int x, int y, int color) {
		for (int row = 0; row < 5; row++) {
			int bits = CATEGORY_MARKS[category][row];
			for (int col = 0; col < 5; col++) {
				if ((bits & (1 << (4 - col))) != 0) {
					graphics.fill(x + col, y + row, x + col + 1, y + row + 1, color);
				}
			}
		}
	}

	private void renderTooltip(GuiGraphicsExtractor graphics, TalentDefinition def, HitBox source) {
		int level = levelOf(def.id());
		TalentRules.Refusal refusal = refusalOf(def);
		boolean automatic = TalentRules.isAutoLayer(def.layer());
		boolean maxed = level >= def.maxLevel();
		List<String> lines = new ArrayList<>();
		lines.add(def.name() + "  " + level + "/" + def.maxLevel());
		String status;
		if (automatic) {
			status = tr(maxed ? "talent.g2xmc.status.auto_granted" : "talent.g2xmc.status.auto_pending");
		} else {
			status = switch (refusal) {
				case ALLOWED -> tr("talent.g2xmc.status.available");
				case MAXED -> tr("talent.g2xmc.status.maxed");
				case AUTO_NODE -> tr("talent.g2xmc.status.auto");
				case NO_POINTS -> tr("talent.g2xmc.status.no_points");
				case LAYER_LOCKED -> tr("talent.g2xmc.status.layer_locked");
				case ROW_LIMIT -> tr("talent.g2xmc.status.row_limit");
				case PREREQUISITE -> tr("talent.g2xmc.status.prerequisite");
			};
		}
		lines.add(tr("talent.g2xmc.tier", def.layer(), status));
		if (TalentRules.isSingleLevel(def.maxLevel())) {
			lines.add(tr("talent.g2xmc.single_level"));
		}
		if (automatic) {
			lines.add(tr("talent.g2xmc.auto_rule", TalentRules.LAYER_11_POINTS));
		}
		if (def.prerequisite() != null) {
			TalentDefinition prereq = GameplayData.talent(def.prerequisite().talentId());
			lines.add(tr("talent.g2xmc.prerequisite",
					prereq == null ? def.prerequisite().talentId() : prereq.name(),
					def.prerequisite().level()));
		}
		if (!automatic) {
			int paid = 0;
			for (TalentDefinition node : columns.get(def.category())) {
				if (node.layer() == def.layer()) paid += levels.getOrDefault(node.id(), 0);
			}
			lines.add("本层 " + allocation.row(def.layer()) + "/10    本系 " + paid
					+ ("special".equals(def.category()) ? "/1" : "/6"));
			if (!"special".equals(def.category())) {
				lines.add("专精还需 " + Math.max(0, TalentRules.LAYER_11_POINTS - spentIn(def.category())) + " 点");
			}
		}
		if (def.description() != null && !def.description().isBlank()) {
			String text = def.description().split("\\*", 2)[0].replace("\r", "").strip();
			for (String line : text.split("\n")) if (!line.isBlank()) lines.add(line);
		}

		int w = Math.min(Math.min(260, this.width - 12), Math.max(126,
				lines.stream().mapToInt(this.font::width).max().orElse(0) + 12));
		if (w < 20) {
			return;
		}
		List<String> wrapped = new ArrayList<>();
		for (String line : lines) {
			wrapLine(wrapped, line, w - 12);
		}
		int visible = Math.min(wrapped.size(), Math.max(1, (this.height - 22) / LINE_HEIGHT));
		int h = 12 + LINE_HEIGHT * visible;
		int y = Math.max(5, Math.min(source.y(), this.height - h - 5));
		int x;
		if (source.x() + source.w() + w + 12 <= this.width) {
			x = source.x() + source.w() + 6;
		} else if (source.x() - w >= 12) {
			x = source.x() - w - 6;
		} else {
			x = (this.width - w) / 2;
			int below = source.y() + source.h() + 5;
			y = below + h <= this.height - 5 ? below : Math.max(5, source.y() - h - 5);
		}

		graphics.fill(x + 2, y, x + w - 2, y + h, COLOR_PANEL);
		graphics.fill(x, y + 2, x + w, y + h - 2, COLOR_PANEL);
		int tipAccent = automatic ? COLOR_AUTO : maxed ? COLOR_MAXED
				: refusal == TalentRules.Refusal.PREREQUISITE ? COLOR_RED : COLOR_AMBER;
		graphics.fill(x + 2, y, x + w - 2, y + 1, tipAccent);
		graphics.fill(x + 2, y + h - 1, x + w - 2, y + h, COLOR_RAIL);
		for (int i = 0; i < visible; i++) {
			String text = i == visible - 1 && visible < wrapped.size() ? "…" : wrapped.get(i);
			graphics.text(this.font, text, x + 6, y + 6 + i * LINE_HEIGHT,
					i == 0 ? COLOR_TEXT : COLOR_TEXT_DIM, false);
		}
	}

	private void wrapLine(List<String> out, String text, int width) {
		int start = 0;
		int end = 0;
		while (end < text.length()) {
			int next = text.offsetByCodePoints(end, 1);
			if (end > start && this.font.width(text.substring(start, next)) > width) {
				out.add(text.substring(start, end).strip());
				start = end;
			}
			end = next;
		}
		out.add(text.substring(start).strip());
	}

	private String fit(String text, int maxWidth) {
		return GrowthUi.fit(this.font, text, maxWidth);
	}

	private static String tr(String key, Object... args) {
		return GrowthUi.tr(key, args);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		if (this.minecraft != null) {
			this.minecraft.gui.setScreen(null);
		}
	}

	public static void open() {
		var minecraft = net.minecraft.client.Minecraft.getInstance();
		TalentScreen screen = new TalentScreen();
		screen.apply(ClientTalent.snapshot());
		minecraft.gui.setScreen(screen);
		G2xmc.LOGGER.debug("opened character growth screen");
	}
}
