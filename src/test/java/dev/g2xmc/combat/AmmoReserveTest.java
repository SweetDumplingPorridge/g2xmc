package dev.g2xmc.combat;
import dev.g2xmc.data.AmmoPressRules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AmmoReserveTest {
	@Test
	void allEightKindsAreSeparateAndCappedIndividually() {
		AmmoReserve reserve = AmmoReserve.EMPTY;
		for (AmmoKind kind : AmmoKind.values()) {
			reserve = reserve.add(kind, 7, 10);
		}
		for (AmmoKind kind : AmmoKind.values()) {
			assertEquals(7, reserve.count(kind), kind.id());
		}
		reserve = reserve.add(AmmoKind.AP, 99, 10);
		assertEquals(10, reserve.count(AmmoKind.AP));
		assertEquals(7, reserve.count(AmmoKind.LIGHT));
	}

	@Test
	void withdrawalIsAllOrNothingAndKeepsOtherKinds() {
		AmmoReserve reserve = AmmoReserve.EMPTY
				.withCount(AmmoKind.HP, 4)
				.withCount(AmmoKind.FIRE, 2);
		assertNull(reserve.withdraw(AmmoKind.HP, 5));
		AmmoReserve after = reserve.withdraw(AmmoKind.HP, 3);
		assertEquals(1, after.count(AmmoKind.HP));
		assertEquals(2, after.count(AmmoKind.FIRE));
	}

	@Test
	void legacySingleValueMigratesOnlyIntoDefaultKind() {
		AmmoReserve migrated = AmmoReserve.legacy(48, AmmoKind.AP);
		assertEquals(AmmoKind.AP, migrated.active());
		assertEquals(48, migrated.count(AmmoKind.AP));
		for (AmmoKind kind : AmmoKind.values()) {
			if (kind != AmmoKind.AP) {
				assertEquals(0, migrated.count(kind));
			}
		}
	}

	@Test
	void activeSelectionDoesNotMergeCounts() {
		AmmoReserve reserve = AmmoReserve.EMPTY
				.withCount(AmmoKind.LIGHT, 12)
				.withCount(AmmoKind.DAM, 5)
				.withActive(AmmoKind.DAM);
		assertEquals(5, reserve.count(reserve.active()));
		assertEquals(12, reserve.count(AmmoKind.LIGHT));
	}

	@Test
	void tableAndCodec() {
		var reserve = AmmoReserve.EMPTY.add(AmmoKind.AP, 42, 100).withActive(AmmoKind.AP);
		var ops = com.mojang.serialization.JsonOps.INSTANCE;
		assertEquals(reserve, AmmoReserve.CODEC.parse(ops, AmmoReserve.CODEC.encodeStart(ops, reserve).getOrThrow()).getOrThrow());
		assertEquals(15, AmmoPressRules.cost("ar", AmmoKind.AP, 6, 0));
		assertEquals(12, AmmoPressRules.cost("ar", AmmoKind.AP, 6, 4));
		assertEquals(0, AmmoPressRules.cost("camera", AmmoKind.DEF, 6, 4));
		for (String gun : dev.g2xmc.data.GameplayData.weapons().keySet()) {
			for (var kind : AmmoKind.values()) {
				int cost = AmmoPressRules.cost(gun, kind, 500, 4);
				if (cost > 0) assertTrue(cost > AmmoPressRules.refund(kind, 500));
			}
		}
	}
}
