package dev.g2xmc.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.EffectiveStats;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.stats.StatChannel;
import dev.g2xmc.stats.StatMath;
import net.minecraft.server.level.ServerPlayer;

/**
 * Which weapon slot is active, and the swap delay before it can fire
 * (plan v5 §4.7: 「切换完成前不能用枪械」).
 *
 * <h2>Swap time</h2>
 * Moving between guns is a draw: {@link #BASE_SWAP_TICKS} scaled by the AGI
 * {@code swap_speed_percent} channel. Anything involving the melee slot reuses
 * vanilla's own attack interval halved, because the melee slot is meant to feel
 * like a vanilla weapon swap (the plan says 切枪 tick 复用原版工具
 * {@code attack_speed}，约攻击间隔一半).
 *
 * <h2>Why a countdown instead of an absolute tick</h2>
 * The delay is a countdown driven by {@link #tick}, not a {@code gameTime}
 * deadline. Two reasons: a paused single-player game must freeze the draw along
 * with everything else (same rule {@code CooldownClock} uses), and the GameTest
 * level does not advance {@code gameTime}, so a deadline could never be observed
 * as expired in a test.
 *
 * <p>The state is session-scoped and server-authoritative: the client only names
 * a slot, the server decides whether the swap is finished.
 */
public final class WeaponSwap {
	/** Ticks to draw a gun when no AGI bonus applies. */
	public static final int BASE_SWAP_TICKS = 6;
	/** Longest draw, so a negative AGI channel cannot make swapping impossible. */
	private static final int MAX_SWAP_TICKS = 20;

	private static final class Swap {
		int slot;
		int remaining;

		Swap(int slot, int remaining) {
			this.slot = slot;
			this.remaining = remaining;
		}
	}

	private static final Map<UUID, Swap> ACTIVE = new HashMap<>();

	private WeaponSwap() {
	}

	/**
	 * Pure swap-time computation.
	 *
	 * @param swapPercent   the {@code swap_speed_percent} channel (positive = faster)
	 * @param attackDelay   vanilla {@code getCurrentItemAttackStrengthDelay()}
	 * @param involvesMelee {@code true} when either end of the swap is the melee slot
	 */
	public static int swapTicks(double swapPercent, double attackDelay, boolean involvesMelee) {
		if (involvesMelee) {
			return (int) Math.max(1, Math.min(MAX_SWAP_TICKS, Math.round(attackDelay / 2.0)));
		}
		double scaled = ServerConfig.current().combat().swap().baseTicks()
				/ Math.max(0.1, 1.0 + swapPercent);
		return (int) Math.max(1, Math.min(MAX_SWAP_TICKS, Math.round(scaled)));
	}

	/** Swap ticks for a live player moving from one slot to another. */
	public static int swapTicks(ServerPlayer player, int from, int to) {
		CharacterState state = Profiles.get(player).current();
		double percent = StatMath.channel(EffectiveStats.of(player, state), StatChannel.SWAP_SPEED_PERCENT)
				+ ShootingPassives.swapSpeedBonus(player);
		boolean melee = from == WeaponLoadout.MELEE || to == WeaponLoadout.MELEE;
		return swapTicks(percent, player.getCurrentItemAttackStrengthDelay(), melee);
	}

	/**
	 * Makes {@code slot} active and starts its draw.
	 *
	 * @return {@code true} when the active slot changed
	 */
	public static boolean select(ServerPlayer player, int slot) {
		if (slot < 0 || slot >= WeaponLoadout.SIZE) {
			return false;
		}
		int current = activeSlot(player);
		if (current == slot) {
			// Re-selecting the active slot is a no-op, not a second draw.
			return false;
		}
		int from = current < 0 ? WeaponLoadout.MAIN_FIRST : current;
		ACTIVE.put(player.getUUID(), new Swap(slot, swapTicks(player, from, slot)));
		// The sights always come down when the weapon changes.
		AimState.clear(player);
		return true;
	}

	/**
	 * Prepares a slot without a draw.
	 *
	 * <p>Entering combat is not a weapon swap: the player already had the gun
	 * "out" conceptually, so making the first shot wait six ticks would only be a
	 * tax on toggling the mode. Every change after that goes through
	 * {@link #select} and pays the draw.
	 */
	public static void equip(ServerPlayer player, int slot) {
		if (slot < 0 || slot >= WeaponLoadout.SIZE) {
			return;
		}
		ACTIVE.put(player.getUUID(), new Swap(slot, 0));
		AimState.clear(player);
	}

