package dev.g2xmc.attachment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.g2xmc.combat.AttachmentEffects;
import dev.g2xmc.data.AttachmentRules;
import dev.g2xmc.data.WeaponDefinition;

class AttachmentEffectsTest {
	private static String weaponFor(AttachmentRules.Entry entry) {
		return entry.weapons().get(0);
	}

	private static AttachmentRules.Entry entryWith(String key) {
		return AttachmentRules.entries().stream()
				.filter(entry -> entry.gains().stream().anyMatch(gain -> gain.key().equals(key)))
				.findFirst()
				.orElseThrow(() -> new AssertionError("no active rule for " + key));
	}

	private static double sum(AttachmentRules.Entry entry, String key) {
		return entry.gains().stream()
				.filter(gain -> gain.key().equals(key))
				.mapToDouble(AttachmentRules.Gain::value)
				.sum();
	}

	private static WeaponAttachments mount(AttachmentRules.Entry entry) {
		return WeaponAttachments.EMPTY.with(entry.slot(), Attachments.original(entry.attachId()));
	}

	private static AttachmentEffects single(AttachmentRules.Entry entry) {
		return AttachmentEffects.resolve(weaponFor(entry), mount(entry));
	}

	private static double expectedScale(AttachmentRules.Entry entry, String key) {
		return AttachmentEffects.clampScale(1.0 + sum(entry, key));
	}

	@Test
	void emptyAttachmentsAreExactIdentity() {
		assertEquals(AttachmentEffects.NONE,
				AttachmentEffects.resolve("03_Pistol_light", WeaponAttachments.EMPTY));
		assertEquals(12, AttachmentEffects.NONE.magazineCapacity(12));
	}

	@Test
	void everyActiveGainKeyIsClassifiedAsShotOrNonShot() {
		for (AttachmentRules.Entry entry : AttachmentRules.entries()) {
			for (AttachmentRules.Gain gain : entry.gains()) {
				assertTrue(AttachmentEffects.isShotKey(gain.key())
								|| AttachmentEffects.NON_SHOT_KEYS.contains(gain.key()),
						"unclassified gain " + gain.key() + " on attachment " + entry.attachId());
			}
		}
	}

	@Test
	void everyShootingKeyMapsToItsRuntimeField() {
		AttachmentRules.Entry damage = entryWith("shooting_DMG_weapon_gain%");
		assertEquals(expectedScale(damage, "shooting_DMG_weapon_gain%"),
				single(damage).damageScale(), 1e-9);

		AttachmentRules.Entry spread = entryWith("shooting_spread_gain%");
		assertEquals(expectedScale(spread, "shooting_spread_gain%"),
				single(spread).spreadScale(), 1e-9);

		AttachmentRules.Entry recoil = entryWith("shooting_recoil_gain%");
		assertEquals(expectedScale(recoil, "shooting_recoil_gain%"),
				single(recoil).recoilScale(), 1e-9);

		AttachmentRules.Entry reload = entryWith("reloading_timer_weapon_gain%");
		assertEquals(expectedScale(reload, "reloading_timer_weapon_gain%"),
				single(reload).reloadScale(), 1e-9);

		AttachmentRules.Entry noise = entryWith("shooting_sound_fall_range_gain%");
		assertEquals(expectedScale(noise, "shooting_sound_fall_range_gain%"),
				single(noise).noiseScale(), 1e-9);

		AttachmentRules.Entry range = entryWith("shooting_range_fall_weapon_gain%");
		assertEquals(expectedScale(range, "shooting_range_fall_weapon_gain%"),
				single(range).rangeScale(), 1e-9);

		AttachmentRules.Entry crit = entryWith("shooting_Crit_gain%");
		assertEquals(Math.min(1.0, sum(crit, "shooting_Crit_gain%")),
				single(crit).critChanceBonus(), 1e-9);

		AttachmentRules.Entry magazine = entryWith("mag_max_gain");
		int bonus = (int) Math.rint(sum(magazine, "mag_max_gain"));
		assertEquals(bonus, single(magazine).magazineBonus());
		assertEquals(10 + bonus, single(magazine).magazineCapacity(10));
	}

	private record Pair(AttachmentRules.Entry first, AttachmentRules.Entry second, String weapon) {
	}

	private static Pair findStackingPair() {
		List<AttachmentRules.Entry> rows = List.copyOf(AttachmentRules.entries());
		for (int i = 0; i < rows.size(); i++) {
			AttachmentRules.Entry first = rows.get(i);
			if (sum(first, "shooting_spread_gain%") == 0.0) {
				continue;
			}
			for (int j = i + 1; j < rows.size(); j++) {
				AttachmentRules.Entry second = rows.get(j);
				if (first.slot() == second.slot()
						|| sum(second, "shooting_spread_gain%") == 0.0) {
					continue;
				}
				for (String weapon : first.weapons()) {
					if (second.weapons().contains(weapon)) {
						return new Pair(first, second, weapon);
					}
				}
			}
		}
		return null;
	}

	@Test
	void sameStatAddsAcrossSlotsWithoutCompounding() {
		Pair pair = findStackingPair();
		assertNotNull(pair, "active data must exercise multi-slot spread stacking");
		WeaponAttachments mounted = mount(pair.first()).with(
				pair.second().slot(), Attachments.original(pair.second().attachId()));
		AttachmentEffects effects = AttachmentEffects.resolve(pair.weapon(), mounted);
		double expected = AttachmentEffects.clampScale(1.0
				+ sum(pair.first(), "shooting_spread_gain%")
				+ sum(pair.second(), "shooting_spread_gain%"));
		assertEquals(expected, effects.spreadScale(), 1e-9);
	}

	@Test
	void wrongSlotAndIncompatibleWeaponDoNotGrantEffects() {
		AttachmentRules.Entry damage = entryWith("shooting_DMG_weapon_gain%");
		AttachmentSlot wrongSlot = damage.slot() == AttachmentSlot.LASER
				? AttachmentSlot.MUZZLE : AttachmentSlot.LASER;
		org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () ->
				WeaponAttachments.EMPTY.with(wrongSlot, Attachments.original(damage.attachId())));

		String incompatible = "not-a-compatible-" + weaponFor(damage);
		assertTrue(!damage.weapons().contains(incompatible));
		assertEquals(AttachmentEffects.NONE,
				AttachmentEffects.resolve(incompatible, mount(damage)));
	}

	@Test
	void recoilCopyScalesBothAxesAndKeepsOtherWeaponValues() {
		AttachmentRules.Entry recoil = entryWith("shooting_recoil_gain%");
		AttachmentEffects effects = single(recoil);
		WeaponDefinition.Mc base = new WeaponDefinition.Mc(
				6.0f, 32.0, 12, 30, 6, 10,
				3.0, 1.0, 1.0, "g2xmc:ammo_light",
				0.0, false, 2.0, 0.5, 20, 100);
		WeaponDefinition.Mc scaled = effects.recoil(base);

		assertEquals(base.recoilVertical() * effects.recoilScale(), scaled.recoilVertical(), 1e-9);
		assertEquals(base.recoilHorizontal() * effects.recoilScale(), scaled.recoilHorizontal(), 1e-9);
		assertEquals(base.damage(), scaled.damage());
		assertEquals(base.magazine(), scaled.magazine());
		assertEquals(base.range(), scaled.range());
	}

	@Test
	void unknownNumericReferenceGrantsNoEffects() {
		org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () ->
				WeaponAttachments.EMPTY.with(AttachmentSlot.LASER, Attachments.original(999_999)));
	}
}
