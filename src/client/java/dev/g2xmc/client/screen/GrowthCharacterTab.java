package dev.g2xmc.client.screen;

import java.util.ArrayList;
import java.util.List;

import dev.g2xmc.client.ClientProfile;
import dev.g2xmc.data.CharacterDefinition;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.SkillDefinition;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Character tab: roster cards and switch confirmation entry. */
final class GrowthCharacterTab {
	private static final int CARD_H = 46;
	private static final int ACTION_W = 62;
	private static final int[] ISSUE = {0, 1, 3};
	private static final int GAP = 4;
	private static final int SCROLL_STEP = 24;

	private int scroll;
	private int maxScroll;
	private final List<Card> cards = new ArrayList<>();

	private record Card(String id, int x, int y, int w, int h) {
		boolean contains(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	void reset() {
		scroll = 0;
		maxScroll = 0;
		cards.clear();
	}

	void clearHits() {
		cards.clear();
	}

	private static int contentHeight() {
		int count = GameplayData.characters().size();
		return count <= 0 ? 0 : count * CARD_H + (count - 1) * GAP;
	}

	void scroll(double dy, int viewHeight) {
		if (dy == 0) {
			return;
		}
		int content = contentHeight();
		maxScroll = Math.max(0, content - viewHeight);
		scroll = Math.max(0, Math.min(maxScroll, scroll - (int) Math.round(dy * SCROLL_STEP)));
		cards.clear();
	}

	void render(GuiGraphicsExtractor graphics, Font font, int x, int y, int width, int height,
			int mouseX, int mouseY, MemberStationScreen station) {
		cards.clear();
		int cardW = Math.max(24, width - 8);
		int content = contentHeight();
		maxScroll = Math.max(0, content - height);
		scroll = Math.max(0, Math.min(maxScroll, scroll));
		int clipTop = y;
		int clipBottom = y + height;
		int cursor = y - scroll;
		String activeId = ClientProfile.active();
		String separator = GrowthUi.tr("growth.g2xmc.list_sep");

		for (CharacterDefinition definition : GameplayData.characters().values()) {
			int cardTop = cursor;
			cursor += CARD_H + GAP;
			if (cardTop + CARD_H <= clipTop || cardTop >= clipBottom) {
				continue;
			}
			boolean current = definition.id().equals(activeId);
			boolean hovered = mouseX >= x && mouseX < x + cardW
					&& mouseY >= cardTop && mouseY < cardTop + CARD_H
					&& mouseY >= clipTop && mouseY < clipBottom;
			int border = hovered ? GrowthUi.COLOR_TEXT : current ? GrowthUi.COLOR_AMBER : GrowthUi.COLOR_RAIL;
			int body = current || hovered ? GrowthUi.COLOR_GRID : GrowthUi.COLOR_INNER;
			GrowthUi.fill(graphics, x, cardTop, x + cardW, cardTop + CARD_H, clipTop, clipBottom, border);
			GrowthUi.fill(graphics, x + 1, cardTop + 1, x + cardW - 1, cardTop + CARD_H - 1,
					clipTop, clipBottom, body);
			if (current) {
				GrowthUi.fill(graphics, x + 2, cardTop + 2, x + 4, cardTop + CARD_H - 2,
						clipTop, clipBottom, GrowthUi.COLOR_AMBER);
			}

			int textX = x + 7;
			boolean dispatch = station != null && !current;
			int textW = Math.max(0, cardW - 14 - (dispatch ? ACTION_W : 0));
			if (dispatch) {
				var menu = station.getMenu();
				boolean deployed = menu.deployed(definition.id());
				int left = x + cardW - ACTION_W;
				for (int row = 0; row < (menu.occupied() ? 1 : 3); row++) {
					int top = cardTop + row * 15;
					int count = menu.rounds(definition.id(), ISSUE[row]);
					if (!menu.occupied() && row == 2 && count == menu.rounds(definition.id(), 1)) continue;
					boolean enabled = deployed || !menu.occupied() && (row == 0 || count > 0);
					String action = menu.occupied()
							? GrowthUi.tr(deployed ? "growth.g2xmc.recall" : "growth.g2xmc.occupied")
							: row == 0 ? GrowthUi.tr("growth.g2xmc.unarmed") : count == 0 ? GrowthUi.tr("growth.g2xmc.no_ammo")
							: GrowthUi.tr("growth.g2xmc.issue", count);
					boolean focus = enabled && hovered && mouseX >= left && mouseY >= top && mouseY < top + 15;
					GrowthUi.fill(graphics, left, top + 1, x + cardW - 1, top + 15, clipTop, clipBottom,
							focus ? GrowthUi.COLOR_AMBER : GrowthUi.COLOR_RAIL);
					GrowthUi.text(graphics, font, action, left + 4, top + 4, clipTop, clipBottom,
							focus ? GrowthUi.COLOR_INNER : enabled ? GrowthUi.COLOR_TEXT : GrowthUi.COLOR_DIM, false);
				}
			}
			String badge = GrowthUi.tr(current ? "growth.g2xmc.character.active" : "growth.g2xmc.character.switch");
			int badgeW = font.width(badge);
			String name = GrowthUi.fit(font, GrowthUi.characterName(definition.id()),
					Math.max(0, textW - badgeW - 4));
			GrowthUi.text(graphics, font, name, textX, cardTop + 4, clipTop, clipBottom,
					current ? GrowthUi.COLOR_AMBER : GrowthUi.COLOR_TEXT, false);
			GrowthUi.text(graphics, font, badge, textX + textW - badgeW, cardTop + 4, clipTop, clipBottom,
					current ? GrowthUi.COLOR_AMBER : hovered ? GrowthUi.COLOR_TEXT : GrowthUi.COLOR_DIM, false);

			String passive = GrowthUi.tr("growth.g2xmc.character.passive",
					GrowthUi.passiveName(definition.id()));
			GrowthUi.text(graphics, font, GrowthUi.fit(font, passive, textW), textX, cardTop + 14,
					clipTop, clipBottom, GrowthUi.COLOR_DIM, false);

			String skillLine = GrowthUi.tr("growth.g2xmc.character.skills",
					skillLabel(definition, 0), skillLabel(definition, 1));
			GrowthUi.text(graphics, font, GrowthUi.fit(font, skillLine, textW), textX, cardTop + 24,
					clipTop, clipBottom, GrowthUi.COLOR_TEXT, false);

			List<String> sidearms = new ArrayList<>();
			for (String weaponId : definition.sidearm()) {
				sidearms.add(GrowthUi.localized("item.g2xmc." + weaponId, weaponId));
			}
			String sidearmLine = GrowthUi.tr("growth.g2xmc.character.sidearm",
					String.join(separator, sidearms));
			GrowthUi.text(graphics, font, GrowthUi.fit(font, sidearmLine, textW), textX, cardTop + 34,
					clipTop, clipBottom, GrowthUi.COLOR_DIM, false);

			cards.add(new Card(definition.id(), x, cardTop, cardW, CARD_H));
		}

		GrowthUi.scrollbar(graphics, x + width - 4, y, y + height, scroll, content, height);
	}

	private static String skillLabel(CharacterDefinition definition, int index) {
		List<String> ids = definition.skills();
		if (index < 0 || index >= ids.size()) {
			return "-";
		}
		String id = ids.get(index);
		SkillDefinition skill = GameplayData.skill(id);
		return skill == null ? id : GrowthUi.skillName(skill);
	}

	boolean click(double mx, double my, GrowthUi.Host host, int viewX, int viewY, int viewW, int viewH) {
		if (my < viewY || my >= viewY + viewH || mx < viewX || mx >= viewX + viewW) {
			return false;
		}
		for (Card card : cards) {
			if (!card.contains(mx, my)) {
				continue;
			}
			if (!card.id().equals(ClientProfile.active())) {
				if (host instanceof MemberStationScreen station && mx >= card.x() + card.w() - ACTION_W) {
					var menu = station.getMenu();
					if (menu.deployed(card.id()) && my < card.y() + 15) station.dispatch(card.id(), 4);
					int row = Math.min(2, (int)(my - card.y()) / 15);
					int rounds = menu.rounds(card.id(), ISSUE[row]);
					if (!menu.occupied() && (row == 0 || rounds > 0 && (row != 2 || rounds > menu.rounds(card.id(), 1))))
						station.dispatch(card.id(), ISSUE[row]);
				} else host.requestSwitch(card.id());
			}
			return true;
		}
		return false;
	}
}
