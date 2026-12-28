package dev.g2xmc.combat;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.EntityHitResult;

/**
 * Enforces "combat mode takes over interaction" on the logical server.
 *
 * <p>Uses the official Fabric interaction callbacks rather than a Mixin
 * (`AGENTS.md` §4). The callbacks fire before the spectator check, so
 * {@link CombatHandPolicy#isManagedPlayer} is asked in every listener: creative
 * and spectator building must keep working.
 *
 * <p>Returning {@link InteractionResult#FAIL} cancels processing and sends no
 * packet; {@code PASS} lets vanilla continue.
 *
 * <h2>Stance matters (PLAN §8.1, DECISIONS D67)</h2>
 * With a weapon out, combat mode owns the whole world: doors, levers and beds are
 * refused along with everything else, and the hotbar is unusable. Putting every
 * weapon away gives the <em>block</em> device whitelist back — not hand attacks,
 * because the mode is "only guns and melee". The verdict comes from
 * {@link CombatHandPolicy}, so the client and the server reach it from the same
 * function instead of each keeping a copy that can drift.
 *
 * <h2>Why there is also a per-tick sweep</h2>
 * The four callbacks only fire when vanilla is about to act. One path goes around
 * them entirely: an item that was already in use when combat mode began finishes
 * in {@code ServerPlayer#completeUsingItem}, which no Fabric event covers.
 * Rather than a Mixin for one line, the sweep cancels that use, which also keeps
 * the frozen hunger honest. It costs one check per combat player per tick.
 */
public final class CombatInteractionLock {
	private CombatInteractionLock() {
	}

