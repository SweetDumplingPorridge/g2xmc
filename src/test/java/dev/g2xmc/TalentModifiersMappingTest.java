package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.TalentDefinition;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.stats.StatChannel;
import dev.g2xmc.talent.TalentModifiers;
import dev.g2xmc.talent.TalentScriptChannel;
import org.junit.jupiter.api.Test;

class TalentModifiersMappingTest {
	@Test
	void actionEffectsRequireTheExactKeyAndRespectLevelCaps() {
		CharacterState state = new CharacterState();
		state.talents.put("battle_004", 99);
		state.talents.put("survival_019", 1);
		state.talents.put("support_012", 2);
		state.talents.put("support_123", 1);
		assertEquals(-0.15, TalentModifiers.effect(state, "s13_melee_cost_gain%"), 1e-9);
		assertEquals(-0.05, TalentModifiers.effect(state, "s13_rolling_cost_gain%"), 1e-9);
		assertEquals(0.0, TalentModifiers.effect(state, "s13_rolling_cost_gain"));
		assertEquals(0.0, TalentModifiers.value(state, StatChannel.STAMINA_COST_PERCENT));
		assertEquals(0.28, TalentModifiers.effect(state, "S19_ammo_pack_gain%"), 1e-9);
		assertEquals(0.0, TalentModifiers.effect(new CharacterState(), "S19_ammo_pack_gain%"));
	}

	@Test
	void percentAndAbsoluteUseSeparateChannelsWhenTheKeyIsShared() {
		TalentDefinition.Effect percent = new TalentDefinition.Effect(
				"s07_resistence_gain%", "s07_resistence_gain", "percent", 0.05);
		TalentDefinition.Effect absolute = new TalentDefinition.Effect(
				"s07_resistence_gain", "s07_resistence_gain", "absolute", 10.0);

		assertEquals(StatChannel.PAIN_MAX_PERCENT, TalentModifiers.channelFor(percent));
		assertEquals(StatChannel.PAIN_MAX_FLAT, TalentModifiers.channelFor(absolute));
	}

	@Test
	void allRealDecodedEffectsWithARouteResolveToAChannel() {
		for (TalentDefinition def : GameplayData.talents().values()) {
			for (TalentDefinition.Effect effect : def.effects()) {
				if (TalentModifiers.channelFor(effect) != null) {
					assertTrue(TalentModifiers.isMapped(effect.stat()), def.id());
				}
			}
		}
	}

	@Test
	void decodedEffectsSumMeansNotProducts() {
		CharacterState state = new CharacterState();
		state.talents.put("support_011", 3);
		state.talents.put("battle_005", 3);

		assertEquals(-0.06,
				TalentModifiers.value(state, StatChannel.RECOIL_PERCENT), 1e-9);
		assertEquals(0.15,
				TalentModifiers.value(state, StatChannel.GUN_RANGE_PERCENT), 1e-9);
	}

	@Test
	void scriptBridgeIsExplicitAndEmptyByDefault() {
		CharacterState state = new CharacterState();
		assertEquals(Map.of(), TalentModifiers.forCharacter(state));
		assertEquals(0.0,
				TalentModifiers.value(state, StatChannel.GUN_DAMAGE_PERCENT), 1e-9);

		TalentScriptChannel bridge = ignored ->
				Map.of(StatChannel.GUN_DAMAGE_PERCENT, 0.20);
		assertEquals(0.20, TalentModifiers.value(
				state, StatChannel.GUN_DAMAGE_PERCENT, bridge), 1e-9);
		assertEquals(0.0, TalentModifiers.value(
				state, StatChannel.GUN_DAMAGE_PERCENT), 1e-9);
	}

	@Test
	void nonFiniteScriptValuesAreIgnored() {
		CharacterState state = new CharacterState();
		TalentScriptChannel bridge = ignored -> Map.of(
				StatChannel.GUN_DAMAGE_PERCENT, Double.NaN,
				StatChannel.RECOIL_PERCENT, 0.10);

		assertEquals(0.0, TalentModifiers.value(
				state, StatChannel.GUN_DAMAGE_PERCENT, bridge), 1e-9);
		assertEquals(0.10, TalentModifiers.value(
				state, StatChannel.RECOIL_PERCENT, bridge), 1e-9);
	}

	@Test
	void unroutedKeysDoNotFabricateValues() {
		assertFalse(TalentModifiers.isMapped("s05_shield_DEF_gun_gain"));
		assertNull(TalentModifiers.channelFor(new TalentDefinition.Effect(
				"s05_shield_DEF_gun_gain%", "s05_shield_DEF_gun_gain", "percent", 0.05)));
	}

	@Test
	void tableUnitsAndConditionalChannels() {
		var state = new CharacterState();
		for (String id : java.util.List.of("survival_044", "support_059", "survival_091",
				"survival_080", "survival_009", "special_073")) {
			state.talents.put(id, 1);
		}
		var totals = TalentModifiers.forCharacter(state);
		assertEquals(75 * 20.0 / 1410, totals.get(StatChannel.MAX_HEALTH_FLAT), 1e-9);
		assertEquals(-0.12, totals.get(StatChannel.MAX_HEALTH_PERCENT), 1e-9);
		assertEquals(50 * 20.0 / 1410, totals.get(StatChannel.PAIN_MAX_FLAT), 1e-9);
		assertEquals(-0.2, totals.get(StatChannel.SHIELD_RESET_DELAY_FLAT), 1e-9);
		assertEquals(-0.2, totals.get(StatChannel.STAMINA_RESET_DELAY_FLAT), 1e-9);
		assertEquals(0.05, totals.get(StatChannel.STAMINA_REGEN_PERCENT), 1e-9);
		assertFalse(totals.containsKey(StatChannel.STAMINA_RESET_FLAT));
		assertFalse(totals.containsKey(StatChannel.SHIELD_FLAT));
		totals.forEach((channel, value) -> assertEquals(value, TalentModifiers.value(state, channel), 1e-9));
	}
}
