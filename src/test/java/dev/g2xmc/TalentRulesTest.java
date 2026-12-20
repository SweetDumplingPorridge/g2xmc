package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.TalentDefinition;
import dev.g2xmc.talent.TalentModifiers;
import dev.g2xmc.talent.TalentRules;
import org.junit.jupiter.api.Test;

/**
 * Locks the talent tree's structure, rule thresholds and the decoded effect data
 * against the original table (see {@code tools/gameplay/decoded/TALENTS-REPORT.md}).
 */
class TalentRulesTest {

	@Test
	void tableHas123RealNodesInTheDocumentedShape() {
		// 125 rows exist in the dump; rows 124/125 are SDK probes and are excluded
		// by the generator. The count is asserted here so a regression that lets
		// them back in fails loudly.
		assertEquals(123, GameplayData.talents().size());
		int[] perCategory = new int[4];
		for (TalentDefinition def : GameplayData.talents().values()) {
			switch (def.category()) {
				case "special" -> perCategory[0]++;
				case "battle" -> perCategory[1]++;
				case "survival" -> perCategory[2]++;
				case "support" -> perCategory[3]++;
				default -> throw new AssertionError("unknown category " + def.category());
			}
			assertTrue(def.layer() >= 1 && def.layer() <= TalentRules.LAYERS,
					def.id() + " has an out-of-range layer " + def.layer());
			assertTrue(def.number() >= 1 && def.number() <= 123,
					def.id() + " has a probe row number " + def.number());
		}
		assertEquals(java.util.List.of(30, 31, 31, 31),
				java.util.Arrays.stream(perCategory).boxed().toList(),
				"special 30, battle/survival/support 31");
	}

	@Test
	void everyCategoryHasThreeNodesPerLayerAndOneInLayerEleven() {
		for (String category : new String[] { "special", "battle", "survival", "support" }) {
			int[] perLayer = new int[TalentRules.LAYERS + 1];
			for (TalentDefinition def : GameplayData.talents().values()) {
				if (def.category().equals(category)) {
					perLayer[def.layer()]++;
				}
			}
			for (int layer = 1; layer <= 10; layer++) {
				assertEquals(3, perLayer[layer], category + " layer " + layer + " must hold 3 nodes");
			}
			// 内容清单 §4.2: only battle/survival/support have a layer-11 node.
			int expectedLayer11 = "special".equals(category) ? 0 : 1;
			assertEquals(expectedLayer11, perLayer[11],
					category + " layer 11 node count must match the content list");
		}
	}

	@Test
	void thirtyThreeNodesAreSingleLevelAsDecoded() {
		int oneLevel = 0;
		for (TalentDefinition def : GameplayData.talents().values()) {
			if (TalentRules.isSingleLevel(def.maxLevel())) {
				oneLevel++;
			} else {
				assertEquals(3, def.maxLevel(), def.id() + " must be level 3");
			}
		}
		assertEquals(33, oneLevel, "the original table marks exactly 33 nodes as 1-level");
		// The decoded set is the 30 special nodes plus the three layer-11 nodes.
		for (String id : new String[] { "battle_121", "support_123", "survival_122" }) {
			assertEquals(1, GameplayData.talent(id).maxLevel(), id + " is a layer-11 node (1 level)");
		}
	}

	@Test
	void specialEndsAtLayerTenAndAllNodesAreSingleLevel() {
		int count = 0;
		int highestLayer = 0;
		for (TalentDefinition def : GameplayData.talents().values()) {
			if (!def.category().equals("special")) {
				continue;
			}
			count++;
			highestLayer = Math.max(highestLayer, def.layer());
			assertTrue(TalentRules.isSingleLevel(def.maxLevel()), def.id() + " must be single-level");
			assertFalse(TalentRules.isAutoLayer(def.layer()), def.id() + " must not be automatic");
		}
		assertEquals(30, count, "special has exactly 30 decoded nodes");
		assertEquals(10, highestLayer, "special ends at layer 10; layer 11 is not invented");
	}

