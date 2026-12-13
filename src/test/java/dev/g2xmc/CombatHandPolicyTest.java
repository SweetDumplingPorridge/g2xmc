package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import dev.g2xmc.combat.CombatHandPolicy;
import dev.g2xmc.combat.CombatHandPolicy.Stance;
import dev.g2xmc.combat.CombatInteractionPolicy;

/**
 * The hand and hotbar rules of combat mode (PLAN §8.1, DECISIONS D67).
 *
 * <p>Pure function tests on purpose: the whole point of
 * {@link CombatHandPolicy} is that the server and the client reach the same
 * verdict without a world, so the truth table has to be pinned somewhere that
 * needs no game bootstrap. Block states come from {@link Blocks}, whose static
 * fields are plain objects and need no registry.
 */
class CombatHandPolicyTest {
	@Test
	void stanceFollowsTheCombatFlagAndTheActiveSlot() {
		assertTrue(CombatHandPolicy.stance(false, 0) == Stance.NORMAL);
		assertTrue(CombatHandPolicy.stance(false, -1) == Stance.NORMAL,
				"out of combat there is no such thing as a sheathed stance");
		assertTrue(CombatHandPolicy.stance(true, 0) == Stance.COMBAT_DRAWN);
		assertTrue(CombatHandPolicy.stance(true, 3) == Stance.COMBAT_DRAWN);
		assertTrue(CombatHandPolicy.stance(true, -1) == Stance.COMBAT_HOLSTERED);
	}

	@Test
	void theHotbarIsHiddenInBothCombatStances() {
		assertFalse(CombatHandPolicy.hidesHotbar(Stance.NORMAL));
		assertTrue(CombatHandPolicy.hidesHotbar(Stance.COMBAT_DRAWN));
		assertTrue(CombatHandPolicy.hidesHotbar(Stance.COMBAT_HOLSTERED),
				"a sheathed player still cannot pick a hotbar item");
	}

	@Test
	void handActionsAreOnlyAllowedOutOfCombat() {
		for (Stance stance : new Stance[] { Stance.COMBAT_DRAWN, Stance.COMBAT_HOLSTERED }) {
			assertFalse(CombatHandPolicy.allowsHotbarSwitch(stance), "hotbar switch: " + stance);
			assertFalse(CombatHandPolicy.allowsItemUse(stance), "item use: " + stance);
			assertFalse(CombatHandPolicy.allowsEntityAttack(stance), "entity attack: " + stance);
			assertFalse(CombatHandPolicy.allowsDrop(stance), "drop: " + stance);
		}
		assertTrue(CombatHandPolicy.allowsHotbarSwitch(Stance.NORMAL));
		assertTrue(CombatHandPolicy.allowsItemUse(Stance.NORMAL));
		assertTrue(CombatHandPolicy.allowsEntityAttack(Stance.NORMAL));
		assertTrue(CombatHandPolicy.allowsDrop(Stance.NORMAL));
	}

	/**
	 * Sheathing restores <em>block</em> interaction only, never hand attacks.
	 *
	 * <p>PLAN §8.1 says "only guns and melee in hand", so a sheathed player can
	 * still not punch a mob. That asymmetry with devices is deliberate and this
	 * test exists because a review read it as an oversight: it fails if someone
	 * "fixes" {@code allowsEntityAttack} to follow the device rule.
	 */
	@Test
	void sheathingDoesNotRestoreHandAttacks() {
		assertFalse(CombatInteractionPolicy.refuses(Stance.COMBAT_HOLSTERED,
				CombatInteractionPolicy.Action.USE, true),
				"sanity: a device is allowed again while sheathed");
		assertFalse(CombatHandPolicy.allowsEntityAttack(Stance.COMBAT_HOLSTERED),
				"a sheathed player must still not attack entities by hand");
		assertFalse(CombatHandPolicy.allowsItemUse(Stance.COMBAT_HOLSTERED),
				"nor use items: only the melee key and the guns are combat actions");
		assertFalse(CombatHandPolicy.allowsHotbarSwitch(Stance.COMBAT_HOLSTERED),
				"nor switch hotbar slots");
		assertFalse(CombatHandPolicy.allowsDrop(Stance.COMBAT_HOLSTERED),
				"nor drop items");
	}

