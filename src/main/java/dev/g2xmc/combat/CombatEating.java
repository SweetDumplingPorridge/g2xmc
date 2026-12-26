package dev.g2xmc.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.config.ServerConfig;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;

/**
 * Server-authoritative backpack eating in combat mode (issue #38 S3a).
 *
 * <p>Combat mode locks hand item use; this is the server-side skeleton that lets a
 * confirmed inventory session eat an item from a slot instead. It does <b>not</b>
 * open a session or send progress on its own: starts come from the backpack menu,
 * the admin {@code /g2 eat} probe, or the Y hotkey ({@link #startFood}).
 *
 * <p>The client's slot/item are hints only. The item is re-read from the
 * server-authoritative inventory and compared with the snapshot taken when the eat
 * started; a move, drop or replacement cancels it instead of consuming whatever now
 * happens to be in that slot. Because both of those are sampled at tick boundaries,
 * they cannot see a write that is reverted inside one tick, so the session also holds
 * a {@link CombatSlotVersions} counter that the server-side {@code Inventory} hook
 * bumps on every slot write (D80/D91). A write ends the session even when the slot
 * reads the same afterwards.
 *
 * <p>Completion goes through {@link ItemStack#finishUsingItem} on that authoritative
 * stack, so food, consume effects and the returned container (honey bottle -> glass
 * bottle, soup -> bowl, stack count) come from vanilla rather than being reimplemented.
 */
public final class CombatEating {
	/** Only the hotbar and main inventory can be eaten from; armour/offhand cannot. */
	public static final int MAX_SLOT = Inventory.INVENTORY_SIZE - 1;

	/** Why a request was refused before it started. */
	public enum Start {
		STARTED,
		BUSY,
		NO_BACKPACK,
		DUPLICATE,
		NOT_IN_COMBAT,
		DOWNED,
		SLOT_INVALID,
		INVALID_HINT,
		NO_ITEM,
		NOT_FOOD,
		COOLDOWN,
		HAND_BUSY,
		REFUSED_FULL
	}

	/** Why an active request ended without consuming. */
	public enum Cancel {
		LEFT_COMBAT,
		DOWNED,
		SOURCE_CHANGED,
		DIMENSION_CHANGED,
		SESSION_ENDED,
		SERVER_STOP,
		HAND_BUSY,
		EFFECT_FAILED
	}

	/**
	 * {@code source} keeps the exact inventory stack object so a same-value
	 * replacement (a different stack with equal item, count and components) is
	 * still a change; {@code snapshot} catches in-place edits of that object.
	 *
	 * <p>{@code slotVersion} is the monotonic write counter of this slot at the moment
	 * the session started ({@link CombatSlotVersions}). Identity and content are both
	 * sampled at tick boundaries, so on their own they cannot see a write that is
	 * reverted inside one tick; the counter is bumped by the write itself, which is
	 * what closes that gap (D80/D91).
	 */
	private record Session(int slot, ItemStack source, ItemStack snapshot, int remainingTicks, int totalTicks,
			UUID requestId, CombatBackpackMenu menu, long slotVersion, boolean debugBackpack) {
		Session withRemaining(int ticks) {
			return new Session(slot, source, snapshot, ticks, totalTicks, requestId, menu, slotVersion, debugBackpack);
		}
	}

	private static final Map<UUID, Session> SESSIONS = new HashMap<>();

	/** How long a request id is remembered to reject replays (10 s). */
	public static final int REQUEST_TTL_TICKS = 200;

	/** Recently seen request ids per player, with their expiry game time. */
	private static final Map<UUID, Map<UUID, Long>> RECENT = new HashMap<>();

	// One per-player channel and one countdown. A negative source denotes the
	// dedicated attachment and must never be serialized as a food progress slot.
	static boolean beginTreatment(ServerPlayer player, ItemStack snapshot, int duration, long version) {
		return SESSIONS.putIfAbsent(player.getUUID(), new Session(-1, snapshot, snapshot, duration,
				duration, null, null, version, false)) == null;
	}

	static boolean treating(ServerPlayer player) {
		Session session = SESSIONS.get(player.getUUID());
		return session != null && session.slot() < 0;
	}

