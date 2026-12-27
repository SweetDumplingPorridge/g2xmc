package dev.g2xmc.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import dev.g2xmc.client.ClientProfile;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.StatDefinition;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Stat tab: six attributes with per-point gains and one-click allocation. */
final class GrowthStatTab {
	private static final int ROW_H = 50;
	private static final int GAP = 4;
	private static final int SCROLL_STEP = 24;

	private int scroll;
	private int maxScroll;
	private final List<StatHit> hits = new ArrayList<>();

	private record StatHit(String id, int x, int y, int w, int h, boolean enabled) {
		boolean contains(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	void reset() {
		scroll = 0;
		maxScroll = 0;
		hits.clear();
	}

	void clearHits() {
		hits.clear();
	}

	private static int contentHeight() {
		int count = GameplayData.stats().size();
		return count <= 0 ? 0 : count * ROW_H + (count - 1) * GAP;
	}

	void scroll(double dy, int viewHeight) {
		if (dy == 0) {
			return;
		}
		int content = contentHeight();
		maxScroll = Math.max(0, content - viewHeight);
		scroll = Math.max(0, Math.min(maxScroll, scroll - (int) Math.round(dy * SCROLL_STEP)));
		hits.clear();
	}

	void render(GuiGraphicsExtractor graphics, Font font, int x, int y, int width, int height,
			int mouseX, int mouseY, GrowthUi.Host host) {
		hits.clear();
		int cardW = Math.max(24, width - 8);
		int content = contentHeight();
		maxScroll = Math.max(0, content - height);
		scroll = Math.max(0, Math.min(maxScroll, scroll));
		int clipTop = y;
		int clipBottom = y + height;
		int cursor = y - scroll;
		int points = ClientProfile.statePoints();
		int cap = GameplayData.statCaps().perStat();
		Map<String, Integer> stats = ClientProfile.stats();
		var character = GameplayData.character(ClientProfile.active());
		var primary = character == null ? List.<String>of() : character.primaryStats();
		String blocked = host.blockedReason();

		for (StatDefinition definition : GameplayData.stats().values()) {
			int cardTop = cursor;
			cursor += ROW_H + GAP;
			if (cardTop + ROW_H <= clipTop || cardTop >= clipBottom) {
				continue;
			}
			int value = stats == null ? 0 : stats.getOrDefault(definition.id(), 0);
			boolean atCap = value >= cap;
			boolean enabled = blocked == null && points > 0 && !atCap;
			boolean hovered = mouseX >= x && mouseX < x + cardW
					&& mouseY >= cardTop && mouseY < cardTop + ROW_H;
			GrowthUi.fill(graphics, x, cardTop, x + cardW, cardTop + ROW_H, clipTop, clipBottom,
					hovered ? GrowthUi.COLOR_TEXT : GrowthUi.COLOR_RAIL);
			GrowthUi.fill(graphics, x + 1, cardTop + 1, x + cardW - 1, cardTop + ROW_H - 1,
					clipTop, clipBottom, GrowthUi.COLOR_INNER);

			int buttonX = x + cardW - 6 - 16;
			int buttonY = cardTop + 2;
			String valueText = String.valueOf(value);
			int valueX = buttonX - 6 - font.width(valueText);
			int nameMax = Math.max(0, valueX - 4 - (x + 6));
			int color = primary.contains(definition.id()) ? GrowthUi.COLOR_AMBER : GrowthUi.COLOR_TEXT;
			String name = GrowthUi.statName(definition);
			if (atCap) {
				name = name + " · " + GrowthUi.tr("growth.g2xmc.reason.cap");
			}
			GrowthUi.text(graphics, font, GrowthUi.fit(font, name, nameMax), x + 6, cardTop + 4,
					clipTop, clipBottom, color, false);
			GrowthUi.text(graphics, font, valueText, valueX, cardTop + 4, clipTop, clipBottom,
					atCap ? GrowthUi.COLOR_CYAN : color, false);

			boolean hoveredPlus = mouseX >= buttonX && mouseX < buttonX + 16
					&& mouseY >= buttonY && mouseY < buttonY + 14;
			GrowthUi.fill(graphics, buttonX, buttonY, buttonX + 16, buttonY + 14, clipTop, clipBottom,
					hoveredPlus && enabled ? GrowthUi.COLOR_TEXT : GrowthUi.COLOR_RAIL);
			GrowthUi.fill(graphics, buttonX + 1, buttonY + 1, buttonX + 15, buttonY + 13,
					clipTop, clipBottom, enabled ? GrowthUi.COLOR_AMBER : GrowthUi.COLOR_GRID);
			if (buttonY >= clipTop && buttonY + 14 <= clipBottom) {
				String plus = "+";
				graphics.text(font, plus, buttonX + (16 - font.width(plus)) / 2, buttonY + 3,
						enabled ? GrowthUi.COLOR_DARK : GrowthUi.COLOR_DIM, false);
			}

			String summary = GrowthUi.gainSummary(definition.gains());
			if (!summary.isEmpty()) {
				String line = GrowthUi.tr("growth.g2xmc.stat.gains", summary);
				List<String> lines = GrowthUi.wrap(font, line, Math.max(20, cardW - 12), 3);
				for (int i = 0; i < lines.size(); i++) {
					GrowthUi.text(graphics, font, lines.get(i), x + 6,
							cardTop + 18 + i * GrowthUi.LINE_HEIGHT, clipTop, clipBottom,
							GrowthUi.COLOR_DIM, false);
				}
			}

			hits.add(new StatHit(definition.id(), buttonX, buttonY, 16, 14, enabled));
		}

		GrowthUi.scrollbar(graphics, x + width - 4, y, y + height, scroll, content, height);
	}

	boolean click(double mx, double my, GrowthUi.Host host, int viewX, int viewY, int viewW, int viewH) {
		if (my < viewY || my >= viewY + viewH || mx < viewX || mx >= viewX + viewW) {
			return false;
		}
		for (StatHit hit : hits) {
			if (!hit.contains(mx, my)) {
				continue;
			}
			if (hit.enabled()) {
				host.sendGrowth("stat", hit.id());
			}
			return true;
		}
		return false;
	}
}