	/**
	 * Sheathing is the escape hatch: a device comes back, a work station does not,
	 * and nothing becomes breakable in either case.
	 *
	 * <p>Uses the entity-free overload because {@code Blocks} needs a registry
	 * bootstrap this test source set deliberately does not start.
	 */
	@Test
	void sheathingRestoresDevicesButNotWorkStationsOrBreaking() {
		// Drawn: the world is off limits entirely, devices included.
		assertTrue(CombatInteractionPolicy.refuses(Stance.COMBAT_DRAWN,
				CombatInteractionPolicy.Action.USE, true),
				"a drawn weapon refuses even a device");

		// Sheathed: the device whitelist is back, work stations are still closed.
		assertFalse(CombatInteractionPolicy.refuses(Stance.COMBAT_HOLSTERED,
				CombatInteractionPolicy.Action.USE, true),
				"sheathing must give a device back");
		assertTrue(CombatInteractionPolicy.refuses(Stance.COMBAT_HOLSTERED,
				CombatInteractionPolicy.Action.USE, false),
				"sheathing must not reopen a work station");

		// Breaking is refused everywhere.
		assertTrue(CombatInteractionPolicy.refuses(Stance.COMBAT_DRAWN,
				CombatInteractionPolicy.Action.ATTACK, true));
		assertTrue(CombatInteractionPolicy.refuses(Stance.COMBAT_HOLSTERED,
				CombatInteractionPolicy.Action.ATTACK, true),
				"a sheathed player must still not break a device");
	}

	/**
	 * The number-key guard of issue #55, which composes the switch rule and the exemption.
	 *
	 * <p>{@code Minecraft#handleKeybinds} calls {@code Inventory#setSelectedSlot}
	 * itself, so the client has to swallow the click. This pins the composed
	 * decision, including the two ways it must stay out of the way: out of combat
	 * the number keys keep working, and an exempt player (creative/spectator, or an
	 * unknown game mode) is never refused.
	 */
	@Test
	void theNumberKeyGuardOnlyRefusesManagedPlayersInCombat() {
		for (Stance stance : new Stance[] { Stance.COMBAT_DRAWN, Stance.COMBAT_HOLSTERED }) {
			assertTrue(CombatHandPolicy.refusesHotbarSwitch(true, stance),
					"a managed combat player must not switch slots by number key: " + stance);
			assertFalse(CombatHandPolicy.refusesHotbarSwitch(false, stance),
					"an unmanaged player is never refused, combat or not: " + stance);
		}
		assertFalse(CombatHandPolicy.refusesHotbarSwitch(true, Stance.NORMAL),
				"out of combat the number keys must still move the held slot");
		assertFalse(CombatHandPolicy.refusesHotbarSwitch(false, Stance.NORMAL));
	}

	@Test
	void outOfCombatNothingIsRefused() {
		assertFalse(CombatInteractionPolicy.refuses(Stance.NORMAL,
				CombatInteractionPolicy.Action.USE, false));
		assertFalse(CombatInteractionPolicy.refuses(Stance.NORMAL,
				CombatInteractionPolicy.Action.ATTACK, false));
	}

	/**
	 * Who the combat rules manage, including the client's "mode not known yet" case.
	 *
	 * <p>{@code Player#gameMode()} is {@code @Nullable}; {@code AbstractClientPlayer}
	 * returns null during the first ticks of a login or respawn. Unknown is treated as
	 * <em>not</em> managed, so the client does not refuse interactions in a window
	 * where it cannot know better — the server still decides with the real mode.
	 */
	@Test
	void onlySurvivalAndAdventureAreManaged() {
		assertTrue(CombatHandPolicy.isManagedMode(net.minecraft.world.level.GameType.SURVIVAL));
		assertTrue(CombatHandPolicy.isManagedMode(net.minecraft.world.level.GameType.ADVENTURE));
		assertFalse(CombatHandPolicy.isManagedMode(net.minecraft.world.level.GameType.CREATIVE));
		assertFalse(CombatHandPolicy.isManagedMode(net.minecraft.world.level.GameType.SPECTATOR));
		assertFalse(CombatHandPolicy.isManagedMode(null),
				"an unknown mode must not be treated as managed");
	}
}
