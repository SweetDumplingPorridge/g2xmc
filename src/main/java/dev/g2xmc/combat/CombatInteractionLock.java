package dev.g2xmc.combat;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.state.BlockState;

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
			BlockState state = level.getBlockState(hitResult.getBlockPos());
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
				}
			}
		});
	}

	/**
	 * Cancels an item that was already in use when combat mode began.
	 *
	 * <p>{@code UseItemCallback} only sees the start of a use; a player who was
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

	/** The stance for one server-side player; shared with the client mirror. */
	public static CombatHandPolicy.Stance stanceOf(ServerPlayer player) {
		return CombatHandPolicy.stance(CombatState.isActive(player.getUUID()),
				WeaponSwap.activeSlot(player));
	}
}
