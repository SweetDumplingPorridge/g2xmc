package dev.g2xmc.client;

import dev.g2xmc.combat.CombatInteractionPolicy;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.world.InteractionResult;

/**
 * Client half of the combat interaction lock (issue #22 item B).
 *
 * <p>Fabric fires {@code AttackBlockCallback} and {@code UseBlockCallback} on the
 * client too. If the client answers {@link InteractionResult#PASS} while the
 * server refuses, the client still predicts the break, sends
 * {@code START_DESTROY_BLOCK}, is refused, and rolls the block back — that is the
 * ghost block and the "Mismatch in destroy block pos" spam the manual acceptance
 * found (26 warnings in one session, the placed block lost).
 *
 * <p>Answering {@link InteractionResult#FAIL} stops the prediction before it
 * starts: Fabric's client mixin skips {@code startPrediction} and skips the
 * packet, so the server never sees a break to refuse and there is nothing to roll
 * back.
 *
 * <p>This lives in the client source set because it reads {@link ClientCombat},
 * which is a client-only mirror (AGENTS §5). The rule itself is not duplicated:
 * both sides call {@link CombatInteractionPolicy#refuses}, so they cannot drift.
 * A desynced client can only make itself predict a break the server then refuses;
 * it can never make the server allow one.
 */
public final class CombatClientInteraction {
	private CombatClientInteraction() {
	}

	public static void init() {
		UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
			if (!ClientCombat.isActive()) {
				return InteractionResult.PASS;
			}
			if (!CombatInteractionPolicy.refuses(CombatInteractionPolicy.Action.USE,
					level.getBlockState(hitResult.getBlockPos()))) {
				return InteractionResult.PASS;
			}
			// The server sends the explanatory message; the client must not duplicate it.
			return InteractionResult.FAIL;
		});

		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> {
			if (!ClientCombat.isActive()) {
				return InteractionResult.PASS;
			}
			if (!CombatInteractionPolicy.refuses(CombatInteractionPolicy.Action.ATTACK,
					level.getBlockState(pos))) {
				return InteractionResult.PASS;
			}
			return InteractionResult.FAIL;
		});
	}
}
