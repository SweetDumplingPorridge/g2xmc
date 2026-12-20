package dev.g2xmc.client.screen;

import java.util.ArrayList;
import java.util.List;

import dev.g2xmc.guide.GuideContents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Renders the shared chapter list with the vanilla read-only book. No item or packet. */
public final class FieldGuideScreen {
	public static final String KEY = "key.g2xmc.guide";

	private FieldGuideScreen() {
	}

	public static void open(Minecraft client) {
		List<Component> pages = new ArrayList<>();
		MutableComponent index = Component.translatable("guide.g2xmc.title").append("\n\n");
		pages.add(index);
		for (GuideContents.Chapter chapter : GuideContents.CHAPTERS) {
			int page = pages.size() + 1; // ChangePage is one-based.
			index.append(link(chapter.titleKey(), page)).append("\n");
			// 26.2 BookViewScreen clips after 14 lines. Measure using the active
			// resource pack, keeping the heading and return link on each page.
			var body = client.font.getSplitter().splitLines(Component.translatable(chapter.bodyKey()),
					114, net.minecraft.network.chat.Style.EMPTY);
			int line = 0;
			do {
				MutableComponent header = link("guide.g2xmc.contents", 1).append("\n")
						.append(Component.translatable(chapter.titleKey())).append("\n")
						.append(Component.translatable(chapter.status().translationKey()));
				int room = Math.max(1, 14 - client.font.split(header, 114).size());
				for (int i = 0; i < room && line < body.size(); i++) {
					header.append("\n").append(body.get(line++).getString());
				}
				pages.add(header);
			} while (line < body.size());
		}
		client.gui.setScreen(new BookViewScreen(new BookViewScreen.BookAccess(List.copyOf(pages))));
	}

	private static MutableComponent link(String key, int target) {
		return Component.translatable(key).withStyle(style -> style.withUnderlined(true)
				.withClickEvent(new ClickEvent.ChangePage(target)));
	}
}
