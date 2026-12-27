package dev.g2xmc.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dev.g2xmc.client.ClientProfile;
import dev.g2xmc.data.CharacterDefinition;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.SkillDefinition;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Read-only skill tab: shows the synced active and ultimate actions with their unlock rules and tiers. */
final class GrowthSkillTab {
	private static final int GAP = 4;
	private static final int SCROLL_STEP = 24;

	dev.g2xmc.talent.TalentAllocation allocation = new dev.g2xmc.talent.TalentAllocation(Map.of());
	private int scroll;
	private int maxScroll;
	private int contentHeight;

	private record Line(String text, int color, int indent) {
	}

	private record CardLayout(String name, String typeLabel, String levelLabel, String cooldown,
			List<Line> bodyLines, String status, int statusColor, int rowTop, int height) {
	}

	void scroll(double dy, int viewHeight) {
		if (dy == 0) {
			return;
		}
		maxScroll = Math.max(0, contentHeight - viewHeight);
		scroll = Math.max(0, Math.min(maxScroll, scroll - (int) Math.round(dy * SCROLL_STEP)));
	}

	private static String seconds(int ticks) {
		if (ticks % 20 == 0) {
			return Integer.toString(ticks / 20);
		}
		return String.format(Locale.ROOT, "%.1f", ticks / 20.0);
	}

	private List<CardLayout> buildLayouts(Font font, int cardW) {
		List<CardLayout> layouts = new ArrayList<>();
		CharacterDefinition character = GameplayData.character(ClientProfile.active());
		if (character == null) {
			return layouts;
		}
		int innerW = Math.max(20, cardW - 12);
		Map<String, Integer> levels = ClientProfile.skills();
		int tierIndent = Math.max(12, font.width("III") + 4);

		for (String skillId : character.skills()) {
			SkillDefinition definition = GameplayData.skill(skillId);
			if (definition == null) {
				continue;
			}
			int maxLevel = Math.max(1, definition.maxLevel());
			int level = levels == null ? 0 : Math.max(0, levels.getOrDefault(skillId, 0));
			int shownLevel = Math.min(level, maxLevel);
			boolean ultimate = maxLevel > 1;
			boolean ownerMatches = definition.owner().equals(character.id())
					&& character.skills().contains(skillId);
			String name = GrowthUi.skillName(definition);
			String typeLabel = GrowthUi.tr(ultimate
					? "growth.g2xmc.skill.type.ultimate"
					: "growth.g2xmc.skill.type.active");
			String levelLabel = GrowthUi.tr("growth.g2xmc.skill.level", shownLevel, maxLevel);
			String cooldown = definition.cooldownTicks() > 0
					? GrowthUi.tr("growth.g2xmc.skill.cooldown", seconds(definition.cooldownTicks()))
					: GrowthUi.tr("growth.g2xmc.skill.no_cooldown");

			List<Line> body = new ArrayList<>();
			for (String line : GrowthUi.wrap(font, GrowthUi.skillDescription(definition), innerW, 12)) {
				body.add(new Line(line, GrowthUi.COLOR_TEXT, 0));
			}
			if (ultimate) {
				for (int tier = 1; tier <= 3; tier++) {
					String tierText = GrowthUi.skillTier(skillId, tier);
					if (tierText.isEmpty()) {
						continue;
					}
					tierText = GrowthUi.tr("growth.g2xmc.skill.tier_progress", tier * 3, allocation.progress(tier),
							dev.g2xmc.skill.SkillProgression.tierPoints(tier)) + "  " + tierText;
					String label = tier == 1 ? "I" : tier == 2 ? "II" : "III";
					int color = tier <= shownLevel ? GrowthUi.COLOR_TEXT
							: tier == shownLevel + 1 ? GrowthUi.COLOR_CYAN : GrowthUi.COLOR_DIM;
					List<String> wrapped = GrowthUi.wrap(font, tierText, Math.max(20, innerW - tierIndent), 6);
					for (int i = 0; i < wrapped.size(); i++) {
						if (i == 0) {
							body.add(new Line(label + "  " + wrapped.get(i), color, 0));
						} else {
							body.add(new Line(wrapped.get(i), color, tierIndent));
						}
					}
				}
			} else {
				for (String line : GrowthUi.wrap(font, GrowthUi.tr("growth.g2xmc.skill.single"), innerW, 2)) {
					body.add(new Line(line, GrowthUi.COLOR_DIM, 0));
				}
			}

			String status;
			int statusColor;
			if (!ownerMatches) {
				status = GrowthUi.tr("growth.g2xmc.reason.not_owner");
				statusColor = GrowthUi.COLOR_RED;
			} else if (ultimate) {
				if (shownLevel >= maxLevel) {
					status = GrowthUi.tr("growth.g2xmc.reason.maxed");
					statusColor = GrowthUi.COLOR_CYAN;
				} else if (shownLevel > 0) {
					status = GrowthUi.tr("growth.g2xmc.reason.unlocked");
					statusColor = GrowthUi.COLOR_CYAN;
				} else {
					status = GrowthUi.tr("growth.g2xmc.skill.ultimate_auto", dev.g2xmc.skill.SkillProgression.tierPoints(1));
					statusColor = GrowthUi.COLOR_DIM;
				}
			} else if (shownLevel > 0) {
				status = GrowthUi.tr("growth.g2xmc.reason.unlocked");
				statusColor = GrowthUi.COLOR_CYAN;
			} else {
				status = GrowthUi.tr("growth.g2xmc.skill.active_auto");
				statusColor = GrowthUi.COLOR_DIM;
			}

			int rowTop = 26 + body.size() * GrowthUi.LINE_HEIGHT + 2;
			int height = rowTop + 12;
			layouts.add(new CardLayout(name, typeLabel, levelLabel, cooldown, body,
					status, statusColor, rowTop, height));
		}
		return layouts;
	}

