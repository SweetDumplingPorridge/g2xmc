package dev.g2xmc.client.screen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.g2xmc.G2xmc;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.TalentDefinition;
import dev.g2xmc.net.TalentSpendPayload;
import dev.g2xmc.net.TalentSyncPayload;
import dev.g2xmc.talent.TalentRules;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Talent tree screen.
 *
 * <p>Purpose-built layout instead of a container menu: the tree is pure display
 * plus "click to ask the server to spend a point", so it needs no slots and no
 * inventory sync. Clicking never mutates state locally — it sends
 * {@link TalentSpendPayload} and the server answers with a fresh
 * {@link TalentSyncPayload}, which is the only thing that changes the drawing.
 *
 * <p>26.2 draws through {@link GuiGraphicsExtractor}; all text and fills go
 * through it, so no direct GL is used.
 */
public final class TalentScreen extends Screen {
	private static final String[] CATEGORIES = { "special", "battle", "survival", "support" };
	private static final String[] CATEGORY_LABELS = {
			"talent.g2xmc.category.special",
			"talent.g2xmc.category.battle",
			"talent.g2xmc.category.survival",
			"talent.g2xmc.category.support"
	};

	// Same palette as the combat HUD. Shapes and level pips also distinguish state.
	private static final int COLOR_BG = 0xE00B1119;
	private static final int COLOR_PANEL = 0xFF111822;
	private static final int COLOR_RAIL = 0xFF33414E;
	private static final int COLOR_GRID = 0xFF202B36;
	private static final int COLOR_NODE_LOCKED = 0xFF19222C;
	private static final int COLOR_TEXT = 0xFFE8E4D1;
	private static final int COLOR_TEXT_DIM = 0xFFACB7BC;
	private static final int COLOR_AMBER = 0xFFD6AF57;
	private static final int COLOR_CYAN = 0xFF76B6B4;
	private static final int COLOR_AUTO = COLOR_AMBER;
	private static final int COLOR_MAXED = COLOR_CYAN;
	private static final int COLOR_RED = 0xFFC86566;
	private static final int COLOR_HATCH = 0xFF725D35;
	private static final int BOARD_TOP = 29;
	private static final int ROW_TOP = 51;
	private static final int TIER_WIDTH = 23;
	private static final int LINE_HEIGHT = 11;
	private static final int[][] CATEGORY_MARKS = {
			{ 0b00100, 0b01010, 0b10101, 0b01010, 0b00100 }, // special: lens
			{ 0b00100, 0b01010, 0b10001, 0b00100, 0b01010 }, // combat: twin chevron
			{ 0b01010, 0b11111, 0b11111, 0b01110, 0b00100 }, // survival: heart
			{ 0b00100, 0b00100, 0b11111, 0b00100, 0b00100 }  // support: cross
	};
	private static final String[] TIERS = { "I", "II", "III", "IV", "V", "VI", "VII",
			"VIII", "IX", "X", "XI" };

	private int boardLeft;
	private int columnWidth;
	private int rowHeight;

	/** level per talent id, mirror of the server snapshot. */
	private final Map<String, Integer> levels = new HashMap<>();
	private int points;

	/** Layout computed in {@link #init()} so clicks and drawing agree. */
	private final List<HitBox> boxes = new ArrayList<>();
	private final boolean[] categoryHasAuto = new boolean[CATEGORIES.length];