	static int treatmentTotal(ServerPlayer player) {
		Session session = SESSIONS.get(player.getUUID());
		return session != null && session.slot() < 0 ? session.totalTicks() : 0;
	}

	// The debug menu, T and Y all lack a real menu reference. Only the debug
	// command owns a TTL. Closing that session cannot end a hotkey action.
	static void debugBackpackEnded(ServerPlayer player) {
		Session session = SESSIONS.get(player.getUUID());
		if (session != null && session.debugBackpack()) cancel(player, Cancel.SESSION_ENDED);
	}

	private CombatEating() {
	}

	/**
	 * Starts eating from the server-authoritative slot.
	 *
	 * @param expectedItem the client's hint for the item it thinks is in the slot;
	 *                     deliberately not trusted and not required to match
	 */
	public static Start start(ServerPlayer player, int slot, String expectedItem) {
		return start(player, slot, UUID.randomUUID(), expectedItem);
	}

	/**
	 * Starts one eat inside the open backpack session.
	 *
	 * <p>The request id is scoped to this player and remembered for
	 * {@link #REQUEST_TTL_TICKS}; a replay inside that window is refused instead of
	 * starting a second eat. The expected item is a hint only.
	 */
	public static Start start(ServerPlayer player, int slot, UUID requestId, String expectedItem) {
		return startIn(player, null, slot, requestId, expectedItem, true);
	}

	static Start startMenu(ServerPlayer player, CombatBackpackMenu menu, int slot, UUID requestId) {
		return startIn(player, menu, slot, requestId, "", true);
	}

	/** Y hotkey: first eligible food in 0..35 without requiring the admin backpack. */
	public static Start startFood(ServerPlayer player) {
		UUID requestId = UUID.randomUUID();
		Start result = Start.NO_ITEM;
		// startIn commits only after every per-slot check passes, so failed slots leave no state.
		for (int slot = 0; slot <= MAX_SLOT; slot++) {
			result = startIn(player, null, slot, requestId, "", false);
			switch (result) {
				case NO_ITEM, NOT_FOOD, COOLDOWN, REFUSED_FULL -> { }
				default -> { return result; }
			}
		}
		return result;
	}

	private static Start startIn(ServerPlayer player, CombatBackpackMenu menu, int slot, UUID requestId,
			String expectedItem, boolean requireBackpack) {
		UUID id = player.getUUID();
		if (!CombatState.isActive(id) || !player.isAlive() || player.isSpectator()
				|| dev.g2xmc.skill.YukKit.restricted(player)) {
			return Start.NOT_IN_COMBAT;
		}
		if (ActionGate.actionsLocked(player)) {
			return Start.BUSY;
		}
		if (Downed.isDowned(player)) {
			return Start.DOWNED;
		}
		if (requireBackpack && (menu == null ? !CombatBackpack.isOpen(player) : !menu.stillValid(player))) {
			return Start.NO_BACKPACK;
		}
		if (SESSIONS.containsKey(id)) {
			return Start.BUSY;
		}
		if (slot < 0 || slot > MAX_SLOT) {
			return Start.SLOT_INVALID;
		}
		if (requestId == null || expectedItem == null || expectedItem.length() > 128) {
			return Start.INVALID_HINT;
		}
		ItemStack stack = player.getInventory().getItem(slot);
		if (stack.isEmpty()) {
			return Start.NO_ITEM;
		}
		FoodProperties food = stack.get(DataComponents.FOOD);
		Consumable consumable = stack.get(DataComponents.CONSUMABLE);
		// A potion also has CONSUMABLE but no FOOD, and canConsume() treats a missing
		// FOOD as "no restriction"; both components are required for a food item.
		if (food == null || consumable == null) {
			return Start.NOT_FOOD;
		}
		// Match the vanilla hand-use start path: an item on cooldown, or a hand
		// already using something (bow/spear/food), is not a valid start. Finishing
		// through finishUsingItem does not check these, so they belong here.
		if (player.getCooldowns().isOnCooldown(stack)) {
			return Start.COOLDOWN;
		}
		if (player.isUsingItem()) {
			return Start.HAND_BUSY;
		}
		if (!consumable.canConsume(player, stack)) {
			return Start.REFUSED_FULL;
		}
		// Only a request that passed eligibility burns its id. A refused request
		// (empty slot, non-food, full hunger, cooldown) can be retried with the same
		// id after the cause is fixed (review P3).
		long now = player.level().getGameTime();
		Map<UUID, Long> seen = RECENT.computeIfAbsent(id, key -> new HashMap<>());
		seen.entrySet().removeIf(entry -> entry.getValue() <= now);
		if (seen.containsKey(requestId)) {
			return Start.DUPLICATE;
		}
		seen.put(requestId, now
				+ ServerConfig.current().combat().eating().requestTtlTicks());
		int ticks = consumable.consumeTicks();
		SESSIONS.put(id, new Session(slot, stack, stack.copy(), Math.max(1, ticks), ticks, requestId, menu,
				CombatSlotVersions.track(id, slot), requireBackpack && menu == null));
		if (ticks <= 0) {
			// Even instant components must finish against the tracked source.
			tick(player);
			return Start.STARTED;
		}
		dev.g2xmc.net.CombatEatProgressPayload.send(player,
				new dev.g2xmc.net.CombatEatProgressPayload(requestId, slot, ticks, ticks,
						dev.g2xmc.net.CombatEatProgressPayload.ACTIVE, 0));
		return Start.STARTED;
	}

