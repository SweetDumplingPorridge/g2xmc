package dev.g2xmc.client;

import dev.g2xmc.combat.CombatHandPolicy;
import dev.g2xmc.combat.CombatInteractionPolicy;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.client.player.ClientHotbarScrollEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;

/**
 * Client half of the combat takeover (PLAN §8.1, DECISIONS D67).
 *
 * <h2>Why the client has to answer too</h2>
 * Fabric fires these callbacks on both sides. If only the server refused, the
 * client would predict first and be rolled back: the ghost block and the
 * "Mismatch in destroy block pos" spam that issue #22 B was about. Answering
 * {@link InteractionResult#FAIL} here makes Fabric skip the prediction and the
 * packet, so there is nothing to roll back.
 *
 * <p>The decision is not duplicated: the stance comes from {@link ClientCombat}
 * (written only by the server's snapshot), the verdict from the same
 * {@link CombatInteractionPolicy} / {@link CombatHandPolicy} functions the server
 * uses, and the creative/spectator exemption from
 * {@link CombatHandPolicy#isManagedPlayer} — which is exactly the check this half
 * used to be missing. A tampered client can therefore only make itself predict an
 * action the server refuses; it can never make the server allow one.
 */
public final class CombatClientInteraction {
	private CombatClientInteraction() {
	}

	public static void init() {
		HudElementRegistry.replaceElement(VanillaHudElements.HOTBAR, vanilla -> (graphics, deltaTracker) -> {
			// replaceElement rather than removeElement: removal is one-way in Fabric's
			// registry (the layer keeps isRemoved forever), and the hotbar has to come
			// back the moment combat mode ends.
			if (!CombatHandPolicy.hidesHotbar(stance())) {
				vanilla.extractRenderState(graphics, deltaTracker);
			}
		});

		// The scroll wheel changes the held slot; Fabric exposes this one, so the
		// number keys are covered by the server refusal plus the client mixin.
		ClientHotbarScrollEvents.ALLOW.register((inventory, currentSlot, newSlot, xOffset, yOffset) ->
				CombatHandPolicy.allowsHotbarSwitch(stance()));

		UseBlockCallback.EVENT.register((player, level, hand, hitResult) ->
				refuseIfManaged(player, CombatInteractionPolicy.refuses(stance(),
						CombatInteractionPolicy.Action.USE, level.getBlockState(hitResult.getBlockPos()))));

		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) ->
				refuseIfManaged(player, CombatInteractionPolicy.refuses(stance(),
						CombatInteractionPolicy.Action.ATTACK, level.getBlockState(pos))));

		UseItemCallback.EVENT.register((player, level, hand) ->
				refuseIfManaged(player, !CombatHandPolicy.allowsItemUse(stance())));

		// Registered here as well as on the server: without the client answer, a left
		// click still predicts ServerboundAttackPacket and is then refused, which is
		// the same predict-then-rollback class of bug as the block callbacks.
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) ->
				refuseIfManaged(player, !CombatHandPolicy.allowsEntityAttack(stance())));
	}

	/**
	 * Answers {@code PASS} for players the combat rules do not manage.
	 *
	 * <p>Creative and spectator must keep building; the server asks the same
	 * function, so the two halves cannot disagree about who is exempt.
	 */
	private static InteractionResult refuseIfManaged(Player player, boolean refuse) {
		if (!CombatHandPolicy.isManagedPlayer(player)) {
			return InteractionResult.PASS;
		}
		return refuse ? InteractionResult.FAIL : InteractionResult.PASS;
	}

	/**
	 * The client's view of the stance.
	 *
	 * <p>{@link ClientCombat} is written only by {@code CombatSyncPayload}, so this
	 * is the server's own answer mirrored, not a second rule.
	 */
	private static CombatHandPolicy.Stance stance() {
		return CombatHandPolicy.stance(ClientCombat.isActive(), ClientCombat.activeSlot());
	}
}