	private record HitBox(String talentId, int x, int y, int w, int h) {
		boolean contains(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	public TalentScreen() {
		super(Component.translatable("talent.g2xmc.title"));
	}

	/** Applies a server snapshot; called on the client thread by the packet handler. */
	public void apply(TalentSyncPayload payload) {
		points = payload.points();
		levels.clear();
		for (TalentSyncPayload.Entry entry : payload.levels()) {
			levels.put(entry.id(), entry.level());
		}
	}

	@Override
	protected void init() {
		boxes.clear();
		columnWidth = Math.min(86, Math.max(1, (this.width - 24 - TIER_WIDTH) / CATEGORIES.length));
		rowHeight = Math.min(21, Math.max(1, (this.height - ROW_TOP - 21) / TalentRules.LAYERS));
		int boardWidth = TIER_WIDTH + columnWidth * CATEGORIES.length;
		boardLeft = (this.width - boardWidth) / 2;
		int nodeSize = Math.max(1, Math.min(17, Math.min(rowHeight - 2, (columnWidth - 12) / 3)));
		int gap = Math.min(6, Math.max(1, (columnWidth - 3 * nodeSize - 4) / 2));
		int rowWidth = 3 * nodeSize + 2 * gap;
		for (int c = 0; c < CATEGORIES.length; c++) {
			int columnX = columnLeft(c);
			List<TalentDefinition> nodes = nodesOf(CATEGORIES[c]);
			categoryHasAuto[c] = false;
			for (TalentDefinition def : nodes) {
				if (TalentRules.isAutoLayer(def.layer())) {
					categoryHasAuto[c] = true;
				}
				int row = def.layer() - 1;
				int col = indexWithinLayer(nodes, def);
				int x = columnX + (columnWidth - rowWidth) / 2 + col * (nodeSize + gap);
				int y = ROW_TOP + row * rowHeight + (rowHeight - nodeSize) / 2;
				boxes.add(new HitBox(def.id(), x, y, nodeSize, nodeSize));
			}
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

	/** Points actually spent in one category, from the synced snapshot. */
	private int spentIn(String category) {
		int total = 0;
		for (Map.Entry<String, Integer> entry : levels.entrySet()) {
			TalentDefinition def = GameplayData.talent(entry.getKey());
			if (def == null || !def.category().equals(category)) {
				continue;
			}
			// Layer-11 nodes are granted at 51 points, not paid for; counting them
			// here would show 52 and disagree with the server's threshold maths.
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

	/**
	 * The server's own decision, evaluated against the last snapshot.
	 *
	 * <p>Resolving the prerequisite here too is what keeps the colour and the
	 * click result consistent: a node behind an unmet prerequisite used to be
	 * painted as available and then refused by the server.
	 */
	private TalentRules.Refusal refusalOf(TalentDefinition def) {
		TalentDefinition.Prerequisite prereq = def.prerequisite();
		boolean prerequisiteMet = prereq == null
				|| TalentRules.prerequisiteMet(prereq.talentId(), prereq.level(), this::levelOf);
		return TalentRules.refusal(def.layer(), def.maxLevel(), levelOf(def.id()), points,
				spentIn(def.category()), prerequisiteMet);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		graphics.fill(0, 0, this.width, this.height, COLOR_BG);
		renderBoard(graphics);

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

	private void renderBoard(GuiGraphicsExtractor graphics) {
		int right = columnLeft(CATEGORIES.length);
		int bottom = ROW_TOP + TalentRules.LAYERS * rowHeight;
		graphics.fill(boardLeft + 3, BOARD_TOP, right - 3, bottom, COLOR_PANEL);
		graphics.fill(boardLeft, BOARD_TOP + 3, right, bottom - 3, COLOR_PANEL);
		graphics.fill(boardLeft + 5, BOARD_TOP, right - 5, BOARD_TOP + 1, COLOR_RAIL);
		graphics.fill(boardLeft + 5, bottom - 1, right - 5, bottom, COLOR_RAIL);
		graphics.fill(boardLeft, BOARD_TOP + 6, boardLeft + 1, bottom - 6, COLOR_RAIL);
		graphics.fill(right - 1, BOARD_TOP + 6, right, bottom - 6, COLOR_RAIL);
		graphics.fill(boardLeft + 4, 12, boardLeft + 6, 22, COLOR_AMBER);
		graphics.text(this.font, fit(tr("talent.g2xmc.grid_title"), right - boardLeft - 82),
				boardLeft + 10, 13, COLOR_TEXT, true);
		String close = tr("talent.g2xmc.close");
		graphics.text(this.font, close, right - this.font.width(close) - 4, 13, COLOR_TEXT_DIM, true);
		graphics.text(this.font, tr("talent.g2xmc.layer"), boardLeft + 6, 35, COLOR_TEXT_DIM, false);

		for (int c = 0; c < CATEGORIES.length; c++) {
			int x = columnLeft(c);
			int color = c % 2 == 0 ? COLOR_AMBER : COLOR_CYAN;
			graphics.fill(x + 2, 33, x + columnWidth - 2, 48, COLOR_GRID);
			graphics.fill(x + 2, 33, x + columnWidth - 2, 34, color);
			int inset = 5;
			if (columnWidth >= 47) {
				drawCategoryMark(graphics, c, x + inset, 38, color);
				inset += 8;
			}
			String caption = tr(CATEGORY_LABELS[c]) + " " + spentIn(CATEGORIES[c]);
			graphics.text(this.font, fit(caption, columnWidth - inset - 4), x + inset, 37, COLOR_TEXT, false);
		}

		for (int row = 0; row < TalentRules.LAYERS; row++) {
			int y = ROW_TOP + row * rowHeight;
			if (row % 2 == 0) {
				graphics.fill(boardLeft + 1, y, right - 1, y + rowHeight, COLOR_GRID);
			}
			if (row == TalentRules.LAYERS - 1) {
				// Only categories with a decoded layer-11 node get the automatic-tier hatch.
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
				int x = boardLeft + (TIER_WIDTH - this.font.width(tier)) / 2;
				graphics.text(this.font, tier, x, y + (rowHeight - 8) / 2,
						row == TalentRules.LAYERS - 1 ? COLOR_AMBER : COLOR_TEXT_DIM, false);
			}
		}
		for (int c = 0; c < CATEGORIES.length; c++) {
			int x = columnLeft(c);
			graphics.fill(x, ROW_TOP, x + 1, bottom, COLOR_RAIL);
		}
		String footer = tr("talent.g2xmc.footer", points);
		graphics.text(this.font, fit(footer, right - boardLeft - 8),
				boardLeft + 4, bottom + 5, COLOR_TEXT_DIM, true);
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
		// Small original pixel glyphs: plus, dash, stepped diamond, or check.
		int cx = x + box.w() / 2;
		int cy = y + (box.h() - 2) / 2;
		if (automatic) {
			graphics.fill(cx, cy - 2, cx + 1, cy - 1, ink);
			graphics.fill(cx - 1, cy - 1, cx + 2, cy + 1, ink);
			graphics.fill(cx, cy + 1, cx + 1, cy + 2, ink);
		} else if (maxed) {
			graphics.fill(cx - 2, cy, cx - 1, cy + 2, ink);
			graphics.fill(cx - 1, cy + 1, cx, cy + 2, ink);
			graphics.fill(cx, cy, cx + 1, cy + 1, ink);
			graphics.fill(cx + 1, cy - 2, cx + 2, cy, ink);
		} else {
			graphics.fill(cx - 2, cy, cx + 3, cy + 1, ink);
			if (canSpend) {
				graphics.fill(cx, cy - 2, cx + 1, cy + 3, ink);
			}
		}
		int count = def.maxLevel();
		int pipWidth = Math.max(1, (box.w() - count - 1) / Math.max(1, count));
		for (int i = 0, px = x + 1; i < count && px + pipWidth < right; i++, px += pipWidth + 1) {
			graphics.fill(px, bottom - 2, px + pipWidth, bottom - 1, i < level ? ink : COLOR_RAIL);
		}
	}

	private String fit(String text, int maxWidth) {
		if (maxWidth <= this.font.width("…")) {
			return "";
		}
		if (this.font.width(text) <= maxWidth) {
			return text;
		}
		int end = text.length();
		while (end > 0 && this.font.width(text.substring(0, end) + "…") > maxWidth) {
			end = text.offsetByCodePoints(end, -1);
		}
		return text.substring(0, end) + "…";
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

		if (def.hasDecodedEffects()) {
			for (TalentDefinition.Effect effect : def.effects()) {
				double total = effect.atLevel(level);
				String sign = total >= 0 ? "+" : "";
				String perLevel = sign + (effect.isPercent()
						? String.format("%.1f%%", effect.perLevel() * 100)
						: String.format("%.2f", effect.perLevel()));
				String current = sign + (effect.isPercent()
						? String.format("%.1f%%", total * 100)
						: String.format("%.2f", total));
				lines.add(tr(effect.isPercent()
						? "talent.g2xmc.effect.percent"
						: "talent.g2xmc.effect.value",
						effect.stat(), perLevel, current));
			}
		}
		if (def.scriptDriven()) {
			lines.add(tr("talent.g2xmc.script_effect"));
		}
		if (!def.hasDecodedEffects() && !def.scriptDriven()) {
			lines.add(tr("talent.g2xmc.no_effect"));
		}
		if (def.description() != null && !def.description().isBlank()) {
			String first = def.description().split("\n")[0];
			if (first.length() > 42) {
				first = first.substring(0, 42) + "…";
			}
			lines.add(first);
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
			// No side has enough room. Prefer the side of the hovered row with more space.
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

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() != 0) {
			return super.mouseClicked(event, doubleClick);
		}
		for (HitBox box : boxes) {
			if (!box.contains(event.x(), event.y())) {
				continue;
			}
			TalentDefinition def = GameplayData.talent(box.talentId());
			if (def == null) {
				return true;
			}
			// The server decides whether this is legal; the click only asks.
			ClientPlayNetworking.send(new TalentSpendPayload(def.id()));
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	private static String tr(String key, Object... args) {
		return Component.translatable(key, args).getString();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		if (this.minecraft != null) {
			// 26.2 moved screen management onto Minecraft#gui.
			this.minecraft.gui.setScreen(null);
		}
	}

	public static void open() {
		var minecraft = net.minecraft.client.Minecraft.getInstance();
		TalentScreen screen = new TalentScreen();
		// Seed the screen from the last snapshot the client kept, so it is not
		// blank for one tick before the server answers.
		screen.apply(ClientTalent.snapshot());
		minecraft.gui.setScreen(screen);
		G2xmc.LOGGER.debug("opened talent screen");
	}
}