	/** Counts the draw down. Called once per server tick for combat players. */
	public static void tick(ServerPlayer player) {
		Swap swap = ACTIVE.get(player.getUUID());
		if (swap != null && swap.remaining > 0) {
			swap.remaining--;
		}
	}

	/** Active slot, or -1 when nothing has been selected yet. */
	public static int activeSlot(ServerPlayer player) {
		Swap swap = ACTIVE.get(player.getUUID());
		return swap == null ? -1 : swap.slot;
	}

	public static int remainingTicks(ServerPlayer player) {
		Swap swap = ACTIVE.get(player.getUUID());
		return swap == null ? 0 : swap.remaining;
	}

	/** True when the draw is finished and {@code slot} is the active one. */
	public static boolean canFire(ServerPlayer player, int slot) {
		Swap swap = ACTIVE.get(player.getUUID());
		return swap != null && swap.slot == slot && swap.remaining <= 0;
	}

	/**
	 * Cycles to the next reachable occupied slot; returns the new active slot or -1.
	 *
	 * <p>This must go through {@link WeaponSlots#select} rather than the low-level
	 * {@link #select}: only that entry sends {@code CombatSyncPayload}, and a slot
	 * change the client is not told about leaves it firing the old weapon (review
	 * of 9dbb844). It is also the entry that applies the downed rule, so routing
	 * through it covers dead and spectator players too -- the previous version fell
	 * through to the unguarded setter for them.
	 *
	 * <p>While downed the only reachable slot is the sidearm, so cycling jumps
	 * straight to it instead of walking onto a main weapon that would be refused.
	 * An empty sidearm slot returns -1 and creates nothing.
	 */
	public static int cycle(ServerPlayer player) {
		return cycle(player, false);
	}

	public static int cycle(ServerPlayer player, boolean reverse) {
		WeaponLoadout loadout = WeaponSlots.loadout(player);
		int target;
		if (ActionGate.canAct(player)) {
			int current = activeSlot(player);
			target = loadout.nextOccupied(current, reverse);
		} else if (Downed.isDowned(player) && ActionGate.canFire(player)) {
			// Downed and alive: the sidearm is the only candidate.
			target = loadout.get(WeaponLoadout.SIDEARM).isEmpty()
					? -1 : WeaponLoadout.SIDEARM;
		} else {
			// Dead or spectator: no slot is reachable.
			return -1;
		}
		if (target < 0) {
			return -1;
		}
		// WeaponSlots.select applies the rule again and sends the sync. A refusal
		// there means nothing changed, so report no change rather than a new slot.
		return WeaponSlots.select(player, target) ? target : -1;
	}

	/**
	 * Puts every weapon away, or takes the first one back out.
	 *
	 * <p>Sheathing is what unlocks the "device" interactions in combat mode
	 * (PLAN §8.1, DECISIONS D67): holding a gun means the hotbar and the world's
	 * levers and doors are off limits, and putting it away is the deliberate act
	 * that gives them back. It is not a slot value that the client can name, so it
	 * cannot be used to sneak a fire in — {@link #canFire} already refuses a -1
	 * slot.
	 *
	 * @return the new active slot, or -1 when the weapons were sheathed
	 */
	public static int toggleHolster(ServerPlayer player) {
		// A downed player does not change stance (issue #24 final review). Drawing
		// here used to walk to firstOccupied(), which can be a main weapon -- exactly
		// the slot ActionGate refuses while downed. The sidearm is reached with C,
		// which already knows to jump straight to it, so X does nothing at all.
		if (Downed.isDowned(player)) {
			return activeSlot(player);
		}
		if (activeSlot(player) >= 0) {
			ACTIVE.put(player.getUUID(), new Swap(-1, 0));
			AimState.clear(player);
			return -1;
		}
		int first = WeaponSlots.loadout(player).firstOccupied();
		if (first < 0) {
			return -1;
		}
		// Drawing again is free: the gun was "out" conceptually a moment ago.
		equip(player, first);
		return first;
	}

	/** True when the player is in combat mode with every weapon put away. */
	public static boolean isHolstered(ServerPlayer player) {
		return activeSlot(player) < 0;
	}

	public static int clear(UUID player) {
		return ACTIVE.remove(player) == null ? 0 : 1;
	}

	public static int clearAll() {
		int dropped = ACTIVE.size();
		ACTIVE.clear();
		return dropped;
	}
}
