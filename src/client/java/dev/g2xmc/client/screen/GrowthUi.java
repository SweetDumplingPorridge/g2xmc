package dev.g2xmc.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import dev.g2xmc.data.CharacterActions;
import dev.g2xmc.data.CharacterDefinition;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.SkillDefinition;
import dev.g2xmc.data.StatDefinition;
import dev.g2xmc.stats.StatChannel;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Drawing and formatting helpers shared by the character-growth screen tabs. */
final class GrowthUi {
	static final int COLOR_BG = 0xF00D0D10;
	static final int COLOR_PANEL = StationArt.BLACK;
	static final int COLOR_RAIL = StationArt.LINE;
	static final int COLOR_GRID = 0xFF303034;
	static final int COLOR_INNER = StationArt.PANEL;
	static final int COLOR_TEXT = StationArt.INK;
	static final int COLOR_DIM = 0xFFBCBBC0;
	static final int COLOR_AMBER = StationArt.GOLD;
	static final int COLOR_CYAN = 0xFF76B6B4;
	static final int COLOR_RED = 0xFFC86566;
	static final int COLOR_GREEN = 0xFF8FBF7A;
	static final int COLOR_HATCH = 0xFF725D35;
	static final int COLOR_DARK = StationArt.BLACK;
	static final int LINE_HEIGHT = 10;

	interface Host {
		void sendGrowth(String action, String target);

		void requestSwitch(String targetId);

		String blockedReason();
	}

	private GrowthUi() {
	}

	static String tr(String key, Object... args) {
		return Component.translatable(key, args).getString();
	}

	static String localized(String key, String fallback) {
		String value = Component.translatable(key).getString();
		return value == null || value.isEmpty() || value.equals(key) ? fallback : value;
	}

	static String fit(Font font, String text, int maxWidth) {
		if (text == null || maxWidth <= 0) {
			return "";
		}
		if (font.width(text) <= maxWidth) {
			return text;
		}
		String ellipsis = "…";
		if (maxWidth <= font.width(ellipsis)) {
			return ellipsis;
		}
		int end = text.length();
		while (end > 0 && font.width(text.substring(0, end) + ellipsis) > maxWidth) {
			end = text.offsetByCodePoints(end, -1);
		}
		return text.substring(0, end) + ellipsis;
	}

	static List<String> wrap(Font font, String text, int maxWidth, int maxLines) {
		List<String> lines = new ArrayList<>();
		if (text == null || text.isBlank() || maxWidth <= 0 || maxLines <= 0) {
			return lines;
		}
		boolean truncated = false;
		boolean full = false;
		for (String paragraph : text.replace("\r", "").split("\n", -1)) {
			String rest = paragraph.strip();
			while (!rest.isEmpty()) {
				if (lines.size() >= maxLines) {
					truncated = true;
					full = true;
					break;
				}
				if (font.width(rest) <= maxWidth) {
					lines.add(rest);
					break;
				}
				int end = rest.length();
				while (end > 0 && font.width(rest.substring(0, end)) > maxWidth) {
					end = rest.offsetByCodePoints(end, -1);
				}
				if (end <= 0) {
					end = rest.offsetByCodePoints(0, 1);
				}
				lines.add(rest.substring(0, end).strip());
				rest = rest.substring(end).strip();
			}
			if (full) {
				break;
			}
		}
		if (truncated && !lines.isEmpty()) {
			int last = lines.size() - 1;
			lines.set(last, fit(font, lines.get(last) + "…", maxWidth));
		}
		return lines;
	}

	static void fill(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1,
			int clipTop, int clipBottom, int color) {
		int top = Math.max(y0, clipTop);
		int bottom = Math.min(y1, clipBottom);
		if (x1 > x0 && bottom > top) {
			graphics.fill(x0, top, x1, bottom, color);
		}
	}

