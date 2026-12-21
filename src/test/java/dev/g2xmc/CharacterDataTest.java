package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import dev.g2xmc.character.CharacterSwitch;
import dev.g2xmc.data.CharacterDefinition;
import dev.g2xmc.data.GameplayData;
import org.junit.jupiter.api.Test;

/**
 * Guards the character definition table and the switch transaction's point
 * refund, both pure data/logic with no game bootstrap.
 */
class CharacterDataTest {

	@Test
	void allSixOriginalCharactersAreDefined() {
		assertEquals(6, GameplayData.characters().size());
		for (String id : new String[] { "aya", "mmj", "nue", "res", "ten", "yuk" }) {
			assertNotNull(GameplayData.character(id), id + " must be defined");
		}
	}

	@Test
	void decodedSkillDamageFormulasMatchTheDesignDocument() {
		// 详细设计-属性与装备-v0.1.md §2.2
		CharacterDefinition aya = GameplayData.character("aya");
		assertEquals(400.0, aya.skillDamage().base());
		assertEquals(4.0, aya.skillDamage().perPoint());
		assertEquals(java.util.List.of("dex", "agi"), aya.skillDamage().stats());
		assertTrue(aya.skillDamageKnown());

		CharacterDefinition mmj = GameplayData.character("mmj");
		assertEquals(1500.0, mmj.skillDamage().base());
		assertEquals(50.0, mmj.skillDamage().perPoint());
		assertEquals(java.util.List.of("str", "vit"), mmj.skillDamage().stats());

		CharacterDefinition nue = GameplayData.character("nue");
		assertEquals(2000.0, nue.skillDamage().base());
		assertEquals(35.0, nue.skillDamage().perPoint());
		assertEquals(java.util.List.of("agi", "pow"), nue.skillDamage().stats());

		CharacterDefinition res = GameplayData.character("res");
		assertEquals(2800.0, res.skillDamage().base());
		assertEquals(10.0, res.skillDamage().perPoint());
		assertEquals(java.util.List.of("int", "dex"), res.skillDamage().stats());
	}

	@Test
	void tenAndYukFallBackToTheGenericFormulaInsteadOfInventingNumbers() {
		for (String id : new String[] { "ten", "yuk" }) {
			CharacterDefinition def = GameplayData.character(id);
			assertNotNull(def.skillDamage(), id + " must still have a formula");
			assertTrue(def.skillDamage().generic(), id + " must be marked generic");
			assertTrue(!def.skillDamageKnown(), id + " must report its own formula as UNKNOWN");
		}
	}

	@Test
	void skillDamageEvaluatesTheStatSum() {
		// aya: 400 + 4.0 x (DEX + AGI)
		double damage = GameplayData.character("aya").skillDamage()
				.evaluate(stat -> "dex".equals(stat) ? 10 : ("agi".equals(stat) ? 5 : 0));
		assertEquals(460.0, damage);
	}

	@Test
	void everyCharacterHasAnActiveAndAnUltimate() {
		for (String id : new String[] { "aya", "mmj", "nue", "res", "ten", "yuk" }) {
			assertEquals(java.util.List.of(id + "_active", id + "_ultimate"),
					GameplayData.character(id).skills(), id + " must use the active/ultimate layout");
		}
	}

	@Test
	void passiveIdsArePerCharacter() {
		for (String id : new String[] { "aya", "mmj", "nue", "res", "ten", "yuk" }) {
			assertEquals(id + "_passive", GameplayData.character(id).passive());
		}
	}

	@Test
	void retiredActionsRefundOnceWithoutGrantingReplacementSkills() {
		var profile = new dev.g2xmc.player.PlayerProfile();
		var aya = profile.of("aya");
		aya.skillPoints = 0;
		aya.skills.put("wind_dash", 1);
		aya.skills.put("aya_hammer", 1);
		aya.paid.put("aya_hammer", 4);
		aya.skills.put("unknown", 1);
		aya.skills.put("aya_ultimate", 2);
		aya.paid.put("aya_ultimate", 2);
		dev.g2xmc.skill.SkillProgression.refundRetired(profile);
		dev.g2xmc.skill.SkillProgression.refundRetired(profile);
		assertEquals(5, aya.skillPoints);
		assertEquals(Map.of("unknown", 1, "aya_ultimate", 2), aya.skills);
		assertEquals(Map.of("aya_ultimate", 2), aya.paid);
	}

	@Test
	void switchRefundsEverySpentSkillPoint() {
		// aya's two skills each cost 1 point at unlock.
		int refund = CharacterSwitch.spentSkillPoints(Map.of("aya_active", 1, "aya_ultimate", 1), Map.of());
		assertEquals(2, refund);
		assertEquals(3, CharacterSwitch.spentSkillPoints(Map.of("aya_ultimate", 3), Map.of()));
		assertEquals(3, CharacterSwitch.spentSkillPoints(Map.of("aya_ultimate", 99), Map.of()));
		assertEquals(1, CharacterSwitch.spentSkillPoints(Map.of("aya_active", 3), Map.of()));
	}

	@Test
	void switchRefundIgnoresUnknownAndUnspentSkills() {
		assertEquals(0, CharacterSwitch.spentSkillPoints(Map.of(), Map.of()));
		assertEquals(0, CharacterSwitch.spentSkillPoints(Map.of("aya_active", 0), Map.of()));
		assertEquals(0, CharacterSwitch.spentSkillPoints(Map.of("not_a_skill", 1), Map.of()));
		assertEquals(1, CharacterSwitch.spentSkillPoints(Map.of("mmj_active", 1), Map.of()));
	}

	@Test
	void theLedgerWinsOverTheCurrentTablePrice() {
		// A recorded payment is the truth: a retuned table must not change what a
		// switch hands back. This is the "改价前的已支付金额" rule, checked without a
		// world so it cannot be masked by an in-game path.
		int refund = CharacterSwitch.spentSkillPoints(Map.of("aya_active", 1, "mmj_active", 1),
				Map.of("aya_active", 5));
		assertEquals(6, refund, "5 recorded plus 1 from the table for the unrecorded skill");

		// A zero or negative recorded amount is not a payment: it must not erase the
		// cost of a skill the save says was unlocked.
		assertEquals(1, CharacterSwitch.spentSkillPoints(Map.of("aya_active", 1), Map.of("aya_active", 0)));
		assertEquals(1, CharacterSwitch.spentSkillPoints(Map.of("aya_active", 1), Map.of("aya_active", -4)));
	}
}
