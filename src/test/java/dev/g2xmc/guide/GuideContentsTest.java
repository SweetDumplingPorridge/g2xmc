package dev.g2xmc.guide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

final class GuideContentsTest {
	@Test
	void chapterIdsAreUniqueAndStartWithOnboarding() {
		assertEquals(11, GuideContents.CHAPTERS.size());
		var ids = new HashSet<String>();
		for (var chapter : GuideContents.CHAPTERS) {
			assertTrue(chapter.id().matches("[a-z][a-z_]*"), chapter.id());
			assertTrue(ids.add(chapter.id()), chapter.id());
		}
		assertEquals("start", GuideContents.CHAPTERS.getFirst().id());
	}

	@Test
	void bothLocalesCoverEveryPageAndStatus() throws Exception {
		var keys = new HashSet<>(Set.of("key.g2xmc.guide", "guide.g2xmc.hint",
				"guide.g2xmc.title", "guide.g2xmc.contents"));
		for (var status : GuideContents.Status.values()) {
			keys.add(status.translationKey());
		}
		for (var chapter : GuideContents.CHAPTERS) {
			keys.add(chapter.titleKey());
			keys.add(chapter.bodyKey());
		}
		for (String locale : Set.of("zh_cn", "en_us")) {
			try (var in = getClass().getResourceAsStream("/assets/g2xmc/lang/" + locale + ".json")) {
				assertNotNull(in, locale);
				var entries = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
						.getAsJsonObject();
				for (String key : keys) {
					assertTrue(entries.has(key), locale + ": " + key);
					assertFalse(entries.get(key).getAsString().isBlank(), locale + ": " + key);
				}
				assertTrue(entries.get("guide.g2xmc.hint").getAsString().contains("%s"), locale);
				String combat = entries.get("guide.g2xmc.combat.body").getAsString();
				for (String key : Set.of("X", "Y", "C", "R", "G", "Q", "F", "E", "T", "I")) {
					assertTrue(combat.matches("(?s).*(?<![a-zA-Z])" + key + "(?![a-zA-Z]).*"), locale + ": " + key);
				}
				assertTrue(combat.contains(locale.equals("en_us") ? "hotbar" : "快捷栏"), locale);
				boolean en = locale.equals("en_us");
				assertTrue(combat.contains(en ? "wheel cycles" : "滚轮切武器"), locale);
				assertTrue(combat.contains(en ? "5 holster or draw" : "5 收枪或拔枪"), locale);
				for (var action : dev.g2xmc.combat.CombatBindings.Action.values()) {
					assertTrue(entries.has(action.id), locale + " " + action.id);
				}
				String kit = entries.get("guide.g2xmc.test_gear.body").getAsString();
				assertTrue(kit.contains("/g2 gear open") && kit.contains("12"), locale);
				assertTrue(entries.get("guide.g2xmc.start.body").getAsString()
						.contains(en ? "before creating the world" : "再创建世界"), locale);
				assertTrue(entries.get("guide.g2xmc.economy.body").getAsString()
						.contains(en ? "Rerolls keep claimed jobs" : "重掷保留已领取项"), locale);
				String daily = entries.get("guide.g2xmc.economy.body").getAsString();
				assertTrue(daily.contains(en ? "Progress carries over" : "未完成进度跨日保留"), locale);
				assertTrue(daily.contains(en ? "Rewards arrive automatically" : "达标自动发奖"), locale);
				assertTrue(entries.get("guide.g2xmc.ammo.body").getAsString()
						.contains(en ? "full stack of salvage" : "整组回收"), locale);
				String progress = entries.get("guide.g2xmc.progress.body").getAsString();
				assertTrue(progress.toLowerCase(java.util.Locale.ROOT).contains(en ? "camp" : "营地"),
						locale + ": the progression guide must point at the first camp unlock");
				assertFalse(progress.contains(en ? "spend stat, skill and talent points" : "技能页学习主动与必杀"),
						locale + ": manual skill point allocation was removed");
				assertFalse(progress.contains(en ? "2 skill points" : "2 点技能点"),
						locale + ": skills unlock automatically at the camp");
				assertFalse(progress.contains(en ? "refunds spent skill points" : "退还已投入的技能点"),
						locale + ": camp-unlocked skills are not refunded as skill points");
			}
		}
	}
}