	@Test
	void automaticNodesAreExactlyTheThreeDecodedLayerElevenNodes() {
		java.util.List<String> ids = new java.util.ArrayList<>();
		for (TalentDefinition def : GameplayData.talents().values()) {
			if (!TalentRules.isAutoLayer(def.layer())) {
				continue;
			}
			ids.add(def.id());
			assertTrue(TalentRules.isSingleLevel(def.maxLevel()), def.id() + " must be single-level");
		}
		ids.sort(String::compareTo);
		assertEquals(java.util.List.of("battle_121", "support_123", "survival_122"), ids);
		assertTrue(TalentRules.isAutoLayer(11));
		assertFalse(TalentRules.isAutoLayer(10));
		assertFalse(TalentRules.isSingleLevel(3));
	}

	@Test
	void decodedEffectsMatchTheOriginalGainValues() {
		int withEffects = 0;
		for (TalentDefinition def : GameplayData.talents().values()) {
			if (def.hasDecodedEffects()) {
				withEffects++;
			}
			for (TalentDefinition.Effect effect : def.effects()) {
				assertFalse(effect.stat().isBlank(), def.id() + " has a blank effect stat");
				assertTrue(effect.perLevel() != 0.0, def.id() + " has a zero gain");
			}
		}
		// 40 stat-only + 19 stat+script rows carry data-driven gains.
		assertEquals(59, withEffects, "the dump has 59 rows with numeric gains");

		// Spot-check two decoded rows against the original numbers:
		// battle_005 = 基础弹道意识, +5%/level effective range.
		TalentDefinition range = GameplayData.talent("battle_005");
		assertEquals("s12_shooting_range_gain", range.effects().get(0).stat());
		assertEquals(0.05, range.effects().get(0).perLevel(), 1e-6);
		assertTrue(range.effects().get(0).isPercent());
		assertEquals(0.15, range.effects().get(0).atLevel(3), 1e-6);

		// support_011 = 基础射击训练, -2%/level recoil (a reduction).
		TalentDefinition recoil = GameplayData.talent("support_011");
		assertEquals(-0.02, recoil.effects().get(0).perLevel(), 1e-6);
	}

	@Test
	void scriptOnlyNodesCarryNoFabricatedNumbers() {
		int scriptOnly = 0;
		for (TalentDefinition def : GameplayData.talents().values()) {
			if (def.scriptDriven() && !def.hasDecodedEffects()) {
				scriptOnly++;
				assertTrue(def.effects().isEmpty(),
						def.id() + " is script-driven and must not claim numeric effects");
			}
		}
		assertEquals(64, scriptOnly, "64 rows implement their effect in blueprint bytecode");
	}

	@Test
	void prerequisitesMatchTheDecodedChains() {
		Map<String, String> expected = Map.of(
				"battle_064", "battle_004",
				"battle_065", "battle_005",
				"survival_067", "survival_007",
				"survival_068", "survival_008",
				"support_070", "support_010",
				"support_071", "support_011");
		for (Map.Entry<String, String> entry : expected.entrySet()) {
			TalentDefinition def = GameplayData.talent(entry.getKey());
			assertNotNull(def, entry.getKey() + " missing");
			assertNotNull(def.prerequisite(), entry.getKey() + " lost its prerequisite");
			assertEquals(entry.getValue(), def.prerequisite().talentId());
			assertEquals(3, def.prerequisite().level(), "all decoded chains require level 3");
		}
		int total = 0;
		for (TalentDefinition def : GameplayData.talents().values()) {
			if (def.prerequisite() != null) {
				total++;
			}
		}
		assertEquals(6, total, "the original table has 6 prerequisite rows");
	}

	@Test
	void unrelatedNodesHaveNoPrerequisite() {
		assertNull(GameplayData.talent("battle_005").prerequisite());
		assertNull(GameplayData.talent("special_001").prerequisite());
	}

	@Test
	void layerThresholdsFollowThreePointsPerLayer() {
		assertEquals(0, TalentRules.pointsRequiredForLayer(1));
		assertEquals(3, TalentRules.pointsRequiredForLayer(2));
		assertEquals(9, TalentRules.pointsRequiredForLayer(4));
		assertEquals(27, TalentRules.pointsRequiredForLayer(10));
		assertEquals(TalentRules.LAYER_11_POINTS, TalentRules.pointsRequiredForLayer(11));
	}

	@Test
	void layerIsLockedUntilEnoughPointsAreSpent() {
		assertTrue(TalentRules.layerUnlocked(1, 0));
		assertFalse(TalentRules.layerUnlocked(2, 2));
		assertTrue(TalentRules.layerUnlocked(2, 3));
		assertFalse(TalentRules.layerUnlocked(4, 8));
		assertTrue(TalentRules.layerUnlocked(4, 9));
	}