	void render(GuiGraphicsExtractor graphics, Font font, int x, int y, int width, int height,
			int mouseX, int mouseY) {
		int cardW = Math.max(32, width - 8);
		List<CardLayout> layouts = buildLayouts(font, cardW);
		int content = 0;
		for (int i = 0; i < layouts.size(); i++) {
			content += layouts.get(i).height() + (i + 1 < layouts.size() ? GAP : 0);
		}
		contentHeight = content;
		maxScroll = Math.max(0, content - height);
		scroll = Math.max(0, Math.min(maxScroll, scroll));
		int clipTop = y;
		int clipBottom = y + height;
		int cursor = y - scroll;
		int innerX = x + 6;
		int innerW = Math.max(20, cardW - 12);

		for (CardLayout card : layouts) {
			int cardTop = cursor;
			int cardH = card.height();
			cursor += cardH + GAP;
			if (cardTop + cardH <= clipTop || cardTop >= clipBottom) {
				continue;
			}
			boolean hovered = mouseX >= x && mouseX < x + cardW
					&& mouseY >= cardTop && mouseY < cardTop + cardH;
			GrowthUi.fill(graphics, x, cardTop, x + cardW, cardTop + cardH, clipTop, clipBottom,
					hovered ? GrowthUi.COLOR_TEXT : GrowthUi.COLOR_RAIL);
			GrowthUi.fill(graphics, x + 1, cardTop + 1, x + cardW - 1, cardTop + cardH - 1,
					clipTop, clipBottom, GrowthUi.COLOR_INNER);

			String headerLeft = GrowthUi.fit(font, card.name() + "  ·  " + card.typeLabel(),
					Math.max(0, innerW - font.width(card.levelLabel()) - 6));
			GrowthUi.text(graphics, font, headerLeft, innerX, cardTop + 4, clipTop, clipBottom,
					GrowthUi.COLOR_AMBER, false);
			GrowthUi.text(graphics, font, card.levelLabel(),
					x + cardW - 6 - font.width(card.levelLabel()), cardTop + 4, clipTop, clipBottom,
					GrowthUi.COLOR_TEXT, false);
			GrowthUi.text(graphics, font, GrowthUi.fit(font, card.cooldown(), innerW), innerX, cardTop + 15,
					clipTop, clipBottom, GrowthUi.COLOR_DIM, false);

			int lineY = cardTop + 26;
			for (Line line : card.bodyLines()) {
				GrowthUi.text(graphics, font, line.text(), innerX + line.indent(), lineY,
						clipTop, clipBottom, line.color(), false);
				lineY += GrowthUi.LINE_HEIGHT;
			}

			int rowTop = cardTop + card.rowTop();
			String statusText = GrowthUi.fit(font, card.status(), innerW);
			GrowthUi.text(graphics, font, statusText, innerX, rowTop + 2, clipTop, clipBottom,
					card.statusColor(), false);
		}

		GrowthUi.scrollbar(graphics, x + width - 4, y, y + height, scroll, content, height);
	}
}
