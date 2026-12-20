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
		List<Integer> starts = new ArrayList<>();
		for (GuideContents.Chapter chapter : GuideContents.CHAPTERS) {
			starts.add(pages.size());
			// 26.2 BookViewScreen clips after 14 lines. Measure using the active
			// resource pack, keeping the heading and return link on each page.
			var body = client.font.getSplitter().splitLines(Component.translatable(chapter.bodyKey()),
					114, net.minecraft.network.chat.Style.EMPTY);
			int line = 0;
			do {
				MutableComponent header = Component.empty().append(link("guide.g2xmc.contents", 1)).append("\n")
						.append(Component.translatable(chapter.titleKey())).append("\n")
						.append(Component.translatable(chapter.status().translationKey()));
				int room = Math.max(1, 14 - client.font.split(header, 114).size());
				for (int i = 0; i < room && line < body.size(); i++) {
					header.append("\n").append(body.get(line++).getString());
				}
				pages.add(header);
			} while (line < body.size());
		}
		// Link targets don't change line widths. Count index pages before
		// assigning one-based chapter page numbers, including for wider fonts.
		int offset = contents(client, starts, 0).size();
		pages.addAll(0, contents(client, starts, offset));
		client.gui.setScreen(new BookViewScreen(new BookViewScreen.BookAccess(List.copyOf(pages))));
	}

	private static List<Component> contents(Minecraft client, List<Integer> starts, int offset) {
		List<Component> result = new ArrayList<>();
		MutableComponent page = Component.translatable("guide.g2xmc.title").append("\n");
		for (int i = 0; i < starts.size(); i++) {
			var entry = link(GuideContents.CHAPTERS.get(i).titleKey(), offset + starts.get(i) + 1);
			MutableComponent next = page.copy().append("\n").append(entry);
			if (client.font.split(next, 114).size() > 14) {
				result.add(page);
				page = Component.empty().append(entry);
			} else {
				page = next;
			}
		}
		result.add(page);
		return result;
	}

	private static MutableComponent link(String key, int target) {
		return Component.translatable(key).withStyle(style -> style.withUnderlined(true)
				.withClickEvent(new ClickEvent.ChangePage(target)));
	}
}