	@Test
	void layerElevenIsAutoGrantedAtFiftyOnePoints() {
		assertFalse(TalentRules.isAutoNode(11, 50));
		assertTrue(TalentRules.isAutoNode(11, 51));
		assertFalse(TalentRules.isAutoNode(10, 51), "only layer 11 is the auto node");
		assertFalse(TalentRules.canLevelUp(11, 3, 0, 99, 51));
	}

	@Test
	void spendingRequiresPointsAndAReachableLayer() {
		assertFalse(TalentRules.canLevelUp(1, 3, 0, 0, 0));
		assertTrue(TalentRules.canLevelUp(1, 3, 0, 1, 0));
		assertFalse(TalentRules.canLevelUp(2, 3, 0, 1, 2));
		assertTrue(TalentRules.canLevelUp(2, 3, 0, 1, 3));
		assertTrue(TalentRules.canLevelUp(1, 3, 2, 9, 10));
		assertFalse(TalentRules.canLevelUp(1, 3, 3, 9, 10), "max level caps spending");
	}

	@Test
	void prerequisiteRuleChecksTheResolvedLevel() {
		Map<String, Integer> levels = Map.of("battle_004", 2);
		java.util.function.ToIntFunction<String> levelOf = id -> levels.getOrDefault(id, 0);
		assertFalse(TalentRules.prerequisiteMet("battle_004", 3, levelOf));
		assertTrue(TalentRules.prerequisiteMet("battle_004", 2, levelOf));
		assertTrue(TalentRules.prerequisiteMet(null, 3, levelOf), "no prerequisite always passes");
	}

	@Test
	void refusalNamesTheFirstBlockingReason() {
		// The server, the command listing and the client screen all read this one
		// function, so the order is part of the contract.
		assertEquals(TalentRules.Refusal.ALLOWED, TalentRules.refusal(1, 3, 0, 1, 0, true));
		assertEquals(TalentRules.Refusal.MAXED, TalentRules.refusal(1, 3, 3, 9, 0, true));
		assertEquals(TalentRules.Refusal.MAXED, TalentRules.refusal(1, 3, 3, 0, 0, true),
				"a maxed node reports MAXED, not NO_POINTS");
		assertEquals(TalentRules.Refusal.NO_POINTS, TalentRules.refusal(1, 3, 0, 0, 0, true));
		assertEquals(TalentRules.Refusal.LAYER_LOCKED, TalentRules.refusal(2, 3, 0, 9, 0, true));
		assertEquals(TalentRules.Refusal.PREREQUISITE, TalentRules.refusal(1, 3, 0, 9, 0, false));
		assertEquals(TalentRules.Refusal.AUTO_NODE, TalentRules.refusal(11, 1, 0, 9, 51, true),
				"the 51-point node is granted, never sold");
	}

	@Test
	void autoGrantIsIdempotentAndNeverCharged() {
		assertFalse(TalentRules.shouldGrantAuto(11, 0, 50));
		assertTrue(TalentRules.shouldGrantAuto(11, 0, 51));
		assertFalse(TalentRules.shouldGrantAuto(11, 1, 51), "an already granted node is left alone");
		assertFalse(TalentRules.shouldGrantAuto(10, 0, 51), "only layer 11 is automatic");
	}

	@Test
	void grantedAutoNodesDoNotCountAsSpentPoints() {
		Map<String, Integer> levels = Map.of("normal_a", 3, "normal_b", 2, "auto", 1);
		Map<String, String> categoryOf = Map.of("normal_a", "battle", "normal_b", "battle", "auto", "battle");
		java.util.function.ToIntFunction<String> layerOf = id -> "auto".equals(id) ? TalentRules.LAYERS : 1;
		assertEquals(5, TalentRules.categoryPoints(levels, "battle", categoryOf, layerOf),
				"the granted node must not inflate the spend count to 6");
		assertEquals(5, TalentRules.categoryPoints(levels, null, categoryOf, layerOf),
				"a null category sums them all");
		assertEquals(0, TalentRules.categoryPoints(levels, "support", categoryOf, layerOf));
	}

