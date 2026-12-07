package dev.g2xmc.combat;

import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Enforces "combat mode limits block interaction" on the logical server.
 *
 * <p>Uses the official Fabric interaction callbacks rather than a Mixin
 * (`AGENTS.md` §4). The callbacks fire before the spectator check, so the game
 * mode is checked explicitly: creative/spectator building must keep working, and
 * only survival/adventure combat mode is restricted.
 *
 * <p>Returning {@link InteractionResult#FAIL} cancels processing and sends no
 * packet; {@code PASS} lets vanilla continue.
 *
 * <h2>The 2026-12-07 manual acceptance fix (issue #22 item B)</h2>
 * Two things were wrong. First, the policy answered one question — "is this a
 * device?" — and let devices through for <em>every</em> action, so a bed could be
 * broken in combat mode. The policy now takes the action (see
 * {@link CombatInteractionPolicy#refuses}): a device may still be <em>used</em>,
 * but nothing may be broken.
 *
 * <p>Second, refusing on the server alone was not enough. The client had already
 * predicted the break, so it sent {@code START_DESTROY_BLOCK}, got refused, and
 * rolled the block back — 26 "Mismatch in destroy block pos" warnings and a ghost
 * block, and the block placed back into that ghost vanished. The client now
 * refuses with the same rule in {@code dev.g2xmc.client.CombatClientInteraction},
 * which lives in the client source set because it reads the client's mirror of
 * the combat flag (AGENTS §5).
 */
public final class CombatInteractionLock {
	private CombatInteractionLock() {
	}

	public static void init() {
		UseBlockCallback.EVENT.register((player, level, hand, hitResult) ->
				judge(player, level, CombatInteractionPolicy.Action.USE,
						level.getBlockState(hitResult.getBlockPos())));

		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) ->
				judge(player, level, CombatInteractionPolicy.Action.ATTACK, level.getBlockState(pos)));
	}

	/**
	 * The server's answer for one block interaction.
	 *
	 * <p>Also used by the client mirror, so both sides reach the same verdict from
	 * the same rule instead of maintaining two copies of it.
	 *
	 * @param player the interacting player
	 * @param level  the level the interaction happened in
	 * @param action use (right-click) or attack (left-click)
	 * @param state  the targeted block
	 * @return {@code PASS} when vanilla may continue, {@code FAIL} when refused
	 */
	public static InteractionResult judge(net.minecraft.world.entity.player.Player player,
			net.minecraft.world.level.Level level, CombatInteractionPolicy.Action action, BlockState state) {
		if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.PASS;
		}
		if (!CombatState.isActive(serverPlayer.getUUID())) {
			return InteractionResult.PASS;
		}
		if (serverPlayer.gameMode() == GameType.CREATIVE || serverPlayer.gameMode() == GameType.SPECTATOR) {
			return InteractionResult.PASS;
		}
		if (!CombatInteractionPolicy.refuses(action, state)) {
			return InteractionResult.PASS;
		}
		if (action == CombatInteractionPolicy.Action.USE) {
			// Only the "can't open this" case benefits from an explanation; a refused
			// swing already reads as "nothing happened".
			serverPlayer.sendOverlayMessage(Component.literal(CombatInteractionPolicy.refusalMessage(state)));
		}
		return InteractionResult.FAIL;
	}
}
