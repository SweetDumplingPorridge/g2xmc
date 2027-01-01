package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.g2xmc.combat.WeaponReserve;
import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.WeaponDefinition;

/**
 * Guards {@code economy.json} and the two pieces of economy arithmetic that do
 * not need a world: the reserve capacity and the 1% refund rounding.
 *
 * <p>The numbers in the table are authored (the original economy tables are not
 * decoded), so these tests do not check "is it the original value" — they check
 * that the table is internally consistent and that changing a knob actually
 * moves the arithmetic, which is what keeps a data edit from silently freezing
 * the economy.
 */
class EconomyRulesTest {
	private static final String RESOURCE = "/data/g2xmc/gameplay/economy.json";

	private static JsonObject read() {
		try (InputStream in = EconomyRulesTest.class.getResourceAsStream(RESOURCE)) {
			assertNotNull(in, "missing classpath resource " + RESOURCE);
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (IOException e) {
			throw new AssertionError("could not read " + RESOURCE, e);
		}
	}

	@Test
	void everyCurrencyHasARowAndALegacyCarrier() {
		JsonObject root = read();
		assertEquals(1, root.get("schema").getAsInt());
		var rows = root.getAsJsonArray("currencies");
		assertEquals(EconomyRules.Currency.values().length, rows.size(),
				"one row per currency, otherwise a currency would be unbuyable/unconvertible");
		for (var element : rows) {
			JsonObject row = element.getAsJsonObject();
			var currency = EconomyRules.Currency.byId(row.get("id").getAsString());
			assertNotNull(currency, "unknown currency id in economy.json");
			assertTrue(row.get("points_per_item").getAsLong() > 0, currency + " must grant points");
			assertFalse(row.getAsJsonArray("legacy_items").isEmpty(),
					currency + " must declare at least one legacy item");
		}
		assertEquals(EconomyRules.Currency.values().length, GameplayData.economyRules().currencies().size(),
				"the runtime catalogue must load every currency");
	}

	@Test
	void legacyAmmoAndScrapBothConvertIntoScrap() {
		// The retired round item must not become a second, unspendable stack: it
		// converts into the same material the press sells rounds for.
		var scrap = GameplayData.economyRules().rule(EconomyRules.Currency.SCRAP);
		assertTrue(scrap.legacyItems().contains("g2xmc:ammo_scrap"));
		assertTrue(scrap.legacyItems().contains("g2xmc:ammo_light"));
	}

	@Test
	void pressAndReserveArePositiveAndTheCapFollowsTheMagazine() {
		var rules = GameplayData.economyRules();
		assertTrue(rules.press().scrapCost() > 0, "a free press would print ammunition");
		assertTrue(rules.press().rounds() > 0, "a press that pays nothing is not a press");
		assertEquals(18, rules.reserve().magazines(), "double the original nine-magazine base");
		for (var weapon : GameplayData.weapons().values()) {
			assertEquals(18 * weapon.mc().magazine(), WeaponReserve.capacity(weapon), weapon.id());
		}

		WeaponDefinition light = GameplayData.weapon("light_pistol");
		assertEquals(light.mc().magazine() * rules.reserve().magazines(),
				rules.reserveCapacity(light.mc().magazine()),
				"the reserve cap must be the declared multiple of the magazine");
		assertEquals(rules.reserveCapacity(light.mc().magazine()), WeaponReserve.capacity(light),
				"the combat path must read the same capacity");
	}

	@Test
	void theHeavyPistolKeepsAnUnlimitedReserve() {
		// Content list section 1: the heavy pistol's default round is unlimited
		// (ultra_ammo). Listing it here is what makes the fallback real instead of a
		// gun that dies after four magazines.
		assertTrue(GameplayData.economyRules().reserve().infiniteWeapons().contains("pistol_heavy"));
		assertTrue(WeaponReserve.unlimited(GameplayData.weapon("pistol_heavy"), 0));
		assertFalse(WeaponReserve.unlimited(GameplayData.weapon("light_pistol"), 0));
		// The sidearm slot is unlimited for every gun (PLAN.md section 8.5).
		assertTrue(WeaponReserve.unlimited(GameplayData.weapon("light_pistol"),
				dev.g2xmc.combat.WeaponLoadout.SIDEARM));
	}

	@Test
	void unloadLosesOnePercentFlooredWithAMinimumOfOne() {
		var rule = GameplayData.economyRules().unload();
		assertEquals(1.0, rule.lossPercent(), "the owner fixed the unload loss at 1%");
		assertEquals(1, rule.minimumLoss());

		// The loss is measured in MATERIAL, which is what the press charges in.
		// floor(n * 1%), but a non-empty unload always loses at least one.
		assertEquals(0, WeaponReserve.unloadLoss(0, 1.0, 1));
		assertEquals(1, WeaponReserve.unloadLoss(1, 1.0, 1), "one material still loses one");
		assertEquals(1, WeaponReserve.unloadLoss(99, 1.0, 1), "99 * 1% = 0.99, floored is 0, min is 1");
		assertEquals(1, WeaponReserve.unloadLoss(100, 1.0, 1), "100 * 1% = 1 exactly");
		assertEquals(2, WeaponReserve.unloadLoss(250, 1.0, 1), "250 * 1% = 2.5, floored is 2");
		assertEquals(0, WeaponReserve.unloadLoss(-5, 1.0, 1), "a negative value cannot mint material");
	}

	@Test
	void unloadReturnConvertsAtThePressRatioFirst() {
		var press = GameplayData.economyRules().press();
		// The shipped press is 3 material for 6 rounds, so a round is worth 0.5.
		assertEquals(3, press.scrapCost());
		assertEquals(6, press.rounds());
		assertEquals(0.5, press.materialPerRound(), 1e-9);

		assertEquals(0, WeaponReserve.unloadReturn(0, press, 1.0, 1));
		// 1 round -> floor(0.5) = 0 material, so nothing to lose and nothing back.
		assertEquals(0, WeaponReserve.unloadReturn(1, press, 1.0, 1));
		// 2 rounds -> 1 material, which the minimum loss of one empties.
		assertEquals(0, WeaponReserve.unloadReturn(2, press, 1.0, 1));
		// 6 rounds -> 3 material, less the minimum one -> 2.
		assertEquals(2, WeaponReserve.unloadReturn(6, press, 1.0, 1));
		// 100 rounds -> 50 material, less the minimum one -> 49.
		assertEquals(49, WeaponReserve.unloadReturn(100, press, 1.0, 1));
		// 200 rounds -> 100 material, floor(100*1%) = 1 -> 99.
		assertEquals(99, WeaponReserve.unloadReturn(200, press, 1.0, 1));
	}

	@Test
	void pressAndUnloadCannotBeArbitraged() {
		// The regression the economy review asked for, as arithmetic: one press
		// followed by one unload must never return the material it cost.
		var press = GameplayData.economyRules().press();
		int gained = WeaponReserve.unloadReturn(press.rounds(), press, 1.0, 1);
		assertTrue(gained < press.scrapCost(),
				"pressing " + press.scrapCost() + " material into " + press.rounds()
						+ " rounds and unloading returned " + gained + " material");
		assertEquals(2, gained, "6 rounds are worth 3 material, less the minimum loss");
	}

	@Test
	void unloadRoundingFollowsTheConfiguredPercentage() {
		// A data edit must move the arithmetic. 100 rounds = 50 material at 3:6;
		// with a 50% loss that keeps 25.
		var press = GameplayData.economyRules().press();
		assertEquals(25, WeaponReserve.unloadReturn(100, press, 50.0, 1));
		assertEquals(0, WeaponReserve.unloadReturn(2, press, 50.0, 1), "1 material loses its all");
		// Even at zero percent the minimum loss still applies: 3 material -> 2.
		assertEquals(2, WeaponReserve.unloadReturn(6, press, 0.0, 1));
		assertEquals(3, WeaponReserve.unloadReturn(6, press, 0.0, 0), "no minimum means no loss");
	}

	@Test
	void aBrokenCurrencyRowCannotBeBuilt() {
		// The record is what the loader validates against; an empty map must not be
		// able to impersonate "every currency is configured".
		EconomyRules broken = new EconomyRules(Map.of(), new EconomyRules.Press(1, 1),
				new EconomyRules.Recycle("g2xmc:ammo_recyclable", 1),
				new EconomyRules.Reserve(1, Set.of()), new EconomyRules.Unload(1.0, 1),
				new EconomyRules.Loot(List.of(771),
						new EconomyRules.LootTier(0.1, 1, 1),
						new EconomyRules.LootTier(0.75, 1, 6),
						new EconomyRules.LootTier(1.0, 6, 12)));
		assertThrows(IllegalStateException.class, () -> broken.rule(EconomyRules.Currency.SCRAP));
	}

	@Test
	void recycleAndLootAreConfiguredAndConsistent() {
		var rules = GameplayData.economyRules();
		// The press recycles scavenged material into points at a positive rate.
		assertTrue(rules.recycle().scrapPerItem() > 0, "a zero-rate recycle would delete the item");
		assertEquals("g2xmc:ammo_recyclable", rules.recycle().item());

		// Necromorph loot: the ordinary row is a fractional chance, not a guarantee.
		var small = rules.loot().forTier(EconomyRules.Tier.SMALL);
		assertTrue(rules.loot().salvage().contains(771));
		assertTrue(small.chance() > 0.0 && small.chance() < 1.0, "a guaranteed drop is not a drop chance");
		assertTrue(small.countMin() >= 1 && small.countMax() >= small.countMin());
	}

	@Test
	void currencyIdsMatchTheProfileFields() {
		// The ids are the JSON keys and the profile field names at once; a rename
		// would silently stop one currency from persisting.
		assertEquals(List.of("scrap", "credits", "tech"),
				List.of(EconomyRules.Currency.SCRAP.id(), EconomyRules.Currency.CREDITS.id(),
						EconomyRules.Currency.TECH.id()));
	}
}
