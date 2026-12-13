package dev.g2xmc.combat;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;

/**
 * What the player is allowed to do with their hands, as a pure function.
 *
 * <p>PLAN §8.1 (2026-12-07) draws the line at the weapon: while a weapon is out,
 * combat mode owns the hotbar and the world — no item use, no block placement or
 * breaking, no hand attacks, no slot changes, no drops. Putting the weapon away
 * gives back <em>block</em> interaction with the device whitelist; it does
 * <b>not</b> give back hand attacks, because the mode is "only guns and melee".
 *
 * <p>Nothing here touches a level, so the whole truth table is unit-testable and
 * the server and client share one answer instead of keeping two copies. The one
 * reported check that needs a live player, {@link #isManagedPlayer}, takes a
 * {@link Player} so both sides can call it — creative and spectator builds must
 * keep working, and the client used to forget that check while the server had it.
 */
public final class CombatHandPolicy {
	private CombatHandPolicy() {
	}

	/**
	 * The three states the rule distinguishes.
	 *
	 * <p>{@link #NORMAL} is out of combat entirely. The other two only exist while
	 * combat mode is on: {@link #DRAWN} means a weapon slot is active,
	 * {@link #HOLSTERED} means every weapon is put away.
	 */
	public enum Stance {
		NORMAL,
		COMBAT_DRAWN,
		COMBAT_HOLSTERED
	}

	/** Resolves the stance from the two server-side facts. */
	public static Stance stance(boolean combatActive, int activeSlot) {
		if (!combatActive) {
			return Stance.NORMAL;
		}
		return activeSlot < 0 ? Stance.COMBAT_HOLSTERED : Stance.COMBAT_DRAWN;
	}

	/**
	 * Whether combat rules apply to this player at all.
	 *
	 * <p>Creative and spectator building must keep working: the Fabric callbacks
	 * fire before vanilla's own game-mode check, so every listener has to ask. This
	 * lives here rather than being repeated per callback because the two sides
	 * drifted — the server exempted creative/spectator and the client did not, which
	 * made a creative player unable to place anything in combat mode.
	 *
	 * <p><b>Unknown game mode means "not managed".</b> {@code gameMode()} is
	 * {@code @Nullable} on the client: {@code AbstractClientPlayer} returns null
	 * while the {@code PlayerInfo} is not there yet (the first ticks of a login or
	 * respawn). Treating that as managed would refuse interactions during a window
	 * where the client cannot know the player's mode; letting it through can only
	 * cost a client-side prediction that the server then judges with the real mode,
	 * so the asymmetry is the safe way round.
	 */
	public static boolean isManagedPlayer(Player player) {
		return isManagedMode(player.gameMode());
	}

	/**
	 * The pure half of {@link #isManagedPlayer}, so the truth table can be pinned
	 * without a player.
	 *
	 * @param mode the player's game mode, or {@code null} when the client does not
	 *             know it yet
	 * @return {@code true} only for survival and adventure
	 */
	public static boolean isManagedMode(GameType mode) {
		return mode != null && mode != GameType.CREATIVE && mode != GameType.SPECTATOR;
	}

	/**
	 * Whether the vanilla hotbar must be hidden.
	 *
	 * <p>In combat mode the hotbar is replaced by the weapon line, in both stances:
	 * a player with everything sheathed still cannot pick a hotbar item, so showing
	 * it would advertise an action that is refused.
	 */
	public static boolean hidesHotbar(Stance stance) {
		return stance != Stance.NORMAL;
	}

	/**
	 * Whether the player may change the held hotbar slot.
	 *
	 * <p>Refused in both combat stances. The weapon slots are independent of the
	 * hotbar, so there is nothing a slot change could accomplish that the weapon
	 * keys do not already do.
	 */
	public static boolean allowsHotbarSwitch(Stance stance) {
		return stance == Stance.NORMAL;
	}

	/**
	 * Whether a number-key hotbar press must be swallowed for this player.
	 *
	 * <p>The rule is {@link #allowsHotbarSwitch} plus the exemption, exactly like
	 * every other entry point. It exists as its own function because the vanilla
	 * number keys are handled outside Fabric's reach: {@code Minecraft#handleKeybinds}
	 * loops over {@code options.keyHotbarSlots} and calls
	 * {@code Inventory#setSelectedSlot} itself, so the client has to consume the
	 * click before that loop sees it (issue #55). Keeping the decision here rather
	 * than inline in the mixin means the guard is unit-testable and cannot drift
	 * from the server's verdict.
	 *
	 * @param managed whether {@link #isManagedPlayer} holds for the local player
	 * @param stance  the player's current stance
	 * @return {@code true} only for a managed player in one of the combat stances
	 */
	public static boolean refusesHotbarSwitch(boolean managed, Stance stance) {
		return managed && !allowsHotbarSwitch(stance);
	}

	/**
	 * Whether the player may use an item ({@code UseItemCallback}, e.g. eating,
	 * drinking, using a bucket).
	 *
	 * <p>Refused in both stances: PLAN §8.1 says "only guns/melee in hand", and a
	 * healing item in the middle of a fight would bypass the stamina/shield/pain
	 * pools the mode is built around.
	 */
	public static boolean allowsItemUse(Stance stance) {
		return stance == Stance.NORMAL;
	}

	/**
	 * Whether a hand attack on an entity is allowed. Refused in both stances.
	 *
	 * <p>Sheathing restores <em>block</em> interaction only. The mode is "only guns
	 * and melee", so a sheathed player still cannot punch a mob, a villager or an
	 * armour stand; the melee slot and the guns are the two ways to fight. This is
	 * the deliberate asymmetry with devices (a lever is back, a punch is not) and is
	 * recorded in PLAN §8.1 and D67 so it does not read as an oversight.
	 */
	public static boolean allowsEntityAttack(Stance stance) {
		return stance == Stance.NORMAL;
	}

	/** Whether dropping an item is allowed. Refused in both stances. */
	public static boolean allowsDrop(Stance stance) {
		return stance == Stance.NORMAL;
	}

	/**
	 * Whether right-clicking an entity is allowed: trading, mounting, shearing.
	 *
	 * <p>Same rule as {@link #allowsEntityAttack}: it is entity interaction, not the
	 * block device whitelist, so sheathing does not bring it back. The block-side
	 * escape hatch is about doors and levers, which are world geometry, not about
	 * opening a villager's trades mid-fight.
	 */
	public static boolean allowsEntityInteraction(Stance stance) {
		return stance == Stance.NORMAL;
	}
}

