package dev.g2xmc.data;

import java.util.HashSet;
import java.util.Set;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** D136: formal raw recycle table counts, decoded samples and isolation from fixtures. */
public final class FormalRecycleTableGameTest {
	@GameTest(maxTicks = 40)
	public void formalRecycleTableMatchesDecodedPositiveRows(GameTestHelper helper) {
		FormalRecycleTable table = FormalRecycleTable.current();
		helper.assertTrue(table.size() == 515,
				"formal recycle table must contain 515 decoded positive rows, got " + table.size());
		helper.assertTrue(table.totalRows() == 1516,
				"formal recycle table must track all 1516 decoded rows, got " + table.totalRows());
		helper.assertTrue(table.count("equipment") == 304 && table.count("use") == 0
						&& table.count("misc") == 173 && table.count("upgrade_mods") == 38,
				"section counts must be 304/0/173/38, got " + table.counts());
		helper.assertTrue(table.count("equipment") + table.count("use") + table.count("misc")
						+ table.count("upgrade_mods") == table.size(),
				"declared section counts must sum to 515");

		FormalRecycleTable.Entry equipment = table.entry("equipment:1");
		helper.assertTrue(equipment != null && equipment.recyclable()
						&& equipment.raw() == 2.0 && equipment.field().equals("bullet_rate")
						&& "eq_0001".equals(equipment.catalogueId()),
				"equipment:1 must keep decoded bullet_rate 2.0 and eq_0001, got " + equipment);
		FormalRecycleTable.Entry second = table.entry("equipment:2");
		helper.assertTrue(second != null && Math.abs(second.raw() - 0.20000000298023224) < 1e-12
						&& second.globalId() == 2,
				"equipment:2 must keep its decoded bullet_rate value, got " + second);
		helper.assertTrue(table.entry("equipment:26") == null,
				"zero-rate equipment row 26 must be omitted from the formal resource");

		FormalRecycleTable.Entry misc = table.entry("misc:771");
		helper.assertTrue(misc != null && misc.raw() == 450.0
						&& misc.field().equals("price_bullet") && misc.catalogueId() == null,
				"misc:771 must keep decoded price_bullet 450.0, got " + misc);
		FormalRecycleTable.Entry upgrade = table.entry("upgrade_mods:1440");
		helper.assertTrue(upgrade != null && upgrade.raw() == 120.0
						&& upgrade.field().equals("price_bullet"),
				"upgrade_mods:1440 must keep decoded price_bullet 120.0, got " + upgrade);
		FormalRecycleTable.Entry upgradeLast = table.entry("upgrade_mods:1477");
		helper.assertTrue(upgradeLast != null && upgradeLast.raw() == 240.0,
				"upgrade_mods:1477 must keep decoded price_bullet 240.0, got " + upgradeLast);
		helper.assertTrue(table.entry("use:667") == null,
				"use rows have no positive recycle field and must be absent");

		Set<String> keys = new HashSet<>();
		for (FormalRecycleTable.Entry entry : table.entries()) {
			helper.assertTrue(keys.add(entry.key()), "recycle keys must be unique: " + entry.key());
			helper.assertTrue(entry.recyclable() && Double.isFinite(entry.raw()) && entry.raw() > 0.0,
					"formal recycle entries must all be positive finite raw values: " + entry);
			helper.assertTrue(entry.catalogueId() == null || entry.section().equals("equipment"),
					"only equipment rows may carry a catalogue id: " + entry);
		}
		helper.assertTrue(keys.size() == 515, "all 515 recycle keys must be unique");
		helper.assertTrue(table.entry("test_fixture:1") == null,
				"test fixtures must not be added to the formal recycle table");
		helper.succeed();
	}
}