	/** Advances one server tick for this player. Cheap when no request is active. */
	public static void tick(ServerPlayer player) {
		UUID id = player.getUUID();
		Session session = SESSIONS.get(id);
		if (session == null) {
			return;
		}
		if (!player.isAlive() || player.isSpectator() || !CombatState.isActive(id)) {
			cancel(player, Cancel.LEFT_COMBAT);
			return;
		}
		boolean medical = session.slot() < 0;
		ItemStack current;
		if (medical) {
			current = dev.g2xmc.player.EmergencySlot.get(player);
			if (!EmergencyTreatment.valid(player, current, session.slotVersion())
					|| !ItemStack.matches(current, session.snapshot())) {
				cancel(player, Cancel.SOURCE_CHANGED);
				return;
			}
		} else {
			if (Downed.isDowned(player)) {
				cancel(player, Cancel.DOWNED);
				return;
			}
			if (session.menu() != null && !session.menu().stillValid(player)) {
				cancel(player, Cancel.SESSION_ENDED);
				return;
			}
			if (player.isUsingItem()) {
				cancel(player, Cancel.HAND_BUSY);
				return;
			}
			// A write since the session started ends it, even when the slot reads the same
			// now: the counter records that the write happened, so "write then write back"
			// inside one tick is no longer indistinguishable from "untouched" (D80/D91).
			// Checked before identity/content because it is the only check that can see a
			// revert; those two stay as defence for in-place edits the hook cannot name.
			if (CombatSlotVersions.version(id, session.slot()) != session.slotVersion()) {
				cancel(player, Cancel.SOURCE_CHANGED);
				return;
			}
			current = player.getInventory().getItem(session.slot());
			// Identity catches a same-value replacement between ticks; the content
			// snapshot catches an in-place edit of the original object.
			if (current != session.source() || !ItemStack.matches(current, session.snapshot())) {
				cancel(player, Cancel.SOURCE_CHANGED);
				return;
			}
		}
		int remaining = session.remainingTicks() - 1;
		// The optional I menu has its own progress. T and Y work outside that menu.
		if (session.menu() == null && remaining > 0 && session.totalTicks() > 0
				&& (session.totalTicks() - remaining - 1) % 5 == 0) {
			int percent = (int) ((session.totalTicks() - remaining) * 100L / session.totalTicks());
			player.sendOverlayMessage(session.snapshot().getHoverName().copy().append("  " + percent + "%"));
		}
		if (remaining > 0) {
			SESSIONS.put(id, session.withRemaining(remaining));
			// 5-tick cadence is enough for a bar and keeps the optional packet cheap.
			if (!medical && (session.totalTicks() - remaining) % 5 == 0) {
				dev.g2xmc.net.CombatEatProgressPayload.send(player,
						new dev.g2xmc.net.CombatEatProgressPayload(session.requestId(), session.slot(), remaining,
								session.totalTicks(), dev.g2xmc.net.CombatEatProgressPayload.ACTIVE, 0));
			}
			return;
		}
		// Keep the final session visible to the item for the duration of this
		// synchronous call. A cancelled hand use cannot impersonate a backpack.
		Session completing = session.withRemaining(0);
		SESSIONS.put(id, completing);
		try {
			if (medical) {
				EmergencyTreatment.finish(player, current, session.snapshot());
			} else {
				ItemStack result = current.finishUsingItem(player.level(), player);
				player.getInventory().setItem(session.slot(), result);
			}
			if (session.menu() == null) {
				player.sendOverlayMessage(session.snapshot().getHoverName().copy().append("  100%"));
			}
			if (medical) return;
		} catch (RuntimeException exception) {
			// A broken consume effect must not take down the server tick.
			dev.g2xmc.G2xmc.LOGGER.warn("[{}] backpack eat completion failed for {}",
					dev.g2xmc.G2xmc.MOD_ID, id, exception);
			cancel(player, Cancel.EFFECT_FAILED);
			return;
		} finally {
			SESSIONS.remove(id, completing);
		}
		dev.g2xmc.net.CombatEatProgressPayload.send(player,
				new dev.g2xmc.net.CombatEatProgressPayload(session.requestId(), session.slot(), 0,
						session.totalTicks(), dev.g2xmc.net.CombatEatProgressPayload.FINISHED, 0));
	}

