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
		assertTrue(rules.reserve().magazines() > 0, "a zero-magazine reserve would make reloads impossible");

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
	void refundLosesOnePercentRoundedUp() {
		double loss = GameplayData.economyRules().refund().lossPercent();
		assertEquals(1.0, loss, "PLAN.md section 8.5 fixes the refund loss at 1%");
		// ceil(n * 0.01): any non-empty refund loses at least one round, which is
		// what stops "top up after every single shot" from being free.
		assertEquals(0, WeaponReserve.refund(0, loss));
		assertEquals(0, WeaponReserve.refund(1, loss));
		assertEquals(1, WeaponReserve.refund(2, loss));
		assertEquals(9, WeaponReserve.refund(10, loss));
		assertEquals(11, WeaponReserve.refund(12, loss));
		assertEquals(99, WeaponReserve.refund(100, loss));
		assertEquals(990, WeaponReserve.refund(1000, loss));
		// A negative magazine cannot mint rounds.
		assertEquals(0, WeaponReserve.refund(-5, loss));
	}

	@Test
	void refundRoundingFollowsTheConfiguredPercentage() {
		// A data edit must move the arithmetic: with 50% loss, 10 rounds return 5.
		assertEquals(5, WeaponReserve.refund(10, 50.0));
		assertEquals(0, WeaponReserve.refund(1, 50.0));
		assertEquals(10, WeaponReserve.refund(10, 0.0));
	}

	@Test
	void aBrokenCurrencyRowCannotBeBuilt() {
		// The record is what the loader validates against; an empty map must not be
		// able to impersonate "every currency is configured".
		EconomyRules broken = new EconomyRules(Map.of(), new EconomyRules.Press(1, 1),
				new EconomyRules.Reserve(1, Set.of()), new EconomyRules.Refund(1.0));
		assertThrows(IllegalStateException.class, () -> broken.rule(EconomyRules.Currency.SCRAP));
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
