package dev.g2xmc.combat;

import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.GameType;

/**
 * Enforces "combat mode limits work-station interaction" on the server.
 *
 * <p>Uses the official Fabric interaction callbacks rather than a Mixin
 * (`AGENTS.md` §4). The callbacks fire before the spectator check, so the game
 * mode is checked explicitly: creative/spectator building must keep working, and
 * only survival/adventure combat mode is restricted.
 *
 * <p>Returning {@link InteractionResult#FAIL} cancels processing and sends no
 * packet; {@code PASS} lets vanilla continue. Devices ({@link
 * CombatInteractionPolicy}) fall through unchanged.
 */
public final class CombatInteractionLock {
	private CombatInteractionLock() {
	}

	public static void init() {
		UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
			if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
				return InteractionResult.PASS;
			}
			if (!CombatState.isActive(serverPlayer.getUUID())) {
				return InteractionResult.PASS;
			}
			GameType mode = serverPlayer.gameMode();
			if (mode == GameType.CREATIVE || mode == GameType.SPECTATOR) {
				return InteractionResult.PASS;
			}
			var state = level.getBlockState(hitResult.getBlockPos());
			if (!CombatInteractionPolicy.blocksInteraction(state)) {
				return InteractionResult.PASS;
			}
			serverPlayer.sendOverlayMessage(Component.literal(CombatInteractionPolicy.refusalMessage(state)));
			return InteractionResult.FAIL;
		});

		// Attacking a block (left click) is also a work-station action (e.g. breaking
		// a chest). Devices such as doors are still not attackable in combat mode;
		// they are meant to be *used*, so only non-devices are refused here.
		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> {
			if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
				return InteractionResult.PASS;
			}
			if (!CombatState.isActive(serverPlayer.getUUID())) {
				return InteractionResult.PASS;
			}
			GameType mode = serverPlayer.gameMode();
			if (mode == GameType.CREATIVE || mode == GameType.SPECTATOR) {
				return InteractionResult.PASS;
			}
			var state = level.getBlockState(pos);
			if (!CombatInteractionPolicy.blocksInteraction(state)) {
				return InteractionResult.PASS;
			}
			return InteractionResult.FAIL;
		});
	}
}
