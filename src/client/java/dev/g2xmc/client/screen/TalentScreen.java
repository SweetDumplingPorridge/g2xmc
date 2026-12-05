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
	private static final String[] CATEGORY_LABELS = { "特殊", "战斗", "生存", "辅助" };

	private static final int NODE_SIZE = 14;
	private static final int GAP_X = 4;
	private static final int GAP_Y = 4;

	private static final int COLUMN_WIDTH = 3 * NODE_SIZE + 2 * GAP_X + 12;
	private static final int LAYER_HEIGHT = NODE_SIZE + GAP_Y;

	private static final int COLOR_BG = 0xC0101014;
	private static final int COLOR_PANEL = 0xFF1B1B22;
	private static final int COLOR_NODE_LOCKED = 0xFF3A3A44;
	private static final int COLOR_NODE_AVAILABLE = 0xFF4C6B3C;
	private static final int COLOR_NODE_SPENT = 0xFF7C6A2A;
	private static final int COLOR_NODE_MAXED = 0xFF8A5AA8;
	private static final int COLOR_TEXT = 0xFFE8E8F0;
	private static final int COLOR_TEXT_DIM = 0xFF8C8C99;

	/** level per talent id, mirror of the server snapshot. */
	private final Map<String, Integer> levels = new HashMap<>();
	private int points;

	/** Layout computed in {@link #init()} so clicks and drawing agree. */
	private final List<HitBox> boxes = new ArrayList<>();

	private record HitBox(String talentId, int x, int y, int w, int h) {
		boolean contains(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	public TalentScreen() {
		super(Component.literal("天赋树"));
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
		int totalWidth = CATEGORIES.length * COLUMN_WIDTH - 12;
		int originX = (this.width - totalWidth) / 2;
		int originY = 44;

		for (int c = 0; c < CATEGORIES.length; c++) {
			int columnX = originX + c * COLUMN_WIDTH;
			List<TalentDefinition> nodes = nodesOf(CATEGORIES[c]);
			for (TalentDefinition def : nodes) {
				int row = def.layer() - 1;
				int col = indexWithinLayer(nodes, def);
				int x = columnX + col * (NODE_SIZE + GAP_X);
				int y = originY + row * LAYER_HEIGHT;
				boxes.add(new HitBox(def.id(), x, y, NODE_SIZE, NODE_SIZE));
			}
		}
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

		graphics.text(this.font, "天赋树", 12, 12, COLOR_TEXT, true);
		graphics.text(this.font, "技能点：" + points, 12, 26, COLOR_TEXT_DIM, true);
		graphics.text(this.font, "ESC 关闭", this.width - 12 - this.font.width("ESC 关闭"), 12,
				COLOR_TEXT_DIM, true);

		int originX = this.width / 2 - (CATEGORIES.length * COLUMN_WIDTH - 12) / 2;
		for (int c = 0; c < CATEGORIES.length; c++) {
			int columnX = originX + c * COLUMN_WIDTH;
			int spent = spentIn(CATEGORIES[c]);
			graphics.text(this.font, CATEGORY_LABELS[c] + " " + spent, columnX, 34, COLOR_TEXT, true);
		}

		TalentDefinition hovered = null;
		for (HitBox box : boxes) {
			TalentDefinition def = GameplayData.talent(box.talentId());
			if (def == null) {
				continue;
			}
			int level = levelOf(def.id());
			int spent = spentIn(def.category());
			boolean unlocked = TalentRules.layerUnlocked(def.layer(), spent);
			TalentRules.Refusal refusal = refusalOf(def);
			boolean canSpend = refusal == TalentRules.Refusal.ALLOWED;

			int color;
			if (level >= def.maxLevel()) {
				color = COLOR_NODE_MAXED;
			} else if (level > 0) {
				color = COLOR_NODE_SPENT;
			} else if (canSpend) {
				color = COLOR_NODE_AVAILABLE;
			} else {
				color = COLOR_NODE_LOCKED;
			}
			graphics.fill(box.x(), box.y(), box.x() + box.w(), box.y() + box.h(), color);
			// Level pips along the bottom edge: one filled notch per bought level.
			for (int i = 0; i < def.maxLevel(); i++) {
				int pipColor = i < level ? COLOR_TEXT : COLOR_NODE_LOCKED;
				int px = box.x() + 2 + i * 3;
				graphics.fill(px, box.y() + box.h() - 3, px + 2, box.y() + box.h() - 1, pipColor);
			}
			if (def.layer() >= TalentRules.LAYERS) {
				// Layer 11 is never bought; the label says so instead of implying a price.
				if (level <= 0) {
					graphics.text(this.font, "自", box.x() + 3, box.y() + 3, COLOR_TEXT_DIM, false);
				}
			} else if (!unlocked) {
				graphics.text(this.font, "锁", box.x() + 3, box.y() + 3, COLOR_TEXT_DIM, false);
			}
			if (box.contains(mouseX, mouseY)) {
				hovered = def;
			}
		}

		if (hovered != null) {
			renderTooltip(graphics, hovered);
		}
	}

	private void renderTooltip(GuiGraphicsExtractor graphics, TalentDefinition def) {
		int level = levelOf(def.id());
		List<String> lines = new ArrayList<>();
		lines.add(def.name() + "  " + level + "/" + def.maxLevel());
		lines.add("类别 " + def.category() + "  第 " + def.layer() + " 层");

		if (def.layer() >= TalentRules.LAYERS) {
			lines.add("本类别投入 " + TalentRules.LAYER_11_POINTS + " 点后自动获得，不消耗技能点");
		}

		if (def.prerequisite() != null) {
			TalentDefinition prereq = GameplayData.talent(def.prerequisite().talentId());
			lines.add("前置：" + (prereq == null ? def.prerequisite().talentId() : prereq.name())
					+ " Lv." + def.prerequisite().level());
		}

		if (def.hasDecodedEffects()) {
			for (TalentDefinition.Effect effect : def.effects()) {
				double total = effect.atLevel(level);
				String sign = total >= 0 ? "+" : "";
				if (effect.isPercent()) {
					lines.add(String.format("%s  %s%.1f%%/级  当前 %s%.1f%%",
							effect.stat(), sign, effect.perLevel() * 100, sign, total * 100));
				} else {
					lines.add(String.format("%s  %s%.2f/级  当前 %s%.2f",
							effect.stat(), sign, effect.perLevel(), sign, total));
				}
			}
		}
		if (def.scriptDriven()) {
			lines.add("另有脚本效果（原作蓝图，未解码）");
		}
		if (!def.hasDecodedEffects() && !def.scriptDriven()) {
			lines.add("无数值效果");
		}
		if (def.description() != null && !def.description().isBlank()) {
			String first = def.description().split("\n")[0];
			if (first.length() > 42) {
				first = first.substring(0, 42) + "…";
			}
			lines.add(first);
		}

		int w = 0;
		for (String line : lines) {
			w = Math.max(w, this.font.width(line));
		}
		int x = Math.min(this.width - w - 8, 20);
		int y = this.height - 14 * lines.size() - 8;
		graphics.fill(x - 4, y - 4, x + w + 4, y + 14 * lines.size(), COLOR_PANEL);
		for (int i = 0; i < lines.size(); i++) {
			graphics.text(this.font, lines.get(i), x, y + i * 14,
					i == 0 ? COLOR_TEXT : COLOR_TEXT_DIM, true);
		}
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