	/**
	 * Cancels an active request. Safe to call for a player with none: every lifecycle
	 * hook (disconnect, respawn, dimension change, leaving combat, shutdown) uses it.
	 */
	public static void cancel(ServerPlayer player, Cancel reason) {
		Session session = SESSIONS.remove(player.getUUID());
		if (session != null && session.menu() == null && player.connection != null) {
			player.sendOverlayMessage(net.minecraft.network.chat.Component.empty());
		}
		if (session != null && session.slot() >= 0) {
			dev.g2xmc.net.CombatEatProgressPayload.send(player,
					new dev.g2xmc.net.CombatEatProgressPayload(session.requestId(), session.slot(),
							session.remainingTicks(), session.totalTicks(),
							dev.g2xmc.net.CombatEatProgressPayload.CANCELLED, reason.ordinal() + 1));
		}
	}

	public static boolean completing(ServerPlayer player, ItemStack stack) {
		Session session = SESSIONS.get(player.getUUID());
		return session != null && session.slot() >= 0 && session.remainingTicks() == 0 && session.source() == stack
				&& player.getInventory().getItem(session.slot()) == stack
				&& CombatSlotVersions.version(player.getUUID(), session.slot()) == session.slotVersion()
				&& ItemStack.matches(stack, session.snapshot());
	}

	public static boolean isEating(ServerPlayer player) {
		return SESSIONS.containsKey(player.getUUID()) && !treating(player);
	}

	/** Remaining ticks of the active request, or 0. */
	public static int remainingTicks(ServerPlayer player) {
		Session session = SESSIONS.get(player.getUUID());
		return session == null ? 0 : Math.max(0, session.remainingTicks());
	}

	/** The active progress snapshot, or {@code null}; S3c/tests read this. */
	public static dev.g2xmc.net.CombatEatProgressPayload progress(ServerPlayer player) {
		Session session = SESSIONS.get(player.getUUID());
		return session == null || session.slot() < 0 ? null : new dev.g2xmc.net.CombatEatProgressPayload(
				session.requestId(), session.slot(), session.remainingTicks(), session.totalTicks(),
				dev.g2xmc.net.CombatEatProgressPayload.ACTIVE, 0);
	}

	static void menuEnded(ServerPlayer player, CombatBackpackMenu menu) {
		Session session = SESSIONS.get(player.getUUID());
		if (session != null && session.menu() == menu) {
			cancel(player, Cancel.SESSION_ENDED);
		}
	}

	/** Request id of the active eat, or {@code null}; S3c uses it for progress. */
	public static UUID requestId(ServerPlayer player) {
		Session session = SESSIONS.get(player.getUUID());
		return session == null ? null : session.requestId();
	}

	public static int clear(UUID player) {
		RECENT.remove(player);
		CombatSlotVersions.forget(player);
		return SESSIONS.remove(player) == null ? 0 : 1;
	}

	public static int clearAll() {
		int dropped = SESSIONS.size();
		SESSIONS.clear();
		RECENT.clear();
		CombatSlotVersions.clearAll();
		return dropped;
	}
}
