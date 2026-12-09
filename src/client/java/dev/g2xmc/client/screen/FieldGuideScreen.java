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
			pages.add(link("guide.g2xmc.contents", 1).append("\n")
					.append(Component.translatable(chapter.titleKey())).append("\n")
					.append(Component.translatable(chapter.status().translationKey())).append("\n\n")
					.append(Component.translatable(chapter.bodyKey())));
		}
		client.gui.setScreen(new BookViewScreen(new BookViewScreen.BookAccess(List.copyOf(pages))));
	}

	private static MutableComponent link(String key, int target) {
		return Component.translatable(key).withStyle(style -> style.withUnderlined(true)
				.withClickEvent(new ClickEvent.ChangePage(target)));
	}
}
