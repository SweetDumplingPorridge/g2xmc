package dev.g2xmc.player;

import java.util.function.Function;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.g2xmc.G2xmc;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * Server-authoritative single emergency treatment slot.
 *
 * <p>The slot stores one real {@link ItemStack} in a per-player attachment and
 * is independent of the vanilla inventory, the 12 gear slots and backpack
 * capacity. Only the bandage item ({@code use_0667}) and the five plain
 * drinkable healing/regeneration potions are accepted; eligibility is decided
 * from the item and its components, never from the display name.
 *
 * <p>Every state change advances a persisted monotonic version. Allocation and
 * codec validation enforce stack counts and the whitelist, and {@link #get}
 * always returns a defensive copy so callers cannot mutate the attachment in
 * place. Sessions should capture {@link #version(ServerPlayer)} next to
 * {@link #get(ServerPlayer)} and reject when the version moved, which also
 * catches a write that is reverted within the same tick.
 *
 * <p>This attachment deliberately does not use Fabric's {@code copyOnDeath}.
 * The main initializer registers the vanilla death/respawn events and calls
 * {@link #onDeath(ServerPlayer)} and
 * {@link #onRespawn(ServerPlayer, ServerPlayer, boolean)}: without keepInventory
 * the stack is dropped through the vanilla path; with keepInventory it is
 * handed to the respawned player. A data-preserving replacement entity
 * ({@code alive=true}) is handed over as well.
 */
public final class EmergencySlot {
	/** Global id of the original bandage ({@code use_0667}). */
	public static final int BANDAGE_GLOBAL_ID = 667;

	private EmergencySlot() {
	}

	/** Authoritative slot contents plus the monotonic write version. */
	public static final class State {
		private final ItemStack stack;
		private final long version;

		private State(ItemStack stack, long version) {
			this.stack = stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copy();
			this.version = version;
		}

		static State empty() {
			return new State(ItemStack.EMPTY, 0L);
		}

		/** Defensive copy of the stored stack, or {@link ItemStack#EMPTY}. */
		public ItemStack stack() {
			return stack.isEmpty() ? ItemStack.EMPTY : stack.copy();
		}

		public long version() {
			return version;
		}
	}

	private static final Codec<State> RAW_CODEC = RecordCodecBuilder.create(instance -> instance.group(
			ItemStack.OPTIONAL_CODEC.optionalFieldOf("stack", ItemStack.EMPTY)
					.forGetter(State::stack),
			Codec.LONG.optionalFieldOf("version", 0L)
					.forGetter(State::version)
	).apply(instance, (stack, version) -> new State(stack, version)));

	public static final Codec<State> CODEC = RAW_CODEC.comapFlatMap(EmergencySlot::validate, Function.identity());

	public static final AttachmentType<State> ATTACHMENT = AttachmentRegistry
			.<State>builder()
			.persistent(CODEC)
			.initializer(State::empty)
			.buildAndRegister(G2xmc.id("emergency_slot"));

	/** Forces attachment registration before the registry freezes. */
	public static void init() {
	}

	private static DataResult<State> validate(State state) {
		if (state.version < 0L) {
			return DataResult.error(() -> "emergency slot has a negative version");
		}
		if (!state.stack.isEmpty() && !eligible(state.stack)) {
			return DataResult.error(() -> "emergency slot contains a disallowed stack");
		}
		return DataResult.success(state);
	}

	private static void syncCount(ServerPlayer player) {
		if (dev.g2xmc.combat.CombatState.isActive(player.getUUID())) {
			dev.g2xmc.net.WeaponHudPayload.sendIfChanged(player, true);
		}
	}

	static State state(ServerPlayer player) {
		if (player == null) {
			return State.empty();
		}
		State state = player.getAttached(ATTACHMENT);
		return state == null ? State.empty() : state;
	}

	// Do not revive a stale treatment request when restoring a different character.
	static void restore(ServerPlayer player, State saved) {
		long version = Math.max(saved.version, version(player));
		player.setAttached(ATTACHMENT, new State(saved.stack, nextVersion(version)));
	}

	private static boolean canWrite(State current) {
		return current.version < Long.MAX_VALUE;
	}

	private static long nextVersion(long version) {
		return version == Long.MAX_VALUE ? Long.MAX_VALUE : version + 1L;
	}

	private static boolean sameStack(ItemStack first, ItemStack second) {
		boolean firstEmpty = first == null || first.isEmpty();
		boolean secondEmpty = second == null || second.isEmpty();
		if (firstEmpty || secondEmpty) {
			return firstEmpty && secondEmpty;
		}
		return ItemStack.matches(first, second);
	}

	/** Returns a defensive copy of the authoritative stack, or empty. */
	public static ItemStack get(ServerPlayer player) {
		return state(player).stack();
	}

	/** Current monotonic write version; zero for a fresh player. */
	public static long version(ServerPlayer player) {
		return state(player).version();
	}

	/**
	 * Whitelist check: {@code use_0667} or a plain {@link Items#POTION} carrying
	 * one of the five allowed potions and no custom effects.
	 */
	public static boolean eligible(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return false;
		}
		int count = stack.getCount();
		if (count <= 0 || count > stack.getMaxStackSize()) {
			return false;
		}
		if (!stack.is(Items.POTION) && stack.getItem() != G2Items.catalogueItem(BANDAGE_GLOBAL_ID)) {
			return false;
		}
		// Custom names and unrelated data survive. A forged consumption effect,
		// stacked bottle or foreign container must not alter the settlement.
		var defaults = stack.getItem().components();
		if (!java.util.Objects.equals(stack.get(DataComponents.CONSUMABLE), defaults.get(DataComponents.CONSUMABLE))
				|| !java.util.Objects.equals(stack.get(DataComponents.USE_REMAINDER), defaults.get(DataComponents.USE_REMAINDER))
				|| stack.has(DataComponents.FOOD)) return false;
		if (stack.getItem() == G2Items.catalogueItem(BANDAGE_GLOBAL_ID)) {
			return !stack.has(DataComponents.POTION_CONTENTS);
		}
		if (count != 1) {
			return false;
		}
		var contents = stack.get(DataComponents.POTION_CONTENTS);
		if (contents == null || !contents.customEffects().isEmpty()) {
			return false;
		}
		return contents.is(Potions.HEALING)
				|| contents.is(Potions.STRONG_HEALING)
				|| contents.is(Potions.REGENERATION)
				|| contents.is(Potions.LONG_REGENERATION)
				|| contents.is(Potions.STRONG_REGENERATION);
	}

	/**
	 * Manual whole-stack swap between the emergency slot and one ordinary
	 * inventory slot (0..35). Non-eligible inventory stacks are refused, and
	 * components are preserved on both sides.
	 */
	public static boolean swap(ServerPlayer player, int inventoryIndex) {
		if (player == null || !player.isAlive()) {
			return false;
		}
		if (inventoryIndex < 0 || inventoryIndex >= Inventory.INVENTORY_SIZE) {
			return false;
		}
		State current = state(player);
		if (!canWrite(current)) {
			return false;
		}
		Inventory inventory = player.getInventory();
		ItemStack outgoing = current.stack();
		ItemStack incoming = inventory.getItem(inventoryIndex);
		if (!outgoing.isEmpty() && !eligible(outgoing)) {
			return false;
		}
		if (!incoming.isEmpty() && !eligible(incoming)) {
			return false;
		}
		if (outgoing.isEmpty() && incoming.isEmpty()) {
			return false;
		}
		inventory.setItem(inventoryIndex, outgoing);
		player.setAttached(ATTACHMENT, new State(incoming, nextVersion(current.version)));
		syncCount(player);
		return true;
	}

	/**
	 * Automatic refill: only when the emergency slot is empty, moves the first
	 * eligible whole stack from inventory slots 0..35 (hotbar then main storage)
	 * without touching any later stack.
	 */
	public static boolean refill(ServerPlayer player) {
		if (player == null || !player.isAlive()) {
			return false;
		}
		State current = state(player);
		if (!current.stack.isEmpty() || !canWrite(current)) {
			return false;
		}
		Inventory inventory = player.getInventory();
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			ItemStack candidate = inventory.getItem(i);
			if (!eligible(candidate)) {
				continue;
			}
			inventory.setItem(i, ItemStack.EMPTY);
			player.setAttached(ATTACHMENT, new State(candidate, nextVersion(current.version)));
			syncCount(player);
			return true;
		}
		return false;
	}

	/**
	 * Compare-and-set write guarded by the full expected stack value (item,
	 * count and components) and by numeric eligibility of {@code next}. A
	 * matching write advances the version only when the state actually changes.
	 */
	public static boolean replace(ServerPlayer player, ItemStack expected, ItemStack next) {
		if (player == null || !player.isAlive() || expected == null || next == null) {
			return false;
		}
		if (!expected.isEmpty() && !eligible(expected)) {
			return false;
		}
		if (!next.isEmpty() && !eligible(next)) {
			return false;
		}
		State current = state(player);
		if (!sameStack(current.stack, expected)) {
			return false;
		}
		if (sameStack(current.stack, next)) {
			return true;
		}
		if (!canWrite(current)) {
			return false;
		}
		player.setAttached(ATTACHMENT, new State(next, nextVersion(current.version)));
		syncCount(player);
		return true;
	}

	/** Drop without auto-refilling during the inventory draw. */
	public static boolean dropForRecall(ServerPlayer player, java.util.function.Predicate<ItemStack> drop) {
		State before = state(player);
		if (before.stack.isEmpty() || !canWrite(before) || !drop.test(before.stack())) return false;
		player.setAttached(ATTACHMENT, new State(ItemStack.EMPTY, nextVersion(before.version)));
		syncCount(player);
		return true;
	}

	/**
	 * Death hook. Without keepInventory the stack is dropped exactly as a
	 * vanilla inventory stack would be and the slot is cleared. With
	 * keepInventory the stack stays on the dying player for
	 * {@link #onRespawn(ServerPlayer, ServerPlayer, boolean)}.
	 */
	public static void onDeath(ServerPlayer player) {
		if (player == null) {
			return;
		}
		State current = state(player);
		if (current.stack.isEmpty()) {
			return;
		}
		if (player.level().getGameRules().get(GameRules.KEEP_INVENTORY)) {
			return;
		}
		ItemStack dropping = current.stack();
		player.drop(dropping, true);
		player.setAttached(ATTACHMENT, new State(ItemStack.EMPTY, nextVersion(current.version)));
	}

	/**
	 * Respawn/replacement hook. A kept stack or a data-preserving replacement
	 * stack is handed over once to the new player; the old player is cleared so
	 * the same stack can never exist twice. A real death with keepInventory off
	 * was already dropped by {@link #onDeath(ServerPlayer)}.
	 */
	public static void onRespawn(ServerPlayer oldPlayer, ServerPlayer newPlayer, boolean alive) {
		if (oldPlayer == null || newPlayer == null || oldPlayer == newPlayer) {
			return;
		}
		if (!alive && !oldPlayer.level().getGameRules().get(GameRules.KEEP_INVENTORY)) {
			return;
		}
		State old = state(oldPlayer);
		if (old.stack.isEmpty()) {
			return;
		}
		State existing = state(newPlayer);
		if (!existing.stack.isEmpty()) {
			return;
		}
		long version = nextVersion(old.version);
		newPlayer.setAttached(ATTACHMENT, new State(old.stack, version));
		oldPlayer.setAttached(ATTACHMENT, new State(ItemStack.EMPTY, version));
	}
}