	public static void init() {
		UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
			if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)
					|| !CombatHandPolicy.isManagedPlayer(serverPlayer)) {
				return InteractionResult.PASS;
			}
			if (dev.g2xmc.skill.YukKit.restricted(serverPlayer)) return InteractionResult.FAIL;
			BlockState state = level.getBlockState(hitResult.getBlockPos());
			if (hand == InteractionHand.MAIN_HAND && stanceOf(serverPlayer) != CombatHandPolicy.Stance.COMBAT_DRAWN
					&& CombatInteractionPolicy.fieldTarget(state)
					&& dev.g2xmc.block.CommissionSites.interact(serverPlayer, hitResult)) return InteractionResult.SUCCESS;
			if (!CombatInteractionPolicy.refuses(stanceOf(serverPlayer),
					CombatInteractionPolicy.Action.USE, state)) {
				return InteractionResult.PASS;
			}
			serverPlayer.sendOverlayMessage(Component.literal(CombatInteractionPolicy.refusalMessage(state)));
			return InteractionResult.FAIL;
		});

		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> {
			if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)
					|| !CombatHandPolicy.isManagedPlayer(serverPlayer)) {
				return InteractionResult.PASS;
			}
			BlockState state = level.getBlockState(pos);
			if (!CombatInteractionPolicy.refuses(stanceOf(serverPlayer),
					CombatInteractionPolicy.Action.ATTACK, state)) {
				return InteractionResult.PASS;
			}
			return InteractionResult.FAIL;
		});

		// Using an item: eating, drinking, buckets. PLAN §8.1 is "only guns/melee in
		// hand", and a healing item mid-fight would bypass the pools the mode is
		// built around.
		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)
					|| !CombatHandPolicy.isManagedPlayer(serverPlayer)) {
				return InteractionResult.PASS;
			}
			if (CombatHandPolicy.allowsItemUse(stanceOf(serverPlayer))) {
				return InteractionResult.PASS;
			}
			serverPlayer.sendOverlayMessage(Component.literal("战斗模式下只能使用武器（先收枪）"));
			return InteractionResult.FAIL;
		});

		// A hand attack on an entity. Deliberately not done through
		// CombatDamage.ALLOW_DAMAGE: QuickMelee deals damage with the very same
		// playerAttack source, so a damage-layer rule could not tell the H key from a
		// left click and would disable the melee the mode depends on. This callback
		// sits on Player#attack, which QuickMelee does not call.
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
			if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)
					|| !CombatHandPolicy.isManagedPlayer(serverPlayer)) {
				return InteractionResult.PASS;
			}
			if (CombatHandPolicy.allowsEntityAttack(stanceOf(serverPlayer))) {
				return InteractionResult.PASS;
			}
			return InteractionResult.FAIL;
		});

		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (var level : server.getAllLevels()) {
				for (var player : level.players()) {
					enforceNoHeldUse(player);
					enforceNoVanillaMenu(player);
				}
			}
		});

		UseEntityCallback.EVENT.register(CombatInteractionLock::onUseEntity);
	}

	/**
	 * Right-clicking an entity: trading, mounting, shearing, feeding.
	 *
	 * <p>This is a separate Fabric entry point from attacking and from using items,
	 * so neither of those covers it — without this, a drawn combat player could still
	 * open a villager's trades or mount a horse.
	 *
	 * <p>Reviving a downed ally is the one exception and is checked first,
	 * explicitly. The event stops at the first non-{@code PASS} answer, so relying on
	 * {@code CombatDamage}'s listener being registered earlier would be an ordering
	 * assumption that silently breaks the rescue the day someone reorders
	 * {@code init()}.
	 *
	 * <p>Kept off the damage layer for the same reason as the left click: the H-key
	 * melee uses the ordinary player attack source, so a damage rule would kill it.
	 */
	public static InteractionResult onUseEntity(Player player, Level level, InteractionHand hand,
			Entity entity, EntityHitResult hitResult) {
		if (entity instanceof dev.g2xmc.entity.FieldCompanion unit && player instanceof ServerPlayer)
			return unit.command(player, hand);
		if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer
				&& CombatHandPolicy.isManagedPlayer(serverPlayer)
				&& !isReviving(serverPlayer, entity)
				&& !CombatHandPolicy.allowsEntityInteraction(stanceOf(serverPlayer))) {
			serverPlayer.sendOverlayMessage(Component.literal("战斗模式下无法与实体交互（先收枪）"));
			return InteractionResult.FAIL;
		}
		return InteractionResult.PASS;
	}

	/**
	 * Whether this right-click is the revive path, which combat mode must allow.
	 *
	 * <p>Mirrors {@code CombatDamage#onUseEntity}: the target is a downed player and
	 * the reviver is standing in combat mode. Restated here so this listener can tell
	 * "this is the rescue" from "this is a trade" without depending on order.
	 */
	public static boolean isReviving(ServerPlayer reviver, Entity target) {
		return target instanceof ServerPlayer downed
				&& Downed.isDowned(downed)
				&& CombatState.isActive(reviver.getUUID())
				&& !Downed.isDowned(reviver);
	}

	/**
	 * Cancels an item that was already in use when combat mode began.
	 *
	 * {@code UseItemCallback} only sees the start of a use; a player who was
	 * eating at the moment combat mode came on would otherwise finish the bite and
	 * refill hunger the mode is supposed to freeze.
	 */
	private static void enforceNoHeldUse(ServerPlayer player) {
		if (!CombatHandPolicy.isManagedPlayer(player)
				|| !player.isUsingItem()
				|| CombatHandPolicy.allowsItemUse(stanceOf(player))) {
			return;
		}
		player.stopUsingItem();
	}

	/**
	 * Closes a non-backpack container that was already open when combat began.
	 * Packet handlers reject new clicks, but they never run if the player simply
	 * keeps the stale screen open. Keep the same field menus as the packet handler.
	 */
	static void enforceNoVanillaMenu(ServerPlayer player) {
		if (!CombatHandPolicy.isManagedPlayer(player)
				|| player.containerMenu == player.inventoryMenu) {
			return;
		}
		if (CombatContainerPolicy.allowsServerMenu(true, stanceOf(player),
				CombatContainerPolicy.fieldMenu(player.containerMenu))) {
			return;
		}
		player.closeContainer();
	}

	/** The stance for one server-side player; shared with the client mirror. */
	public static CombatHandPolicy.Stance stanceOf(ServerPlayer player) {
		return CombatHandPolicy.stance(CombatState.isActive(player.getUUID()),
				WeaponSwap.activeSlot(player));
	}
	/**
	 * Whether mounting must be refused for this player.
	 *
	 * <p>Riding is refused in both combat stances, including while every weapon is
	 * sheathed. {@link #onUseEntity} covers the right-click path; this is the shared
	 * server-side verdict for mount paths that bypass it, such as the vanilla
	 * {@code ServerPlayer#startRiding} route.
	 */
	public static boolean refusesRiding(ServerPlayer player) {
		return CombatHandPolicy.isManagedPlayer(player)
				&& !CombatHandPolicy.allowsEntityInteraction(stanceOf(player));
	}
}
