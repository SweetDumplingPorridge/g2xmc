package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import dev.g2xmc.combat.FireRateGate;
import org.junit.jupiter.api.Test;

/**
 * Pure logic of the P1 combat module that does not touch a game bootstrap.
 *
 * <p>{@code WeaponLoadout} and {@code CombatInteractionPolicy} need real
 * {@code ItemStack}/{@code BlockState} instances, so they are exercised by
 * {@code SliceGameTest} instead: this project's unit tests deliberately stay
 * classloader-clean (no registry bootstrap), which is what keeps them fast.
 */
class CombatModuleTest {

	@Test
	void fireGateEnforcesPerSlotCooldown() {
		UUID player = UUID.randomUUID();
		long t = 1000L;

		assertTrue(FireRateGate.tryFire(player, t, 0, 6), "first shot should pass");
		assertFalse(FireRateGate.tryFire(player, t, 0, 6), "same tick must be refused");
		assertFalse(FireRateGate.tryFire(player, t + 5, 0, 6), "5 < 6 ticks must be refused");
		assertTrue(FireRateGate.tryFire(player, t + 6, 0, 6), "cooldown must expire exactly on time");

		assertTrue(FireRateGate.tryFire(player, t, 1, 6), "slots must have independent gates");
		assertFalse(FireRateGate.tryFire(player, t, 1, 6));
		FireRateGate.clear(player);
	}

	@Test
	void fireGateNeverAllowsZeroCooldown() {
		UUID player = UUID.randomUUID();
		assertTrue(FireRateGate.tryFire(player, 0L, 0, 0));
		assertFalse(FireRateGate.tryFire(player, 0L, 0, 0),
				"a 0-tick fire rate must be clamped to 1 tick, not allow infinite shots");
		FireRateGate.clear(player);
	}

	@Test
	void fireGateClearsPerPlayer() {
		UUID player = UUID.randomUUID();
		FireRateGate.tryFire(player, 0L, 0, 40);
		FireRateGate.clear(player);
		assertTrue(FireRateGate.tryFire(player, 0L, 0, 40), "a cleared gate must be ready again");
	}

	@Test
	void unknownCharacterIdFailsLoudly() {
		IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
				() -> dev.g2xmc.character.Characters.of("no_such_character"));
		assertTrue(error.getMessage().contains("no_such_character"));
	}
}