	@Test
	void fiftyOnePointsGrantTheLayerElevenNodeOnceAndItsEffectApplies() {
		dev.g2xmc.player.CharacterState state = new dev.g2xmc.player.CharacterState();
		fillCategory(state, "battle", TalentRules.LAYER_11_POINTS);
		assertEquals(TalentRules.LAYER_11_POINTS, dev.g2xmc.talent.TalentProgression.categoryPoints(state, "battle"));
		assertEquals(0, state.talentLevel("battle_121"), "nothing is granted below the threshold");

		double before = TalentModifiers.forCharacter(state)
				.getOrDefault(TalentModifiers.Channel.GUN_DAMAGE, 0.0);
		var granted = dev.g2xmc.talent.TalentProgression.grantAutoNodes(state);
		assertEquals(java.util.List.of("battle_121"),
				granted.stream().map(TalentDefinition::id).toList(),
				"only the battle layer-11 node is earned here");
		assertEquals(1, state.talentLevel("battle_121"));
		assertEquals(0, state.skillPoints, "the auto node must not be charged");
		assertEquals(TalentRules.LAYER_11_POINTS,
				dev.g2xmc.talent.TalentProgression.categoryPoints(state, "battle"),
				"a granted node is not a spent point");

		// The decoded effect has to reach a real channel, otherwise the grant is
		// cosmetic and the 51-point threshold means nothing.
		double after = TalentModifiers.forCharacter(state)
				.getOrDefault(TalentModifiers.Channel.GUN_DAMAGE, 0.0);
		assertEquals(0.075, after - before, 1e-9, "battle_121 must add its +7.5% gun damage");

		// Save/load: the level is already recorded, so a second normalisation is a
		// no-op and the spend count stays at 51 instead of drifting to 52.
		dev.g2xmc.player.CharacterState reloaded = state.copy();
		assertTrue(dev.g2xmc.talent.TalentProgression.grantAutoNodes(reloaded).isEmpty(),
				"a reload must not grant the node a second time");
		assertEquals(TalentRules.LAYER_11_POINTS,
				dev.g2xmc.talent.TalentProgression.categoryPoints(reloaded, "battle"));
		assertEquals(0, reloaded.skillPoints, "a reload must not charge for the node");
	}

	/** Writes levels into one category, bottom layers first, until {@code target} points are in. */
	private static void fillCategory(dev.g2xmc.player.CharacterState state, String category, int target) {
		java.util.List<TalentDefinition> nodes = new java.util.ArrayList<>();
		for (TalentDefinition def : GameplayData.talents().values()) {
			if (def.category().equals(category) && def.layer() < TalentRules.LAYERS) {
				nodes.add(def);
			}
		}
		nodes.sort(java.util.Comparator.comparingInt(TalentDefinition::layer)
				.thenComparingInt(TalentDefinition::number));
		int spent = 0;
		for (TalentDefinition def : nodes) {
			while (spent < target && state.talentLevel(def.id()) < def.maxLevel()) {
				state.talents.merge(def.id(), 1, Integer::sum);
				spent++;
			}
			if (spent >= target) {
				return;
			}
		}
		throw new AssertionError("could not reach " + target + " points in " + category);
	}

	@Test
	void onlyChannelsWithARealEffectAreMapped() {
		// Most decoded keys describe G2 systems Minecraft does not have; they must
		// not be silently treated as supported.
		assertTrue(TalentModifiers.isSupported("s01_movement_speed_gain"));
		assertTrue(TalentModifiers.isSupported("s12_shooting_DMG_gain"));
		assertTrue(TalentModifiers.isSupported("s13_melee_DMG_gain"));
		assertFalse(TalentModifiers.isSupported("s05_shield_DEF_gun_gain"),
				"shield defence has no Minecraft channel yet");
		assertFalse(TalentModifiers.isSupported("S19_ammo_max_gain"),
				"magazine capacity needs a client-sync change before it can apply");
	}

	@Test
	void scalingAppliesTheBonusOnceAndNeverGoesNegative() {
		assertEquals(105.0, TalentModifiers.scale(100.0, 0.05), 1e-9);
		assertEquals(85.0, TalentModifiers.scale(100.0, -0.15), 1e-9);
		assertEquals(0.0, TalentModifiers.scale(100.0, -2.0), 1e-9, "clamped at zero");
		assertEquals(21, TalentModifiers.scaleCount(20, 0.05));
		assertEquals(1, TalentModifiers.scaleCount(1, -0.9), "a count never drops below 1");
	}
}