	static void text(GuiGraphicsExtractor graphics, Font font, String text, int x, int y,
			int clipTop, int clipBottom, int color, boolean shadow) {
		if (text == null || text.isEmpty() || y < clipTop || y + 8 > clipBottom) {
			return;
		}
		graphics.text(font, text, x, y, color, shadow);
	}

	static boolean button(GuiGraphicsExtractor graphics, Font font, String label, int x, int y, int w, int h,
			int clipTop, int clipBottom, boolean enabled, boolean hovered) {
		fill(graphics, x, y, x + w, y + h, clipTop, clipBottom, hovered && enabled ? COLOR_TEXT : COLOR_RAIL);
		fill(graphics, x + 1, y + 1, x + w - 1, y + h - 1, clipTop, clipBottom,
				enabled ? COLOR_AMBER : COLOR_INNER);
		if (y < clipTop || y + h > clipBottom) {
			return false;
		}
		String fitted = fit(font, label, w - 4);
		graphics.text(font, fitted, x + (w - font.width(fitted)) / 2, y + (h - 8) / 2,
				enabled ? COLOR_DARK : COLOR_DIM, false);
		return true;
	}

	static void scrollbar(GuiGraphicsExtractor graphics, int x, int top, int bottom,
			int scroll, int contentHeight, int viewHeight) {
		if (contentHeight <= viewHeight || viewHeight <= 0 || bottom <= top) {
			return;
		}
		graphics.fill(x, top, x + 2, bottom, COLOR_RAIL);
		int trackHeight = bottom - top;
		int thumbHeight = Math.min(trackHeight, Math.max(8, (int) ((long) trackHeight * viewHeight / contentHeight)));
		int travel = Math.max(0, trackHeight - thumbHeight);
		int maxScroll = Math.max(0, contentHeight - viewHeight);
		int thumbY = top + (maxScroll > 0 ? (int) ((long) travel * Math.min(scroll, maxScroll) / maxScroll) : 0);
		graphics.fill(x, thumbY, x + 2, thumbY + thumbHeight, COLOR_AMBER);
	}

	static String characterName(String id) {
		CharacterDefinition definition = GameplayData.character(id);
		return localized("growth.g2xmc.character." + id + ".name",
				definition == null ? id : definition.display());
	}

	static String passiveName(String characterId) {
		CharacterActions.CharacterEntry entry = CharacterActions.current().character(characterId);
		String fallback = entry == null ? characterId : entry.passive().name();
		return localized("growth.g2xmc.passive." + characterId + "_passive", fallback);
	}

	static String skillName(SkillDefinition definition) {
		return localized("growth.g2xmc.skill." + definition.id() + ".name", definition.name());
	}

	static String skillDescription(SkillDefinition definition) {
		return localized("growth.g2xmc.skill." + definition.id() + ".desc", definition.description());
	}

	static String skillTier(String skillId, int tier) {
		String key = "growth.g2xmc.skill." + skillId + ".tier" + tier;
		String value = Component.translatable(key).getString();
		return value == null || value.isEmpty() || value.equals(key) ? "" : value;
	}

	static String statName(StatDefinition definition) {
		return localized("growth.g2xmc.stat." + definition.id() + ".name", definition.display());
	}

	static String channelName(StatChannel channel) {
		String fallback = channel.name().toLowerCase(Locale.ROOT);
		return localized("growth.g2xmc.channel." + fallback, fallback);
	}

	static String gainSummary(List<StatDefinition.Gain> gains) {
		String separator = tr("growth.g2xmc.list_sep");
		List<String> parts = new ArrayList<>(gains.size());
		for (StatDefinition.Gain gain : gains) {
			double amount = gain.perPoint();
			String value = gain.channel().name().endsWith("_PERCENT")
					? String.format(Locale.ROOT, "%+.2f%%", amount * 100.0)
					: String.format(Locale.ROOT, "%+.3f", amount);
			parts.add(channelName(gain.channel()) + " " + value);
		}
		return String.join(separator, parts);
	}
}
